import { test } from 'node:test';
import assert from 'node:assert/strict';
import { etching, shortDigest } from '../src/lib/package-etch.mjs';

test('光匣按原顺序逐位刻印两个平台的摘要，保留开头的零', () => {
  const apk = '0123456789ABCDEF'.repeat(4);
  const mac = 'f'.repeat(64);
  const rows = etching(apk, mac);
  assert.equal(rows.length, 128);
  assert.deepEqual(Array.from(rows.slice(0, 16)), Array.from({ length: 16 }, (_, i) => i * 17));
  assert.ok(rows.slice(64).every(v => v === 255));
  assert.equal(shortDigest(apk), '01234567 … 89ABCDEF');
});

test('无摘要时保留独立平台，缺失、截断或被链接替换的校验值不显示刻纹', () => {
  for (const bad of [null, undefined, '', '0'.repeat(63), 'k'.repeat(64), '下载新版 APK .sha256']) {
    const rows = etching('1'.repeat(64), bad);
    assert.equal(rows[63], 17);
    assert.ok(rows.slice(64).every(v => v === 0));
    assert.equal(shortDigest(bad), '');
  }
});
