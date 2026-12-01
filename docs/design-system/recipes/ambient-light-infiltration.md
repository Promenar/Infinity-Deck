# 02 · 窗口级厚玻璃环境光浸润（Ambient Glass Light Infiltration）

> 生产锚点：`native-ui/app/src/main/java/com/promenar/infinity/ui/common/AmbientLightField.kt`
> 视觉定义：当输入浮岛处于生成态发光时，邻近 `235dp` 物理距离内的毛玻璃外框（检视器、抽屉、浮条）朝向光源的切面边缘产生真实厚玻璃光学耦合：次表面磨砂漫射 + 受光区微颗粒散射 + 双层切面全内反射亮边。

---

## 1. 物理耦合模型与参数

| 参数 | 数值 / 公式 | 设计意图 |
| :--- | :--- | :--- |
| 最大物理受光距离 `AmbientLightMaxReach` | `235dp` | 超出即严格归零并跳过全部绘制与逐帧状态订阅（例如底端浮岛发光时不唤醒顶端顶栏） |
| 距离衰减曲线 | `falloff = (1 - dist / maxReach)^1.55` | 贴合时 `1.0`，近距平滑衰减，边界无硬断层 |
| 最低可见能量阈值 | `0.004f` | 低于阈值直接短路退出，零无效 GPU 提交 |
| 布局抖动滤波 `BoundsEpsilonPx` | `1px` | 过滤滚动/动画亚像素抖动，避免无意义重绘 |
| 三层光学叠加 | ① 椭圆各向异性次表面漫射（深 `114dp` × 展 `240dp`）<br>② 受光区 64×64 预烘焙磨砂微颗粒散射（`ComposeShader`）<br>③ 双层厚玻璃切面全内反射（外缘 `2dp` 主亮边 + 内偏 `3.5dp` `3dp` 厚度反射线，展宽 `185dp`） | 模拟真实光学玻璃切面折射与边缘导光，而非平铺荧光色块 |

---

## 2. Android Jetpack Compose 参考架构

### 2.1 窗口级光场栈与零分配采样器

```kotlin
class AmbientLightSample {
    var color: Color = Color.Transparent
    var energy: Float = 0f
    fun clear() { color = Color.Transparent; energy = 0f }
}

@Stable
interface AmbientLightEmitter {
    fun isActive(): Boolean
    fun sampleInto(out: AmbientLightSample)
}

@Stable
class AmbientLightField {
    private val emitterStack = mutableListOf<AmbientLightEmitter>()
    private val boundsByEmitter = mutableMapOf<AmbientLightEmitter, Rect>()

    var activeEmitter: AmbientLightEmitter? by mutableStateOf(null)
        private set
    var sourceBoundsInRoot: Rect by mutableStateOf(Rect.Zero)
        private set

    fun registerEmitter(emitter: AmbientLightEmitter) {
        emitterStack.removeAll { it === emitter }
        emitterStack.add(emitter)
        syncActiveEmitter()
    }
    // unregisterEmitter / updateSourceBounds 维护后进先出栈（支持子会话压栈/弹出）
}

val LocalAmbientLightField = staticCompositionLocalOf { AmbientLightField() }
```

### 2.2 接收端独立绘制层（零模糊重录、零重组）

关键架构在于将 `Modifier.ambientGlassInfiltration()` 放在 `FrostedBackdrop` **上层的独立 `Spacer`**，这样逐帧光强变化只重绘这层轻量化 2D Canvas，**绝对不会触发底层 `FrostedBackdrop` 的 `GraphicsLayer` 重新模糊**！

```kotlin
Box(modifier.clearAndSetSemantics {}) {
    // 第 1 层：底层实时模糊（仅背景滚动或重绘时重录）
    FrostedBackdrop(source = source, tint = material.frostedTint, modifier = Modifier.matchParentSize())

    // 第 2 层：厚玻璃环境光浸润（仅光源活跃且处于 235dp 内时按需绘制）
    Spacer(Modifier.matchParentSize().ambientGlassInfiltration(cornerRadius = cornerRadius))

    // 第 3 层：静态 1dp 顶缘镜面高光与边界线（drawWithCache 缓存）
    Spacer(Modifier.matchParentSize().drawWithCache { /* topHighlight & edgeDivider */ })
}
```

### 2.3 三级快速短路守卫（实现零空闲开销）

```kotlin
// 在 drawWithCache -> onDrawBehind 内部：
if (!effectiveEnabled) return@onDrawBehind
val emitter = field.activeEmitter ?: return@onDrawBehind
val sourceBounds = field.sourceBoundsInRoot
val selfBounds = selfBoundsState.value
if (sourceBounds.isEmpty || selfBounds.isEmpty) return@onDrawBehind

// 1) 先算空间几何衰减：超出 235dp 直接返回，根本不读取 emitter 的逐帧动画状态！
val coupling = solveAmbientGlassCoupling(sourceBounds, selfBounds, maxReachPx)
    ?: return@onDrawBehind

// 2) 再检查光源是否处于发光态
if (!emitter.isActive()) return@onDrawBehind

// 3) 零分配采样 + 能量阈值短路
sample.clear()
emitter.sampleInto(sample)
val effectiveEnergy = sample.energy * coupling.falloff
if (effectiveEnergy < AmbientMinVisibleEnergy) return@onDrawBehind

// 4) 使用缓存的 RadialGradient / BitmapShader(微颗粒) / LinearGradient 复写 Matrix 变换绘制三层光学层
```

---

## 3. Web CSS 近似等效方案

Web 侧可用伪元素 + CSS 变量动态更新受光点位置（`--light-x` / `--light-y` / `--light-energy`）实现轻量化切面泛光：

```css
.frosted-glass-receiver {
  position: relative;
  overflow: hidden;
}
.frosted-glass-receiver::after {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: var(--light-energy, 0);
  background: radial-gradient(
    240px 114px at var(--light-x, 50%) var(--light-y, 100%),
    color-mix(in srgb, var(--accent) 46%, transparent) 0%,
    color-mix(in srgb, var(--accent) 14%, transparent) 55%,
    transparent 100%
  );
  transition: opacity 180ms ease;
}
```
