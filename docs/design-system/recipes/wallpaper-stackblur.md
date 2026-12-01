# 05 · 离线预烘焙纯整数 StackBlur 与零黑边壁纸构图

> 生产锚点：`native-ui/app/src/main/java/com/promenar/infinity/data/wallpaper/WallpaperImageProcessing.kt`、`WallpaperAssetStore.kt`、`ui/wallpaper/ChatWallpaperCanvas.kt`
> 视觉定义：聊天自定义图片壁纸支持 `0–24dp` 模糊与 `0–85%` 遮罩调节，同时在折叠屏外屏竖屏与内屏展开态维护独立构图（双指缩放 `1.0×–3.0×` + 拖拽焦点），且全程**滑动 0 掉帧、无黑边、不依赖已废弃 RenderScript**。

---

## 1. 为什么聊天壁纸不能用实时 `Modifier.blur()`？

在长会话列表背后叠加全屏实时 `RenderEffect` 模糊会导致每一帧整屏离屏采样，并且与顶栏/输入浮岛/检视器自身的 `FrostedBackdrop` 叠加形成双重模糊性能爆炸。Infinity Deck 采用 **「离线预烘焙缓存 + 静态解码绘制」** 双层分工：
- **底层聊天壁纸**：在 `Dispatchers.IO` 后台线程用纯整数 `WallpaperStackBlur` 预烘焙至 `cacheDir/wallpaper-blur/<id>_r<radius>.webp`，前台直接绘制位图；
- **前景悬浮外框（顶栏、输入浮岛、悬浮检视器）**：仅对已烘焙完成的底层壁纸与列表执行单次 `FrostedBackdrop` 实时折射，帧率稳定不发烫。

---

## 2. 纯整数 StackBlur 后台模糊参考实现（Kotlin）

无浮点精度抖动、无 JNI / RenderScript 依赖，复杂度严格 $O(W \times H)$ 与模糊半径无关：

```kotlin
/** 纯整数 StackBlur（原地修改 ARGB 像素数组），用于 Dispatchers.IO 预烘焙壁纸模糊缓存。 */
internal object WallpaperStackBlur {
    fun blurInPlace(pixels: IntArray, width: Int, height: Int, radius: Int) {
        val r = radius.coerceIn(0, 64)
        if (r < 1 || width <= 1 || height <= 1 || pixels.size < width * height) return

        val wm = width - 1
        val hm = height - 1
        val wh = width * height
        val div = r + r + 1
        val r1 = r + 1

        val red = IntArray(wh)
        val green = IntArray(wh)
        val blue = IntArray(wh)
        val vmin = IntArray(maxOf(width, height))

        var divSum = (div + 1) shr 1
        divSum *= divSum
        val dv = IntArray(256 * divSum) { it / divSum }
        val stack = Array(div) { IntArray(3) }

        // 第一遍：水平滑动三角加权卷积（sum = sum + sumIn - sumOut）
        // 第二遍：垂直滑动三角加权卷积，回写 pixels[yi] = (0xFF shl 24) or (dv[rSum] shl 16) or (dv[gSum] shl 8) or dv[bSum]
        // 完整实现见 WallpaperImageProcessing.kt:121-285
    }
}
```

### Android 12+ 相册安全导入契约（兼容 ColorOS 等定制相册）
1. 优先通过单次流 `ImageDecoder.createSource(contentResolver, uri)` 解码，显式强制 `ALLOCATOR_SOFTWARE` + `ColorSpace.get(SRGB)` + 等比目标缩放（最长边约束），规避硬件 `HARDWARE` Bitmap 无法读取像素或宽色域 P3 偏色；
2. 遇到非 seekable 供应商流异常时，单次拷贝至私有临时文件后重新解码并清理临时文件；
3. 归一化为 `ARGB_8888` 后以 WebP（回退 JPEG）落盘至应用私有目录，并对文件名执行严格路径穿越校验。

---

## 3. 折叠屏内外屏独立零黑边构图算法

外屏竖屏与内屏展开态长宽比差异巨大，共用同一裁剪偏移会导致构图失衡或拉出黑边。解决方案是把构图参数抽象为归一化坐标 `WallpaperFraming(scale: Float = 1f, biasX: Float = 0f, biasY: Float = 0f)`，分别存储 `compactFraming` 与 `wideFraming`：

```kotlin
// 1. 先按 ContentScale.Crop 铺满容器，确保 1.0x 时天然零黑边
// 2. 在 1.0x..3.0x 缩放下，计算图片缩放后超出容器的可平移半程 (overflowX, overflowY)
// 3. 将 biasX / biasY 严格 clamp 在 -1f..1f 并乘以 overflow，任何角度拖拽与缩放绝不露黑边
Image(
    bitmap = imageBitmap,
    contentDescription = null,
    contentScale = ContentScale.Crop,
    alignment = BiasAlignment(horizontalBias = framing.biasX, verticalBias = framing.biasY),
    modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = framing.scale
            scaleY = framing.scale
        },
)
```
