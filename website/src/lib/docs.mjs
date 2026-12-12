// 从仓库根目录 docs/guide/*.md 读取全部十篇中文专题文档，作为官网文档中心的单一事实源。
import { readFileSync, existsSync } from 'node:fs';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { marked } from 'marked';

const HERE = dirname(fileURLToPath(import.meta.url));

function findRepoRoot() {
  const starts = [HERE, process.cwd()];
  for (const start of starts) {
    let dir = start;
    for (let i = 0; i < 8; i++) {
      if (existsSync(resolve(dir, 'docs/guide/install-and-upgrade.md'))) {
        return dir;
      }
      const parent = dirname(dir);
      if (parent === dir) break;
      dir = parent;
    }
  }
  return resolve(process.cwd(), '..');
}

export const REPO_ROOT = findRepoRoot();
export const GUIDE_DIR = resolve(REPO_ROOT, 'docs/guide');
export const REPO_BLOB_BASE = 'https://github.com/Promenar/Infinity-Deck/blob/main';

export const DOC_GROUPS = [
  { id: 'start', label: '上手与模型' },
  { id: 'create', label: '智能体与创作' },
  { id: 'work', label: '语音、交互与环境' },
  { id: 'trust', label: '安全与开发' },
];

export const DOC_MANIFEST = [
  {
    slug: 'install-and-upgrade',
    file: 'install-and-upgrade.md',
    group: 'start',
    shortTitle: '安装、升级与迁移',
    summary: '系统要求、APK 与 SHA-256 校验安装、侧载与 Play 差异、跨设备一键扫码同步与加密备份。',
  },
  {
    slug: 'models-and-providers',
    file: 'models-and-providers.md',
    group: 'start',
    shortTitle: '模型与本地推理',
    summary: 'BYOK 多协议接入、OpenRouter OAuth、媒体协议路由、GGUF 端侧推理、用量监控与自动定价。',
  },
  {
    slug: 'agents-and-workflows',
    file: 'agents-and-workflows.md',
    group: 'create',
    shortTitle: '智能体与多步计划',
    summary: '对话型与智能体型、任务计划卡、子代理并行、分支会话、异步交互、后台保活与 MCP。',
  },
  {
    slug: 'creative-studio',
    file: 'creative-studio.md',
    group: 'create',
    shortTitle: '影视短片制作面板',
    summary: '七大制片阶段、角色/场景/道具/声音资产库、多候选对比、ComfyUI 私有流与 FFmpeg 剪辑。',
  },
  {
    slug: 'recording-and-knowledge',
    file: 'recording-and-knowledge.md',
    group: 'work',
    shortTitle: '离线录音与知识库',
    summary: 'Sherpa-ONNX 离线流式听写、说话人声纹库、热词加权、问资料混合检索与知识图谱。',
  },
  {
    slug: 'workspace-craft',
    file: 'workspace-craft.md',
    group: 'work',
    shortTitle: '工作台交互细节',
    summary: '多角色跑团剧场、会话状态面板（StateBoard）、交互画布、防误触口袋锁、壁纸工作室与会话宠物。',
  },
  {
    slug: 'execution-environments',
    file: 'execution-environments.md',
    group: 'work',
    shortTitle: '执行环境与网络',
    summary: '免 Root Alpine Linux 与 PTY 终端、内置 Tailscale、内置多协议代理、SSH/SFTP 与浏览器。',
  },
  {
    slug: 'workspaces',
    file: 'workspaces.md',
    group: 'work',
    shortTitle: '工作区与远程挂载',
    summary: '统一「资源」管理器、三类本地工作区、Git 检视器与多 Worktree、SFTP 远程挂载与传输管理。',
  },
  {
    slug: 'security-privacy',
    file: 'security-privacy.md',
    group: 'trust',
    shortTitle: '密钥与隐私边界',
    summary: 'Android Keystore、防截屏保密输入卡、加密备份、跨设备同步 TLS 保护与 GPL-3.0 合规。',
  },
  {
    slug: 'development',
    file: 'development.md',
    group: 'trust',
    shortTitle: '开发构建与发行',
    summary: '构建前提、多核并行单测与截图门禁、本机签名出包、GitHub Release 文案规范与 ADB 调试桥。',
  },
];

