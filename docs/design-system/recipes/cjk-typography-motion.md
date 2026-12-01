# 06 · CJK 避头尾三策略排版与物理感转场动效

> 生产锚点：`native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Type.kt`、`Motion.kt`、`scripts/ci/check-text-wrapping.py`

---

## 1. CJK 排版三策略（Android Compose）

Android Compose 未显式指定 `LineBreak` 时会回落至贪心断行，中文极易出现“标点落行首”“首行提前大片留白”或“末行只剩一个孤字”。Infinity Deck 在 [Type.kt](../../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Type.kt) 强制分层：

```kotlin
// 1. 界面短文本（标题、标签、列表、按钮、说明）：默认注入所有 InfinityTypography 角色
val InfinityUiLineBreak = LineBreak(
    strategy = LineBreak.Strategy.HighQuality,
    strictness = LineBreak.Strictness.Strict, // 严禁 。！？；、” ） 等标点落行首
    wordBreak = LineBreak.WordBreak.Default,
)

// 2. 长文阅读（聊天回复、Markdown、知识库文档）：段落级均衡换行
val InfinityReadingLineBreak = LineBreak.Paragraph

// 3. 输入框编辑态：Simple 策略防止输入单字触发整段重排闪烁
val InfinityInputLineBreak = LineBreak.Simple

fun TextStyle.forReading(): TextStyle = copy(lineBreak = InfinityReadingLineBreak)
fun TextStyle.forInput(): TextStyle = copy(lineBreak = InfinityInputLineBreak)
```

### 末字防孤与标识符可控断点

```kotlin
// 1) 绑定“数字 + 单位”为不换行空格 (\u00A0)，并在句尾最后两汉字间插词连接符 (\u2060)
val displayHint = rawHint.keepCjkTailTogether()

// 2) 文件路径、URL、模型 ID：仅在 / 及 - _ . : ? & = @ 后紧跟字母处插零宽空格 (\u200B)，不拆版本号 3.1
val displayPath = rawPath.breakableIdentifier()

// 注意：两者均为纯视觉显示变换，严禁用于字符串比较、持久化或剪贴板复制。
```

### Web CSS 对应写法

```css
.cjk-heading {
  text-wrap: balance;       /* 标题均衡折行，减少单字孤行 */
  line-break: strict;       /* 严格遵守 CJK 避头尾规则 */
}
.cjk-body {
  text-wrap: pretty;        /* 正文优化末行孤字 */
  line-break: strict;
  overflow-wrap: anywhere;
}
.tabular-digits {
  font-variant-numeric: tabular-nums; /* 等宽表格数字，对齐 Android fontFeatureSettings = "tnum" */
}
```

---

## 2. 页面视差推入与面板共享轴动效（Android Compose）

核心参数（[Motion.kt](../../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Motion.kt)）：
- **视差推入（`NavHost` 页面层级）**：前进 `360ms` / 返回 `300ms`，缓动 `PageSlideEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)`（快起长尾无回弹）；下层页面左移 `-25%` 并压暗（深色 `30%` / 浅色 `12%`），上层左缘带 `16dp` 软边阴影（深色 `36%` / 浅色 `14%`）。
- **共享 X 轴（面板/弹层内子目录切换）**：总时长 `300ms`，滑动 `1/10` 容器宽（约 `30–40dp`），旧内容前 `90ms` 淡出，新内容延迟 `90ms` 后 `210ms` 淡入。
- **局部显隐（状态条/展开区）**：始终成对提供进入与退出过渡，并遵循系统“移除动画”设置：

```kotlin
AnimatedVisibility(
    visible = visible,
    enter = expandVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
        fadeIn(tween(InfinityMotion.DurationShort)),
    exit = shrinkVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedAccelerate)) +
        fadeOut(tween(InfinityMotion.DurationFadeOut)),
) {
    content()
}
```
