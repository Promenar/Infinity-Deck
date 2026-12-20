// 全站实机截图、工作流画框与演进画廊数据源（macOS 桌面端 v0.133 实拍 + OPPO Find N5 折叠屏脱敏实拍 + 历史里程碑）

export const WORKFLOWS = [
  {
    id: 'desktop-sync',
    num: '01',
    tag: 'macOS 桌面版与局域网实时同步',
    title: '手机与 Mac 桌面同源共享，回到工位无缝接续每一步进度',
    desc: 'macOS（Apple Silicon）桌面版与 Android 共享同一套核心引擎与界面语言，原生支持 Apple Silicon Metal GPU 端侧推理与离线多模态识图，提供三态外观切换、⌘K 快速查找、主题化右键菜单（划词引用与图文粘贴）、跨应用文件拖放与宿主机终端；同局域网物理网卡直连自动发现设备，会话、剧场、录音、资料与设置免重启实时合并。',
    bullets: [
      '与 Android 共享全部核心工作台与端侧模型生态：支持热更新推荐目录、视觉编码器一键补装与空闲自动卸载',
      '物理局域网直连自动绕开代理干扰，6 位安全核对码与扫码双通道配对加密同步会话、剧场与录音',
      '支持窗口后台常驻与菜单栏托盘，居中设置、右键图文粘贴、跨应用拖放与宿主机终端一屏掌控',
    ],
    docUrl: '/docs/workspace-craft/#桌面工作台',
    docLabel: '了解桌面工作台与同步',
    views: [
      { label: 'macOS 桌面工作台（深色）', image: '/media/v133/macos-chat-dark.webp', alt: 'macOS 桌面端深色三栏工作台：毛玻璃导航轨、快速查找、多步任务计划与产物检视器', aspect: 'inner' },
      { label: 'macOS 桌面工作台（浅色）', image: '/media/v133/macos-chat-light.webp', alt: 'macOS 桌面端浅色三栏工作台：清晰云白布局、任务计划与产物检视器', aspect: 'inner' },
      { label: '局域网实时同步', image: '/media/v133/macos-sync-dark.webp', alt: 'macOS 跨设备同步页：物理网卡直连、附近局域网设备自动发现与发起配对', aspect: 'inner' },
    ],
  },
  {
    id: 'workbench',
    num: '02',
    tag: '折叠屏三栏与内置浏览器',
    title: '展开变成三栏工作台，一边写代码一边在右侧实测',
    desc: '在手机上直接驱动免 Root Alpine Linux 与多步计划完成整个代码仓库编写、跑通 111 项单元测试；右侧固定检视器可随时切换任务、文件、Git 或内置受控浏览器，并排预览本地渲染结果。',
    bullets: [
      '展开自动切换三栏布局与固定检视器，合上外屏无缝接续同一会话',
      '内置浏览器支持手机/桌面双视口切换，遇到登录态或验证时支持一键手动接管',
      '执行期间输入框保持可用，随时排队追加指令或微调方向',
    ],
    docUrl: '/docs/agents-and-workflows/',
    docLabel: '了解智能体与多步计划',
    views: [
      { label: '内置浏览器并排预览', image: '/media/v087/v087-inner-browser.webp', alt: 'OPPO Find N5 展开内屏：左侧智能体会话，右侧内置浏览器实时预览亮星星图看板', aspect: 'inner' },
      { label: '多步任务计划检视器', image: '/media/v087/v087-inner-plan.webp', alt: 'OPPO Find N5 展开内屏：左侧产物卡片，右侧 13 步任务计划与执行统计', aspect: 'inner' },
    ],
  },
  {
    id: 'canvas',
    num: '03',
    tag: '原生交互画布',
    title: '生成的不只是代码块，而是直接可点、可拖的交互界面',
    desc: '当智能体产出 HTML/CSS/JS 数据看板、交互原型或可视化图表时，无需切出应用或部署服务器——直接在内置受控画布中全屏渲染、实时拖动滑杆、切换投影视图并随时对照版本。',
    bullets: [
      '支持全屏与多版本切换，本地安全沙箱拦截越权本地读与隐式跳转',
      'KaTeX 数学公式、Mermaid 流程图与 ECharts 图表全部本地离线加载',
      '适合随时在手机上评审前端原型、数据仪表盘和小型交互工具',
    ],
    docUrl: '/docs/workspace-craft/',
    docLabel: '查看交互画布说明',
    views: [
      { label: '亮星星图交互看板', image: '/media/v087/v087-inner-canvas.webp', alt: 'Infinity Deck 交互画布渲染亮星星图看板，包含 92 颗恒星、星座连线与星等上限滑杆', aspect: 'inner' },
    ],
  },
  {
    id: 'production',
    num: '04',
    tag: '影视短片制作面板',
    title: '从剧本、角色设定卡、分镜出片到 2× 超分剪辑，一盘管到底',
    desc: '把分散在聊天里的 AI 影视制作流程收拢进结构化工作台：按「项目 → 集 → 场 → 镜头 → 多版候选」管理进度，锁定角色三视图与音色参考，串联云端模型或家中 ComfyUI 算力直出成片时间线。',
    bullets: [
      '总览、剧本、资产、分镜、出片、后处理、剪辑七大阶段视图清晰分工',
      '统一沉淀角色/场景/道具/风格/声音五大资产库，追踪镜头引用并锁定定稿',
      '内置精简 FFmpeg 9.1 与 libx264，支持粗剪连播、超分对比与成本台账',
    ],
    docUrl: '/docs/creative-studio/',
    docLabel: '查看影视短片制作指南',
    views: [
      { label: '剪辑时间线与连播预览', image: '/media/v087/v087-prod-edit.webp', alt: '影视短片制作面板剪辑页：《雨夜提灯》16:9 画面预览、连播控制与多镜头时间线', aspect: 'sheet' },
      { label: '角色三视图与资产库', image: '/media/v087/v087-prod-assets.webp', alt: '影视短片制作面板资产页：角色林提灯三视图设定卡、语音引用与已批准状态', aspect: 'sheet' },
    ],
  },
  {
    id: 'stateboard',
    num: '05',
    tag: '多角色跑团「剧场」与状态面板',
    title: '多角色互动叙事、双向关系矩阵与状态面板，自动跟着剧情走',
    desc: '独立于日常对话的「剧场」工作台支持戏外主持人、旁白与角色同台演绎，提供物品栏、事件时钟、自动微规则、命名章节存档软回滚与 6 人双向关系矩阵；普通会话同样内置可随分支回滚的结构化状态面板。',
    bullets: [
      '通栏三层剧目卡与房间专属立绘覆盖，支持 SillyTavern 角色卡与世界书导入',
      '右侧检视器实时联动状态板、角色关系矩阵与世界实体图谱，宽屏状态按房间自动记忆',
      '展开折叠屏或 Mac 宽屏固定双栏对照，单手外屏在输入栏顶部一键呼出修改',
    ],
    docUrl: '/docs/workspace-craft/',
    docLabel: '了解剧场与状态面板',
    views: [
      { label: 'macOS 多角色剧场与关系图谱', image: '/media/v133/macos-theater-light.webp', alt: 'macOS 多角色跑团剧场：三层剧目卡、叙事舞台、6 人双向关系矩阵与世界实体脉络', aspect: 'inner' },
      { label: '展开内屏双栏对照', image: '/media/v087/v087-inner-stateboard.webp', alt: '展开内屏跑团会话与右侧实时状态面板：显示地点、时间、电量与理智进度条、线索与装备清单', aspect: 'inner' },
      { label: '单手外屏状态面板', image: '/media/v087/v087-outer-stateboard.webp', alt: '外屏打开雾港灯塔会话状态面板，支持点按任一项修改', aspect: 'outer' },
    ],
  },
  {
    id: 'linux',
    num: '06',
    tag: '免 Root Alpine Linux 与 Git',
    title: '手机里自带完整 Linux 命令行与 Git 检视器，无需 Root 与外部终端',
    desc: '侧载版随包集成 Alpine 3.24.3 与 proot 运行时，勾选即可安装常用命令行工具（file/jq/zip/GNU 工具集等）、git、ripgrep、Python 3、Node.js 与 FFmpeg。内置交互式 PTY 终端与多分支 Git 检视器，自动通过本机代理注入 Git 与 gh 凭据。',
    bullets: [
      '工作区固定映射为 /workspace，会话私有目录 /home/session 重置系统不受影响',
      'Git 检视器只读展示分支、增删行统计、提交历史，并支持多分支 Worktree 隔离',
      '启用内置 Tailscale 后，Alpine 内 OpenSSH 自动直达家中主机与私有内网',
    ],
    docUrl: '/docs/execution-environments/',
    docLabel: '阅读执行环境与网络文档',
    views: [
      { label: 'Alpine 3.24.3 环境管理', image: '/media/v087/v087-inner-linux.webp', alt: '免 Root 内置 Alpine 3.24.3 Linux 环境设置，git、ripgrep、Python 3、Node.js、FFmpeg 已就绪', aspect: 'inner' },
      { label: 'Git 检视器提交记录', image: '/media/v087/v087-inner-git.webp', alt: '展开内屏 Git 检视器查看 master 分支真实双次提交记录与产物文件', aspect: 'inner' },
    ],
  },
  {
    id: 'recording',
    num: '07',
    tag: '离线录音听写、热词纠偏与混合知识库',
    title: '断网也能流式听写、倍速回听与自动同音纠偏，沉淀个人资料库',
    desc: '双端共享离线录音与本地声纹库：支持自适应切句与逐字稿自然段归并、多说话人着色波形与拖动/悬停逐字稿实时预览、0.75×–2× 流式倍速回听、M4A 音频归档与跨设备局域网实时同步备份；内置离线中文自动同音纠偏，并可从粘贴、文档、资料库、图谱实体及外部应用分享一键提取热词。',
    bullets: [
      '支持任意已装本地 GGUF 模型整理、优先云端（按条授权）与仅转写三种模式',
      '录音逐字稿、整理稿与压缩音频支持跨设备局域网实时同步，并纳入加密备份与整机迁移',
      '在「资料」页融合全文检索、语义向量、知识图谱与透明可编辑的主动记忆',
    ],
    docUrl: '/docs/recording-and-knowledge/',
    docLabel: '查看录音与知识库指南',
    views: [
      { label: 'macOS 录音详情与倍速回听', image: '/media/v133/macos-recording-dark.webp', alt: 'macOS 离线录音详情页：波形与倍速回听、说话人分段逐字稿与结构化整理稿', aspect: 'inner' },
      { label: '整理模式与声纹设置', image: '/media/v087/v087-inner-recording.webp', alt: '离线录音整理设置面板：本地整理、优先云端、仅转写、区分说话人、热词库与声纹库', aspect: 'inner' },
      { label: '外屏快捷录音入口', image: '/media/v087/v087-outer-recording.webp', alt: '外屏录音听写工作台：开始录音与一键添加到系统快捷设置磁贴', aspect: 'outer' },
    ],
  },
  {
    id: 'files',
    num: '08',
    tag: '统一资源管理器与私有网络直连',
    title: '本机仓库、远程 SFTP 目录、Tailscale 内网与内置代理，一处管齐',
    desc: '不仅能读写会话空间与手机共享目录，还能把远程服务器的 SFTP 文件夹直接挂载进资料库与工作区；内置轻量 Tailscale 与用户态多协议代理互不抢占系统 VPN，让手机随时调动家中显卡、NAS 与远程开发机。',
    bullets: [
      'SFTP 远程挂载支持目录浏览、打包归档、两端 SHA-256 校验与独立传输管理器',
      '内置用户态代理支持单节点与自动故障转移，内网与 Tailnet 流量自动直连',
      '「Agent 可达范围」面板一屏展示当前会话的目录边界、执行能力与放行网络',
    ],
    docUrl: '/docs/workspaces/',
    docLabel: '了解工作区与远程挂载',
    views: [
      { label: '文件检视器与产物管理', image: '/media/v087/v087-inner-files.webp', alt: '展开内屏文件检视器浏览本会话 Git 仓库目录结构与产物文件', aspect: 'inner' },
    ],
  },
];

