<div align="center">

<img src="assets/branding/infinity-glow-master.png" width="96" height="96" alt="Infinity Deck" />

# Infinity Deck

**面向 Android 手机、折叠屏和 macOS 的开源 AI 工作台**

免 Root 内置 Linux · 多步智能体执行 · 多角色跑团剧场 · 影视短片制作面板 · 统一资源与知识库 · 跨设备扫码同步 · 开源免费 · 自带密钥

[官网与文档](https://infinityware.work) · [下载最新 APK](https://github.com/Promenar/Infinity-Deck/releases/latest) · [十篇专题使用指南](docs/guide/README.md) · [更新日志](CHANGELOG.md)

</div>

---

> 当前源码版本为 `v0.133.0-beta`（376，macOS `1.133.0`）。本版新增离线录音中文自动同音纠偏与多源三层渐进热词智能导入（支持粘贴、TXT/MD/CSV/HTML/PDF/Word、资料库文档、知识图谱实体一键导入、桌面原生拖放及 Android 外部应用系统分享直达，按需结合 AI 提炼专有名词），并修复硅基流动等兼容服务商空白字段导致初始化连接失败的问题；延续双端离线录音流式倍速回听与 48kbps M4A 归档、剧场通栏剧目卡，[Android 工作台](docs/guide/workspace-craft.md#android-工作台) 与 [macOS 桌面工作台](docs/guide/workspace-craft.md#桌面工作台) 继续共享计划时间线、作业检视、产物版本回看、⌘K 快速查找与免批准宿主命令执行。[从源码构建 Apple Silicon 版本](docs/guide/development.md#macos-桌面构建)。

## 它能为你做什么

Infinity Deck 不是又一个把聊天接口套壳进手机的客户端。它把模型调度、真实执行环境、多模态创作与个人知识沉淀收进同一台手机：合上外屏随时随手记、听写与交办；展开内屏自动切换为三栏工作台与右侧固定检视器，继续把复杂任务完整做完。

- **多步智能体与免 Root Linux**：内置 Alpine 3.24.3 Linux 与交互式 PTY 终端（常用命令行工具含 `file`/`jq`/`zip`/GNU 工具集、`git`、`ripgrep`、`Python 3`、`Node.js`、`FFmpeg` 一键就绪），支持多步计划、子代理并行、分支会话、Git 检视器、内置受控浏览器与原生交互画布。
- **多角色跑团与互动叙事「剧场」**：独立于日常对话列表的多故事叙事工作台，「房间 / 角色 / 设定」三标签支持手势跟手横滑；区分无角色人设的戏外「主持人」、内置旁白与剧中角色，支持全局「默认主持人模型」与房间级覆盖、指令扩写与正文直发双模式、公开/多选私聊/旁白单回合同步动作、角色动态/静态立绘与 7 组表情差分、SillyTavern V2/V3 角色卡与世界书导入及外部资料只读挂载；提供导演模式状态面板拖拽排序与四档字段权限、离房后台持续生成与瞬时故障自动重试、分支平滑切换与状态回滚，并开放内置智能体剧场管理工具集在对话中筹建房间。
- **影视短片制作面板**：从剧本拆解、角色/场景/道具/声音资产库、分镜预演、多版视频候选对比，到直连家中 ComfyUI 跑 2× 超分与剪辑时间线连播，一套面板管到底。
- **离线录音听写与统一「资源」管理器**：内置 Sherpa-ONNX 离线流式听写、说话人分段与本地声纹库、热词加权；底栏「资源」以类 Finder 四组体系（含智能视图）统一管理知识库（FTS5 + 向量 + Rerank + 知识图谱）、项目空间、会话空间、本机存储、Linux（`~ | /` 原地切换）、技能库与 SFTP 远程主机，支持全空间并发搜索直达预览、页内文本编辑、一键归档进知识库与以此目录新建对话。
- **为手机日常打磨的交互细节**：自动随回复版本化的**会话状态面板**（跑团/设定/进度追踪）、即时可操作的**交互画布**、长任务期间一键开启的**防误触口袋触摸锁**、支持多维视觉个性化的**外观中心**，以及可导入互动的 **`.idpet` 会话宠物**。
- **直连你自己的设备与网络**：内置 Tailscale（含 Headscale）与 Alpine 无感内网打通、内置用户态多协议代理、SSH/SFTP 主机终端与远程目录挂载、统一传输管理器，以及端侧 GGUF 本地推理。
- **本地优先、用量监控与开源合规**：自带 API Key 直连目标服务商，无官方中转账号，支持按提供商聚合的用量监控与自动/自定义模型定价；凭据由 Android Keystore 加密管理，支持 PBKDF2 + AES-256-GCM 加密备份（含内置代理配置）以及两台设备间同内网或离线热点零密码临时 TLS 1.3 扫码一键同步；代码以 GPL-3.0 完全开源。

---

## 实机画面（`v0.87.0-beta` · OPPO Find N5 实拍）

<table>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-browser.webp" alt="展开内屏三栏工作台与内置浏览器预览" />
      <br /><sub><b>展开内屏工作台与内置浏览器</b>：左侧由智能体完成工程与产物，右侧实时预览并切换视口</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-canvas.webp" alt="原生交互画布渲染亮星星图看板" />
      <br /><sub><b>原生交互画布</b>：智能体生成的 HTML/JS 看板与原型可直接在应用内交互操作</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-prod-edit.webp" alt="影视短片制作面板剪辑时间线与连播预览" />
      <br /><sub><b>影视短片制作面板</b>：剧本、角色设定资产、分镜、多候选出片、超分后处理与剪辑连播</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-stateboard.webp" alt="跑团会话与右侧实时状态面板" />
      <br /><sub><b>会话状态面板（StateBoard）</b>：文本、数值、双进度条与清单随对话自动更新并支持回滚</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-linux.webp" alt="免 Root 内置 Alpine Linux 环境与工具链" />
      <br /><sub><b>免 Root Alpine Linux</b>：预置常用命令行工具 / git / ripgrep / Python 3 / Node.js / FFmpeg 与 PTY 终端</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-recording.webp" alt="离线录音听写与声纹整理设置" />
      <br /><sub><b>离线录音听写</b>：本地/云端/仅转写三模式、区分说话人、热词库与声纹库</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-git.webp" alt="展开内屏工作区与 Git 检视器" />
      <br /><sub><b>工作区与 Git 检视器</b>：在展开内屏随时核对分支状态、真实提交历史与工程产物</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-outer-touchlock.webp" alt="长任务防误触口袋触摸锁" />
      <br /><sub><b>防误触口袋触摸锁</b>：后台长任务运行期间一键纯黑锁定防误触，滑动解锁恢复</sub>
    </td>
  </tr>
</table>

更多实机图集与版本演进历史（含各代宣传短片）见官网 [版本演进与画廊](https://infinityware.work/changelog/)。

---

## 快速安装

- **系统要求**：Android 12 及以上（推荐 `arm64-v8a` 设备）。
- **下载地址**：前往 [GitHub Releases](https://github.com/Promenar/Infinity-Deck/releases/latest) 下载侧载版 `infinity-v<版本>.apk` 与 `.sha256` 文件。
- **完整性校验**：

```bash
sha256sum infinity-v0.133.0-beta.apk
```

安装后进入首次引导，配置任一模型服务商（支持 OpenAI、Anthropic、Gemini、DeepSeek、智谱、MiniMax、OpenRouter 一键 OAuth 登录或自托管兼容端点）即可开始使用。详细渠道差异与迁移方法见 [安装、升级与数据迁移](docs/guide/install-and-upgrade.md)。

---

## 专题使用指南

全部详细文档按场景整理在 [`docs/guide/`](docs/guide/README.md)，并与官网文档中心保持单一事实源同步：

| 专题 | 说明 |
|---|---|
| [安装、升级与数据迁移](docs/guide/install-and-upgrade.md) | 系统要求、APK 与 SHA-256 校验、侧载与 Play 渠道差异、跨设备一键扫码同步与加密备份 |
| [模型提供商、多协议路由与本地推理](docs/guide/models-and-providers.md) | BYOK 多协议、OpenRouter OAuth、媒体模型路由、公网/Tailscale 分组、GGUF 端侧推理与用量监控 |
| [智能体、多步计划与后台自动化](docs/guide/agents-and-workflows.md) | 对话型与智能体型、任务计划、子代理并行、分支会话、异步交互与保密输入、后台与定时任务、技能包与 MCP |
| [影视短片制作面板与多模态创作](docs/guide/creative-studio.md) | 七大制片阶段、角色/场景/道具/声音资产库、多候选对比、ComfyUI 私有工作流与 FFmpeg 管线 |
| [离线录音听写、声纹识别与混合知识库](docs/guide/recording-and-knowledge.md) | Sherpa-ONNX 离线流式听写、说话人分段与声纹库、热词库、问资料混合检索、知识图谱与主动记忆 |
| [工作台细节与交互设计](docs/guide/workspace-craft.md) | 多角色跑团剧场、会话状态面板、交互画布、防误触口袋触摸锁、聊天壁纸工作室、`.idpet` 会话宠物与折叠屏三栏布局 |
| [执行环境与网络连接](docs/guide/execution-environments.md) | 免 Root Alpine Linux 与终端、内置 Tailscale 与内网无感接入、内置多协议代理、SSH/SFTP、浏览器、隔离脚本与 Termux |
| [工作区、Git 检视器与远程目录挂载](docs/guide/workspaces.md) | 统一「资源」管理器、三类本地工作区、Git 检视器与多 Worktree、SFTP 远程挂载与传输管理 |
| [密钥存储、隐私边界与开源合规](docs/guide/security-privacy.md) | Android Keystore、防截屏保密输入卡、加密备份、跨设备同步 TLS 保护、分层脱敏诊断与 GPL-3.0 |
| [开发构建、测试门禁与发行流程](docs/guide/development.md) | 环境前提、并行单测与截图校验、签名出包、GitHub Release 文案规范与 ADB 调试桥 |

---

## 从源码构建

完整环境前提（JDK 21+、Android SDK / NDK、Python 3.14、Go 1.21+）与全量门禁命令见 [开发构建、测试门禁与发行流程](docs/guide/development.md)：

```bash
bash scripts/ci/android-static-checks.sh
cd native-ui
./gradlew :shared:testAndroidHostTest
./gradlew :app:testSideloadDebugUnitTest
./gradlew :app:assembleSideloadDebug
```

---

## 开源许可

本项目以 [GNU General Public License v3.0](LICENSE) 发布。第三方组件许可声明见 [`docs/legal/`](docs/legal/) 与应用内开源许可页。