const SLUG_SET = new Set(DOC_MANIFEST.map(item => item.slug));

function slugifyHeading(text) {
  return text
    .trim()
    .toLowerCase()
    .replace(/<[^>]+>/g, '')
    .replace(/[`*_~()[\]{}（）【】「」：:，,。！？?!、/\\]+/g, ' ')
    .trim()
    .replace(/\s+/g, '-') || 'section';
}

export function rewriteDocHref(href) {
  if (!href || href.startsWith('#') || /^[a-z][a-z0-9+.-]*:/i.test(href) || href.startsWith('//')) {
    return href;
  }
  const [rawPath, hash] = href.split('#');
  const suffix = hash ? `#${hash}` : '';
  const cleaned = rawPath.replace(/^\.\//, '');

  if (cleaned === 'README.md') return `/docs/${suffix}`;
  if (cleaned === 'features.md') return `/docs/${suffix}`;
  if (cleaned === '../../CHANGELOG.md' || cleaned === '../CHANGELOG.md') return `/changelog/${suffix}`;
  if (cleaned === '../../README.md') return `/${suffix}`;
  if (cleaned === '../../LICENSE') return `${REPO_BLOB_BASE}/LICENSE${suffix}`;

  const siblingMatch = /^([a-z0-9-]+)\.md$/i.exec(cleaned);
  if (siblingMatch && SLUG_SET.has(siblingMatch[1])) {
    return `/docs/${siblingMatch[1]}/${suffix}`;
  }

  // 其它相对仓库文档（如 ../ARCHITECTURE.md、../distribution-builds.md）指向 GitHub 仓库对应文件
  if (cleaned.startsWith('../')) {
    const repoRel = cleaned.replace(/^(\.\.\/)+/, cleaned.startsWith('../../') ? '' : 'docs/');
    return `${REPO_BLOB_BASE}/${repoRel}${suffix}`;
  }
  return `${REPO_BLOB_BASE}/docs/guide/${cleaned}${suffix}`;
}

function renderGuideMarkdown(rawMarkdown) {
  // 去掉首行 `# 标题`（由页面主标题渲染）与 `> 所属：[使用指南](README.md)` 面包屑行
  const lines = rawMarkdown.split(/\r?\n/);
  let title = '';
  let idx = 0;
  while (idx < lines.length && !lines[idx].trim()) idx++;
  if (idx < lines.length && lines[idx].startsWith('# ')) {
    title = lines[idx].slice(2).trim();
    idx++;
  }
  while (idx < lines.length && !lines[idx].trim()) idx++;
  if (idx < lines.length && lines[idx].startsWith('> 所属：')) {
    idx++;
  }
  const bodyMd = lines.slice(idx).join('\n').trim();

  const toc = [];
  const usedIds = new Map();
  const renderer = new marked.Renderer();

  renderer.heading = function ({ tokens, depth }) {
    const htmlText = this.parser.parseInline(tokens);
    const plain = htmlText.replace(/<[^>]+>/g, '').trim();
    const baseId = slugifyHeading(plain);
    const count = usedIds.get(baseId) || 0;
    usedIds.set(baseId, count + 1);
    const id = count === 0 ? baseId : `${baseId}-${count + 1}`;
    if (depth === 2 || depth === 3) {
      toc.push({ depth, id, text: plain });
    }
    return `<h${depth} id="${id}">${htmlText}</h${depth}>\n`;
  };

  renderer.link = function ({ href, title: linkTitle, tokens }) {
    const text = this.parser.parseInline(tokens);
    const resolved = rewriteDocHref(href || '');
    const isExternal = /^https?:\/\//i.test(resolved);
    const attrs = isExternal ? ' target="_blank" rel="noopener noreferrer"' : '';
    const titleAttr = linkTitle ? ` title="${linkTitle.replace(/"/g, '&quot;')}"` : '';
    return `<a href="${resolved}"${titleAttr}${attrs}>${text}</a>`;
  };

  renderer.table = function (token) {
    const headerCells = token.header
      .map(cell => `<th>${this.parser.parseInline(cell.tokens)}</th>`)
      .join('');
    const rows = token.rows
      .map(
        row =>
          `<tr>${row.map(cell => `<td>${this.parser.parseInline(cell.tokens)}</td>`).join('')}</tr>`,
      )
      .join('\n');
    return `<div class="md-table-wrap"><table><thead><tr>${headerCells}</tr></thead><tbody>${rows}</tbody></table></div>\n`;
  };

  const html = marked.parse(bodyMd, { renderer, gfm: true, breaks: false });
  const plainText = bodyMd
    .replace(/```[\s\S]*?```/g, ' ')
    .replace(/[#>*`|_\[\]()]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();

  return { title, html: String(html), toc, plainText };
}

let cachedDocs = null;

export function getDocs(guideDir = GUIDE_DIR) {
  if (cachedDocs && guideDir === GUIDE_DIR) return cachedDocs;
  const docs = DOC_MANIFEST.map((meta, index) => {
    const filePath = resolve(guideDir, meta.file);
    if (!existsSync(filePath)) {
      throw new Error(`Missing guide markdown file: ${filePath}`);
    }
    const raw = readFileSync(filePath, 'utf-8');
    const parsed = renderGuideMarkdown(raw);
    const groupObj = DOC_GROUPS.find(g => g.id === meta.group);
    return {
      ...meta,
      index,
      groupLabel: groupObj ? groupObj.label : '',
      title: parsed.title || meta.shortTitle,
      html: parsed.html,
      toc: parsed.toc,
      plainText: parsed.plainText,
      url: `/docs/${meta.slug}/`,
      sourceUrl: `${REPO_BLOB_BASE}/docs/guide/${meta.file}`,
    };
  });
  if (guideDir === GUIDE_DIR) cachedDocs = docs;
  return docs;
}

export function getDocBySlug(slug, guideDir = GUIDE_DIR) {
  return getDocs(guideDir).find(doc => doc.slug === slug) || null;
}

export function getCuratedReleaseSummary(versionName) {
  const filePath = resolve(REPO_ROOT, 'docs/release-notes', `v${versionName}.md`);
  if (!existsSync(filePath)) return null;
  const raw = readFileSync(filePath, 'utf-8').trim();
  if (!raw) return null;
  return String(marked.parse(raw, { gfm: true }));
}

export function getSearchIndex(guideDir = GUIDE_DIR) {
  const docs = getDocs(guideDir);
  const items = [
    { title: '首页 · Infinity Deck', group: '导航', summary: '跑在 Android 手机与折叠屏上的开源 AI 工作台', url: '/' },
    { title: '下载与安装包校验', group: '导航', summary: '最新侧载版 APK 下载、SHA-256 校验、会话宠物与官方技能包', url: '/download/' },
    { title: '版本演进与画廊（Changelog）', group: '导航', summary: '最新版本更新亮点、v0.87.0-beta 全套实机画廊、历史宣传片归档与完整更新日志', url: '/changelog/' },
  ];
  for (const doc of docs) {
    items.push({
      title: doc.title,
      group: doc.groupLabel,
      summary: doc.summary,
      url: doc.url,
      keywords: doc.toc.map(h => h.text).join(' ') + ' ' + doc.plainText.slice(0, 600),
    });
    for (const heading of doc.toc) {
      if (heading.depth === 2) {
        items.push({
          title: `${heading.text} · ${doc.shortTitle}`,
          group: doc.groupLabel,
          summary: doc.summary,
          url: `${doc.url}#${heading.id}`,
          keywords: doc.title,
        });
      }
    }
  }
  return items;
}
