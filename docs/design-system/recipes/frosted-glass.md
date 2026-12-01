# 01 · 实时高斯模糊毛玻璃（Frosted Obsidian Glass）

> 生产锚点：`native-ui/app/src/main/java/com/promenar/infinity/ui/common/FrostedBackdrop.kt`、`website/src/styles/global.css`
> 适用范围：顶栏（`TOP_BAR`）、悬浮/壁纸检视器（`FLOATING_INSPECTOR`）、输入浮岛与浮条（`FLOATING_STRIP`）、抽屉（`FLOATING_DRAWER` / `PORTRAIT_DRAWER`）、顶部通知胶囊（`InfinityNoticeCapsule`）。

---

## 1. 设计参数基准

| 参数 | 暗色熏黑玻璃 | 浅色冷白玻璃 | 说明 |
| :--- | :--- | :--- | :--- |
| 高斯模糊半径 | `20dp`（Web `18–20px`） | `20dp`（Web `18–20px`） | `Shader.TileMode.CLAMP` |
| 饱和度补偿 | `1.4×`（`ColorMatrix.setSaturation(1.4f)`） | `1.4×` | 防止模糊后彩度发灰、丧失层次 |
| 遮罩基底色 | `#050508`（`InfinityObsidianGlassTint`） | `#FFFFFF`（`InfinityPureWhite`） | 暗色略带冷蓝黑，避免纯灰脏感 |
| 遮罩不透明度 | 顶栏 `0.76` · 浮岛/检视器 `0.78` · 抽屉 `0.82–0.84` · 通知 `0.88` | 顶栏/浮岛/检视器 `0.78` · 抽屉 `0.82–0.84` · 通知 `0.90` | 越高层级（抽屉/通知）越凝实，确保文字高可读 |
| 外框细描边 | `1dp #FFFFFF @ 12%` | `1dp outlineVariant @ 45–48%` | 顶栏无四周描边，仅滚动时底缘渐显 `0.75dp` 细线 |
| 顶缘镜面高光 | `1dp #FFFFFF @ 14%` 沿圆角外轮廓向内 `48dp` 竖向衰减 | `1dp #FFFFFF @ 92%` | 仅描外轮廓，**禁止向容器内部铺白雾渐变** |
| 省电/静态降级 | 实底 `#070709`（芯片 `#111217`），零模糊 | 实底 `surfaceContainerLowest`，零模糊 | `ComposerSurfaceStyle.AMBIENT` 或 `LocalInspectionMode` 自动降级 |

---

## 2. Android Jetpack Compose 参考实现（minSdk 31 / Android 12+）

核心思路：**单次背景录制（`BackdropSource`） + 边缘扩采样防发白 + 链式 `RenderEffect`（提饱和 → 高斯模糊）**。

