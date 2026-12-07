# 执行环境与网络连接

> 所属：[使用指南](README.md)

Infinity Deck 在手机端提供多层可执行运行时与开箱即用的私有网络连接能力，从轻量沙箱到完整 Linux 命令行与远程服务器均可统一调度。

---

## 免 Root 内置 Alpine Linux 与本地终端

仅侧载版（`arm64-v8a`）提供；无需 Root、无需额外安装外部终端应用即可获得真实 Linux 环境。

- **开箱即用**：安装包内含 Alpine 3.24.3 minirootfs 与 proot 运行时；基础安装约 64 MB，附加包（常用命令行工具含 `file`/`jq`/`zip`/`sqlite`/GNU 工具集、`git`、`ripgrep`、`Python 3` 含 `pip`、`Node.js` 含 `npm`、`FFmpeg`）默认全选并可按需勾选安装，已安装环境也可在管理页一键补装（支持测速切换清华大学等国内镜像源）。
- **固定路径映射**：当前主工作区固定挂载为 `/workspace`，会话私有目录为 `/home/session`（重置 Linux 时不受影响），真实路径外部挂载为 `/mnt/<别名>`，用户技能目录为 `/mnt/skills`。
- **交互式 PTY 终端**：内置完整伪终端（`TERM=xterm-256color`），配齐 `Esc`、`Tab`、`Ctrl`、`Alt` 与方向快捷栏，支持多标签页直接输入命令。
- **Git 与 `gh` 无感凭据代理**：在「设置 → Git 凭据」配置账号令牌或通过浏览器登录 GitHub 后，Linux 里的原生 `git` 与 `gh` 自动通过本机凭据注入代理访问仓库，无需在容器内重复登录，也不会把明文令牌写入 `~/.gitconfig`。
- **内存治理与保活**：前台命令默认超过 15 秒自动转后台继续运行，全程持有前台服务保活；仅当单任务进程树实测 RSS 连续超出预算时才触发熔断。Android 12+ 设备若遇后台子进程被系统强杀，可在系统开发者选项中关闭「停用子进程限制」。

---

## 内置 Tailscale（含 Headscale）与 Linux 无感接入

两个渠道均内置轻量 Go 编译的 Tailscale 客户端（`libnxtailnet.so`），无需抢占系统 VPN 槽位，可与系统现有 VPN 或内置代理并存：

- **内网资源直达**：连接后可直接访问家中 GPU 主机（如 ComfyUI、Ollama/vLLM）、NAS 文件服务与私有开发机。
- **Alpine Linux 零配置打通**：启用内置 Tailscale 时，Alpine 内的 OpenSSH 会通过受管 `ProxyCommand` 自动识别 Tailnet IP、MagicDNS 名称与已知节点短名；脚本也可借助 `$INFINITY_TAILNET_CONNECT` 解析或建立直连 TCP 隧道。

---

## 内置用户态多协议代理

无需额外运行全局 VPN 客户端，即可在应用内管理独立出站代理（**设置 → 执行环境与连接 → 内置代理**）：

- **节点与订阅管理**：支持订阅拉取、手动节点导入、节点延迟测速与高级 YAML 校验配置。
- **单节点与故障转移模式**：支持固定单节点或按健康状态自动故障转移（Fallback），只对公网出站流量按需生效，本机、局域网与 Tailnet 地址自动直连不绕行。
- **命令行继承**：Linux 与内置脚本可通过 `INFINITY_PROXY_*` 按需复用内置代理，退出应用后随机本地凭据即失效。

---

## SSH 主机与 SFTP 传输

在 **设置 → 执行环境与连接 → SSH 主机与终端** 中登记远程主机：

- **安全认证**：支持密码与 Ed25519 / ECDSA / RSA 密钥认证（兼容 PEM/PKCS8 导入并统一转为 OpenSSH 新格式），首次连接强制核对并固定服务端 SHA-256 指纹。
- **交互终端与智能体运维**：可手开远程 PTY 终端，也可让智能体按已登记别名执行远程诊断命令（`ssh_exec`）、分页读取日志（`sftp_read`）与大文件校验传输（`sftp_upload` / `sftp_download`，单文件最高 4 GiB，两端 SHA-256 校验）。

---

## 内置受控浏览器（Agent Browser）

当网页需要 JavaScript 渲染、复杂交互或登录后读取时，智能体可直接调用内置 WebView 浏览器：

- 支持多标签页、页面快照、DOM 精准提取、点击填表与滚动；
- 遇到登录态、二次验证或验证码时，由「浏览器」检视器页签移交给你手动接管，完成后再交回智能体继续整理，不绕过认证或风控。

---

## 隔离脚本运行时与 Termux 接入

- **内置受限模式（免 Linux）**：未启用 Linux 时仍可使用随包预编译的 **Python 3.14**（含纯 Python Git 客户端 `dulwich`）、**QuickJS 1.0.15** JavaScript 隔离沙箱（独立隔离 UID 进程运行，默认断网，严格限额）及受限内置工具。
- **Termux 接入**：侧载与 Play 渠道均可通过 Termux `RUN_COMMAND` 授权或本机 `127.0.0.1:8022` SSH 桥接复用你已有的 Termux 环境。
