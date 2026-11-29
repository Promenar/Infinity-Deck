// 全站通用交互：顶栏滚动状态、移动端导航抽屉、主流浏览器语言自适应（默认简体中文）、
// ⌘K 零 CDN 即时检索、实机截图灯箱预览、工作流视图切换与画廊筛选。

const LANG_STORAGE_KEY = 'infinity-deck-lang-pref';
// 当前阶段以简体中文为唯一完整版语言；浏览器语言无法适配已支持语言时一律回落至中文根路径 /
const SUPPORTED_LOCALES = ['zh'] as const;

export function detectPreferredLocale(languages: readonly string[]): (typeof SUPPORTED_LOCALES)[number] {
  for (const raw of languages) {
    const code = (raw || '').toLowerCase();
    if (code.startsWith('zh')) return 'zh';
  }
  return 'zh';
}

// 1. 浏览器语言偏好记录（如用户点击语言链接则记录偏好，否则按浏览器检测且默认简体中文）
(() => {
  const saved = localStorage.getItem(LANG_STORAGE_KEY);
  const langs = navigator.languages?.length ? navigator.languages : [navigator.language || 'zh-CN'];
  const preferred = saved || detectPreferredLocale(langs);
  document.documentElement.dataset.detectedLang = preferred;
  document.querySelectorAll<HTMLAnchorElement>('[data-lang-choice]').forEach(link => {
    link.addEventListener('click', () => {
      const choice = link.dataset.langChoice;
      if (choice) localStorage.setItem(LANG_STORAGE_KEY, choice);
    });
  });
})();

// 2. 顶栏滚动加深与移动端抽屉菜单
const header = document.getElementById('site-header');
const updateHeader = () => {
  if (header) header.classList.toggle('scrolled', window.scrollY > 14);
};
updateHeader();
window.addEventListener('scroll', updateHeader, { passive: true });

const navToggle = document.getElementById('nav-menu-toggle') as HTMLButtonElement | null;
const mobileDrawer = document.getElementById('mobile-nav-drawer');
if (navToggle && mobileDrawer) {
  const setOpen = (open: boolean) => {
    mobileDrawer.hidden = !open;
    navToggle.setAttribute('aria-expanded', open ? 'true' : 'false');
    document.body.classList.toggle('drawer-open', open);
  };
  navToggle.addEventListener('click', () => setOpen(mobileDrawer.hidden));
  mobileDrawer.querySelectorAll('a').forEach(a => a.addEventListener('click', () => setOpen(false)));
  window.addEventListener('keydown', e => {
    if (e.key === 'Escape' && !mobileDrawer.hidden) setOpen(false);
  });
}

// 3. ⌘K 零 CDN 即时站内搜索面板
interface SearchEntry {
  title: string;
  group: string;
  summary: string;
  url: string;
  keywords?: string;
}

const cmdOverlay = document.getElementById('cmd-palette');
const cmdInput = document.getElementById('cmd-input') as HTMLInputElement | null;
const cmdList = document.getElementById('cmd-list');
const cmdIndexEl = document.getElementById('site-search-index');

if (cmdOverlay && cmdInput && cmdList && cmdIndexEl) {
  let entries: SearchEntry[] = [];
  try {
    entries = JSON.parse(cmdIndexEl.textContent || '[]');
  } catch {
    entries = [];
  }
  let activeIdx = 0;
  let currentMatches: SearchEntry[] = entries.slice(0, 10);

  const renderResults = (query: string) => {
    const q = query.trim().toLowerCase();
    currentMatches = q
      ? entries
          .filter(item =>
            `${item.title} ${item.group} ${item.summary} ${item.keywords || ''}`
              .toLowerCase()
              .includes(q),
          )
          .slice(0, 12)
      : entries.slice(0, 10);
    activeIdx = 0;

    if (!currentMatches.length) {
      cmdList.innerHTML = `<div class="cmd-empty">未找到与「${query.replace(/</g, '&lt;')}」匹配的文档或页面</div>`;
      return;
    }
    cmdList.innerHTML = currentMatches
      .map(
        (item, idx) => `
      <a class="cmd-item${idx === 0 ? ' active' : ''}" href="${item.url}" data-cmd-idx="${idx}">
        <span class="cmd-item-group">${item.group}</span>
        <span class="cmd-item-body">
          <strong>${item.title}</strong>
          <small>${item.summary}</small>
        </span>
      </a>`,
      )
      .join('');
  };

  const openCmd = () => {
    cmdOverlay.hidden = false;
    document.body.classList.add('modal-open');
    renderResults(cmdInput.value);
    requestAnimationFrame(() => {
      cmdInput.focus();
      cmdInput.select();
    });
  };
  const closeCmd = () => {
    cmdOverlay.hidden = true;
    document.body.classList.remove('modal-open');
  };

  document.querySelectorAll('[data-open-search]').forEach(btn => btn.addEventListener('click', openCmd));
  cmdOverlay.addEventListener('click', e => {
    if (e.target === cmdOverlay || (e.target as HTMLElement).closest('[data-close-search]')) closeCmd();
  });
  cmdInput.addEventListener('input', () => renderResults(cmdInput.value));

  window.addEventListener('keydown', e => {
    if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
      e.preventDefault();
      if (cmdOverlay.hidden) openCmd();
      else closeCmd();
      return;
    }
    if (cmdOverlay.hidden) return;
    if (e.key === 'Escape') {
      e.preventDefault();
      closeCmd();
    } else if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      if (!currentMatches.length) return;
      activeIdx = (activeIdx + (e.key === 'ArrowDown' ? 1 : -1) + currentMatches.length) % currentMatches.length;
      cmdList.querySelectorAll('.cmd-item').forEach((el, i) => {
        el.classList.toggle('active', i === activeIdx);
        if (i === activeIdx) el.scrollIntoView({ block: 'nearest' });
      });
    } else if (e.key === 'Enter') {
      const target = currentMatches[activeIdx];
      if (target) {
        e.preventDefault();
        window.location.href = target.url;
      }
    }
  });
}