export const CRAFT_DETAILS = [
  {
    id: 'appearance',
    title: '外观中心与视觉个性化',
    tag: '配色 · 流光浮岛 · 内外屏壁纸',
    desc: '多组强调色与动态取色、网孔背光输入框流光、毛玻璃/环境光两种输入浮岛材质，以及支持内外屏独立构图与正文衬底调节的聊天壁纸，一处自由定制工作台气质。',
    views: [
      {
        label: '配色与流光浮岛',
        image: '/media/v087/v087-outer-appearance.webp',
        alt: '外观中心：强调色盘、动态取色、输入框网孔背光流光与浮岛材质实时预览',
        aspect: 'outer',
      },
      {
        label: '壁纸与可读性调节',
        image: '/media/v087/v087-outer-wallpaper.webp',
        alt: '外观中心聊天壁纸预览：深海微澜纹理、模糊压暗、正文半透衬底与主色提取',
        aspect: 'outer',
      },
    ],
  },
  {
    id: 'touchlock',
    title: '防误触口袋触摸锁',
    tag: '长任务放进口袋不误触',
    desc: '智能体执行长构建或生成期间点击顶栏锁图标，立即切入纯黑低功耗防误触遮罩并实时计时，向右滑动即可解锁恢复。',
    views: [
      {
        label: '纯黑防误触遮罩',
        image: '/media/v087/v087-outer-touchlock.webp',
        alt: '防误触口袋触摸锁纯黑遮罩界面，显示智能体执行计时与底部滑动解锁条',
        aspect: 'outer',
      },
    ],
  },
  {
    id: 'pet',
    title: '开放格式会话宠物',
    tag: '.idpet 声明式宠物包',
    desc: '支持导入或自制 .idpet 宠物包、按模型指定不同伙伴、开启模型动态台词，并支持甩出屏幕收起与摇晃手机唤回。',
    views: [
      {
        label: '展开内屏互动气泡',
        image: '/media/v087/v087-inner-pet.webp',
        alt: '展开内屏对话界面中的 Astra 会话宠物与互动气泡',
        aspect: 'inner',
      },
    ],
  },
];