```kotlin
private val FrostedBlurRadius = 20.dp
private const val FrostedSaturation = 1.4f

@Stable
class BackdropSource internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal var version by mutableIntStateOf(0)
    var background: Color = Color.Unspecified
}

@Composable
fun rememberBackdropSource(enabled: Boolean = true): BackdropSource? {
    // 静态预览与环境光省电档返回 null，自动退化为半透或实底
    if (!enabled || LocalInspectionMode.current) return null
    val layer = rememberGraphicsLayer()
    return remember(layer) { BackdropSource(layer) }
}

/** 挂在毛玻璃背后的可滚动正文容器上：先录制进 GraphicsLayer 再原样绘制，零重复绘制开销。 */
fun Modifier.backdropSource(source: BackdropSource?): Modifier =
    if (source == null) this else this
        .onGloballyPositioned { source.origin = it.positionInRoot() }
        .drawWithContent {
            source.layer.record { this@drawWithContent.drawContent() }
            drawLayer(source.layer)
            // 关键：只写不读，阻止内容绘制订阅 version 导致重绘死循环
            Snapshot.withoutReadObservation { source.version++ }
        }

/** 接收端毛玻璃表面：四周多录一圈 blurRadius 防边缘采不到内容发白，最后 clipToBounds 裁回。 */
@Composable
fun FrostedBackdrop(source: BackdropSource?, tint: Color, modifier: Modifier = Modifier) {
    val background = source?.background?.takeOrElse { MaterialTheme.colorScheme.background }
        ?: MaterialTheme.colorScheme.background
    val blurLayer = if (source != null) rememberGraphicsLayer() else null
    val selfOrigin = remember { arrayOf(Offset.Zero) }
    val selfVersion = remember { mutableIntStateOf(0) }

    Spacer(
        modifier
            .clearAndSetSemantics {}
            .clipToBounds() // 必加：裁掉四周多录的采样边，防顶栏下方漏出暗带
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                if (pos != selfOrigin[0]) {
                    selfOrigin[0] = pos
                    selfVersion.intValue++
                }
            }
            .drawWithCache {
                val margin = FrostedBlurRadius.toPx().roundToInt()
                val effect = frostedRenderEffect(FrostedBlurRadius.toPx())
                onDrawBehind {
                    drawRect(background)
                    if (source != null && blurLayer != null) {
                        source.version
                        selfVersion.intValue
                        val dx = source.origin.x - selfOrigin[0].x + margin
                        val dy = source.origin.y - selfOrigin[0].y + margin
                        blurLayer.renderEffect = effect
                        blurLayer.topLeft = IntOffset(-margin, -margin)
                        blurLayer.record(
                            size = IntSize(
                                size.width.roundToInt() + margin * 2,
                                size.height.roundToInt() + margin * 2,
                            ),
                        ) {
                            translate(dx, dy) { drawLayer(source.layer) }
                        }
                        drawLayer(blurLayer)
                    }
                    drawRect(tint)
                }
            },
    )
}

private fun frostedRenderEffect(radiusPx: Float): RenderEffect {
    val saturate = ColorMatrix().apply { setSaturation(FrostedSaturation) }
    return android.graphics.RenderEffect.createChainEffect(
        android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(saturate)),
        android.graphics.RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP),
    ).asComposeRenderEffect()
}
```

### 工程防坑清单
1. **防边缘发白**：模糊核半径为 `20dp`，若不把 `blurLayer` 尺寸上下左右各扩 `margin = 20dp`，控件贴边处采样越界会出现灰白边。扩展录制后必须配合 `Modifier.clipToBounds()` 裁回。
2. **防递归录制崩溃**：毛玻璃容器本身**绝不能**处在被它引用的 `backdropSource` 子树之内；顶栏/浮岛必须与挂有 `backdropSource` 的内容列处于兄弟层级（例如同属一个外层 `Box`）。
3. **子组件零模糊透膜传递**：悬浮毛玻璃容器通过 `CompositionLocalProvider(LocalFrostedChromeMaterial provides material)` 向下广播材质状态，内部按钮与芯片读取后切换半透色（如 `Color.White @ 10%`），绝不叠加第二层 `FrostedBackdrop`。

---

## 3. Web CSS 等价参考实现（Astro / HTML）

```css
/* Infinity Deck 熏黑毛玻璃表面（暗色默认） */
.infinity-frosted-panel {
  position: relative;
  background: rgba(5, 5, 8, 0.78);
  backdrop-filter: blur(20px) saturate(140%);
  -webkit-backdrop-filter: blur(20px) saturate(140%);
  border: 1px solid rgba(255, 255, 255, 0.12);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.14);
}

/* 浅色冷白毛玻璃表面 */
[data-theme="light"] .infinity-frosted-panel {
  background: rgba(255, 255, 255, 0.78);
  backdrop-filter: blur(20px) saturate(135%);
  -webkit-backdrop-filter: blur(20px) saturate(135%);
  border: 1px solid rgba(198, 197, 208, 0.45);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.92);
}

/* 省电 / 降低透明度无障碍自动降级 */
@media (prefers-reduced-transparency: reduce) {
  .infinity-frosted-panel {
    backdrop-filter: none;
    -webkit-backdrop-filter: none;
    background: #070709;
  }
}
```
