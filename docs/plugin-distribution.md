# Android 全局插件与静态分发

## 使用

侧载版在「设置 → 智能体运行 → 插件管理」提供入口。手机逐层进入详情，宽屏并列查看目录和详情。页面打开时检查官方目录，也可手动刷新。只在需要时访问网络，没有后台轮询。未发布目录时显示尚未开放，已有的签名目录保留在本机。

选择插件，查看用途、体积、来源和版本。首次请求安装时，Android 可能要求用户批准安装来源。确认安装后返回页面，手动打开全局开关。更新后、卸载重装后均需重新启用。停用影响后续任务，卸载通过「系统管理」进行。应用内检测到任务占用时阻止进入更新或管理操作。从系统外部直接换包或卸载仍可能中断运行中的任务。

启用范围是当前设备的内置执行环境。原有工作区、会话授权、工具审批和纯聊天限制保持生效。技能包描述工作流程，插件提供可供内置 Shell 和 Python 使用的命令及模块。插件不向会话注入新的工具声明。当前管理页不绑定项目，不自动切换执行环境。共享规划器中的项目锁定、回退与依赖计划为独立能力，尚未接入 Android 安装流程。Linux 模式仍使用自身的软件环境。Play 和桌面端不提供 Android APK 安装入口。

## 信任与版本

- 官网静态源为 `https://infinityware.work/plugins/feed.json`。`website/public/plugins/index.json` 是生成目录的原始数据，客户端仅接受独立签名的 feed。APK 位于 `https://github.com/Promenar/Infinity-Deck/releases/download/<tag>/<filename>.apk`。只接受受限 HTTPS 跳转，不携带账号信息。目录请求不跟随跳转。
- 侧载 APK 内置 `assets/plugins/feed.der` 和 `assets/plugins/apk.sha256`，分别固定目录公钥证书与插件签名证书指纹。签名私钥须保存在仓库外的专用私有目录。目录和 APK 使用不同的密钥。发布前须与目标宿主预置材料核对。更换信任根需另行制定迁移方案。
- 目录签名覆盖修订号、签发时间、失效时间和完整条目。修订号递增，同修订只接受完全相同的签名正文。有效期至多 30 天，期满前必须重新签发，即便内容不变。过期后暂停新下载与新启用，已授权且仍通过本机验证的插件可离线使用。撤下插件后重新签发，设备成功刷新后停止为新任务加载它。离线设备不能立即收到撤销。首次安装和清除应用数据后没有历史修订号。
- 下载时限量并核对 SHA-256，交给系统安装器前再次核对当前目录和文件。校验包名、版本、签名和无代码资源包约束。每次执行复核安装实例、APK 及载荷摘要。插件和宿主同权限执行，官方发布者须审核插件实现、第三方依赖及分发许可。不要将无 DEX 视作无风险。
- 插件 ID 为小写字母开头的字母、数字和下划线组合，最长 63 位。包名为 `com.promenar.infinity.plugin.<id>`。当前接受协议 1、最低 SDK 31、纯 Python wheel、arm64 的 CPython 扩展与独立命令。单个 APK 至多 4 MiB，最多 16 个载荷，每个不超过 1 MiB。命令名沿用 `libdecksum.so → decksum`，扩展沿用 `libpyext_stats.so → stats`。原生命令需有可执行权限，解释器 ABI 须匹配。新 ABI、动态链接依赖或较大插件须独立验收。
- 单个插件应自带所需载荷，不自动安装其他 APK。模块名和命令名须全局唯一。内置路径优先，插件按 ID 排序追加。不同插件提供同名模块可能造成遮蔽，发布时应排查。

## 制作与签名

在仓库根执行。下列变量分别指向本机 SDK 工具、仓外签名目录、待发布的可信源文件和本地输出。APK 使用 RSA PKCS#8 DER 私钥和 DER 证书，目录使用另一套 RSA PEM 私钥与 DER 证书。私钥文件仅本人可读，签名脚本不回显内容。独立插件版本号须递增。请先在隔离位置准备新文件名。

