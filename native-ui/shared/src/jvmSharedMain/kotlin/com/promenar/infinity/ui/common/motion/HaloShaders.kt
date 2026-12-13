package com.promenar.infinity.ui.common.motion

/**
 * 浮岛光晕着色器（AGSL / SkSL 逐字同源）：
 * 以浮岛圆角矩形的外距离衰减，按与光带头部的夹角取一段弧（与描边渐变的 70°–130° 亮段一致），
 * 叠加沿边缘流动的噪声纹理；错误时整圈改为红色并向外多扩散一些。光晕在 44dp 内衰减到 0（绘制范围 64dp），
 * 不会在列表上留下矩形边界。输出为预乘透明度。
 */
internal const val ComposerHaloAgslSource = """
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
    return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y);
}
float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int k = 0; k < 4; k++) { s += a * noise(p); p = p * 2.03 + float2(1.7, 9.2); a *= 0.5; }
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
    // 噪声在圆周上取样，角度回绕处没有接缝。
    float2 ring = float2(cos(an - time * 0.23), sin(an - time * 0.23)) * 1.6;
    float tx = fbm(ring + float2(d * 0.06 - time * 0.35, time * 0.11));
    // 在绘制范围之内平滑衰减到 0：长尾在 8 位色深下会留下圆角矩形的色阶轮廓。
    float fade = 1.0 - smoothstep(16.0, 44.0, d);
    float core = exp(-d / 3.5) * 0.55;
    float halo = exp(-d * d / 300.0) * (0.45 + 0.75 * tx);
    float ga = gen * arc * (core + halo * 0.85);
    float gb = gen * 0.07 * exp(-d * d / 200.0);
    float e = err * (exp(-d * d / 500.0) * (0.55 + 0.6 * tx) + 0.35 * exp(-d / 14.0));
    // 弧段颜色随角度渐变；整圈底光用两色中间值，光带头尾相接处不跳色。
    half3 arcCol = mix(colorA.rgb, colorB.rgb, half(smoothstep(70.0, 130.0, deg)));
    half3 baseCol = mix(colorA.rgb, colorB.rgb, half(0.5));
    float g = ga + gb;
    half3 col = (arcCol * half(ga) + baseCol * half(gb)) / half(max(g, 0.0001));
    col = mix(col, colorErr.rgb, half(clamp(e / (g + e + 0.001), 0.0, 1.0)));
    float a = clamp((g + e) * fade * mix(1.0, 0.8, lightMode), 0.0, 1.0);
    // 低亮度区加半级抖动，打散色阶。
    a = clamp(a + (hash(coord) - 0.5) / 255.0 * step(0.002, a), 0.0, 1.0);
    return half4(col * half(a), half(a));
}
"""

/**
 * 全 GPU 解析高斯环带光圈着色器（AGSL / SkSL 逐字同源，零离屏 Scratch 表面，视觉 1:1 等价于原掩码模糊）。
 */
internal const val RoundedRingHaloAgslSource = """
uniform float2 boxSize;
uniform float radius;
uniform float halfStroke;
uniform float invS2;
uniform float ringAlpha;
layout(color) uniform half4 colorA;
layout(color) uniform half4 colorB;

float hash(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }

float erfApprox(float x) {
    float s = x < 0.0 ? -1.0 : 1.0;
    float ax = abs(x);
    float t = 1.0 / (1.0 + 0.3275911 * ax);
    float poly = t * (0.254829592 + t * (-0.284496736 + t * (1.421413741 + t * (-1.453152027 + t * 1.061405429))));
    return s * (1.0 - poly * exp(-ax * ax));
}

float roundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 halfSize = boxSize * 0.5;
    float d = roundedBox(coord - halfSize, halfSize, min(radius, min(halfSize.x, halfSize.y)));
    float band = 0.5 * (erfApprox((d + halfStroke) * invS2) - erfApprox((d - halfStroke) * invS2));
    float tGrad = clamp(dot(coord, boxSize) / max(1.0, dot(boxSize, boxSize)), 0.0, 1.0);
    half3 col = mix(colorA.rgb, colorB.rgb, half(tGrad));
    float a = clamp(band * ringAlpha, 0.0, 1.0);
    a = clamp(a + (hash(coord) - 0.5) / 255.0 * step(0.002, a), 0.0, 1.0);
    return half4(col * half(a), half(a));
}
"""
