// 下载区：复制 SHA-256；页面构建后若 GitHub 已有更新的 Release，就地换成新版本的下载地址。
import { mountPackage } from './package-preview';
import { formatSize, formatDate } from '../lib/release.mjs';

for (const box of document.querySelectorAll<HTMLElement>('[data-release]')) {
  if (box.querySelector('.package-preview')) mountPackage(box);
  for (const row of box.querySelectorAll<HTMLElement>('[data-sha-row]')) {
    const copy = row.querySelector<HTMLButtonElement>('[data-copy]');
    const sha = row.querySelector<HTMLElement>('[data-sha]');
    if (copy && sha) {
      const label = copy.textContent || '';
      copy.addEventListener('click', async () => {
        try {
          await navigator.clipboard.writeText(sha.textContent || '');
          copy.textContent = copy.dataset.copied || label;
        } catch {
          const range = document.createRange();
          range.selectNodeContents(sha);
          const sel = getSelection();
          sel?.removeAllRanges(); sel?.addRange(range);
          copy.textContent = copy.dataset.selected || label;
        }
        setTimeout(() => { copy.textContent = label; }, 1600);
      });
    }
  }
}

const boxes = [...document.querySelectorAll<HTMLElement>('[data-release]')];
if (boxes.length) {
  const builtTag = boxes[0].dataset.release;
  const locale = document.body.dataset.locale === 'en' ? 'en' : 'zh';
  fetch('https://api.github.com/repos/Promenar/Infinity-Deck/releases/latest', { headers: { Accept: 'application/vnd.github+json' } })
    .then(r => (r.ok ? r.json() : null))
    .then(json => {
      if (!json || json.tag_name === builtTag || json.draft || json.prerelease) return;
      const assets = (json.assets || []) as Array<{ name: string; size: number; browser_download_url: string }>;
      const apk = assets.find(a => a.name.endsWith('.apk'));
      if (!apk) return;
      const shaAsset = assets.find(a => a.name === `${apk.name}.sha256`);
      const dmg = assets.find(a => a.name.endsWith('.dmg'));
      const dmgShaAsset = dmg ? assets.find(a => a.name === `${dmg.name}.sha256`) : undefined;
      for (const box of boxes) {
        box.querySelectorAll<HTMLElement>('[data-version]').forEach(el => { el.textContent = json.tag_name; });
        box.querySelectorAll<HTMLElement>('[data-date]').forEach(el => { el.textContent = formatDate(json.published_at, locale); });
        box.querySelectorAll<HTMLAnchorElement>('[data-apk]').forEach(a => { a.href = apk.browser_download_url; });
        box.querySelectorAll<HTMLElement>('[data-size]').forEach(el => { el.textContent = formatSize(apk.size); });
        // 新版缺少某个包时，不把旧包或旧摘要继续标为当前版本。
        box.querySelectorAll<HTMLElement>('[data-macos]').forEach(a => { a.hidden = !dmg; });
        if (dmg) {
          box.querySelectorAll<HTMLAnchorElement>('[data-macos]').forEach(a => { a.href = dmg.browser_download_url; });
          box.querySelectorAll<HTMLElement>('[data-macos-size]').forEach(el => { el.textContent = formatSize(dmg.size); });
        }
        // 新版本的校验值不在页面里；换成 .sha256 文件链接，避免显示旧值
        const apkRow = box.querySelector<HTMLElement>('[data-sha-row="apk"]') ?? box.querySelector<HTMLElement>('[data-sha-row]');
        if (apkRow) apkRow.hidden = !shaAsset;
        if (apkRow && shaAsset) {
          const link = document.createElement('a');
          link.className = 'btn btn-ghost btn-sm';
          link.href = shaAsset.browser_download_url;
          link.textContent = apkRow.dataset.shaFile || '.sha256';
          const labelText = apkRow.querySelector('.sha-l')?.textContent || 'SHA-256';
          apkRow.replaceChildren(Object.assign(document.createElement('span'), { className: 'sha-l', textContent: labelText }), link);
        }
        const macRow = box.querySelector<HTMLElement>('[data-sha-row="macos"]');
        if (macRow) macRow.hidden = !dmgShaAsset;
        if (macRow && dmgShaAsset) {
          const link = document.createElement('a');
          link.className = 'btn btn-ghost btn-sm';
          link.href = dmgShaAsset.browser_download_url;
          link.textContent = macRow.dataset.shaFile || '.sha256';
          const labelText = macRow.querySelector('.sha-l')?.textContent || 'macOS SHA-256';
          macRow.replaceChildren(Object.assign(document.createElement('span'), { className: 'sha-l', textContent: labelText }), link);
        }
        box.dataset.release = json.tag_name;
        box.dispatchEvent(new Event('release-updated'));
        box.querySelectorAll<HTMLElement>('[data-newer]').forEach(el => { el.hidden = false; });
      }
    })
    .catch(() => {});
}
