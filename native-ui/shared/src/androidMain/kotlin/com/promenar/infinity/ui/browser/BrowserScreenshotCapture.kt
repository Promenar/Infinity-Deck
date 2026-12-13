package com.promenar.infinity.ui.browser

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import android.view.WindowManager
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.browser.BrowserScreenshotMode
import java.io.ByteArrayOutputStream
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal data class BrowserWindowCaptureSource(
    val window: Window,
    val decor: View,
    val token: IBinder,
    val generation: Long,
    val rect: Rect,
    val layoutGeneration: Long = 0,
)

/** Compose 祖先的裁剪不会反映在 Android View 的可见矩形里。 */
internal class BrowserComposeViewport {
    var bounds: Rect? = null
        private set
    var generation = 0L
        private set

    fun update(rect: Rect?) {
        if (bounds != rect) {
            bounds = rect
            generation++
        }
    }
}

internal interface BrowserWindowCapture {
    suspend fun awaitFrame(source: BrowserWindowCaptureSource)
    fun request(source: BrowserWindowCaptureSource, bitmap: Bitmap, onResult: (Int) -> Unit)
}

internal object AndroidBrowserWindowCapture : BrowserWindowCapture {
    override suspend fun awaitFrame(source: BrowserWindowCaptureSource) {
        val observer = source.decor.viewTreeObserver
        if (!observer.isAlive) throw staleBrowserScreenshot()
        var callback: Runnable? = null
        try {
            suspendCancellableCoroutine { continuation ->
                val frame = Runnable { continuation.resume(Unit) }
                callback = frame
                observer.registerFrameCommitCallback(frame)
                source.decor.postInvalidateOnAnimation()
            }
        } finally {
            if (observer.isAlive) callback?.let(observer::unregisterFrameCommitCallback)
        }
    }

    override fun request(source: BrowserWindowCaptureSource, bitmap: Bitmap, onResult: (Int) -> Unit) {
        // PixelCopy 会为窗口的 Surface inset 修改传入的 Rect。
        PixelCopy.request(source.window, Rect(source.rect), bitmap, { onResult(it) }, Handler(Looper.getMainLooper()))
    }
}

/** 页面和窗口查询以及绘制都由主线程调用，窗口复制完成后才转交位图所有权。 */
internal class BrowserScreenshotCapture(
    private val windowCapture: BrowserWindowCapture = AndroidBrowserWindowCapture,
    private val timeoutMillis: Long = 2_000,
) {
    suspend fun capture(
        view: View,
        source: () -> BrowserWindowCaptureSource?,
        requireCurrent: () -> Unit,
    ): BrowserScreenshot {
        fun verifyCurrent() {
            try {
                requireCurrent()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                throw staleBrowserScreenshot().apply { initCause(failure) }
            }
        }

        verifyCurrent()
        val shown = source()
        if (shown == null) {
            val size = screenshotSize(view.width, view.height)
            val bitmap = size.bitmap()
            try {
                val canvas = Canvas(bitmap)
                canvas.scale(size.scale, size.scale)
                view.draw(canvas)
                val png = encode(bitmap)
                verifyCurrent()
                return BrowserScreenshot(png, BrowserScreenshotMode.SOFTWARE)
            } finally { bitmap.recycle() }
        }

        fun requireSameHost(): BrowserWindowCaptureSource {
            verifyCurrent()
            val next = source() ?: throw staleBrowserScreenshot()
            if (next.window !== shown.window || next.decor !== shown.decor ||
                next.token != shown.token || next.generation != shown.generation
            ) throw staleBrowserScreenshot()
            return next
        }

        var captured: Bitmap? = null
        try {
            val copied = withTimeoutOrNull(timeoutMillis) {
                var current: BrowserWindowCaptureSource = shown
                var retriedNoData = false
                while (captured == null) {
                    windowCapture.awaitFrame(current)
                    val afterFrame = requireSameHost()
                    if (afterFrame != current) {
                        current = afterFrame
                        continue
                    }

                    val frame = try {
                        copy(current)
                    } catch (failure: BrowserActionException) {
                        requireSameHost()
                        throw failure
                    }
                    captured = frame
                    val afterCopy = requireSameHost()
                    if (frame == null) {
                        // 几何变化引起的重试也沿用同一次 NO_DATA 重试额度。
                        if (retriedNoData) {
                            throw BrowserActionException("SCREENSHOT_FAILED", "窗口尚无可复制画面，请稍后重试。")
                        }
                        retriedNoData = true
                    } else if (afterCopy != current) {
                        frame.recycle()
                        captured = null
                    }
                    current = afterCopy
                }
                true
            }
            if (copied == null) throw BrowserActionException("SCREENSHOT_FAILED", "等待浏览器窗口画面超时，请稍后重试。")
            val png = encode(checkNotNull(captured))
            // 帧已通过复制时的几何校验，编码完成后仅确认来源仍有效。
            requireSameHost()
            return BrowserScreenshot(png, BrowserScreenshotMode.WINDOW)
        } finally { captured?.recycle() }
    }

    private suspend fun copy(source: BrowserWindowCaptureSource): Bitmap? =
        suspendCancellableCoroutine { continuation ->
            val bitmap = screenshotSize(source.rect.width(), source.rect.height()).bitmap()
            try {
                windowCapture.request(source, bitmap) { status ->
                    when (status) {
                        PixelCopy.SUCCESS -> continuation.resume(bitmap) { _, rejected, _ -> rejected?.recycle() }
                        PixelCopy.ERROR_SOURCE_NO_DATA -> {
                            bitmap.recycle()
                            continuation.resume(null)
                        }
                        else -> {
                            bitmap.recycle()
                            continuation.resumeWithException(BrowserActionException("SCREENSHOT_FAILED", "无法复制浏览器窗口画面（错误码 $status）。"))
                        }
                    }
                }
            } catch (_: IllegalArgumentException) {
                bitmap.recycle()
                continuation.resumeWithException(staleBrowserScreenshot())
            }
            // 取消或超时后仍由 PixelCopy 回调释放位图，避免系统写入已回收内存。
        }

    private suspend fun encode(bitmap: Bitmap): ByteArray = withContext(Dispatchers.IO) {
        ByteArrayOutputStream().use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw BrowserActionException("SCREENSHOT_FAILED", "PNG 编码失败。")
            }
            output.toByteArray()
        }
    }
}

