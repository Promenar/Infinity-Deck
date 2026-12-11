# 安装、升级与数据迁移

> 所属：[使用指南](README.md)

## 运行要求

| 项目 | 要求 |
|---|---|
| 系统版本 | Android 12 及以上（API 31+），目标 SDK 为 API 36 |
| 处理器架构 | 推荐 `arm64-v8a`（内置 Alpine Linux、打包 Python 与内置 FFmpeg 需 64 位 ARM） |
| 可用空间 | 基础安装建议预留 200 MiB；启用内置 Linux 全部附加包另需约 504 MiB；离线录音模型约 200 MiB |
| 网络连接 | 云端模型、向量检索、联网搜索、WebDAV 与远程主机需要网络；离线听写、本地 GGUF 推理与本地文件可断网使用 |
| 可选权限 | 通知权限用于后台长任务保活；麦克风用于录音听写；侧载版挂载共享存储目录时需系统「所有文件访问」权限 |

---

## 下载与校验安装

公开正式与测试安装包均从 [GitHub Releases](https://github.com/Promenar/Infinity-Deck/releases) 发布，发布说明附带对应安装包的 SHA-256 校验值。

1. 从最新 Release 页面下载侧载版安装包 `infinity-v<版本>.apk` 与 `.sha256` 文件。
2. 安装前核对文件摘要与发布页一致：

```bash
sha256sum infinity-v0.112.0-beta.apk
```

3. 在 Android 系统设置中允许当前浏览器或文件管理器「安装未知应用」，直接安装即可。
4. 同包名（`com.promenar.infinity`）且同签名的后续版本支持直接覆盖升级，原有会话、资料与配置会自动保留。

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

在 **设置 → 数据 → 备份** 中支持导出本地文件或同步到 WebDAV：

- **备份格式**：新版备份文件名为 `infinity_backup_<时间戳>.iwb`，同时兼容导入旧版 `.nexara` 备份包。
- **分层选择**：可按需勾选核心会话与配置、工作区文件、自定义头像及密钥层；选中密钥层时必须启用密码加密（PBKDF2-HMAC-SHA256 派生 + AES-256-GCM 分块校验）。
- **设备专属状态**：SSH 主机与密钥、Git 凭据、内置 Tailscale 节点状态、MCP 令牌、Termux 授权与已下载的离线模型权重属于本机状态，换机后需在目标设备重新配置或拉取。
- **从旧包名迁移**：Infinity Deck（`com.promenar.infinity`）与早期旧包名应用可并存安装；从旧应用导出备份并在新应用导入即可迁移，确认无误后再卸载旧应用。
