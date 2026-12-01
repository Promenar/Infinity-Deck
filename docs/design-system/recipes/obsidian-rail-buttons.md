# 04 · 方案 C 零实时模糊光轨胶囊、顶缘高光与通知微光

> 生产锚点：`native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt`、`FrostedBackdrop.kt`、`InfinityNoticeHost.kt`、`website/src/styles/global.css`
> 视觉定义：以**零实时模糊**的黑曜石深底 + 垂直微渐变 + `1dp` 发光主色轨边 + `obsidianTopGlint` 顶缘镜面高光 + `graphicsLayer` 按压缩放，替代原生 MD3 扁平实心按钮，彻底规避与毛玻璃外框嵌套的 GPU 二次离屏合成开销。

---

## 1. 方案 C 按钮核心机理与色阶表（暗色模式）

| 变体 | 顶部渐变色 (`topFill`) | 底部渐变色 (`bottomFill`) | 外框轨边 | 顶缘高光 (`obsidianTopGlint`) | 文字/图标色 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `Primary` | `lerp(#191C26, accent, 0.36)` | `lerp(#0A0B0F, accent, 0.22)` | `1.0dp accent @ 84%` | `0.85dp lerp(accent, #FFF, 0.42) @ 72%` | `lerp(accent, #FFF, 0.54)` |
| `AccentSurface` | `lerp(#191C26, accent, 0.16)`（透膜态 `accent @ 16%`） | `lerp(#0A0B0F, accent, 0.09)`（透膜态 `accent @ 9%`） | `0.8dp accent @ 42%` | `0.75dp accent @ 38%` | `lerp(accent, #FFF, 0.22)` |
| `Surface` | `#13151C`（透膜态 `#FFF @ 10%`） | `#0A0B0F`（透膜态 `#FFF @ 4.5%`） | `0.8dp #FFF @ 16%` | `0.75dp #FFF @ 20%` | `onSurface` |
| `Outline` | 透明 | 透明 | `0.8dp #FFF @ 22%`（或 `accent @ 48%`） | `0.75dp #FFF @ 12%` | `onSurface` / `accent` |
| `Subtle` | `#FFF @ 5%` | `#FFF @ 3%` | `0.55dp #FFF @ 10%` | 无 | `onSurface @ 88%` |
| `Destructive` | `lerp(#191C26, error, 0.34)` | `lerp(#0A0B0F, error, 0.20)` | `1.0dp error @ 82%` | `0.85dp lerp(error, #FFF, 0.30) @ 65%` | `lerp(error, #FFF, 0.42)` |
| `DestructiveSurface` | `lerp(#191C26, error, 0.13)` | `lerp(#0A0B0F, error, 0.08)` | `0.8dp error @ 40%` | `0.75dp error @ 28%` | `error` |

---

## 2. Android Jetpack Compose 参考实现

### 2.1 `obsidianTopGlint` 顶缘镜面渐变高光

沿圆角容器顶缘内缩 `cornerRadius * 0.45f` 绘制水平渐隐细光（`0% 透明 → 18% 高光 → 82% 高光 → 100% 透明`），在浅色或透明入参下直接返回 `this` 保持零开销：

```kotlin
internal fun Modifier.obsidianTopGlint(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp = 0.75.dp,
): Modifier = if (color.alpha <= 0f) this else drawWithCache {
    val inset = cornerRadius.toPx() * 0.45f
    val stroke = strokeWidth.toPx()
    val brush = Brush.horizontalGradient(
        0f to Color.Transparent,
        0.18f to color,
        0.82f to color,
        1f to Color.Transparent,
    )
    onDrawWithContent {
        drawContent()
        drawLine(
            brush = brush,
            start = Offset(inset, stroke / 2f),
            end = Offset((size.width - inset).coerceAtLeast(inset), stroke / 2f),
            strokeWidth = stroke,
        )
    }
}
```

### 2.2 零重组按压缩放 + 毛玻璃透膜自适应按钮底壳

```kotlin
val frosted = LocalFrostedChromeMaterial.current?.isFrosted == true
val interactionSource = remember { MutableInteractionSource() }
val pressed by interactionSource.collectIsPressedAsState()
val animationsEnabled = rememberAnimationsEnabled() && !LocalInspectionMode.current

val pressScale by animateFloatAsState(
    targetValue = if (pressed && enabled && animationsEnabled) 0.975f else 1f,
    animationSpec = tween(
        durationMillis = if (pressed) 60 else InfinityMotion.DurationShort,
        easing = InfinityMotion.EmphasizedDecelerate,
    ),
    label = "infinityButtonPressScale",
)

Box(
    modifier = modifier
        .minimumInteractiveComponentSize() // 强制 >= 48dp 无障碍触控热区
        .graphicsLayer { scaleX = pressScale; scaleY = pressScale } // 仅变更图层矩阵，零重组
        .heightIn(min = minHeight)
        .clip(CircleShape)
        .drawWithCache {
            val bgBrush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
            onDrawBehind { drawRect(brush = bgBrush) }
        }
        .obsidianTopGlint(spec.topGlint, cornerRadius = glintCornerRadius, strokeWidth = spec.topGlintWidth)
        .border(spec.borderWidth, spec.borderColor, CircleShape)
        .clickable(
            interactionSource = interactionSource,
            indication = InfinityIndication,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
        .padding(contentPadding),
)
```

### 2.3 顶部悬浮通知胶囊的语义径向微光（防短文案断层写法）

高光与径向微光必须放在独立的 `Box(Modifier.matchParentSize())` 中绘制，确保无论胶囊内容长短均完整铺满、右缘无暗缝：

```kotlin
Box(
    Modifier
        .matchParentSize()
        .drawWithCache {
            val hiPx = 18.dp.toPx().coerceAtMost(size.height)
            val hiBrush = Brush.verticalGradient(0f to topHighlight, 1f to Color.Transparent, startY = 0f, endY = hiPx)
            val center = Offset(26.dp.toPx().coerceAtMost(size.width * 0.25f), size.height / 2f)
            val radius = maxOf(size.height * 2.2f, 110.dp.toPx())
            val glowBrush = Brush.radialGradient(
                0f to accent.copy(alpha = if (dark) 0.20f else 0.11f),
                0.58f to accent.copy(alpha = if (dark) 0.06f else 0.03f),
                1f to Color.Transparent,
                center = center,
                radius = radius,
            )
            onDrawBehind {
                drawRect(brush = glowBrush)
                drawRect(brush = hiBrush, size = Size(size.width, hiPx))
            }
        },
)
```

---

## 3. Web CSS 同源参考实现

```css
.infinity-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-block-size: 42px;
  padding: 0 18px;
  border-radius: 999px;
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  position: relative;
  transition: transform 60ms cubic-bezier(0.05, 0.7, 0.1, 1), border-color 150ms ease, background 150ms ease;
}

.infinity-btn:active {
  transform: scale(0.975);
}

/* 方案 C · 主行动光轨胶囊 */
.infinity-btn--primary {
  background: linear-gradient(180deg, rgba(135, 198, 248, 0.34) 0%, rgba(57, 121, 200, 0.20) 100%), #0a0b0f;
  border: 1px solid rgba(135, 198, 248, 0.84);
  color: #e6f4ff;
  box-shadow: inset 0 1px 0 rgba(215, 238, 255, 0.52);
}

/* 方案 C · 中性黑曜石次按钮 */
.infinity-btn--surface {
  background: linear-gradient(180deg, #13151c 0%, #0a0b0f 100%);
  border: 0.8px solid rgba(255, 255, 255, 0.16);
  color: #e5e1e4;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.20);
}
```