```sh
TRUST=native-ui/app/src/sideload/assets/plugins
CERT_SHA="$(cat "$TRUST/apk.sha256")"
test "$CERT_SHA" = "$(shasum -a 256 "$SIGN_DIR/apk.der" | cut -d' ' -f1)" || exit 1
cmp "$TRUST/feed.der" "$SIGN_DIR/feed.der" || exit 1
python3 -B scripts/plugins/package_plugin.py --id sheets --code 1 --version 1.0.0 \
  --cert "$SIGN_DIR/apk.der" --key "$SIGN_DIR/apk.pk8" --output "$OUT/sheets-1.apk" \
  --build-tools "$BUILD_TOOLS" --android-jar "$ANDROID_HOME/platforms/android-37.0/android.jar" \
  --payload "assets/infinity/sheet.whl=$SHEET_WHEEL" --payload "assets/infinity/xml.whl=$XML_WHEEL"
python3 -B scripts/plugins/catalog.py build --output website/public/plugins/index.json \
  --tag "$PLUGIN_TAG" --cert-sha256 "$CERT_SHA" --build-tools "$BUILD_TOOLS" \
  --apk "sheets=$OUT/sheets-1.apk" --listing sheets "电子表格" "读写工作簿并保留公式和样式。"
python3 -B scripts/plugins/catalog.py verify --index website/public/plugins/index.json \
  --cert-sha256 "$CERT_SHA" --build-tools "$BUILD_TOOLS" --apk "sheets=$DOWNLOADED_APK"
python3 -B scripts/plugins/sign_feed.py --index website/public/plugins/index.json \
  --cert-sha256 "$CERT_SHA" --feed-cert "$TRUST/feed.der" --key "$SIGN_DIR/feed.pem" \
  --revision "$REVISION" --valid-days 14 --output website/public/plugins/feed.json
```

`--listing` 可选，插件名最多 32 字、用途最多 96 字。名称和用途纳入签名。同版本不替换文件或改写条目。下架时从目录移除对应记录，重新签发更高修订。带原生载荷时单独检查 ELF 页对齐与目标设备兼容性。以上命令不上传、不创建标签或 Release、不部署网站。需另行授权后先发布不可变的 APK，回读验证，再更新静态目录。

## 三种实验构建

先设置 ANDROID_HOME 和 JDK 21，备好项目约定的 CPython 归档与 NDK。实验在一个新目录中一次性生成独立签名和固定的办公、运行时载荷。办公插件两个版本包含不同版本的 openpyxl 和相同的 et_xmlfile。运行时插件提供一个 CPython 统计模块和一个本机可执行工具。仅用样本，不带私有文件。本机临时签名只保留在构建进程内和临时目录，结束后不保留私钥。重新生成时请使用干净的实验身份，避免旧签名和新插件混用。

```sh
ROOT="$PWD"
F="$ROOT/native-ui/app/build/pluginLab"
python3 -B scripts/plugins/lab/prepare.py --out "$F"
python3 -B scripts/plugins/catalog.py build --lab --output artifacts/plugin-lab/index.json \
  --cert-sha256 "$(cat "$F/host/lab-cert.txt")" --build-tools "$ANDROID_HOME/build-tools/37.0.0" \
  --apk "office=$F/office1.apk" --apk "runtime=$F/runtime1.apk"
```

在仓库根选择下表的一组模式构建宿主。

```sh
MODE=split
ENVIRONMENT=bare
(cd native-ui && ./gradlew -Pinfinity.executionLab="$ENVIRONMENT" -Pinfinity.pluginLab="$MODE" :app:assembleSideloadDebug)
APK=native-ui/app/build/outputs/apk/sideload/debug/app-sideload-debug.apk
python3 -B scripts/plugins/lab/verify_host.py "$MODE" "$APK" --inputs "$F"
```

