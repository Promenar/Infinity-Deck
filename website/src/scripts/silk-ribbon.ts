// 首页 Hero 视觉主角：原生 WebGL2 4-Level RGBA16F HDR 织光丝带引擎
// 自动遵循 prefers-reduced-motion，并在页面不可见或滑出首屏后自动休眠，零第三方运行时依赖。

export function initSilkRibbon(canvasId = 'silk-gl'): void {
  const canvas = document.getElementById(canvasId) as HTMLCanvasElement | null;
  if (!canvas) return;

  const gl = canvas.getContext('webgl2', {
    alpha: false,
    antialias: false,
    depth: false,
    powerPreference: 'high-performance',
  });
  if (!gl) {
    canvas.dataset.fallback = 'true';
    return;
  }

  const hasHalfFloat =
    !!gl.getExtension('EXT_color_buffer_float') || !!gl.getExtension('EXT_color_buffer_half_float');
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  let paused = reduceMotion;
  let autoBreath = !reduceMotion;
  let targetState = 0; // 0 = ∞ 丝带, 1 = Infinity 星光字标
  let stateClock = 0;
  let morphWeight = 0;

  const ptr = { x: 0.5, y: 0.65, sx: 0.5, sy: 0.65, active: 0, curActive: 0 };
  let scrollNorm = 0;
  let smoothScroll = 0;
  let simTime = reduceMotion ? 2.4 : 0.0;
  let rafId = 0;

  const ripples = [
    { x: 0.5, y: 0.66, t0: -99, amp: 0 },
    { x: 0.5, y: 0.66, t0: -99, amp: 0 },
  ];
  let ripCur = 0;
  function triggerSurge(nx: number, ny: number, amp: number, tNow: number) {
    ripples[ripCur] = { x: nx, y: ny, t0: tNow, amp };
    ripCur = (ripCur + 1) % 2;
  }

  let seed = 884213;
  const rand = () => {
    seed = (seed * 1664525 + 1013904223) >>> 0;
    return seed / 4294967296;
  };

  function compile(type: number, src: string): WebGLShader {
    const s = gl!.createShader(type)!;
    gl!.shaderSource(s, src);
    gl!.compileShader(s);
    if (!gl!.getShaderParameter(s, gl!.COMPILE_STATUS)) {
      throw new Error(gl!.getShaderInfoLog(s) || 'Shader compile error');
    }
    return s;
  }
  function link(vs: string, fs: string): WebGLProgram {
    const p = gl!.createProgram()!;
    gl!.attachShader(p, compile(gl!.VERTEX_SHADER, vs));
    gl!.attachShader(p, compile(gl!.FRAGMENT_SHADER, fs));
    gl!.linkProgram(p);
    if (!gl!.getProgramParameter(p, gl!.LINK_STATUS)) {
      throw new Error(gl!.getProgramInfoLog(p) || 'Program link error');
    }
    return p;
  }

  const SILK_MATH_GLSL = `#version 300 es
    precision highp float;
    const float PI = 3.14159265359;
    const float TAU = 6.28318530718;

    uniform vec2 uRes;
    uniform float uTime;
    uniform vec2 uMouse;
    uniform float uMouseActive;
    uniform vec2 uTilt;
    uniform float uScroll;
    uniform float uMorph;
    uniform float uSurge;
    uniform vec4 uRipples[2];
    uniform float uDpr;

    vec3 evalSilkPoint(float u, float v, float t, out vec3 silkNormal, out float edgeBias) {
      float su = sin(u), cu = cos(u);
      float a = 1.66, b = 1.52, c = 0.27;
      float tx = a * cu;
      float ty = b * (cu * cu - su * su);
      float tl = max(0.0001, length(vec2(tx, ty)));
      vec2 txy = vec2(tx, ty) / tl;

      float wing = smoothstep(0.0, 1.35, abs(a * su));
      float hw = mix(0.325, 0.375, wing);

      float sa = sin(u * 0.5), ca = cos(u * 0.5);
      vec3 across = vec3(-sa * txy.y, sa * txy.x, ca);
      vec3 center = vec3(a * su, b * su * cu, c * cu);

      vec3 tang3 = normalize(vec3(tx, ty, -c * su));
      silkNormal = normalize(cross(tang3, across));

      float flutter = sin(1.5 * u - t * 0.95) * 0.014 * cos(v * PI * 0.5);
      vec3 pos = center + across * (v * hw) + silkNormal * flutter;

      if (uMouseActive > 0.01) {
        float aspect = uRes.x / max(uRes.y, 1.0);
        vec2 mw = (uMouse - vec2(0.5, 0.65)) * vec2(2.8 * aspect, 2.8);
        float md = length(vec2(pos.x, pos.z) - mw);
        float breeze = exp(-md * md * 2.6) * uMouseActive;
        pos.z += sin(md * 9.0 - t * 3.8) * 0.052 * breeze;
      }

      edgeBias = abs(v);
      return pos;
    }

    vec3 applyRibbonCamera(vec3 p, float t) {
      float yaw = 0.21 * sin(t * 0.28) + uTilt.x;
      float pitch = 0.78 + 0.045 * cos(t * 0.23) + uTilt.y;
      float cy = cos(yaw), sy = sin(yaw);
      float x1 = p.x * cy - p.y * sy;
      float y1 = p.x * sy + p.y * cy;
      float cp = cos(pitch), sp = sin(pitch);
      float up = p.z * cp + y1 * sp;
      float depth = p.z * sp - y1 * cp;
      return vec3(x1, up, depth);
    }

    vec3 applyWordCamera(vec3 p, float t) {
      float yaw = (0.06 * sin(t * 0.35) + uTilt.x * 0.22);
      float pitch = (-uTilt.y * 0.16);
      float cy = cos(yaw), sy = sin(yaw);
      vec3 q = vec3(p.x * cy + p.z * sy, p.y, -p.x * sy + p.z * cy);
      float cp = cos(pitch), sp = sin(pitch);
      return vec3(q.x, q.y * cp - q.z * sp, q.y * sp + q.z * cp);
    }

    vec4 projectView(vec3 p, out float dz, out float persp, out float depth01) {
      float sc = clamp(uScroll, 0.0, 1.35);
      p.xy *= (1.0 + sc * 0.70);
      p.y += sc * 0.56;
      p.z += sc * 2.25;

      float aspect = uRes.x / max(uRes.y, 1.0);
      float camZ = 5.05;
      dz = max(0.45, camZ - p.z);
      float fit = aspect < 0.85 ? (aspect * 0.86) : min(0.92, aspect * 0.62);
      float fov = 2.28;
      persp = (fov * fit) / dz;
      float cyNdc = aspect < 0.85 ? 0.34 : 0.295;
      depth01 = clamp((p.z + 1.05) / 2.10, 0.0, 1.0);
      float ndcZ = clamp((dz - 1.5) / 6.5 * 2.0 - 1.0, -0.98, 0.98);
      return vec4((p.x * persp) / aspect, p.y * persp + cyNdc, ndcZ, 1.0);
    }

    void evalChiaroscuro(float u, float v, float xView, float depth01, float grazing, float t,
                         out float primaryTide, out float echoTide, out vec3 silkCol) {
      float av = abs(v);
      float ph1 = 2.0 * u - t * 1.55;
      float wave1 = pow(0.5 + 0.5 * sin(ph1), 9.0);
      float wave2 = pow(0.5 + 0.5 * sin(ph1 - 0.85 + av * 0.22), 5.0) * 0.42;
      float waveEcho = pow(0.5 + 0.5 * sin(2.0 * u + t * 0.95 + 1.8), 8.0) * 0.36;

      float nexusLight = exp(-xView * xView * 1.55) * smoothstep(0.42, 0.92, depth01) * 0.54;

      float depthCurve = 0.14 + 0.86 * pow(depth01, 1.45);
      float rimBoost = pow(grazing, 2.2) * (0.26 + 0.74 * max(wave1, nexusLight));

      primaryTide = (wave1 * 1.15 + wave2 * 0.55 + nexusLight + rimBoost * 0.72 + uSurge * 0.78) * depthCurve;
      echoTide = waveEcho * (0.28 + 0.72 * depth01);

      float xNorm = clamp(xView / 1.85 * 0.5 + 0.5, 0.0, 1.0);
      vec3 cobalt    = vec3(0.24, 0.56, 1.00);
      vec3 glacier   = vec3(0.56, 0.84, 1.00);
      vec3 amethyst  = vec3(0.70, 0.58, 1.00);
      vec3 champagne = vec3(1.00, 0.76, 0.44);
      vec3 diamond   = vec3(0.96, 0.99, 1.00);

      vec3 baseHue = xNorm < 0.5
        ? mix(cobalt, glacier, xNorm * 2.0)
        : mix(glacier, amethyst, (xNorm - 0.5) * 2.0);

      vec3 c = mix(baseHue * 0.85, glacier, smoothstep(0.18, 0.75, primaryTide));
      c = mix(c, amethyst, clamp(echoTide * 1.15, 0.0, 0.55));
      c = mix(c, champagne, clamp(uSurge * 0.24 * av + rimBoost * echoTide * 0.9, 0.0, 0.36));
      silkCol = mix(c, diamond, clamp(primaryTide * 0.62, 0.0, 0.86));
    }
  `;

  const FULL_TRI_VS = `#version 300 es
    out vec2 vUv;
    void main() {
      vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
      vUv = p;
      gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
    }
  `;

  const BG_FS = `#version 300 es
    precision highp float;
    in vec2 vUv;
    out vec4 fragColor;

    uniform vec2 uRes;
    uniform float uTime;
    uniform vec2 uMouse;
    uniform float uMouseActive;
    uniform float uScroll;
    uniform float uSurge;
    uniform vec4 uRipples[2];

    float hash21(vec2 p) {
      p = fract(p * vec2(234.34, 435.345));
      p += dot(p, p + 34.23);
      return fract(p.x * p.y);
    }
    vec2 hash22(vec2 p) { return vec2(hash21(p), hash21(p + vec2(19.19, 73.73))); }
    float noise(vec2 p) {
      vec2 i = floor(p), f = fract(p), w = f * f * (3.0 - 2.0 * f);
      return mix(
        mix(hash21(i), hash21(i + vec2(1.0, 0.0)), w.x),
        mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), w.x),
        w.y
      );
    }
    float fbm(vec2 p) {
      float v = 0.0, a = 0.5;
      mat2 rot = mat2(0.80, -0.60, 0.60, 0.80);
      for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = rot * p * 2.02 + vec2(11.3, 7.1);
        a *= 0.5;
      }
      return v;
    }
    float silkCaustic(vec2 wp, float t) {
      vec2 q = vec2(fbm(wp + vec2(t * 0.038, -t * 0.025)), fbm(wp + vec2(5.2, 1.3) + vec2(-t * 0.030, t * 0.042)));
      vec2 r = vec2(fbm(wp + 1.85 * q + vec2(1.7, 9.2) + t * 0.048), fbm(wp + 1.85 * q + vec2(8.3, 2.8) - t * 0.042));
      float f = fbm(wp + 1.65 * r);
      return pow(clamp(1.0 - abs(f * 2.0 - 1.0), 0.0, 1.0), 6.5);
    }
    float starLayer(vec2 p, float scale, float density, float t, out float warm) {
      vec2 gp = p * scale;
      vec2 cell = floor(gp);
      vec2 f = fract(gp) - 0.5;
      vec2 rnd = hash22(cell);
      warm = 0.0;
      if (rnd.x > density) return 0.0;
      float d = length(f - (rnd - 0.5) * 0.72);
      float sz = 0.015 + hash21(cell + 7.1) * 0.022;
      float c = exp(-pow(d / sz, 2.0));
      float tw = 0.40 + 0.60 * sin(t * (0.7 + rnd.y * 2.2) + rnd.x * 55.0);
      warm = step(0.88, hash21(cell + 13.7));
      return c * tw;
    }

    void main() {
      float aspect = uRes.x / max(uRes.y, 1.0);
      vec2 p = (vUv - 0.5) * vec2(aspect, 1.0);
      vec2 mp = (uMouse - 0.5) * vec2(aspect, 1.0);

      vec2 refOff = vec2(0.0);
      float ripGlow = 0.0;
      for (int i = 0; i < 2; i++) {
        float age = uRipples[i].z, amp = uRipples[i].w;
        if (age > 0.0 && age < 3.4 && amp > 0.001) {
          vec2 dv = p - (uRipples[i].xy - 0.5) * vec2(aspect, 1.0);
          float dist = length(dv) + 0.0001;
          float front = age * 0.70;
          float env = exp(-pow((dist - front) * 8.5, 2.0)) * exp(-age * 1.05) * smoothstep(0.0, 0.05, age) * amp;
          refOff += (dv / dist) * sin((dist - front) * 24.0) * env * 0.036;
          ripGlow += env;
        }
      }

      float mDist = length(p - mp);
      float mSheen = exp(-mDist * mDist * 7.5) * uMouseActive;
      vec2 qPos = p + refOff;

      float cy2 = (aspect < 0.85 ? 0.67 : 0.648) + uScroll * 0.24;
      vec2 np2 = (vec2(0.5, cy2) - 0.5) * vec2(aspect, 1.0);
      vec2 dp = (p - np2) * vec2(0.66, 1.24);
      float heroAura = exp(-dot(dp, dp) * 2.75) * smoothstep(1.10, 0.0, uScroll);
      vec2 vp = (vUv - 0.5) * vec2(1.92, 1.98);
      float edgeVignette = smoothstep(1.06, 0.30, length(vp));

      vec2 wp = qPos * 1.95 + vec2(0.0, -uScroll * 0.26);
      float c1 = silkCaustic(wp + vec2(0.004, 0.0), uTime);
      float c2 = silkCaustic(wp - vec2(0.004, 0.0), uTime);

      float scrollCalm = mix(1.0, 0.25, smoothstep(0.35, 1.05, uScroll));
      float causticVis = (pow(heroAura, 1.15) * (0.48 + 0.42 * uSurge) + mSheen * 0.24 + ripGlow * 0.95) * edgeVignette * scrollCalm;

      vec3 col = vec3(c1 * 0.34, (c1 + c2) * 0.35, c2 * 1.02) * causticVis * 0.36;
      vec3 studioPool = vec3(0.022, 0.048, 0.122) * heroAura * (0.72 + 0.48 * uSurge);
      vec3 rippleCol = vec3(0.54, 0.82, 1.0) * ripGlow * 0.22;

      float w1, w2;
      float s1 = starLayer(qPos + vec2(0.0, -uScroll * 0.08), 16.0, 0.18, uTime, w1) * 0.34;
      float s2 = starLayer(qPos + vec2(4.7, -uScroll * 0.16), 29.0, 0.15, uTime, w2) * 0.20;
      vec3 starCol1 = mix(vec3(0.76, 0.87, 1.0), vec3(1.0, 0.84, 0.62), w1) * s1;
      vec3 starCol2 = mix(vec3(0.68, 0.80, 1.0), vec3(0.95, 0.78, 0.56), w2) * s2;
      vec3 distantStars = (starCol1 + starCol2) * (1.0 - heroAura * 0.35);

      col += studioPool + rippleCol + distantStars;
      fragColor = vec4(max(col, 0.0), 1.0);
    }
  `;

  const VEIL_VS = `${SILK_MATH_GLSL}
    layout(location = 0) in vec2 aUV;
    out vec2 vUV; out float vDepth; out float vGrazing; out float vPTide; out float vETide; out float vVis; out vec3 vSilkCol;
    void main() {
      vec3 nSilk; float edgeB;
      vec3 posObj = evalSilkPoint(aUV.x, aUV.y, uTime, nSilk, edgeB);
      vec3 posW = applyRibbonCamera(posObj, uTime);
      vec3 nW = normalize(applyRibbonCamera(nSilk, uTime));
      float dz, persp, depth01;
      gl_Position = projectView(posW, dz, persp, depth01);
      vec3 viewDir = normalize(vec3(0.0, 0.0, 4.95) - posW);
      float grazing = 1.0 - abs(dot(nW, viewDir));
      float pTide, eTide; vec3 sCol;
      evalChiaroscuro(aUV.x, aUV.y, posW.x, depth01, grazing, uTime, pTide, eTide, sCol);
      vUV = aUV; vDepth = depth01; vGrazing = grazing; vPTide = pTide; vETide = eTide; vSilkCol = sCol;
      vVis = (1.0 - smoothstep(0.0, 0.82, uMorph)) * (1.0 - smoothstep(0.18, 0.95, uScroll));
    }
  `;
  const VEIL_FS = `#version 300 es
    precision highp float;
    in vec2 vUV; in float vDepth; in float vGrazing; in float vPTide; in float vETide; in float vVis; in vec3 vSilkCol;
    out vec4 fragColor;
    void main() {
      if (vVis < 0.005) discard;
      float av = abs(vUV.y);
      float microWeave = 0.78 + 0.22 * cos(vUV.y * 26.0 * 3.14159265);
      float selvage = pow(smoothstep(0.76, 0.995, av), 2.4);
      float bodyFeather = smoothstep(1.0, 0.86, av);
      float opacity = clamp((0.36 + 0.34 * vDepth) * bodyFeather + selvage * 0.45, 0.0, 0.88) * vVis;
      float sheenPower = (0.04 + vPTide * 0.34 + vETide * 0.14) * microWeave;
      float edgePower = selvage * (0.14 + vPTide * 0.95 + pow(vGrazing, 1.8) * 0.35);
      vec3 col = vSilkCol * (sheenPower * (0.45 + 0.85 * pow(vGrazing, 1.9)) + edgePower);
      fragColor = vec4(col, opacity);
    }
  `;

  const THREAD_VS = `${SILK_MATH_GLSL}
    layout(location = 0) in vec4 aTh;
    out float vSide; out vec3 vCol; out float vAlpha;
    void main() {
      float u = aTh.x, v = aTh.y, side = aTh.z, ph = aTh.w;
      float vBraid = clamp(v + sin(u * 2.0 - uTime * 1.1 + ph * TAU) * 0.032 * (1.0 - abs(v)), -0.985, 0.985);
      vec3 nSilk, nDummy; float eB, eD;
      vec3 p0 = evalSilkPoint(u, vBraid, uTime, nSilk, eB);
      vec3 p1 = evalSilkPoint(u + 0.022, vBraid, uTime, nDummy, eD);
      vec3 p0W = applyRibbonCamera(p0, uTime);
      vec3 p1W = applyRibbonCamera(p1, uTime);
      vec3 nW = normalize(applyRibbonCamera(nSilk, uTime));
      float dz0, sc0, d01, dz1, sc1, d11;
      vec4 c0 = projectView(p0W, dz0, sc0, d01);
      vec4 c1 = projectView(p1W, dz1, sc1, d11);
      vec2 dirPx = (c1.xy - c0.xy) * uRes * 0.5;
      float len = length(dirPx);
      vec2 perp = len > 1e-4 ? vec2(-dirPx.y, dirPx.x) / len : vec2(0.0, 1.0);
      vec3 viewDir = normalize(vec3(0.0, 0.0, 4.95) - p0W);
      float grazing = 1.0 - abs(dot(nW, viewDir));
      float pTide, eTide; vec3 sCol;
      evalChiaroscuro(u, vBraid, p0W.x, d01, grazing, uTime, pTide, eTide, sCol);
      float streamPacket = pow(0.5 + 0.5 * sin(u * 1.5 - uTime * (1.25 + ph * 0.65) + ph * TAU), 4.0);
      float isHem = smoothstep(0.86, 1.0, abs(v));
      float energy = (pTide * (0.35 + 0.95 * streamPacket) + eTide * 0.35) * (0.75 + 0.65 * isHem);
      float halfW = (0.82 + isHem * 0.32 + min(pTide, 1.2) * 0.78) * uDpr * 0.76;
      vec2 offNdc = (perp * side * halfW) / (uRes * 0.5);
      gl_Position = vec4(c0.xy + offNdc, c0.z - 0.0025, 1.0);
      vSide = side;
      vCol = sCol * energy * 1.15;
      vAlpha = clamp(energy * 0.82, 0.0, 1.0) * (1.0 - smoothstep(0.0, 0.75, uMorph)) * (1.0 - smoothstep(0.18, 0.95, uScroll));
    }
  `;
  const THREAD_FS = `#version 300 es
    precision highp float;
    in float vSide; in vec3 vCol; in float vAlpha;
    out vec4 fragColor;
    void main() {
      float profile = exp(-vSide * vSide * 5.6);
      float a = profile * vAlpha;
      if (a < 0.004) discard;
      fragColor = vec4(vCol * profile, a);
    }
  `;

  const GRAIN_VS = `${SILK_MATH_GLSL}
    layout(location = 0) in vec2 aCorner;
    layout(location = 1) in vec4 aParam;
    layout(location = 2) in vec4 aWord;
    layout(location = 3) in vec4 aSeed;
    out vec2 vUv; out vec3 vCol; out float vEnergy; out float vIsDust;
    float easeIO(float x) { return x < 0.5 ? 4.0 * x * x * x : 1.0 - pow(-2.0 * x + 2.0, 3.0) / 2.0; }
    void main() {
      float u0 = aParam.x, vLane = aParam.y, speed = aParam.w;
      bool isDust = aParam.z > 0.5;
      float uFlow = u0 + uTime * speed * (1.0 + uSurge * 1.4);
      vec3 nSilk; float eB;
      vec3 posSilk = evalSilkPoint(uFlow, vLane, uTime, nSilk, eB);
      if (isDust) {
        float drift = 0.03 + pow(aSeed.x, 1.45) * 0.28 * (1.0 + uSurge * 0.9);
        posSilk += nSilk * (drift * (aSeed.y > 0.5 ? 1.0 : -1.0));
        posSilk += vec3(sin(uTime * 0.55 + aSeed.z * TAU), cos(uTime * 0.48 + aSeed.x * TAU), sin(uTime * 0.62 - u0)) * 0.038;
      }
      vec3 pSilkW = applyRibbonCamera(posSilk, uTime);
      vec3 nW = normalize(applyRibbonCamera(nSilk, uTime));
      vec3 pWordW = applyWordCamera(aWord.xyz, uTime);
      float stagger = 0.50;
      float delay = stagger * aSeed.w;
      float eMorph = easeIO(clamp((uMorph - delay) / (1.0 - stagger), 0.0, 1.0));
      float arc = sin(PI * eMorph) * (0.28 + 0.42 * aSeed.x);
      float ang = aSeed.y * TAU;
      vec3 posW = mix(pSilkW, pWordW, eMorph) + vec3(cos(ang) * arc, sin(ang) * arc * 0.62, sin(PI * eMorph) * 0.24);
      float dz, sc, d01;
      vec4 clip = projectView(posW, dz, sc, d01);
      vec3 viewDir = normalize(vec3(0.0, 0.0, 4.95) - pSilkW);
      float grazing = 1.0 - abs(dot(nW, viewDir));
      float pTide, eTide; vec3 sCol;
      evalChiaroscuro(uFlow, vLane, pSilkW.x, d01, grazing, uTime, pTide, eTide, sCol);
      float freq = 22.0 + aSeed.z * 26.0;
      float flicker = step(0.18, fract(sin(floor(uTime * freq + aSeed.x * 40.0) * 91.7 + aSeed.y * 317.1) * 43758.5));
      float randPop = step(0.985, fract(sin(floor(uTime * 4.0 + aSeed.y * 25.0) * 127.1 + aSeed.z * 511.7) * 43758.5));
      float wordWave = pow(0.5 + 0.5 * sin(aWord.x * 2.1 - uTime * 2.3), 10.0);
      float wordTw = 0.68 + 0.32 * sin(uTime * (1.8 + aSeed.z * 3.4) + aSeed.x * 24.0);
      float wordE = (0.52 + 0.30 * aWord.w + wordWave * (1.45 + 0.65 * flicker) + randPop * 1.15) * wordTw;
      float wxNorm = clamp(aWord.x / 1.9 * 0.5 + 0.5, 0.0, 1.0);
      vec3 wCol = wxNorm < 0.5
        ? mix(vec3(0.38, 0.68, 1.0), vec3(0.62, 0.86, 1.0), wxNorm * 2.0)
        : mix(vec3(0.62, 0.86, 1.0), vec3(0.76, 0.66, 1.0), (wxNorm - 0.5) * 2.0);
      wCol = mix(wCol, vec3(0.98, 0.995, 1.0), clamp(wordWave * 0.85 + aWord.w * 0.25, 0.0, 0.92));
      float silkE = isDust
        ? (0.045 + (pTide * 0.95 + eTide * 0.45) * (0.45 + 0.55 * sin(uTime * (1.6 + aSeed.z * 4.2) + aSeed.x * 32.0)) + randPop * 0.72)
        : (0.055 + pTide * (0.62 + 1.35 * flicker) + eTide * 0.52 + randPop * 1.20);
      float transFlash = sin(PI * eMorph) * 0.85;
      float energy = mix(silkE, wordE, eMorph) + transFlash;
      float baseR = isDust ? (0.95 + aSeed.z * 0.95) : (1.28 + aSeed.z * 0.95 + min(energy, 1.8) * 0.48);
      float radPx = baseR * sc * uDpr * 1.05;
      gl_Position = vec4(clip.xy + (aCorner * radPx) / (uRes * 0.5), clip.z, 1.0);
      vUv = aCorner;
      vIsDust = isDust ? 1.0 : 0.0;
      bool isAmber = (aSeed.z > 0.952) && (energy > 0.42);
      vec3 mixedCol = mix(sCol, wCol, eMorph);
      vCol = isAmber ? vec3(1.00, 0.74, 0.36) : mixedCol;
      float scrollFade = 1.0 - smoothstep(0.14, 0.88, uScroll);
      vEnergy = energy * (isDust ? 0.92 : 1.48) * scrollFade;
    }
  `;
  const GRAIN_FS = `#version 300 es
    precision highp float;
    in vec2 vUv; in vec3 vCol; in float vEnergy; in float vIsDust;
    out vec4 fragColor;
    void main() {
      float r = length(vUv);
      if (r > 1.0) discard;
      float core = exp(-r * r * (vIsDust > 0.5 ? 10.5 : 13.5));
      float halo = exp(-r * r * 3.4) * 0.24;
      float val = (core + halo) * vEnergy;
      if (val < 0.005) discard;
      vec3 col = mix(vCol, vec3(1.0), clamp(core * vEnergy * 0.42, 0.0, 0.85));
      fragColor = vec4(col * val, 1.0);
    }
  `;

  const GLINT_VS = `${SILK_MATH_GLSL}
    layout(location = 0) in vec2 aCorner;
    layout(location = 1) in vec4 aGlint;
    layout(location = 2) in vec3 aGlintWord;
    out vec2 vUv; out vec3 vCol; out float vInt;
    void main() {
      float u = aGlint.x + uTime * 0.14, v = aGlint.y;
      vec3 nSilk; float eB;
      vec3 posSilk = evalSilkPoint(u, v, uTime, nSilk, eB);
      vec3 pSilkW = applyRibbonCamera(posSilk, uTime);
      vec3 nW = normalize(applyRibbonCamera(nSilk, uTime));
      vec3 pWordW = applyWordCamera(aGlintWord, uTime);
      vec3 posW = mix(pSilkW, pWordW, uMorph);
      float dz, sc, d01;
      vec4 clip = projectView(posW, dz, sc, d01);
      vec3 viewDir = normalize(vec3(0.0, 0.0, 5.05) - pSilkW);
      float grazing = 1.0 - abs(dot(nW, viewDir));
      float pTide, eTide; vec3 sCol;
      evalChiaroscuro(u, v, pSilkW.x, d01, grazing, uTime, pTide, eTide, sCol);
      float wordWave = pow(0.5 + 0.5 * sin(aGlintWord.x * 2.1 - uTime * 2.3), 7.0);
      float env = pow(0.5 + 0.5 * sin(uTime * (1.35 + aGlint.z * 1.65) + aGlint.x * 7.0), 5.0);
      float silkPow = (smoothstep(0.28, 1.15, pTide) * 1.45 + uSurge * 0.85) * (0.20 + 0.80 * env);
      float wordPow = (wordWave * 1.65 + 0.14 * env) * (0.25 + 0.75 * env);
      float power = mix(silkPow, wordPow, uMorph);
      float sz = (24.0 + power * 42.0) * sc * uDpr * 0.84;
      gl_Position = vec4(clip.xy + (aCorner * sz) / (uRes * 0.5), clip.z, 1.0);
      vUv = aCorner;
      vCol = aGlint.w > 0.86 ? vec3(1.0, 0.78, 0.44) : mix(sCol, vec3(0.86, 0.95, 1.0), 0.55);
      vInt = power * (1.0 - smoothstep(0.14, 0.88, uScroll)) * 1.80;
    }
  `;
  const GLINT_FS = `#version 300 es
    precision highp float;
    in vec2 vUv; in vec3 vCol; in float vInt;
    out vec4 fragColor;
    void main() {
      vec2 p = vUv; float r = length(p);
      if (r > 1.0) discard;
      float h = exp(-abs(p.y) * 64.0) * exp(-abs(p.x) * 3.4);
      float v = exp(-abs(p.x) * 64.0) * exp(-abs(p.y) * 3.4);
      vec2 d = vec2(p.x + p.y, p.x - p.y) * 0.7071;
      float diag = (exp(-abs(d.x) * 72.0) * exp(-abs(d.y) * 6.2) + exp(-abs(d.y) * 72.0) * exp(-abs(d.x) * 6.2)) * 0.36;
      float core = exp(-r * r * 120.0) * 1.75;
      float val = (h + v + diag + core) * vInt;
      if (val < 0.005) discard;
      fragColor = vec4(mix(vCol, vec3(1.0), clamp(core * 0.85, 0.0, 1.0)) * val, 1.0);
    }
  `;

  const EXTRACT_FS = `#version 300 es
    precision highp float; in vec2 vUv; uniform sampler2D uTexA; out vec4 fragColor;
    void main() {
      vec3 c = texture(uTexA, vUv).rgb;
      float br = max(c.r, max(c.g, c.b));
      float th = 0.68, kn = 0.36;
      float soft = clamp(br - th + kn, 0.0, 2.0 * kn);
      float k = max(br - th, (soft * soft) / (4.0 * kn + 0.0001)) / max(br, 0.0001);
      fragColor = vec4(c * max(k, 0.0), 1.0);
    }
  `;
  const DOWN_FS = `#version 300 es
    precision highp float; in vec2 vUv; uniform sampler2D uTexA; uniform vec2 uTexel; out vec4 fragColor;
    void main() {
      vec2 d = uTexel;
      vec3 s = texture(uTexA, vUv).rgb * 4.0;
      s += texture(uTexA, vUv + vec2(-d.x,-d.y)).rgb + texture(uTexA, vUv + vec2(d.x,-d.y)).rgb;
      s += texture(uTexA, vUv + vec2(-d.x, d.y)).rgb + texture(uTexA, vUv + vec2(d.x, d.y)).rgb;
      s += (texture(uTexA, vUv + vec2(0,-d.y*1.5)).rgb + texture(uTexA, vUv + vec2(0,d.y*1.5)).rgb
          + texture(uTexA, vUv + vec2(-d.x*1.5,0)).rgb + texture(uTexA, vUv + vec2(d.x*1.5,0)).rgb) * 0.5;
      fragColor = vec4(s * 0.1, 1.0);
    }
  `;
  const UP_FS = `#version 300 es
    precision highp float; in vec2 vUv; uniform sampler2D uTexA; uniform sampler2D uTexB; uniform vec2 uTexel; uniform float uGain; out vec4 fragColor;
    void main() {
      vec2 d = uTexel * 1.28;
      vec3 b = texture(uTexA, vUv).rgb * 4.0;
      b += (texture(uTexA, vUv+vec2(-d.x,0)).rgb + texture(uTexA, vUv+vec2(d.x,0)).rgb + texture(uTexA, vUv+vec2(0,-d.y)).rgb + texture(uTexA, vUv+vec2(0,d.y)).rgb) * 2.0;
      b += texture(uTexA, vUv+vec2(-d.x,-d.y)).rgb + texture(uTexA, vUv+vec2(d.x,-d.y)).rgb + texture(uTexA, vUv+vec2(-d.x,d.y)).rgb + texture(uTexA, vUv+vec2(d.x,d.y)).rgb;
      fragColor = vec4(texture(uTexB, vUv).rgb + b * (1.0 / 16.0) * uGain, 1.0);
    }
  `;
  const COMP_FS = `#version 300 es
    precision highp float; in vec2 vUv; uniform sampler2D uTexA; uniform sampler2D uTexB; uniform float uTime; out vec4 fragColor;
    float hash21(vec2 p) { p = fract(p * vec2(234.34, 435.345)); p += dot(p, p + 34.23); return fract(p.x * p.y); }
    vec3 aces(vec3 x) { return clamp((x*(2.51*x+0.03))/(x*(2.43*x+0.59)+0.14), 0.0, 1.0); }
    void main() {
      vec3 col = texture(uTexA, vUv).rgb + texture(uTexB, vUv).rgb * 0.44;
      col = pow(aces(col * 1.18), vec3(0.94));
      col += (hash21(gl_FragCoord.xy + fract(uTime * 11.3)) - 0.5) / 255.0;
      fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
    }
  `;

  let progBg: WebGLProgram, progVeil: WebGLProgram, progThread: WebGLProgram;
  let progGrain: WebGLProgram, progGlint: WebGLProgram;
  let progExt: WebGLProgram, progDown: WebGLProgram, progUp: WebGLProgram, progComp: WebGLProgram;
  try {
    progBg = link(FULL_TRI_VS, BG_FS);
    progVeil = link(VEIL_VS, VEIL_FS);
    progThread = link(THREAD_VS, THREAD_FS);
    progGrain = link(GRAIN_VS, GRAIN_FS);
    progGlint = link(GLINT_VS, GLINT_FS);
    progExt = link(FULL_TRI_VS, EXTRACT_FS);
    progDown = link(FULL_TRI_VS, DOWN_FS);
    progUp = link(FULL_TRI_VS, UP_FS);
    progComp = link(FULL_TRI_VS, COMP_FS);
  } catch {
    canvas.dataset.fallback = 'true';
    return;
  }

  const emptyVao = gl.createVertexArray();
  const quadBuf = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, quadBuf);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW);

  const V_USEGS = 240;
  const V_VSEGS = 8;
  const veilVerts: number[] = [];
  for (let iv = 0; iv < V_VSEGS; iv++) {
    const v0 = -1 + (2 * iv) / V_VSEGS;
    const v1 = -1 + (2 * (iv + 1)) / V_VSEGS;
    for (let iu = 0; iu < V_USEGS; iu++) {
      const u0 = (iu / V_USEGS) * Math.PI * 2;
      const u1 = ((iu + 1) / V_USEGS) * Math.PI * 2;
      veilVerts.push(u0, v0, u1, v0, u0, v1, u1, v0, u1, v1, u0, v1);
    }
  }
  const VEIL_COUNT = veilVerts.length / 2;
  const veilVao = gl.createVertexArray();
  gl.bindVertexArray(veilVao);
  const veilBuf = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, veilBuf);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(veilVerts), gl.STATIC_DRAW);
  gl.enableVertexAttribArray(0);
  gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);

  const THREADS = 7;
  const T_SEGS = 360;
  const VERTS_PER_THREAD = (T_SEGS + 1) * 2;
  const thData = new Float32Array(THREADS * VERTS_PER_THREAD * 4);
  let ti = 0;
  const threadLanes = [0.06, 0.24, 0.44, 0.62, 0.78, 0.91, 0.985];
  for (let tIdx = 0; tIdx < THREADS; tIdx++) {
    const vLane = threadLanes[tIdx];
    const phSeed = rand();
    for (let s = 0; s <= T_SEGS; s++) {
      const u = (s / T_SEGS) * Math.PI * 4;
      thData[ti++] = u; thData[ti++] = vLane; thData[ti++] = -1.0; thData[ti++] = phSeed;
      thData[ti++] = u; thData[ti++] = vLane; thData[ti++] = +1.0; thData[ti++] = phSeed;
    }
  }
  const threadVao = gl.createVertexArray();
  gl.bindVertexArray(threadVao);
  const thBuf = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, thBuf);
  gl.bufferData(gl.ARRAY_BUFFER, thData, gl.STATIC_DRAW);
  gl.enableVertexAttribArray(0);
  gl.vertexAttribPointer(0, 4, gl.FLOAT, false, 0, 0);

  const GRAIN_COUNT = window.innerWidth < 768 ? 9600 : 16000;
  function sampleWordmarkPaired(count: number) {
    const cw = 820, ch = 240;
    const c = document.createElement('canvas');
    c.width = cw;
    c.height = ch;
    const g = c.getContext('2d', { willReadFrequently: true })!;
    g.fillStyle = '#000';
    g.fillRect(0, 0, cw, ch);
    g.font = '700 172px -apple-system, BlinkMacSystemFont, "SF Pro Display", "Helvetica Neue", sans-serif';
    g.textAlign = 'center';
    g.textBaseline = 'middle';
    g.fillStyle = '#fff';
    g.fillText('Infinity', cw / 2, ch / 2 + 4);
    const d = g.getImageData(0, 0, cw, ch).data;
    const pts: [number, number, number][] = [];
    for (let y = 0; y < ch; y++) {
      for (let x = 0; x < cw; x++) {
        if (d[(y * cw + x) * 4] > 100) {
          const edge =
            (x > 0 && d[(y * cw + x - 1) * 4] < 100) ||
            (x < cw - 1 && d[(y * cw + x + 1) * 4] < 100) ||
            (y > 0 && d[((y - 1) * cw + x) * 4] < 100) ||
            (y < ch - 1 && d[((y + 1) * cw + x) * 4] < 100);
          pts.push([x, y, edge ? 1 : 0]);
        }
      }
    }
    for (let i = pts.length - 1; i > 0; i--) {
      const j = (rand() * (i + 1)) | 0;
      const tmp = pts[i];
      pts[i] = pts[j];
      pts[j] = tmp;
    }
    const chosen = Array.from({ length: count }, (_, i) => {
      const p = pts[i % Math.max(1, pts.length)] || [cw / 2, ch / 2, 0];
      return {
        x: ((p[0] + (rand() - 0.5) * 1.1) / cw - 0.5) * 3.72,
        y: (0.5 - (p[1] + (rand() - 0.5) * 1.1) / ch) * 1.12,
        z: (rand() - 0.5) * 0.12,
        edge: p[2],
      };
    });
    chosen.sort((a, b) => a.x - b.x);
    return chosen;
  }

  const wordPts = sampleWordmarkPaired(GRAIN_COUNT);
  const LANES = 13;
  const rawGrains = Array.from({ length: GRAIN_COUNT }, (_, i) => {
    const isDust = i >= GRAIN_COUNT * 0.68;
    const laneIdx = Math.floor(rand() * LANES);
    const vLane = isDust
      ? (rand() * 2 - 1) * 1.48
      : -0.96 + (1.92 * laneIdx) / (LANES - 1) + (rand() - 0.5) * 0.05;
    const u0 = rand() * Math.PI * 4;
    return {
      u0,
      vLane,
      isDust: isDust ? 1 : 0,
      speed: isDust ? 0.08 + rand() * 0.16 : 0.04 + rand() * 0.06,
      xApprox: Math.sin(u0),
      r1: rand(),
      r2: rand(),
      r3: rand(),
    };
  });
  rawGrains.sort((a, b) => a.xApprox - b.xApprox);

  const gParam = new Float32Array(GRAIN_COUNT * 4);
  const gWord = new Float32Array(GRAIN_COUNT * 4);
  const gSeed = new Float32Array(GRAIN_COUNT * 4);
  for (let i = 0; i < GRAIN_COUNT; i++) {
    const gr = rawGrains[i];
    const wp = wordPts[i];
    gParam[i * 4 + 0] = gr.u0; gParam[i * 4 + 1] = gr.vLane; gParam[i * 4 + 2] = gr.isDust; gParam[i * 4 + 3] = gr.speed;
    gWord[i * 4 + 0] = wp.x; gWord[i * 4 + 1] = wp.y; gWord[i * 4 + 2] = wp.z; gWord[i * 4 + 3] = wp.edge;
    gSeed[i * 4 + 0] = gr.r1; gSeed[i * 4 + 1] = gr.r2; gSeed[i * 4 + 2] = gr.r3; gSeed[i * 4 + 3] = i / (GRAIN_COUNT - 1);
  }

  const grainVao = gl.createVertexArray();
  gl.bindVertexArray(grainVao);
  gl.bindBuffer(gl.ARRAY_BUFFER, quadBuf);
  gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
  const gParamBuf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, gParamBuf); gl.bufferData(gl.ARRAY_BUFFER, gParam, gl.STATIC_DRAW);
  gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 4, gl.FLOAT, false, 0, 0); gl.vertexAttribDivisor(1, 1);
  const gWordBuf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, gWordBuf); gl.bufferData(gl.ARRAY_BUFFER, gWord, gl.STATIC_DRAW);
  gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 4, gl.FLOAT, false, 0, 0); gl.vertexAttribDivisor(2, 1);
  const gSeedBuf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, gSeedBuf); gl.bufferData(gl.ARRAY_BUFFER, gSeed, gl.STATIC_DRAW);
  gl.enableVertexAttribArray(3); gl.vertexAttribPointer(3, 4, gl.FLOAT, false, 0, 0); gl.vertexAttribDivisor(3, 1);

  const GLINT_COUNT = 36;
  const glintArr = new Float32Array(GLINT_COUNT * 4);
  const glintWordArr = new Float32Array(GLINT_COUNT * 3);
  const edgeWordPts = wordPts.filter(p => p.edge > 0);
  const glintPool = edgeWordPts.length >= GLINT_COUNT ? edgeWordPts : wordPts;
  for (let i = 0; i < GLINT_COUNT; i++) {
    glintArr[i * 4 + 0] = (i / GLINT_COUNT) * Math.PI * 4 + rand() * 0.18;
    glintArr[i * 4 + 1] = (rand() * 2 - 1) * 0.9;
    glintArr[i * 4 + 2] = rand();
    glintArr[i * 4 + 3] = rand();
    const wp = glintPool[Math.floor(((i + 0.5) / GLINT_COUNT) * glintPool.length) % glintPool.length];
    glintWordArr[i * 3 + 0] = wp.x;
    glintWordArr[i * 3 + 1] = wp.y;
    glintWordArr[i * 3 + 2] = wp.z + 0.04;
  }
  const glintVao = gl.createVertexArray();
  gl.bindVertexArray(glintVao);
  gl.bindBuffer(gl.ARRAY_BUFFER, quadBuf);
  gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
  const glBuf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, glBuf); gl.bufferData(gl.ARRAY_BUFFER, glintArr, gl.STATIC_DRAW);
  gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 4, gl.FLOAT, false, 0, 0); gl.vertexAttribDivisor(1, 1);
  const glWordBuf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, glWordBuf); gl.bufferData(gl.ARRAY_BUFFER, glintWordArr, gl.STATIC_DRAW);
  gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 3, gl.FLOAT, false, 0, 0); gl.vertexAttribDivisor(2, 1);
  gl.bindVertexArray(null);

  type RT = { fbo: WebGLFramebuffer; tex: WebGLTexture; rbo: WebGLRenderbuffer | null; w: number; h: number };
  let W = 1, H = 1, dpr = 1;
  let fbos: RT[] = [];

  function mkRT(w: number, h: number, withDepth = false): RT {
    const tex = gl!.createTexture()!;
    gl!.bindTexture(gl!.TEXTURE_2D, tex);
    gl!.texImage2D(
      gl!.TEXTURE_2D, 0,
      hasHalfFloat ? gl!.RGBA16F : gl!.RGBA8,
      w, h, 0, gl!.RGBA,
      hasHalfFloat ? gl!.HALF_FLOAT : gl!.UNSIGNED_BYTE,
      null,
    );
    gl!.texParameteri(gl!.TEXTURE_2D, gl!.TEXTURE_MIN_FILTER, gl!.LINEAR);
    gl!.texParameteri(gl!.TEXTURE_2D, gl!.TEXTURE_MAG_FILTER, gl!.LINEAR);
    gl!.texParameteri(gl!.TEXTURE_2D, gl!.TEXTURE_WRAP_S, gl!.CLAMP_TO_EDGE);
    gl!.texParameteri(gl!.TEXTURE_2D, gl!.TEXTURE_WRAP_T, gl!.CLAMP_TO_EDGE);
    const fbo = gl!.createFramebuffer()!;
    gl!.bindFramebuffer(gl!.FRAMEBUFFER, fbo);
    gl!.framebufferTexture2D(gl!.FRAMEBUFFER, gl!.COLOR_ATTACHMENT0, gl!.TEXTURE_2D, tex, 0);
    let rbo: WebGLRenderbuffer | null = null;
    if (withDepth) {
      rbo = gl!.createRenderbuffer()!;
      gl!.bindRenderbuffer(gl!.RENDERBUFFER, rbo);
      gl!.renderbufferStorage(gl!.RENDERBUFFER, gl!.DEPTH_COMPONENT16, w, h);
      gl!.framebufferRenderbuffer(gl!.FRAMEBUFFER, gl!.DEPTH_ATTACHMENT, gl!.RENDERBUFFER, rbo);
    }
    return { fbo, tex, rbo, w, h };
  }

  function resize() {
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    W = Math.max(1, window.innerWidth);
    H = Math.max(1, window.innerHeight);
    const cw = Math.round(W * dpr);
    const ch = Math.round(H * dpr);
    canvas!.width = cw;
    canvas!.height = ch;
    for (const rt of fbos) {
      gl!.deleteFramebuffer(rt.fbo);
      gl!.deleteTexture(rt.tex);
      if (rt.rbo) gl!.deleteRenderbuffer(rt.rbo);
    }
    const hdr = mkRT(cw, ch, true);
    const d0 = mkRT(Math.max(2, cw >> 1), Math.max(2, ch >> 1));
    const d1 = mkRT(Math.max(2, cw >> 2), Math.max(2, ch >> 2));
    const d2 = mkRT(Math.max(2, cw >> 3), Math.max(2, ch >> 3));
    const d3 = mkRT(Math.max(2, cw >> 4), Math.max(2, ch >> 4));
    const u2 = mkRT(d2.w, d2.h);
    const u1 = mkRT(d1.w, d1.h);
    const u0 = mkRT(d0.w, d0.h);
    fbos = [hdr, d0, d1, d2, d3, u2, u1, u0];
    gl!.bindFramebuffer(gl!.FRAMEBUFFER, null);
  }
  resize();
  window.addEventListener('resize', resize, { passive: true });

  const heroStage = document.getElementById('hero-stage');
  const toggleBtn = document.getElementById('silk-morph-btn') as HTMLButtonElement | null;

  function setTargetState(st: number) {
    targetState = st;
    stateClock = 0;
    if (toggleBtn) {
      toggleBtn.setAttribute('aria-pressed', st === 1 ? 'true' : 'false');
      toggleBtn.textContent = st === 0 ? '切换字标形态' : '切回 ∞ 丝带';
    }
    triggerSurge(0.5, W / Math.max(1, H) < 0.85 ? 0.67 : 0.665, 1.0, simTime);
    if (paused) {
      morphWeight = st;
      renderFrame(0);
    }
  }

  toggleBtn?.addEventListener('click', () => setTargetState(targetState === 0 ? 1 : 0));

  heroStage?.addEventListener('click', e => {
    const target = e.target as HTMLElement | null;
    if (target?.closest('a, button, input, .hero-copy')) return;
    const nx = e.clientX / Math.max(1, W);
    const ny = 1.0 - e.clientY / Math.max(1, H);
    triggerSurge(nx, ny, 1.15, simTime);
    setTargetState(targetState === 0 ? 1 : 0);
  });

  window.addEventListener(
    'pointermove',
    e => {
      ptr.x = e.clientX / Math.max(1, W);
      ptr.y = 1.0 - e.clientY / Math.max(1, H);
      ptr.active = 1.0;
    },
    { passive: true },
  );
  window.addEventListener('pointerleave', () => {
    ptr.active = 0.0;
  });
  window.addEventListener(
    'scroll',
    () => {
      scrollNorm = window.scrollY / Math.max(1, H);
      if (paused) {
        smoothScroll = scrollNorm;
        renderFrame(0);
      } else if (!rafId && scrollNorm < 1.35) {
        lastMs = performance.now();
        rafId = requestAnimationFrame(tick);
      }
    },
    { passive: true },
  );

  document.addEventListener('visibilitychange', () => {
    if (document.hidden) {
      if (rafId) {
        cancelAnimationFrame(rafId);
        rafId = 0;
      }
    } else if (!paused && !rafId) {
      lastMs = performance.now();
      rafId = requestAnimationFrame(tick);
    }
  });

  const ripFlat = new Float32Array(8);
  function bindCommon(prog: WebGLProgram, w: number, h: number, tiltX: number, tiltY: number, surge: number) {
    gl!.uniform2f(gl!.getUniformLocation(prog, 'uRes'), w, h);
    gl!.uniform1f(gl!.getUniformLocation(prog, 'uTime'), simTime);
    gl!.uniform2f(gl!.getUniformLocation(prog, 'uMouse'), ptr.sx, ptr.sy);
    gl!.uniform1f(gl!.getUniformLocation(prog, 'uMouseActive'), ptr.curActive);
    gl!.uniform2f(gl!.getUniformLocation(prog, 'uTilt'), tiltX, tiltY);
    gl!.uniform1f(gl!.getUniformLocation(prog, 'uScroll'), smoothScroll);
    gl!.uniform1f(gl!.getUniformLocation(prog, 'uMorph'), morphWeight);
    gl!.uniform1f(gl!.getUniformLocation(prog, 'uSurge'), surge);
    gl!.uniform4fv(gl!.getUniformLocation(prog, 'uRipples'), ripFlat);
    gl!.uniform1f(gl!.getUniformLocation(prog, 'uDpr'), dpr);
  }

  function renderFrame(dt: number) {
    if (!fbos.length) return;
    simTime += dt;

    if (autoBreath && !paused && smoothScroll < 0.3) {
      stateClock += dt;
      const dur = targetState === 0 ? 9.5 : 4.2;
      if (stateClock > dur) setTargetState(targetState === 0 ? 1 : 0);
    }

    const kM = Math.min(1, dt * 2.2 || 1);
    morphWeight += (targetState - morphWeight) * kM;
    if (Math.abs(targetState - morphWeight) < 0.0005) morphWeight = targetState;

    const kP = Math.min(1, dt * 6.5 || 1);
    ptr.sx += (ptr.x - ptr.sx) * kP;
    ptr.sy += (ptr.y - ptr.sy) * kP;
    ptr.curActive += (ptr.active - ptr.curActive) * Math.min(1, dt * 4.0 || 1);
    smoothScroll += (scrollNorm - smoothScroll) * Math.min(1, dt * 8.5 || 1);

    let surge = 0;
    for (let i = 0; i < 2; i++) {
      const age = simTime - ripples[i].t0;
      ripFlat[i * 4 + 0] = ripples[i].x;
      ripFlat[i * 4 + 1] = ripples[i].y;
      ripFlat[i * 4 + 2] = age;
      ripFlat[i * 4 + 3] = ripples[i].amp;
      if (age > 0 && age < 2.2) surge += Math.exp(-age * 2.0) * ripples[i].amp;
    }
    surge = Math.min(1.4, surge);

    const tiltX = (ptr.sx - 0.5) * 0.52;
    const tiltY = (ptr.sy - 0.65) * 0.28;
    const [hdr, d0, d1, d2, d3, u2, u1, u0] = fbos;

    gl!.bindFramebuffer(gl!.FRAMEBUFFER, hdr.fbo);
    gl!.viewport(0, 0, hdr.w, hdr.h);
    gl!.clearColor(0, 0, 0, 1);
    gl!.clear(gl!.COLOR_BUFFER_BIT | gl!.DEPTH_BUFFER_BIT);

    gl!.disable(gl!.DEPTH_TEST);
    gl!.disable(gl!.BLEND);
    gl!.useProgram(progBg);
    gl!.uniform2f(gl!.getUniformLocation(progBg, 'uRes'), hdr.w, hdr.h);
    gl!.uniform1f(gl!.getUniformLocation(progBg, 'uTime'), simTime);
    gl!.uniform2f(gl!.getUniformLocation(progBg, 'uMouse'), ptr.sx, ptr.sy);
    gl!.uniform1f(gl!.getUniformLocation(progBg, 'uMouseActive'), ptr.curActive);
    gl!.uniform1f(gl!.getUniformLocation(progBg, 'uScroll'), smoothScroll);
    gl!.uniform1f(gl!.getUniformLocation(progBg, 'uSurge'), surge);
    gl!.uniform4fv(gl!.getUniformLocation(progBg, 'uRipples'), ripFlat);
    gl!.bindVertexArray(emptyVao);
    gl!.drawArrays(gl!.TRIANGLES, 0, 3);

    if (smoothScroll < 0.98) {
      if (morphWeight < 0.85) {
        gl!.enable(gl!.DEPTH_TEST);
        gl!.depthFunc(gl!.LESS);
        gl!.depthMask(true);
        gl!.enable(gl!.POLYGON_OFFSET_FILL);
        gl!.polygonOffset(1.5, 2.5);
        gl!.enable(gl!.BLEND);
        gl!.blendFunc(gl!.SRC_ALPHA, gl!.ONE_MINUS_SRC_ALPHA);
        gl!.useProgram(progVeil);
        bindCommon(progVeil, hdr.w, hdr.h, tiltX, tiltY, surge);
        gl!.bindVertexArray(veilVao);
        gl!.drawArrays(gl!.TRIANGLES, 0, VEIL_COUNT);
        gl!.disable(gl!.POLYGON_OFFSET_FILL);
      }

      gl!.depthMask(false);
      gl!.enable(gl!.BLEND);
      gl!.blendFunc(gl!.ONE, gl!.ONE);
      if (morphWeight < 0.78) {
        gl!.enable(gl!.DEPTH_TEST);
        gl!.depthFunc(gl!.LEQUAL);
        gl!.useProgram(progThread);
        bindCommon(progThread, hdr.w, hdr.h, tiltX, tiltY, surge);
        gl!.bindVertexArray(threadVao);
        for (let t = 0; t < THREADS; t++) {
          gl!.drawArrays(gl!.TRIANGLE_STRIP, t * VERTS_PER_THREAD, VERTS_PER_THREAD);
        }
      }

      gl!.disable(gl!.DEPTH_TEST);
      gl!.useProgram(progGrain);
      bindCommon(progGrain, hdr.w, hdr.h, tiltX, tiltY, surge);
      gl!.bindVertexArray(grainVao);
      gl!.drawArraysInstanced(gl!.TRIANGLE_STRIP, 0, 4, GRAIN_COUNT);

      gl!.useProgram(progGlint);
      bindCommon(progGlint, hdr.w, hdr.h, tiltX, tiltY, surge);
      gl!.bindVertexArray(glintVao);
      gl!.drawArraysInstanced(gl!.TRIANGLE_STRIP, 0, 4, GLINT_COUNT);
      gl!.depthMask(true);
    }

    gl!.disable(gl!.DEPTH_TEST);
    gl!.disable(gl!.BLEND);
    gl!.bindVertexArray(emptyVao);
    const post = (dst: RT | null, prog: WebGLProgram, tA: WebGLTexture, tB?: WebGLTexture | null, texelRef?: RT | null, gain?: number) => {
      gl!.bindFramebuffer(gl!.FRAMEBUFFER, dst ? dst.fbo : null);
      gl!.viewport(0, 0, dst ? dst.w : canvas!.width, dst ? dst.h : canvas!.height);
      gl!.useProgram(prog);
      gl!.activeTexture(gl!.TEXTURE0);
      gl!.bindTexture(gl!.TEXTURE_2D, tA);
      gl!.uniform1i(gl!.getUniformLocation(prog, 'uTexA'), 0);
      if (tB) {
        gl!.activeTexture(gl!.TEXTURE1);
        gl!.bindTexture(gl!.TEXTURE_2D, tB);
        gl!.uniform1i(gl!.getUniformLocation(prog, 'uTexB'), 1);
      }
      if (texelRef) gl!.uniform2f(gl!.getUniformLocation(prog, 'uTexel'), 1 / texelRef.w, 1 / texelRef.h);
      if (gain !== undefined) gl!.uniform1f(gl!.getUniformLocation(prog, 'uGain'), gain);
      if (!dst) gl!.uniform1f(gl!.getUniformLocation(prog, 'uTime'), simTime);
      gl!.drawArrays(gl!.TRIANGLES, 0, 3);
    };
    post(d0, progExt, hdr.tex);
    post(d1, progDown, d0.tex, null, d0);
    post(d2, progDown, d1.tex, null, d1);
    post(d3, progDown, d2.tex, null, d2);
    post(u2, progUp, d3.tex, d2.tex, d3, 0.82);
    post(u1, progUp, u2.tex, d1.tex, u2, 0.78);
    post(u0, progUp, u1.tex, d0.tex, u1, 0.74);
    post(null, progComp, hdr.tex, u0.tex);
  }

  renderFrame(0);

  let lastMs = performance.now();
  function tick(ms: number) {
    if (paused || document.hidden) {
      rafId = 0;
      return;
    }
    const dt = Math.min(0.05, Math.max(0.001, (ms - lastMs) / 1000));
    lastMs = ms;
    renderFrame(dt);
    // 滑出首屏且缓冲已稳定时停止循环，回到顶部自动恢复
    if (scrollNorm > 1.35 && Math.abs(scrollNorm - smoothScroll) < 0.01) {
      rafId = 0;
      return;
    }
    rafId = requestAnimationFrame(tick);
  }
  if (!paused) rafId = requestAnimationFrame(tick);
}

initSilkRibbon();
