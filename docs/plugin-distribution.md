# Android 全局插件与静态分发

## 官网运维

目录与技能共用官网，不触发主应用 Release。目录修订 7 的失效时间为 2027-02-01 12:01:22（北京时间）。换版或续签时先检查线上签名和修订号，递增修订号，禁止将旧目录直接覆盖到新版本之上。目录撤回要签发更高修订号。首次上线和换包使用独立保管的签名候选、完整 APK 和来源归档。分块与 APK 均不进入产品 Git。

```sh
# 从本地签名候选迁入官网。仅续签时跳过此行。
python3 -B scripts/plugins/site_objects.py prepare --source "$INFINITY_PLUGIN_APK_DIR" --revision "$NEXT"
trust=native-ui/app/src/sideload/assets/plugins
python3 -B scripts/plugins/sign_feed.py --protocol 2 --revision "$NEXT" --valid-days 30 \
  --index website/public/plugins/index-v2.json --output website/public/plugins/feed-v2.json \
  --cert-sha256 "$(cat "$trust/apk.sha256")" --feed-cert "$trust/feed.der" --key "$KEY_DIR/feed.pem"
python3 -B -m unittest discover -s scripts/plugins
cd website
npm test && npm run build
```

本地构建前导出两个绝对路径环境变量。INFINITY_PLUGIN_APK_DIR 指向四个完整 APK，INFINITY_PLUGIN_SOURCE_DIR 指向 [清单](../website/public/plugins/sources/sources.json) 中同名来源归档。未设置时构建脚本从官网取回材料，按长度与 SHA-256 核验。构建失败不得部署。换包时同步上游来源、补丁与版权声明。检查 [来源说明](https://infinityware.work/plugins/sources/README.md) 和 notices 目录。发布经授权后按官网部署流程上传 dist，核验线上签名文件与本地一致，再从线上完整恢复所有文件，真机验证安装交接。线上异常时保留本地归档，使用更高修订号修正目录。旧包恢复需重新构建更高版本码的插件。

## 使用

侧载版在「设置 → 智能体运行 → 插件管理」提供入口。列表行尾可直接安装或更新，下载期间同一位置显示进度环，点按即可取消本项。点行标题仍可查看详情，宽屏并列查看目录和详情。页面打开时检查官方目录，也可手动刷新。只在需要时访问网络，没有后台轮询。首批目录包含网络请求、文档处理、数值与图像、开发工具。

刷新目录和开始下载时分别读取内置代理状态。已有运行中的代理时通过内置代理连接，未启用或没有可用端点时直接连接，无需先测速。一次下载固定线路，代理异常时保留失败反馈，恢复代理或关闭代理后可重试。

选择插件，查看用途、体积、来源和版本。首次请求安装时，Android 可能要求用户批准安装来源。确认安装后返回页面，手动打开全局开关。更新后、卸载重装后均需重新启用。停用影响后续任务，卸载通过「系统管理」进行。应用内检测到任务占用时阻止进入更新或管理操作。从系统外部直接换包或卸载仍可能中断运行中的任务。

启用范围是当前设备的内置执行环境。原有工作区、会话授权、工具审批和纯聊天限制保持生效。技能包描述工作流程，插件提供可供内置 Shell 和 Python 使用的命令及模块。插件不向会话注入新的工具声明。当前管理页不绑定项目，不自动切换执行环境。共享规划器中的项目锁定、回退与依赖计划为独立能力，尚未接入 Android 安装流程。Linux 模式仍使用自身的软件环境。Play 和桌面端不提供 Android APK 安装入口。

## 信任与版本

- 新版先读取 `https://infinityware.work/plugins/feed-v2.json`。仅在该地址返回 404 且本机从未接受新版目录时尝试同目录的 `feed.json`。签名绑定协议地址，过期、签名错误和已接入新版后禁止降级。新版索引为 `website/public/plugins/index-v2.json`，旧协议保留 `index.json`。客户端只信任独立签名的目录。官网安装包按整包 SHA-256 寻址，首块为 `https://infinityware.work/plugins/objects/<sha256>/0.bin`，从 0 递增，每块 16 MiB，尾块按余量。逐块核验长度，整包流式核验摘要，不接收重定向。原有 GitHub 地址继续支持，相同版本仅允许所有其它字段不变时从原地址迁往官网。
- 侧载 APK 内置 `assets/plugins/feed.der` 和 `assets/plugins/apk.sha256`，分别固定目录公钥证书与插件签名证书指纹。签名私钥须保存在仓库外的专用私有目录。目录和 APK 使用不同的密钥。发布前须与目标宿主预置材料核对。更换信任根需另行制定迁移方案。
- 目录签名覆盖修订号、签发时间、失效时间和完整条目。修订号递增，同修订只接受完全相同的签名正文。有效期至多 30 天，期满前必须重新签发，即便内容不变。过期后暂停新下载与新启用，已授权且仍通过本机验证的插件可离线使用。撤下插件后重新签发，设备成功刷新后停止为新任务加载它。离线设备不能立即收到撤销。首次安装和清除应用数据后没有历史修订号。
- 下载时限量并核对 SHA-256，交给系统安装器前再次核对当前目录和文件。校验包名、版本、签名和无代码资源包约束。每次执行核对安装身份、签名、版本、路径和授权。只读系统安装实例未变时可复用进程内的整包与原生文件核验记录，wheel 每次独立提取和核验。插件和宿主同权限执行，官方发布者须审核插件实现、第三方依赖及分发许可。不要将无 DEX 视作无风险。
- 插件 ID 为小写字母开头的字母、数字和下划线组合，最长 63 位。包名为 `com.promenar.infinity.plugin.<id>`。最低 SDK 31。旧协议 1 限制单个 APK 至多 4 MiB、16 个载荷、每个 1 MiB，仅用于兼容旧宿主。协议 2 不沿用这三项配额。命令名沿用 `libdecksum.so → decksum`，扩展沿用 `libpyext_stats.so → stats`。原生命令需有可执行权限，解释器 ABI 须匹配。新 ABI、动态链接依赖或较大插件须独立验收。
- 单个插件应自带所需载荷，不自动安装其他 APK。模块名和命令名须全局唯一。内置路径优先，插件按 ID 排序追加。不同插件提供同名模块可能造成遮蔽，发布时应排查。

## 首批本地候选

| ID | 随包提供 | 能力边界 |
|---|---|---|
| network | requests、urllib3、certifi、idna、charset-normalizer | 依赖设备联网、DNS 与 TLS 信任 |
| office | openpyxl、et-xmlfile、XlsxWriter、pypdf、docx2txt、defusedxml | 表格读写、PDF 处理、DOCX 文本提取，不含办公软件或 OCR |
| science | NumPy、pandas、SciPy、Matplotlib、Pillow、lxml.etree、orjson、tabulate、PyPNG | arm64，CPython 3.14，见下方构建与能力范围 |
| developer | Node.js、npm、npx、TinyCC、esbuild、sharp，保留 deckjs、PPCI、legacy-cgi | arm64，支持 npm 脚本、本机 C 编译和内存链接运行。需要支持命令短名的宿主 |

从仓库根执行。先准备依赖和命令，离线阶段使用本地签名工具。输入目录须来自可信构建，输出目录须为新目录。脚本只生成本机候选，候选 URL 和修订号不表示已经发布。正式发布前还须核对每项依赖许可、ABI、宿主和签名目录的历史版本。

```sh
python3 -B scripts/plugins/official/build.py --fetch --cache "$CACHE"
python3 -B scripts/plugins/official/quickjs.py --out "$JS"
python3 -B scripts/plugins/official/build.py --previous "$PREVIOUS" --cache "$CACHE" --quickjs "$JS" --sign-dir "$SIGN_DIR" --out "$OUT"
python3 -B -m unittest discover -s scripts/plugins/official
```

协议 2 使用 `--protocol 2` 制作插件、验证索引和签发 `feed-v2.json`。APK 内载荷必须直存，下载、交接、执行都校验实际文件。下载前检查临时目录空间，加载 wheel 时再次检查空间。原生文件由系统安装器解包，安装容量由系统判断。签名目录元数据仍限 512 KiB，单包摘要清单按实际路径长度和摘要计算，APK 还受 ZIP 格式与系统安装器约束。新建或更新的插件需要用户手动启用。

NumPy 的 Android wheel 拆成纯 Python 资源与安装库。包内子模块以 `libpymod_包.模块.so` 存储，依赖保留哈希后缀。加载器只为同一 wheel 的父包提供匹配的扩展。PPCI 从 wheel 读取内置语法资源，附带原始许可证。QuickJS 的版权和许可证可通过 `deckjs --license` 查看。

## 科学计算和开发工具本地候选

目录修订 6，science 1.2.0（4）、developer 1.2.1（5）。仅支持 arm64。使用签名历史和完整旧版 APK，校验完成后在新目录生成候选，不对外发布。已签过的同版 APK 必须复用原件。

- 科学计算支持 NumPy、pandas、Pillow、lxml.etree、orjson、SciPy 和 Matplotlib。Pillow 支持 JPEG、PNG、FreeType。Matplotlib 使用 Agg 离屏绘图，将随包字体等数据按进程临时展开。未包含桌面窗口后端。lxml 仅含 etree。
- SciPy 使用锁定的 Termux CPython 3.14 归档。依赖包括 OpenBLAS、libc++ 及从静态库重链接的复数数学库。通过 patchelf 更名并调整依赖，使用 16 KiB 段对齐。原生扩展仍由系统安装器部署。图像、绘图与数值模块仅对已测场景作兼容承诺。
- 开发工具提供 Android arm64 esbuild 命令及同版本 JS 接口、Node 内置 SQLite 和 sharp 官方 WebAssembly 版本。CommonJS 项目通过 NODE_PATH 补充模块，项目本地依赖继续优先。内置 esbuild 路径只提供给随包适配的接口。ESM 项目宜使用 createRequire 或项目本地依赖。sharp 在主线程使用，支持范围及速度与原生 libvips 存在差异。
- 第三方材料随各自插件附带，公开分发前还需核对许可、对应源码和再分发要求。This software is based in part on the work of the Independent JPEG Group. Portions of this software are copyright © 2026 The FreeType Project (https://freetype.org). All rights reserved.

构建环境为 Android CPython 3.14.8、NDK 28.2.13676358、Build Tools 37.0.0、CMake 3.22.1、JDK 21、宿主 Python 3.15、patchelf 0.19.3。先设置 ANDROID_HOME 和 PATH。PREVIOUS 为科学计算和开发工具版本码均为 3 的基线，或均为 4 的本地中间版本。后者保留已签 science。构建阶段仅使用摘要匹配的缓存。

```sh
python3 -B scripts/plugins/official/ecology.py --fetch --cache "$CACHE"
python3 -B scripts/plugins/official/ecology.py --cache "$CACHE" --previous "$PREVIOUS" --ndk "$NDK" --sign-dir "$SIGN_DIR" --out "$OUT"
python3 scripts/ci/check-native-page-alignment.py "$OUT/science-4.apk" "$OUT/developer-5.apk"
```

## 插件版本与识别

目录修订 3 生成开发工具 1.1.1（版本码 3），网络、文档、数值与图像均为 1.0.1（版本码 2）。`$PREVIOUS` 需含上一版签名的 `feed-v2.json`、对应的 `index.json` 和原始 APK。先校验目录签名、修订递增、索引条目、每个 APK 的签名与摘要。只有首次构建才能用 `--fresh`。更新须递增目录修订和变更插件版本，禁止同版本换包。新候选尚未向外发布。

插件复用主应用图标的前景密度资源、径向背景与单色路径。右下角用经纬网、文档、锥形瓶和终端分别区分四类插件，其它 ID 用拼图。在安装器和系统管理中显示，不增加桌面启动入口。

## 项目依赖

插件在设备上安装并全局启用，给符合条件的内置执行任务提供工具和库。项目依赖随项目声明与锁文件管理。优先使用现有依赖，经授权后由智能体通过常规命令工具安装缺少的包，遵守会话审批和网络策略。

- 侧载内置模式可用 `pip install --target .deps/py --only-binary=:all: -r requirements.txt`，需审批的工作区执行可复用根目录下通过校验的 `.deps/py`。Linux 使用自身的 `python3 -m pip`，常规 shell 安装默认以工作区为目标。虚拟环境、显式目标优先，子进程、绝对路径和嵌套 shell 应显式给出目标。安装与使用分开调用。只读免批命令不自动加载项目模块。不要混用两套环境编译产生的二进制文件。
- 开发工具插件提供 Node.js 与 npm。为当前项目安装已核对来源的明确版本，默认建议 `--ignore-scripts`。保留项目锁文件，复用前核对版本和功能。安装脚本、原生插件、其它平台预编译文件各有独立的兼容性和信任要求。
- 既有插件不能覆盖的 Android 原生扩展需按 ABI 与解释器版本单独适配。安装成功后仍需实际执行代表性操作。没有实现后台静默安装、全量镜像或通用原生包兼容。

## 开发工具插件

内置模式使用标准命令名。先检查实际命令是否可见。普通 Node 子进程、项目本地依赖和脚本不要求设备安装 Termux 或 Linux。npm 的外部依赖和生命周期脚本仍受 Android 平台、网络、项目授权及工具可用性约束。安装来源不可信的依赖前应审阅脚本。

```sh
node --version
npm --version
npm --offline test
cc -run main.c
cc -c calc.c -o calc.o
cc -c main.c -o main.o
ccrun calc.o main.o -- 100
cc calc.o main.o -o app
```

`cc` 和 `tcc` 使用 TinyCC。最后一条命令输出 ARM64 ELF。Android 对应用可写目录的直接执行有[平台限制](https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission)。`ccrun` 将源文件或可重定位目标文件在编译器进程中链接运行，不能用来启动任意已有可执行文件。编译器与完整 GCC、C++、调试器和原生 npm 扩展构建环境的兼容性需要逐项验证。

- 依赖从 [Termux 主仓](https://packages.termux.dev/apt/termux-main/) 获取。版本、文件名、大小和 SHA-256 锁定在 `scripts/plugins/official/native_sources.json`。更新锁定数据前用上游 keyring 验证 InRelease 和 Packages 索引。离线构建复核每个包的摘要和原生依赖闭包，保留软件包附带的许可文本。配套许可和源码按下方官网流程同步。
- 协议 2 的 `libdeckcmd_<名>.so` 追加命令短名并保留旧名称，`libdeckpriv_<名>.so` 仅供启动器使用，`libdeckdep_<原名十六进制>.so` 对应独立的动态库链接目录。插件通过 `INFINITY_PLUGIN_<id>_LIB` 和 `INFINITY_PLUGIN_<id>_DATA` 定位依赖与已验证的资源归档。仅启动器为子进程设置库路径，不改变外层 Shell 的全局搜索路径。未支持此约定的旧实验宿主虽然也声明协议 2，但不能提供上述短名，须先更新宿主。
- npm 的 JS 文件和 C 的系统头文件按调用解开到独立临时目录。完成或收到正常终止信号时释放，强制杀进程可能留下缓存。工具不常驻，安装后不自动执行项目脚本。

## 协议 1 制作与签名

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

验收仅涉及独立进程的受控工作区。宿主不接受用户指定命令，不读取用户会话，静态目录由 ADB 放入调试应用。宿主与插件之间没有常驻服务。旧版实验广播限制每个候选 APK 不超过 4 MiB，最多 16 个载荷文件，每个不超过 1 MiB。这些限制仅用于小型样本。实验入口与正式管理页的启用状态独立。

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

## 协议 2 隔离基准

使用上文三种实验构建中的 split 和 linux。先按实验步骤生成基础输入，确保 `$F/host/plugins` 不存在。独立核对两份宿主 APK 内的 `assets/plugins/feed.der`、`assets/plugins/apk.sha256` 与产品公开材料逐字节相同。不要将管理页实验的临时信任根混用到此流程。使用指定设备，先检查六个测试包名都未占用。每次构建后另存并验证对应 APK。

1. 在本机执行下方命令生成签名缓存。ADB 只将缓存写入独立 barelab 的私有目录。安装候选和两个测试宿主时保留系统安全验证，不自动打开任何日常应用的插件。
2. 对 barelab 先运行 `lab.RUN`，再执行一次 `lab.ENABLE`，确认四项都启用后重复 `lab.RUN`。linuxlab 先执行 `lab.PREPARE`，等到环境就绪再执行 `lab.RUN`。Linux 安装 Python 与 Node.js，不挂载内置插件。固定样本对公网仅访问 PyPI 的公开元数据，不使用用户凭据。
3. 每次发起动作前将上一次的回执另存，确认没有进行中的样本。动作结束后以 `run-as` 读取新生成的 `files/bench.json`。执行时长包括解释器、插件装载、网络等待及失败路径，不可用作不同工作量的性能排名。验收后仅卸载本轮新建的临时身份。

```sh
PYTHONPATH=scripts/plugins/lab python3 -B - "$OUT" <<'PY'
import json, pathlib, sys
from prepare_manager import offline_history
root = pathlib.Path(sys.argv[1])
sha = pathlib.Path("native-ui/app/src/sideload/assets/plugins/apk.sha256").read_text().strip()
with (root / "plugin-history.json").open("x") as f:
    f.write(offline_history(json.loads((root / "index.json").read_text()),
                            (root / "feed-v2.json").read_text(), sha))
PY
HOST=com.promenar.infinity.debug.barelab
adb -s "$TEST_SERIAL" shell am force-stop "$HOST"
adb -s "$TEST_SERIAL" shell -T "run-as $HOST sh -c 'mkdir -p no_backup; cat > no_backup/plugin-history.json'" < "$OUT/plugin-history.json"
adb -s "$TEST_SERIAL" shell am start -W -n "$HOST/com.promenar.infinity.plugins.PluginBenchActivity" -a lab.RUN
adb -s "$TEST_SERIAL" shell run-as "$HOST" cat files/bench.json
```


### 开发工具回归

运行 `lab.TOOLS` 检查 Node 子进程、npm 离线脚本和本地依赖，分别记录编译生成 ELF、直接执行、源码运行、双目标文件运行和错误诊断。以逐项 `ok` 判定，外层退出码只表示采集脚本执行情况。独立 Linux 宿主先用 `lab.PREPARE` 配置 Python 和 Node.js 并采样，再用 `lab.BUILD` 调用应用包管理器安装 `build-base` 并复测。此动作会访问已配置的软件源，仅限专用测试身份。

### 软件包生态与模型决策回归

限两个独立的调试身份，禁止指向日常应用。内置宿主按 `split` 构建并启用 developer，Linux 宿主执行 `lab.PREPARE` 和 `lab.BUILD`。复核宿主内的 `assets/ecosystem.py` 与源文件一致。对公网请求仅使用合成工作区、公开软件包和单独授权的模型。

1. `lab.FIXED` 在新目录按固定次序安装、执行和核对依赖。停止对应宿主进程后以 `lab.REUSE` 只重跑两组导入与调用。重复新测保留上一轮目录至测试身份回收。工作区和 HOME 独立，设备与软件包管理器缓存可能复用。
2. 模型试验须获临时回环和转发授权。指定唯一 `ANDROID_SERIAL`，确认两个隔离身份可用及 OpenCode Go 已认证，运行 `python3 -B scripts/plugins/lab/ecosystem_relay.py`，就绪后逐台执行 `lab.AGENT`、停止对应进程、再执行 `lab.RETEST`。设备端回环口为 19373，Mac 仅绑定动态分配的回环端口，使用临时会话校验，仅传递枚举回执，模型只能在注册动作中选择。此测试验证受控工具调度，不覆盖日常聊天界面、自动选择任意依赖或审批流程。
3. 以 `files/bench.json` 中的模式、`history`、`missing`、`failed` 和 `end` 判定。缺项、原生扩展不可用和替代方案成功需分别记录。进程退出码只表示采集状态。两端不要并发访问转发器。用 Ctrl+C 正常结束，复核转发已移除、两宿主临时校验文件已回收；设备离线中断时重新连接核对后清理。
4. 在单独的 API 33+ 实验设备装齐四件候选和实验宿主，`lab.ICONS` 经系统包管理器读取图标，在 `files/icons.png` 输出彩色和模拟单色主题对照。只在该设备读取图片。完成后回收实验身份。

### 扩展与会话验收

仅在隔离调试宿主使用。Linux 身份通过 lab.LIBS 准备对照包，两个身份均可用 lab.EXTENSIONS 执行十二项计算。Linux 的 npm 安装单列 prepare_node，逐项检查 tasks 下的 ok、version 或 error，外层退出码只代表采样脚本成功运行。

使用真实模型前确认本机回环及 ADB 反向连接授权，显式指定 ANDROID_SERIAL，运行 scripts/plugins/lab/session_relay.py。仅允许已有登录的 OpenCode Go DeepSeek V4.1 Flash 与登记的合成题面。隔离宿主通过 NativeSessionDeviceTest 进入 ChatViewModel，参数 infinityLocalGateway=true，sample 为 py 或 js 时指定安装流程。自然业务对照用 orders、trend、ticket，仅给出业务需求。适配器只转交登记的题面、允许的工作区工具定义及配对回执，排除接触私有数据的工具和完整系统提示。人工核对私有临时目录的 review.json 与宿主 files/session-pending.json 后，仅为当前已核准的调用向 files/session-approval 写入对应 ID。审核涉及的所有脚本及范围，禁止自动批准。验收检查 files/session-result.json 的新增包、版本证据、产物和清理状态。自然任务按回执导出 files/sample-orders.xlsx、files/sample-trend.png 或 files/sample-ticket.png，独立复核表格内容及公式、图表尺寸和数据点、扫码内容。不将缺少安装记录的成功结果计作自主安装。结束时停止适配器，确认反向连接及两端临时授权文件已清除。

### 官网和业务回归

两个隔离宿主按相同业务题分别完成周报、可重算订单和二维码，题目不指定工具、编程语言或依赖。临时转发器只接受登记题面，按当前工作区工具列表和两个指定插件的标识符转交。区分 CLI 事件、动作文本、应用结构化参数和实际执行。模型返回的命令逐条核对，不能将模型自报作为交付验收。使用独立解析器核验图片、表格公式和扫码结果，标准 QR 与 Micro QR 分开记录。

仅在隔离实验身份可用的 `lab.HOSTED` 刷新正式目录，对设备上尚未安装且兼容的每项资源执行真实下载和安装交接前校验，回报字节数后清理临时文件，不触发安装。四包全量验收时先核实没有用户安装的同名插件，不能通过移除用户插件构造空环境。
