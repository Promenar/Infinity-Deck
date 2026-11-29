import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  DOC_MANIFEST,
  REPO_ROOT,
  getDocs,
  getDocBySlug,
  getCuratedReleaseSummary,
  getSearchIndex,
  rewriteDocHref,
} from '../src/lib/docs.mjs';
import { versioned } from '../src/lib/asset.mjs';
import { WORKFLOWS, CRAFT_DETAILS, V087_GALLERY, LEGACY_MILESTONES } from '../src/data/gallery.mjs';

const FORBIDDEN_PUBLIC_TERMS = [
  '熏黑玻璃',
  '熏黑',
  '黑曜石',
  '光轨胶囊',
  '暗室光学',
  '方案 C',
  '工程甲板',
  '逐条审批',
];

test('全部十篇中文指南均能从 docs/guide 正常加载并提取目录', () => {
  const docs = getDocs();
  assert.equal(docs.length, 10);
  for (const meta of DOC_MANIFEST) {
    const doc = getDocBySlug(meta.slug);
    assert.ok(doc, `缺少文档：${meta.slug}`);
    assert.ok(doc.title.length > 0);
    assert.ok(doc.html.includes('<h2'), `${meta.slug} 应包含二级标题`);
    assert.ok(doc.toc.length > 0, `${meta.slug} 应生成本页目录`);
  }
});

test('文档相对链接改写规则覆盖站内指南、日志与仓库根文件', () => {
  assert.equal(rewriteDocHref('creative-studio.md'), '/docs/creative-studio/');
  assert.equal(rewriteDocHref('./workspace-craft.md#stateboard'), '/docs/workspace-craft/#stateboard');
  assert.equal(rewriteDocHref('README.md'), '/docs/');
  assert.equal(rewriteDocHref('../../CHANGELOG.md'), '/changelog/');
  assert.equal(rewriteDocHref('../../README.md'), '/');
  assert.match(rewriteDocHref('../ARCHITECTURE.md'), /^https:\/\/github\.com\/Promenar\/Infinity-Deck\/blob\/main\/docs\/ARCHITECTURE\.md$/);
  assert.equal(rewriteDocHref('https://example.com'), 'https://example.com');
});

test('站内搜索索引覆盖全部核心页面与十篇专题文档', () => {
  const items = getSearchIndex();
  const urls = new Set(items.map(i => i.url));
  assert.ok(urls.has('/'));
  assert.ok(urls.has('/download/'));
  assert.ok(urls.has('/changelog/'));
  for (const meta of DOC_MANIFEST) {
    assert.ok(urls.has(`/docs/${meta.slug}/`), `搜索索引缺少 /docs/${meta.slug}/`);
  }
});

test('v0.87.0-beta 精简发布说明可从 docs/release-notes 加载', () => {
  const html = getCuratedReleaseSummary('0.87.0-beta');
  assert.ok(html && html.length > 80);
});

test('画廊与首页引用的全部媒体文件均真实存在且可通过 versioned() 哈希校验', () => {
  const publicDir = resolve(REPO_ROOT, 'website/public');
  const paths = new Set();
  for (const wf of WORKFLOWS) {
    for (const v of wf.views) paths.add(v.image);
  }
  for (const c of CRAFT_DETAILS) {
    for (const v of c.views) paths.add(v.image);
  }
  for (const g of V087_GALLERY) paths.add(g.image);
  for (const m of LEGACY_MILESTONES) {
    if (m.shots) m.shots.forEach(s => paths.add(s.image));
    if (m.poster) paths.add(m.poster);
    if (m.video && existsSync(resolve(publicDir, m.video.replace(/^\//, '')))) {
      paths.add(m.video);
    }
  }
  assert.ok(paths.size >= 22);
  for (const p of paths) {
    const out = versioned(p, publicDir);
    assert.match(out, /\?v=[0-9a-f]{10}$/, `媒体文件校验失败：${p}`);
  }
});

test('对外公开文案（README、十篇指南、精简 Release 说明、画廊数据）不含内部视觉黑话与禁用表述', () => {
  const releaseNotesDir = resolve(REPO_ROOT, 'docs/release-notes');
  const releaseNotesFiles = readdirSync(releaseNotesDir)
    .filter(name => name.endsWith('.md'))
    .map(name => resolve(releaseNotesDir, name));
  assert.ok(releaseNotesFiles.length >= 2, '应包含精简 Release 说明文件');
  const targets = [
    resolve(REPO_ROOT, 'README.md'),
    ...releaseNotesFiles,
    resolve(REPO_ROOT, 'website/src/data/gallery.mjs'),
    ...DOC_MANIFEST.map(m => resolve(REPO_ROOT, 'docs/guide', m.file)),
  ];
  for (const file of targets) {
    const content = readFileSync(file, 'utf8');
    for (const term of FORBIDDEN_PUBLIC_TERMS) {
      assert.equal(
        content.includes(term),
        false,
        `对外公开文件 ${file} 不应包含禁用表述「${term}」`,
      );
    }
  }
});