// 4. 实机截图灯箱（零裁切全清查看）
const lightbox = document.getElementById('shot-lightbox');
const lightboxImg = document.getElementById('lightbox-img') as HTMLImageElement | null;
const lightboxCap = document.getElementById('lightbox-caption');

if (lightbox && lightboxImg && lightboxCap) {
  const openLightbox = (src: string, alt: string) => {
    lightboxImg.src = src;
    lightboxImg.alt = alt;
    lightboxCap.textContent = alt;
    lightbox.hidden = false;
    document.body.classList.add('modal-open');
  };
  const closeLightbox = () => {
    lightbox.hidden = true;
    lightboxImg.src = '';
    document.body.classList.remove('modal-open');
  };

  document.addEventListener('click', e => {
    const trigger = (e.target as HTMLElement | null)?.closest<HTMLElement>('[data-lightbox-src]');
    if (!trigger) return;
    const src = trigger.dataset.lightboxSrc;
    const alt = trigger.dataset.lightboxAlt || '';
    if (src) {
      e.preventDefault();
      openLightbox(src, alt);
    }
  });
  lightbox.addEventListener('click', e => {
    if (e.target === lightbox || (e.target as HTMLElement).closest('[data-close-lightbox]')) closeLightbox();
  });
  window.addEventListener('keydown', e => {
    if (e.key === 'Escape' && !lightbox.hidden) closeLightbox();
  });
}

// 5. 工作流画框子视图切换器（例如 剪辑时间线 / 角色资产库）
document.querySelectorAll<HTMLElement>('[data-view-switcher]').forEach(container => {
  const buttons = [...container.querySelectorAll<HTMLButtonElement>('[data-view-idx]')];
  const img = container.querySelector<HTMLImageElement>('[data-view-img]');
  const trigger = container.querySelector<HTMLElement>('[data-lightbox-src]');
  const frame = container.querySelector<HTMLElement>('[data-view-frame]');
  if (!buttons.length || !img) return;
  buttons.forEach(btn => {
    btn.addEventListener('click', () => {
      const src = btn.dataset.src || '';
      const alt = btn.dataset.alt || '';
      const aspect = btn.dataset.aspect || 'inner';
      buttons.forEach(b => b.setAttribute('aria-pressed', b === btn ? 'true' : 'false'));
      img.src = src;
      img.alt = alt;
      if (trigger) {
        trigger.dataset.lightboxSrc = src;
        trigger.dataset.lightboxAlt = alt;
      }
      if (frame) frame.dataset.aspect = aspect;
    });
  });
});

// 6. 演进画廊分组筛选（/changelog/）
document.querySelectorAll<HTMLElement>('[data-gallery-filter]').forEach(bar => {
  const targetId = bar.dataset.galleryFilter;
  const grid = targetId ? document.getElementById(targetId) : null;
  if (!grid) return;
  const buttons = [...bar.querySelectorAll<HTMLButtonElement>('[data-filter]')];
  const cards = [...grid.querySelectorAll<HTMLElement>('[data-group]')];
  buttons.forEach(btn => {
    btn.addEventListener('click', () => {
      const val = btn.dataset.filter || 'all';
      buttons.forEach(b => b.setAttribute('aria-pressed', b === btn ? 'true' : 'false'));
      cards.forEach(card => {
        card.hidden = val !== 'all' && card.dataset.group !== val;
      });
    });
  });
});

// 7. 文档中心右侧本页目录 Scroll-Spy
const tocLinks = [...document.querySelectorAll<HTMLAnchorElement>('.doc-toc a[href^="#"]')];
if (tocLinks.length && 'IntersectionObserver' in window) {
  const targets = tocLinks
    .map(a => document.getElementById(a.getAttribute('href')!.slice(1)))
    .filter((el): el is HTMLElement => !!el);
  const io = new IntersectionObserver(
    entries => {
      for (const entry of entries) {
        if (entry.isIntersecting) {
          const id = entry.target.id;
          tocLinks.forEach(a => a.classList.toggle('active', a.getAttribute('href') === `#${id}`));
        }
      }
    },
    { rootMargin: '-84px 0px -70% 0px', threshold: 0 },
  );
  targets.forEach(el => io.observe(el));
}
