<div align="center">

<img src="assets/branding/infinity-glow-master.png" width="96" height="96" alt="Infinity Deck" />

# Infinity Deck

**面向 Android 手机、折叠屏与 macOS 的开源 AI 工作台**

Android & macOS 同源共享 · 局域网实时同步 · 多步智能体 · 多角色剧场 · 影视短片制作 · 离线录音与知识库 · BYOK · GPL-3.0

[官网与文档](https://infinityware.work) · [下载 Android / macOS 安装包](https://github.com/Promenar/Infinity-Deck/releases/latest) · [十篇专题使用指南](docs/guide/README.md) · [更新日志](CHANGELOG.md)

</div>

---

> 当前源码版本：`v0.174.0-beta`（Android `443` · macOS `1.174.0`；最新公开发行版：`v0.139.0-beta`）。完整更新明细见 [更新日志](CHANGELOG.md)，Apple Silicon 源码构建方式见 [开发构建指南](docs/guide/development.md#macos-桌面构建)。
> Android 侧载版支持[全局插件管理](docs/plugin-distribution.md)。[插件目录](https://infinityware.work/plugins/feed-v2.json)与主应用独立发布，提供网络请求、文档处理、数值与图像、开发工具。协议 2 支持按实际大小分块校验和带原生扩展的 Python 包。开发工具插件可在内置模式使用 Node.js、npm 和 TinyCC，无需安装 Linux。插件带分类角标。智能体可按授权在项目内安装兼容的 Python 和 npm 依赖。首批插件为本地候选，尚未开放下载。科学计算候选支持 SciPy 数值求解、Matplotlib 绘图、数据表和图片处理。开发工具候选支持 esbuild、Node 内置 SQLite 和 sharp 的 WebAssembly 版本。

## 核心能力

- **对话目录** · 置顶、最近与智能体按当前可见分组连续编号，分支会话跟随主会话。展开内屏或使用 Mac 时，左侧细线标明正在阅读的会话。
- **设置导航** · 二级页面按当前可用分组编号，宽屏并排显示组名与选项。Mac 双栏设置会随窗口变宽，滚动长分组时组名保留在左侧。提供商管理支持按名称、主机和协议搜索。
- **主题风格** · 在「设置 → 外观」一键切换经典与云银，手机和桌面各自记住选择，明暗模式和强调色独立可调。

Infinity Deck 把模型调度、真实执行环境、多模态创作与个人知识库放进同一套跨端工作台：手机单手随手记与听写，折叠屏展开或回到 Mac 桌面无缝进入三栏工作台继续把复杂任务做完。

- **Android 与 macOS 同源共享，局域网实时同步**：手机、折叠屏与 Apple Silicon Mac 共享会话、剧场、资料、录音记录与设置；同局域网自动发现设备并免重启增量同步，可查看直连设备与实时收发方向，支持 6 位核对码配对、扫码迁移与绕开代理直连；桌面端支持主题化右键菜单（划词引用与粘贴图文）、跨应用拖放与居中设置布局。
- **多步智能体与真实本地执行**：支持多步计划、子代理并行、分支会话、文件与产物统一浏览、Git 差异定位、交互画布、会话总览与执行历史；Android 侧载版可用内置交互终端，也可选择免 Root Alpine Linux，另有受控浏览器，macOS 原生接入桌面沙箱与宿主机终端。
- **多角色跑团与长篇群像创作「剧场」**：支持「扮演模式（玩家视角 / 上帝视角）」与无主角「导演模式（群像小说体 + 戏外导演指令 + 旁白自动接演）」，独立管理房间、角色（含结构化「灵魂档案」）、场景与世界书，支持主持人按剧情动态提议增删改角色（经确认生效、支持仅本房角色一键入库与分支级退场归档自动复活）、外部资料文档级「仅主持」幕后大纲、全幅沉浸式场景立绘（可调展示模式/压暗/同屏优先级、顶栏切换视角与分支级自动还原）、场景关联常驻演员自动同步、立绘与情绪差分、按房间自选的舞台读数、内置按需「剧场助手」与独立画室手动生图/生视频（支持资产页一键补全与内联微调、删房可选保留画室）、一键整编小说章节或转入影视制作面板，配备物品栏、事件时钟、自动微规则、命名章节存档软回滚及双向关系矩阵。
- **影视短片制作面板**：覆盖剧本、角色/场景/道具/声音资产库、分镜、多候选出片与剪辑连播，可串联云端视频模型、独立会话视频生成或家中 ComfyUI 算力，并支持承接剧场资产一键转入影视化创作。
- **离线录音听写与混合知识库**：全程离线流式听写、说话人分段与本地声纹库、自然段归并、实时录音波形、按发言人分色回放、拖动预览逐字稿、倍速回听及局域网实时同步与备份；内置中文自动同音纠偏，支持粘贴、文档、资料库、知识图谱实体、桌面拖放与 Android 外部分享一键导入热词；「资料」页融合全文检索、向量语义、知识图谱与透明主动记忆。
- **本地优先、自带密钥（BYOK）与双端原生端侧多模态推理**：直连云端模型、OpenRouter OAuth、自托管端点或本机 GGUF 模型（Android NEON + macOS Apple Silicon Metal GPU）；内置热更新推荐本地模型清单、视觉编码器一键配套/补装、离线识图与多轮带图滑动窗口淘汰，支持按设备独立的空闲自动卸载；凭据由系统安全存储加密托管，支持加密备份、内置 Tailscale 与多协议代理，代码以 GPL-3.0 开源。

---

## 实机画面

### macOS 桌面端（Apple Silicon）

<table>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v133/macos-chat-dark.webp" alt="macOS 桌面端三栏工作台：毛玻璃导航轨、快速查找、任务计划与产物检视器" />
      <br /><sub><b>桌面三栏工作台</b>：毛玻璃导航轨、⌘K 快速查找、多步任务计划与 7 页签检视器</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v133/macos-theater-light.webp" alt="macOS 桌面端多角色跑团剧场：三层剧目卡、叙事舞台、双向关系矩阵与世界实体图谱" />
      <br /><sub><b>多角色跑团剧场</b>：三层剧目卡、多角色叙事舞台、双向关系矩阵与世界实体图谱</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v133/macos-recording-dark.webp" alt="macOS 桌面端离线录音听写详情：波形回听、倍速切换、说话人分段与结构化纪要" />
      <br /><sub><b>离线录音听写</b>：流式倍速回听、说话人分段、热词自动同音纠偏与结构化纪要</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v133/macos-sync-dark.webp" alt="macOS 桌面端局域网实时同步：物理网卡直连与附近设备自动发现" />
      <br /><sub><b>局域网实时同步</b>：物理网卡直连、附近设备自动发现与 6 位核对码双向配对</sub>
    </td>
  </tr>
</table>

### Android 折叠屏与手机端

<table>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-browser.webp" alt="Android 展开内屏三栏工作台与内置浏览器预览" />
      <br /><sub><b>展开内屏与内置浏览器</b>：左侧智能体执行工程，右侧内置浏览器双视口实测</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-canvas.webp" alt="Android 原生交互画布渲染亮星星图看板" />
      <br /><sub><b>原生交互画布</b>：HTML/JS 看板与交互原型直接在应用内安全渲染与操作</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-prod-edit.webp" alt="Android 影视短片制作面板剪辑时间线与连播预览" />
      <br /><sub><b>影视短片制作面板</b>：剧本、设定资产库、分镜多候选出片与时间线连播</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/screenshots/v087/v087-inner-linux.webp" alt="Android 免 Root 内置 Alpine Linux 环境与工具链" />
      <br /><sub><b>免 Root 内置 Linux</b>：随包集成 Alpine Linux、Python、Node.js、Git 与 PTY 终端</sub>
    </td>
  </tr>
</table>

完整双端图集与版本成长史（含早期宣传短片）见官网 [版本演进与画廊](https://infinityware.work/changelog/)。

---

## 快速安装

- **Android**：要求 Android 12 及以上（推荐 `arm64-v8a`），前往 [GitHub Releases](https://github.com/Promenar/Infinity-Deck/releases/latest) 下载侧载版 `infinity-v0.139.0-beta.apk` 与 `.sha256` 文件并核对摘要：

```bash
sha256sum infinity-v0.139.0-beta.apk
```

- **macOS（Apple Silicon）**：要求 macOS 13+，前往 [GitHub Releases](https://github.com/Promenar/Infinity-Deck/releases/latest) 下载 `infinity-v0.139.0-beta-macos-arm64.dmg`（或按 [macOS 桌面构建指南](docs/guide/development.md#macos-桌面构建) 从源码打包），打开镜像并将 `Infinity Deck.app` 拖入「应用程序」：

```bash
# 核对镜像校验值
shasum -a 256 infinity-v0.139.0-beta-macos-arm64.dmg

# 因开源项目未购置付费 Apple 开发者公证，首次打开若提示「已损坏」或「无法验证开发者」，
# 仅清除本应用的下载隔离标记即可（无需 sudo，不关闭系统级 Gatekeeper）：
xattr -dr com.apple.quarantine "/Applications/Infinity Deck.app"
```

安装后完成首次引导，填入任一模型服务商 API Key、使用 OpenRouter OAuth 登录，或直接与已有设备局域网配对同步即可开始使用。详细渠道差异与数据迁移见 [安装、升级与数据迁移](docs/guide/install-and-upgrade.md)。

---

## 专题使用指南

全部详细文档按场景整理在 [`docs/guide/`](docs/guide/README.md)，并与官网文档中心保持单一事实源同步：

| 专题 | 说明 |
|---|---|
| [安装、升级与数据迁移](docs/guide/install-and-upgrade.md) | 系统要求、APK 与 SHA-256 校验、侧载与 Play 渠道差异、跨设备同步与加密备份 |
| [模型提供商、多协议路由与本地推理](docs/guide/models-and-providers.md) | BYOK 多协议、OpenRouter OAuth、思考强度控制、媒体路由、GGUF 端侧推理、用量趋势与费用明细 |
| [智能体、多步计划与后台自动化](docs/guide/agents-and-workflows.md) | 对话型与智能体型、任务计划、子代理并行、分支会话、保密输入、后台定时、技能包与 MCP |
| [影视短片制作面板与多模态创作](docs/guide/creative-studio.md) | 七大制片阶段、角色/场景/道具/声音资产库、多候选对比、ComfyUI 私有工作流与剪辑连播 |
| [离线录音听写、声纹识别与混合知识库](docs/guide/recording-and-knowledge.md) | 离线流式听写、说话人分段与声纹库、自动同音纠偏与多源热词导入、问资料混合检索与知识图谱 |
| [工作台细节与交互设计](docs/guide/workspace-craft.md) | 多角色跑团剧场、状态面板、交互画布、防误触口袋锁、壁纸工作室、`.idpet` 宠物与双端三栏布局 |
| [执行环境与网络连接](docs/guide/execution-environments.md) | 免 Root Alpine Linux、macOS 桌面沙箱与终端、内置 Tailscale、内置多协议代理、SSH/SFTP 与浏览器 |
| [工作区、Git 检视器与远程目录挂载](docs/guide/workspaces.md) | 统一「资源」管理器、本地工作区与归档工作区、Git 检视器、SFTP 远程挂载、上下行速率与传输管理 |
| [密钥存储、隐私边界与开源合规](docs/guide/security-privacy.md) | 系统钥匙串与 Keystore、防截屏保密输入、加密备份、局域网同步 TLS 保护与脱敏诊断 |
| [开发构建、测试门禁与发行流程](docs/guide/development.md) | 环境前提、Android 与 macOS 桌面构建、并行单测与截图校验、签名出包与发布规范 |

---

## 从源码构建

完整环境前提与全量门禁命令见 [开发构建、测试门禁与发行流程](docs/guide/development.md)：

```bash
bash scripts/ci/android-static-checks.sh
cd native-ui
./gradlew :shared:testAndroidHostTest
./gradlew :shared:desktopTest
./gradlew :app:assembleSideloadDebug
```

---

## 开源许可

本项目以 [GNU General Public License v3.0](LICENSE) 发布。第三方组件许可声明见 [`docs/legal/`](docs/legal/) 与应用内开源许可页。
