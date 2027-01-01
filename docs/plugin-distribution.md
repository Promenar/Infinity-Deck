# Android 全局插件与静态目录实验

本轮范围为侧载实验。正式应用尚未提供「插件管理」入口，官网仓库仅包含空目录。实验 APK 使用临时签名，不能作为正式安装包发布。

## 用户与项目

插件给执行环境增加模块、原生库或工具。技能包可以描述何时调用这些工具。默认对当前设备上同一执行环境全局生效，项目显式锁定可覆盖同根版本。用户、会话、工具审批和文件可见范围保持独立。纯聊天会话不会因安装而增加执行权限。

共享规划器用 planGlobal 和 rollbackGlobal 操作全局绑定，resolve 按项目显式选择、全局默认的顺序查找并返回待复检计划。显式锁定失效时停止。运行中任务保存原依赖引用，卸载应检查全局、本地、回退和运行中引用。计划回退不等于 Android 允许对已安装的 APK 原地降版本。

## 插件目录和二进制分别交付

官方插件目录预留在 `website/public/plugins/index.json`，部署后的约定地址为 `https://infinityware.work/plugins/index.json`。与技能共用官网的静态分发方式，目录彼此独立。大文件使用现有产品仓库的 GitHub Release 资产，地址只允许 `https://github.com/Promenar/Infinity-Deck/releases/download/<tag>/<filename>.apk`。插件版本和主程序版本独立。标签和文件名一经使用应保持内容不变。先验证下载文件，再更新静态目录。

新插件 ID 需以小写字母开头，使用小写字母、数字和下划线。正式包名固定为 `com.promenar.infinity.plugin.<id>`。静态清单含版本号、文件名、大小、平台、协议上下界、SHA-256 与签名证书指纹。主程序须独立持有可信发布证书，不能依据远端自报值建立信任。新 ID 只要沿用现有协议、运行时和文件契约即可被发现。新的执行协议、平台 ABI、宿主权限或新的运行时接口仍可能需要更换主程序。

`PluginDirectory` 分离正式和实验源。一次刷新完整校验后更新快照，返回新增、未安装、可更新的集合。拒绝重复字段、替换同版本、降级及跨仓库链接。exportHistory 与 restoreHistory 供调用方按渠道和信任根原子保存最高版本与可见项目，保留下架记录。正式化前还须补齐目录独立签名和撤销、受限下载、重定向校验、系统安装确认、应用重启和正在使用插件的更新策略。当前仅验证本地静态快照，尚未通过公网执行自动安装。

### 候选生成

只在准备好受信 APK 后运行。指纹由本机受信配置提供。脚本使用 Android SDK 的 aapt2 和 apksigner，保留已有插件、校验身份及载荷后原子更新本地文件，不上传、不创建 Release。发布前单独执行 16 KB 对齐检查，抽取真实下载件再运行 verify。带原生库的 APK 须核对其 ABI 与宿主解释器版本。

```sh
python3 scripts/plugins/catalog.py build --output website/public/plugins/index.json \
  --tag "$PLUGIN_TAG" --cert-sha256 "$TRUSTED_CERT_SHA256" --build-tools "$BUILD_TOOLS" \
  --apk "office=$SIGNED_OFFICE_APK"
python3 scripts/plugins/catalog.py verify --index website/public/plugins/index.json \
  --cert-sha256 "$TRUSTED_CERT_SHA256" --build-tools "$BUILD_TOOLS" \
  --apk "office=$DOWNLOADED_OFFICE_APK"
```

资源插件须包含 `assets/infinity/plugin.json`（id、minHostProtocol、maxHostProtocol）及 `assets/infinity/payload.json`（每个载荷相对路径对应 SHA-256）。仅接受无 DEX、无权限请求的资源包。跨应用发现实验使用单个系统权限保护的空 Activity 标记。宿主只查询标记，不启动 Activity。原生库和 Python 文件会使用宿主的执行身份，不能将无 DEX 误解为无需信任。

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

验收仅涉及独立进程的受控工作区。宿主不接受用户指定命令，不读取用户会话，静态目录由 ADB 放入调试应用。宿主与插件之间没有常驻服务。实验宿主限制每个候选 APK 不超过 4 MiB，最多 16 个载荷文件，每个不超过 1 MiB。这些限制仅用于小型样本。正式下载与安装、资源限额和通用模块加载仍待实现。

设备连续发起后台调试广播时可能出现无回执。记录为未测，不纳入耗时。需复测时确认没有正在执行的实验，再运行 `adb shell am force-stop com.promenar.infinity.debug.barelab` 后单次调用 probe.py。该方法只用于独立测试包，结果应标明每次重启实验宿主。