internal fun browserActivity(context: Context): Activity? {
    val visited = Collections.newSetFromMap(IdentityHashMap<Context, Boolean>())
    var current: Context? = context
    while (current != null && visited.add(current)) {
        if (current is Activity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}

internal fun browserWindowCaptureSource(
    view: View, activity: Activity?, generation: Long, viewport: BrowserComposeViewport? = null,
): BrowserWindowCaptureSource? {
    if (activity == null || activity.isFinishing || activity.isDestroyed ||
        !view.isAttachedToWindow || !view.isShown || !view.hasWindowFocus() ||
        !view.isHardwareAccelerated || view.windowVisibility != View.VISIBLE
    ) return null
    val window = activity.window ?: return null
    val decor = window.peekDecorView() ?: return null
    val token = view.windowToken ?: return null
    if (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 ||
        !decor.isAttachedToWindow || decor !== view.rootView || token != decor.windowToken
    ) return null

    var ancestor: View? = view
    while (ancestor != null) {
        if (ancestor.alpha != 1f || !ancestor.matrix.isIdentity) return null
        ancestor = ancestor.parent as? View
    }
    val visible = Rect()
    if (!view.getGlobalVisibleRect(visible)) return null
    val viewLocation = IntArray(2).also(view::getLocationInWindow)
    val rootLocation = IntArray(2).also(decor::getLocationInWindow)
    val bounds = Rect(0, 0, decor.width, decor.height)
    val rect = clipBrowserScreenshot(viewLocation, view.width, view.height, visible, rootLocation, bounds) ?: return null
    if (viewport != null && !rect.intersect(viewport.bounds ?: return null)) return null
    return BrowserWindowCaptureSource(window, decor, token, generation, rect, viewport?.generation ?: 0)
}

internal fun clipBrowserScreenshot(
    viewLocation: IntArray, width: Int, height: Int, visible: Rect, rootLocation: IntArray, windowBounds: Rect,
): Rect? {
    if (width <= 0 || height <= 0 || visible.isEmpty || windowBounds.isEmpty) return null
    val view = Rect(viewLocation[0], viewLocation[1], viewLocation[0] + width, viewLocation[1] + height)
    return Rect(visible).apply { offset(rootLocation[0], rootLocation[1]) }
        .takeIf { it.intersect(view) && it.intersect(windowBounds) }
}

internal data class BrowserScreenshotSize(val width: Int, val height: Int, val scale: Float) {
    fun bitmap(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
}

internal fun screenshotSize(width: Int, height: Int): BrowserScreenshotSize {
    if (width <= 0 || height <= 0) throw BrowserActionException("SCREENSHOT_FAILED", "页面可见区域尺寸为空。")
    val scale = minOf(1f, 2048f / maxOf(width, height))
    return BrowserScreenshotSize((width * scale).toInt().coerceIn(1, 2048), (height * scale).toInt().coerceIn(1, 2048), scale)
}

private fun staleBrowserScreenshot() =
    BrowserActionException("SCREENSHOT_STALE", "浏览器页签或可见区域已变化，请重试截图。")
