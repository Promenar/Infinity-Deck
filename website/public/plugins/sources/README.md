# 开发工具插件的第三方源码与构建材料

适用于开发工具插件版本 1.2.1（版本码 5）。[来源清单](sources.json) 记录每份归档和补丁的固定提交或上游地址、长度、SHA-256 与核对依据。[校验值](SHA256SUMS.txt) 覆盖 14 份源码、配方和补丁。npm 二进制包仅列为版本核对及重新链接参考。

## TinyCC

- Termux 构建配方对应 `1:0.9.28~p20261118`，位于 [termux-packages 的 packages/tcc/build.sh](https://github.com/termux/termux-packages/blob/539314430e71b5691991da50b180a729b181dd49/packages/tcc/build.sh)。完整打包脚本保存在 `termux-packages-53931443.tar.gz`。该版本的包目录只含此配方。
- [TinyCC 对应源码](https://github.com/TinyCC/tinycc/tree/0f004a0883c640528d69a006706f867d56c809e5) 保存在 `tinycc-0f004a08.tar.gz`，许可见归档内的 README 和 COPYING。按配方将每个普通文件的 SHA-256 与相对路径排序再取摘要，结果与配方的源树校验值一致。归档本身的 SHA-256 另见清单。

## sharp WebAssembly

- [sharp 0.35.6](https://github.com/lovell/sharp/tree/7fc8ce09e7ec0f57555ab6dec4f47a0a85a4dea7) 的构建入口见归档内的 `.github/workflows/ci.yml`、`src/binding.gyp`、`npm/wasm32`。对应源码提交与 npm 发布包 `@img/sharp-wasm32` 的 gitHead 一致。插件内 WASM 与 npm 原包同名文件逐字节相同。
- [sharp-libvips 1.3.5](https://github.com/lovell/sharp-libvips/tree/2f980c03e4bdb18da89c4761bfd9828d6b4dd158) 的 `build.sh` 和 `build/wasm.sh` 记录静态库构建入口。配套的 [WASM 开发包](https://registry.npmjs.org/@img/sharp-libvips-dev-wasm32/-/sharp-libvips-dev-wasm32-1.3.5.tgz) 提供头文件和静态库。开发包与发布包均已按 npm 的 SHA-512 校验，两者的 19 项版本清单一致。
- [wasm-vips 构建快照](https://github.com/kleisauke/wasm-vips/tree/ed9b78634ff5aafcee901d300b527d48d2ad55f5) 对应发布时段的上游分支，Dockerfile 与 build.sh 的版本逐项匹配。上游脚本默认取 master，实际构建的提交号未由发布包锁定。此快照是依据时间和完整版本矩阵选取的匹配配方，未验证重新编译或重新链接结果。
- `@img/sharp-wasm32` 的 README 将 GLib 2.91.0、libexif 0.6.26、libheif 1.23.7、libvips 8.18.8 列为 LGPLv3。四份原始源码均按上游 SHA-256 核对。构建涉及 GLib、libvips、Emscripten 与 libjpeg-turbo 的补丁，版本及提交见清单。各项目许可和版权声明见各自源码归档。

## 下载与重新构建

[清单](sources.json) 中的 parts 为本站相对路径，按数组顺序拼接后对照 SHA256SUMS.txt 校验。另附 scientific 模块 orjson 的源代码，以及网络插件的 certifi 纯 Python 源文件归档。可替换依赖，按上游构建脚本重新链接，并用自有密钥为自行构建的宿主及插件签名。Infinity Deck 的安装凭据只用于官方构建，第三方库原有许可与调试修改权保留。

配套声明见 [开发工具](../notices/developer.txt)、[科学计算](../notices/science.txt)、[网络](../notices/network.txt) 与 [办公](../notices/office.txt)。宿主与插件构建脚本位于 [项目仓库](https://github.com/Promenar/Infinity-Deck/tree/main/scripts/plugins/official)。
