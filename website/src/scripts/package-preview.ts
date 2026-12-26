import { shortDigest } from '../lib/package-etch.mjs';
import { createGlass } from './package-glass';

// 每个下载区独立维护预览。真实下载链接始终由原生锚点处理。
export function mountPackage(box: HTMLElement) {
  const button = box.querySelector<HTMLButtonElement>('.package-preview')!;
  const icon = button.querySelector('img')!;
  const canvas = button.querySelector('canvas')!;
  const label = button.querySelector('small')!;
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  let glass: ReturnType<typeof createGlass> | undefined;
  let gl: WebGL2RenderingContext | null;
  let visible = false, loading = false, selection = 0, hovered = false;
  let frame = 0, last = 0, t = 0, since = 3, glow = 3;
  let x = 0, y = 0, targetX = 0, targetY = 0;
  const values = new Float32Array([0, 0, 0, 1]);
  const keys = ['apk', 'macos'];
  const rows = keys.map(key => box.querySelector<HTMLElement>(`[data-sha-row="${key}"]`));
  const hashes = () => rows.map(row => row?.hidden ? '' : row?.querySelector('[data-sha]')?.textContent?.trim() || '');
  const hasMac = () => !!box.querySelector('[data-macos]:not([hidden])');

  function show() {
    const digest = shortDigest(hashes()[selection]);
    const platform = selection ? 'DMG' : 'APK';
    label.textContent = digest ? platform + '  ' + digest : platform;
    button.setAttribute('aria-label', hasMac()
      ? `当前预览 ${platform}，切换到 ${selection ? 'APK' : 'DMG'}`
      : '预览 APK');
    rows.forEach((row, i) => row?.classList.toggle('is-preview', i === selection));
  }

  function redraw() {
    if (!frame && visible && glass && !document.hidden) frame = requestAnimationFrame(render);
  }

  function render(now: number) {
    frame = 0;
    if (!glass || !visible || document.hidden) return;
    const dt = last ? Math.min((now - last) / 1000, .08) : 0;
    last = now;
    const still = reduced.matches;
    const ease = still ? 1 : 1 - Math.exp(-dt * 9.6);
    if (!still) t += dt;
    since += dt;
    glow += dt;
    x += (targetX - x) * ease;
    y += (targetY - y) * ease;
    const clamp = (a: number) => Math.min(1, Math.max(0, a));
    values[0] += (selection - values[0]) * ease;
    const open = still ? 0 : hovered ? 1 : clamp(2.33 - since * 1.3);
    values[1] += (open - values[1]) * ease;
    values[2] += ((still ? 0 : clamp(2.7 - glow * 1.6)) - values[2]) * ease;
    values[3] = clamp(glow * .73);
    glass.draw(t, still ? 0 : x, still ? 0 : y, values);
    button.classList.add('ready');
    if (!still) redraw();
  }

  function resize() {
    const n = Math.round(Math.min(1080, canvas.clientWidth * Math.max(devicePixelRatio, 1.65)));
    if (!n || canvas.width === n && canvas.height === n) return;
    canvas.width = canvas.height = n;
    redraw();
  }

  function refresh() {
    if (!hasMac()) selection = 0;
    const [apk, mac] = hashes();
    glass?.update(apk, mac);
    show();
    redraw();
  }

  async function initialize() {
    if (loading || glass) return;
    loading = true;
    try {
      await icon.decode();
      gl = canvas.getContext('webgl2', { alpha: false, antialias: false, depth: false, powerPreference: 'low-power' });
      if (!gl || gl.isContextLost()) return;
      glass = createGlass(gl, icon);
      resize();
      refresh();
      button.disabled = false;
    } catch {
      // 无法建立图形上下文时，保留同源静态图标和所有下载操作。
      button.disabled = true;
    } finally {
      loading = false;
    }
  }

  function watch() {
    cancelAnimationFrame(frame);
    frame = last = 0;
    if (!visible || document.hidden) return;
    if (glass) redraw();
    else void initialize();
  }

  function pick(i: number, copied = false) {
    selection = i && hasMac() ? 1 : 0;
    since = 0;
    glow = copied ? 0 : 3;
    show();
    redraw();
  }

  button.addEventListener('click', () => pick(1 - selection));
  button.addEventListener('pointermove', e => {
    const rect = canvas.getBoundingClientRect();
    targetX = (e.clientX - rect.left) / rect.width * 2 - 1;
    targetY = 1 - (e.clientY - rect.top) / rect.height * 2;
  });
  button.addEventListener('pointerenter', () => { hovered = true; });
  button.addEventListener('pointerleave', () => { hovered = false; targetX = targetY = 0; });
  keys.forEach((key, i) => {
    const link = box.querySelector<HTMLElement>(`[data-${key}]`);
    for (const element of [link, rows[i]]) {
      element?.addEventListener('pointerenter', () => pick(i));
      element?.addEventListener('focusin', () => pick(i));
    }
    link?.addEventListener('click', () => pick(i));
    rows[i]?.addEventListener('click', e => pick(i, !!(e.target as Element).closest('[data-copy]')));
  });
  canvas.addEventListener('webglcontextlost', e => {
    e.preventDefault();
    glass = undefined;
    button.disabled = true;
    button.classList.remove('ready');
    cancelAnimationFrame(frame);
    frame = last = 0;
  });
  canvas.addEventListener('webglcontextrestored', watch);
  box.addEventListener('release-updated', refresh);
  document.addEventListener('visibilitychange', watch);
  reduced.addEventListener('change', watch);
  new ResizeObserver(resize).observe(canvas);
  new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; watch(); }).observe(button);
}