| MODE | ENVIRONMENT | 验证对象 |
|---|---|---|
| split | bare | 主 APK 不含 Linux 和样本插件。独立安装后重新探测。 |
| full | bare | 主 APK 集成同一批办公和原生文件，不含 Linux。 |
| linux | linux | 独立 Alpine 运行相同的 Excel 样本。 |

只在专用测试身份上安装，始终核对最终 APK 清单和文件。split 与 full 使用相同的调试宿主包名，交错比较前须保存产物，不能同时安装。系统安装器可能要求用户确认。安装好 split 后先运行 `python3 -B scripts/plugins/lab/probe.py --index artifacts/plugin-lab/index.json`，再安装独立办公与运行时 APK 并复测。切换到 office2.apk 时先刷新清单，验证待更新状态，再更新插件。用 `--hold` 在模块加载后停留四秒以验证运行中移除。Linux 对照只在独立 linuxlab 身份接受 lab.PREPARE 和 lab.OFFICE 两个固定动作，准备阶段安装 Alpine 的 Python。测试完成后清理本轮创建的实验身份。

验收仅涉及独立进程的受控工作区。宿主不接受用户指定命令，不读取用户会话，静态目录由 ADB 放入调试应用。宿主与插件之间没有常驻服务。实验宿主限制每个候选 APK 不超过 4 MiB，最多 16 个载荷文件，每个不超过 1 MiB。这些限制仅用于小型样本。实验入口与正式管理页的启用状态独立。

设备连续发起后台调试广播时可能出现无回执。记录为未测，不纳入耗时。需复测时确认没有正在执行的实验，再运行 `adb shell am force-stop com.promenar.infinity.debug.barelab` 后单次调用 probe.py。该方法只用于独立测试包，结果应标明每次重启实验宿主。

## 管理页与正式执行入口的隔离复测

先按上节准备好输入，使用一个没有日常数据的 ARM64 模拟器。脚本只在临时目录内生成独立身份，用正式封装脚本制作两件样本，公钥供独立调试宿主使用。测试目录不在官网路径，不能用于对外发布。若目录已存在，先另存上次实验材料，避免混用证书。

```sh
python3 -B scripts/plugins/lab/prepare_manager.py --inputs "$F"
test ! -e "$F/host/plugins" && cp -R "$F/manager/assets/plugins" "$F/host/"
(cd native-ui && ./gradlew -Pinfinity.executionLab=bare -Pinfinity.pluginLab=split :app:assembleSideloadDebug)
APK=native-ui/app/build/outputs/apk/sideload/debug/app-sideload-debug.apk
python3 -B scripts/plugins/lab/verify_host.py split "$APK" --inputs "$F"
unzip -p "$APK" assets/plugins/feed.der | cmp - "$F/manager/assets/plugins/feed.der"
HOST=com.promenar.infinity.debug.barelab
adb -s "$TEST_SERIAL" install "$APK"
adb -s "$TEST_SERIAL" shell -T "run-as $HOST sh -c 'mkdir -p no_backup; cat > no_backup/plugin-history.json'" < "$F/manager/plugin-history.json"
adb -s "$TEST_SERIAL" install "$F/manager/office.apk"
adb -s "$TEST_SERIAL" install "$F/manager/runtime.apk"
adb -s "$TEST_SERIAL" shell am start -n "$HOST/com.promenar.infinity.plugins.PluginManagerLabActivity"
adb -s "$TEST_SERIAL" shell am broadcast -n "$HOST/com.promenar.infinity.plugins.PluginExecutionReceiver" -a com.promenar.infinity.pluginlab.EXECUTE
```

验收时比对启用前、页面手动启用两项后、关闭原生插件后及重启后的固定广播结果。启用时应同时返回 `python=true,shell=true`。复测同版本重装时，系统换包后须重新启用。脚本使用本地签名缓存和 ADB 安装，只覆盖正式解析、状态、启用和执行入口。HTTPS、跳转、签名、失效、取消与摘要另有主机测试。真实公网上线验收须独立验证官网、发布资产、系统来源确认和应用内安装返回。
