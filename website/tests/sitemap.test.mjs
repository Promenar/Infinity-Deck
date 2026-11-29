import test from 'node:test';
import assert from 'node:assert/strict';
import { GET as sitemap } from '../src/pages/sitemap.xml.js';
import { GET as robots } from '../src/pages/robots.txt.js';
import { DOC_MANIFEST } from '../src/lib/docs.mjs';

const site = new URL('https://example.com/');

test('sitemap 收录全部中文正式页面（含十篇专题文档）且不包含错误页或英文桥接页', async () => {
  const xml = await sitemap({ site }).text();
  const urls = [...xml.matchAll(/<loc>(.*?)<\/loc>/g)].map(match => match[1]);
  const expectedCount = 4 + DOC_MANIFEST.length;
  assert.equal(new Set(urls).size, expectedCount);
  assert.equal(urls.length, expectedCount);
  assert.ok(
    urls.every(
      url => new URL(url).origin === site.origin && !url.includes('/404/') && !url.includes('/en/'),
    ),
  );
  const required = [
    '/',
    '/download/',
    '/docs/',
    '/changelog/',
    ...DOC_MANIFEST.map(doc => `/docs/${doc.slug}/`),
  ];
  for (const path of required) {
    const canonical = new URL(path, site).href;
    const entry = xml.split('<url>').find(part => part.startsWith(`<loc>${canonical}</loc>`));
    assert.ok(entry, canonical);
    assert.ok(entry.includes(`hreflang="zh-CN" href="${canonical}"`));
    assert.ok(entry.includes(`hreflang="x-default" href="${canonical}"`));
  }
});

test('robots 使用构建站点的 sitemap 地址', async () => {
  assert.match(await robots({ site }).text(), /^Sitemap: https:\/\/example\.com\/sitemap\.xml$/m);
});