export const V087_GALLERY = [
  { group: 'desktop', title: 'macOS 桌面端 · 三栏工作台（深色）', caption: '毛玻璃导航轨、⌘K 快速查找、多步任务计划、产物卡片与 7 页签检视器同屏协作。', image: '/media/v133/macos-chat-dark.webp', aspect: 'inner' },
  { group: 'desktop', title: 'macOS 桌面端 · 三栏工作台（浅色）', caption: '深浅主题双端共享，清晰云白布局下同样保持完整的计划时间线与产物回看体验。', image: '/media/v133/macos-chat-light.webp', aspect: 'inner' },
  { group: 'desktop', title: 'macOS 桌面端 · 多角色跑团剧场', caption: '通栏三层剧目卡、多角色叙事舞台、6 人双向关系矩阵与世界实体图谱并排呈现。', image: '/media/v133/macos-theater-light.webp', aspect: 'inner' },
  { group: 'desktop', title: 'macOS 桌面端 · 离线录音听写详情', caption: '波形回放与流式倍速切换、说话人分段逐字稿与双栏结构化会议纪要整理。', image: '/media/v133/macos-recording-dark.webp', aspect: 'inner' },
  { group: 'desktop', title: 'macOS 桌面端 · 局域网实时同步', caption: '物理网卡直连自动发现附近设备，6 位安全核对码与扫码双通道加密实时合并。', image: '/media/v133/macos-sync-dark.webp', aspect: 'inner' },
  { group: 'inner', title: '展开内屏 · 内置浏览器并排预览', caption: '左侧由智能体编写完成工程与交互看板，右侧内置浏览器切换视口实测。', image: '/media/v087/v087-inner-browser.webp', aspect: 'inner' },
  { group: 'inner', title: '原生交互画布 · 亮星星图看板', caption: '92 颗恒星、16 组星座连线与星等上限滑杆，直接在手机画布中流畅操作。', image: '/media/v087/v087-inner-canvas.webp', aspect: 'inner' },
  { group: 'inner', title: '展开内屏 · 任务计划检视器', caption: '13 步分阶段任务计划、执行计数与底层运行坞状态同步联动。', image: '/media/v087/v087-inner-plan.webp', aspect: 'inner' },
  { group: 'inner', title: '展开内屏 · Git 检视器提交记录', caption: '直接查看分支状态、真实提交哈希与本轮新增文件产物。', image: '/media/v087/v087-inner-git.webp', aspect: 'inner' },
  { group: 'inner', title: '展开内屏 · 文件目录检视器', caption: '边对话边浏览工作区目录树、Markdown 文档与配置文件。', image: '/media/v087/v087-inner-files.webp', aspect: 'inner' },
  { group: 'inner', title: '展开内屏 · 会话状态面板双栏对照', caption: '雾港灯塔跑团剧情与右侧实时状态面板同屏呈现，点按任意一项即可修改。', image: '/media/v087/v087-inner-stateboard.webp', aspect: 'inner' },
  { group: 'studio', title: '影视短片制作面板 · 剪辑时间线', caption: '《雨夜提灯》粗剪 v1 画面预览、21.3s 连播控制与多镜头时间线轨道。', image: '/media/v087/v087-prod-edit.webp', aspect: 'sheet' },
  { group: 'studio', title: '影视短片制作面板 · 角色资产库', caption: '角色林提灯三视图设定卡、造型与语音引用锁定，防止跨镜头漂移。', image: '/media/v087/v087-prod-assets.webp', aspect: 'sheet' },
  { group: 'inner', title: '展开内屏 · 免 Root Alpine Linux 环境', caption: 'Alpine 3.24.3 运行时就绪，git、ripgrep、Python 3、Node.js 与 FFmpeg 一键齐备。', image: '/media/v087/v087-inner-linux.webp', aspect: 'inner' },
  { group: 'inner', title: '展开内屏 · 离线录音整理与声纹设置', caption: '本地整理 / 优先云端 / 仅转写三模式切换，内置热词库与说话人声纹库。', image: '/media/v087/v087-inner-recording.webp', aspect: 'inner' },
  { group: 'inner', title: '展开内屏 · 会话宠物互动气泡', caption: '官方 Astra 宠物包随对话状态给出气泡提示，不遮挡核心正文阅读。', image: '/media/v087/v087-inner-pet.webp', aspect: 'inner' },
  { group: 'outer', title: '单手外屏 · 聊天壁纸工作室', caption: '深海微澜纹理预设、实时对话预览、压暗遮罩、正文半透衬底与主色提取。', image: '/media/v087/v087-outer-wallpaper.webp', aspect: 'outer' },
  { group: 'outer', title: '单手外屏 · 防误触口袋触摸锁', caption: '长任务执行期间一键切入纯黑防误触遮罩，放进口袋也不怕误停。', image: '/media/v087/v087-outer-touchlock.webp', aspect: 'outer' },
  { group: 'outer', title: '单手外屏 · 会话状态面板', caption: '合上折叠屏后依然可以单手查看并编辑地点、进度条、线索与随身装备。', image: '/media/v087/v087-outer-stateboard.webp', aspect: 'outer' },
  { group: 'outer', title: '单手外屏 · 录音听写快捷工作台', caption: '支持一键开录或添加到 Android 快捷设置磁贴，随时捕捉会议与灵感。', image: '/media/v087/v087-outer-recording.webp', aspect: 'outer' },
  { group: 'outer', title: '单手外屏 · 外观配色与流光浮岛', caption: '自定义强调色、动态取色与网孔背光流光效果实时预览。', image: '/media/v087/v087-outer-appearance.webp', aspect: 'outer' },
];

