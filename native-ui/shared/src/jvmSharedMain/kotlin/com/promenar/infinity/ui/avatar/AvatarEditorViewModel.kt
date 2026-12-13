package com.promenar.infinity.ui.avatar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.promenar.infinity.platform.LegacyImageUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class AvatarEditorOutcome { SAVED, FAILED }

/** 取景状态持久化端口：Android 接 SavedStateHandle 以跨进程重建恢复，桌面端内存空实现即可。 */
internal interface AvatarEditorStatePersistence {
    fun readSource(): LegacyImageUri?
    fun writeSource(source: LegacyImageUri)
    fun readCropState(): FloatArray?
    fun writeCropState(values: FloatArray)
}

internal object NoopAvatarEditorStatePersistence : AvatarEditorStatePersistence {
    override fun readSource(): LegacyImageUri? = null
    override fun writeSource(source: LegacyImageUri) = Unit
    override fun readCropState(): FloatArray? = null
    override fun writeCropState(values: FloatArray) = Unit
}

/** 编辑器状态：源图解码、取景状态与保存。 */
internal class AvatarEditorViewModel(
    private val imageIO: AvatarImagePlatformIO,
    private val persistence: AvatarEditorStatePersistence = NoopAvatarEditorStatePersistence,
) : ViewModel() {

    var image by mutableStateOf<AvatarSourceImage?>(null)
        private set
    var cropState by mutableStateOf(restoreCropState())
        private set
    var saving by mutableStateOf(false)
        private set
    var outcome by mutableStateOf<AvatarEditorOutcome?>(null)
        private set

    private val replaceFailures = Channel<Unit>(Channel.CONFLATED)
    val replaceFailed: Flow<Unit> = replaceFailures.receiveAsFlow()

    private var loadJob: Job? = null
    private var saveJob: Job? = null

    /** 首次进入时解码来源；配置变更后重复调用不会重新解码。 */
    fun start(initialSource: LegacyImageUri) {
        if (image != null || loadJob != null) return
        val source = persistence.readSource() ?: initialSource
        load(source, keepState = true)
    }

    /** “换一张”：解码成功后替换图片并重置取景；失败时保留当前图片。 */
    fun replace(source: LegacyImageUri) {
        load(source, keepState = false)
    }

    fun update(change: (AvatarCropGeometry, AvatarCropState) -> AvatarCropState) {
        val geometry = image?.geometry ?: return
        if (saving) return
        applyCropState(change(geometry, cropState))
    }

    fun save(destination: LegacyImageUri) {
        val current = image ?: return
        if (saving) return
        saving = true
        val state = cropState
        saveJob = viewModelScope.launch {
            val saved = try {
                withContext(Dispatchers.IO) {
                    imageIO.export(current, state, destination)
                }
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            } catch (_: OutOfMemoryError) {
                false
            }
            outcome = if (saved) AvatarEditorOutcome.SAVED else AvatarEditorOutcome.FAILED
        }
    }

    fun cancelActiveJobs() {
        loadJob?.cancel()
        saveJob?.cancel()
    }

    override fun onCleared() {
        cancelActiveJobs()
        super.onCleared()
    }

    private fun load(source: LegacyImageUri, keepState: Boolean) {
        val previous = loadJob
        loadJob = viewModelScope.launch {
            previous?.cancelAndJoin()
            val loaded = try {
                withContext(Dispatchers.IO) {
                    imageIO.load(source)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            } catch (_: OutOfMemoryError) {
                null
            }
            when {
                loaded != null -> {
                    persistence.writeSource(source)
                    image = loaded
                    applyCropState(
                        if (keepState) loaded.geometry.clamp(cropState) else loaded.geometry.initialState(),
                    )
                }
                image == null -> outcome = AvatarEditorOutcome.FAILED
                else -> replaceFailures.trySend(Unit)
            }
        }
    }

    private fun applyCropState(state: AvatarCropState) {
        cropState = state
        persistence.writeCropState(
            floatArrayOf(
                state.zoom,
                state.offsetX,
                state.offsetY,
                state.orientation.quarterTurns.toFloat(),
                if (state.orientation.mirrored) 1f else 0f,
            ),
        )
    }

    private fun restoreCropState(): AvatarCropState {
        val saved = persistence.readCropState()?.takeIf { it.size == 5 } ?: return AvatarCropState()
        return AvatarCropState(
            zoom = saved[0],
            offsetX = saved[1],
            offsetY = saved[2],
            orientation = AvatarOrientation.of(saved[3].toInt(), saved[4] != 0f),
        )
    }
}
