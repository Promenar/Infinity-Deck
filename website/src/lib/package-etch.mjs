const valid = value => typeof value === 'string' && /^[a-f\d]{64}$/i.test(value);

export function shortDigest(value) {
  return valid(value) ? value.slice(0, 8) + ' … ' + value.slice(-8) : '';
}

// 每个十六进制位对应一条刻线，两行分别属于 APK 和 DMG。
export function etching(apk, mac) {
  const bytes = new Uint8Array(128);
  [apk, mac].forEach((value, row) => {
    if (!valid(value)) return;
    for (let i = 0; i < 64; i++) bytes[row * 64 + i] = parseInt(value[i], 16) * 17;
  });
  return bytes;
}