export const LEGACY_MILESTONES = [
  {
    version: 'v0.61.2-beta',
    date: '2026-11-17',
    era: '多能力扩展期界面快照',
    summary: '在全面统一视觉体系与重构制作面板之前的实机快照，记录了早期分支计划卡、fastfetch 终端、任务检视器与初代录音工作台形态。',
    shots: [
      { title: '早期多分支计划与工作树', image: '/media/archive/v061/inner-chat.state.branch-plan.webp' },
      { title: '早期内置 Alpine fastfetch 终端', image: '/media/archive/v061/inner-terminal.state.fastfetch.webp' },
      { title: '早期右侧任务检视器', image: '/media/archive/v061/inner-inspector.state.plan.webp' },
      { title: '早期录音听写工作台', image: '/media/archive/v061/inner-recording.state.workbench.webp' },
    ],
  },
  {
    version: 'v0.39.1-beta',
    date: '2026-11-09',
    era: '更名 Infinity Deck 首发宣传片',
    filmTitle: '《电脑关了，工作不断》',
    duration: '0:53',
    summary: '项目正式更名为 Infinity Deck 时的首发短片：讲述合上笔记本离席后，如何直接在手机上核对引用、经由 Tailscale 调度家中算力出图并排查远端服务异常。',
    video: '/media/archive/v039-promo-zh.mp4',
    poster: '/media/archive/v039-promo-poster.webp',
  },
  {
    version: 'v0.38.0-beta',
    date: '2026-11-02',
    era: '曾用名 Infinity Workbench 初代宣传片',
    filmTitle: '《口袋里的真 Linux 与四支柱工作台》',
    duration: '1:28',
    summary: '项目早期以 Infinity Workbench 为名制作的首支四支柱演示片，完整留存了从星点汇聚、真 Linux、子代理并行到折叠屏内外接续的早期起点。',
    video: '/media/archive/v038-promo-zh.mp4',
    poster: '/media/archive/v038-promo-poster.webp',
  },
];
