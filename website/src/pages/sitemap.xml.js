import { DOC_MANIFEST } from '../lib/docs.mjs';

export function GET({ site }) {
  const paths = [
    '/',
    '/download/',
    '/docs/',
    ...DOC_MANIFEST.map(doc => `/docs/${doc.slug}/`),
    '/changelog/',
  ];
  const entries = paths.map(path => {
    const url = new URL(path, site).href;
    const alternates = [
      `<xhtml:link rel="alternate" hreflang="zh-CN" href="${url}"/>`,
      `<xhtml:link rel="alternate" hreflang="x-default" href="${url}"/>`,
    ].join('');
    return `<url><loc>${url}</loc>${alternates}</url>`;
  });
  return new Response(`<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">
${entries.join('\n')}
</urlset>
`, { headers: { 'Content-Type': 'application/xml; charset=utf-8' } });
}
