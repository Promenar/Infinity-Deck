# 安装、升级与数据迁移

> 所属：[使用指南](README.md)

## 运行要求

| 项目 | 要求 |
|---|---|
| 系统版本 | Android 12 及以上（API 31+，目标 SDK API 36）；macOS 13 及以上（Apple Silicon） |
| 处理器架构 | Android 推荐 `arm64-v8a`（内置 Alpine Linux、打包 Python 与内置 FFmpeg 需 64 位 ARM）；macOS 需 Apple Silicon（M1 及以上） |
| 可用空间 | 基础安装建议预留 200 MiB；启用内置 Linux 全部附加包另需约 504 MiB；离线录音模型约 200 MiB |
| 网络连接 | 云端模型、向量检索、联网搜索、WebDAV 与远程主机需要网络；离线听写、本地 GGUF 推理与本地文件可断网使用 |
| 可选权限 | 通知权限用于后台长任务与跨设备同步保活；麦克风用于录音听写；相机与附近 Wi-Fi 设备权限仅在跨设备扫码同步或离线热点直连时按需申请；侧载版挂载共享存储目录时需系统「所有文件访问」权限 |

---

## 下载与校验安装

公开正式与测试安装包均从 [GitHub Releases](https://github.com/Promenar/Infinity-Deck/releases) 发布，发布说明附带对应安装包的 SHA-256 校验值。

1. 从最新 Release 页面下载侧载版安装包 `infinity-v<版本>.apk` 与 `.sha256` 文件。
2. 安装前核对文件摘要与发布页一致：

```bash
sha256sum infinity-v0.133.2-beta.apk
```

3. 在 Android 系统设置中允许当前浏览器或文件管理器「安装未知应用」，直接安装即可。
4. 同包名（`com.promenar.infinity`）且同签名的后续版本支持直接覆盖升级，原有会话、资料与配置会自动保留。

### macOS（Apple Silicon）安装与首次打开

1. 从最新 Release 页面下载 `infinity-v0.133.2-beta-macos-arm64.dmg` 与同名 `.sha256` 文件，核对摘要后双击打开镜像，将 `Infinity Deck.app` 拖入「应用程序（Applications）」。
2. 因开源项目暂未购置付费 Apple 开发者账号进行公证（应用为本地自签名），通过浏览器下载后首次打开若系统提示「已损坏，无法打开」或「无法验证开发者」，打开「终端」执行以下单行命令清除本应用的下载隔离标记即可正常启动（无需 `sudo`，不会关闭系统级 Gatekeeper 防护）：

```bash
shasum -a 256 infinity-v0.133.2-beta-macos-arm64.dmg
xattr -dr com.apple.quarantine "/Applications/Infinity Deck.app"
```

3. 应用数据与凭据保存在 `~/Library/Application Support/Infinity Deck` 与系统钥匙串中，后续升级直接覆盖「应用程序」中的旧版 `.app` 不会丢失数据。

> 请勿安装 CI 临时构建产物、Debug 包或来源不明的重打包版本。

---

## 渠道差异（侧载版 vs Play 版）

Infinity Deck 提供 `sideload`（侧载版，当前 GitHub Releases 唯一公开发布渠道）与 `play` 两个发行风味，核心功能边界如下：

| 能力 | 侧载版（`sideload`） | Play 版（`play`） |
|---|---|---|
| 免 Root 内置 Alpine Linux 与本地终端 | 支持（`arm64-v8a`） | 不包含 |
| 共享存储真实路径工作区与外部挂载 | 支持（需所有文件访问授权） | 仅支持系统文件选择器（SAF） |
| 精确闹钟定时任务与后台长任务保活 | 支持 | 由系统 JobScheduler 择时调度 |
| 端侧 GGUF 本地推理（llama.cpp） | 支持（`arm64-v8a` / `x86_64`） | 仅 Debug 启用 |
| 离线录音听写、声纹识别、内置 Tailscale、内置代理、SFTP | 支持 | 支持 |

两渠道共用 `com.promenar.infinity` 应用 ID，不能在同一设备上并存安装。

---

## 备份导出与跨设备迁移

### 跨设备一键扫码同步（推荐换机使用）

在 **设置 → 跨设备同步** 中可在两台安装 Infinity Deck 的设备之间直接扫描二维码迁移数据，无需手动设置备份密码或经云盘中转：

- **默认全选五层数据**：包含核心会话与设置、模型密钥与内置代理（节点、订阅与高级规则）、自定义头像、工作区文件与声纹库，发送前可按需勾选并实时查看估算体积（单次传输上限 512 MiB）。
- **同内网与离线热点双通道**：优先通过同一局域网 Wi-Fi 直连传输；无路由器环境下发送端可一键切换「离线热点直连」，接收端扫码后自动发起临时热点连接。
- **零密码端到端校验**：每次会话现生成临时证书并通过二维码固定指纹，全程 TLS 1.3 加密传输；接收端扫码后会显示 6 位配对核对码与将被替换的数据层，确认后分块传输校验并原地重启恢复。

### 本地备份导出与 WebDAV

在 **设置 → 数据 → 备份** 中支持导出本地文件或同步到 WebDAV：

- **备份格式**：新版备份文件名为 `infinity_backup_<时间戳>.iwb`，同时兼容导入旧版 `.nexara` 备份包。
- **分层选择**：可按需勾选核心会话与配置、工作区文件、自定义头像及密钥层（含内置代理配置）；选中密钥层时必须启用密码加密（PBKDF2-HMAC-SHA256 派生 + AES-256-GCM 分块校验）。
- **设备专属状态**：SSH 主机与密钥、Git 凭据、内置 Tailscale 节点状态、MCP 令牌、Termux 授权与已下载的离线模型权重属于本机状态，换机后需在目标设备重新配置或拉取。
- **从旧包名迁移**：Infinity Deck（`com.promenar.infinity`）与早期旧包名应用可并存安装；从旧应用导出备份并在新应用导入即可迁移，确认无误后再卸载旧应用。
