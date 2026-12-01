# 03 · 浮岛极光环行光晕（AGSL RuntimeShader + 降级管线）

> 生产锚点：`native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIsland.kt`
> 视觉定义：输入浮岛在流式生成时沿圆角矩形外轮廓环行一段 `70°–130°` 主色→第三色柔和光带，并向外散发 `44dp` 内自然归零的 FBM 分形噪声极光晕；报错时全圈平滑过渡为警示红晕。

---

## 1. 平台分层降级策略

| 平台 / 档位 | 实现路径 | 视觉效果 |
| :--- | :--- | :--- |
| **Android 13+（API 33+）`FROSTED`** | `RuntimeShader`（AGSL）外光晕 + `SweepGradient` 贴边流光描边 | 完整 SDF 圆角外距离衰减 + 4 层 FBM 流动噪声 + 8-bit 抖动防色带 |
| **Android 12（API 31–32）** | 自动跳过 `RuntimeShader`，保留 `SweepGradient` 环行描边 | 保持极光环行语义与 60fps 流畅度，零兼容性报错 |
| **`ComposerSurfaceStyle.AMBIENT`（省电档）** | 关闭外光晕（`outerHalo = false`），保留贴边描边与浮岛内部柔和漫色 | 零越界绘制，省电稳定 |
| **`LocalInspectionMode`（静态预览）** | 跳过着色器编译，按静态参数绘制描边 | Compose Preview 稳定快速渲染 |

---

## 2. AGSL 核心着色器源码（Android 13+）

核心亮点：
1. **精确圆角矩形有向距离场（SDF）** `roundedBox`：光晕严格贴合任意宽高与圆角的输入浮岛。
2. **圆周采样无接缝噪声**：`ring = float2(cos(an - time * 0.23), sin(an - time * 0.23)) * 1.6`，彻底消除极坐标 `±π` 处的噪声接缝。
3. **`16dp → 44dp` 平滑归零裁剪**（绘制范围 `64dp`）：杜绝长尾在 8 位色深屏幕上残留矩形边界。
4. **半级屏幕抖动（Dithering）**：`(hash(coord) - 0.5) / 255.0`，彻底消除暗夜纯黑背景上的 8-bit 色阶条纹（Color Banding）。

```glsl
uniform float2 center;
uniform float2 halfSize;
uniform float radius;
uniform float density;
uniform float time;
uniform float gen;
uniform float err;
uniform float head;
uniform float lightMode;
layout(color) uniform half4 colorA;
layout(color) uniform half4 colorB;
layout(color) uniform half4 colorErr;

float hash(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + float2(1.0, 0.0)), f.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x),
        f.y
    );
}

float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int k = 0; k < 4; k++) {
        s += a * noise(p);
        p = p * 2.03 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return s;
}

float roundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 p = (coord - center) / density;
    float d = max(roundedBox(p, halfSize / density, radius / density), 0.0);
    float an = atan(p.x, -p.y);
    float deg = mod(an - head, 6.2831853) * 57.29578;
    float arc = smoothstep(0.0, 70.0, deg) * (1.0 - smoothstep(130.0, 190.0, deg));

    // 圆周采样消除 0°/360° 接缝
    float2 ring = float2(cos(an - time * 0.23), sin(an - time * 0.23)) * 1.6;
    float tx = fbm(ring + float2(d * 0.06 - time * 0.35, time * 0.11));

    // 在 44dp 内彻底归零，杜绝矩形裁剪痕迹
    float fade = 1.0 - smoothstep(16.0, 44.0, d);
    float core = exp(-d / 3.5) * 0.55;
    float halo = exp(-d * d / 300.0) * (0.45 + 0.75 * tx);

    float ga = gen * arc * (core + halo * 0.85);
    float gb = gen * 0.07 * exp(-d * d / 200.0);
    float e = err * (exp(-d * d / 500.0) * (0.55 + 0.6 * tx) + 0.35 * exp(-d / 14.0));

    half3 arcCol = mix(colorA.rgb, colorB.rgb, half(smoothstep(70.0, 130.0, deg)));
    half3 baseCol = mix(colorA.rgb, colorB.rgb, half(0.5));
    float g = ga + gb;
    half3 col = (arcCol * half(ga) + baseCol * half(gb)) / half(max(g, 0.0001));
    col = mix(col, colorErr.rgb, half(clamp(e / (g + e + 0.001), 0.0, 1.0)));

    float a = clamp((g + e) * fade * mix(1.0, 0.8, lightMode), 0.0, 1.0);
    // 半级抖动打散 8-bit 暗部色阶
    a = clamp(a + (hash(coord) - 0.5) / 255.0 * step(0.002, a), 0.0, 1.0);
    return half4(col * half(a), half(a));
}
```

### Compose 侧缓存与调用要点

```kotlin
// 1. 按颜色缓存 RuntimeShader，重组不重新编译
val haloShader = remember(colorA, colorB, errorColor, dark, inspection, outerHalo) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !inspection && outerHalo) {
        RuntimeShader(ComposerHaloAgsl).apply {
            setFloatUniform("lightMode", if (dark) 0f else 1f)
            setColorUniform("colorA", colorA.toArgb())
            setColorUniform("colorB", colorB.toArgb())
            setColorUniform("colorErr", errorColor.toArgb())
        }
    } else null
}

// 2. 光晕画在浮岛边界外，本 Modifier 必须位于 clip() 与 background() 之前
// 3. 绘制矩形外扩 reach = 64.dp，仅在 haloGenerating > 0f || error > 0f 时提交 drawRect
```

---

## 3. Web CSS 轻量近似实现（`@property` 旋转流光边）

```css
@property --aurora-angle {
  syntax: "<angle>";
  initial-value: 0deg;
  inherits: false;
}

.composer-island-aurora {
  position: relative;
  border-radius: 24px;
}

.composer-island-aurora::before {
  content: "";
  position: absolute;
  inset: -1.5px;
  border-radius: inherit;
  padding: 1.5px;
  background: conic-gradient(
    from var(--aurora-angle),
    transparent 0deg,
    var(--accent) 70deg,
    #c5e6ff 130deg,
    transparent 190deg,
    transparent 360deg
  );
  -webkit-mask: linear-gradient(#000 0 0) content-box, linear-gradient(#000 0 0);
  -webkit-mask-composite: xor;
  mask-composite: exclude;
  animation: aurora-spin 6s linear infinite;
  pointer-events: none;
}

@keyframes aurora-spin {
  to { --aurora-angle: 360deg; }
}
```
