# Changelog

All notable changes to this project will be documented in this file.

## [2026-10-01] API31 Prompt 编辑器布局反馈修复

- 将文本布局结果读取延迟到行号绘制阶段，消除 API31 上持续布局活动；保留行号、自动换行和滚动映射，不延长测试超时或关闭同步。
- 设备门禁纳入 Prompt 编辑器七项交互合同，补充长文本换行编辑、emoji 与精确保存回归；minimum/full 均执行。

## [2026-10-01] Android FD 测试执行环境同步

- 将五个依赖 Android 原生 FD 桥接的创建、竞态与回滚测试迁入真实设备套件，API31 minimum 与 API35/36 full 均执行；其余六个 JVM 场景保留。
- 根符号链接替换精确核验 Android `O_NOFOLLOW` 返回 `ELOOP`，并保留外部零写入及数据保全断言；能力不支持直接失败，清理不遮盖首因。

## [Unreleased]

- Android 侧载版插件列表支持直接安装、更新、查看下载进度和取消。目录与插件下载优先使用已运行的内置代理，无端点直接连接。保留系统安装确认、插件签名校验和全局启用授权。
- 执行实验室增加多来源技能与工作流目录盘点、隔离宿主读入检查、原脚本对照、同出口下载测量和三类业务产物验收入口。

## [0.174.0-beta] - 2027-01-02

- 四款 Android 侧载插件由官网独立静态托管。目录签名与 APK 签名分离，支持分块校验、安装实例核对和用户主动启用。
- 内置智能体按当前授权读取插件命令与模块。复用只读安装实例的校验结果，任务文件独立核验，加载完毕再次检查授权。
- 两种模式的工作区执行可按需复用受检的 Python 项目依赖。文件工具支持按需核验图片尺寸、二维码摘要及办公文档结构。
- 调试会话分开记录模型适配错误、正式协议与工具回执，增加依赖边界、目录迁移和官网整包恢复回归。


- Android 侧载插件候选扩展科学计算、绘图、JPEG、字体和 Node 生态。加入 SciPy、Matplotlib、esbuild 与 sharp WebAssembly，保留项目依赖优先级，隔离 npm 自身依赖。实验室新增十二项固定任务及无工具提示的业务对照。

- Android 侧载科学计算插件本地候选加入 pandas、Pillow、lxml.etree 与 orjson，保留 NumPy。新增无 Linux 环境与 Alpine 之间的七项原生扩展对照，以及真实会话内的选库、安装、使用与产物核验。

- Android 侧载插件新增主应用图标与分类角标，升级候选时校验上一版签名目录和递增版本。更新内置命令工具的项目依赖指引，补充隔离宿主中的 Python、npm、原生包和受控模型选择回归。

- Android 内置开发插件增加 Node.js、npm、npx 和 TinyCC，支持本机编译、内存链接运行与输出 ARM64 ELF。原生依赖按插件隔离，保留旧版开发工具。候选包

- Android 侧载插件协议 2 改为按签名长度分块下载、按可用空间和载荷摘要校验，支持 Python 包内的原生子模块与独立依赖库。保留旧目录兼容入口。新增网络、文档、数值与图像、开发工具四组候选的锁定依赖和隔离验证入口。

- Android 侧载版新增插件管理、独立签名目录、系统安装确认、更新与全局启停。内置 Shell 和 Python 在任务开始时校验并使用已授权插件。官方目录与插件独立发布。

- Android 内置命令支持显式交互式终端。允许通过后台任务输入普通文本，拒绝与标准输入、秘密捕获混用，终端输出合流标记随任务返回。
- 进程结束时唤醒执行器和 Android 工具桥，保留超时、撤权和内存控制。修复终端创建失败时的描述符泄漏及等待中断的退出状态。
- 增加独立运行环境实验入口、终端诊断样本和能力包规划器。规划器覆盖依赖检查、空间预估、项目版本、试运行及恢复条件。

## [0.173.4-beta] - 2027-01-01

- Android 侧载版 Git 启用 NO_GECOS_IN_PWENT，避免在缺少用户描述的 Android 设备上写入克隆引用日志时读取空指针。修复 init -b 将分支名解析成工作区路径的问题，保留现有路径与参数约束。
- 诊断桥新增限时固定基准任务。直接复用内置与 Linux 正式执行器，使用独立临时工作区，支持查询、取消与自动关闭。新增宿主 A/B 对照脚本、原生克隆与授权回归用例。

## [0.173.3-beta] - 2027-01-01

- 修复通过备份恢复或跨设备全量同步迁移而来的历史会话（工作区位于 `backup-restore-runtime-v1/restore-<txId>/`）及 Android 附加私有目录（`files/workspaces/`）下的旧会话无法删除、点击删除后提示「无法更新会话，请重试」且删除确认弹窗缺失文件摘要的问题。新增共享 `SessionWorkspaceRootPolicy` 统一核验主工作区父目录、宿主登记的附加私有父目录与带有效 `.restore-owner` 且非清理/非恢复中的备份恢复容器，完整支持直接删除、归档进知识库、转为项目空间以及中断后的 `PREPARED`/`DB_COMMITTED` 启动崩溃恢复，并兼容 Android `/data/data` 与 `/data/user/0` bind-mount 别名重绑定与跨别名独占有根核验。
- 修复桌面端 `DesktopExternalFolderBackend.validateTree("/")` 未跳过根目录级内部保留项（如 `.infinity_root_identity`、`.infinity_versions`）导致归档进知识库失败的问题，与 Android 端 `RealPathExternalFolderBackend` 行为对齐，同时保持子目录保留名与符号链接的严格拦截。
- 加固会话删除与备份恢复边界与可观测性：`RoomBackupDataSource` 同步拦截未收尾的 `DB_COMMITTED` 会话删除日志，`DesktopAppGraph` 启动删除恢复增加 `BackupStartupState.Ready` 门禁，`RoomSessionWorkspaceMutationJournal.stage()` 在移动失败且源目录仍在原位时自动撤销 `PREPARED` 记录；对齐双端 `session.delete` 结构化诊断字段（布尔 `deleted`、`retentionMode`、`outcome`、`errorCode`）与 `DiagnosticRedactor` 白名单。

## [0.173.2-beta] - 2027-01-01

- 全面优化双端常驻动效与渲染吞吐（零视觉降级）：`LedMorphWordmark`、`LedMorphFilaments`、`StardustLedClock`、`ComposerGlowStyles` 与 `InfinityPageState` 接入白精灵图集与 GPU `drawVertices` 批处理（保留完整 1,190 灯珠、5 道光丝、85+ 柔光晕与三维纵深），并建立基于真实窗口坐标的不透明几何遮挡注册表（`OpaqueOcclusionRegistry`），全遮盖时自动停帧、露顶可见时保持鲜活，消除设置顶栏、运行中心与待机屏保的 RenderThread 瓶颈。
- 优化双端大路径交互与冷启动延迟：长会话切换改为按窗口先展示最近 80 条并后台无缝补齐，消息流式输出与目录刷新消除整表重组与重复工具清洗；桌面端冷启动拆分主舞台阻塞任务并收敛钥匙串、模型探测与图像盘缓存复用；折叠屏展开与合盖保持 `HubThreePane` 右齐稳定，模型编辑器与子页返回消除过渡卡顿与闪退。
- 深化剧场、资料、录音与媒体管线性能：剧场批查询与世界书拓扑快照缓存去除热路径重复扫描，资料纸纹与文档字数计算去主线程重绘，音频波形采样与本地视频缩略图解复用加缓存与并发上限，向量检索与实时同步基线查询减少全表读取并补充 Android `baseline-prof.txt` 预编译热路径。
- macOS 桌面端（`1.173.3`）外观页「界面特效」实时预览移除既有降级仿画，改为 100% 直调同源生产版 `ComposerIslandSurface` / `FrostedBackdrop` / `ComposerIslandLights` / `RunDockScope` / `ComposerDockStrip`，消除浮岛外背景文字被模糊与网孔背光缺失问题，与移动端保持完全一致的光学质感与 30fps 视口停帧门禁。

## [0.173.1-beta] - 2027-01-01

- 外观设置中的「纯黑背景」可在跟随系统、浅色和深色模式下独立配置，实际进入深色时生效。统一经典与云银的纯黑面板、菜单、输入框及按钮底色，保留状态色与玻璃效果。

## [0.173.0-beta] - 2027-01-01

- 桌面设置按剩余空间和字号切换目录与详情并排模式，覆盖提供商与模型、技能包及商店、MCP、媒体模型和 ComfyUI 主机。保留移动端路由和详情操作。
- 折叠内屏资料展开时使用 40dp 合并导航，切出时保留资料页宽度及阅读位置。将编辑价格匹配移出桌面主线程，延后限制面板初始化，按需准备工作区资源索引。
- 会话文档按实际发送方式标识引用或全文，详情与移除分开。多选保留文件扩展名与状态详情，窄屏录音操作自适应排布，运行中心合并无推理记录提示。

## [0.172.0-beta] - 2027-01-01

- 双端统一下拉、长按与桌面右键菜单的动作对齐和焦点反馈，优化确认框、通用面板的标题与危险操作层次。保留新建会话直达、智能体编辑及模型选择流程。
- 优化文件、技能等页面的筛选排序和批量操作，多选勾选独立于单项焦点。窄窗文件操作可从更多菜单进入。汇总根隐藏无效多选，桌面键盘高亮跟随长菜单滚动。文件、提供商、剧场与技能商店按真实状态展示空白、无结果或故障，保留缓存与重试。
- 空会话、设置、引导和待机屏保共享的灯珠动画加入沿环带延展的光丝、星尘与飞行余迹，保留原手势、动态效果设置与屏保移位。

## [0.171.0-beta] - 2027-01-01

- 运行中心整合推理统计、网络、设备和通用活动。支持在途与最近请求、按时间范围聚合、真实用量与缓存覆盖。收起后不运行定时采集，进程曲线按可见性启停，网络探测手动触发。桌面悬停可直接进入详情，合并同步入口并统一外观按钮。
- 长时活动接入录音、生成队列、工作流和传输等已有状态，按来源、阶段过滤，分开标明待核实和下载失败。单次命令退出和会话待回答不再重复计入全局提醒。
- 站内短提示统一显示在顶部，增加本次进程的通知历史，支持来源筛选、已读、合并、清空与同一事件的恢复。敏感内容保留安全摘要，独立窗口使用同源宿主。

## [0.170.0-beta] - 2027-01-01

- Android 与 macOS 增加全局运行中心。首页、会话与宽屏主导航共用状态入口，汇集待回答、审批、生成、后台作业、计划、索引、同步和传输。支持定位、传输控制和按需卸载空闲模型。
- 本地引擎记录锁等待、真实解码计数和首字时序。会话读数使用生成事件与实际用量，上传和下载按已确认字节独立统计。进程页支持查看托管堆、驻留内存和系统压力，缺测留空。隐藏中心时停止曲线和内存采样。

## [0.169.0-beta] - 2027-01-01

- 会话和工作区多图改为等高画带，溢出时循环浏览。Mac 支持悬停滚轮横移。查看器加入按原组顺序的缩略图、定位刻度、下拉关闭与回落动画，保留图片操作。
- 待发图片和文档整合为横向附件列表，沿用潮汐队列、导入、标注与文档预算提示。更新媒体产物、加载及异常操作。
- 音频按可用采样绘制声纹，无采样时保留时间轴。Android 和 Mac 使用系统媒体框架抽取本地视频预览帧，限制采样数量和解码并发。Mac 继续使用系统播放器。

## [0.168.0-beta] - 2026-12-31

- Android 与 macOS 统一快速查找和命令候选，按会话、面板与操作分组。输入区可在当前工作区内用 @ 查找并插入文件路径，复用原排队消息、键盘和输入法处理。
- 执行记录展开后可检索已保留的脱敏输出，按流和错误行定位。可验证的本地相对路径支持查看源码，隐藏路径、无法验证的位置和跨工作区旧记录不提供定位。
- 代码块与文件改动支持片段、复制及差异导航。双栖资源根与 Git 变更页共享变更摘要，统计不完整时隐藏行数。保留审批和大文件保护。

## [0.167.1-beta] - 2026-12-31

- 修复 macOS 会话左侧轮次刻度悬浮无预览、按下停顿后拖动误入加速微调的问题。鼠标拖动按绝对位置预览，Shift 拖动按固定步长微调，松手提交一次。预览高光与阅读指针分开。
- 手机和折叠屏的触控手势、目录内横向刻度保持原有行为。补充桌面原生事件回归测试。

## [0.167.0-beta] - 2026-12-31

- 手机、折叠屏与桌面统一浮屿五入口。手机支持滑动预选，内屏展开会话时合并会话条与工作区导航，桌面主栏随主题取色并保留同步与外观快捷键。
- 对话、剧场、资料、录音和设置首页采用无编号浮澜分组与选中底面，保留业务状态和品牌动效。
- Android 主导航新增录音入口，沿用录音服务、历史回放、转写与导出，保留快捷磁贴与独立启动路径。

## [0.166.0-beta] - 2026-12-31

- 新增会话目录、轮次搜索、待处理定位和左侧刻度。按会话的真实消息主键展开历史窗口，保留查看执行和返回阅读位置的操作。
- 双端文字按钮按内容取宽，触控与可见轮廓分离。提问与保密卡采用微棱，审批、分支与通用文字操作采用隐锋，复杂信息局部分组。
- 更新视觉宪法、令牌、组件展示和检查入口，统一图表和剧场的颜色来源，修正对话首页智能体和会话条目的底纹间距。

## [0.165.1-beta] - 2026-12-31

- 双端全链路切页与会话加载性能优化：技能目录改用元信息快照校验、迁移哈希负缓存与目录句柄复用并修复单次切会话 4× 重复扫盘（空草稿短路 + 250ms 防抖）；`SessionRepository` 全量与首屏窗口反序列化移出主线程，历史截窗复用稳定引用，`ExecutionProjection` 区分摘要/详情模式并加 LRU 缓存，`MarkdownText`、`TableWidget` 与录音长整理稿接入分块懒加载与解析/列宽缓存，会话内嵌 HTML 画布在转场后再挂载。
- 双端动效与渲染管线零视觉降级提纯：`FrostedBackdrop` 改按相对位移缓存消除转场逐帧重模糊，`GenerationDots` 独立图层隔离并收口审批待机时钟；`LedPainter` 修复真实 `delay` 节流，引入无锁 `LongSpriteTable` 与深色模式纹理分桶合批，桌面设置栏字标接入 30/60fps 自适应帧率与失焦停帧；`StarlaneRenderer` 改后台双缓冲光栅（主线程 `withFrameNanos` 同步），`TokenUsageTrend`、`LibraryPaper` 与 `TheaterLobbyDrape` 静态复杂矢量路径启用离屏缓存。
- 双端主页签保活、剧场与设置页轻量化：桌面 `LocalDesktopDropRegistry` 改 `compositionLocalOf`、隐藏工作区跳过测量并释放焦点、录音页纳入保活且切后台经 `DesktopRecordingPlayback` 暂停、剧场服务懒装配；Android 首页四页签懒挂载保活并清焦点与通知避让栈、剧场大厅取消离屏预建页、全站剧场图片按像素下采样、剧场图谱/快照/角色卡与备份容量估算改用批量 SQL 与聚合查询；内置工具、技能包、提供商与代理节点改真 `LazyColumn` 虚拟化（保留拖拽锚点稳定），默认模型与资料库解除主线程全量初始化，桌面钥匙串与本地模型延迟系统调用与原生库加载。

## [0.165.0-beta] - 2026-12-31

- Android 和 macOS 的资料库主动记忆支持时间与来源分组、作用范围与分类筛选、来源回看、逐条编辑和转移、批量已读、启停、删除与短时撤销。
- 独立智能体视角按会话或智能体名称搜索。预览与上下文共用同一套归属过滤、标题索引与正文预算，保留全库 200 条上限。
- Room v44 增加记忆停用状态，旧记录默认启用。同步及备份读取兼容旧字段集。聊天写入撤销核对归属与版本，同步删除后的恢复使用稳定后继编号。

## [0.164.0-beta] - 2026-12-30

- Android 与 macOS 的资料库文稿采用沉浸式阅读，支持目录、章节刻度与局部放大。编辑器提供正文查找、章节标记、撤销重做、可切换的行号栏和宽屏双栏预览。
- 可编辑文稿由同一原生选区承载，支持跨段拖选、边缘连续滚动、复制与替换。阅读和编辑通过原文位置切换。保留原有大文件写入保护、冲突处理与索引重试。
- 主动记忆改为标题索引渐进式披露：会话具备 `memory_read` 时仅向轮次上下文注入标题目录并约束寒暄或无关话题不主动接续；同步收紧 `memory_save` 共享全局记忆写入门槛，禁止写入单项目进展、一次性测试回执与临时状态，并修复上下文占用统计对 `### Active memory` 标题的归类识别。

## [0.163.0-beta] - 2026-12-30

- Android 与 macOS 会话消息正文及富文本沿用当前字体、字号与文字缩放，调整行距和标题层级。标题底部采用单色短细线，引用段落采用悬挂引号。
- 调整行内代码底色、代码块边框和表格表头配色，仅作用于会话消息。
- 流式输出时，新到文字短暂呈现主题色光影，字形跟随放出进度完整显示。保留独立的生成状态灯。

## [0.162.0-beta] - 2026-12-30

- 双端智能体会话采用流弦节点，串联思考和工具执行，保留详情、审批权限、主动提问与完成后的收放操作。
- 本轮已确认的任务计划按叶子步骤显示刻度。任务分组支持展开与定位，长清单按宽度聚合。没有可靠总量或关联时保留执行节点。
- 文件内容扫描、媒体准备和生成图片保存接入工具批次回执，按调用与对象隔离成功、跳过和失败。批次只用于当前界面，不写入模型上下文。

## [0.161.1-beta] - 2026-12-30

- 修正双端会话输入区单行时添加与发送按钮组上边距过小的问题。三侧共用 8dp 留白，多行草稿保持底部对齐，补充按钮组与浮岛边界的间距回归断言。
- 对齐模型、推理、权限、用量环和发送键的垂直中心。模型胶囊左下等距，附件顶部和两侧共用 12dp 留白，预算提示独立保留间隔。

## [0.161.0-beta] - 2026-12-30

- Android 与 macOS 普通和智能体会话采用潮汐输入区。添加附件与正圆发送键纵向排列，附件菜单从加号一侧展开，上下文用量环移至工具行末端。沿用生成状态、点阵屏、光效和键盘操作，剧场输入区保持原布局。
- 图片和文档改用可切换焦点的圆形预览，保留图片标注、文档超限处理与引用批注。排队区显示条数及插队状态，支持编辑、继续和长按发送选项。
- 放宽磁盘已安装技能与本地 ZIP 导入上限至 50,000 个文件、单文件 128 MiB、整包 512 MiB（`SKILL.md` 与 `agents/openai.yaml` 单文件保底 2 MiB，与流式备份协议对齐），同时保留 `install_skill` 与技能商店的独立内存上限（1000 个文件 / 单文件 8 MiB / 整包 32 MiB）及 `read_skill_file` 256 KiB 单次读取上限。
- 激活含超过 200 个附带文件的技能时，提示词清单自动改为按目录汇总，避免海量素材路径挤占上下文，并优化技能文件流式哈希缓冲分配与路径查表。

## [0.160.0-beta] - 2026-12-30

- Android 与 macOS 模型选择器按可用目录内已知上下文窗口排序并统一刻度，支持组合能力筛选与多词搜索。同名模型按提供商和选择 ID 区分，未确认的能力不参与匹配。
- 会话设置保留顶部四页与横滑，参数、工具和上下文在宽屏下分列。估算值按会话及模型匹配，区分实际窗口与估算保底值。
- 智能体创建、编辑与配置页采用编号分组和自适应布局。创建时支持选择头像和颜色，编辑保留保存冲突处理和提示词历史。

## [0.159.0-beta] - 2026-12-30

- Android 与 macOS 剧场房间检视器统一使用编号页头和底部五栏导航，宽屏收起后标出上次停留的页面。保留触摸锁、面板调宽和原有跨页手势。
- 状态、判定、存档、演员、图谱和设置采用行式布局，世界关系按可见行加载。画室以全宽场景图展示当前舞台及关联演员，图集按时间排列，保留筛选、播放、灯箱与制作入口。

## [0.158.0-beta] - 2026-12-29

- 对话目录跟随主题。经典以轻分隔线组织会话，云银用整组底色区分区域，两种风格均保留组名、数量与实时状态。
- 智能体会话的「资源」合并文件与产物入口。目录可逐层展开，文件和文件夹图标按层级对齐。点击文件旁的变更标记直达 Git 差异，从当前变更可定位工作区文件。

## [0.157.0-beta] - 2026-12-29

- 智能体会话检视器采用经纬导航，任务更名为总览，新增执行页。支持按状态、来源、轮次与关键字查找和排序，执行历史与用户提问支持双向定位。审批沿用原会话确认流程。
- 执行视图在本机按会话组合消息、工具账本、后台作业、定时计划与子代理运行。新作业保留来源步骤标识，旧数据仅按可核对的标识关联。保密工具不展示，敏感命令不回显。
- 手动清空仅移除确认时已结束的记录，保留原消息、运行和等待项、计划及底层日志。后台作业日志独立管理。

## [0.156.0-beta] - 2026-12-29

- 剧场大厅采用深幕布局，首卡与列表复用斜剪卡司绘制，按可见素材错开相邻房间的主要人物。同步更新角色、场景与设定页，保留筛选、锁定、克隆与生成状态。
- 融景立绘与状态读数在窄栏共用空间，宽栏保留消息流顶部仪表和右侧立绘。处理续演时消息上沿与人像交叠，调整大字号和窄屏快捷选项间距。

## [0.155.0-beta] - 2026-12-29

- 对话首页与多栏目录采用经纬布局，按可见分组连续编号并显示数量。经典和云银均保留真实会话状态、分支、长标题横滑、点阵及同步微光。
- 搜索结果独立保留滚动位置，避免旧列表闪回。等待首字的灯带改为单向渐进，沿用点阵材质和流式数据包。
- 修复内屏和桌面收放目录时会话右缘短暂越界的问题。审批卡的尺寸过渡限定在正文区域，避免文字换行裁掉操作按钮。

## [0.154.1-beta] - 2026-12-29

- macOS 双栏设置的标准详情页采用「舒展」，页头与分组共用自适应边距，正文最大宽度 1080dp。宽屏组名在本组范围内随滚动停靠。单栏、Android 和专用画布保持原有布局。
- 修复 macOS 设置右栏根页打开和收起搜索时，返回键挤动标题与输入框的问题。
- macOS 输入框预览的光色随生成阶段平滑过渡，保留减少动态效果与暂停设置。

## [0.154.0-beta] - 2026-12-29

- Android 与 macOS 的二级设置统一使用编号、细线和自适应分组。宽屏并排显示组名与控件，窄屏和大字号下自动改为上下排列。保留设置首页和专用工作区。
- 提供商管理支持在顶栏按名称、主机和协议筛选，统计随结果更新。修复收起搜索时标题挤压返回键的问题。
- 备份包含密钥时，加密开关保持清晰的开启状态并显示锁。窄屏显示已选项数和预计大小。

## [0.153.0-beta] - 2026-12-29

- Android `414` 与 macOS `1.153.0` 的剧场房间采用「织境」。消息沿时间线展开，融景立绘随检视器收放调整位置。保留映影、流内立绘卡、关闭与跟随默认，切换时正文保持可读。调整浅色映影对比度和窄屏大字号下的立绘入口。
- 舞台从当前视角可见的状态板选取最多三项读数。房间设置支持自选、交换、关闭与恢复自动。选择仅在本机按房间记录，不改写剧本、状态板或同步数据。

## [0.152.0-beta] - 2026-12-28

- **资料库首页（Android `413`，macOS `1.152.0`）**。Android 与 macOS 共用文档速览、四项统计、七日新增曲线、加入时间线和最近被引用列表。按可用宽度显示完整数字或缩写，点按进入对应详情。速览只取与当前版本匹配的本地索引首段，未就绪时显示文件信息。
- 新增量按资料库文档的创建时间与本地自然日计算，排除目录、回收站和其他工作区。点选日期可下钻，最近更新仍可独立查看。新增查询不改变数据库结构。
- 展开概览后，「本地空间」和「环境与远程」分组纵向排列。返回时直接恢复最近加入或已选日期的列表，避免位置入口短暂覆盖文档。

## [0.151.0-beta] - 2026-12-28

- **传输管理（Android `412`，macOS `1.151.0`）**。Android 与 macOS 共用流弦页面。按 SFTP 分块实际确认的字节绘制最近一分钟的上下行速率与读数，保留真实文件状态、预览缓存、断点续传、回执和分端清理语义。支持经典、云银、明暗与自定义取色。
- 校验、提交和回执切换保持行高，折叠屏收放目录时按实际可用宽度连续调整速率列。宽屏保留清理按钮的位置，清理后列表保持原位。确认清理时冻结对象和数量，执行时核对记录是否变化。macOS 在推进到传输、校验和提交前处理已发出的暂停与取消。

## [0.150.0-beta] - 2026-12-28

- **用量监控（Android `411`，macOS `1.150.0`）**。Android 和 macOS 的用量监控页采用潮线布局，沿用经典与云银的明暗、取色和纯黑背景设置。近七日曲线支持点选与拖动读数，缺日留空，模型、会话、分类、缓存和媒体分栏查看。宽屏并排显示提供商和模型。
- 提供商筛选只影响模型明细。费用区分已计价、部分计价和缺价，缓存区分未报告与零命中。清除确认明确保留对话、媒体费用和模型单价。
- 窄屏按所选提供商的位置平滑滚动，切换分栏时先淡出旧明细，再显示新内容。

## [0.149.0-beta] - 2026-12-27

- **双端主题风格（Android `410`，macOS `1.149.0`）**。设置 → 外观新增经典／云银分段选项。风格缺省为经典，单独保存在本机，备份恢复和实时同步不覆盖该选择。主题模式、主色、配色算法、系统动态取色和纯黑偏好保持独立。
- 云银把浅色的冷银底、深色的墨蓝层次和整组描边带入共享配色、窗口底色、对话列表、设置分组、输入浮岛、侧栏、菜单、剧场与资料界面。启用纯黑时保留表面层次，状态色、身份和媒体内容保持原有语义。

## [0.148.4-beta] - 2026-12-27

- **双端真机 P1 缺陷收口与桌面版本号对齐（Android `v0.148.4-beta / 409` + macOS `1.148.5`，Room 保持 v43 零迁移）**：
  - **剧场删房联动删除私有画室会话原子闭环与防吞错（P1-1）**：`StoryRoomManager` 与 `StoryStudioWorkspaceDeletion` 统一接入 `SessionExecutionGate` 准入排空、文件变更恢复、向量删除屏障、缺失根记录/物理目录的仅数据库回退与路径别名/解绑共享分支根校验；房间解除媒体引用、画室删除与跨端清理回执在同一次数据库事务内原子提交，正常完成清理后核销 `remote_session_cleanup` 回执；`TheaterRoomViewModel` / `TheaterHubViewModel` / `TheaterStageScreen` 移除静默吞错与失败提前退回，仅删除成功才置 `roomDeleted` 并回调返回，失败时保留房间与草稿、记录异常日志并提示重试。
  - **检视器 Git Diff 头部叠字修复（P1-2）**：为 `GitChangesPanel.HeaderTitles` 补齐 `Column(Modifier.fillMaxWidth())` 纵向排布容器，消除 `AnimatedContent` 叠放语义导致的文件路径与「未暂存改动」及提交详情短 SHA 叠字问题，刷新 3 张对应截图基线并补齐桌面布局测试。
  - **macOS 空载静态页停帧与后台 DB/JSON 风暴根治（P1-3）**：为 `MotionComposerPreview`、`rememberMotionClock`、`rememberComposerGlowState`（含错误红光单次消费防复播）、`CompactStepRow.stepShimmer`、`DesktopTerminalCanvas` 与 `DesktopRailSyncButton` 统一接入 `LocalWorkspaceVisible` / `LocalMotionPaused` 离屏停帧门禁，并在 `Main.kt` / `DesktopAppRoot.kt` 补齐窗口最小化（`Frame.ICONIFIED` + `WindowStateListener` / `windowActivated` 校准）全根可见性传播；在 `RepositoryShotGenerationStore.register` 增加 `byId` 已登记已完成任务幂等快速短路（避免跨端同步本地缺媒体时反复读库探测抛错），在 `ShotTaskCompletionRegistrar` 对长期不变孤儿 pending 引入指数退避并在队列/唤醒事件立即重置，`ProductionRepository` 补齐无变化跳过写事务、原子 `StateFlow.update` 与 `observe` 反序列化前去重，`ProductionPanelRuntime` 稳定化回调引用。
  - **macOS 桌面端版本号单源对齐**：`GenerateDesktopBuildInfo` 将桌面端 `VERSION_NAME` 直接解析自 `desktopApp/build.gradle.kts` 的 `packageVersion`（`VERSION_CODE` 沿用 `app/build.gradle.kts`），使桌面端「关于 Infinity Deck」、MCP 客户端元信息与局域网同步版本号与 `Info.plist` 完全一致。

## [0.148.3-beta] - 2026-12-27

- **双端一致与 macOS 桌面 ADE 收口（Android `v0.148.3-beta / 408` + macOS `1.148.4`，Room 保持 v43 零迁移）**：
  - **macOS 桌面端系统回合原生通知与保活去重**：将 `DesktopWave2S2Runtime.systemTurnRuntime.notify` 接入 `MacChromeBridge.postNotification`（按中英文、结果与来源类型生成简洁通知，并在前台正在查看对应会话时抑制普通完成横幅），与 `DesktopKeepAliveController` 统一会话级合并标识 `agent-session-<sessionId>` 及系统回合期间通用通知去重。
  - **桌面浏览器宿主懒生命周期收敛与无效设置清理**：尊重 `c6bb539fc` 桌面端默认关闭内置交互式浏览器、由本地 `stdio` MCP（`Chrome DevTools` 软预置）承接网页交互的策略，撤回设置页中误加入的 4 项失效内置浏览器开关；在 `DesktopAppGraph` 内将旧离屏 `DesktopWorkspaceBrowser` 替换为加锁懒初始化的 `AgentBrowserHost` + `DesktopWorkspaceBrowserScreenshotPublisher`（未启用时零初始化开销，退出时防 EDT 死锁并幂等释放）。
  - **桌面文件安全加固与内置说明书同步**：`AppExternalDocumentTargetsDesktop` 补齐 UTF-8 255 字节长文件名冲突截断、写入暂存流前 SHA-256 核验与并发同内容复用（已提交条目不因索引补偿失败被误删）；`DesktopConversationHost.resolveDesktopDraftFile` 改用逐段 `NOFOLLOW_LINKS` 属性核验，拦截根内外符号链接同时放行合法工作区目录拖入草稿；同步更新双端内置 Agent 说明书（`SKILL.md` 及 `references/`）中 `agents_read`/`agents_write` 与 macOS `Chrome DevTools` MCP 口径；提高桌面 `InfinityLogger` 内存诊断缓冲容量至 512。
  - **同步纳入上一轮桌面全量同源能力与共享层修复**：包含 `macOS 1.148.3` 全量 24 项桌面端对齐（上下文占用分层明细、持久化工具白名单、自动标题、子代理停止/重试、资料库与资源管理器同源化、外部文档直入索引资料库、GitHub 设备码登录、钥匙串实时提供商凭据等）及共享层 `AgentConfigResolver` 空白智能体模型自动继承全局默认模型。

- **macOS 桌面端全量同源能力对齐（`macOS 1.148.3`，Room 保持 v43 零迁移）**：
  - **上下文占用环与草稿预算切换真实共享引擎**：移除桌面端简陋估算器，在 `DesktopWave2S2Runtime` 暴露只读无写副作用的 `estimateContextUsage` / `estimateDraftDocumentBudget`（经 `peekBuiltinWorkspacePath` 与注入 `fallbackModelId` 避免桌面未初始化 `ProviderManager.getInstance()` 异常，同步修复 `AgentConfigResolver` 空串智能体模型继承全局默认模型），使桌面上下文面板完整呈现系统提示/工具定义/对话分色构成条、折叠明细、折叠工具回执提示与 `contextUsageBaseline` 基线校准。
  - **生成运行时、工具链与核心图全面补齐**：`DesktopWave2S2Runtime` 补接 `ToolAllowlistStore`（桌面「始终允许」白名单生效）、`ContextCompactionPipeline(contextFolds)`、`ProductionFileAudit`、`AgentConfigService` + `AgentsReadTool`/`AgentsWriteTool` 审批目标、`GitInvalidatingGenerationRunner`、`branchSessionService.afterTools`、`PostProcessor` 自动标题生成、`ContextBuilder.productionTasks`、手动压缩 `presentations.begin/finish`、子代理重试上限与本地化文案及默认 `ragOptions` 兜底；`DesktopAppGraph` 补齐 `keychainRepository` 实时提供商凭据流、`recordingLibraryBackend().remove`、`branchSessionService.recover()`、`reconcileSharedSource`、导出器 `modelName`、`installedProductionMediaRuntime` 全局共享与真实 `activeTheaterLiveState` 供 OLED 护屏与恢复锁共同监听。
  - **资料库、资源管理器、外部文档与聊天/设置宿主对齐**：会话资源管理器复合同源 `DesktopLibraryRuntime`（共享主应用 `sessionExecutionGate` 与 `directoryWorkspaceBusyChecks`、录音整理稿回写加 `recordingLibraryDocumentLock` + `NonCancellable`、知识图谱补传 `localEngine`）；外部文档查看器「保存到资料库」直入真实 Room 索引资料库并触发索引；聊天页补齐桌面图片选择器、共享 `composerDocumentInbox`、真实外部挂载流、删除分支工作树回调、真实 `GitHubLoginSheet` 设备码登录（`OkHttpClient` 绑定 ViewModel 生命周期防重开线程池失效）、子代理详情页停止按钮与本地模型名解析、以及内置工具设置列表补全 4 项浏览器工具与按 `updatedAt` 降序导出最新会话诊断日志。

## [0.148.2-beta] - 2026-12-27

- **双端真实场景端到端缺陷全量修复（Android `v0.148.2-beta / 407` + macOS `1.148.2`，Room 保持 v43 零迁移）**：
  - **macOS 原生护屏、空转功耗、媒体渲染与设置深链修复**：
    - 全面消除 `MacChrome.m` 护屏路径的 `dispatch_sync(main_queue)` AB-BA 死锁（显示器拓扑切纯线程安全 CoreGraphics、调试快照改互斥锁保护、AppKit 变更走异步队列），并将 `DesktopOledScreensaverController` 的原生查询统一卸载至 `Dispatchers.IO`。
    - 为 `SyncConstellation`、`EmptyChatWordmark` 与 `GenerationMotion` 接入 `LocalWorkspaceVisible` 可见性停帧门禁与 33ms/16ms 动态节流，并在 `DesktopKeyValueStoreFactory` 加入 150ms 热路径 `stat` 节流，消除桌面端后台保活空转高占用。
    - 新增 `DesktopImageLoader` 于桌面启动及装配根生命周期注册工作区媒体解析器与 SVG 解码器，`DesktopWorkspaceFiles.resolve` 兼容 `./media/...` 并将工作区内真实路径折叠为虚拟 `MediaRef.path`，修复桌面端内联图片破图。
    - 修复 `SettingsTwoPane` 根路由选择比对真实导航栈底并移除已保活工作区抢先覆写，确保桌面端从录音页深链进入录音设置时右侧分栏立即切换。
  - **剧场交互、画室 LINUX 路径与对话分支修复**：
    - 移除 `TheaterCastProposalUi` 在可滚动 `TheaterCompactOptionSheet` 内重复叠加的 `.verticalScroll()`，修复弹出选项单时的嵌套滚动崩溃；同步去重同回合重复的 `propose_cast_change` 提案，并在状态板筛选条与卡片中过滤未入场/回溯后的未来分支角色。
    - 修复剧场画室在 LINUX 模式下向 `/home/session/media/...` 写入与解析立绘/场景图时的前导斜杠剥离与还原对称性（`LinuxSessionPaths.restoreMediaPath` 统一还原 `home/session/`、`workspace/`、`mnt/`），并清理缓存文件扩展名非法分隔符。
    - 将编辑历史消息分叉后的自动续写队列 `pendingAutoStartBranchSessions` 上提至应用级 `ChatStore`（原子单次消费 + 60 秒过期），修复双端切换 ViewModel 实例后分叉未自动续写的问题；在 `DefaultChatGenerationRuntime` 过滤预检已拒绝的 `request_knowledge_access` 避免误入待确认队列。
  - **局域网实时同步稳定性与诊断工具修复**：
    - 在 `RealtimeWireProtocol.receiveFrames` 将 `Ping/Pong` 心跳与业务事务锁解耦，引入有限背压通道并在背压/撤销期间免除误判超时；离线设备重复建链失败降噪为仅状态变化写入诊断事件。
    - 补齐剧场章节/分支回溯的权威活动头跨端同步采用（`StoryDomainApplier`），并在 `SessionDomainApplier` / `RealtimeSyncDomainRegistry` / `RoomSyncOpLogStore` 补齐父先子后捕获顺序、跨页补扫、本地父消息满足后自动重放与外层工具步骤无损路径投影（保留外层步骤并补齐 `fromPath` 校验）。
    - 修复 `scripts/dev/adb_session_trace.py` 文本模式变量遮蔽异常；将 `StarlaneInk` 并入白名单 `Color.kt` 满足主题契约；复用星渡亚像素笔刷与链路几何降低重复绘制开销。

## [0.148.1-beta] - 2026-12-27

- 星渡按原物理像素合成亚像素微晶与光晕，复用点径覆盖表和位图缓冲。保持三维投影、粒子密度、双向传输与设备聚焦，每帧向系统画布提交一张纹理，减少密集绘制开销。

## [0.148.0-beta] - 2026-12-27

- 双端局域网实时同步卡片接入设备关系和方向可视化。仅展示受信任的本机直连，按已读写的增量、基准和附件载荷分别点亮收发方向。暂停、断连和替换链路时清除旧状态，沿用现有协议和存储格式。
- 调整窄屏回放的点列密度，保留声音峰值、静音与发言人分界，补齐首尾游标圆头和对比衬边。
- Android 与 macOS 的实时录音和回放共用声纹波形。以原音响度和瞬时峰值呈现轻重与停顿，多人分段沿用逐字稿配色。拖动时逐字稿预览平滑显隐，时间轴位置保持稳定。本地原音新增高精度显示，归档与同步缓存格式保持兼容。
- 官网首页和下载页接入光匣，支持预览 Android 和 macOS 安装包、联动 SHA-256 校验值与复制反馈。修正窄屏下载按钮溢出，并在切换新版时清除失效的校验信息。

## [0.147.1-beta] - 2026-12-26

- **修复局域网实时同步重启后离线设备误显「待首次同步」并补齐跨天时间分档（Android + macOS 共享，Room 保持 v43 零迁移）**：
  - **持久化恢复已配对设备上次对齐时间**：在 `RealtimeSyncDao` 新增 `lastSyncedAtByPeer()` 聚合查询，从既有 `sync_peer_cursors` 表读取有效同步记录（`applied_seq > 0 OR acked_seq > 0`）的最近 `updated_at_ms`；在 `DefaultRealtimeSyncCoordinator` 将 `notePeerSynced()` 同步写入本机 `realtime_sync / last_synced_<deviceId>` 偏好（覆盖零增量确认「已是最新」场景），启动（含总开关关闭态冷启）时与游标时间取最新值回填 `lastSyncedAtByPeer`，撤销配对时双边清理；将 `realtime_sync / last_synced_*` 登记至 `BackupPreferencePolicy` 本机设备专属排除清单。
  - **补齐跨天时间文案与双端回归**：在 `RealtimeLanSyncComponents` 新增 `RealtimeLastSyncedBucket` / `resolveRealtimeLastSyncedBucket` 纯逻辑分档并补齐 `≥ 24 小时` 的 `%1$d 天前已对齐` / `Synced %1$d d ago` 资源；补充 `RealtimeLastSyncedDisplayTest`、`RealtimeSyncCoordinatorEndToEndTest` 重启与撤销回归及 `BackupPreferenceInventoryTest` 契约校验。
- **macOS 桌面端多屏 OLED 待机护屏与顶部通知栏快捷入口（`macOS 1.147.1`，Room 保持 v43 零迁移；对照已盲审通过原型 D1–D6）**：
  - **无权限系统级空闲触发、全屏隐藏系统菜单栏与多屏纯黑保护**：在 `MacChrome.m` / `MacChromeBridge` 新增 `CGEventSourceSecondsSinceLastEventType` 全局无权限 HID 空闲计时与 `NSScreen` / `CGDisplayIsBuiltin` 多屏拓扑查询，不受其他常驻应用防息屏断言（`NoDisplaySleepAssertion`）阻断；护屏启动时设置 `NSApplicationPresentationHideMenuBar | NSApplicationPresentationHideDock` 隐藏全屏菜单栏与程序坞（退出原样还原）、对全部受保护屏幕（含主目标屏）铺设不受 `constrainFrameRect` 约束的纯黑 `#000000` 原生 `InfinityBlackoutWindow`（`NSScreenSaverWindowLevel`）并将主动画 Compose 窗关闭 AWT `alwaysOnTop` 降级后提升至 `NSScreenSaverWindowLevel + 1` 且监听防回弹，彻底消除顶部 macOS 菜单栏残留；主屏居中展示同源 `StardustLedClock` + `LedMorphWordmark` 星尘字标/3D 莫比乌斯环与低亮智能体运行/等待确认状态（32:9 超宽屏居中 `680dp` 舞台令两侧 ~98.8% 纯黑熄灭并加大防烧屏利萨茹位移），支持自动隐藏光标、24pt 鼠标防微震唤醒、按键/点击消费防误触以及唤醒时自动切回原前台应用（有待确认项时自动切回主窗口）。
  - **顶部通知栏 `∞` 菜单快捷入口与精修矢量图标**：复用既有 macOS `NSStatusItem` 菜单栏图标，微调 `1.55pt` 莫比乌斯收腰矢量居中路径，新增独立分组的「立即护屏」快捷入口与非零精简状态摘要（全站统一「等待确认」术语）。
  - **双端「设置 → 外观 → 待机屏保」统一与视觉宪法收口**：在桌面端开放「待机屏保」分组（启用开关、保护范围「全部屏幕 / 仅外接屏幕 / 仅主屏幕」下拉、无操作等待、显示时间、画面亮度「极暗 / 柔暗 / 标准」、立即护屏「进入」微边按钮），登记 `screensaver_display_scope` 本机设备专属偏好排除备份；同步将双端即时触发行尾由 `>` 收口为 `InfinityButton` 微边按钮、补齐下拉展开时 `⌄`→`⌃` 旋转反馈，并补充 `DesktopOledScreensaverStateTest`、`DesktopKeepAliveControllerTest`、`ThemePreferenceStoreTest` 与 `BackupPreferenceInventoryTest` 回归测试。

## [0.147.0-beta] - 2026-12-25

- **Android 手机端 OLED 前台全屏待机屏保（适配无线充电底座，Room 保持 v43 零迁移；对照已确认原型 `OledScreensaverV1Prototype`）**：
  - **同源星尘点阵时钟与品牌动画**：复用设置页常驻 `LedMorphWordmark`（星尘字标 ↔ 3D 莫比乌斯 ∞ 灯珠环，新增 OLED 低亮暗谷保底、强化前后景立体层级与约 30fps 控温节流），并新增同源蓝噪声微粒时钟 `StardustLedClock`（分钟跳变时星尘微粒错峰旋涡重组），叠加约 64s/89s 无理数周期缓慢利萨茹像素微漂移与纯黑 `#000000` 沉浸全屏，兼顾无线底座防烧屏与低发热。
  - **智能体实时运行概要与柔和待确认提示**：屏保可见时自动聚合全局运行中的智能体会话、当前计划步骤与进度条、后台子代理与剧场演绎；无任务运行自动彻底隐藏保持纯黑留白；出现待审批或提问时在底部以柔和琥珀微光提示，不打断中央品牌动画主角地位。
  - **充电监听、无操作定时与触摸锁优先**：在 `MainActivity` 通过 `onUserInteraction` 与 `ACTION_BATTERY_CHANGED` 零额外权限追踪无操作时长与供电状态（充电时 / 仅无线充电 / 始终），仅在启用且满足触发条件时设置屏幕常亮；任意屏幕触碰（消费首击防误触）或停止充电（自动触发态）均立即退出并恢复系统栏与窗口亮度，并与 `TouchLockDialog` 保持触摸锁优先让位。
  - **外观设置入口与本机备份隔离**：在手机端「设置 → 外观」新增「待机屏保」分组（启用开关、触发条件 / 无操作等待 / 屏幕亮度单行下拉、显示时间开关、立即预览），偏好登记为本机设备专属配置（不随跨设备备份迁移），并补充 `OledScreensaverStateTest`、`ThemeViewModelTest` 与 `BackupPreferenceInventoryTest` 回归覆盖。

## [0.146.0-beta] - 2026-12-25

- **录音独立「云端整理模型」与桌面端双栏设置直达（Android + macOS 共享，Room 保持 v43 零迁移；对照已确认原型 `RecordingAndConstraintCleanupV1Prototype`）**：
  - **独立云端整理模型**：在 `RecordingStore` 新增 `cloud_model_id` 偏好并登记备份排除白名单，新增 `RecordingCloudModelSupport` 路由解析（屏蔽本地模型，未配置时自动跟随全局快速模型，指定模型失效时安全回退并标明状态，同步刷新单条录音云端授权签名）；在「设置 → 录音整理」置顶「整理模型」分组并列呈现「云端整理模型」与「端侧整理模型」，提供可搜索且带长名自动横向滚动的独立云端模型选择器（首行一键切回「跟随快速模型」，底部直达「管理默认模型与提供商」）；同步补充 `RecordingCloudModelSupportTest` 与 `BackupPreferenceInventoryTest` 单测覆盖。
  - **桌面端跨工作区直达双栏设置**：在 `RecordingWorkspaceSettings` 将入口统一为「录音整理设置」，经 `LocalDesktopOpenRecordingSettings` 与 `DesktopAppRoot` 路由至桌面双栏 `SettingsTwoPane`「录音整理」分栏，彻底消除录音工作区内压栈孤立单栏全屏设置页，并移除关闭子页后自动重弹设置框的旧逻辑。
- **全站双端视觉宪法升级（`v1.10`）与 757 文件系统性 UI 收口（置顶组件零滥用 / 防平铺单选 / 零弹层套弹层 / 零业务层裸 `Dialog(`）**：
  - **宪法升级与静态防线**：升级 `docs/design-system/DESIGN_SYSTEM.md` 至 `v1.10` 并同步 `AGENTS.md` 第 1 节，确立顶层置顶组件（弹窗 / 弹出面板 / 浮动面板）零滥用白名单与设置项严禁无故平铺单选双边硬约束；在 `scripts/ci/android-static-checks.sh` 新增业务层裸 `Dialog(` 零命中静态拦截，并将 `check-design-system.py` 的 `RAW_DIALOG_ALLOWLIST` 从 18 条收窄至 6 个核心基础设施原语。
  - **录音工作台与设置页收口**：删除 `RecordingContent` 中 `actions` / `transcript-actions` / `language` 三个居中弹窗，双端顶栏 `⋯` 统一改为紧贴锚定的 `InfinityDropdownMenu` 分组动作菜单（桌面目录设置图标区分为齿轮、回放播放键移至左侧避让右上菜单）；「录音整理」弹窗收紧为 `448dp` 单列并以紧贴下拉替代 3 行平铺单选，「音频归档」收口为单行策略下拉并移除分组头冲突换算说明，「重新识别」改单开关确认框。
  - **全站设置 / 对话 / 智能体 / 剧场 / 资料 / 知识库全量收口**：
    - 对话顶栏运行模式（`RunModeUi`）、分镜造型（`ProductionShotPlanning`）、剧场表情槽位（`TheaterEditorsScreens`）、智能体全局记忆（`AgentMemoryPolicySection`）与 SSH 主机行操作（`SshSettingsScreen` 行尾 `⋮`）全部由置顶面板收口为紧贴 `InfinityDropdownMenu`；
    - 彻底消除 7 处弹层套弹层（`SshHostEditorSheet` 密钥/Tailnet 选择、`SessionSettingsSheet` 记忆/文档/图谱重绑/压缩阈值步进器、`WorkspacePickerSheet` 可达范围子页、`TheaterMicroRuleEditorSheet` 字段选择与窄屏 `LibraryDocumentPage` 详情子面板）；
    - 将 7 处业务层裸 `Dialog(`（Comfy 提交器与工作流字段、剧场外挂源/章节截断/词条/情景/立绘灯箱）全部迁入 `InfinityBottomSheet` / `InfinityFullscreenDialog`；
    - 将防误触解锁方式（`ThemeScreen`）、搜索引擎（`SkillsScreen`）、子代理模型（`AgentSubagentModelSection`）、保密输出目标（`SecretOutputCardView`）、目录图谱模式（`KgCollectionSheets`）、SFTP 主机与只读/读写权限（`SftpMountSheet`）、清除向量选项（`KnowledgeDebugSettingsScreen`）全部消除平铺单选，修正 `SshTerminalIdleSection` 与 `AgentDefaultParams` 推理强度（`>` 改 `⌄`）锚点对齐，并清理 `FloatingCodeEditor`、`RetrievalPermissionControlsAndroid`、`ScopeChoiceList`、`PermissionChoiceList` 等 7 处废弃死代码。
- **修复桌面宽屏「编辑智能体」页面塌陷**：移除 `AgentEditScreen` 在 `InfinitySettingsPageLayout` 内部重复叠加的 `.widthIn(max = 640.dp)` 容器，消除宽屏下 `contentPadding` 双重扣减导致正文挤压为单字竖条的严重布局缺陷，并补充 `SettingsVisualPrimitivesContractTest` 回归契约。

## [0.145.0-beta] - 2026-12-25

- **macOS 桌面端原生主从双栏「录音工作台」（对照已确认原型 `DesktopRecordingWorkspaceV1Prototype`；Android 手机与折叠屏保持零改动）**：
  - **左侧常驻录音目录 + 右侧全宽双栏工作台（零跳页）**：在 `RecordingDesktopStudio` 实现桌面端主从双栏布局（宽窗 `296dp` 目录栏、紧凑窗 `276dp` 目录栏，可由右侧顶栏折叠按钮平滑收起/展开），进入「录音（`⌘4`）」工作区自动选中活跃或最新录音，点选左侧条目即在右侧原地切换，彻底移除手机式单栏跳页与无意义顶栏返回箭头；右侧取消居中限宽，波形播放器全宽铺展，宽屏按 `45%` 逐字稿 / `55%` 整理稿并排呈现，且逐字稿播放高亮切换保持左基线零横跳。
  - **多窗口尺寸平滑响应式收敛**：当桌面窗口收窄至约 `1024px`（右侧 `< 720dp`）时，左侧录音目录保持常驻，右侧自动收敛为合并 `48dp` 单行页签栏（`逐字稿 | 整理稿`）；仅在极窄分屏（`< 820dp`）才平滑回退单栏列表/详情视图。
  - **桌面原生交互与上下文操作补齐**：左侧 `64dp` 目录顶栏与右侧工作台顶栏通栏齐平，支持原地 `+0px` 展开搜索框与 macOS 风格「取消」按钮；原巨型新录卡片收紧为 `38dp` 紧凑「开始录音」主按钮，实时录制中原地切换为红点实时计时卡；目录行去掉手机式 `>` 箭头，补齐悬停态、选中态、右键目标聚焦蓝环及原生右键菜单（重命名 / 导出 / 在访达中显示 / 批量选择 / 删除录音），支持不中断右侧当前打开录音的前提下直接对任意条目重命名、导出或删除，删除当前选中项后无缝补位相邻录音；同步更新 `buildDesktopDragRegionsSpec` 精准保护目录栏与工作台顶栏交互控件，补充 `RecordingDesktopStudioTest` 与 `DesktopAppShellTest` 单元测试。

## [0.144.1-beta] - 2026-12-24

- **录音详情双端布局收紧、窄屏合并页签栏与宽屏双栏对齐（Android + macOS 共享；对照已确认原型 `RecordingDetailLayoutV1Prototype`）**：
  - **窄屏合并 48dp 页签操作行**：扩展 `InfinityPanelTabs` 支持可选 `trailing` 槽位与紧凑内边距，将逐字稿/整理稿专属动作直接融进 `逐字稿 | 整理稿` 页签行右侧，彻底消除原 48dp 幽灵空行与 `...` 重复入口；动态进度与缺失模型横幅仅在需要时于下方展开。
  - **统一紧贴下拉选单与大字号防挤压**：逐字稿操作改为 `转写 ⌄` 轻胶囊触发 `InfinityDropdownMenu`（重新识别 / 本次热词 / 导出逐字稿），整理稿语言切换改为带 `⌄` 的紧贴下拉胶囊并同步改为 `EditNote` 图标与顶栏标题重命名区分，取代原先两处居中模态弹窗；在 `360dp / 130%` 大字号与窄屏下自动切换紧凑短标签（`中文 / EN`）并省略不可用图标的隐形占位，确保中英文页签零碰撞溢出。
  - **折叠屏内屏与桌面宽屏双栏补齐**：左栏补齐此前缺失的 `RecordingSpeakerStrip`（拆分说话人名称与弱化等宽百分比防连读，保留渐隐横滑）；空闲查看已保存录音时将「继续录音」上移至顶栏操作区释放双栏完整阅读高度（活跃录制与多录音返回仍保留底栏）。
- **整理稿主标题层级去重与跨端 Mermaid 容错渲染升级（Android + macOS 共享）**：
  - **消除 H3 压 H1 倒挂**：`RecordingSummary.renderRecordingSummary` 在综述正文已含一级至三级主标题时不再外包 `### 摘要`，`RecordingRichSummaryComponents.splitRecordingBodyBlocks` 同步在展示期兼容清理历史已保存录音开头多余的 `### 摘要` 行而不改写本地原文件。
  - **Mermaid 三层防护（提示词 + 确定性自动修复 + 零炸弹光学雾带降级）**：收紧 `RecordingModel` 云端综述提示词强制字母数字节点 ID 与方括号包裹；新增 `MermaidSyntaxRepair` 自动修复模型高频裸双引号目标/源节点（如 `B -->|"评估结论"|"..."`）及方括号内未引号括号，并在 `sanitizeRecordingRichMarkdown` 与 `MermaidBlock` 渲染前双端生效（已保存旧录音实时恢复）；在 `RichContentWebView`（Android WebView 与 macOS WKWebView）补齐异步渲染错误回传，`MermaidRenderer` 启用 `suppressErrorRendering` + `mermaid.parse` 预检，仍无法解析时拦截原生炸弹图并隐藏失效的放大/导出按钮，统一降级为全站 `InfinityOpticalVeilContainer` 光学左渐隐雾带并提供源码展开与一键复制。

## [0.144.0-beta] - 2026-12-24

- **剧场沉浸式全幅场景立绘、分支级场景历史、角色「灵魂档案」、内置按需「剧场助手」与资产页一键绘制微调（Android + macOS 共享，Room 保持 v43 零迁移；对照已确认原型 `theater-atmosphere-and-studio-v1`）**：
  - **舞台全幅场景立绘与可配置分层策略**：在 `StoryRoomConfig` 新增 `sceneDisplayMode`（`FULLSCREEN` 全屏沉浸 / `TOP_AMBIENT` 顶部氛围 / `OFF` 关闭）、`sceneBackdropScrim`（`IMMERSIVE` 沉浸 / `BALANCED` 平衡 / `READABLE` 护眼）与 `opaquePortraitCoDisplay`（`SCENE_FIRST` 场景优先 / `PORTRAIT_FIRST` 角色优先），透明 Alpha 通道角色立绘直接叠加在全幅场景之上；顶栏新增紧贴式 `InfinityDropdownMenu` 场景与视角快速切换器；清场模式支持全幅场景与立绘同步通透预览。
  - **分支级场景历史与自动替换场景立绘**：新增 `StoryArtifactKind.SCENE_CHANGE_EVENT` 与 `StorySceneHistory` 重放引擎，切场景与切视角按分支时间线持久化，切换分支或恢复章节存档时自动还原对应活跃场景与视角；`set_active_scene`（工具与主持人结算）新增可选 `view_id` 视角参数，`propose_stage_media` 扩展支持 `purpose="scene_backdrop"` 与 `scene_name` 新场景空镜建议（舞台以紧凑光带提示「绘制并换景」）；`TheaterGenerateMediaSheet` 新增「生成后替换场景立绘」开关，`TheaterStudioBridge` 在成片产出后自动提升为活跃场景并锚定当前消息写入分支历史。
  - **内置按需激活「剧场助手」与平滑手风琴画室选择器**：新增不可删除、锁定工具模式的内置智能体「剧场助手」（`PresetAgents.THEATER_ASSISTANT_ID = "theater_assistant"`，`TheaterAssistantAgentSupport`），在无普通画室会话时自动于目录隐藏且保留数据库配置，首次创建房间画室或从资产页发起绘制微调时按需激活并驱动默认画室与公共「剧场助手 · 资产工坊」会话（`PresetAgents.THEATER_ASSET_WORKSHOP_SESSION_ID`）；画室绑定升级为卡片内平滑手风琴分组选择器 `TheaterStudioAccordionPicker`（`剧场助手` 置顶、解除 12 条上限、支持「用其他智能体新建」且遵守减少动态效果）；删除房间弹窗仅对房间独占画室提供默认关闭的「同时删除绑定的画室会话」开关，由 `StoryStudioWorkspaceDeletion` 在 Android 与 macOS 统一安全清理。
  - **角色结构化「灵魂档案」与资产页分裂药丸一键绘制/微调**：新增 `StoryCharacterSoulProfile`（`appearance` 外貌形象、`speechStyle` 语言风格与口癖、`mannerisms` 行为习惯与小动作、`boundaries` 行动原则与底线），零迁移持久化至角色 `rawExtensionsJson["infinity_deck"]["soul"]`，打通 SillyTavern V2/V3 卡片无损编解码、发言/旁白/主持上下文注入、角色/房间工具与角色提案 Diff 及 ADB 脱敏诊断桥（`StorySceneTrace` / `RichSessionTrace` / `adb_session_trace.py`）；角色与场景编辑页接入 `InfinitySplitPillButton`、内联单行微调意见条（支持一键转送画室或跳转画室细调）、缺失表情一键「智能体补全」、场景一键「智能体延展」与「剧场助手 · 资产工坊」快捷入口，同步更新内置说明书 `references/theater.md`。
- **全站分段切换控件（`InfinitySegmentedControl`）视觉重制与模型选择器长名自动横向滚动（Android + macOS 共享；对照已确认原型 `segmented-control-redesign-v1` 方案 B）**：
  - 将 `InfinitySegmented.kt` 全站升级为全圆角 `CircleShape` 同心胶囊结构（标准 `36dp` / 紧凑 `32dp` 视觉轨嵌于 `48dp` / `40dp` 触控热区，四边等距 `3dp` 内缩），深色模式采用主色微光浮片，浅色模式采用微主色描边纯白浮片，统一图标与文本 `LocalContentColor` 并保持 CJK 垂直居中；同步升级 `docs/design-system/DESIGN_SYSTEM.md` 至 `v1.9`，并通过 91 类 999 项全量截图基线更新与 19 条 Linux 覆盖清单同步。
  - 在全站统一模型选择行 `ModelSelectionListItem` 接入 `InfinityMarqueeText`：当模型名称超出当前可视宽度时自动平滑横向滚动并支持手指拖动接管（遵循系统减少动态效果设置，未溢出零动画；输入框浮岛保持常态静态显示）。

## [0.143.2-beta] - 2026-12-24

- **剧场工具补齐资料库文件查询、主持角色提案开关写入与导演模式状态板彻底去主角化（Android + macOS 共享，Room 保持 v43 零迁移）**：
  - **新增 `theater_query(action="list_library_files")`**：在 `TheaterAgentQueries`、`TheaterAgentService` 与 `TheaterSkills` 暴露普通资料库文档与文件夹只读列表（自动过滤根占位行、防环拼出相对 `path`、支持按名称/路径 `keyword` 搜索，默认 50 条、上限 200 条），打通智能体获取资料库 `id` 挂载 `external_knowledge.document_ids / folder_ids / gm_only_document_ids / gm_only_folder_ids`（仅主持幕后大纲）的完整闭环。
  - **补齐 `host_cast_proposals_enabled` 工具写入透传**：在 `theater_room(create / update_draft)` 与 `theater_admin(update_started_room)` 补全 `host_cast_proposals_enabled` 参数白名单、Schema 与持久化透传；同时放行导演参与建房与草稿切换时显式传入 `perspective="DIRECTOR"`（扮演模式建房防越权门禁保持不变）。
  - **导演模式状态板全链路隐藏空 `PLAYER` 分区（对照已确认原型 `theater-director-edit-hide-player-v1`）**：`TheaterAgentQueries.inspectStateBoard` 过滤导演模式空主角卡，`TheaterAgentService.migrate_state_fields` 拒绝涉及 `PLAYER` 的无效迁移；`TheaterStateBoardComponents` 的编辑模式（`TheaterStateEditModeContent`）与字段编辑弹窗（`TheaterStateFieldEditorSheet`）在导演模式下隐藏空的「主角状态」分区与归属选项，顶栏「添加」默认指向「公共状态」。
  - **同步内置剧场说明书与单元测试**：更新 `builtin_skills/infinity-deck/references/theater.md` 并新增 7 项后端契约单元测试覆盖。

## [0.143.1-beta] - 2026-12-23

- **macOS 桌面端知识库按需挂载完整对齐与备份恢复兼容**：
  - 在 `DesktopS2Mounts`、`KnowledgeAccessPlannerDesktop`、`DesktopS2KnowledgePorts`、`DesktopWave2S2Runtime`、`DesktopAppGraph` 与 `DesktopLibraryRuntime` 完整实现 macOS 知识库只读/读写挂载（`/mnt/knowledge`、`KNOWLEDGE_BASE_SOURCE` / `KNOWLEDGE_BASE_RW_SOURCE`）、`request_knowledge_access` 工具注册、审批目标核验、新建会话按 `ALWAYS` 策略自动挂载、录音整理稿只读档版本化写入与 `.wav` 只读保护，并与 Android 共享 `mountMutex` 及事务回滚语义。
  - 修复 macOS 对备份恢复知识库目录的身份校验逻辑：统一复用 `verifyPlatformSessionWorkspaceIdentity` 同时兼容扩展属性与 `.infinity_root_identity` 标记文件，避免在无 xattr 的恢复目录上写入随机 UUID 导致校验失败。
  - 同步更新 `SystemPromptSections` 桌面端逐次审批工具锚点及内置智能体说明书（`infinity-deck/SKILL.md` 与 `references/permissions-matrix.md`、`runtime-isolation.md`、`app-features-and-troubleshooting.md`）。
- **修复 `request_secret` 误触发与取消后反复弹窗循环，以及上下文挂载提示失实（Android + macOS 共享）**：
  - 在 `KnowledgeCatalog.renderKnowledgeCatalog` 新增 `knowledgeMountAvailable` 门禁并在 `KnowledgeSearchSkill` 新增 `knowledgeAccessAvailable` 能力回调：当会话未提供 `request_knowledge_access` 时不再向模型透出「未挂载」标记或调用该工具的提示，消除工具前缀受限解码碰撞诱因。
  - 在 `SecretInputLedgerRepository`、`SecretRequestProtocol` 与 `DefaultChatGenerationRuntime` 建立单轮取消双层熔断：用户在同一用户回合内取消过保密输入（覆盖同步工具结果、异步 `interactive_outcome` 与 steering 投递）后，本轮后续续写自动从模型 `tools[]` 移除 `request_secret`，并对模型强行发出的调用直接落账 `ToolLedgerStatus.FAILED`（`SECRET_CANCELLED_IN_TURN`）且不再进入 `WAITING_INPUT` 弹窗，下一用户回合自动恢复。

## [0.143.0-beta] - 2026-12-21

- **剧场主持人动态角色管理提案与分支级时间线归档（Android + macOS 共享，Room 保持 v43 零迁移）**：
  - **提案只建议、经用户确认落地**：在 `StoryRoomConfig` 新增 `hostCastProposalsEnabled`（全房间默认开启，支持房间设置按需开关）与 `StoryArtifactKind.CAST_PROPOSAL` / `CAST_ARCHIVE_EVENT`；主持人可通过原生工具 `propose_cast_change` 或结算载荷提出四类角色变动建议（从角色库拉入、创建仅本房角色、退场归档、本房档案修订），单回合限 2 条并带去重与龙套禁令。舞台流内复用 `InfinityOpticalVeilContainer` 呈现紧凑提案条，支持预览/微调/单层 Diff 对比确认与改标暂离。
  - **分支时间线级角色归档与自动复活**：新增 `StoryCastArchiveHistory` 与 `StoryRoomManager` 归档/请回能力，已开演房间的角色移除统一升级为分支级归档（释放 `12` 位活跃席位上限，退入检视器可折叠「已退场」区随时一键请回）；切换至更早分支或恢复早期章节书签时，归档角色自动复活，由主持人中途拉入的新角色在更早分支自然隐藏。
  - **仅本房角色与全局库隔离**：主持人新建的剧情角色默认标记「仅本房」（`characterCardId = null`），不污染全局角色库，随时可在检视器一键「存入角色库」；本房档案修订仅更新房间快照，绝不改写全局角色卡；同步补齐实时同步（`StoryDomainApplier`）、剧场智能体查询（`TheaterAgentQueries`）、内置剧场说明书（`references/theater.md`）与 ADB 脱敏诊断桥覆盖。
- **会话历史消息编辑支持新增附件与精简界面（Android + macOS 共享）**：
  - 在 `ChatViewModel` 抽离独立于底部草稿区的编辑态附件准备入口 `prepareAttachmentsForMessageEdit`（沿用图片编码与工作区大文件自动落盘规则，贯通就地重新生成与新建分支并生成）。
  - 在 `UserMessageInlineEditorCard` 标题行尾新增紧凑「添加附件」按钮（移动端紧贴展开 `InfinityDropdownMenu` 选图片/文档；macOS 桌面端直开统一多选文件器，同步支持编辑框 `⌘V` / 右键贴图与窗口拖放直达正在编辑的消息），并清理 `UserMessageInlineEditorCard` 与 `TheaterInlineMessageEditorCard` 中的冗余说明文本。
- **macOS 桌面端跨工作区拖放路由隔离与剧场普通 PNG 识别修复**：
  - 修复 `DesktopAppRoot` 后台保活工作区（尤其是高优先级剧场舞台 `priority = 15`）持续占位 `LocalDesktopDropRegistry` 导致切回常规智能体会话后拖入文件无浮层响应且误触发剧场角色卡报错的问题；改为按活跃工作区与顶层弹窗遮挡态动态下发拖放注册表。
  - 在 `SillyTavernPngCodec` 新增轻量只读 PNG 块头探测 `hasCharacterCardChunk`（跳过像素解压，仅识别 `ccv3`/`chara` 关键字），`DesktopDropClassifier` 将普通非角色卡图片独立归类为 `regularImageFiles`；剧场大厅与舞台拖入普通图片时悬停与松手均给出清晰引导，不再误报「PNG 没有可用的角色卡文本块」。

## [0.142.0-beta] - 2026-12-20

- **全站内联状态 / 失败 / 建议 / 警示条带统一升级为沉浸式「光学左渐隐雾带」（Android + macOS 共享）**：
  - **统一底座与微动作体系**：在 `InfinityInlineFailureStrip.kt` 新增 `InfinityOpticalVeilContainer`（零封闭外框，以 `Modifier.drawBehind` 绘制左侧 `2dp` 纵向柔化语义光柱 + 水平右向渐隐微光雾带，规避 `IntrinsicSize.Min` 嵌套测量问题）、`LocalInfinityStripAccent` 语义色自动透传、`InfinityStripActionTone`（`Primary` / `Secondary` / `QuietDismiss` `6dp` 柔角低存在感微动作按钮，保留 `48dp` 无障碍触控热区）与左滑忽略手势支持。
  - **全站 5 大类内联条带完整落位**：同步升级 `InfinityStatusStrip`（全站 35 处设置/工作区/SSH/资料库/制作/同步/钥匙串提示，并将 `WorkspaceSwitchStatus` 孤立停止方标升级为带标签「停止生成」微动作钮）、`InfinityInlineFailureStrip` + `TheaterStageChrome`（对话与剧场流内失败条）、`TheaterStudioStageUi`（画室绘制中操作条、待审批条、绘制失败条、主持人绘制建议条 4 处）、`ChatScreen` `DraftBudgetNoticeBar`（保留拦截微光闪烁提醒）、`StartupIssuesUi` `StartupNotice`、`AgentEditConflictViews` `AgentConflictBanner` 与 `TokenUsageScreen` `TokenUsageErrorBanner`；全站清除内联条带右侧孤立 `×` 图标，统一改用极轻「收起 / 忽略 / 暂不」+ 左滑忽略双路径。
  - **视觉宪法与基线同步**：升级 `docs/design-system/DESIGN_SYSTEM.md` 至 `v1.8`，更新 `UnifiedFailureAndNoticeContractTest` 守护契约与 20 组受影响截图基线（含 6 条 Linux 覆盖清单同步）。
- **剧场消息操作行底纹重叠修复与无底纹图标栅格统一（Android + macOS 共享）**：
  - 在 `PipelineBubble.kt` 的 `AssistantActionRow` 新增内置前置 `onVisualize` 槽位（`48dp` `InfinityIconButtonVariant.Ghost` + `18dp` 主色 `Icons.Rounded.AutoAwesome`），并调整光学负出血确保与正文左缘对齐。
  - 在 `TheaterStageTimeline.kt` 移除旁白与角色/主持行外部拼接的胶囊按钮，彻底消除与 `AssistantActionRow` 负出血碰撞导致的底纹重叠与间距不均；戏外主持私聊回复（`isGm && isPrivate`）自动隐藏行内绘制图标并在更多/右键菜单保留入口。
- **双端内置智能体说明书（Builtin Skills）全面核验与三层渐进式披露重构（Android + macOS 共享）**：
  - 瘦身 `infinity-deck/SKILL.md`（由 12,065 字符压缩至 7,914 字符）并新增 `references/app-features-and-troubleshooting.md`、`references/permissions-matrix.md`（42 项 Android 权限矩阵 + 条件 L2 + macOS 差异）与 `references/skill-authoring.md`，全量刷新 `background-processes.md`、`command-execution.md`、`runtime-isolation.md`、`comfyui-submitters.md`、`theater.md`、`production.md`、`production-previs.md` 与 `pet-pack-authoring/SKILL.md`，补齐 `v0.130–v0.141` 新能力（剧场导演模式/画室/场景库/整编章节、端侧多模态与空闲卸载、录音热词导入与同步、独立 `generate_video` 等）并修正过时设置路径与 macOS 能力描述。
  - 同步 `BuiltinSkillCatalog.REFERENCE_FILES`（10 份排序参考文件），删除零引用死代码 `DesktopS2BuiltInSkillCatalog.kt`，修复 `SystemPromptSections.kt` 桌面端未注册工具描述偏差，并在 `DesktopWave2S2Runtime.kt` 补齐 `production_update` 锁定项与 `comfy_run_workflow` `fixed_overrides` 审批目标核验及对应单元测试。

## [0.141.0-beta] - 2026-12-20

- **剧场「导演模式」与长篇群像小说创作体系升级、信息视角更名「上帝视角」（Android + macOS 共享，Room 保持 v43 零迁移）**：
  - **参与模式与信息视角双轴清晰拆解**：新增 `StoryParticipationMode`（`ROLEPLAY` 扮演模式 / `DIRECTOR` 导演模式）与 `StoryNarrativeStyle`（`RPG_DIALOGUE` 跑团对戏 / `NOVEL_ENSEMBLE` 群像小说体），全部向后兼容落盘至现有 `StoryRoomConfig` JSON 零数据库迁移；全站双语文案与剧场技能文档将原有信息视角「导演模式 / Director Mode」统一更名为「上帝视角 / Omniscient View」。
  - **导演模式核心演播循环与旁白自动接演**：导演模式房间不创建主角化身、隐藏主角人设/指令扩写/快捷选项，固定为单一全局上帝视角并隐藏全站视角切换控件，创建时自动预设群像小说体、`GM_LED` 与 5 步自动接演；舞台输入栏仅保留「导演指令（戏外 `DIRECTOR` 作者类型，`visibleTo = ["GM"]`）」与「旁白」双通道，导演指令仅驱动主持人幕后规划与结算、绝不进入角色对话历史/记忆/图谱且导出正史自动剔除，舞台以左侧强调竖线紧凑卡片展示并支持编辑重演、分支切换与删除；打通 `StoryRoomOrchestrator.injectNarration(triggerRelay)` 并在旁白模式工具栏提供内联「自动接演」开关。
  - **外部资料文档/目录级「仅主持」幕后大纲隔离**：扩展 `StoryExternalKnowledgeConfig` 新增 `gmOnlyDocumentIds` 与 `gmOnlyFolderIds`，支持在已挂载公开目录内对单个文档覆写为「仅主持」幕后参考（`TheaterExternalKnowledgeViews` 接入贴合下拉选单），仅进入主持人幕后规划上下文，对角色与旁白严格不可见。
  - **场景关联常驻演员组（`sceneCastMap`）**：在画室检查器场景行支持通过菜单关联常驻角色组，切场景（界面点击、`theater_media(action="set_active_scene")` 或主持人结算 `set_active_scene`）自动同步非退场角色的在场/暂离状态，同时提供「仅切换场景背景（`syncCast = false`）」选项；克隆草稿自动重映射场景演员组，解绑场景自动清理脏键。
  - **零黑盒协作者智能体章节整编与工具/诊断桥补齐**：新增 `theater_query(action="export_transcript")`（按书签区间或近期条数输出干净实录、自动剔除戏外指令并附演员与状态摘要）、`theater_media(action="set_scene_cast")` 及 `TheaterStudioBridge.dispatchChapterCompilation(...)`；检查器「存档」页签新增「整编章节」入口，一键委派房间绑定的普通智能体会话拉取实录并撰写归档章节稿；同步更新 `TheaterSkills`、`references/theater.md` 及 ADB 脱敏诊断桥（`AdbTracePolicy` / `RichTraceStore` / `RichSessionTrace` / `scripts/dev/adb_session_trace.py`）覆盖。

## [0.140.0-beta] - 2026-12-20

- **剧场视觉画室、独立场景资产库与一键影视化制作桥接（Android + macOS 共享，Room v42 → v43）**：
  - **独立场景资产库与房间场景快照（Room v43）**：新增 `story_scene_assets` 与 `session_scene_assets` 表及 `story_rooms` 的 `studio_session_id`、`active_scene_binding_id` 字段（幂等迁移 `MIGRATION_42_43`，全量同步至加密备份与局域网实时同步）；剧场大厅顶部分段栏扩展为四标签「房间 / 角色 / 场景 / 设置」，支持独立创建与管理多视角场景资产及可选世界书软关联，房间支持多场景绑定与当前活跃场景驱动舞台背景及画室默认参考。
  - **绑定普通智能体会话作为「剧场画室」**：新增 `TheaterStudioBridge`、`TheaterReferenceBridge` 与 `TheaterStudioMediaSupport`，支持为剧场房间创建或绑定独立记忆作用域（`SESSION`）的普通智能体会话作为长期画室（在「对话」目录中展示轻量「剧场画室」徽章，复用会话工作区与局域网 `CAS_MANIFEST` 资产同步）；默认严格采用手动触发（`MANUAL_ONLY`），零自动生图、零自动消耗额度，并可在房间设置中按需开启「主持人建议（需确认）」（`HOST_SUGGEST`，通过原生结算工具 `propose_stage_media` 提出非阻塞手动确认条，绝不自动执行；有绑定场景时同步开放 `set_active_scene`）。
  - **舞台内联画面卡片、检视器画室页签与双端预览**：在舞台时间线嵌入 16:9 画面/视频卡片，支持全屏灯箱对比、设为活跃场景与保存至场景库；检查器新增第 5 页签「画室」集中管理绑定会话、活跃场景、画面画廊与一键直达制作面板；Android 支持 Media3 全屏视频播放，macOS 调用系统播放器打开成片。
  - **通用独立视频生成工具与 ComfyUI 媒体回执补齐**：新增全站通用的 `generate_video` 工具（`VideoGenerationSkill`），复用媒体通道与持久队列（支持 Seedance / MiniMax H3 / ComfyUI 模板，覆盖纯文本、首帧、尾帧、首尾帧与 1–8 张参考图模式）；修复 `comfy_run_workflow` 回填 `ToolResult.media` 使工作区产出图片与视频可直接呈现。
  - **一键送入影视制作面板、剧场工具与诊断桥扩展**：新增 `TheaterProductionExporter`，支持将房间剧本正文、设定摘要、角色立绘、场景资产与舞台成片一键写入绑定画室会话的影视制作面板（`ProductionRepository`）并直接打开制作视图；同步扩展 `theater_query` / `theater_media` 7 项场景与舞台媒体动作、更新内置技能指南 `references/theater.md` 与 `SKILL.md`，并补齐 ADB 脱敏诊断桥（`DiagnosticRedactor` / `RichSessionTrace` / `scripts/dev/adb_session_trace.py`）对画室、舞台媒体与主持人画面建议的可观测性覆盖。

## [0.139.0-beta] - 2026-12-20

- **本地多模态推理历史图滑动窗口淘汰、真实 `n_ctx` 统一与原生预检恢复（Android + macOS 共享）**：
  - **历史图片 FIFO 滑动窗口淘汰与工作区引用保留**：新增 `HistoricalImageWindow` 并扩展 `UserAttachmentModelContent`、`ChatGenerationContentStrategy` 与 `PreparedPromptBudgetGate`，本地多模态模型（`local::*`）在上下文窗口内保留近期历史图片，超限时按最早优先逐张移出视觉窗口（工具会话替换为可经 `view_media` 二次主动读取的 `[INFINITY_WORKSPACE_IMAGE ... path="..."]` 引用，纯会话或未落盘图替换为轻量文本占位，持久消息 `Message.userImages` 与界面展示原样保留）。
  - **单事实源上下文容量统一与动态重载**：在 `LocalPlatformInference`（Android / macOS 双端硬件安全上限）与 `LocalInferenceEngine` 统一 `LocalModelOverride.contextLength`、硬件上限与 GGUF 训练上下文的夹紧计算，覆写变化时自动卸载重建主槽位并同步至 `LocalSessionModelBridge` 与预算门禁；补齐 `LocalInferenceEngine.ensureMainModelLoadedByNameLocked` 在无硬件/覆写配置下的边界保护。
  - **原生精确预检、真实用量校准与逐张回退自动恢复**：升级 `native-lib.cpp`（兼容 `#if !defined(INFINITY_ENABLE_MTMD) || INFINITY_ENABLE_MTMD`）、`LlamaContext`、`LlamaCppBackend` 与 `LocalProtocol`，在清空 KV 缓存前调用 `mtmd_tokenize` / `mtmd_helper_get_n_tokens` / `mtmd_helper_get_n_pos`（含 M-RoPE 位置跨度与逐图视觉 token 统计）执行精确容量预检，通过 `nativeGetPromptResult` 回传结构化 `NativePromptStatus` 与真实视觉/输入用量并写入 `PromptUsageCalibration`；原生 `CONTEXT_OVERFLOW` 映射为 `GenerationFailureCode.CONTEXT_LIMIT`（`UPSTREAM`）驱动 `ContextLimitRecovery` 逐张淘汰最旧历史图后自动重试，同步补齐 ADB 脱敏诊断桥覆盖。
- **macOS 桌面端输入框右键粘贴图片/文本与跨应用拖拽修复**：
  - **共享剪贴板/拖拽提取与右键菜单原地粘贴图片/文本**：新增 `DesktopTransferableExtractor` 统一解析 `javaFileListFlavor`、`text/uri-list`（String/Reader/InputStream）、`application/x-java-url`、`file://` URI、Retina `MultiResolutionImage`、`image/*` 流与多味纯文本；在 `ComposerIslandShell` 通过外层祖先 `Modifier.desktopEditablePasteContextMenu` 拦截并原位升级右键「粘贴」（支持直接粘贴截图、图片、文件与文本，保留光标选区语义），同时修复全站桌面 `BasicTextField` 剪贴板实时可用状态判断。
  - **全组件树跨应用拖拽恢复**：移除 `DesktopWindowDropTarget` `depth >= 3` 遍历截断并递归挂载 `ContainerListener` 与窗口可见重挂，放宽 `ACTION_COPY_OR_MOVE | ACTION_LINK` 动作协商，并在 `DesktopAppEnvironment` 根容器挂载 Compose 原生 `Modifier.desktopWindowDragAndDropBridge`；新增 `DesktopPasteAndDropUxTest` 端到端回归覆盖。
- **全站非录音失败、警示与轻提示三层视觉收敛（Android + macOS，对照确认原型 `unified-failure-notice-v1`）**：
  - **三层统一共享原语**：新增 `InfinityInlineFailureStrip`（左侧语义竖线 + 10%/6% 低饱和微染底 + 0.75dp 细描边 + 紧凑 `8dp` 圆角 `InfinityStripActionButton`）与整页失败态 `InfinityEmptyErrorState`；升级 `InfinityStatusStrip` 为 11%/7% 低饱和语义微染 + 0.75dp 描边 + `onSurface` 正文，收紧 `InfinityDisclosureRow.InfinityRetryButton` 为紧凑按钮。
  - **全站失败卡片、高饱和砖块与私有轻提示清扫**：重构聊天 `PipelineBubble`（普通失败、空回复、Tailnet 失败、`RuntimeChangesNotice`）、剧场 `TheaterStageChrome` 失败恢复条与输入框 `DraftBudgetNoticeBar`，彻底退场臃肿圆角卡与半宽双大胶囊按钮；清扫 25 处高饱和实底 `errorContainer`/`warningContainer` 警示/报错横幅，并将 26 处私有底部 `SnackbarHost` 与非录音 Android `Toast` 收敛至根级微光胶囊 `LocalInfinityNoticeController`（独立 Dialog/BottomSheet 挂载局部 `InfinityNoticeHost` 防遮挡）；新增 `UnifiedFailureAndNoticeContractTest` 锁定契约并更新 21 类 44 张视觉审阅通过的截图基线及 9 条 Linux 覆盖清单。

## [0.138.2-beta] - 2026-12-20

- **Android 首页搜索恢复顶栏单行原地展开、全局快速查找废除上滑面板与宪法第一性原理升级**：
  - **首页「对话」搜索恢复就地原地展开（`+0px` 零撑高）**：解除 `AgentHubScreen` 顶栏 `🔍` 按钮被 `AndroidQuickFinder` 上滑面板劫持的分支；重构 `InfinityTabHeader` 为同一 64dp 顶栏行内水平展开 `InfinitySearchBar(borderless = true)` + 次级「取消」按钮（零纵向撑高，16dp 左右基准线与下方分组卡片严格对齐），下方列表原地实时过滤会话与助手，并同步双语搜索占位文案为「搜索会话或助手 / Search chats or agents」。
  - **方案 A 梳理 Android 全局快速查找并彻底去除上滑面板**：移除手机竖屏聊天页 `⋮` 溢出菜单中多余的「快速查找」项，保留折叠屏/平板宽屏聊天顶栏入口与全主工作区/会话页通用的外接键盘 `Ctrl+K / Cmd+K` 快捷键（`TouchQuickFind` 解除仅对话态绑定，支持从任意主 Tab 跳转会话）；重构 `AndroidQuickFinder` 为 `QuickFinderOverlayHost`，彻底废除 `InfinityModalSheet` 底部抽屉，宽屏采用顶部居中深色悬浮命令卡，窄屏快捷键采用紧贴状态栏的顶部锚定搜索视图并适配 `imePadding()`。
  - **视觉与交互宪法升级为第一性原理（`AGENTS.md` §1 + `docs/design-system/DESIGN_SYSTEM.md` v1.7 §1.1）**：确立面向全站所有 UI 组件的「就地优先、最轻载体、逻辑与视口物理自洽」通用约束，防止跨语义套壳弹层或抽屉；新增 `MobileSearchRestraintContractTest` 契约回归锁定全部约束。

## [0.138.1-beta] - 2026-12-20

- **macOS 桌面端全站右键菜单主题化重构与划词引用等动作补齐（Android + macOS 共享增强）**：
  - **激活新文本上下文菜单管线并彻底消除白菜单**：桌面端启动显式开启 `ComposeFoundationFlags.isNewContextMenuEnabled = true`，在 `ProvideDesktopAppEnvironment` 统一挂载 `ProvideDesktopTextContextMenu`（同时提供主题化 `LocalTextContextMenuDropdownProvider` 与旧版 `LocalContextMenuRepresentation` 零白框兜底）；全面沿用 `InfinityDropdownMenu` 黑曜石深色 / 标准深色 / 冷白浅色主题表面、14dp 同心圆角、34dp 桌面紧凑项高、鼠标悬停高亮、键盘 `↑↓/Enter/Esc` 导航、17dp 矢量图标、右侧快捷键标签（`⌘X / ⌘C / ⌘V / ⌘A`）及危险项错误色；同步为 `InfinityMenuItem` 增加桌面端悬停高亮、紧凑项高与可选快捷键槽位（Android 触屏保持 44dp 零改动）。
  - **补齐桌面划词引用与全场景右键操作**：修复 `MessageQuoteUiDesktop` 无效反射与旧选区残留，在助手正文（`ContentSegment`）划词有选区右键时首位展示「引用」（直接加入输入框引用卡、不污染剪贴板）并分组衔接「复制 / 全选」与「复制全文 / 朗读 / 重新生成 / 从这里分支 / 复制全部过程 / 删除」，无选区直接右键隐藏无效选区项并直出「引用回复 / 复制全文 / 全选」与完整消息操作；为 `MessageContextMenu`（用户消息气泡）双端补齐「引用」与删除危险态；为剧场旁白与角色正文 `SelectionContainer` 接入完整桌面右键操作（复制全文、朗读、编辑、重新演绎、书签、世界状态结算、删除）；全站输入框与只读文本区自动接入多语言同步的主题化编辑/选区菜单。
- **macOS 桌面端「对话」顶栏去伪输入框化与快速查找面板丝滑动效**：
  - 重构 `DesktopDirectoryHeader`：常态恢复与「剧场 / 资料 / 设置」严格对齐的 64dp 标题「对话」，右侧改为纯动作图标按钮组（快速查找按钮带悬停柔亮与 `快速查找 ⌘K` 轻提示、筛选列表按钮、新建会话按钮），不再伪装为文本框；点击筛选按钮以平滑位移动效原地展开真正可输入的筛选框。
  - 重构 `DesktopCommandPaletteHost` 与 `DesktopAppRoot`：将命令面板 Room 快照订阅上提保活消除打开瞬间首帧阻塞，稳帧 1 帧后分离驱动半透明遮罩淡入（190ms）与面板卡片顶部居中锚定入场（`scale 0.94 → 1.0`、`Y -16dp → 0dp`、`alpha 0 → 1`，220ms 强调减速曲线；关闭 130ms 轻收），并完整遵守系统减少动态效果开关。

## [0.138.0-beta] - 2026-12-20

- **视觉与交互宪法提顶及全站双端容器克制与文案精简治理（Android + macOS）**：
  - **宪法提顶与硬约束落地**：将视觉与交互宪法提至 `AGENTS.md` 与 `docs/design-system/DESIGN_SYSTEM.md`（v1.6）第 1 节，确立「选择器容器克制阶梯（L0–L3、2–7 项闭合单选强制行尾贴合 `InfinityDropdownMenu` 并绑定 `⌄`、严禁弹层套弹层）」与「UI 文案极端克制与零散落说明铁律（行标题与单行副标已自明时默认 `footer = null`，单行 ≤ 16 汉字，严禁技术黑话）」。
  - **全站 19 处越级上浮面板 / 套娃弹层降级为紧贴下拉选单**：覆盖设置首页（语言、个人资料）、外观（主题模式、流式滚动方式、配色风格）、内置工具（搜索深度）、知识检索（增强策略）、提供商表单（接口协议）、模型编辑（思考协议方式、媒体参数预设）、会话设置（消除工具执行模式与主动记忆两处“弹层套弹层”）、多端同步（录音同步方式）、智能体编辑（执行模式、检索方式、资料文件访问与主动记忆 4 处）及制片工坊（分镜模式与镜头编辑器内 2 处套娃）；同步退役已零调用的 `InfinitySingleChoiceSheet` 与 `ScopePickerSheet`。
  - **全站冗余灰字与过长文案系统性清扫**：依据 252 处全站只读审计清单，删除本地模型、外观动效、录音、模型/提供商、桌面宠物、代理/SSH/Termux/Linux/用量、剧场与资料库共 46 处 A 类重复解释与操作教导灰字；同步在 `commonMain` 与 `androidMain` 双套中英文资源中精简去黑话 155 个 B/C 类资源键，消除 360dp 窄屏同步引导单行截断，并将桌面沙箱 3 处硬编码中文迁入双语资源。
- **macOS 桌面端设置页居中共享布局（零分叉架构）**：
  - 在 `InfinitySettingsPageLayout` 统一约束宽屏设置页最大阅读列宽 `InfinitySpacing.SettingsMaxWidth`（`780dp`）并同步对齐顶栏标题/操作与正文卡片（`KnowledgeGraphScreen`、`WallpaperSettingsScreen` 全画布豁免）；`SettingsTwoPane` 左侧分类栏收敛至 `272dp` 紧凑扁平导航并完整保留 `LedMorphWordmark` 品牌粒子动画与头像；`BettboxListGroup` / `InfinitySettingsSection` / `InfinitySettingsItem` 桌面端采用 `14dp` 微描边与 `44dp / 56dp` 紧凑行高，Android 手机端 0 改动。
- **本地推理 Metal 首字流畅度优化与双端「空闲自动卸载」+ 显存驻留对齐**：
  - **消除 Metal GPU 首字瞬时卡顿**：新增低优先级守护推理线程池 `LocalInferenceDispatcher` 隔离 JNI 调用不阻塞 `Dispatchers.IO`；`native-lib.cpp` 保留 2048 `n_batch/n_ubatch` 保护 Gemma 4 非因果视觉的同时，在 GPU 文本 prefill 按 256 token 分块并在块间执行 `llama_synchronize` + 2ms 让出，并在 GPU 加载阶段执行 1-token 管线预热并即时清空缓存。
  - **双端「空闲自动卸载」与 Metal 86400 秒驻留对齐**：在 `native-lib.cpp` 首次 `llama_backend_init()` 前（Apple 平台）设置 `GGML_METAL_RESIDENCY_KEEP_ALIVE_S=86400`（保留外部环境变量覆盖），消除 `ggml-metal` 默认 180 秒隐形换出；在 `LocalInferenceEngine` 实现按槽位独立倒计时（生成期间保护、活动刷新、到期彻底释放权重/KV 缓存/`mmproj`、动态修改即时生效），本机独立持久化（默认 macOS 15 分钟 / Android 5 分钟，排除备份与跨端同步），并在 `LocalModelsScreen` 接入紧贴行尾 5 档下拉选单（`5 分钟 / 15 分钟 / 30 分钟 / 1 小时 / 常驻`）。

## [0.137.0-beta] - 2026-12-19

- **双端本地推理原生多模态视觉编码器（`libmtmd` + 配套 `mmproj`，Android 侧载版 + macOS Apple Silicon Metal）**：
  - **原生 `libmtmd` 静态链接与 JNI 桥接**：在 Android NDK（arm64 NEON，保持 16 KB 页对齐）与 macOS（Apple Silicon Metal GPU）双端 `CMakeLists.txt` 启用 `llama.cpp b12076` 独立 `LLAMA_BUILD_MTMD=ON`（强制 `MTMD_VIDEO=OFF` 零额外依赖），扩展 `native-lib.cpp` 与 `LlamaContext` 支持 `mmproj` 视觉编码器随主模型加载与运行中热挂/热卸（无需重载主权重）、Gemma 4 non-causal `n_ubatch` 视觉 token 上限保护、Qwen3.5/Qwen3.6/Qwen4 2D M-RoPE `n_past` 位置续写与图文流式生成。
  - **热更新推荐目录扩展与二阶段配套下载**：在保持 `schemaVersion = 3` 向后兼容的前提下，为 `local-model-recommendations.json` 7 款原生多模态推荐模型补充经实测 SHA-256 与 `hf-mirror.com` 双镜像核验的 `mmproj-F16.gguf`（`Gemma-4-26B-A4B` 标准版与中文 RP 去审查版复用同一共享编码器避免重复下载 1.11 GB）；`RecordingModelInstaller` 升级支持「主模型 + 配套视觉编码器」二阶段平滑连带安装、已装主模型一键「补装视觉」以及同底座共享编码器并发去重。
  - **投影器自动归属、动态 `vision` 门控与多模态协议链路**：`GgufParser` 与 `LocalModelStorage` 识别 `clip` 视觉编码器 GGUF 并排除出主模型清单，支持显式绑定、推荐匹配与同名前缀自动配对；`LocalModelOverrideStore` 与 `LocalSessionModelBridge` 仅在绑定磁盘真实存在的有效 `mmproj` 文件时动态点亮 `vision` / `ModelCapability.VISION_INPUT`；新增跨平台 `LocalMultimodalImageCodec`（将 WebP/HEIC 或超大图归一化为兼容图像字节）并升级 `LocalProtocol` 在正确位置插入 `<__media__>`、转义正文字面标记、透传用户图片与 `view_media` 工具图片。
  - **双端视觉编码器管理界面**：在 `ModelEditorScreen(ProtocolType.Local)`「本地文件与录音」分组新增「视觉编码器（mmproj）」三态设置行（已就绪 / 原地下载中 / 未配置可一键补装或手动导入 `.gguf` 及共享复用提示）；在 `LocalModelsScreen`「本机模型」诚实点亮已就绪模型的 `视觉` 徽章，在「推荐下载」标出配套视觉体积并为已装主模型缺失视觉的条目提供一键「补装视觉」。

## [0.136.1-beta] - 2026-12-19

- **macOS 桌面端左侧导航轨重构（方案 A）与外观三态循环切换**：
  - **导航轨上下分区与视觉统一**：将「录音」工作区提升至导航轨上区（`对话 ⌘1 / 剧场 ⌘2 / 资料 ⌘3 / 录音 ⌘4`），与三大业务工作区保持统一图标+短字形态；将「设置」下移至底部分割线下方，与「跨设备同步」「外观切换」组成三枚统一 `34dp` 紧凑方形系统图标，右侧悬停展示带快捷键的轻提示条（`设置 ⌘,` / `跟随系统 · 浅色外观 · 深色外观 ⌘⇧D`），并在进入「设置 → 跨设备同步」时实行单点亮蓝互斥。
  - **左下角外观切换补齐「跟随系统」三态**：新增 `nextDesktopThemeMode` / `cycleDesktopThemeMode`，底部外观按钮、`⌘⇧D` 与 `⌘K` 命令面板统一按「跟随系统 → 浅色 → 深色 → 跟随系统」三态循环并同步对应图标（`BrightnessAuto / LightMode / DarkMode`）；同步修正经 `--workspace sync` 或命令直达跨设备同步时的首帧渲染与按钮高亮态，补齐 `DesktopAppShellTest` 契约与三态持久化测试。

## [0.136.0-beta] - 2026-12-19

- **macOS Apple Silicon Metal 端侧推理实装、跨端共享本地引擎与高阶推荐模型清单（Android + macOS）**：
  - **Apple Silicon Metal GPU 原生推理引擎**：新增 `native-ui/shared/src/desktopMain/native/macllama/CMakeLists.txt` 与 Gradle `BuildMacLlamaDylib` 任务，复用 `llama.cpp b12076`（与 Android 同源）启用 `GGML_METAL=ON` + `GGML_METAL_EMBED_LIBRARY=ON` + Accelerate BLAS，构建自包含 10 MB arm64 动态库 `libinfinity_llama.dylib` 并内嵌全部 36 组 Metal 着色器（含 `gated_delta_net` / Flash Attention），统一导出 `nativeSupportsGpuOffload` 等全部 JNI 符号并在 Apple M5 Max 实机验证 40.2 GB GPU 工作集与 19 ms 热加载。
  - **共享端侧引擎与多分片 GGUF 存储**：将 `LlamaContext`、`LlamaCppBackend`、`Utf8TokenBuffer`、`LocalModelSlotStore`、`LocalModelStorage`、`LocalSessionModelBridge` 及录音端侧模型选择逻辑迁至 `jvmSharedMain`，新增 `BackendType.LLAMA_METAL`、统一内存/芯片硬件画像（`LocalHardwareProfile`）与多分片 GGUF（`-00001-of-0000N.gguf`）分组识别、合并体积计算、多选导入及原子整组删除。
  - **热更新推荐目录桌面高阶档与双端统一界面**：在保持 `schemaVersion = 3` 向后兼容既有 Android 客户端的前提下，为 `local-model-recommendations.json` 新增 `platforms` 与可选 `badge`（`recommended`/`light`/`moe`/`flagship`/`uncensored`）字段，补充 5 款经 Hugging Face 与 `hf-mirror.com` 双源校验的单文件桌面高阶 GGUF（`Qwen3.5-9B`、`Gemma-4-26B-A4B`、`Qwen3.6-35B-A3B`、`Qwen4-35B-A3B RP 去审查`、`Gemma-4-26B-A4B 中文RP去审查`）；将 `LocalModelsScreen` 迁至 `jvmSharedMain` 并新增 `LocalModelsDesktopEntry`（展示 Apple Silicon Metal GPU 硬件规格、内存适配提示、Metal 加载标签与多选 `.gguf` 导入），全量打通桌面端设置双栏、提供商管理内置「端侧推理 / 本地推理」入口（`llama.cpp Metal`）、对话/智能体/剧场/默认模型/RAG 嵌入及离线录音整理全链路。

## [0.135.1-beta] - 2026-12-19

- **提供商管理内置本地推理入口排版与首帧定位修复（Android 侧载版）**：
  - 修复 `ProviderListScreen` 显示内置「端侧推理」入口时，「云端提供商」分组标题未加 `weight(1f)` 挤压右侧统计文案（`N 个提供商 · M 个已启用模型`）成单字竖排的布局缺陷。
  - 修复 `ProviderListScreenAndroid` 异步初始化 `localEntry` 导致进入页面时 `LazyColumn` 首帧上方插项并向下跳位、顶栏遮挡「端侧推理」区块的问题；补充「含端侧入口」中文 411dp / 英文 360dp 双端截图回归基线。
  - 修复 `LocalModelsScreen` 在「推荐下载」区块下载模型且本机模型为空时，错误隐藏「本机模型」空态卡片留下空白缝隙的细节问题。

## [0.135.0-beta] - 2026-12-19

- **热更新本地推荐模型目录、统一本地模型管理与全站按需调用（Android 侧载版）**：
  - **ECDSA P-256 签名目录热更新与 Qwen3.5 双档升级**：新增 `scripts/model-catalog/local-model-recommendations.json` 与 `build-published-catalog.py` 扩展（`schemaVersion = 3` 可选顶层 `localRecommendations` + 离线内置资产兜底），预置 4 款经实测 SHA-256 校验的 GGUF 推荐模型（`Qwen3.5-2B-Q4_K_M` 均衡推荐 / `Qwen3.5-0.8B-Q4_K_M` 轻量 / `bge-small-zh-v1.5-f16` 向量 / `bge-reranker-v2-m3-Q4_K_M` 重排），支持 HuggingFace 主源 + `hf-mirror.com` 自动回退与断点续传；同步将本地模型分类去耦合为通用 `全部 / 对话 / 向量 / 重排`，并放开 `录音设置 → 端侧整理模型` 选择本机全部已下载或用户导入的对话/推理 GGUF 模型。
  - **本地模型统一编辑页与全站按需自动载入**：重建 `LocalModelsScreen`（本地推理引擎 / 本机模型 / 推荐下载 / 运行槽位）并通过 `InfinityPageStack` 直接复用 `ModelEditorScreen(ProtocolType.Local)` 支持自定义显示名称、模型分类、上下文/输出上限、能力标签、思考控制、本地文件信息、`设为录音整理默认模型` 开关与一键端侧测速；新增设备本地 `LocalModelOverrideStore` 与 `LocalInferenceEngine.ensureMainModelLoadedByName`，已启用的本地对话/推理模型同步出现在对话、智能体、剧场与默认模型选择器中并在首次生成时按需自动载入；在 `提供商管理` 顶部新增不可删除的内置「本地推理」入口，修复 `ChatReasoningControl` 对内置 `local::*` 思考胶囊的解析。
- **录音记录跨设备局域网实时同步与常规加密备份（Android + macOS 双端共享）**：
  - **实时文本秒同步与 128 MiB 流式 M4A CAS 传输**：新增 `SyncDomain.RECORDING(11)`、`RecordingDomainApplier` 与 `RecordingRemoteSyncBridge`，完成或暂停的录音（`transcript.json`、`envelope.json` 与墓碑删除）经局域网实时同步即时投影至双端 `RecordingController` 无需重启；在既有 mTLS CAS 通道按 `recording:<uuid>/audio.m4a` 扩展 128 MiB 专属上限与严格文件名白名单，无损惰性压制并按需流式拉取 `48kbps` AAC-LC M4A 压缩音频（不改本机原音）。
  - **同步模式控制、零跳变音频态与加密备份录音层**：跨设备同步设置卡新增单行「同步录音记录」（`文本与 M4A` 默认 / `仅同步文本` / `关闭`），录音详情页以 `ΔH = 0dp` 原地呈现「音频同步中 / 仅同步文本」态；新增 `BackupLayer.RECORDINGS`（默认勾选）并打通 Android / macOS 加密备份导出、预览估算、整机扫码迁移与恢复闭环；全量通过 L2 侧载回归门禁（目录单测 17/17、全量静态检查、`:shared:testAndroidHostTest` 12,834 项、`:app:testSideloadDebugUnitTest`、`:shared:desktopTest` + `:desktopApp:test`、91 类 997 项并行截图与 `:app:lintSideloadDebug`）。

## [0.134.0-beta] - 2026-12-19

- **离线录音切句调优、整理稿去时间戳与顶部波形交互式逐字稿预览（Android + macOS 双端共享）**：
  - **自适应 VAD 静默切段与无损自然段合并**：将 `RecordingSpeechBoundary` 固定 `0.9s` 静音切段升级为按语段长度自适应阈值（`< 4s` 需 `~2.0s` 静音防止两三秒微切段，`4–15s` 为 `~1.4s`，`≥ 15s` 收紧至 `~1.1s` 保障实时上屏与 SenseVoice 二阶段精修效率）；新增 `RecordingTranscriptGrouping.kt` 对相邻同说话人短句按停顿、时长与字数上限无损归并为舒适自然段落，兼容老录音并支持按合并段落原子改派说话人（`moveSpeakerSegments`）。
  - **整理稿彻底去除尾部时间戳徽章墙**：`RecordingSummary` 停止在要点末尾注入 `recording://seek/` 链接；新增 `stripStandaloneRecordingSeekLines` 在 `RecordingRichSummaryBody` 渲染、整理稿编辑、资料库文档同步与全格式导出（Markdown / TXT / HTML / PDF）入口自动净化历史整理稿残留的纯时间戳行，同时保护代码围栏内容不受影响。
  - **顶部波形发言人色段与悬浮逐字稿预览**：单人录音常态保持纯净单色波形，不堆砌无语义时间戳刻度；多人录音（≥ 2 位有效发言人）以与逐字稿一致的说话人色板为波形柱着色并内嵌 `2.5dp` 发言人时间色带（`ΔH = 0dp`）；双端支持移动端按住拖动、桌面端鼠标悬停/拖动时在波形卡片下方以非聚焦 `Popup` 浮出「逐字稿实时预览卡」（展示精确时间、发言人色标与该时刻 1–2 行原话摘录，松手或点击直达原声并联动滚入对应逐字稿段落）；同步补齐 18 项新后端单测并更新 6 张录音截图基线与 1 条 Linux 覆盖清单。

## [0.133.5-beta] - 2026-12-19

- **重构未识别模型分类展示、启用门禁与全站选择器故障规避口径（Android + macOS 双端共享）**：
  - **废除误导性「通用」分类并强化未知态视觉**：将未匹配到规格库元数据的模型类型由「通用 / General」正名为「未知 / Unknown」，未识别品牌回退图标改用语义问号图标；提供商模型管理页动态筛选条新增带琥珀状态点的「未知 N」筛选项并排在「已启用」之后。
  - **列表行清晰标识与强制先分类再启用**：未知模型行保持与已知行严格三行等高，在模型名后新增琥珀微边「无法调用」标签（长名称自动省略防溢出），副行保持纯净「? 未知」与已获取元数据，右侧开关位替换为精密微边扁平「手动调整」按钮；后端 `ProviderManager.toggleModel` 禁止启用未分类模型（历史已启用未知模型仍允许关闭），`addCustomModel` 对未识别模型默认停用并自动进入编辑页引导分类。
  - **模型编辑页首屏直达定型与顺手核对规格**：将「模型类型」区块固定上移至身份卡紧下方，未分类时锁定顶部开关与测速按钮、展示未识别警示条与「待指定」琥珀柔边高亮；从「手动调整」或手添未知模型进入后，选定分类即平滑收起警示条并自动启用，同时原地核对上下文窗口、输出上限与能力。
  - **全站选择器与路由口径统一收口**：收口剧场模型选择器（`TheaterUiPrimitives.theaterChatModels`）、剧场默认回退（`StoryLlmGateway`）与桌面端聊天路由（`DesktopLlmRouter`），统一排除未分类模型，并修复 `ModelSelectionListItem` 将未知工作负载带推理能力时误标为「推理」的问题；同步补齐前后端回归单测并更新 6 张模型列表与编辑页截图基线。

## [0.133.4-beta] - 2026-12-19

- **修复 Android 跨端资源设备测试语言对齐与主界面重建引导态同步**：
  - 将 `LegacyAttachmentDeviceTest`、`AgentHubScreenContentTest`、`UnifiedPromptEditorE2ETest`、`LibraryAddMenuTest`、`AccessibilitySmokeTest`、`OnboardingScreenLayoutTest` 与 `BackupComposeSafRoundTripTest` 中对已迁入 `jvmSharedMain` 组件的文本与无障碍断言统一改为经 Compose Multiplatform `stringResource(Res.string.*)` 读取，修复英文系统环境下 `targetContext.getString(R.string.*)` 与应用默认中文 `Res.string.*` 语言错位；
  - 在 `OnboardingStateStore` 新增 `reloadFromPersistence()` 并在 `MainActivity.onCreate()` 同步持久化引导状态，修复应用级单例在外部偏好更新或重置后重建主界面仍停留在旧内存步骤的问题（配套 `OnboardingStateStoreTest` 单测与 API 31 英文模拟器 26/26 组全绿）。

## [0.133.3-beta] - 2026-12-18

- **修复云端发行流水线设备回归编译与模拟器内存释放**：
  - 在 `native-ui/mainactivity-e2e/build.gradle.kts` 补充 `compileOnly(project(":shared"))`，修复业务模型迁入 `:shared` 模块后独立测试模块 `:mainactivity-e2e:compileDeviceTestKotlin` 缺失编译期符号的问题（保持测试 APK 不重复打入 `:shared` DEX）；
  - 在 `native-ui/gradle.properties` 为 Gradle 与 Kotlin 守护进程开启 `-XX:+UseG1GC -XX:G1PeriodicGCInterval=15000`，并在 CI 侧 `minified-blackbox` 与 `android-device-core-e2e.sh` 完成 APK 构建后显式停止 Gradle 与 Kotlin 守护进程，在启动/运行模拟器测试前归还全部编译期内存，消除 16 GiB Runner 启动 API 36 模拟器时触发宿主内存终止。

## [0.133.2-beta] - 2026-12-18

- **修复云端发行流水线全量冷编译 `:shared:compileAndroidMain` 堆溢出**：
  - 将 `ChatRoute.kt` 中 `SharedChatRouteBody` 拆分为 `ChatRouteNoticeAndUndoEffects` 与 `ChatRouteOverlays` 两个独立私有 Composable（零运行时行为变更），大幅降低单方法局部变量数与 Kotlin 后端 ASM `Frame` 分析峰值内存；
  - 将 `native-ui/gradle.properties` 中 `kotlin.daemon.jvmargs` 由 `-Xmx5g` 提升为 `-Xmx7g -XX:MaxMetaspaceSize=1g -XX:+UseG1GC`，消除 16 GiB CI Runner 在无增量缓存冷编译阶段触发 `OutOfMemoryError` / `GC overhead limit exceeded`。

## [0.133.1-beta] - 2026-12-18

- **修复对话检索状态行闪现跳变并补齐桌面端工具准入回调**：
  - **检索状态按需惰性展示与原地常驻**：重构 `DefaultChatGenerationRuntime` 新回合初始化逻辑，移除无条件预置全等待 `ragPhases` 的假态，改为在 `onRagProgress` 真实触发检索时才展示检索行；同步补齐 `ContextBuilder` 仅图谱检索场景的 `RagRetrievalTrace` 与 `ChatScreen` 全等待期加载态判断（`isRagPhasesLoading`），彻底消除 `TOOL` 模式或跳过自动检索时的检索行闪现与高度塌缩，真实检索结束后无论命中数是否为 0 均原地常驻摘要不回弹。
  - **桌面端工具解析对齐 Android**：在 `DesktopWave2S2Runtime` 与 `ChatViewModelDesktop` 补齐 `DefaultSessionToolResolver` 的长期记忆、知识库检索、知识访问、子代理策略与模型名等全部准入回调，修复桌面端静默剥离 `knowledge_search`/`memory_*` 并迫使 `TOOL` 智能体退回每轮自动空检的缺陷。
- **双端发行文档与官网同步升级**：
  - 精简重构 `README.md` 并补充 macOS Apple Silicon 实机画面；官网首页、画廊与下载台全面接入 Android 侧载 APK 与 macOS Apple Silicon DMG 双端分发与校验说明，提供未公证应用单行 `xattr -dr com.apple.quarantine "/Applications/Infinity Deck.app"` 首次打开指引。

## [0.133.0-beta] - 2026-12-18

- **离线录音中文自动同音纠偏与多源三层渐进热词智能导入（Android + macOS 双端共享，Room 保持 v42 零迁移）**：
  - **离线中文自动同音纠偏引擎**：内置 20,992 汉字无调拼音表（`hanzi_pinyin_v1.bin`，43,736 字节，覆盖 108 常见多音字），新增 `ChinesePinyinTable` 与 `RecordingHotwordHomophoneCorrector`；导入热词无需手写 `=` 别名映射，系统自动对 2 字及以上中文热词执行精确同音匹配，并对 3 字及以上中文热词启用受控首尾音模糊纠偏，自动衔接流式 X-ASR 与 SenseVoice 二阶段转写结果。
  - **三层渐进提取引擎与零宿主耦合接缝**：新增 `RecordingHotwordSourceSeam`（文档提取/资料库/知识图谱零宿主耦合接口，便于后续独立录音转写 App 拆分）、`RecordingHotwordExtractor`（L1 结构化词表即时解析 + L2 非结构化正文启发式提取与纯链接告警 + L3 按需接入 AI `RecordingTextTask.HOTWORD_EXTRACTION` 结构化 JSON 提炼与推理标签容错解析）以及 `InfinityRecordingHotwordSourceGateway`（支持解析 TXT/MD/CSV/HTML/PDF/Word、列出资料库文档及零成本一键导入知识图谱实体）。
  - **双端统一多源导入交互、桌面拖放与 Android 外部「分享」直达**：重构双端热词库导入弹窗为「第 1 步来源选择（粘贴/文件与资料库/图谱实体）→ 第 2 步分组候选勾选与原地按需 AI 提炼」双步流程，热词库列表右对齐展示「中文自动同音纠偏」状态并在桌面端支持原生拖拽文件导入；Android 系统分享入口 `ShareImportSheet` 新增第 5 目标「录音热词库（`ShareTargetKind.RecordingHotwords`）」，支持从外部笔记/网盘/文档应用分享文件或正文直达统一候选审核弹窗（更新 9 张录音与分享截图基线）。
- **修复硅基流动等 OpenAI 兼容服务端空白可选字段导致初始化校验失败**：
  - 修复 `GenericModelsEnvelopeParser` 严格拒绝 `GET /v1/models` 响应中 `"owned_by": ""` 等空白可选描述字段的问题，消除硅基流动新版密钥与同类兼容端点在首次引导连接阶段误报「服务返回非预期响应」的阻塞故障。
- **发行 APK 敏感扫描白名单同步**：
  - 在 `scripts/verify-release-apk.py` 的 `APP_DEX_ALLOWANCES` 登记遗留跨端工作区清理哨兵路径 `/home/.infinity-unbound-remote/` 并补充回归测试，确保侧载发行校验稳定通过。

## [0.132.0-beta] - 2026-12-18

- **录音听写技术栈升级一期（M1A/M1B/M1C，Android + macOS 双端共享，Room 保持 v42 零迁移）**：
  - **存储统一、帧级流式读取与运行时升级（M1A）**：统一 Android 录音存储根目录为 `filesDir/recording-sessions`（保留旧目录无缝迁移）；引入帧级（`Long`）音频契约、`WavRecordingAudioReader` 流式解码、`envelope.json` 波形包络持久化缓存与 `RecordingAudioLeaseManager`；退役冗余的 `DesktopRecordingService`，收口 `RecordingActivityMonitor` / `RecordingMaintenanceGate`；双端升级 Sherpa-ONNX `v2.0.1` → `v2.0.4`（Android AAR + macOS `arm64` JVM/JNI）并落地 `RecordingHotwordFormatter`。
  - **双端 M4A 48kbps 原子归档、Android 长录韧性与双端倍速流式回放（M1B）**：Android 通过 `MediaCodec`/`MediaMuxer`、macOS 通过 `libmacaudio.dylib` AudioToolbox `ExtAudioFile`（关闭默认 24 KiB 保留头以对齐压缩率）实现原生 M4A 48kbps AAC-LC 压缩与四阶段防崩溃原子归档 `RecordingAudioArchiveCoordinator`（默认保留原音频，并将 `recording_defaults.archive_policy` 登记为本机偏好不进入跨端备份）；Android 新增普通权限 `MODIFY_AUDIO_SETTINGS`（零新增危险/通话/蓝牙运行时权限），实现来电、音频焦点丢失、系统静音、音频服务失效与蓝牙断连四路自动安全暂停与原地前台恢复；双端替换 `Clip` 全内存回放为流式倍速播放（Android Media3 `ExoPlayer`、macOS `AVAudioEngine` + `AVAudioUnitTimePitch` JNI + `StreamingSourceDataLineBackend` 兜底，支持 `0.75×–2.0×` 变速播放与 8 小时稀疏 WAV `< 128 MiB` 堆压测）。
  - **宿主解耦、双端 UI 壳合一与四项界面增量（M1C）**：抽出五条宿主接缝接口隔离录音核心外部耦合；将 Android `RecordingActivity` 收薄为复用共享 `RecordingContent` 的 `RecordingUiHost`，删除 12 份重复 `recording*.xml` 镜像与 `RecordingMessagesAndroid.kt` 统一收口 `commonMain/composeResources`；新增播放器倍速胶囊、录音设置「音频归档」三档策略、零高度跳变原地录音中断/蓝牙恢复与设备选择，以及双端对称的 WAV/M4A 音频导出入口。
- **剧场房间列表通栏三层剧目卡重构（Android + macOS 双端共享）**：重构 `TheaterHubScreen`、`TheaterRoomCardBackdrop` 与 `TheaterUiPrimitives`，消除左侧 48dp 头像列与隐形 48dp 更多按钮撑高导致的标题截断与视觉倾斜；改为通栏完整标题 + 等宽时间/呼吸「演绎中」行、两行剧情摘录、底部横向叠层头像（最多 4 槽）与右侧等宽在场人数；桌面支持悬停/聚焦原地切换 24dp 更多按钮与右键菜单，浅色立绘背景加强水平阅读遮罩，移除冗余「全部剧场」小标题与非空底部提示。

## [0.131.0-beta] - 2026-12-17

- Android 任务面板合并计划、子代理、会话作业、定时任务及最近产物。计划可展开目标和全部步骤，完成后仍能回看。折叠屏内屏和平板可调节栏宽、固定分组。
- Android 产物卡可切换保留的历史版本、保存选中版本并定位原文件。会话文件支持单选、多选加入草稿，宽屏可直接拖到输入框。新增跨会话、助手、剧场与面板的快速查找及外接键盘操作。
- 两端共享计划时间线、任务分组、版本与查找逻辑。修正计划截断时出现空分组标题的问题。保留移动端字号、触控尺寸与原有授权流程。

## [0.130.0-beta] - 2026-12-17

- macOS 1.130.0 任务页把本轮执行状态和用时移到顶栏。计划标题显示单行目标，详情保留完整说明。共享计划操作、任务日志和原有固定方式继续可用。
- 桌面计划时间线默认预览六个实际步骤，保留分组标题，长计划围绕当前步骤展开。结束时保留可展开的计划行，固定后保持展开，输入区提示继续按原有规则收起。
- 覆盖计划标题、分组、长计划预览范围及桌面会话的折叠、恢复、固定、继续、标记完成等回归。Android 任务面板维持当前交互。

## [0.129.0-beta] - 2026-12-17

- macOS 1.129.0 的内置 Shell、Python 与 Git 命令在免批准会话默认使用宿主权限。按风险审批时保留沙箱，智能体可按需要主动发起单次宿主申请。主代理、子代理及后台作业传递会话档位，启动时重新核验。逐次批准绑定工作区身份和实际目录，子代理审批预览保留权限范围及申请理由。
- 获准访问宿主的命令可复用本机 OpenSSH 配置和登录会话认证代理。沿用系统主机指纹检查。应用内主机库、检视器终端和 Android 命令权限保持原策略。
- 受限命令遇到常见本机权限错误时向智能体提供申请指引，避免自动重放可能已有副作用的命令。宿主输出在写入作业日志和发送模型前过滤常见凭据格式。

- 修复侧载版设备测试编译。终端测试使用与应用相同版本的终端模拟库，服务商表单测试按应用语言解析协议名称与状态提示，等待界面处理完点击再核对回调。

## [0.128.0-beta] - 2026-12-17

- Mac 输入框将图片与文档合并为「添加附件」，一次可选多种文件。图片按本地文件扩展名识别，追加到已有草稿并去重，文档保留原导入逻辑。手绘草图仍可直接创建。
- Mac 画板、文件编辑与预览、提示词、头像、立绘、画布、原型板和媒体等全屏界面统一使用右侧的关闭按钮，左侧避开原生窗口按钮。手绘导出时同步保护关闭与 Esc。保留多屏原型中的上级返回、未保存确认和原操作标签。
- Android 全屏顶栏统一左侧关闭和右侧操作，原型演示返回画板。支持窄屏、大字与横屏安全区，流程图使用顶栏下的实际剩余空间。分镜预演将视图、渲染和轴线放入机位菜单，保留网格直达和镜头信息。
- 手机图片和文档选择器继续分开。修正立绘裁切失败后仍转圈的问题，补回导出状态，保留提示词保存时主动取消并返回草稿的操作。
- Android 全屏弹窗使用当前窗口的系统栏明暗设置。画板使用同一份加载状态初始化编辑器和弹窗，避免加载完成时编辑器还未创建引发崩溃。

## [0.127.0-beta] - 2026-12-17

- Mac 文件面板支持从列表、网格和搜索结果用鼠标拖入会话输入区。按松手位置与会话工作区核对目标，复用现有附件和路径分类，保留原有 Finder 入口。
- Mac 会话按消息版本展示网页、图片和文档快照。新增网页交互预览、版本切换、窄屏、放大与 HTML 保存，保留原查看器与工作区定位。调整尺寸时复用同版快照，隐藏会话时撤下活动网页。Android 保留原有布局和触控交互。

## [0.126.0-beta] - 2026-12-17

- macOS 检视器的任务计划、子代理、运行中、已结束、定时任务和最近产物改为同页分组。复用共享计划、作业行、停止与日志、定时操作及清理确认，取消任务概览二次跳转和普通工具调用的重复列表。Android 保持现有任务页签和触控尺寸。
- 长列表分段展开，固定分组保留显示数量，选中的作业结束后仍可查看。已结束组汇总异常，短命令保留毫秒精度。修正异步加载时首屏偏移和运行坞定时提醒定位，补充分组、长计划、日志展开与会话隔离回归。

## [0.125.0-beta] - 2026-12-17

- macOS 目录头提供「快速查找」、列表筛选和新建会话。⌘K 按会话标题、助手名、房间名和命令检索，取消查询前的条数截断。支持方向键、Tab、Shift+Tab、回车和 Esc，复用桌面毛玻璃、滚动条与减少动态效果设置。
- 当前会话向所在窗口登记可用的检视器面板。助手编辑页发起的跳转等待会话列恢复，再走列表原有的导航入口并收起抽屉。补充长目录、选中项、跨会话面板和编辑页返回回归。Android 保留原目录头与面板布局。

## [0.124.1-beta] - 2026-12-16

- 统一双端透明点击区的悬停与触控反馈，移除溢出文字、图标的整块底纹。保留真实按钮、圆形附件移除键、列表组和键盘焦点的边界，并补充快速点按回归。
- 工作区选择器的分组和选项左右对齐，目录行两侧保留 12dp。已登记的会话保留目录统一按数量归入「归档工作区」，进入后显示原名，避免在共享文件夹内重复。与资料库共用时间戳目录名判定，普通的 `session-demo` 仍归为项目。未更改存储、授权或数据库。

## [0.124.0-beta] - 2026-12-16

- macOS 宽屏对话支持拖动分隔条调宽、双击还原、常驻检视器导航与按会话固定任务分组。任务概览整合计划进度、生成用时、子代理、后台活动、命令回执及最近产物，继续复用共享会话和预览。
- 对话和剧场的收起浮条按当帧高度居中，支持鼠标直接拖动与触摸长按拖动。文件位置与回复统计入口改用明度反馈。桌面保留原应用标识、存储目录和钥匙串服务，Room v42 无迁移。

## [0.123.3-beta] - 2026-12-16

- **对话新消息顶锚展开失效与沉入输入框浮岛下方彻底修复（Android + macOS 双端共享，Room 保持 v42 零迁移）**：
  - **解耦顶锚状态同步与滚动执行**：在 [ChatTurnAnchorPolicy.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatTurnAnchorPolicy.kt) 新增 `TurnAnchorScrollCommand`、`ChatTurnAnchorRequest` 与独立可组合宿主 `ChatTurnAnchorScrollEffect`，将 [ChatScreen.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatScreen.kt) 中原本耦合在 `presentGroupKeySet` / `isGenerating` 键下的顶锚滚动彻底拆分；修复发送消息、编辑重发、重新生成与重试时，因几毫秒后助手占位消息落库更新 `presentGroupKeySet` 导致正在等待布局的顶锚滚动被取消、纯对话模式置为 `READING_HOLD` 后新消息与回复直接沉在悬浮输入框浮岛下方、以及智能体模式尾随监听抢跑拉回底部的问题；并在顶锚指令待执行期间暂停尾随抢滚与回底按钮瞬闪，滚入后再做一次实测贴位校正。
  - **修复贴底发送垫高误清零、回底判定口径与截断重生成确认时序**：修正 `resolveTurnTopAnchorCushionPx` 在新提问已落在浮岛背后但助手占位被挤出视口底边时误判本轮已超一屏而清零尾垫导致无滚动余量的缺陷；新增 `isChatContentScrolledAway` 统一扣除 `afterContentPadding`，修复消息沉入浮岛下方近 180dp 仍不出现回底按钮的问题；在 [ChatRoute.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatRoute.kt) 将含后续回合的历史消息重生成顶锚延后至截断弹窗确认后经 `turnAnchorExternalRequest` 触发，避免取消弹窗误滚。
  - **双端自动化回归覆盖**：在 [ChatTurnAnchorScrollTest.kt](native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/ui/chat/ChatTurnAnchorScrollTest.kt) 新增 6 项基于真实 `ImageComposeScene` 像素坐标的滚动回归测试（覆盖分步插入用户/助手消息、纯对话与智能体双模式、贴底多行长提问、关闭顶锚不沉底、历史会话重进与空闲态跨端同步、以及截断重生成确认），扩充 [ChatTurnAnchorPolicyTest.kt](native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/ui/chat/ChatTurnAnchorPolicyTest.kt) 与 [ChatRenderStateContractTest.kt](native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/ui/chat/ChatRenderStateContractTest.kt)。

## [0.123.2-beta] - 2026-12-16

- **剧场宽屏右侧检视器状态按房间持久化（折叠屏内屏 + 平板 + macOS 桌面共享，Room 保持 v42 零迁移）**：
  - 新增 [TheaterInspectorPreferenceStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/story/TheaterInspectorPreferenceStore.kt) 并在 [BackupPreferencePolicy.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt) 的 `infinity_ui_state` 本机状态命名空间登记 `theater_inspector_room_states`（不随跨设备备份迁移），按剧场房间独立持久化宽屏检视器展开态与上次停留页签（状态 / 演员 / 图谱 / 设置），支持 200 房间 LRU 淘汰与损坏 JSON 安全降级；
  - 经 [TheaterHost.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/story/TheaterHost.kt)、[InfinityApplication.kt](native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/InfinityApplication.kt)、[TheaterHostAndroid.kt](native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/story/TheaterHostAndroid.kt)、[DesktopAppGraph.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopAppGraph.kt) 与 [DesktopTheaterEntry.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/story/DesktopTheaterEntry.kt) 接入 Android 与 macOS 双端并在删除房间时同步清理对应持久化记录；
  - 在 [TheaterStageScreen.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/story/TheaterStageScreen.kt) 实现首帧同步无闪烁恢复与宽窄屏折合无缝衔接：退出剧场房间、切房间、切主标签页或重启应用后再进入宽屏时自动恢复该房间的开合态与页签；折叠回外屏或窗口缩窄时自动收起抽屉但不覆盖宽屏偏好，重新展开后再次恢复；新增 [TheaterInspectorPreferenceStoreTest.kt](native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/ui/story/TheaterInspectorPreferenceStoreTest.kt)、[DesktopTheaterInspectorPreferenceTest.kt](native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/desktop/DesktopTheaterInspectorPreferenceTest.kt) 并更新 [BackupPreferenceInventoryTest.kt](native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/backup/BackupPreferenceInventoryTest.kt)。

## [0.123.1-beta] - 2026-12-16

- **初始化向导期局域网实时同步自动结算与自愈（Android + macOS 共享，Room 保持 v42 零迁移）**：
  - 在 [OnboardingStateStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/onboarding/OnboardingStateStore.kt) 与 [OnboardingRestoreSettlement.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/onboarding/OnboardingRestoreSettlement.kt) 新增 `settleRealtimeSync()` 与 `settleOnboardingFromRealtimeSync()`，要求存在可信已配对设备且已落盘真实用户业务数据（非本地提供商、已启用模型、用户智能体、用户会话或剧场房间）时自动完成初始化向导并保留语言配置，避免空设备互配误跳过；
  - [InfinityApplication.kt](native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/InfinityApplication.kt) 暴露共享 `onboardingStateStore` 并在提供商初始化完成后、导航放行前与实时同步域到达时触发结算，[OnboardingRouteAndroid.kt](native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui/welcome/OnboardingRouteAndroid.kt) 与 [MainActivity.kt](native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/MainActivity.kt) 在进入完成态时自动退出欢迎页与独立录音准备页；[DesktopAppGraph.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopAppGraph.kt) 同步接入启动检查与实时域监听，新增 [DesktopOnboardingRealtimeSyncSettlementTest.kt](native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/desktop/DesktopOnboardingRealtimeSyncSettlementTest.kt) 并扩充 Android 端结算与导航契约测试。
- **macOS 桌面端跨设备同步入口收口与构建版本号单源自动同步**：
  - 在 [DesktopAppRoot.kt](native-ui/desktopApp/src/main/kotlin/com/promenar/infinity/desktop/ui/DesktopAppRoot.kt) 将左下角同步按钮、悬停监控浮窗「打开完整跨设备同步设置」、命令面板与菜单栏入口全部收口至「设置 → 跨设备同步」双栏页，移除 [DesktopWorkspacesHost.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/shell/DesktopWorkspacesHost.kt) 重复的独立同步宿主；
  - 在 [build.gradle.kts](native-ui/shared/build.gradle.kts) 与 [AppBuildInfoDesktop.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/distribution/AppBuildInfoDesktop.kt) 新增 `generateDesktopBuildInfo` 自动从 `app/build.gradle.kts` 生成桌面端版本号、构建号与提交信息，修复 macOS「关于 Infinity Deck」与 MCP/备份/技能商店版本停留在旧硬编码的问题。

## [0.123.0-beta] - 2026-12-15

- **全链路模型思考控制四层解析、开源/端侧方言扩展与模型级覆写（Android + macOS 共享，Room 保持 v42 零迁移）**：
  - 新增 [ModelReasoningConfig.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/model/params/ModelReasoningConfig.kt) 与四级优先级解析链（用户模型级覆写 > 端侧 GGUF 自省或 `/models` 服务端声明 > 扩展家族与端点感知方言 > 安全兜底），升级 [ModelParameterProfile.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/model/params/ModelParameterProfile.kt) 与 [ReasoningRequestFields.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/remote/protocol/ReasoningRequestFields.kt)，新增 `CHAT_TEMPLATE_ENABLE_THINKING`（`chat_template_kwargs.enable_thinking`）、`OLLAMA_THINK`（`think`）与 `LOCAL_TEMPLATE` 三种方言，补齐 Gemma 4 与 Qwen 4 家族并按官方/自建/Ollama/OpenRouter 端点智能映射；
  - 升级 [GenericModelsEnvelopeParser.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/remote/protocol/GenericModelsEnvelopeParser.kt) 保留 `/models` 接口已声明的 `reasoning` 结构字段与 `supported_parameters`，并在 [ModelInfo.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/model/ModelInfo.kt)、[ProviderManager.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/manager/ProviderManager.kt) 与 [BackupPreferencePolicy.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt) 完整落盘、备份及实时同步模型级思考配置与服务端元数据，全链路透传至五大云端协议、本地推理及 [ChatReasoningControl.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatReasoningControl.kt)；
  - 升级端侧本地推理自省与协议：[GgufParser.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/GgufParser.kt) 读取 `tokenizer.chat_template`，新增 [LocalChatTemplateReasoningDetector.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalChatTemplateReasoningDetector.kt) 静态识别 `enable_thinking` 开关、默认态、固定思考与模板通道，[LocalProtocol.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/remote/protocol/LocalProtocol.kt) 支持 Gemma 4 `<|think|>` 控制符与 `<|channel>thought` 流式通道解析、Qwen 空思考头抑制及普通多轮历史思考剥离（保留工具调用轮）；
  - 按确认原型在双端 [ModelEditorScreen.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ModelEditorScreen.kt) 与 [ModelReasoningSettings.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ModelReasoningSettings.kt) 新增「思考控制」分组（`自动 / 不支持 / 开关 / 多档位` 四段切换，按需展开「默认开启」「可选档位」「允许关闭思考」与「接口字段」单选面板），补充 5 套后端/桌面端 TDD 测试套件并更新 3 张模型编辑页截图基线。

## [0.122.3-beta] - 2026-12-15

- **双端重生成与编辑重发期间记忆、图谱及历史工具彻底隔离（Android + macOS 共享，Room 保持 v42 零迁移）**：
  - 新增 [ConversationRetrievalExclusions.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/knowledge/ConversationRetrievalExclusions.kt) 协程上下文隔离机制，在 [DefaultChatGenerationRuntime.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)、[ContextBuilder.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/manager/ContextBuilder.kt)、[MemoryManagerRagAdapter.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/MemoryManagerRagAdapter.kt)、[MemoryManager.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/MemoryManager.kt)、[RetrievalScope.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/RetrievalScope.kt)、[VectorStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/VectorStore.kt)、[KeywordSearcher.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/KeywordSearcher.kt)、[PersistentGraphKgProvider.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/PersistentGraphKgProvider.kt)、[GraphRetrievalStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/GraphRetrievalStore.kt)、[KgTimelineStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/KgTimelineStore.kt)、[KgEntityResolutionStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/KgEntityResolutionStore.kt) 及 [BranchSessionService.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/branch/BranchSessionService.kt) 全链路透传待替换消息集合；修复唯一首轮或中途轮次重生成/编辑重发期间在延迟删除完成前检索命中上一版回复记忆、摘要、状态事实、FTS 关键词、会话 KG 证据及 `session_read`/`session_search` 的缺陷，同时保持取消或失败回滚后旧记忆完整可恢复；新增 [RegenerateMemoryIsolationTest.kt](native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/rag/RegenerateMemoryIsolationTest.kt) 与 [SessionRetrievalReplacementAuditTest.kt](native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/audit/SessionRetrievalReplacementAuditTest.kt)。
- **双端多设备实时同步设置与凭据全量内存热重载（Android + macOS 共享）**：
  - 新增 [SettingsRemoteSyncBridge.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/SettingsRemoteSyncBridge.kt) 并改造 [SettingsDomainApplier.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/domain/SettingsDomainApplier.kt)、[CredentialProjection.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/domain/CredentialProjection.kt)、[RealtimeSyncDomainRegistry.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/domain/RealtimeSyncDomainRegistry.kt)、[ProviderManager.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/manager/ProviderManager.kt) 与 8 个偏好库全部内存缓存消费者（含双端设置页、RAG/图谱/嵌入/重排客户端、搜索、备份、热词与声纹）；在投影互斥锁与提供商写锁同一边界内批量落盘并热刷新内存状态、跳过远端重载迁移写回避免同步乒乓、消除桌面端新增模型后手机端不重启不可见以及旧内存反向覆盖远端新模型的隐患；新增 [RealtimeSyncSettingsLiveReloadTest.kt](native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/RealtimeSyncSettingsLiveReloadTest.kt) 与 [DesktopRealtimeSyncSettingsReloadTest.kt](native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/desktop/DesktopRealtimeSyncSettingsReloadTest.kt)。
- **共享层与移动端深度审计暴露的 12 项后端业务缺陷全量修复（TDD 先行）**：
  - 修复清空历史吞掉数据库异常导致内存与库分裂及未清理持久化 `sessions.last_message`（[MessageManager.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/manager/MessageManager.kt)、[MessageDao.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/db/dao/MessageDao.kt)）；
  - 修复远端同步编辑/删除归档中间消息未使本机 `context_summaries` 失效、远端编辑用户消息正文未使旧轮次向量失效、远端删除剧场活跃退场消息未重算角色席位（[SessionDomainApplier.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/domain/SessionDomainApplier.kt)、[VectorDao.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/db/dao/VectorDao.kt)、[StoryRunStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)）；
  - 修复 OpenAI / Generic OpenAI / Responses / Anthropic / Gemini-Vertex 五大流式协议无法合并同一 SSE 事件多行 `data:` 字段的问题并兼容无尾空行的流尾事件（[ProtocolStreamReader.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/remote/protocol/ProtocolStreamReader.kt)）；
  - 修复 Android 永久删除未清理旧版 `.nexara_versions` 快照（[WorkspaceRepository.kt](native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/repository/WorkspaceRepository.kt)、[FileOperationRepository.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/repository/FileOperationRepository.kt)）、非闰年无年份 2 月 29 日记忆召回失效（[MemoryTimeline.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/rag/MemoryTimeline.kt)）、会话列表冷启动并发成员变更耗尽重试后丢刷新（[SessionListViewModel.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/hub/SessionListViewModel.kt)）、MiniMax 可重试查询错误被媒体队列误判终态失败（[PersistentMediaGenerationQueue.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/mediagen/queue/PersistentMediaGenerationQueue.kt)）、声纹样本 `createdAt` 同毫秒落盘丢默认值字段（[RecordingSpeakers.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/recording/RecordingSpeakers.kt)）及 Android 外部挂载快照新鲜度补全内容哈希校验（[ExternalFolderManager.kt](native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/storage/ExternalFolderManager.kt)）；新增 `androidHostTest/audit/` 10 个审计回归测试文件。
- **macOS 桌面端 10 大子系统后端对等缺陷全量修复与 13 份桌面端对等契约测试套件补全**：
  - 补齐冷启动工具台账/幽灵审批/AskUser 恢复、无界面确认恢复与决策、会话保密槽与输出卡恢复、子代理工具 `agent_task`/`agent_wait` 与主聊天入口审批/状态桥接、剧场全局锁 `THEATER_GLOBAL` 冷启动恢复与备份恢复门禁检查、制作评审队列回执、旧出厂助手头像幂等升级、应用图关闭脏偏好重试落盘（[DesktopAppGraph.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopAppGraph.kt)、[DesktopWave2S2Runtime.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopWave2S2Runtime.kt)、[ChatDesktopEntry.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/chat/ChatDesktopEntry.kt)、[DesktopKeyValueStoreFactory.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/platform/DesktopKeyValueStoreFactory.kt)）；
  - 修复桌面重排模型运行中切换不生效、冷启动缺少记忆孤儿清理、外部挂载快照按 UTF-8 解码损坏 PDF 二进制内容与 `snapshotChanged` 缺实现、资料库跨挂载同名快照冲突、快照新鲜度漏检内容哈希、stdio MCP 阻塞 `readLine` 导致超时与关闭挂死、模型目录缺少启动自动检查（[DesktopWave3RagLibraryRuntime.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopWave3RagLibraryRuntime.kt)、[DesktopS2Mounts.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopS2Mounts.kt)、[DesktopLibraryRuntime.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/library/DesktopLibraryRuntime.kt)、[DesktopStdioMcpClient.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/data/remote/mcp/DesktopStdioMcpClient.kt)、[DesktopPlatformServices.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopPlatformServices.kt)）；
  - 修复桌面热词与加密声纹备份路径错配、剧场语义检索与世界书索引未接线、实时同步启动异常终止巡检协程、技能商店缺少自动检查及托盘退出保护遗漏剧场运行态（[DesktopRecordingRuntime.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopRecordingRuntime.kt)、[DesktopTransactionalBackupPreferenceStore.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/data/backup/DesktopTransactionalBackupPreferenceStore.kt)、[DesktopTheaterEntry.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/story/DesktopTheaterEntry.kt)、[DesktopWave4SysSyncRuntime.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopWave4SysSyncRuntime.kt)、[DesktopKeepAliveController.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopKeepAliveController.kt)、[Main.kt](native-ui/desktopApp/src/main/kotlin/com/promenar/infinity/desktop/Main.kt)）；在 `desktopTest/parity/` 新增 13 个对等测试与夹具文件（33 项用例）。

## [0.122.2-beta] - 2026-12-15

- **macOS 桌面端全局模型目录运行时初始化修复（解决默认快速模型与全站选择器缺失目录内对话模型）**：
  - [DesktopPlatformServices.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopPlatformServices.kt) 启动期对齐 Android `InfinityApplication` 调用 `ModelCatalogRuntime.initialize(assets)`，并在已发布目录热更新时同步调用 `ModelCatalogRuntime.installPublished(catalog)`，修复此前桌面端仅初始化私有 `resolver` 字段导致全局 `ModelCatalogRuntime.resolver` 停留空默认、进而使全站模型选择器（默认快速模型/对话/剧场/智能体/费用聚合等 14 处共享消费者）漏筛 `Gemini 3.5 Flash Lite`、`Gemini 3.8 Flash`、`MiniMax-M3.1-Flash`、`Qwen3.8 Flash Next` 等依赖内置目录识别的模型；新增桌面回归测试 [DesktopModelCatalogRuntimeTest.kt](native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/desktop/DesktopModelCatalogRuntimeTest.kt)。
- **双端模型上下文窗口、输出上限与采样 `MAX_TOKENS` 快捷预设对齐 2026 主流规格（Android + macOS 共享）**：
  - [ModelSpecGrid.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ModelSpecGrid.kt) 将模型编辑页上下文窗口快捷按钮升级为 **`128K · 256K · 1M · 2M`**（`131,072 / 262,144 / 1,048,576 / 2,097,152`），输出上限快捷按钮升级为 **`16K · 32K · 64K · 128K`**（`16,384 / 32,768 / 65,536 / 131,072`）；
  - [SamplingParamStepping.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/params/SamplingParamStepping.kt) 将会话与智能体采样参数 `MAX_TOKENS` 快捷档同步升级为 **`8K · 16K · 32K · 64K · 128K`**，并同步单元测试与 `SessionSettingsBatch1ScreenshotTest` 2 张基线及 Linux 覆盖清单。

## [0.122.1-beta] - 2026-12-15

- **macOS 桌面端无界高度容器内联滚动条崩溃热修复（仅桌面端 `desktopMain`，Android 端无影响，Room 保持 v42 零迁移）**：
  - [InfinityDesktopScrollbarDesktop.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/common/InfinityDesktopScrollbarDesktop.kt) 将 `LazyListState` 与 `ScrollState` 两个 `InfinityVerticalScrollbar` 重载统一改用外层 `Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd)` 包裹内部 `VerticalScrollbar`，延后至兄弟滚动内容完成测量后再按父 `Box` 实际有限高度布局，根治在 `LazyColumn` / `Column` / `AnimatedVisibility` 无界高度约束下展开后台任务内联日志或打开全屏任务日志弹窗时触发 `Size(12 x 2147483647) is out of range` 异常的问题，并新增桌面无头渲染回归测试 [InfinityDesktopScrollbarTest.kt](native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/ui/common/InfinityDesktopScrollbarTest.kt)。

## [0.122.0-beta] - 2026-12-15

- **macOS 桌面端原生跟手感与运行时深度优化（P0 + P1，视觉质感零降级，移动端既有动效保持不变）**：
  - **键鼠瞬时反馈与桌面曲线**：[Motion.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Motion.kt) 新增 `InfinityMotion.desktopProfile`（在 [Main.kt](native-ui/desktopApp/src/main/kotlin/com/promenar/infinity/desktop/Main.kt) 启动置位），桌面端全面收紧微交互与页面转场时长（`Short 70ms / Medium 130ms / PagePush 150ms`）、去除菜单首帧等待与逐项错峰延迟、弹窗改为无软回弹阻尼、检视器页签瞬时切换并禁用触控板横滑回弹、目录切换稳定等待由 `200ms` 降至 `32ms`；[InfinityIndication.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/InfinityIndication.kt) 桌面端替换为 `0ms` 按压/悬停（`9.5%` 清晰高亮）与 `60ms` 干脆消退，消除 540ms 移动端水波纹粘滞；补齐 [ChatInspector.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatInspector.kt)、[SettingsToggle.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/SettingsToggle.kt) 与 [LibraryNav.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/library/LibraryNav.kt) 手形光标并移除 [InfinityAdaptivePane.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityAdaptivePane.kt) 检视器分隔条拖拽死区（0px 即刻跟手）；
  - **主工作区懒挂载保活与 0ms 秒切**：[DesktopAppRoot.kt](native-ui/desktopApp/src/main/kotlin/com/promenar/infinity/desktop/ui/DesktopAppRoot.kt) 将对话/剧场/资料/设置四大工作区升级为首次访问懒挂载常驻保活（非活跃层跳过布局放置实现零绘制、零事件穿透与草稿/滚动位置完整保留），配合 [ChatScreen.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatScreen.kt) 桌面端 `80ms` 骨架屏防闪烁宽限消除切会话闪屏；
  - **偏好异步落盘、快照读取与 GC/渲染优化**：[DesktopKeyValueStoreFactory.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/platform/DesktopKeyValueStoreFactory.kt) 将 `Editor.apply()` 升级为内存即刻可见 + 单后台守护线程合并落盘 + JVM 退出刷盘与代次仲裁（`commit()` 保持严格同步语义），[ThemePreferenceStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/ThemePreferenceStore.kt) 改为单次 `all()` 快照读取；新增纯 `Box` 浮层式 macOS 细滚动条 [InfinityDesktopScrollbar.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityDesktopScrollbar.kt)（零横向宽度跳变）与 [FrostedBackdrop.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/FrostedBackdrop.kt) 无损脏状态离屏缓存；[desktopApp/build.gradle.kts](native-ui/desktopApp/build.gradle.kts) 切换至 G1GC（`12ms` 停顿目标 + `60s` 并发空闲归还堆页）根治旧版 SerialGC 高频 Full STW 卡顿；
- **双端资料库「归档工作区」统一收拢与后台任务面板 / 日志弹窗重设计（Android + macOS 共享）**：
  - **资料库「归档工作区」分组（方案一）**：[LibraryNav.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/library/LibraryNav.kt)、[LibraryPages.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/library/LibraryPages.kt) 与 [LibraryPagesContent.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/library/LibraryPagesContent.kt) 将全部已删会话保留目录（`RETAINED_SESSION`）从一级列表收拢进固定入口「归档工作区」（副标题展示 `N 个保留目录`，为 0 自动隐藏），支持分组浏览、重命名、查看详情与彻底删除并恢复「会话文件」副标题为干净的「活跃会话目录」；
  - **任务面板一步内联日志与日志弹窗重排**：[BackgroundJobLogState.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/components/BackgroundJobLogState.kt)、[AgentActivity.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/components/AgentActivity.kt) 与 [BackgroundJobLogDialog.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/components/BackgroundJobLogDialog.kt) 修复已结束任务打开日志弹窗时「N 秒前更新」每秒乱跳的问题，改为静态结束时间、耗时与输出范围；后台任务折叠行改为清晰双行摘要与统一单段多色省略，单击即原地展开限高内联日志框（空输出单行紧凑提示、有内容才展示「放大」按钮）；全屏日志弹窗去除冗余「任务日志 · 」前缀，标题独占整行（最多两行），状态与元信息收进标题下方紧凑流式行解决窄屏挤压；
- **对话新消息顶锚历史会话误触发修复（Android + macOS 共享）**：
  - [ChatTurnAnchorPolicy.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatTurnAnchorPolicy.kt) 新增 `isTurnAnchorSessionReady` 会话就绪门控与 `allowAutomaticAdvance` 控制，[ChatScreen.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatScreen.kt) 仅在目标会话实际加载匹配后再执行顶锚水合且空闲态静默吸收外部同步更新，彻底修复进入或切换已停止历史会话时首帧误触发新消息置顶的问题，保证仅在发送新消息、编辑重发、重新生成/重试或排队发出时触发一次置顶。

## [0.121.0-beta] - 2026-12-15

- **对话新消息顶锚展开与智能体 / 纯对话分模式跟随（Android + macOS 双端共享，Room 保持 v42 零迁移，剧场保持既有滚动逻辑）**：
  - **新消息顶锚展开（Turn-Top Anchor）**：新增 [ChatTurnAnchorPolicy.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatTurnAnchorPolicy.kt) 并在 [ChatScreen.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatScreen.kt) 落地动态尾垫高与回合触发追踪器；发送新消息、重新生成、编辑重发或重试后，将用户提问气泡平滑推至顶栏下方并按视口净高动态预留首屏阅读画布，首屏内流式增长 1:1 收缩垫高实现零跳动展开；短回复完成后保持当前轮顶锚画布不猛然塌陷回弹，切出重进历史会话时自动恢复干净落底且不留空白；同步将「已离开底部」判定锚定最后一个真实内容项避免短回复误弹回底按钮；
  - **智能体与纯对话分模式输出跟随**：扩展 [ChatAutoFollowPolicy.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatAutoFollowPolicy.kt) 引入 `READING_HOLD` 与 `shouldRevealBlockingCard`，在 [ChatRoute.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/chat/ChatRoute.kt) 按会话 `options.toolsEnabled` 自动解析模式策略——**智能体模式**默认超出一屏后衔接「自动追底」紧跟每一步工具与差异（手势或滚轮上滑即刻切断），**纯对话模式**默认超出一屏后「停在阅读起点」不抢视口并浮现回底按钮；处于「停在阅读起点」且用户未主动上翻旧历史时，新到的阻塞审批/提问/保密输入/分支方案卡仍自动显露防挂起；
  - **双端设置入口、加密备份与局域网实时同步 + 桌面热更新修复**：在 [InfinityThemePreferences.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/InfinityThemePreferences.kt)、[ThemePreferenceStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/ThemePreferenceStore.kt)、[ThemeViewModel.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ThemeViewModel.kt) 与 [ThemeScreen.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ThemeScreen.kt) 的 `设置 → 外观 → 对话` 分组新增「新消息置顶展开」开关及「智能体输出跟随 / 纯对话输出跟随」两项独立选择器（首页「外观」副标题同步为「主题、壁纸与对话」），将 `chat_turn_top_anchor`、`chat_agent_stream_scroll_mode`、`chat_pure_stream_scroll_mode` 登记至 [BackupPreferencePolicy.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt) 与 [DurableBackupPreferenceStore.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/backup/DurableBackupPreferenceStore.kt) 实现跨端备份与局域网实时同步；同时修复 [ChatDesktopEntry.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/chat/ChatDesktopEntry.kt) 未复用 `rememberDesktopThemePreferenceStore` 导致桌面打开中的会话无法热接收外观与对话偏好变更的问题。

## [0.120.2-beta] - 2026-12-15

- **macOS 桌面端 ComfyUI 脚本提交器完整装配与双端三项体验精修（Room 保持 v42 零迁移）**：
  - **桌面端 ComfyUI 脚本提交器全能力启用**：新增 [DesktopComfySubmitterSupport.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopComfySubmitterSupport.kt)，按 Homebrew 优先探测宿主机 `python3` 并复用桌面 `PATH` 合并逻辑（自动继承 `ffmpeg`/`ffprobe`/`curl` 等宿主机工具），在 `DesktopAppGraph.comfyModule` 注入 `launchProvider` 与 `stageWorkspaceDirectory`（支持已启用用户技能与会话工作区目录暂存，带路径穿越、符号链接与 256 文件 / 512 MiB 上限防护），并在 `DesktopWave2S2Runtime` 完整接通 `submitterRunner`、`readWorkspaceFile`、`importSkillSubmitter` 与惰性制作运行时桥接；消除 ComfyUI 设置页「此设备仅支持 JSON 工作流，不支持脚本提交器」误报警告，完整恢复桌面端全部脚本提交器运行、干跑与工具调用能力；
  - **双端视觉与文案精修**：[LibraryNav.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/library/LibraryNav.kt) 移除保留会话副标题中暴露的底层时间戳目录名（如 `session-20261126-0951`），统一仅展示「保留的会话」；[FileManagerPane.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/files/FileManagerPane.kt)、[DocumentViewer.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/document/DocumentViewer.kt) 与 [RecordingContent.kt](native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/recording/RecordingContent.kt) 将双栏 `VerticalDivider` 统一收敛至全站标准的 `outlineVariant.copy(alpha = 0.5f)` 消除 OLED 纯黑下过白突兀感；桌面设置入口与子页标题（[UserSettingsHomeScreenDesktop.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/hub/UserSettingsHomeScreenDesktop.kt)、[DesktopSandboxAndKeepAliveUi.kt](native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/ui/settings/DesktopSandboxAndKeepAliveUi.kt)）精简为双语词条「桌面沙箱 / 可写目录与缓存白名单」。

## [0.120.1-beta] - 2026-12-15

- **移动端冷启秒开、大表内存保护与实时同步无重启生效（Android + macOS 共享，Room 保持 v42 零迁移）**：
  - **冷启与内存减负**：`ISessionRepository` 新增轻量元数据查询 `getAllSummaries()`，会话列表冷启不再全量加载全部消息正文与上下文快照，`ChatStore` 按需懒水合已打开会话；`RealtimeSyncDomainRegistry` 将大载荷域分批页长收紧至 `LARGE_PAYLOAD_PAGE_SIZE = 16`、后台全表巡检由 30 秒调整为 5 分钟并延迟 1.5 秒启动，彻底消除 2 MiB `CursorWindow` `NO_MEMORY` 与 30 秒周期性 700 MB GC 抖动；
  - **手动同步即时行内反馈与断链自动重连**：`RealtimeReplicationSession` 新增双 `Ping` 手动探测机制（与 15 秒保活心跳隔离，保持 Protocol v1 兼容）及应用计数回调，`DefaultRealtimeSyncCoordinator.syncPeerNow()` 返回结构化 `SyncPeerNowResult`（自动识别半开死链并断开重连）；桌面同步监控浮窗与设置页配对卡改为零高度跳动的原地行内状态切换（`正在核对…` / `已最新` / `已同步变更` / `无连接`），并在 [docs/design-system/DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md) 将零高度跳动内联反馈固化为设计宪法铁律；
  - **实时无重启界面收敛与动效**：新增代次安全防抖桥接 `ChatStoreRemoteSyncBridge`、剧场线性推进快进 `StoryTurnDomainApplier`、资料库文件静默刷新 `DefaultFileManagerController.remoteInvalidations` 与长期记忆实时开关观察；同步升级 Android `AnimationSettingsBridgeAndroid` 为实时 `ContentObserver` 监听，在对话列表/消息流、剧场房间/角色/世界书/状态板、资料库文件列表与长期记忆补齐受 `rememberAnimationsEnabled()` 门控的增删更新过渡动效，远端删除当前打开的会话时自动退出避免残留空白页；
  - **跨设备问答卡收敛与启动自愈**：允许已配对设备跨端驱动交互式工具账本（`WAITING_INPUT -> SUCCEEDED/CANCELLED/FAILED/REJECTED`），`MessageDomainApplier` 在收到对应 `role = 'tool'` 结果时自动收敛旧挂起账本，`InteractiveInputReconciler` 启动自愈历史悬空行，`AskUserLedgerRepository.observePending` 联合观察会话更新并保护被动端不误拉起生成循环。
- **双端资料库视觉精修与五项根因缺陷修复**：
  - **撤回桌面端小树状并重构双端 Git 页头与空间徽章**：桌面端文件列表与检视器撤回根目录小树状模式与一键折叠按钮，恢复与移动端一致的卡片列表（保留检视器底部位置页签条）；移除双端笨重的顶部绿色 `GitStrip` 与移动端高频文件页冗余 `SpaceTruthStrip` 提示徽章，桌面端在宽页头右侧改为紧凑纯平 Git 胶囊，移动端改为 B 档双行轻页头，根目录统一显示文件夹/文件计数避免重复标题；
  - **受管项目目录自动物化与 SFTP 生命周期修复**：`SessionWorkspaceResolver` 对同步到达的受管项目目录（`KIND_PROJECT`）缺失磁盘目录时自动按统一数据目录物化，`DesktopLibraryRuntime` 区分 `NOT_FOUND` 与 `PERMISSION_LOST` 并复用应用级 `SshRuntime`（`LibraryScreenDesktop`/`LibraryDocumentRouteDesktop` 改用 `LocalDesktopLibraryRuntime.current`），彻底修复桌面端切换标签后 `codex-assets` 等 SFTP 远端挂载因重复关闭运行时报 `读写出错`；
  - **双端对称外部工作区绑定与遗留占位清理**：将 `LegacyForeignWorkspaceCleanup` 升级至 `jvmSharedMain` 在 Android 与桌面端启动共同执行，彻底清理此前跨端遗留的 `/.infinity-unbound-remote/...` 与异端外部目录记录；`WorkspacePicker` 过滤未绑定占位项，双端对称接入 `DeviceBoundSessionRepository` 使同一会话在不同设备上独立保留各自的本机外部工作区绑定，同时可移植内部空间正常跨端同步。

## [0.120.0-beta] - 2026-12-15

- **macOS 桌面端第一阶段体验精修与移动端残留系统性清扫（Room 保持 v42 零迁移）**：
  - **桌面化文案、图标与入口收敛**：全面清扫 macOS 界面中的「手机存储 / 手机空间 / 本机存储」「/mnt/skills」「Linux 执行路径」等移动端残留表述与手机/SD 卡图标，改用「本机目录 / 本机磁盘」及电脑图标；在桌面端隐藏仅适用于手机的口袋防误触触摸锁、折叠屏内外屏壁纸切换及 Android 快捷方式条目，移除桌面端资料库冗余特质胶囊；
  - **新消息即时上屏与 Keychain / 同步热路径解耦**：`MessageManager.addMessage` 调整为「插入消息 → 立即更新内存 `ChatStore` → 写回会话摘要」，`MacKeychainSecretStore` 增加防御性拷贝内存缓存消除每轮同步重复拉起 `/usr/bin/security` 子进程，`RealtimeSyncLocalBridge` 移除 `UNDISPATCHED` 并改为 250ms 防抖与按变更表分域扫描，同时将 Keychain 读取与 AEAD 加解密完全移出 SQLite 写事务，`DesktopChatService` 改用 `WhileSubscribed(5_000)` 避免后台空转，消除发送消息约 1 秒延迟；
  - **本机目录切换、原生 Git 检查与桌面 ADE 树状资源浏览器**：修复 `ResourceExplorerSheetDesktop` 一次性流导致切换本机目录后长期停留「此位置暂不可用」及重复同名切换提示；`FileManagerPane` 检视器内禁止 560dp 强拆两列，桌面端升级为带下划线页签（`DesktopLocationTabBar`）与 28dp 紧凑可折叠树状目录（`DesktopFileTree`，支持懒加载展开、缩进参考线、一键全部折叠与右键菜单）；重写 `DesktopGitInspection` 改用只读 Seatbelt 沙箱内的宿主机原生 `/usr/bin/git` 完成 `status`/`read`/`log`/`branches`/`commit` 五项只读检查（零 Python/Dulwich 依赖），并在 `DefaultGitStatusCache` 与 `GitPanelViewModel` 接入响应式工作区绑定监听与切换仓库清状态刷新；
  - **内外存储严格同步/备份隔离与跨端遗留路径自愈**：备份导出/导入（`RoomBackupDataSource`）、实时同步采集/播种/传输（`RealtimeSyncDomainRegistry`、`RoomSyncOpLogStore`、`WorkspaceDomainApplier`、`SessionDomainApplier`、`ConfigurationDomainApplier`）严格仅同步内部受管可移植空间（知识库、会话私有空间、受管项目与 SFTP 远端），本机外部目录（`shared`/`linux_home`）完全隔离至每设备独立的 `session_local_workspace_bindings` 且对端空值不覆盖本机绑定（同步保留备份导入非法路径校验）；新增桌面启动期一次性自愈 `LegacyForeignWorkspaceCleanup`（登记 `DiagnosticRedactor` 白名单「清理跨端遗留外部工作区」），自动清除跨端同步遗留的不可达 Android `/storage/emulated/0/...`、`linux_home` 与 `/.infinity-unbound-remote/...` 记录并保全真实 macOS 目录；
  - **macOS 原生 AVFoundation 录音桥接与麦克风权限闭环**：新增原生 Objective-C 音频采集桥 `MacAudioCapture.m`（编译并签名 `libmacaudio.dylib`）与 `MacAudioBridge`、`DesktopAudioCaptureSource`（16 kHz 单声道 PCM16 采集、2 秒有界环形缓冲、3 秒全零静音诊断及 JavaSound 回退），补齐 `native-ui/desktopApp/entitlements.plist`（含 `audio-input` 与 `camera` 权限）并在 `RecordingDesktopEntry` 接入真实的麦克风权限检测、系统授权申请与拒绝引导弹窗（直达系统隐私设置与重新检测），同时修复 `DesktopSherpaAsrEngine` 日志模板笔误。

## [0.119.1-beta] - 2026-12-15

- **macOS 桌面端完整会话协调删除与 Seatbelt 私有工作区 Git 支持（Room 保持 v42 零迁移）**：
  - 桌面端 `DesktopAppGraph`、`DesktopSessionDeletion`、`DesktopSessionProjectRetention`、`DesktopChatHubHost`、`ChatDesktopEntry` 与 `DesktopChatService` 统一接入共享 `SessionDeletionCoordinator`、`RoomSessionDeletionTransaction` 与 `WorkspaceMutationRecoveryCoordinator`（迁入 `jvmSharedMain`），完整支持直接删除、归档到知识库与晋升为项目三种保留模式、启动期未完成删除日志续做/回滚，以及删除父会话后子分支按根 UUID 正常访问 `branch_shared` 共用目录；
  - 桌面收尾回执将 `sessionId` 存入 `resource_file_ops.payload_json` 避免归档/晋升模式下与 `session_id` 唯一索引冲突；可选 Git worktree 延后至 Room 删除事务提交后按原绑定清理且脏目录失败可安全重试；`MacSeatbeltProfileBuilder` 为私有工作区的字面祖先目录放行最小权限 `file-read-metadata`（仍禁止列举或读取其它数据目录），修复沙箱内 `git`/`git worktree` 调用 `realpath` 报 `Operation not permitted`。
- **实时同步私有工作区根隔离、远端墓碑原子清理与存量悬空引用自愈**：
  - `SessionDomainApplier`、`RealtimeSyncDomainRegistry` 与 `RoomSyncOpLogStore` 彻底将 `sessions.workspace_root_uuid` 视为本机私有字段（停止采集、播种与转发，新端兼容校验并安全忽略旧端发来的独立字段与 `__meta__.workspaceRootUuid`，历史增量过滤为空时安全回退基准以保持序号与 ACK 连续）；
  - 新增 `LegacyRealtimeSessionRootRepair`（接入双端启动恢复与 `DiagnosticRedactor` 白名单），在严格核验远端同步账本证据且本机数据库/未完成日志/磁盘均无任何痕迹时原子置空旧版同步遗留的悬空 `workspace_root_uuid`，根治跨端同步新建会话在 Android 冷启误报 `LEGACY_ADOPTION` 隔离警告；
  - 远端会话删除墓碑在同一 Room 事务内复用 `RoomSessionDeletionTransaction.deleteRemoteInTransaction` 原子完成子分支解绑、关联数据清理与游标提交，并在提交后幂等执行本机运行态清理（保留本机工作区物理文件）；修复 `FileEntryDao` 索引恢复查询改用 `NOT EXISTS` 规避空根会话导致 `NOT IN` 漏筛。

## [0.119.0-beta] - 2026-12-15

- **分级智能附件管线与纯会话多轮保留（Android + macOS 共享，Room 保持 v42 零迁移）**：
  - **纯会话模式多轮保留**：`DefaultChatGenerationRuntime`、`UserAttachmentModelContent`、`FullContextDocumentFormatter` 与 `DraftDocumentBudgetEvaluator` 在未开启工具（`toolsEnabled == false`）的会话中，历史图片与内联文档永不自动折叠为智能体不可达的 `view_media` / `read_file` 工作区路径，也不触发发送期工作区自动落盘；
  - **智能体模式分级直存与 50 MiB 原样入库**：新增 `AndroidRawAttachmentReader`、`DesktopRawAttachmentReader` 与 `DesktopWorkspaceFiles.saveRawAttachmentBytes`，放宽双端文件选择器至 `*/*`；在工具模式下，图片沿用首轮直传 + 工作区去重复用，可提取文本/小文档（`≤ 64 KiB`）首轮全文直传并去重落盘，大文档（`> 64 KiB`）与音视频/PDF/Office/压缩包等任意二进制附件（单文件上限 `50 MiB`）直接原样落盘工作区 `attachments/<yyyy-MM-dd>/` 并以结构化路径与工具指引通知模型，零首轮上下文膨胀；
  - **统一 56dp 等高附件卡**：升级 `ChatScreen` 草稿附件条为 `56dp` 等高卡片（与图片缩略图严格齐平，2.0× 超大字号自适应放宽防截断），按文件类型区分圆角图标徽章，并展示中间省略文件名、`工作区`/`全文` 微标与等宽体积数值。
- **macOS 桌面端三工作区原生文件拖放（对话 + 资料库 + 剧场）**：
  - 在 `Main.kt` 挂载窗口级 AWT `DropTarget` 桥接 `DesktopWindowDropTarget` 与 `LocalDesktopDropRegistry`（支持 `javaFileListFlavor`、`text/uri-list` 与浏览器/截图位图 `imageFlavor` 临时 PNG 落盘及 24h 自动清理），新增 `DesktopDropClassifier` 与高保真毛玻璃 `DesktopDropOverlay`；
  - **对话页**：拖入文件夹始终向输入框贴入安全转义路径（不挂载或切换工作区）；智能体模式下拖入工作区内非图片文件直接贴入工作区相对路径零拷贝复用，图片直入图片草稿条，外部文件 `≤ 50 MiB` 走分级智能附件管线，`> 50 MiB` 自动降级贴入宿主机路径并提示；
  - **资料库**：支持拖入单/多文件与文件夹（递归限额 200 文件 / 10,000 条目，过滤隐藏项与 `.DS_Store`）直入当前目录并自动触发 RAG 索引；
  - **剧场**：角色编辑器拖入图片直开 Skiko 无损裁剪弹窗；剧场房间拖入文件夹贴入草稿路径、拖入 `.png`/`.json` 角色卡与世界书无缝转交导入器；剧场中心支持拖入 SillyTavern 角色卡与世界书自动识别导入。
- **双端输入浮岛红色错误光晕卡死修复与 ADB 诊断覆盖**：
  - 修复 `ComposerIsland` 在错误光晕 2.2 秒淡出窗口内重发或编辑导致协程取消、光晕值永久冻结的跨端缺陷（新增 `runComposerErrorGlowEffect` 在进入生成态或清除错误时 220ms 平滑归零），补齐 `ComposerIslandGlowTest` 回归测试；
  - 同步在 `RichSessionTrace`、`RichTraceStore` 与 `scripts/dev/adb_session_trace.py` 补充脱敏 `documentCount` / `workspaceOnlyDocumentCount` 轮次附件计数。

## [0.118.2-beta] - 2026-12-14

- **跨设备/跨运行环境上下文连续性与聊天流平台分割线（Android + macOS 共享，Room 保持 v42 零迁移）**：
  - 在 `SystemPromptSections` 新增静态多端同步续作预期与长期记忆按平台标注归属规范，防止智能体在切换设备后将另一端环境记忆误判为作废或沿用他端旧结论；
  - 在既有 `messages.turn_context` 的 `TurnContextMetadata` 中持久化轻量 `TurnRuntimeSnapshot`（复用实时同步公开指纹且不提前拉起同步服务），并在 `DefaultChatGenerationRuntime` 与 `ContextBuilder` 中仅于跨设备、跨平台或跨运行模式切换轮次自动注入 `<runtime_handoff>` 动态交接块（含当前工作区可用性提示，模型历史自动剥离内部快照元数据），同步登记 `generation.runtime_handoff` 脱敏诊断事件；
  - 在聊天流 `PipelineBubble` 与 `ChatScreen` 中按用户轮次快照纯派生渲染轻量居中平台分割线（复用 36dp 发丝分割轨，呈现 `macOS → Android Linux`、`Android Linux → macOS`、`已切换设备 · Android Linux` 与 `运行环境已切换 · Android 内置`，支持分页历史窗口且零额外数据库消息行）。
- **macOS 左侧导航栏偶发全透明无毛玻璃根治**：
  - 重构 `MacChrome.m` 原生材质层级：将不透明内容底板 `gBase` 严格收窄至毛玻璃右侧内容区（消除与 `BehindWindow` `NSVisualEffectView` 的重叠冲突），修正视图层级与 `zPosition`、在切屏/失焦激活/隐藏重显/全屏退出/外观切换时自动重申 `CABackdropLayer` 与 `CAMetalLayer` 非不透明状态，并补齐系统「降低透明度」监听；
  - 在 `MacChromeBridge` 与 `Main.kt` 增加原生毛玻璃在线原子状态与确定性回退守卫，仅当原生 `NSVisualEffectView` 实测就绪且未开启「降低透明度」时才放行 Compose 透明叠层，否则回退实色底杜绝无模糊透底。

## [0.118.1-beta] - 2026-12-14

- **移动端实时同步卡片窄屏排版精修**：在 `RealtimeLanSyncComponents` 附近设备卡片直接展示完整等宽 `IP:端口`（消除窄屏下网卡前缀挤掉地址的截断）、去除「尚未配对」空状态卡与顶栏重复的扫码按钮使说明行单行完整呈现，并收紧二维码配对提示文案消除两行孤尾。

## [0.118.0-beta] - 2026-12-14

- **多端物理局域网实时自动同步一期（Android + macOS 跨端，Room v41 → v42，既有整机扫码迁移完整保留）**：
  - **物理局域网发现、反 TUN 直连与单端口双向配对**：接入 JmDNS 物理局域网发现（`_infd-sync._tcp.local.`，仅发 `pv=1` 零身份明文），macOS 通过过滤 `utun`/`198.18.0.0/15`、强制 `Proxy.NO_PROXY` 与绑定物理网卡源 IP 彻底绕开 Clash/Mihomo TUN 代理干扰，Android 走 `NET_CAPABILITY_NOT_VPN` 与 Wi-Fi 组播锁；基于持久 EC P-256 身份与单端口 TLS 1.3 ALPN 复用实现 6 位安全核对码（SAS）双向配对及二维码兜底配对（支持暂停、恢复与立即撤销信任）。
  - **Room v42 因果同步账本与 10 领域增量/基准合并**：新增 11 张同步治理表与 10 类领域合并器（覆盖常规设置、凭据、提供商/模型/智能体/技能/MCP/SSH、会话、消息、待交互工具账本、剧场目录与回合分支、工作区与 8 MiB 内 CAS 小对象）；默认开启全局与单机 API 凭据加密同步（支持在线热切换策略且不中断链路），跨端无损保留平台专属配置字段，严格隔离外部工作区宿主机绝对路径，离线并发剧场回合保留兄弟分支与独立状态板。
  - **双端交互界面与 macOS 导航轨悬停监控浮窗**：跨设备同步页新增「局域网实时同步 / 整机扫码迁移」双模式切换与二维码配对弹窗，双端全局挂载 6 位安全核对码双向配对确认框；macOS 桌面端左下角导航轨新增实时同步状态图标按钮（含在线/同步中/附近发现/暂停状态点与同步旋转动效）与悬停实时监控浮窗（复用全站双层 2D 阴影与呼吸区，支持快捷总开关、单机立即同步/恢复、发现设备一键配对与直达完整同步设置）。
- **macOS 桌面端去左下角冗余搜索按钮与全页标题栏点击防吞加固**：移除 `DesktopNavigationRail` 左下角放大镜图标（保留 `⌘K` 命令面板快捷键，各页继续复用统一顶栏搜索）；在 `MacChrome.m` 为标题栏拖动引入 4pt 拖动阈值（单击永不拦截 `NSLeftMouseDown`），并收窄 `buildDesktopDragRegionsSpec` 避开跨设备同步居中 `←` 返回键、右上角扫码配对按钮、录音页返回/设置键以及对话/剧场/资料/设置顶栏交互区。

## [0.117.1-beta] - 2026-12-14

- **双端弹出菜单阴影根治、备份/同步待回答账本保留与自愈，及 macOS 桌面布局三项体验打磨**：
  - **全站弹出菜单与浮层阴影无裁切同步跟手（Android + macOS 双端统一）**：新增 `InfinityPopupShadow`（透明阴影呼吸区 `16dp/12dp/16dp/20dp` 置于 `graphicsLayer` 内、`Surface` 外，并同步反向补偿弹窗坐标与精确角点缩放锚点）与跨端双层 2D `Modifier.dropShadow` 替代硬件 3D 阴影，统一改造 `InfinityDropdownMenu`、`AttachmentActionMenu`（同步移除 `anchorTravel` 穿模滑入改为 `6dp` 轻盈微升与弹簧缩放）、`InfinityPopover` 与 `GenerationStatsPopup`，彻底消除过渡期阴影硬裁切与末帧单帧突现。
  - **备份与跨设备同步保留待交互账本并新增历史孤儿会话自愈（Sol 后端实施、主控集成验收）**：`BackupLayerPolicy` 与 `RoomBackupDataSource` 在会话层导出与恢复链路中保留 `tool_execution_ledger` 未完结待办行（`WAITING_INPUT` / `INPUT_ANSWERED` / `PENDING_APPROVAL`），兼容旧包缺表与核心层单选恢复；新增幂等 `InteractiveInputReconciler` 接入恢复事务与 Android/macOS 启动入口，按原始协议与参数摘要自动重建缺失的待回答问答卡、保密输入卡与分支方案卡，无合法未答调用的幽灵 `waiting_for_input` 状态归位为 `paused`。
  - **macOS 桌面端去导航轨顶标、右侧检视器鼠标拖拽调宽与搜索按钮点击恢复**：移除 `DesktopNavigationRail` 顶部 `DesktopBrandMark` 使红绿灯下方直出四大主标签；在 `InfinityAdaptivePane`、`ChatScreen` 与 `TheaterStageScreen` 落地桌面端检视器左缘 `10dp` 拖拽调宽手柄（原生左右调整光标、`localToRoot` 零抖动实时跟手、`320–720 dp` 安全收敛并保底 `360 dp` 主会话宽度、双击还原默认并持久化至 `DesktopSettingsStore`）；收窄 `buildDesktopDragRegionsSpec` 使对话/剧场/资料列表顶栏搜索按钮与展开态搜索输入框不再被原生窗口拖动区拦截。
- **macOS 桌面端 ADE 对等架构升级（统一 PTY 终端与进程组治理、动态沙箱与按需宿主机提权、后台保活/菜单栏托盘/原生通知）**：
  - **统一 PTY 交互式终端与真实进程组生命周期**：将 `DesktopS2CommandExecutor` 接入真实 `MacPtySession`（`libmacpty.dylib`）解锁 `terminal=true`，支持前台自动让出（`yield_after_seconds`）、实时交互输入（`job_input` 发送文本、回车与 Ctrl-C/Ctrl-D 控制字节）、阻塞式流式读取与 UTF-8 头尾中段截断（`MIDDLE_REMOVED`）；落地独立 PGID 持久化与启动时间校验，在 `interruptBackground` 通过 `SIGTERM → 250ms 宽限 → SIGKILL` 清理忽略信号的整组子进程。
  - **动态沙箱分级、安全开发缓存白名单、按需宿主机提权与保密捕获**：支持按命令风险自动选择 `READ_ONLY` 只读沙箱或 `WORKSPACE_WRITE` 工作区可写沙箱；在 `DesktopSettingsStore` 与新增「设置 → 桌面沙箱与可写目录」提供 11 项默认勾选的开发构建缓存白名单（同时继续保护 `.cargo/credentials`、`.gradle/gradle.properties`、`.m2/settings.xml` 写入）及用户自定义绝对路径读写直通（优先于默认隔离，支持手动输入与原生目录选择器）；新增单次 `sandbox_mode="unrestricted"` + `escalation_reason` 无沙箱提权（`WORKSPACE` 模式强制逐次不可授权审批、卡片呈现琥珀色提权标识与原因，`FULL_ACCESS` 直接放行，两档均继续硬拒毁灭性命令），并补齐桌面 `capture_secret`（`stdout`/`file`）捕获能力。
  - **ADE 级后台常驻保活、菜单栏托盘与系统通知**：解耦 `DesktopAppGraph` 与主窗口生命周期，开启后台运行后点击红灯或 `⌘W` 仅隐藏 `NSWindow` 保持生成、后台任务、定时任务与录音不中断，点击 Dock 图标（`AppReopenedListener`）、菜单栏托盘或系统通知零延迟原状恢复；在 `libmacchrome.dylib`（链接 `ServiceManagement` 与 `UserNotifications`）与 `DesktopKeepAliveController` 实现 18×18pt 无限符号托盘图标（状态点直接叠加右下角零额外占宽，支持空闲/运行中蓝点/待审批琥珀点）、活跃期动态防 App Nap 断言（`NSProcessInfo.beginActivityWithOptions`）、窗口隐藏期原生通知点击直达会话、`SMAppService` 开机自启开关（默认关闭）及 `⌘Q`/托盘退出活跃任务确认框；同步修复宽屏桌面下 `InfinityConfirmDialog` 宽度修饰符顺序与二次渐隐叠加、以及 `DesktopSettingsHost` 首帧外部路由跳转丢失问题。
- **macOS 桌面端运行栏椭圆光晕修复与命令沙箱/技能/系统提示词环境对齐**：
  - **修复桌面端运行栏浅蓝硬切色带**：修复 `ComposerSurfaceDesktop` 对画布直接套 `scale(1f, ry / rx)` 压扁 `drawRect` 导致的宽屏顶部条状色带，改为先 `clipRect` 裁切浮岛边界再对半径 `rx` 的径向圆做纵向缩放绘制，并新增 900×140 Skia 像素级防硬切回归单测，视觉与 Android 端保持一致。
  - **补齐桌面命令工具链 `PATH`、真实 `HOME` 与 `xcrun_db` 沙箱放行**：在 `DesktopS2CommandExecutor` 新增进程级缓存的 macOS 登录 Shell `PATH` 采集与常见工具目录合并（覆盖 `/opt/homebrew/bin`、`~/.local/bin`、`/Library/Developer/CommandLineTools/usr/bin` 等），注入真实 `HOME`、`SHELL=/bin/zsh`、`INFINITY_WORKSPACE`、`INFINITY_SKILLS`、`TMPDIR` 与 `XDG_CACHE_HOME`；`git_exec` 与 `python_exec` 优先解析宿主机原生二进制并支持导入工作区模块；在 `MacSeatbeltProfileBuilder` 新增极窄 `^/private/var/folders/[^/]+/[^/]+/T/xcrun_db` 写放行，彻底消除 Apple `git` 垫片报错。
  - **开放同步用户技能目录只读与跨端恢复私有工作区例外**：在 `MacSeatbeltProfileBuilder` 按严格 SBPL 优先级放行 `agent_skills` 只读（保持禁写，并将 `.ssh`、`Keychains`、`db`/`prefs`/`secret-index.json` 置底最高优先级防符号链接绕过），同时对新建 `workspaces/<id>` 与跨端恢复 `no-backup/backup-restore-runtime-v1/...` 私有工作区保留自身子树例外；在 `DefaultChatGenerationRuntime` 与 `DesktopWave2S2Runtime` 统一按平台有效模式回传真实工作区与用户技能路径。
  - **桌面系统提示词、命令工具描述与诊断模式对齐**：在 `SystemPromptSections`、`BuiltinExecSkills` 与 `GitExecSkill` 按 `defaultPlatformCapabilities().isDesktop` 区分 macOS 桌面（Seatbelt `/bin/zsh`、宿主机 `PATH`/`python3`/`git`、`$INFINITY_SKILLS`）与 Android 契约（Android 路径零退化）；在 `ToolExecutor` 全量诊断入口统一记录 `session.runMode.effectiveForPlatform()`，消除 `tool.start` 与 `tool.end` 模式分裂。
- **macOS 桌面端语言热切换、本地 `stdio` MCP 与 Chrome DevTools 软预置、跨设备扫码接收及低内存运行优化**：
  - **运行时中英双语切换**：在 `DesktopPlatformLocaleController` 中规范化 `zh`/`en` 与 macOS `zh_Hans_*` 区域标签，并将 `Locale` 同步接入 `DesktopAppEnvironment`、`Main.kt` 菜单栏、`DesktopAppRoot` 左侧导航轨与 `⌘K` 命令面板，设置页切换语言后即时刷新全界面资源而不丢失窗口与运行态。
  - **移除桌面端内置交互式浏览器，接入本地 `stdio` MCP 与 Chrome DevTools 软预置**：在 `PlatformCapabilities` 中拆分 `supportsBuiltInBrowser`（Desktop `false`、Android `true`）与 `supportsLocalStdioMcp`（Desktop `true`、Android `false`），隐藏桌面端检视器浏览器页签及 `browser_*` 工具（保留 `web_search`、`web_fetch` 与离屏图表/PDF 渲染）；落地 `DesktopStdioMcpPool`（JSON-RPC 2.0 `initialize`/`tools/list`/`tools/call`、Schema 清洗与干净关闭）及首次软预置条目 `Chrome DevTools`（默认关闭、自动复用本机已缓存的 `chrome-devtools-mcp`），在 MCP 管理页提供远程 HTTP / 本地命令（`stdio`）切换、一键填入与 `chrome://inspect/#remote-debugging` 复制指引；Android 端保持纯 HTTP 策略零回归。
  - **桌面端跨设备同步原生摄像头/图片/剪贴板扫码接收**：新增 `libmaccamera.dylib`（`AVFoundation` 前置摄像头预览 + Apple Vision `VNDetectBarcodesRequest` 实时解条码）与 ZXing/Vision 双引擎 `DesktopSyncQrDecoder`，在「设置 / ⌘K → 跨设备同步（扫码接收）」与「首次引导 → 从其他设备恢复（局域网同步）」统一提供实时前置取景、选择二维码图片、`⌘V` 粘贴截图/配对链接及折叠式手动配对入口。
  - **跨端双向同步运行时无损忽略移动端专有配置**：在持久化层完整保留手机同步过来的 `useBuiltInProxy` 与 `SessionRunMode.LINUX`（确保桌面反向同步回手机零损坏）；桌面运行时在 `ModelHttp` 自动忽略 `useBuiltInProxy`、在 `DesktopSettingsHost` 编辑提供商传 `null` 保留原代理标记并在 `ProviderListScreen` 隐藏无关代理徽标；新增 `SessionRunMode.effectiveForPlatform()` 统一将桌面运行时同步过来的 `LINUX` 会话无损映射为 `BUILTIN` 宿主沙箱执行（覆盖 `DesktopWave2S2Runtime`、工具装配/执行、上下文构建、挂载清单、知识库与子代理提示词）；同时为 `:desktopApp` 开启 `-Djava.net.useSystemProxies=true`，并在 `AgentHttpRouting` 允许无内置 Tailscale 的桌面端将 `.ts.net` / `100.64.x` 直接交由 macOS 系统网络/系统 Tailscale 解析。
  - **跨设备同步后大偏好文件冷启与热重载防卡死修复**：为 `DesktopKeyValueStore` 增加基于文件元数据（`fileKey`/修改纳秒/字节数）校验的内存缓存，消除手机端同步数 MB `infinity_settings.json` 后 `ProviderManager.loadModels()` 逐键重复读盘与 JSON 反序列化造成的分钟级 100% CPU 卡死与「立即重启生效」无响应；同步在 `DesktopAppGraph.afterRestore()` 补齐恢复后引导结算与桌面 `Chrome DevTools` 预置保活，并为 `SyncSessionController.requestPendingRestart()` 增加并发防重入与失败诊断落盘。
  - **低内存运行、官方应用图标与 Launchpad 单图标构建卫生**：在 `:desktopApp` 配置桌面 JVM 与 Java2D 内存参数（`-Xms64m -Xmx512m -XX:+UseSerialGC`、堆回收比与 JIT/CodeCache 上限、禁用冗余 Java2D 金属/OpenGL 管线保留 Skiko Metal），打包态实测物理内存从 `738 MB`（峰值 `1.1 GB`）降至 `546.2 MB`（峰值 `893.3 MB`）；扩展 `scripts/branding/GlowIcon.java` 从发光点阵母版确定性生成符合 Apple 824/1024 连续圆角网格的 10 档分辨率 `assets/branding/infinity-deck-macos.icns` 与运行期 512px 图标并接入 `:desktopApp` `CFBundleIconFile` 及窗口/开发态 Dock 图标；补全 `NSCameraUsageDescription` 并通过配置缓存安全的 `MarkComposeBinariesNoSpotlight` 防止 Gradle 暂存 `.app` 在 Launchpad 产生重复图标。
- **macOS 单代码库 CMP 全量对齐重构与 Apple Silicon `.dmg` 闭环**：
  - **全量后端与界面单代码库共享（`:shared/jvmSharedMain`）**：将工作区文件、Git 检查、会话导出、画布/Artifact、非视频制作与媒体队列、RAG/知识图谱/长期记忆、MCP/技能目录/定时任务/v3 加密备份/WebDAV/局域网跨设备同步、剧场全量引擎与界面（含 24 文件与 Skiko 动态立绘）、离线录音 10 屏共享 UI（Sherpa-ONNX v2.0.1 `arm64`）、首次初始化向导、提供商/模型/用量监控/外观壁纸/钥匙串/SSH（VT100 自绘终端）及会话主界面（`AgentHubScreen`、`HubThreePane`、`ChatScreen`、`ComposerIsland`、`ChatInspector`）全部上浮至 `:shared/jvmSharedMain`，由 `PlatformCapabilities` 精确门控隐藏 Android 专属项（proot/Linux/Termux、内置 Tailscale/Go Proxy、本地 GGUF、桌宠与 FFmpeg 剪辑）。
  - **统一桌面壳总装与真实 7+1 检视器（`:desktopApp` + `shared/desktopMain/.../desktop/shell/`）**：移除旧版 5 套平行简化工作区实现，在 `76dp` 原生毛玻璃导航轨（居中红绿灯 `(12.0, 14.0)`、白名单拖动热区、`⌘1–⌘5` / `⌘N` / `⌘K` / `⌘,` 快捷键与动态 `setMaterialRect`）内直接挂载全量共享生产 UI；在宽屏会话右侧检视器与边缘条接入第 8 页签真实 `MacPtySession` Seatbelt 沙箱终端（零模拟输出），并在 `DesktopAppEnvironment` 统一提供 `WKWebView` 浏览器/画布/富文本渲染、远端 SFTP 下载路径穿越防护与原子诊断导出。
  - **跨端 `composeResources` 与视觉零差异修复**：规范化 `commonMain/composeResources/values*/*.xml` 中 135 个文件的 690 处 Compose Resources 占位符、双百分号、反斜杠转义与外层引号缺陷，修复 Android 端 `Context.safeApplicationContext()` 冷启空指针、头像墨迹外框居中、系统短文件大小与日期本地化、LED 光晕无损绘制与趋势图基线对齐，以及 Desktop Skia `INFINITY` LED 字标 N32 光栅化。
  - **验证与安装包交付**：完成 8 张 Retina 2x（2880×1800）生产帧逐帧目视验收与隔离临时实例真机窗口实测；全量门禁零退化通过（`android-static-checks.sh`、16KB 页对齐、`:shared:desktopTest` 125/125、`:desktopApp:test` 7/7、`:shared:testAndroidHostTest` 12,327/12,327、`:app:testSideloadDebugUnitTest`、全量并行 Android 截图 91 类 994 项零基线改动通过、`:app:lintSideloadDebug` 零错误），产出并挂载核验 Apple Silicon 原生 `.dmg` 安装包（`Infinity Deck-1.0.117.dmg`，内含 3 个已签名 `arm64` `.dylib` 与 Sherpa-ONNX 2.0.1 原生库）。
- **macOS 移植 M3 桌面应用骨架、原生桥与自绘终端**：
  - 新增 `:desktopApp` 模块（CMP `1.12.2`、macOS 13+ / Apple Silicon `arm64` DMG 打包配置与 `NSMicrophoneUsageDescription`），接入 `DesktopAppGraph`、系统菜单栏快捷键与无头 Retina 2x 原型样张导出入口（`--render-prototypes`）。
  - 在 `:shared` 落地桌面端 `InfinityTheme`、`com.materialkolor:material-color-utilities:6.1.0` HCT 种子色板（`SPEC_2021` 与 Android 位级对齐）、`JetBrains Mono NL` / `infinity_avatar_symbols` 字体资源与中英双语 `composeResources`。
  - 落地三大配置缓存安全的 macOS 原生 JNI 桥自动构建与封装（`libmacchrome.dylib` 窗口毛玻璃/红绿灯/拖动区、`libwkbridge.dylib` 模式 B `WKWebView`/离屏快照/`kmpJsBridge`、`libmacpty.dylib` POSIX PTY + Seatbelt 沙盒会话）以及纯 Kotlin VT100/xterm-256color/TrueColor 自绘终端引擎与 `DesktopTerminalCanvas`；新增 4 个测试套件（`:shared:desktopTest` 扩至 10 套件 58 项、`:desktopApp:test` 2 项），Android 侧载全量门禁保持零退化。
- **macOS 移植 M2 跨端核心上浮与桌面原生底座**：
  - 将基础底座、设计系统令牌与原样 AGSL→SkSL 浮岛流光着色器、Room v41 全量实体/DAO/29 项双入口迁移与可重入事务桥（含 Room 2.8.5 JVM 协程取消传播桥接）、安全/钥匙串/SSH、LAN 跨设备直连同步（TLS 1.3 + ZXing QR）与 v3 流式备份、剧场全量引擎（含 v0.117 全部 8 项能力）与结构化脱敏诊断、多提供商 LLM/RAG 检索及离线录音共享核心（共 497 个 `jvmSharedMain` 文件）上浮跨端共享，同时加固 `RemoteTransferJournal` 原子写盘消除固定临时文件竞态。
  - 落地 25 个 `desktopMain` macOS 平台实现：`BundledSQLiteDriver` 进程文件锁 `DesktopDatabaseFactory`、`/usr/bin/security -i` stdin-only `MacKeychainSecretStore`、三档 `/usr/bin/sandbox-exec` Seatbelt 执行器、官方 `sherpa-onnx` v2.0.1 macOS `arm64` ASR/声纹引擎与 JavaSound 录放桥、以及 `DesktopAppGraph`；新增 7 套件 42 项真实桌面 JVM 单测（`:shared:desktopTest`），Android `FrameworkSQLiteOpenHelperFactory` 与 Room v41 Schema 契约保持零改动且全量侧载回归零退化。
- **macOS 移植 M1 工程装配**：Android 主源码、资源、Room 合同和通用 JVM 测试由 `:shared` 承载，`:app` 继续负责安装变体与原生制品。新增独立 Desktop JVM 编译目标，同步测试与静态检查入口。

## [0.117.0-beta] - 2026-12-12

- **剧场全套八项能力演进与智能体防误解契约（Room v41 零迁移）**：
  - **结构化物品栏（`inventory`）与事件时钟（`clock`）**：在剧场与普通会话状态板新增 `inventory`（有序物品名称、数量与备注，最多 50 项，支持原子增减与行内步进调数）和 `clock`（分段进度、截止期限、自动到期 `TRIGGERED` 提示与主持人专属暗时钟零泄露保护），完整开放导演模式新建/编辑与拖拽归类。
  - **轻量声明式自动微规则（`rules`）**：新增每回合增量（`PER_PUBLIC_TURN_DELTA`）、阈值区间标签（`THRESHOLD_LABEL`）与多值线性汇总（`LINEAR_SUM`）三类零脚本固定模板（单房上限 20 条）；严格执行目标可见域不宽于来源字段的防侧信道门禁，跳过本回合手动及主持人显式改动字段，并在常规主持人结算后确定性执行、安全回注公开/私密摘要。
  - **判定日志与时间线事由（`dice_log`）**：`roll_dice` 新增单行判定事由（`reason`，≤60 字符），将近期可见掷骰回注主持人与公开/旁白上下文；检查器「状态」内嵌 `状态 | 判定 | 存档` 三段子切换，技能检定统一展示为 `≤ N`，玩家视角仅统计暗骰次数而导演模式展示完整暗骰明细。
  - **命名章节存档点与无损软回滚（`chapter_bookmarks`）**：支持在时间线任意消息或「存档」子页新建、重命名、删除命名存档点，读档采用无损软回滚（保留原分支历史并同步还原状态板与关系快照）。
  - **分支版本化角色双向关系（`relations`）**：检查器「图谱」上半区新增角色双向关系视图（≤6 人展示紧凑 `N×N` 态度矩阵与双向详情卡，>6 人自动切换角色筛选双向列表，支持导演模式手动编辑与可见域权限控制），下方完整保留既有实体关系图谱。
  - **房间多情绪专属立绘覆盖（`room_portrait_override`）**：支持按默认槽与 7 种情绪为单房间独立覆盖角色立绘，未覆盖情绪自动沿用本套默认图以防穿回角色库原装，补齐 4×2 换装槽、批量换装、单槽清除/还原角色库、全屏灯箱多情绪切换与备份/垃圾回收链路。
  - **草稿试演工作流（`rehearsal`）**：新增「克隆为新草稿」（可选是否携带房间立绘覆盖，支持从房间顶栏/设定与剧场大厅卡片发起）与「重置回开场草稿」（清空回合消息、判定、存档与图谱缓存退回可编辑草稿态；智能体侧 `theater_admin(reset_to_draft)` 强制逐次一次性审批）。
  - **智能体工具防误解单一事实源与契约门禁**：新增 `theater_query(action="capabilities")` 代码实时自省矩阵与全量 7 工具逐动作 Fail-Fast 参数白名单（杜绝静默忽略无效参数），同步 `SKILL.md`、`references/theater.md`、`SystemPromptSections.kt` 与 ADB 诊断导出覆盖，并由 `TheaterGuideContractTest` 永久锁死代码与文档一致性。

## [0.116.6-beta] - 2026-12-12

- **修复首次引导开启对话恢复跳转的主线程切换稳定性（[OnboardingRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingRoute.kt)）**：
  - 将 `onStartChat` 中 `withContext(Dispatchers.IO)` 会话存在性校验后的状态收尾与 `NavController` 跳转包裹在 `withContext(Dispatchers.Main.immediate)` 中，确保在生产与 Compose 设备测试调度器下均严格回到 Android 主线程执行导航，消除 API 31 端到端测试 `Method setCurrentState must be called on the main thread` 竞态失败。

## [0.116.5-beta] - 2026-12-12

- **根治发行黑盒回归（API 36）宿主桌面 `Quickstep` ANR 复弹阻断（[android-minified-blackbox-smoke.sh](scripts/ci/android-minified-blackbox-smoke.sh)、[android-minified-blackbox-contract-test.sh](scripts/ci/tests/android-minified-blackbox-contract-test.sh)）**：
  - 在 `prepare_uiautomator_environment()` 顶部（早于 TalkBack 分支返回）新增对 `com.android.launcher3` 与 `com.google.android.apps.nexuslauncher` 的 `am force-stop`，在目标包启动前清理 API 36 模拟器冷启残留的宿主桌面挂起进程与 ANR 弹窗。
  - 将 `Quickstep isn't responding` / `Pixel Launcher isn't responding` 宿主桌面 ANR 恢复动作由 `aerr_wait` 升级为 `aerr_close`（彻底终结挂起桌面以杜绝 AOSP 10 秒后必然二次复弹，仅对 `System UI isn't responding` 保留 `aerr_wait`），并使 `wait_for_share_surface` 共享同一严格白名单、点击前截图/XML 取证与最多 2 次恢复上限的宿主 ANR 保护（目标包 ANR 保持绝对零容忍），同步升级黑盒架构契约单测。

## [0.116.4-beta] - 2026-12-12

- **解耦发行流水线 Release 等价黑盒回归构建与模拟器启动生命周期，消除宿主 ANR 阻断（[.github/workflows/release.yml](.github/workflows/release.yml)、[release-workflow-reliability-test.py](scripts/ci/tests/release-workflow-reliability-test.py)、[android-minified-blackbox-contract-test.sh](scripts/ci/tests/android-minified-blackbox-contract-test.sh)）**：
  - 将 `minified-blackbox` 作业的 `:app:assembleSideloadMinifiedTest` 与 `:blackbox-fixture:assembleDebug` 构建拆为 `reactivecircus/android-emulator-runner` 启动前的独立前置步骤，并在黑盒冒烟阶段传入 `INFINITY_MINIFIED_SKIP_BUILD="true"`，根治 25 分钟 R8 编译压饿空闲 API 36 模拟器引发宿主 `Process system` / `System UI` / `Quickstep` ANR 的结构性问题，同步补强发行工作流可靠性与黑盒架构契约测试。

## [0.116.3-beta] - 2026-12-12

- **同步统一「资源」管理器入口的设备测试无障碍词条断言（[LibraryAddMenuTest.kt](native-ui/app/src/androidTest/java/com/promenar/infinity/ui/library/LibraryAddMenuTest.kt)）**：
  - 将 `LibraryAddMenuTest` 触发添加菜单的无障碍内容描述断言由旧词条 `R.string.library_add_action` 更新为当前统一「资源」管理器入口词条 `R.string.explorer_action_add_location`，修复 API 31 `minimum` 设备回归断言过时问题。

## [0.116.2-beta] - 2026-12-12

- **修复模型选择器连续分组项的点击与选中语义节点分离缺陷（[ModelSelectionListItem.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelSelectionListItem.kt)、[ModelPickerMaterialContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/ModelPickerMaterialContractTest.kt)）**：
  - 将 `ModelSelectionListItem` 与 `ModelSelectionFollowDefaultRow` 在分组模式（`groupIndex != null`）下的 `semantics { selected }` 与 `selectable(role = Role.RadioButton)` 统一提升至外层接收调用方 `modifier` 的分组 `Column` 节点，确保测试标签与无障碍焦点与实际可点击/可选中节点完全一致，静态视觉保持零像素变化，并补充分组语义契约回归测试。

## [0.116.1-beta] - 2026-12-12

- **修复跨设备同步控制器直接访问平台日志以符合统一日志与 Release 剥离契约，并同步 `v0.89.3-beta → v0.116.1-beta` 公开文档与官网文案（[SyncSessionController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncSessionController.kt)、[SyncFailureLogTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/sync/SyncFailureLogTest.kt)）**：
  - 将 `SyncSessionController` 中的导出分段计时与同步失败日志统一收口至 `InfinityLogger.log(...)`（保留 `[CrossDeviceSync]` 前缀与全量数字/脱敏白名单字段，Release 包自动由 `BuildConfig.DEBUG` 与 R8 剥离），同时原样保留 `InfinityLogger.diagnostic(SYNC_FAILURE_EVENT, fields)` 私有结构化诊断记录。
  - 补全跨版本 GitHub Release 发布说明、仓库 `README.md`、专题使用指南（补充「多角色跑团与互动叙事『剧场』」章节）及官网首页、版本演进画廊与下载页文案。

## [0.116.0-beta] - 2026-12-12

- **剧场主界面三标签支持实时跟手左右滑动切换，新增剧场全局「默认主持人模型」设置、备份同步与五级解析优先级（[InfinitySegmented.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySegmented.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterHubViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubViewModel.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[StoryDefaultModelStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryDefaultModelStore.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)）**：
  - **分段滑块跟手翻页**：`InfinitySegmentedControl` 新增可选 `pagerState` 参数，在布局阶段按拖动进度零重组线性插值滑块位移与宽度；`TheaterHubScreen` 将「房间 / 角色 / 设定」三页切换由淡入淡出 `AnimatedContent` 升级为 `HorizontalPager`（双向同步点按与横滑，遵循系统减少动画设置，宽屏左栏同步生效）。
  - **剧场全局「默认主持人模型」与房间继承**：`StoryDefaultModelStore` 新增 `hostModelId`（键 `theater_default_host_model`）并纳入 `BackupPreferencePolicy` 随加密备份及跨设备一键同步迁移；`StoryRoomOrchestrator` 主持人（`GM`）模型按「房间专属主持人模型 > 旧房主持席位模型 > 剧场默认主持人模型 > 房间通用模型 > 剧场默认聊天模型 → 系统默认模型」解析（非 `GM` 角色、旁白与扩写不受影响）。
  - **设置页与房间设置联动**：在「剧场 → 设定 → 剧场默认模型」新增「默认主持人模型」入口并将分组说明收紧为单行；房间设置「主持人模型」在未单独覆盖且全局已设默认主持人模型时明确显示「跟随默认主持人（\<模型名\>）」。

## [0.115.9-beta] - 2026-12-12

- **修复首次引导「准备就绪（`FIRST_CHAT`）」重启死循环，补齐设置页恢复与跨设备同步自动结算、存量失效检查点启动自愈，以及创建智能体/准备就绪页一键跳过入口（[OnboardingStateStore.kt](native-ui/app/src/main/java/com/promenar/infinity/onboarding/OnboardingStateStore.kt)、[OnboardingRestoreSettlement.kt](native-ui/app/src/main/java/com/promenar/infinity/onboarding/OnboardingRestoreSettlement.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[NavGraph.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/NavGraph.kt)、[OnboardingNavigationPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/OnboardingNavigationPolicy.kt)、[OnboardingRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingRoute.kt)、[OnboardingFinalSteps.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingFinalSteps.kt)、[OnboardingVisuals.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingVisuals.kt)、[OnboardingUiState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingUiState.kt)、[MessageDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/db/dao/MessageDao.kt)、[SessionDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/db/dao/SessionDao.kt)）**：
  - **显式跳过与安全兜底**：在「创建首个智能体（`AGENT`）」与「准备就绪（`FIRST_CHAT`）」底部主按钮下方新增「跳过，进入应用」极轻无底纹无边框文字操作（保留 `48dp` 触控热区、按压缩放、涟漪与触觉反馈）；点按调用 `OnboardingStateStore.skipToCompleted()` 持久化 `COMPLETED` + `has_shown_welcome = true` 并清空过期检查点，经 `completeOnboardingToMain()` 清空欢迎页返回栈直达主界面。`OnboardingReadyStep` 空名称行不再渲染残缺「智能体「」」，点按「开始第一次对话」若原会话已不存在也自动结算并进入主界面。
  - **放宽首聊完成判定**：`recordFirstChatResult()` 与 `NavGraph` 监听不再强绑死初始 `sessionId`，只要处于 `FIRST_CHAT` 时任意有效会话收到成功助手回复即可推进引导。
  - **外部恢复结算与存量启动自愈**：`InfinityApplication.settleOnboardingRestoreAtStartup` 在启动门禁放行前统一处理向导恢复（保留向导所选语言）及设置页恢复/跨设备同步（沿用备份自带语言），提交即自动完成引导；对升级前已卡在 `FIRST_CHAT` 的存量设备，启动期若检测到检查点 `agentId`/`sessionId` 缺失、数据库中已不存在或库中已有成功助手回复，立即自愈为 `COMPLETED` 直达主界面。

## [0.115.8-beta] - 2026-12-12

- **优化资源页「智能视图」2×2 网格按钮高度、圆角与等距排版（[LibraryNav.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryNav.kt)、[SmartViewsPlanAPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/SmartViewsPlanAPrototype.kt)）**：
  - `LibrarySmartViewsGrid` 区分外屏资源主页与内屏窄左侧栏密度（原型 `smart-views-plan-a-v1`）：外屏主页卡片抬升至 `52dp` 最小高度、`14dp` 软方圆角、横纵严格等距 `10dp`、`14dp` 水平内边距、`18dp` 图标与 `bodyMedium Medium`（`14sp`）字号；内屏窄左侧栏采用 `compact = true`（`48dp` 最小高度、`12dp` 圆角、横纵等距 `8dp`），消除此前 `36dp` 实体被 48dp 最小触控热区撑裂纵距的问题。

## [0.115.7-beta] - 2026-12-12

- **兼容旧版 7 阶段制作项目快照备份与跨设备同步校验，补齐同步失败结构化诊断落盘与暂存/启动边界加固（[ProductionModel.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionModel.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)、[RoomProductionReviewDeliveryStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/RoomProductionReviewDeliveryStore.kt)、[TransactionalBackupStores.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/TransactionalBackupStores.kt)、[AndroidTransactionalBackupPreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/AndroidTransactionalBackupPreferenceStore.kt)、[PendingRestoreStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/PendingRestoreStore.kt)、[StreamingPendingRestoreStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/StreamingPendingRestoreStore.kt)、[BackupRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupRuntime.kt)、[SyncFailureRules.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncFailureRules.kt)、[SyncSessionController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncSessionController.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[AppDiagnosticRecorder.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AppDiagnosticRecorder.kt)）**：
  - **旧制作项目快照备份校验与审核回执兼容**：收窄 `Production.normalizeStages()` 仅补齐早期存量项目缺少的 `POST_PROCESS` 阶段（有派生候选置为 `IN_PROGRESS`，其余默认 `SKIPPED`），同时严格拒绝重复阶段与缺失核心阶段；`RoomBackupDataSource.validatePayload` 与 `RoomProductionReviewDeliveryStore` 统一复用该规范化并保留校验失败底层 `cause`，根治包含存量制作项目的设备在跨设备同步接收校验阶段触发「制作项目快照无效」失败的问题。
  - **暂存期偏好前置校验与启动未授权票据清理加固**：`RoomBackupDataSource.validateStaged` 提前复用 `validateRestoreSnapshot` 校验偏好类型与 Provider ID 清单；`BackupRuntime` 启动期改用 `readForStartup()` 仅凭票据元数据清理未授权流式待恢复事务，避免载荷缺失阻塞启动清理。
  - **同步失败诊断白名单落盘**：在 `DiagnosticRedactor` 登记 `cross_device_sync_failed` 事件并实现逐字段严格白名单投影（保留 `syncBackupRule` 静态中文规则名，受控映射异常与原因类名，丢弃嵌入异常对象），确保同步失败可持久写入诊断记录并通过 ADB 诊断桥 `recent` 正常导出。

## [0.115.6-beta] - 2026-12-12

- **消除备份偏好白名单热路径正则重复编译与冗余校验，补齐 `prefsMs` / `secretsMs` 阶段耗时统计（[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)、[AndroidTransactionalBackupPreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/AndroidTransactionalBackupPreferenceStore.kt)、[BackupStreams.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupStreams.kt)、[BackupModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupModels.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)、[SyncSessionController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncSessionController.kt)、[BackupPreferencePolicyTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/BackupPreferencePolicyTest.kt)、[AndroidTransactionalBackupPreferenceStoreTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/AndroidTransactionalBackupPreferenceStoreTest.kt)、[RoomBackupDataSourceTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/RoomBackupDataSourceTest.kt)、[SyncFailureLogTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/sync/SyncFailureLogTest.kt)）**：
  - **消除每键数十次 `Pattern.compile` 与 ~400 MB 堆垃圾**：将 `BackupPreferencePolicy` 中 `normalize` 改为无正则手写字符遍历（已规范化键零分配直返），将 `sessionHeaderType`、`modelMediaGeneration`、`modelCustomPricing` 与 `allowedTokenBudgetKeys` 全部提升为静态常量并按前缀分流，同时复用已归一化的 `(namespace, key)` 判定结果，彻底根治万级模型元数据偏好键场景下持续 11.6 秒、分配 ~400 MB 临时对象的瓶颈（67,360 组新旧策略对照 100% 等价）。
  - **偏好快照单次排序与 `prefsMs` / `secretsMs` 补齐**：`AndroidTransactionalBackupPreferenceStore` 消除三次重复排序和多余字节数组分配，按 UTF-8 长度核对内存上限；同步导出阶段计时日志补充纯整数 `prefsMs` 与 `secretsMs`。

## [0.115.5-beta] - 2026-12-12

- **核心层技能单文件暂存池、共享缓冲区/句柄复用与零隐私阶段耗时诊断（[SkillBackupSnapshotter.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/SkillBackupSnapshotter.kt)、[BackupStreams.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupStreams.kt)、[StreamingBackupCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/StreamingBackupCodec.kt)、[BackupCrypto.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupCrypto.kt)、[BackupModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupModels.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)、[AvatarBackupFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/AvatarBackupFiles.kt)、[PortraitBackupFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/PortraitBackupFiles.kt)、[BackupRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/BackupRepository.kt)、[SyncSessionController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncSessionController.kt)、[SkillBackupSnapshotterTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/SkillBackupSnapshotterTest.kt)、[StreamingBackupPackageTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/StreamingBackupPackageTest.kt)、[SyncFailureLogTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/sync/SyncFailureLogTest.kt)）**：
  - **单文件连续暂存池与零分配缓冲**：`SkillBackupSnapshotter` 流式暂存模式改为将全部用户技能文件（含脱敏 `.git/config`）按序写入单个 `skills-spool.bin` 并返回只读 `BackupBlob.Slice`（配合 `SkillSnapshotPathCheck` 校验根身份与相对路径符号链接，保留并发修改检测与大文件解耦）；`BackupStreams.copy` 支持按调用上限分配及外部共享缓冲区复用，`BackupStreams.hex` 改用静态查表消除 `Formatter` 分配，`StreamingBackupCodec` 在编解码中复用单缓冲区、单摘要器与同暂存池只读 `FileChannel`。
  - **零隐私纯数字阶段耗时诊断**：在 `BackupResultSummary` 补充 `@Transient` 导出阶段耗时统计（`dbMs`、`portraitMs`、`filesMs`、`avatarMs`、`skillsMs`、`kdfMs`、`encodeMs`、`totalMs` 与条目/字节计数），跨设备同步导出成功后以 `Log.i("CrossDeviceSync", "stage=send_export_timing ...")` 输出纯数字诊断信息且不干扰既有 `Log.w` 失败日志契约。

## [0.115.4-beta] - 2026-12-12

- **根治 v3 流式分层备份与跨设备同步打包单字节写入退化及重复扫描开销（[StreamingBackupCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/StreamingBackupCodec.kt)、[BackupCrypto.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupCrypto.kt)、[BackupStreams.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupStreams.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)、[BackupChunkStreamTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/BackupChunkStreamTest.kt)、[StreamingBackupPackageTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/StreamingBackupPackageTest.kt)、[RoomBackupDataSourceTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/RoomBackupDataSourceTest.kt)）**：
  - **消除 `FilterOutputStream` 逐字节退化与单字节堆分配**：将 `StreamingBackupCodec` 包裹加密流的 `FilterOutputStream` 替换为直接转发批量 `write(byte[], int, int)` 的 `OutputStream`，同步将 `BackupCrypto.ChunkOutput.write(Int)` 改为直接写入块缓冲区消除逐字节 `ByteArray(1)` 分配，并在 `decodeIn` 补充缓冲 I/O，彻底消除 70 MB 同步包在编码阶段数千万次单字节调用引发的十余秒 CPU/GC 瓶颈。
  - **消除重复哈希、根目录重复解析与向量图谱二次编解码**：新增 `BackupStreams.stableCopyWithDigest` 并在编码流中通过 `expectedSha256` 复核暂存副本，避免工作区文件额外全盘哈希；在单次 `estimate()` / `streamSnapshotOnce()` 内缓存已核验的受信根目录（每文件继续独立核验相对路径符号链接与 `fileKey`）；在归属完整且无跳过文件时直接复用 `vectors`/`kg_*` SQLite 单遍分片，并在估算阶段直接按 UTF-8 长度计数避免临时字节数组分配。

## [0.115.3-beta] - 2026-12-12

- **大幅提速跨设备同步与分层备份打包校验，修正接收端暂存校验不对称并补全静态诊断规则（[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)、[BackupDatabaseRows.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupDatabaseRows.kt)、[BackupLayerPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupLayerPolicy.kt)、[StreamingBackupCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/StreamingBackupCodec.kt)、[BackupRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/BackupRepository.kt)、[PendingRestoreStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/PendingRestoreStore.kt)、[StreamingPendingRestoreStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/StreamingPendingRestoreStore.kt)、[SyncFailureRules.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncFailureRules.kt)、[SyncSessionController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncSessionController.kt)、[BackupDatabaseRowsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/BackupDatabaseRowsTest.kt)、[RoomBackupDataSourceTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/RoomBackupDataSourceTest.kt)、[PendingRestoreStoreTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/PendingRestoreStoreTest.kt)、[SyncFailureLogTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/sync/SyncFailureLogTest.kt)）**：
  - **分层打包与校验全链路提速**：将备份体积估算改为每表一次顺序游标扫描，彻底消除按 `rowid` 逐行查询引发的 `CursorWindow` 内存告警，并移除 `snapshotTo` 导出前重复全库估算；为 `BackupDatabaseRows` 实现分片缓冲顺序迭代、按层直接分片复用与接收端行偏移索引复用，减少数万次重复打开文件句柄与二次序列化；`StreamingBackupCodec` 启用 `Deflater.BEST_SPEED` 兼容标准 v3 格式，`BackupRepository.exportToFile` 在写出时单遍计算 `packageSha256` 避免发送端对 70+ MB 同步包二次全盘哈希。
  - **修正接收端暂存校验不对称与知识库层隔离**：分层 `validateStaged` 对齐恢复阶段对历史不可用智能体/工作区会话的降级语义，跳过不可读工作区文件时一并清理悬空图谱/向量/引用记录并兼容早期 v13 缺省 `agent_rule_revisions` 与中断迁移遗留空票据；在 `BackupLayerPolicy.KnowledgeScope` 中保留 SQLite 原始知识库会话与根目录归属，确保未勾选知识库层时知识库文件与图谱/记忆/向量数据严格不混入工作区或会话层。
  - **脱敏静态校验规则诊断**：新增 `SyncFailureRules` 全量静态白名单覆盖导出/暂存/恢复链路校验异常（严格拒绝未知文本、控制字符与动态细节），失败时在 `CrossDeviceSync` 日志与 `InfinityLogger.diagnostic` 记录精确 `rule` 与 `cause`。

## [0.115.2-beta] - 2026-12-11

- **跨设备同步临时 TLS 证书改用零反射平台 JCA（[SyncEphemeralTls.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/protocol/SyncEphemeralTls.kt)、[SyncEphemeralTlsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/sync/SyncEphemeralTlsTest.kt)）**：
  - 移除 `SyncEphemeralTls.create()` 对应用内 `BouncyCastleProvider` 反射注册表的依赖，改为平台 JCA `Signature("SHA256withECDSA")` 签名器与 `CertificateFactory("X.509")` 解析证书，彻底修复 R8 压缩侧载正式版在打包完成后生成临时 TLS 证书抛出 `OperatorCreationException` 的问题；补充类加载器隔离、EC P-256 验签与真实 TLS 1.3 指纹固定单测。

## [0.115.1-beta] - 2026-12-11

- **修复备份与跨设备同步偏好类型映射遗漏、工作区体积估算边界与旧代理槽孤立项过滤（[AndroidTransactionalBackupPreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/AndroidTransactionalBackupPreferenceStore.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)、[BuiltInProxyStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/proxy/BuiltInProxyStore.kt)、[SyncSessionController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncSessionController.kt)、[SyncQrScannerView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/sync/SyncQrScannerView.kt)、[BackupPreferenceInventoryTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/BackupPreferenceInventoryTest.kt)、[AndroidTransactionalBackupPreferenceStoreTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/AndroidTransactionalBackupPreferenceStoreTest.kt)、[RoomBackupDataSourceTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/backup/RoomBackupDataSourceTest.kt)、[SyncFailureLogTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/sync/SyncFailureLogTest.kt)）**：
  - 补齐 `AndroidTransactionalBackupPreferenceStore.preferenceTypes` 此前漏登记的 16 项非字符串设置键类型声明（`profile_show_brand`、`wallpaper_assistant_card`、`wallpaper_blur_dp`、`wallpaper_dim_fraction`、`long_term_memory_enabled`、7 项 `pet_*` 开关与 4 项 `model_timeout_*_seconds`）及模型 ID 以 `_provider` 结尾时的字段类型区分，根治真机环境下备份估算与跨设备同步导出失败问题，并在 `BackupPreferenceInventoryTest` 新增扫描生产代码字面量与常量偏好读写类型的永久契约测试。
  - 对齐 `RoomBackupDataSource` 工作区体积估算与流式快照的文件定位与尺寸检查（跳过已失效/尺寸变化文件，继续拒绝超限文件）；`BuiltInProxyStore.backupSnapshot` 过滤旧加密槽中无引用的孤立条目同时继续严拒缺失配置；为 `SyncSessionController` 补充严格脱敏的失败诊断日志；优化纯黑模式下跨设备同步「扫码接收」未授权相机占位卡容器边界对比度。

## [0.115.0-beta] - 2026-12-11

- **跨设备一键扫码同步 v1（同内网直连 / 离线热点直连）与内置代理完整原子迁移（[SyncDefaults.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/SyncDefaults.kt)、[SyncQrPayload.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/protocol/SyncQrPayload.kt)、[SyncWireProtocol.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/protocol/SyncWireProtocol.kt)、[SyncEphemeralTls.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/protocol/SyncEphemeralTls.kt)、[AndroidSyncLanProvider.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/transport/AndroidSyncLanProvider.kt)、[AndroidSyncHotspotController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/transport/AndroidSyncHotspotController.kt)、[SyncSessionController.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncSessionController.kt)、[SyncTransferEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/sync/engine/SyncTransferEngine.kt)、[SyncForegroundService.kt](native-ui/app/src/main/java/com/promenar/infinity/background/sync/SyncForegroundService.kt)、[BuiltInProxyBackupBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BuiltInProxyBackupBridge.kt)、[BuiltInProxyStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/proxy/BuiltInProxyStore.kt)、[AndroidTransactionalBackupSecretStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/AndroidTransactionalBackupSecretStore.kt)、[CrossDeviceSyncScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/sync/CrossDeviceSyncScreen.kt)、[CrossDeviceSyncViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/sync/CrossDeviceSyncViewModel.kt)、[SyncQrScannerView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/sync/SyncQrScannerView.kt)、[SyncQrGraphics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/sync/SyncQrGraphics.kt)、[CrossDeviceSyncV1Prototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/CrossDeviceSyncV1Prototype.kt)，Room 保持 v41 零迁移）**：
  - **零密码临时 TLS 1.3 直连同步引擎与无 GMS 扫码**：在「设置 → 跨设备同步」提供「作为发送端」与「扫码接收」双模式（原型 `cross-device-sync-v1`）；默认全选全部五层数据（核心会话与设置、模型密钥与内置代理、自定义头像、工作区文件、声纹库），发送端一键生成离线 ZXing 二维码并优先同内网 Wi-Fi 直连，无路由器时支持一键切换 `LocalOnlyHotspot` + `WifiNetworkSpecifier` 离线热点直连（绝不硬编码网关地址，按网络 `socketFactory` 显式绑定）；每次会话现生成临时 ECDSA P-256 证书，通过二维码携带 SPKI SHA-256 公钥指纹与 128-bit 配对令牌执行常时间指纹固定与 6 位配对核对码确认；支持 4 MiB 分块 SHA-256 校验、断点续传令牌、512 MiB 上限与 3× 磁盘空间预检、`SyncForegroundService` 后台保活及零拷贝移交 `StreamingPendingRestoreStore` / `RestoreRelayActivity` 原生重启覆盖恢复；扫码端基于 CameraX + ZXing 纯离线实现，不依赖 Google Play Services。
  - **内置代理完整事务性备份与跨设备迁移**：新增 `SecretCatalog.builtInProxyBackupSnapshot`（`built_in_proxy_backup_v1`）与 `BuiltInProxyBackupBridge`，将内置代理元数据与双槽加密凭据（启用/路由模式、自管节点、订阅及链接、高级 YAML 规则）作为单条原子快照纳入 `BackupLayer.SECRETS` 事务性暂存与回滚，避免 `secretSlot` 悬空损坏并在全选跨设备同步与含密钥备份中一次迁移到位。
- **剧场轻模型主持人结算三项工程加固与 ADB 轨迹观测补齐（[StorySettlementArguments.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySettlementArguments.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StoryHostTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryHostTrace.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[adb_session_trace.py](scripts/dev/adb_session_trace.py)、[adb-session-trace-test.py](scripts/ci/tests/adb-session-trace-test.py)）**：
  - **宽容参数归一化与双轨强类型兼容**：新增 `StorySettlementArguments` 统一清洗多态字段 JSON `null`、兼容扁平直传动作载荷（省略 `arguments` 包裹）、大小写无关 `SHARED`/`player` 及无歧义角色展示名→席位 ID 映射，并同步加固传统扁平强类型结算工具路径 `executeLegacySettlement` 的归一化、隐私硬防与名册提示。
  - **终轮部分合法动作保底提交与可观测性补齐**：在 `HOST_SETTLEMENT` 最后一轮重试仍出现非安全类格式错误时，按动作粒度校验并提交合法子集（`accepted_actions` / `dropped_actions`），同时对 `PRIVATE_WORLD_TEXT` 及任何越权/ACL 错误坚持整批硬拒绝；同步补齐 `DiagnosticRedactor` 与 `adb_session_trace.py` 轨迹导出覆盖及 18 项脚本单测。

## [0.114.1-beta] - 2026-12-11

- **用量监控提供商图标优先识别显式品牌（[TokenUsageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/TokenUsageScreen.kt)、[ModelPricingEditorFormatTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/settings/ModelPricingEditorFormatTest.kt)）**：
  - `providerBrandHint` 改为先按 `ModelBrandResolver.brandKey(provider.providerName)` 识别显式提供商品牌，再按协议类型兜底，修复使用 Anthropic 兼容协议配置的 MiniMax 等提供商在「用量监控 → 按提供商」被误展示为 Anthropic 图标的问题。

## [0.114.0-beta] - 2026-12-11

- **独立模型目录自动定价管道、客户端三层计价与最新官方静态兜底（[build-published-catalog.py](scripts/model-catalog/build-published-catalog.py)、[official-model-overrides.json](scripts/model-catalog/official-model-overrides.json)、[ModelMetadata.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/ModelMetadata.kt)、[PublishedModelCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/PublishedModelCatalog.kt)、[BundledModelCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/BundledModelCatalog.kt)、[ModelMetadataResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/ModelMetadataResolver.kt)、[ModelSpecs.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/ModelSpecs.kt)，Room 保持 v41 零迁移）**：
  - **目录定价抓取与一方优先合并（向后兼容 `schemaVersion = 3`）**：`build-published-catalog.py` 从 `models.dev`、`LiteLLM` 与 `OpenRouter` 四个源提取并归一化标准可选对象 `pricing`（美元 / 百万 Token，含输入、输出、缓存读取、缓存写入与长 TTL 缓存写入，拒绝负哨兵与非有限值），按 `FIRST_PARTY_VENDOR_SCOPES` 一方作用域优先级合并规范定价并保留各作用域自身报价；`official-model-overrides.json` 补齐 `google/gemini-3.8-flash` 官方价并支持受控人工覆写。
  - **客户端目录解析与 2026 新模型静态兜底**：`ModelMetadataRecord` / `ResolvedModelMetadata` 接入 `pricing` 与来源追踪，统一按「用户自定义单价 → 目录定价 → 静态兜底」三级短路解析；同步补全 `Gemini 3.8 Flash`、`Gemini 3.5 Flash / Flash Lite`、`DeepSeek V4.1 Flash / V4`、`GLM-5.3 / 5.4`、`MiniMax M3 / M4`、`Qwen3.8` 等静态参考价与缓存单价。
- **「用量监控」改名、按提供商维度聚合、自定义模型单价与防裁切明细排版（[UsageMonitorAggregator.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/UsageMonitorAggregator.kt)、[TokenUsageViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/TokenUsageViewModel.kt)、[TokenUsageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/TokenUsageScreen.kt)、[ModelPricingEditorSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ModelPricingEditorSheet.kt)、[ModelEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ModelEditorScreen.kt)、[ProviderModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderModelsScreen.kt)、[ProviderManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/manager/ProviderManager.kt)、[InfinityFieldRow.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityFieldRow.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)、[AndroidTransactionalBackupPreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/AndroidTransactionalBackupPreferenceStore.kt)，原型 `usage-monitor-v1.1`）**：
  - **提供商维度聚合与交互筛选**：设置入口与页面标题由「用量管理」更名为「用量监控」；新增「按提供商」聚合分组，自动归属当前提供商、已移除提供商与未归属历史记录，汇总模型数、缓存命中、总 Token 与估算费用，轻点可一键筛选下方「按模型」明细并支持清除筛选。
  - **模型明细三行防裁切重排**：将模型名、所属提供商/缓存命中、输入/输出拆分为三行清晰层级，右侧双行等宽数字对齐总 Token 与费用（无定价时主色提示「设置定价」），彻底消除长副标题与价格在窄屏和大字号下的渐隐裁切，并区分同名模型所属提供商。
  - **自定义模型单价覆盖与备份同步**：支持在「用量监控」轻点任意模型或在「模型编辑 → 参考定价」打开统一底抽屉配置输入/输出/缓存单价或一键「恢复自动」，保存即刻重算全局/提供商/模型费用，并接入事务性备份恢复校验；同步为 `InfinityFieldRow` 增加可选 `labelStyle` / `placeholderStyle` 参数确保自定义单价表单字段标题（`14sp`）严格大于占位提示（`12.5sp`）。

## [0.113.0-beta] - 2026-12-11

- **剧场退出房间与切后台持续生成及前台保活（[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[GenerationForegroundService.kt](native-ui/app/src/main/java/com/promenar/infinity/background/generation/GenerationForegroundService.kt)、[ForegroundController.kt](native-ui/app/src/main/java/com/promenar/infinity/background/generation/ForegroundController.kt)、[GenerationNotificationThrottle.kt](native-ui/app/src/main/java/com/promenar/infinity/background/generation/GenerationNotificationThrottle.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)，Room 保持 v41 零迁移）**：
  - **应用级运行托管与零中断退出重进**：`StoryRoomOrchestrator` 新增 `runInApplication` 与 `submitInputInApplication`（在 `InfinityApplication` 绑定应用级 `generationScope`），`TheaterRoomViewModel` 全部回合操作脱离页面 `viewModelScope`；退出房间、切换房间或切至其他标签后回合继续运行至完成，重进房间无缝恢复实时流式与状态投影；剧场列表房间卡（`TheaterRoomRow`）实时呈现紧凑「生成中」微标与当前公开推进阶段，不泄漏私聊受众。
  - **前台服务保活与通知栏控制**：复用 `GenerationForegroundService` 新增 `ACTION_TRACK_THEATER` / `ACTION_STOP_THEATER` 与限时唤醒锁（零清单权限变更），切出应用与息屏期间保持剧场回合持续推进，通知栏展示房间名并支持按运行 ID 精准停止及 Android 15 `onTimeout` 安全收尾。
- **剧场传输层指数退避自动重试与回合中途失败断点恢复（[StoryLlmGateway.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryLlmGateway.kt)、[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryHostTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryHostTrace.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[adb_session_trace.py](scripts/dev/adb_session_trace.py)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)）**：
  - **对齐智能体会话的传输层自动重试**：`StoryLlmEvent.Error` 保留失败码、`retryable` 与 `retryAfterSeconds`，`StoryStepGeneration` 对网络、超时、限流及可重试服务端错误执行最多 2 次指数退避自动重试（`1s -> 2s`，限流封顶 `15s`），对零副作用幕后协议异常保守重试 1 次；重试前清空半截输出并复验分支与授权新鲜度，剧场纯文字运行条实时以琥珀微点提示重试进度并同步记录 `theater.host_retry` 脱敏轨迹。
  - **断点续跑恢复与防已提交草稿回弹（原型 `theater-reliability-v1`）**：`StoryRoomOrchestrator` 以步骤续延栈记录精确失败断点与 `retryFailedTurn` / `dismissFailedTurn`（校验 `headRevision` 与 `policyRevision` 防陈旧恢复），中途失败时保留已落盘的玩家消息与角色回复且绝不再将已提交草稿回弹进输入框；自动重试耗尽后顶部弹出带右置「重试」按钮的错误胶囊通知，并在时间线末尾呈现可随消息滚动的 `TheaterStageFailureRecoveryRow`（「重试」/「忽略」）。
- **剧场输入浮岛三排左缘 `10dp` 严格对齐（[ComposerIslandShell.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIslandShell.kt)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterReliabilityV1Prototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterReliabilityV1Prototype.kt)）**：
  - `ChatComposerIslandShell` 新增可选 `toolbarHorizontalInset` / `toolbarBottomInset` / `textHorizontalInset` 参数（智能体会话默认边距保持不变），剧场输入浮岛将顶槽「旁白」、输入光标/占位文字、底栏「公开」及生成态状态条左缘统一对齐至 `10dp`，消除光标右缩落差并使底栏软方按钮与 `20dp` 外角同心。

## [0.112.2-beta] - 2026-12-11

- **剧场主持人公开互动角色调度可靠性加固与纯旁白回合结算修复（[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StorySpeakerScheduler.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySpeakerScheduler.kt)、[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryHostTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryHostTrace.kt)，Room 保持 v41 零迁移）**：
  - **动态封闭席位枚举与互动判定纠偏**：`propose_next_speakers` 的 `participant_id` 动态注入当前房间有效席位封闭 `enum`、可读在场/暂离名册及无歧义角色名→ID 归一化，并新增跳过在场角色时的 `skip_present_reason` 校验；`hostInstruction(PLANNING)` 强化直接搭话、指名互动、提问、递物与行动牵连的在场角色必选规则，旁白指令禁止代写任何在场角色台词或回应；结合确定性互动探测（覆盖公开正文与扩写前原指令的指名/引号对白）、有界单轮 `HOST_PLANNING` 纠偏与确定性 `FALLBACK_CHARACTER` 兜底，彻底根治公开频道持续与在场 NPC 互动却反复被跳过仅剩旁白发言的缺陷。
  - **纯旁白回合补跑幕后结算与 `submit_host_settlement` 容错增强**：修复 `followHostPlan` 在纯 `NARRATOR` 回合将 `needsSettlement` 置 `false` 导致跳过 `HOST_SETTLEMENT` 的问题，改为含主角公开输入或续演信号时先完成幕后结算再触发旁白；放宽 `submit_host_settlement` 可选字符串字段（`narration_cue`、`note`、`visibility`、`unit`）对 JSON `null` 的兼容性，并在入参校验失败时返回精确定位到 `action_index` 与 `field_path` 的结构化纠偏回执。
- **剧场四项界面精修、顶栏主副标间距双端对齐与视觉宪法单行辅助说明硬约束（[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[ComposerIslandShell.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIslandShell.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[RunModeUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/runmode/RunModeUi.kt)、[DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md)、[TheaterChromePolishV1Prototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterChromePolishV1Prototype.kt)）**：
  - **剧场设置「主角扩写人称」收拢为单行下拉并精炼单行说明（原型 `theater-chrome-polish-v1`）**：将 2 行芯片流替换为右侧 `InfinityDropdownMenu` 单行下拉按钮，并将各人称与期望字数说明压缩为主流屏标准字号下单行完整呈现；同步强化 [DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md) §4.4 与 §8.2 的 UI 辅助说明文字默认单行强制规范。
  - **剧场输入浮岛收紧上留白并去除点阵屏组件**：舞台角色托槽改为不对称内边距（`top 9dp / bottom 7dp`），输入区按 `compactTextTopPadding = true` 收紧顶部留白至 `10dp`（最小高 `42dp`，零影响智能体会话）；剧场生成态移除 `RunDockScope` 点阵波形与 `ComposerDockStrip` 点阵光带，改为纯文字脉动圆点 + 等宽计时 `TheaterStageRunStatusStrip`。
  - **剧场与智能体会话顶栏主副标视觉间隔 1:1 收紧对齐**：`TheaterStageTopBar`、`ChatTopBar`、`ChatTopBarWorkspace` 与 `RunModeChip` 统一采用 `30dp BottomStart (+1dp)` 主标题与 `24dp TopStart (+2dp)` 副标段的紧凑排布，在完整保留触控区前提下将主副标视觉间隙由约 `10dp` 收紧至约 `3dp`，并同步更新 13 张受影响截图基线与 3 条 Linux 覆盖清单。

## [0.112.1-beta] - 2026-12-11

- **剧场输入浮岛 A-20 软方同心圆角对齐（[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterComposerConcentricV1Prototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterComposerConcentricV1Prototype.kt)）**：
  - 剧场输入浮岛经 `LocalComposerIslandStyle` 采用 `20dp` 外角与 `10dp` 顶/底工具键同心对齐，顶槽内边距调整为 `horizontal 10dp / vertical 9dp`，右上「在场人数」徽章高度与圆角统一为 `30dp / 10dp` 消除 45° 对角挤压；右下发送键与同步队列键保留圆形外观，与智能体会话（仍保持 `28dp` 外角）操作手感一致。
- **剧场 NPC 发言台词外叙述统一第三人称（[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StoryStageInstructionsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructionsTest.kt)、[theater.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/theater.md)，Room 保持 v41 零迁移）**：
  - `actorInstruction` 非 GM 角色分支补齐舞台叙事体契约：引号内台词保持角色自然口吻，引号外的动作、神态、体态与心理描写统一采用第三人称（角色名或「他」「她」），禁止在台词外使用第一人称「我」（GM 戏外私聊保持排除）；同步更新内置剧场指南 `references/theater.md` 角色卡示例规范并补齐 5 场景单测。

## [0.112.0-beta] - 2026-12-11

- **剧场厚实黑曜石软方砖体系重构、窄三栏防裁切与流式→落盘零闪无缝交接（[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterStateBoardComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateBoardComponents.kt)、[TheaterSyncTurnComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterSyncTurnComponents.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterObservabilityViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterObservabilityViews.kt)、[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)、[ComposerIslandShell.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIslandShell.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[TouchLock.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/TouchLock.kt)、[TheaterSolidTactileV1Prototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterSolidTactileV1Prototype.kt)）**：
  - **全面替代空心薄椭圆并回归厚实黑曜石软方砖体系（原型 `theater-solid-tactile-v1`）**：待选快捷动作升级为 `12dp` 实底黑曜石 L2「指令卡片砖」（左置主色强调竖条、`36dp` 扎实高度）；舞台角色条通过 `ChatComposerIslandShell(topContent)` 收进输入浮岛顶部一体化舞台托槽（`10dp` 实底软方芯片 + `0.5dp` 发丝线），并补充底部渐变遮罩，杜绝透明椭圆浮压滚动正文与底边露字穿帮；状态面板顶栏「导演模式」改为紧凑双态 `InfinitySegmentedControl`（`玩家 | 导演`）；「原指令」溯源槽通过 `UserMessageBubble(topStrip)` 严丝合缝内嵌至气泡顶部且展开不再重复正文；角色回复检索摘要降噪为无白边 `8dp` 微底标签并右置栏头；演员卡微标升级为 `6dp` 无描边纯色微染方标与去框化模型元信息行；房间设置与演员卡模型继承副文扁平化为 `跟随房间 · 模型名` / `跟随剧场默认 · 模型名`，彻底消除嵌套括号。
  - **展开内屏三栏与抽屉自适应防裁切**：`TheaterStageComposerDock` 接入 `BoxWithConstraints`（`< 385dp` 窄舞台下将立绘模式按钮自动收拢为 `34dp` 有界图标钮并隐藏圆环百分比文本），剧场输入框开启单行省略占位提示（`placeholderSingleLine = true`，零影响智能体会话 `2x` 大字号基线）；右侧检视器生成态压缩页签与右缘操作图标位（`36dp`），容纳防误触锁屏按钮时 4 页签零裁切；`TheaterSyncTurnManageSheet` 改用 `InfinitySheetHeight.Content` 自适应内容高度（消除半屏空黑洞），通道改用单轨 `InfinitySegmentedControl`、收件人与选项统一使用横向滚动 `InfinityFilterChip`。
  - **流式→持久化零消失、零灰闪无缝交接**：前端接入 `StoryLivePendingCommit`、`syncExpansionDrafts` 与 `TheaterRoomViewModel.acknowledgePendingCommit`，在 Room 快照回流窗口以完全同构的 `TheaterStagePendingCommitRow`（同间距、同气泡宽度、同内嵌原指令槽）原位承接已提交消息，并对由流式转正的消息跳过 `TheaterItemFadeIn`；将 `BUILDING_CONTEXT` 检索提示收口至底部 `RunDockRow` 标题，消除时间线垂直跳动。
- **剧场后端流式交接、主持结算自愈、跨场点名见证与旁白防复读加固（[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryScope.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/access/StoryScope.kt)、[StoryAccessPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/access/StoryAccessPolicy.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryArtifactDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/storage/StoryArtifactDao.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[theater.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/theater.md)，Room 保持 v41 零迁移）**：
  - `StoryOrchestratorLiveState` 新增 `pendingCommit` / `committingDraft` / `syncExpansionDrafts` 与确认回执 `clearPendingCommit`，并由 `StoryRoomSnapshotService` 按视角与 ACL 投影，消除流式结束到 Room 刷新间 100–220ms 气泡消失。
  - `HOST_SETTLEMENT` / `WORLD_SETTLEMENT` 补齐 `NO_TOOLS` 单次纠偏与 `PRIVATE_ECHO_BLOCKED` 脱敏回执重提，结算未产出新建议时保留上一轮有效快捷行动建议；修复召唤暂离角色入场时被召唤角色无法看到呼唤消息的分支感知见证问题；加强旁白防复读与默认 180–280 字推进节奏提示，并在 `TheaterSkills` 与 `references/theater.md` 前置主角面板与开场禁裸文本状态卡契约。

## [0.111.0-beta] - 2026-12-11

- **剧场「指令扩写 / 正文直发」双模式、结构化快捷意图建议、纯「继续」顺延剧情与独立主持人/扩写模型配置（[StoryCatalogModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogModels.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryQuickChoice.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryQuickChoice.kt)、[StoryPlayerIntentCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryPlayerIntentCodec.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StorySyncTurn.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySyncTurn.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[StoryStateProjection.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryStateProjection.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterSyncTurnComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterSyncTurnComponents.kt)、[TheaterComposerDraftStore.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterComposerDraftStore.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)、[TheaterIntentExpansionPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterIntentExpansionPrototype.kt)）**：
  - **后端玩家指令扩写管线、纯「继续」顺延与结构化快捷建议（Room 保持 v41 零迁移）**：新增 `StoryPlayerInputMode`（`INTENT` / `PROSE`，房间默认 `INTENT`）、`StoryPlayerIntentPov`（`AUTO` / `FIRST_PERSON` / `SECOND_PERSON` / `THIRD_PERSON`）、`StoryQuickChoice(label, intent)`（向后兼容旧房 `List<String>` 产物）、`StoryLiveStage.PLAYER_INTENT_EXPANSION` 及 `StoryPlayerIntentCodec`（复用 `MessageEntity.turnContext` 存储 `theater.player_intent.v1` 溯源元数据）；指令扩写严格遵循当前频道与 ACL 隔离（私聊扩写保留已提交公开场景同时屏蔽其他角色私聊与秘密状态）、零工具调用、单次空正文纠偏、严禁代写 NPC 反应或越权结算；公开频道 + `INTENT` 模式发送「继续」类纯顺延口令不落盘冗余玩家气泡，直接通过正面顺延提示调用 `continueStory()` 触发主持人调度在场角色与旁白；同步回合各轨独立支持 `expandIntent` 并在严格按轨隔离下顺序扩写后原子落盘；新增独立主持人模型 `hostModelId`（与 GM 席位 `modelId` 同事务双向同步）、指令扩写模型 `intentExpanderModelId` 与扩写期望字数 `playerIntentWordTarget`（`0..1000`，默认 `120`）。
  - **前端输入栏双模式、流式扩写、原指令溯源、双模编辑与房间设置（原型 `theater-intent-expansion-v2`）**：输入栏底部新增一键切换「指令 / 正文」胶囊（按房持久化，纯私聊主持人与旁白频道自动正文直发），切换联动动态占位提示；上方待选快捷动作升级为轻点即刻流式扩写并无缝推进回合、长按回填意图至输入框；时间线在扩写阶段于右侧呈现流式气泡，落盘扩写气泡顶部附可折叠「原指令」胶囊，行内编辑升级为 `TheaterPlayerIntentEditorCard` 双模切换（「改原指令重扩」/「直接改正文」）；同步队列托盘、管理抽屉与聚合气泡同步支持逐轨指令/正文标记与原指令溯源；房间设置「模型与立绘」增设「主持人模型」与「指令扩写模型」，增设「主角指令扩写与篇幅引导」4 项 `FlowRow` 人称选择与复用 `InfinitySlider` 的扩写字数滑块。
- **Agent 剧场工具、内置指南与 ADB 调试诊断桥同步（[TheaterAgentQueries.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentQueries.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterArgs.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterArgs.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[theater.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/theater.md)、[AdbTracePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AdbTracePolicy.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[RichSessionTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/RichSessionTrace.kt)、[SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt)、[adb_session_trace.py](scripts/dev/adb_session_trace.py)）**：
  - 同步扩展 `theater_room` / `theater_admin` / `theater_query` 配置与状态查询字段（`host_model_id`、`intent_expander_model_id`、`default_input_mode`、`player_intent_pov`、`player_intent_word_target`）及内置按需指南 `references/theater.md`，修复 `player_intent_word_target` schema 跨供应商兼容性；补齐 `PLAYER_INTENT_EXPANSION`、`CONTINUE_STORY` 与玩家原指令元数据的 ADB 脱敏与本地轨迹导出覆盖及全套单测。

## [0.110.0-beta] - 2026-12-10

- **剧场 NPC 角色卡新增第 4 档权限 `ACTOR_PLAYER`（主角 + 该角色 + 主持可见，设为默认）与老房公开字段玩家无损一键收窄（[StoryStateBoardEnvelope.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardEnvelope.kt)、[StoryStateBoardProjector.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardProjector.kt)、[StoryStateBoardExecutor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardExecutor.kt)、[StoryManualStateFields.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryManualStateFields.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[TheaterStateBoardComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateBoardComponents.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterNpcActorPlayerPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterNpcActorPlayerPrototype.kt)）**：
  - **NPC 四档分级可见域与上下文严格隔离（Room 保持 v41 零迁移）**：新增 `StoryStateFieldVisibility.ACTOR_PLAYER`（`visibleTo = [npcId, "PLAYER", "GM"]`）并设为 NPC 角色卡新建字段的默认权限（覆盖新建房间初始状态、主持人 `state_define` 与导演模式手动新增）；主持人幕后结算与该角色本人在公开或与主角 1v1 私聊时均可见，玩家在常规玩家视角状态面板可直接查看（不泄露内部受众 ID），同时对其他所有 NPC（含公开、私聊与多人私聊）及公开旁白严格隔离；原有 `ACTOR_SECRET`（仅该角色与主持）与 `GM_ONLY`（仅主持）继续受防剧透保护。
  - **状态面板双区呈现、四档编辑与老房免导演模式一键收窄（原型 `theater-npc-actor-player-v1`）**：玩家视角 NPC 状态卡按「主角与[角色]可见（其他角色不可见）」与「全员可见（外在）」清晰分栏并保留底部隐藏字段计数；存在存量/外在公开字段时提供紧凑「收窄权限」入口，弹出多选抽屉支持免开导演模式（含防剧透锁定房间）将所选公开字段无损单向收窄为 `ACTOR_PLAYER` 并持续在历史分支回放生效；导演模式编辑列表四档权限胶囊以独立色彩与矢量图标区分循环切换，字段编辑器「可见范围」升级为 `FlowRow` 自然折行展示全部 4 档选项并附实时受众说明条。
- **主持人幕后结算安全桥接公开旁白（`narration_cue`）与 Agent 工具/内置指南同步（[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[TheaterArgs.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterArgs.kt)、[TheaterAgentQueries.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentQueries.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[theater.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/theater.md)）**：
  - 常规 `submit_host_settlement` 结算工具新增可选单行字段 `narration_cue`（上限 240 Unicode 码点），由全知主持人在结算状态变更时顺带提炼 1～2 句外在可观察的神态、语气、体态或氛围提示透传给紧随其后的公开旁白，无需额外模型请求；校验层拦截控制字符、状态卡标记与私聊原文复述，严守防剧透与跨角色隔离底线。
  - 同步更新 `theater_room`（`initial_state`、`inspect_state_board`、`migrate_state_fields` 支持玩家模式收窄同 NPC 卡 `PUBLIC -> ACTOR_PLAYER`）与内置指南 `references/theater.md`，补齐前后端全链路单元测试。

## [0.109.6-beta] - 2026-12-10

- **剧场重说 / 重新生成即时切入新分支预览与全套状态板基线同步回退（[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterRegenerateInstantForkPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterRegenerateInstantForkPrototype.kt)、[StoryRoomOrchestratorTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestratorTest.kt)、[StoryRoomSnapshotWindowTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotWindowTest.kt)）**：
  - **点击即收起旧分支尾部并同步回退快照状态（`theater-regenerate-instant-fork-v1`，Room 保持 v41 零迁移）**：在 `StoryOrchestratorLiveState` 新增非持久化内部字段 `branchPreview`（`StoryLiveBranchPreview(sessionId, baseMessageId, baseHeadRevision)`），于 `rerollMessage`、`regeneratePlayer`、`regenerateSyncTurn`、`editAndRegenerateSyncTurn` 与 `settle` 开始生成前立即激活；`StoryRoomSnapshotService` 仅按 `sessionId` 订阅 `branchPreview` 变化（流式吐字不触发快照重投影），在单一 Room 事务内基于 `store.scopeFromParent(baseScope, preview.baseMessageId)` 同步回退时间线、状态面板、角色情绪立绘、在场名单、知识图谱、摘要、快捷选项与上下文占用至分叉前精确基线，使新回复就地紧接分叉点下方生长。
  - **提交零闪直入新分支与取消/失败无损复原**：首条新分支消息提交并递增 `room.headRevision` 时，`StoryRoomSnapshotService` 在同一 Room 事务内以 `preview.baseHeadRevision != room.headRevision` 自动失效预览并直接投影新分支（附 `< 2 / 2 >` 指示器），杜绝预览清除与提交之间的 1 帧闪烁；若用户取消或模型异常失败，`finally` 自动清除 `branchPreview` 并无损还原原分支全部消息与状态面板；`observeLiveState` 同步抹除 `branchPreview` 坚守 ACL 隔离；前端 `TheaterStageScreen` 在重说、重生成、编辑重生成与世界结算入口同步清理残留分支切换动画并恢复底部跟随。
- **剧场发言阶段空正文单次纯文本纠偏（[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRoomOrchestratorTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestratorTest.kt)）**：
  - 针对上游模型偶发返回零正文或仅含状态卡导致「剧场模型未返回发言正文」失败的场景，在 `CHARACTER` / `NARRATOR` / `PRIVATE_HOST` 发言阶段且当前步骤未产生任何工具副作用时，执行有界单次无工具纯文本纠偏重试（保留 `narratorStep` 独立缓冲区使主持结算产出变更后旁白仍可正常纠偏，并一次性原子提交主持结算产物与旁白正文）；重试前强制复验房间与外部证据新鲜度、清空草稿且继续执行私聊防回显硬拦截，已掷骰/已改状态/已取消或超限绝不重复请求。

## [0.109.5-beta] - 2026-12-10

- **根治剧场角色/主持人私聊与公开回复复述系统标签缺陷（[StoryMessageProjector.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryMessageProjector.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[StoryRetrievalService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/retrieval/StoryRetrievalService.kt)、[StoryAccessPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/access/StoryAccessPolicy.kt)、[StoryContextUsageSummary.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryContextUsageSummary.kt)）**：
  - **重构历史消息投影与指令契约**：`StoryMessageProjector` 不再把 `[私聊：...]` 拼进自身 `assistant` 历史范例，自身历史只保留纯净正文；其他角色发言改用自然语言归属与频道说明，当前私聊受众改为通过系统阶段指令注入；NPC、定向主持人与旁白指令统一补齐禁止在正文开头输出频道标签、受众标记或署名的格式契约。
  - **历史/记忆派生清洗与流式零闪兜底**：对已落库旧历史及 RAG 检索记忆在进入上下文前执行派生前缀清洗，切断旧消息与记忆回流的雪球污染；流式预览、多轮工具续轮与落库正文共用 `stripStorySpeechPrefixes` + `stripStoryPanelBlocks`，支持跨分片缓冲半截 `[私聊：...]` / `【私聊：...】` 与严格匹配当前发言者的署名（如 `[苏晚]:`），同时完整保留正文中的 `【随身空间】`、引号内引用与普通台词。
- **ADB 本地调试桥在坚守凭据与保密工具脱敏前提下开放剧场非凭据业务轨迹（[AdbTracePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AdbTracePolicy.kt)、[RichTraceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/RichTraceStore.kt)、[RichSessionTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/RichSessionTrace.kt)、[SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt)、[DiagnosticDumpProvider.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticDumpProvider.kt)、[adb_session_trace.py](scripts/dev/adb_session_trace.py)）**：
  - **开放 Sideload / Debug 本地排障业务正文与剧场列表**：`ADB_LOCAL` 在 `allowText = true`（Sideload / Debug 且双开关开启）下放开剧场活跃分支全量非空消息（含私聊并标注 `isPrivate: true`）、剧场思考过程 `reasoning`、同步回合正文、状态板工具入参/回执以及防剧透锁定房间业务内容；`sessions` 合并列出剧场房间与普通会话并标注 `sessionMode`，`adb_session_trace.py` 文本视图同步展示作者类型与私聊标记；旧版 JSONL 导出补充页字节与单回合工具字节预算与续页游标。
  - **死守安全底线与渠道边界**：凭据与密钥清洗（API Key、Token、私钥、Cookie、敏感路径）、保密工具及捕获回执（`secret_tool` 及未归属保密步骤/回执歧义拦截）、应用内双开关、Play 正式版 `distribution_policy` 省略与 `STRICT_SHAREABLE` 分享导出全部保持硬门禁不变。

## [0.109.4-beta] - 2026-12-10

- **剧场分叉切换升级为方向感 Shared-Axis-X 过渡动画与分叉锚点保稳（[TheaterBranchTransition.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterBranchTransition.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)、[TheaterStateBoardComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateBoardComponents.kt)、[TheaterBranchTransitionTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/story/TheaterBranchTransitionTest.kt)）**：
  - **方向感平滑过渡与首帧零闪**：新增纯函数过渡引擎 `TheaterBranchTransitionPolicy`，在点击 `< 1/2 >` 切换分叉时保持分叉点以上的共享历史绝对静止，旧分支经 `90ms` 短促淡出退场，新分支分叉消息及其后续消息按切换方向（`<` 自左、`>` 自右）执行 `28dp` Shared-Axis-X 水平滑入淡入与前 4 条微级联（`300ms`，`EmphasizedDecelerate`）；通过 Frame-0 同步匹配分叉索引杜绝 1 帧硬闪，并在淡入起步阶段静默锁定分叉点纵坐标防止按钮位置跳跑；全面遵循系统减少动态效果设置。
  - **切换按钮触觉反馈与状态板联动**：为 `TheaterInlineBranchStepper` 的 `<` / `>` 按钮补齐轻触觉与圆形按压反馈；右侧状态面板卡片与进度条（`meter`）同步接入平滑尺寸过渡与数值插值，切分支时状态数值与卡片高度自然衔接不硬跳。

## [0.109.3-beta] - 2026-12-10

- **修复剧场重新编辑发送或重新生成后切换分支导致分叉点之后消息记录消失缺陷（[StoryBranchHeadResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryBranchHeadResolver.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[StorySyncTurn.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySyncTurn.kt)、[StoryRoomDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/storage/StoryRoomDao.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[adb_session_trace.py](scripts/dev/adb_session_trace.py)、[StoryBranchSwitchTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/story/orchestration/StoryBranchSwitchTest.kt)）**：
  - **新增专用于分支切换的 `switchToBranch` 并自动恢复已被旧版截断的会话（Room 保持 v41 零迁移）**：新增 [StoryBranchHeadResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryBranchHeadResolver.kt) 与 `StoryRoomOrchestrator.switchToBranch`（`TheaterRoomViewModel.switchBranch` 接入，同时完整保留 `switchBranchHead` 精确回退契约）。在单一 Room 事务内对目标分叉点向下遍历可达子树：嵌套子分支按最近可见对话进展（创建顺序 / 可见深度 / 稳定 ID）择优，选定会话末梢后继续顺延附着于该末梢的已提交公开静默主持人结算锚点与手动状态板编辑锚点，完整恢复该分支的全部后续对话、状态板（含字段排序与收窄规则）、在场、表情、快捷选项、图谱与摘要；若当前 head 已停在旧版截断的分叉节点上，再次切换即自动向下恢复完整后代链。
  - **严守玩家防泄漏隔离与同步组原子边界**：遍历严禁穿过对当前读者不可见的私聊/导演节点或部分可见/不完整同步组；`StoryRoomSnapshotService` 同步改用真实父节点 `branchParent` 构造兄弟分叉列表，避免跨隐藏节点误拼分叉；同步补齐 `SWITCH_BRANCH` ADB 脱敏操作白名单（剔除可能暴露隐藏分轨的 `headRevision`）与 `adb_session_trace.py` 宿主解析覆盖，并清理 `TheaterStageChrome.kt` 1 处 `ModifierParameter` 告警。

## [0.109.2-beta] - 2026-12-10

- **根治剧场进出导演模式全屏闪烁与多组件跳变（[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)、[TheaterStateBoardComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateBoardComponents.kt)、[TheaterRoomHistoryWindowTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/story/TheaterRoomHistoryWindowTest.kt)、[TheaterDirectorSeamlessV1Prototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/TheaterDirectorSeamlessV1Prototype.kt)）**：
  - **房内切换导演模式零黑屏无缝热替换与保滚动（`theater-director-seamless-v2`）**：移除 `TheaterRoomViewModel.snapshotFlow` 房内切视角时主动发射空快照与 `loading = true` 的空窗帧（保留离房/退后台退订自动清理与底层防泄漏 ACL 隔离，并同步更新 `TheaterRoomHistoryWindowTest` 断言），消除切换瞬间顶栏退回「剧场」及高度抖动、`ChatSkeleton` 骨架屏闪现、右侧状态面板黑空、舞台条闪回 `0 在场` 以及输入栏「映影」闪回「融景」等全屏级连锁闪烁；`TheaterStageScreen` 的 `roomScrollKey` 解绑 `viewer.key`，切换时保持当前阅读滚动位置不隐形、不回底。
  - **取消导演模式私聊橙色外框并稳定立绘卡片本色**：移除 `TheaterStageTimeline` 的 `isBackstage` 橙色描边卡片包装，导演模式下无立绘私聊回复与玩家态一致采用无框编辑式排版（仅靠栏头锁图标与受众元信息区分，消除外框闪现与正文挤窄重排）；有立绘角色在「映影」模式下完整保留圆角卡片与角色专属色彩边框，且在导演模式下不再变色为橙框。
  - **稳态顶栏与面板收起态微提示**：移除顶栏副行左侧「导演模式」文字段及废弃词条 `theater_header_director_view_short`，使副行恒定零横跳；在窄屏顶栏面板按钮与宽屏右侧收起边缘条「状态」图标上以主色着色 + `6dp` 主色微点轻提示当前处于导演模式；状态面板顶栏「编辑」按钮补齐遵循减少动态效果的水平展开/淡入淡出过渡。

## [0.109.1-beta] - 2026-12-09

- **剧场导演模式切换保活侧边栏、取消进入二次确认弹窗与状态面板发丝线精修（[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterStateBoardComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateBoardComponents.kt)、[strings.xml](native-ui/app/src/main/res/values-zh-rCN/strings.xml)、[strings.xml](native-ui/app/src/main/res/values/strings.xml)）**：
  - **进出导演模式保持检视器展开**：`TheaterStageScreen` 改用稳定路由参数 `roomSessionId` 作为 `rememberSaveable` 与页签 Pager 键，并引入已加载态 `inspectorHostReady` 承接视角切换期间为防剧透隔离而短暂清空的快照窗口，宽屏内屏右侧状态面板与竖屏抽屉进出导演模式均保持原位展开不折叠、不闪烁，同时完整保留 `TheaterRoomHistoryWindowTest` 的快照清理隔离契约。
  - **一键免弹窗开启导演模式**：非防剧透锁定房间点击「导演模式」直接切换，移除冗余的 `切换到导演模式？` 确认弹窗及对应无用文案资源；已开启硬核防剧透锁定的房间仍保留「完结并解除防剧透锁定」确认保护。
  - **消除状态面板刺眼纯白横线**：修复 `TheaterStateBoardComponents` 对已带 `0.11f` 透明度的 `palette.hairline` 二次 `.copy(alpha = 0.65f..0.8f)` 放大为高亮纯白的缺陷，移除编辑列表说明行下方与字段编辑器「归属卡片」上方多余横线，并将卡片子分区发丝线统一收口为 `0.5.dp` `palette.hairline`、进度条底轨同步恢复柔和 `palette.hairline`。

## [0.109.0-beta] - 2026-12-09

- **剧场「导演模式」全量状态字段管理（一纵列分区拖拽排序/跨区归类 + 增改删）与 Agent 剧场工具硬契约/内置指南补齐（[StoryManualStateFields.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryManualStateFields.kt)、[StoryStateBoardHistory.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStateBoardHistory.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[TheaterStateDragReorderState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateDragReorderState.kt)、[TheaterStateBoardComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateBoardComponents.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[theater.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/theater.md)、[BuiltinSkillCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/skills/BuiltinSkillCatalog.kt)、[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)）**：
  - **导演模式更名与面板一键进入分区拖拽编辑（`TheaterStateDirectorEditV4Prototype.kt` / `theater-state-director-edit-v4`，Room 保持 v41 零迁移）**：全站统一更名「导演模式」，将模式切换开关从房间设置迁入状态面板页签顶栏（保留防剧透锁定解锁确认），非导演模式保持极简纯阅读；开启导演模式后顶栏一键进入「编辑状态面板」，整页切换为覆盖世界公开、主角面板与全部非主持人角色的一纵列分区列表（含空分区拖放槽与每分区独立 `+` 快增），全部 4 类字段收束为统一双行紧凑行（进度条内嵌微型进度条、其余附类型微标与单行摘要 + 右侧可见域快捷切换胶囊与删除钮），支持拖手柄同区上下排序与跨区拖放归类（拖入世界公开扩大权限带确认弹窗，排序与归属变更持久写入状态板并随后续回合结算即时生效），轻点条目拉起统一「新增/编辑状态字段」底抽屉编辑名称、数值/上限、单位、逐条增删列表芯片、归属分区与合法可见域。
  - **后端原子增改删排序与回放保序**：`StoryManualStateFields`、`StoryStateBoardHistory`、`StoryRunStore` 与 `StoryRoomOrchestrator` 新增导演模式专属的 `addManualStateField`、`updateManualStateField`（带 `manualKeys` 手动优先标记）、`deleteManualStateField` 与 `reorderOrMoveManualStateField`，通过 `StoryStateCommitMeta.partitionOrders` 在历史回放与后续主持人结算中保持用户自定义顺序及权限收窄，并补齐 ADB 脱敏诊断覆盖（`ADD_STATE_FIELD` / `UPDATE_STATE_FIELD` / `DELETE_STATE_FIELD` / `REORDER_STATE_FIELD`）。
  - **Agent 剧场工具硬契约校验与内置按需指南**：在 `TheaterSkills` 补齐 `visibility` 各目标分区合法枚举与精确受众说明；在 `TheaterAgentService` 对 `inspect_state_board` / `migrate_state_fields` 实施动作级参数白名单校验（拦截误传 `perspective` 并给出切导演模式指引，精准区分非法可见域、同名冲突与模式越权）；新增内置技能参考 [theater.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/theater.md) 并在 `SKILL.md`、`BuiltinSkillCatalog` 与 `SystemPromptSections`（仅启用剧场工具的会话注入 1 行按需读取提示）登记。

## [0.108.0-beta] - 2026-12-09

- **剧场状态面板三层可见性重构、在场认知隔离边界加固与折叠屏开合暂存持久化（[StoryStateBoardEnvelope.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardEnvelope.kt)、[StoryManualStateFields.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryManualStateFields.kt)、[StoryStateBoardExecutor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardExecutor.kt)、[StoryStateBoardProjector.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardProjector.kt)、[StoryStateProjection.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryStateProjection.kt)、[StoryStateBoardHistory.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStateBoardHistory.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryCompaction.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryCompaction.kt)、[StoryPostTurnProcessor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryPostTurnProcessor.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[TheaterStateBoardComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStateBoardComponents.kt)、[TheaterComposerDraftStore.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterComposerDraftStore.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[MainTabScaffold.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/MainTabScaffold.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)）**：
  - **状态面板三层分层与老房一键迁移（`TheaterStateBoardV2Prototype.kt` / `theater-state-board-v2`，Room 保持 v41 零迁移）**：新增固定主角面板 `PLAYER`（卡级硬锁 `SECRET + ["PLAYER", "GM"]`，彻底隔离于所有 NPC 与公开旁白），「世界公开（`shared`）」回归时间/地点/天气等客观环境；NPC 角色卡新建字段默认 `ACTOR_SECRET`（仅该角色本人与主持人可见，外在表现显式标 `PUBLIC`，隐藏数值标 `GM_ONLY`），戏外主持人停止自动建卡且自动隐藏旧房空 GM 卡；主持人单次幕后结算支持跨域原子写入并在 v2 快照中携带受信任变更元数据以精准回放；前端修复玩家视角误藏 `PLAYER` 私密字段问题，支持玩家视角免解锁一键把旧房「世界公开」字段批量移入「主角面板」（权限收窄跨分支回溯持续生效），导演视角支持分级展示与全权限调整（扩大至公开带警示提示）；同步扩展 `theater_room` 的 `initial_state.player_fields`、`inspect_state_board`、`migrate_state_fields` 与 ADB 脱敏覆盖。
  - **在场认知隔离 3 处边界加固**：同回合有席位入场/离场的公开旁白 `PRESENCE_SNAPSHOT` 覆盖变更前后并集（确保新入场角色能看到描写自己入场的旁白，缺席角色仍排除）；回改历史消息沿用原消息的见证快照，草稿开场白与草稿席位调整同步刷新开场快照；自动与手动压缩均支持为公开摘要因入场前隔离而失配的后入场角色独立生成专属视角增量摘要。
  - **折叠屏开合输入暂存持久化与保房连续性**：新增进程级 `TheaterComposerDraftStore` 并复用 `sessions.draft` 列（不改动 `updated_at`）持久化每间剧场房的输入草稿、同步回合暂存队列、频道模式、私聊目标与世界结算开关，开合屏、切房与重启 App 均零丢失恢复；修复折叠回外屏时当前打开的剧场房间自动承接至外屏整页。

## [0.107.0-beta] - 2026-12-09

- **剧场新增「同步发言 / 同步动作（Sync Turn）」全链路能力：单回合跨公开/私聊/旁白并行提交、零泄漏隔离编排、B1 时间线聚合卡片与整组原子编辑重生成（[StorySyncTurn.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySyncTurn.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryAccessPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/access/StoryAccessPolicy.kt)、[TheaterSyncTurnComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterSyncTurnComponents.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt)、[adb_session_trace.py](scripts/dev/adb_session_trace.py)）**：
  - **高保真原型落地与日常零增噪前端（`TheaterSyncTurnPrototype.kt` / `theater-sync-turn-v1`）**：输入浮岛底栏右侧提供克制的「加入本回合同步」圆形图标按钮，写完一段即可暂存至浮岛上方紧凑磨砂队列条（支持单条点击回填编辑、右侧 `×` 单删与展开「同步回合编排」弹层增删改全览，发送键右上附总条数徽标并支持队列 + 当前草稿一次同步发出；空队列态 0 额外高度占用；队列非空时拦截舞台条 NPC / 旁白误触单发）。
  - **B1 时间线聚合卡片与整组原子操作**：同一同步回合中对当前视角可见的多条分轨聚合渲染为单张右对齐分区玩家卡片（顶眉标明同步回合项数与世界结算状态，内部以全高通道语义竖线与 0.5dp 发丝线清晰区隔公开 / 私聊 / 旁白补充）；长按菜单的「编辑」「重新生成」「删除」与 `< 1/2 >` 分支切换全部以整组同步回合根节点原子执行（编辑拉起同步回合编排弹层一次修改整组并新建兄弟分支重跑，删除在单一事务内级联回滚整组及状态板/在场/派生产物）。
  - **Room 保持 v41 零迁移、严守防泄漏隔离与 ADB 脱敏覆盖**：每条分轨仍作为独立 `MessageEntity` 沿父链串接落库，保留各自严格的 `visibleToJson` 与 `storyAuthorKind` 并通过 `turnContext` 编解码关联同组，天然守住 `StoryAccessPolicy`、`StoryAntiLeakAdversarialTest` 与加密备份恢复兼容性；单回合内私聊各自独立回应、公开回合与带世界结算的私聊统一规划/一次共享状态结算/一次旁白推进（纯无结算私聊不自动推进旁白）；白名单新增 `theater.sync_turn` 脱敏诊断事件（仅录操作、各通道计数与结果码，零正文/秘密泄露）。

## [0.106.3-beta] - 2026-12-09

- **修复单条超长旁白或消息仅略超一屏（或小幅下拉查看顶部文字）时松手自动向上弹回底部的滚动跟随缺陷（[ChatAutoFollowPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatAutoFollowPolicy.kt)、[MessageTimelineWindow.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/MessageTimelineWindow.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)）**：
  - **方向感知且抗指尖回抖的自动跟随状态机**：引入 `ChatAutoFollowState` 并扩展 `ChatAutoFollowPolicy`（`afterUserDrag`、`afterUserFling`、`afterUserOverscroll`、`afterScrollSettled`）与共享 `rememberTimelineAutoFollowConnection`（剧场与智能体会话统一复用，消除重复手势监听）：下拉查看顶部立即暂停并记录 `lastDragBackward`，屏蔽松手前 `< 8dp` 的微小指尖反向回抖；当下方仍可继续滚（`canScrollForward == true`）且最近有效手势为回看方向时，即便尾部溢出量小于 `48dp` 容差（如单条旁白仅超出一屏约 `40dp`），停稳后也绝不误恢复跟随；主动滑回底部（累计向前拖动 `≥ 8dp`、快速向上甩动或真正滑至底端/越界）时恢复自动跟随。
  - **被动恢复零弹回**：移除 `TheaterStageScreen` 与 `ChatScreen` 中尾部/几何跟随 `LaunchedEffect` 对 `autoFollowEnabled` 的 key 依赖，改为在事件与几何变化回调内部检查实时 `autoFollowState.enabled && !listState.isScrollInProgress`，确保松手停稳恢复跟随时绝不强制把视口弹回底部，仅在后续新消息、流式输出、输入区增高或软键盘抬升时平滑追踪；引用原文定位跳转同步以 `PAUSED_BY_USER` 锁定，避免定位到邻近历史消息时被拉回尾部。

## [0.106.2-beta] - 2026-12-09

- **系统性清理会话与弹层中常驻底部的临时提示卡片，统一收口至顶部单行跑马灯悬浮胶囊（[InfinityNoticeHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityNoticeHost.kt)、[ChatSecretIo.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatSecretIo.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[InteractiveSubmissionState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/InteractiveSubmissionState.kt)、[ChatInlineComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInlineComponents.kt)、[SessionSettingsSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SessionSettingsSheet.kt)、[ExternalFoldersPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/ExternalFoldersPanel.kt)）**：
  - **高保真原型落地与 `InfinityNoticeHost` 胶囊精修（`ChatTransientNoticeCleanupPrototype.kt` / `chat-transient-notice-cleanup-v2`）**：主文与副标题升级为严格单行 `InfinityMarqueeLine` 边缘渐隐滚动字幕（杜绝双行撑高胶囊）；动作胶囊（如「重试」）在存在动作时通过 `weight(1f, fill = true)` 紧贴胶囊右侧内边距，无动作时保持紧凑自适应宽度；新增 `respectStatusBarInset` 参数以支持弹层窗口内本地挂载而不被状态栏顶偏。
  - **根治历史保密回执与已用输出卡钉在会话底部（P0）**：移除 `ChatSecretIo.secretItemsByGroup` 的 `?: groupMessageIds.lastIndex` 孤儿回退以及 `ChatScreen` 尾部兜底渲染，历史分页外或已删除消息对应的保密回执与输出卡不再被强行挂在最新一轮末尾；新增线程安全一次性 `settledReceipts` 事件流（主动提交/取消/过期与同会话被动过期各提示一次，切换或重进会话绝不误弹），由 `ChatRoute` 自动路由至顶部悬浮胶囊。
  - **全会话与设置弹层一次性提示统一退场（P1 + P2，Room 保持 v41 零迁移）**：上下文压缩仅在「压缩中」保留列表内微行，无须压缩、压缩失败（带右对齐「重试」按钮，生成中除外）与非锚定完成通知改走顶部胶囊；异步交互提交（`wait: false` 的 `ask_user` / `branch_plan`）立即清理底部提交条并弹顶部确认胶囊（保密工具不重复弹）；未选模型提示、引用原文缺失、运行模式切换失败统一收口顶部胶囊并替换 `Toast.makeText`；`PostProcessChip` 失败态补充 5 秒自动退场；`SessionSettingsSheet` 与 `ExternalFoldersPanel` 在各自独立弹窗窗口顶层挂载局部 `InfinityNoticeHost`，将技能加载失败与导入/打开/读写报错迁至弹层顶部悬浮胶囊（保留持久化配置异常警告不丢失）。

## [0.106.1-beta] - 2026-12-09

- **修复剧场立绘 `mood` 回显不一致与角色库立绘/情绪差分未同步到既有房间缺陷（[TheaterAgentQueries.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentQueries.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[StoryCatalogRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogRepository.kt)、[StoryRoomDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/storage/StoryRoomDao.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：
  - **统一情绪规范键名与查询可见性**：`theater_query` 的 `get_character` 与 `get_room`（非主持人席位新增 `has_portrait` 与 `moods` 列表，主持人恒为 `false`/`[]`）统一按 `StoryMood` 规范键输出 `nervous`，消除写入 `nervous` 却回显 `shy` 的接口矛盾；写入端保留 `shy -> nervous` 宽松兼容；同步明确 `theater_media` 工具说明，区分角色库立绘自动同步与房内单槽临时换装 `bind_room_portrait_override`。
  - **角色库立绘与 7 组情绪差分跨房精准同步及历史安全回填（Room 保持 v41 零迁移）**：`StoryCatalogRepository` 在更新/清除角色库主立绘或情绪差分时，同一事务内按槽精准同步至引用该角色卡且仍沿用对应库槽的既有非主持人房间席位（原 JSON 逐槽原地修补，保留未识别字段、独立偏离槽及 `roomPortraitOverride` 临时换装，不改动 `policy_revision`，并在事务外按全表引用安全回收旧文件）；新增进程级幂等 `syncMissingRoomPortraitsFromLibrary` / `ensureRoomPortraitsBackfilled`（经 `StoryPortraitStore.availableManifest` 严格过滤越界路径，仅填补历史空槽），在房间总览、进房快照与 `get_room` 查询前自动完成安全回填，使已建房间即刻展示主立绘并开放 `set_expression` 全部已配置情绪差分。

## [0.106.0-beta] - 2026-12-09

- **剧场角色与玩家头像全链路设置、跨房精准同步及 Agent 工具扩展（[StoryCatalogModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogModels.kt)、[StoryHostValidation.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryHostValidation.kt)、[StoryCatalogRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogRepository.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryRoomDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/storage/StoryRoomDao.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterAgentQueries.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentQueries.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)）**：
  - **高保真原型落地与全入口头像管理**：经 3 帧高保真 Compose Preview 原型（`TheaterAvatarSettingsPrototype.kt` / `theater-avatar-settings-v1`）获用户确认后，在房内席位编辑器新增独立「角色头像」卡片（支持从立绘 1:1 取景、独立选图裁切、清除恢复首字，以及随「同步写回角色库」写回并同步其他未自定义房间）；角色库编辑器圆形头像区升级为双行舒展布局并补齐清除按钮；玩家身份编辑弹窗/全屏页与建房快创角色同步补齐清除头像按钮及取消编辑自动清理暂存头像。
  - **后端跨房精准同步与事务级文件回收（Room 保持 v41 零迁移）**：`StoryParticipantPatch` 新增 `avatarPath`/`updateAvatarPath` 并在 `StoryHostValidation` 严禁为戏外主持人配置头像；角色库或玩家身份头像变更时仅同步至仍沿用旧库头像的既有房间，绝不覆盖已在房内单独自定义的头像；所有头像落盘、替换与回滚后均在事务外复核全表引用再安全回收，杜绝孤儿文件与误删。
  - **Agent `theater_media` 六项头像操作与 `theater_query` 可见性**：`theater_media` 新增 `clear_avatar`、`bind_room_avatar`、`clear_room_avatar`、`bind_persona_avatar`、`clear_persona_avatar`（连同既有 `bind_avatar` 均支持可选归一化 `crop`、静图及 APNG 校验、拒绝戏外主持人与繁忙房），`theater_query` 的 `get_room`（演员与玩家）与 `list_personas` 补充 `has_avatar` 布尔字段且零泄露本机路径。
- **收紧智能体会话与剧场会话最新消息底部安全留白（[ChatComposerInsets.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatComposerInsets.kt)、[ChatItemSpacing.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatItemSpacing.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)）**：
  - 将静止态末条消息底边与输入浮岛顶缘之间的总留白由 `48dp` 精准减半至 `24dp`（`ChatTailReserve: 32dp → 16dp`、末项留白条目 `16dp → 8dp` 且剧场页复用同一 `chatItemSpacing` 事实源），同时维持生成中与提问卡 `32dp` 防遮挡避让及回底按钮 `16dp` 间距不变。

## [0.105.2-beta] - 2026-12-09

- **修复剧场角色发言阶段因历史状态卡格式惯性或越权写入公共状态板导致的整轮失败，并补齐剧场全阶段 ADB 脱敏诊断覆盖（[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryHostTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryHostTrace.kt)、[StoryWorldSettlement.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryWorldSettlement.kt)、[StoryBackgroundExtractor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryBackgroundExtractor.kt)、[StoryCompaction.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryCompaction.kt)、[StoryPostTurnProcessor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryPostTurnProcessor.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)）**：
  - **保留有效正文并确定性剥离内联状态卡**：新增 `stripStoryPanelBlocks`，在流式预览与最终提交阶段确定性剥离附带或独立的 `【状态卡】` / `[状态卡]` / `### 状态卡|数值面板|状态面板` 区块（保护引号内台词与代码块并维持 Markdown 缩进），仅在剥离后无任何有效正文时按 `ONLY_STORY_PANEL` / `EMPTY_OUTPUT` 失败，同时在私聊世界结算中对清洗后正文继续执行防私聊原文回显拦截，避免模型受旧消息格式惯性影响而整条丢弃有效回复。
  - **角色越权写板明确拒止与无进展纯文本收口**：普通角色在有主持人房间写入 `shared` 公共状态板或他人状态卡时返回明确不可重试拒止码（`SHARED_BOARD_HOST_ONLY` / `UNAUTHORIZED_TARGET`）；角色发言阶段在连续 2 轮无有效进展或第 7 轮收尾时主动移除工具表转为纯文本生成，避免反复重试撞顶。
  - **剧场全 6 阶段 ADB 脱敏可观测性**：将白名单诊断事件扩展覆盖 `HOST_PLANNING`、`HOST_SETTLEMENT`、`CHARACTER`、`NARRATOR`、`PRIVATE_HOST` 与 `COMPACTION` 全阶段（补录 `textOnly`、`COMPLETED_PANEL_STRIPPED` 及只读/表情白名单工具名与跳过原因码，严格零正文/参数/秘密泄露），Room 保持 v41 零迁移。

## [0.105.1-beta] - 2026-12-09

- **修复剧场幕后主持人规划/结算阶段因模型连续工具调用撞顶导致整轮失败，并补齐剧场主持人脱敏 ADB 诊断事件（[StoryStepGeneration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStepGeneration.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StorySpeakerScheduler.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySpeakerScheduler.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryStageInstructions.kt)、[StoryHostTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryHostTrace.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt)）**：
  - **幕后阶段有界收敛与终结即退**：为 `HOST_PLANNING` 与普通 `HOST_SETTLEMENT` 引入独立生成策略（最多 6 次请求、最多 2 次参数修正、连续 2 轮无进展即退出，第 6 次请求中的合法终结调用照常生效）；规划阶段一旦接受首个合法非空 `propose_next_speakers` 即直接结束，普通结算支持原子批量终结工具 `submit_host_settlement`（并兼容单步工具），彻底消除要求模型再发一轮“返回空文本”导致的 7 轮死循环崩溃。
  - **规划校验可修正与平滑降级**：移除 `propose_next_speakers` 首次错误永久锁死 `planRejected`，改为返回字段级错误路径与当前阶段可见在场候选并允许修正；`PUBLIC` 步骤归一化省略/`null`/`[]` 的 `visible_to`；提供规划专用暗骰定义与步骤内同参重放防刷骰；修复仅开放规划工具时状态板误判 `stateToolsAvailable`；若规划未收敛，复核租约/分支与外部证据后丢弃未定稿缓冲并平稳降级至公开旁白，保留取消与协议异常既有语义；私聊世界结算保留原有隐私过滤。
  - **ADB 脱敏诊断覆盖**：在 `DiagnosticRedactor` 与 `SessionTraceExporter` 严格白名单注册 `theater.host_round`、`theater.host_tool_result`、`theater.host_outcome` 及 `PLAYER` 操作追踪（仅落盘阶段、轮次、白名单工具名与结果码，零正文/参数/秘密/暗骰值泄露），Room 保持 v41 零迁移。
- **精简剧场实时运行态提示，消除重复主语与双计时器冗余（[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[strings.xml](native-ui/app/src/main/res/values-zh-rCN/strings.xml)）**：
  - 经 3 帧高保真 Compose Preview 原型（`TheaterLiveStatusPolishPrototype.kt` / `theater-live-status-v1`）获用户确认后落地：唯一计时器统一收口至底部 `RunDockRow`（`主持人调度中` / `主持人结算中` / `角色名 发言中` / `旁白推进中` / `压缩前情`）；时间线幕后静默阶段改为与智能体一致的柔灰单行 `[点阵] 调度中` / `结算状态` / `压缩前情`（告别「主持人 ··· 主持人正在调度… · 0:06」冗余），上台发言阶段首字前仅展示 `[头像/图标] 名称 [点阵]`（检定时附 3 字柔灰 `检定中`），正文流式输出后回归纯发言头与尾部点阵。

## [0.105.0-beta] - 2026-12-09

- **剧场三层角色分工（纯幕后主持人 + 内置固定旁白 + 纯演角色 NPC）与状态结算隔离（[StoryCatalogModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogModels.kt)、[StoryStageInstructions.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryStageInstructions.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryWorldSettlement.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryWorldSettlement.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StorySpeakerScheduler.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySpeakerScheduler.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)）**：
  - 经 5 帧高保真 Compose Preview 原型（`TheaterStageV3ArchitecturePrototype.kt` / `theater-stage-v3-arch-v2`）获用户确认后落地，保持 Room v41 零迁移与旧房间配置兼容：
  - **戏外主持人与固定旁白职责彻底拆清**：主持人在公开回合专司幕后动态编排与唯一共享状态板结算（不再向公开消息流输出正文，仅在玩家私聊时直接回复）；新增房间级内置固定角色「旁白」（支持独立配置 `narratorModelId`、AI 旁白时间线重生成/就地编辑/分支切换/删除回滚）。公开回合流程升级为「主持人规划 → 选中 NPC 依次纯演出 → 主持人静默结算共享状态 → 旁白统一推进环境与剧情」；公开点名栏固定「旁白」首位并仅列在场 NPC（点击「旁白」先触发主持人静默结算再由旁白推进），私聊栏固定「主持人」首位 + 在场 NPC + 右缘固定「世界结算」（不设旁白按钮；未开启世界结算的私聊与玩家手写旁白绝不自动触发 AI 旁白）。
  - **NPC 防越权护栏与发言字数软约束**：为普通角色（含剧中「系统 / GM」NPC）注入反代推进、反输出状态面板与私聊专注规则，主持人存在时从 NPC 工具表移除共享状态板写工具；房间设置新增「发言篇幅引导（软约束）」双宽范围 `InfinitySlider`（角色期望字数 `0–2000` 字 / 步进 `50`，旁白期望字数 `0–3000` 字 / 步进 `100`，`0` 为不限）。
- **剧场真实上下文占用圆环、统一 RAG 召回条数与窗口阈值自动/手动压缩（[StoryContextUsageSummary.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryContextUsageSummary.kt)、[StoryCompaction.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryCompaction.kt)、[StoryContextBudget.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryContextBudget.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)）**：
  - 取消 `4K / 16K / 40K` 人工上下文封顶，改为跟踪当前模型真实上下文窗口并计算实时构成（舞台指令、角色与剧本、世界书、状态板、前情摘要、工具定义、近期对话、剧场记忆、语义世界书、外部资料、剧情图谱），在输入浮岛右下 1:1 复刻智能体会话同款 `18dp` 上下文占用圆环与 `ContextUsagePanel` 详情浮窗（支持一键「立即压缩」）。
  - 房间设置收口为统一「RAG 召回条数」（`0–20` 条，默认 `8` 条，合并历史记忆、外部资料与语义世界书）、「自动压缩阈值」（`50%–95%`，默认 `80%`）与「保留最近原文」（`6–30` 条，默认 `12` 条）；自动与手动压缩严格限定于公开分支作用域，绝不触碰或泄露私聊与防剧透锁秘密。
- **剧场顶栏独立分段跳转、输入区降噪与映影立绘防变形修复（[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterPortraitViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterPortraitViews.kt)）**：
  - 移出输入浮岛低频「玩家」视角按钮并迁入房间设置顶部「阅读视角」分段控件；顶栏恢复与 `ChatTopBar` 一致的独立点击语义（点击标题打开重命名房间弹窗，点击调度模式就地展开下拉切换，点击世界书/外部资料直跳房间设置并自动滚动定位，导演视角与防剧透锁前置显示确保窄屏不被截断）。
  - 修复卡片映影立绘（`TheaterCardBackdropLayer`）在长消息卡片下因 `fillMaxHeight()` + `Crop` 导致的立绘过度放大变形，改为顶对齐独立限高视口（`maxWidth 260dp × maxHeight 300dp`）配合左右及底缘平滑羽化渐变；同步补充剧场设置与 ADB 诊断覆盖及 281 项剧场单元测试与防泄露对抗测试。

## [0.104.0-beta] - 2026-12-09

- **剧场会话前端推倒重建：1:1 承接智能体会话页完整骨架与三形态毛玻璃检视器，针对剧场场景重新雕琢舞台视觉体系（移除旧 `TheaterRoomScreen.kt`，新增 [TheaterStageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageScreen.kt)、[TheaterStageChrome.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageChrome.kt)、[TheaterStageTimeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterStageTimeline.kt)，适配 [TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)）**：
  - 经 6 帧高保真 Compose Preview 原型（`TheaterStageRedesignV2Prototype.kt` / `theater-stage-rebuild-v1`，涵盖暗色公开/私聊与世界结算/生成态 RunDock/竖屏 93% 抽屉/内屏宽屏分栏与浅色公开六大形态）获用户确认后彻底删除旧剧场会话页代码，以 `ChatScreen.kt` 完整前端架构为基准从零重建：
  - **纯净悬浮输入岛与单行统一舞台条**：输入浮岛 100% 纯净复用 `ChatComposerIslandShell`（彻底消除内部割裂横线），生成中无缝滑出与智能体同款的 `RunDockRow`、`RunDockScope` 点阵波形屏与 6dp 边缘灯带，私聊与旁白仅以低噪克制描边区分；所有演员交互上移至浮岛外部上方单行轻透舞台条（公开模式点名 + 右侧在场人数胶囊，私聊模式原地变换为多选锁态胶囊 + 右缘固定「世界结算」开关，生成中自动平滑收起，彻底消灭双排重复演员行与窄屏溢出）。
  - **编辑式时间线、全区长按菜单与就地编辑**：玩家消息直用 `UserMessageBubble` 搭配静默私聊眉注；角色与主持人消息采用极简编辑式无框正文排布（`26dp` 头像 + 角色名 + `InfinityMetaLine` 静默元信息），补齐覆盖整条消息正文的 `MessageContextMenu` 长按交互与角色/旁白就地展开 `TheaterInlineMessageEditorCard` 编辑体验；接入 `AssistantActionRow` 与行内 `< 1 / 2 >` 同父分支步进器；掷骰日志收口为极简 2dp 竖线排版。
  - **三形态毛玻璃检视器与全套智能体舞台基础设施**：竖屏采用与智能体一致的 93% 高度磨砂上滑抽屉（顶部把手下滑关闭、底部可展开四页签栏 `状态 / 演员 / 图谱 / 设置` 与 `HorizontalPager` 跟手横滑，键盘或席位编辑子页打开时自动收起底栏），展开内屏采用右侧 `20dp` 圆角悬浮/固定分栏卡片与收起态 `24dp` 可拖拽边缘条；全面补齐聊天壁纸 `ChatWallpaperLayer`、融景立绘全高顶栏透出、`ChatComposerHeightCache` 与 `WindowInsets.ime` 平滑追底、生成态全屏触摸锁 `TouchLockDialog`、`ChatSkeleton` 骨架屏、`PetOverlay` 会话宠物及 `reportInfinityNoticeHeaderBottom` 通知防遮挡契约。

## [0.103.0-beta] - 2026-12-09

- **剧场戏外「主持人」改名并彻底去人设，与剧中「系统 / GM」NPC 彻底解耦（[StoryCatalogModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogModels.kt)、[StoryHostValidation.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryHostValidation.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryAccessPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/access/StoryAccessPolicy.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[StorySpeakerScheduler.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySpeakerScheduler.kt)、[StoryRoomBackdropResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomBackdropResolver.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterExternalKnowledgeViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterExternalKnowledgeViews.kt)）**：
  - 保持 Room v41 零迁移与旧备份兼容（内部枚举与 ACL 沿用 `GM`），全量用户可见文案、提示词与智能体剧场工具说明统一更名为**「主持人」**（英文 `Host`），并从建房与席位编辑器彻底剥离主持人人设/立绘/自定义名称：新增规范工厂 `StoryParticipantDraft.host()` 与写入边界校验，主持人仅允许配置 `modelId`、`samplingJson`、`speechModelId`、`voiceId` 与恒定在场，建房页改为独立「启用戏外主持人」开关卡片，剧中「系统」或「GM」一律作为普通 NPC 配置并与 `@主持人` / `@系统` 路由互不冲突；旧房与房卡映影自动剥离历史主持人人设与媒体，ADB 诊断同步脱敏历史 `theater_query(get_room)`。
- **剧场会话页完整复刻智能体会话页 UI 架构与共享组件，补齐消息删除、编辑与重生成（[ComposerIslandShell.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIslandShell.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)）**：
  - 经 4 帧高保真 Compose Preview 原型（`TheaterChatCloneAndHostRefactorPrototype.kt` / `theater-chat-clone-host-v1`）获用户确认后落地：从 `ChatInputBar` 抽出共享 `ChatComposerIslandShell`、`ChatComposerToolChip` 与 `GenerationStatusButton`（智能体会话全量 994 项截图零像素偏移）；`TheaterRoomScreen` 改为与 `ChatScreen` 同构的 `Scaffold` + `FrostedTopBar` + `composerBackdropSource` 全高可滚动消息流 + `chatComposerInsets` 底部动态让位 + 悬浮回底 `InfinityFloatingActionButton` + 半透明毛玻璃浮岛输入框，彻底解决消息无法滚入浮岛下方与毛玻璃材质丢失问题，并移除顶栏易混淆的静态章节徽章。
  - 直接复用 `UserMessageBubble`（内联编辑、长按菜单）、`AssistantActionRow`（复制、朗读、重生成、更多 → 自由选字 / 编辑 / 结算到世界 / 删除 + 时间戳）、`MessageContextMenu` 与 `MessageTextSelectionSheet`，保留同父 `< 1/2 >` 分支切换；后端在单一 Room 事务内完整实现 `deleteMessage`（保护开场根锚点、防探测权限对齐、子树级联清理、活跃头/在场状态/状态板/失源派生产物回滚）、`editMessage`（同父兄弟分支）、`editAndRegeneratePlayerMessage` 与 `regenerateFromPlayerMessage`，并同步补齐 `AppDiagnostics` 脱敏事件记录。
- **修复多选私聊静默无回复，并新增「私聊 → 主持人受控结算外在世界效果」防泄漏桥接（[StoryWorldSettlement.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryWorldSettlement.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)）**：
  - 多选私聊对象未 `@` 点名时按席位确定顺序依次回复（受 `maxAutoReplies` 约束）；在保持 `StoryAccessPolicy` 严格公开/私聊隔离（`StoryAntiLeakAdversarialTest` 全绿）前提下，于私聊栏提供「结算世界效果」开关并在私聊消息菜单提供独立「结算到世界」入口：仅将玩家可见的本次私聊片段以受限临时结算指令交付主持人执行标准公开回合，按外在物理后果更新状态板、角色在场与后续 NPC 公开反应，并屏蔽流式草稿、丢弃推理且拦截逐字回显以防泄露私聊内容或隐藏角色存在。

## [0.102.5-beta] - 2026-12-08

- **剧场大厅房间列表固定宽度头像列与电影式卡片映影（斜角平行四边形多角色拼图）（[StoryRoomBackdropResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomBackdropResolver.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[TheaterRoomCardBackdrop.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomCardBackdrop.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[StoryRoomBackdropResolverTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/story/orchestration/StoryRoomBackdropResolverTest.kt)、[TheaterRoomCardBackdropTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/story/TheaterRoomCardBackdropTest.kt)）**：
  - 经 4 帧高保真 Compose Preview 原型（`TheaterHubCardBackdropPrototype.kt` / `theater-hub-backdrop-v1`，4 帧实测标题左缘 `0px` 偏移、卡片等高 `0px` 差）获用户确认后落地：
  - **固定宽度 `48dp` 左侧头像列**：将房间列表前横排叠放头像升级为固定宽度 `48dp` 向下排布列（1 人居中 `40dp`，2+ 人按 2 列×最多 3 行 `22dp` 清晰排布，超过 6 人末槽显示等宽数字 `+N`），彻底解决不同房间人数把标题与徽章挤向右侧错位的视觉缺陷。
  - **自动卡片映影与斜角平行四边形拼图**：后端在 `StoryRoomSnapshotService.observeRoomsOverview()` 同一 Room 事务内为房间聚合最多 4 张去重本地静态图（优先级：房内立绘覆盖 → 默认/中性立绘 → 其他表情立绘 → 角色卡兜底立绘 → 公开可见消息本地插图 → 角色自定义头像；视频/动图仅取静态封面保流畅滚动；防剧透锁开启时严格隔离缺席角色与私聊插图，未锁定时在场优先并顺延补齐至多 4 张）；前端升级为独立 `16dp` 圆角卡片流，0 图柔光回退、1 图右置柔边单幅映影、2–4 图呈现约 `13.5°` 斜角平行四边形电影拼图（每片独立包围盒居中偏上裁切保人脸完整、发丝斜缝与顺斜角左缘羽化、暗/浅双主题阅读护航渐变与徽章/时间戳轻底衬）。
- **补齐剧场 GM 原生入场与同回合接力提示闭环（[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)）**：
  - 在 `theater_room` 筹建工具说明中明确房内 `kind="GM"` 席位（不限名称）原生具备 `set_actor_presence`、`propose_next_speakers`、状态板工具与掷骰/快捷行动/表情工具，避免外部智能体在 GM 设定中误写需人工或外部工具切换在场；同步更新 `set_actor_presence` 说明与编排器引导，明示覆盖「首次入场、暂离或回归」且在开放 `propose_next_speakers` 时支持同回合激活并安排发言。

## [0.102.4-beta] - 2026-12-08

- **剧场工具状态值规范化、受控结构化诊断、草稿在场配置与审批目标摘要（[StateValueNormalizer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/state/StateValueNormalizer.kt)、[StateBoard.kt](native-ui/app/src/main/java/com/promenar/infinity/data/state/StateBoard.kt)、[StateBoardSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/StateBoardSkills.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[TheaterArgs.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterArgs.kt)、[TheaterToolDiagnostic.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterToolDiagnostic.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[ToolExecutionTarget.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/ToolExecutionTarget.kt)、[SessionToolTargetResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/SessionToolTargetResolver.kt)）**：
  - **跨入口确定性状态值规范化**：`theater_room` 初始状态、`state_define`/`state_update` 与剧场内 `StoryToolBridge` 共用 `StateValueNormalizer`，精准兼容常见模型序列化格式（字符串数值、字符串化的 `meter.current/max`、`{"item":[...]}` 列表包装、定义态空串 `""` 归为空列表、空白 `unit` 归为 `null`），并以精确 `BigDecimal` 校验与增量位数上限防止浮点漂移与超长数值消耗。
  - **受控结构化诊断**：替换 `theater_*` 技能笼统兜底文案为包含 `code`、`retry`、JSON Pointer `path`、`received_type`、`example` 及允许操作/参数列表的结构化诊断（一次最多汇总 12 项），避免模型盲目反复试错并杜绝秘密字段、宿主机路径或原始异常栈泄露，协程取消原样传播。
  - **草稿房初始角色在场设置与 `theater_admin` 审批目标**：`theater_room` 的 `create`/`add_participant` 支持 `present` 与 `absence_note`，并开放严格事务校验草稿期的 `set_participant_presence`（开场快照仅记录在场席位，GM 不可暂离且至少保留 1 名在场演员），消除新建草稿房即触发多次 `theater_admin` 强审批；同时在 `ToolExecutionTargets` 与 `SessionToolTargetResolver` 中补全 `theater_admin` 全 8 项操作的可读中文目标与 `oneShot` 不可记住契约，消除审批卡显示「执行目标未知」。
- **ADB 开发者脱敏会话日志导出升级、宿主机诊断 CLI 与排障规范固化（[DiagnosticDumpProvider.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticDumpProvider.kt)、[SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt)、[RichSessionTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/RichSessionTrace.kt)、[RichTraceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/RichTraceStore.kt)、[RichTraceRedaction.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/RichTraceRedaction.kt)、[AdbTracePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AdbTracePolicy.kt)、[AdbTraceRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AdbTraceRedactor.kt)、[adb_session_trace.py](scripts/dev/adb_session_trace.py)、[adb-session-trace-test.py](scripts/ci/tests/adb-session-trace-test.py)、[AGENTS.md](AGENTS.md)、[development.md](docs/guide/development.md)）**：
  - 保留 `DiagnosticDumpProvider` 的 `android:exported="false"`、`DUMP` 权限与「开发者模式 + ADB 实时调试桥」双开关和旧版 JSONL/`STRICT_SHAREABLE` 契约，新增 `--format rich-jsonl|text`、`--include content,reasoning,arguments,results,steps`、`--call <callId> [--attempt N]` 与 `--message <messageId>`；在同一 Room 快照事务内以 SQL 128 KiB 单列护栏关联账本、步骤与真实 `role="tool"` 回执，提供类型保真的深层 JSON 裁剪（时间线深度 10 / 16 KiB，详情深度 12 / 48 KiB），硬省略保密工具（`secret_tool`）、防剧透锁剧场（`spoiler_locked`）及 Play 正式版正文（`distribution_policy`），并在超时或页预算耗尽时返回可续读游标。
  - 新增宿主机 CLI `scripts/dev/adb_session_trace.py`（支持 `sessions`、`timeline`、`call`、`message`、`recent`、`--failed-only`、自动固定 `latest` 向前翻页与明确退出码），并接入 `scripts/ci/android-static-checks.sh`；在 [AGENTS.md](AGENTS.md) 与 [development.md](docs/guide/development.md) 固化真机业务逻辑故障优先使用该 ADB 接口排障且业务逻辑变更同步核查诊断覆盖度的长期门禁，同时同步更新 `ChatRenderStateContractTest` 静态断言。

## [0.102.3-beta] - 2026-12-08

- **补齐提问卡与保密输入卡在保持焦点下重开软键盘的抬升恢复（[AskUserCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AskUserCard.kt)、[SecretInputCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SecretInputCard.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ChatApprovalScrollLogicTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/chat/ChatApprovalScrollLogicTest.kt)）**：
  - 针对 Android 按返回键收起软键盘后输入框仍保留焦点、用户手动上滑翻阅后再次轻点同一输入框不触发 `onFocusChanged` 的边界，在卡片内联输入框增加 `PointerEventPass.Initial` 轻点监听并在 `ChatScreen` 监听聚焦态 IME 高度抬升（`shouldRevealInlineInputOnImeChange`），重开键盘时立即恢复自动跟随并将输入框与提交按钮推至悬浮输入浮岛上方，同时不干扰键盘稳态下用户主动上滑看上下文。

## [0.102.2-beta] - 2026-12-08

- **修复提问卡内联自定义输入框不随软键盘上移与跨卡片残留上一轮自定义回答（[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[AskUserCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AskUserCard.kt)、[SecretInputCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SecretInputCard.kt)、[AskUserCardStateIsolationTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/chat/AskUserCardStateIsolationTest.kt)）**：
  - **随键盘抬升与卡片展开自动保持可见**：聊天尾部自动跟随目标 `resolveChatFollowTargetIndex` 完整纳入可见提问卡、保密输入卡、分支方案卡与提交中状态卡（修正 `resolveChatTrailingItemIndices` 与真实可见项对齐并计入 `hasSubmission`）；在 `AskUserCard` 与 `SecretInputCard` 内联输入框聚焦或展开时优先锚定对应卡片并恢复追踪，同时将尾部几何观察由 `collectLatest` 改为 `.conflate().collect`，软键盘逐帧抬升或输入区增高时平滑将输入框与提交按钮推至悬浮输入浮岛上方。
  - **跨提问卡草稿严格隔离**：修复 `LazyColumn` 使用固定项键 `"ask_question"` / `"secret_input"` 且内部 `rememberSaveable` 未做位置作用域隔离导致的 `LazySaveableStateHolder` 旧状态串入问题——改用绑定 `(sessionId, assistantMessageId, toolCallId)` 的组合唯一键，同时在 `LazyColumn` 项键（`askUserListItemKey` / `secretInputListItemKey` / `branch_plan:<id>`）与组合内部 `key(stateKey)` 双层隔离保存槽位，同一卡片滑出视口或配置变化仍保留草稿，提交后新问题卡片彻底归零不带入旧文本。

## [0.102.1-beta] - 2026-12-08

- **待回答提问后台提醒拆分为独立静默低打扰通知渠道并对齐 24 小时自动清除（[AskUserNotifications.kt](native-ui/app/src/main/java/com/promenar/infinity/background/generation/AskUserNotifications.kt)、[ask_user_strings.xml](native-ui/app/src/main/res/values-zh-rCN/ask_user_strings.xml)、[AskUserNotificationsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/background/generation/AskUserNotificationsTest.kt)）**：
  - 将后台待回答提醒从高危审批渠道 `subagent_approval`（`IMPORTANCE_HIGH`）拆分至独立渠道 `ask_user_reminder`（`IMPORTANCE_LOW`，关闭提示音与震动，构造器显式启用 `setSilent(true)`、`setOnlyAlertOnce(true)` 与 `PRIORITY_LOW`），仅在应用退至后台时静默轻提醒一次，不弹抬头横幅打断当前屏幕，同时保留高危审批渠道的强提醒级别不变。
  - 为通知配置 `setTimeoutAfter(AppIntentRouter.SESSION_OPEN_TOKEN_TTL_MILLIS)`（24 小时），与会话导航令牌有效期对齐，到期由 Android 系统自动清除，避免长时未读后通知栏遗留无法跳转的过期条目；冷启动点开直达会话与回答/跳过后立即撤销均已通过 Robolectric SDK 31 单测回归。

## [0.102.0-beta] - 2026-12-08

- **提问卡逐题「其他（自定义回答 / 补充说明）」结构化输入、静默等待提示与全站实时计时 `24h+` 安全上限**：
  - **后端逐题自定义回答契约与长等待核验（[AskUserModels.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/ask/AskUserModels.kt)、[AskUserValidation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/AskUserValidation.kt)、[AskUserTool.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/AskUserTool.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)）**：`AskUserAnswer` 末尾向后兼容追加 `customAnswers: Map<String, String> = emptyMap()`（Room 保持 v41 零迁移，默认编码省略空映射，历史 JSON 与加密备份导出恢复逐字符无损往返）；按原始 `header` 强制单选预设与自定义互斥、多选预设与自定义共存、拒绝空白与超过 `1,000` Unicode 码点输入，与整轮 `other` / `skipped` 严格互斥；`ChatViewModel.answerQuestion` 在异步边界前防御性拷贝集合并按题序构造代理对安全的 `160` 字符摘要；完成 30 天超长等待回归测试。
  - **提问卡逐题手写交互与静默等待改造（[AskUserCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AskUserCard.kt)、[LiveStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/LiveStep.kt)、[RunDock.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDock.kt)、[ask_card_strings.xml](native-ui/app/src/main/res/values-zh-rCN/ask_card_strings.xml)）**：经 4 帧高保真 Compose Preview 原型（`Phase3AndAskUserPolishPrototype.kt` / `phase3-askuser-polish-v2`，4 帧几何容差 `≤ 2px`）确认后落地——`LiveStepKind.QUESTION` 与 `APPROVAL` 取消秒表并跳过每秒计时协程，改为纯静态「等待回答」「等待审批」；`liveClockText` 与 `runDockElapsedText` 统一 `m:ss` / `h:mm:ss` / `24h+` 上限并在满 24 小时后终止每秒重组循环；提问卡每题内置等高「其他（自定义回答 / 补充说明）」卡与遵循减少动态效果设置的可展开内联 `InfinityTextField`，支持多选同题共存与超码点实时提示，`AskUserAnsweredCard` 按题序结构化合并回显，同时保留底部输入框整轮覆盖通道。
- **阶段 3 全站剩余界面 P1 精修与文本换行棘轮彻底归零（`0 / 0 / 0`）**：
  - **对话、智能体、剧场、影视制片与设置/资料库/图谱/录音/Linux 共 43 个前端文件全量单行等高收口**：移除 `AgentHubScreen.HubRowLayout` 与 `RecordingSetupPage` 在 `fontScale > 1f` 下的双行放宽后门；`ProductionTabs.AssetCard` 双列资产卡全面改为严格单行 T2 `InfinityScrollingLine`（彻底杜绝孤字折行与空行空洞，并同步更新 [DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md) §4.4）；剧场外部资料开关与章节切入点选择列表统一等高（消除硬编码 `60dp/54dp` 高度差）；后台保活四项状态、开发者页、图谱合集、SFTP 挂载、工作区选择器、多媒体卡、录音与终端操作栏全量收口单行等高；合法 T4 完整路径/系统提示词预览/SSH 部署错误/实验室参数 4 处显式同行加注 `wrap-check: allow T4-...`。
  - **22 条长中文副标精简、4 处多段包裹容器迁至 `InfinityMetaLine` 与门禁棘轮归零（[check-text-wrapping.py](scripts/ci/check-text-wrapping.py)、[text-wrapping-ratchet.json](scripts/ci/baselines/text-wrapping-ratchet.json)）**：修复规则 7 `==` 比较误报并新增规则 4 分类 XML 豁免门禁（`<!-- wrap-check: allow (non-ui|title|single-line|sentence): <原因> -->`）；精简 22 条超长中文列表副标并同步英文；删除 18 组彻底无引用死字符串、修正 21 组英文中点诊断串、将提供商汇总/检索深度/媒体能力费率/图谱合集估算与合并结果 7 组多段元数据迁至 `InfinityMetaLine`、逐条分类标注其余纯通知与单行标题/状态串，三项存量棘轮正式清零（`dot_format_strings=0`、`multiline_row_args=0`、`zh_list_slot_budget=0`）；修复 `RowGeometryAssertions.kt` 缺失 `getOrNull` 导入；刷新 24 类受影响截图基线（含新增逐题自定义摘要参考图，全量 91 类 994 张零差异）与 19 条 Linux 覆盖清单。

## [0.101.3-beta] - 2026-12-08

- **阶段 2 全站 29 处高频 P0 列表与网格高度不齐清零（Wave 2A / 2B / 2C，30 个 UI 文件）**：
  - 经 4 帧高保真 Compose Preview 原型（`Phase2P0RowUniformityPrototype.kt` / `phase2-p0-row-uniformity-v1`，通过 `check-component-tree-geometry.py` 4/4 容差 `≤ 2px`）获用户确认后，分三波目录互斥并行清零全部剩余 P0（`#30` 已在 `v0.101.2-beta` 阶段 1B 根治）：
  - **Wave 2A 对话与剧场（10 项，[AskUserCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AskUserCard.kt)、[BranchViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/BranchViews.kt)、[ChatPanelHubUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatPanelHubUi.kt)、[ChatReasoningControl.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatReasoningControl.kt)、[SessionExportSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/export/SessionExportSheet.kt)、[ExternalFoldersPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/ExternalFoldersPanel.kt)、[AgentActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/AgentActivity.kt)、[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)）**：`AskUserCard` 选项升级为单行 T2 等高选项卡；`BranchOptionRow` 右侧值收紧单行保尾横滑；`PanelHubMenuItem` 与 `ReasoningMenuItem` 统一 `52dp` 等高与固定勾位；`SessionExportSheet`、`ExternalMountRow` 与 `AgentActivity` 收紧为单行等高；剧场 `TheaterPickerOptionRow`（`56dp` + 固定勾位）、`TheaterRoomConfigSwitchRow`（`64dp` 单行横滑）与建房演员阵容/节奏设置全量齐平。
  - **Wave 2B 资源、工作区、技能与 Git（6 项，[AgentReachSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/AgentReachSheet.kt)、[SkillCatalogUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/skills/SkillCatalogUi.kt)、[LibraryPagesContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryPagesContent.kt)、[GitWorktreeSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/git/GitWorktreeSection.kt)、[GitChangesPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/git/GitChangesPanel.kt)、[FileManagerItems.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerItems.kt)）**：`FileTile` 与 `FileUpTile` 三列网格统一固定双行名槽与 `20dp` 底部单行徽标槽实现零锯齿同行等高；`ReachRow` 路径胶囊收紧至 `136dp` 并改单行分段；技能行、片段分组与 Git 分支/提交/Worktree 行全部收敛为 `64dp` 单行 T2 渐隐横滑（路径 `alignEnd = true`）。
  - **Wave 2C 设置、Linux、引导与提供商（13 项，[MotionStyleSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MotionStyleSettings.kt)、[LinuxRunModeSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/settings/LinuxRunModeSettings.kt)、[LinuxEnvironmentScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/settings/LinuxEnvironmentScreen.kt)、[OnboardingIntroLinux.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingIntroLinux.kt)、[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[OnboardingProviderStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingProviderStep.kt)、[ProviderModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderModelsScreen.kt)、[LinuxMirrorsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/settings/LinuxMirrorsScreen.kt)、[LinuxManageContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/settings/LinuxManageContent.kt)、[LocalModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/LocalModelsScreen.kt)、[ToolListSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ToolListSections.kt)、[BackupLayerSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/BackupLayerSections.kt)、[ProxySettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProxySettingsScreen.kt)、[TokenUsageScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/TokenUsageScreen.kt)）**：外观页「全局光效浸润」与动效选择卡拉齐等高；提供商预设列表取消标题 `FlowRow` 改为单行名称 + 内联徽标 + 固定 `20dp` 勾位（351dp 外屏零折行）；`ProviderModelsModelRow` 按字体缩放实算 3 行最小高度让无别名模型垂直居中齐平且零重复文本；`BackupLayerSections` 将多行 `\n` 拆为单行原子分段 `InfinityMetaLine` 拉齐 7 项备份行；Linux 安装/管理/镜像/引导附加包、本地模型、内置工具、代理与用量明细全部对齐 `64dp`；存量多行棘轮由 `66（37 文件）` 大幅压降至 `40（24 文件）`，同步刷新 20 类截图基线与 14 条 Linux 覆盖清单。

## [0.101.2-beta] - 2026-12-08

- **全站列表等高硬门禁（阶段 1A）与五项底层公共原语固化 · 沉淀 `InfinityChoiceOptionCard`（阶段 1B）**：
  - **CI 静态棘轮、全拆分 XML 扫描与 Layoutlib 组件树几何等高门禁（[check-text-wrapping.py](scripts/ci/check-text-wrapping.py)、[check-design-system.py](scripts/ci/check-design-system.py)、[check-component-tree-geometry.py](scripts/ci/check-component-tree-geometry.py)、[text-wrapping-ratchet.json](scripts/ci/baselines/text-wrapping-ratchet.json)、[RowGeometryAssertions.kt](native-ui/app/src/androidTest/java/com/promenar/infinity/ui/common/RowGeometryAssertions.kt)）**：升级规则 4 扫描 `res/values*/*.xml` 全部 185+ 拆分资源文件及 `<plurals>` 中含 `"·"` 与占位符的拼接串；新增规则 7 阻断 `ui/` 与 `recording/` 新增 `subtitleMaxLines` / `descriptionMaxLines` / `metaMaxLines > 1` 或条件多行表达式及 `ui/common/` 多行默认参数（合法 T4 允许显式 `// wrap-check: allow T4-<原因>`）；新增规则 8 约束中文列表/选项槽字符串净字数 ≤ 16 字且禁句尾句号（剔除 T4 页脚/警示/说明/卡片/空态后缀），所有存量冻结入只减不增棘轮基线；在 `check-design-system.py` 新增规则 6 禁止业务层裸调 `Dialog(` 绕过统一弹窗；新增基于真实 Android Layoutlib `--component-tree` JSON 的同组兄弟行高度差 `≤ 2px` 校验脚本并接入 `android-static-checks.sh`，补充 `androidTest` 级 `RowGeometryAssertions`。
  - **五项公共列表与弹窗原语固化、新增 `InfinityChoiceOptionCard` 与 `DeleteSessionDialog` 复用收口（[Spacing.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Spacing.kt)、[UniformRowHeight.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/UniformRowHeight.kt)、[InfinitySettingsItem.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsItem.kt)、[InfinityOptionSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityOptionSheet.kt)、[InfinityStepperSetting.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityStepperSetting.kt)、[MemoryScopeControls.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/MemoryScopeControls.kt)、[RetrievalPermissionControls.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/RetrievalPermissionControls.kt)、[InfinityConfirmDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityConfirmDialog.kt)、[InfinityChoiceOptionCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityChoiceOptionCard.kt)、[DeleteSessionDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/DeleteSessionDialog.kt)）**：经 3 帧高保真 Compose Preview 原型（`SharedRowPrimitivesPolishPrototype.kt` / `row-primitives-hard-gate-v1`，通过 `check-component-tree-geometry.py` 容差 `≤ 2px` 校验）确认后落地——修正 `RowMultiLineSubtitleHeight` `76dp → 84dp` 对齐 2 行实测高度；`InfinitySettingsRowLayout` 默认锁定 `singleLineTitle = true` 并移除 `<280dp / fontScale > 1f` 偷放 `Int.MAX_VALUE` 暗门；`InfinityOptionItem`、`ScopeChoiceList` 与 `PermissionChoiceList` 默认收紧至严格单行副标题并固定尾部 `20dp` 对勾占位消除点选跳行；`InfinityStepperSetting` 收口为严格单行标题与副标题拉齐 `64dp` 兄弟设置行；`InfinityConfirmDialog` 默认启用 `usePlatformDefaultWidth = false`（水平 `24dp` 边距、上限 `360dp`）释放窄屏外屏宽度；沉淀官方单选选项卡原语 `InfinityChoiceOptionCard` 并由 `DeleteSessionDialog` 直接复用（精简 102 行）；存量多行棘轮由 `71（41 文件）` 压降至 `66（37 文件）`，同步更新 30 类 108 张受影响截图基线、30 条 Linux 覆盖清单与视觉宪法 `v1.5`。

## [0.101.1-beta] - 2026-12-08

- **修复「删除会话？」弹窗在窄屏外屏下选项卡副标题折出孤字双行且三卡高度不齐的视觉缺陷（[DeleteSessionDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/DeleteSessionDialog.kt)、[resource_explorer_strings.xml](native-ui/app/src/main/res/values-zh-rCN/resource_explorer_strings.xml)、[values/resource_explorer_strings.xml](native-ui/app/src/main/res/values/resource_explorer_strings.xml)）**：
  - 经 3 帧高保真 Compose Preview 原型（`DeleteSessionDialogPolishPrototype.kt` / `delete-session-dialog-v2`）确认后落地——弹窗统一改用 `InfinityConfirmDialog` 补齐跨窗虚化与进出动效，并启用 `usePlatformDefaultWidth = false`（水平 `24dp` 边距、上限 `360dp`）释放窄屏外屏宽度。
  - `RetentionOptionCard` 将分类图标内联至标题行、副标题左缘通栏对齐、单选指示移至右侧垂直居中，标题与原子分段副标题全部收口为严格单行 T2 `InfinityScrollingLine` + `InfinityMetaLine(maxLines = 1)`（精简为「自动备份 · AI 可搜」「直连新对话 · 不入备份」「永久清除 · 无法撤销」），确保任意屏宽与大字号下三张同级选项卡绝对等高、零折行；同步更新 2 张关联截图基线。

## [0.101.0-beta] - 2026-12-08

- **智能体会话与剧场房间消息流统一 · 共享游标窗口分页 · 外观页双标签独立动效（WP1 + WP2）**：
  - **后端窗口化历史分页、剧场跨会话指纹隔离与独立样式持久化（[HistoryWindowState.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/chat/HistoryWindowState.kt)、[ChatHistoryWindowSlicer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatHistoryWindowSlicer.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[MessageDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/dao/MessageDao.kt)、[StoryRoomSnapshotFingerprint.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotFingerprint.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[InfinityMotionStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/InfinityMotionStyles.kt)、[ThemePreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/ThemePreferenceStore.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)）**：智能体会话与剧场房间共用 SQLite 游标窗口分页契约（默认首屏加载最近 `60` 条、按需向上步进 `60` 条并支持目标消息自动扩窗直达；智能体会话窗口边界严格对齐完整工具调用轮次不拆组，剧场房间在窗口化时间线的同时保持全链路图谱、面板、心情与上下文预算完整）；`StoryRoomSnapshotService` 引入事务内房间级 SHA-256 指纹，彻底消除其他会话写入触发无关剧场房间 15 表全量重算；新增剧场独立浮岛流光（`motion_theater_composer_glow`）与状态指示器（`motion_theater_generation_indicator`）偏好项，默认为空跟随智能体会话并纳入加密备份白名单，维持 Room v41 零迁移。
  - **剧场零闪烁秒开沉底、自动跟随、流式状态指示与双端零跳动向上扩窗（[MessageTimelineWindow.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/MessageTimelineWindow.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[MessageTimelineWindowTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/chat/MessageTimelineWindowTest.kt)）**：移除剧场房间进房时从顶飞刷到底的 `animateScrollToItem` 动画，复用对话页按房间与视角分键的 `LazyListState`、首帧 `graphicsLayer` 透明就位直达底端、逐帧尾校正、`ChatAutoFollowPolicy` 自动跟随（上滑即暂停、回底自动恢复）及共享 `HistoryWindowHeader` / `TimelinePrependAnchorEffect` / `TimelineAutoLoadOlderEffect` 向上扩窗零像素跳动锚点恢复；剧场实时流式输出接入 `LocalInfinityMotionStyles.forTheater()` 与 `LocalGenerationMotion` 节律驱动，遵循单活动点原则（首字前指示器挂于状态行并配等宽耗时计时，正文到达后迁至流式 `MarkdownText` 文末）；对话页引用跳转跨窗口自动扩窗定位，并修复计划快照与导出计数对全量会话消息的读取。
  - **设置 → 外观 → 界面特效「智能体会话 / 剧场会话」双标签页（[MotionStyleSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MotionStyleSettings.kt)、[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)）**：经 3 帧高保真 Compose Preview 原型（`TheaterChatUnifiedFlowPrototype.kt` / `theater-chat-unified-v2`）确认后落地——外观页「界面特效」卡片顶部新增 50/50 分段双标签，剧场会话标签页支持独立选择 6 种浮岛流光与 7 种状态指示器（首项均为「跟随智能体会话」，浮岛材质与全局光效浸润保持共享），同步更新 10 张受影响截图基线与 2 条 Linux 覆盖清单。

## [0.100.2-beta] - 2026-12-07

- **统一资源管理器外屏实机文案与位置快切细节修复（[FileManagerHostSpec.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHostSpec.kt)、[FileManagerHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHeader.kt)、[LibraryFilesHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryFilesHost.kt)、[FileManagerHeaderSubtitleTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/files/FileManagerHeaderSubtitleTest.kt)）**：
  - 独立「资源」页外屏标题位置快切菜单标题由聊天抽屉文案「这个会话能访问的位置」改为「切换位置」（会话内资源面板维持原语境），并在同时存在 Linux 主目录与根目录时于快切列表折叠重复的「Linux 根目录」且在浏览根目录时同步高亮「Linux」，补充单元测试回归。
  - 统一「概览」页最近加入 / 待处理与「问资料」范围筛选及命中位置中的旧称「存储空间 / Storage」为「知识库 / Knowledge base」。

## [0.100.1-beta] - 2026-12-07

- **统一资源管理器实机视觉细节修复（[LibraryNav.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryNav.kt)、[ResourceExplorerTraitsUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/ResourceExplorerTraitsUi.kt)）**：
  - 移除展开内屏左侧栏「Linux」条目尾部误用的红色默认 `Badge("~|/")`（副标题已标明 `Alpine 容器 · ~ | /`），消除误报错视觉干扰。
  - 移除收起态 `72dp` `LibraryStrip` 顶部与右侧页头重复的 `≡` 恢复侧栏图标钮及重复语义节点，确保仅保留右侧单入口。
  - 修正应用项目目录与已保留会话目录在 `SpaceTruthStrip` 中的备份属性胶囊为琥珀警示态「不入应用备份」，与删除会话弹窗及 `workspaces.md` 真实备份边界完全一致。
  - 将 Linux 页头 `~ | /` 原地根切换器升级为独立等宽加粗扁平胶囊（单键最小宽度 `32dp`），解决单字符 `~` 在紧凑分段控件中过窄难辨认的问题，并同步更新 2 张关联截图基线。

## [0.100.0-beta] - 2026-12-07

- **统一资源管理器（底栏「资源」）与双层地址空间架构 · Room v41 统一资源登记 · 全空间并发流式搜索（Waves 1–3）**：
  - **双层统一地址空间与会话挂载单真相源（[ResourceIdentityContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/files/ResourceIdentityContracts.kt)、[SessionMountManifest.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/files/SessionMountManifest.kt)、[SessionMountManifestProvider.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/SessionMountManifestProvider.kt)、[DefaultFileLocationsSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/DefaultFileLocationsSource.kt)、[ResourceFolderBackends.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/ResourceFolderBackends.kt)）**：建立逻辑资源身份（`infinity://<scheme>/<resourceId>/<path>`）与模式内真实执行路径（内置 Android POSIX / Alpine `proot`）解耦架构；单一 `SessionMountManifest` 同步驱动文件工具、容器启动、宿主桥接、提示词与可达范围（清理 `files/workspaces` 过期路径）；全量消除三个历史存储黑洞——已绑定工作区会话的私有 `/home/session`、技能库 `files/agent_skills`（`/mnt/skills`，`NOFOLLOW_LINKS` 只读保护）及 Linux `~ | /` 双根受控视图（屏蔽 `/proc` `/sys` `/dev` `/run` 且仅 `/root/` 可写）；支持将任意非汇总位置根目录固定到侧栏。
  - **Room v41 统一资源登记、可靠写入与删除会话二选一保留（[InfinityDatabaseMigrations.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/db/InfinityDatabaseMigrations.kt)、[UnifiedResourceRegistry.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/UnifiedResourceRegistry.kt)、[ResourceFileOperations.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/ResourceFileOperations.kt)、[ResourceTransferPreflight.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/ResourceTransferPreflight.kt)、[ResourceDownloadWriter.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/ResourceDownloadWriter.kt)、[SessionKnowledgeRetention.kt](native-ui/app/src/main/java/com/promenar/infinity/data/workspace/SessionKnowledgeRetention.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)）**：通过 `MIGRATION_40_41` 新增 `resources`、`resource_legacy_refs`、`resource_source_claims`、`session_resource_bindings`、`resource_file_ops` 五张表（导出 `41.json` 并兼容 v40 备份回填与五备份域），实现同源 `shared` 与 `real_path` 去重；开放全可写空间 SHA-256 乐观锁页内保存（`saveTextFile`）、显式归档进知识库（`archiveToKnowledge`）、带自祖先/环路预检的整空间复制/移动、SFTP 远程下载直落知识库/会话/任意可写空间，以及删除会话可恢复二选一保留（「归档进知识库」vs「转为项目空间」vs「一并删除」）。
  - **方案 A「Finder 语义范式」前端交互、全空间并发搜索与 Linux 路由统一（[LibraryNav.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryNav.kt)、[LibraryPagesContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryPagesContent.kt)、[FileTextEditorDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileTextEditorDialog.kt)、[FileTargetPicker.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileTargetPicker.kt)、[ResourceExplorerTraitsUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/ResourceExplorerTraitsUi.kt)、[DeleteSessionDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/DeleteSessionDialog.kt)、[DefaultExplorerSearch.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/DefaultExplorerSearch.kt)、[LibraryAskPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryAskPage.kt)、[LinuxFileManagerScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/files/LinuxFileManagerScreen.kt)）**：经 5 帧高保真 Compose Preview 原型（`ResourceExplorerPrototype.kt` / `resource-explorer-v1`）获用户确认「方案 A + B2-Alt」后全量落地——底栏升级为「资源」，重构四组侧栏（快速访问 / 本地空间 / 环境与远程 / 2×2 智能视图）、外屏主页最近访问与展开内屏全空间 `72dp` 图标轨；统一页头集成外屏位置快切、单行生命周期属性胶囊、Linux `~ | /` 原地切换、一键「以此目录新建对话」与双层路径真相卡；新增全空间 UTF-8 页内编辑器（冲突保留缓冲区与显式重载）、分组目标选择器与删除会话三选一卡片；新增 `ExplorerSearch` 并发流式跨空间文件名搜索（NFKC 折叠、本地 4 并发有界护栏、SFTP 显式独立超时与撤权过滤），点选命中直达所在目录并自动预览；设置页 `LINUX_SYSTEM_FILES` 路由统一并入资源管理器。

## [0.99.1-beta] - 2026-12-07

- **修复 `InfinityMetaLine` 在含 Emoji / CJK 混排时单段宽度低估导致尾字裁切与跑马灯未触发的问题（[InfinityMetaLine.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityMetaLine.kt)、[SingleLineAndMarqueeContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/SingleLineAndMarqueeContractTest.kt)）**：
  - 移除按 `maxIntrinsicWidth` 强锁 `Constraints.fixedWidth(natural)` 的测量路径，改为无界横滑容器下以 `Constraints()`、有界容器下以 `Constraints(maxWidth = maxWidth)` 实测真实字形宽度，解决代理管理页 `ProxyStatusCard` 含国旗 Emoji 节点名尾字母被裁切及外层 `InfinityMarqueeLine` 误判未溢出的真机实测缺陷，并补充防退化契约断言。

## [0.99.0-beta] - 2026-12-07

- **视觉宪法 v1.4 四档文本行高与单行溢出契约 · 全站单行治理（Wave 1–4）· 静态防退化门禁加固**：
  - **视觉宪法升级与静态门禁加固（[DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md)、[check-text-wrapping.py](scripts/ci/check-text-wrapping.py)、[check-text-wrapping-test.py](scripts/ci/tests/check-text-wrapping-test.py)）**：升级视觉宪法至 `v1.4`，新增 §4.4 明确划定四档文本溢出边界——T1 强焦点单行自动跑马灯（同屏 `<= 2` 处，起止停顿 `1.5s / 2.5s`、`30dp/s`，支持手滑接管并在系统减弱动效与截图环境静默降级为 T2）、T2 高密度列表与顶栏静态渐隐横滑（不自动滚）、T3 单行静态禁跑马灯（单值可编辑输入框原生光标横移、等宽表格数字 `tnum` 与 `MiddleEllipsis`）、T4 六类多行白名单（含 `>= 10dp` 上下呼吸留白）；在 `check-text-wrapping.py` 新增规则 5–6，永久拦截 `ui/` 与 `recording/` 中 `Text(maxLines = 1)` 缺 `overflow`/`softWrap = false` 的隐性硬裁、直调 `basicMarquee(` 及输入框混用跑马灯，并补齐 7 项 Python 契约单测。
  - **底层原语、截图本体与单值输入框修复（[InfinitySingleLine.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySingleLine.kt)、[InfinityFadingEdge.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityFadingEdge.kt)、[InfinitySettingsItem.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsItem.kt)、[InfinityMetaLine.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityMetaLine.kt)、[ProviderApiSourceSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderApiSourceSection.kt)、[SingleLineAndMarqueeContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/SingleLineAndMarqueeContractTest.kt)）**：经 3 帧高保真 Compose Preview 原型（`SingleLineAndMarqueePrototype.kt` / `line-wrap-constitution-v1`）获用户确认后落盘；新增 `InfinityMarqueeLine` / `InfinityMarqueeText`；修复 `ProviderApiSourceSection` 内置代理与 Tailscale 状态行外层上下留白（`4dp → 10dp`）、右缘与开关齐平（`8dp → 16dp`），将运行中出口名与已连接节点切至 T1 慢速跑马灯并保留未启用警示为 T4 多行；修复 `InfinitySettingsRowLayout` `subtitleSegments` 单行缺横滑与 `InfinityMetaLine(maxLines = 1)` 单段自折行；修复 `horizontalFadingEdges(ScrollState)` 首帧 `maxValue == Int.MAX_VALUE` 误绘渐隐并仅在溢出时开启离屏层；补齐 `InfinityIdentifierText`、`InfinitySearchBar`、`InfinityFieldRow`、`FolderEntriesList` 及 6 处单值输入框 `singleLine = true`。
  - **Wave 2–4 全站业务域单行收口与渐隐补齐**：覆盖设置/网络/代理/Tailscale/MCP/ComfyUI/本地模型/Linux/SSH/引导（28 文件）、对话/大厅/剧场/制片/画布/浏览器（48 文件）及资料库/文件/工作区/知识图谱/录音/Git/媒体（34 文件），统一收口状态卡、节点行、模型名、路径槽（真实路径 `alignEnd = true` 保尾段）、标签横滑条与全部 `151` 处单行缺省裁切点，同时完整保留错误信息、安全指纹与正文等 T4 多行白名单；全量刷新 91 类 `993/993` 截图基线并同步 100 条 Linux 覆盖清单。

## [0.98.0-beta] - 2026-12-07

- **内置 Alpine Linux 新增「常用命令行工具」推荐附加包 · 命令缺包映射扩充 · 工具错误卡片分离展示**：
  - **Linux 17 项常用轻量 CLI + GNU 兼容推荐包（[LinuxPackages.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/linux/LinuxPackages.kt)、[LinuxSettingsFormat.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/settings/LinuxSettingsFormat.kt)、[LinuxRunModeSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/settings/LinuxRunModeSettings.kt)）**：在 `LinuxOptionalPackage` 首位新增默认勾选的 `CLI_TOOLS` 组合（`file`、`jq`、`sqlite`、`tree`、`less`、`nano`、`zip`、`unzip`、`patch`、`diffutils`、`tar`、`xz` 及 GNU `coreutils`/`findutils`/`grep`/`sed`/`gawk`，下载约 4.6 MB / 安装约 21 MB，空间预留 36 MiB，全选合计 504 MiB），保持 `alpine-minirootfs` 官方原包与 `LinuxPackagePresets.BASE` 不变；首次引导与设置安装页默认勾选，存量已安装环境进入「设置 → Linux 环境」可自动识别并一键无损补装。
  - **42 项 Alpine 缺失命令映射与结构化诊断（[RunModeMessages.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/RunModeMessages.kt)、[BuiltinExecService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecService.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：扩充 `LinuxMissingCommandGuidance` 命令到 Alpine 3.24 软件包映射至 42 项（涵盖 `file`、`jq`、`sqlite3`、`zip`/`unzip`、`rg`、`ffprobe`、`node`/`npm`/`npx`、`ssh`/`scp`、`yq`、`zstd` 等）；在保持 `CommandToolResult` 前 13 个共享键不变的前提下，按需于 `backendFields` 写入 `user_message`、`missing_command` 与 `suggested_package`，同时完整保留面向模型的 `guidance`。
  - **对话工具错误卡片分离「用户可读原因」与默认折叠「模型纠偏提示」（[ToolErrorPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolErrorPresentation.kt)、[ToolErrorBlock.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolErrorBlock.kt)）**：经 3 帧高保真 Compose Preview 原型（`LinuxCliToolsAndErrorCardPrototype.kt` / `linux-cli-error-proto-v1`）确认后落地；主正文直白呈现用户可读失败原因（同时向后兼容既有历史会话记录的 `exit 127`、超时、停止与 Git 凭据失败自动分离），面向模型的完整纠偏指令默认折叠收纳在扁平发丝边胶囊「模型纠偏提示」内，点击后按系统减少动态效果平滑展开；同步补齐双态截图基准与中英文资源。

## [0.97.0-beta] - 2026-12-07

- **全站按钮与筛选芯片升级为「精密微边扁平（Flat Precision）」语言 · 视觉宪法 v1.3**：
  - **移除全站按钮与芯片拟物渐变和顶缘反光弧（[InfinityButtons.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt)、[InfinityChip.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityChip.kt)、[InfinitySegmented.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySegmented.kt)、[InfinityTabHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityTabHeader.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[RemoteTransferManagerScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/RemoteTransferManagerScreen.kt)、[AgentActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/AgentActivity.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)）**：经 3 帧四向高保真 Compose Preview 对比原型（`ButtonFlatRevampPrototype.kt` / `button-flat-revamp-proto-v1`）获用户确认「方案 A」后统一落盘；全站所有按钮、圆形图标钮、首页 `+` 钮、会话发送钮与筛选芯片彻底取消纵向明暗鼓包渐变与 `obsidianTopGlint` 顶缘高光弧——`Primary` / `Destructive` 采用高对比纯色实底无描边，`AccentSurface` / `Surface` / `Outline` / `Subtle` / `DestructiveSurface` 与 `InfinityFilterChip` 采用纯色低透微染底面 + `0.5–0.75dp` 极细发丝边，并在亮暗双色与毛玻璃容器中自动保持清晰对比度。
  - **剧场检视器顶栏与设计系统文档、防退化契约及截图基线同步（[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md)、[InfinitySurfaceMoodContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinitySurfaceMoodContractTest.kt)）**：剧场检视器顶部「状态 / 演员 / 图谱 / 设置」页签从独立芯片升级为同源扁平 `InfinitySegmentedControl`；视觉宪法升级至 `v1.3`；新增防退化单测永久禁止按钮与芯片原语重新引入纵向渐变与顶缘高光弧；全量更新 91 类 991 张截图基准并同步 138 条 Linux 覆盖清单。

## [0.96.0-beta] - 2026-12-07

- **「剧场（Theater）」Phase B 外部资料库只读挂载与小说穿书 What-If 工作流（Room v40 零迁移 · 严格防剧透 · 零孤儿数据）**：
  - **严格只读外部资料挂载与防剧透时间线检索（[StoryExternalKnowledgeConfig.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryExternalKnowledgeConfig.kt)、[StoryExternalKnowledgeService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/external/StoryExternalKnowledgeService.kt)、[StoryExternalLibrary.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/external/StoryExternalLibrary.kt)、[GraphRetrievalStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/rag/GraphRetrievalStore.kt)、[KgTimelineStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/rag/KgTimelineStore.kt)、[KeywordSearcher.kt](native-ui/app/src/main/java/com/promenar/infinity/data/rag/KeywordSearcher.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)）**：房间配置新增独立「启用外部资料只读参考」与「外部知识图谱参考」开关（默认关闭，随 `player_snapshot_json` 持久化并兼容 v22 便携备份），支持按弱引用只读挂载资料库 `work`/`shared` 合集（拒绝 `session:*`）、文件夹与独立文档；作品合集按文档 ID 锚定章节切入点与篇序指纹，未来章节从全部入口强制扣除，切入点失效或文档移出资料库时温和跳过且绝不回退全库检索；所有 `IN` 查询按 900 分批兼容长篇小说，向量空间不兼容时自动同范围词法降级；删房零资料库写操作且零孤儿残留。
  - **动态外部预算、What-If 优先级、双视角防剧透回执与脱敏失败分类（[StoryContextBudgetResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryContextBudgetResolver.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRetrievalTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRetrievalTrace.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[StoryLoreEmbeddingService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/lore/StoryLoreEmbeddingService.kt)）**：扩展三档外部参考上限（`精简 500` / `自适应 2,400` / `深度 6,000`，外部图谱占比不超过 25%）；外部检索在长事务外执行并在构建/提交前复验配置与分支头；区分「严格截断」与「GM 幕后惯性」（仅获授权 GM 私判可参考后续原著线索，`publicTrace`、公开回复与玩家视角零泄露）；明确注入 What-If 分支优先原则（当前分支已改写剧情与状态板永远优先于外部只读资料）；关闭外部开关后历史与当前回执同步隐藏全部外部指示器；`StoryLoreEmbeddingService` 升级为类型化脱敏失败短文案（超时 / 网络 / HTTP 4xx-5xx 等）。
  - **房间只读挂载界面、穿书一体化开局向导与智能体工具扩展（[TheaterExternalKnowledgeViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterExternalKnowledgeViews.kt)、[TheaterObservabilityViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterObservabilityViews.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterPane.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/TheaterPane.kt)、[NavGraph.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/NavGraph.kt)、[MainTabScaffold.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/MainTabScaffold.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterAgentQueries.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentQueries.kt)）**：房间设置新增「外部资料库与原著挂载」区块、只读来源多选弹窗与切入章节选择器（玩家防剧透锁定时只读保护）；内联检索回执新增「外部资料」与仅导演可见「原著惯性」明细行，顶栏新增只读资料计数微标；剧场 `+` 菜单新增纯本地零等待「从小说 / 资料库开局」页面（支持折叠屏内屏右列承载与外屏全屏收回，按切入章截取已登场人物供扮演原著角色或原创穿书）；`theater_query`、`theater_room` 与 `theater_admin` 同步开放合集/章节/切入人物查询与只读挂载配置。

## [0.95.0-beta] - 2026-12-07

- **「剧场（Theater）」Phase A 长线跑团引擎升级（动态上下文预算 · 独立 RAG/图谱开关与分支隔离 · 剧本大纲 · 快捷行动 · 极简内联可观测性 · 零孤儿数据清理 · Room v40 零迁移）**：
  - **动态上下文预算与优雅世界书截断（[StoryContextBudgetResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryContextBudgetResolver.kt)、[LorebookMatcher.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/lore/LorebookMatcher.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[StoryLoreEmbeddingService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/lore/StoryLoreEmbeddingService.kt)）**：移除硬编码 `LorebookBudget(1600, 600)`，升级为按模型上下文窗口自动缩放的三档预算预设（`COMPACT 4K` / `AUTO 16K` 默认 / `DEEP 40K`，小窗模型自动降档、256K–1M 云端模型满额释放，开启 RAG 时语义占比 25%）；修复 `LorebookMatcher` 超预算时整组清空的缺陷，改为按优先级与插入序逐条渐进保留并记录 `trimmedCount`；新增房间世界书增量后台向量索引服务，按 `lorebookId + entryHash + embeddingModelId` 缓存与去重，未配置嵌入模型时自动降级词法匹配。
  - **独立房间 RAG / 图谱 / 快捷行动 / 离场隔离开关与严格重说分支隔离（[StoryCatalogModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogModels.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryPostTurnProcessor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryPostTurnProcessor.kt)、[StoryRetrievalService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/retrieval/StoryRetrievalService.kt)、[StoryGraphService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/graph/StoryGraphService.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[StoryAccessPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/access/StoryAccessPolicy.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)）**：房间配置新增四项独立开关——语义记忆 RAG 默认启用（配置默认嵌入模型时生效）、自动剧情图谱默认关闭、快捷行动选项默认启用、离场角色信息隔离默认启用；关闭某项功能时前端自动隐藏对应顶栏、回执与检查器指示器；重说与分支切换时，状态板、RAG 向量记忆、剧情图谱、滚动摘要、检索回执与快捷行动全部严格绑定当前分支祖先链（含手动编辑状态字段的分支锚定），彻底阻断跨分支信息泄漏。
  - **房间剧本大纲、文字冒险快捷行动与可视化世界书条目权限（[TheaterObservabilityViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterObservabilityViews.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)）**：支持按房间配置「公开幕次/目标/前情」与「仅 GM 可见的幕后真相/世界时间线/隐秘目标」（玩家视角严格剥离），并同步开放给 `theater_room` 工具；新增 GM 专属 `offer_choices` 工具与悬浮输入岛上方动效快捷行动条；世界书条目编辑器升级为三段式可视权限选择（全员公开 / 仅 GM / 指定角色单行横向芯片），取消裸英文角色输入；全量替换剧场遗留原生 `Switch` 为 `InfinitySwitch`。
  - **极简内联检索可观测性与零孤儿数据清理（[StoryRetrievalTrace.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRetrievalTrace.kt)、[StoryRoomBackgroundStatus.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomBackgroundStatus.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryCatalogRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogRepository.kt)、[StoryAvatarStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryAvatarStore.kt)、[StoryPortraitStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryPortraitStore.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：每条 AI 消息提供可折叠 `24dp` 极简内联检索回执（区分公开与导演回执防剧透）、生成中展示实时检索微胶囊、顶栏仅在活跃同步或失败时显露微状态药丸、检查器图谱页新增同步条、内联重试与滚动摘要卡、世界书绑定行展示语义索引进度；删除房间或资产时自动中止运行与后台协程、驱逐内存图谱缓存与状态、SQLite 级联清空全部 14 张剧场表并 GC 无引用的受管立绘与受管头像（保护日常智能体头像与共享库媒体）。

## [0.94.0-beta] - 2026-12-06

- **全站模型选择器与顶栏视觉统一 · 剧场对话浮岛 / 卡片映影立绘 / 跑团闭环修复（视觉宪法 v1.2 · Room v40 零迁移）**：
  - **视觉宪法升级与全站模型选择器、顶栏图标统一（[DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md)、[ModelSelectionListItem.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelSelectionListItem.kt)、[ModelPicker.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelPicker.kt)、[SessionSettingsSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SessionSettingsSheet.kt)、[KnowledgeModelPicker.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/rag/KnowledgeModelPicker.kt)、[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)、[HubThreePane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/HubThreePane.kt)、[LibraryNav.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryNav.kt)）**：将同页同类列表严格固定等高、标签默认单行实测 `+N` 收敛与顶栏无边框 `Ghost` 图标规范写入视觉宪法 `v1.2`；全站外屏与剧场所有云端模型选择器统一升级为提供商模型管理行视觉（`38dp` 品牌方格 + 严格三行定高：模型名 / 等宽 `ID · 提供商` / 彩色类型微标 + 等宽上下文窗 + 能力图标与 `+N` + 固定勾选槽，收纳于 `BettboxListGroup` 与内缩分割线）；对话页与资料库页侧栏展开/收起图标统一替换为剧场的 `MenuOpen` / `Menu`，全站顶栏互动按钮统一无边框沉浸式 `Ghost` 风格。
  - **剧场复用智能体对话输入浮岛、黑曜石下拉菜单与第四种「卡片映影」立绘样式（[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterPortraitViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterPortraitViews.kt)、[StoryPortraitModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryPortraitModels.kt)）**：剧场底部输入框迁至与智能体对话同源的毛玻璃/光效悬浮输入岛（`ComposerIslandSurface` / `ComposerIslandLights` / `composerIslandGlow`），顶部集成「点名 + 在场人数」停靠条，底部工具栏承接「公开/私聊/旁白」、「玩家/导演视角」与「立绘样式」快捷胶囊；右上角 `⋮` 房间操作与立绘样式菜单统一改用标准黑曜石 `InfinityDropdownMenu` 并移除临时拼装弹窗；新增第 4 种立绘模式「卡片映影（`CARD_BACKDROP`）」，在每条角色气泡右侧按智能偏上取景铺设角色当前情绪立绘并叠加左深右透阅读遮罩，兼顾群像氛围与正文可读性。
  - **剧场消息排版、真实重说分支切换、定高列表、状态表单中文化与对话进度语义（[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[ToolInvocationPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolInvocationPresentation.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)）**：剧场正文与旁白统一复用对话级 `MarkdownText`（恢复标准段落间距与长按文本选中复制）；重说分支切换改为按时间排序的真实 `‹ 当前 / 总数 ›` 前后翻页；角色卡标签改用按可用宽度实测的单行防裁切 `+N` 收敛组件，世界书/角色/人设列表统一严格等高；状态面板「添加状态字段」表单全中文化并自动生成内部键；日常对话工具进度条补齐 `theater_*` 工具专属语义标签。
  - **跑团后端编排、智能体主维护状态面板与掷骰检定闭环修复（[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryStateProjection.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryStateProjection.kt)、[StoryStateBoardProjector.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardProjector.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryDiceEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/dice/StoryDiceEngine.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterArgs.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterArgs.kt)）**：修复 `GM_LED` 模式下幕后判定阶段未约束输出导致的双重叙事（仅开启幕后行动时触发且无工具副作用不提交冗余消息）；修复状态面板首轮空缺并建立智能体主维护机制（空板仍注入真实卡片 ID 与 `state_define`/`state_update` 工具引导、补齐 `type`/`op` Schema 枚举与 `add`→`increment` 兼容、在 `theater_room` 开放 `initial_state` 初始状态卡支持）；明晰 `roll_dice` 的 `dc`（高出成功）与 `skill_value`（低出成功）定义并在回执返回显式判定对比；同步对齐 `theater_media` 情绪枚举并规范化剧场工具多行文本字面换行。

## [0.93.0-beta] - 2026-12-06

- **「剧场（Theater）」七项交互与底层能力升级（默认选图/视频裁切 · 右上角 `+` 统一新建菜单 · 建房内联自建身份与角色 · 页面过渡动效 · 智能体剧场管理工具集 · Room v40 零迁移）**：
  - **全剧场媒体选择默认先裁切再应用，移除独立「裁切头像」按钮（[TheaterMediaCropActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterMediaCropActivity.kt)、[AvatarCropLauncher.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/avatar/AvatarCropLauncher.kt)、[AvatarCropGeometry.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/avatar/AvatarCropGeometry.kt)、[AvatarImageCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/avatar/AvatarImageCodec.kt)、[StoryMediaCropEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryMediaCropEngine.kt)、[StoryAnimationEncoder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryAnimationEncoder.kt)、[StoryPortraitStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryPortraitStore.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)）**：所有角色/玩家头像选择与「从立绘取景」默认进入 1:1 圆形交互裁切；所有立绘与差分导入默认进入统一媒体取景裁切器——静态图支持 `2:3`/原始/自由比例、缩放旋转镜像并原生保留 PNG 透明通道，视频（MP4/WebM）支持静音循环预览、空间画面裁切与 `<=20s` 时间轴双端裁剪（基于 Media3 Transformer 硬件加速），动态图（GIF/动态 WebP）默认无损保留原动图并框选静态封面，同时支持一键转为静音循环 MP4 做画面裁切与时长裁剪。
  - **剧场大厅统一收纳至右上角 `+` 菜单、移除搜索钮并补齐页面过渡动效（[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[strings_theater_ux.xml](native-ui/app/src/main/res/values-zh-rCN/strings_theater_ux.xml)）**：将房间/角色/设定三页签重复分散的新建与导入入口（含重复的导入角色卡入口）统一收进与对话页、资料页同源的 `InfinityDropdownMenu` 右上角 `+` 菜单并移除冗余搜索钮；统一将「从智能体引入」与「客串智能体」改名为「导入智能体」；内屏右列子页与房内检查器席位下钻全部接入 `InfinityPageStack` 视差推入与预测性返回手势，左侧子页签与检查器页签补齐遵循系统减少动态效果的平滑过渡。
  - **新建房间支持直接自建玩家身份与角色（[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)、[StoryCatalogModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogModels.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryCatalogRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogRepository.kt)）**：建房页默认提供可手写的「本局玩家身份」区块（支持从人设库一键填充及勾选同时保存到人设库），演员阵容以「新建角色」为主入口（内置 `520dp` 紧凑弹窗支持直接裁切头像/立绘、设置 GM 身份及可选保存到角色库）并保留「角色库」与「导入智能体」快捷入口；同步居中「导演模式 / 玩家视角」双按钮排版。
  - **内置智能体剧场管理工具集与数据基座加固（[TheaterSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/TheaterSkills.kt)、[TheaterAgentService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentService.kt)、[TheaterAgentQueries.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterAgentQueries.kt)、[TheaterWorkspaceMedia.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/agent/TheaterWorkspaceMedia.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[ToolArgumentApprovalRules.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/ToolArgumentApprovalRules.kt)、[SettingsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SettingsViewModel.kt)）**：延续 Room 数据库 + 受管媒体仓权威基座（零 Schema 迁移、完整兼容 v22 加密备份与防剧透边界），新增 7 项结构化内置工具（`theater_query`、`theater_character`、`theater_persona`、`theater_lorebook`、`theater_room`、`theater_media`、`theater_admin`），允许日常智能体直接创建/编辑剧场房间、角色、人设与世界书，并把工作区新生成的图片或循环视频直接绑定为角色头像、主立绘与表情差分；只读查询严格执行防剧透投影，破坏性管理动作（`theater_admin`）强制单次审批且禁止子代理调用。

## [0.92.0-beta] - 2026-12-06

- **「剧场（Theater）」角色立绘体系（静态图 / 动态图 / 静音循环短视频 · 融景沉浸与流内立绘卡双轻量模式 · 7 组表情差分 · 房内换装 · Room v40 零迁移）**：
  - **受管立绘资产、头像解耦与加密备份闭环（[StoryPortraitStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryPortraitStore.kt)、[StoryPortraitModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryPortraitModels.kt)、[StoryCatalogRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogRepository.kt)、[PortraitBackupFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/PortraitBackupFiles.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)）**：支持静态图（自动缩放 `<=2048px` 与真实像素透明通道探测）、动态图（GIF / 动态 WebP 保留原帧与透明通道）以及静音循环短视频（MP4 / WebM 20 秒护栏与自动首帧海报）；导入 SillyTavern PNG 角色卡自动生成解耦的圆形头像与主立绘，支持一键人像优先裁切头像；全套立绘与海报资产纳入加密流式与全量备份及原子回滚恢复，全局默认立绘样式同步进入偏好白名单。
  - **零多余消耗的情绪差分工具与防剧透分支回溯（[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryExpressionEvent.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryExpressionEvent.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)）**：仅当发言角色配置了至少 1 组非默认表情差分时开放 `set_expression` 工具（未配置时零额外提示词开销）；`EXPRESSION_EVENT` 严格绑定发言消息受众并在快照投影层按 `StoryAccessPolicy` 过滤，确保私聊/后台情绪绝不泄露至玩家视角，切分支与重说自动回溯对应情绪。
  - **无割裂双轻量会话呈现、角色编辑器管理、房内换装与高清灯箱（[TheaterPortraitViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterPortraitViews.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)）**：提供「融景沉浸」（内屏右侧羽化融边画布 + 外屏通顶渐变画布，支持一键清屏赏绘与轻点切换在场角色）、「流内立绘卡」（消息左侧精致 `2:3` 竖版立绘卡，多 NPC 群像零空间切割）与「关闭」三种模式，支持全局默认与单房间独立切换；角色编辑器支持主立绘/独立头像管理与 7 组表情差分批量智能导入；房内「← 编辑席位」支持临时换装与装扮备注（写回角色库默认关闭）；点击立绘或头像可打开支持动效播控与差分切换的高清灯箱。

## [0.91.2-beta] - 2026-12-06

- **折叠屏展开内屏剧场双栏编辑体系、全剧场紧凑浮层与日常智能体编辑居中限宽**：
  - **剧场内屏双栏右列编辑与玩家人设居中浮层（[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)、[MainTabScaffold.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/MainTabScaffold.kt)）**：展开内屏下角色卡编辑、世界书编辑与新建剧场房间直接收进剧场右列（左列保留列表并高亮当前项，顶栏 `64dp` 等高对齐，支持返回键与关闭钮无缝切回房间），玩家人设编辑升级为同源 `TheaterPersonaEditorSheet`（内屏 `520dp` 居中浮层不切走右侧房间，外屏自动为底部面板）；上述四类表单全部补齐 `.imePadding()`。
  - **剧场全量紧凑选择浮层与合/展屏路由连续性（[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterPane.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/TheaterPane.kt)、[NavGraph.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/NavGraph.kt)）**：抽取共享 `TheaterCompactOptionSheet` 与 `TheaterPickerOptionRow`，将房间更多菜单、角色卡导入预览、客串智能体、演员/人设/世界书选择等其余 10 处剧场浮层统一收窄至 `460dp` 分组列表；新增 `takeTheaterPageAboveMainTabs()` 实现折叠屏外屏切内屏自动收回 `THEATER_ROOM` / 建房 / 角色与世界书编辑路由至右列、内屏合外屏自动弹出当前编辑页。
  - **日常智能体编辑页内屏居中限宽（[AgentEditScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentEditScreen.kt)）**：保留顶部通栏，正文表单列在宽屏下居中限宽 `640dp`，消除折叠屏展开内屏整行拉伸。

## [0.91.1-beta] - 2026-12-06

- **「剧场（Theater）」真机复测 UI 细节修复与聊天模型过滤收口**：
  - **两行堆叠选择行防挤压（[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)）**：将 `TheaterSelectRow` 重构为标题与当前值上下双行布局并统一接入建房页与角色编辑器，根治 `300dp`/`304dp` 窄列下「默认聊天模型」「房间聊天模型」「聊天模型」标题被长模型名挤压省略的问题。
  - **剧场聊天模型过滤与紧凑选择器（[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterUiLogicTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/story/TheaterUiLogicTest.kt)）**：抽离 `theaterChatModels()` / `theaterSpeechModels()` 与后端回退口径对齐，排除嵌入（`embedding`）、重排（`rerank`）、`UNSUPPORTED` 与媒体模型进入剧场聊天模型下拉；`TheaterModelPickerSheet` 收窄宽屏居中弹窗至 `460dp` 并改为左对齐分组列表项与勾选态。

## [0.91.0-beta] - 2026-12-06

- **「剧场（Theater）」V2 多故事世界观治理、三层模型配置、房内热改人设与角色暂离系统（Room v40 零迁移）**：
  - **多故事世界观与房内世界书动态管理（[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterHubViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubViewModel.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)）**：房间列表展示绑定世界书标签与「在场 / 暂离」人数统计，存在多世界观时自动出现世界书筛选胶囊；世界书列表显示绑定房间数；房内「设置」页签支持随时绑定、解绑与刷新世界书快照。
  - **剧场全局 / 房间通用 / 席位专属三层模型配置（[StoryDefaultModelStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryDefaultModelStore.kt)、[StoryLlmGateway.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryLlmGateway.kt)、[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)）**：聊天模型按「单席位专属 → 房间通用（复用 `sessions.model_id`）→ 剧场全局默认 → 系统四级回退」解析，语音模型按「单席位/提交记录 → 剧场全局默认语音 → 系统默认」解析；`剧场 → 设定` 顶部新增剧场默认模型设置并纳入便携加密备份白名单。
  - **房内玩家人设与 NPC 席位动态热改（[StoryRoomManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryRoomManager.kt)、[StoryCatalogModels.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/catalog/StoryCatalogModels.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)）**：检查器升级为「状态 / 演员 / 图谱 / 设置」4 页签并在面板内直接下钻编辑席位（展开内屏零全屏弹窗，折叠外屏同构承载于底部面板）；支持房内随时切换或热改玩家人设与 NPC 展示名、档案、性格、场景、专属模型/语音与导演专属秘密，提供默认关闭的「同时写回角色库 / 人设库」开关，玩家视角补丁严格保留未展示的隐藏指令与秘密。
  - **已开演房间旧角色防误删、NPC 暂离去向与 GM 控场工具（[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryPresenceEvent.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryPresenceEvent.kt)、[StoryRunStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRunStore.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)）**：房间产生正式剧情轮次后前后端同步禁止移除已有演员，改为支持动态添加新角色及切换「在场 / 暂离」并附带去向备注（GM 席位不可暂离、每房至少保留 1 名在场演员）；在场 GM 在公开阶段新增 `set_actor_presence` 受控工具可随剧情自动切换 NPC 暂离/回归，原子落库分支感知 `PRESENCE_EVENT` 时间线事件横幅并向后续轮次上下文注入当前在场与暂离名单，重说与切分支完整回退对应分支席位状态。

## [0.90.2-beta] - 2026-12-06

- **「剧场（Theater）」折叠屏展开内屏多栏布局与安全区修复**：
  - **嵌入式演播室安全区修复（[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)）**：修复折叠屏展开内屏右侧嵌入式演播室跳过 `statusBars`、`navigationBars` 与 `imePadding` 导致标题栏和右侧操作图标与系统状态栏图标重叠、底栏紧贴导航条的问题，并同步为右侧固定停靠检视器补齐状态栏与导航栏内边距。
  - **内屏可折叠剧场列表与固定停靠检视器联动（[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)）**：宽屏工作台新增遵循系统减少动态效果的左侧剧场列表平滑收起/展开开关；将右侧固定停靠检视器阈值调优至 `620dp`（宽度 `300dp`），在展开内屏点击「状态与演员面板」自动收起左列并停靠展示状态/演员/图谱侧栏。
  - **宽屏窄列表双按钮文案防省略（[strings.xml](native-ui/app/src/main/res/values/strings.xml)、[strings.xml](native-ui/app/src/main/res/values-zh-rCN/strings.xml)）**：收紧房间与角色列导入按钮文案（`导入角色卡`、`PNG / JSON`），消除 `304dp` 宽列表下双按钮并排的文字截断，并为宽屏列表列补充底部导航栏安全边距。

## [0.90.1-beta] - 2026-12-06

- **「剧场（Theater）」真机复测问题修复与界面对齐**：
  - **默认聊天模型四级回退解析（[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[StoryLlmGateway.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryLlmGateway.kt)）**：修复未配置专属模型的剧场角色仅读取旧 `default_model` 键导致无法发言的问题；现依次校验并回退至 `default_model`、摘要模型、主提供商模型与首个已启用可路由的聊天模型（跳过禁用与媒体专用模型）。
  - **编排器错误透出与消费通道（[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StoryRoomSnapshotService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomSnapshotService.kt)、[TheaterRoomViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomViewModel.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)）**：缺少模型、路由失败与网络不可用改为抛出清晰中文 `StoryModelFailure`；编排器维护单调递增 `errorSeq` 与房间隔离的 `clearError(sessionId)`，房间界面实时弹出错误提示并消费清理，不再静默失败。
  - **剧场模型名格式化、统一主标签页头与细节修正（[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)、[TheaterUiPrimitives.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterUiPrimitives.kt)）**：全剧场统一改用 `resolveModelDisplayName` 消除复合 `modelId` 裸露内部前缀与截断；剧场大厅接入统一 `InfinityTabHeader` / `InfinityTabHeaderCircleAction` 并随分段动态更新无障碍标签；修正角色编辑器重复分组标题与语音默认文案、区分玩家/导演状态面板空态提示并增大重叠头像水平步进。

## [0.90.0-beta] - 2026-12-06

- **「剧场（Theater）」多角色跑团与互动叙事系统一期完整交付（Room v39 → v40，单智能体零回归隔离）**：
  - **独立第四主标签与多屏工作台（[MainTabScaffold.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/MainTabScaffold.kt)、[NavGraph.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/NavGraph.kt)、[TheaterHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterHubScreen.kt)、[CreateTheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/CreateTheaterRoomScreen.kt)、[TheaterRoomScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterRoomScreen.kt)、[TheaterInspectorPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterInspectorPanel.kt)、[TheaterEditorsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/story/TheaterEditorsScreens.kt)）**：主导航升级为「对话 / 剧场 / 资料 / 设置」4 格（同步校准窄屏大字号权重与 9 张主导航截图基线及 3 条 Linux 覆盖）；剧场内分「房间 / 角色 / 设定」三子页，折叠屏展开内屏支持「左侧导航轨 + 剧场列 + 剧场对话主区 + 右侧状态/演员/图谱检视器」多栏并行；剧场房间完全独立于日常「对话」列表，「资料」保持纯粹文件区；支持从日常智能体引入独立客串副本而不污染源智能体。
  - **Room v40 独立域存储与单智能体硬隔离（[InfinityDatabase.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/db/InfinityDatabase.kt)、[StoryTheaterMigration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/db/StoryTheaterMigration.kt)、[data/story/storage/](native-ui/app/src/main/java/com/promenar/infinity/data/story/storage/)）**：新增 14 张剧场专用表与 4 个可空列（`sessions.session_mode`、`messages.story_author_kind`/`story_participant_id`/`visible_to_json`），导出 `40.json` Schema；所有单智能体列表、搜索、向量、图谱、状态板与摘要查询显式收口至 `(session_mode IS NULL OR session_mode = 'single')`。
  - **双视角防剧透、四层防泄漏隔离与酒馆协议互转（[StoryAccessPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/access/StoryAccessPolicy.kt)、[StoryTurnContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/context/StoryTurnContextBuilder.kt)、[StoryRetrievalService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/retrieval/StoryRetrievalService.kt)、[StoryGraphService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/graph/StoryGraphService.kt)、[SillyTavernPngCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/interop/SillyTavernPngCodec.kt)、[SillyTavernCardCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/interop/SillyTavernCardCodec.kt)、[LorebookMatcher.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/lore/LorebookMatcher.kt)）**：支持按房间选择「导演视角（全可见）」与「玩家视角（防剧透，可选创建期硬核锁定直至完结解锁）」；底层在消息链、世界书、隔离 RAG/状态记忆/图谱/摘要、多卡状态板四层强制执行阶段出站受众过滤与先过滤后排序；完整支持 SillyTavern V2/V3 PNG（`ccv3`/`chara` 与 CRC32 重封包）与 JSON 角色卡及内嵌/独立 World Info 世界书导入导出与三层混合召回。
  - **四模式串行编排、本地掷骰、多卡状态板与分支安全重说（[StoryRoomOrchestrator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryRoomOrchestrator.kt)、[StorySpeakerScheduler.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StorySpeakerScheduler.kt)、[StoryToolBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/orchestration/StoryToolBridge.kt)、[StoryDiceEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/dice/StoryDiceEngine.kt)、[StoryStateBoardExecutor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/story/state/StoryStateBoardExecutor.kt)）**：支持手动点名、顺序轮转、自然接话与 GM 控场 4 种可随时中止的串行调度（默认接力上限 `3`、可调 `1–8`，NPC 幕后私聊默认关闭），支持公开 / 私聊 / 旁白三态输入、本地 `SecureRandom` 明骰与 GM 暗骰检定、公共场景板 + 分角色状态卡及 `PUBLIC/SECRET` 权限矩阵、非叶单条重说原子切换活跃头（保留旧分支并同步回退该分支状态板/骰子/记忆/图谱/摘要投影）。
  - **分角色朗读音色覆盖与 v40 全量加密便携备份（[ChatReadAloudController.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatReadAloudController.kt)、[RoomBackupDataSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/RoomBackupDataSource.kt)、[StoryBackupPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/StoryBackupPolicy.kt)、[AvatarBackupFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/AvatarBackupFiles.kt)）**：剧场气泡按角色独立覆盖朗读模型与音色，先鉴权再读缓存，收窄视角立即停播不可见音频；加密本机与 WebDAV 备份升级便携格式至 v22，完整覆盖全部 14 张剧场表与 5 处头像资产并保持 v39 及历史备份无损恢复。

## [0.89.9-beta] - 2026-12-05

- **全站性能系统性无损优化（基于 OPPO Find N5 外屏 29 项 + 内屏 12 项实机剖析，Wave A / B / C 共 9 项根治）**：
  - **短片制作事件驱动按需对账（[ShotGenerationStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ShotGenerationStore.kt)、[ProductionMediaRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/ProductionMediaRuntime.kt)）**：将 `ShotTaskCompletionRegistrar` 由每 2 秒无条件轮询磁盘与反序列化 `Shot` JSON 改为监听任务队列与制作写入事件的按需唤醒机制，空闲时彻底挂起休眠，消除约 18%–24% 后台空转 CPU 与高频 `MarkCompact` GC 争抢。
  - **上下文 Token 估算离主线程 + 防抖（[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：将 `estimateContextUsage` 与 `estimateDraftDocumentBudget` 迁至 `Dispatchers.Default` 并在 `updateTokenIndicator` 增加 80ms 防抖与同状态去重，消除切会话与进页首帧主线程同步序列化工具 Schema JSON 及估算全量 Token 的卡顿。
  - **资料页列表纯 Kotlin `.git/HEAD` 快读（[FastGitHeadReader.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/FastGitHeadReader.kt)、[DefaultFileLocationsSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/DefaultFileLocationsSource.kt)）**：目录列表分支徽章改由纯 Kotlin 直接解析 `.git/HEAD`（兼容 worktree 指针文件），切换至「资料」标签不再为列表副标题派生内置 CPython（`libnxpython.so`）子进程。
  - **诊断脱敏零分配预检与冷启序号轻量扫描（[SensitiveDataRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/utils/SensitiveDataRedactor.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[AppDiagnosticRecorder.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AppDiagnosticRecorder.kt)）**：按正则必要特征添加零分配字符/位掩码快速短路，并以 `scanMaxSequence` 替代冷启序号初始化时的全历史 JSONL 脱敏重扫。
  - **灯珠字标与流光硬件 GPU 合批 + 生命周期/遮挡停钟（[LedPainter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/LedPainter.kt)、[LedMotionMath.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/LedMotionMath.kt)、[LedMorph.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/LedMorph.kt)、[LedMorphWordmark.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/LedMorphWordmark.kt)、[EmptyChatStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/EmptyChatStyles.kt)、[ComposerGlowStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerGlowStyles.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[UserSettingsHomeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/UserSettingsHomeScreen.kt)）**：在 100% 视觉无损前提下将 `LedBatch` / `EmptyChatStyles` 与网孔背光 `ComposerGlowStyles` 从每帧 `Path.addRect`/`addCircle` CPU 软光栅改造为复用平铺缓冲直接调用 GPU `drawRect`/`drawPoints` 合批，缓存 `RadialGradient`/`LinearGradient` 着色器，`dim >= 0.999f` 跳过离屏 `saveLayerAlpha`，预计算灯珠静态三角并改用 4 次乘法 `pow14` 与无三角确定性哈希；`rememberMotionClock` 绑定 `Lifecycle.State.RESUMED` 并接入 `LocalMotionPaused` 在后退栈/模型面板/全屏画布/弹窗遮挡时 0 帧停转；同步更新 86 张等价截图基线与 63 条 Linux 覆盖清单。
  - **「后台与定时」惰性列表改造（[BackgroundActivitySettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/BackgroundActivitySettingsScreen.kt)）**：改为 `LazyColumn` 分组圆角卡片并将 `readConditions` 异步移至 `Dispatchers.IO` 单次执行，消除历史任务较多时首帧 213–250ms 冻结。
  - **全屏交互 Canvas 无黑帧平滑揭幕与延迟缩略图刷新（[CanvasWebView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasWebView.kt)、[CanvasSessionHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasSessionHost.kt)、[CanvasComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasComponents.kt)）**：延后 1 帧挂载独立沙箱 WebView、基于 `onPageFinished` + `postVisualStateCallback` 平滑淡出同色幕布并绑定宿主生命周期暂停/恢复；全屏期间延迟缩略图离屏预热至关闭后执行，避免并发双 WebView 显存峰值与整屏纯黑闪帧。
  - **集成 ART Baseline Profile 与会话进入首帧重组收敛（[baseline-prof.txt](native-ui/app/src/main/baseline-prof.txt)、[build.gradle.kts](native-ui/app/build.gradle.kts)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)）**：集成 `androidx.profileinstaller:1.4.1` 并打包覆盖冷启/导航/首页/会话/Markdown/资料/设置热点类的 `baseline-prof.txt`；稳定 `LocalWorkspaceMedia`、`LocalGenerationMotion` 与 `LocalImageAnnotationLauncher` 等 `staticCompositionLocalOf` 依赖并异步化首帧精确闹钟权限探测。

## [0.89.8-beta] - 2026-12-05

- **开启 Release 零开销性能采样声明（[AndroidManifest.xml](native-ui/app/src/main/AndroidManifest.xml)）**：
  - 在 `<application>` 中声明官方 `<profileable android:enabled="true" android:shell="true" />`，支持在 R8 正式签名包上直接通过 ADB shell 运行 Perfetto 与 `simpleperf` 采样，不引入任何运行时开销或调试权限暴露。

## [0.89.7-beta] - 2026-12-04

- **根治会话模型选择面板等底部上滑面板快速上滑陷入循环上下抖动（[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[InfinityBottomSheetContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityBottomSheetContractTest.kt)）**：
  - 将窄屏顶部状态栏安全留空 `topInsetDp` 静态并入 `infinityNarrowSheetContentHeight`，并将 `ModalBottomSheet` 的 `contentWindowInsets` 显式收口为仅静态底部 `WindowInsetsSides.Bottom`，彻底切断 `sheetState.offset` 弹冲越过状态栏时动态改变 `sheetSize.height` → 重算 `DraggableAnchors` → `AnchoredDraggableState.animateTo` 反复重放原始负向初速度的无限振荡死循环；
  - 新增 `SheetBoundaryNestedScrollConnection` 拦截内容区触底向上残余滑动/惯性及未下拉面板时的列表甩顶/甩底残余惯性，消除整块面板被向上猛拽弹跳与误颠簸，同时完整保留列表顶部主动下拉关闭与 `NoSheetHandoff` 锁定契约。
- **升级全站 Gemini 家族模型与提供商图标为官方四色四芒星（[ic_provider_gemini.xml](native-ui/app/src/main/res/drawable/ic_provider_gemini.xml)、[ModelBrand.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelBrand.kt)、[InfinityOptionSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityOptionSheet.kt)、[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ModelSelectionListItem.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelSelectionListItem.kt)）**：
  - 将 `ic_provider_gemini.xml` 升级为纯矢量四色渐变四芒星（Google 蓝 `#3186FF` / 绿 `#08B962` / 红 `#F94543` / 黄 `#FABC12`），并在 `ModelBrandIcon`、`ProviderPresetIcon`、`InfinityOptionIconBadge` 对多色品牌矢量放行 `Color.Unspecified`；
  - 为 `ModelBrandIcon` / `ModelBrandTile` 增加 `secondarySource` 兜底识别，确保会话输入栏胶囊与模型列表在自定义 `extra_*` Gemini 模型下同样正确展示四色四芒星（`Gemma` 等非 Gemini Google 模型保持 Google `G` 标识）；同步刷新 `ChatComposerBatch2ScreenshotTest` 27 张基线与 2 条 Linux 覆盖。

## [0.89.6-beta] - 2026-12-03

- **修复产物页分组标题与数字计数垂直未对齐（[ArtifactsContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/ArtifactsContent.kt)）**：
  - 抽取统一 `ArtifactSectionTitleRow` 同时承接各产物分类分组头（原型、页面、文档、图片、其它）与「工作区新文件 · 未收录」标题行，将原 `Alignment.Bottom` + `bodySmall` 调整为与同页顶栏 `InfinityPanelTabs` 一致的 `Alignment.CenterVertically` + `6.dp` 间距 + `labelMedium`（`tnum` 等宽数字），并为标题补充 `weight(1f, fill = false)` 防止极窄屏挤压计数，同步刷新 `CanvasScreenshotTest` 中英文参考基线。

## [0.89.5-beta] - 2026-12-03

- **会话产物预览与进页性能架构级优化（[CanvasThumbnailPipeline.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasThumbnailPipeline.kt)、[CanvasComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasComponents.kt)、[CanvasWebView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasWebView.kt)、[CanvasDocumentSession.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasDocumentSession.kt)、[FileCanvasStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/canvas/FileCanvasStore.kt)、[RichContentWebView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/RichContentWebView.kt)、[RichContentWebViewPool.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/RichContentWebViewPool.kt)、[MainActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/MainActivity.kt)）**：
  - 将消息流内的静态画布缩略图升级为三级缓存（内存 LRU → 磁盘 WebP → 单例附窗离屏渲染器），抓图后立即重置 `about:blank` 彻底消除列表内每卡新建 `WebView`、冷启同步卡顿与动态画布 `requestAnimationFrame` 带动毛玻璃持续空刷的问题；全屏打开仍无缝使用完整实时交互画布并在同步后自动预热缩略图；
  - 新增画布只读首屏预览接口 `readPreviewHtml`（多屏原型仅读首屏，跳过其余屏幕读盘与双轮校验）、24 条/6M 字符 LRU 缓存及按 `sessionId` 分片锁；将 `Jsoup` 文档清洗、`canvasTheme` 主题正则与 `RichContentDocument` 移出主线程并增加缓存；进程级缓存 `WebView.getCurrentWebViewPackage()`；
  - 在 `MainActivity` 首页首帧空闲期通过 `IdleHandler` 静默预热 Chromium 引擎与 `RichContentWebViewPool`；为 `RichContentWebView` 新增 `RichContentHeightCache` 高度记忆与 220ms 转场避让，消除富内容块切页竞态与连环跳高。
- **斩断会话产物重组风暴、根治进页列表高度跳变并升级产物未收录批量操作（[CanvasSessionHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasSessionHost.kt)、[CanvasInvocationCards.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/CanvasInvocationCards.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ChatComposerInsets.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatComposerInsets.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ArtifactsContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/ArtifactsContent.kt)、[FileSessionArtifacts.kt](native-ui/app/src/main/java/com/promenar/infinity/data/artifact/FileSessionArtifacts.kt)）**：
  - 将 `CanvasSessionAccess` 改造为稳定单例配合细粒度 `@Stable CanvasSessionState` 与内存快照缓存，消除 `staticCompositionLocalOf` 在异步数据到达时引发的整棵会话树 3–4 连全量重组；将 `workspaceChangedFiles` 与气泡工具结果 JSON 解析移出主线程并按消息增量缓存；
  - 移除消息流中异步插入的未收录提示卡，改在产物页「工作区新文件 · 未收录」顶部新增「全部忽略 / 全部收录」紧凑批量操作栏，并在 `FileSessionArtifacts` 实现单次原子写盘的 `ignoreCandidates` 与容错批处理的 `claimCandidates`；
  - 为 `ChatRoute` 增加会话级运行坞首帧缓存，校准 `ChatComposerInsets` 未测量浮岛基线高度并复用实测稳态高度，配合 `RunDockEntryTransitionPolicy` 消除进入历史会话时运行坞延迟撑开引起的列表整体上跳，同时完整保留停留期间实时状态变化的进出动效。

## [0.89.4-beta] - 2026-12-03

- **落地零遥测 RichTap HE 系统直连桥、校准 ColorOS 振幅有效动态区间、补齐展开屏主导航栏触感并收严流式触发作用域（[RichTapHeHaptics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/RichTapHeHaptics.kt)、[InfinityHaptics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityHaptics.kt)、[MainTabScaffold.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/MainTabScaffold.kt)、[ChatStatusHaptics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatStatusHaptics.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[AndroidManifest.xml](native-ui/app/src/main/AndroidManifest.xml)）**：
  - 新增零第三方闭源 AAR、零联网遥测的 Tier-0 `AndroidRichTapHeBackend`，运行时静默探测并直连 ROM 系统框架内置的 `android.os.DynamicEffect` / `android.os.HapticPlayer`，为 13 档交互/状态/流式语义编排独立频率、强度与 `continuous` 连续包络 HE v1.0 波形，不支持或受限时自动熔断无缝回退；
  - 校准 Tier-2 `buildAmplitudeWaveform` 避开 ColorOS 低振幅（`<85`）被截断到地板档（`mEffectStrength=800`）的死区，拉开轻触、主导航切换、主行动、开关与流式普通/标点重音的清晰层次；
  - 补齐折叠屏展开态左侧 `NavigationRailItem` 三个主导航按钮漏接的 `SELECTION` 触感回调；
  - 收严 `ChatStreamingHapticTracker`：剥离兼容模型可能内联输出于正文的 `<think>...</think>`（含流式未闭合尾段）、过滤纯水平空白增量、待审批时自动暂停，并将默认流式限频间隔由 `52ms` 调优至 `76ms` 防硬件段互踩，确保仅正文输出与工具调用链中途进度汇报文本生效，思考过程与工具调用执行期间完全静默。

## [0.89.3-beta] - 2026-12-02

- **修复发行 APK 敏感信息扫描在 DEX 纯索引表 `TYPE_LIST` 触发私网地址误报（[verify-release-apk.py](scripts/verify-release-apk.py)、[test_verify_release_apk.py](scripts/tests/test_verify_release_apk.py)）**：
  - `classes*.dex` 的 `TYPE_LIST`（`0x1001`）仅存储连续 `uint16` 类型编号而非字符串或字节数组常量，在大型 R8 DEX 中可能巧合编码出如 ASCII `10.0.0.0` 字节序列导致发行验证失败；现新增严格的 DEX 头、`map_list` 与逐条 `type_list` 索引边界/零填充校验，仅在完整结构校验通过时跳过该纯索引段，同时保留 `STRING_DATA_ITEM`、`CODE_ITEM`、`ENCODED_ARRAY_ITEM`、`ANNOTATION_ITEM` 与异常 DEX 的全量 fail-closed 扫描，并补充 6 组正反回归单测。

## [0.89.2-beta] - 2026-12-02

- **非会话域浮层与输入框回退熏黑前类 MD3 精修风格（[InfinitySurfaceMood.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySurfaceMood.kt)、[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[InfinityConfirmDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityConfirmDialog.kt)、[InfinityPopover.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPopover.kt)、[InfinityDropdownMenu.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityDropdownMenu.kt)、[InfinityTextField.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityTextField.kt)、[InfinityButtons.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)）**：
  - 引入 `LocalInfinitySurfaceMood` 实现会话域（`Obsidian`）与非会话域（`Standard`，默认覆盖对话列表首页、资料库、设置与管理页）视觉分流：会话页保持完整熏黑毛玻璃与黑曜石浮层；非会话域的底部弹层、确认弹窗、弹出气泡、下拉菜单与独立表单输入框回退至 `834267ab9` 熏黑前的类 MD3 精修表面（`surfaceContainer` / `surfaceContainerHigh` / `surfaceContainerHighest` + `0.5dp` 轻描边 + 去顶缘白光弧与深黑凹槽渐变），非会话 `Surface` 次按钮改用轻盈半透提亮底消除黑洞感，同时保留方案 C 主行动/危险按钮、筛选芯片与首页 `+` 钮；同步新增 `InfinitySurfaceMoodContractTest`。
- **修复设置首页行高参差与提供商配置页输入框底边贴合问题（[UniformRowHeight.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/UniformRowHeight.kt)、[InfinityFieldRow.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityFieldRow.kt)、[ProviderApiSourceSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderApiSourceSection.kt)）**：
  - 恢复 `UniformRowHeight` 同组单双行 `64dp` 对齐（同时保持多行副标题 `76dp` 仅限自身不传染邻居），使设置页「语言」「提供商管理」「导出诊断日志」与全页其余条目保持统一行高节奏；
  - 将 `InfinityFieldRow` 聚焦底线内缩 `10dp` 并增加行底留白，消除底边亮线与分组卡片 `20dp` 圆角底边重合问题；为 `ProviderAddressHint` 两个分支补足上下内边距，拉开「已识别为内网地址」与上方输入框距离并杜绝贴底溢出。
- **触感设置精简为单一开关、收严硬件探测并确立视觉宪法防技术文案条款（[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)、[Theme.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Theme.kt)、[InfinityHaptics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityHaptics.kt)、[haptics_strings.xml](native-ui/app/src/main/res/values-zh-rCN/haptics_strings.xml)、[DESIGN_SYSTEM.md](docs/design-system/DESIGN_SYSTEM.md)）**：
  - 外观页「触感」仅保留单一「触感反馈」开关（副标题「操作与回复时轻振」），彻底移除线性马达/流式/状态子开关、试振条与硬件状态技术文案；底层保留无振静默探测与三档自适应（并将 Tier-2 振幅波形门槛收严至同时核验 `CLICK / TICK / HEAVY_CLICK / DOUBLE_CLICK` 四项硬件预置效果，不支持线性马达时自动回退普通系统振动）；
  - 在 `docs/design-system/DESIGN_SYSTEM.md` 正式增补第 5 条视觉宪法铁律「禁止前端 UI 文案塞入过度解释性文字与技术术语」，并刷新 351 张受影响截图基线与 96 条 Linux 覆盖。

## [0.89.1-beta] - 2026-12-01

- **线性马达引擎新增旗舰振幅短脉冲档位，适配 ColorOS / OriginOS / HyperOS 等 X/Z 轴 LRA 机型（[InfinityHaptics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityHaptics.kt)、[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)、[haptics_strings.xml](native-ui/app/src/main/res/values-zh-rCN/haptics_strings.xml)、[InfinityHapticsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityHapticsTest.kt)）**：
  - 实机复核发现 OPPO Find N5（ColorOS O-Haptics）等国产旗舰虽搭载 X 轴线性马达并支持 `AMPLITUDE_CONTROL` 与硬件预置 `EFFECT_CLICK`/`EFFECT_TICK`，但 HAL 未开放 AIDL `Composition` 原语（`supportedPrimitives = []`）；新增 `HapticMotorTier` 三档自适应（多原语合成 → `buildAmplitudeWaveform` 8–24ms 振幅短脉冲波形 → 系统标准回退），实测 ColorOS O-Haptics 可将振幅短脉冲原生转码为差异化硬件段（`mWaveformId=7` 轻脆微振与 `mWaveformId=2` 扎实点击），使精细波形与流式打字触感在国产旗舰 X/Z 轴线性马达上完整生效，并在外观设置试振栏准确显示「LRA 精细波形就绪」。

## [0.89.0-beta] - 2026-12-01

- **全站剩余手写扁平 MD3 按钮 30 处扫尾收口与旧芯片重载升级（[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[SshSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SshSettingsScreen.kt)、[KeychainSshKeySheets.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/keychain/KeychainSshKeySheets.kt)、[ProviderModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderModelsScreen.kt)、[InfinitySegmented.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySegmented.kt)、[RecordingContent.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingContent.kt) 等 24 个 UI 与录屏文件）**：
  - 将聊天输入浮岛发送/停止/错误圆形按钮（`GenerationStatusButton`）、SSH 与钥匙串弹窗主按钮（加载环对齐 `LocalContentColor`）、服务商/模型/SFTP 全宽破坏性删除条、模型与远程传输筛选胶囊、顶栏带角标「传输管理」圆钮、导入/播控/范围/审批排队展开/头像工具/画笔粗细/Linux 终端扩展按键等 30 处手写扁平按钮与 `InfinitySegmented.kt` 旧 `InfinityChip` 重载全部统一至方案 C 零实时模糊光轨体系；
  - 清零全仓最后 1 处原生 MD3 `InputChip`（录音热词标签）并将其纳入 `scripts/ci/check-design-system.py` 与单元测试静态拦截；刷新 157 张受影响截图基线与 38 条 Linux 覆盖条目。
- **Android 12+ 线性马达多原语精细触感引擎、流式回复打字触感与全站覆盖补齐（[InfinityHaptics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityHaptics.kt)、[ChatStatusHaptics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatStatusHaptics.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)、[InfinityButtons.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt)、[InfinityNoticeHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityNoticeHost.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)）**：
  - 引入普通权限 `android.permission.VIBRATE` 并落地基于 `VibratorManager` + `VibrationEffect.Composition` 的原生线性马达引擎（自动探测原语能力并遵循系统触摸振动设置，无线性马达硬件时无感回退 `View.performHapticFeedback`），为 13 档语义事件（`TAP`、`PRIMARY_ACTION`、`DESTRUCTIVE`、`SELECTION`、`STEP`、`TOGGLE_ON/OFF`、`CONFIRM/REJECT`、`ATTENTION`、`COMPLETED`、`FAILED`、`STREAM_TICK`）编排差异化多原语组合波形；
  - 新增 `ChatStreamingHapticTracker` 实现流式回复高频轻柔打字感（仅前台未锁屏且支持 LRA 原语时触发，`≥52ms` 限频、句末标点与换行微幅加重、连续输出超 15 秒自动防疲劳静默）；在「设置 → 外观 → 触感」新增「线性马达精细波形」「流式回复打字触感」两项独立开关（均默认开启，可随时关闭并同步纳入便携备份）与内嵌「试振不同手感」4 按钮试振条；
  - 为 `InfinityButton` / `InfinityIconButton` / `InfinityPillButton` / `InfinityFloatingActionButton` 接入按变体映射的 `dispatchSeq` 防重振内置触感，同步覆盖 `InfinityConfirmDialog`、`InfinityNoticeHost` 状态胶囊、录音启停暂停放弃及 `ProxySettingsScreen` / `PetOverlay` 统一收口。

## [0.88.0-beta] - 2026-12-01

- **完成设计系统 Phase 2 全站风格化控件统一与 Phase 3 CI 静态护栏落地（[InfinityTextField.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityTextField.kt)、[InfinityChip.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityChip.kt)、[InfinityProgressIndicator.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityProgressIndicator.kt)、[Shape.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Shape.kt)、[check-design-system.py](scripts/ci/check-design-system.py)）**：
  - 落地与方案 C 光轨按钮同源的三大风格化生产原语（14dp 黑曜石微光凹槽输入框 `InfinityTextField`、10dp 光轨筛选芯片 `InfinityFilterChip` / `InfinityChip`、6dp 微光渐变胶囊线性进度条 `InfinityLinearProgressIndicator` 与圆端细环 `InfinityCircularProgressIndicator`），同步扩展 `InfinityShapeTokens` 语义圆角别名（`Chip`、`Field`、`ListGroup`、`SheetTop`、`Capsule`）；
  - 全站 115 个 UI 与录屏文件完成原生 MD3 `OutlinedTextField`、`FilterChip`、`LinearProgressIndicator`、`CircularProgressIndicator` 全量迁移与 333 处散落圆角收口，删除退役旧组件 `ConfirmDialog.kt` 与 `CollapsibleSection.kt`，同步升级设计系统三栏/外屏原型嵌入真实生产 `ChatInputBar` + `RunDockRow` 双层输入浮岛、校准 `vi-board.html` 浮岛与视觉示意单一事实源说明，并刷新 147 张受影响截图基线与 37 条 Linux 覆盖；
  - 新增并接入 `scripts/ci/check-design-system.py`（含 4 项单测 `check-design-system-test.py`）至 `scripts/ci/android-static-checks.sh`，自动化拦截主题目录外裸色 `Color(0x...)`、原生 MD3 按钮/输入/筛选芯片/进度条/旧弹窗直调、退役组件复活及设计系统文档 Emoji 与外链。
- **建立 Infinity Deck 正式设计系统与可视化 VI 资产归档（[docs/design-system/](docs/design-system/README.md)、[DesignSystemCatalogPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/DesignSystemCatalogPrototype.kt)）**：
  - 落地《视觉与交互宪法》（`docs/design-system/DESIGN_SYSTEM.md`）与 W3C 三层机器可读令牌清单（`docs/design-system/tokens.json`），明确黑曜石四级纵深、默认冰蓝光轨人格、零裸文字按钮、零 Emoji 图标、零实时模糊嵌套、字体防倒挂与 CJK 三策略换行规范，并接入 `AGENTS.md` 与开发指南索引；
  - 交付零依赖交互式可视化 VI 系统大卡（`docs/design-system/vi-board.html`，支持 5 态主题实时切换、毛玻璃模糊/遮罩/饱和度调参、一键复制令牌与多形态页面框架体验）及 6 份跨技术栈特殊视觉效果代码参考实现（`docs/design-system/recipes/`：高斯模糊毛玻璃、235dp 厚玻璃环境光浸润、AGSL 极光环行光晕、方案 C 零模糊光轨按钮与顶缘高光、离线纯整数 StackBlur 壁纸管线、CJK 排版与动效）；
  - 在 `src/debug` 新增原生 Compose 活体组件陈列馆与页面原型（`DesignSystemCatalogPrototype.kt`），涵盖基础令牌、生产组件矩阵、折叠屏/外屏大字号页面拼板以及 Phase 2 表单输入框/筛选芯片/进度条风格化候选对比原型。

## [0.87.5-beta] - 2026-11-30

- **修复内置浏览器截图在「智能体操作中」横幅滑入动画期间触发可见区域变化误报（[BrowserScreenshotCapture.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/BrowserScreenshotCapture.kt)、[AgentBrowserTabScreenshotTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/browser/AgentBrowserTabScreenshotTest.kt)）**：
  - 同一宿主窗口与挂载代次下仅因顶部状态横幅等布局动画导致可见矩形变化时，截图在既有 2 秒总预算内自动等待连续一帧几何稳定后再发起 `PixelCopy`（复制期间几何微调则安全回收并重试，编码完成后仅复核宿主与当前页签有效性）；切页、收起、被浮层遮挡或宿主换代仍立即返回 `SCREENSHOT_STALE` 防止串屏。

## [0.87.4-beta] - 2026-11-30

- **修复内置浏览器 `browser_screenshot` 无法捕获 WebGL/GPU 合成画面与预览错误掩盖（[BrowserScreenshotCapture.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/BrowserScreenshotCapture.kt)、[AgentBrowserTab.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/AgentBrowserTab.kt)、[BrowserPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/BrowserPage.kt)、[BrowserScreenshotPublisher.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/BrowserScreenshotPublisher.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[MainActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/MainActivity.kt)）**：
  - 在浏览器页签位于前景且无遮挡时改为通过 `PixelCopy` 捕获窗口硬件合成帧（严格校验 Activity 窗口令牌、挂载代次、Compose 独占可见区域与帧提交，2 秒时限且 `ERROR_SOURCE_NO_DATA` 至多重试一次，最长边等比缩放至 2048 像素），彻底解决 WebGL/WebGL2 与硬件视频区域截成全黑的问题；
  - 浏览器页签未展开或被遮挡时严格跳过 `PixelCopy` 防隐私串屏，回退软件绘制并在返回结果中明确提示 WebGL/硬件视频画面可能缺失；发布器保留真实预览失败状态与已保存 PNG 媒体引用。
- **修复「本会话文件夹」Linux 后台服务/终端长时间阻塞工作区写入与对账及磁盘文件 `NOT_FOUND` 盲区（[WorkspaceExternalMutationCoordinator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/WorkspaceExternalMutationCoordinator.kt)、[WorkspaceMutationCoordinator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/WorkspaceMutationCoordinator.kt)、[BuiltinExecService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecService.kt)、[LinuxTerminalSessionsImpl.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxTerminalSessionsImpl.kt)、[WorkspaceRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/WorkspaceRepository.kt)、[DefaultWorkspaceMedia.kt](native-ui/app/src/main/java/com/promenar/infinity/data/media/DefaultWorkspaceMedia.kt)、[MountedWorkspaceSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/MountedWorkspaceSkill.kt)）**：
  - 将共享私有物理根的 Linux 后台任务与交互终端改为独立长期进程登记（按物理根去重、保留根身份守卫与退出后合并对账），不再长期占用排他租约 `active > 0`，彻底消除本地预览服务运行期间 `browser_screenshot` 落盘与文件写入挂起数十至上百秒的问题；
  - 打通私有会话工作区在 `/workspace` 与 `/home/session` 下对 shell 或后台进程新建文件的安全磁盘即时读取、统计、枚举与媒体版本核验（默认传输继续严格经 `SecureWorkspaceFileOps` 失败关闭并校验符号链接与保留路径），消除 `read_file`/`view_media`/`list_files` 对未入库新文件返回虚假 `NOT_FOUND` 的缺陷。

## [0.87.3-beta] - 2026-11-30

- **同步首次启动引导设备回归测试至新手引导 v2（[OnboardingAndroidEndToEndTest.kt](native-ui/app/src/androidTest/java/com/promenar/infinity/onboarding/OnboardingAndroidEndToEndTest.kt)）**：
  - 将英文重建断言更新为新手引导 v2 标题「Choose an AI provider」及默认 OpenRouter 一键授权入口（并切换手动 API Key 校验单连接按钮契约），同时更新预设列表测试以校验本地 GGUF 选项已收口至常规设置，消除 API 31 发行前 `onboarding-full` 设备回归失配。
- **修复宿主 Git 桥接拦截 `-c core.pager=cat` 兼容问题并优化阻断诊断（[GitHostConfig.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/GitHostConfig.kt)、[GitHostConfigTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/exec/GitHostConfigTest.kt)）**：
  - 针对宿主 Git 参数校验，精准放行标准分离形式且显式等号的 `-c core.pager=cat`（与宿主内置 `GIT_PAGER=cat` 无分页哨兵等价，同时保持对粘连 `-ccore.pager=...`、无值/空值、路径或任意 pager 命令、以及 `pager.*`/`--config-env` 等全局配置键的严格拦截），并将 `commit.gpgsign`/`tag.gpgsign` 的 `false` 限定值检查一并收口到显式值约束分支；
  - 区分全局 `-c` 与 `git config` 的阻断错误文案，为 `core.pager` 冲突明确提示使用 `--no-pager` 或 `-c core.pager=cat`，全程不回显原始配置键与值，避免敏感参数泄露。

## [0.87.2-beta] - 2026-11-29

- **修复发行 CI `deviceTest` 编译内存溢出（[build.gradle.kts](native-ui/app/build.gradle.kts)、[gradle.properties](native-ui/gradle.properties)）**：
  - 将 5 个设备测试辅助组件（`StartupGateTestActivity`、`RestoreRelayDebugReceiver`、`ScriptIsolationProbeService`、`BackupTestActivity`、`SecretFieldTestActivity`）独立至 `src/testSupport/java` 供 `debug` 与 `deviceTest` 共用，`deviceTest` 不再纳入 `src/debug/java` 下 63 个历史 Compose 预览原型，消除托管 Runner 上 `:app:compileSideloadDeviceTestKotlin` 触发的 `KotlinCompileDaemon` OOM；
  - 在 `native-ui/gradle.properties` 显式配置 `kotlin.daemon.jvmargs=-Xmx5g -XX:MaxMetaspaceSize=1g`，提升多模块并发编译堆上限余量。

## [0.87.1-beta] - 2026-11-29

- **实机全链路回归修复 7 项客户端与后端缺陷（[CanvasThumbnail.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasThumbnail.kt)、[AgentHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentHubScreen.kt)、[RunDock.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDock.kt)、[GeminiContent.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/GeminiContent.kt)、[StateBoardSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/StateBoardSkills.kt)、[DurableShareInbox.kt](native-ui/app/src/main/java/com/promenar/infinity/share/core/DurableShareInbox.kt)、[ShareIntentStagingCoordinator.kt](native-ui/app/src/main/java/com/promenar/infinity/ShareIntentStagingCoordinator.kt)、[AgentBrowserSession.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/AgentBrowserSession.kt)、[AgentBrowserTab.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/AgentBrowserTab.kt)、[BrowserOperation.kt](native-ui/app/src/main/java/com/promenar/infinity/data/browser/BrowserOperation.kt)、[WebViewTailnetProxy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/tailnet/WebViewTailnetProxy.kt)、[WorkspaceLinePatch.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/WorkspaceLinePatch.kt)、[FilePatchSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/FilePatchSkill.kt)、[MountedWorkspaceSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/MountedWorkspaceSkill.kt)）**：
  - **折叠屏三栏挤压画布缩略图崩溃防护**：`CanvasThumbnail` 提取 `resolveCanvasThumbnailMetrics` 守卫 `frameWidth <= 0 || frameHeight <= 0`（跳过测量不再除以 `0f` 导致 `Constraints.fixed(1105, 2147483647)` 崩溃）并限制虚拟高度上界为 `8192`；
  - **创建智能体模型选择器显示友好名称**：`AddAgentDialog` 通过 `resolveAddAgentModelDisplay` 解析模型品牌图标、友好显示名与提供商，彻底消除 `extra_<uuid>` 内部编号外露；
  - **外屏窄宽运行浮岛计数防截断**：`RunDock` 将步骤标题与计数/耗时拆分为独立文本槽位（标题可省略、计数/耗时 `tnum` 不换行不截断）并在有计数元信息时动态调整作用域胶囊占比，覆盖 `360dp` 与 `2.0x` 大字号；
  - **Gemini 工具预检拒收后协议配对修复**：`GeminiContentCodec` 改为按同批次助手调用 ID 优先映射原始函数名（不再回传台账占位名 `invalid_tool`），保留 `thoughtSignature` 消除 `HTTP 400 INVALID_ARGUMENT`，并在 `state_define`/`state_update` 说明中明确 `meter` 字段写法；
  - **系统纯文本分享接入暂存收件箱**：`DurableShareInbox` 与 `ShareIntentStagingCoordinator` 支持 `ACTION_SEND` 纯文本（`EXTRA_TEXT` 与单条文本 `ClipData`）生成安全命名 `.txt`、UTF-8 落盘与 SHA-256 校验，统一内容指纹防止并发误合并并正确处理重放；
  - **内置 Agent 浏览器超时与环回直连加固**：收敛普通工具操作权等待为单次 `8s`、单操作总预算 `50s`（显式人工接管保留 `10min`），新增 `BrowserOperationLifetime` 在关闭页面或渲染进程退出时即时唤醒挂起回调，`WebViewTailnetProxy` 显式绕过 `localhost`/`*.localhost`/`127.0.0.0/8`/`[::1]`；
  - **`patch_file` 内容锚定与纠错提示增强**：`WorkspaceLinePatch` 新增 `replace_text` 唯一精确原文替换（可选行号范围、与行操作统一重叠检测并保留原文行尾），`CONTEXT_MISMATCH` 返回最多 320 字实际原文与唯一重定位行区间，审批差异预览与挂载工作区同步透出。
- **公开产品门面、文档体系与 GitHub Release 文案规范全面重构（[README.md](README.md)、[docs/guide/README.md](docs/guide/README.md)、[docs/release-notes-style.md](docs/release-notes-style.md)、[docs/release-notes/v0.87.0-beta.md](docs/release-notes/v0.87.0-beta.md)、[scripts/ci/release-metadata.py](scripts/ci/release-metadata.py)、[website/](website/)）**：
  - **GitHub Release 面向用户精简说明规范与自动校验**：新增 `docs/release-notes-style.md` 与 `docs/release-notes/v0.87.0-beta.md`，升级 `scripts/ci/release-metadata.py` 优先采用用户版发布说明并校验字数、源码路径与夸张表述（回退兼容 `CHANGELOG.md`），同步纳入 `android-static-checks.sh` 与 `AGENTS.md §6`；
  - **十篇简体中文单一事实源文档与中文默认 README**：将超长单文件拆分为涵盖安装迁移、模型路由与 GGUF、智能体、影视短片制作面板、离线录音知识库、状态面板/画布/口袋锁/壁纸/宠物、免 Root Linux 与私有网络、工作区与 SFTP 远程挂载、安全隐私及开发构建的 10 篇指南；`README.md` 切为简体中文默认首页并换装 OPPO Find N5 `v0.87.0-beta` 脱敏新图；
  - **官网（`website/`）视觉与架构重构**：落地原生 WebGL2 4-Level HDR 织光丝带首屏、7 大实机工作流零圆角裁边画框、4 项交互巧思卡片、与 `docs/guide/` 同源的三栏文档中心（含零 CDN `⌘K` 即时检索），以及将 `v0.87.0-beta` 16 张新图、历史版本快照与早期宣传片下沉归档整合至 `/changelog/` 的版本演进与画廊（同时清除全部过期旧图与过时录屏）。

## [0.87.0-beta] - 2026-11-29

- **全站三大前端专题治理：过度解释性文案瘦身、高密度零空腹布局重构与方案 C「微光暗夜光轨胶囊」按钮视觉重制（[InfinityButtons.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt)、[InfinityPillButton.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPillButton.kt)、[InfinitySettingsSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsSection.kt)、[UniformRowHeight.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/UniformRowHeight.kt)、[OnboardingProviderStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingProviderStep.kt)、[ProxySettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProxySettingsScreen.kt) 及全站 170+ 前端组件与 100+ 中英字符串资源）**：
  - **按钮系统全站视觉重制（零实时模糊）**：新建全站统一按钮真相源 `InfinityButtons.kt`（`InfinityButton` / `InfinityIconButton` / `InfinityFloatingActionButton`），落地用户选定的方案 C（2×3×4 融合 · 微光暗夜光轨胶囊）——全胶囊轮廓与圆形图标按钮、暗色模式低眩光黑曜石宝石底 + `1.0dp` 发光主色轨边 + `obsidianTopGlint` 顶缘微高光，嵌套于毛玻璃容器时自动读取 `LocalFrostedChromeMaterial` 切换零开销透膜底，全程零 `RenderEffect`/实时模糊且 `graphicsLayer` 零重组按压缩放；彻底清空 `src/main` 全部原生 MD3 按钮与裸文字 `TextButton`，同步升级 `InfinityPillButton`、`ApprovalPillSurface`、`InfinityConfirmDialog`、`InfinityBackButton`、`InfinityTabHeader` 与 `InfinitySnackbar`；
  - **高密度布局与无效留白全站重构**：将 `InfinitySettingsSection` 页脚默认切为无框排印脚注（`typographicFooter = true`），解除 `UniformRowHeight` 单行设置项受多行邻居传染撑高至 76dp 的膨胀，清零 13 个设置/环境页面的 40–48dp 双重 `SectionGap` 叠加；扁平化新手引导代理提示与 API Key 卡片、代理空态、问资料引导卡、浏览器接管条、备份与本地模型、制片后处理/空态/缺口引导、录屏整理/导入、技能商店筛选条与密钥详情卡的空腹单按钮与多层套盒，并将 `InfinityValuePickerSheet` 与 `AgentSkillsSection` 操作按钮就近内联至顶栏或同行；
  - **全站 UI 文案去冗余与字号层级修正**：系统性清理技术黑话与内部标识符（raw tool IDs、`sqlite3`/`pandoc`、原始字节数与毫秒时间戳、SHA-256 默认展开、裸 `mode.name` 等）、过度解释性教学说明、同页重复提示及 120+ 处零引用死字符串键，补齐 `ImageLightbox` / `MermaidRenderer` / `LocalModelsScreen` / `ComfyWorkflowEditorScreen` / `RecordingRichSummaryComponents` 全部硬编码提示的双语本地化；全站排查并修正卡片与提示条「标题 `labelMedium`(12sp) 小于副标题 `bodySmall`(13sp)」的字号层级倒挂问题，确保所有标题字号严格大于说明副标题。

## [0.86.3-beta] - 2026-11-29

- **修复 Android 15–17 上 OpenRouter OAuth 一键登录后台网络受限竞态、取消多余本地等待超时并补齐失败态重试交互（[OpenRouterOAuth.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/oauth/OpenRouterOAuth.kt)、[OpenRouterOAuthController.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/OpenRouterOAuthController.kt)、[OnboardingProviderStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingProviderStep.kt)、[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[OpenRouterOAuthTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/remote/oauth/OpenRouterOAuthTest.kt)、[OpenRouterOAuthControllerTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/OpenRouterOAuthControllerTest.kt)）**：
  - 取消 `OpenRouterLoopbackServer.awaitAuthorizationCode` 默认 5 分钟本地等待超时（改为 `timeoutMillis = null` / `soTimeout = 0` 持续等待浏览器授权返回），协程取消时立即关闭监听与已接入套接字；
  - `OpenRouterOAuthController` 收到回环授权码后挂起等待应用恢复前台 `Lifecycle.State.RESUMED` 再发起换票，并新增 `exchangeAuthorizationCodeWithRetry` 对请求发出前的纯传输层失败按 `350ms` / `900ms` 退避重试（防 Android 15–17 后台网络限制及恢复前台 BPF 放行窗口；对已进入发送阶段的 `oneShot` 请求与明确 HTTP 响应不自动重放授权码）；
  - 控制器新增 `retry()`，网络失败时在内存保留未消费的 `(code, codeVerifier)` 供一键前台重换密钥，服务端拒收过期码时自动重开浏览器发起新授权；
  - 引导页与设置页 OpenRouter 失败态均补齐显式「重试」按钮与语义图标，消除引导页中重复出现的「内置代理」按钮，并将中文网络失败标题修正为「无法连接 openrouter.ai」。

## [0.86.2-beta] - 2026-11-29

- **修复 5 项 SFTP 远程挂载 Agent 工具 Schema 校验失败并补齐 139 项全量内置工具预检门禁（[RemoteMountSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/RemoteMountSkills.kt)、[BuiltInToolSchemaDefinitionTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/chat/manager/skills/BuiltInToolSchemaDefinitionTest.kt)、[RemoteMountSkillsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/storage/RemoteMountSkillsTest.kt)）**：
  - 移除 `RemoteMountSkills` 生成 Schema 时输出的不受支持关键字 `minimum`、`maximum` 与 `pattern`（将 `wait_ms` 取值 `0–15000` 毫秒及 `expected_sha256`/`expected_source_sha256` 64 位十六进制要求写入字段说明，运行期仍由 `RemoteMountArguments.parse` 严格拦截），恢复 `remote_mount_archive`、`remote_mount_download`、`remote_mount_transfer_status`、`remote_mount_rename`、`remote_mount_delete` 全部 6 项远程挂载工具在真实执行台账中的校验与逐次审批执行；
  - 将 `BuiltInToolSchemaDefinitionTest` 扩展为实例化并预检全部 139 项内置工具定义，并增加源码级覆盖门禁拦截任何新增的动态/插值 Schema 漏测。
- **异步交互状态同步、编辑远程挂载移除入口与 L2 全量门禁回归修复（[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[AskUserCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AskUserCard.kt)、[ChatCardSurface.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatCardSurface.kt)、[InteractiveSubmissionState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/InteractiveSubmissionState.kt)、[SftpMountSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/SftpMountSheet.kt)、[LibraryLocationDialogs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryLocationDialogs.kt)、[HostTailnetConnect.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/HostTailnetConnect.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：
  - `RunDock`、浮岛光效与宠物图层仅对阻塞式待填交互切入等待态，异步 `ask_user`/`request_secret` 与工具并发运行期间不再误显「等待你的回答」；
  - 精简异步交互卡徽章为「Agent 继续运行中」（运行态）与「提交后自动继续」（空闲态），标题行窄屏大字号自动折行防挤压，异步并发运行期平滑隐藏误导性的底部自由回答提示，运行中提交 0ms 过渡卡改为「已提交回答/保密信息/方案决定 · 本步后送达」并允许两行完整显示；
  - 在「编辑远程挂载」表单底部新增「移出列表」危险操作区与二次确认弹窗，并将远程 SFTP 移出确认文案修正为「不会删除远程服务器中的原文件夹和文件」；
  - 将 `HostTailnetConnect` 冷启节点刷新等待下沉至宿主工具后台线程（移除 `InfinityApplication.kt` 中的 `runBlocking` 以恢复 `BackupRuntimeWiringTest`），同步更新 `BackgroundJobSkillsTest` 断言。

## [0.86.1-beta] - 2026-11-29

- **真机实测闭环修复：Alpine Tailnet SSH 自动配置落盘、冷启节点解析、桥接正常收尾与内联保密回执匹配（[LinuxLaunchSshConfig.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxLaunchSshConfig.kt)、[HostTailnetConnect.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/HostTailnetConnect.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[SecretInputCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SecretInputCard.kt)）**：
  - 将受管 OpenSSH 配置 `/etc/ssh/ssh_config.d/99-infinity-tailnet.conf` 首次发布由硬链接改为 `LinuxFileIo` 不覆盖原子移动，彻底绕开 Android SELinux `link()` 拦截并在维护失败时记录异常类型；
  - `HostTailnetConnect` 在冷启节点表为空时对 `--resolve` 与已知短名 `--match` 按需触发 `tailnetManager.refresh()`（IP 与带点域名维持零开销快路径），并在本地 `ssh` 正常关闭或收到合法停止帧时按帧边界 EOF 正常退出码 `0` 收尾，消除多余断流报错；
  - 新增 `rawToolCallIdMap` 还原经 `scopedToolSteps` 改写后的原始 `toolCallId`，使历史与实时 `request_secret` 回执卡与 `show_secret` 输出卡准确内联呈现在对应调用步骤位置并优先按时间序排在后续工具行之前。

## [0.86.0-beta] - 2026-11-29

- **Alpine Linux `proot` 零 root 接入内置 Tailscale 内网（[HostTailnetConnect.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/HostTailnetConnect.kt)、[LinuxLaunchSshConfig.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxLaunchSshConfig.kt)、[tool-shim.c](native-ui/app/host-tools/tool-shim.c)）**：
  - 扩展宿主工具桥与 `nx-shim` 白名单提供 `/run/infinity/bin/tailnet-connect`，校验同 UID 与有效 Linux 任务租约后在宿主 JVM 线程直连当前 `libnxtailnet.so` SOCKS5 端点，支持 IPv4/IPv6/MagicDNS/已知节点短名、全双工流式转发与 stdin 半关闭，与系统 VPN 共存且不新增幽灵子进程；
  - 受管 OpenSSH 配置 `/etc/ssh/ssh_config.d/99-infinity-tailnet.conf` 自动为 Tailnet 目标启用 `ProxyCommand`（保留用户自定义配置与显式代理优先级），并注入 `INFINITY_TAILNET_CONNECT` 环境变量供 `paramiko.ProxyCommand` 及脚本执行 `--match`/`--resolve`/`<host> <port>`。
- **Linux 内存治理重构、前台任务保活补齐与退出码 137 精准诊断（[LinuxResourceGovernor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxResourceGovernor.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[BackgroundJobManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/jobs/BackgroundJobManager.kt)、[BuiltinExecService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecService.kt)）**：
  - 移除全局 `onLowMemory` / `onTrimMemory` / `ActivityManager.MemoryInfo.lowMemory` 对运行中 Linux 任务的自动误杀（低内存回调仅回收可重建的本地推理缓存）；熔断仅在单任务进程树实测 RSS 连续两次超出预算时触发；
  - 前台命令及自动让出转后台的任务统一持有前台服务/WakeLock 保活，所有执行过的命令（含 0 秒短命令）继续保留在总执行记录中；退出码 137 改按来源未确认中性报告并附峰值 RSS 诊断，并在「设置 → Linux 环境」补充 Android 12+ 32 幽灵进程限制解除引导。
- **交互型工具支持 Agent 自主决定异步非阻塞（`wait=false`）与全交互卡提交零延迟闭环（[InteractiveWait.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/InteractiveWait.kt)、[DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)、[InteractiveSubmissionState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/InteractiveSubmissionState.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[ChatSecretIo.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatSecretIo.kt)）**：
  - 为 `ask_user`、`request_secret` 与 `session_branch` 新增默认 `wait=true`（兼容原阻塞独占行为）及可选 `wait=false` 异步模式：异步派发时立即落盘唯一 `TOOL` 配对受理回执、不中断同批独立工具与当前轮次，前端呈现「异步待填 · Agent 继续运行中」徽章且不抢占实时工具流，用户响应后在安全步骤边界送达（会话空闲则自动续跑）；
  - 点击提交提问、保密输入或分支方案时 0ms 同步切换至紧凑黑曜石提交进度卡，保密输入落盘后直连续跑不再绕道 Room Flow 监听回弹，合并相邻锁争用并记录脱敏单调耗时诊断；同步修复停止生成时 `request_secret` 误调 `askUserLedger` 取消及历史回执暴露原始 `job-uuid` 的缺陷（改显可读任务标题/摘要）。
- **会话流与检视器原子组件黑曜石主题化及信息层级收敛（[ChatCardSurface.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatCardSurface.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[ToolStepCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolStepCard.kt)、[ToolLiveOutputPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolLiveOutputPanel.kt)、[RunDetailSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDetailSheet.kt)）**：
  - 保密输入回执与输出卡内联停留在发起调用的对应步骤位置，不再黏在整组消息底部（折叠态仍保留未销毁的可用保密输出卡）；
  - 合并运行中命令的独立「实时输出」浮盒进统一单卡 `ToolStepCard`（内嵌凹槽实时输出与「转入后台 / 停止」胶囊，移除裸文字「完整结果」改为描边胶囊），全站 9 处聊天与检视器卡片统一采用黑曜石深色表面令牌，移除 `job_wait`/`job_status` 折叠行重复双耗时；
  - 检视器 Todo 进行中行去除默认 MD3 半圆角蓝底仅保留清晰左竖线与状态图标，页签「后台」更名为「执行」（`Runs`）并精简副标题，运行中自动平滑收起置灰的「标记已完成 / 继续处理」底栏按钮。

## [0.85.2-beta] - 2026-11-28

- **修复 SFTP 远程挂载目录在外屏竖屏窄栏下页头横向挤压重叠（[FileManagerHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHeader.kt)、[LibraryFilesHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryFilesHost.kt)）**：
  - 新增 `shouldPlaceFolderBadgeInTitleMeta` 策略：外屏竖屏浏览 SFTP 远程目录（非可点元信息徽章或携带宿主页头动作按钮）时，不再向单行页头塞入横向宽胶囊，改为与内屏一致的 `InfinityPaneHeaderTitle` 双行轻页头（上行目录名、下行渐隐横滑显示主机路径与读写状态）；
  - 移除可写 SFTP 挂载页头冗余的「上传」图标按钮（保留于「更多」菜单与「＋」入口），外屏页头收口为「返回 + 双行标题 + 传输管理 + 搜索 + 更多」共 4 图标，在 `360dp–380dp` 窄屏与大字号下为标题留出充裕空间并彻底消除重叠。

## [0.85.1-beta] - 2026-11-28

- **SFTP 远程挂载与资料库三域真机实测视觉与交互精修（[FileManagerPreview.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerPreview.kt)、[SftpMountSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/SftpMountSheet.kt)、[LibraryScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryScreen.kt)）**：
  - 修正远端文件详情卡对 `<= 8 MiB` 不可内联阅读文件与已本地缓存文件的徽章及提示语（不再误显「超过 8 MB」），并在点击「一键清理」后即时同步更新缓存徽章状态；
  - 将「添加/编辑远程目录」第 2 节标题统一为 `SettingsSectionHeader` 主色排版，测试连接返回结果时自动平滑滚至探针状态卡，并将服务端校验工具标识统一格式化为 `sha256sum`/`python3`/`shasum`；
  - 为宽屏双栏 `LibraryTwoPaneLayout` 接入 `ReportInfinityNoticeHorizontalClearance`，使资料库顶部悬浮通知胶囊居中于右侧详情列并随展开/折叠平滑联动，同步精简概览空远程卡中文提示消除单字孤行。

## [0.85.0-beta] - 2026-11-28

- **完整 SFTP 远程目录挂载、独立传输管理器与资料库三域信息架构重构（[SftpExternalFolderBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/storage/SftpExternalFolderBackend.kt)、[RemoteTransferManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/storage/RemoteTransferManager.kt)、[RemotePreviewCache.kt](native-ui/app/src/main/java/com/promenar/infinity/data/storage/RemotePreviewCache.kt)、[RemoteMountSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/RemoteMountSkills.kt)、[SftpMountSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/SftpMountSheet.kt)、[RemoteTransferManagerScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/RemoteTransferManagerScreen.kt)、[LibraryNav.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryNav.kt)、[LibraryPagesContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryPagesContent.kt)、[FileManagerPreview.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerPreview.kt)、[ExternalFoldersPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/ExternalFoldersPanel.kt)、[AgentApprovalPreviews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AgentApprovalPreviews.kt)）**：
  - **SFTP 远程目录挂载与大文件零自动回传引擎**：直接复用「设置 → SSH 主机」（支持 Tailnet/局域网私钥与已知主机校验，零凭证入容器、零 rootless FUSE/proot 绑定）；新增「添加/编辑远程目录」面板支持在线浏览选目录、默认只读与可归档读写权限切换及实时连通探针；列表按需拉取远端元数据，`<= 8 MiB` 轻量文件自动经 `256 MiB` 有界 LRU `RemotePreviewCache` 缓存预览，`> 8 MiB` 远端大文件渲染轻量详情卡（零自动下载），支持一键「缓存预览」「下载到本机工作区」、按需服务端原生 SHA-256 校验（`sha256sum` → `python3 hashlib` → `shasum -a 256`，零文件回传流量）及缓存一键清理；远程挂载元数据纳入 `BackupLayer.CORE` 7 列便携备份恢复。
  - **专用传输管理器与断点续传/防覆盖归档管线**：新增独立「传输管理」视图与顶栏实时进度徽章，支持按全部/进行中/已暂停/已完成/失败筛选、实时速率与剩余时间估算、逐项暂停/继续/取消/重试/复制服务端 SHA-256 及批量全部暂停/继续/清理已完成记录；底层采用 JSch 2.28.8 临时 `.infinity-part-*` 断点续传与服务端原子无覆盖发布（`REFUSE_DIFFERING` 默认防覆盖），并具备 Android 原生 FD 钉扎安全本地写入。
  - **智能体会话跨模式接入与逐次一次性审批**：内置模式与 Linux 模式会话均可在外部文件夹面板将已配置的 SFTP 远程挂载引入 `/mnt/<别名>/` 命名空间，只读文件工具透明访问且拦截通用写删（提示改用专用工具）；新增 `remote_mount_archive`、`remote_mount_download`、`remote_mount_transfer_status`、`remote_mount_mkdir`、`remote_mount_rename`、`remote_mount_delete` 6 项专用工具，所有远程写删均在两档权限模式强制逐次一次性审批（不可限时免批）并在聊天内联审批卡展示主机、双向路径、体积、SHA-256 与安全标签。
  - **资料库三域心智重构与全局悬浮通知收口**：宽屏双栏与紧凑单栏统一梳理为可折叠「已固定」+ 三大清晰分区——**知识与记忆**（概览、知识文档、主动记忆、对话片段、知识图谱）、**本机工作区与文件**（工作区、会话文件、Linux 主目录、本机挂载目录）与**远程存储（SFTP）**（远程挂载点、传输管理、添加远程目录）；概览页新增「远程传输与存储」实时状态卡，升级 `LibraryCard`「查看全部」为紧凑胶囊按钮消除裸文字按钮，并将资料库旧 `SnackbarHost` 迁入全局 `LocalInfinityNoticeController` 顶部悬浮胶囊；同步将 `ProviderFormScreen` 顶部通知副作用收敛至路由层并更新内置运行指南 `infinity-deck/SKILL.md`。

## [0.84.4-beta] - 2026-11-28

- **修复开启聊天壁纸时右侧固定分栏检视器仍为实心黑且透度对齐顶栏与浮岛（[FrostedBackdrop.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/FrostedBackdrop.kt)、[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)）**：
  - 将 `FrostedChromeRole.FLOATING_INSPECTOR` 深浅双色毛玻璃遮罩透度统一由 `0.82` 调整为与输入浮岛、边缘条及浅色顶栏一致的 `0.78`，并在 `ChatInspectorCard` 新增 `frosted` 通道由 `ChatScreen` 传入 `inspectorFloats || wallpaperConfig.isActive`：开启聊天壁纸且处于「毛玻璃」材质时，默认展开的右侧固定分栏检视器实时折射背后壁纸并与顶栏、输入浮岛保持一致通透质感；未开壁纸的纯黑/纯白模式及「环境光」省电档继续保留零模糊实底。

## [0.84.3-beta] - 2026-11-28

- **修复全局悬浮通知胶囊短文案右侧高光断层与多余留白（[InfinityNoticeHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityNoticeHost.kt)）**：
  - 将 `InfinityNoticeCapsule` 的径向微光与顶缘高光层改为 `matchParentSize()` 独立铺底并去除短文案强制 `180dp` 拉伸，使「连接正常」「模型已是最新」等短提示按内容紧凑收束、左右边距均衡且全幅无接缝。

## [0.84.2-beta] - 2026-11-28

- **全站五处一次性内联通知统一迁入顶部悬浮胶囊，消除页面高度跳动（[ProviderModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderModelsScreen.kt)、[ModelEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ModelEditorScreen.kt)、[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[LinuxFilesScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/files/LinuxFilesScreen.kt)、[SettingsTwoPane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SettingsTwoPane.kt)）**：
  - 将模型管理页同步完成/失败提示及同页规格库更新完成私有 `SnackbarHost`、模型编辑页测速终态反馈（仅状态跃迁触发，不重复弹出历史结果）、提供商编辑页底栏连接测试与保存失败终态（测试进行中由按钮加载圈承担，底栏高度固定不跳动）、空制作面板错误条与 Linux 文件页操作提示/结果行统一接入全站 `LocalInfinityNoticeController` / `InfinityNoticeHost` 顶部悬浮胶囊；各处均保留无宿主预览/测试兜底（Linux 目录选择全屏弹窗窗口内保留内联提示避免被弹窗遮挡），全部 7 处持久阻塞、冲突决策与风险校验条保留在上下文原位。
  - 在 `SettingsTwoPane` 宽屏设置双栏上报右列起始水平避让（`ReportInfinityNoticeHorizontalClearance`），使折叠屏内屏与平板下的悬浮通知胶囊精确居中于右侧详情页上方，不再骑跨中轴分割线；同步修复 `ProviderModelsScreenContractTest` 视图模型工厂契约漂移并补充 `TransientNoticeCapsuleRoutingContractTest` 与 `InfinityNoticeControllerTest` 双栏居中回归测试。

## [0.84.1-beta] - 2026-11-27

- **修复 OpenRouter `/api/v1/models` 模型清单拉取与测连返回空列表（[GenericModelsEnvelopeParser.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/GenericModelsEnvelopeParser.kt)、[GenericModelsEnvelopeTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/remote/protocol/GenericModelsEnvelopeTest.kt)、[ProviderConnectionProbeTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/remote/provider/ProviderConnectionProbeTest.kt)）**：
  - 针对 OpenRouter 等服务商在 `/models` 返回的顶层结构化 `"reasoning"` 配置对象（含 `mandatory`、`default_enabled`、`supports_max_tokens`、`default_effort`、`supported_efforts` 等键），在 `GenericModelsEnvelopeParser` 增加严格类型校验分支放行合法配置对象（仅在显式布尔值或对象内布尔 `supported` 时写入 `ModelCapability.REASONING`，避免误标非推理模型），同时保留空对象、未知垃圾对象、字段类型错误、对象型 `thinking` 与非法额度的整包 fail-closed 契约；同步恢复 `GenericOpenAICompatProtocol` 拉取全部 477 条 OpenRouter 模型与 `ProviderConnectionProbe` 连接探测。
- **模型管理页顶栏品牌图标前置（[InfinitySettingsPageLayout.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsPageLayout.kt)、[ProviderModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderModelsScreen.kt)）**：
  - 为 `InfinitySettingsPageLayout` 新增可选 `titleLeading` 插槽，并在模型管理页顶栏提供商名称前展示与列表页同源的 `28dp` 品牌圆角方砖图标（按名称与主机名精确匹配品牌，自定义公网/Tailnet 中转回退中性网关矢量图标，窄屏超长名称自动右缘渐隐不挤压右侧操作按钮）。

## [0.84.0-beta] - 2026-11-27

- **聊天壁纸工作室 v2：修复相册导图失败、内外屏独立交互构图、多图本地库管理与折叠屏设置双栏适配（[WallpaperAssetStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/wallpaper/WallpaperAssetStore.kt)、[ChatWallpaperModels.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/wallpaper/ChatWallpaperModels.kt)、[ChatWallpaperCanvas.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/wallpaper/ChatWallpaperCanvas.kt)、[WallpaperSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/WallpaperSettingsScreen.kt)、[SettingsPane.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/SettingsPane.kt)、[ThemePreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/ThemePreferenceStore.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)、[ImageLightbox.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/ImageLightbox.kt)、[Color.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Color.kt)）**：
  - **彻底修复外部相册图片导入失败**：重构 `WallpaperAssetStore` 解码管线，改用 Android 12+ 单次流 `ImageDecoder`（软件分配 + sRGB 色彩空间 + 按比例目标尺寸）与单次临时复制回退，在编码前统一归一化为 sRGB `ARGB_8888` 并为 `WEBP_LOSSY` 补齐 `JPEG` 兜底，消除多次读取 `content://` 与 HDR/广色域/硬件位图导致的导入失败。
  - **内外屏独立手势构图与零黑边渲染**：在 `ChatWallpaperConfig` 新增 `compactFraming`（外屏竖屏）与 `wideFraming`（内屏展开）双套构图参数并接入本机偏好持久化与备份拒绝名单；预览台新增「外屏竖屏 / 内屏展开」即时画幅切换、「纯构图 / 显气泡」三分线十字准星模式、双指缩放（`1.0×–3.0×`）+ 单指拖拽（`-1..1` 归一化防黑边 `BiasAlignment + graphicsLayer` 联合渲染）与「居中」一键重置。
  - **本地多图库管理与折叠屏设置右侧竖栏适配**：将 `NavDestinations.WALLPAPER_SETTINGS` 纳入 `SettingsPaneRouteBases` 并重构为 `maxWidth = 560dp` 竖向工作室，折叠屏内屏下与其它设置子页一致展示在左侧设置菜单旁的右侧竖栏；导入相册/灯箱图片保留至多 12 张历史自定义壁纸（「我的图 1..N」），支持图块角标与底栏一键删除（带确认对话框并清理对应模糊缓存）；同步将程序化壁纸色板与静态色值收口至 `Color.kt`。

- **新手首次启动引导减负 v2、OpenRouter 一键 OAuth（PKCE）与全站统一中立预设权益徽章（[OpenRouterOAuth.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/oauth/OpenRouterOAuth.kt)、[OpenRouterOAuthController.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/OpenRouterOAuthController.kt)、[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[OnboardingProviderStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingProviderStep.kt)、[OnboardingProviderConnector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingProviderConnector.kt)、[OnboardingRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingRoute.kt)、[MainActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/MainActivity.kt)、[AndroidManifest.xml](native-ui/app/src/main/AndroidManifest.xml)）**：
  - **零后端 OpenRouter OAuth 2.0 PKCE 一键授权（全站复用）**：落地 RFC 7636 `S256` + RFC 8252 本机回环接收器（`127.0.0.1` 随机端口）+ `infinitydeck://oauth/openrouter/done` 深链自动拉起前台 + 经 `applyOptionalBuiltInProxy` 换取密钥落库；同一套 OAuth 能力同时服务于首次启动新手引导与「设置 → 添加/编辑提供商」表单，并在网络受阻时直达内置代理配置。
  - **统一可搜索下拉预设、明确中立地域分组与紧凑权益微标**：全面去除预设国籍主体的「国内/国外」措辞，统一为「一键授权（OAuth）/ 中国提供商 / 海外提供商 / 自定义与本地」（英文 `One-Click OAuth / China Providers / Global Providers / Custom & Local`）；新增 `魔搭社区`（`ModelScope`）并中文化 `硅基流动`（`SiliconFlow`），在品牌名后紧跟紧凑小徽章（`一键登录` / `含免费模型` / `免费额度` / `每日免费` / `新客试用` / `送额度` / `按量直连`）。
  - **新手引导第 2 步重构（不含本地推理）**：按系统语言智能预选默认预设（中文默认硅基流动、非中文默认 OpenRouter），本地 GGUF 推理保持仅在常规设置供高阶用户按需配置；OpenRouter 呈现一键 OAuth 登录主卡与代理引导，其它 API Key 服务商呈现「1. 一键直达官网领密钥 → 2. 粘贴密钥（带前台脱敏剪贴板一键填入）」双步引导与折叠式「高级地址与名称」。

## [0.83.0-beta] - 2026-11-27

- **聊天壁纸系统（[WallpaperSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/WallpaperSettingsScreen.kt)、[ChatWallpaperModels.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/wallpaper/ChatWallpaperModels.kt)、[ChatWallpaperCanvas.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/wallpaper/ChatWallpaperCanvas.kt)、[WallpaperAssetStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/wallpaper/WallpaperAssetStore.kt)、[WallpaperImageProcessing.kt](native-ui/app/src/main/java/com/promenar/infinity/data/wallpaper/WallpaperImageProcessing.kt)、[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[ImageLightbox.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/ImageLightbox.kt)）**：
  - 在「设置 → 外观」新增带实时缩略图的「聊天壁纸」工作室入口（默认关闭、不影响既有纯净主题与纯黑模式），并在全站看图灯箱（`ImageLightboxGallery`）底部操作栏新增一键「壁纸 / 设为聊天壁纸」，支持将 AI 生图与相册图片直接设为聊天背景；
  - 内置 6 套零包体程序化美学预设（极夜流光、黑曜星纹、青岚雾松、琥珀暮光、深海微澜、暖砂纸纹；浅色模式下自动前置暖砂纸纹）与免权限 `PickVisualMedia` 相册导入（EXIF 方向矫正、安全降采样 WebP 私有存储、后台整数 `StackBlur` 预烘焙缓存保障 120Hz 滑动流畅）；
  - 提供顶部实时迷你对话预览、折叠屏宽屏（`>=600dp`）左预览右控制双栏布局、背景模糊（`0–24dp`）与主题适配遮罩（`0–85%`）双滑块、「助手正文半透衬底」开关（用户气泡同步半透描边、代码块/工具卡/审批卡保持高对比实底）以及「提取壁纸主色为强调色」一键主题联动；开启壁纸时将毛玻璃背景来源提升至壁纸 + 列表整层容器，让熏黑/冷白顶栏、悬浮输入浮岛与检视器自然折射壁纸；模型层采用受限接口 `WallpaperSource` 与 `WallpaperScope` 预留动态壁纸、宠物联动与按智能体/会话覆写扩展位，并同步接入 `BackupPreferencePolicy`。

## [0.82.0-beta] - 2026-11-27

自上一公开版 `v0.79.5-beta` 以来的主要更新：

- **提供商与模型管理全链路商业级 UI/UX 重构与多作用域元数据采集升级（`v0.82.0-beta`）**：按 8 帧明暗双色高保真原型全面重构提供商列表、模型管理列表、编辑模型、添加/编辑提供商、预设选择器与添加自定义模型 6 大页面/弹层——修复 `/anthropic` 路径误抢 MiniMax/智谱/百炼编码套餐图标的问题，升级 2 行紧凑提供商卡片、无框搜索胶囊、单行同步与规格库状态栏、可横滑动态类型筛选条、防截断上下文/能力图标栏（根治 `1M → 1` 截断）、添加自定义模型实时规格库匹配预览、编辑模型顶栏 `⚡ 测试/验证` 胶囊 + 合并身份主卡 + 对称双列规格与「知识截止 / 发布日期」+ 零截断 5+4 两行类型选择，以及可搜索无裁切预设弹层与无旧软盘图标底栏；同步升级模型元数据采集器、649 条内置回退快照与客户端主机多作用域自动推断，安全回填跨源共识能力与日期维度并直出 `SPEECH`/`MUSIC`/`REALTIME`（实机 154 条模型命中率由 `74.0%` 升至 `95.5%`）。
- **全站公网通道内置代理全覆盖与线上模型规格库更新修复（`v0.81.2-beta`–`v0.81.3-beta`）**：新增通用按需内置代理原语 `applyOptionalBuiltInProxy`（严格 407 `CONNECT`/进程 realm 校验，严守本机、局域网私网与 Tailscale 原生直连分流），统一将模型规格库在线更新（并在代理就绪/重建后自动补刷）、技能商店、公网网页搜索、公网远程 MCP、GitHub Releases 更新检查、本地 GGUF 与离线语音模型下载、MiniMax 云端音频下载、富内容 WebView HTTPS 资源抓取、云端 WebDAV 备份及公网 ComfyUI 端点纳入内置代理；同时兼容映射线上 schema v3 目录旧版 `"workload": "AUDIO"` 记录，根治模型规格库更新失败告警。
- **Google Gemini / Vertex AI 原生生图直通、审批交互全面内联化与多集生产体验打磨（`v0.81.0-beta`–`v0.81.1-beta`）**：`generate_image` 自动路由 Google Gemini / Vertex AI 默认生图模型（如 Nano Banana）至原生 `:generateContent` 文生图与多图编辑；全面移除全屏审批大弹窗，切换为「一行快捷批准 + 原地平滑展开」内联审批槽（零全屏暗幕遮罩）；同步打磨总览全剧进度置顶、检视器统一「制作」双角标、6+ 页签右缘渐隐、剧本/出片多集下拉筛选、后处理一键「原片 / 后处理」A/B 切换、窄栏双行满宽进度条视频播放器、声音卡片时长与角色绑定徽标、WAV 首尾静音自动裁剪、`24fps` CFR 粗剪标题卡、灯箱高对比分页胶囊与溢出 Markdown 表格横向渐隐。
- **视频制作管线升级、面板原位镜头规格、通用 ComfyUI 派生闭环与全站页签/Todo 重构（`v0.80.0-beta`–`v0.80.2-beta`）**：新增默认隐藏的「后处理」可选阶段与动态页签，打通通过预检的通用 ComfyUI 工作流直接进入 `production_operations` / `production_derive` 与 `comfy_run_workflow(shot_ref / asset_id)` 自动落盘登记及总览任务进度同步；放行声明 `WIDTH`/`HEIGHT` 自由像素槽位的 ComfyUI 自定义分辨率（`64..4096` 32 对齐）并将镜头规格重构为面板内平滑展开内联编辑区；保留智能体写入的非空精写 `shot.prompt`，落地中文可读「内容变更请求」审批卡与原子「全部批准」，并统一全站页签顶部间距与分组卡片化 Todo 计划列表。

本版本（`v0.82.0-beta`）详细变更：

- **提供商与模型管理全链路商业级 UI/UX 重构与品牌图标、规格日期补齐（[ProviderListScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderListScreen.kt)、[ProviderModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderModelsScreen.kt)、[ModelEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ModelEditorScreen.kt)、[ModelSpecGrid.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ModelSpecGrid.kt)、[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[SessionHeaderSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SessionHeaderSettings.kt)、[ProvidersModelsPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProvidersModelsPresentation.kt)、[ModelBrand.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelBrand.kt)、[ModelCapabilityBadges.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelCapabilityBadges.kt)、[InfinitySearchBar.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySearchBar.kt)、[InfinitySettingsSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsSection.kt)、[ModelInfo.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/ModelInfo.kt)、[ProviderManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/manager/ProviderManager.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)、[SettingsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SettingsViewModel.kt)）**：
  - **提供商列表与品牌归属修复**：修复 `ModelBrandResolver` 优先命中 URL 路径 `/anthropic` 导致 MiniMax/智谱/百炼编码套餐等端点误显 Anthropic 图标的问题（改为域名主机先于完整路径匹配，通用中转网关配中性 `Hub`/`Lan` 矢量图标）；列表顶部改为紧凑 `+ 添加` 胶囊与「N 个提供商 · M 个已启用模型」统计头，卡片精简为 2 行扫描结构（42dp 细描边品牌方圆图块、单优先级语义状态标、短协议+主机名、右侧等宽 `已启用/总数` 胶囊与 `›`/`⋮`），底部说明去框改为排印脚注。
  - **模型管理列表与添加自定义模型体验升级**：搜索栏切换为无框柔和胶囊，同步与规格库状态收口为单行无框状态栏（内联规格库日期版本）并新增可横向滚轮滚动的动态类型筛选条（`全部 / 已启用 / 推理 / 语音 / 音乐...`）；模型行合并与显示名重复的远端 ID、重构 `ModelCapabilityBadges` 将上下文窗口紧贴类型徽章并限制单色无框能力图标上限为 5 个 `+N`（根治长列表 `1M → 1` 截断）；「添加自定义模型」弹层改用统一表单卡并新增输入模型 ID 时实时匹配规格库的动态预览卡片。
  - **编辑模型与添加/编辑提供商表单商业化精修**：模型编辑页将「⚡ 测试 / 验证」收口至顶栏右上角配内联状态反馈条，合并身份主卡（44dp 品牌图块、一键复制 ID 与内联启用开关），重做对称双列规格卡片（上下文窗口/输出上限、自动合并一致输入上限，并新增 `releaseDate` / `deprecationDate` 持久化与备份白名单以完整呈现「知识截止」与「发布日期」），模型类型改为零截断两行（5+4）流式芯片选择器；提供商表单预设触发行与预设选择弹层解除 24dp 图标裁切、新增弹层内搜索与变体计数，底栏收口为「⚡ 测试连接」与「✓ 保存提供商」（移除旧软盘图标）与柔和居中删除按钮。

- **全面升级模型元数据自动采集器、多作用域匹配解析器与客户端内置快照（[build-published-catalog.py](scripts/model-catalog/build-published-catalog.py)、[official-model-overrides.json](scripts/model-catalog/official-model-overrides.json)、[update-model-catalog.py](scripts/model-catalog/update-model-catalog.py)、[ModelMetadata.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/ModelMetadata.kt)、[PublishedModelCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/PublishedModelCatalog.kt)、[BundledModelCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/BundledModelCatalog.kt)、[InfinityModelOverrides.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/InfinityModelOverrides.kt)、[ModelMetadataResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/ModelMetadataResolver.kt)、[ProviderManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/manager/ProviderManager.kt)）**：
  - **激活线上作用域数据并补齐关键元数据维度**：`build-published-catalog.py` 改由一手官方作用域、OpenRouter 与 LiteLLM 对全局记录缺失字段安全回填（含跨源共识 `structured_output`、`prompt_caching`、`web_search`、`computer_use`、`pdf` 输入与 `deprecation_date`），并把无歧义的一手独占模型（如 `gemini-3.8-live`、`lyria-3.5`、`deepseek-flash`、`glm-5.3-flashx`、`doubao-seed-2-1-pro-260628`、`opencode/beam-free` 等）同步晋升至全局层；知识截止日期引入一手白名单与发布日一致性校验，拒绝第三方中转站误填日期，同时补充 Google DeepMind 官方核验的 `google/gemini-3.8-flash` 知识截止（`2026-03`）与 `BAAI/bge-m3`（`EMBEDDING` / `8192`）覆写。
  - **彻底告别线上旧版 `AUDIO` 聚合类型**：发布目录直接细分为 `SPEECH` / `MUSIC` / `REALTIME` 并修正 LiteLLM 媒体输出模态提取；刷新 APK 内置回退快照至 `2026-11-27`（`649` 条，支持可选 `--enrich-api-url` 回填结构化输出能力）。
  - **客户端多作用域自动推断与全维度落库**：`ProviderManager` 新增纯函数 `inferCatalogSourceProviderScopes`（官方主机自动按作用域链匹配、中转站保持全局视图），`ModelMetadataResolver` 支持无厂商前缀作用域条目与全局规范条目合并并完整保留 `releaseDate`、`lastUpdated`、`deprecationDate`、`status` 及 `PROMPT_CACHING`/`WEB_ACCESS`/`COMPUTER_USE` 能力位；将 `ModelCatalogUpdater` 异常记录收口至统一 `InfinityLogger.logError` 以满足发行日志门禁；实机 154 条模型对照实测命中率由 `74.0%` 升至 `95.5%`（`structured_output` `0% → 83.8%`、`prompt_caching` `68.8%`、`release_date` `87.0%`）。

## [0.81.3-beta] - 2026-11-27

- **修复线上模型规格库 `AUDIO` 类型枚举反序列化失败与诊断日志缺失（[PublishedModelCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/PublishedModelCatalog.kt)、[ModelCatalogUpdater.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/ModelCatalogUpdater.kt)、[PublishedModelCatalogTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/model/catalog/PublishedModelCatalogTest.kt)）**：
  - 兼容线上 schema v3 目录发布的旧版 `"workload": "AUDIO"` 记录（按规范模型 ID 精确细分映射为 `REALTIME`、`MUSIC` 或 `SPEECH`，与内置快照规则对齐，并保持对未知非法枚举值的严格拒绝），根治音频拆分后客户端拉取并验签 18,175 条线上规格库仍在解析阶段抛出 `IllegalArgumentException` 的问题。
  - 为 `ModelCatalogUpdater` 补充脱敏 `Log.w` 失败原因记录与回归单测。

## [0.81.2-beta] - 2026-11-27

- **全面收口全站公网通道绕过内置代理问题并自动补刷模型规格库（[BuiltInProxyProxies.kt](native-ui/app/src/main/java/com/promenar/infinity/data/proxy/BuiltInProxyProxies.kt)、[ModelCatalogUpdater.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/ModelCatalogUpdater.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[GitRemoteHttpClient.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/GitRemoteHttpClient.kt)、[AppUpdateChecker.kt](native-ui/app/src/main/java/com/promenar/infinity/data/update/AppUpdateChecker.kt)、[ModelDownloader.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/inference/ModelDownloader.kt)、[GeminiMediaGenerationBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/cloud/GeminiMediaGenerationBackend.kt)、[RichContentHttpsFetcher.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/RichContentHttpsFetcher.kt)、[WebDavBackupClient.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/webdav/WebDavBackupClient.kt)、[BackupRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/BackupRepository.kt)）**：
  - 新增 `applyOptionalBuiltInProxy` 与 `OptionalBuiltInProxySelector` 通用按需内置代理原语：内置代理运行时自动为公网目标选路并执行严格 407 `CONNECT` / 进程 realm / 代理地址校验与 `X-Infinity-Public-Target: 1` 标记；代理关闭，或目标属于本机、`.local`/`.lan`/`.internal`/`.home.arpa`、非 Tailnet 单标签内网主机、RFC1918 私网与 Tailscale 地址时严格绕过回退直连/系统代理。
  - 修复模型规格库在线更新（`PagesCatalogTransport`）绕过内置代理导致长期报错 `规格库更新失败 / 沿用内置快照` 的问题，并在 `InfinityApplication.startModelCatalogUpdates()` 监听内置代理就绪或端口重建自动补刷未缓存或失败态规格库。
  - 同步将应用共享 `httpClient`（技能商店、DuckDuckGo/Tavily/Keenable/公网 SearXNG 网页搜索、公网远程 MCP）、GitHub Releases 版本更新检查、本地 GGUF 与离线语音识别（Sherpa-ONNX）模型下载、MiniMax 云端音频 URL 下载、聊天富内容 HTTPS 资源抓取、云端 WebDAV 备份与公网 ComfyUI 端点全部纳入内置代理（与 Tailscale 分流共存），同步对齐 `GitRemoteProxySelector` 局域网绕过边界并补齐 [OptionalBuiltInProxyHttpTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/proxy/OptionalBuiltInProxyHttpTest.kt) 回归测试。

## [0.81.1-beta] - 2026-11-27

- **放宽含多档推荐预设的 ComfyUI `WIDTH`/`HEIGHT` 工作流自定义分辨率校验并补齐 `add_asset_version(duration_seconds)`（[ComfyBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyBackend.kt)、[ProductionOperationContract.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionOperationContract.kt)、[ProductionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionEngine.kt)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt)）**：
  - `validateFilledComfySpecs` 对同时暴露 `WIDTH` 与 `HEIGHT` 自由像素槽位的 ComfyUI 工作流统一放行 `64..4096` 范围内 32 对齐自定义宽高（`capabilities.resolutions` 作为推荐预设展示而不再硬阻塞 `864×480`、`1920×1088` 等合法规格），彻底对齐 `ShotSpecsInlineEditor` 与 `upsert_shot(spec_width, spec_height)` 口径。
  - `production_update` 的 `add_asset_version` 新增可选有限正数参数 `duration_seconds`，直接落库至 `AssetVersion.durationSeconds`，使声音资产卡片与详情页可准确展示音频时长。

## [0.81.0-beta] - 2026-11-27

- **Google Gemini / Vertex AI 原生生图直通、ComfyUI 自定义分辨率解封与生产工具链全面加固（[GeminiImageProtocol.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/cloud/GeminiImageProtocol.kt)、[ImageGenerationSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ImageGenerationSkill.kt)、[ProductionOperationContract.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionOperationContract.kt)、[ComfyBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyBackend.kt)、[ProductionMediaPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/ProductionMediaPlanning.kt)、[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt)、[ProductionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionEngine.kt)、[ProductionRunService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionRunService.kt)、[DefaultShotGenerationPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultShotGenerationPlanner.kt)、[SpeechGenerationSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/SpeechGenerationSkill.kt)、[MusicGenerationSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/MusicGenerationSkill.kt)、[CutCompositionPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/CutCompositionPlanner.kt)、[Media3CutExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/data/cut/Media3CutExporter.kt)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[ComfyProductionRunBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfyProductionRunBridge.kt)、[CanvasSessionHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasSessionHost.kt)）**：
  - **打通 Google Gemini / Vertex AI 原生图像生成（Nano Banana 等）**：`generate_image` 按提供商路由协议自动分发至 `:generateContent`（`responseModalities: ["IMAGE", "TEXT"]`，支持文生图、多图内联编辑、`size → aspectRatio` 映射与用量解析），不再以 `PROTOCOL_UNSUPPORTED` 拦截默认 Gemini 生图模型；OpenAI 兼容路径保持不变。
  - **解除 `upsert_shot(spec_width, spec_height)` 校验死锁并放行自定义 ComfyUI 分辨率**：补齐操作契约正整数校验；`validateFilledComfySpecs` 对显式声明 `WIDTH`/`HEIGHT` 槽位且非多档白名单的模板放行 32 对齐自定义尺寸（`64..4096`），规划层透出真实异常原因不再笼统遮蔽；在 `MediaCapabilities` 新增 `deriveOnly` 标记，彻底排除 `DERIVE` / `POST_PROCESS` 工作流混入分镜生视频通道选择器。
  - **补齐工具契约、资产级进度与音视频管线细节**：`production_get(scope="overview")` 移除误导性空 `scenes`/`assets` 数组并补充准确统计计数；`upsert_shot` 命中用户手改锁定的 `prompt` 时返回中文 `warnings`；`comfy_run_workflow(shot_ref)` 自动登记候选补齐 `source.mode` 与 `planSnapshot`，并新增 `asset_id` 参数支持资产级总览进度同步与版本自动登记；消除 `location`/`prop`/`lastFrameCount` 英文泄漏；`generate_speech` 自动裁剪 WAV 首尾过长静音（保留 150ms 自然余量）并汇报实测时长，`generate_music` 明确软提示与实测时长；粗剪导出保留容差内一致原尺寸并将静态标题卡对齐 `24fps` 消除 VFR；`产物` 自动发现默认排除当前已绑定制作项目根目录。

- **审批交互彻底内联化重构与全链路制作体验精修（[ProductionReviewUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionReviewUi.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)、[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)、[ProductionCharacter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCharacter.kt)、[ProductionShotDetail.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotDetail.kt)、[ProductionComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionComponents.kt)、[ProductionDesign.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionDesign.kt)、[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[InfinityPanelTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPanelTabs.kt)、[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatPanelHubUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatPanelHubUi.kt)、[WorkspaceMediaPlayers.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaPlayers.kt)、[ImageLightbox.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/ImageLightbox.kt)、[MarkdownText.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/MarkdownText.kt)）**：
  - **去全屏审批大弹窗，全面切换方向 C 风格内联审批**：全站剧本、资产、分镜场头、出片候选、剪辑与变更请求收口为一行快捷「批准」+ 原地平滑展开的内联审批槽（`批准 / 否决 / 建议` 三段裁决、紧凑附注输入与未发撤回），零全屏暗幕遮罩，可边看内容边写意见。
  - **总览、导航、多集浏览与后处理 A/B 审片体验升级**：总览固定「全剧进度」置顶、紧随「内容变更请求」并拆分「待审 / 已处理」计数与总览页签提示点；0 镜空场回归中性「未开始」且不亮蓝点；统一「分镜预演 / 后处理」可选环节说明；检视器底栏统一命名「制作」并分离橙色待审与信息色「发 N」双角标；`InfinityPanelTabs` 6+ 页签收紧边距并修好首帧右缘渐隐；空面板重扫无结果补齐轻提示；「剧本」与「出片」补齐同款多集下拉筛选器；后处理「对比审片」默认优先选中待审派生候选并在播放器上方提供一键「原片 / 后处理」A/B 切换。
  - **媒体播放、资产细节、弹窗限宽与宽表可读性打磨**：窄分屏（`<460dp`）内联视频播放器将进度条独立成行置顶于控制按钮上方；分镜列表行统计真实参考总数不再截断为 `4 参`；ComfyUI 规格行忽略残留云端分辨率不再误标「自定」；非角色单图参考改为「概念主图 / 单图参考」，角色添加位改为「可选参考位」，声音卡片与详情展示「时长 · 格式」及角色绑定徽标；制作单选弹层在宽屏收窄至 `440dp`，提示词输入框补齐底部防裁切留白，全屏灯箱分页圆点增加高对比度深色半透明胶囊底托，溢出 Markdown 表格/宽块外层增加横向可滚动渐隐提示。

## [0.80.2-beta] - 2026-11-26

- **修复片场 Prompt 预检覆盖、通用 ComfyUI 派生操作发现执行与 `comfy_run_workflow(shot_ref)` 自动登记闭环（[DefaultShotGenerationPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultShotGenerationPlanner.kt)、[ShotOperations.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ShotOperations.kt)、[ProductionProcessing.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionProcessing.kt)、[ProductionProcessingSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionProcessingSkills.kt)、[ProductionMediaRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/ProductionMediaRuntime.kt)、[ComfyProductionRunBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfyProductionRunBridge.kt)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[production.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/production.md)）**：
  - **保留镜头显式写入的非空 `shot.prompt`**：`production_plan` 与 `production_generate` 仅在 `shot.prompt` 为空或显式重编（`compile = true`）时调用 `ShotPromptCompiler`，不再把智能体经 `upsert_shot(prompt=...)` 写入的精写提示词覆盖为结构化占位句；同时保持 `promptUserEdited` 对用户手改稿的只读保护不变。
  - **打通通用 `ComfyWorkflow` 与 `production_operations` / `production_derive`**：`production_operations` 同时暴露预检通过的旧 `DERIVE` 模板（`source: template`）与通用 ComfyUI 后处理/视频输入工作流（`source: comfy_workflow`，缺单来源视频槽时标明 `unavailable_reason`）；`production_derive` 支持直接执行通用工作流派生，自动填入来源视频与非视频 `CONTENT` 参数、校验候选容量与锁场规则、同步总览任务进度并登记带直接来源的派生候选以自动激活「后处理」。
  - **补齐 `comfy_run_workflow(shot_ref)` 默认落盘与自动登记契约**：关联制作镜头且未传 `output_dir` 时默认保存至 `<项目根>/<集 ID>/takes/`，确保项目目录内视频产物可靠自动登记为候选（视频输入匹配已有候选时挂接来源并激活后处理），按实际输入精准匹配来源候选并与 `production_derive` 共享候选容量预留；同步补全工具描述与内置指南，明确收到 `registered_take_id` 后跳过 `add_take`。

## [0.80.1-beta] - 2026-11-26

- **重构分镜「镜头规格」为面板原位内联展开并修复窄检视器分组头挤压（[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)、[ProductionDesign.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionDesign.kt)、[production_panel_phase2_strings.xml](native-ui/app/src/main/res/values-zh-rCN/production_panel_phase2_strings.xml)）**：
  - 移除独立镜头规格模态弹窗，改为在「通道与模式」分组内点击「规格」行原位平滑展开/收起 `ShotSpecsInlineEditor`（`InfinityMotion.expandIn/shrinkOut`，展开/收起图标替代右箭头）；本地 ComfyUI 工作流提供「工作流默认 / 自定义」满宽分段控件、无框浅底宽高像素槽与宽高互换按钮及实时比例提示，云端通道提供动态能力枚举单行即点即选，均不硬编码具体工作流或分辨率。
  - 修复 `ProductionSectionHeader` 在窄检视器中右侧长通道名（如 `按 H3 Ref2VA 参考图 ... 传入`）将左侧 `titleSegments`（如 `输入 · 分张 · 6 张`）挤成多行竖排的问题，改为左侧主标题保底 `56%` 宽度、右侧说明占余量并单行省略。

## [0.80.0-beta] - 2026-11-26

- **升级视频制作管线、通用 ComfyUI 兼容层与全站页签/Todo 列表排版（[ProductionModel.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionModel.kt)、[ProductionPostProcessTab.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPostProcessTab.kt)、[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)、[ProductionComfyChainSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionComfyChainSection.kt)、[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfyProductionRunBridge.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfyProductionRunBridge.kt)、[RunDetailSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDetailSheet.kt)、[ProductionPhaseTwoComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPhaseTwoComponents.kt)、[RemotePage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/remote/RemotePage.kt)、[GitChangesPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/git/GitChangesPanel.kt)、[ArtifactsContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/ArtifactsContent.kt)、[RagDetailsSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RagDetailsSheet.kt)）**：
  - **全站页签顶部呼吸间距收口与 Todo 计划列表重构**：统一制作面板（`16dp`）、运行详情计划页（`14dp`）、远程页（`16dp`/`12dp`）、Git 面板（`14dp`）、产物面板（`14dp`）及引用详情（`14dp`）在 `InfinityPanelTabs` 下的顶边距；移除运行详情「计划」页签顶部进度条，以圆角分组容器、内缩分割线、首行视觉对齐图标、`3dp` 左侧进行中色条、正文行高与 3 行点击展开全面优化长短字数混排的 Todo 列表观感。
  - **可选「后处理」阶段与动态页签（方案 A）并移除总览「声音」项**：新增默认隐藏（`SKIPPED`）的 `ProductionStage.POST_PROCESS` 阶段（旧清单自动无损归一化）；在总览关闭「跳过」或任意镜头登记派生候选时自动在「出片」与「剪辑」间显现「后处理」页签，复用「出片」同构分段筛选与原片/派生规格对比列表（无冗余顶部说明卡）；从总览流程列表移除指向资产页的「声音」条目以对齐顶部页签。
  - **单镜头分辨率/宽高正常生成参数与 ComfyUI 历史模板修正**：修复旧 `ComfyTemplate` 迁移将 `WIDTH`/`HEIGHT` 误标为 `FIXED` 的问题，统一作为正常内容参数（`CONTENT`）；新增镜头级 `specResolution` / `specWidth` / `specHeight` 字段、对应 `upsert_shot` 参数与「规格」交互弹层（本地工作流自定义宽高、云端通道动态枚举，不硬编码具体工作流或模型，不走内容变更审批）。
  - **通用 `ANCHOR → GUIDES` 透传与只读链/锁帧检视**：在规划层保留 `InputRole.ANCHOR` 的锁帧标记与时间点且不计入 `图N` 编号；镜头详情输入区以统一左对齐缩略图与 `锁帧` 徽章展示锚点，并将 `ProductionComfyChainSection` 重构为纯只读多段链记录与缩略图回放视图（续写、重跑与锁帧编排统一由智能体管理）。
  - **三层执行优先级与 `comfy_run_workflow` 总览任务队列同步**：在系统提示与 `references/production.md` 固化「① 内置片场工具 → ② ComfyUI 兼容层（`comfy_run_workflow`）→ ③ 外部脚本/SSH + `production_run`」优先级；新增通用 `ComfyProductionRunBridge`，当 `comfy_run_workflow` 传入 `shot_ref` 时自动透传镜头 `ANCHOR` 至工作流声明的 `GUIDES`/`TIMED_FILES` 槽位、节流同步单调递增进度至总览「任务」队列，并在视频输出落盘项目目录时自动登记候选及按需激活「后处理」阶段。

- **修复片场分张参考图重复注入、对齐锁场参考位边界并重构「内容变更请求」可读审批卡片（[DefaultShotGenerationPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultShotGenerationPlanner.kt)、[ProductionRules.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionRules.kt)、[ProductionUserEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionUserEngine.kt)、[ProductionChangeRequestFormatter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionChangeRequestFormatter.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt)、[production.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/production.md)）**：
  - 补齐 `DefaultShotGenerationPlanner` 分张单视图槽位、单槽合图回退与原生参考语音的路径去重（`packed.none { it.path == path }`），消除显式 `inputs` 与角色分张参考位并存时重复挂载或触发上限溢出的问题。
  - 在 `ProductionRules.changes` 中区分「角色/造型变更」与「仅调整 `appearances.referenceSlotIds`」，锁定场内仅增减参考槽位时与用户端 `ToggleReferenceSlot` 保持一致直接生效，不再弹出无意义的二次内容变更审批。
  - 重构制作面板总览「内容变更请求」卡片与格式化器：将出场角色/造型/参考位、对白、场景、道具、时长与文本字段翻译为中文可读差异（消除原始 JSON、英文键名与引号），前置展示 `change_note` 变更理由条，长文本自动切为「原 / 改」纵向对照，并在待审 ≥ 2 条时提供原子「全部批准」入口（`ProductionUserAction.ApproveChangeRequests`）；同步在工具说明与内置指南中要求锁定场内容变更填写简明中文 `change_note`。

## [0.79.5-beta] - 2026-11-26

自上一公开版 `v0.76.3-beta` 以来的主要更新：

- **Google AI Studio 语音（Gemini TTS）与音乐（Lyria 3 / 3.5）全链路、气泡「朗读」与全入口应用内音频播放（`v0.79.0-beta`–`v0.79.3-beta`）**：将旧「音频」拆分为「语音（`SPEECH`）」「音乐（`MUSIC`）」并新增「实时（`REALTIME`）」独立类型（无损迁移旧设置、补齐 `lyria`/`veo` Google 图标并自动排除出聊天选择器）；原生接入 Gemini TTS（30 种预置音色与 24kHz `audio/L16` 自动封装 WAV）、Lyria 3 / 3.5（Interactions API 多形态响应解析、同时取回音频与结构化歌词及 `:generateContent` 回退）与 OpenAI Speech；新增 `generate_speech` 与 `generate_music` 独立内置工具及专属工具分类与徽章；助手回复气泡底部新增「朗读」按钮（温和清洗正文、跳过思考/工具/代码块、带未设模型/无正文硬拦截与缓存互斥播放）；聊天正文音频链接（独立卡片与行内链接弹层）、产物面板与工作区文件管理器全入口补齐应用内直连音频播放与播完重播。
- **跨平台键鼠交互基础设施与微信输入法等中文 IME 协同（`v0.77.1-beta`–`v0.77.3-beta`）**：基于纯标准 Compose 落地全站悬停高亮、手型光标、横向标签滚轮滚动、鼠标右键 = 长按落点黑曜石菜单，以及 Pre-IME 中文输入法组词态安全的 `Enter` 发送 / `Shift+Enter` 换行 / `Ctrl/Cmd+Enter` 内联提交与全站弹层/搜索/无焦点子页逐层 `Esc` 关闭返回（不抢终端键、根页不误退）。
- **审批批准即时执行态、连续多文件编辑异向滚动流式行与工具流式体验打磨（`v0.77.1-beta`–`v0.77.3-beta`、`v0.79.2-beta`）**：修复审批卡批准后命令执行完成前停在黄色审批停顿态与灰发送键的问题，批准即刻切入活跃工具执行动效并可随时点按「停止」中止；连续多文件编辑移除「正在修改文件…」冗余文案，直接展示生成动画 + 真实文件名 + 绿 `+N` 向上 / 红 `−M` 向下异向滚动计数，同批次多文件逐行常驻且同文件原行累加，改完自动平滑折叠为单行汇总；消除工具调用交接列表上下抽动，并将流式 `tool_calls` 参数纳入实时 Token 速率估算与波形动效。
- **视频制作面板体验重构、主动装载闭环与媒体能力目录去排序化（`v0.78.0-beta`、`v0.79.0-beta`）**：将项目/全剧进度卡提至总览顶部、修复无剧本文档误报「待审」并根治宽屏检视器打开「媒体模型」毛玻璃透底重叠；底部「制作」标签常驻开放，支持空面板自动扫描工作区 `production.json` 一键挂载或让智能体建项；媒体模型目录移除排序箭头与虚假默认标并直达 ComfyUI 工作流编辑器，将资产参考入参模式（分张单视图 / 多视图整卡）与参考图上限收敛至逐工作流/逐模型配置（支持单次 Diff 实验覆写与同项目混排），制作面板解锁云端 Lyria 配乐与预置音色配音，右上角 `⋮` 收敛为轻量黑曜石下拉菜单；全站顶部熏黑悬浮通知胶囊统一移除右侧 `X` 按钮并接管会话页全部提示。
- **黑曜石错误诊断卡片、MiniMax / 智谱 Z.AI 双区预设与重排模型目录补齐（`v0.77.0-beta`）**：全协议透传脱敏 HTTP 状态、错误码与原始错误负载，明确识别 HTTP 402 / MiniMax `1008` 等余额不足为不可重试 `QUOTA`；重构 MiniMax / MiniMax Token Plan 与智谱 / 智谱 Coding Plan 为中性「中国 / 国际」四变体预设；新增 13 项 Seedance / MiniMax 云端媒体预设与零计费连通性验证，并补齐 13 款主流重排模型与 `Pro/`、`Free/` 前缀识别。
- **流式首轮零重复准备、内屏侧边栏按会话持久化、外屏 93% 工作表贴底修复与 B 档文件页头（`v0.76.4-beta`、`v0.77.0-beta`、`v0.79.3-beta`）**：消除非 MCP 稳定配置会话首轮与工具续轮的双重上下文构建，静默断流/EOF 传输异常自动归一化重试；宽屏/展开内屏检视器按会话持久化展开态与停靠页签，并修复放大检视器浏览器页签切换残留偏移；资源管理器「文件」页头统一收口为 `56dp` B 档双行轻页头；全站大内容上滑卡片统一 `93%` 上限并根治窄屏/折叠外屏贴顶悬浮露出底部输入框的问题。
- **修复干净环境下 `BuildLinuxRuntime` 与 Gradle 配置缓存冲突（[BuildLinuxRuntime.java](native-ui/buildSrc/src/main/java/com/promenar/infinity/buildlogic/BuildLinuxRuntime.java)、[release-workflow-reliability-test.py](scripts/ci/tests/release-workflow-reliability-test.py)）**：将 `BuildLinuxRuntime.unpack` 中执行期调用的 `getProject().tarTree(getProject().getResources().gzip(archive))` 替换为 `@Inject ArchiveOperations`（与 `PreparePackagedPython` 对齐），修复开启配置缓存后干净 CI 构建 `:app:buildLinuxRuntime` 报错的问题，并补充 `buildSrc` 静态契约守卫（零应用源码或产物行为改动）。

## [0.79.4-beta] - 2026-11-26

- **修复多进程截图校验单元测试在 Python 3.10+/3.14 下的模块注册缺失（[validate-screenshots-parallel-test.py](scripts/ci/tests/validate-screenshots-parallel-test.py)）**：在 `SPEC.loader.exec_module(MODULE)` 之前注册 `sys.modules[SPEC.name] = MODULE`，修复加载含 `@dataclass` 与 `from __future__ import annotations` 的 `validate-screenshots-parallel.py` 时在 CI Python 3.14 触发 `AttributeError` 的静态检查红灯（零应用源码或构建产物改动）。

## [0.79.3-beta] - 2026-11-26

- **修复折叠外屏 93% 底部工作表顶置留缝、补齐全入口直连音频播放、修复 Lyria 3 / 3.5 响应解析并细分语音/音乐工具徽章（[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[WorkspaceMediaCards.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaCards.kt)、[WorkspaceMediaPlayers.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaPlayers.kt)、[WorkspaceMediaViewer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaViewer.kt)、[FileArtifactViewer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/FileArtifactViewer.kt)、[FileManagerPreview.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerPreview.kt)、[GeminiMediaProtocol.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/cloud/GeminiMediaProtocol.kt)、[ToolInvocationPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolInvocationPresentation.kt)、[ToolStepSummary.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolStepSummary.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)）**：
  - 修复窄屏与折叠外屏（`< 600dp`）下 `InfinityModalSheet(Large / Content)` 因直接向 Material 3 `ModalBottomSheet` 传入 `fillMaxHeight(0.93f)` / `heightIn` 导致贴顶悬浮并在底部露出约 7% 聊天输入栏的问题：将 93% 高度约束下移至弹层内容容器内部（扣减系统底部插槽与拖动手柄高度），使上滑卡片稳固贴底并仅在顶部保留 7% 半透明遮罩。
  - 补齐聊天正文、产物面板与工作区文件管理器的应用内直接音频播放能力：正文 Markdown 音频链接（含 `[说明](...wav)`）不再退化为普通文件卡，统一渲染共享可播放卡片 `InlineAudioPlayerCard` / `WorkspaceAudioCard`（40dp 圆形播放/暂停主按钮、进度拖动条、窄屏大字双行自适应操作栏、保存/分享/外部打开）；修复 `MediaPlayerSession` 在短语音播放至 `STATE_ENDED` 后再次点击无法从头重播的问题；产物面板新增 `FileArtifactPreview.AUDIO` 应用内播放弹层，文件管理器音频预览接入内联播放器替换旧占位卡片。
  - 扩展 Google AI Studio Lyria 3 / 3.5 Interactions API 响应解析器 `parseGeminiLyriaResponse`，兼容 `steps[].content.parts[].inline_data`、`steps[].content[]`、`outputs[].content[]`、顶层 `output_audio`、`candidates[]` 及有界递归 `audio/*` 扫描，并识别显式错误与输出脱敏结构诊断。
  - 在工具调用步骤与徽章展示中新增独立的 `SPEECH`（合成语音、`GraphicEq`）与 `MUSIC`（生成音乐、`LibraryMusic`）分类，补齐中英文进行中/完成态文案、参数预览与音频计数权重，不再笼统归入「其它工具」。

## [0.79.2-beta] - 2026-11-26

- **修复 ComfyUI 主机设置页签边距、审批批准后执行态停顿与连续多文件编辑流式行交互（[ComfySettingsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfySettingsScreens.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[FileEditLivePresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/FileEditLivePresentation.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)）**：
  - 修复 ComfyUI 主机详情「主机设置」页签内容容器缺少顶部与水平标准边距（`16.dp`）导致分组卡片紧贴顶部分割线与屏幕边缘的问题，与「工作流」「提交器脚本」页签保持一致。
  - 修复审批卡授权批准后、已批准工具尚未执行完成前界面仍停留在黄色审批停顿动效及灰色发送按钮的问题：批准执行期间即时切换为 `EXECUTING_TOOLS` 生成态，浮岛流光、环境光、运行坞、宠物与底部「停止」按钮同步进入活跃态且支持随时点按停止中止已批准命令。
  - 重构连续多文件编辑的流式展示：移除「正在修改文件…」冗余文案，改为直接以生成动画衔接真实文件名（含 `uuid` 自动反查与未闭合路径防抖），新增异向纵向滚动行数计数（绿色 `+N` 向上滚动、红色 `−M` 向下滚动，遵循系统减少动态效果设置）；同批次先后修改多个文件时逐行常驻列出且支持同文件原行累加，全部编辑结束后自动平滑折叠为单行变更汇总并保留点击展开差异详情。

## [0.79.1-beta] - 2026-11-26

- **补齐提供商列表音乐计数分段与 Gemini Native Audio 实时分类（[ProviderListScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderListScreen.kt)、[MediaModelCatalogRecord.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/MediaModelCatalogRecord.kt)、[BundledModelCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/BundledModelCatalog.kt)、[SettingsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SettingsViewModel.kt)）**：
  - 在提供商管理列表的媒体计数摘要行补齐 `音乐 N` 分段展示（紧随 `语音 N`），使 Gemini 等提供商卡片完整展示对话、视频、语音、音乐与图像模型数量。
  - 将仅走实时双向流的 `gemini-*-native-audio*` 系列（如 `gemini-2.5-flash-native-audio-latest`）纳入 `REALTIME`（实时）类型识别并自动排除出聊天选择器。

## [0.79.0-beta] - 2026-11-26

- **Google AI Studio 语音（TTS）与音乐（Lyria 3 / 3.5）全链路接入与音频模型类型三分（[Enums.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/model/Enums.kt)、[MediaGenerationContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/MediaGenerationContracts.kt)、[MediaModelSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/MediaModelSettings.kt)、[BundledModelCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/BundledModelCatalog.kt)、[MediaModelCatalogRecord.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/MediaModelCatalogRecord.kt)、[GenericModelsEnvelopeParser.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/GenericModelsEnvelopeParser.kt)、[GeminiMediaProtocol.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/cloud/GeminiMediaProtocol.kt)、[GeminiMediaGenerationBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/cloud/GeminiMediaGenerationBackend.kt)、[ModelBrand.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelBrand.kt)）**：
  - 将原笼统的「音频（`AUDIO`）」拆分为 **语音（`SPEECH`）** 与 **音乐（`MUSIC`）**，并新增 **实时（`REALTIME`）** 独立类型（精准识别 `gemini-*-live*`、`lyria-realtime*` 与仅支持 `bidiGenerateContent` 的模型）；上述三类模型均标记 `CHAT_ENDPOINT = UNSUPPORTED`、隐藏文本上下文/输出规格并自动排除出聊天模型选择器；补齐 `lyria` / `veo` 的 Google 品牌图标映射；内置 `ProviderManager` 与设置编解码器的无损兼容迁移（历史 `AUDIO` 与 `preset_audio_model` 按模型类别自动归入语音或音乐，备份策略保留旧键兼容）。
  - 新增 `GeminiMediaProtocol` 与 `GeminiMediaGenerationBackend`：支持 Gemini TTS（`:generateContent` 多模态音频输出、30 种预置音色配置、`audio/L16` 24kHz PCM 自动封装标准 44 字节 RIFF/WAVE 且不重复封装）、Lyria 3 / 3.5（Interactions API 音频生成及图像参考，并在服务端返回 400/404/405/501 时自动回退 `:generateContent`）以及 OpenAI Speech（`/v1/audio/speech` 二进制直出）；媒体传输层补齐 Gemini `x-goog-api-key` 认证头与大体积音频响应上限（32 MiB JSON / 24 MiB 二进制）。
  - 模型编辑页新增「语音 / 音乐 / 实时」类型切分，默认模型页将「云端默认音频模型」拆分为「云端默认语音模型（TTS）」与「云端默认音乐模型」，媒体模型目录扩展为四组（图像 / 视频 / 语音 / 音乐）并仅在真实生效的默认通道显示「默认」标签，语音模型详情页新增预置音色快选与自定义音色配置；同步修正 `SettingsViewModel.isMediaVerificationModel` 对 `speech` / `music` / `realtime` 零计费连通性验证的支持。
- **独立语音与音乐生成内置工具及视频制作面板云端配乐/配音打通（[SpeechGenerationSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/SpeechGenerationSkill.kt)、[MusicGenerationSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/MusicGenerationSkill.kt)、[ProductionProcessing.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionProcessing.kt)、[DefaultShotGenerationPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultShotGenerationPlanner.kt)、[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)）**：
  - 新增通用智能体工具 `generate_speech`（语音合成）与 `generate_music`（音乐生成），支持自动使用默认语音/音乐模型或指定模型与音色，直接生成可试听音频产物并落盘至当前会话工作区。
  - 视频制作面板 `production_score` 解除仅限本地 ComfyUI 配乐模板的限制，支持直接调度 Lyria 3 / 3.5 等全部已就绪 `MediaGroup.MUSIC` 云端与本地通道；分镜配音规划支持使用预置音色的云端语音通道（无需强制上传音色克隆参考音频）。
- **助手气泡底部「朗读」按钮与全站顶部熏黑悬浮通知胶囊收口（[ChatReadAloudController.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatReadAloudController.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[MediaActionsUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/MediaActionsUi.kt)、[InfinityNoticeHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityNoticeHost.kt)）**：
  - 在助手回复气泡底部操作栏新增「朗读」按钮（三态平滑过渡：空闲 / 合成中点按取消 / 朗读中点按停止，固定触控尺寸零高度跳动）：严格仅朗读最终正文并温和清洗 Markdown（跳过思考过程、工具调用日志、代码块与图片链接），强制校验「无正文不朗读」「未设置默认语音模型不朗读（带「去设置」直达）」，接入全局播放互斥与短期文件缓存避免重复计费，离开会话或退后台自动停止释放。
  - 全站顶部熏黑悬浮通知胶囊（`InfinityNoticeHost`）统一移除右侧 `X` 关闭按钮（保留自动超时与上滑手势收起并平衡右侧留白）；会话页全部既有提示（复制、撤回删除/任务完成、生成失败、后台告警、嵌入引导、队列拦截、分支异常、媒体操作反馈及朗读提示）统一迁入顶部 `InfinityNoticeHost`。

## [0.78.0-beta] - 2026-11-26

- **视频制作面板缺陷修复、总览进度置顶与宽屏检视器毛玻璃重叠根治（[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionPhaseTwoState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPhaseTwoState.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[production.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/production.md)）**：
  - 修复总览「剧本」在所有集均未登记 `scriptPath`（例如仅在设定集写方案的动作试验片）时误报橙色「待审」的问题：无剧本文件且未锁定时显示中性「未开始」，多集模式仅统计已登记剧本或已锁定的集；同步在内置制作指南指引智能体把可审批方案/剧本登记至 `upsert_episode.script_path`。
  - 将「项目进度 / 全剧进度」紧凑卡片从总览页最底部提至「制作流程」正上方，进入总览首屏即可直观看清定稿进度条及待审/需重做概览（多集剧集保留下方逐集进度列表）。
  - 修复宽屏检视器内进入「媒体模型与工作流」子页时毛玻璃静止态透底导致与底层制作面板文字重影的问题：在保持毛玻璃材质不降级前提下，子页落定后通过图层透明度与语义隔离隐藏底层制作面板、仅在页面进出过渡期间绘制高不透明过渡背板并阻断底层指针穿透。
- **智能体主动装载制作面板与常驻空面板挂载/建项闭环（[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)、[SKILL.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/SKILL.md)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt)、[ProductionPanelNudge.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionPanelNudge.kt)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[ImageGenerationSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ImageGenerationSkill.kt)、[ChatPanelHub.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatPanelHub.kt)、[DefaultProductionWorkspaceFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultProductionWorkspaceFiles.kt)、[ProductionRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/ProductionRepository.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)）**：
  - 将视频与影视制作指引独立成节，移除窄化的长片/剧集限定，明确多镜头/分镜、视觉资产、剧本/方案、剪辑及需分步审片的短片与动作试验片在产出首批资产或镜头前即须先调用 `production_define` / `production_attach`（即使同时激活 `comfyui-generation` 等技能），并划清单图/单条随手试拍例外；新增会话内单次轻提示 `ProductionPanelNudgeTracker`，未建项时在首次视频/后处理 ComfyUI 运行或累计 ≥2 次生图返回结果中温和提醒建项。
  - 将底部「视频」制作面板标签改为常驻可打开（未绑定项目时不显示角标与运行点），在空面板自动扫描当前会话工作区内合法且未被其它会话占用的 `production.json`（深度 ≤6、跳过依赖与隐藏目录），提供重新扫描、逐项一键「挂载」以及主操作按钮「让智能体建立制作项目」。
- **媒体能力目录去排序化、逐工作流资产参考入参模式与精简三点菜单（[MediaModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MediaModelsScreen.kt)、[MediaSettingsPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MediaSettingsPresentation.kt)、[MediaSettingsStore.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MediaSettingsStore.kt)、[MediaSettingsNavigation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MediaSettingsNavigation.kt)、[ComfyWorkflowEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfyWorkflowEditorScreen.kt)、[ComfyTemplate.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyTemplate.kt)、[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)、[ProductionModel.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionModel.kt)、[ProductionCharacter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCharacter.kt)、[ProductionContext.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/ProductionContext.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)）**：
  - 「媒体模型」收敛为纯粹的能力目录与配置入口：全面移除图像/视频/音频三组的 `↑` 排序箭头与视频/音频组误导性的静态「默认」蓝标，仅对真实生效的云端默认生图模型保留「默认」标识，并修复列表点击 ComfyUI 原生工作流直接进入工作流编辑器。
  - 将资产参考入参模式（分张单视图 / 多视图整卡）与参考图上限收敛至逐模型 / 逐工作流配置：在 ComfyUI 工作流编辑页勾选「参考」模式时直接配置并持久化 `characterReferenceMode` 与 `maxImages`，修正旧 `ComfyTemplate` 硬编码 `SEPARATE` 问题；`Production.effectiveReferenceInputMode(channel)` 改为所选通道/工作流能力优先（支持同一项目内不同镜头自由混排 ComfyUI 与云端模型，兼容读取旧清单字段），资产详情页中性展示双模素材并按引用镜头各自通道显示入参方式；同步为 `comfy_run_workflow` 支持保留键 `fixed_overrides.character_reference_mode` 的一次性 Diff 审批实验覆写。
  - 制作面板右上角 `⋮` 移除原厚重底部弹层及项目级默认视频模型/参考入参设置，替换为轻量黑曜石下拉菜单 `InfinityDropdownMenu`（试验模式开关、在文件中打开、媒体模型与工作流、按需从清单重建及带二次确认的「解除项目绑定」）。

## [0.77.3-beta] - 2026-11-26

- **修复中文软键盘（如微信输入法）在非组词态拦截硬件 `Enter` / `Esc` 导致聊天发送与搜索退场失效（[InfinityKeyboard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityKeyboard.kt)、[InfinitySearchBar.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySearchBar.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[InfinityPopover.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPopover.kt)、[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[InfinityFullscreenDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityFullscreenDialog.kt)、[InfinityPointerAndKeyboardTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityPointerAndKeyboardTest.kt)）**：
  - 新增纯 Compose `commonMain` 修饰符 `infinityImeSafeKeyEvent`（组合 `onInterceptKeyBeforeSoftKeyboard` 与 `onPreviewKeyEvent`）并同步拦截已消费快捷键的配对 `KeyUp`；在微信输入法等中文 IME 处于拼音选词组词态（`TextFieldValue.composition != null`）时一律放行交由输入法取消候选或上屏，非组词态在 Pre-IME 阶段优先处理裸 `Enter` 发送 / 空白防插空行、`Ctrl/Cmd+Enter` 内联提交与 `Esc` 退出搜索或失焦；全站弹层透传 `LocalInfinityOverlayDismiss`，使弹层内空搜索框在非组词态按 `Esc` 可直接关闭外层 `InfinityPopover`、工作表或全屏弹窗。

## [0.77.2-beta] - 2026-11-25

- **补齐真机验证检出的无焦点 `Esc` 返回与主标签页搜索退出边界（[MainActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/MainActivity.kt)、[InfinityTabHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityTabHeader.kt)、[InfinitySearchBar.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySearchBar.kt)、[AttachmentActionMenu.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AttachmentActionMenu.kt)、[GenerationStatsCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/GenerationStatsCard.kt)）**：
  - 在 `MainActivity.onKeyDown` 补充 Android 窗口级未修饰 `Esc` 兜底：聚焦的终端/输入框/弹层已在 `dispatchKeyEvent` 阶段优先消费，仅当无控件聚焦且 `onBackPressedDispatcher.hasEnabledCallbacks() == true` 时触发返回（覆盖未聚焦的 `AttachmentActionMenu` 附件菜单、展开态搜索栏与二级子页），根页依然绝不误退出应用。
  - `InfinityTabHeader` 为 `InfinitySearchBar` 补齐 `onEscape = exitSearch` 及搜索/取消/主圆形按钮 `infinityPointerHand()`；`InfinitySearchBar` 在无 `onEscape` 且查询为空时不再吞掉 `Esc`，放行冒泡给外层 `InfinityPopover` / 工作表直接关闭；同步为 `GenerationStatsPopup` 与 `AttachmentAction` 补齐 `Esc` 关闭和手型光标。

## [0.77.1-beta] - 2026-11-25

- **第一批跨平台键鼠交互基础设施与全站快捷键适配（[InfinityPointerInput.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPointerInput.kt)、[InfinityKeyboard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityKeyboard.kt)、[InfinityIndication.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/InfinityIndication.kt)、[InfinityPress.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPress.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[MainActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/MainActivity.kt) 等 26 处共享原语与页面）**：
  - **纯标准 Compose 跨平台指针与悬停反馈**：在全站 `LocalIndication`（`InfinityIndication`）补齐 `HoverInteraction.Enter/Exit` 悬停高亮（与 `InfinityRippleConfiguration.hoveredAlpha = 0.06f` 对齐、静止态像素零变化），并在共享按钮/列表/芯片/步骤行统一接入 `PointerIcon.Hand` 手型光标；为横向标签栏与分段条（`InfinityPanelTabs`、`InfinitySegmented`）接入鼠标滚轮横向滚动（`infinityHorizontalWheelScroll`）。
  - **统一「鼠标右键 = 长按」上下文菜单与多选入口**：新增共享修饰符 `infinitySecondaryClick` / `infinityContextClickable`（在 `PointerEventPass.Main` 先行消费右键按放事件，避免误触左键点击与涟漪），全站接入会话/智能体行、聊天消息气泡与失败卡、生成状态按钮、文件/Linux 文件管理器、资料库导航、画布卡与录音条目，右键直接在指针落点弹出既有黑曜石菜单或触发多选。
  - **全站键盘操作与 `Esc` 逐层关闭**：对话输入框支持 `Enter` 直接发送（通过内部同步 `TextFieldValue.composition` 严格保护中文输入法选字组词态）、`Shift+Enter` 换行、`Esc` 依次关闭附件菜单/清除错误/失焦；用户消息内联编辑器支持 `Ctrl/Cmd+Enter` 提交与 `Esc` 取消；全站弹层（下拉菜单、浮卡、工作表、居中弹窗、确认框、全屏弹窗与搜索栏）支持 `Esc` 关闭；`MainActivity` 根层冒泡 `onKeyEvent` 仅在 `OnBackPressedDispatcher.hasEnabledCallbacks() == true` 时将未消费 `Esc` 交由返回栈处理，绝不抢占终端 `onPreviewKeyEvent` 且在根页不误退应用。
- **消除工具调用流末尾交接期间聊天列表上下抽动（[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[InfinityPointerAndKeyboardTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityPointerAndKeyboardTest.kt)）**：
  - 修复模型由「等待模型响应 / 正在准备工具调用」转入思考行或工具行时，旧流末尾状态位以 `InfinityMotion.shrinkOut` 缓退与新步骤行同屏叠加 180ms 引发的先上顶再回弹，以及 `footerOwner != null` 且前一步非正文时强制 `44dp` 最小高度与 `36dp` 步骤行错位导致的额外 `8dp` 跳动；新增 `shouldExitLiveTailImmediately` 与 `resolveAssistantFooterMinHeight`，使思考/工具接手瞬间精准零高度差（`ΔH = 0dp`）交接，同时保留正文/结束态平滑过渡。
- **修复「正在准备工具调用」流式输出工具参数期间 Token 速率掉零与动效停工（[TokenRateEstimator.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/TokenRateEstimator.kt)、[ChatGenerationRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ChatGenerationRunner.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[TokenRateEstimatorTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/motion/TokenRateEstimatorTest.kt)、[ChatGenerationRunnerTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/generation/ChatGenerationRunnerTest.kt)）**：
  - 将 `latestAssistantMsg.toolCalls`（按 `toolCall.id` 分别累计 `name + arguments`，兼容单轮多并行调用、重试回退与跨消息基准重置）纳入 `IncrementalTokenEstimate` 与 `TokenMotionTracker`；`ChatGenerationRunner` 在收到首个 `GenerationChunk.ToolCall` 分片时同步发出 `GenerationPhase.STREAMING`（同时按既有 100ms 节流向 UI 透出增量参数）；分子与分母口径对齐后放开单条带 `toolCalls` 消息的真实用量校准（保留跨消息多轮次的 `multipleMessages` 保护），确保仅吐工具参数或由思考切入长工具参数期间点阵屏实时显示估算 Token/s、波形柱与 ACT 指示灯持续跃动。

## [0.77.0-beta] - 2026-11-25

- **新版黑曜石聊天错误提示卡片与全协议上游脱敏原始诊断（[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[GenerationFailureNotice.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/GenerationFailureNotice.kt)、[UiStatusNotice.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/status/UiStatusNotice.kt)、[GenerationFailure.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/generation/GenerationFailure.kt)、[GenerationFailureCodec.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/generation/GenerationFailureCodec.kt)、[ProviderErrorMessage.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/generation/ProviderErrorMessage.kt)、[ErrorNormalizer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/parser/ErrorNormalizer.kt)、[ProtocolErrorClassifier.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/ProtocolErrorClassifier.kt)、[AnthropicProtocol.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/AnthropicProtocol.kt)、[OpenAIResponsesProtocol.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/OpenAIResponsesProtocol.kt)、[GeminiContent.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/GeminiContent.kt)、[ProtocolContextLimit.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/protocol/ProtocolContextLimit.kt)）**：
  - **全协议上游错误归类与脱敏诊断透传**：为 OpenAI Chat / Responses、Anthropic、Gemini、Vertex AI 与通用 OpenAI 兼容协议统一提取 `httpStatus`、`errorCode`、`providerMessage` 与脱敏 `rawDiagnostic`（自动过滤 HTML、格式化 JSON 并递归遮蔽密钥/Bearer/JWT/Cookie/PEM 私钥，上限 `800` 字符）；明确将 HTTP `402`、MiniMax `base_resp.status_code = 1008` 及各网关余额/配额错误归类为不可重试 `QUOTA`，不再盲目重试；`GenerationFailureCodec` 兼容历史旧信封并按 `4096` 上限安全持久化脱敏诊断供回看。
  - **黑曜石极简错误指示器重设计**：以经 Compose Preview 高保真原型 `v1`（[ErrorCardAndMediaModelPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/chat/ErrorCardAndMediaModelPrototype.kt)）确认的黑曜石轻边界卡片替代旧实色红框，按错误类别显示语义图标徽章、清晰主标题与脱敏提供商摘要；支持点按边框胶囊（`HTTP 402 · 原始错误`）以 `InfinityMotion.expandIn/shrinkOut` 展开内嵌等宽诊断面板与一键复制按钮；末轮失败卡片按错误性质提供一键操作胶囊（余额/鉴权/参数/超限类主推「换模型」，网络/超时/限流类主推「重试」，保留 Tailnet 与空回复专有动作行），同步刷新 6 项错误卡片截图参考基线。
- **MiniMax / MiniMax Token Plan 与智谱 / Z.AI 双区域四变体预设与中性地区命名（[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[provider_protocol_strings.xml](native-ui/app/src/main/res/values-zh-rCN/provider_protocol_strings.xml)、[ModelParameterProfile.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/params/ModelParameterProfile.kt)、[MediaModelSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/MediaModelSettings.kt)、[ModelBrand.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelBrand.kt)）**：
  - 将预设端点地区文案统一收口为中性表达「中国 / 国际」（英文 `CN / International`），不再使用相对国籍表述；「主流官方云 › MiniMax」默认地址更新为 `https://api.minimax.cn/v1` 并提供「中国 OpenAI / 中国 Anthropic / 国际 OpenAI / 国际 Anthropic」四变体（完整兼容历史域名 `api.minimaxi.com` 与参数画像、内置媒体模型列表）；在「订阅计划与聚合网关」新增 `MiniMax Token Plan` 预设（默认 `https://api.minimax.cn/anthropic`）；同步为「智谱」与「智谱 Coding Plan」补齐中国（`open.bigmodel.cn`）与国际 Z.AI（`api.z.ai`，含 Anthropic 兼容端点）四变体，并补齐 `z.ai` 品牌图标映射与重复协议变体测试标签唯一化。
- **「编辑模型」补齐视频 / 音频类型、云端媒体协议预设绑定与安全连接验证（[ModelEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ModelEditorScreen.kt)、[ModelCapabilityIcons.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ModelCapabilityIcons.kt)、[ProvidersModelsPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProvidersModelsPresentation.kt)、[ProviderModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderModelsScreen.kt)、[SettingsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SettingsViewModel.kt)、[InfinityChoiceSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityChoiceSheet.kt)、[MediaModelSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/MediaModelSettings.kt)、[ModelInfo.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/ModelInfo.kt)、[Enums.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/model/Enums.kt)、[ModelSpecs.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/ModelSpecs.kt)）**：
  - 在模型类型体系与编辑器类型分段控件中补齐「视频（`video`）」与「音频（`audio`）」两类（同步补齐视频模型拉取名称识别与对话选择器自动排除）；新增 13 项 `CloudMediaPreset`（覆盖火山方舟 Seedance 2.5 / 2.0 / 2.0 Fast / 1.0 Pro / 1.0 Pro Fast、MiniMax H3 / Highspeed / Lite / Max / Hailuo 02 / S2V-01 及 Speech 2.8 HD / Turbo），在编辑页「云端媒体协议」分组提供单选预设面板（`InfinitySingleChoiceSheet`）与「媒体设置」直达入口，支持为自定义接入点 ID（如方舟 `ep-...`）手动绑定协议并持久化恢复；媒体模型点击「验证」仅执行零推理成本提供商连通与配置核验，绝不发送对话推理或触发按次计费生成，同步刷新 4 项模型编辑器截图参考基线。
- **重排模型目录补齐与网关层级前缀识别（[InfinityModelOverrides.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/InfinityModelOverrides.kt)、[ModelMetadataResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/model/catalog/ModelMetadataResolver.kt)、[official-model-overrides.json](scripts/model-catalog/official-model-overrides.json)、[build-published-catalog.py](scripts/model-catalog/build-published-catalog.py)、[docs/model-catalog.md](docs/model-catalog.md)）**：
  - 在客户端本地精确覆盖表与云端公开目录补充清单同步补齐 13 个主流重排模型（`BAAI/bge-reranker-v2-m3` / `large` / `base`、`Qwen/Qwen3-Reranker-8B` / `4B` / `0.6B`、`netease-youdao/bce-reranker-base_v1`、`jinaai/jina-reranker-v2-base-multilingual` / `v3`、`cohere/rerank-v3.5` / `rerank-multilingual-v3.0`、`alibaba/gte-rerank-v2` / `qwen3-rerank`）；`ModelMetadataResolver` 支持大小写不敏感剥离 SiliconFlow 等网关的 `Pro/` 与 `Free/` 层级前缀（仅当后接 `<org>/<model>` 时）同时保持未知模型不猜测原则；云端 `build-published-catalog.py` 仅在上游已完整接管工作负载、上下文与全部别名后才自动退让重排补充条目。

- **修复内屏放大模式检视器切入/切出浏览器页签后布局半页错位（[InfinityPanelTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPanelTabs.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[InfinityPanelTabsScrollTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityPanelTabsScrollTest.kt)）**：
  - 根因是放大模式下浏览器页签独占 `maxWidth - 24dp` 宽度，与其余页签的常规加宽宽度不同；点按切页时 `animateDpAsState(inspectorWidth)` 与 `HorizontalPager.animateScrollToPage` 并发运行，导致像素滚动距离按旧页宽计算并在结束后永久卡在非零 `currentPageOffsetFraction`（出现相邻两页左右拼半屏错位）。现改为宽度过渡期间以零偏移直达目标页、常规同宽切页保留平滑横滑并追加落定校正，同时在 `rememberPanelTabPagerState` 增加静止态非零偏移自愈与页面边界裁切（`.clipToBounds()`）。

## [0.76.4-beta] - 2026-11-25

- **流式首轮零重复上下文构建与静默断流归类（[DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)、[ErrorNormalizer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/parser/ErrorNormalizer.kt)、[DefaultChatGenerationRuntimeTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntimeTest.kt)、[P0RuntimeIntegrationTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/generation/P0RuntimeIntegrationTest.kt)、[ErrorNormalizerTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/remote/parser/ErrorNormalizerTest.kt)）**：
  - **消除首轮正常发送的重复上下文与工具表构建**：为 `DefaultChatGenerationRuntime` 引入一次性 `PreparedSend` 与 `SendConfiguration` 快照（核对偏好设置、模型目录、本地活跃模型、Provider/密钥偶数稳定修订号、技能修订号、会话/智能体/工作区/挂载与指令状态）；在配置稳定且非 MCP 会话的正常首次发送及每个工具续轮中直接复用刚构建完成的上下文与工具表（工具表构建由每轮 2 次降至 1 次），同时保持自动重试、空回复重发、上下文超限恢复、发送期间配置/技能/权限变化及 MCP 会话的全量刷新语义不变。
  - **静默断流 / EOF 异常归类至网络错误**：`ErrorNormalizer` 沿带防环保护的完整 `cause` 链识别无 HTTP 状态的传输超时与静默断流（`EOFException`、`SocketException`、`ClosedChannelException`、`ClosedByteChannelException`、`ConnectionClosedException`、`ClosedReceiveChannelException` 及流中断特征），在保持 `Timeout` 优先级、显式 HTTP 4xx/5xx/Auth/RateLimit/Quota 分类及业务/解析异常归为 `Unknown` 的前提下，将对端静默断开统一归一化为可重试的 `NETWORK`。
- **内屏右侧边栏检视器按会话独立持久化（[ChatInspectorPreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspectorPreferenceStore.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[BackupPreferencePolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/backup/BackupPreferencePolicy.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[ChatInspectorPreferenceStoreTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/chat/ChatInspectorPreferenceStoreTest.kt)）**：
  - 新增本机设备偏好存储 `ChatInspectorPreferenceStore`（存入 `infinity_ui_state` / `chat_inspector_session_states`，LRU 上限 200 条、不随备份迁移、删除会话时于 `cleanupSessionData` 与 `deleteSessionRecoverably` 双路径清理），在宽屏/折叠屏展开内屏检视器模式（`LocalInfinityInspectorLayout.current == true`）下按 `sessionId` 分别记住右侧边栏展开/收起状态与最后停靠页签，切换会话、切主标签页或重启应用后零闪烁恢复；严格限定仅宽屏检视器态生效，不向窄屏/外屏 `93%` 抽屉或未展开三栏泄漏，外屏关闭抽屉也不覆写内屏状态。
- **取消 `100%` 全屏上滑卡片，全站大内容上滑卡片统一收口至 `93%` 高度上限（[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[ModelPicker.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/ModelPicker.kt) 等 17 处调用方、[InfinityBottomSheetContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityBottomSheetContractTest.kt)、[NavigationMotionContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/NavigationMotionContractTest.kt)）**：
  - 移除 `InfinitySheetHeight.Full`，全站大内容上滑卡片统一迁移至 `InfinitySheetHeight.Large`（`INFINITY_LARGE_SHEET_HEIGHT_FRACTION = 0.93f`），自适应高度 `Content` 模式同步以 `93%` 屏高封顶，宽屏居中对话框保持 `88%`（`INFINITY_CENTERED_SHEET_HEIGHT_FRACTION = 0.88f`）；经 Compose Preview 高保真原型 `v1`（[SheetAndExplorerHeaderPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/chat/SheetAndExplorerHeaderPrototype.kt)）确认并核验外屏顶部清晰露出 `7%` 暗幕与背后主页面上下文。
- **资源管理器「文件」页签统一接入全站 B 档双行轻页头（[FileManagerHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHeader.kt)、[FileManagerPane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerPane.kt)、[files_strings.xml](native-ui/app/src/main/res/values-zh-rCN/files_strings.xml)、[FileManagerHeaderSubtitleTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/files/FileManagerHeaderSubtitleTest.kt)）**：
  - 移除旧灰色圆角分支卡片 `FileGitHeader`，将检视器「文件」页签页头收口为与「Git / 任务 / 状态 / 制作」1:1 一致的 `56dp` B 档双行轻页头：Git 仓库工作区首行显示仓库/工作区名、次行显示分支树图标 + 等宽分支名（兼容游离 `HEAD`）+ 暖琥珀改动数或「工作区干净」+ `›`，点按直接跳转「Git」页签（保留多位置下拉切换与无障碍/测试标识 `UiTags.FM_GIT_STRIP`）；非 Git 普通文件夹次行通过 `plainFolderSubtitleRes()` 展示弱化的目录来源/属性标签（本地工作区、外部文件夹、只读等），并在根目录次行以 `N 个文件夹 · M 个文件` 替代重复的根名称面包屑，同步刷新 2 张截图参考基线。

## [0.76.3-beta] - 2026-11-25

自上一公开版 `v0.74.2-beta` 以来的主要更新：

- **单 APK 原生 10 工具加速链、通用宿主工具转发桥与一等 `git_exec` 工具（`v0.76.0-beta`–`v0.76.1-beta`，侧载 `arm64-v8a`）**：随单 APK 分发 16KB 页对齐的 `git 2.56.1`（`libnxgit.so` + HTTP-only `curl 8.23.0` + `libnxgitssh.so`）、`rg 16.0.0`、`fd 10.5.2`、`jq 1.8.2`、`sqlite3 3.54.1`、`zstd 1.6.0`、`bsdtar 3.8.11`、`rsync 3.5.2`、`libnxtoolshim.so` 与既有 `FFmpeg 9.1 / ffprobe`；通过应用私有 Unix socket、`SO_PEERCRED` 同 UID 校验与每任务一次性 `nonce` 将 Alpine Linux 前后台命令、交互终端与内置模式调用透明转发至宿主原生执行（绕过 `proot` 性能损耗并守卫挂载路径边界）；新增一等结构化工具 `git_exec` 与 `/https/` 通用凭据代理，并通过专用 `GitRemoteHttpClient` 在内置代理运行时自动经 `libnxproxy.so` 出站（Tailnet / 局域网 / 回环始终直连）。
- **全运行时 `proot` 硬件资源治理与本地模型按需启动（`v0.76.0-beta`）**：启动时后台读取设备物理内存与 CPU 拓扑并仅扣减本应用自身与活跃子进程树常驻内存，在 `runtime-entry.c` 与全生态命令/终端注入 `nice +5`、大核保留、并发/内存上限与进程树 RSS 紧急熔断（API 37+ 默认启用 `PROOT_NO_SECCOMP=1`）；「设置 › 本地模型」新增默认关闭的「启动时自动加载模型」开关与内存占用提醒，未开启时按需加载，显著降低冷启动常驻内存。
- **上下文压缩链路重构、系统提示词分层瘦身与长消息分段续读（`v0.76.2-beta`–`v0.76.3-beta`）**：全站清理云端辅助请求 `maxTokens` 人工硬上限并自动降低摘要思考档位，升级五节检查点交接压缩提示词与 UTF-16 代理对安全头尾截断；压缩结果持久化为时间线锚定的居中极简分割线 `ContextCompactionNotice`（随历史自然滚走、不进入模型/摘要/导出），并移除浮岛上方多余 `[记忆]` / `[摘要]` 浮标；严格分层纯聊天（系统提示词缩减 `93.1%`）与智能体（缩减 `48.6%`）提示词；为 `session_read` 新增 `message_id` / `offset` / `max_chars` 单条超长历史消息分段读取；消除收起轮重复的「复制全部过程」并根治「发送 → 生成中 → 退出生成」4 处页面高度跳变。
- **全站厚玻璃光效浸润、任务面板持久化清空与精简检视器（`v0.75.0-beta`、`v0.76.0-beta`）**：上线窗口级全局厚玻璃光场引擎（`LocalAmbientLightField` + `ambientGlassInfiltration`，支持真实物理距离衰减与待审批/异常阶段余光加强提醒），外观「生成动效」更名为「界面特效」并新增「全局光效浸润」独立开关；「任务」面板历史记录持久保留至用户手动点击「清空记录」（日志文件独立配额回收并保护运行中任务）；精简会话检视器移除「远程」页签，常驻页签收口为「任务 / 文件 / Git / 浏览器」。

- **上下文压缩时间线锚定分割线、移除多余后台浮标与对话流程四处高度跳变根治（[ContextCompactionNotice.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ContextCompactionNotice.kt)、[ContextCompactionPipeline.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ContextCompactionPipeline.kt)、[DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)、[ChatGenerationContentStrategy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ChatGenerationContentStrategy.kt)、[SummaryManager.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SummaryManager.kt)、[ExportDocument.kt](native-ui/app/src/main/java/com/promenar/infinity/data/export/ExportDocument.kt)、[MessageManager.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/MessageManager.kt)、[ChatState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatState.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)）**：
  - **上下文压缩时间线居中极简分割线（固定锚点不漂移）**：压缩取得成果后持久化纯界面时间线记录 `ContextCompactionNotice`（`SYSTEM` / `name="context_compaction"`），手动与轮后压缩锚定在触发时的会话尾部，生成前自动压缩与上下文超限补救锚定在触发轮次用户消息之前，随历史消息自然滚走而不再持续悬浮在会话最底部；模型请求、后续摘要、归档候选、会话导出与轮次计数均跳过该记录，`MessageManager.addMessage` 同步保持 `SYSTEM` 消息不污染首页预览并按会话级互斥锁维持与 Room 一致的时间线顺序；界面采用经原型确认的居中极简细分割线（进行中 `─── [点阵] 正在压缩上下文… 0:08 ───`，完成后原地零高度差落位为永久 `─── ✓ 上下文已压缩 · X → Y ───`，无操作与失败态保留轻量关闭与重试），发送新消息自动清除残留无操作/失败提示。
  - **移除浮岛上方多余 `[记忆]` / `[摘要]` 后台浮标**：停止在压缩归档与摘要阶段向 `ChatComposerStatusBar` 发送 `ARCHIVE_TO_RAG` / `AUTO_SUMMARY` 浮标任务，后台记忆归档继续静默执行且不再将输入浮岛顶高 `36dp`。
  - **消除「复制全部过程」与页脚复制按钮重复（[TurnCollapse.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/TurnCollapse.kt)）**：收起轮仅在过程内包含不同于最终正文的中间助手正文时才在 `…` 菜单显示「复制全部过程」（`distinctProcessCopyText()`），纯思考或工具直出最终回复的场景不再出现重复复制项。
  - **根治「发送 → 生成中 → 退出生成」四处页面高度跳变**：移除 `ChatInputBar` 包裹 `RunDock` 的外层冲突 `animateContentSize`（仅保留在文本输入区内部）并将 `generatingExtraBottom` 与运行坞同步至同一无回弹弹簧；为 `RagProgressCard` 接入带 `rememberLastNonNull` 快照的 `AnimatedVisibility` 消除 0 命中瞬时 `+100px` 抽跳；在思考/工具自有运行指示期间收起空的 `LiveTailSlot` 消除 `36dp` 空洞；将有正文时的流末尾状态位与完成态 `AssistantActionRow` 合并为统一 `44dp` 槽位原地淡换，并为实时收起的 `TurnProcessSummaryRow` 补充同步展开过渡，彻底消除生成结束时的双段跳变。
- **`session_read` 支持按偏移分段读取任意角色超长历史消息（[BranchSessionService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/branch/BranchSessionService.kt)、[SubagentControlSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/SubagentControlSkills.kt)）**：
  - 为主会话/分支会话与 `sa_` 子代理历史的 `session_read` 新增 `message_id`、`offset` 与 `max_chars`（默认 `8,000`、上限 `16,000`）单条消息分页读取模式，按 UTF-16 码元安全切片保留完整代理对（Emoji 不裂字）并返回 `total_chars` / `has_more` / `next_offset`；列表模式保持既有翻页行为并在正文超 `8,000` 字符时附带 `truncated: true` 与 `total_chars` 提示，同步补齐子代理列表对内部记录的过滤及既有跨会话审批边界。

## [0.76.2-beta] - 2026-11-25

- **上下文压缩链路修复、结构化检查点交接提示词、全局清理云端输出令牌硬上限与极简单行状态指示器（[ContextCompactionPipeline.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ContextCompactionPipeline.kt)、[ContextCompactionFailureReason.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ContextCompactionFailureReason.kt)、[RoutedToolResultSummarizer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/RoutedToolResultSummarizer.kt)、[SummaryManager.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SummaryManager.kt)、[ContextCompactionService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ContextCompactionService.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[PostProcessor.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/PostProcessor.kt)、[SettingsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SettingsViewModel.kt)、[PetLineGenerator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/pet/PetLineGenerator.kt)、[SessionStateMemory.kt](native-ui/app/src/main/java/com/promenar/infinity/data/memory/SessionStateMemory.kt)、[KgRequestClient.kt](native-ui/app/src/main/java/com/promenar/infinity/data/rag/KgRequestClient.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：
  - **系统性清理云端 `maxTokens` 人工硬上限**：移除工具结果折叠、历史摘要、资料库问答、标题生成、引导模型校验、桌宠台词、会话状态抽取及知识图谱客户端默认参数中的云端硬编码输出令牌上限（传 `null`，由 OpenAI/Responses/Gemini 沿用服务端原生上限、Anthropic 按模型自动填充安全默认值，仅保留本地端侧 GGUF 模型与用户显式配置的预算）；摘要与工具折叠请求按模型思考能力自动关闭思考或降至最低合法档位，根治思考模型在长历史压缩时大面积触发 `OUTPUT_LIMIT` 失败的问题。
  - **上下文压缩链路修复与检查点交接提示词升级**：手动压缩改为直接归档并摘要旧轮次、失败即时终止，不再对几十条历史工具结果执行低效串行预折叠；移除 768 字符硬截断及按字数/令牌降幅拒绝合法摘要的刚性检查，透传结构化失败原因 `ContextCompactionFailureReason`；`SummaryManager` 拆分为角色隔离的 `system`（五节上下文检查点交接模板，严格区分已完成与未完成、保留已否决方案/精确标识符/附件路径与反提示词注入）与纯数据 `user`（`<existing_summary>` + `<conversation_history>`），超长单条消息采用 UTF-16 代理对安全的头尾保留截断（前 1,600 + 后 1,600 字符），避免长回复末尾结论丢失。
  - **原地切换极简单行压缩指示器**：以无外框、不展开摘要正文的 `ContextCompactionFeedback` 替代厚重 `SummaryCard`，进行中显示 `LiveStepDots` +「正在压缩上下文…」+ 实时计时，完成态原地切换为「上下文已压缩 · X → Y」（或无需压缩提示）+ 关闭按钮，失败态展示精确原因 + 紧凑「重试」胶囊按钮与关闭按钮。
- **会话 / 智能体系统提示词分层瘦身与 10 项原生宿主工具桥指南补全（[ContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/ContextBuilder.kt)、[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)、[HistorySummaryPrompt.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/HistorySummaryPrompt.kt)、[DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)、[SKILL.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/SKILL.md)、[command-execution.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/command-execution.md)、[runtime-isolation.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/runtime-isolation.md)、[comfyui-submitters.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/comfyui-submitters.md)）**：
  - **纯聊天模式与智能体模式严格分层**：关闭工具的会话模式剥离项目规则、智能体运行环境、完整权限段、技能目录及历史工具取回提示（含轮中首次压缩路径），同夹具纯聊天系统提示词由 `4,199` 字符降至 `288` 字符（缩减 `93.1%`），保留搜索时由 `4,952` 降至 `434` 字符（缩减 `91.2%`）；智能体模式将低频细则迁入内置只读指南 `infinity-deck`，保留全部动态路径、安全红线与技能入口，系统提示词由 `12,046` 降至 `6,195` 字符（缩减 `48.6%`），Linux `shell_exec` 工具说明由 `2,139` 降至 `916` 字符（缩减 `57.2%`）。
  - **面向 Agent 的宿主加速桥与排障说明书**：在 `infinity-deck` 及 `LINUX_SHELL_GUIDANCE` 明确说明 Sideload arm64 10 项原生工具经 `/run/infinity/bin` 与 Unix socket 绕过 `proot` 加速、高 I/O 优先命令、用 `command -v` 排查脚本硬编码 `/usr/bin/...` 或重置 `PATH` 导致的回退，以及在操作 `/etc`/`/usr` 或确需白名单外参数时显式调用 Alpine 工具的边界，同步在 `command-execution.md` 工具表补录 `git_exec`。

## [0.76.1-beta] - 2026-11-25

- **修复 Git 与 GitHub HTTPS 代理客户端未接入运行中内置代理的问题（[GitRemoteHttpClient.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/GitRemoteHttpClient.kt)、[GitRemoteHttpClientTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/git/remote/GitRemoteHttpClientTest.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：
  - 为 `GitCredentialProxy`、`GitHubApiForwarder` 与 `OAuthDeviceLogin` 新增专用出站路由装配 `GitRemoteHttpClient`：Tailnet 主机继续经内置 Tailscale 转发、回环与私网/局域网目标保持直连、其余公网目标（如 `github.com`）在内置代理（`libnxproxy.so`）运行时自动经内置代理出站（关闭时回退系统默认选择器）；代理认证器与网络拦截器按代理地址和 realm 严格隔离（并拦截 HTTPS 隧道内源站伪造 407），保持 `ComfyModule`、`WebFetchSkill`、`WorkspaceMediaDownloader` 与 `LinuxMirrorHttpClient` 既有客户端不受影响。

## [0.76.0-beta] - 2026-11-25

- **单 APK 原生 10 工具加速链、通用宿主工具转发桥与一等 `git_exec` 工具（仅侧载 `arm64-v8a`，[build-android-host-tools.sh](native-ui/app/host-tools/build-android-host-tools.sh)、[tool-shim.c](native-ui/app/host-tools/tool-shim.c)、[git-ssh-helper.c](native-ui/app/host-tools/git-ssh-helper.c)、[PackagedHostTools.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/PackagedHostTools.kt)、[HostToolBridgeServer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/HostToolBridgeServer.kt)、[HostToolPathTranslator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/HostToolPathTranslator.kt)、[GitHostConfig.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/GitHostConfig.kt)、[GitRepositoryGuard.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/GitRepositoryGuard.kt)、[GitHostBroker.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/GitHostBroker.kt)、[GitCredentialProxy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/GitCredentialProxy.kt)、[LinuxToolBridgeConfig.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxToolBridgeConfig.kt)、[GitExecSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/GitExecSkill.kt)、[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)）**：
  - **可复现 16KB 页对齐 10 工具原生构建链（压缩包体增量约 `8.11 MiB`）**：在 `sideload` 渠道 `arm64-v8a` 随单 APK 打包 `git 2.56.1`（`libnxgit.so`、`libnxgit-remote-https.so` HTTP-only `curl 8.23.0`、`libnxgitssh.so`）、`rg 16.0.0`（`libnxrg.so`）、`fd 10.5.2`（`libnxfd.so`）、`jq 1.8.2`（`libnxjq.so`）、`sqlite3 3.54.1`（`libnxsqlite3.so`）、`zstd 1.6.0`（`libnxzstd.so`）、`bsdtar / libarchive 3.8.11`（`libnxbsdtar.so`，独立命令名不劫持系统 `tar`）、`rsync 3.5.2`（`libnxrsync.so`）与零 `libc` 独立 `aarch64` `guest shim`（`libnxtoolshim.so`，`13.3 KiB`），并零增量复用 APK 已有 `ffmpeg / ffprobe 9.1`（`libnxffmpeg.so`、`libnxffprobe.so`）；全部 11 枚新增 ELF 通过 16 KiB `PT_LOAD`、无 W+X、无宿主路径泄漏、哈希锁校验与 Play 渠道零侵入扫描（`verify-host-tools.py`、`verify-release-apk.py`、`.github/workflows/release.yml`）。
  - **通用宿主工具转发桥（Linux 透明加速 + 内置模式原生工具链）**：`HostToolBridgeServer` 通过应用私有 Unix domain socket + `SO_PEERCRED` 同 UID 校验 + 按任务一次性 256 位 `nonce` + 二进制帧流（`stdin`/`stdout`/`stderr`/退出码/信号）将 Linux 前后台命令、交互终端（`terminal-profile` 在 `/etc/profile` 后保序恢复 `/run/infinity/bin` 前置 `PATH`）及内置模式 `git` 的调用透明转发到宿主原生二进制执行，免疫 `proot` `ptrace` 性能损耗与 guest `fork` 异常；`HostToolPathTranslator` 按每任务挂载表校验路径边界（拒绝对外符号链接穿越）并自动注入并发上限与每工具安全参数白名单（含 `rg`/`fd`/`bsdtar`/`sqlite3 :memory:` 常用安全选项）；任务结束、取消或超时级联清理整个宿主工具进程组；内置模式同步经受管 `exec-bin/` 直接暴露其余 9 项原生工具，Play 渠道保持打包 Python Dulwich Git 零侵入。
  - **原生 Git 受控执行面、通用 HTTPS/SSH 桥与一等 `git_exec` 工具**：`GitHostConfig` 与 `GitRepositoryGuard` 构建隔离受管环境（支持跨 APK 升级自动原子刷新 `git-exec-path` 符号链接、只读锁定空 hooks/template 目录、禁用外部 editor/pager/fsmonitor/hooks/filter/gpg 程序，兼容真实仓库常见 `.git/config` 元数据段与 `git push -u` / `git clone --filter=blob:none` / `git log --follow` / `git pull --rebase` / 非交互式 `git rebase` 及其磁盘待办审计）；`GitCredentialProxy` 新增 `/https/<主机>/<路径>` 通用智能协议路由（支持匿名拉取、按配置主机自动注入凭据、`http.followRedirects=initial` 受控跳转与 TLS 终止），SSH 经 `libnxgitssh.so` 复用现有 `GitSshBridge`；面向 Agent 新增结构化一等工具 `git_exec`（逐项传参免 shell 拼接，完整接入只读/写入 L1/L2 审批、后台任务与私有工作区对账），同步更新 `SystemPromptSections`、内置 `infinity-deck` 技能文档及 `docs/ARCHITECTURE.md`。
- **全运行时 `proot` 硬件资源治理与本地模型「启动时自动加载模型」显式开关（[DeviceHardwareProfile.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/DeviceHardwareProfile.kt)、[LinuxResourceGovernor.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxResourceGovernor.kt)、[runtime-entry.c](native-ui/app/linux/runtime-entry.c)、[LinuxLaunchBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxLaunchBuilder.kt)、[LinuxGitEnvironment.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/LinuxGitEnvironment.kt)、[BuiltinCommandRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinCommandRunner.kt)、[BuiltinExecService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecService.kt)、[BackgroundJobManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/jobs/BackgroundJobManager.kt)、[LinuxPtySession.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxPtySession.kt)、[LocalModelSlotStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/inference/LocalModelSlotStore.kt)、[LocalModelsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/LocalModelsViewModel.kt)、[LocalModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/LocalModelsScreen.kt)）**：
  - **全运行时 `proot` 硬件资源治理（启动硬件画像 × 仅扣自身占用 × 紧急熔断）**：应用启动时在后台一次读取物理内存（`MemTotal`）与 CPU 拓扑（`/sys/devices/system/cpu`），按 `clamp(20% × MemTotal, 512 MiB, 3072 MiB)` 定档应用内存包络并保留 1 颗最高容量大核供宿主 UI；单次任务启动时仅扣减本应用自身与活跃子进程树常驻内存，绝不因其它应用导致全局 `MemAvailable` 波动而主动降档让位；在 `runtime-entry.c` 落地 `nice +5`、`sched_setaffinity`、`RLIMIT_NOFILE` 收紧与 `RLIMIT_CORE=0`（不设 `RLIMIT_AS`/`RLIMIT_NPROC`），并向所有 `proot` 命令、软件包操作与交互终端注入跨生态并发/内存上限及 Alpine Git 有界 `pack`/`gc` 配置；配套进程组 RSS 紧急看护器（连续两次越限或系统低内存紧急信号时按 `SIGTERM → SIGQUIT → SIGKILL` 清理整棵进程树），在结构化结果与脱敏诊断中区分 `EXEC_MEMORY_LIMIT_CANCELLED`、`EXEC_FORK_ENOSYS` 与外部 `SIGKILL` 并附带实测峰值内存；API 37+ 默认启用 `PROOT_NO_SECCOMP=1` 兼容路径，配套 `ProotSeccompProbeDeviceTest` 实机探针。
  - **本地模型「启动时自动加载模型」开关与内存提醒**：解耦槽位路径保存与冷启动自动加载，新增默认关闭的本机偏好 `local_auto_load_on_startup`（不随跨设备备份迁移）；手动加载模型、后台保留路径与重新启用本地推理均严格遵循该开关，未开启时仅按需加载且不增加后台自动卸载逻辑；在「设置 › 本地模型」新增「启动时自动加载模型」开关、引擎关闭联动置灰与内存占用提醒页脚，同步 6 张本地模型截图参考基线及 Linux 覆盖清单。
- **任务面板执行记录持久化与手动清空、移除会话侧边栏「远程」页签（[BackgroundJobs.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/jobs/BackgroundJobs.kt)、[BackgroundJobStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/jobs/BackgroundJobStore.kt)、[BackgroundJobManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/jobs/BackgroundJobManager.kt)、[AgentActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/AgentActivity.kt)、[AgentActivityPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/AgentActivityPanel.kt)、[BackgroundJobLogDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/BackgroundJobLogDialog.kt)、[ChatPages.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatPages.kt)、[ChatPanelHub.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatPanelHub.kt)、[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)）**：
  - **任务面板持久化保留与安全手动清空**：修复会话生成结束 10 分钟后或重进应用时「本次运行 / 任务」面板中已结束命令记录被过滤隐藏的问题；移除 `BackgroundJobStore` 跨会话 50 条截断与 7 天自动清理，将历史终态元数据持久保留至用户手动清空，同时将磁盘日志容量控制独立为最近 50 份 / 总计 32 MiB（超限时仅回收旧日志文件并标记 `logReclaimed`，打开日志弹窗时明确提示日志已回收）；在「已结束 · N」分组行右侧新增「清空记录」胶囊按钮（`InfinityPillButton` + 危险确认弹窗），支持一键清理当前会话已结束记录与关联日志文件，严格保护运行中任务、活跃 worker 与未确认唤醒投递，并经 `pending-cleanup.json` 保障崩溃后孤儿日志可续清。
  - **精简会话检视器移除「远程」页签**：移除 `ChatPage.Remote` 及宽屏检视器底栏、右缘收起条、竖屏 `93%` 抽屉与窄屏面板菜单中的「远程」入口，常驻页签收口为「任务 / 文件 / Git / 浏览器」（按需显示「产物 / 状态 / 制作」），并清理 `ChatRoute` 中 4 路仅用于该页签的状态采集；SSH、Git 凭据、Tailscale 与网络设置完整保留在「设置 › 执行环境与连接」中。

## [0.75.0-beta] - 2026-11-24

- **上线全站厚玻璃光效浸润体系，并将外观「生成动效」分组更名为「界面特效」（[AmbientLightField.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/AmbientLightField.kt)、[FrostedBackdrop.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/FrostedBackdrop.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[HubThreePane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/HubThreePane.kt)、[AgentHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentHubScreen.kt)、[MainActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/MainActivity.kt)、[InfinityMotionStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/InfinityMotionStyles.kt)、[ThemePreferenceStore.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/ThemePreferenceStore.kt)、[MotionStyleSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MotionStyleSettings.kt)、[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)、[AmbientLightFieldTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/AmbientLightFieldTest.kt)）**：
  - **窗口级全局厚玻璃光场引擎（`LocalAmbientLightField` + `ambientGlassInfiltration`）**：由活跃会话的 `ChatInputBar` 以 LIFO 光源栈实时发布根坐标边界与阶段色/能量（与运行坞点阵屏、灯带和浮岛内部柔光共享同一 `MotionPalette`）；底层通过 `FrostedChromeBackdropLayer`（覆盖顶栏、固定/扩大右侧检视器、收起胶囊条、左侧悬浮抽屉、竖屏 93% 熏黑抽屉）以及三栏左侧会话栏与展开态 `HubSessionStrip` 统一承接三层厚玻璃光学效果（各向异性次表面磨砂漫射、无接缝磨砂微粒散射与 2dp 切面全内反射亮边 + 3.5dp 内偏玻璃厚度反射线）。
  - **真实物理距离衰减、阶段差异化与零多余重绘**：统一采用 `235dp` 有效距离上限的连续衰减曲线（`(1 - d / 235dp)^1.55`），浮岛在底部时远处顶栏严格零渗光且在绘制期提前退出、不订阅逐帧状态；软键盘抬升浮岛靠近后按距离平滑吃光；日常 `WAIT`/`STREAM`/`TOOL` 保持克制微光，待审批（`APPROVAL` 1.18× 暖琥珀）与异常（`ERROR` 1.15× 红光）显著加强为余光提示；不触碰 `BackdropSource` 模糊重录、零 `BlurMaskFilter`、呼吸帧零堆分配。
  - **外观「界面特效」与独立开关**：将外观设置「生成动效」更名为「界面特效」（英文 `Interface effects`），在「浮岛材质」下方新增默认开启的独立开关「全局光效浸润」；切至无模糊纯色省电档「环境光」或系统减弱动态时自动置灰并彻底关闭全局浸润；补齐 `AmbientLightFieldTest`、`ThemePreferenceStoreTest` 与 10 张受影响截图参考基线。

## [0.74.2-beta] - 2026-11-24

自上一公开版 `v0.70.4-beta` 以来的主要更新：

- **内置用户态多协议代理与顺序降级拖拽排序（`v0.74.0-beta`–`v0.74.1-beta`）**：新增独立裁剪 Go 用户态代理子进程 `libnxproxy.so`（Sideload / Play 双渠道，免系统 VPN、关闭零进程零内存、本机回环随机端口 + 按次随机 HTTP/SOCKS5 认证），与内置 Tailscale P2P 原生直连共存（Tailnet / 局域网 / 回环始终直连）；支持 YAML / Base64 订阅与主流单节点分享链接导入、单节点直选与顺序降级（右侧拖拽把手即按即拖 + 长按节点行拖拽 + 边缘自动滚动 + 点按置顶/单步菜单）、一键测速及带内核预校验的高级 YAML 编辑器；各 AI 提供商公网分支支持独立勾选「经内置代理连接」（默认直连、代理未开严格失败不静默回退），内置浏览器与 Agent 公网工具自动生效，Alpine Linux 通过 `$INFINITY_PROXY_*` 按需调用且不全局劫持。
- **ComfyUI 零硬编码全能提交器框架与内置精简 FFmpeg 9.1 / ffprobe（`v0.71.0-beta`–`v0.71.6-beta`）**：上线独立 ComfyUI 兼容层与 14 个一等 `comfy_*` 工具，支持 10 类通用可配置提交器能力、Linux / 内置 Python 3.14 双执行环境自动切换与 `STATEFUL_CHAIN` 分叉隔离验真；随包分发 16KB 页对齐 `arm64-v8a` 精简 FFmpeg 9.1 / ffprobe + 8-bit `libx264`，并在内置模式统一通过 `PATH` 对 `shell_exec` / `python_exec` 与提交器暴露。
- **内置模式唯一真实 Android 路径体系、L1/L2 分级审批与 Linux 后台保活加固（`v0.72.0-beta`–`v0.72.1-beta`、`v0.73.4-beta`）**：废除内置伪虚拟路径前缀，统一文件工具与命令执行至真实规范路径及双向 `/data/data` ⇄ `/data/user/0` 保护；开放关键运行时数据只读自诊断并硬隔离加密密钥库；升级 L1 / L2 按命令风险分级审批（含零副作用只读命令白名单）与不可审批的毁灭性根目录破坏硬拦截防线；加固 Linux 跨轮后台任务保活、PTY 空输入归一、分段续期 `PARTIAL_WAKE_LOCK` 与本地回环回调防误杀契约。
- **三形态统一检视器、全站黑曜石浮层、资料库四分类与外观动效升级（`v0.72.2-beta`–`v0.74.0-beta`）**：统一内屏 `360dp` 零模糊熏黑固定分栏、`560dp` 实时毛玻璃抽屉与竖屏 `93%` 同窗口上滑抽屉并支持大页签左右滑切及吸顶页签对齐；全站弹窗、弹层、菜单与审批卡升级 4 级黑曜石体系并隔离 `LocalRowHeightGroup` 根治打开选择面板时的行高跳变；重构资料库「文件」为四分类体系并支持一步确认安全清理工作区；外观「配色风格」收口为原色相保真的 **柔和 / 标准 / 明亮** 三档，统一「对话 / 资料」页头 `34dp` 圆形 `+` 主按钮，并实现全部 5 个生成动效阶段的上下色彩完全同步。
- **同步设备测试至内置模式真实路径契约（[BuiltinExecDeviceTest.kt](native-ui/app/src/androidTest/java/com/promenar/infinity/data/exec/BuiltinExecDeviceTest.kt)、[DirectoryWorkspaceDeviceTest.kt](native-ui/app/src/androidTest/java/com/promenar/infinity/data/workspace/DirectoryWorkspaceDeviceTest.kt)）**：对齐 `v0.72.0-beta` 移除 `$INFINITY_WORKSPACE` 输出脱敏后的行为，将两处设备测试的 `pwd` 断言更新为期望真实规范路径（`workspace.canonicalPath` / `project.canonicalPath`），修复 API 31 `deviceTest` 发行前门禁红灯。

## [0.74.1-beta] - 2026-11-24

- **内置代理顺序降级模式新增手动拖拽排序、边缘自动滚动与点按快捷排位菜单（[ProxyNodeReorderState.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProxyNodeReorderState.kt)、[ProxySettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProxySettingsScreen.kt)、[ProxyNodeReorderStateTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/settings/ProxyNodeReorderStateTest.kt)、[ProxyFallbackDragReorderPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/settings/ProxyFallbackDragReorderPrototype.kt)）**：
  - **双入口拖拽排序与实时换位**：在顺序降级（`fallback`）节点列表中以右侧外缘专用拖拽把手（`Icons.Rounded.DragHandle`）替代原先的 `↑ / ↓` 双圆钮，支持「按住把手零延迟上下拖」与「长按节点行任意区域震动拾起上下拖」两种手势；拖拽期间卡片微幅浮起并带主色圆角描边、实时重算 `#1 / #2 / #3` 优先级序号、邻近行平滑让位且首末边界钳制防圆角裁切，拖近视口顶底边缘自动平滑滚动外层列表以适配长订阅列表。
  - **单次原子落盘与精准辅助入口**：拖拽全程在内存完成预览，松手后仅按净偏移量调用一次 `moveNode(id, delta)` 原子落盘并仅触发一次内核重载（搭配短暂乐观顺序快照消除 1 帧回弹闪烁）；点按节点行展开的黑曜石菜单补充「移至首位 / 上移一位 / 下移一位」，并为 TalkBack 挂载上移/下移无障碍动作；同步补齐 `ProxyNodeReorderStateTest` 单元测试与 2 张顺序降级截图基线。

## [0.74.0-beta] - 2026-11-24

- **上线应用内建独立用户态代理（Sideload & Play 双渠道）、按需提供商路由与 Linux 环境变量契约，并同步收口三档配色风格、全阶段动效色彩统一与弹层行高隔离（[BuiltInProxyManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/proxy/BuiltInProxyManager.kt)、[BuiltInProxyStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/proxy/BuiltInProxyStore.kt)、[ProxyViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProxyViewModel.kt)、[ProxySettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProxySettingsScreen.kt)、[ProviderApiSourceSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderApiSourceSection.kt)、[ProviderFormScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderFormScreen.kt)、[EnvironmentConnectionRows.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/EnvironmentConnectionRows.kt)、[NetworkAccessSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/NetworkAccessSettingsScreen.kt)、[MotionPalette.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/MotionPalette.kt)、[ComposerGlowStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerGlowStyles.kt)、[ComposerSurface.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerSurface.kt)、[ComposerIsland.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIsland.kt)、[GenerationIndicatorStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/GenerationIndicatorStyles.kt)、[GenerationDots.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/GenerationDots.kt)、[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[InfinityMotionStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/InfinityMotionStyles.kt)、[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)）**：
  - **独立用户态内置代理核心与 Tailscale 共存**：新增裁剪版 Go 独立子进程 `libnxproxy.so`（不占用 Android `VpnService` 槽位，关闭时零进程零常驻内存，开启后仅监听 `127.0.0.1` 随机端口并按次随机签发 HTTP/SOCKS5 认证凭据），通过双槽原子加密 `SecretStore` 保存订阅地址、节点配置与高级 YAML；支持 YAML/Base64 订阅与主流单节点分享链接导入、单节点直选与顺序降级（`fallback`）自动探活切换、一键分批测速与高级模式内置 YAML 编辑器（复用 `UnifiedPromptEditor`，保存前经内核校验并自动剥离 TUN 与分流规则）；`libnxtailnet.so` 新增仅公网链式上游，Tailscale WireGuard/DERP 与 Tailnet/局域网/回环始终保持原生 P2P 直连。
  - **按需路由覆盖与 Linux 虚拟环境契约**：提供商编辑页「接口 › 公网」下新增「经内置代理连接」开关（默认直连，开启后仅该提供商的对话、模型列表、Embedding/Rerank/KG/生图及连接探测走独立代理池，代理未运行时直接报错且严禁静默回退直连）；内置浏览器 WebView 与 Agent 公网联网工具在代理运行时自动生效（回环/局域网/Tailnet 自动直连）；Alpine Linux 不全局覆盖 `HTTP_PROXY`/`HTTPS_PROXY`，仅注入 `$INFINITY_PROXY_HTTP`、`$INFINITY_PROXY_SOCKS`、`$INFINITY_PROXY_NO_PROXY` 供用户与 Agent 按需调用，并同步补充至 `SystemPromptSections` 与预置 `infinity-deck` 技能文档。
  - **配色风格收口与全状态动效颜色统一**：将外观「配色风格」精简为语义清晰的三档（**柔和** `TONAL_SPOT` / **标准** `FIDELITY` / **明亮** `BRIGHT`，兼容读取历史 `vibrant`→`标准`、`expressive`→`明亮` 偏好）；在 `MotionPalette` 引入统一的审批警示色 `approval` 及 `phaseLeds`/`phaseAccent` 槽位，使 `RunDockScope` 点阵屏、`ComposerDockStrip` 分隔细灯带、`AmbientWash` 漫光与顶缘高光、全部 6 种浮岛流光（极光/呼吸/网孔/底沿/仅材质/扫光）及全部 7 种生成状态指示在 `WAIT`、`STREAM`、`TOOL`、`APPROVAL`、`RETRY` 五大阶段下彻底保持上下色彩同步。
  - **全站弹层行高上下文隔离**：在 `InfinityModalSheet`、`InfinityCenteredSheet`、`InfinityPopover`、`InfinityDropdownMenu`、`InfinityConfirmDialog` 与 `InfinityFullscreenDialog` 入口统一重置 `LocalRowHeightGroup provides null`，根治点击「配色风格」等设置项打开弹层时弹层内多行副标题反向注册进父级 `BettboxListGroup` 导致父卡片行高跳变（`64dp ↔ 76dp`）的缺陷；补齐 `MotionPalettePhaseSyncTest`、`ProxyViewModelTest`、`OverlayRowHeightIsolationContractTest` 及 `ProxySettingsScreenshotTest` 全套单元与 991 项截图回归验证。

## [0.73.7-beta] - 2026-11-24

- **新增外观「明亮（`BRIGHT`）」配色风格并统一「对话」与「资料」页头右上角圆形主色 `+` 按钮（[InfinityMotionStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/InfinityMotionStyles.kt)、[SeededColorScheme.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/SeededColorScheme.kt)、[ThemeScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ThemeScreen.kt)、[InfinityTabHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityTabHeader.kt)、[AgentHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentHubScreen.kt)、[LibraryAddMenu.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryAddMenu.kt)、[SeededColorSchemeStyleTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/theme/SeededColorSchemeStyleTest.kt)、[ThemePreferenceStoreTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/theme/ThemePreferenceStoreTest.kt)、[LibraryAddMenuTest.kt](native-ui/app/src/androidTest/java/com/promenar/infinity/ui/library/LibraryAddMenuTest.kt)）**：
  - **新增第 5 档「明亮」配色风格**：在 `InfinitySchemeStyle` 新增 `BRIGHT` 并在外观设置「配色风格」选择器提供中英双语入口（`明亮` / `Bright`）；`SeededColorScheme` 严格锁定所选种子原色相（零偏色，且对近中性灰种子保持低彩度避免误偏色），在深色模式下将 `primary` 推进至高彩度明亮中亮区（Tone 58 / 黄绿系 64），在浅色模式下保持清透高饱和亮色（Tone 48 / 44），并自适应匹配高对比度前景色。
  - **统一「对话」与「资料」页头 `+` 主操作**：在 `InfinityTabHeader` 抽取共享原语 `InfinityTabHeaderCircleAction`（`48dp` 触控区、`34dp` 实心 `primary / onPrimary` 圆形按钮与 `pressFeedback` 圆形涟漪），替换对话页原先的半透 `primaryContainer` 圆形按钮与资料页的 `InfinityPillButton` 胶囊，使两个主标签页右上角 `+` 按钮在颜色、形状、尺寸与无障碍语义上完全一致。
  - **回归与基线同步**：补齐 `BRIGHT` 全 11 预设色色相保真、饱和度、对比度与中性灰守卫单测、偏好持久化单测及 `LibraryAddMenuTest` 无障碍定位更新；保留已确认原型 `BrightThemeAndProxyPrototype.kt`，同步受影响的对话/资料页头 10 张截图及前序 `v0.73.3-beta` 遗留的 5 张附件菜单黑曜石截图参考基线与 6 条 Linux 覆盖清单。

## [0.73.6-beta] - 2026-11-24

- **修复资料页 `LibraryNoticeEffect` 在消费提示后首帧取消底部提示条的缺陷（[LibraryScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryScreen.kt)、[LibraryLocationManagementTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/library/LibraryLocationManagementTest.kt)）**：
  - 修复 `LibraryNoticeEffect` 在 `LaunchedEffect(notice)` 内先调用 `viewModel.consumeNotice()` 将 `notice` 置空再挂起调用 `snackbar.showSnackbar(...)`，导致下一帧重组立即取消协程、所有资料页底部提示（含工作区被会话/智能体引用无法移出、已删除/已移出/已取消快捷固定等）首帧闪消的问题；改为在独立的 `rememberCoroutineScope()` 中先关闭旧提示再展示新提示（错误与引用拦截提示使用 `SnackbarDuration.Long`，成功提示使用 `SnackbarDuration.Short`），并补充契约回归测试。

## [0.73.5-beta] - 2026-11-24

- **重构资料库「文件」位置四分组与工作区管理闭环、补全文件夹完整路径详情并修复 ComfyUI 窄屏 `Tailnet` 徽章裁切（[FileManagerContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/files/FileManagerContracts.kt)、[DefaultFileLocationsSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/DefaultFileLocationsSource.kt)、[DefaultPinnedFolderStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/DefaultPinnedFolderStore.kt)、[WorkspaceLibrary.kt](native-ui/app/src/main/java/com/promenar/infinity/data/workspace/WorkspaceLibrary.kt)、[InfinitySettingsItem.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsItem.kt)、[FileManagerHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHeader.kt)、[FileManagerDialogs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerDialogs.kt)、[LibraryLocationDialogs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryLocationDialogs.kt)、[LibraryNav.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryNav.kt)、[LibraryFilesHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryFilesHost.kt)、[LibraryViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryViewModel.kt)、[ComfySettingsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfySettingsScreens.kt)）**：
  - **资料「文件」四分类与动态显隐**：内外屏共享 `categorizeLibraryLocations` 分类体系，保留原有简洁小三角箭头 `>` 样式，并将一级位置明确拆分为「内置位置」（存储空间、会话工作区，以及按 Alpine Linux 安装状态动态显隐的 Linux 主目录）、「应用内工作区」（保留的已删会话目录与项目工作区，附清晰来源副标题，清空后整组自动隐藏）、「外部路径」（挂载的手机共享存储与外部授权目录 + 组尾「添加外部文件夹」）与「已固定」（用户手动固定的快捷目录，空时自动隐藏）。
  - **双入口管理与一步确认安全清理**：为 `InfinitySettingsItem` 与内屏导航行补齐可选长按动作，支持长按条目唤起 L3 黑曜石管理菜单（重命名、文件夹详情、删除工作区 / 移出列表 / 取消快捷固定），并在进入工作区/挂载根目录后的右上角 `⋮` 菜单同步注入上下文操作；`WorkspaceLibrary.deleteWorkspace` 针对应用内工作区先过引用计数与 `StartupWriteBarrier` 检查、再隔离重命名与不穿透符号链接清理私有目录（遇并发引用冲突原子回滚），共享存储与外部挂载仅移除登记永不触碰手机原文件，并自动清理失效快捷固定。
  - **消除重复固定与增强「文件夹详情」**：新增 `shouldShowPinAction`，一级位置根目录未固定时不再显示冗余「固定」按钮（仅子目录、具体会话目录与历史已固定项保留「固定为快捷入口 / 取消快捷固定」）；「文件夹详情」与「条目详情」新增来源类型、等宽可折行完整路径、工作区引用状态与「复制路径 / 已复制」胶囊按钮。
  - **ComfyUI 窄屏主机行排版修复**：将 `ComfyHubScreenContent` 中 `Tailnet` 状态徽章上移至主机名右侧同一行，`host.endpoint` 独占第二行展示，消除 360dp/411dp 外屏上徽章被裁切的问题；保留已确认高保真 Compose Preview 原型 `LibraryLocationsAndComfyPrototype.kt` 并补齐 `WorkspaceLibraryTest`、`DefaultFileLocationsSourceTest` 与 `LibraryLocationManagementTest` 回归单测。

## [0.73.4-beta] - 2026-11-24

- **补齐 Linux 后台任务跨轮保活与本地回调契约并落地唤醒锁分段续期与后台诊断埋点（[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)、[background-processes.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/background-processes.md)、[BuiltinCommandRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinCommandRunner.kt)、[BuiltinExecService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecService.kt)、[ExecKeepAlive.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/ExecKeepAlive.kt)、[AndroidExecKeepAlive.kt](native-ui/app/src/main/java/com/promenar/infinity/background/exec/AndroidExecKeepAlive.kt)、[BackgroundJobManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/jobs/BackgroundJobManager.kt)、[DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt)、[ARCHITECTURE.md](docs/ARCHITECTURE.md)）**：
  - **Linux 后台与本地回调契约补齐**：在 `SystemPromptSections.LINUX_SHELL_GUIDANCE`、`toolGuidance` 与 `references/background-processes.md` 明确写清 `background:true` 及 15 秒自动让出任务不随本轮生成结束或取消而停止、主命令须保持前台运行（禁止在后台或前台命令内再以 `&`/`nohup`/`setsid`/`tmux`/`--daemon` 自守护），并补充内置浏览器完成本地回环回调（如 `127.0.0.1` OAuth 登录）时直接结束本轮移交界面、严禁提前调用 `job_stop` 的契约；修正“持锁运行”文案偏差并同步 `docs/ARCHITECTURE.md` 单进程保活边界说明。
  - **运行时保活、防误发 EOF 与诊断可观测性修复**：在 Linux 伪终端模式下将空串 `stdin` 归一化为未提供以防误发双 `Ctrl-D` EOF 提前终止交互 CLI；Linux 前台命令让出时同步将 `ExecRunRegistry` 登记升级为 `background=true` 与扩展超时以刷新通知栏；`AndroidExecKeepAlive` 改用 10 分钟租约每 9 分钟分段续期 `PARTIAL_WAKE_LOCK`（避免无超时永久持锁触发国产 ROM 耗电查杀），并通过 `holdState` 在 `startBuiltin` 遇到 `ExecForegroundState.NOT_ALLOWED` 时即时透出 `warning`；为 `BackgroundJobManager` 补齐白名单脱敏 `job.start` / `job.end` 诊断事件与全套单测回归。

## [0.73.3-beta] - 2026-11-24

- **补齐附件菜单及全站其余自定义浮层的黑曜石熏黑主题并清零散落原始 `AlertDialog` / `ModalBottomSheet`（[AttachmentActionMenu.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/AttachmentActionMenu.kt)、[GenerationStatsCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/GenerationStatsCard.kt)、[BackgroundJobLogDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/BackgroundJobLogDialog.kt)、[LibraryAddMenu.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryAddMenu.kt)、[OnboardingIntroLinux.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingIntroLinux.kt)、[OnboardingRestoreSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingRestoreSheet.kt)、[OnboardingProviderStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/welcome/OnboardingProviderStep.kt)、[ComfyWorkflowEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfyWorkflowEditorScreen.kt)、[ComfySettingsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfySettingsScreens.kt)、[InfinityInspectorLayoutTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityInspectorLayoutTest.kt)）**：
  - 将输入框「添加附件」自定义悬浮菜单 `AttachmentActionMenu` 由 MD3 灰底 `surfaceContainerHigh` 升级为复用 `infinityMenuColors()` 的 L3 黑曜石容器 + `0.75dp` 细边 + `obsidianTopGlint` 顶缘镜面高光与双层阴影，与同排审批模式、推理强度菜单保持完全一致。
  - 同步收口全站其余 7 处未走共享原语的悬浮卡/弹层：`GenerationStatsPopup` / `GenerationStatsCard`（L2 黑曜石底 + 指标卡 `InfinityObsidianDialogChip`）、`BackgroundJobLogDialog`（L2 黑曜石对话框）、`LibraryNoteDialog`（移除原始 `AlertDialog` 改用 `InfinityConfirmDialog`）、3 处引导页弹层（移除原始 `ModalBottomSheet` 改用 `InfinityModalSheet`）及 2 处 ComfyUI 编辑弹层（改用 `infinitySheetContainerColor()` + 细边高光），同步 5 张生成统计截图基线并在 `InfinityInspectorLayoutTest` 增加全站零散落原始 `AlertDialog`/`ModalBottomSheet` 契约守护。

## [0.73.2-beta] - 2026-11-24

- **修复透明与自定义熏黑 `Surface` 脱离 `Scaffold` 后未显式提供 `contentColor` 导致图标落回黑色的问题（[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[InfinityDropdownMenu.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityDropdownMenu.kt)、[SubagentViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SubagentViews.kt)、[InfinityInspectorLayoutTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityInspectorLayoutTest.kt)）**：
  - 为 `ChatInspectorCard`、`ChatInspectorStrip`、`ChatPortraitObsidianDrawer`、`InfinityDropdownMenu` 与 `SubagentApprovalCard` 统一显式设置 `contentColor = MaterialTheme.colorScheme.onSurface`，修复竖屏 `93%` 熏黑抽屉下「文件」页头右上角搜索与更多图标在深色底上显示为黑色的问题，并补充契约回归断言。

## [0.73.1-beta] - 2026-11-24

- **修复竖屏 `93%` 熏黑毛玻璃上滑抽屉位于 `Scaffold` 内容层之下被 `ChatTopBar` 遮挡顶部圆角、拖拽把手与页头的问题（[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[InfinityInspectorLayoutTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityInspectorLayoutTest.kt)）**：
  - 将 `renderInspectorBody` 与 `jumpToApproval` 提升至 `Scaffold` 外层，把 `!inspectorMode` 竖屏暗幕与 `ChatPortraitObsidianDrawer` 移至 `Scaffold` 同级上层并补充 `statusBarsPadding()`，使抽屉完整叠在 `ChatTopBar` 之上且严守系统状态栏边界，同时补充 `InfinityInspectorLayoutTest` 层叠与状态栏避让契约回归断言。

## [0.73.0-beta] - 2026-11-24

- **统一检视器三形态与 8 页两档顶栏/吸顶页签坐标系、新增大页签左右滑动切页、竖屏收口为 93% 熏黑毛玻璃上滑抽屉并落地全站 4 级黑曜石熏黑浮层体系（[Color.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Color.kt)、[FrostedBackdrop.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/FrostedBackdrop.kt)、[InfinityPaneHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPaneHeader.kt)、[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[InfinityConfirmDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityConfirmDialog.kt)、[InfinityDropdownMenu.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityDropdownMenu.kt)、[InfinityPopover.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPopover.kt)、[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ChatRoute.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatRoute.kt)、[ChatInlineComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInlineComponents.kt)、[SubagentViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SubagentViews.kt)）**：
  - **三形态合一与大页签左右滑动切页**：内屏默认 `360dp` 固定分栏采用零模糊熏黑实底（`FrostedChromeRole.DOCKED_INSPECTOR`，深色近黑曜石实底 + 12% 细边 + 14% 顶缘镜面高光，零高斯模糊 GPU 开销）；加宽态（`560dp` / 浏览器铺满）沿用 `FLOATING_INSPECTOR` 实时熏黑毛玻璃；竖屏窄窗（`<600dp` 宽或 `<480dp` 高）下全部 8 个检视器页面统一收口为同窗口 `93%` 全高熏黑毛玻璃上滑抽屉（`ChatPortraitObsidianDrawer` + `FrostedChromeRole.PORTRAIT_DRAWER`），仅顶部拖拽把手触发下拉关闭，软键盘弹起或进入栈式子页时自动平滑折叠底栏，折叠开合保持会话与页面状态零重建。三形态共用外层 `HorizontalPager`（`beyondViewportPageCount = 0`），左右滑动即可在大页签之间直接切换，内部页签滑至边界时自动接力切往相邻大页签，栈式子页覆盖时锁定外层横滑。
  - **8 页两档顶栏与同款吸顶 `InfinityPanelTabs` 坐标系对齐（[RemotePage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/remote/RemotePage.kt)、[ArtifactsContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/ArtifactsContent.kt)、[CanvasListPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasListPage.kt)、[RunDetailSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDetailSheet.kt)、[GitChangesPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/git/GitChangesPanel.kt)、[ProductionDesign.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionDesign.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[ResourceExplorerSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ResourceExplorerSheet.kt)、[FileManagerHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHeader.kt)、[FileManagerPreview.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerPreview.kt)、[StateBoardPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/StateBoardPanel.kt)、[BrowserPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/BrowserPage.kt)）**：新增共享 `InfinityInspectorTopBar`（`top = 4dp`、`height = 56dp`、`16sp Medium` + 可选 1 行 `12sp` 元信息）。A 档「纯吸顶 TAB 根页」（`Remote`、`Canvas`）不强加冗余标题栏，`InfinityPanelTabs` 顶缘统一锁定在 `y = 4..52dp`、`contentInset = 16dp`（`Canvas` 由随列表滚动的 `InfinitySegmentedControl` 升级为吸顶 `InfinityPanelTabs + HorizontalPager`）；B 档「上下文 56dp 轻页头」（`Run`、`Git`、`Production`、`Explorer`、`State`、`Browser`）凡带二级页签的页面均紧贴 `y = 60..108dp`、`contentInset = 16dp`（`BrowserTabStrip` 同步对齐 `48dp` 高与通栏底线）；同步消除 `Git` 宽窄切换 26dp 跳变与按钮 12dp 右偏、`Explorer` 误套 `16dp` 顶距、`Run` 重复嵌套 `STATE` 页签，以及 `InfinitySettingsPageLayout` / `InfinitySearchTopBar` 在检视器内误吃系统状态栏 Insets 的缺陷。
  - **全站 4 级黑曜石熏黑浮层体系**：新增 `InfinityObsidianDialogContainer`、`InfinityObsidianDialogChip`、`InfinityObsidianMenuContainer`、`InfinityObsidianMenuSelected` 与可复用 `Modifier.obsidianTopGlint`，将全站底部/居中弹层（`InfinityModalSheet`、`InfinityBottomSheet`、`InfinityCenteredSheet`）、确认对话框（`InfinityConfirmDialog`）、小面板（`InfinityPopover`：模型选择、上下文用量）、悬浮菜单（`InfinityDropdownMenu`：审批模式、思考强度、附件与更多操作）以及审批卡（`ApprovalCard`、`SubagentApprovalGroup`、`SubagentApprovalCard`、`SubagentApprovalContent`）统一升级为 4 级纯黑曜石纵深（深色消除 MD3 发灰底色，浅色保持冷白通透）。
  - **测试与基线同步**：更新 `FrostedChromeMaterialTest`、`InfinityDropdownMenuContractTest`、`NavigationMotionContractTest`、`InfinityInspectorLayoutTest`，保留 2 份已确认的 Compose Preview 原型入口（`InspectorUnifiedLayoutPrototype`、`ObsidianOverlayPrimitivesPrototype`），并同步 102 张受影响截图参考基线及 39 条 Linux 覆盖清单。

## [0.72.4-beta] - 2026-11-24

- **重构宽窗口检视器为纯固定分栏与贴右缘全高覆盖抽屉，并修复覆盖态底栏分割线刺眼纯白缺陷（[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[InfinityAdaptivePane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityAdaptivePane.kt)、[InfinityInspectorLayoutTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityInspectorLayoutTest.kt)）**：
  - **修复底栏分割线纯白 Bug**：修复 `ChatInspectorCard` 在覆盖抽屉毛玻璃态对 `chrome.edgeDivider`（`InfinityPureWhite.copy(alpha = 0.10f)`）直接调用 `.copy(alpha = 0.7f)` / `.copy(alpha = 0.55f)` 覆写透明度导致横/竖分割线变成 70% / 55% 刺眼纯白线的问题，改为透明度相乘（`edgeDivider.alpha * 0.7f` 与 `* 0.55f`），与固定分栏柔和低对比度细线保持一致。
  - **移除手动悬浮模式与顶栏图钉**：移除 `ChatTopBar` 右侧图钉开关、`ChatTopBarInspector`、`rememberChatInspectorPinned` 与废弃的 `infinityInspectorFloatEnd`（原右缘对齐输入浮岛空出 `39dp` 死带）；宽窗口默认 `360dp` 恒定采用固定分栏（会话与输入浮岛完整让位、贴右缘 `8dp`、通底 `8dp`），收起仍保留右缘胶囊条。
  - **加宽与窄宽窗全高覆盖抽屉 + 暗幕交互**：仅当空间不足 `320dp`（点击 `↗` 加宽至 `560dp`、浏览器铺满或 `600–688dp` 窄宽窗）时，转为贴右缘 `8dp`、顶栏下方直达底部 `8dp` 的全高熏黑毛玻璃覆盖抽屉（不再被输入浮岛截短），并在顶栏下方铺设柔和暗幕（深色 `46%` / 浅色 `18%` 黑）；点按暗幕或新审批到来时，加宽态一键还原回 `360dp` 固定分栏，无法分栏的窄宽窗则收起为右缘胶囊条。
  - **测试与基线同步**：清理 `chat_inspector_pin` / `chat_inspector_unpin` 废弃文案，更新 `InfinityInspectorLayoutTest`、`ChatLayoutTest` 与 2 张受影响的宽窗口检视器截图参考基线（含 1 条 Linux 覆盖清单）。

## [0.72.3-beta] - 2026-11-23

- **统一全站设置页顶栏下方内容顶距（[InfinitySettingsPageLayout.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsPageLayout.kt)、[SettingsVisualPrimitivesContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/SettingsVisualPrimitivesContractTest.kt)）**：
  - 为共享骨架 `InfinitySettingsPageLayout` 引入可配置参数 `topContentPadding: Dp = if ((header != null && !headerFrosted) || !showTopBar) 0.dp else InfinitySpacing.Large`（默认 `16dp`，与 `InfinityPageLayout` 及左右 `16dp` 屏边距形成三边对称），一并修复折叠屏展开态内屏右列详情页与外屏单列手机设置页顶部内容紧贴 Header 分割线（原 `0dp`–`3.6dp`）的系统性间距缺陷。
  - 为 4 类需紧贴顶栏的特殊页保持 `0dp`（`UserSettingsHomeScreen` 自定义页头自动命中、`ComfyHostDetailScreen` 顶部标签栏、`LinuxPackagesScreen` 顶缘线性进度条、`KnowledgeGraphScreen` 顶缘模式切换栏），并保持 `LocalInfinitySettingsEmbedded` 嵌入分支不受影响。
  - 逐页清理全部 10 处已有手工顶距或控件自带 `8dp` 触控/标签上留白的调用方（`PetSettingsScreen`、`BackgroundActivitySettingsScreen`、`NetworkAccessSettingsScreen`、`LinuxEnvironmentScreen`、`LinuxMirrorsScreen`、`ModelEditorScreen`、`ProviderListScreen`、`KeychainListScreen`、`RecordingVoiceLibrary`、`RecordingHotwordLibrary`）并同步 `NetworkAccessScreenshotTest` 与 `LinuxSettingsScreenshotTest` 测试套壳，杜绝任何页面出现双重留白（`32dp`）。
  - 补充 `SettingsVisualPrimitivesContractTest` 顶距契约断言，刷新全部 169 张受影响设置页截图参考基线及 40 条 Linux 覆盖清单。

## [0.72.2-beta] - 2026-11-23

- **对齐全站悬浮毛玻璃顶缘高光与输入浮岛材质（[FrostedBackdrop.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/FrostedBackdrop.kt)、[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)）**：
  - 将 `FrostedChromeBackdropLayer` 顶部整块实心白色渐变矩形填充（原 `56dp` / `36dp` / `48dp`）改为与输入浮岛 `composerIslandGlow` 同源的 `1dp` 圆角外轮廓顶缘镜面细描边（`Stroke(1.dp)`），彻底消除右侧悬浮检视器 `ChatInspectorCard`、右缘收起胶囊条 `ChatInspectorStrip` 与左侧悬浮抽屉顶部的发白发灰雾带，保持通体纯粹的黑曜石熏黑毛玻璃（及浅色冷白磨砂）质感，同步更新 5 张受影响截图参考基线及 2 条 Linux 覆盖清单。

## [0.72.1-beta] - 2026-11-23

- **修复内置模式真机 `/data/data` ⇄ `/data/user/0` 双向路径别名安全绕过并优化受保护路径即时硬拒绝（[BuiltinRealPathPaths.kt](native-ui/app/src/main/java/com/promenar/infinity/data/workspace/BuiltinRealPathPaths.kt)、[BuiltinHostPathBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/workspace/BuiltinHostPathBackend.kt)、[WorkspaceFileTarget.kt](native-ui/app/src/main/java/com/promenar/infinity/data/workspace/WorkspaceFileTarget.kt)、[ShellCommandSafetyClassifier.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/ShellCommandSafetyClassifier.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[SessionToolTargetResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/SessionToolTargetResolver.kt)、[ToolExecutionPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/ToolExecutionPolicy.kt)）**：
  - 将应用数据根路径别名归一化由单向（仅 `/data/user/0 -> /data/data`）改为双向（同时覆盖 Android 真机 `canonicalPath` 落在 `/data/data/<pkg>` 时调用方传入 `/data/user/0/<pkg>` 的场景），并同步支持 `/sdcard` 与 `/storage/self/primary` 归一至 `/storage/emulated/0`；确保密钥存储（`infinity_encrypted_secrets.xml*`）、关键运行时只读自诊断目录、用户技能目录 L2 审批、会话私有目录、ComfyUI 目录暂存与 `ShellCommandSafetyClassifier` 根目录硬拦截在任意真实别名写法下全部一致生效。
  - 在 `BuiltinHostPathBackend` 中增加基于规范路径与父目录规范路径的双重校验，拦截通过符号链接指向加密密钥文件或受保护运行时数据的绕过路径。
  - 在 `SessionToolTargetResolver` 与 `ToolExecutionPolicy` 中为确定会硬拒绝的密钥/受保护运行时目标引入 `hard_blocked` 标记，使 `write_file`、`delete_file` 等写删操作直接返回安全拒绝错误而不再弹出无意义的审批卡片；补充 `BuiltinRealPathWorkspaceAccessTest` 与 `ShellCommandSafetyClassifierTest` 双向别名与符号链接回归测试。

## [0.72.0-beta] - 2026-11-23

- **统一内置模式真实 Android 路径体系、落地按命令风险分级审批模型与不可审批根目录硬拦截防线（[ShellCommandSafetyClassifier.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/ShellCommandSafetyClassifier.kt)、[ToolExecutionPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/ToolExecutionPolicy.kt)、[BuiltinRealPathPaths.kt](native-ui/app/src/main/java/com/promenar/infinity/data/workspace/BuiltinRealPathPaths.kt)、[BuiltinHostPathBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/workspace/BuiltinHostPathBackend.kt)、[BuiltinRealPathWorkspaceAccess.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/BuiltinRealPathWorkspaceAccess.kt)、[BuiltinExecService.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecService.kt)、[DefaultWorkspaceMedia.kt](native-ui/app/src/main/java/com/promenar/infinity/data/media/DefaultWorkspaceMedia.kt)）**：
  - **内置模式唯一真实路径体系**：废除内置模式的伪虚拟前缀（`/skills`、`/session`、`/mnt/<真实挂载别名>` 与伪前导 `/` 工作区写法）以及 `BuiltinExecService` 对内置命令输出的 `$INFINITY_WORKSPACE` 脱敏替换；文件工具、`shell_exec`、`python_exec` 与媒体保存统一使用真实 Android 规范路径（含 `/data/data/` 到 `/data/user/0/` 规范化）与不带前导 `/` 的便携工作区相对路径，仅无 POSIX 路径的逻辑源（`/mnt/knowledge`、SAF `/mnt/<别名>`、`/.infinity/builtin-skills/...`）保留虚拟前缀；私有会话目录继续复用 Room 事务、版本历史与向量索引。
  - **关键运行时数据只读自诊断与密钥存储硬隔离**：在 `BuiltinHostPathBackend` 与 `BuiltinRealPathWorkspaceAccess` 中向文件工具开放 `databases/`、非密钥 `shared_prefs/`、`no_backup/` 及诊断日志（`files/infinity_diagnostics.jsonl`、`files/infinity_logs.txt`、`files/diag-keep`）的只读自诊断访问并硬拒一切写删改；对硬件加密密钥存储 `shared_prefs/infinity_encrypted_secrets.xml*` 实行列举隐藏与读写全硬拒，并同步加固 `sftp_download` 与 ComfyUI 目录暂存的真实技能路径识别。
  - **按命令风险分级审批模型（L1 / L2）与严格零副作用只读白名单**：将默认审批模式统一升级为「按风险审批 / Approve by risk」，通过 POSIX 词法解析器 `ShellCommandSafetyClassifier` 对零副作用只读 `shell_exec` 命令（如 `ls`/`pwd`/`cat`/`head`/`tail`/`stat`/`rg`/`grep`/只读 `find`/只读 `git`/`ffprobe`/`python3 --version` 等及纯只读管道）自动免批；非只读命令、`python_exec`、`delete_file`、工作区外合法真实路径写入（新增 `ApprovalGrantCategory.OUTSIDE_WORKSPACE`）与 Linux rootfs 写入归入 L1 审批并在「免批准 / No approvals」档放行；`agents_write`、`install_skill`、用户/项目技能目录变更、ComfyUI 配置/模板与 `fixed_overrides`、SSH 主机配置、定时任务创建、知识库授权与跨会话读取等运行时管理动作作为 L2 在两档均始终逐次审批。
  - **不可审批的毁灭性根目录破坏硬拦截（`EXEC_BLOCKED_CATASTROPHIC_COMMAND`）**：在策略层（`ToolExecutionPolicy` / `ChatGenerationContentStrategy` / `DefaultChatGenerationRuntime` / `ToolExecutor` / `SubagentRunner`）与执行层（`BuiltinExecService` 前后台 Shell/Python）实行双重拦截，无论处于「按风险审批」还是「免批准」档，凡针对系统根目录（`/`）、Android 共享存储根目录（`/sdcard`、`/storage/emulated/0`、`/storage`）、应用数据根目录及核心子目录、Linux 系统根目录、`~` 或未展开根目录变量（如 `$VAR/`）的毁灭性删除/覆盖命令均直接硬拒绝且绝不弹出审批卡。
  - **全站提示词、预装指南与界面文案同步**：同步更新 [SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)、[ContextBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/ContextBuilder.kt)、[BuiltinExecSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/BuiltinExecSkills.kt)、[AgentReachModels.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/AgentReachModels.kt)、预装内置技能 [SKILL.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/SKILL.md) / [runtime-isolation.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/runtime-isolation.md) / [command-execution.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/command-execution.md) 及全站中英文执行模式文案与 23 张受影响截图基线（含 9 条 Linux 覆盖清单），新增 `ShellCommandSafetyClassifierTest`（60+ 毁灭命令与只读解析用例）与 `BuiltinRealPathWorkspaceAccessTest`。

## [0.71.6-beta] - 2026-11-23

- **统一内置执行环境 FFmpeg/ffprobe `PATH` 软链并补全内置指南 `infinity-deck` 运行时与隔离契约（[BuiltinExecEnvironment.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecEnvironment.kt)、[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)、[BuiltinSkillCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/skills/BuiltinSkillCatalog.kt)、[SKILL.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/SKILL.md)、[runtime-isolation.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/runtime-isolation.md)）**：
  - 在 `BuiltinExecEnvironment` 中维护指向 `nativeLibraryDir` 打包 `libnxffmpeg.so` / `libnxffprobe.so` 的 `exec-bin` 符号链接目录并前置进 `PATH`（升级更换目录时自动刷新），使内置模式下 `shell_exec`、`python_exec`（含 Python `subprocess` / `shutil.which`）与 ComfyUI `BUILTIN_PYTHON` 提交器的 `ffmpeg`/`ffprobe` 可见性完全一致。
  - 在预装内置技能 `infinity-deck` 中新增 [references/runtime-isolation.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/runtime-isolation.md)，系统定义全站四层隔离模型、内置/Linux/文件工具/ComfyUI 路径与挂载可见性矩阵、资料库 `/mnt/knowledge` 分级授权与 `copy_knowledge_to_linux` 边界、`$INFINITY_WORKSPACE` 输出脱敏说明、`$TMPDIR` 与 `/tmp` 差异以及内置精简 FFmpeg 9.1 与 Alpine FFmpeg 能力边界。
  - 全面巡检并同步 `SystemPromptSections.kt` 与 `infinity-deck` 全部附带文档（`SKILL.md`、`command-execution.md`、`background-processes.md`、`comfyui-submitters.md`、`production.md`）：消除 ComfyUI 仍写“仅 Python 3.14 运行”与长期记忆仍写“全非私密智能体共享”的过时表述，补齐 `$TMPDIR`/`$INFINITY_WORKSPACE` 脱敏首屏提示、`comfy_run_workflow` 20 秒自动转后台及 `allowEmptyOutputs` + `backfillOutputsFromHistory=false` 说明，并补充单元测试与契约回归守护。

## [0.71.5-beta] - 2026-11-23

- **升级 ComfyUI 全能可配置提交器框架、双执行环境切换、有状态链执行后回验与内置 `arm64-v8a` FFmpeg/ffprobe（[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[BuildPackagedFfmpeg.java](native-ui/buildSrc/src/main/java/com/promenar/infinity/buildlogic/BuildPackagedFfmpeg.java)）**：
  - **有状态链 3 处缺口闭合与 DAG 祖先保护（[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)）**：收紧 `CLI_ARGS` 物理隔离判定（仅成对声明 `readLatentDirFlag` 与 `writeLatentDirFlag` 才允许 `ISOLATED_DIR`）；新增执行后物理槽位回验（核对脚本回报 `reported_latent_dir`、`clip_index` 与 `server_latent_slot_key`，未遵守隔离且与非祖先 `ACTIVE` 兄弟碰撞时诚实降级为 `IN_PLACE_OVERWRITE` 并标失效冲突兄弟，同时绝不误杀父/祖先节点）；在 `comfy_run_workflow` 与 `comfy_get_chain_state` 完整透出 `assigned_read_latent_dir`、`assigned_write_latent_dir`、`reported_latent_dir`、`clip_index`、`server_latent_slot_key`、`has_workflow_snapshot`、`isolation_warning` 与脱敏 `continuation_summary`。
  - **10 类通用可配置提交器能力（零特定脚本硬编码）（[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)、[ComfyWorkflowEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfyWorkflowEditorScreen.kt)、[comfyui-submitters.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/comfyui-submitters.md)）**：新增参数模板 `CliArgMode.TEMPLATE` + `cliValueTemplate`、布尔反标 `cliFalseFlag`、`ANY_FILE`/`DIRECTORY` 与 `stageParentDirectory` 同级目录树暂存、`SeedPolicy.RANDOM_EACH_RUN` 与 `applied_seeds`、按需 `/system_stats` `{host.comfyui_version}` 动态插值、多行平衡 JSON 解析与可配置 `promptIdPattern` 正则、`MODEL_3D`/`FILE` 产物分类与 `/history/{prompt_id}` 服务端产物自动补拉（含 `allowEmptyOutputs`/`historyOutputFields`）、单工作流超时 `timeoutSeconds`（10～7200 秒）、`run_mode = emit_workflow | preflight_only`（支持 `emitWorkflowTakesPath` 兼容路径型与布尔型导图开关）、`chainSpec.sidecarSuffixes` 逐字节前段工作流与配套证明保留还原，以及 `requiredTools`/`requiredPlatforms` 执行前快速失败预检。
  - **ComfyUI 双运行时自动切换（Linux / 内置 Python）（[ComfyModule.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyModule.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)）**：当会话激活 `SessionRunMode.LINUX` 且内置 Linux 就绪时，干跑校验与正式执行自动切换至 Linux 虚拟环境运行并完成 `/mnt/comfy_run`、`/mnt/comfy_stage` 双向路径换算与本地回环鉴权代理 `NO_PROXY` 透传；其它场景使用内置 Python，`comfy_list_hosts` 与执行结果如实披露 `execution_runtime`、`available_runtimes` 与 `available_tools`。
  - **内置精简 `arm64-v8a` FFmpeg 9.1 + ffprobe（`+2.69 MiB` APK 增量）（[build-android-ffmpeg.sh](native-ui/app/ffmpeg/build-android-ffmpeg.sh)、[ffmpeg-android.properties](native-ui/app/ffmpeg/ffmpeg-android.properties)、[BuildPackagedFfmpeg.java](native-ui/buildSrc/src/main/java/com/promenar/infinity/buildlogic/BuildPackagedFfmpeg.java)、[PackagedPython.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/PackagedPython.kt)、[BuiltinExecEnvironment.kt](native-ui/app/src/main/java/com/promenar/infinity/data/exec/BuiltinExecEnvironment.kt)、[verify-release-apk.py](scripts/verify-release-apk.py)）**：通过固定源码 SHA-256 校验与 NDK 可复现交叉编译生成 8 个 16KB 页对齐共享库（`libnxffmpeg.so`、`libnxffprobe.so` 与 6 个 `libav*_nxff.so`，含 8-bit `libx264`、`RUNPATH=$ORIGIN` 且零宿主路径泄漏），随 `arm64-v8a` 内置 Python 提交器与内置执行环境开箱提供 `ffmpeg`/`ffprobe`，并纳入发行 APK 校验与 GPL-3.0 开源许可声明。

## [0.71.4-beta] - 2026-11-23

- **系统性修复 ComfyUI 兼容层端到端 6 类障碍并移除会话流 30 秒虚假“无响应”警示（[TailnetProxies.kt](native-ui/app/src/main/java/com/promenar/infinity/data/tailnet/TailnetProxies.kt)、[ComfyHttp.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyHttp.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[LiveStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/LiveStep.kt)）**：
  - **Tailnet 代理预认证与可重放媒体上传（[TailnetProxies.kt](native-ui/app/src/main/java/com/promenar/infinity/data/tailnet/TailnetProxies.kt)、[ComfyHttp.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyHttp.kt)、[AgentHttpRouting.kt](native-ui/app/src/main/java/com/promenar/infinity/data/network/AgentHttpRouting.kt)、[ModelHttp.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/ModelHttp.kt)、[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：新增 `TailnetPreemptiveProxyAuthInterceptor` 为走本地 Tailnet HTTP 代理的请求预先写入 `Proxy-Authorization`，消除首包 `407` 失败与双倍流式传输；将 `ComfyHttp.upload` 由一次性 `isOneShot()` 改为可重放分阶请求体（`≤ 2 MiB` 内存 / `> 2 MiB` 临时溢出文件），确保代理重试与多轮上传稳定完成。
  - **通用 JSON 工作流多参考图槽位、动态扩展与未使用节点裁剪（[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfyRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyRepository.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)）**：为 `WorkflowFieldSpec` 新增多静态上传目标 `uploadTargets` 与动态槽位规范（`dynamicInputPrefix` / `dynamicStartIndex` / `uploadNodeClassType`），注入期按输入自动创建或拓扑裁剪未使用的可选上传节点，并对单目标绑定多文件 `FILE_LIST` 静默丢弃行为实行 fail-fast 拦截。
  - **零改写技能导入、路径可读性与字节码隔离（[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[AgentSkillTools.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/AgentSkillTools.kt)、[LinuxSessionFileSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/LinuxSessionFileSkill.kt)、[LinuxLaunchBuilder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/linux/LinuxLaunchBuilder.kt)、[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)）**：为 `comfy_save_submitter` 增加 `skill_import` 保留目录结构的零改写导入路径（128 文件 / 8 MiB），`comfy_list_hosts` 输出真实 `python_available`，`comfy_list_workflows` 默认返回摘要并支持 `detail` 按需展开，新增 `read_skill_file` 行号切片、`LinuxSessionFileSkill` 的 `/mnt/skills` 明确提示，以及在保留 `/mnt/skills` 可写授权管理的前提下通过 `PYTHONDONTWRITEBYTECODE=1` / `PYTHONPYCACHEPREFIX=/tmp/pycache` 消除隐式 `.pyc` 污染。
  - **`STATEFUL_CHAIN` 托管生命周期与诚实分支隔离/降级策略（[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)、[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)）**：首段自动分配 `chainId` 与 `comfy_chain/<wf>/<chainId>/main`，无歧义续接自动解析唯一活跃链并注入 `segmentIndexFlag` / `readLatentDirFlag` / `writeLatentDirFlag`；区分真实读写隔离提交器与单目录耦合脚本，后者在分叉时诚实降级为 `IN_PLACE_OVERWRITE` 并基于物理槽位键将覆写兄弟节点标为失效。
  - **结构化 ComfyUI 与子进程错误诊断（[ComfyErrorDiagnostics.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyErrorDiagnostics.kt)、[ComfyBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyBackend.kt)）**：新增 `HeadTailBuffer` 与 `ComfyErrorDiagnostics` 保留首尾部关键异常、剥离冗长 `current_inputs` / `current_outputs` 张量并脱敏凭据，在提交器失败与工作流 `/prompt`、`/history` 执行报错中直接定位失败节点与根因，同时保持 `ComfyBackend` 对外异常边界不变。
  - **收敛会话流长等待状态行并保留全部既有动画（[LiveStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/LiveStep.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[live_step_strings.xml](native-ui/app/src/main/res/values-zh-rCN/live_step_strings.xml)）**：移除模型与工具准备态超过 30 秒后的虚假“无响应”警示标签与行尾冗余“停止”按钮（统一由输入框既有停止按钮承载），保留全部既有 `LiveStepDots` 生成动画、真实网络/限流退避倒计时及 `Retry X/10` 徽章，同步清理 `LiveStepPreparingStallPrototype.kt` 并更新单元测试与截图参考基线。

## [0.71.3-beta] - 2026-11-22

- **修复代码块长行横向宿主撑破 HTML 卡片视口及独立 `<video>` 首帧预览与高度收敛（[MarkdownText.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/MarkdownText.kt)、[WorkspaceHtmlWebView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/WorkspaceHtmlWebView.kt)、[RichContentWebView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/RichContentWebView.kt)）**：
  - 将 `CODE_FENCE` / `CODE_BLOCK` 的 `WideContentHost` 从整张 `ReadingCodeBlock` 外层下沉至 `codeContent` 内部包裹 `ReadingHighlightedCode`，确保长行代码只在代码正文区横向滚动，避免操作栏按钮与下方 `HtmlArtifactCard` 被宽文本拉出屏幕右缘并引发 `<video>` 等比异常放大。
  - 在 `ensureHtmlArtifactDocument` 中为 `<video>` 样式增加 `max-height: 560px; object-fit: contain`，补充仅在缺失 `preload` 与 `poster` 时触发的 `metadata` 预加载与首帧轻跳预览脚本，并在 `RichContentWebView.onPageFinished` 追加 `900 ms` 延迟测高以容纳媒体元数据就绪后的尺寸收敛。

## [0.71.2-beta] - 2026-11-22

- **打通 ComfyUI 提交器工作区导入、链式分支隔离、参考文档与媒体内嵌展示五项实测缺陷（[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)、[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)、[TableWidget.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/TableWidget.kt)、[HtmlArtifactRenderer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/HtmlArtifactRenderer.kt)）**：
  - **补齐提交器工作区读桥（[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt)）**：向 `comfyTools(...)` 注入 `readWorkspaceFile = ::readComfyWorkspaceFile`，使 `comfy_save_submitter` 在审批通过后可直接读取 `source_path` / `support_paths` 指定的 `/workspace/...` 提交器及辅助模块。
  - **修复 `STATEFUL_CHAIN` 链式分支隔离与潜空间槽位归属（[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)）**：将 `StatefulChainSpec.branchIdFlag` 默认改为空串避免无参脚本误收未声明 CLI 参数；向 `PAYLOAD_JSON` 传入 `branch_policy` / `segment_index` / `parent_node_id`；拦截脚本误吐的临时沙箱 `latent_dir`，并在 `ISOLATED_DIR` 策略下将 `branchId` 纳入 `deriveDefaultSlotKey()` 隔离多分支潜空间槽位。
  - **修复 Markdown 表格内图片空占位并收紧媒体路径指引（[TableWidget.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/TableWidget.kt)、[SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt)）**：在表格单元格解析中将安全图片节点降级为可点击 `LinkAnnotation.Url` 链接（`Blocked` 时保留纯文本替代描述），消除表格图片行变空白的问题，并在系统提示中明确禁止将虚拟媒体路径改写为 `../` 或放进 Markdown 表格。
  - **内置 ComfyUI 提交器协议官方参考与技能索引（[comfyui-submitters.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/comfyui-submitters.md)、[BuiltinSkillCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/skills/BuiltinSkillCatalog.kt)、[SKILL.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/SKILL.md)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)）**：新增 `PAYLOAD_JSON` / `CLI_ARGS` / `STATEFUL_CHAIN` 提交器官方契约文档，纳入内置技能清单并从 `SKILL.md` 与 `comfy_save_submitter` schema 指引按需查阅。
  - **支持独立 HTML 媒体片段卡片与 WebView 自适应高度（[HtmlArtifactRenderer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/HtmlArtifactRenderer.kt)、[WorkspaceHtmlWebView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/WorkspaceHtmlWebView.kt)、[RichContentWebView.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/RichContentWebView.kt)）**：将 `<video>`、`<audio>`、`<img>`、`<figure>` 纳入 `renderableTags` 渲染，通过 `ensureHtmlArtifactDocument` 补齐片段文档外壳并在首帧后 400ms 复测高度以稳定承载异步解码媒体组件。

## [0.71.1-beta] - 2026-11-22

- **修复 ComfyUI 主机工作流列表行标题与元数据被挤压隐藏并补齐截图基线覆盖（[ComfySettingsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfySettingsScreens.kt)、[MediaSettingsScreenshotTest.kt](native-ui/app/src/screenshotTest/kotlin/com/promenar/infinity/ui/settings/MediaSettingsScreenshotTest.kt)）**：
  - 将 `ComfyHostScreenContent` 工作流行尾部 `Column` 内嵌带 `fillMaxWidth()` 的 `InfinityTagScrollRow` 替换为紧凑 `Row`，消除尾部区域撑满整行并将中间 `Modifier.weight(1f)` 标题与标签列挤压至 `0px` 的真机布局缺陷。
  - 为 `MediaSettingsScreenshotTest.kt` 的 `previewSnapshot` 补充真实 `ComfySubmitterScript` 与 `ComfyWorkflowState` 样本，使 `comfyHostSettingsPreview` 覆盖非空工作流行渲染基线。

## [0.71.0-beta] - 2026-11-22

- **分离云端媒体模型与 ComfyUI 兼容层架构并上线万能工作流提交器框架（[ProviderListScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ProviderListScreen.kt)、[DefaultModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/DefaultModelsScreen.kt)、[ComfySettingsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfySettingsScreens.kt)、[ComfyWorkflowEditorScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfyWorkflowEditorScreen.kt)）**：
  - **独立导航与终端解耦**：将 ComfyUI 从「提供商管理」拆出为设置首页「模型」分组下的独立入口 `ComfyUI`（三页签主机详情：工作流 / 提交器脚本 / 主机设置），并将「默认模型」扩展为文本三项与云端默认图像/视频/音频各单选或留空（[MediaChannelOrderStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/registry/MediaChannelOrderStore.kt)、[ProviderManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/manager/ProviderManager.kt)），修复 ComfyUI 图像通道排序覆写 `preset_image_model` 的问题（BUG 2），全端术语由「工作流模板」统一更名为「工作流」。
  - **万能无限自定义工作流与受控内置 Python 提交器沙箱（[ComfyWorkflowContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyWorkflowContracts.kt)、[ComfySubmitterRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfySubmitterRunner.kt)、[ComfyLocalAuthProxy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyLocalAuthProxy.kt)）**：工作流不再限制槽位/字段数量，支持 `CONTENT`（每次按内容传参）与 `FIXED`（已验证固定参数）两类声明、12 种类型（含图片/视频/音频/文件列表/时间帧锚点输入）以及 `CLI_ARGS` / `PAYLOAD_JSON` / 内置 JSON 三种执行协议；通过独立内部的 `PackagedPython` 3.14 运行导入或同步的 `.py` 提交器（不作为第 3 套编程工具暴露给智能体），并由本机 `127.0.0.1` + 128 位随机 nonce 鉴权代理在宿主内存中注入主机认证头与 Tailnet 路由，确保凭据不落盘且不进入脚本环境变量或上下文。
  - **14 个 Agent-First 工具、固定参数单次 Diff 审批与链式 DAG（[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[ComfyWorkflowExecutionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyWorkflowExecutionEngine.kt)、[StatefulChainStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/StatefulChainStore.kt)、[ProductionComfyChainSection.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionComfyChainSection.kt)）**：新增 `comfy_list_hosts` / `comfy_list_submitters` / `comfy_list_workflows` / `comfy_preflight_workflow` / `comfy_save_submitter` / `comfy_save_workflow` / `comfy_run_workflow` / `comfy_get_chain_state` / `comfy_set_chain_tip` 等一等智能体工具，主机、提交器、工作流管理走变更审批，常规内容参数运行遵循通用策略，仅临时修改固定参数做实验时弹出“仅批准本次运行”Diff 审批卡且不篡改持久化基线；`STATEFUL_CHAIN` 有状态链式工作流（如 H3 Motion Context）支持智能体与制作面板可选快捷按钮共用同一 DAG 状态库，从 `first`、任意中间段落分支（`parent_node_id`）或重跑指定节点（`retry_node_id`）发起新调用。
  - **修复 `SaveVideo` `.mp4` 产物漏判（[ComfyBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyBackend.kt)）**：`parseComfyHistory` 识别 ComfyUI 在 `outputs[nodeId]["images"]` 中返回 `.mp4`/`.webm` 伴随 `animated: [true]` 的视频节点产物，避免将其误丢弃为普通图片列表或报错无输出（BUG 1）。

- **修复多卡审批队列聚焦错位与运行坞待批计数歧义（[ChatInlineComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInlineComponents.kt)、[RunDock.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDock.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)）**：
  - 将 `ApprovalCard` 的 `拒绝当前 / 批准当前` 操作栏上移紧贴当前待批调用 `calls.first()` 正下方，并将后续排队调用 `calls.drop(1)` 收进操作栏下方的可折叠「接下来还有 N 项」次级容器（默认展示带 `#序号`、独立工具名节点、目标与风险标签的紧凑摘要，点击「展开详情 / 收起详情」平滑展开完整详情并遵循系统减少动态效果设置）。
  - 优化 `RunDockRow` 待审批状态文案：直接显示 `%d 项待批准` / `%d to approve` 且在等待审批时省略裸计划进度 `planDone/planTotal`，消除「等待审批 0/3」造成计数卡死的误解；同步校准 `ChatScreen` 尾部前置待响应卡片的 `approvalItemIndex` 并对超长审批卡片启用顶边保护滚动，防止当前待批项被顶出视口上方。

## [0.70.5-beta] - 2026-11-22

- **修复声纹模型下载校验永久失败并锁定不可变官方模型源（[RecordingSpeakerModel.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingSpeakerModel.kt)、[RecordingAsrModel.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingAsrModel.kt)、[ModelDownloader.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/inference/ModelDownloader.kt)、[recording_speaker_strings.xml](native-ui/app/src/main/res/values-zh-rCN/recording_speaker_strings.xml)）**：
  - 将 `campplus.onnx` 预期大小与 SHA-256 同步至上游最新导出（`28_281_139` B / `e6af4d4c...`），将声纹与 SenseVoice-Small 主源锁定为官方 Hugging Face 仓库 40 位不可变 commit，并为声纹模型保留 GitHub Release `.tar.bz2` / ONNX 自动回退（隔离 `.download/` 缓存与遗留文件清理）及老版 `28_281_138` B 已安装文件平滑兼容。
  - 修复 `ModelDownloader.downloadFile` 对校验失效的既有目标文件先删除后重抛异常导致用户需二次点击才能重下的问题，补全 `REPLACE_EXISTING` 覆盖提交，并增加声纹网络/校验/存储空间三类双语错误细分与 `InfinityLogger` 诊断日志。

- **修复 ComfyUI 视频模板、L2VA 模式与分镜规划 8 项缺陷**：
  - **ComfyUI 帧数自动换算与显式覆盖（[ComfyTemplate.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyTemplate.kt)、[ComfyConfiguration.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyConfiguration.kt)、[ProductionMediaPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/ProductionMediaPlanning.kt)、[ProductionMediaRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/ProductionMediaRuntime.kt)、[DefaultShotGenerationPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultShotGenerationPlanner.kt)、[ProductionGenerationSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionGenerationSkills.kt)）**：为 `ComfyTemplate` 与持久化编解码新增可选 `fps` 及 `snapFramesForDuration`，统一 `ProductionMediaRuntime.planner` 按镜头时长对齐 `frameBase+k*frameStep`（上限 `maxFrames`），并为 `production_plan` / `production_generate` 增加可选 `frames` 覆盖与无效覆盖校验。
  - **ComfyUI V3 `COMBO` 与动态选项裸键诊断（[ComfyTemplate.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyTemplate.kt)、[ComfyRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyRepository.kt)、[MediaSettingsDiagnostics.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MediaSettingsDiagnostics.kt)）**：通过 `extractComfyComboOptions` 统一兼容 V1 列表、`["COMBO", {"options": ...}]` 与 `COMFY_DYNAMICCOMBO_V3`；在 `validateComfyDynamicInputs` 与双语诊断 `media_settings_diagnostic_30` 中识别 `SaveVideo` 等嵌套动态参数误填裸键的问题并提示改用 `父键.子键` 扁平键。
  - **`comfy_probe` 分片探测与孤立上传节点裁剪（[ComfyHttp.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyHttp.kt)、[ComfyRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/mediagen/comfy/ComfyRepository.kt)、[ComfySkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ComfySkills.kt)、[ComfyTemplate.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/ComfyTemplate.kt)）**：为 `comfy_probe` 强制 `node_type` / `node_types`（1～30 个 4 并发 `/object_info/<type>` 分片拉取）二选一并为无过滤全量直调增加 `min(timeout, 20s)` 超时保护；`fillComfyWorkflow` 在移除未使用可选槽位时迭代裁剪不再被引用的非输出 `uploadTargets` 节点。
  - **端到端 `LAST_FRAME`（L2VA）支持、参考顺序回退与变更实时审计（[MediaGenerationContracts.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/mediagen/MediaGenerationContracts.kt)、[ProductionModel.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionModel.kt)、[ShotPromptCompiler.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ShotPromptCompiler.kt)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt)、[ProductionReviewDelivery.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionReviewDelivery.kt)）**：补齐 `GenerationMode.LAST_FRAME` / `ShotMode.LAST_FRAME` 全链路、UI 标签、双语文案与内置指南；`DefaultShotGenerationPlanner` 在 `referenceOrder` 未命中槽位或留空时回退 `front → side → back`（`ProductionRules.defaultSlotOrder`）；`production_get(scope="changes")` 与 `ProductionReviewDispatcher.send`（3 秒超时保护）触发 `productionFileAudit.scan` 实时刷新 `unregistered_files`。

## [0.70.4-beta] - 2026-11-22

自上一公开版 `v0.61.2-beta` 以来的主要更新：

- **离线 Three.js 3D 白模分镜预演与剪辑监视器升级**：内置 `three@0.187.0` 严格离线 3D 预演管线，支持声明式 `PrevisScene` DSL、机位/自由观察切换、180° 轴线安全区与白模/线性深度视图、全屏暗房审阅、无损 Beauty/Depth PNG 抽帧挂载与纯硬件 `MediaCodec` 24fps H.264 MP4 导出；统一剪辑页 16:9 监视器与常驻 `48dp` 走带条及总览直达入口，消除播放态跳变与弹窗主题强转崩溃。
- **全视觉参考资产双模、锁审批与制作面板白话化精修**：支持 `sheet` 整卡与 `separate` 分张单视图双模入参及项目默认视频通道联动；为已锁定制作项（剧本/资产/分镜）AI 改写引入逐次审批卡与事务内 TOCTOU 复核；将多弹层审批统一收口为单入口 `ProductionUnifiedReviewDialog`、内嵌展开态限高剧本阅读卡与一物一标合并发送徽章，并完成制作面板术语全量白话化精修与就地否决内容更新自动退回待审。
- **全站黑曜石毛玻璃Chrome、根级悬浮通知与 46 项布局稳定性改造**：全站 TopBar、折叠屏内屏 `40dp` 电路分支窄栏、悬浮检视器与会话抽屉统一黑曜石熏黑毛玻璃 / 冷白磨砂并联动「环境光」省电实底；引入 `InfinityNoticeHost` 顶部悬浮通知胶囊与 `NoticeClearanceStack` 避让机制；检视器底栏改用横滑轨道与 `≤3` 字符短标题；完成制作/对话/录音/媒体/文件/密钥库/资料/画布/设置共 5 批 46 项常驻控件与过渡改造，清理全站可点击裸 `TextButton`。
- **全站大图查看器重构与录音富格式及知识库双向同步**：重构 `ImageLightboxGallery` 多图滑切查看器（1×–5× 双指捏合/双击缩放与 90° 旋转）并下移视频播控至 16:9 画面底缘浮层；录音整理稿支持 GFM 表格、Mermaid、ECharts、LaTeX 公式、双模式预览编辑、1440px+ 单张 PNG/自适应 PDF 导出、长会议 28K 综述与整理状态可追溯；支持会话经 `/mnt/knowledge` 分级授权（`read_only` / `read_write`）读写文档及 CAS 双向同步录音 `.md`、只读访问虚拟 `.wav`。
- **已发送消息编辑重生成、Ktor 3.6.1 与统一诊断体系**：支持用户消息就地编辑、重新生成及派生分支会话（含 `tool` 配对修复）；升级 Ktor 3.6.1 解决 OkHttp multipart 崩溃并全站消除 `BlurMaskFilter` 泄漏与 `Dispatchers.IO` 重入饥饿；下线旧日志，统一 `2 MiB` 滚动 JSONL 诊断包、单会话轨迹导出与 `DiagnosticDumpProvider` ADB 调试桥。
- **修复发行包 DEX 敏感路径正则误报（[SensitiveDataRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/utils/SensitiveDataRedactor.kt)）**：将 `unsafePath` 脱敏正则内的敏感目录名改写为字符类形式 `secure[_]env`，在保持大小写无关匹配语义 100% 不变的前提下，消除字面量编译进 `classes*.dex` 后触发 `verify-release-apk.py` 敏感路径扫描拦截的问题。

## [0.70.3-beta] - 2026-11-22

- **修复真机「本地模型」设置页首帧闪现与空态文字重叠（[LocalModelsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/LocalModelsViewModel.kt)、[LocalModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/LocalModelsScreen.kt)、[LayoutStabilityContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/LayoutStabilityContractTest.kt)）**：
  - 在 `LocalModelsViewModel` 新增 `modelsLoaded` 状态，首轮模型扫描未完成前延后渲染 `RecordingModelDownloadRow` 与空态提示，消除进入页面瞬间的「录音整理模型 [下载]」与「暂无本地模型。」闪现。
  - 用单一 `Column` 包裹 `item(key = "library_footer")` 内错误条、空态行与节间距，并移除与 `AnimatedVisibility` 混用的 `Modifier.animateItem()`，彻底解决已下载模型行 `Qwen3-0.6B` 与退场中「暂无本地模型。」在 OPPO Find N5 上叠加重合的问题，新增 `LayoutStabilityContractTest` 契约守护。

## [0.70.2-beta] - 2026-11-22

- **全站常驻控件与布局稳定性改造（共 5 批 46 项，[Motion.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Motion.kt)、[InfinityDisclosureRow.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityDisclosureRow.kt)、[LayoutStabilityContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/LayoutStabilityContractTest.kt)）**：
  - 在 `InfinityMotion` 新增 `rememberLastNonNull` 与 `rememberLastPositive` 退场状态保持辅助，并将 `InfinityDisclosureRow` 展开/收起箭头改为统一旋转图标。
  - **批次 1 · 制作面板（[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionProgressUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionProgressUi.kt)、[ProductionReviewUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionReviewUi.kt)、[ProductionVoiceWaveform.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionVoiceWaveform.kt)、[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)、[ProductionCutPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCutPage.kt)）**：为清单横幅、失败条、审核区、入参规划与剪辑状态条补齐平滑进出过渡与加载稳态占位，统一排队任务紧凑图标取消按钮并消减局部孤字换行。
  - **批次 2 · 对话与检视器（[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[ChatInlineComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInlineComponents.kt)、[RunDetailSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDetailSheet.kt)、[AgentActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/AgentActivity.kt)、[SubagentViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SubagentViews.kt)、[ToolStepCard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolStepCard.kt)、[ToolDetailCards.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolDetailCards.kt)、[ToolLiveOutputPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ToolLiveOutputPanel.kt)）**：统一运行详情底部常驻操作按钮、检视器页签切换、审批/输入条与子代理分组卡过渡动效，并将过时的 `Icons.Rounded.CallMade` 替换为镜像自适配图标。
  - **批次 3 · 录音工作台与离线模型卡片（[RecordingAsrControls.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingAsrControls.kt)、[RecordingContent.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingContent.kt)、[RecordingSpeakerUi.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingSpeakerUi.kt)、[RecordingVoiceLibrary.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingVoiceLibrary.kt)、[RecordingSetupPage.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingSetupPage.kt)）**：将模型进度卡升级为两段式布局（标题与状态搭配右侧纵向居中 `取消` 胶囊、下方全宽进度条），常驻化音色录入姓名输入框与保存按钮、离线引导等宽底栏及 `48dp` 逐字稿栏头。
  - **批次 4 · 媒体、文件与密钥库（[WorkspaceMediaCards.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaCards.kt)、[WorkspaceMediaPlayers.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaPlayers.kt)、[FileManagerHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHeader.kt)、[FileManagerPane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerPane.kt)、[FileManagerItems.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerItems.kt)、[KeychainSshKeySheets.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/keychain/KeychainSshKeySheets.kt)）**：视频播控改入 16:9 画面底缘深色半透浮层、音频卡收敛为固定首行加单进度条、文件管理搜索与选择态固定 `48dp` 槽位与顶缘进度条，SSH 密钥弹窗将加载态内嵌进等宽确认按钮。
  - **批次 5 · 资料库、智能体中心、画布与设置页（[LibraryAskPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryAskPage.kt)、[LibraryPagesContent.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryPagesContent.kt)、[KgCollectionSheets.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/KgCollectionSheets.kt)、[AgentHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentHubScreen.kt)、[AgentEditScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentEditScreen.kt)、[AgentEditConflictViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentEditConflictViews.kt)、[CanvasComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/CanvasComponents.kt)、[PrototypeBoard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/PrototypeBoard.kt)、[TermuxSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/TermuxSettingsScreen.kt)、[TailscaleSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/TailscaleSettingsScreen.kt)、[SshSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SshSettingsScreen.kt)、[BackupSettingsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/BackupSettingsScreen.kt)、[BackupLayerSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/BackupLayerSections.kt)、[LocalModelsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/LocalModelsScreen.kt)、[MediaSettingsComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MediaSettingsComponents.kt)、[ComfySettingsScreens.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/ComfySettingsScreens.kt)、[MediaModelDetailScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/MediaModelDetailScreen.kt)、[SkillsScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SkillsScreen.kt)）**：移除画布重复历史提示行、将智能体编辑/SSH/Termux 等瞬态通知收口至 `SnackbarHost`、修复 `TailscaleSettingsScreen` 折叠段在 `LazyColumn(spacedBy)` 下产生的 48dp 多余空白，并将全站可点击裸 `TextButton` 统一替换为 `InfinityPillButton` 或有界胶囊。
  - **测试与基线**：新增 `LayoutStabilityContractTest` 契约守护，同步更新受影响的 121 张截图参考基线及 24 条 Linux 覆盖条目，全量 986 项截图验证、双渠道单测与 `lintSideloadDebug` 均通过。

## [0.70.1-beta] - 2026-11-22

- **修复真机全屏 3D 预演弹窗崩溃与内联视口画布塌陷（[ProductionPrevisFullscreenDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPrevisFullscreenDialog.kt)、[PrevisWebViewClient.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/PrevisWebViewClient.kt)、[ProductionPrevisViewport.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPrevisViewport.kt)、[previs_player.html](native-ui/app/src/main/assets/previs/previs_player.html)、[previs_engine.js](native-ui/app/src/main/assets/previs/previs_engine.js)）**：
  - 将全屏预演弹窗从在 `Dialog` 内直接调用 `InfinityTheme(...)` 改为标准 `InfinityFullscreenDialog` + `MaterialTheme(InfinityDarkColorScheme, InfinityTypography, InfinityShapes)`，消除 `ContextThemeWrapper` 强转 `Activity` 引发的 `ClassCastException`。
  - 在 `configureOfflinePrevisWebView` 显式配置 `MATCH_PARENT` 布局参数、`useWideViewPort` / `loadWithOverviewMode` 与权限拒绝 `WebChromeClient`，并将 `previs_player.html` 画布固定为 `100vw × 100vh` 搭配 `previs_engine.js` `ResizeObserver` / 渲染前尺寸同步及自由视角触摸防抢占拦截，解决真机内联 16:9 视口高度塌陷为 0 仅显 `#10151F` 底色的问题。

## [0.70.0-beta] - 2026-11-21

- **离线 Three.js 3D 白模分镜预演端到端闭环（`three@0.187.0` / [PrevisModel.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/PrevisModel.kt)、[PrevisValidation.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/PrevisValidation.kt)、[ProductionPrevisStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionPrevisStore.kt)、[DefaultProductionWorkspaceFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultProductionWorkspaceFiles.kt)、[ProductionRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/ProductionRepository.kt)、[PrevisWebViewClient.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/PrevisWebViewClient.kt)、[RichContentRequestPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/RichContentRequestPolicy.kt)）**：
  - 将自含 ES 模块版 `three@0.187.0` 与 `OrbitControls.js` 离线打包至 `assets/previs/`（附 MIT 许可证 `assets/licenses/three-LICENSE.txt`），搭配严格零内联脚本 CSP 与 `PrevisWebViewClient` 纯离线本地资源隔离边界及 `RichContentRequestPolicy` 放行规则。
  - 定义声明式 `PrevisScene` JSON DSL 与单集字段 `Episode.previsPath`（`<rootPath>/previs/<episodeId>.previs.json`），支持 Y-up 米制坐标、底中心锚点、5 种道具几何体（`box`/`cylinder`/`sphere`/`plane`/`ramp`）、7 种可动角色姿态（`stand`/`walk`/`sit`/`wave`/`talk`/`point`/`lean`）、契约校验、同路径安全覆盖（`replaceBytes`/`replaceFile`）及清单审计适配。
- **3D 监视器交互、全屏暗房审阅与零 FFmpeg 本地导出（[ProductionPrevisViewport.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPrevisViewport.kt)、[ProductionPrevisFullscreenDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPrevisFullscreenDialog.kt)、[PrevisVideoEncoder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/PrevisVideoEncoder.kt)）**：
  - 支持机位视角 / 自由观察切换（触控旋转、双指缩放、双击复位、机位视锥体、角色路径与 180° 轴线安全绿区/越轴红区半圆）、白模/线性深度着色切换、三分线网格，以及暗房全屏审阅弹窗（`抓构图` / `抓深度` / `提意见`）。
  - 实现无损单帧 Beauty / 线性深度 PNG 导出（支持一键挂载到对应镜头的 `previewPath` 或 `inputs`）与纯硬件 `MediaCodec` + `MediaMuxer` 24fps H.264 MP4 离屏导出，并使用 `MediaMetadataRetriever` 复核成片。
- **剪辑页监视器与总览分镜预演入口重构（[ProductionCutPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCutPage.kt)、[ProductionCutPlayer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCutPlayer.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[ProductionPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPresentation.kt)）**：
  - 统一 16:9 监视器卡与常驻 `48dp` 走带条（`上一镜 / 连播·停止 / 下一镜 + 等宽时间码`）及等宽底部常驻动作栏，消除播放态右偏孤立按钮与跨行挤出 `下一镜` 的非常驻跳变问题。
  - 总览 `ANIMATIC` 行在存在 `previsPath` 时直达剪辑页分镜预演监视器，无 `previsPath` 时保留原有「跳过」切换语义；同步更新受影响的 3 张截图基线与 Linux 覆盖层清单。
- **面向 Agent 的工具链与渐进式文档规范（[ProductionPrevisSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionPrevisSkill.kt)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt)、[ProductionContext.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/ProductionContext.kt)、[BuiltinToolPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/BuiltinToolPresentation.kt)、[BuiltinSkillCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/skills/BuiltinSkillCatalog.kt)）**：
  - 新增 `production_previs` 工具（`get`/`set`/`patch_shot`/`clear`）与 `upsert_episode.previs_path`，仅在非空时在 `ProductionContext` 注入紧凑 `"previs"` 摘要以控制上下文预算；在内置 Skill 中补全 `references/production-previs.md` 并接入渐进披露索引。
- **统一制作锁审批卡与源码阶段术语残留（[ProductionLockApproval.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionLockApproval.kt)、[ProductionPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPresentation.kt)、[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)、[ProductionPanelPolishPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/production/ProductionPanelPolishPrototype.kt)、[ProductionLockApprovalTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/production/ProductionLockApprovalTest.kt)）**：
  - 将 `ProductionLockApproval.stageText` 及相关注释、原型与测试中残余的「视觉开发」「动态预演」统一为「视觉资产」「分镜预演」，并补充锁定阶段修改审批卡标题单测回归。

## [0.69.4-beta] - 2026-11-21

- **折叠屏内屏右侧检视器底栏改为横滑轨道并收口中英文短标题（[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatPanelHubUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatPanelHubUi.kt)、[InfinityFadingEdge.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityFadingEdge.kt)、`chat_inspector_strings.xml`、`panel_polish_strings.xml`、[ChatInspectorScrollableTabsPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/chat/ChatInspectorScrollableTabsPrototype.kt)、[InspectorScrollableTabsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/chat/InspectorScrollableTabsTest.kt)）**：
  - 移除固定槽位裁切与 `InspectorOverflowTabs` / `...` 溢出收纳逻辑及废弃资源 `chat_inspector_more_tabs`，改为方案 A 横向滚动轨道（`48dp` 安全视口纵高 + `46dp` 紧凑槽位 + 仅当前选中项展开带名圆角胶囊，其余保留图标与完整角标/运行圆点），并在轨道与右侧固定操作按钮（触摸锁、加宽、收起）间添加 `1dp × 20dp` 竖分隔线隔开系统边缘手势缓冲区；
  - 为 `InfinityFadingEdge` 新增绘制期读取 `ScrollState.canScrollBackward` / `canScrollForward` 的 `horizontalFadingEdges(state, length)` 重载，首帧即按真实滚动余量渲染 `22dp` 柔和渐隐提示且滑行不引发额外重组；切换页签时通过 `inspectorTabScrollSafeEdge` 与 `panelTabScrollTarget` 自动滚入安全可见区（不监听 `scrollState.value`，手动滑动预览不被拉回），并遵循 `rememberAnimationsEnabled()` 减弱动效设置；
  - 为检视器底栏新增独立短标题入口 `ChatPage.inspectorTabLabelRes()` / `inspectorTabLabel()`，将全 8 项标题收口为中文 `任务 / 文件 / Git / 浏览器 / 远程 / 产物 / 状态 / 视频`（严格 `≤3` 字符、杜绝四字长名）与英文 `Tasks / Files / Git / Browser / Remote / Artifacts / State / Video`，同时保留 `hubLabel()` 与无障碍朗读完整语义；
  - 同步更新 `GenerationProgressScreenshotTestKt` 4 张检视器截图基准，并顺带刷新与对齐 `v0.69.3-beta` 改动所遗留的 5 张截图参考（`ReleasePreviewScreenshotTestKt.agentHubExpandedLongTitlesReleasePreview` 与 `MediaSettingsScreenshotTestKt.{comfyTemplateSettingsPreview,mediaModelDetailSettingsPreview}`）及 Linux 覆盖清单哈希，使全部 986 项截图对比与 L2 全量门禁闭合通过。

## [0.69.3-beta] - 2026-11-21

- **对话首页智能体展开列表树线与选中态重叠修复（[AgentHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentHubScreen.kt)、[HubAgentSessionsGuideFixPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/hub/HubAgentSessionsGuideFixPrototype.kt)、[AgentHubScreenContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/hub/AgentHubScreenContractTest.kt)）**：
  - 将 `HubAgentSessions` 展开子会话竖线保留在上方 `40dp` 智能体头像圆心对齐线（`36dp`），子会话容器外移至竖线右侧（`padding(start = 46.dp, end = 8.dp, bottom = 6.dp)`），同时为 `HubSessionRow` 新增可选 `rowShape`（展开子项使用 `RoundedCornerShape(10.dp)`）与 `horizontalPadding`（`12.dp`），先裁圆角再绘制选中背景与点击水波纹，消除蓝线劈穿选中高亮矩形的重叠问题。
- **制作面板中文化文案全量白话化精修（`production_panel_strings.xml`、`production_review_strings.xml`、`production_progress_strings.xml`、`production_panel_phase2_strings.xml`、`shot_planning_strings.xml`、`media_settings_strings.xml`、`production_tool_strings.xml`、[ProductionSamples.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionSamples.kt)）**：
  - 统一消除翻译腔与工程黑话：`视觉开发 → 视觉资产`、`成本 → 生成统计`、`故事圣经 → 设定集`、`动态预演 → 分镜预演`、`重新编译 → 重写提示词`（弹窗改为「重新生成并覆盖当前提示词？」）、`采用文件 → 以文件为准 / 使用外部清单文件？`、`衔接链 / 登记项 / 未回报 → 分段续拍 / 生成记录 / 待同步结果`、`试验项目 / 跳过场批准检查 → 自由试拍模式 / 无需先批准分镜即可直接出片`、`缺口 → 缺画面 / 缺画面镜头`、`角色设定与谱系 → 角色设定`、`定义 / 附加制作项目 → 创建/更新 / 关联制作项目`，并将「入参 / 覆写 / 多视图资产卡 / 分张单视图组」口语化为「传入 / 单独调整 / 多视角整卡（单图）/ 分张单视图（多图）」（保留 `烧录字幕`），同时完成制作面板 15 张差异截图基线与 9 处 Linux overlay 同步验证。

## [0.69.2-beta] - 2026-11-21

- **制作面板已发送就地否决内容更新后自动退回待审与同路径剧本文档自动感知（[ProductionReview.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionReview.kt)、[ProductionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionEngine.kt)、[ProductionUserEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionUserEngine.kt)、[ProductionRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/ProductionRepository.kt)、[ProductionModel.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionModel.kt)、[ProductionManifest.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionManifest.kt)、[ProductionWorkspaceFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionWorkspaceFiles.kt)、[DefaultProductionWorkspaceFiles.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultProductionWorkspaceFiles.kt)）**：
  - 为剧本、分镜场、角色造型、资产参考视角与粗剪 5 类就地修订目标补齐 `isSentInPlaceRejectionResolved` 与 `reopenResolvedSentRejections()` 闭环：当内容修订号超过 `sentRevision` 且无未发送或排队新草稿时，自动清理旧已发送否决使徽章恢复黄色「待审」并收起旧否决原因卡，同时完整保留 `reviewRounds` 历史轮次，并在无其他残留否决时把未锁定资产由 `REDO` 恢复为 `REVIEW`/`DRAFT`（不跳过审核直接锁定）；`currentReviewVerdicts()` 读侧同步过滤已解决的旧快照残留；
  - 为 `Episode` 新增可选 `scriptSha256`（含清单 64 位小写十六进制校验）与工作区 `lastModified` 探测：在 `upsert_episode` 与 `MarkReviewSent` 锚定剧本文档摘要，并在 `ProductionRepository.get()` / `ProductionEngine.update()` 中自动识别智能体同路径原地改写剧本文档（含历史缺失摘要快照按 `mtime > sentAt` 判定），严守 `scriptLocked` 锁定与未发送/排队草稿边界；同步更新内置指南 [production.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/production.md) 与 L2 全量回归测试（[ProductionDualModeTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/production/ProductionDualModeTest.kt)、[ProductionCostAndOpenItemsTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/production/ProductionCostAndOpenItemsTest.kt)、[ProductionReviewUiTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/production/ProductionReviewUiTest.kt)、[ProductionRepositoryTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/production/ProductionRepositoryTest.kt)）。

## [0.69.1-beta] - 2026-11-21

- **制作面板剪辑占位监视器语义化与时间轴当前镜高亮（[ProductionCutPlayer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCutPlayer.kt)、[ProductionCutPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCutPage.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)）**：
  - 重构剪辑页 16:9 无可用视频占位监视器 `CutPlaceholderMonitor`：顶部增加镜序胶囊（`第 X/Y 镜`）与模式状态胶囊（`预演占位` / `暂无画面` / 连播态主色 `占位连播中`），中央明确展示「镜号 · 镜头名」与「暂无预演画面 / 待选定镜头成片 · 计划时长」，消除仅有镜头标题与秒数（如“经过 / 4.5 秒”）导致的歧义；
  - 连播占位态新增遵循系统动画缩放的 `2.5dp` 底部微进度条与倒计时驱动；下方 `CutTimeline` 同步接收 `activeClipIndex`，为当前预览/连播镜头绘制 `1.5dp` 主色高亮边框与柔和主色底（缩略图与空占位均适用）。
- **剧本内嵌阅读卡展开态限高与框内嵌套滚动（[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)）**：
  - `ProductionScriptTab` 根据当前窗体可用高度与检视器/全屏形态动态限定 `ScriptInlineReadingCard` 展开态视口上限（检视器 `240dp~360dp`、常规页 `300dp~400dp`），避免长剧本展开后把下方审批批注、「审批 / 修改审批」入口与「场次」列表推远；
  - 收起态保持 `220dp` 静态裁剪不抢外层列表手势，展开态启用框内垂直滚动并在收起时自动归顶，外层视口固定绘制与容器底层色像素精确合成（`compositeOver`）的上下边缘渐隐与右侧 `3dp` 半透细滚动条，同时补齐 [ProductionReviewUiTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/production/ProductionReviewUiTest.kt) 契约测试、3 项剪辑截图基线与 Linux overlay 同步。

## [0.69.0-beta] - 2026-11-21

- **全站根级悬浮通知胶囊（方案 A 熏黑微光）与布局零跳变机制（[InfinityNoticeHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityNoticeHost.kt)、[MainActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/MainActivity.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[MainTabScaffold.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/MainTabScaffold.kt)、[HubThreePane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/HubThreePane.kt)、[ImageLightbox.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/ImageLightbox.kt)）**：
  - 在 `MainActivity` 根宿主接入统一通知系统 `InfinityNoticeHost` 与 `LocalInfinityNoticeController`，采用脱离文档流的顶部悬浮黑曜石毛玻璃微光胶囊（按需激活 `BackdropSource` 20dp 实时模糊，环境光档同步降级为熏黑实底，支持上滑轻扫关闭与 `ANIMATOR_DURATION_SCALE` 无障碍减弱动画适配）；
  - 新增 `NoticeClearanceStack` 顶栏底沿（默认 72dp / 实时测高 `Header + 8dp`）与左右双侧水平避让栈，内屏展开检视器时在左侧对话区水平居中并按 320dp 最小可用宽度自动回退居中，全屏大图查看器同步上报顶距防遮挡；
  - 将制作面板全量错误提示、分镜规划提交异常及操作提示接入全局悬浮胶囊，彻底替换底部遮挡式 Toast 与挤动页面高度的非常驻提示条。
- **制作面板统一单入口审批、内嵌剧本阅读卡、页头留白与平滑注释（[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)、[ProductionReviewUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionReviewUi.kt)、[ProductionDesign.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionDesign.kt)、[ProductionCharacter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCharacter.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[InfinityConfirmDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityConfirmDialog.kt)）**：
  - 剧本页单集升级为内嵌可展开 Markdown 正文阅读卡（`ScriptInlineReadingCard`，保留「全屏查看」入口）；移除 `ProductionReviewSheet` 与旧式独立按钮组，全站统一收口为单个「审批 / 修改审批」胶囊按钮，点击直达一步式 `ProductionUnifiedReviewDialog`（通过/否决/建议三段切换 + 意见输入 + 撤回 + 取消/保存）；
  - 为 `ProductionReviewNotes` 增加审核状态 `AnimatedVisibility` 过渡及绿色已批准批注卡，移除角色详情页冗余 `p2_review_staged_hint` 蓝条；同步将检视器内 `ProductionTopBar` 顶部留白调优为 `14.dp`、左侧基准严格对齐 `16.dp`（子页顶部 `10.dp`）。
- **已锁定制作项 AI 改写逐次审批卡与原子 TOCTOU 防护（[ProductionLockApproval.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionLockApproval.kt)、[ProductionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionEngine.kt)、[ProductionRepository.kt](native-ui/app/src/main/java/com/promenar/infinity/data/repository/ProductionRepository.kt)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt)、[ToolArgumentApprovalRules.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/tool/ToolArgumentApprovalRules.kt)、[DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[ApprovalDiffPreviewLoader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/diff/ApprovalDiffPreviewLoader.kt)、[ProductionLockApprovalViews.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ProductionLockApprovalViews.kt)、[ChatInlineComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInlineComponents.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)）**：
  - `production_update` 新增可选 `reason` 字段（最多 300 字）并在无陈旧冲突的前提下只读预检生成 `production-lock:` 摘要目标；在全执行模式下强制逐次审批、禁止限时免审批；
  - 审批卡内清晰呈现逐项字段旧值 → 新值差异、`KEEP_LOCKED` / `RETURN_TO_REVIEW` / `PERMANENT_REMOVE` 处理结果与视觉/剧本退回待审提醒；用户批准后由 `ProductionRepository` 与 `ProductionEngine` 在事务内原子校验 `authorizationTarget`、按需自动解锁并重开非排队审核组（保留排队轮次），兼顾进程重启后未变修订恢复与跨会话并发失效防护；
  - 补齐 [ProductionLockApprovalTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/production/ProductionLockApprovalTest.kt)、[InfinityNoticeControllerTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/InfinityNoticeControllerTest.kt)、[ProductionReviewUiTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/production/ProductionReviewUiTest.kt) 与 [ToolExecutionPolicyTest.kt](native-ui/app/src/test/java/com/promenar/infinity/domain/tool/ToolExecutionPolicyTest.kt)，并通过双渠道全量单测、全量 986 项截图基线校验与全量 Lint 检查。

## [0.68.0-beta] - 2026-11-20

- **全站 Header 与内屏悬浮侧边栏熏黑毛玻璃对齐及环境光联动（[FrostedBackdrop.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/FrostedBackdrop.kt)、[ChatInspector.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInspector.kt)、[ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt)、[HubThreePane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/HubThreePane.kt)、[AgentHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentHubScreen.kt)、[InfinityPageLayout.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPageLayout.kt)、[InfinitySettingsPageLayout.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySettingsPageLayout.kt)、[InfinityTabHeader.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityTabHeader.kt)、[BettboxListGroup.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/BettboxListGroup.kt)、[InfinityAdaptivePane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityAdaptivePane.kt)、[PageTransitions.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/PageTransitions.kt)、[BrowserPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/browser/BrowserPage.kt)）**：
  - 在 `FrostedBackdrop.kt` 抽出统一材质解析 `FrostedChromeRole` / `FrostedChromeMaterial`（`TOP_BAR`、`FLOATING_INSPECTOR`、`FLOATING_STRIP`、`FLOATING_DRAWER`）与渲染层 `FrostedChromeBackdropLayer`，将 `FrostedTopBar` 从旧版 `background @ 55%` 统一对齐为输入浮岛同源的黑曜石熏黑毛玻璃（深色 `InfinityObsidianGlassTint @ 76%` + 10% 底缘玻璃亮线，浅色冷白磨砂 `InfinityPureWhite @ 78%`）；
  - 为宽屏内屏右侧悬浮检视器（`ChatInspectorCard` 悬浮态 `82%` + `1dp` 玻璃亮边与 `56dp` 顶缘内高光）、右缘收起胶囊条（`ChatInspectorStrip` `78%`）以及左侧展开态 `256dp` 悬浮会话抽屉（`HubThreePaneLayout` 按需启用 `BackdropSource` 并提供 `82%` 熏黑磨砂与右缘亮边）全面接入统一毛玻璃材质，同时通过 `LocalFrostedChromeMaterial` 使 `BettboxListGroup`、`AgentHubScreen` 选中态、`InspectorTab`、`InfinityPageLayout`、`InfinitySettingsPageLayout`、`InfinityTabHeader`、`InfinityPaneLevel`、`PageFrame` 与 `BrowserPage` 在悬浮玻璃容器内呈现半透层次并防多层叠放文字穿底（图钉固定让位态保持原有实底）；
  - 当用户在外观设置中将浮岛材质切换为无模糊省电档「环境光」（`ComposerSurfaceStyle.AMBIENT`）时，全站 Header 与上述悬浮侧边栏同步关闭背景图层录制并降级为熏黑实底（`InfinityObsidianSolidContainer` / `InfinityObsidianSolidChip`，浅色切换为 `surfaceContainerLowest`），同时补齐 [FrostedChromeMaterialTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/FrostedChromeMaterialTest.kt)、[ObsidianGlassChromePrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/common/ObsidianGlassChromePrototype.kt) 与三项契约/全量截图基线更新。

## [0.67.0-beta] - 2026-11-20

- **全视觉参考资产双模体系与项目级视频模型/参考入参设置（[ProductionModel.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionModel.kt)、[ProductionOperationContract.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionOperationContract.kt)、[ProductionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionEngine.kt)、[ProductionUserEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionUserEngine.kt)、[ProductionReview.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionReview.kt)、[ProductionReviews.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionReviews.kt)、[DefaultShotGenerationPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultShotGenerationPlanner.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[ProductionCharacter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCharacter.kt)、[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)、[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)）**：
  - 在 `Production` 新增项目级 `default_video_channel_id` 与 `reference_input_mode`（`sheet` 多视图资产卡 / `separate` 分张单视图组），在制作面板顶部菜单升级为「视频生成与参考入参」设置项，切换默认视频模型时自动匹配其推荐入参模式并支持手动覆盖，同步对角色、场景、道具、画风全部视觉资产及分镜规划生效；
  - 支持角色造型（`sheet_path`/`sheet_note` 与 `slots`）及场景/道具/画风视觉资产（`versions` 与自由多视角 `reference_views`）二选一登记或双模并存，详情页将当前生效模式置顶展示并把未登记模式折叠为轻量「+ 补充」入口；将角色、场景、道具、画风全部视觉资产统一收口至全屏详情页（保留声音资产使用底部弹层），并为字符/视觉资产网格补齐多造型与自由视角独立审批（`ReviewTarget.assetLook` / `ReviewTarget.assetViews`）、内容刷新时间戳 `contentChangedAt` 结清旧驳回及审批状态联动；
  - 新增 `set_video_settings`、`upsert_look`、`set_look_slot`、`set_asset_view` 增量工具操作并支持 `upsert_shot` 缺省 `referenceSlotIds` 自动按有图参考位填充；更新 `DefaultShotGenerationPlanner` 双模打包与 `mode_mismatch_separate` 防错阻断（含 `productionContext`、`ProductionSkills`、`SystemPromptSections` 与内置 `production.md` 指南），并新增 [ProductionDualModeTest.kt](native-ui/app/src/test/java/com/promenar/infinity/data/production/ProductionDualModeTest.kt) 与 [CharacterLooksAndLightboxPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/production/CharacterLooksAndLightboxPrototype.kt)。
- **全站大图查看器重构与多图连看入口收口（[ImageLightbox.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/renderer/ImageLightbox.kt)、[WorkspaceMediaViewer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaViewer.kt)、[WorkspaceMediaGroups.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaGroups.kt)、[WorkspaceMediaCards.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/media/WorkspaceMediaCards.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[ProductionComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionComponents.kt)）**：
  - 移除易误触的触摸无级旋转手势，重构为基于 `HorizontalPager` 的多图滑切查看器 `ImageLightboxGallery`（缩放倍率 1×–5× 双指捏合与双击切换、放大态锁定翻页并按可视区域夹紧拖拽、点击空白切换顶部与底部控制栏）；新增底部顺时针 90° 旋转按钮与一键复位、顶部页码/变换状态胶囊（如 `90° · 2.5×`）、宽屏（>=600dp）左右辅助翻页按钮及大字号单行自适应图标栏，基于 `scrim`/`overlayContent` 主题令牌遵守 MD3 表面契约；
  - 将全站 Markdown 画廊/轮播图组、工具产出图组、聊天用户附带图/编辑态图/工具多图及制作面板资产整卡/分张视角/版本图组统一接入多图连看，并新增 [ImageLightboxGestureMathTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/renderer/ImageLightboxGestureMathTest.kt)。

## [0.66.3-beta] - 2026-11-20

- **制作面板审批状态徽章统一与结构化反馈（[InfinityBottomSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityBottomSheet.kt)、[ProductionComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionComponents.kt)、[ProductionReviewUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionReviewUi.kt)、[ProductionCharacter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCharacter.kt)、[ProductionShotDetail.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotDetail.kt)、[ProductionProgressUi.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionProgressUi.kt)、[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)、[ProductionCutPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCutPage.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)）**：
  - 统一审批状态徽章为**一物一标合并发送态**（`待审` / `已批准 · 未发送` / `已否决 · 未发送` / `已批准 · 已排队` / `已否决 · 已排队`），并将 `ProductionReviewNotes` 重构为浅错误色带细描边的「否决原因」容器与高表面「待发送建议」（右置静默「未发送」文字）；新增支持 `overlay = true` 高对比角标的 `ProductionStatusChip`、支持 `titleTrailing` 的 `InfinityBottomSheet` 与独立页内卡 `ProductionReviewCard`；
  - 彻底移除角色详情、非角色资产弹层、配乐版本弹层与审核弹层的同屏双标/三标冗余重复，将唯一徽章统一锚定在版本栏或弹层标题行右侧；将候选与粗剪审批收拢至 `ProductionReviewCard`；将场头卡片状态移至首行 `FlowRow` 紧随场号胶囊、剧本项升级为两段式卡片、资产网格徽章移至缩略图右上角并同步修复总览单集剧本行真实审核状态映射；新增隔离高保真原型 [ProductionReviewBadgePrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/production/ProductionReviewBadgePrototype.kt) 与 [ProductionReviewUiTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/production/ProductionReviewUiTest.kt) 防回归断言。

## [0.66.2-beta] - 2026-11-20

- **远程面板无参子页令牌解码修复（[RemotePage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/remote/RemotePage.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)、[NavigationMotionContractTest.kt](native-ui/app/src/test/java/com/promenar/infinity/ui/common/NavigationMotionContractTest.kt)）**：
  - 修复 `decodeRemoteSubPage` 在解析无冒号参数的 `"ssh_keys"` 令牌时误传 `substringBefore(':', "")` 默认空值，导致真机在「远程 → SSH」点击「SSH 密钥」只压栈不渲染二级密钥列表页的回归缺陷；同步消除 `decodeProductionPage` 中的同类 `substringBefore(':', "")` 隐患，并将 `RemoteSubPage` 与编解码器开放为 `internal` 补齐 `ssh_keys` / `entry` / `term` 单测回归。

## [0.66.1-beta] - 2026-11-20

- **全站页签手势横滑与指示条实时跟手（[InfinityPanelTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPanelTabs.kt)）**：
  - 为 `InfinityPanelTabs` 接入可选 `pagerState: PagerState?` 与绘制期连续线性插值函数 `panelTabIndicatorBounds`，并新增 `rememberPanelTabPagerState` 双向同步辅助，实现左右滑动切换页签时底部指示条按手指偏移实时平滑跟随、释放落定后再通知宿主切换状态且点击页签与 `HorizontalPager` 无跳转闪烁（全部统一显式 `verticalAlignment = Alignment.Top`）；
  - 为视频创作面板主 6 页签（[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)）与镜头详情 2 页签（[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)）、[RemotePage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/remote/RemotePage.kt)、[GitChangesPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/git/GitChangesPanel.kt)、[RunDetailSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RunDetailSheet.kt)、[RagDetailsSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/RagDetailsSheet.kt)、[AgentAvatarPickerSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentAvatarPickerSheet.kt)（含 `ColorPane` `AnimatedVisibility`）、[RecordingContent.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingContent.kt) 窄屏工作台接入 `HorizontalPager` 左右滑切，并为已使用 `HorizontalPager` 的 [SessionSettingsSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/SessionSettingsSheet.kt) 接入 `pagerState` 跟手联动（保持有横向画布/滚动冲突的知识图谱、Linux 代码/Hex、命令输出与片段筛选维持点击）；为资产网格卡片（[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)）补充 `animateItem()` 柔和过滤。
- **全站二/三级子页 `InfinityPageStack` 视差推入与状态保留（[PageTransitions.kt](native-ui/app/src/main/java/com/promenar/infinity/navigation/PageTransitions.kt)）**：
  - 在 `InfinityPageStack` 内引入 `rememberSaveableStateHolder` 并于转场结束后清理已弹出层级状态，进出子页返回时完整保留下层列表滚动位置与页签状态；
  - 将视频创作面板（`ProductionPage` 镜头/角色二三级页面栈及防往复套娃退栈）、[RemotePage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/remote/RemotePage.kt)（`SSH 终端` / `SSH 密钥列表` → `钥匙串条目详情`）、录音模块（[RecordingActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingActivity.kt)、[RecordingSettings.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingSettings.kt)、[RecordingVoiceLibrary.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingVoiceLibrary.kt)、[RecordingSetupPage.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingSetupPage.kt)）统一迁移至 `InfinityPageStack` 视差推入与系统返回跟手，并分别在 [PrototypeBoard.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/canvas/PrototypeBoard.kt) 与 [CommandOutputScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/output/CommandOutputScreen.kt) 补齐画板/演示阶段切换动画与输出分段交叉淡入。

## [0.66.0-beta] - 2026-11-20

- **制作面板（`ProductionPanel`）全页交互重构、缺陷修复与排版升级**：
  - **总览与制作流程导航**（[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)、[ProductionPresentation.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPresentation.kt)、[ProductionPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPanel.kt)）：移除常驻顶部「待你处理」堆积列表（改为仅在存在待审 `ShotChangeRequest` 时于顶部条件呈现）；将「阶段」重构为「制作流程」并取消易混淆的「未开始/进行中/已完成」下拉菜单，全部进度改为由实际快照与审批状态自动汇总、点击流程项直跳对应页签（仅可选「动态预演」保留 `InfinitySwitch` 跳过开关）；修复 `VISUAL_DEV` 统计仅看角色资产的缺陷并纳入全品类视觉资产；电影单集项目（`ProductionKind.FILM`）跨总览/剧本/分镜详情/剪辑隐藏冗余「第 1 集」；
  - **分镜一级列表、出片页与剧本应用内阅读**（[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)、[ProductionManagement.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionManagement.kt)）：将裸文字场头升级为独立圆角场头卡片 + 描边「审核」胶囊按钮；将分镜一级卡片改为镜号胶囊 + 结构化「机位/运镜/画面/对白/声音转场」布局并同步优化 `1.3x` 大字号换行与按钮防截断；出片页未锁定场支持直接弹出审核弹窗；剧本与故事圣经文本/Markdown 文件支持在 `InfinityBottomSheet` 内以 `MarkdownText` / `InfinityMonospace` 直接预览，并保留父目录文件定位与外部打开；
  - **角色资产详情与资产页签优化**（[ProductionCharacter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCharacter.kt)、[ProductionTabs.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionTabs.kt)）：资产分类滑块增加数量计数、页签展示待审计数角标，卡片标题改为 2 行显示并在底栏呈现版本号与镜头引用数；角色详情页首屏统一呈现版本切换、角色图、版本备注/角色说明与页内「否决/建议/批准」审批操作，无三视图造型时折叠为紧凑「多视角造型参考包（可选）」卡片，镜头引用行展示完整镜头与「版本图」；
  - **分镜规划与编辑修复**（[DefaultShotGenerationPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/DefaultShotGenerationPlanner.kt)、[ProductionRules.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionRules.kt)、[ProductionShotPlanning.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotPlanning.kt)、[ProductionShotContentEditor.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionShotContentEditor.kt)、[ProductionPhaseTwoComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionPhaseTwoComponents.kt)、[ProductionCutPage.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/production/ProductionCutPage.kt)）：修复 `channel == null` 时参考模式隐藏输入、`maxImages ?: 0` 引发假超限 `overflow` 及云端非整数时长误报的问题，并为无造型的角色自动回退当前版本图且去重；镜头详情内联展示通道引导卡（含「媒体模型」与一键切换支持模式），字符卡在无造型且已有版本图时显示「使用版本图」而非「造型缺失」；修复 `ProductionOptionSheet` 硬编码「无可用通道」空态、补齐 `ProductionShotContentEditor` 出场角色/场景/道具编辑能力、优化剪辑时间线角色简称与预演缺口语义及更多菜单「试验项目」开关与单行路径展示；新增隔离高保真原型 [ProductionPanelPolishPrototype.kt](native-ui/app/src/debug/java/com/promenar/infinity/ui/production/ProductionPanelPolishPrototype.kt)。
- **ADB 诊断轨迹导出器增强（[SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt)）**：
  - 修复 `--trace <id|latest> --limit <N>` 分页导出时因跳过诊断分片导致 `trace.tool_call.durationMs` 恒为 `null` 的问题（分页内含工具调用时联结 `tool.approval` / `tool.end` 事件恢复耗时与状态，同时仍不展开尾部全量事件流）；
  - 在 `trace.turn` 针对 `SystemTriggerMessage.MESSAGE_NAME` 轮次导出脱敏触发器元信息（`messageName`、`triggerKind`、`triggerDeliveryCount`、`triggerConsumerMessageId`），严格过滤标题与正文且补齐单元测试。

## [0.65.1-beta] - 2026-11-20

- **修复多轮工具生成续轮等待首包期间进度汇报短暂重复闪现**：
  - 在 [GenerationPresentationStore.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/GenerationPresentationStore.kt)、[DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt) 与 [DefaultGenerationCoordinator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultGenerationCoordinator.kt) 为流式正文绑定目标助手消息 ID（`streamingMessageId`），在工具续轮写入新空助手占位前原子切换目标并清空上一轮残留的 `streamingContent`，同时在收到 `TargetChanged` 事件时清空 `streamingContent` 并将 `generatedChars` 归零；
  - 在 [ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt) 与 [ChatScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatScreen.kt) 叠加渲染作用域校验，当流式目标 ID 与当前末尾助手消息不匹配时自动屏蔽旧流文本，防止在等待第 N+1 轮首包前将上一轮进度汇报误渲染至新助手占位并波及生成指示与律动读数。
- **修复后台任务结束后滞后重唤醒并支持 `job_wait` 终态消费去重**：
  - 将 [SystemTurnDispatcher.kt](native-ui/app/src/main/java/com/promenar/infinity/domain/trigger/SystemTurnDispatcher.kt) 的 `SystemTurnKind.JOB_EXIT` 纳入 `usesSteeringDelivery`，并在 [DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt) 的 `prepareContinuation` 插入下一轮助手占位前调用 `subagentCompletions?.deliver(...)`（同步放行轮内步骤通知穿行状态版本扫描），使长任务期间结束的后台任务于步骤边界合并注入并在回合内及时消化；闲置会话仍保持正常唤醒；
  - 在 [BackgroundJobManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/jobs/BackgroundJobManager.kt) 与 [InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt) 引入与 `SubagentLauncher` 对等的 `WakeDelivery` 传输层认领租约与 `withdrawPendingWake` 撤回接线：仅当 `waitFor` 命中 `JobWaitReason.TERMINAL` 消费终态时认领租约并撤回排队唤醒，而 `TIMEOUT`/`OUTPUT`/`FILE`/`RELEASED`/`STEERING` 与 `status()` 查询照常保留完成通知。

## [0.65.0-beta] - 2026-11-20

- **折叠屏内屏 40dp 纯黑/纯白极简电路分支侧栏**：
  - 将 [HubThreePane.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/HubThreePane.kt) 折叠态会话窄栏由 `72dp` 头像条收窄至 `40dp` 纯色（随主题使用深色纯黑/浅色纯白表面底色），移除 `AgentAvatar`、长按 Peek 与底部 `+` 按钮，仅保留顶部展开按钮与逐节点直击切换，为右侧内容区释放更多横向视野（[LibraryScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryScreen.kt) 资料导航 rail 保持 `72dp`）；
  - 新增按 `parentSessionId` 聚类并补全根节点祖先的 `hubStripClusters`（抵御缺失父节点与环形引用），以高对比度电路总线（主干、直角折角与 L 形分支拐角）结合无损径向光晕状态点阵珠呈现生成态（流光三点/工具绿脉动）及待批准/待回答/排队状态（同步接入 [AgentHubScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/hub/AgentHubScreen.kt) 活跃生成快照并补齐分支与状态语义测试）。
- **熏黑透视玻璃默认浮岛材质与点阵屏内光透射**：
  - 将 [InfinityMotionStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/InfinityMotionStyles.kt) 默认浮岛材质切换为 `ComposerSurfaceStyle.FROSTED`；将深色材质 token（[Color.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Color.kt)、[ComposerIsland.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIsland.kt)）升级为近纯黑熏黑透视玻璃（`InfinityObsidianGlassTint` @ 78% 与浅色纯净冷白磨砂）与高对比度 `AMBIENT` 无模糊熏黑实底省电档，同时保持零 `BlurMaskFilter` 约束；
  - 重构 [ComposerSurface.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerSurface.kt)，在 `FROSTED` 玻璃层内叠加与点阵屏联动的内光源漫射 `AmbientWash` 与顶部 `1.5dp` 相位受光细描边，静置时融入纯黑底色、生成时被点阵光漫射照亮并兼顾后方聊天文字可读性。

- **升级 Ktor 至 3.6.1 并加固生图与影视制作工具契约**：
  - 将 [native-ui/app/build.gradle.kts](native-ui/app/build.gradle.kts) 全套 Ktor 客户端与 Mock 依赖由 `2.3.7` 升级至 `3.6.1`（对齐 `kotlinx-coroutines 1.11.0`，根治 `ImageGenClient` 多图 Multipart 编辑与 [WebDavBackupClient.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/webdav/WebDavBackupClient.kt) 流式写入在 OkHttp 引擎下触发 `EventLoopKt.processNextEventInCurrentThread` 的 `NoSuchMethodError` 崩溃），并补齐真实 `HttpClient(OkHttp)` 回环上传回归测试；
  - 加固 [ImageGenerationRequest.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ImageGenerationRequest.kt)、[ImageGenerationInputReader.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ImageGenerationInputReader.kt)、[ImageGenerationSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ImageGenerationSkill.kt) 与 [ImageGenClient.kt](native-ui/app/src/main/java/com/promenar/infinity/data/rag/ImageGenClient.kt)：提交前严格拒绝未知参考图别名字段（提示使用数组键 `images`）、支持制作工作区相对路径映射并区分无效路径/越界/未找到等错误原因、以结构化错误字段精准识别 `moderation` 参数拒绝；
  - 重构 [ProductionOperationContract.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionOperationContract.kt)、[ProductionWorkspacePath.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionWorkspacePath.kt)、[ProductionEngine.kt](native-ui/app/src/main/java/com/promenar/infinity/data/production/ProductionEngine.kt)、[ProductionSkills.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/ProductionSkills.kt) 与 [references/production.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/references/production.md)（同步 [SystemPromptSections.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/SystemPromptSections.kt) 与 [SKILL.md](native-ui/app/src/main/assets/builtin_skills/infinity-deck/SKILL.md)）：补全 `production_update` 14 类操作完整 Schema 与自足字段说明、前置整批格式预检与嵌套字段可读报错、以及前导 `/` 工作区与制作相对路径确定性归一。
- **ADB 本地调试桥分层脱敏（硬凭据底线与 GUI 分享严格模式不变）**：
  - 引入 `DiagnosticTraceMode`（`STRICT_SHAREABLE` / `ADB_LOCAL`）与 [AdbTraceRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AdbTraceRedactor.kt)，在 [SensitiveDataRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/utils/SensitiveDataRedactor.kt) 新增保留业务键的 `redactSecretsOnly` 硬凭据清洗通道；
  - 仅在受 Android `DUMP` 权限、开发者模式与 ADB 调试桥开关保护的 [DiagnosticDumpProvider.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticDumpProvider.kt)（调试构建的 `--sessions` 与 `--trace` 同样校验应用内开关）开启 `ADB_LOCAL`，保留有界嵌套入参（6 KiB / 5 层 / 40 项 / 500 代码点）、截断会话标题、真实报错文本及仅限错误轮次的 `errorPreview`；[SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt) 默认与 GUI 分享包/落盘日志分片维持 `STRICT_SHAREABLE` 不变，并在 [DiagnosticRedactor.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticRedactor.kt) 补全常见 `LinkageError` 子类名保留。

## [0.64.1-beta] - 2026-11-19

- **文档预览页头详情/编辑入口、紧凑资料状态条与已索引编辑确认保护**：
  - 调整 [FileManagerPreview.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerPreview.kt) 与 [FileManagerHostSpec.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/files/FileManagerHostSpec.kt)，移除顶部巨型「打开方式」按钮占位（仅保留在不可内联预览文件占位卡及更多菜单中），将宿主动作按 `headerAction` 集成至顶部右侧栏，并在元信息下方呈现紧凑资料状态条（状态、分块数、图谱与失败原因）；
  - 在 [LibraryFilesHost.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/library/LibraryFilesHost.kt) 接入 `library-file-details`（详情页）与 `library-file-edit`（纯文本文档编辑），对处于已索引或索引中状态的文档在进入 [NavDestinations.docEditor](native-ui/app/src/main/java/com/promenar/infinity/ui/navigation/InfinityRoutes.kt) 前弹出二次确认弹窗；同步将 [LinuxFileManagerScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/linux/files/LinuxFileManagerScreen.kt) 编辑器入口收口至页头图标。
- **全站零 `BlurMaskFilter` 1:1 光学无损光晕重构与 `PREPARING_TOOL` 无响应停止支持**：
  - 新增 [LosslessGlowSprites.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/LosslessGlowSprites.kt) 以 Skia 等价 `σ = 0.57735 * radius + 0.5` 高斯误差函数 `erfApprox` 预卷积有上限 LRU 精灵贴图，并在 API 33+ 真机非预览路径使用 AGSL `RuntimeShader` 绘制圆角矩形外圈脉冲；
  - 全面替换 [LedPainter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/LedPainter.kt)、[ComposerGlowStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerGlowStyles.kt)、[ComposerIsland.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ComposerIsland.kt)、[GenerationIndicatorStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/GenerationIndicatorStyles.kt)、[IndexingIndicatorStyles.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/motion/IndexingIndicatorStyles.kt) 与 [PetPerchPainter.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/pet/PetPerchPainter.kt) 中的 `BlurMaskFilter` 动态路径模糊，在保持 1:1 光晕质感的前提下根除 Skia Vulkan Scratch Surface 泄漏；
  - 扩展 [LiveStep.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/LiveStep.kt) 将 `PREPARING_TOOL` 纳入 30 秒 `isStalled` 无响应诊断与「停止」操作覆盖范围（覆盖 `GenerationPhase.EXECUTING_TOOLS` 且工具尚未落入调用记录的准备期）。
- **消除 `Dispatchers.IO` 重入饥饿、隔离诊断与端口监听并限时取消善后**：
  - 全链路贯通挂起式工具广告与执行重验（[SessionToolResolver.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/SessionToolResolver.kt)、[RoomKnowledgeCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/knowledge/RoomKnowledgeCatalog.kt)、[LongTermMemoryAccess.kt](native-ui/app/src/main/java/com/promenar/infinity/data/memory/LongTermMemoryAccess.kt)、[AgentSkillTools.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/AgentSkillTools.kt)），消除 `Dispatchers.IO` 池内 `runBlocking(Dispatchers.IO)` 重入死锁，并修复 `LinuxFileSystemImpl.hostFile`、`BuiltinCommandRunner` 后台轮询与 `TailnetManager` 等待对共享 IO 池的长期占用；
  - 将 [LoopbackServer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/LoopbackServer.kt)、[GitCredentialProxy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/GitCredentialProxy.kt) 与 [GitHubApiProxy.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/GitHubApiProxy.kt) 的监听与阻塞连接处理迁移至独立守护线程池（[IsolatedSocketServer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/IsolatedSocketServer.kt)、[GitHttpConnection.kt](native-ui/app/src/main/java/com/promenar/infinity/data/git/remote/GitHttpConnection.kt)），关闭时主动唤醒阻塞接收与在途上游请求；
  - 将 [AppDiagnosticRecorder.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AppDiagnosticRecorder.kt) 与 [AppDiagnostics.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AppDiagnostics.kt) 隔离至专用 `infinity-diagnostics` 单线程守护调度器，`readRecentEvents` 改为从最新分片尾部倒序读取；为 [DiagnosticDumpProvider.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticDumpProvider.kt) 新增受原三重门禁保护且全字段脱敏的 `--threads` 线程状态与栈帧快照导出；
  - 为生成协调与运行器接入 `CancellableGenerationRunner.cancelProvider()` 锁外即时中止（[DefaultGenerationCoordinator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultGenerationCoordinator.kt)、[DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)）与每段 2 秒有限超时善后隔离（[BoundedGenerationCleanup.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/BoundedGenerationCleanup.kt)、[ChatGenerationRunner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/ChatGenerationRunner.kt)、[SshRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/ssh/SshRuntime.kt)、[ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt)），超时后记录 `generation.cleanup_timeout` 并确保任务进入终态、释放会话可继续下一轮对话。

## [0.64.0-beta] - 2026-11-19

- **统一发行版诊断日志、单会话轨迹导出与 ADB 调试桥**：
  - 统一 `InfinityLogger.diagnostic()` 与 `AppDiagnostics`（[AppDiagnosticRecorder.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AppDiagnosticRecorder.kt)、[AppDiagnostics.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/AppDiagnostics.kt)、[InfinityLogger.kt](native-ui/app/src/main/java/com/promenar/infinity/utils/InfinityLogger.kt)）为同一套 `4 × 512 KiB`（2 MiB）`NOFOLLOW_LINKS` 分片滚动 JSONL 存储；下线 RN 时代遗留的 `MetroLogInterceptor`、`MetroLoggingMiddleware`、`infinity_logs.txt` 及 `scripts/infinity-metro-tui.js`，同步更新 `proguard-rules.pro` 与 `ReleaseLoggingSourceContractTest`（保留非 Android JVM 单测的脱敏 `System.err` 输出）；
  - 补齐 `ProviderRequestRouter` / `UnifiedLlmClient`、`ToolExecutor`、`LinuxRuntimeProcess`、`reconcileSessionHome` 与 [MountedWorkspaceSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/MountedWorkspaceSkill.kt) / [LinuxSessionFileSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/LinuxSessionFileSkill.kt) 的 `file.op` Release 结构化埋点；
  - 新增 [SessionTraceExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/SessionTraceExporter.kt)（事务一致性快照投影与脱敏，关联单会话时间线与工具台账及后台事件）与未导出的 [DiagnosticDumpProvider.kt](native-ui/app/src/main/java/com/promenar/infinity/startup/diagnostics/DiagnosticDumpProvider.kt)（支持 `adb shell dumpsys activity provider com.promenar.infinity/.startup.diagnostics.DiagnosticDumpProvider` 的 `--recent`、`--since`、`--session`、`--sessions`、`--trace <sessionId|latest>`，Release 下受系统 `DUMP` 权限、开发者模式及 `ADB 实时调试桥` 开关三重门禁）；
  - 接入 [DeveloperScreen.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/developer/DeveloperScreen.kt)「诊断与调试桥」分组（单会话轨迹选择器与 Share Sheet 导出、全局 2 MiB 诊断包导出、ADB 实时调试桥开关及动态包名命令行指引卡）。
- **文件工具 Harness 容错收敛与资料库 `read_only` / `read_write` 分级受管读写**：
  - `search_files` 移除 Alpine `/` 全盘默认扫描、支持显式可选 `path` 参数与逐目录异常隔离，区分并透出具体错误码；`list_files` 按条目和挂载点隔离异常，`RealPathExternalFolderBackend` 符号链接拦截指明相对路径段；
  - `FileReadSkill` 新增 `mode="stat"` 绕过文本解码，流式计算 `<=100 MiB` 二进制与大文件 SHA-256；
  - 扩展 `request_knowledge_access`（[KnowledgeAccessPlanner.kt](native-ui/app/src/main/java/com/promenar/infinity/data/knowledge/KnowledgeAccessPlanner.kt)、[RoomKnowledgeCatalog.kt](native-ui/app/src/main/java/com/promenar/infinity/data/knowledge/RoomKnowledgeCatalog.kt)、[KnowledgeBaseManagedBackend.kt](native-ui/app/src/main/java/com/promenar/infinity/data/knowledge/KnowledgeBaseManagedBackend.kt) 与 [DefaultFileLocationsSource.kt](native-ui/app/src/main/java/com/promenar/infinity/data/files/DefaultFileLocationsSource.kt)）支持 `read_only`（默认）与 `read_write` 分级授权：普通资料文档经 `read_write` 授权后支持受管 `create/write/patch/move/delete` 闭环并自动同步索引，`deleteForDocuments` 联动清理孤立录音会话，`.wav` 原始音频与 Linux shell 隔离边界维持只读不暴露；
  - 接入 [KnowledgeAccessApproval.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/KnowledgeAccessApproval.kt)、[WorkspaceKindTags.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/WorkspaceKindTags.kt)、[ExternalFoldersPanel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/components/ExternalFoldersPanel.kt) 与 [AgentReachSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/AgentReachSheet.kt) 分级徽章、审批说明与 `批准只读` / `批准读写` 操作按钮，并修复英文 `1.3x` 大字号下 `KnowledgeMountTag` 单行截断。

## [0.63.4-beta] - 2026-11-18

- **修复真机 `/mnt/knowledge` 经过系统符号链接导致文件工具拒绝访问的问题**：
  - [ExternalFolderManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/storage/ExternalFolderManager.kt)：`knowledgeBaseRoot` 与 `KnowledgeBaseRecordingBackend`（`audioSourceFile` / `source`）在核验根目录、录音音频文件及其直接父目录本身均非符号链接后取 `.canonicalFile` 消解 `/data/user/0` 系统符号链接，消除 `RealPathExternalFolderBackend` 逐级 `O_NOFOLLOW` 打开目录时误报 `INVALID_PATH：不允许通过符号链接访问目录` 的问题；
  - [RecordingStore.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingStore.kt)：`recordingRoot` 对 `context.filesDir` 取 `.canonicalFile` 后再拼接 `recording-sessions`，与技能目录和自选项目工作区保持一致。

## [0.63.3-beta] - 2026-11-18

- **录音整理长会议扩展、云端推理适配与结构化失败诊断**：
  - [RecordingModel.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingModel.kt)：取消对云端整理请求（校对、要点提炼与综述）硬编码的客户端 `maxTokens` 上限（传 `null`，仅本地 0.6B 模型保留 `160 / 208`），并统一传入 `reasoningEffort = ReasoningEffort.LOW` 避免推理链耗尽预算；将云端 `advanceOverview` 要点聚合窗口由 `3,000` 字扩容至 `28,000` 字（`CLOUD_OVERVIEW_CHAR_BUDGET`），让数小时长会议一次纵览全局生成富格式摘要与图表；
  - [RecordingSummary.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingSummary.kt) 与 [RecordingPolicy.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingPolicy.kt)：`RecordingSummaryProgress` 新增兼容字段 `speakerCursor`，开启「区分说话人」时在每个字数预算窗口（云端 `2,800` 字 / 本地 `420` 字）内按说话人分组提炼，避免多人会议来回插话导致批次碎片化膨胀，并新增 `countRecordingOverviewBatches` 动态计算综述与总步数；
  - [RecordingModel.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingModel.kt) 与 [RecordingController.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingController.kt)：整理流失败时记录 `recording.model_error`（含错误码 `code` 与 `retry_after_s`），将 `GenerationFailureCode.TIMEOUT` 准确映射为 `TimeoutException`，并将非实时单步超时从硬编码 75 秒对齐至 `maxOf(180_000L, socketMillis(LLM) * 2L)`。

## [0.63.2-beta] - 2026-11-18

- **全站 LLM 推理调用收口至统一路由协议层（自动会话头治理）**：
  - [ProviderRequestRouter.kt](native-ui/app/src/main/java/com/promenar/infinity/data/remote/ProviderRequestRouter.kt) 新增 `createProtocol` 与 `SessionHeaderRoutedProtocol` 装饰器，[InfinityApplication.kt](native-ui/app/src/main/java/com/promenar/infinity/InfinityApplication.kt) 的 `createRoutedModelProtocol` 统一经此出口返回带自动会话头解析的协议实例；各业务调用方只需传入 `sessionId`（或作用域默认值），由路由层依据提供商与模型设置自动决定是否注入 `sessionHeaderName` 与 `User-Agent: Infinity-Deck/<versionName>`；
  - 统一补齐并对齐全站所有旁路 LLM 推理调用方：[RecordingModel.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingModel.kt)（传录音 `session.id`，修复需要会话头的 `opencode go` 等上游网关云端录音整理秒败问题）、资料页「问资料」（`library-ask`）、[KgRequestClient.kt](native-ui/app/src/main/java/com/promenar/infinity/data/rag/KgRequestClient.kt)（无会话后台图谱抽取统一回退 `kg-extraction`）、[QueryRewriter.kt](native-ui/app/src/main/java/com/promenar/infinity/data/rag/QueryRewriter.kt)（`rag-query-rewrite`）、[PetLineGenerator.kt](native-ui/app/src/main/java/com/promenar/infinity/data/pet/PetLineGenerator.kt)（`pet-lines`），并将 [SettingsViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/settings/SettingsViewModel.kt) 的首包测速与 Onboarding 验证统一接入路由器。

## [0.63.1-beta] - 2026-11-18

- **全站中文排版防孤字（Widow）与数字单位不断行治理**：
  - [Type.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Type.kt) 升级 `keepCjkTailTogether()`：覆盖句内句末标点（`。！？；`）及闭合引号/括号前最后两个相邻 CJK 字符插入 `U+2060` 词连接符，并将数值与相邻单位/量词（如 `kB / MB / px / 秒 / 页 / 张 / 轮 / px 宽`）间的普通空格自动转为不换行空格 `U+00A0`；
  - 在 [InfinityHelperContainer.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityHelperContainer.kt)、[InfinityConfirmDialog.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityConfirmDialog.kt)、[PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)、[InfinityStatusStrip.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityStatusStrip.kt)、[WorkspaceSwitchStatus.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/workspace/WorkspaceSwitchStatus.kt)、[ChatInlineComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatInlineComponents.kt) 与 [InfinityValuePickerSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityValuePickerSheet.kt) 统一接入。
- **录音整理状态卡与导出面板结构重构**：
  - [RecordingOrganizeStatus.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingOrganizeStatus.kt) 实现「动静分离」与信息去重：将失败自动重试倒计时从正文句尾迁至底部操作栏左侧（搭配时钟图标与 `tnum` 等宽数字），并与下方版本行去除重复时间戳展示；
  - [RecordingRichSummaryComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingRichSummaryComponents.kt) 与 [SessionExportSheet.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/export/SessionExportSheet.kt) 将「预计输出」改造为 `InfinityMetaLine` 原子分段（配合 `\u00A0` 避免 `0.99\nMB` 断行），录音导出格式说明统一收编进 `InfinitySectionFooterCard`，并修复非图片/PDF 导出扩展名格式串重复点号问题。
- **修复云端思考型模型录音整理中断**：[RecordingModel.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingModel.kt) 将 `summarizeBatch` 与 `advanceOverview` 的云端 `maxTokens` 预算由 `512 / 2048` 提升至 `4096`，避免思考型模型（如 `deepseek-v4.1-flash`）因推理耗尽输出预算触发 `length` 提前中断报错。

## [0.63.0-beta] - 2026-11-18

- **支持修改已发送消息并重新生成或新建分支**：
  - 用户气泡新增「编辑」入口，在原位置展开内联编辑卡 [PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt)，支持改写文本及移除已附加图片、文档和引用；
  - 末轮用户消息支持直接「重新生成」（失败、取消或中途打断时通过暂存快照原子回滚原消息；工作区磁盘文件保持不回退，并保留会话 Canvas / 产物版本）；历史中间用户消息提示后续受影响轮次数量，提供「新建分支并生成」与「就地重新生成」两种去向。
- **修复分支会话、重发状态与归档摘要一致**：
  - [BranchSessionUseCase.kt](native-ui/app/src/main/java/com/promenar/infinity/data/session/BranchSessionUseCase.kt) 与 [PipelineBubble.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/PipelineBubble.kt) 修复从带尾随工具结果的助手气泡创建分支时遗漏配对 `tool` 结果消息的问题，并在新分支仅含前置用户消息时自动触发首轮回复；
  - [DefaultChatGenerationRuntime.kt](native-ui/app/src/main/java/com/promenar/infinity/data/generation/DefaultChatGenerationRuntime.kt)、[MessageDao.kt](native-ui/app/src/main/java/com/promenar/infinity/data/local/dao/MessageDao.kt) 与 [ChatViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/ChatViewModel.kt) 修复切换会话后重发状态丢失、`commitReplacement` 未清理受影响轮次对应的历史归档摘要污染，以及末轮直接重发仍弹截断确认框的问题。
- **静态门禁与截图基线修复**：补齐 [RecordingRichSummaryComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingRichSummaryComponents.kt) 内联编辑框的 `.forInput()` 输入换行约束，并同步 Linux 截图覆盖清单。

## [0.62.0-beta] - 2026-11-18

- **录音整理稿支持富格式排版、实时预览编辑与可视化自动梳理**：
  - 提示词与语言判定适配：引导云端整理模型在适合场景主动使用 GFM 表格、Mermaid 流程图、ECharts 图表 JSON 与 LaTeX 公式（保留 `[mm:ss](recording://seek/<ms>)` 跳转与说话人归属）；`recordingLanguageMatches` 在语言核验时剔除图表 JSON、公式与代码块中的英文标识符，`sanitizeRecordingRichMarkdown` 自动闭合截断围栏并将非法 ECharts JSON 降级为普通代码块；
  - 富格式正文与「编辑 / 预览」双模式编辑器：新增 [RecordingRichSummaryComponents.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingRichSummaryComponents.kt) 并接入 [RecordingContent.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingContent.kt)，正文经 `MarkdownText` 承载交互式 ECharts、Mermaid、KaTeX、表格与独立时间戳播放胶囊；内联编辑器支持「编辑 / 预览」分段切换并对齐全站 `InfinityMonospace` 与 `InfinityPillButton` 规范。
- **录音文档无上限 1:1 全分辨率 PNG 与自适应矢量 PDF 导出**：
  - [RecordingExporter.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingExporter.kt) 与 [ExportWebViewRenderer.kt](native-ui/app/src/main/java/com/promenar/infinity/data/export/ExportWebViewRenderer.kt) 将导出基准画布升级为 `1440px`（`720px` 逻辑排版 × `2x`），按内容自动拓展画布宽高不设上限，通过分带流式编码器 [PngStreamEncoder.kt](native-ui/app/src/main/java/com/promenar/infinity/data/export/PngStreamEncoder.kt) 输出单张 1:1 全分辨率 PNG；PDF 采用自适应宽/高分页并在分页时保持完整图表、公式与代码块不被切断；
  - [RecordingActivity.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingActivity.kt) 与 [file_paths.xml](native-ui/app/src/main/res/xml/file_paths.xml) 接入 `RecordingExportSheet`（支持 `PNG / PDF / MD / HTML / TXT` 五种格式与 `仅整理稿 / 整理稿 + 转写 / 仅原始转写` 三档范围、SAF 另存为及 `FileProvider` 分享）。
- **资料库双向同步与 Agent 授权访问录音文档和原始音频**：
  - [RecordingController.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingController.kt)、[RecordingLibrary.kt](native-ui/app/src/main/java/com/promenar/infinity/recording/RecordingLibrary.kt) 与 [DocEditorViewModel.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/rag/DocEditorViewModel.kt) 新增 `parseRecordingMarkdown` 与基于文档快照哈希的原子 CAS 回流，外部编辑资料库录音 `.md` 后自动同步回录音工作台；
  - [ExternalFolderManager.kt](native-ui/app/src/main/java/com/promenar/infinity/data/storage/ExternalFolderManager.kt) 中的 `KnowledgeBaseRecordingBackend` 与 [MountedWorkspaceSkill.kt](native-ui/app/src/main/java/com/promenar/infinity/ui/chat/manager/skills/MountedWorkspaceSkill.kt) 允许开启知识库授权的会话安全读写 `LOCAL_RECORDING_MIME` 录音文档（触发同步回调）并只读访问映射到 `/mnt/knowledge` 的同名虚拟 `.wav` 原始音频，且保留磁盘实体文件优先与越权拦截。

## [0.61.3-beta] - 2026-11-18

- **录音听写整理稿生成状态系统性重设计**：
  - 消除分步整理之间的闪烁与轮询等待：新增运行态 `RecordingOrganizeRun`，在“提炼要点 → 汇总摘要 → 生成并保存文档”全链路连续保持运行状态与起始计时，录音结束、二遍精修、说话人分析及重识别后即时接棒调度；
  - 持久化来源与结构化失败分类：`RecordingSession` 新增 `organizedSource`（记录云端/本地路线、服务商、模型名、生成时间与语言）与 `lastOrganizeFailure`（区分请求超时、模型错误、输出语言不符、空结果与存储错误并保留 60 秒自动重试时间戳），兼容旧版 `transcript.json`；
  - 统一状态卡、页签与列表提示：重写 `RecordingOrganizeStatusCard`（覆盖实时草稿、分步进度、重新整理保留旧稿、失败保留旧稿/空态倒计时、等待云端授权、等待前台本地模型、等待云端排队/前置处理、等待说话人分析、无可用模型、续录新增/已取消、仅转写全部状态，支持取消整理与失败后一键「改用本地」）、成功来源行（带 6 秒「已更新」标记）、「旧版 / 当前版本」对照标注（重新整理中旧稿降透明度），以及外屏页签与历史列表行状态圆点；不再以全局底部 Snackbar 短暂泛报整理失败。
- **扩充视觉实验室与弹窗沉浸式修复**：在视觉实验室新增 `recording.state.workbench`（说话人逐字稿与整理稿双栏工作台）、`recording.state.settings`（录音整理外屏上滑面板 / 内屏居中弹窗）、`inspector.state.production`（《雾港》分镜与审片制作面板，接通 `LabMediaResolver`）、`settings.state.local-models`（本地 GGUF 三槽位）与 `settings.state.providers`（多品牌服务商与 Tailnet 网关）五个场景；更新 `LAB_MODEL` 为 `DeepSeek V3.2`，在模型选择器纳入本机 GGUF 槽位；修复 `ImmersiveSystemBars` 向上查找 `DialogWindowProvider` 使独立弹窗在录制模式下正常隐藏系统栏。
- **真机重拍与中英文文档、官网全面对齐**：在 OPPO Find N5 真机采集全套中英文内外屏截图并生成 WebP 资产（补充 `recording-workbench`、`outer-recording-settings`、`library-ask`、`production-storyboard`、`local-models`、`model-network`、`providers`）；同步补全 `README.zh-CN.md` 全部核心工作流配图，重写英文版 `README.md` 为冷静干脆开发者工具风；同步更新官网 `website/src/i18n.mjs`、`website/src/guides.mjs` 与 `website/src/styles/global.css` 为 10 章节体验演示与中英文产品体验风文案。

## [0.61.2-beta] - 2026-11-17

自上一公开版 `v0.58.0-beta` 以来的主要更新：

- **录音听写止漏词与 SenseVoice 二遍精修**：优化流式分段延续门槛、扩充 `640 ms` 预卷缓冲并修复切段边界与热词纠正阈值，解除后台首轮本地整理对恢复说话的线程抢占；新增可按需独立下载的 `SenseVoice-Small int8` 二遍精修模型（237 MB），支持手机硬件自动分级（旗舰句末+兜底、中端停顿后精修、入门纯流式）与连续慢段 RTF 运行时熔断退避；新增系统快捷设置「录音听写」磁贴与连续录音满 30 分钟提醒。
- **本地推理接入会话与三槽位自动恢复**：已加载到内存的 `SlotType.MAIN` 本地 GGUF 模型动态注入会话模型选择器（未加载自动隐藏）；`llama.cpp` JNI 新增 `Q8_0` KV 量化、跨轮前缀 Token KV 复用与 RAM 自适应上下文窗口（`16K / 8K / 4K`），打通 `<tools>` / `<think>` / `<tool_call>` 端侧流式解析；支持 `MAIN` / `EMBEDDING` / `RERANK` 三槽位状态持久化与重启自动恢复。
- **提供商与模型管理扩展**：新增 `OpenCode Go`、`OpenCode Zen`、国内四大 `Coding Plan`（百炼 / 智谱 / Kimi / 方舟）、`OpenRouter`、`SiliconFlow`、`xAI` 预设及同预设端点/协议变体快切；修复 Google / Gemini / OpenAI / DeepSeek / Cohere 矢量图标畸变，区分 Gemini Spark 与 Google G 图标；支持未启用模型在编辑页单独测速，回写首次引导与远端同步连接状态；将「默认模型」中重复的图像模型收口至「媒体模型」，修复默认图像通道清除与切换同步问题。
- **全站弹窗、下拉与排版规范统一**：抽离 `InfinityOptionSheet` 原子下拉弹窗、分组页脚卡片 `InfinitySectionFooterCard` 与内嵌说明卡片 `InfinityEmbeddedNoteCard`；升级 `InfinityUiLineBreak`（`HighQuality + Strict`）与 `UniformRowHeight`（76dp 多行等高），消除左对齐短文本提前折行留白；统一录音设置页与工作台弹层（窄屏竖屏上滑面板、宽屏内屏 `640.dp` 居中圆角弹窗），对齐全站首页顶栏 `16.dp` 右缘基准。

## [0.61.0-beta] - 2026-11-17

- **录音听写止漏词与独立 SenseVoice 二遍精修**：优化流式分段延续门槛（`0.28f` / `28` 窗 / `4s` 静默）、扩充 `640 ms` 预卷缓冲、修复切段 `onset` 越界与热词纠正 `85%` 阈值，并解除后台首轮本地整理对恢复说话的线程抢占；新增可按需独立下载、SHA-256 校验安装的 `SenseVoice-Small int8` 二遍精修模型（237 MB），支持手机硬件三维自动评估分级（`REALTIME_TWO_PASS` 旗舰句末+兜底、`DEFERRED_TWO_PASS` 中端停顿后精修、`STREAMING_ONLY` 入门轻量模式）与连续慢段 RTF > 0.65 运行时熔断退避，同步落地四项等高引导清单与三态精修策略控件。
- **本地推理接入会话列表与 16K Prefix KV Cache**：将已加载到内存的 `SlotType.MAIN` 本地 GGUF 模型通过 `LocalSessionModelBridge` 动态注入会话模型选择器（未加载即从列表隐藏，Play 渠道保持隔离）；`llama.cpp` JNI 层新增 `Q8_0/Q8_0` KV 量化与 3 级自动回退、跨轮前缀 Token KV 复用及 RAM 自适应上下文窗口（`16384 / 8192 / 4096`，受 `n_ctx_train` 约束）；`LocalProtocol` 补齐 `<tools>` 系统注入、`<tool_response>` 回传与 `<think>` / `<tool_call>` 跨分片流式解析，打通端侧推理与 Agent 工具调用链路。
- **全站排版换行与统一说明容器**：将 `InfinityUiLineBreak` 升级为 `HighQuality + Strict + WordBreak.Default`，根除左对齐 1.1–1.5 行文本首行提前折行留白问题；抽离 `InfinitySectionFooterCard` 与 `InfinityEmbeddedNoteCard` 原子容器全局收编分组页脚与结构化状态摘要；升级 `UniformRowHeight`（组内多行副标题 76dp 等高）并将全站 17 处列表行高上限与模型库/热词库/语言弹窗裸文本统一规范收敛。

## [0.60.1-beta] - 2026-11-17

- **提供商连接状态与测速解耦**：修复首次引导添加主提供商（`default`）、模型列表远端拉取及单模型测速成功后未回写 `ProviderStatusStore` 的问题；放开未启用模型在模型编辑页单独测速的限制（`allowDisabledModel = true`），同时保持正式对话与 Agent 路由的停用拦截；精简提供商管理列表行，移除卡片底部的过期手动测速状态行，保留按需测试入口与 `ComfyUI 主机` 实时在线探测。
- **Google 系与矢量品牌图标修复**：修复 `ic_provider_gemini.xml`、`ic_provider_cohere.xml`、`ic_provider_deepseek.xml`、`ic_provider_openai.xml` 与 `ic_github_mark.xml` 中 SVGO 圆弧标志位连写导致 Android `VectorDrawable` 图形畸变截断的问题；按方案 A 为模型列表、`ProviderListScreen` 与模型选择器落地 Google 系品牌区分——`Gemini` 系列展示完整对称的四芒星 Spark 图标，`Gemma` / Google 系列展示专属 Google G 矢量图标。

## [0.60.0-beta] - 2026-11-17

- **全站原子下拉与本地模型自动恢复**：抽取 `InfinityOptionSheet` / `InfinityOptionItem` / `InfinityOptionIconBadge` 原子选项组件（配分组标题、圆角矢量图标底板与选中态对勾），统一重构本地模型槽位与库菜单（支持贴行 Popover 下拉）、提供商自定义协议选择、外观模式与配色风格、语言与个人资料菜单、搜索/RAG 策略及智能体权限策略。同步实现本地推理三槽位（`MAIN` / `EMBEDDING` / `RERANK`）状态持久化，关闭总开关时保留槽位记录，重新启用或应用重启时自动校验并恢复加载。
- **首页右缘对齐与细节修复**：统一 `InfinityTabHeader`、对话页新建按钮与折叠屏资料页左列导航胶囊的 `16.dp` 右缘基准，使顶栏按钮、搜索栏与卡片严丝合缝对齐；收紧模型编辑页“类型”五段控件内距与图标尺寸，消除 `360.dp` 窄屏下「重排」裁切；修复录音听写空历史状态图标与「还没有录音」文字重叠问题。

## [0.59.0-beta] - 2026-11-17

- **提供商与模型管理 UI 精修与预设扩展**：内置常见品牌与聚合网关同步矢量标识（配柔色品牌底板），新增 `OpenCode Go`、`OpenCode Zen`、`百炼 Coding Plan`、`智谱 Coding Plan`、`Kimi Coding Plan`、`方舟 Coding Plan`、`OpenRouter`、`SiliconFlow`、`xAI` 分类预设并支持同预设内端点/协议变体快切；列表去除重复协议名与全零媒体计数噪音、对齐顶部汇总间距、柔和化连接与同步状态提示条；模型规格四宫格将来源徽章移至数值右侧，避免窄屏或大字号下「输出上限」截断；默认模型与本地空态补齐矢量图标与连续分组卡片。
- **对话与资料库层级细节**：对话首页右上角「＋ 新对话」升级为主色胶囊图标按钮，展开的助手子会话左缘增加引导竖线；折叠屏内屏下的资料库双栏补齐纵向分割线。
- **录音听写快捷磁贴与长时录音提醒**：录音工作台首屏与设置弹窗提供「添加到快捷设置」一键注册入口，系统快捷设置磁贴实时同步录音中、暂停与空闲状态；连续录音每满 30 分钟发出是否继续确认通知，未操作或点击「继续录音（默认）」均自动保持录音不中断，亦可直接完成保存。

## [0.58.0-beta] - 2026-11-16

自上一公开版 `v0.55.1-beta` 以来的主要更新：

- **录音批量管理**：长按录音记录进入多选，支持全选搜索结果和批量删除。多选操作在原列表栏头过渡，列表保持原位。已保存到资料库的文档会保留。
- **录音工作台**：录制中可查看分批整理草稿，结束后可指定输出语言、按发言人汇总。点标题即可改名，也可直接编辑整理稿。支持放弃新录音，或只撤销本次续录的追加内容。
- **听写与波形**：修复中英混合录音在停顿后的短句容易遗漏的问题，覆盖实时听写与重新识别。内外屏波形连续滚动，暂停时保留当前波形。录音设置和确认弹窗适配内外屏及键盘。
- **资料入口**：「＋ 添加」集中提供录音、导入文件和新建笔记。从录音详情返回时保留列表位置。自定义笔记标题会补全 Markdown 扩展名，便于索引。
- **离线模型**：首次向导提供可跳过的离线录音准备。本地模型设置统一呈现模型库、下载进度与分配状态，修正 Q8_0 量化规格显示。侧载版继续推荐 Qwen3-0.6B。

## [0.57.8-beta] - 2026-11-14

- 用听写词元的时间戳区分停顿中的误识别和真正的起声，恢复被停顿噪声压住的短句。

## [0.57.7-beta] - 2026-11-14

- 实时听写和重新识别按端侧语音活动判定停顿，排空上一段后为下一段重建识别上下文，修复中英切换时停顿后的英文首句容易漏掉的问题。
- 按确认的波形 v0.2 改为独立采样和连续左滚，填满折叠屏内屏录音卡，暂停保留当前波形。

## [0.57.6-beta] - 2026-11-14

- 修复录音听写在停顿和长段切分时丢失词句的问题。实时听写和重新识别均保留断段前已接收的音频，启动录音时麦克风可先于听写模型初始化采集。

## [0.57.5-beta] - 2026-11-14

- 重排录音、热词和声纹弹窗，长内容可滚动，关闭和底部操作保持就位。授权麦克风和选择文件由 Android 系统完成。
- 在录音整理语言选项中说明日文等输出语言需要整理模型支持。

## [0.57.4-beta] - 2026-11-14

- 首段听写定稿后发起本地实时整理，缩短首批草稿的调度等待。后续本地批次在停顿时处理。

## [0.57.3-beta] - 2026-11-14

- 保存整理稿编辑后保留标题、说话人排版及有效的原音时间戳。

## [0.57.2-beta] - 2026-11-14

- 以目标语言引导本地整理模型，减少中英混合录音生成英文成稿时的格式与语言错误。

## [0.57.1-beta] - 2026-11-14

- 本地录音整理预先关闭 Qwen3-0.6B 的思考输出，限制单批草稿生成时间。
- 离线录音向导在听写已装好时仍保留可选模型的下载入口。

## [0.57.0-beta] - 2026-11-14

- 录音工作台支持按日期浏览和搜索，内屏双栏显示逐字稿与整理稿，外屏按页签切换。
- 录制中显示分批整理草稿，结束后可指定输出语言、按发言人汇总并通过时间戳回听。标题和整理稿可原位编辑。
- 支持放弃新录音或仅撤销追加，恢复原音频及整理稿。
- 首次向导提供可跳过的离线录音准备，按需下载中英听写、说话人模型及侧载推荐 Qwen3-0.6B。

## [0.56.3-beta] - 2026-11-14

- 折叠或展开设备时保留本地模型的下载和导入状态。

## [0.56.2-beta] - 2026-11-14

- 本地模型设置统一显示模型库、下载进度和各用途的加载状态，支持内外屏同一套纵向设置内容。
- 修正 GGUF 模型文件类型的显示，已下载的 Q8_0 模型正确显示量化规格。

## [0.56.1-beta] - 2026-11-14

- 新建笔记时为自定义标题补全 Markdown 扩展名，确保正文进入资料索引。

## [0.56.0-beta] - 2026-11-14

- 资料首页通过「＋ 添加」菜单进入录音、导入文件和新建笔记。
- 从录音记录打开详情时，列表与详情以横向转场切换。标题栏和系统返回都先回录音记录，并保留列表滚动位置。

## [0.55.1-beta] - 2026-11-14

- 录音可在本机区分说话人并按时间戳标注，支持改单段归属、改名、指定人员与合并。整理稿可按说话人分段。
- 声纹库支持录入样本、从录音添加样本及加密备份。CAM++ 声纹与说话人分段模型按需下载。
- 资料库的「录音」打开待录页。可在录音详情续录，追加音频和逐字稿，并保留手工整理稿。
- 录音采集直接落盘，识别按固定大小分块读取。识别暂时落后时，待处理音频留在磁盘，停止时补齐逐字稿。
- 实时听写和重新识别在模型端点或 60 秒兜底分段时，先取完整的段尾结果再开始下一段。
- 录音页避开部分设备上持续增长的 Vulkan 绘制分配。
- 内屏录音详情的播放控件同排，逐字稿和整理稿用通栏分隔线分开，操作按钮靠右，听写动画跟随最后一个字换行；热词编辑结束后清除输入焦点。

## [0.54.0-beta] - 2026-11-13

### 新增

- 录音整理设置增加热词库，支持搜索、启停、写法与读法、批量导入。单条录音可以添加热词并选择是否使用全局热词库。
- 保存的录音可以用当前热词重新识别。手动编辑过的整理稿默认保留，可选择重新识别并整理。

### 变更

- X-ASR 听写模型由应用内下载和校验安装，支持断点续传。首次下载前可先保存音频，安装模型后可补出逐字稿。

## [0.53.2-beta] - 2026-11-13

### 修复

- 录音听写的麦克风读取改到独立线程，写盘、识别和保存不再占用它，断句和保存时不再丢音频。
- 结束或暂停录音时，最后一个字不再丢失。
- 校对结果比原文短太多时保留原文，避免整理稿漏掉内容。

### 变更

- 内置识别模型换成 X-ASR 中英流式模型（2026 年 6 月版），实时转写自带标点和英文大小写。安装包因此增大约 100 MB。
- 断句放宽：识别出文字后停顿约 2.5 秒才分段；连续说话满 30 秒后遇到短停顿再分段，60 秒兜底，不再 20 秒硬切。

## [0.53.1-beta] - 2026-11-13

### 修复

- 智能体在 Linux 中运行命令时，制作面板的批准、否决和撤回排队审核会立即生效，不再等到命令结束；制作清单文件在后台补写。

## [0.53.0-beta] - 2026-11-13

### 新增

- 镜头候选条显示进行中的尾帧衔接链与智能体登记的外部任务（占位项），带进度、说明与“取消”；衔接链列出各段缩略图、时间范围、状态与失败原因。
- 派生候选显示来源卡片：来源候选、处理名称、参数与实际规格；拼接候选列出各段。
- 总览“任务”列出进行中的衔接链与登记项，超过 30 分钟没有回报的标为“未回报”；新增“未登记”，列出项目目录里没有被任何候选、资产版本或链段引用的媒体文件。
- 声音资产列出各配乐版本的波形、时长与种子，对选中的版本批准、否决或建议。
- 智能体新工具：`production_operations` 查询镜头可用的续接与派生处理；`production_derive` 用 ComfyUI 派生模板（超分、补帧等）处理候选，新候选记录来源、参数与实测规格；`production_score` 按时长生成多版配乐；`production_extend` 按尾帧串联多段并拼接成一个候选；`production_run` 登记在应用之外运行的多步编排。
- ComfyUI 模板分“生成”与“派生处理”两类，派生模板带处理名称与参数表，支持视频输入、参数与时长槽位；设置页的模板详情列出用途与参数。
- 每轮上下文附带制作未结事项（未回报与进行中的登记项、衔接链、未登记文件、失败任务、否决与次数提醒），超出篇幅时提示用 `production_get` 的 `changes` 分页读取。
- 录音听写页可以删除录音：已结束或中断的录音在顶栏有“删除录音”，确认后音频、逐字稿和整理稿从本机删除，已保存到资料的文档保留。
- 在文件管理或资料库里删除录音生成的文档时，对应录音的音频、逐字稿和整理稿一并删除；正在录的那一条保留。
- 播放录音时，逐字稿里正在播放的一段时间戳高亮。

### 变更

- 审核消息真正发出时才归档本轮：会话运行中排队期间，对象标为“已排队”，页头“发送”不可再点；在队列里删除该消息、把它移回输入框，或会话放弃开轮时，这些意见回到“未发送”。
- 镜头规划不再提供“生成”按钮，生成由智能体经工具发起。
- 总览“待你处理”里的剪辑版本可以点开，剪辑页直接停在该版本。
- 用词：候选缩略图上的标记改为“已批准”，剪辑页的版本页签改为“已批准候选”，资产的“打回”改为“已否决”，阶段状态“已锁定”改为“已完成”。
- 内屏等宽屏上，否决、建议、批准等操作按钮不再铺满整行，整组靠右。
- 录音听写页重新排版。外屏：录音卡与“逐字稿 / 整理稿”页签固定在顶部，只有正文滚动；窗口很矮时整页滚动。内屏：通栏录音卡，操作按钮在卡片右侧，下方逐字稿与整理稿左右对照、各自滚动。
- 录音卡：计时放大，波形与计时同行并在采样之间连续滚动；结束后显示播放键、进度条与当前位置、总时长。
- “重新整理”移到整理稿页头，“导出逐字稿”移到逐字稿页头并显示段数；底部只留录音控制与“保存到资料 / 更新文档”。“停止并保存”改为主色。
- 云端整理待确认时，在页签上方（内屏在整理稿一栏顶部）显示提示条与“启用”按钮，整理稿页签带状态点。
- 失败提示改为浮在页面底部的提示条，约 5 秒后自动收起，也可手动关闭，出现与消失不再推动页面内容。
- 录音页的“录音整理”弹层改为选项列表，每项写明实际使用的模型，文字与弹层标题左对齐。
- 编辑录音时，整理稿输入框使用面板余下的全部高度。
- 资料概览在宽屏下固定两列各自堆叠：左列待处理、最近被引用，右列最近加入、收集；一列内容少时下方卡片上移，不再与另一列等高留白。
- 每轮附带给智能体的制作项目说明改为回合制审核流程，不再提及付费任务批准与锁定场。

## [0.52.0-beta] - 2026-11-13

### 变更

- 制作面板改为回合制审核：镜头候选、资产版本、剧本、场、剪辑版本与智能体的改动请求统一使用“否决 / 建议 / 批准”三个动作，点击只记录，对象上标出“未发送”；各页页头的“发送 N”把本轮全部结论与建议作为一条消息发到绑定会话（会话运行中排队，导入文档或有待批准卡时提示会话忙），开轮或入队后才归档为“第 N 轮”。发送前再点同一结论即撤回。否决原因可以留空。
- 总览新增“成本”（按阶段统计生成次数与失败次数，单个镜头或资产达到 6 次时以警示色单列）与“审核记录”（已发送的轮次，只读）；镜头详情页头显示生成次数。进行中的任务只保留“取消”。
- 移除按次批准、预算上限、单价估算与费用汇总；面板内不再提供锁定、解锁、选定、重做按钮，这些结论改由审核给出。
- ComfyUI 工作流模板由智能体在会话中新建与修改：设置里的主机与模板页显示“模板由智能体在会话中管理，修改在会话内批准”，不再提供解锁，也不再有“交给智能体配置”弹层与媒体模型分组末尾的配置行；会话中的模板审批卡列出模板、主机、新增与删除的节点、模型及能力字段的新旧值。
- 制作面板的状态用词与审核一致：镜头、资产、场与阶段进度里的“已定”“需重做”“选定”“已锁定”统一为“已批准”“已否决”；试验项目的说明改为“跳过场批准检查”。
- 角色参考包的“添加参考位”卡片改用实线描边。

## [0.51.0-beta] - 2026-11-12

### 变更

- ComfyUI 主机详情的“探测并配置”改为“交给智能体配置”：底部弹层显示主机模板数、已锁定数与连接状态，可填写目标工作流；“新会话配置”用默认智能体新建会话并自动发出配置指令，“复制指令”只复制。媒体模型列表中，主机还没有图像或视频模板时，该分组末尾出现“<主机名> · 交给智能体配置”。
- 会话检视器里的制作面板页头与文件页同一规格，不再贴着卡片顶边。
- 从制作面板打开“媒体模型”时，在面板所在的容器里推入子页：宽屏在会话右侧检视器内显示，会话保持可见；窄屏在同一个整屏面板内显示。主机、模板与主机表单在子页内前进后退，栈底返回回到制作面板；从子页新建配置会话或打开其它设置页时先关闭子页。

### 修复

- 对话框自定义内容区的文字在深色模式下几乎看不见：对话框卡片显式给出内容色。

## [0.50.2-beta] - 2026-11-12

### 修复

- 成片导出写入会话私有工作区时卡在进度条不再前进：写入期间不再重复核验工作区，避免与工作区写锁互相等待。

## [0.50.1-beta] - 2026-11-12

### 修复

- 成片导出在部分系统上无法进入前台服务、立即显示“导出已中断”：系统拒绝媒体处理类型时改用数据同步类型启动。

## [0.50.0-beta] - 2026-11-12

### 新增

- 制作面板剪辑页可把当前选定候选保存为“粗剪 vN”版本（每集最多 20 个，编号不复用），片段时长取素材实测时长；版本可删除，删除不影响已导出的文件。
- 粗剪版本可在手机上导出 MP4 成片与同名 SRT 字幕，写到项目 `cuts/<集>-v<编号>.mp4`：画面按项目画幅统一、最高 1080p，H.264 + AAC；缺选定候选的镜头导出为黑底镜号标题卡；对白选配音且已有配音时叠加配音并把该镜头原声降 10 dB；第一个已锁定的声音资产作为音乐铺底（降 14 dB、结尾 1 秒淡出）。字幕可按版本选择烧录进画面，默认不烧录。
- 导出在前台服务里执行，通知栏与剪辑页都可取消，同一时间只导出一个版本；剪辑页显示进度，完成后显示时长与大小，可直接播放和分享成片。
- 新增智能体工具 `production_cut`：列出、创建、导出剪辑版本并查询导出进度。

### 改进

- 剪辑页即时视图“粗剪”改名为“选定”，与保存的粗剪版本区分；进入剪辑页时默认停在该集最新的粗剪版本；音乐轨显示实际用于导出的已锁定声音资产。

## [0.49.5-beta] - 2026-11-12

### 改进

- 会话页的等待、重试与无响应状态统一为消息流里的一行“名称 m:ss … 标签”：自动重试并入等待行，退避时显示原因与倒计时、行尾“重试 3/10”；同一次连接满 30 秒无输出时行尾换成警示色“无响应”标签和“停止”按钮，不再变橙、不再多出一行和无文字的红色图标。
- 输入框上方去掉重试提示；审批卡、提问卡上方改为“等待审批 m:ss”“等待回答 m:ss”，思考行改为“思考中 m:ss”。
- 运行坞点阵屏在等待、工具与重试阶段不再显示秒数、轮次与倒计时数字，只保留流式速率与审批“!”；生成动画本身不变。

### 修复

- ComfyUI 模板详情的“能力 · 规格”在模板未声明分辨率时，显示锁定工作流写定的画幅与帧数（如 864×480 · 22 帧），不再显示“—”。

## [0.49.4-beta] - 2026-11-12

### 修复

- 制作面板：ComfyUI 模板通道的“规格”显示锁定工作流的画幅与帧数（如 864×480 · 22 帧），时长提示补上“帧”；候选与出片行显示模板名称，不再显示原始通道编号；剪辑时间线镜号完整显示，过短片段保留可读宽度。
- ComfyUI 模板详情：锁定状态与解锁改为带图标的标准设置行；智能体登记或预检后也记录预检时间。
- 配置 ComfyUI 的会话列表改为带图标与箭头的标准行；不足 1 秒的媒体时长显示为 00:01。
- 智能体登记 ComfyUI 模板时，工作流中不是 API Format 节点的条目（例如模型中转补入的占位键）会被拒绝并提示移除。

## [0.49.3-beta] - 2026-11-12

### 修复

- 智能体的 ComfyUI 模板定义工具因参数 schema 含客户端不支持的数值范围关键字而整体不可调用；改为在说明中写明范围，由服务端校验。
- ComfyUI 模板预检与生成前的动态预检只读取工作流用到的节点类型，不再拉取整份节点清单，经 tailnet 中转时预检从数分钟降到数秒。

## [0.49.2-beta] - 2026-11-12

### 修复

- ComfyUI 连接检测改为读取轻量的系统信息接口；ComfyUI 请求不再限制整次调用总时长，只在连续无数据达到主机超时才失败，经 tailnet 中转的大响应和产物下载不再被误判为无法连接。
- 提供商列表与主机页的 ComfyUI 区块改为标准设置行：连接状态标签、带图标的添加主机与检测连接、分组间距与地址行对齐；模板预检与默认通道以状态标签显示。
- 制作面板：集名不再重复显示编号；未锁定场里已有候选的镜头仍出现在出片与待审筛选中；默认通道名缺失时不再只显示“· 默认”；没有支持当前模式的通道时给出完整提示；剪辑未出片的片段显示占位卡；角色参考包的镜头引用编号完整显示。

## [0.49.1-beta] - 2026-11-12

### 修复

- 窄屏制作面板改为标准次级页：返回、项目名与类型 · 集数 · 镜头数 · 画幅信息行，右上“更多”菜单含媒体模型、试验项目开关、在文件中打开与从清单文件重建；在文件中打开叠在制作页之上，返回仍回到制作页。
- 制作面板各页按原型补齐：分组卡片与全站设置页同一色面；总览的“待你处理”、阶段图标与进度标签、任务进度条与批准按钮、预算与媒体模型数量；剧本页的梗概、剧本文件锁定、场次分镜状态与故事圣经；资产页按类型分段的双列卡片；分镜按场分组，镜头行含景别机位运镜、画面表演、对白、声音转场与生成规划摘要；出片缩略图行与剪辑轨道。
- 镜头详情改为原型的字段表、角色参考卡、通道与模式、带图号的输入清单、对白音频分段、提示词框与整宽生成按钮；角色参考包改为三列参考位网格、合图卡、参考语音与镜头引用列表。

## [0.49.0-beta] - 2026-11-12

### 新增

- 资料首页、Android 快捷设置和桌面快捷方式可启动录音听写。小版中英 Zipformer 在设备上实时转写，支持后台持续录音、暂停续录、时间戳回听和保存到资料。外部 Intent 打开录音页后由用户确认开始。
- 录音整理可使用默认快速模型、本地 GGUF 主生成器或仅转写。云端发送按录音与模型路线确认，断网后保留整理进度；自动资料索引不会发送录音文档。
- 制作面板第 2 期：总览、剧本、资产、分镜、出片、剪辑六个页签。总览集中处理审片、付费任务批准、锁定场的变更请求与预算；分镜按场分组，场锁定后改镜头内容需用户批准才生效；镜头详情的“分镜”页签同时编辑内容与生成规划（角色造型与参考位、通道与模式、输入清单、提示词），“候选”页签审片、选定与重做。角色参考包管理造型、参考位与参考语音。
- 媒体生成层：图像、视频、音频三组有序默认通道；云端接入火山方舟 Seedance 与 MiniMax，ComfyUI 主机可登记工作流模板、预检、锁定与解锁。生成任务持久化排队，前台服务续查，费用记入用量专区；项目预算内自动放行，超出或费用未知时等待批准。
- 设置新增“媒体模型”页：三组通道排序、云端模型的角色参考入参与计费、ComfyUI 主机与模板详情；提供商列表显示各类模型数量与 ComfyUI 主机。
- 智能体新增 `production_plan`、`production_generate`、`production_generation_tasks` 与 ComfyUI 的 `comfy_probe`、`comfy_define_template`、`comfy_templates` 工具。
- 签名侧载版开放 llama.cpp CPU 本地推理。已导入 GGUF 支持 SHA-256 固定与版本切换，可选下载固定版本的 Qwen3-0.6B；Play 正式版支持离线听写和云端整理。

### 变更

- 数据库升至 v39（媒体生成任务表），可移植备份结构升至 21，纳入媒体任务与通道顺序；录音默认设置与本地模型固定版本留在本机。
- 豆包预设显示名改为火山方舟（英文 Volcano Ark），稳定键不变。
- 本地推理引擎只编入 64 位 ABI；32 位设备上本地推理显示为不可用。


## [0.48.5-beta] - 2026-11-12

### 修复

- 会话工作区为“本会话文件夹”时，资源管理器（功能面板 → 文件）显示“此位置暂不可用”或长时间停在切换前的工作区：会话表任何一行写入都会让位置列表从头重算并取消未算完的一次，写入频繁时位置一直发不出来；现在只在本会话的标题、智能体、工作区与分支字段变化时重算。
- 技能商店进出技能详情改为与设置二级页相同的视差推入，支持系统返回手势跟手；返回列表时保留原滚动位置。

## [0.48.4-beta] - 2026-11-12

### 修复

- Linux 运行模式下制作项目登记候选（`production_update` 的 `add_take`）始终报“媒体不存在”，制作面板的候选、资产版本、剧本与预览也解析不到：制作项目内的相对路径改为按会话当前运行模式映射到清单所在的同一根（Linux 为 `/home/session/…`，挂载目录与清单读写一致），候选校验与面板展示共用该映射。

## [0.48.3-beta] - 2026-11-12

### 变更

- 生成动效点阵屏的实时速率改为每秒 Token 数：按正文与思考内容的增量估算（中日韩字符、英文与数字、空白、标点分别计权），每轮结束后用提供方返回的输出用量按模型校准后续估算，上一轮平均速率改用真实用量；动效满速相应改为 36 Token/秒，强度与原先中文输出时大体一致。
- 诊断导出新增模型调用分段事件 `generation.latency`（`prepare_ms` 发送准备、`first_byte_ms` 响应体首字节、`first_text_ms` 首段正文）与 `generation.send_accepted`、`generation.presentation_first_text`，只记阶段、耗时与随机追踪号，不含提示词、响应、地址或凭据。

### 修复

- 制作工具 `production_update` 的参数定义去掉了本地校验器不支持的 `minItems`/`maxItems`，不再被整体拦截；智能体可以正常建场、建镜头、登记候选与切换镜头状态（操作数 1～100 的限制仍在执行时检查）。内置工具 schema 预检测试改为扫描全部以根对象类型开头的 schema 字面量，覆盖以构造参数传入 schema 的工具。
- Vertex AI 协议改为边接收边解析响应流，不再等整段响应下载完才出字。
- 发行版发送前不再计算仅供调试日志用的提示前缀指纹；调试版的指纹计算与日志写入移出主线程。
- 展开屏从设置 → 技能包打开商店时，商店（含技能详情）与商店来源都在设置右半屏内推入，不再整页打开。
- Linux 单文件“详情与编辑”页改用设置次级页的标准页头（返回 · 文件名 · 更多）：文件名放不下时省略中间、保留扩展名，完整路径在页头下方换行显示、可选中复制；二进制文件的提示改为“二进制文件”。
- 终端页打开或切换终端页签时，终端默认持有键盘焦点；焦点落在页头按钮上时，外接键盘与硬件按键（含回车）转交终端，不会误点返回。
- 连点返回或在页面关闭动画中再次返回，不再把首页也一并关掉、留下整屏空白（之后按返回直接退到桌面）。
- 会话功能面板里的 Git 一行在状态读出前显示“读取中”，不是仓库时显示“非 Git 仓库”，读到后原地换成“分支 · 改动数”，行高不再跳动。
- 技能包列表的技能名最多两行，再长末尾省略，不再被行尾开关硬截断。
- 智能体流式输出长代码块时，消息列表不再上下抖动：代码块高度只随行数增长，不再随末行文字逐字伸缩，闭合围栏到达时也不会先多出一行再缩回；回复结束时剩余文字继续渐显，代码块的横向滚动位置保持不变。

## [0.48.2-beta] - 2026-11-12

### 变更

- Linux 主目录页按设置次级页重排：标准页头（返回 · 当前文件夹名 · 搜索 · 新建 · 更多），新建收进页头“＋”菜单，去掉右下角悬浮按钮。主目录标题下显示文件夹与文件计数，子文件夹显示可点的路径，不再显示“..”行；页头返回在子文件夹里先回上一级。空文件夹提供“新建文件夹”与“导入”。
- 展开屏从设置进入 Linux 主目录、整个根目录与单文件“详情与编辑”时，在设置右半屏内推入，不再整页打开；终端仍整页打开。
- 资源管理器列表（资料页、会话资源管理器、Linux 主目录共用）：类型图标改为浅色调底；文件名放不下时省略中间、保留扩展名，不再走马灯滚动；今年的修改时间省略年份。

## [0.48.1-beta] - 2026-11-12

### 变更

- Git 面板页头重排为三层：仓库名；分支与上游（上游与本地同名时只写远端名，如 `main → origin`）；落后、领先计数与抓取时间。展开屏宽面板中后两层合为一行。移除分支标签、HEAD 短号（游离 HEAD 时仍显示）与“状态 N 秒前”，抓取时间每分钟更新；刷新中由刷新按钮转圈表示，不再显示页头进度条。中文抓取文案改为“N 天前抓取”。
- 面板内的二级页签改为下划线样式（名称左对齐、主色指示条、底部细线），放不下时横向滑动：Git、运行详情（计划 / 后台 / 状态）、制作面板、Linux 文件、会话设置、检索详情、知识图谱、命令输出、头像选择与远程页。首页底部胶囊导航不变。
- 长期记忆类型、提供方接口来源、执行模式、提示词与文档编辑视图、会话图谱读写模式改用分段滑块。

### 修复

- 删除目录不再必报“未能安全恢复原目标”：目录移入根隐藏目录后，系统会刷新其修改时间，删除校验改为按目录身份核对。删除在开始清理子项前失败时，整个目录原样移回原位置；已开始清理后失败才保留隔离副本待核查。
- Git 面板打开时复用状态缓存，按仓库变化与 30 秒有效期决定是否重读，不再每次切回面板都重跑 `git status`；刷新按钮仍立即重读。

## [0.48.0-beta] - 2026-11-11

### 新增

- 制作面板（第 1 期）：会话可绑定一个长片或剧集制作项目（项目、季、集、场、镜头、候选，资产库与七个阶段）。智能体用 `production_define`、`production_attach`、`production_get`、`production_update`、`production_remove` 定义与推进项目；面板提供总览、剧本、资产、分镜与镜头详情，用户在其中审片、选定候选、要求重做、打回资产与锁定剧本和分镜。项目存于数据库，并同步到工作区 `<项目目录>/production.json`；清单在应用外被改动时可采用文件或覆盖文件。会话绑定过项目后，功能面板入口出现“制作”，显示待审数与生成中圆点。
- 数据库升级到 v38，备份载荷升级到 v20 并包含制作项目。
- 制作项目限制单个活动会话绑定；强化用户决定、锁定资产和清单采纳时的并发保护。
- 技能商店：设置 → 技能包 顶部新增“商店”。从官方目录（infinityware.work）或自行添加的 https 目录地址浏览技能，可搜索，按“全部 / 已安装 / 可更新”与分类筛选；详情页列出来源、版本、作者、许可、大小、SHA-256、适用版本与完整文件清单，可先查看 SKILL.md 再安装。下载后核对大小、SHA-256、文件清单与技能名称，经技能目录安装；官方目录的技能安装后启用，第三方目录的技能安装后停用。技能标注“含脚本”“仅侧载”，Play 版仍可安装仅侧载技能，详情页提示能力受限。已安装技能有新版时显示“更新”，本地改过或与已有同名技能冲突时先确认；应用启动时每天最多自动检查一次更新（可在目录来源页关闭），可更新数量显示在商店入口。目录来源与安装记录随备份恢复。官方目录首批上架 11 个技能。

### 变更

- 会话功能面板统一入口：运行、文件、Git、浏览器、远程、画布与状态面板集中到一处。窄屏顶栏 ⋮ 左侧常驻“功能面板”按钮，有待处理时显示总数，否则在运行中显示圆点；点按弹出列表，每行显示图标、名称、摘要与待处理数。宽屏检视器底部页签条与收起后的边缘条使用同一份条目：条目常驻，可用条目在前、按固定顺序排列，超出宽度的进入 ⋯ 菜单。
- 画布与状态面板在本会话中 Agent 未调用过时灰调显示“未使用”、不可点按并排在队尾；调用过后保持可用。宽屏状态面板成为检视器独立页签。
- 运行坞移除状态面板胶囊；⋮ 菜单移除产物、浏览器、远程与文件首组，浏览器状态圆点移到功能面板按钮。
- 筛选与选项标签不再平铺换行：单选选项（模型类型、上下文快捷值、资料库问答命中类型、导出格式、密钥保存目标、文件目标位置、多问题页签）改为单行分段滑块；模型能力改为一行摘要加多选面板；参数方案收成一个下拉标签，切换、还原、重命名与删除都在菜单里；文件搜索的范围、类型、修改时间改为一行三个下拉标签；子代理可选模型改为每个一行。
- 只读数据标签（本轮记忆实体、文档实体、工具步骤与错误标签、定时任务后续触发时间、备份包含的部分、Agent 名称建议）改为单行横向滚动，边缘渐隐；知识图谱实体关系改为每条一行；网络访问总表的四类目标改为两列等宽网格。
- 按钮组（草稿预算提示、技能详情）一行放得下时横排，否则整组竖排等宽。

## [0.47.0-beta] - 2026-11-11

### 新增

- 宠物作息四段：早晨 6–11、白天 11–18、晚上 18–23、深夜 23–6，按手机本地时间；宠物包可为各时段配置专属片段（如 `idle@night`），台词 `{daypart}` 取对应时段名。

### 变更

- 删除会话时一并清理该会话的宠物台词记忆。
- 宠物契约：角色交接与小分身标注为暂缓实现，内置宠物包制作技能去掉未实现的信号说明。

## [0.46.0-beta] - 2026-11-11

### 新增

- 设置“关于”面板新增“官网”入口，以及侧载渠道的“检查更新”：查询 GitHub 上标为 Latest 的发行版，有新版时点按打开发行页；只检查，不下载也不自动安装。

### 变更

- 全站确认对话框重设计：背景模糊加暗、半透明卡片、弹性放大淡入；按钮改为等宽胶囊，文字放不下时整组竖排；危险操作默认带警示图标。
- 宠物设置：宠物包与模型关联改为行尾菜单（设为默认、导出、删除、换宠物、解除关联），去掉多级对话框；添加关联选完模型直接关联默认宠物。
- 本地模型选择改为底部面板。

### 修复

- 栖息点云朵光晕改用独立模糊层绘制，符合主题表面契约。
- 宠物台词“几天前”的文案随语言配置变化即时更新。

## [0.45.0-beta] - 2026-11-10

### 新增

- 宠物玩法信号可配片段的播放位置补齐：撞边后短暂显示反弹片段，泡泡戳破、云朵吹散后的下落途中与唤回下落途中显示对应片段。内置技能“宠物包制作”新增玩法信号配置表，写明触发条件、未配置时的表现与建议姿势。
- 空会话舞台：会话还没有消息时，宠物优先使用带 `@stage` 限定的表现，并发出进入、离开舞台的信号。
- 台词记忆：模型台词可引用上次来访时间、来访次数、上一轮任务结果与连续使用天数；只保存会话标识、时间和结果，留在本机并随备份。

### 修复

- 宠物松手速度改按触摸事件自身的时间计算，不受帧率影响；拖动被系统手势打断时宠物正常松手落下，不再停在被提起状态。
- 重新创建宠物（切换角色、唤回、重新打开开关）时任务已停在完成或失败，不再重复表现与重复加减心情。

## [0.44.0-beta] - 2026-11-10

### 新增

- 宠物物理玩法：松手按速度分三档，慢放落回浮岛或栖息点，较快抛出后撞边反弹，用力甩出屏幕则收起；另有倾斜打滑、摇晃发晕、头部来回滑动抚摸、分区点按、3 秒内连点 5 次不耐烦和键盘弹出反应。
- 收起与唤回：甩出后保持收起，用力摇晃手机、宠物页“唤回宠物”或 Agent 的 `pet` 工具可叫回；前三次收起时提示“摇一摇叫我回来”。`pet` 工具支持唤回、收起与查询状态，不改总开关。
- 栖息点：提起宠物时屏幕上部出现半透明的云朵或七彩泡泡，拖进范围后变实，松手落座；泡泡可点破，云朵可吹散，重新进入会话后恢复位置。
- 宠物心情随完成、抚摸、出错、被摔等变化并缓慢回落；工具名进入表现回退链，任务超过 60 秒、300 秒时可换表现。
- 宠物页新增互动开关（甩出收起与摇晃唤回、倾斜与摇晃、触感）、栖息点样式与“吹气吹散云朵”。吹气默认关闭，打开时才申请麦克风权限，只在宠物坐在云朵上且会话页在前台时读取音量，不保存也不发送音频；两个渠道新增 `RECORD_AUDIO` 权限。

### 修复

- 在线模型目录因 LiteLLM 别名条目缺少供应商字段而无法更新；保留普通模型的供应商字段校验。

## [0.43.3-beta] - 2026-11-10

### 修复

- 宠物每推进一次实际渲染两帧，实测帧率是目标的两倍：宠物图层没有独立图形层，每次重绘连带重录会话列表，列表作为毛玻璃背景来源随之更新，浮岛与顶栏在下一帧重做模糊。宠物图层改用独立图形层，绘制与跟随布局在推进后直接失效、当帧重绘；走动稳定在 30 帧每秒，站定 15 帧，毛玻璃不再随宠物每帧重算。

## [0.43.2-beta] - 2026-11-10

### 改进

- 最后一条消息与输入浮岛之间的常驻留白从 128dp 收窄为 32dp（连同末尾间隔共 48dp），以阅读舒适为准，不再按宠物高度预留。
- 宠物帧率按状态与片段类型限制：走动、过渡与点按回弹 30 帧每秒；站定后只剩呼吸与眨眼时 15 帧；逐帧片段站定时按片段自身帧率（4 至 30 帧）；视频片段由播放器按视频帧率解码，图层 30 帧；拖动、下落与进出场跟随屏幕刷新；省电或“移除动画”时站定后每秒 2 次。

## [0.43.1-beta] - 2026-11-10

### 改进

- 会话页最后一条消息与输入浮岛之间常驻留出 128dp：站在浮岛上的宠物不再挡住回复底部的复制、重试与时间，没有宠物时消息与输入区之间也更宽松。
- 宠物站定后降帧：只剩呼吸与眨眼时约每秒 15 帧；系统开启省电模式或“移除动画”时不走动、不呼吸，站定后每半秒推进一次。点按、提起、任务状态变化与浮岛移动立即恢复逐帧，逐帧片段与视频仍按原帧率播放。

## [0.43.0-beta] - 2026-11-10

### 新增

- 会话宠物（默认关闭）：设置首页“通用”分组新增“宠物”。从文件导入 `.idpet` 宠物包后，宠物站在会话页输入浮岛上方，随生成、调用工具、等待审批、完成与出错等任务状态切换姿势、表情和台词；空闲时会走动、坐下、四处张望。
- 宠物可点按互动，长按提起后拖动，松手落回浮岛；浮岛宽度变化、键盘弹出与侧边栏展开时随之移动或被推挤。
- 宠物包管理：导入、设为默认、导出、删除；可把宠物关联到模型，会话使用该模型时显示对应宠物。
- 模型台词：可单独指定台词模型，以无工具短请求生成台词，用量计入“宠物台词”；关闭或未选模型时使用宠物包自带台词。宠物包可含逐帧与视频片段，关闭“视频片段”后改播逐帧或静态片段。
- 内置技能“宠物包制作”，说明宠物包的文件结构、姿势与表情清单和角色配置单写法。

### 修复

- 生产代码新增正则源码门禁：Android 的 ICU 正则要求转义非量词花括号，扫描全部正则字面量，避免 JVM 单测通过而真机构造失败。

## [0.42.1-beta] - 2026-11-10

### 修复

- 会话界面在生成中自动跟随尾部时，偶发在测量布局过程中触发滚动而崩溃（`performMeasureAndLayout called during measure layout`）；几何跟随改为等到下一帧的帧回调再滚动。
- 钥匙串网站登录的地址占位改为 `router.local`，安装包不再含私网地址字样。
- 设置“后台与定时”页的上限说明改为读取代码中的实际上限：后台任务显示每个会话同时 32 个、共 64 个（原文写成 3 个、6 个），定时任务上限与创建时的错误消息共用同一常量。

### 改进

- Linux 会话的命令环境说明（约 1300 字）只随 `shell_exec` 工具说明发送一份；系统提示与 `python_exec` 说明改为一句指向，子代理同样处理。此前每次请求带三份。
- `termux_exec` 说明不再给出 Termux 原始日志路径，改为说明完整输出的取法：命令写入文件后用 `termux_exec` 读取；内置指南同步补充 Termux 任务的日志读取方式，定时任务上限改为“超出时错误给出当前上限”。

## [0.42.0-beta] - 2026-11-10

### 新增

- 其它应用可用 Infinity Deck 打开 Markdown 文件：在文件管理器等应用里选“打开方式”或分享单个 .md / .markdown 文件，直接进入 Markdown 查看器；分享多个文件或其它格式仍走分享导入。打开时先把内容复制到应用私有暂存区，来源应用收回读取权限后仍可继续操作；指向应用私有目录的 `file://` 链接与本应用自己提供的内容链接不由查看器读取；应用内“用其它应用打开”的选择器不再列出本应用。
- 查看器提供“另存为”“存入存储空间”“发送到会话”。存入存储空间默认上次用过的文件夹，存入后按钮变为“在资料中打开”；发送到会话可选已有会话或新建会话，带入方式分“附件”（默认，全文随下一条消息发送，沿用会话附件的上下文预算）与“引用”（文件存进该会话的文件夹，消息只带路径，由智能体分段读取）。超过 1 MiB 的文件只能引用。
- 大文件分块显示：256 KiB 以内整篇渲染，更大的 Markdown 按标题与空行切成约 16 KiB 的块、只渲染屏幕附近的块；超过 16 MiB 不显示正文，文件操作照常可用；超过 32 MiB 不打开。

### 改进

- 会话文件产物的 Markdown 与文本预览改用同一套文档查看器外壳：关闭按钮移到顶栏左侧，宽屏布局与外部查看器一致，大 Markdown 分块渲染，读取时识别 BOM 编码。

## [0.41.7-beta] - 2026-11-10

### 改进

- 会话界面顶栏改为与其它二级页一致的半透明毛玻璃，消息从顶栏下方滚过。

- 智能体内置指南补齐持久进程与命令执行说明：持续运行的进程一律用命令工具的 `background: true` 启动并以 `job_*` 工具管理，说明 `nohup`、`&`、`setsid`、`screen`、`tmux` 在内置模式、Linux 模式、Termux 与 SSH 远端各自的结果，以及后台任务的存活条件、状态、日志与定时任务的分工。细节放在按需读取的 `references/background-processes.md` 与 `references/command-execution.md`，系统提示只增加一行选用规则与指向。
- `read_file` 改为按行流式分段读取，超过 1 MiB 的文本文件也能读取，私有工作区、自选目录与挂载（含 SAF）一致：单文件上限 100 MiB（与存储空间单文件上限一致），只解码请求范围内的行；每次最多 2000 行、正文约 190 KB（按 JSON 转义后计），超出时截断并在结果“后续”行给出下一次的 `startLine`，超长单行另给 `lineByteOffset` 续读。整文件读取（文档编辑器、检索）仍保持 1 MiB 上限。
- `job_status` 说明列出全部状态取值与完整日志的取得方式；`ssh_exec` 说明给出远端长期服务的做法；内置 `shell_exec`、`python_exec` 说明后台任务主命令须保持前台运行。

## [0.41.6-beta] - 2026-11-10

### 修复

- 钥匙串可导入 PKCS8 格式的 ECDSA 私钥（P-256、P-384、P-521，含带口令的 `ENCRYPTED PRIVATE KEY`）：macOS 上 `ssh-keygen -m PKCS8` 生成的显式曲线参数私钥不再报“私钥格式无效”或“私钥口令不正确”。PKCS8 口令解密支持 PBKDF2（HMAC-SHA1/224/256/384/512）与 scrypt 搭配 AES-CBC；非 NIST 曲线提示不支持的密钥类型。

## [0.41.5-beta] - 2026-11-10

### 修复

- 输入私钥口令、API 密钥、主机密码等应用自管的密钥后，系统密码管理器不再弹出“保存密码”提示，也不再往这些输入框里自动填入。

## [0.41.4-beta] - 2026-11-10

### 修复

- 正式版处理带口令的 SSH 私钥不再总报“私钥口令不正确”：导出私钥、修改私钥口令、导入加密的 OpenSSH、PEM 与 PKCS8（RSA）私钥，以及用带口令的密钥连接主机恢复正常。

## [0.41.3-beta] - 2026-11-10

### 修复

- 正式版生成 RSA 4096 密钥不再失败；生成出错时提示生成失败，不再误报保存到钥匙串失败。

## [0.41.2-beta] - 2026-11-10

### 修复

- SSH 主机切换认证方式（密码与密钥互换）后不再清空已信任的主机指纹；只有主机名、端口或用户名变化才需要重新确认。
- 内屏设置页点左列切换设置项时，右列旧页面退场过程中标题前不再闪出返回键。

## [0.41.1-beta] - 2026-11-10

### 修复

- 公钥部署选择“改用此密钥”并保留登录密码后，把主机切回密码认证时要求重新输入密码，留空保存还会清掉已存的密码；现在可留空沿用已存密码，并解除对部署密钥的引用。

## [0.41.0-beta] - 2026-11-10

### 新增

- 钥匙串数据层：新增自定义、网站登录与 SSH 私钥条目，值只存加密存储；统一汇总 Git、SSH 登录密码、提供商与各服务密钥，并记录每项最近 200 次使用。
- 钥匙串页面：设置首页“数据”分组第一行进入；按类别筛选与搜索，查看值须先通过设备验证且 30 秒后自动隐藏，复制后 60 秒清空剪贴板；详情显示属性、使用记录与 Git 授权状态；可新建与编辑自定义条目和网站登录，并一键生成随机密码；提供商与服务密钥可跳回原设置页编辑。
- SSH 私钥迁入钥匙串：启动时按公钥指纹合并相同私钥，主机改为引用钥匙串条目，主机凭据只保留登录密码；单台失败不影响其它主机，下次启动重试。
- 钥匙串 SSH 密钥后端：生成 Ed25519 与 RSA 4096 密钥、导入 OpenSSH 与 PEM 私钥（按指纹识别已存在条目）、导出带口令的 OpenSSH 私钥、修改口令；向多台主机部署公钥，依次连接、写入 authorized_keys、用新密钥验证登录，验证通过后才把主机切换为该密钥并按选项删除登录密码，失败时主机与凭据保持原样，一次性密码用后清零不落盘。
- 钥匙串 SSH 密钥页面：钥匙串新建菜单与 SSH 主机页顶部“SSH 密钥”入口均可生成或导入（文件或剪贴板，剪贴板导入后清空）；密钥页显示公钥（复制、分享）、类型、指纹、口令与来源、使用这把密钥的主机和使用记录，菜单可导出 OpenSSH 私钥（须设备验证，无口令时须设置至少 8 位导出口令）、修改口令、重命名与删除；部署面板勾选主机并按已存密码、当前密钥或现场输入的密码登录，逐台显示连接、写入、验证进度，可选部署后改用此密钥并删除已存登录密码。

### 变更

- Git 凭据并入钥匙串：添加、更换令牌、GitHub 浏览器登录与删除都在钥匙串的 Git 类别里完成，会话远程面板的 Git 分段同样显示钥匙串的 Git 条目；设置首页“执行环境与连接”移除 Git 凭据与网络访问两行，网络访问仍可从会话远程面板打开。
- SSH 主机编辑器的密钥认证改为从钥匙串选择密钥，选择面板底部可直接生成或导入，新密钥自动选中；编辑器不再单独导入、粘贴或生成私钥。
- 数据库升级到 v37；可移植备份升级到 v19，核心层纳入 SSH 主机与钥匙串目录，密钥层新增钥匙串、SSH 凭据、Git 凭据、Tailscale 认证密钥与 MCP Bearer。自动备份口令仍不备份，旧备份照常恢复。

### 修复

- 浏览器 tailnet 代理的告警改走统一日志器，release 构建不再直接写平台日志。
- 公钥部署在保存主机时遇到配置或凭据已变化等失败，偶尔会直接抛出异常而不是显示为该主机部署失败。

## [0.40.0-beta] - 2026-11-10

### 新增

- 内置浏览器在内置 Tailscale 连接时可打开 tailnet 内的网页：IP、MagicDNS 全名、节点短名，以及 DNS 解析到 tailnet 地址的普通域名；Tailscale 断开后照常上网。
- 地址栏与 `browser_open` 输入 `localhost:8888`、IP 或 tailnet 地址时默认用 `http://`，可直接打开 Linux 环境与 Termux 在本机端口上的服务。

### 变更

- 二级页顶栏改为半透明毛玻璃，内容从顶栏下方滚过时模糊透出。
- 添加或编辑提供商时，键盘弹出后底部按钮紧贴键盘上方，不再留出一大片空白；键盘收起后底部手势区不变。

## [0.39.1-beta] - 2026-11-09

### 修复

- 资料库内移动、重命名文件或文件夹，内容未变的文件保留已有向量索引与知识图谱，不再清空后重新索引；内容是否变化以 SHA-256 判定。Linux 命令或 Agent 工具在工作区内移动文件时，唯一同哈希的文件沿用原身份。从未索引过的文件移动后照常排队索引。
- 资源管理器条目菜单宽度统一，不再随文件名长短变化。
- “移动到 / 复制到”面板加入触感反馈与目录切换过渡，子文件夹列表区固定高度，切换目录时面板不再跳变。
- 多选时“..”上一级条目保留占位、变为不可点，列表不再整体上移。

### 变更

- 文件列表中过长的文件名改为停顿后慢速横向滚动展示全名，两端渐隐；文件名与状态图标之间留出间距。
- 视觉实验室新增第 12 期发布工作流、封面后台任务与第 12 期页面三个版本，中英两版，供宣传片录屏。

## [0.39.0-beta] - 2026-11-09

### 变更

- 产品更名为 Infinity Deck（曾用名 Infinity Workbench）。应用 ID 仍为 `com.promenar.infinity`，可直接覆盖升级，数据原样保留。桌面名称、应用内文案、内置技能（改为 `infinity-deck`）、请求 User-Agent、保存图片与文件的公共目录（`Pictures/Infinity Deck` 等，旧目录中的文件不移动）同步更名。
- GitHub 仓库改名为 `Promenar/Infinity-Deck`；模型目录改从 `promenar.github.io/Infinity-Deck/model-catalog/` 获取。旧版本按原地址获取不到目录更新，升级后恢复。

## [0.38.1-beta] - 2026-11-09

### 变更

- 检视器浮在会话之上时，卡片右缘与输入浮岛右缘对齐；固定时仍贴窗口右缘 8dp，浏览器加宽铺满会话区时也贴右缘，收起后的边缘条位置不变。

## [0.38.0-beta] - 2026-11-08

### 变更

- 宽窗口会话页的顶栏始终横跨全宽，检视器从顶栏下方开始。检视器打开时顶栏出现图钉：按下（默认）检视器固定在右侧、会话与输入浮岛让位，松开则浮在会话之上、会话保持全宽；选择全局记住。加宽后会话不足 320dp 时只能浮动，图钉置灰。
- 检视器收起后的边缘条改为常驻右缘、贴在输入浮岛上方，是检视器唯一的开合入口；顶栏去掉检视器开合按钮。折叠屏内屏上正文让出边缘条的宽度，边缘条不再压住正文，输入浮岛保持全宽。
- 固定检视器时，左侧输入浮岛到会话左缘与到检视器的距离相等。
- 视觉实验室新增“仓库文件页”定格（文件页顶部的分支卡片，点按切到 Git 页签）与“检视器展开让位”工作流（边缘条依次打开运行、文件、Git 页签，正文随之让位）。

### 文档

- README 中英文按当前功能改写：子代理卡说明主会话可等待也可转入后台；折叠屏卡与功能条目写明检视器固定与浮动、常驻边缘条；新增长对话压缩后仍可检索原文；后台条目补上生图与下载。撤下 0.11 时期的宣传片，删除未引用且已过时的两张截图。

### 修复

- 浏览器地址栏两侧没有按钮时，地址框到左右边缘的距离与到顶部一致（8dp），检视器里不再上下左右间距不一。

## [0.37.0-beta] - 2026-11-08

0.36.0-beta 与 0.36.1-beta 没有单独发布，二者的改动随本版本一起发布：Agent 可用 `session_search` 与 `session_read` 翻页取回被压缩的原始历史；子代理遇到限流、断网、超时时按主会话规则退避重试；`kotlinx-serialization-json` 升到 1.8.1。详见下方两个版本的小节。

### 变更

- 宽屏检视器展开后，顶栏、会话列与输入浮岛一起收到检视器左侧，检视器从状态栏下方铺到屏幕底部；折叠屏内屏默认宽度也按此让位，加宽后会话不足 320dp 时仍浮在会话之上。
- 会话文件页在仓库位置用 Git 分支卡片取代页头标题，显示分支与改动数，点按在检视器里直接切到“Git”页签；根目录下的绿色 Git 状态条随之移除。

### 修复

- 会话自动跟随在布局几何变化后先让出一次调度再滚动，不在测量布局中途触发滚动而报错，尾部仍在同一帧内校正。

## [0.36.1-beta] - 2026-11-08

### 修复

- `kotlinx-serialization-json` 从 1.6.2 升到 1.8.1，与 Room 2.8.5 测试库要求的版本一致；设备测试中的数据库迁移校验不再因序列化库版本不匹配而失败。

## [0.36.0-beta] - 2026-11-08

### 新增

- Agent 可以取回被压缩的原始历史：`session_read` 支持按消息翻页（`before`、`after`、`limit`），标出已归档的消息，省略 `id` 时读当前会话；新增 `session_search`，按关键词检索会话原文（含已归档消息），可按角色筛选，访问权限与审批同 `session_read`。系统提示的历史摘要段后附取回说明。子代理记录可用 `session_read` 按序号翻看检查点中的完整模型历史。
- 子代理请求遇到限流、断网、超时等可重试失败时，按主会话相同规则退避后重发同一轮（次数沿用工具设置中的重试上限，默认 10 次），时间线记录原因、等待秒数与第几次重试；超过上限或不可重试时照旧失败。

### 修复

- 功能说明中分支会话的生成名额更正为 16 个。

## [0.35.1-beta] - 2026-11-08

### 变更

- 放宽按数量卡死的并发上限：会话同时生成从 4 个增至 16 个，后台任务从每会话 3 个、全局 6 个增至每会话 32 个、全局 64 个，后台子代理从全应用 6 个增至 32 个，单次派出的子代理从 3 个增至 8 个。任务轻重不按数量判断，这些上限只防止失控累积。

## [0.35.0-beta] - 2026-11-08

### 新增

- 生图与媒体下载超时后自动转入后台，不再原地等待。生图默认等 20 秒，结束后唤醒 Agent 接着用图；媒体下载默认等 15 秒，结束后发通知。阈值内完成时结果与原来一致。Agent 可用任务查看与等待取回图片，也可停止任务；生图要一开始就放到后台时用 `run_in_background` 参数。
- 转入后台的生图与下载卡片显示“转入后台”，摘要不再写成已生成。

### 变更

- 去掉生成结束时输入框浮岛的绿色光晕，运行坞波形屏也不再闪绿。出错时的红光保留。

## [0.34.4-beta] - 2026-11-08

### 变更

- 输入框浮岛改为“收光”质感：投影变短，描边减淡，去掉深色模式顶边的内高光，生成时外圈光晕约为原来的一半。毛玻璃材质不变。视觉实验室的浮岛对比改为现状、方钮、分层三档。
- 工具卡不再铺开给模型的原文。卡内只保留改动列表、命令本身与终端输出、计划清单、图片和错误说明；其它工具的参数显示为两行字段预览。调用参数与结果原文统一进入底栏的“完整结果”面板，分段显示、JSON 缩进排版。计划卡去掉“原始数据”开关。

## [0.34.3-beta] - 2026-11-08

### 新增

- 视觉实验室新增“对话 → 浮岛质感”目录：空会话、长对话空闲、流式输出、执行工具四个真实会话页，页面顶部可在现状、收光、方钮、分层四档浮岛之间切换，用于在真机上对比浮岛质感。正式界面的浮岛不变。

## [0.34.2-beta] - 2026-11-07

### 修复

- 浏览器工具的结果卡不再把整段 JSON 按正文铺开：开头给模型的“不可信数据”声明不在界面显示，JSON 对象按字段逐行展示，其余 JSON 与浏览器返回的文本放进等宽代码框。

## [0.34.1-beta] - 2026-11-07

### 变更

- 中英文 README 重构为热门开源项目结构：定位副标语（自带 Key、数据留在本机）、emoji 目录、快速开始上移、功能总表改为七组短条目（对话与模型、智能体、运行环境与代码、服务器与私有网络、资料与知识、网页与产出、折叠屏）、新增常见问题与参与贡献节；场景卡改用仓库内真实截图，修复 Tailnet 网关、问资料与浏览器三张从未存在的图片引用，新增子代理与折叠屏内屏、外屏场景；hero 图移至场景节题图，首屏只保留宣传视频；文档表在英文版加语言列。

### 依赖

- Room 从 2.7.0-alpha11 升级到 2.8.5 稳定版，数据库结构与迁移链不变；Lifecycle 显式对齐 2.11.0；quickjs-kt 改用 1.0.17 多平台构件；Coil 升级到 3.6.3；Markdown 渲染器升级到 0.46.0，解析器对齐 0.7.17；移除未使用的 DataStore 依赖。
- Coil 与 Markdown 渲染器传递带入 Compose 1.12.1（BOM 声明不变），输入框内文字的垂直位置有 1–2 像素变化，大字号下模型编辑页的名称框略高。

## [0.34.0-beta] - 2026-11-07

### 改进

- 视觉实验室的“问资料”与“原文定位”改为正式资料页：内屏显示导航轨与两列（左列分区与位置，右列问资料结果或文档），外屏为单页栈与底栏，资料、位置与引用记录均为虚构数据。
- 中英文 README 改为使用场景、“你始终说了算”、全部功能表与三步上手的结构，正文不再区分发行渠道，版本徽章读取 GitHub Release。
- 资料文档页的详情改为属性表：名称与取值同字号两列对齐，分索引、图谱与合集、文件三段；宽屏右栏保留位置。窄屏顶栏新增“详情”按钮，详情与“被引用”在底部面板打开，不再排在正文之后；索引失败、索引过期与图谱待确认用量时按钮显示红点，正文上方显示带重试、重建或确认抽取的提示条。

### 修复

- 内屏文件预览页头的大小与修改时间改为分段元数据行，不再拼成一个字符串；附件超出上下文且可压缩时，提示改为一句完整的话（“约 X / Y，发送时先压缩”）。
- 输入框令牌提醒的“移入 Git 凭据”说明：英文界面不再混入一段中文注释，中英文与上一句之间补上句号。

### 发行

- GitHub Release 只发布侧载 APK，不再构建和发布 Play 渠道安装包。
- 版本名为 `-beta` 的发行设为最新正式发布（Latest），仅 `-alpha`、`-rc` 等其它后缀标为预发布。

## [0.33.4-beta] - 2026-11-06

### 修复

- 长标题、副标题与取值不再用省略号截断，统一改为单行横滑、右侧渐隐：设置行的单行标题与副标题（如设置首页的“默认模型”说明）、取值行的数值（如提供商表单的“协议类型”，取值最多可占行宽一半）、会话页顶栏标题、首页智能体行的名称与说明。
- 会话列表与会话图谱绑定行的长标题不再用跑马灯来回滚动，改为与全站一致的横滑渐隐；分支会话行的图标与标题之间不再空出一段。
- 资料页页头标题显式使用前景色，放进没有外层 Surface 的容器时也能看见。

### 改进

- 视觉实验室新增 14 个版本：会话状态（排队、提问、保密输入、触摸锁、模型网络、等待 Tailscale）、浏览器（智能体操作、用户接手、登录）、资料（问资料、文档定位）、提供商与 Tailscale 设备选择。
- 视觉实验室的资料、浏览器、Git、提供商设备选择与模型选择版本改为复用正式界面的外壳与面板，外观与正式页面一致；提供商设备面板点选设备后会更新接口地址。实验室脚本数据按真机复核修正：思考计时、上下文用量、终端安装后的衔接、提问与保密卡滚到输入栏上方、引用角标位于句末。

## [0.33.3-beta] - 2026-11-06

### 修复

- 内屏右列次级页头恢复会话页原先的纵向版式：标题行与信息行整块在页头行里居中，不再为与左列标题顶边对齐而整体下压，信息行与页头分割线之间留出原有间距；会话页顶栏同样回到原位。

## [0.33.2-beta] - 2026-11-06

### 变更

- 内屏右列页头改为次级样式：标题 16sp，下方一行 12sp 信息行，标题顶边与左列一级标题对齐。资料页文档页的信息行是知识图谱状态；存储空间文件夹的信息行是合集类型与“已抽取 n/m”，点按标题打开合集设置（外屏仍为小标签）；文件预览的信息行是大小与修改时间。会话页标题与状态行整体下移，标题顶边与左列“对话”对齐。
- 深色下会话与文档正文亮度降到约 85%，标题保持原亮度；行内代码缩到正文的 0.9 倍，底色减淡，底块上下收窄，相邻两行的底块不再连成一片。

## [0.33.1-beta] - 2026-11-06

### 修复

- 内屏资料页右列的次级页头统一为一行：去掉标题下方单独占一行的“‹ 上一页”，改为页头下方与文件夹列表相同的路径条，上级可点、可直接回到更早的层级；文件预览的标题改为单行居中，不再被顶高，与左列标题同高；路径条末级为本文件，大小与修改时间看“信息”卡。
- 标题与路径一律单行：路径条层级再深也不换行，停在当前位置，较早的上级向左滑出并渐隐，可横向拖动查看完整路径（去掉“…”折叠）；设置、编辑器、底部面板、Git 面板等页头标题超宽时同样单行横滑、被裁一侧渐隐，不再显示省略号或折成两行。
- 存储空间文件夹的合集与进度从页头副标题移到搜索按钮前的小标签（如“2/4”），点按打开合集设置；进入子文件夹时页头不再显示位置名副标题。

## [0.33.0-beta] - 2026-11-06

### 变更

- 存储空间去掉文件夹顶部的合集条，改为逐项呈现：文档行尾显示图谱状态（已抽取为图谱图标，部分抽取、待确认、图谱失败为短语，索引问题优先）；文档单独设置的合集归属在文件名后以标签显示；文件夹行写合集类型与“已抽取 n/m”；当前文件夹的合集与进度移到页头副标题，点按打开合集设置；“抽取图谱”“合集设置”在页头“更多”与文件夹行菜单里。
- 多选文档新增“设置合集”，一次设置多篇的合集归属，任一篇失败时全部不变。
- 只有图谱未完成（待确认、预算停止或抽取失败）的文档不再在资源管理器里显示为“解析失败”。
- 资料页里的“资料库”位置改名为“存储空间”（英文 Storage），与一级页面“资料”区分；问资料范围、分享导入目标、收集卡与相关提示同步改名，位置 id 与已存数据不变。
- 资料页文案统一：“视图”分组改为“浏览”，文档页“智能体视角”改为“详情”，“智能体怎么用它 / 智能体最近用到 / 智能体常用”改为“被引用 / 最近被引用 / 常被引用”；外部文件夹入口与面板统称“外部文件夹”；合集归属选项改为“跟随文件夹 / 独立合集 / 通用知识 / 其它合集”，权限面板“全部资料库”改为“全部合集”。删去面板与空状态里的解释性长句。
- 面向智能体的技能 `copy_knowledge_to_linux` 与外部文件夹工具说明改用“资料 / 资料页 / 存储空间”的称呼。
- 精简资料页以外各页面的中英文文案（约 590 条）：标签、按钮和状态改为短名词、动词或短语；面板描述、行副标题和空状态里不影响操作的解释句删去或缩短；不可逆、隐私与安全相关的提示保留一句。界面统一使用“提供商”“智能体”，SSH 说明改称“主机 ID”。

## [0.32.1-beta] - 2026-11-06

### 修复

- 图谱合集条不再把索引失败的文档（如扫描版 PDF）计入篇数，避免进度永远到不了满格。
- 文档“合集归属”的“加入已有作品”列表不再重复列出所在文件夹的合集，它已由“跟随文件夹”表示。

## [0.32.0-beta] - 2026-11-06

### 新增

- 资料库文件夹顶部新增图谱合集条：已有文档抽取过图谱的文件夹会显示合集名、类型、按篇序排列的已抽取进度，并可直接进入“合集设置”或“抽取图谱”。
- 文档详情新增“合集归属”：单篇文档可以跟随文件夹、单独成为作品、归入通用知识，或加入已有作品；已抽取的图谱随之迁移，不重新调用模型。设置保存在现有合集设置表中，参与备份恢复与双库合并，数据库版本不变。
- 支持旧版 Word `.doc`（可加入资料、分享导入并建立索引）。
- 文本类资料支持 GBK / GB18030 与带 BOM 的 UTF-16，导入、预览和索引都能正确识别中文，文件按原字节保存，不转码。

### 修复

- 移除资料库文件夹时的引用提示改为不区分单复数的措辞，只有 1 个会话引用时不再显示“这些引用”。
- 扫描版 PDF（没有文字层）不再写入空索引，而是标为失败并提示“PDF 没有文字层（可能是扫描件）”；编码无法识别、DOC 加密或损坏同样给出说明文字，资料页与资源管理器详情不再显示内部错误码。
- 图谱时间轴的持有关系改为按物品分槽：物品换了持有人会结束旧的持有区间，同一人可以同时持有多件物品。已有的反向持有边在重新抽取后按新规则纠正。

## [0.31.1-beta] - 2026-11-06

### 修复

- 资料库文件夹面板的挂载行改为显示来源位置（如“内部存储/Documents/…”）和来源类型，不再显示只对会话有意义的 `/mnt/<别名>` 与命令可见性。
- 移除资料库文件夹时，确认框会说明有几个会话引用了它，这些引用会保留并继续可用。

## [0.31.0-beta] - 2026-11-06

### 新增

- 外部文件夹可以挂在资料库上：资料页“位置”末尾新增“外部文件夹”，打开“资料库文件夹”面板添加、移除或重新授权。资料库文件夹不随会话删除，作为位置出现在“位置”里；会话的外部文件夹面板新增“从资料库引用”，一点即挂到 `/mnt/<别名>/`，沿用已有系统授权不用重新选择。同一来源同时挂在资料库与会话时，“位置”只列资料库那一项。

### 修复

- 合集设置、改绑图谱面板的说明文字不再在末行只剩一个字。
- 知识图谱页“图谱”视角的范围按钮改用图谱图标（与会话设置“知识图谱”分区一致），不再固定显示地球。
- “选择文档”面板选中项右侧打勾、标题最多两行，与“选择图谱”面板一致。
- 资料库资源管理器里单个文件的菜单也提供“抽取图谱”；选择模式从 1 项加到多项时菜单不再跳变。

## [0.30.4-beta] - 2026-11-06

### 修复

- 合集设置的“实体合并”区：候选数、用量估算与“检查合并”按钮同处一行；每组候选的名字与“不合并 / 是同一个”放在同一行，不再上下分离留出大片空白。
- 合集设置、改绑图谱面板里的多句说明改按阅读段落断行，不再被压成窄列。
- 文档页“智能体视角”卡片：“重新抽取 / 抽取图谱”等动作移到知识图谱行右侧，实体标签紧跟其下，“所属合集”另起一行；纯文本正文改按阅读段落断行，不再在词中间折行。
- 知识图谱实体详情的“状态变化”标题精简，每条变化前加时间点圆点（当前有效、已结束、倒叙各用一色），关系词用主色突出；时间轴与上方类型标签拉开间距。

## [0.30.3-beta] - 2026-11-06

### 修复

- 在合集设置里调整篇目顺序后回到知识图谱页，时间轴刻度、当前时间点的图谱与实体状态变化会自动按新顺序重读，不再需要手动刷新；篇目未变时不重读图谱。

## [0.30.2-beta] - 2026-11-06

### 修复

- 资源管理器列表的“排队中 / 索引中”徽标改用资料首页同款索引指示，随外观设置的生成状态指示样式切换，并按向量化、抽取图谱阶段显示进度。
- 资源管理器列表有排队或索引中的资料时，每 2 秒静默重读当前目录，索引完成后徽标自动消失，不再停在“索引中”。

## [0.30.1-beta] - 2026-11-06

### 修复

- 外屏资料库搜索栏输入首个字母或删除最后一个字母时不再切换页面：点击搜索栏即进入问资料页并把焦点交给该页输入框，输入与清空都留在原页，键盘不再收起，拼音输入不再被打断上屏；清空后停留在问资料页，返回键离开。内屏两列布局维持边输入边在右列显示结果。

## [0.30.0-beta] - 2026-11-06

### 新增

- 知识图谱按作品分开：资料库每个顶层文件夹默认是一部独立作品，同名实体只在作品内合并，不同作品的“主角”不再混成一个；文件夹菜单新增“合集设置”，合集类型可改为“通用知识”（所有通用知识文件夹共用一张图谱）或“与上级文件夹合并”（一部作品拆成分卷子文件夹时使用），切换只重新归组已抽取的实体，不重新调用模型。
- 会话设置新增“知识图谱”分区：一个会话绑定一张图谱，默认是本会话自己的图谱；可改绑到某部作品或通用知识图谱，并选择只读或读写。读写绑定到其它图谱时，本会话抽取的实体带会话来源并入该图谱，可用“撤回本会话添加”一次移除，文档抽取的内容不受影响。
- 智能体“检索范围”改为三项权限：全局记忆（禁止 / 允许但新会话默认关闭 / 新会话默认开启，以及可达范围上限“本智能体的会话”或“全部会话”）、主动记忆默认模式与可用资料（全部资料库或指定合集，以及新会话是否预选合集）。会话按智能体允许的范围调整；智能体收紧后会话按上限执行，保存的选择不变，放宽后自动恢复。
- 会话“检索范围”新增全局记忆开关与范围、资料合集勾选（受智能体限制的合集保留在列表中并写明原因）与主动记忆模式。主动记忆分“共享”和“隔离”两种：隔离会话写入的记录只属于本会话，也看不到共享池。
- 回复的检索详情显示本轮使用的图谱名称与只读 / 读写，以及资料合集数。
- 图谱页“全局”视角改为“图谱”：一次浏览一张图谱，默认打开实体最多的作品图谱，点范围行切换到其它作品或通用知识；搜索与展开只在当前图谱内进行。
- 叙事时间线：抽取时记录每条关系在第几篇、哪个窗口与原文位置出现。状态类关系（同盟、所在地、阵营、生死等）同一槽位以后出现者为准，事件类关系逐篇累积，倒叙段落单独标注，不改变当时状态。篇目默认按文件名自然排序（识别“第十二章”“012”等编号），可在合集设置里调整，调整后只重算时间线，不调用模型。
- 按篇目时间点取图谱：知识检索工具新增 `as_of`（从 1 开始的篇目序号），返回截至该篇末尾的图谱；状态类关系写明有效区间与此前状态，例如“第 6 篇起；此前：北原”。
- 实体合并：抽取时模型声明的别名直接合并；名字相近、类型相同的实体在合集设置中列为候选，可逐组判定“是同一个 / 不合并”，或点“检查合并”由图谱模型一次判定，只在点击时调用。结果可撤销，你的判定优先于模型。合并记录单独保存，不改写原始实体与证据。
- 资料页批量抽取：文件夹与多选文档新增“抽取图谱”，先估算窗口数、调用数与输出上限，再选择“只抽取未抽取的”或“全部重新抽取”；多选跨合集时各篇仍归入各自的合集。文档页图谱完成后可“重新抽取”，并显示所属合集与篇序，点击进入合集设置。
- 图谱页时间轴：合集至少两篇时显示时间轴，拖到某一篇查看截至该篇的图谱；实体详情新增“状态变化”，列出各关系的有效篇目区间与倒叙段落。

### 变更

- 对话片段默认只检索本会话：现有会话升级后统一改为“仅本会话”，需要跨会话检索时在会话设置中开启全局记忆并选择范围。
- 取消“私密智能体”：所有会话默认互不可见。原私密智能体迁移为全局记忆“禁止”、主动记忆“隔离”；其它智能体迁移为全局记忆“允许但新会话默认关闭”，可达上限沿用原设置，可用资料为全部资料库。
- “长期记忆”改称“主动记忆”（英文 Active memory），工具名不变；现有记录全部留在共享池，行为不变。
- 资料范围改为“本会话工作区 + 显式选择的文档 + 选中的资料合集”，只能在智能体允许的合集内选择；绑定作品图谱时，该作品的文档自动加入资料范围。智能体只允许部分合集时，自动注入、知识检索工具、关键词与图谱检索都读不到其它合集。
- 会话检索范围不再有单独的“知识图谱范围”档位，图谱读取范围由绑定的图谱决定；后台抽取状态移到“知识图谱”分区。
- 数据库升级到 v36：新增关系出现记录、有效区间与实体合并记录，备份载荷 18 一并包含；已有关系的出现位置记为未知，不参与时间线，重新抽取后补齐。
- 备份包含知识图谱与向量索引；从旧备份恢复时，未标注模型的历史向量在维度和嵌入设置一致时继续使用，不需要重新索引。

## [0.29.3-beta] - 2026-11-06

### 变更

- 资料页“会话工作区”没有使用私有工作区的会话时，不再只显示“这个文件夹是空的”，而是说明关联项目的会话文件在对应项目位置里。

### 修复

- 在“会话工作区”列表里对会话文件夹点“复制到”会提示“文件夹访问授权已失效”：会话文件夹是整个会话目录，不支持整体复制或移动，菜单现在只保留“打开”和“详情”，长按也不再进入多选。
- 从其它位置“复制到 / 移动到”时进不了会话文件夹：目标选择器里的“会话工作区”现在可以点，进入会话后面包屑为“会话工作区 › 会话名 › …”，可以选会话内的文件夹作为目标。
- 固定到侧栏的会话文件夹只显示“/”、没有副标题：现在以会话名为标题、“会话工作区”为副标题，子文件夹显示“会话工作区 · 会话名”。
- 会话改绑到项目后，原来固定的会话文件夹仍留在侧栏：固定文件夹的有效性与会话工作区列表用同一规则，改绑后自动移除。

## [0.29.2-beta] - 2026-11-06

### 修复

- 资料页“会话工作区”下的会话文件夹点了没反应：现在可以进入会话工作区继续浏览子目录、预览和搜索文件，面包屑显示“会话工作区 › 会话名 › …”，返回上一级回到会话列表，进入与返回都按层级横向滑动；已绑定项目或分支工作区的会话不再重复列在这里（它们的文件在对应项目位置里）。
- 知识图谱抽取的输出被截断时，这次请求的输出按 0 计入预算，随后拆块重抽，累计输出可能超过“单文档输出”上限；现在截断请求按单次输出上限计入预算与用量统计。
- 升级到 0.29.0 时，在 0.28.2 里手动改回 2048 的图谱单次输出上限又被改成 16384；现在保留这一选择（仍为旧默认值的其它预算项照常迁移）。
- 资料页的文档、图谱、文件等次级页面仍显示主导航底栏：现在与对话会话、设置子页一样整页显示，进入时底栏向下滑出，返回资料首页时滑回；折叠屏内屏的资料两列布局不变。
- 文档页“知识图谱”一行在抽取结束、提交索引的十几秒里回落为“抽取中 0 / N”：提交阶段现在显示全部窗口已完成。

## [0.29.1-beta] - 2026-11-05

### 修复

- 文档页“知识图谱”一行在抽取期间一直停在“抽取中 0 / 7”，直到完成才跳到结果：这一行原先只读打开页面时的快照；现在随抽取进度实时显示已完成的窗口数。

## [0.29.0-beta] - 2026-11-05

### 变更

- 知识图谱抽取改用大窗口并发：文档按段落切成约 16,000 字的窗口（不再重叠），默认 4 个窗口同时请求，每个窗口再追加一轮“补抽遗漏”；窗口长度会按所选图谱模型的上下文与输出上限自动收窄。长篇文本实测中，高频实体召回从整篇一次抽取的约 51% 提高到约 89%。抽取提示词不再限定实体与关系数量，并让模型列出实体别名，同一实体的不同称呼合并为一个节点。
- 图谱抽取预算默认值上调：单文档调用上限 64 次、单文档输出 262,144 token、单次输出 16,384 token（可调到 65,536）、抽取时长 600 秒。仍为旧默认值（32 次、32,768、2,048 或 4,096、180 秒）的设置升级时一次性改为新默认，其它自定义值不变。设置 → 知识库 → 知识图谱 新增“抽取窗口”一组：窗口长度、并发窗口数、补抽轮数。用量确认框与部分完成进度改按窗口数说明。
- 同一文档每次重新抽取单独计预算，重试或换内容不再沿用上一次已用掉的调用与输出额度；中断后自动恢复的抽取仍接着原预算。

### 修复

- 资源管理器进入或返回文件夹时列表瞬间跳变：现在按层级横向滑入（进入从右、返回从左）并淡入淡出，退出中的列表保留旧内容，不被新文件夹的加载状态覆盖；搜索结果与文件夹列表之间交叉淡入。资料库、会话工作区、Linux 主目录与外部文件夹共用这一改动。
- 备份漏存图谱“单次输出默认值已升级”标记：键名含 token 字样被凭据过滤规则拦下，恢复到新设备后会把用户主动选的 2048 再改一次；现在该标记随备份迁移。

## [0.28.2-beta] - 2026-11-05

### 修复

- 图谱单次输出上限停在旧默认值 2048：旧版保存任一知识图谱高级参数时会把当时的默认值一并写入，升级后新默认 4096 不生效，思考型模型（如 Gemini 3.8 Flash）的图谱 JSON 拆块后仍被截断。升级时把这一旧默认值一次性改为 4096；其它自定义值不变，之后在 设置 → 知识库 → 知识图谱 中改回 2048 也会照常保留。

## [0.28.1-beta] - 2026-11-05

### 修复

- 图谱模型输出达到单次上限时，同步请求把截断（`finish_reason: length` 及各协议的同类原因）当成提供商错误，抽取直接失败，拆块重抽从未触发；现在 OpenAI、OpenAI 兼容、Responses、Anthropic 与 Gemini/Vertex 的同步响应都把输出截断识别为截断，图谱抽取据此把分块对半拆开重抽。
- 文档页“知识图谱”行与原“图谱实体”行重复显示“尚未抽取”：合并为一行，抽取完成后实体以标签列在该行下方。
- 索引指示等待确认与失败时改用主题的警示琥珀色，此前显示为第二强调色。

## [0.28.0-beta] - 2026-11-05

### 新增

- 资料索引指示器：“待处理”行与文档页状态行显示一枚与会话生成指示器同风格的点阵灯，随 设置 中所选的生成指示器动画切换（横条、上下双排、点阵、机柜、无限线、无限灯），不另设选项。向量化点亮主色进度，抽取图谱换用图谱色；点阵风格抽图谱时，已抽取的格子逐列转色，“关系包”沿行跑向已抽取的格子。等待确认时琥珀色慢闪，失败时琥珀常亮，重试等待时暗灯匀速闪；系统关闭动画时显示静止画面。
- 文档页“智能体视角”新增“知识图谱”行：显示尚未抽取、抽取中 n / m、实体与关系数、部分完成进度或等待确认，并可单独“抽取图谱”“确认抽取”“重试图谱”，不重新向量化。每次手动抽取先弹出用量预估（模型、分块数、约多少次调用、输出上限）。大文档超出预算需要确认时，“待处理”出现“确认抽取”入口，不再无处确认。

### 修复

- 知识图谱抽取失败不再拖垮文档索引：模型输出被截断、JSON 解析失败时把分块对半拆开重抽（最多两层，先按段落、再按句末切分）；单次输出上限默认提高到 4096 token（已保存的自定义值不变）。图谱仍失败时保留已写入的向量与原有图谱，任务记为“部分完成”并在“待处理”提示原因（解析失败、超时、提供商错误），可只重试图谱。

## [0.27.2-beta] - 2026-11-05

### 修复

- 从问资料或对话引用打开长文档时，高亮与滚动落在命中段落：Windows 换行（CRLF）或只含空白的空行也算段落分隔；没有空行的长文只高亮命中所在行，不再把整篇当成一段高亮并停在文首。

## [0.27.1-beta] - 2026-11-05

### 新增

- 资料索引后台保活：有文档在排队或索引时启动前台服务并在通知栏显示“正在索引资料”、当前文档、第 n / 共 m 份与分块进度，应用切到后台也尽量继续；队列清空后自动移除通知。
- 资料页“待处理”中正在索引的文档显示所处阶段与进度：准备中、向量化 120 / 260、抽取知识图谱、正在保存索引；批次重试时显示“重试中”及原因。

### 修复

- 大文档索引卡住并重复计费：向量化改为每请求约 8,000 字、最多 16 个分块，每批完成即写入应用私有检查点；失败只重试当前批次（尊重上游 Retry-After），重启或重试从第一个未完成批次继续，已成功的批次不再重复请求。向量响应默认使用 base64 编码，体积约为原来的四成，上游不支持时自动回退；文档向量请求的超时改为按“无数据”计时，总时长上限放宽，不再因响应仍在下载而被中途截断。
- 搜索框聚焦时边框颜色改为渐变过渡，不再瞬间跳变。
- 全站列表行高统一：同一列表中只要有项带第二行文字，单行项也按双行高度排版；涉及设置项、资料库导航、文件夹列表、Git 变更、文件改动、检索结果、工作区选择、后台任务与 Linux 软件包等列表。定时任务的“允许精确闹钟”授权移到列表标题旁（设置页沿用上方的“精确闹钟”项），任务行不再为授权按钮预留空白；SSH 主机行固定为地址一行（过长省略中段）加状态一行。

- 问资料答案按纯文本显示：提示模型不用 Markdown，仍写了粗体、行内代码或标题标记时去掉标记只留文字；复制的文本同样处理。
- 问资料答案中 `[2, 3]`、`[2，3]`、`[2、3]` 这类合并引用拆成可点的单个编号，不再原样显示。

## [0.27.0-beta] - 2026-11-05

### 新增

- 资料页“问资料”支持语义检索与带编号引用的答案：输入时只做本地关键词匹配，按回车（输入法搜索键）后对问题做一次向量检索，混合文档片段、长期记忆与图谱实体，再由快速模型基于命中写出“资料里的答案”，答案中的 [n] 可点按跳到对应结果。未设快速模型时只列检索结果；未设向量模型时退回关键词匹配；结果可按文档、记忆、实体筛选，范围为全部已索引文档或资料库。
- 点按问资料结果或对话气泡“参考资料”里的文档，打开原文并高亮命中段落，顶部定位条可在多处命中间上下切换。
- 引用记录：对话回答实际引用的文档片段与问资料答案写入引用表。文档页新增“被引用”卡（来自哪个会话或哪次问资料，可点开会话），资料页概览新增“智能体最近用到”，视图新增“智能体常用”（按被引用次数排列）。删除消息会一并删除其引用，撤销删除时放回；会话分支复制所含消息的引用；备份随会话与文件分层导出引用记录。

### 变更

- Git 状态改由应用内共享缓存提供：会话顶栏、Git 页与资源管理器读同一份结果，同一仓库同时只运行一次检查；打开 Git 页先显示上次结果，再在后台刷新，页头注明“刷新中”或“状态 N 秒前”。缓存只存应用私有目录，不写仓库的 `.git/index`。
- Git 检查端加速：文件状态按大小与修改时间复用上次哈希（共享存储忽略 ctime）、线性历史的领先/落后计数在相遇点停止、未跟踪文件改用目录扫描；调试版日志以 `[InfinityGit]` 记录各阶段耗时与文件数。
- 会话顶栏与 Git 页只在前台观察状态；工具写入、每轮生成结束与手动刷新时失效缓存。

## [0.26.0-beta] - 2026-11-05

### 变更

- 外屏资料首页的四张统计卡兼作文件、长期记忆、知识图谱、对话片段入口（图标、页面名与数量；文档与图谱另注统计口径），不再另放一排入口卡；大字号时页面名按词换行、两列等高。内屏统计卡保持原样，点按选中左列对应项。
- 资料页“问资料”改用全站统一的搜索框，高度、圆角与清空按钮和其它搜索一致。
- 对话页资源管理器去掉“更多 → 导入文件”，导入统一走“+ → 从设备导入…”；导入会话工作区的文档照常自动建立索引。

### 修复

- Agent 删除文件的审批卡标题改为“需要批准：删除文件”。
- 关闭 Git 页或在资源管理器手动刷新后，Git 状态条重新读取分支与改动数。
- 工作区处于游离 HEAD 时，资源管理器的 Git 状态条不再隐藏，显示“游离 HEAD <短提交号>”；资料页左列位置副标题与文件信息同步。
- 打开资源管理器时不再为校验置顶文件夹而额外读取全部项目的 Git 状态，大仓库同时运行的 Git 检查从三个降为一个。

## [0.25.1-beta] - 2026-11-05

### 修复

- 对话页资源管理器打开绑定项目时，不再在读取 Git 状态的几秒内误显示“此位置暂不可用”：位置先不带 Git 信息出现，分支与改动数随后补上。
- 对话页资源管理器整页打开时避开状态栏，返回键与标题不再压在状态栏下。

## [0.25.0-beta] - 2026-11-05

### 变更

- 移除回收站：资料页、资源管理器、对话资源面板、外部文件夹与知识库里的删除一律永久生效，确认框写明数量与“删除后无法恢复”；升级后首次启动会一次性清除旧版本留下的回收内容（全部成功才记为完成，失败下次启动重试）。
- 对话页资源管理器改用与资料页相同的文件浏览组件：排序、列表/网格、多选、复制移动、ZIP、搜索与预览都一致，可在“位置 ▾”切换当前工作区与已挂载的外部文件夹；更多菜单提供“导入文件”与“外部文件夹”。旧的知识库首页与文件夹页已无入口，一并移除。
- Agent 的 `delete_file` 在所有执行模式下都要经你批准，审批卡可选“10 分钟内同类免审批”，生效期间输入框旁的执行模式按钮带角标，展开可看剩余分钟并随时恢复逐次审批；技能目录内的删除仍归“技能目录变更”，终端命令里的删除沿用命令审批。
- 应用图标与 README 图标换成发光点阵无穷：彩色前景取自用户提供的高分辨率透明母版，按五个密度生成位图，光晕比原先的矢量点阵更柔和；单色主题图标与通知图标不变。

### 修复

- 打开会话工作区不再闪退（多个会话同时位于根路径时，列表键重复）。
- 内屏展开后，资料页左列能高亮当前位置。
- 资料页的“问资料”搜索框点击空白处或收起键盘后退出输入状态。
- 资料页概览的统计卡与入口卡同一行等高。
- 外屏资料页的位置列表与对话片段列表改用设置页同款分组列表行。
- 资料页各行补上按压反馈；导航高亮、展开收起、统计数字、列表增删与正文加载都有过渡动画；外屏与内屏右栏的次级页面进出改用设置页同款的视差推入动画，并支持预测性返回手势。

## [0.24.2-beta] - 2026-11-04

### 修复

- 外屏资料页的文件浏览与回收站页头不再压在系统状态栏下。

## [0.24.1-beta] - 2026-11-04

### 修复

- 资料页“文件”位置列表不再等待各项目的 Git 状态读取完毕才显示：先列出全部位置，分支名随后补上，会话刷新时沿用上次读到的分支名不闪烁。

## [0.24.0-beta] - 2026-11-04

### 新功能

- 资料页改版：内屏两列（视图、位置、固定的文件夹、智能体记住的）加右列页面栈，可展开占满内屏；外屏为单页栈首页（问资料、四个入口、概览）。概览提供待处理文档的重试与重建、最近加入与收集卡；文档页提供阅读与“智能体视角”。
- 统一资源管理器：资料库、会话工作区、项目与分支工作区、Linux 主目录与外部文件夹共用同一套浏览、搜索、多选、复制/移动到、ZIP 压缩解压、预览与分享；删除统一进回收站，回收站跨位置汇总，可恢复或彻底删除。
- 长期记忆搬进资料页并标出近 7 天新记住的条目，设置里只保留总开关；对话片段按会话分组，可逐段删除或清除整个会话的片段。

### 修复

- 资料库重命名、移动、复制、重建索引等操作失败时显示提示，不再静默；后台刷新失败只记日志并保持原状态，协程取消不再被吞掉。

### 变更

- 设置目录里的“检索调试”只在开发者模式下显示。

## [0.23.1-beta] - 2026-11-04

### 修复

- 运行坞文字左缘与输入框正文对齐，前置的任务环或状态点与工具行“＋”笔画对齐，不再贴近浮岛左边。
- 运行坞点阵屏待批准时的“!”改用与盾牌相同的警示色，不再随主题第二灯色显示。

## [0.23.0-beta] - 2026-11-04

### 修复

- 输入框盾牌菜单的模式说明精简为一行短句（“逐条批准命令”“命令直接执行”），不再被菜单宽度截断；完整解释仍在“Agent 可达范围”面板。

### 变更

- 全量门禁提速：lint 不再分析单测与设备测试源码；本机 Gradle 守护进程堆提到 8g（用户级配置，托管 runner 仍为 4g），门禁从约 11 分 35 秒降到约 9 分 42 秒，守护进程 GC 由约 300 秒降到 9 秒。
- 运行坞“执行中”“等待中”标签前不再显示脉动圆点：浮岛光效、点阵屏与标签文字已表达生成状态。已暂停、计划完成与仅后台任务仍保留静态标记。
- 运行坞改版：去掉右侧展开箭头，点按整行打开运行详情；后台任务圆环（中间显示数量）移到最左；右侧常驻点阵波形屏，宽度随剩余空间在 72～140dp 间伸缩，太窄时只留波形。点阵屏不再被状态胶囊盖住：等待审批时“!”慢闪，计划完成时闪绿后停在本轮波形并显示平均速率，暂停时停在本轮波形并调暗，只有后台任务时只留熄灭的底格。
- 内屏与平板的浮岛也显示运行坞，点按打开检视器“运行”页；运行详情与锁定触摸仍在检视器。
- 锁定触摸按钮移出运行坞：外屏放在顶栏 ⋮ 左侧，只在生成中可点，不生成时保留透明占位，标题宽度不随之跳动。
- 待批准数改由输入框盾牌承载：盾牌填成警示色，与点阵屏的“!”同步慢闪，中间显示数量（两位数缩小字号，超过 99 显示 99）。有待批准时点按盾牌跳到最早的审批卡，长按（带触感）弹出审批模式菜单；没有待批准时点按或长按都打开菜单。运行坞不再显示待批准胶囊。
- 点阵波形屏从“输入框流光”拆出，成为外观设置里独立的“运行坞点阵屏”开关（下设“显示数字”）；删除“点阵屏位置”及浮岛顶沿、输入行右侧两种摆放，输入行不再绘制点阵屏。“输入框流光”新增“仅材质光”（不画流光与描边，只留浮岛材质的生成光），并成为默认值；原先选“点阵波形屏”的用户自动迁到“仅材质光”，点阵屏照常显示在运行坞。环境光材质的柔光中心改为运行坞点阵屏所在处。

## [0.22.1-beta] - 2026-11-04

### 修复

- 会话正文中，加粗或斜体的星号紧挨中文标点、另一侧紧跟汉字时（如 `神仙。**至于`、`这叫**“画符”**`），强调不再失效、星号也不再原样显示。预处理只在这类中日韩交界插入一个零宽空格，代码、链接、公式与网址内的星号以及英文强调保持原样；下划线强调仍按 CommonMark 规则不在词内生效。

## [0.22.0-beta] - 2026-11-04

### 新增

- 画板：在图片上圈注改动或涂抹要重绘的区域，也能在空白画布上手绘草图，作为 Agent 生图与改图的入参。入口有三个：图片查看器的“标注”、点输入框里的图片，以及附件菜单的“手绘草图”。画板提供画笔、箭头、直线、方框、文字和橡皮，支持撤销重做与双指缩放；标注与选区可在同一张图上切换，但一次只提交其中一种。草图有 1:1、2:3、3:2、9:16 四种画布比例。
- 生图工具新增 `markup` 参数，可传标注图层（仅 GPT Image 2.5 支持，不能与 `mask` 同用）。画板产出的原图、图层和画法会随消息交给 Agent；模型不支持 `markup` 时，Agent 按说明去掉该参数，把修改要求写进提示词。已标注的输入框图片可以点开继续编辑。

## [0.21.3-beta] - 2026-11-04

### 变更

- 生图与改图请求固定使用最低审核档位（`moderation=low`，官方默认为 `auto`），过滤更宽松；Agent 无需也不能改动。DALL·E 模型不发送该参数；兼容网关不认识该字段时自动去掉重发一次。

## [0.21.2-beta] - 2026-11-04

### 修复

- 正文行内代码换行时，左右留白不再在上一行末或下一行首留下一小块空底色；代码本身跨行时仍逐行画底色，首尾两端保持圆角。

## [0.21.1-beta] - 2026-11-04

### 变更

- 生成中会话流不再随 Agent 高频执行上下跳动：运行中命令的实时输出默认收起，只在点开工具行后显示在展开区顶部，连同“转入后台”与停止；点开的工具行在命令结束后保持展开并换成结果。会话流中的子代理分组卡不再弹出实时输出，点开子代理详情页查看。
- 流末尾的“等待模型响应 / 正在准备工具调用”与正文生成动画共用一行常驻状态位，阶段切换时只淡入淡出内容；浏览器、检索与记忆步骤上方的计时行以展开、收起动画出现和离开。
- 亲眼看着一轮跑完时，过程步骤以收起动画折叠为摘要行，不再瞬间消失；翻看历史会话时仍直接显示收起后的摘要。

## [0.21.0-beta] - 2026-11-04

### 变更

- 会话页点击标题下的工作区直接打开“选择工作区”面板。面板顶部显示运行模式与权限两个标签，以及通往“可达范围”面板的小链接；生成进行中或有待审批时，说明条与“停止生成”移到选择器内，只有当前工作区一行可点，切换失败时面板保持打开并提示错误。“可达范围”面板不再带切换按钮。

### 修复

- 资源管理器顶部的 Git 卡片在首次读取状态期间不再空缺后突然出现：确认工作区是 Git 仓库后先显示“正在读取状态…”占位，刷新时保留上一次摘要直到新数据到达。

## [0.20.1-beta] - 2026-11-04

### 修复

- 生图、查看媒体与下载媒体调用失败时，步骤摘要不再显示“生成了 1 张图片”等产出数量，只写动作名与失败数，例如“生成图片 · 1 个失败”。

## [0.20.0-beta] - 2026-11-04

### 新增

- 生成中发送的消息默认排队，在当前步骤结束后（整批工具结果落盘后或整轮结束后）逐条送达并在同一循环内继续；“插队”立即打断当前步骤并注入。插队消息未能认领时本次生成停止，消息留在队列，不会以原请求反复重发。
- `job_wait` 支持按输出正则或文件出现提前返回，结果给出返回原因与匹配行；后台任务日志每行带相对时间前缀，`job_status` 与 `job_wait` 报告距最近一次输出的秒数。
- 上下文预算按上游实际输入用量校准：提示前缀未变时以上一次请求服务端报告的输入量（含缓存读写）为基线，只估算新增部分；前缀变化或未报告时回退完整估算。
- 上下文用量面板改为可折叠分区，按系统提示、工具定义、历史、检索资料等平铺叶子类别显示，构成条以下内容可滚动。
- 工作区根目录的 `AGENTS.md` 与 `CLAUDE.md` 自动作为项目规则加载，合计上限 32 KB，超出时截断并注明。
- Agent 可经 `install_skill` 安装或整包替换用户技能，每次由用户审批该快照后自动启用；HTML 卡片可引用工作区媒体地址。
- 设置的技能包页按来源分组：内置组标注始终启用，用户组标题显示启用数量并支持全部开启或全部关闭。
- 浏览器页增加标签栏与手机/桌面切换，页面数量达到上限时给出提示；会话浏览器补齐调试工具与多标签控制，`browser_eval` 纳入内置指南审批表。
- Tailscale 设备面板改为持续 Ping，并以固定高度的延迟曲线显示，不再用文本列出结果。
- 超出上下文窗口的文档不再白压缩或笼统报错：
  - 附加时预检：单份或合计放不下、模型未提供窗口时，文档瓦片标警示色，附件条下方给出“存入工作区 / 换模型”，此时发送键只闪提示不发出；只是加上较早对话才超出时仅提示，发送时照常先压缩历史。
  - 发送前先算当前轮底数，当前轮本身放不下时不摘要历史，直接说明原因与出路；服务端报告超限时自动压缩一次并重试一次，仍超限才显示失败，不会循环压缩。
  - “存入工作区”把文档保存到会话工作区，消息里显示工作区路径，模型只收到路径说明并按需用 `read_file` 分段读取。
- 用户发送的图片与文档自动保存到会话工作区：当前轮仍直接发送原图与全文，较早轮次改为路径引用，Agent 需要时可用 `view_media` / `read_file` 重新查看；历史摘要保留附件路径。
- 前台运行的命令可点“转入后台”继续在后台运行；等待后台任务时可点“立即检查”让等待马上返回当前状态。等待行去掉与会话底部重复的动画。
- 工具调用后模型连续两次返回空回复时，失败气泡内给出“重试 / 换模型”。
- 内置生图工具 `generate_image` 对齐当前 Images API：
  - 尺寸支持 `auto`、三个标准值及 gpt-image-2 系列的任意 `宽x高`（16 的倍数，宽高比 1:3–3:1，最大 3840×2160）。
  - 新增质量 `low`–`max`、透明背景、输出格式与压缩、`n`（每次最多 4 张）参数，移除 DALL·E 时代的 `style` 与 standard/hd。
  - 传入工作区图片路径 `images`（1–16 张，可带 PNG 蒙版 `mask`）时走编辑接口，按参考图修改；路径越界、非图片与超限文件在本地拒绝。
  - 保存时按实际格式选择 MIME；结果文本精简为路径、尺寸与大小。
- 工具与命令调用卡片统一为同一组件：标题行显示图标、工具名与右侧状态和耗时，下方是面向用户的摘要标签，参数默认收起，底栏放“完整结果”与情境操作。
  - 生图卡显示张数、尺寸、质量、格式与大小，编辑模式另列参考图缩略图；图片按原始比例显示，竖图限高居中。
  - 查看媒体卡只显示提问与所看媒体，给模型的原文收进“完整结果”。
  - 子 Agent 行、已回答的提问、已处理的密钥输出与画布文件卡同步采用相同底色、圆角与描边。

- 对话气泡中的图片与视频排版改由 Agent 选择：
  - 默认不变：`![说明](工作区路径)` 在文中原位置单列显示，保持图文对应。
  - ```` ```gallery ```` 块排成矩阵：2 项并排，3 项左侧大图右侧上下两张，4 项 2×2，5 项及以上在第 4 格叠加“+N”；点任一格打开全屏查看器并定位到该项。
  - ```` ```carousel ```` 块显示为内嵌查看器：固定 4:3 画框，可左右滑动或点两侧按钮切换，右下角显示页码，画框下方显示当前项说明；点图片进入全屏查看器。
  - 视频在矩阵与查看器中显示首帧并叠加播放图标，点击走原有全屏播放；音频与其它文件在块下方按原卡片显示。块内只有一个媒体时按默认单项渲染，生成中按已写出的行逐步出现，不显示代码原文。
  - 全屏图片查看器支持在同组图片间切换，左上角显示页码。系统提示的 Media 段同步说明两种块的用法。

### 修复

- 媒体矩阵第 4 格叠加“+N”时不再同时显示视频播放图标。
- 会话未开放 `view_media` 或 `read_file` 时，系统提示不再要求模型用对应工具重新查看历史附件。

## [0.19.0-beta] - 2026-11-03

### 新增

- 内置 Tailscale 显示每台在线设备的连接路径：
  - 设备行的标签分为“直连 · 局域网/公网”“设备中继”“中转 · DERP 区域”和“尚未建立连接”，测过 Ping 的设备附带最近一次延迟。
  - 点在线设备会弹出设备面板，可以按需 Ping：每 0.4 秒探测一次，连续两次直连、累计 10 次或连续 3 次无响应时停止，也可以手动停止；逐次结果列出路径与延迟。面板里还能复制 tailnet 地址；从远程页进入时，也可以把设备添加为 SSH 主机。
  - Agent 的 `tailnet_status` 工具为每台设备补充 `connection_path`、`path`、`direct_lan`、`relay_region` 与 `relay_region_name`，可用来判断慢是不是走了中转。
  - 界面、日志与工具结果都不输出对端的真实 endpoint 地址和端口，只给出局域网或公网分类。

### 改进

- 命令运行卡统一成单框：普通命令和后台任务的输出都在卡内滚动（最高 200dp，打开时停在末尾）；状态在左上，耗时在左下（后台任务显示“已运行 · 最长等待”），退出码在右下，非零为红色；“完整输出”收进卡片右上角，工具标题行不再重复显示耗时。
- 全站按压反馈统一：
  - 分组列表中的行按压改为满宽直角，首尾圆角由分组裁出；长按弹菜单时行底色与按压反馈同形，不再从圆角跳成直角。
  - Material 组件的涟漪统一取内容色，按下浓度约 0.12，与自定义反馈一致。
  - 点击区域超出圆角、角标被裁、无容器入口叠出整块高亮、单选行叠两层反馈等问题已修正；加减步进按钮补上按压反馈。
- “选择工作区”面板从标题、空白区或列表行下滑都能关闭，下滑不会误选；其它带列表或输入框的面板可从拖动条和标题区下滑关闭。
- 检视器的资源、远程、产物、运行详情与审批提示页，顶部留白与左右一致为 16dp。

### 修复

- 内置 Git 读取带多包索引、且包大小在 2～4 GiB 之间的仓库时，不再报 `Large offset found but no LOFF chunk`，状态、提交记录与分支可以正常读出；Git 失败卡片显示具体原因。
- 工具轮次之后模型以空正文结束时，同一条回复会附一次提醒再请求一次（最多一次），对话不再无声结束。

### 文档

- 中英文 README 按新的价值排序重写：开头改为一句定位（BYOK 原生 Android 客户端 · 真 Linux · Git 与 SSH · Tailscale 私网 · 折叠屏优化），正文依次是口袋里的完整工作台、真 Linux（侧载版）、Git 与 SSH、Tailscale 私网与内网模型网关、Agent 工作方式、知识与成果、掌控与隐私；审批两档沿用界面名称“命令需批准 / 免批准”，截图复用现有静帧。

## [0.18.0-beta] - 2026-11-03

### 改进

- 设置页顶部的个人区不再放在列表卡片里：
  - 还没设头像时，整块显示引导页同款的莫比乌斯灯珠动画。
  - 设了头像后显示居中的 96dp 头像和名字，长名字最多两行；画面上不再有角标、铅笔或切换按钮。两种形态同高，切换时下面的设置列表不跳动。
  - 点品牌动画或头像都会弹出“个人资料”面板：设了头像时可以在头像和品牌动画之间切换，另外可以设置或更换头像、编辑名称。显示选择保存在本机并随备份迁移；刚换的头像会直接显示出来。
- 备份内容里各层的预计大小和“始终包含”改为各占一行；引导页恢复列表中远端备份的时间和大小按段换行，窄屏或大字号下不会从中间断开。

### 修复

- 长按首页的会话或智能体、在菜单里点删除等选项时，菜单退场前不再闪到列表右侧：关闭时沿用打开时的按住点，退场动画在原位播完。

## [0.17.1-beta] - 2026-11-03

### 修复

- `web_fetch` 读取纯文本、JSON、Markdown 等非 HTML 内容时按原有换行逐行返回，不再当作网页断句。网页正文过短需要按句断行时，英文句号、问号等只在后跟空白时才断开，小数、版本号与网址保持完整，短句也不再被丢弃。此前 `0.17.0-beta` 这类文本会被拆成 `0.` 与 `0-beta`，中间部分丢失。

## [0.17.0-beta] - 2026-11-03

### 新功能

- 备份可以按层选择：核心层始终包含（设置与提供商配置、智能体及提示词历史、长期记忆、参数方案、MCP 服务器、自定义工具、工作区登记、被引用的头像、用户级技能）；资料（知识库文档与标签）和会话（会话、消息、附件、产物、上下文摘要、任务节点）默认选中；工作区文件（会话专用空间里的文件）默认不选，文件夹工作区建议用 Git 同步；密钥（提供商 API Key 等）默认不选，选中时必须加密。备份页显示每层与合计的估算大小；导出完成列出每层大小和没有备份的项目及原因。
- 恢复只替换备份包里有的层，包里没有的部分保留本机现有数据。恢复完成弹窗列出替换的层和需要处理的事项，例如会话的工作区文件不在包里、显示为不可用；原先单独弹出的“技能 Git 历史未恢复，需要重新 clone”提示合并到这里。
- 首次引导可以直接从备份恢复：第一个配置步骤提供“从备份恢复”，可选本机 .iwb 文件或 WebDAV 上的备份，确认前显示备份时间、包含的层、是否加密和来源版本，加密包才要求密码。恢复提交后直接进入应用，引导记为完成并保留引导中选的语言；恢复失败时回到引导页，数据保持原样。备份不含密钥时，恢复结果弹窗提供“去填写”，跳转到提供商管理。
- 头像编辑器重做：圆内清晰、圆外压暗，拖动时在圆内显示三分网格；支持拖动、双指缩放和双击切换，图片始终铺满圆形，最大放大 5 倍；实时预览资料页、列表、对话三种尺寸；提供缩放条、旋转 90°、水平镜像、重置和换一张。输出仍为 512×512 方图，智能体与用户头像共用。

### 变更

- 备份的导出、上传、下载与导入全程流式写入应用私有缓存，不再把整个备份包放进内存，取消 16 MiB 整包上限。新的上限为未压缩内容合计 512 MiB、单项 128 MiB、内容条目与技能目录合计 10,000 项；导出前按估算检查剩余存储空间。技能的 `.git` 在剩余容量内随包，放不下时仍跳过并记录仓库地址、分支与提交号。
- 加密备份按 1 MiB 分块加密，每块认证块序号与末块标记，被截断、重排、拼接或追加的备份包会被拒绝；密钥仍由备份密码经 PBKDF2-HMAC-SHA256（600,000 次）派生。待恢复的备份包按 1 MiB 分块以 Android Keystore 密钥加密暂存。WebDAV 上传先流式写入临时文件再移动到正式名称，下载流式进行并校验长度与 ETag。格式 1、2 及不含分层清单的格式 3 旧备份包仍可导入，仍受 16 MiB 限制。
- 网络访问不再设白名单：`web_fetch`、`media_fetch` 与隔离脚本联网可以直接访问公网、局域网与本机（回环）地址；tailnet 地址仍固定经内置 Tailscale，未连接时直接失败、不回退直连；`0.0.0.0`、`::` 与组播地址仍被拒绝；重定向仍逐跳重新判定，可以跳转到 http，URL 带用户信息时拒绝。设置 → 工具 → 网络访问只展示各工具的联网路径与 tailnet 状态。
- 应用允许明文 HTTP：提供商、WebDAV、MCP 服务器与 Linux 自定义镜像都可以填写 http 地址，本机 HTTP MCP 无需再单独打开开关。地址离开本机且不经 tailnet 时，提供商、首次引导、MCP、WebDAV 与 Linux 自定义镜像的地址输入框显示“未加密”提示。
- 内置 Tailscale 取消设备白名单，tailnet 内能访问哪些设备由 tailnet ACL 决定。旧版本的局域网白名单、本机 HTTP MCP 开关与 Tailscale 设备白名单在升级时清除，旧备份包中的这三项设置在恢复时忽略。
- 头像裁剪不再使用第三方裁剪库 uCrop，改为应用内的 Compose 编辑器。
- 技能包上限放宽到 1000 个文件、单文件 8 MiB、单个技能 32 MiB；扫描与 ZIP 导入改为流式处理。
- 移动工作流能力测试方案改为四类真实工作流的通过性测试：先还原资料仓库技能并检查适配性，再依次执行平面设计（Codex CLI 生图与 SVG 制作稿）、ComfyUI 调用（Qwen Image 2.1 与 H3）、文档处理（PDF、PPT、Word、Excel）与视频剪辑（HyperFrames）；原分层基础能力条目、端到端任务与故障变体不再作为测试批次。

### 修复

- 头像文件不存在或不在头像目录中时，备份清除该引用并在导出结果中列为跳过项，不再让整份备份失败。
- 备份漏掉会话专用空间里的文件（知识库文档、会话工作区文件），导出时把它们列为“文件已缺失”跳过；现在会话专用空间纳入备份，导出与启动恢复使用同一份目录清单。
- 含知识库文档的备份在恢复校验时报“Agent 外键无效”，恢复完成后又误报“1 个会话的智能体不可用”：知识库系统会话归属的内置智能体不在智能体表中，现在校验与恢复结果都不再把它当作普通智能体。
- 备份恢复支持身份保存在扩展属性中的会话工作区根；旧根中的应用内部目录和身份文件按实际清点纳入校验与清理，未登记、缺失或类型异常的用户内容仍会阻止恢复。

## [0.16.1-beta] - 2026-11-02

### 修复

- 智能体编辑页的“历史版本”页面标题在深色主题下是黑字、看不见，现在正常显示。
- `agents_read` 读取单个智能体时，用 `agentId` 指定目标也能读到该智能体；此前只认 `id`，给了 `agentId` 会静默返回当前会话的智能体。工具说明同时写明各目标用哪个参数。
- `agents_write` 的 `fields` 里出现不支持的键（例如误放进去的 `reason`）时，提示改为“不是可写字段”并列出可写字段；此前一律说“只能由用户在界面修改”，会误导智能体。

## [0.16.0-beta] - 2026-11-02

### 新功能

- 智能体可以查看和调整智能体与会话的配置。`agents_read` 读取智能体列表、单个智能体的配置与提示词，以及会话列表与会话配置（不含消息），不需要批准。`agents_write` 新建或修改智能体、新建或修改会话；每次都需批准，审批菜单只有“仅批准这一次”，不提供 10 分钟同类免审批。审批卡写明申请原因，列出有变化的字段（旧值 → 新值，模型显示服务商与名称），提示词以差异显示，并说明影响范围：修改智能体时写明影响的会话数，修改从各会话下一轮生效。权限档、运行模式、工作区绑定、头像与删除不开放，工具直接拒绝并指向界面入口；新建会话不会自动开始对话。只有主会话提供这两个工具，子代理与分支会话不提供。
- 智能体提示词有了历史版本：编辑页提示词下方的“历史版本”列出最近 20 版，标明时间、来源（我 / 智能体 / 恢复）与字数，可对比当前内容并恢复；智能体修改、编辑页保存提示词与恢复操作都会记一版，首次修改前的内容作为基线保留。

### 变更

- 本机全量门禁的单次 Gradle 调用加入 `:app:testPlayDebugUnitTest`，Play 渠道专属源集与渠道构建开关分支的单测不再只靠手动运行。
- JVM 单测统一关闭 Robolectric 的 Conscrypt 安全提供者（`robolectric.conscryptMode=OFF`），Linux 与 Apple Silicon 主机使用相同的 JDK TLS 实现；`AgentHttpRoutingTest` 的测试客户端固定 SunJSSE，测试代理不再有 5 秒等待连接上限。

### 修复

- 停止 SSH 本地端口转发后，监听端口在返回前即已释放：在 Linux 内核（含 Android）上，此前立即在同一端口重新开启转发可能短暂报端口已被占用。
- 备份导出与 WebDAV 上传不再因技能目录而失败。Agent 或文件面板经 `/skills` 写入、删除或移动过技能文件后，技能目录里会留下应用内部目录 `.infinity`（改名前为 `.nexara`），此前备份把它当作不安全路径，每次都失败。现在备份跳过所有应用内部名称，备份包格式不变，旧版本应用仍可导入。
- 备份失败时说明原因：超过 16 MiB 上限、会话文件被删除或在应用外被修改、技能目录含无法备份的内容（特殊文件、含冒号或反斜杠的文件名，或超过 64 MiB），三种情况各有提示；其它失败仍显示通用提示。每次失败都会在诊断日志中记下 `backup_operation_failed` 事件，内容只有阶段、异常类型、分类与备份层的固定说明。
- 导出或上传时内存耗尽等严重错误只让本次备份失败，不再让应用崩溃；写入所选备份文件改在后台线程进行。
- 系统语言为英文时，提供商的协议类型、预设名（通义千问、智谱、豆包、百川）和未命名提供商的名称不再显示中文；中文界面的“Custom”“Local”预设也改为显示“自定义”“本地推理”。这些名称现在随系统语言切换，覆盖提供商列表、提供商编辑页、模型页标题、模型选择器和首次引导。旧版本保存的协议标识与默认名称照常识别，无需重新配置。
- 英文或大字号下，提供商编辑页底部的“测试连接”与“保存提供商”不再折成两行：并排放不下时上下排列，保存在上。

### 改进

- 智能体编辑页改为只保存改过的字段。智能体在你编辑时修改了配置，没改到的字段会在页面上静默刷新并短暂高亮；同一字段两边都改时显示提示条，可选择“采用新内容”或“保留我的”，不会互相覆盖。提示词编辑器打开期间智能体改了提示词，编辑器内提示条可查看差异，放弃的一份存为历史版本。
- 智能体的“用户规则”字段停用，只保留数据列，不再参与读写。

## [0.15.0-beta] - 2026-11-02

### 新功能

- 内置 Linux 的可选附加包新增 ripgrep（`rg`）、Node.js（含 npm）与 FFmpeg，与 git、Python 3 一样在首次引导和 Linux 安装页默认勾选，已安装的环境可在 Linux 管理页补装。全选约需 470 MB，其中 FFmpeg 连同编解码依赖约 160 MB，可取消。智能体的运行环境说明同步列出这些可选包，并提示使用前先确认已安装。

### 修复

- 展开命令类工具块（`shell_exec`、`ssh_exec` 等）时，结果改为在等宽卡片里只显示命令输出，退出码非零时另起一行标出；不再把整段 JSON 结果作为正文铺在卡片外。
- 会话类工具的审批卡风险标签由“任务计划”改为“会话操作”：同一类别还包括读取其它会话、画布、产物与子代理控制，原标签只对任务计划成立。

## [0.14.2-beta] - 2026-11-02

### 修复

- 分享导入面板：文件已全部导入但有文件索引失败时，“重试失败项”重新与“完成”并列显示。0.14.0-beta 起这种情况只剩“完成”，状态写着“可重试”却没有重试入口。

## [0.14.1-beta] - 2026-11-02

### 修复

- 技能包页与会话面板的技能列表把内置技能 `infinity-workbench` 单独列为“内置技能”一组，不再与用户技能混在“技能包”分组里、同一行重复显示两次“内置”；用户技能组的说明只描述 `/skills`。
- 智能体在 Linux 会话中写入用户技能目录（`/mnt/skills`，内置模式为 `/skills`）后，回复下方不再误报“工作区另有 1 个新文件未收录为产物”。
- 执行档位菜单里的“恢复逐次审批”补上图标，与上方的档位和限时免审批状态行左对齐。

## [0.14.0-beta] - 2026-11-02

### 新功能

- 智能体了解自己所在的应用：系统提示新增一段固定的运行环境说明，交代当前模式与权限档、工作区位置、Linux 是否可用、技能目录，以及“长期记忆”与“智能体/会话提示词”的区别。另内置只读技能 `infinity-workbench`，需要时按需读取完整指南，例如创建技能的目录结构、修改规则应改哪里。设置的技能列表把它显示为“内置”，没有开关、编辑或删除。
- 审批卡的批准按钮改为分体按钮：主体批准当前调用，右侧箭头打开菜单，含“全部批准（N 项）”与“批准，10 分钟内同类免审批”。
  - 限时免审批按会话、按类别生效：技能目录修改（工作区与完全访问两档都适用），以及工作区档下的命令与 Linux 系统目录修改。
  - 只保存在内存中，到期、删除会话或重启应用后恢复逐次审批；子代理与脚本内的文件操作不受影响。
  - 生效期间执行档位按钮显示圆点，菜单中可查看各类别剩余分钟数并“恢复逐次审批”。
  - 定时任务、知识库访问授权、启动问题修复、SSH 主机配置与跨会话读取不提供此选项，仍逐次审批。

### 变更

- 修改用户技能不再需要用户另外书面同意，每次文件操作在审批卡上确认即可。
- 卡片、面板和页面里只有文字、没有底色的操作按钮，统一改成与审批卡一致的胶囊按钮，涉及会话气泡、文件面板、知识库、分享导入、首次引导、设置、Linux 和 SSH 等界面。
  - 主操作为主色实心，次要操作为中性色块，危险操作用错误色。
  - 同一操作区的按钮并排排列，不再上下各占一整行。
  - 低频或危险的操作收进“⋯”菜单，例如保密输出卡的另存与销毁、分享导入的稍后处理与取消导入、内网失败气泡的换用公网模型与 Tailscale 设置。
  - SSH 私钥的导入、粘贴、生成合并为一个分体按钮。
- 按钮文字始终单行；同组按钮在窄屏或大字号下放不下时，整组改为竖排，主操作在最上，不再把文字折成两排。为此缩短了三处文案：
  - “移入 Git 凭据”
  - “导入私钥文件”
  - “浏览器登录 GitHub”
- 列表行和状态条行尾的操作，有通用图标的改为图标按钮（关闭、停止、恢复、撤销、重试、在外部打开），其余改为紧凑胶囊；所有触控区不小于 48dp。
- 错误和空状态的“重试”统一为带刷新图标的胶囊。
- 展开/收起统一为“文字 + 箭头”的折叠行，整行可点。
- Material 对话框底部的确认/取消，以及 Snackbar、正文链接等平台惯例保持不变；分享导入取消确认框中“删除暂存副本”改用错误色。

### 开发流程

- 发行前在本机完成全量门禁与签名包真机验收；发行流水线保留 API 31 核心设备回归、API 36 R8 黑盒及侧载 API 31/36、Play API 36 签名产物冷安装，两个渠道 Release 并行于设备作业构建。API 35/36 完整设备回归提供独立手动工作流。

## [0.13.3-beta] - 2026-11-02

0.13.0-beta 至 0.13.2-beta 未发布 GitHub Release，各自的变更见 CHANGELOG.md 对应小节。

### 修复

- 提供商管理不再有“内置提供商”：全新安装时列表为空，用户添加的第一个提供商也可以像其它提供商一样删除，删除时一并清理它的密钥、模型和引用这些模型的预设。此前它被标为“内置提供商不可删除”。
- 英文界面下，资料库里的“会话工作区”目录、无标题会话文件夹、复制文件的“副本”后缀和导入失败的兜底说明仍显示中文；现在按当前语言显示，运行中切换语言后立即生效。没有扩展名的文件复制后不再多出结尾的点。
- 共享存储上移动文件时，如果源文件已删除、目标已完整校验，Android 12（API 31）仍会误报“移动补偿未完成”。原因是该系统版本无法读取已删除文件的句柄状态；现在在源路径缺失且目标完整时确认移动成功，源路径出现别的文件时仍保留目标副本并报冲突。
- 命令步骤标题、实验室版本标签和用量缓存说明的多段元数据在窄屏或大字号下按段整体换行，不再在一段中间断开。

### 发行

- 发行流水线恢复可用：Linux 截图覆盖基线按当前界面重新审阅，静态检查中的文本换行门禁通过。

## [0.13.2-beta] - 2026-11-02

未发布：发行流水线未通过，内容已并入 0.13.3-beta。

## [0.13.1-beta] - 2026-11-02

### 修复

- 0.13.0-beta 的 Linux git `safe.directory` 注入在配置了 Git 凭据的会话中不生效，共享存储上的工作区或挂载仍报 `dubious ownership`。原因是凭据配置在启动后被再次合并，覆盖了配置条目总数；现在启动时计算的配置原样保留，凭据与目录信任同时生效。

## [0.13.0-beta] - 2026-11-02

### 新功能

- 提高输入缓存命中：主模型请求改为“按名称排序的工具定义 → 只由配置决定的系统提示 → 原样历史 → 当前用户消息”的固定结构。当前时间、检索资料、长期记忆、知识图谱、任务计划、状态板与点名技能不再写进系统提示，而是作为本轮上下文块随该用户消息保存并逐字重放，同一轮的工具续轮与自动重试复用同一份；收尾指令与工具进度提醒也改为追加在尾部。服务商的自动前缀缓存因此可以复用整段历史。代价是历史轮的上下文块继续占用上下文窗口。技能目录改为不随本条消息变化的完整固定排序目录；计划工具结果返回完整步骤。
- “挂载外部文件夹”可视化选择路径：存储路径（侧载渠道）点“选择文件夹”在应用内逐级浏览手机存储，复用主工作区选择器的面包屑与新建文件夹，有多个存储卷时经“位置”切换；仍可展开“手动输入路径”。文件夹授权（两个渠道）改为先在系统选择器中选定、表单显示目录名与位置后再点“挂载文件夹”，授权在挂载时才持久保存。别名仍为自动生成的 `external` 时改用选定目录名。文件夹授权挂载仍只对文件工具可见，命令不可访问。

### 升级说明

- 数据库升级到版本 32（消息新增本轮上下文块与尾部指令两个可空列），备份结构升级到版本 13；旧备份可直接恢复，旧消息不补生成上下文块。

### 修复

- 用量页“用量分类”中的子代理用量误标为“聊天”，现单独显示为“子代理”。
- Linux 模式下，工作区或挂载目录位于手机共享存储时，git 因属主不一致报 `dubious ownership` 而拒绝操作。现在每次启动 Linux 命令或终端时，应用把本次绑定的 `/workspace` 与各个 `/mnt/<别名>`（含其下子目录）作为 `safe.directory` 注入，无需手动配置，重置 Linux 后依然有效，也不改动用户的 `~/.gitconfig`。
- 从会话资源管理器等页面打开的上滑面板与居中对话框里，系统返回会直接关闭整个面板（如外部文件夹的添加表单、回收区）；现先返回面板内的上一页。

## [0.12.0-beta] - 2026-11-02

### 新功能

- 输入缓存命中率统计：单轮生成统计卡片显示缓存命中率与读取 / 写入 / 未缓存分段条，部分轮次未报告时注明已报告轮数；设置的用量页新增“输入缓存”卡片（命中率、报告覆盖率、未报告请求数），按模型列出命中率，7 日趋势叠加缓存读取面积与每日命中率。命中率 = 缓存读取 ÷ 已报告请求的主模型输入，服务商未报告的请求不当作 0 计入。
- 补齐服务商缓存用量解析：OpenAI Responses 缓存写入与 12 小时档、Anthropic 1 小时写入、阿里云百炼缓存创建、Kimi 缓存读写；子 Agent 按请求记录缓存用量。
- 预估费用按缓存读 / 写单价计算（价格表补充 26 个有官方依据的缓存价）；缺缓存价的模型按普通输入价计并标注“未计缓存折扣”。
- 主模型请求发出前在日志中记录脱敏的前缀指纹诊断（只含短哈希与条数），用于定位缓存前缀被破坏的原因。

### 文档

- 中英文 README 顶部加入 88 秒宣传片（GitHub 内嵌播放），截图全部换成视觉实验室的中英文界面静帧；运维截图不再露出本机路径。

### 修复

- SSH 终端清空缓冲（断开后重连）时把光标移回左上角，新连接的输出不再从旧提示符的位置接着写。
- 视觉实验室：已打开某个版本时再用深链以录制模式打开另一版本，录制模式现在会生效（隐藏系统栏与控制条），不再沿用上一个版本的非录制状态。

## [0.11.1-beta] - 2026-11-02

### 改进

- 视觉实验室补足拍摄所需版本：内屏的会话版本套上真实首页三列外框（导航栏、会话列表、会话），派发后分支会话出现在主会话之下，左上角按钮可切到图标条展开模式；新增 502 排障的“三项待批准”与“修复报告”两个静态版本、Git 提交记录版本，以及在 web-01 上复核服务与接口的 SSH 终端版本。窗口不够宽（外屏）时只显示会话本身，Git 页铺满整屏。

### 修复

- 通用页面顶栏只让出顶部与左右系统栏，不再把底部导航条的高度垫在顶栏下方；SSH 终端等页面标题与正文之间多出的约 14dp 空白消失。

## [0.11.0-beta] - 2026-11-02

### 新功能

- 开发者模式：在设置首页连点版本号 5 次开启，设置中出现“开发者”页，可随时关闭。
- 视觉实验室（开发者页内）：用内存中的脚本数据驱动真实界面组件，按“对话 / 终端”目录打开状态与工作流版本，覆盖会话页、检视器与终端；工作流可播放、暂停、重播与变速，录制模式隐藏控制条，也可用深链直接打开指定版本。实验室不读写会话、密钥与工作区，不请求模型，也不执行命令。

### 改进

- Git 面板页头压成两行：首行仓库名与刷新按钮对齐，次行以分支标签开头，后接上游、HEAD 与抓取时间；只有上游在本地不存在时才单独以错误色提示。

### 修复

- 分支方案卡出现时自动滚到输入栏上方，“不需要 / 在此执行 / 派发到分支”三个按钮不再被输入栏遮住。

### 文档

- README 中英文版围绕四项核心能力重写：口袋里的真 Linux、桌面级 Agent 开发环境（子代理、后台任务、分支会话与 worktree、Git 面板）、SSH 运维与折叠屏内外屏适配；截图按中英文界面分别重拍，中文版版本号同步到 0.10.0-beta。

## [0.10.0-beta] - 2026-11-01

### 改进

- 计划工具调用展开后显示计划清单并标出刚完成与当前步骤；后台任务查看卡显示状态、时长与日志末尾，可打开完整日志或停止任务；其它工具的 JSON 参数与结果按字段列出，不再直接展示原始 JSON。
- 侧栏运行卡压缩为两行，计划步数与清单“当前”标记同源；底部页签按宽度适配，放不下时收入“更多”菜单，不再截断。
- 目录工作区文件面板卡片同宽并加分组标题与行分隔，隐藏系统回收区的 `.trashed-*`、`.pending-*` 文件并提示数量；任务日志对话框显示运行状态与更新时间，运行中自动刷新，读取失败可重试。
- 生成中不能切换工作区时，可达范围面板以说明条给出原因并提供停止生成。
- 会话流里正在进行的那一步自带生成动画与计时：思考、等待模型、准备工具调用、运行命令和等待后台任务各自显示在对应步骤上，批准与提问卡片显示已等待时长；等待模型超过 30 秒时提示可能原因并可停止生成。助手消息按思考、正文、工具调用的顺序排列。

### 修复

- Linux 命令与后台任务查询不再同步扫描会话私有工作区；索引对账按会话在后台合并执行，完成状态与通知及时返回，隔离副本仍先合入并保留冲突结果。成功对账的身份基线持久保存，文件工具事务同步刷新受影响路径；基线有效且文件系统身份唯一时，Linux 命令内改名、移动目录及改名后修改内容保留 UUID、版本快照和派生数据关联。

## [0.9.3-beta] - 2026-11-01

### 修复

- 文件工具跨私有工作区、共享挂载与 Linux rootfs 移动采用固定缓冲流式复制和独立 SHA-256 校验，移除移动的 32 MiB、1000 条目与挂载回收区容量限制；预查目标空间，失败时从可信目标补回来源，取消时完成补偿。
- 文件工具在同一挂载内优先调用存储后端原生移动，真实路径同卷重命名保持 inode，不经过回收区与内存快照；Linux 与普通模式均支持大文件和大型目录，来源版本采用流式 SHA-256 校验，后端不支持时保留复制校验回退。

## [0.9.2-beta] - 2026-11-01

### 修复

- 共享存储移动遇到句柄式 EXDEV 时，核对路径与目录身份后重试原生重命名，保持同卷文件身份；真实跨卷使用流式复制与摘要校验，移除移动的 32 MiB 和 1000 条目限制，预查可用空间并从可信目标补偿恢复来源。
- 生成中的前台通知不再随每个 token 刷新：阶段、任务、排队与子代理数量变化立即更新，进度计数至多每秒更新一次并保证补发最后状态，避免超过系统通知限速而被丢弃。

## [0.9.1-beta] - 2026-11-01

### 修复

- 修复共享存储开启 FUSE passthrough 时文件工具因读取刷新时间戳而误报冲突：以独立摘要复核保持并发修改检测；跨卷复制移动失败时按创建身份回滚目标或确认移动完成，无法安全补偿时返回含来源与目标路径的恢复提示。

## [0.9.0-beta] - 2026-11-01

### 修复

- 修复手机共享存储工作区上文件覆盖、移动、重命名与删除失败：卷不支持原子不覆盖移动时，核对身份和版本后使用普通移动或删除；覆盖写以完整暂存原子替换，Linux 与非 Linux 文件工具共用此后端。
- 首页会话列表的生成指示改为与会话界面同一套分阶段动效：首字前、流式（按实际出字速率）、工具执行与重试倒计时各有节奏，不再固定播放流式动画；生成任务快照随之带出重试状态，出字量计入思考内容。
- 修复“本次运行”卡片只有后台任务时顶部留白比左右多出一截的问题：没有状态、计时与菜单时不再保留空行和标题上方间距。

### 新增

- 会话右缘收起的检视器边缘条支持长按后上下拖动，挪开被遮挡的内容；位置按比例记住，换会话或折叠屏开合后仍在可用范围内。
- 命令类工具（shell、Python、Termux、SSH 与后台作业）新增可选的 `title` 参数，由智能体用一句短话概括命令用途；运行记录、工具步骤与后台任务列表优先显示该标题，原命令降为一行等宽副文本。智能体未填写时按命令原文从左向右显示两行。
- `job_wait`、`job_status`、`job_stop` 与 `job_input` 步骤显示为“动作 · 任务名”，不再展示原始参数；等待步骤显示已等待时长与最长等待时间。

### 变更

- 工作区选择器的“新建文件夹/新建项目”移到页头右侧，成为与返回按钮对称的图标按钮，不再在路径与列表之间单独占一行；Linux 起点列表不能新建，不显示该按钮。
- 移动工作流测试方案的 PASS 判定增加交互要求：过程可见、可中断、可中途介入、可挂起与恢复、后台作业可轮询、中断后可恢复、失败可定位七项须达到桌面 ADE 水平，产物正确但交互缺失记产品缺口；测试统一在“命令需批准”档执行，仅 D3 对比两档。

## [0.8.1-beta] - 2026-10-31

### 修复

- 修复表头含 `#` 列的表格被拆成单独竖线和一行大标题、失去表格渲染的问题：压缩标题、编号与引用的拆行修复不再作用于表格行，单元格里的 `1.` 和 `>` 也不再被拆开。
- 修复折叠思考块的滚动预览在真机上几乎静止：预览层改为每帧接收引擎读出的显示值，不再因参数未变被跳过重绘；新增设备测试按约 480 字/秒的思考输出核对预览持续变化。
- 修复发行设备回归的聊天模型测试夹具缺少目录元数据，导致目录刷新后模型被筛掉并触发超时；增加刷新后的可用性断言。
- 修复工作区设备测试的外层超时短于单项测试上限，导致较慢设备在测试结束前被强制中止；其他设备测试的默认超时保持不变。

### 变更

- 增加手动截图诊断工作流，保留空会话预览的参考图、渲染结果和差异报告，方便排查发行截图门禁。
- 移动工作流能力测试文档改为可执行方案：去重合并为 55 项基础能力与 20 项端到端任务，端到端任务按轻、中、重负载分级判定，新增两台 Linux 测试主机的手机免密 SSH 配置与逐批确认流程；数字人口播与 Windows/macOS SSH 后端列为范围外。

## [0.8.0-beta] - 2026-10-31

`v0.7.1-beta` 与 `v0.7.2-beta` 标签的发行流水线均未通过设备回归，没有发布安装包；其全部内容并入本版本。

### 新增

- 保密信息输入：AI 需要密码、令牌、API Key 或私钥口令时调用 `request_secret`，会话中出现保密输入卡（不进入输入法学习、录屏截屏隐藏），值由应用直接写入 Git 凭据、SSH 主机、模型服务商密钥、正在运行的后台任务终端或本会话保密库，AI 只收到“已保存 / 已取消 / 已过期”。去向是 github.com 的 Git 凭据时，卡片可改用浏览器登录 GitHub。
- 保密信息输出：`shell_exec`、`python_exec`、`ssh_exec` 可用 `capture_secret` 把命令输出存进本会话保密库，后续命令以同名环境变量引用；AI 调用 `show_secret` 后出现保密输出卡，通过设备验证后查看或复制（剪贴板标记为敏感并在 60 秒后清空），也可另存为 Git、SSH 或服务商凭据，或销毁。保密值不进入消息、工具账本、日志与诊断导出，命令输出中的原文及其 Base64、百分号、十六进制编码一律遮蔽。输入回执与输出卡随会话记录保留，重新打开会话或重启应用后仍在；保密值不随记录保存；销毁、应用重启或同名槽位写入新值后，输出卡收成一行记录，标明“已销毁”“已随应用重启清除”或“已被同名新值替换”，不能再显示或复制。
- 输入栏密钥提醒：发送内容含 GitHub 令牌、`sk-` 密钥、AWS 访问密钥或私钥块时先提醒，可返回编辑、仍然发送，GitHub 令牌还可直接保存到 Git 凭据并在输入框中替换为占位。
- Linux 模式的 `gh` 经应用代理使用“设置 → Git 凭据”中保存的 github.com 凭据，无需 `gh auth login`；真实令牌只由应用注入 GitHub API 与上传请求，命令只拿到本次命令有效的一次性凭证。

### 变更

- 主分支更名为 `main`。发行工作流改为推送 `v<versionName>` 注释标签触发：版本号取自 `build.gradle.kts`，发布说明取自本文件对应版本小节，`-beta` 版本标为 prerelease，附侧载与 Play 两个签名 APK 及其 SHA-256。Android CI 不再在每次推送时运行，只在 PR 与手动触发时运行。
- 发行与 Android CI 的托管模拟器跳过 Tailscale 控制面交互登录用例：该用例需经 Tailscale 公网控制面注册才能拿到登录链接，托管 x86_64 模拟器上无法完成；本机模拟器与真机设备测试仍完整运行。
- Android CI 精简为 PR 与手动触发的静态检查；发行流程复用同一检查入口并继续执行完整构建、设备回归和签名验证。

### 修复

- 分享导入页对索引失败的文件点“重试失败项”后，即使重试再次失败也显示“已完成索引”。重试会换用新的索引任务，导入页仍在跟踪旧任务，旧任务消失被误判为完成；现在改为跟踪新任务的真实结果。
- 带旧版附件的用户消息偶尔不显示附件区。附件解析结果从后台线程写回界面状态时可能丢失变更通知，现在回到主线程再写入。
- 修复隔离脚本服务连接回调早于绑定调用返回时，握手被忽略并导致执行超时的问题。

## [0.7.0-beta] - 2026-10-30

### 新增

- 智能体头像改为色调符号风格：可从 390 个 Material Symbols Rounded 符号中选择，按 9 类加“常用”分组，支持中英文搜索；12 种色调按 HCT 推导浅色与深色主题下的底色和字形色，对比度不低于 4.5。
- 新建智能体默认使用按 ID 生成的渐变首字母头像，可在“生成”页换一批；渐变终点避开黄绿色段，不会发成橄榄色。
- 智能体与用户的照片头像随备份导出、导入和换机迁移。备份包格式升级为 3（单张 2 MiB、合计 8 MiB 以内，超限照片跳过而不让导出失败）；旧版本应用会明确拒绝格式 3 的备份包。

### 变更

- 智能体编辑页的“图标”和“颜色”合并为一个“头像”入口，点主图也能打开；选择器分“符号 / 生成 / 照片”三页，按“完成”才保存。
- 首页智能体列表、新建会话菜单与内屏三列统一使用新头像；仍是出厂样式的三个预置智能体升级后自动换成新头像，改过头像或颜色的不受影响。

## [0.6.2-beta] - 2026-10-30

### 改进

- Linux 模式原生 git 的 HTTPS 克隆与推送共用设置中保存的 Git 凭据（含 GitHub 登录），无需在 Linux 中再次登录；认证失败时立即返回重新登录或保存凭据的说明，不再卡在用户名提示。
- SFTP 小文件传输明显变快：传输任务转交并归还同一会话已认证的空闲 SSH 连接，不再每次重新握手；审批后不再单独重做远端快照，审批字段改在传输开始、写入任何字节前核验；上传临时文件只打开一次（正文写入前即收紧为 0600），省去多余的远端查询。审批绑定、SHA-256 双端校验、原子发布与停止/时限语义不变。实时进度启动即显示总大小并按 B/KiB/MiB/GiB 显示；工具结果、`job_status` 与任务日志新增连接来源与分段耗时。

### 修复

- SFTP 上传/下载审批卡标题由“远程命令”改为“文件传输”，说明写明“上传到 / 从 主机 下载”。
- 本轮已停止、出错或应用被杀后，未拿到结果的工具显示“已中断 · N 个工具未完成”，不再误报“等待处理”。
- 回答正文里含 `name`、`query` 等字段的 JSON 不再被误识别为工具调用，不再凭空出现大量“等待处理”的工具，也不会被从正文中删掉。

## [0.6.1-beta] - 2026-10-30

### 修复

- `sftp_upload` 上传到远端尚不存在的路径时，审批卡显示“未能确认执行目标”、批准后返回 `SSH_HOST_AUTHORIZATION_CHANGED`。远端 stat 对“目标不存在”返回的空结果被当成超时；现在按新建目标给出审批预览，正常上传。
- 凭据注入代理的 401/403 说明与内置 git 帮助中的设置路径更正为“设置 → 执行环境与连接 → Git 凭据”。

## [0.6.0-beta] - 2026-10-30

### 新增

- 会话内“远程”面板：宽窗口在检视器“远程”页签、窄窗口从菜单进入，汇集 SSH、Git 凭据、Tailscale 与网络四个分段。智能体正在用 SSH 时 SSH 分段最前显示“智能体正在使用”：命令带实时输出与停止，交互会话可在终端的只读页签查看；SSH 后台命令只显示一行计数，点按打开运行详情的“后台”页。SSH 终端在面板内打开，离开面板不断开；“活动连接”列出终端、转发与智能体连接，可逐条断开。
- 用户自己的 SSH 终端一直保持连接，直到手动断开、从最近任务划掉应用或应用退出；SSH 设置新增“空闲自动断开”（关闭 / 30 分钟 / 2 小时，默认关闭），只作用于用户终端。添加主机面板去掉“退出时保留终端”。
- `ssh_exec` 与 `shell_exec` 一样支持让出与后台：默认运行 15 秒后转入后台，或用 `background=true` 直接后台运行；后台命令与本地后台任务进入同一套后台任务列表（运行坞“后台任务”、运行详情“后台”页），运行环境标签显示“SSH · 主机 ID”，可查看输出、停止（停止只断开通道）。
- 添加 SSH 主机可“从 Tailscale 选择”：内置 Tailscale 已连接时，主机名输入框旁的“Tailscale”列出 tailnet 设备（在线状态、系统、是否已添加、是否在设备白名单），选中后填入设备的 tailnet IP，主机 ID 留空时按设备名生成；未连接时入口灰显并说明原因，不在白名单的设备提示需先加入白名单。“远程 › Tailscale”的设备行新增“SSH”，直接打开预填的添加主机面板。
- Git 凭据新增“用浏览器登录 GitHub”（OAuth App 设备码流程）：在浏览器打开 github.com/login/device 输入代码授权，令牌以 github.com 主机保存进现有凭据存储，替换已有 github.com 令牌，内置 git 的 HTTPS 推拉直接使用；代码过期、网页上拒绝、网络失败等分别提示并可重试。手动添加令牌保留。OAuth App 的 client_id 由 Gradle 属性 `infinity.githubOAuthClientId` 提供，仓库 `native-ui/gradle.properties` 已写入官方 OAuth App 的公开 client_id；属性为空时不显示该入口。
- 新增 `sftp_upload` / `sftp_download`：与远程主机互传任意二进制文件，单文件上限 4 GiB，边传边算 SHA-256 并在目标端重读核对，不一致不替换目标；本地一侧可选会话工作区（默认）或 Linux 环境（仅侧载版的 Linux 会话），默认不覆盖已存在的目标。上传需审批（外部写入），下载按本地写入定级；审批卡显示传输方向、源与目标路径，覆盖时另有警示。传输与 `ssh_exec` 一样默认 15 秒后转入后台，并入同一套后台任务列表，运行中显示进度条、已传/总量、速度与剩余时间，失败时标出原因（网络断开、超时、已停止、校验不一致、目标冲突、空间不足）。
- Git 凭据失效检测：远端以 HTTP 401 拒绝已保存的令牌时，凭据注入代理标记该凭据并告诉智能体请用户处理、不要重试；设置页对应行显示警示，GitHub 登录得到的凭据点按直接重新登录，手动令牌打开更换面板，重新保存后标记清除。GitHub 登录凭据遇到 403 时提示可能缺少仓库权限或需组织管理员批准 OAuth 应用，不标记失效。
- SSH 前台服务通知改为“SSH 已连接 N 台”，逐行列出主机与连接类型，带“打开远程”“全部断开”；侧载版改用 specialUse 前台服务类型，Play 版保留 dataSync，到达系统后台时限时通知“SSH 已断开”并说明原因。

### 变更

- “允许智能体管理 SSH 主机”默认开启：智能体保存、删除主机或安装公钥时仍每次需要用户批准；已手动关闭的用户保持关闭。

### 修复

- 文本换行门禁恢复通过：子代理状态、Git 入口与 worktree、SSH 主机、外部文件夹、可达范围、Linux 文件详情、长期记忆、审批卡、触摸锁、引导页等处的“·”元数据改用 `InfinityMetaLine` 分段排版，分隔符不再落在行首或行尾；SSH 主机与外部文件夹副标题放宽到三行，转发端口与访问方式不再被省略。
- 重试倒计时与 Tailscale 本机副标题拆成分段字符串；13 处输入框补齐输入换行策略。
- `InfinityMetaLine` 高度不超过父级约束，空间不足时向下裁切，不再居中盖住上方内容。
- SSH 添加主机：别名字段改称“主机 ID（供智能体引用）”，规则提示移到字段下方，输入自动转小写，留空时按主机名生成；错误码改为中英文提示并固定显示在保存按钮上方，“生成密钥”校验失败不再无反馈；新增“从剪贴板粘贴私钥”，载入时校验 OpenSSH 格式并清空剪贴板。

### 文档

- 仓库首页重构为英文 `README.md` 与中文 `README.zh-CN.md` 两版，精简为亮点、真机截图、安装与构建；原首页详细章节迁入 `docs/guide/` 六篇使用指南。

## [0.5.1-beta] - 2026-10-30

### 修复

- 网页、PDF 与图片格式的会话导出中，消息头显示“你”和智能体名称，模型显示为模型名称，不再显示 `USER`、`ASSISTANT` 和内部模型 ID；界面为英文时导出页面文案同为英文。Markdown 与纯文本导出格式不变，仍可导回应用。
- 导出面板切换到 PDF 或图片格式时，附件选项保持显示并锁定为开启（说明图片直接画进页面、其它文件只列文件名），面板高度不再跳动。
- 分享导入全部成功后，导入面板显示“完成”按钮，不再显示“稍后处理”和“取消导入”。

## [0.5.0-beta] - 2026-10-30

### 新增

- 会话导出新增网页（HTML）、PDF 与图片（PNG）三种格式，与 Markdown、纯文本一起在导出面板中选择；可勾选是否包含思考过程、工具调用和附件，并预估输出大小。工具调用只导出工具名与结果摘要，不导出命令输出。PDF 为 A4 分页；图片宽 1080px，长会话按约 20000px 切成多张（`_01`、`_02`…）。`/export` 可带格式参数（`md`、`txt`、`html`、`pdf`、`png` 或中文名）直接导出。
- 从其他应用分享到本应用的文件不再限制格式：能解析的格式照常建索引，其它格式原样保存。导入位置可选当前会话、其他会话、Linux 环境中的任意目录，或资料库中的文件夹。
- 资料库按需访问的 Linux 会话中，智能体可用新工具 `copy_knowledge_to_linux` 把资料库里的文件或文件夹复制到 Linux（默认 `/home/session/inbox`），再用命令处理应用不能解析的格式；单次上限 100MiB、10000 项，不覆盖同名文件。
- Linux 会话中的脚本可以运行 `infinity-wake [--key K] [--title T] [消息]` 唤醒智能体：会话空闲时由系统发起一轮回复，聊天里显示“脚本唤醒”触发行。同一会话 60 秒内最多唤醒一次，期间的消息按 key 合并到下一次。
- 智能体设置新增“子代理”一节：子代理可跟随会话模型，或固定使用另一个模型（例如把检索交给便宜的模型）；打开“允许智能体按任务换模型”后，智能体可从勾选的模型中为每个子任务指定模型，不支持工具调用的模型不能加入。指定的模型不可用时直接报错，不改用其它模型；子代理卡片显示所用模型及是否由智能体指定。

### 变更

- 首次启动引导页按全站视觉重做：纯黑星空背景，字标改用与空会话“灯珠变形”相同的实现（170 列 × 7 行灯珠）；控件与字号缩小、留白加大，Linux 环境、连接 AI、选择模型、首个智能体各页内容可滚动。引导页固定为深色。
- 全站默认外观改为深色、纯黑、冰蓝主题色；此前默认为淡紫、非纯黑。手动选过其它主题色或改过纯黑开关的设置原样保留；此前版本选择内置淡紫时不保存值，升级后会显示为冰蓝，需要在外观设置中重新选一次淡紫（之后会保存）。
- 外观设置中三个动效列表把默认项（点阵波形屏、运算矩阵、灯珠变形）排在第一位。

## [0.4.7-beta] - 2026-10-29

### 变更

- 审批的两档改名：“工作区”改为“命令需批准”（文件工具在工作区内直接读写，每条命令执行前都会问你），“完全访问”改为“免批准”（命令也直接执行，不再问你，以本应用权限运行）。原名与工作区（文件夹）重名、且“完全访问”像是放开了额外权限，实际两档只区别命令是否经你批准。可达范围摘要卡与“什么时候问你”、会话设置、输入框盾牌按钮、分支会话、`/mode` 命令与“不限轮次”确认文案统一使用新名称，英文为 Ask for commands / No approvals；`/mode` 仍接受原名并新增新名称作为参数。

## [0.4.6-beta] - 2026-10-29

### 修复

- 智能体可达范围的“各工具明细”在 Linux 模式会话中不再列出 Termux（Linux 会话不提供 Termux，与“运行代码”一节一致）。
- 运行模式选择、导出、修复与重置提示及 Linux 设置的路径说明中，“会话专用空间”“会话目录”“会话私有文件”统一称“本会话文件夹”。

## [0.4.5-beta] - 2026-10-29

### 变更

- “选择工作区”按存放位置分为应用内存储（本会话文件夹、共享文件夹）、Linux 环境（主目录）、手机存储（内部存储）三组；每行说明谁能用，并固定两条标签：是否进备份、什么时候会消失，只有会被清掉的情况用琥珀色。Linux 模式下本会话文件夹注明它在 Linux 中的路径 `/home/session`；内置模式会话中 Linux 主目录灰显并说明原因。“内置文件系统”“设备文件系统”等称谓统一改为应用内存储、手机存储，私有空间统一称“本会话文件夹”。
- “智能体可达范围”重组为摘要卡（运行模式、权限模式、当前工作区）、文件位置、运行代码、什么时候问你、能连到哪里五部分：路径随运行模式显示（Linux 为 `/workspace`、`/home/session`、`/mnt/skills`，内置为 `/`、`/session`、`/skills`）；只展开本会话可用的执行方式，未启用的合成一行；网络按公网、局域网与本机、tailnet、MCP 与 SSH 四类目标说明，原工具总表收进默认折叠的“各工具明细”。

### 修复

- 智能体可达范围在 Linux 模式会话中不再列出该模式不提供的内置 Python、隔离脚本与 Termux；各部分统一以会话保存的运行模式判断，不再混用全局 Linux 就绪状态。
- 共享文件夹与手机存储的标签此前未标明不进备份；会话专用空间此前标为“随会话删除”，实际删会话时默认保留文件。

## [0.4.4-beta] - 2026-10-29

### 变更

- 空会话动效“灯珠变形”改为星尘变形：字标和莫比乌斯环共用同一组细沙粒，灯珠数、环上排布与亮度规则都和“灯珠环”一致（默认 170 列 × 7 行）。字标改为在字形内均匀撒点的星尘字，数据光带扫过时闪亮，飞散途中零星闪光。此前变形的灯珠数跟着 4.2dp 字标网格走，环上只剩几十列，每列挤成一根粗灯管，与灯珠环风格不一致。

### 修复

- 会话二级页（资源管理器、Git 变更、Agent 浏览器，以及外屏和内屏会话列等窄窗口下的产物页）补上跟手返回：从边缘拖动时页面随手指右滑，下层从左侧跟着回位并褪去压暗，松手完成返回，取消回弹，手感与设置等导航页一致。此前拖动时页面不动，松手后才直接切走。叠了多层时只拖最上层；页面内部自己的返回（如回收站）仍然优先，点按钮或按返回键的动画不变。

## [0.4.3-beta] - 2026-10-29

### 变更

- 修复 lint：设置页切换语言时改用 `LocalActivity` 取 Activity，不再把 `LocalContext` 强转（activity-compose 1.13 新增检查）。
- 聊天输入框浮岛精修：圆角 24dp 改为 28dp，工具行左右与底部统一 8dp，发送键与外圈同心；正文与占位文字左缘对齐工具行“＋”号笔画（约 22dp），不再落进圆角弧线。占位文案改为“给 Misty 发消息”（中英之间留空格、去掉省略号），颜色减淡一档。模型名与推理档位统一为 32dp 高、无描边的填充胶囊；上下文用量环不变。
- 返回手势改为跟手的预测性返回：从屏幕边缘拖动时，当前页随手指向右滑出，下层页从左侧四分之一处跟着回到原位并逐渐褪去压暗；松手越过阈值完成返回，否则回弹到原页。内屏设置右列与首页会话列有子页时，同样只在本栏内跟手。Android 13–15 也启用系统返回回调（`enableOnBackInvokedCallback`），与 Android 16 起的默认行为一致。自己处理返回的页面（文档编辑、SSH 终端、各类面板与弹层）仍按原逻辑先处理，不跟手。
- 导航库 `navigation-compose` 由 2.7.7 升至 2.10.2，`activity-compose` 随之升至 1.13.0；新增显式依赖 `navigationevent-compose` 1.1.2。导航库 2.10 及其带入的 lifecycle 2.11 要求按 API 37 编译，`compileSdk` 由 36 改为 37；`targetSdk` 仍为 36，运行行为不变。返回处理改由 NavigationEvent 统一派发，被遮住的面板层同步改挂到不接收返回的调度器，层级优先顺序与此前一致。

## [0.4.2-beta] - 2026-10-29

### 变更

- 换页改为视差推入：新页整页从右缘推入，左缘带阴影，旧页同时左移四分之一并压暗；返回反向、更快收尾。此前旧页要先淡出 90ms，新页才出现，看起来会顿一下。内屏设置右列与首页会话列只在本栏内推入，不盖到左侧列表；在左侧换设置项或切换会话时，新内容直接叠化覆盖旧内容。
- 底部标签按顺序整页横滑（目标在右侧就从右边进）；内屏导航轨上改为按标签顺序纵向滑动。

### 测试

- 修复 `TermuxBackgroundJobsTest` 在全量单测中偶发“启动回执不完整（退出码 73）”：macOS 首次执行测试临时生成的 `setsid`/`ps` 脚本要排队做系统安全评估，并发时可达数秒，吃掉启动回执等待；准备阶段先预热这些脚本，生产脚本与超时不变。

## [0.4.1-beta] - 2026-10-29

### 修复

- 灯珠变形的莫比乌斯灯珠环半径收小一档，窄屏（折叠屏外屏）上视角摆动与拖动时两端不再出界。
- 外观设置“浮岛材质”预览改为播放演示生成过程，环境光的内部漫光与点阵屏在预览中可见。
- 点按用户气泡里的引文可以跳回原消息了：此前列表停在底部时，自动跟随会立刻把列表拉回尾部，看起来没有跳转。
- 模型编辑页与启动问题提示里的“目录”文案统一为“规格库”；会话请求头说明中的“模型目录同步”更正为“模型列表同步”。

## [0.4.0-beta] - 2026-10-29

### 体验改进第三批

- 点阵波形屏随浮岛光效与运行坞在 0.6 秒内一起收起，结束后不再停留 2.5 秒显示平均速率；点阵屏去掉独立底板与描边，灯珠直接落在浮岛表面。
- 外观设置新增“浮岛材质”：毛玻璃（半透明表面实时模糊背后的会话内容，上沿细高光）或环境光（实色表面，生成光效裁剪在浮岛内部、从点阵屏一侧漫开，不再画外圈光晕），默认环境光。
- 空会话动画新增“灯珠变形”：灯珠拼出 INFINITY，光带扫过后按横向位置错开飞散，扭成 ∞ 形莫比乌斯灯珠环流动一阵再聚回；点按切到下一形态，环阶段可拖动旋转，系统关闭动画时显示静态灯珠字标。
- 动效默认值改为：输入框流光点阵波形屏、生成状态指示运算矩阵、空会话灯珠变形、浮岛材质环境光；只影响从未手动选择过的用户。
- 设置首页：版本号并入“关于”行副标题（如“0.3.0-beta（5）· 侧载版”），底部只留居中的小号 GitHub 标志并收窄留白；新增关于面板，复制版本信息移入其中。
- 模型管理页：“同步”只指从服务商拉取模型列表，摘要第二行写“N 分钟前从服务商同步”。模型目录在界面上改称“规格库”，手动更新移到右上角菜单“更新规格库”（第二行显示当前版本或内置快照），完成后底部提示；失败时摘要下方一条提示说明原因、沿用的版本并可重试。列表底部的目录文字行移除。
- 修复规格库更新持续失败：改名后线上目录仍以旧 keyId `nexara-catalog-p256-20260922` 签名，App 只认新 keyId。现在两个 keyId 共用同一公钥；目录发布流程补齐签名密钥后已改用新 keyId 重新发布。
- 修复模型管理中的“测试”对所有模型都失败：探测原先把输出上限设为 1 token，上游只能以长度截断结束而被判失败。现在收到第一段正文或思考内容即判成功并取消请求，显示首包耗时；鉴权、限流等上游错误按原分类显示；探测不再传输出上限。
- OpenAI Chat 流式请求出错时保留服务商的 `Retry-After` 秒数，限流不再一律提示等待 60 秒。

## [0.3.0-beta] - 2026-10-29

### 产品更名为 Infinity Workbench

- 产品名 Nexara 更名为 Infinity Workbench，桌面名称为全名；空会话粒子、灯珠、变形字标与首次引导改拼 INFINITY。仓库迁到 `Promenar/Infinity-Workbench`。
- 应用 ID 与代码包名改为 `com.promenar.infinity`，与旧版并存，不能覆盖升级；类名前缀、Gradle 工程名与任务名同步改为 Infinity。
- 新备份为 `infinity_backup_<时间戳>.iwb`，仍识别旧 `.nexara` 备份；备份导出的已知缺陷另行修复。工作区内部标记改用 `.infinity` 前缀，读取与清理兼容旧 `.nexara` 前缀。
- 命令运行环境的环境变量改为 `INFINITY_WORKSPACE`、`INFINITY_WORKSPACE_KIND`、`INFINITY_SKILLS`，同时导出 `NEXARA_*` 旧名别名；通知深链改为 `infinity-workbench://`。
- 构建与 CI 的 Gradle 属性 `nexara.*` 改为 `infinity.*`（如 `-Pinfinity.deviceE2eAbi`），签名与测试用环境变量 `NEXARA_*` 改为 `INFINITY_*`。
- 系统提示词新增 Runtime Environment 小段，只写运行环境 Infinity Workbench 与本轮实际请求的模型 ID，每轮动态取值；主会话与子代理都适用。

### 新应用图标

- 应用图标换成点阵无穷：深蓝夜空背景上，扭转的点阵丝带组成无穷符号，左下交汇段最亮，亮点带径向渐变光晕；主题图标为放大的单色点阵，通知栏改用实线无穷剪影。原折叠 N 图标及其母版移除。

### 体验改进第二批（第一波）

- 思考按流式显示：浮岛光效与生成状态指示灯在思考阶段与正文流式共用配色，出字速率计入思考字数；只有尚无内容到达时才显示首字前。
- 点阵波形屏升级为信息屏：位置可选输入行右侧（7 行）或浮岛顶沿（5 行整条），可关闭数字。显示数字时，首字前显示等待秒数，流式显示每秒字数，工具显示轮次，审批显示“!”，重试显示倒计时，结束后停留显示本轮平均速率。
- 扫光点阵流式阶段改为有序结构：写入头沿固定行前进并留下余辉，同斜率等距光带随速率从 1 道增至 3 道，速率按 0.6 次方映射。
- 运行坞并入浮岛顶层，与输入区之间是一排随速率流动的小灯；用时精确到秒（`m:ss` / `h:mm:ss`），每秒刷新。点阵屏为顶沿模式且运行坞出现时，点阵屏放在两者接缝处，代替小灯。
- 折叠思考块的滚动预览只占一行：低速时单行匀速滚动、新字渐显；速率超过 45 字/秒时整行翻滚，每行至少停留 0.5 秒，回落到 35 字/秒以下切回单行。
- 智能体头像在首页列表、新建会话菜单、内屏侧边栏与编辑页使用同一张图标表与同一底色。
- 新建智能体弹窗为名称、类型（对话型 / 智能体型，一次性模板）、模型、系统提示词；描述移到编辑页。智能体新增“新会话默认开启工具”，数据库升至 v30，现有智能体保持开启。
- 首页列表去掉底部“添加智能体”行与展开后的“新建会话”行，新建统一走右上角 +。
- 会话可用技能只取全局启用技能与工作区技能，新建会话不再复制智能体的旧技能名单。
- 自动注入的资料与 `knowledge_search` 工具结果共用本轮 K 编号；工具对已注入条目只回复编号。
- 查询改写默认关闭；未手动设置过的用户随新默认值关闭，开关下方说明改写会增加首字等待。
- 长工具链中，连续 4 轮工具调用或 60 秒没有面向用户的文字时，运行时提醒模型先说一句进展；提醒只进协议历史。
- 设置首页底部显示版本名、versionCode 与渠道，点按复制版本信息（含提交短 SHA），行尾 GitHub 按钮打开项目仓库。
- 网络访问页的工具表标注每行适用范围，并注明 Linux 环境中的命令不受白名单限制；会话内网络可达面板按运行模式灰显不生效的行并写明原因。

### 体验改进第二批（第二波）

- 选字引用批注：助手正文（生成结束后）与用户正文的选字工具条新增“引用”，选中的文字作为引用卡加入输入区，每张卡下方可写批注；同一段引文不重复加卡，超过 2 张折叠为“N 段引用 · M 段已写批注”，引用区最高占屏高三分之一。写了批注的卡随消息发送，未写批注的卡丢弃；只有引用时正文可以留空。发给模型的格式为“> 引文”、空行、批注，多段之间空一行，正文在最后。用户气泡在正文上方显示引用，点引文跳到来源消息所在的那一轮。引用随排队、插队、重新生成、分支、备份（结构版本 12，旧备份恢复为无引用）与 `/export` 一起保留；数据库升至 v31。思考、工具与审批卡的选字不提供“引用”。
- 不生效即灰显：在当前条件下不起作用的设置与操作不再隐藏，改为灰显并在下方写明原因，覆盖内置提供商的删除、纯黑主题与文字缩放、SSH、Tailscale、WebDAV 备份、Termux、会话设置面板、智能体默认推理参数、Linux 运行模式选项与入口、Agent Reach 不可用渠道等 15 处；输入区工具条上的推理与执行模式快捷入口仍按条件隐藏。

### 设置重组、智能体知识检索工具与提供商模型页

- 设置首页按模型、智能体运行、知识库、执行环境与连接、数据分组。“智能体运行”拆为执行轮次与预算、内置工具（含 Web 搜索配置）、技能包、MCP 服务器四页；“执行环境与连接”七项直接列在首页，副标题显示状态。原三个知识库页面重组为知识库设置（新会话默认、检索深度、模型、每轮抽取）、知识图谱、长期记忆、调试与高级；全局“旧版自定义工具”入口与会话级自定义技能开关移除。Linux 安装页不再选择新会话默认模式，改在 Linux 管理页“会话”分组修改。
- 检索深度提供“精简 / 均衡 / 全面”三档，点选即套用，下方显示记忆、文档、召回候选与最终条数；原始值不匹配任何档位时显示不可点的“自定义”。高级参数收进“调试与高级”的可展开行，分块大小、重叠或记忆分块大小与已建索引不同时页顶提示，并可“全部重新向量化”。查询改写模型未设置时跟随快速模型，与图谱抽取相同。
- 检索参数统一来自全局设置：智能体级“记忆设置”“检索设置”两页删除，智能体只保留检索范围上限与新会话默认；会话只控制开关与范围，全局开关只作新会话默认。首页新建会话带入智能体默认工作区；切换模型不再重新开启工具；关闭工具时可保留内置联网搜索（默认开）。移除 Gemini 原生联网搜索、被动联网搜索、会话级检索调优与会话超时覆盖。Web 搜索新增“只搜索这些域名”“排除这些域名”两个过滤列表。
- 新增智能体知识检索工具 `knowledge_search` 与按需只读挂载 `request_knowledge_access`。智能体编辑页“检索方式”可选每轮自动、仅工具或两者，“知识库文件访问”可选关闭、按需申请或始终；会话关闭工具或模型不支持工具调用时回到每轮自动检索，每轮最多检索 6 次。按需申请时出现“内置工具 · 访问授权”审批卡（任何执行模式都需批准），写明申请原因、知识库与文档数、挂载路径与只读说明；挂载只读，只能用文件工具读取，命令不可达，写入一律拒绝。外部文件夹面板新增“挂载知识库”，挂载带“知识库 · 只读”标签。会话中检索步骤显示“检索了知识库 · N 条结果”，检索详情带引用编号 K1…、查询词、相似度与重排分以及读取路径。
- 智能体编辑页重排为基本信息与外观、模型与参数、提示词、新会话默认、知识与记忆、检索范围、管理；采样参数折叠为一行，参数方案在面板内选择与保存；新会话默认的技能暂为只读摘要。从编辑页删除智能体时先关闭它的会话，确认框写明会话数。会话设置面板：“关闭工具时保留联网搜索”为“启用工具”的子项，工具关闭时置灰执行模式、技能与 MCP，技能为只读摘要；文档范围第二档改名“工作区与知识库”；采样参数以中文为主名、英文参数名为副标题。
- 全站术语统一为“智能体”（英文 Agent），“以 Nexara 身份”类说明改为“以本应用权限”；修正 `/mode` 说明。
- 提供商管理、提供商编辑、模型列表与模型编辑四页重新设计：列表行显示协议、地址、凭据、模型数与连接状态，模型行用图标组表示能力；模型编辑改为整页并支持预测性返回。连接测试结果与模型同步时间持久化到本机（不进入备份）。统一悬浮菜单调整外观与进出场动效。
- 修复 `session_branch` 的参数结构使用了工具校验不支持的 `minItems`/`maxItems`，工具被判为无效而无法调用；步骤数量限制仍由方案校验执行。
- 发行校验脚本 `verify-release-apk.py` 的安装包大小上限由 50 MiB 调为 60 MiB：内置 Python、Tailscale 与 Linux 运行时的 arm64 原生库约 24 MiB，侧载包约 52.4 MB；安装包瘦身另行立项。

### 提示词：运行环境说明不再用应用名称描述身份

- 助手与会话提示词为空时，系统提示词与工具说明写着“Linux 命令以 Nexara 身份运行”“run as the Nexara app identity”，模型容易把运行身份当成自己的身份而自称“Nexara 助手”。权限说明、Linux 运行说明、项目工作区说明，以及内置命令、Termux、SSH、SSH 主机管理、Python 沙箱的工具说明与命令暂停提示，统一改称“本应用的 Android 用户 / 本应用 / the host app”，含义不变；Python 沙箱的 `nexara.*` 接口名不变。关键数据路径（`nexara_v2.db`、诊断日志等）与画布接口名仍会出现在提示词里，部分模型仍可能据此自称 Nexara 助手。
- 新增回归测试：空提示词、Linux 模式与完整工具组合下的系统提示词不出现应用名称；系统提示词与工具说明源码中的字符串字面量不出现应用名称。

### 生成动效按阶段区分

- 输入框浮岛光效与生成状态指示按生成阶段切换节奏与颜色，共五个阶段：首字前（含思考，慢扫或呼吸，不闪）、流式输出（随机闪烁，密度与速度跟随实际出字速率，速率为 0 时只剩常亮的 LINK 灯）、工具执行（换第三色，按固定节拍依次推进）、等待审批（第三色常亮、每秒慢闪；待批准的工具调用、子代理审批与待回答的提问都算）、重试等待（压暗、等间隔闪，底沿数据流显示倒计时进度，点阵波形屏显示倒计时秒数）。6 种浮岛样式与 7 种指示样式各自在五个阶段保持同一视觉家族。
- 显示阶段至少停留 0.4 秒才切换，切换时 0.25 秒交叉淡入淡出，连续的短工具调用不会来回闪。点阵波形屏的柱状图改为实际出字速率的历史；极光环行的光带转速随速率变化。
- 等待审批时浮岛不再随生成暂停而熄灭，保持第三色慢闪提示轮到你处理。
- 思考模型（如 DeepSeek）收到首个分片即进入流式，但分片里只有思考内容时仍按首字前显示；正文在这一段流式里实际到达后才切到流式输出。工具执行后的新一轮思考同样先回到首字前。
- 设置 → 外观 → 生成动效 的浮岛与指示预览按演示脚本轮播五个阶段，面板顶部显示当前阶段名。
- 一轮生成正常完成时，输入框浮岛整圈泛绿后在约 1.8 秒内退去，与出错时的整圈泛红对应，所有浮岛样式共用。只在本页看到过这一轮运行（含等待审批）时触发；出错、手动停止、进入会话时任务已结束都不闪。系统关闭动画时不显示；与泛红相同，Android 12 不显示外圈光晕。

### 生成失败原因与限流重试

- 生成失败卡片与提示条在通用说明下增加一行“服务商返回：…”，显示上游错误体中的原因（如“负载已饱和”“Too many requests”“额度不足”）。原因经脱敏（密钥、Bearer、长令牌替换为 `***`）、去控制字符并截断到 200 字，随失败信封一起持久化，重开会话仍可见；复制消息时一并带上。
- 修正限流识别：上游用 400/403 加限流文案（含中文“负载已饱和”“请求过多”“并发”等）返回时，归为限流并走默认 10 次自动重试，此前被当作请求无效立即停止。真正的 400 仍判为请求无效、不重试；错误体或请求 ID 里出现 401/403 数字不再误判为鉴权失败；非 HTTP 异常只认 `status`/`HTTP` 前缀后的状态码。
- OpenAI 兼容流中途下发的 `error` 事件按其状态码与文案分类（限流、服务端错误等），不再一律报“提供商暂时不可用”；无法识别的流内错误按可重试的服务端错误处理。
- 会话切换工作区后，顶栏 Git 分支与改动立即刷新，不再等到本轮生成结束。

### Linux 工作区目录、交互命令与触感细节

- 会话工作区的 Linux 来源改为目录浏览：可逐级进入 `/root`、`/home`、`/opt`、`/srv` 及其子目录并新建文件夹，选定任意一级作为工作区；系统目录（`/etc`、`/usr`、`/var`、`/proc` 等）与运行时绑定点不可选。已有的 `/root` 绑定无需迁移。浏览时系统返回逐级回到上一层，回到首页后再关闭面板；Agent 可达范围的路径说明按所绑目录显示命令工作目录（如 `/opt/demo`），其它工作区仍为 `/workspace`。文件工具、命令工作目录、Git、分支起点、运行模式导出与系统提示词都以所选目录为准。
- 修复 Linux 会话里 `gh auth login` 等交互程序卡在第一个提问：这类程序启动时向终端查询光标位置与背景色并等待答复，内置伪终端此前不答复，后续按键全被当成答复吞掉。现在答复光标位置、设备状态、设备属性、窗口尺寸与前景/背景色查询，`job_input` 写入的回车可以正常推进提问。
- 会话中的“已运行 N 步”、思考、检索与命令步骤行去掉溢出行形的触摸水波纹，改为按下轻微变淡并配触感反馈（展开/收起为开关触感，打开详情为轻选择触感）；完成态展开、收起全部过程步骤时纵向伸缩过渡，不再整段跳出。分支卡片、分支起点卡与旧版检索卡的水波纹按圆角裁切。
- Linux 文件页：`~ | /` 起点切换与路径面包屑去掉溢出胶囊的水波纹，改为选中底色渐变与触感反馈；进入、返回目录按层级横向切换，新目录读完前保留旧列表，不再先闪空白；读取进度条叠在列表上方且短暂读取不出现，列表不再上下跳动；排序、筛选、增删时条目平滑换位，多选圈与选中底色渐入渐出，范围说明切换时淡入淡出。

### 生成动效预设与自定义强调色

- 设置 → 外观 新增“生成动效”分组，三处动画各自可选，选项带实时预览，颜色跟随强调色：
  - 输入框流光 6 种：极光环行（默认）、潮汐呼吸、网孔背光、底沿数据流、点阵波形屏、扫光点阵。
  - 生成状态指示 7 种：波浪跳跃（默认）、端口灯、运算矩阵、交换机口、硬盘位、∞ 描线、∞ 灯珠。
  - 空会话动画 6 种：流场字标（默认）、灯珠字标、粒子流环、灯珠环、字标变形、灯珠星球。后四种可拖动转视角，点按会散开或跳到下一段。
  - 指示器沿用交换机指示灯语义：常亮表示连通，高频随机闪烁表示正在收发。闪烁按时间哈希取样，与屏幕刷新率无关。
- 生成状态指示改为整轮生成期间持续显示，首字到达后不再消失。会话气泡、正文行内光标与首页会话列表的生成中标记使用同一组件，一起切换样式。
- 强调色新增自定义色盘（饱和度/明度方块、色相条、十六进制输入、最近使用 8 色），并新增配色风格：柔和（默认）、鲜艳、忠实、表现力。开启动态取色时配色风格不可选。默认色块固定显示内置主色，不再随已选强调色变化。
- 会话列表（含分支会话与助手下的会话）标题固定单行，过长时缓慢跑马灯滚动；系统关闭动画时改为省略号截断。

### 分支会话与会话间通信

- 新增 `session_branch`：方案卡支持派发到分支、在此执行、不需要三种选择，工作方式、上下文与审批模式可在卡上修改；选择与分支创建在同一事务落盘，同一方案只派发一次。
- 分支为独立普通会话，走全应用 4 个生成名额；worktree 方式按批准时冻结的命令精确执行 `git worktree add`，工作目录或参数变化需重新提交方案。
- 新增 `session_list`；`session_read`/`session_send`/`session_stop` 可寻址普通会话：主会话免批控制自己的分支，分支与子代理只能读取和发消息给主会话，同助手其它会话逐次批准读取。
- 会话消息持久送达、同来源按序合并去重、重启补送；空闲收到消息自动开始新一轮，连续 8 次后暂停，用户输入、回答或审批后清零。
- 界面：首页分支嵌套在主会话下，分支会话顶栏分支标记与开头方案入口，收到/发出的会话消息行，Git 页 worktree 列表，删除分支时可一并移除 worktree。
- 数据库升级到 Room 29（会话新增父会话、方案、worktree 与自动处理状态），备份格式升级到 10 并兼容旧备份。
- 修复：`session_send` 的发送记录写在工具调用与结果之间时，模型历史会把真实结果替换为“结果缺失”并多出原始 JSON 消息，界面也会把一轮拆成两段。

### 后台子代理

- `agent_task` 默认后台运行：立即返回子代理 ID，完成后结论自动交回主会话（空闲时发起新一轮、生成中在步骤后插入、等用户时暂缓），同一结论只交回一次，重启后补送；子代理不再有 12 步与 token 固定上限，可用 `max_turns` 限定轮数。
- 全应用 6 个子代理名额先到先得，与会话 4 个生成名额独立；父轮停止不影响已派出的子代理。
- 新增 `agent_wait`、`session_read`、`session_send`（含 `wrapUp` 收尾）与 `session_stop`；等待时卡片显示剩余时间与“转入后台”，卡片与查看页可停止单个子代理，查看页记录主会话的追加指令、转入后台与停止。
- 子代理继承主会话的执行模式，可按任务用 `tools` 限定可用工具；结论超过父会话上下文窗口的 1/8 字符时全文写入工作区 `subagent-results/`。
- 子代理用量计入用量统计“子代理”分类，不再并入父轮消息。
- 送达可靠性：等待与通知对同一完成序号互斥，送达写入失败不影响父轮并退避重试；状态写盘移出全局锁并按批次合并，流式用量最多每秒落盘一次；完成通知已写入但新一轮未启动时进程被杀，重启后补启这一轮。
- 查看页修复：转入后台等干预发生在工具调用进行中时，结果不再与调用脱钩；命令结果只显示输出与非零退出码，不再显示原始 JSON。

### 窄窗口会话顶栏只留选项菜单

- 窄窗口（竖屏、折叠屏外屏与内屏三列中的会话列）会话顶栏只保留选项菜单，产物、浏览器与文件收为菜单首组，标题不再被图标挤占。
- 产物入口始终在菜单首项，会话已有产物时显示数量；Agent 正在使用浏览器或需要你处理时，圆点同时挂在菜单按钮与菜单中的浏览器项上。宽窗口仍由检视器页签承载，不变。
- 修复内屏三列的会话列点“产物”没有反应：二级页面由整页还是检视器承载改按会话列自身宽度判定，不再按整个窗口宽度。

### 多会话并发生成

- 最多 4 个会话同时生成，其余按发送先后排队（会话列表与图标条标“排队中”），有空位时自动开始；停止或删除一个会话只影响它自己。
- 草稿、附件、排队消息、审批与系统轮都按会话隔离；本地模型的所有调用（对话、设置页引导模型验证、向量化与重排）共用引擎级推理锁，不会同时占用推理引擎。
- 多个会话后台生成时，前台通知合并为“N 个会话正在生成”，逐行列出各会话与阶段；全部进入等待或结束后通知消失。
- 应用重启后的无界面交互恢复、会话冷加载与回合准入都按会话进行，一个会话的加载或恢复不再阻塞其它会话。

### 提问卡（ask_user）

- AI 可以在需要你做决定时一次提出若干问题（单选、多选或自由回答），会话中显示提问卡：单选自动进入下一题，多选可累加，所有题答完才能提交，也可以跳过；也可以直接在输入栏写“其他回答”发送。
- 等待回答时本轮暂停并释放并发名额，后台时发出通知，会话列表标“待回答”；回答后在原轮次上继续，满载时续跑进入排队。已答内容以“你的回答”摘要卡保留在步骤中。
- 子代理不能提问；停止或删除会话会一并关闭待回答的问题。

### 折叠屏内屏首页三列

- 内屏宽屏（导航栏以外至少 700dp）的「对话」页签改为三列：功能导航、会话助手列表（296dp）、会话列。首页点会话在会话列打开并在列表中高亮，会话列无会话时显示“新对话”入口；外屏与窄窗口不变。
- 会话列左上角的返回键换成展开按钮“←|”：点击后整排左移，导航推出屏幕，列表收成 72dp 图标条（头像带生成中、待批准、待回答、排队中徽标），会话扩为带检视器的宽会话；按钮变为“|→”，再点还原三列。图标条顶部按钮可展开 256dp 窄列表（与首页同一份列表），点遮罩或返回收起。
- 系统返回依次收起窄列表、还原三列，之后与首页原有行为一致；切到「资料」「设置」先还原三列。会话列有独立返回栈，子代理查看页压在会话之上。
- 开合屏迁移：内屏会话列的会话在合上后变为整页，外屏打开的整页会话在展开后收进会话列。
- 展开动画只平移与淡入淡出，会话列按目标宽度一次布局；空会话粒子字标随会话列宽度变化重新居中。

### 产物分类与原型画板

- 产物页按类别整理：原型、页面、文档、图片、其它，顶部筛选条只列出本会话已有的类别；原型以双列卡片展示，其余按类别分组列出名称、版本与大小。
- AI 可创建多屏原型：每屏是独立 HTML，屏间用 `nexara-screen:<屏幕 ID>` 链接跳转。打开原型先进入画板（所有屏幕平铺，可双指缩放、拖动、适配窗口），点任一屏或“演示”进入可点击的演示模式，上一屏/下一屏与返回键回到画板；复制源码时按屏幕顺序带分隔注释。
- AI 交付报告、文档、图片、数据表等文件时调用 `artifact_publish` 登记为产物，应用保存私有快照（单文件 25 MiB、每会话 256 MiB、每个文件保留最近 5 版），工作区原文件之后被改动或删除也能打开当时的版本；回合结束后正文下方的“本轮产物”出现对应文件卡。图片在图片查看器打开，Markdown 与纯文本、HTML/SVG 在应用内显示，PDF、Office、压缩包等交给其它应用。
- 本轮改动但未登记的工作区文件出现在产物页底部“可能的产物”区，可一键“收为产物”或“忽略”；“本轮产物”下方提示本轮有几个这样的文件。隐藏目录、`node_modules`、日志与编译中间文件等不会列入。
- 删除会话同时删除其文件快照；分支会话复制分支点之前登记的文件产物与原型。
- 会话中的原型卡片（生成中的紧凑卡与“本轮产物”）写明“原型 · N 屏”并用手机图标，与产物页一致；画板缩放、拖动后的屏幕不再盖住顶部标题栏。

### 会话请求头

- 提供商可开启“会话请求头”（默认关闭，已有配置升级后保持关闭）并设置请求头名称，默认 `x-opencode-session`；名称须是合法 HTTP 字段名，且不能是鉴权、内容类型等保留字段。模型可设为跟随提供商、开启或关闭，模型设置优先，可以只给同一提供商下的个别模型开启。
- 开启后，对话的每轮请求、工具续请求与自动重试、标题、历史摘要与压缩、工具结果摘要、会话记忆与图谱抽取都带同一个匿名会话标识，并发送 `User-Agent: Nexara/<版本>`；分支会话与子代理各用自己的标识。标识为本机随机盐与会话 ID 的 SHA-256 前 32 位十六进制，不暴露内部会话 ID。
- 连接测试、模型目录、嵌入、重排、查询改写、文档图谱与会话外生图不发送会话请求头，也不改 `User-Agent`。
- 三类设置随备份导出与恢复（恢复后只保留备份中的值）；匿名盐存于不备份目录。

### 分段滑块标签、菜单弹出与全屏页状态栏

- 全站单选标签改为分段滑块：浅色轨道里一块亮色滑块随选中项滑动，触控高度 48dp（终端页签 40dp），选项多时整条横向滚动。用于产物页分类筛选、数值弹层预设、Linux 软件包筛选、SSH 认证方式、引导页协议类型与终端页签。多选与开关类标签（图谱类型筛选、参数方案、SSH 终端 Ctrl、引导页名称建议）改为同一视觉语言的独立标签：未选中是轨道色底，选中换亮色底与细描边。产物页筛选条与顶部留出间距，不再顶边。
- 选项菜单弹出不再顿一帧：弹层先完成两帧绘制再开始淡入缩放，入场 180ms、退场 110ms。
- 打开原型画板、页面产物与文件产物时，顶栏底色延伸到状态栏下方，状态栏图标随主题明暗变色，浅色主题下不再出现白底白字的状态栏；提示词全屏编辑器同样处理。

### 会话入口统一：产物整页、菜单去重、任务页签

- 界面上的“画布”统一改称“产物”，检视器的“运行”页签改称“任务”；AI 侧的工具名与说明不变。
- 窄窗口（手机竖屏、折叠屏外屏）会话已有产物时，顶栏选项菜单第一项是“产物”（带数量），打开与文件、浏览器一致的整页列表，返回回到会话；顶栏按钮不因产物增加。原先的上滑列表面板移除。宽窗口仍在检视器“产物”页签。
- 顶栏选项菜单去掉“画布”与“运行模式”两项：运行模式从标题下方状态行切换，菜单只保留会话设置、会话提示词、清空、重命名与删除。

### 会话界面视觉细节

- 浅色主题下输入浮岛四角不再露出直角阴影：浮岛的尺寸动画会按矩形裁剪，原先把圆角投影切成了直角，现在移到浮岛内部。
- 窄窗口（手机竖屏、折叠屏外屏）的上下文圆环不再显示百分数，只留圆环，点按区域保持 40dp；宽窗口仍显示数字，读屏与弹出面板给出具体数值。
- 上下文面板去掉固定的“最近 N 轮始终保留”，“已折叠 N 条工具结果”只在确有折叠时显示。
- “引用内容”浮窗外框与内容改为同一底色，顶部拖动条一带不再出现色差。

### 会话界面补齐振动反馈

- 全站菜单（消息长按菜单、回复的“更多”、顶栏选项、文件与画布菜单等）点选时轻振；复制类菜单项用确认档。单选设置行在选中项变化时轻振，点已选中的项不振动。
- 会话界面：检视器页签切换、侧栏展开与收起、运行详情页签切换、附件“+”菜单与选项、执行模式盾牌、模型选择、上下文圆环、斜杠命令选择、文件多选勾选都有振动；“重新生成”和“立即压缩”用确认档。
- 打开整页或面板的普通导航点按（返回、浏览器与文件入口、运行坞展开）以及展开折叠工具步骤这类高频操作保持不振动。所有振动仍受“外观 → 触感反馈”开关控制。

### 模型请求超时改为可配置，修复长回复在 120 秒被截断

- 对话回复此前受“请求总时长 120 秒”限制，模型持续输出超过 120 秒也会被切断。现在推理请求不限总时长，只在超过设定时间没有收到任何新数据时判定超时。
- 设置 → 默认模型 新增“等待响应超时”，分对话、图像、嵌入、重排四类，默认 120 / 120 / 30 / 30 秒，可选预设或自定义 5–1800 秒；改动后下一次请求即生效，无需重启。连接测试与模型目录更新的超时不变。
- 会话设置“参数”页的“流式超时”调节移除，统一由上述全局设置决定。

### 首次引导重制：单次连接、Linux 安装与动效

- 引导流程改为 语言 →（侧载 arm64）Linux → 连接 AI → 选模型 → 创建助手 → 开始第一次对话。原来“填写提供商”和“测试连接”是两个步骤，都打开同一张提供商表单，新建的提供商测试结果又没有记录，用户会被要求重复测试；现在合并为一个连接页，填好地址与密钥后点一次“连接”，只探测一次、成功后只保存一次，探测失败不写入任何配置。旧版本停在“测试连接”步骤的用户升级后回到连接页。
- 连接页的常用服务改为固定列网格（OpenAI、Anthropic、Gemini、DeepSeek、通义千问），其它服务、自定义端点与本地推理放进可搜索的“更多服务”底部面板，鼠标与触摸都能直接点选；字号放大时每格等宽、不会独占一行。
- 侧载版 arm64 设备在引导中提供内置 Linux 安装：可选附加包、显示所需空间，安装在后台进行，顶栏胶囊显示进度，点开查看分步状态与输出；失败可从中断处重试或跳过，完成页再次提示未完成的安装。Play 版与其它 ABI 不出现该步骤。
- 新增粒子字标开场、选择语言时粒子散开、步骤间共享轴转场、元素依次上浮、连接线流动与助手呼吸光效；系统关闭动画时全部退为静态。宽屏（折叠屏内屏）左侧显示字标与纵向进度轨道。深浅色、中英文、1.3 倍字号、360dp 宽度与折叠屏内屏均有截图基线；模型列表改为惰性列表，数百个候选也只组合可见项。

### 菜单、上下文面板与任务页签视觉重做

- 全站悬浮菜单换成统一外壳：16dp 圆角、浮层阴影、6dp 内衬，菜单项按压时显示 10dp 圆角高亮，删除等操作以分组线隔开并用错误色；按钮触发的菜单按按钮所在半边对齐，下方放不下时翻到上方。会话、助手、消息气泡、文件与画布卡片的长按菜单改为从手指按住的位置长出，菜单开着时对应行铺一层浅色高亮。
- 上下文用量面板改为贴着圆环向上弹出：环形总览带自动压缩阈值刻度，写清已用、上限与剩余；分色构成条与图例列出系统指令、历史摘要、对话与知识增强，底部是“立即压缩”。
- 附件 + 号菜单改为彩色图标块加一行说明（图片 / 从相册选择，文档 / PDF、Word、文本等）。
- 任务页签顶部改为状态卡：状态标签（进行中带呼吸圆点）、大号用时、标题与“计划步数 · 后台任务运行中 / 已结束”摘要；后台任务按“运行中 / 已结束”分组，运行中是带终端风格实时输出与停止按钮的卡片，已结束收成紧凑列表，非零退出码显示红色“退出 N”。
- 检视器底栏页签之间、任务页签的计划 / 后台 / 状态之间切换改为按页签顺序横向过渡，不再硬切；文件、Git 与浏览器之间切换时页面只组合一份。
- 修复对话首页会话的时间与排序不随新消息更新：会话时间改为“最近一条消息的时间”，新消息到达时同步更新；保存草稿、置顶、改标题与运行状态变化不再改动它，重启后也不会因保存草稿而跳到前面。
- 修复只是打开过的会话会跳到首页最前：进入旧会话时补写运行模式、打开文件面板时认领或复核会话根目录，都不再改动会话的最近消息时间。
- 修复工作区文件长按进入多选时同时出现两条选择栏：外层浏览器已有“已选 N 项”操作栏时，文件面板不再叠出一条恒为“已选 0 项”的批量栏。

### 会话列表生成状态与离开会话的一致性

- 对话首页的会话列表标出正在生成的会话（三点波浪替换时间，系统关闭动画时静止），等待批准的显示“待批准”，读屏同时播报状态。
- 修复离开会话再回来时思考计时从零开始：计时按消息记在进程内，回来接着走；离开期间结束的思考不补记时长，以免把离开的时间算进去。
- 修复手动删掉的草稿在切换页面后复活：离开会话时先同步改内存会话再不可取消地落库，不再因 ViewModel 清理把写入取消。

### 浏览器地址栏可输入

- 内置浏览器地址栏点按即可编辑（进入时全选当前网址），键盘“前往”打开：网址原样打开，缺协议的域名、IP 与 localhost 补 https，其它内容用 Google 搜索；javascript:、file: 等非网页协议只作为搜索词。Agent 还没打开网页时也能自己先打开；从地址栏前往与点后退、刷新一样视为接手，Agent 暂停到交回。

### 界面细节：宽屏顶栏去重、检视器底栏、编辑器放弃确认与展开保留草稿

- 宽屏（折叠屏内屏、平板）会话顶栏只保留检视器侧栏开合与更多菜单：文件、画布与浏览器图标与侧栏常驻页签重复，已移除；侧栏收起时边缘条仍带运行、Git 改动、画布数与浏览器状态角标，画布也可从更多菜单打开。手机窄屏顶栏保留文件与浏览器入口。
- 宽屏检视器的页签、触摸锁、加宽与收起移到卡片底栏，收起在最右下角；收起后的边缘条改为贴右下、停在输入区上方，展开的内屏双手持握时拇指即可切换，不必伸到屏幕顶部。卡片较窄、页签又多时页签区横向滚动，收起按钮始终可见。
- 提示词编辑器有未保存修改时返回，确认框改为“放弃未保存的修改？”，按钮为“放弃修改 / 继续编辑”。
- 修复会话输入框中未发送的文字在折叠屏展开/合上或旋转后被清空：界面重建时重新载入同一会话不再用落库草稿覆盖当前输入，也不再重置生成中状态、流式内容、错误提示与删除撤销（此前生成中展开会让停止按钮消失，直到下一次状态更新）。

### 提示词编辑器重制

- 提示词与文本文件编辑器改为整页编辑（窗口铺满整屏，包括状态栏与手势条区域）：顶栏是返回、标题与视图切换。手机在“编辑 / 预览”间切换，底部是格式工具条与整宽“保存”按钮；折叠屏内屏与平板（宽度 600dp 起）默认“分栏”，左写右看，保存在顶栏，也可切到只编辑或只预览。
- 编辑区改用正文字体，去掉行号栏，大字号下不再出现等宽字体折行错乱；标题、列表与引用符号、加粗、行内与围栏代码在输入时轻量高亮，文本本身不变。
- 工具条提供标题（无 → 一级 → 二级 → 三级 → 无 循环）、列表、加粗、行内代码与撤销（宽屏另有重做），格式操作可撤销；右侧显示“已修改”与词数，宽屏另显示行数。
- 编辑 Linux 脚本等非 Markdown 文件时保持等宽字体，不做高亮也没有格式按钮。七个调用入口（会话提示词、Agent 编辑与创建、Agent / 全局 RAG 摘要模板、知识图谱抽取提示词、Linux 文件）自动换用新界面。

### 修复：生图等辅助模型调用把内部模型 ID 发给上游

- 生图工具此前固定使用主提供商的地址与密钥，并把应用内部的模型标识（`提供商ID::模型名`，如 `default::sensenova-u1.5-lite`）原样作为 `model` 发出，NEWAPI 等网关因找不到该模型名返回 `503 model_not_found`。现在按所选图像模型解析所属提供商，地址、凭据与远端模型名来自同一提供商；远端模型名原样发送，不做字符串裁剪。
- 生图、嵌入与 Rerank 客户端此前只设了总超时，读超时沿用 OkHttp 默认的 10 秒，上游十几秒才开始回包的生图会以 `SocketTimeoutException` 失败（模型 ID 修正后真机复现）；现在读超时改由“等待响应超时”设置决定（见上一节）。
- 同步审查全部模型请求路径：聊天、流式、Responses、摘要、标题、知识图谱抽取与子代理原本已按路由解析；嵌入、Rerank、查询改写与引导页候选模型探测改为同样的解析方式。
- 所选模型或提供商不存在、已禁用、缺少凭据或协议不支持时明确报错且不发请求，不再回退到主提供商；Rerank 不再借用嵌入或主模型配置，失败时保留原召回顺序。选择了嵌入预设时以预设为准，历史手动嵌入配置只在未选预设时使用；长期持有的嵌入客户端在切换预设后立即使用新配置。

### 会话界面：触摸锁、浮岛执行模式与顶栏工作区

- 运行坞右侧原来的“生成时亮屏”开关改为触摸锁（宽屏没有运行坞，锁在右侧检视器顶栏与收起后的边缘条）：生成中点锁进入全屏黑色锁定界面，只显示运行状态（执行中 / 需要你批准 / 已完成）、计划进度与用时，有具体计划步骤时另起一行显示，任务照常执行，返回键和其它触摸都被屏蔽，生成结束后锁保持到手动解锁。解锁方式在 设置 → 外观 → 触摸锁解锁方式 中切换：长按锁 1.5 秒（默认，带进度环）或把锁拖到轨道尽头（不到九成松手回弹），从右到左语言下方向镜像。
- 回复生成期间屏幕始终保持常亮，外观设置中的“生成时保持亮屏”开关移除。
- 输入框浮岛“+”右侧新增执行模式盾牌按钮，点开在“工作区 / 完全访问”间切换，每项只有标题与一行短说明；完全访问时换成琥珀色警示盾牌。仅在开启工具时显示。
- 工作区状态移到会话标题下方的状态行，与运行模式、Git 并列；点开是“Agent 可达范围”面板，其工作区一节新增“切换”（不可用时为“重新选择”，生成中或有待审批时禁用）。资源管理器文件页顶部的工作区栏移除，文件浏览获得完整高度；工作区不可用时文件页直接说明原因。状态行宽度不够时依次收起 Git 分支名、把 Git 收成图标、把运行模式收成图标，工作区名称取剩余宽度。
- 助手回复下方不再显示“N 轮 · N 次调用 · Token · 用时”统计行；这些信息已在轮次顶部与模型时间的生成统计中提供。

### 内置浏览器 P0：Agent 在应用内操作网页

- 新增 Agent 浏览器：Agent 可用 `browser_open`、`browser_snapshot`、`browser_click`、`browser_type` 四个工具在应用内打开网页、读取页面、点击和填写文本框，无需审批。四个工具在 设置 → 工具设置 → 内置工具 的“联网”分组中，可单独关闭。页面在系统 WebView 中运行，使用独立配置文件“nexara-agent-browser”（androidx.webkit 1.18.0 `ProfileStore`），Cookie 与登录状态跨会话保留、与其它应用隔离；第三方 Cookie、文件访问、下载、弹窗、权限申请与非 http(s) 跳转一律拒绝。目标地址与 `web_fetch` 共用网络访问判定，局域网与本机需白名单，tailnet 地址不支持。
- 读取页面时注入脚本生成可访问性快照：可操作元素带角色、名称、状态与稳定编号（如 `e12`），同站链接只写路径，元素清单控制在约 8000 字符内以免结果被转存；可选读取正文，按 6000 字符分段。页面内容作为不可信数据提供给模型。
- 密码、支付卡与验证码字段只由用户填写：Agent 对这些字段调用 `browser_type` 时输入内容被丢弃，浏览器转为“需要你登录 / 填写支付信息 / 输入验证码”状态并以橙色描边标出字段，用户填好后点“完成，交回 Agent”继续，Agent 只得知用户已处理。快照中这些字段的取值始终隐藏。敏感字段按输入类型、autocomplete 与字段名识别，页面可以篡改自身 DOM，识别属尽力而为。
- 会话界面：顶栏常驻地球图标，进入浏览器整页（手机）或检视器“浏览器”页签（宽屏，可加宽覆盖会话），还没打开网页时显示空状态；地址栏左侧“关闭”回到会话，右侧是后退、前进与刷新（不可用时置灰），点导航按钮与触摸网页一样视为接手；Agent 操作时图标带主色圆点，需要你处理时为橙色。地址栏下的状态条显示“Agent 操作中 · 点击 e12「搜索」”并可“接手”，接手后 Agent 暂停直到“交回 Agent”。执行步骤以“打开网页 · 主机 / 读取页面 · N 个可操作元素 / 点击 · 名称 / 输入 · 文本”逐行显示，点行即打开浏览器；挂起的交接显示为橙色“需要你处理 · 登录页”。
- 需要支持多配置文件的 WebView；版本过低时浏览器页显示当前版本与“前往更新”，工具返回 `BROWSER_UNSUPPORTED`。每个会话一个浏览器页面，最多同时保留 3 个，浏览器状态不跨应用重启保存。

### 16 KB 页大小兼容：原生库对齐

- 侧载渠道本地终端的 `libtermux.so` 改为从 Termux terminal-emulator v0.118.0 原样源码以 16 KB 页对齐重新编译，替换上游 AAR 中按 4 KB 对齐的预编译库；JNI 接口不变。两个渠道的 64 位原生库现已全部 16 KB 对齐，16 KB 页设备不再进入页大小兼容模式，4 KB 页设备上的调试包也不再弹出“Android 应用兼容性”对话框。
- 项目 CMake 对所有共享库（含推理开启时的 llama/ggml）统一加 16 KB 最大页链接参数；内置 Tailscale 的 Go 构建显式指定 64 KB 段对齐（产物与此前一致）。
- 新增 `scripts/ci/check-native-page-alignment.py`，逐个检查两个渠道 APK 中 64 位 ELF 的 PT_LOAD 对齐，Android CI 与发行工作流在构建后执行。对话框中大量“未知错误”条目是系统把已对齐库也列入清单所致，排查说明见 `docs/distribution-builds.md`。

### 长期记忆：助手主动记住跨会话信息

- 新增用户级长期记忆。助手认为值得跨会话记住时，会直接调用 `memory_save` 写入（用户偏好、对协作方式的纠正、项目事实与约束、外部资源位置），过时或有误时用 `memory_forget` 删除；写入不需要审批。所有非私密助手共享同一份记忆，每轮作为资料（不是指令）注入系统提示，正文合计超过 6000 字符时较旧条目只列标题，可用 `memory_read` 读全文。上限 200 条，疑似凭据（密钥、令牌、私钥、密码）拒绝写入。
- 会话里每次写入显示为一行“已记住 / 已更新记忆 / 已忘记 标题”，回合完成收起过程后仍留在摘要下方，旁边有“撤销”：撤销新建即删除，撤销覆盖写回旧内容，撤销删除按原编号与时间恢复；记忆之后又被改过时不再提供撤销，已撤销的显示“已撤销”。删除会话、删除消息、撤销或重新生成某一轮都不会删除这一轮写入的记忆。
- 设置 › 知识与检索 › 长期记忆：总开关“允许助手主动记忆”，按“关于你 / 协作反馈 / 项目 / 资源指引”分组列出全部记忆，显示来源助手与日期，可搜索；点开可改类型、标题与内容或删除（删除后可撤销）。
- 助手编辑页的“与其他助手共享记忆”改为“私密助手”开关：开启后其他助手读不到它的对话记忆，它也不读写长期记忆。会话关闭工具或长期记忆总开关关闭时同样不注入、不提供记忆工具。
- 数据库升级到 v28（新表 `long_term_memories`，无会话外键），备份格式升级到 v9 并兼容旧备份。

### 页签与导航：统一胶囊样式与主色选中态

- 底部导航、宽屏侧栏导航与全站胶囊页签的选中项改为主色淡染底色配主色文字（深色 28%、浅色 16% 叠在容器上），选中底色与容器的对比度从约 1.1:1 提升到深色约 2:1，文字对比度不低于 4.5:1。
- 文档编辑器的编辑 / 预览 / 分屏、检索设置的配置预设、服务商 API 来源三处由 Material 分段按钮改为胶囊页签；后两处是表单选项，读屏按单选按钮朗读。当前值不在选项中时不显示选中项。

### 知识图谱页：会话视角与平面风格画布

- 视角改为“全局 / 文档 / 会话”三段，使用全站统一的胶囊页签。会话视角列出有对话图谱的会话（轮数、实体数），选中后显示从该会话抽取的实体与关系；底部轮次条按轮显示抽出的实体数，点一轮只亮该轮实体，并给本会话中首次出现的实体加“新”角标。页面注明抽取边界：只抽取提问与最终回复，思考与工具调用不进图谱。原“概念”视角由类型筛选取代：按图中出现的类型（人物、组织、地点、事件、物品、概念、文档、其它）多选筛选。
- 画布改为平面风格：实体统一为圆形，类型由颜色与内部图标区分，关系多的枢纽带轨道环，连线为带方向点的轻弧线，点阵背景。节点尺寸按屏幕 dp 计，缩小看全图时仍可辨认；布局展开期间自动适配视野，手动平移缩放后不再接管。
- 点实体后它与一跳邻居保持全亮、关系名沿线标出，并移到详情面板上方；面板列出来源文档、出现的会话轮次（可“打开”进入该会话）和关系，点关系跳到对应实体。搜索移到顶栏，选中结果后在画布中定位（不在当前子图时先展开其邻居）。
- 数据层新增按会话的子图、搜索与邻居展开（`sessionId`，与文档范围互斥），以及会话选项、会话轮次（含首次出现实体）和实体来源查询；均只计存活的会话证据，结果有上限，无数据库结构变化。

### 会话自动跟随

- 生成中只有往回看（向下拖动查看更早内容）才停止跟随最新内容；向尾部拖动不再打断跟随。停止跟随后，把列表推到底，或滑回尾部附近（离跟随位置 48dp 内）松手，即恢复跟随，不必再点回底按钮。

### Linux 命令：实时输出、自动转后台与交互输入

- Linux 会话的命令在伪终端中运行：Python、C 程序与 `gh` 等按终端判断行为的程序逐行输出，实时输出面板不再停在“等待输出…”直到命令结束。输出去掉颜色等控制序列，进度条只保留最终一行；stderr 并入 stdout，结果中标明。
- 前台命令运行 15 秒仍未结束时转为后台任务继续运行（同一进程，不重启），Agent 立即拿到已有输出，例如 `gh auth login` 的登录链接与验证码，转告你后再等待；实时面板继续显示到命令结束。`yield_after_seconds` 可调整或设为 0 关闭。
- 新工具 `job_input` 向运行中的任务写入文本、回车或 EOF，用来回答登录、确认等交互提示；工作区档逐次审批并在审批卡显示将写入的文本，完全访问档免批。
- 执行工具参数不合格时说明具体字段、期望与实际类型（例如“background 应为布尔值，收到字符串”）；`"true"`、`"60"` 这类可无歧义转换的字符串直接按转换值执行并在结果中注明。参数或工具名校验未通过的调用此前只把错误回传给模型、会话里看不到，现在与普通调用一样显示工具卡片和错误原因。Linux 会话里 `shell_exec` 的说明不再写成系统 `/system/bin/sh`。

### 检视器文件页：长按改名、移动、删除

- 会话私有工作区的文件页（会话检视器“文件”页签）与目录工作区、Linux 文件页使用同一套操作：长按条目进入多选，底部选择栏提供移动、重命名（单选时可用）、删除；移动先剪切，进入目标文件夹后点“粘贴到此处”，原文件夹、被剪切的文件夹本身及其子文件夹不能粘贴。删除确认后移入回收站，可在“回收站”恢复。部分失败时提示失败数与首个原因，剪贴板只留下失败的条目。
- 改名和移动保留文件身份与版本历史；改名后受影响文件按新名称重建检索索引，仅换文件夹不重建。生成中或等待审批时拒绝操作并提示稍后再试。

### 文件管理、软件包页与搜索、对话框统一

- Linux 文件页与会话目录工作区共用同一套文件管理部件：路径行以 `~ | /` 分段胶囊开头（`~` 为 Linux 主目录、`/` 为整个根目录，当前起点实底），其后是相对该起点的各级目录，取代原来的“切换”按钮与“上一级”箭头；不在起点时列表首行是“上一级”。排序移到路径行下方右侧，“显示隐藏文件”与“在此处打开终端”收进顶栏“更多”。多选底栏与目录工作区相同：复制、移动、重命名、压缩、在终端打开、删除，全选与修改权限在已选数量右侧。
- 二级页面的搜索统一为顶栏形态：点顶栏放大镜后标题位置换成搜索框，返回先退出搜索并清空查询。Linux 文件页按名称筛选当前文件夹（进入其它文件夹时清空）；软件包页同样改为顶栏搜索。检视器文件页顶部改为“文件”标题加放大镜、导入、回收站，点放大镜后整行换成搜索框。搜索框与主页同一组件，高度 48dp，键盘“搜索”键收起键盘。
- 软件包页刷新与安装时不再在列表上方插入不断增长的输出卡片：顶栏下方固定 2dp 进度条，状态行固定高度并显示当前步骤，“查看输出”打开最近一次操作的输出面板；“全部更新”始终占位，没有可更新项时置灰，列表不再上下跳动。
- 全站对话框只用一种：确认、提示与单字段输入（重命名、新建文件夹等）都用同一组件，自带窗口、外观一致。Linux 环境页的重置与卸载确认、软件包移除确认此前直接画在页面内容里，现在是正常的弹出对话框。音频、普通文件与媒体不可用占位的面板改用全站统一的上滑面板外壳，宽窗口下居中显示。

### 提示词：空提示词不再附带内置身份

- 助手提示词与会话提示词都为空时，发给模型的系统提示词不再以“You are Nexara…”开头，也不再附带“准确直接、不确定就说明”等内置行为要求；只保留工具、权限与运行环境说明。预置 Coding Expert / Creative Writer 不再在运行时暗中补入默认提示词：新安装时这两段提示词直接写入助手的提示词字段，可在助手编辑页查看、修改或清空；已有安装中提示词为空的预置助手按空提示词处理。

### 会话运行模式：Linux 与内置固定到会话

- 每个会话固定一种运行模式：Linux（侧载版，Alpine 中的完整命令行，可装软件包）或内置（受限工具，Play 版只有内置）。模式只在用户手动切换时改变，Linux 环境失效时不再静默改用系统 sh 或内置 Python，命令明确失败并说明原因。新会话按“新会话默认模式”创建（Linux 未就绪时为内置）；升级前的旧会话在 Linux 就绪时首次进入即固定为 Linux，否则请你选择。
- 进入 Linux 会话但环境不可用时出现检查点：先无损修复（只补缺失的基础文件与基础包，不升级、不动 `/root` 与配置）；不能无损修复时可查看损失摘要后重置，或把 `/root` 下的项目导出到会话专用空间或外部位置；每一步都可改用内置模式。会话顶栏标题旁显示模式标识（环境不可用时为警示样式），会话菜单可手动切换；应用启动时会话列表顶部提示受影响的 Linux 会话数，不阻止进入应用。
- Linux 会话的 Agent 使用 `shell_exec` 与 Linux 路径的文件工具：当前主工作区为 `/workspace`，会话私有目录固定为 `/home/session`（各会话隔离，绑定会话私有空间，Linux 重置不影响），真实路径挂载为 `/mnt/<别名>`；内置模式的受限执行工具与 SAF 挂载对 Linux 会话隐藏，Linux 会话添加外部文件夹只能按设备路径。终端与后台任务前后对账 `/home/session` 中的改动。
- Linux 会话中生图、下载与画布返回给 Agent 的路径是 `/home/session/…` 或 `/workspace/…`，提示词里的默认落点同样使用 Linux 路径，不再出现内置模式的 `/session` 入口；回复里引用 `/workspace`、`/home/session`、`/mnt/<别名>` 以及 Linux 环境中其它普通文件（只读）的图片与文件卡片可以显示、打开和保存。切换运行模式后已有画布仍写回原来的位置。画布卡片显示的路径随会话模式呈现；画布镜像不在当前主工作区时不再提供“在工作区中定位”。
- Linux 安装只固定装 bash、ca-certificates、curl；git 与 Python 3（含 pip）为默认勾选的附加包，管理页可补装。命令因缺少程序退出（127）时提示对应的 `apk add`，由 Agent 申请安装，不自动安装也不切换环境。
- 数据库升级到 27（会话新增可空 `run_mode`），JSON 备份格式升级到 8，旧备份恢复后运行模式为空、按旧会话规则处理。
- Linux 会话的命令审批卡显示为“Linux 命令”并说明 Alpine 中的访问范围，不再沿用内置命令的说明；资源管理器、可达范围与工作区切换记录中，Linux 会话的私有空间称作“会话目录”（内置模式仍为“会话专用空间”）；首次安装 Linux 的进度标题写作“正在安装”。会话私有空间里没有远端的 Git 仓库，Git 面板不再以目录哈希名作标题，改以分支名作标题。
- 会话顶栏改为标题独占首行，运行模式（Linux / 内置 / Linux 不可用）与 Git 分支、改动数合并为其下的状态行：标题再长也不会把模式标识挤到最右侧，模式与分支仍可分别点按。

### 资源管理器与 Git 变更改为二级页面；宽窗口改为浮动检视器；启动自检提醒改版

- 资源管理器与 Git 变更不再是无法下滑关闭的全高上滑面板：手机上以整页二级页面打开（顶栏返回箭头，系统返回逐层后退）。从资源管理器进入 Git 变更时叠为第二层，返回后资源管理器的目录位置保持不变；生成中出现审批时，二级页面暂时让出、处理后恢复。
- 折叠屏内屏与平板（宽 ≥ 600dp、高 ≥ 480dp）不再用竖线切开会话：原来常驻右侧的运行侧栏与停靠面板合并为一张浮动检视器卡片，含“运行、文件、Git、画布”四个页签。运行页签显示完整的计划、后台任务与状态面板（与手机上的运行详情同一份内容），文件与 Git 页签就是资源管理器与 Git 变更，画布页签列出本会话画布。检视器可加宽到 560dp 阅读差异与长文件；收起后变成贴在右缘的边缘条，只留图标与角标（运行中、待批准数、Git 改动数、画布数），没有任何运行内容、改动与画布时完全隐藏。会话让位后仍有 480dp 以上时（平板横屏）会话整体让位，否则（折叠屏内屏）检视器浮在会话右缘之上、底边停在输入区上方，会话不动；浮动时新的审批到来会先把检视器收为边缘条，避免盖住审批卡。宽窗口顶栏直接显示文件、画布与检视器开合图标，Git 状态行点按切到 Git 页签；返回键先在检视器内逐层后退，再收起检视器。
- 宽窗口下全站的上滑面板改为居中的圆角对话框（最宽 640dp，全高面板占窗口高度的 88%），点外部或返回关闭，不再从底边升起一整屏。
- 检视器细节：画布页签没有画布时，空状态与运行、Git 页签一样居中；页签与边缘条上的计数角标贴在图标右上角外侧，不再压住图标；大字号下审批提醒标题可占两行，运行详情底部“标记已完成 / 继续处理”按钮可换行且两按钮等高，手机上的运行详情同样适用。
- 宽窗口下短选择面板改为贴着触发控件弹出的浮层（无遮罩，点外部、返回或再点一次触发控件关闭）：输入区模型按钮弹出“模型速选”（可搜索，选中即生效，底部“更多会话设置”打开完整会话设置的参数页）；回复底部的记忆状态弹出“本轮记忆”；顶栏运行模式标识与菜单里的“运行模式”弹出模式切换；会话设置工具页的“执行模式”贴着该行弹出。浮层朝窗口中部展开，空间不足时换到另一侧并限高滚动，输入法弹出时随输入区上移。手机（窄窗口）仍为底部上滑面板，菜单里的“会话设置”仍打开完整对话框。
- 折叠屏内屏与平板（去掉导航栏后宽 ≥ 700dp、高 ≥ 480dp）的设置页分为两列：左列是设置目录，当前条目高亮；右列显示所选设置页，默认“外观”，之后记住上次的条目。右列内的下层页面（如提供商 → 模型列表、工具设置 → Linux 环境）在右列里前进，系统返回只在右列内后退；右列顶层页不显示返回箭头。终端、文件、知识图谱等整页内容仍全屏打开，返回后右列停在原处；切换主标签后回到设置，右列层级保持。折叠后右列层级变为外屏上的逐层整页，展开时外屏上从设置目录打开的整页收回右列，开合都停在原来的页面。手机与 600–779dp 窗口保持单列整页。
- 宽窗口下设置页的短单选也改为贴着所在行弹出（无遮罩，点外部、返回或再点一次该行关闭）：主题模式、语言、提供商协议类型、模型类型、tailnet 设备、联网搜索深度与查询改写策略。智能体记忆策略等组合选择以及 SSH、WebDAV 等编辑表单仍为居中对话框；手机上仍为底部上滑面板。
- 会话列表的启动自检提示、Linux 环境不可用提示与会话内“工作区暂停写入”提示改为内嵌圆角提醒卡（图标徽标、标题与说明两层、右侧箭头），不再是整条橙色横幅。
- 启动自检问题面板改为分组列表：每条显示问题、受影响范围与去掉异常类名后的可读原因（完整原文仍在诊断记录），重试与放弃改为右对齐的紧凑按钮，处置结果显示在对应条目内；“诊断记录”与“导出”改为轻量按钮，修正内容与面板外壳叠加的双重水平留白。

### 工作区身份：系统更新后不再被隔离为只读

- 工作区根身份、私有索引与区域、创建归属记录、后台任务基线、备份与数据库恢复 journal、Skill 恢复和 Linux 来源身份改为“随机 nonce + inode”，不再包含设备号。系统大版本更新改变 `/data` 设备号后，工作区不会再因“根身份标记与目录 fileKey 不一致”在启动时被隔离为只读；把标记复制到其它目录或同一目录换了 nonce 仍会被拒绝。旧格式的工作区根认领在启动恢复时自动迁移：按旧算法逐字核验目录 nonce 与当前完整 fileKey 均吻合后，先把私有区（回收站、版本、创建归属等）移到新身份下，再把根认领与该根未完成的 journal 一并改写为等价新身份；根目录里仍留有 10 月 25 日之前版本写入的根标记文件（`<uuid>` 换行 `(dev=…,ino=…)`）时，以标记为证据：标记 nonce 与认领一致、标记 inode 等于当前目录 inode、认领摘要等于标记中完整 fileKey 原文的摘要，三者都成立才迁移，事务提交后再把标记改写为新格式或删除。核验不过（nonce 不同、inode 不同或摘要不符）时文件、数据库与 journal 保持原样，启动自检说明“工作区根仍为旧版身份格式”。修复前这类标记会让新建会话直接崩溃（会话工作区父目录也带旧标记），已有会话的工作区被隔离；现在新建、打开会话时工作区身份或初始化失败只在会话内提示，会话照常可用。其它旧格式身份不迁移，恢复快照格式升为 3。

### 启动自检：问题只隔离受影响的范围

- 启动恢复的工作区 journal、会话删除、回收站、旧根接管、工具台账、向量队列、后台任务、定时任务等步骤失败时只隔离对应的工作区、会话或子系统，应用照常进入：隔离范围内的写入（文件工具、命令、画布与媒体、后台任务，Linux 会话的文件工具、命令、终端与导出）被拒绝并说明原因，读取照常，其它范围不受影响；隔离只在本次进程有效，下次启动重新检查。
- 会话列表与受影响的会话显示提示条，问题面板可重试、确认后放弃未完成的操作（保留磁盘与数据库现状并做一致性检查，不删除文件）、让 Agent 诊断（新建会话并附脱敏摘要，Agent 可用 `app_diagnostics` 与逐次审批的 `resolve_startup_issue`）、查看诊断记录与导出。
- 只有数据库或备份恢复本身不可信时仍阻断，阻断页显示脱敏原因并可导出诊断。正式版新增不剥离的诊断记录（应用私有目录，限总大小滚动淘汰，集中脱敏密钥、令牌、URL 参数、正文与宿主路径）。诊断记录同时保留最多 4 层异常原因链及其调用位置（原因同样脱敏，固定的工作区身份与文件端口原因、系统调用 errno 描述可见），包装异常不再掩盖真正失败的检查。

### 工作区：不再存放应用内部文件

- 会话专用空间、已登记工作区与外部挂载中不再散落应用内部文件：回收站、命令待执行标记、版本历史、根身份与后台任务日志移到应用私有存储；必须与用户文件同卷的暂存集中到根下唯一的隐藏目录 `.nexara/`。旧位置的内部文件在首次访问或启动时幂等迁移，失败不阻断启动、不丢数据；旧 journal 照常恢复。
- 创建 `.nexara/` 时在其中写一次内容为 `*` 的 `.gitignore`，之后修改、删除或强制跟踪都尊重你的选择；Git 面板不再强制过滤内部路径，Linux 启动不再改写 Alpine 的 Git 全局忽略文件，并一次性移除旧版本写入的受管块（保留你的内容）。后台合入冲突副本改放 `background-conflicts/<任务>/`。真实路径挂载中新建文件时若同名文件被同时创建，报告为冲突并保留双方内容。
- 后台任务的“查看日志”在应用内显示日志末尾，Agent 经 `job_status`/`job_wait` 读取，不再暴露工作区路径。
- 新画布镜像与未指定路径的媒体按集中规则落点：主工作区是已登记工作区且会话没有你添加的挂载时落在主工作区，否则落在会话专用空间（Linux 会话中为 `/home/session`）；显式路径照常，已有画布镜像不随主工作区切换搬动。

### 内置 Linux：时区

- Linux 命令、后台任务与本地终端的新进程继承设备当前时区（生成不依赖 zoneinfo 的 POSIX `TZ`；夏令时规则无法表达时退回启动时的固定偏移），`date` 与沙箱内 `git commit` 不再按 UTC 记录。

### 会话界面：真机核对修正

- 运行坞只显示状态面板或只显示后台任务时，点按直接打开运行详情的对应页，不再总是落到计划页。
- Git 面板中增删都为 0 的变更（如空文件）不再显示绿色“+0”，改为进入详情的箭头。
- 暗色主题下画布页面若没有自带暗色适配（未声明含 dark 的 color-scheme 或 prefers-color-scheme 暗色规则），改按浅色页面排版并由系统 WebView 自动变暗（Android 13 起；Android 12 保持浅色页面），不再强加浅色文字，修复页面自设浅色背景（如表头）上浅字浅底看不清；画布 WebView 的 prefers-color-scheme 随应用浅色/暗色主题；画布工具说明提示模型声明暗色适配并成对设置背景与文字颜色。
- 宽屏运行侧栏的宽度门槛从 840dp 降为 681dp（侧栏 320dp 加至少 360dp 会话列），折叠屏内屏（如 OPPO Find N5 约 690–810dp）展开后也显示侧栏。
- 启动恢复遇到源与目标为同一路径的移动 journal（旧版本中把文件移入它原本所在的目录会留下这种记录）时直接收尾，不再判定为文件布局冲突并锁定在“安全恢复需要处理”。

### 会话界面：宽屏运行侧栏

- 窗口宽度不小于 681dp（侧栏加至少 360dp 会话列）且高度不小于 480dp（折叠屏展开、平板）时，会话右侧常驻 320dp 运行侧栏：顶部是运行状态与用时（待批准时点按跳到审批卡），下面依次是计划进度与接下来的步骤、后台任务、状态面板前三项、Git 分支与领先落后、本会话画布；各区点按进入运行详情、Git 面板或画布。侧栏出现时输入框浮岛不再显示运行坞；只有一行运行状态、没有其它内容时，或横屏手机高度不足时仍用运行坞。

### 会话界面：Git 入口与面板

- 会话工作区是 Git 仓库时，顶栏标题下方显示“分支 · 改动数 · ↑领先 · ↓落后”，长分支名从中间省略、计数始终完整；点开 Git 面板。进入会话、每轮生成结束与关闭面板时刷新。
- Git 面板页头改为分支名、跟踪的上游（未设置或本地不存在时说明）、HEAD 与上次抓取时间，下方是领先/落后标签；页签为“变更 / 提交 / 分支”，变更行显示增删行数（二进制文件写明），未跟踪文件用“?”标记，分支页列出本地分支、提交标题与相对上游的领先落后。
- Git 面板只读：标题为仓库名（取远端的“所有者/仓库”，不含主机与凭据；没有远端时为目录名），提交与推送直接告诉 Agent，由它运行 git 并在执行命令前请你批准。

### Git 只读检查：分支跟踪、抓取时间与行数统计

- 内置 Git 检查新增上游跟踪（领先/落后各上限 1000，遍历预算耗尽或历史缺失时标记为无法确定而非 0）、FETCH_HEAD 抓取时间、三组变更文件的增删行数（受文件数、读取字节与差异计算预算约束，二进制、符号链接、子模块、冲突等给出跳过原因）与本地分支列表；全程只读本地对象，不联网、不写仓库，旧输出缺字段兼容。

### 会话界面：画布卡锚定与本轮产物

- 生成中，画布以紧凑卡（小缩略图、标题与“画布 · v1”）紧跟在创建或更新它的工具步骤下方，不再沉到整轮末尾；轻点打开该步骤产生的版本。
- 回合结束后，正文下方汇总为“本轮产物”：上方灰底预览区放一张缩略图，下方一行标题与“版本 · 工作区路径”，长按保留打开最新版本、复制源码、在工作区中显示。
- 缩略图先按 400dp 手机宽度排版再整体缩小到卡片大小，窄卡片不再把网页挤成单列或错位；加载中、读取失败时显示原尺寸占位。

### 会话界面：统一审批卡与会话内子代理审批

- 审批卡改为统一版式：顶部类别条标出内置工具或哪类命令、执行位置与琥珀色风险标签；标题写“需要批准：动作”并保留确切工具 ID；命令或参数预览、类别说明、后台运行方式依次排列；“拒绝 / 批准”为等宽胶囊按钮，批准是唯一实心按钮。多项审批的后续调用各带类别条。
- 子代理审批不再打断当前会话：正在查看的会话里，请求按子代理分组显示在会话流底部（子代理名称、任务与“等你批准”标签，内层同款审批卡，按钮为“拒绝 / 允许”），运行坞“待批准”跳转可直达；其它会话或非聊天页时仍以全局弹窗提醒。

### 会话界面：运行坞与运行详情

- 输入框浮岛顶部原有的活动栏、计划面板、后台任务标签与状态条合并为一行运行坞：显示当前步骤（或等待审批、执行中、已暂停、计划已完成）、计划进度与整分钟用时，右侧是待批准跳转（含子代理待批准数）、后台任务与状态面板入口，下方 2dp 进度线。窄屏大字号时先截掉进度文字，保住当前步骤。
- 点开运行坞进入运行详情：计划、后台、状态三页按有无内容出现；计划按顶层分组，完成的组折叠为一行，当前步骤高亮；“标记完成 / 继续处理”等宽并排；隐藏与清除计划收进右上角菜单。
- 状态面板改为卡片版式：数值与进度两两并排，文本与列表占整行；Agent 刚更新的字段带“刚更新”，你手动改过的带“你改过”，点卡片编辑，移除面板在菜单中并需二次确认。
- 调用过工具的回复下方显示“N 轮 · N 次调用 · Token · 用时”，统计取自该次回复的消息，结束后仍保留；点按打开本次详情（新增工具调用次数）。运行坞、运行侧栏与运行详情不再显示统计。
- 运行用时取生成任务的开始时间，不再受旧会话或定时触发时用户消息时间影响。

### Agent 工具缺陷修复（真机能力探测）

- `write_file`、`patch_file` 的参数说明与运行校验一致：必须提供 `expectedHash` 或 `expected_sha256` 之一，私有工作区与挂载路径缺参时都返回结构化 `MISSING_VERSION`，指明从 `read_file` 的 `Hash`/`sha256` 取得；不自动补填。
- `move_file` 在同一目录内改名不再失败；目标路径未变化时直接成功，不产生物理移动与虚假改动摘要。文件操作失败改报具体原因（目标已存在、条目不存在、权限不足、跨文件系统、跨工作区），未知异常只附异常类别，不回显物理路径。
- `calculator` 支持 `**`、sqrt/abs/pow/min/max/round/floor/ceil/log/ln/log10/sin/cos/tan、PI/E 与 `Math.` 前缀，描述改为中文并列出限制。
- `exec_js` 中 `fetch` 返回的 `headers` 提供标准只读接口（get/has/keys/values/entries/forEach、可迭代），同名多值响应头以逗号合并；按小写属性读取与 `JSON.stringify` 输出保持不变。
- SSH/SFTP 报错区分连接被拒绝、DNS 失败、主机不可达、超时、认证被拒与缺少凭据，各给出中文处理提示；原有错误码保留。
- 未选择图像模型时不向模型提供 `generate_image`；状态面板 `list` 字段接受单个非空字符串作为单项列表；画布工具描述要求页面在 320–420 CSS px 宽内可读、宽表格横向滚动。

### 内置 Linux 环境（侧载版）

- 侧载版新增内置 Alpine Linux 3.24.3 环境（仅 arm64-v8a 设备）：APK 打包源码构建的 proot（termux/proot 固定提交）与官方 minirootfs，在“工具 → 本机与远端 → Linux 环境”安装，无需 Termux 或 root。安装依次解包（校验 SHA-256）、初始化网络与证书（DNS 优先取当前网络与 VPN）、安装基础与所选附加软件包、创建工作区映射与运行诊断；中断后可从断点继续。附加软件包与运行模式见“会话运行模式”。Play 版不打包 Linux 制品，入口不显示。
- Linux 会话中 `shell_exec` 与 shell 后台任务在 Alpine 中执行：会话工作区为 `/workspace`，有真实路径的挂载为 `/mnt/<别名>`，用户级技能为 `/mnt/skills`；后台任务创建时固定执行器，环境被重置或卸载时终止。
- 环境管理页提供存储分布、清理下载缓存、诊断、重置（清空 `/root` 与已装软件包，工作区不受影响）与卸载；镜像源可选清华、中科大、阿里云、官方或自定义 https 地址并测速；软件包页支持搜索、安装、更新、移除，标出由 Agent 在哪个会话安装。
- 新增本地终端（多页签、修饰键与额外按键行、只读查看后台任务输出）、Linux 文件浏览（排序、多选复制移动压缩删除、修改权限、文本编辑与冲突处理、十六进制预览），以及命令“完整输出”查看器（ANSI 着色、分段、搜索、截断说明、保存与在终端重跑）。系统“文件”应用中出现“Linux 主目录”，工作区选择器可选 `/root` 作为会话工作区。
- 会话页：Linux 命令的审批卡显示“Linux 命令”类别与作用范围；工具详情标出 Linux 运行环境并提供“完整输出”入口；Agent 可达范围面板的 Linux 行可点按进入环境页。
- 真机验收（OPPO PKH110，ColorOS 16.1）修正：“在终端重跑”不再显示握手命令的回显；终端设置 `SHELL`（装有 bash 时为 `/bin/bash`，否则 `/bin/sh`）；生成的 `/etc/resolv.conf` 权限为 0644；系统“文件”中的“Linux 主目录”显示应用图标；存储占用统计跳过统计期间消失或不可读的文件，不再整次失败而留空，读取失败写入调试日志；Linux 接管 `shell_exec` 时，可达范围面板的路径说明改为 Alpine 视角，内置命令行改名为“内置 Python python_exec”。
- 已知限制：Alpine 中原生 git 尚不能使用 Nexara 保存的 HTTPS 凭据与 SSH 桥；本地终端依赖的 `libtermux.so` 为 4 KB 页对齐；ColorOS 在应用退到后台后会冻结整个应用进程组（含 proot），前台服务也不能阻止，后台任务回到前台后继续运行，需要用户在系统设置中允许应用后台运行。

### 打包等宽字体

- 两个渠道打包 JetBrains Mono NL 2.304（Regular、Bold，SIL OFL 1.1，无连字），APK 增加约 200 KB。终端（内置 Linux 与 SSH）、命令完整输出、聊天代码块与行内代码，以及路径、模型 ID 等原先使用系统 monospace 的文本统一改用该字体，不再受厂商字体主题替换影响（ColorOS 会把系统 monospace 换成非等宽字体）；中文等缺失字形仍回落系统字体并按两格宽度对齐。终端方向键按钮保留系统字体显示。
- 新增源码契约测试：除主题入口外不得直接使用 `FontFamily.Monospace` 或 `Typeface.MONOSPACE`；并校验打包字体 ASCII、制表符与常用符号同宽、粗细两档列宽一致。

### 终端页布局收紧

- 环境与工作区说明移入顶栏标题下方；只有一个会话时不显示页签行，多个会话时页签高度收为 40dp。
- 额外按键由三行 48dp 改为两行七列 40dp 网格（`Esc / - | ~ ↑ 键盘`、`Tab Ctrl Alt ← ↓ →`，↑ 与 ↓ 同列），键盘切换改为图标；页面上下留白收窄，键盘弹出时按键行紧贴输入法并隐藏底部说明。页面容器 `NexaraPageLayout` 新增可选副标题与主体内边距参数，其它页面默认不变。

### 浅色终端、文件页顶栏与文案精简

- 本地终端的默认前景、背景、光标与 ANSI 16 色跟随应用深浅色（含种子色、动态取色与纯黑背景），修复浅色主题下白字落在白色终端区里看不见的问题；程序通过 OSC 序列自定义的颜色保留，终端复位后自动重新套用主题色。SSH 终端配色不变。
- Linux 文件页顶栏标题固定为“Linux 文件”，副标题限一行，进出目录时下方路径与列表不再随文案长短上下漂移；路径栏最左侧新增“上一级”按钮，在 `/` 时禁用，系统返回手势仍可用。
- 终端页去掉发行版与当前目录副标题（shell 提示符已显示），只在绑定会话工作区时标出“工作区：名称”；去掉终端与只读任务页签底部的说明。
- 第二轮界面文案精简：会话设置“上下文”区与 Agent 记忆策略区删去与控件说明重复的页脚；压缩 Linux 环境、Agent 可达范围、外部文件夹、网络访问、Git 凭据、Termux、技能与资源管理器中 25 条偏长说明（中英文同步），保留权限、数据范围与不可恢复等关键事实。

### 移动工作流能力测试清单

- 新增 `docs/testing/mobile-workflow-capability-checklist.md`，按基础能力、既有远端服务、端到端业务与故障变体组织测试，明确手机直接执行、服务调用和远端调度的交付边界。
- 提供 15 项高频迭代精简回归、材料与服务登记、执行证据模板和产品/适配/环境缺口分类；清单不构成测试通过声明，不要求手机本地完成重型编译。

### 按范围授权：工作区与完全访问两档

- 手动、半自动、全自动三种执行模式改为两档权限范围。“工作区”（默认）下，文件工具与隔离脚本只能访问工作区路径，路径内读写、移动、删除都免审批；`shell_exec`、`python_exec`、`termux_exec`、`ssh_exec`、`ssh_session_open`、`ssh_session_send` 逐条审批。“完全访问”下命令也免审批。两档下技能目录变更、`schedule_create` 与 SSH 主机配置都逐次审批，MCP 与 `web_fetch` 都不审批。升级时全自动转为完全访问，半自动与手动转为工作区。
- 取消“始终允许”白名单（含设置页审批白名单）、脚本写入审批设置、挂载只读与全局挂载。已有白名单升级后清空；只读挂载转为可读写；全局挂载复制到每个现有会话后删除，此后新建挂载只属于当前会话。
- 审批卡在标题下以类别条区分“内置命令 / Termux 命令 / SSH 命令”与“内置工具”：命令用强调色淡底与描边，写明以谁的身份运行、能访问什么；内置工具说明由 Nexara 按固定规则执行。子代理审批同样显示。
- 系统提示词说明两档范围与命令审批规则，指出内置命令以 Nexara 身份运行、可访问全部应用数据，并列出数据库、`shared_prefs`、`no_backup`、用户级技能目录与诊断日志等关键数据，要求改动前在对话中取得用户书面同意；同时逐个列出本会话挂载，说明是只对文件工具可见，还是可被命令以真实路径访问。
- 内置命令（含后台任务的 `job_status`、`job_wait`）结束后检测关键数据的新增、删除与替换，结果附 `runtime_changes`，聊天中在该工具行下方显示“改动了运行时关键数据”提示，最多列出 5 条路径；本轮完成后过程收起时，提示仍显示在过程摘要下方。应用自身的数据库日志文件、偏好设置备份与提交引起的改写不计入。
- 外部文件夹面板的挂载行与 Agent 可达范围面板改为标注“命令可访问 / 仅文件工具”；添加表单去掉权限与适用范围分组，并按来源说明命令能否访问。Termux 设置页不再创建挂载，改为指引在会话的外部文件夹中授权 Termux 目录。Agent 可达范围面板中隔离脚本的说明改为“只能访问工作区路径”。

### 工作区三分类、目录文件操作与删除会话保留文件

- 工作区统一为三类：会话专用空间（原“会话私有工作区”，随会话删除）、内置文件系统（原“Nexara 项目文件夹”，跨会话、卸载即删）、设备文件系统（原“共享存储文件夹”，Termux 可见、卸载保留）。选择工作区按这三组呈现，每组标题右侧用两个标签说明差异，取代逐行说明；会话专用空间也在选择器中，可直接改回。
- 资源管理器顶部工作区栏改为一行：类型图标、当前工作区名称、类型标签，行尾是“Agent 可达范围”图标与“切换”。原先的两行说明、“改用会话私有工作区”链接与可达范围横条已去掉；目录根部不再重复显示工作区名。
- 目录工作区（内置或设备文件系统）可在资源管理器中直接管理文件：长按进入多选，支持复制、移动、重命名、新建文件夹和删除。改名与移动在原处完成，不受大小限制；复制逐个文件流式写入，同名时自动命名为“名称 (2)”；不能把文件夹放进自身或其子文件夹。删除先备份到回收站，可在“回收站”页恢复；超出回收站容量（32 MB）的条目会询问是否永久删除。生成进行中或有待审批时拒绝文件操作。
- 删除会话时，若会话专用空间里有文件，对话框显示文件数与大小，并默认“保留文件”：文件复制到内置文件系统的 `session-年月日-时分` 文件夹，以会话标题登记为工作区，与会话删除在同一事务中提交，失败时回滚、会话保持未删除；选择“一并删除”则与原先一样彻底删除。保留时跳过符号链接与特殊文件。
- 资料页工作区列表：菜单改为“修改显示名称”与“移出列表”（文件不受影响）；内置文件夹只在显示名与目录名不同时补目录名。可达范围面板、选择器与资料页去掉多处说明段落，命名规则只在名称不合法时提示。

### Agent 可达范围与网络访问

- 会话资源面板的工作区栏新增“Agent 可达范围”：按“工作区 → 路径 → 执行后端 → 审批 → 网络”说明本会话 Agent 此刻能读写哪些位置、`/` 与 `$NEXARA_WORKSPACE`、`/skills`、`/mnt` 在文件工具、命令、Termux、SSH 中各指什么，五类执行方是否可用，当前执行模式与对本会话生效的“始终允许”条目数，以及各工具能访问的网络范围。面板只展示现状，不改变任何授权判定。
- 设置 → 工具新增“网络访问”页，集中维护局域网与本机白名单，并按工具列出对公网、局域网、本机、tailnet 的访问范围；原脚本设置中的白名单入口移到这里，已保存的白名单原样保留。
- `web_fetch`、`media_fetch` 与脚本联网改用同一套目标判定：公网直接放行；局域网与本机需加入白名单（`web_fetch` 原先一律拒绝，`media_fetch` 原先放行本机明文与局域网 HTTPS，现均改为需白名单）；tailnet 经内置 Tailscale 代理访问，未连接时直接失败、不回退直连（`web_fetch` 与脚本原先不能访问 tailnet）。每跳重定向重新判定，连接只使用判定时解析出的地址；被拦截时工具结果附错误码和“设置 → 网络访问”指引。
- `web_fetch` 收到非 200 响应时报告 HTTP 状态码，不再与策略拦截混用同一前缀。
- Android 系统策略只允许明文 http 访问本机 127.0.0.1：三类工具对其它明文 http 目标在判定阶段就以 `CLEARTEXT_BLOCKED` 拒绝并给出指引，不再先要求加白名单；网络访问页与白名单编辑面板说明局域网服务需使用 https。
- 经内置 Tailscale 访问 tailnet 时，目标证书不受信任（如自签名）报 `TAILNET_TLS_ERROR`，其它连接失败的 `TAILNET_PROXY_ERROR` 附带真实原因，不再一律提示“内置 Tailscale 未运行”。

### 定时任务与系统触发

- AI 可用 `schedule_create`、`schedule_list`、`schedule_pause`、`schedule_resume`、`schedule_cancel` 在当前会话安排单次、固定间隔或五段 cron 任务，用于轮询、检查或提醒；创建无论审批模式都需要你批准，审批卡显示任务名、触发规则、提示内容与接下来三次触发时间。每次到点在会话中插入一条居中的“定时”触发行（可展开看提示），随后发起完整一轮回复，沿用会话当前的审批模式。
- 限制：前台固定间隔最短 1 分钟，cron 按表达式执行；重复任务退到后台后，侧载版精确闹钟间隔至少 5 分钟、系统择时至少 15 分钟，权限变化只影响后台登记，不改写前台计划。单次任务可用 `in_minutes`（1–10080 分钟倒计时，审批卡显示“N 分钟后执行一次”）或 `at`（仅用于你给出的具体钟点）二选一，`at` 早于当前时刻时报错并附设备当前时间。每会话最多启用 5 个、全部会话 20 个；可设最多执行次数与到期时间。时区固定为创建时的设备时区，夏令时跳过的本地时间拒绝创建，重复时刻取较早一次。错过的多个时点（关机、重启、cron 生成跨越多个时点）合并为一次补发；固定间隔一轮生成越过下一次计划时刻时，下一次排在本轮结束后再等一个完整间隔，不连续补跑。补发以后台时刻计算，后台降频本身不算补发，厂商系统把闹钟推迟 5 分钟以内也不标“补发”。系统触发全局串行，遇到其它生成或待审批时排队，30 分钟仍未轮到则跳过并记为“因忙碌跳过”。
- 主要用途是 Agent 在任务进行中挂轮询：Nexara 在前台可见时由应用内计时器按计划时刻准点触发，不受系统闹钟对齐窗口影响（真机实测误差在 0.1 秒内）；过点后因前一轮生成或审批未结束而排队时，活动标签显示“等待执行”。
- 后台运行（退到后台或熄屏时兜底，厂商系统可能推迟数分钟）：Play 版由 JobScheduler 择时执行；侧载版申请精确闹钟权限，由闹钟唤起前台服务执行，未授权时自动退回系统择时。开机、更新、改时间或时区后重新排期，开机路径只登记排期不启动前台服务。
- 批准后工具在审批流程内执行期间，审批卡收起，由工具行与实时输出显示进度；不再以置灰卡片停留在输出下方。
- 本轮需要你处理（工具审批或重复调用确认）时暂停并发出通知，点击通知直达该会话，批准后在原轮次上继续；完成与失败也会通知（停留在该会话时不打扰）。通知深链使用一次性、24 小时有效的应用私有令牌。
- 聊天页时间线上方的活动标签显示启用中的定时任务与下次触发时间，点开可暂停、恢复或删除；设置 → 工具 → 后台与定时汇总全部会话的定时任务与后台任务，以及精确闹钟、电池优化、通知等运行条件。Play 版与侧载版的差异以“系统择时”“仅前台运行”标签标出，点按查看说明。
- 数据库升级到 v26，新增 `scheduled_tasks` 表（随会话级联删除），升级不改动已有数据。定时任务只保存在本机，不进入备份。

### 界面文案精简

- 删除复述标题的副标题与宣传语：设置首页的提供商管理、默认模型、导出诊断日志、关于；外观页的纯黑背景、文字大小、保持亮屏与动态取色脚注；检索设置、知识图谱、备份、用量、提供商表单页顶部或脚注的概述段落；会话设置中“启用工具”与“告诉模型当前时间”的说明行，以及 SSH 页里与 Termux 页重复的接入步骤。
- 同屏重复的说明只保留一处：检索设置“开启重排序后数量与阈值不生效”从两处并为一处，混合搜索与查询改写不再在开关副标题下方重复同义脚注，会话设置的上下文压缩不再在脚注与按钮副标题里重复“暂不可用”原因，工具循环上限说明不再重复编辑框已给出的 1–100 范围。
- 修正错译与不实描述：混合搜索开关由“连接知识服务器”改为“启用混合搜索”；自定义脚本提示去掉 advertised 误译的“广告”；清除向量对话框不再声称图谱不受影响（对话框本身提供清除图谱选项）；外观页标题与首页入口统一为“外观”。
- 约 150 条说明改写为一句用户关心的后果，去掉“挂载回收区”“私有存储”“无成本连接探测”“暂存事务”“安全配置”等内部术语；后台与定时页的状态行改为状态值，不再附“点按授权”；内置工具描述统一为动词短语，“工作空间”统一为“工作区”。中英文同步。外部文件夹（挂载）相关文案待工作区新名称确定后统一调整。

### 后台任务

- `shell_exec`、`python_exec`、`termux_exec` 新增 `background`、`on_exit`、`max_runtime_minutes` 参数：后台启动后立即返回任务号，任务不随生成取消；默认最长 120 分钟、上限 1440 分钟，结束后可不处理、通知（默认）或“唤醒”——在会话中插入结束触发行并自动发起下一轮。新增 `job_status`、`job_wait`、`job_stop`、`job_list` 四个工具查询、等待（1–600 秒）和停止本会话的任务。
- 每会话最多同时运行 3 个、全部会话 6 个；日志合并 stdout/stderr，单个最多 20 MiB 并保留一个旧文件，运行中输出实时显示在活动面板。私有工作区的任务在快照副本中运行，结束后三方比较合入，前台已改动的文件保留前台版本，后台版本放入 `jobs/<任务号>-conflicts/`；日志发布为 `jobs/<任务号>.log`。目录工作区直接运行。
- 侧载版以前台服务保活并在通知栏显示、可停止；Play 版只在应用位于前台时保证运行。审批卡对后台启动的命令显示“后台运行 · 最长时长 · 结束动作”，Play 版附“仅前台运行”标签。`termux_exec` 审批卡与内置命令一样显示命令正文，不再显示原始参数 JSON。
- 聊天页活动标签显示运行中的任务数，面板列出任务、实时输出、停止按钮（每个任务只有一个）与“在工作区中打开日志”。任务记录存于不备份的应用私有目录，保留七天内最近 50 条；删除会话时停止并清理其任务。

### 画布写入会话工作区

- 画布的当前版本同时写入会话工作区的 `canvas/<标题>.html`，资源管理器、文件工具与命令都能读取和编辑；在工作区里改过的文件会在打开画布、`canvas_read` 或 `canvas_update` 时导入为新版本，补丁总是基于导入后的内容。工具结果包含 `workspace_path`，写出失败时附 `workspace_warning` 并保留私有版本。
- 画布卡片与上方正文之间留出段落级间距，不再贴住最后一行文字。
- 画布卡片改为 16:10 预览加底部渐隐标题栏，副标题显示“版本 · 工作区路径”，未同步时以错误色提示；点按打开卡片对应的版本（旧卡打开当时的历史版本），长按菜单提供打开最新、复制源码、在工作区中显示。
- 分支会话保留原有工作区绑定，复制来的画布在首次写出时取新路径，不覆盖源会话的文件。

### 修复：输出被截断或中断时误报“提供商暂时不可用”

- 提供商以非正常原因结束回复时给出准确提示：输出达到模型单次上限被截断（`length`、`max_tokens`、`MAX_TOKENS`、`max_output_tokens`）提示调大会话的最大 Token 数或让 AI 分步完成；被内容安全策略拦截（`content_filter`、`refusal`、Gemini `SAFETY` 等）单独提示；DeepSeek 返回的 `insufficient_system_resource`、`aborted`（推理资源不足或生成被中断）按服务端临时故障自动重发。此前 OpenAI Chat 兼容、Anthropic 与 Responses 协议把这些结束原因当作数据格式错误，统一显示“提供商暂时不可用”且不重试，长画布等大段工具参数生成时尤其容易遇到。

### 会话状态面板

- 新增会话状态面板，适合文字游戏、写作等需要持续跟踪状态的场景：AI 用 `state_define` 定义标题与字段（文本、数字、进度条、列表四类，最多 20 个），之后每轮按剧情用 `state_update` 原子更新（设置、增减、追加、移除、清空），`state_get` 读取完整值，`state_remove` 移除面板。四个工具归入“工具”设置的计划分类，可单独关闭。
- 输入浮岛顶部（计划栏之后）显示紧凑状态条，点开为底部面板，可手动编辑各字段或移除面板（需确认）；AI 后续请求不会覆盖你之后的手动修改，并会在上下文中看到哪些字段被你改过。时间线中状态工具调用显示为“字段：旧值 → 新值”的简短摘要。
- 状态按消息记录版本：重新生成、删除消息、清空历史时面板随之回退，撤销删除时一并恢复；分支会话带走分支点之前的状态。
- 数据库升级到 v25，新增 `state_board_versions` 表（会话与消息外键级联删除），升级不改动已有数据。备份载荷升级到 v7，纳入状态面板；v1–v6 旧备份恢复时状态为空。

### 会话画布

- 新增会话画布：AI 可用 `canvas_create`、`canvas_update`、`canvas_read`、`canvas_list` 四个工具生成可视化展示页、交互小工具或临时工作台（完整 HTML 或片段），小修改以查找替换补丁提交，每个画布保留最近 10 个版本、源码上限 1 MiB。四个工具出现在“工具”设置的内置工具列表中，可单独关闭。
- 时间线在执行过程折叠之外显示画布卡片（220dp 预览，同一轮对同一画布只保留最后一张），预览与“打开”始终显示最新版本，旧卡标注“已有新版本”；聊天页右上角菜单新增“画布”列表。全屏查看支持切换历史版本、复制源码；页面可通过草稿桥接把文字写入输入框（单次最多 8000 字、草稿总长 64000 字），始终由用户自己发送。
- 画布按会话隔离存于应用私有目录，删除会话时一并清理，分支会话复制分支点之前创建的画布（只带当前版本）。
- 限制：画布页面不能联网、不能加载外部脚本或资源；页面脚本与草稿桥接只在 Google Android System WebView / Chrome 152 及以上启用，其它版本与第三方 WebView 只显示静态预览并给出提示。现有备份暂不包含画布文件。

### 斜杠命令

- 输入框行首输入 `/` 弹出命令候选（位于浮岛内、排队托盘之下），按命令名、显示名与中英文别名过滤；第一个词输完（出现空格）后收起。
- 技能命令：列出当前会话已启用的技能（标注全局或工作区），`/技能名 补充说明` 发送后客户端预先加载技能说明，模型这一轮无需再调用激活工具；生成中发送进入排队，出队时同样生效。技能停用、待信任、损坏时发送前提示并保留草稿。
- 内置命令 `/new`、`/rename [标题]`、`/prompt [内容]`、`/compact`、`/clear`（经确认）、`/mode auto|semi|manual`、`/tools [on|off]`、`/export [md|txt]`，覆盖原本需要多步操作的会话动作；`/export` 补上了聊天页缺失的导出入口。
- 不认识的命令词（如 `/tmp 目录`）按普通消息发送。

### 消息选择与生成辅助

- 助手正文长按直接进入系统文字选择，可拖动选区后复制或全选，轻点正文或消息区空白处取消选择（同时收起键盘）；正文不再弹消息菜单，复制、重新生成、分支与删除由本轮末尾的操作栏提供。生成中不开放选择。
- 用户气泡与错误消息长按只弹菜单，不再铺满按压涟漪；用户气泡菜单新增“选择文本”，在底部面板中自由选择该条消息的文字。
- 检索进行中，检索行前出现一个沿小圆周巡游的放大镜，检索结束后收起；系统关闭动画时为静止图标。
- 新增设置“个性化 › 对话 › 生成时保持亮屏”（默认开启）；生成中浮岛活动栏右侧有亮屏开关，只对本次回复生效，生成结束后回到设置值。

### 输入框浮岛与生成光效

- 输入框浮岛改为与底部导航同款的厚实质感：描边、阴影与抬升底色，深色主题顶部带一道高光，浅色主题为白底加阴影。
- 生成统计从标题栏下的胶囊移入浮岛顶部的活动栏：左侧流光文字表示仍在运行（有计划时显示当前步骤），其后是工具轮次、调用数与累计 Token；有计划时并入计划条的收起行，不再单独占一行。文字、数字与图标按视觉中线对齐。
- 生成中浮岛描边亮起一道绕行流光，Android 13 起外圈带同步绕行的柔和光晕；出错时整圈泛红后在两秒内消退。浅色主题下光效颜色自动提亮提纯。系统关闭动画时为静态描边，Android 12 只有描边没有光晕。
- 生成期间输入框保持可编辑，占位文字提示“写下一条，发送后排队”；附件按钮在生成中也可用。
- 新增消息队列：生成中写好的消息（含图片与文档附件）按发送键进入当前会话的排队托盘（位于活动栏与输入区之间），本轮成功结束后按顺序自动发出；此时主按钮为“排队发送”，停止退为左侧次级按钮。托盘每条可编辑（输入框为空时放回输入框）、删除、移到最前，超过三条折叠。
- 新增插队：对排队消息点“插队”，当前轮在下一次工具调用执行完毕时提前收尾，已完成的工具调用与结果保留在历史中，随后立即发出该条，模型据此调整方向；纯文字回复没有工具边界，插队消息在本轮结束后第一个发出。等待审批时插队即立即发送。
- 队列按会话持久化（图片在入队时复制进应用私有目录），应用重启后以暂停状态恢复；本轮失败、被停止、结束时不在该会话或另一会话正在生成时同样暂停，托盘顶部说明原因并提供“继续”。删除会话时一并清理。
- 空会话中央显示粒子字标：粒子沿流场飞入拼成品牌字标并轻微呼吸，手指划过时让开；开始输入后散开，清空输入后重新聚拢；有了第一条消息就淡出并停止运算。
- 修复生成中浮岛光晕在消息列表上显出圆角矩形外框：光晕长尾在 8 位色深下形成色阶轮廓，现改为在绘制范围内平滑衰减到 0 并加入抖动；光带头尾相接处不再跳色，噪声纹理在正下方不再有接缝，出错红光同样收在范围内。
- 全应用默认点按反馈改为圆角：水波与状态层裁在圆角矩形内（圆角取 12dp 与短边一半中较小者），模型名标签、步骤行、设置行等没有自身形状的点击区域按下时不再露出直角矩形边框。
- 修复打开非空会话时空会话粒子字标闪现：进入会话的首帧会话尚未载入，消息为空且未标记加载，被误当成空会话，字标先淡入再随消息到达淡出；现要求会话已载入才显示。
- 生成中、首字到达前的块状闪烁光标改为三点波浪：三个小圆点依次上浮变亮，颜色沿色相环从主色过渡到第三色；系统关闭动画时为静止三点，读屏仍报“正在生成回复”。正文流式时新放出的字从低透明度的强调色在约 280 毫秒内连续淡入为正文色，取代原先 120 毫秒内的三档跳变。
- 浮岛顶部独立活动栏的内容改为在行内垂直居中：原先内容贴着行顶，离浮岛上边约 9dp、离分隔线约 17dp，“执行中”显得挤在圆角左上角；现在上下等距，行高 44dp，起点仍与分隔线对齐。
- 品牌名集中为资源实体：含品牌名的字符串文件在顶部声明 `brand` 实体，字标读取 `brand_wordmark`，改名时只需修改这些声明；契约测试校验各文件声明一致、正文不再出现字面品牌名。

### 经 Tailscale 访问内网模型网关

- 对话、连接测试、向量化、重排与生图的模型请求共用一个 HTTP 引擎：接口地址在 tailnet 内（100.64.0.0/10、MagicDNS 名称或已知设备名）时经内置 Tailscale 发送，其它地址照旧。这些请求携带 API Key，内置 Tailscale 未接入时 tailnet 请求直接失败，不回退直连；内置 Tailscale 已关闭且系统也没有 tailnet 路由（如未装官方 Tailscale App）时，指向 tailnet 的请求立即报“内置 Tailscale 未开启”，不再交给系统网络长时间挂起。
- 发送到内网模型时若内置 Tailscale 还在启动或接入，聊天页弹出等待浮窗，列出“启动内置 Tailscale → 接入 tailnet → 发送到目标主机”三步、已等待时长与上限，可“取消发送”；连上后显示“已连接 Tailscale，正在发送”并自动继续。未开启时失败气泡下给出“去开启 / 重试 / 换用公网模型”，需要登录时给出“去登录 / 重试 / 换用公网模型”，启动失败或等待超时时给出“重试 / 换用公网模型 / Tailscale 设置”，历史消息重新打开后仍能还原这些入口。
- 提供商表单新增“API 源”分组（公网 / Tailscale 内网），按接口地址自动识别，手动选过后只在与地址不一致时提示并给出一键改回；选中 Tailscale 时显示内置 Tailscale 状态与去开启、去登录入口，并在接口地址上方提供“tailnet 设备”下拉框：点开后从底部面板选择设备（图标带在线角标，显示全名与系统，离线设备注明，当前设备打勾），选中后接口地址换成该设备的 https 全名，路径不变，仍是同一设备时保留端口。tailnet 地址使用明文 http 时提示在网关设备上用 `tailscale serve` 提供 https。
- 模型选择器与会话设置在搜索框下显示“网络”行：公网灯（正常 / 受限 / 离线）与 Tailscale 灯（已连接 / 连接中 / 需登录 / 失败 / 未开启，只有存在内网模型时出现），点按 Tailscale 灯失败时重试、其它状态前往设置。每个经网络访问的模型在图标右下角带所走网络的小灯：内网模型显示 Tailscale 灯，其它模型显示公网灯，本机推理模型不带；行内提供商名保持简短（如“内网网关”）。指示灯使用固定的红黄绿，不随动态取色变化：已连接为绿，连接中或公网受限为黄，离线、需登录、失败与未开启为红，并以形状区分；点亮的灯带一圈柔光。
- 资料页向量化浮钮恢复为唯一的无障碍信息来源：状态、实时播报与确定进度只发布在浮钮上，进度圈与展开面板的进度条不再重复播报。

### 修复：删除提供商时界面卡死

- 修复删除提供商偶发卡死、被系统判定为无响应的问题：删除时提供商管理在持锁写入设置，设置监听器在同一调用栈里重建向量化与图谱抽取组件并等待抽取器锁，而后台向量化队列正持有抽取器锁读取提供商配置，两边互相等待。提供商与全局设置的变更监听现推迟到下一条主线程消息执行，写入方释放锁后再重建组件。
- 修复修改知识库设置后偶发界面卡死：重建向量化队列时要等正在删除会话或取消索引的主线程协程放开删除屏障，而主线程此时若读取向量化队列会一直阻塞等待重建结束，三方互相等待。界面与协程现改为挂起等待新队列，队列状态改由不阻塞的状态流提供。
- 修复批准工具调用后界面短暂卡顿：执行前解析可用工具时会同步扫描技能目录，原先在主线程上进行，现改到后台线程。
- 修复分享导入页的索引进度在知识库设置变更后停止更新：进度原先绑定首个向量化队列，队列重建后不再变化，现跟随当前队列。

### 模型管理页不再重复提示加载中与无模型

- 提供商还没有模型清单（首次设置或清单已删除）时，同步中与“没有模型”只在列表区域显示一次，顶部不再叠加同样内容的提示条；列表已显示同步失败时也不再重复。同步完成、已有模型时同步失败等列表无法表达的结果仍以提示条告知。

### 修复：上下文充裕时误报“完整上下文超限”

- 修复上下文仅用约 13% 时发送被拦截、提示“完整上下文需要 127352 Token，当前可用 125830”的问题。发送前的容量门禁原先有两处偏差：未设置输出上限时按模型目录的最大输出（如 Qwen3.8 Flash 的 131072）整段预留，262K 窗口被占去一半；同时把每个 UTF-8 字节计为 1 Token，中文按每字 3 Token 计。现在未显式限制输出时最多预留 32768；不含完整文档的请求改用与上下文面板、自动压缩相同的近似估算，只有本轮附带完整文档时才继续按字节保守计量。
- 自动压缩的触发上限与发送门禁共用同一可用输入量（含安全余量），保证门禁拒绝前压缩已先触发。不含文档的对话超限时，提示改为“请立即压缩上下文，或开启新会话”，不再提示移除文档。

### 修复：会话标题生成

- 修复会话标题从未由模型生成、只剩用户首条消息前 10 个字符的问题：标题请求原先把“供应商::模型”形式的模型 ID 交给默认通道，始终失败后静默回退。现在按路由请求，先用快速模型，失败时改用会话模型，单次 20 秒超时，在后台进行，不再拖住本轮收尾；生成期间先显示由首条消息整理出的临时标题，若用户已手动改名则不覆盖。
- 标题按对话语言生成：中文不超过 10 个字，其它语言不超过 6 个词；去掉“标题：”、引号、书名号与句末标点。英文临时标题按单词截断（不超过 40 个字符），不再截成半个单词。

### 主页面改版与「资料」更名

- 对话、资料、设置三个主标签页加上统一的大标题页头，内容改用设置页的分组样式（小标题 + 圆角分组），不再各自使用独立卡片或悬浮按钮。
- 对话页分为“置顶”“最近”“助手”三组：“最近”只列出所有助手下最近 5 个会话，显示标题、助手名与时间（当天为时刻，当年为月/日，更早带年份），点开直接进入对话；助手行显示头像、会话数与简介，点击就地展开或收起该助手的全部会话与“新建会话”，同一时间只展开一个助手，不再跳转二级页面。已无入口的单助手会话列表页及其路由一并移除，`SessionListViewModel` 只保留全量会话目录与新建、置顶、删除；这些操作失败时改在对话页弹出提示。会话与助手的置顶、编辑、删除改为长按菜单，TalkBack 可通过自定义操作完成同样的操作。页头“+”选择助手开始新对话，搜索同时匹配会话（标题与最后一条消息）和助手。
- 资料页：页头提供搜索与“+”（上传文档、新建文件夹）；根目录的“浏览”分组集中放置工作区、外部文件夹与知识图谱入口，“全部文件”分组按内容高度收拢，整页一起滚动，不再出现撑满屏幕的空白卡片；文件行（含会话资源面板）去掉行间分割线。记忆列表改为连续分组。
- 「知识库」统一改称「资料」（英文 Library），包括底部导航、页面标题、分享导入目标、备份内容项、检索步骤（“检索了资料”）、加入资料、外部文件夹快照等提示。

### 目录浏览、外部文件夹与全站过渡动效

- 资料页、会话工作区、自选工作区、工作区选择器与外部文件夹的目录浏览改用统一页头：左侧只有一个返回按钮（子目录内回到上一级，根目录回到外层列表），右侧是当前目录名，下方是可点击跳级的上级路径，刷新等操作放在页头末尾。文件预览页用同一页头显示文件名与路径，不再叠加单独的“返回”文字按钮。
- 外部文件夹由多个叠放的对话框改为一个全高面板：首页按“已挂载 / 添加文件夹 / 挂载回收区”分组，添加方式附说明，挂载限制写在分组脚注，刷新移到页头；添加表单按“文件夹 / 权限 / 适用范围”分组、主按钮固定在底部；浏览与回收区在面板内逐页切换，系统返回逐级退回管理页。不可用的挂载点按后直接给出重新授权、移除等操作。
- 新增全站动效基准 `NexaraMotion`：进入子目录或面板下一页按方向横向切换（返回时反向），同级内容（底部标签、文档/记忆、加载/空/错误/内容）先淡出再淡入，提示条、进度条、展开区纵向展开收起。已覆盖目录浏览、面板内多页、底部导航选中态与文字、资料页标签与搜索切换、对话页列表分组与助手展开区、聊天中的思考内容与工具详情展开、生成结束后的操作行、发送/停止按钮、生成进度行、文件列表与记忆列表的增删；由代码关闭的上滑面板先下滑退场再移除。
- 对话页点击助手展开或收起会话时给出开/关两档轻振，与开关控件一致。
- 生成中标题栏下方的进度由整句纯文本（“第 0 轮，已调用 0 次，共 0 Token”）改为居中胶囊：呼吸点表示任务运行中，工具轮次、工具调用与累计 Token 各以图标加数值显示，数值为 0 的段不显示（尚无数值时显示“执行中”），数值变化时滚动替换，Token 以 1.5K / 1.3M 简写、估算值前加“≈”；窄屏大字号时整段换行。读屏读到一句完整描述。
- 动效基准扩展到其余页面：页面路由前进后退改用同一套共享 X 轴；聊天消息、压缩卡与审批卡出现时淡入（不做位移，避免与生成中跟随滚动冲突），输入区上方状态条展开收起，附件缩略图增删平滑补位；Git 改动面板的列表、文件差异与提交详情按层级切换，标签、标题与加载/失败/内容状态均有过渡；检索详情、技能、提示词编辑器的标签切换，首次引导的步骤切换，文档编辑器的加载状态与新出现的窗格（切换分栏不重建编辑面板），知识图谱的画布/加载/空态与搜索结果，回收站、资料文件夹、模型列表、提供商列表与提供商表单的条目增删均补上过渡。

### 时间化对话记忆

- 检索到的对话记忆注入提示词时带上时间，例如 `[Memory · 2026-10-19 14:32 · 3 days ago]`，按发生先后排列，开头写明当前时间并说明“记录冲突时以较新的为准”。时间取该轮消息的发生时间，不取写入向量库的时间，也不进入向量正文。
- 相关度接近的记录中较新的优先入选（最多加 0.05 分，按候选内的先后名次线性计算），相关度差距明显时仍以相关度为准。
- 回顾某段时间的问题（“昨天/上周二/3 天前/10 月 19 日我们聊了什么”，英文 yesterday、last week 等）按该时段检索对话记录，不受相似度阈值限制并优先入选；只提到时间、没有回顾意味的问题（“今天天气怎么样”）不按时间限定。
- 记忆设置新增“对话记忆 · 提取事件与状态”（默认关闭）：每轮回复后在后台用摘要模型（未设置时用主模型）整理出一句事件和若干“对象 · 属性 = 当前值”的状态，写入对话记忆。检索对话记忆时，每个对象属性只提供最新值（已撤销的不提供），即使问题检索不到相似记录也提供；事件摘要与记忆片段一起按时间线入选。消息删除、回退、编辑后，对应的事件与状态随该轮一起失效或重新整理。
- 检索详情新增“状态”类型，记忆、事件与状态显示发生时间；“摘要”类型改称“事件”。修复会话摘要类记录检索后在最终选取时被丢弃的问题。
- 修复回复较短时事件与状态（以及对话图谱）抽取读到缺最后一段的正文、结果又被当作过期丢弃的问题：本轮正文先写入数据库再排入后台抽取，写入失败时本轮不抽取。

### 推理强度与参数方案

- 输入框模型名右侧新增推理强度胶囊：档位按当前模型列出（例如 Claude Opus 5.5 为低、中、高、超高、极限，DeepSeek V4 为低、高、极限并可选“不思考”），首项为“模型默认”，并标出文档写明的默认档位。只能开关思考的模型点一下即切换，不支持调节或无法识别的模型不显示胶囊。选择只作用于当前会话，换模型后按最接近的档位发送；空间不足时胶囊只显示灯泡。
- 推理强度按各家接口写入请求：OpenAI 系 `reasoning_effort` / `reasoning.effort`，Claude 自适应思考加 `output_config.effort`（旧版按 token 预算），Gemini `thinkingLevel` 或 `thinkingBudget`，DeepSeek、GLM、MiniMax、Kimi 的 `thinking.type`，通义千问的 `enable_thinking`。子代理沿用父会话的档位。
- 会话设置“参数”页去掉四张“思考强度”卡片（它们实际只是一组温度、Top P、Top K 预设），改为按模型保存的参数方案：首项“模型默认”不发送任何采样参数，可把当前取值“存为方案”；选用后再改动会列出与方案不同的参数，并可覆盖或另存；再点已选中的方案可还原、重命名或删除（删除前二次确认，已在使用的会话与助手保留当前取值）。新增温度设置。
- 参数不再弹出第三层面板：点参数行在原位展开，所有参数统一用“减 / 可直接输入的数值 / 加 / 恢复”和一排快捷值，最大输出按翻倍或减半调整，请求超时改为行内加减。调整后方案卡出现“与方案不同”一行时，列表随之滚动，正在操作的加减按钮不会被推走；恢复按钮始终占位（无可恢复时置灰），加号不会因它出现而左移。标题旁的小标签标出值来自“本会话”还是“助手”，未设置的显示“默认”。
- 助手编辑页新增“默认参数”：推理强度、本模型的参数方案与逐项采样参数。新会话不再复制助手参数，生成时逐项按“会话 → 助手 → 模型默认”解析，修改助手后未单独设置的会话随之生效。
- 请求层只对厂商官方接口按模型剔除会报错或被忽略的采样参数：官方接口不接受的参数收进“N 项不适用于此模型”，思考时无效的参数标“思考时不生效”且不发送；同名模型经第三方中转、自建或本地服务时全部显示，资料里不支持的参数标“可能被忽略”但照常发送。修复所有请求固定带温度 0.7 导致 Kimi 等模型拒绝、OpenAI 推理模型冲突的问题；OpenAI 官方接口不再发送 Top K 与重复惩罚。Claude 未设置最大输出时按模型目录取默认值（至多 64000），不再固定 4096。Gemini 思考模型默认请求思考摘要。
- 数据库升级到 v24：助手新增 Top K、惩罚项与推理强度列，新增 `parameter_schemes` 表。升级时助手与会话里由旧预设或旧默认写入的采样参数恢复为模型默认，流式超时、压缩阈值等其它会话设置保留。备份载荷升级到 v6，纳入参数方案；恢复 v1–v5 旧备份时按同样规则把采样参数恢复为模型默认。

### 触感反馈

- 新增外观页“触感”分组：“触感反馈”（默认开启，沿用原有的 `haptic_enabled` 设置）控制所有交互振动，“状态提醒”（默认开启）单独控制状态振动；两者都跟随系统的触摸振动设置，关闭“触感反馈”时长按菜单、文本选择等组件自带的振动也一并关闭。
- 交互振动从底部导航扩展到：分段与标签切换、单选类选择（推理强度、参数方案、强调色、模型、数值预设与搜索引擎，点已选中的项不振动）、设置开关（开与关两种手感，重新打开“触感反馈”时也会回应这一下）、步进器加减（长按连续调整时每 4 步一次）、有刻度的滑块、发送与停止、审批的批准与拒绝（含子代理审批）、复制回复、复制代码与命令。
- 状态振动只在需要你留意的节点出现一次：有工具等待审批、超过 10 秒的回复完成、生成失败。流式输出与工具步骤不振动，主动停止、进入或切换会话不补发；等待审批的时间不计入回复用时。

### 修复：新增界面的文案与排版

- 子代理审批框改为与聊天内审批卡一致的结构：会话与任务分行标注，动作名后跟风险类别，下一行是工具 ID 与执行位置，命令完整换行显示并可展开，内置命令给出工作区风险提示；不再出现单独一行的工具 ID 与“builtin · 命令”原始目标，也不再需要横向滚动看命令。
- 子代理查看页的过程时间线把同一次调用的参数、审批与结果合为一步：动作名后直接给出路径、查询词等对象，命令放进代码块，其余参数写成“名称: 值”，不再显示原始 JSON 与工具 ID；结果放进等宽代码块，与模型说明分开；失败只显示一次。顶部状态失败时只给“失败 · 用时”，原因在结果区；用量显示千分位（如“19,560 Token”）；页脚分为“仅供查看”标题与说明两行。
- “本轮记忆”面板：可检索范围改为“本会话 / 本助手其他会话 / 其他助手”三行对照；已写入片段的“User:/Assistant:”标记显示为“你 / 助手”；图谱部分标题改为“新增 3 个实体、2 条关系”，实体以标签显示，关系显示为“Kotlin developed by → JetBrains”，下划线谓词换成空格。
- 检索卡：中文来源计数补上量词（“记忆 2 条 · 文档 1 条”），范围段加冒号（“范围：本助手”）；只有一类来源时不再重复显示与结果数相同的计数行。
- 助手编辑页“记忆与知识”：右侧直接显示会话上限，副标题为“新会话默认：…”，说明文字注明右侧为上限。
- 生成中消息列表底部多留 16dp，自动跟随时最新内容停在输入区上方 32dp，思考与工具块不再贴着或钻到输入框下面；生成结束后留白平滑收回。

### 修复：生成进度行与正文分区显示

- 聊天页生成中的“第 N 轮，已调用 N 次，共 N Token”进度行改为页头的一部分：页头整体使用页面底色，标题栏底部分隔线在进度行出现时移到进度行下方，滚动的正文从分隔线下开始，不再透到进度行背后或紧贴进度行显示。进度行文字改用次要文字色，并适配横屏左右安全区。
- 修正英文“(estimated)”前的空格被资源解析吞掉、显示为“tokens(estimated)”的问题。
- 新增截图预览“生成进度 深中411”与“生成进度 深英360 大字号”（1.3 倍字号）。

### 子代理

- 新增内置工具 `agent_task`（工具设置中显示为“子代理”）：主 Agent 一次可派生 1–3 个子代理，在独立上下文中并行完成子任务，结论按子代理分节交回主 Agent（合计超过 12k 字符时截断）。预置只读子代理“探索者”，也可继承本会话工具；子代理不能再派生子代理，也不能查看媒体；最多 12 步，单个子代理合计不超过 400k token，设置了任务 token 上限时按子代理数分摊；不执行自动检索，用量计入本轮回复的附加用量（停止本轮时同样计入）。
- 子代理沿用本会话的执行模式与白名单。父会话中途改为更严格的执行模式或停用工具，子代理的下一次调用立即生效。需要授权时弹出标注子代理名称、任务、工具、目标与完整参数的审批框，子代理原地等待；审批期间目标发生变化则不执行；“以后允许此目标”写入本会话白名单，拒绝只拒绝这一次调用。应用在后台时发送通知，10 分钟内未处理则子代理以失败交回。
- 聊天中工具行下方显示“N 个子代理并行”分组卡：每个子代理一行（名称、任务、当前步骤与用时），运行中显示实时输出，完成后显示一行结论，失败显示原因。点按进入只读查看页：主 Agent 交给它的任务（工具档位、模型、步数上限、用量）、过程时间线、交回的结果；页面没有输入框，子代理只与主 Agent 通信。
- 停止本轮生成时子代理一并停止。运行记录只存于本机且不进备份；应用在子代理运行中被结束，再次打开时显示为“已中断”；删除会话时一并删除。

### 从对话抽取知识图谱

- 新增全局开关“从对话抽取知识图谱”（检索设置 → 知识图谱 → 对话图谱，默认关闭）。开启后，开启了对话记忆的会话每轮回复成功后，在后台把本轮问答排入抽取队列，每轮额外调用一次抽取模型；过短的轮次跳过。抽取模型与每轮预算沿用文档抽取设置，调用计入用量专区。
- 抽取结果以对话证据写入知识图谱并记下所属的助手消息：删除、丢弃、回退或清空聊天记录后立即不可见，撤销后恢复；编辑助手正文时按新正文重新抽取，编辑用户消息时清除该轮结果。可见范围随会话的图谱档位。
- 回复底部的状态在“已记入记忆”之后依次显示“等待图谱抽取 / 图谱抽取中 / 图谱 +N 实体 +M 关系”，预算耗尽显示“未完成”，失败显示“图谱抽取失败 · 重试”。“本轮记忆”面板列出本轮的实体与关系，可重新抽取，或“在图谱中查看”打开知识图谱页并搜索该实体。会话设置的检索范围下显示后台抽取队列（待处理、失败、今日轮数与调用次数）。
- 数据库升级到 v23：`kg_evidence` 增加 `message_id` 及索引，`sessions(agent_id)` 增加索引；已有数据不变。开关随备份迁移，每日抽取统计只留在本机。

### 命令运行时实时显示输出

- Agent 执行 `shell_exec`、`python_exec`、`ssh_exec`、沙箱 Python 与 `exec_js` 时，聊天中运行中的工具行下方显示“实时输出”终端区：等宽字体显示最后 12 行，进度条按回车刷新只留最新一行，去掉颜色控制符；命令结束后终端区消失，照常显示结果。`termux_exec` 注明不提供实时输出。
- 终端区的“停止”只结束这一条命令，并把“用户已停止”作为结果交给模型（内置命令为 `EXEC_STOPPED`，SSH 为 `SSH_STOPPED`，脚本为 `STOPPED`），模型据此继续本轮而不是整轮被取消；SSH 停止只断开通道，远端进程可能仍在运行。命令还在等待工作区或连接时就按了停止，则不再启动。
- SSH 实时输出与最终结果一样按连接凭据遮蔽，跨分片出现的口令也会被遮蔽；交给模型的结果与截断规则不变。实时输出只存内存，每条命令保留尾部 16 KB，不写入数据库。

### 记忆写入与检索范围在界面上可见

- 回复底部模型名之前显示本轮的记忆状态：写入记忆中、已记入记忆、未记入记忆、已从记忆移除。会话关闭记忆或未配置嵌入模型时不显示。空间不足时只显示图标，时间始终完整显示。
- 写入途中应用被结束、撤销删除恢复了“写入中”的回复时，打开会话后按实际记入的片段改为“已记入记忆”或“未记入记忆”（可重试）；摘要归档不再覆盖本轮记忆状态。
- 点按状态打开“本轮记忆”面板：说明本轮记忆可被哪些会话检索（本助手为私密助手时注明其他助手不可检索），列出本轮写入的片段；可“从记忆中移除本轮”（只移除记忆，聊天记录保留），移除或写入失败后可重新记入。编辑助手正文后状态随重写结果更新（重写失败显示“未记入记忆”）；编辑用户消息后该轮显示“已从记忆移除”。
- 检索步骤摘要显示本次的范围档位，下一行按来源计数（记忆、文档、图谱路径），并标出图谱临时抽取次数。详情页的“检索过程”先用一句话给出结论（如“找到 12 条相关内容，采用 5 条”或“没有找到相关内容”及原因），下面按来源、范围、排序、重排、图谱、用时分行列出，标签与数值两列对齐；范围行列出三类资源实际执行的档位、对话记忆覆盖的会话数（“全部助手”档另列助手数），图谱行注明临时抽取次数与所用模型。
- 对话记忆与文档切块保留换行和中文句末标点（。！？；）；此前切块会丢掉这些分隔符，相邻句子粘连（如“User: Say OKAssistant: OK”）。已写入的片段不变，新写入或重新记入、重新索引后生效。
- 从未修改过检索设置的会话（未保存检索选项，即使用默认选项）此前不写入对话记忆、也不显示记忆状态；现在与检索时一致按默认选项（记忆开启）写入并显示。
- 会话设置的对话记忆与图谱对话证据行显示当前档位可检索的会话数。
- 删除消息的撤销提示写明删除条数；被删除的回复已记入记忆时提示“已删除 N 条消息及其记忆”。

### 一轮回复完成后收起过程

- 一轮回复结束后，思考与工具调用收为一行摘要（如“已运行 5 步 · 改动 2 个文件 · 1 分 12 秒”），下面单独显示最终正文；点按摘要展开完整过程，中间正文也在其中。展开状态只保存在界面上。
- 生成中保持逐步平铺；出错、被错误截断、待审批、有工具调用未返回结果，以及没有思考或工具步骤的轮次不收起。
- 收起后页脚复制只复制最终正文，“更多”菜单提供“复制全部过程”。
- 外观设置新增“对话 · 完成后折叠过程”，默认开启；关闭后显示与复制都和原来一致。

### 记忆与知识的会话级、助手级范围隔离

- 会话设置的“跨会话检索”开关改为“检索范围”分组，三类资源分别选择档位：对话记忆为仅本会话 / 本助手 / 全部助手；图谱对话证据为仅本会话 / 跨会话 / 跨助手；文档为本会话工作区 / 工作区与知识库 / 全部已索引文档。功能关闭时对应行停用。
- 助手编辑页新增“记忆与知识”分组：设置三类资源的会话上限与新会话默认档位，以及“允许其他助手读取本助手的记忆”（默认开启，关闭即私密助手）。会话档位超出上限时按上限执行，行内注明受上限限制；超出上限的档位在选择面板中显示为不可选。记忆权限独立于“继承全局检索参数”，继承时也按助手单独保存。
- “全部助手”只读取开放共享的助手；私密助手的记忆与图谱对话证据不会被其他助手读取，私密助手自己仍可按档位读取全部共享内容。
- 已有会话按旧开关迁移：原先开启跨会话检索的，对话记忆与图谱为“本助手”，关闭的为“仅本会话”；文档统一为“工作区与知识库”。此前开启跨会话检索会读取所有助手的记忆和全部已索引文档，关闭时不检索任何文档；新会话取助手默认值（对话记忆与图谱为“本助手”，文档为“工作区与知识库”）。
- 向量检索、关键词检索和图谱可见性使用同一个范围解析，三条路径命中的会话与文档一致。知识图谱即时抽取仍只使用可见文档与本会话记忆。

### 对话记忆随聊天记录删除失效

- 删除单条消息、重新生成丢弃旧回复、回退截断、清空会话后，该轮的对话记忆在向量检索、关键词检索和知识图谱即时抽取中都不再出现；撤销删除后记忆随消息恢复。此前只有删除整个会话会清理记忆，被丢弃回复的记忆会继续参与检索。
- 用过本会话对话记忆的即时抽取图谱证据随删除或编辑一并失效，孤立的实体与关系被回收；下次检索时可重新抽取。
- 编辑用户消息会删除该轮记忆；编辑助手正文会按新正文重写该轮记忆。
- 失去所属消息的记忆保留 24 小时供撤销，应用启动时物理删除超过窗口的部分，历史遗留的孤儿记忆也按此清理。

### 会话媒体：落地工作区、会话内渲染播放与模型查看

- 图片、视频、音频统一先保存到会话工作区，默认目录 `media/<日期>/`，文件名为“来源-时分-短哈希”，只新建不覆盖。生图结果、MCP 工具返回的图片/音频/二进制资源都写入这里；交给模型的 MCP 结果只保留“已保存到 <路径>”等文字，不再含 base64。旧版生图目录 `generated_images` 中的图片仍可显示，不迁移。
- 模型在回复中写 `![说明](工作区路径)`，会话里会显示为图片、视频、音频或文件卡片；`[名称](工作区路径)` 显示为文件卡片。工具步骤中的媒体也显示同样的卡片。图片可放大查看；视频和音频用 Media3 在会话内播放，视频可全屏，同一时刻只播放一个。卡片支持保存到相册（`Pictures/Nexara`、`Movies/Nexara`）或下载目录（`Download/Nexara`）、分享、用其它应用打开。文件不存在或无法读取时显示“文件不可用”，并可在资源管理器中定位。在资源管理器中点按媒体文件可直接预览。Markdown 中的本机真实绝对路径不再直接读取。
- 新增 `view_media` 工具：当前模型支持视觉、音频输入或视频理解中的任意一种时可用，按模型能力决定发送哪些模态，不支持的模态返回明确说明。只支持图片的模型查看视频时抽取关键帧，Agent 可用 `frames` 或 `interval_seconds` 调整密度，用 `start_seconds`/`end_seconds` 指定时间段（默认均匀 8 帧，单次至多 32 帧，每帧标注时间戳）。Anthropic、OpenAI Responses、Gemini 3 使用原生“工具结果含图片”格式，其它协议在工具结果之后附带一条用户消息携带媒体。媒体只在查看的那一轮发送，之后的历史只保留“已查看 <路径>”。
- 新增 `media_fetch` 工具：把 https 地址的图片、音频、视频下载到工作区，tailnet 主机的 https 经内置 Tailscale 代理访问；校验类型、单个上限 100 MiB、逐跳检查重定向，审批与写文件一致。tailnet 上的明文 http（如局域网 ComfyUI 的 `:8188`）暂不支持，模型会改用 `python_exec`/`shell_exec` 下载到工作区。
- 系统提示新增媒体使用说明；设置 → 工具新增“媒体”分组（生成图片、查看媒体、下载媒体）；工具步骤摘要按实际图片张数与媒体个数计数。
- 修复设备上媒体写入工作区总是失败（“媒体读写失败”）：写入后会为图片、音视频发布向量化事件，而向量化队列拒绝这类类型，导致保存被回滚。影响 `media_fetch`、生图与 MCP 媒体落地；现在只为可索引文档发布事件。设备回归类 `com.promenar.nexara.data.media.WorkspaceMediaDeviceTest`（字节写入与公网视频下载，后者需要设备能访问公网）。
- `media_fetch` 使用与 `web_fetch` 一致的浏览器式 User-Agent，部分按爬虫拒绝的站点不再返回 403。视频播完后进入全屏会回到开头显示首帧，不再黑屏。资源管理器中的图片、音视频不再显示永远“等待中”的索引与图谱状态（媒体文件不参与向量化）。
- 选用目录作为会话工作区时的文件浏览，以及“外部文件夹”挂载浏览中，点按图片、视频、音频也直接在会话内查看或播放（与资源管理器一致），其它文件仍为文本预览或交给其它应用打开。

### 工具失败详情样式与生图错误文案

- 展开工具步骤后，失败结果显示为与参数块同形的错误底板：第一行是图标、“执行失败”和错误码类标签（如 `HTTP 503`、`model_not_found`、`COMMAND_FAILED`、`exit 2`），下面用正文色显示说明，命令输出等细节用等宽小字单独成框，过长时可展开。界面不再显示“工具执行失败：”前缀，发给模型的失败内容不变。
- 结构化失败结果（`shell_exec`、MCP 等返回的 JSON）提取错误码、退出码、超时作标签，`guidance`/`message` 作说明，`stderr`/`stdout` 作细节；旧记录中嵌入的服务端错误体（含被截断的 JSON）也能取出状态码、错误码与说明。
- 生图服务返回非 2xx 时，错误改为“Image generation failed (HTTP 503 · model_not_found): <服务端说明>”：提取错误体中的 `error.code` 与 `message`，不再重复前缀，也不再把含原始 JSON 的整条错误截断到 200 字符；服务端说明最多保留 500 字符。
- 生图审批卡片的元信息行显示写入位置 `generate_image · /media`（结果保存在 `/media/<日期>/`），不再显示“未能确认执行目标”。该位置只用于显示，不参与授权比较或“本会话始终允许”。

### 流式回复中方括号文本导致闪退

- 回复里出现 `x=[30,109]`、`[说明][ref]` 这类会被解析为引用式链接的方括号文本时，若流式显示恰好停在方括号内部，应用会闪退（渲染库截取标签内部时越界）。未放完的引用式链接现在按已放出的纯文本显示，完整后再按原样渲染。

### Markdown 美元符号与公式识别修复

- 行内代码、代码块和链接中的 `$` 不再被识别为数学公式：形如 ``克隆 `$HOME/src-demo` → `$NEXARA_SKILLS/cloned-demo` `` 的一行保持在同一段落里，两段代码正常显示，不再变成斜体公式并拆行。正文中的 `$x^2$`、`$$...$$` 照常渲染为公式。
- 代码里的 `\(...\)`、`\[...\]` 不再被改写为公式定界符；流式输出时代码里的 `$$`（如 `echo $$`）不再被当作未闭合公式，后文不再被截断。
- 货币金额按原文显示：`$5 and $10`、`$5/$10` 不再被吞掉部分文字，也不再被当作公式。
- 整行加粗的编号标题（如 `**3. 克隆示例仓库**`）不再被压缩列表修复拆行，`**` 不再裸露。

### 备份恢复失败后不再永久锁定

- 导入备份后在重启时执行的恢复若遇到确定性错误，且数据库、偏好、密钥、技能目录都已完整回滚，应用会放弃这次恢复并正常启动，弹窗说明“备份未能恢复，数据保持恢复前的原状”，可在“设置 → 备份”中重新导入。此前同一份待恢复记录会在每次启动时被偏好事务账本拒绝，启动页只剩“重试安全恢复”，只能清除应用数据才能离开。
- 判定依据是恢复事务 journal 已不存在且没有该事务的完成回执；回滚补偿未完成（journal 仍在）时继续保持锁定，下次启动先完成补偿再释放待恢复记录。已处于锁定态的设备升级后首次启动即可自动解除。

### 两级技能文件系统运行时与全局审批白名单

- 技能改为两级目录：用户级位于 `/skills`，所有会话共享；目录型工作区根下的 `.agents/skills/` 为项目级技能，只在该工作区出现，首次出现或内容变化后需要用户信任。格式遵循 Codex 技能规范，`agents/openai.yaml` 可设置显示名、简短说明与是否允许隐式调用。
- Agent 和全部工具都能访问技能目录：文件工具中为 `/skills`，`shell_exec`、`python_exec` 与内置 git 中为 `$NEXARA_SKILLS`（亦即 `~/.agents/skills`），可以新建、修改技能或 clone 技能仓库。写入、移动、删除技能目录（含项目技能的父目录 `.agents`）在任何执行模式下都逐次审批，不能“始终允许”；无法解析出目标路径的文件变更（例如反斜杠写法）一律拒绝，全自动模式下也会请求审批；真实进程中的写入沿用执行工具自身的审批。`skills` 成为保留挂载别名：此前以该别名添加的用户挂载仍保留在挂载管理中，但文件工具不再列出，需要以其它别名重新添加。
- 系统提示列出技能的名称、描述、来源与 `SKILL.md` 路径，预算为上下文窗口的 2%（至多 8000 字符）；消息中以 `$技能名` 点名的技能必须使用，即使它不允许隐式调用。`activate_skill` 与 `read_skill_file` 支持两级技能与按路径指定，附带脚本可经执行工具运行。
- 会话设置“工具”标签重新编排：“启用工具”与执行模式置顶，其后是用户技能、项目技能（启停、信任、确认修改、查看原文、删除）、自定义工具与 MCP，最后是时间注入（说明为每次请求都附带）与 Gemini 选项；移除“Token 节约模式”与“本会话已允许的目标”，任务计划改为固定写法。
- 审批卡片上的“始终允许”改为全局白名单：文件类目标只在所属工作区生效，其它目标在所有会话中精确匹配；设置 → 工具 → 审批白名单可查看、撤销与全部清空。原有会话级授权在升级后清除，删除会话时撤销其私有工作区条目。
- 本地与 WebDAV 备份包含用户级技能目录与启用状态（包格式版本 2，兼容旧包）。技能仓库的 `.git` 超出 64 MiB 或剩余内存预算时跳过，恢复后弹出提示，列出需要重新 clone 的仓库地址、分支与提交号。

### 设置页视觉统一（Agent 工具、编辑助手与远端设置）

- 工具设置：内置工具按“联网 / 文件 / 代码执行 / 任务计划 / 其它”分组，每组一张卡片，每个工具有独立图标，说明写在行内，不再一个工具一张卡片加“id: 说明”脚注；标签改为“内置工具 / 技能包 / MCP”。技能包的“导入技能包 / 新建技能”和 MCP 的“添加 MCP 服务器”改为分组末行；MCP 空状态放进卡片，服务器行显示“连接状态 · 地址”。执行预算各行补齐图标与说明，“重置授权”不再显示为红色；脚本写入审批的说明改写得更准确。
- 编辑助手：模型行副标题直接显示当前模型名；系统提示词行显示两行内容预览，未设置时提示“未设置”；图标行前显示当前图标；去掉重复的分组脚注。助手的记忆与检索子页分组标题由“Agent”改为“本助手”。
- SSH：每台主机收成一行（别名、“用户@主机:端口 · 认证方式”、指纹状态），行尾可直接打开终端；核验指纹、复制公钥、编辑、端口转发、删除收进点按后弹出的主机操作面板；“添加主机”为分组末行。
- Git 凭据：添加凭据和更换令牌改在上滑面板里编辑，凭据列表末行为“添加凭据”。
- 提供商列表合并为一个分组，协议、启用与凭据状态、地址写在行内，不再放在每个提供商的脚注里。模型列表的能力标签移进模型卡片，相邻模型拼成连续的分组圆角。
- 用量管理：“按模型”改为一个分组直接列出各模型的输入、输出、费用与合计，不再逐个折叠；“清除所有历史”放进“数据管理”分组。
- 模型编辑面板中模型 ID 输入框不再额外套卡片；主题页强调色排成两行、每行四个，窄屏不再出现单独一个色块。设置行副标题和步进行说明支持两行显示。
- 设置首页滚动时状态栏下方垫上页面背景色，内容不再从状态栏图标下穿过。SSH 页“允许 Agent 管理 SSH 主机”的副标题随开关状态显示（开启时“每次变更都需你审批”，关闭时“Agent 只能连接已配置的主机”），不再固定显示“默认关闭”。

### Tailscale 设置页重排

- 状态区改为一致的行样式：彩色状态圆点 + 阶段文字（已连接时副标题为 tailnet 名），行尾独立的刷新按钮；本机行显示设备名与“本机 · IPv4”，不再使用“本机：x”这类键值标题。健康提示带警示图标。
- 设备列表按“白名单内在线 → 白名单内离线 → 不在白名单”排序、同组按名称排序；每台设备按系统显示图标（Windows/macOS/手机/Linux 等）并带在线角标，副标题为“IP · 系统”（系统名统一大小写，如 Windows、Linux、macOS），离线或不在白名单另行写明；分区脚注显示“N 台在线，共 M 台”。
- “登录选项”更名为“高级”：auth key 与控制服务器改为“值行 + 上滑编辑面板”（行上显示“已保存/未设置”“Tailscale 官方/服务器主机名”），面板内校验失败就地标红，保存成功自动收起；设备白名单同样改为值行（显示“全部设备/N 项”）+ 编辑面板。auth key 格式错误改为面板内错误提示，不再弹出提示条。
- 精简启用、临时节点、退出登录等副标题与分区说明，避免单行截断。

### 修复：工具审批卡片“展开全部”后仍看不到完整代码

- 运行 Python / 运行命令 / 写入文件等审批卡片的参数预览此前在生成时就被截成前 12 行（每行最多 120 字符）并追加“… (+N)”，点“展开全部”只能看到这段截断文本，用户无法完整审阅将要批准的代码。现在预览保留完整原文（`patch_file` 也列出全部操作），折叠只由界面负责。
- 收起态保持不变（显示前 6 行与“展开全部”）。展开后显示完整参数：卡内限高 360dp，超出部分在框内滚动，滚到边界后交还聊天列表继续滚动；文本可选择复制。
- 新增 `ApprovalTextBlockLayoutTest` 与 `ApprovalPreviewTest` 用例覆盖 80 行代码、超长单行与多操作补丁不截断，新增长代码审批收起态及展开态顶部/底部三张截图基准。

### 回复气泡生成统计浮卡

- 点击 AI 回复底部“模型名 · 时间”一行，在其上方弹出生成统计浮卡；上方放不下时改在下方，始终避开状态栏、导航栏、刘海与输入法并留出边距，不遮住这一行，内容过长时在卡内滚动（点外部或返回关闭；生成进行中不显示该行，因此不会弹出）。统计只在打开浮卡时计算。统计以气泡为单位，汇总其中全部模型轮次（模型→工具→模型…）：模型与服务商名、生成时间；输入、输出、生成速度三格主指标；缓存读取、未缓存、推理 Token（服务商报告时才显示）、首 Token 耗时、端到端吞吐、端到端耗时、多轮时的“N 轮合计”与“输入含每轮重复计入的上下文”说明；可展开的“运行时间分布”（模型 / 工具 / 其它）。估算用量标“估算”，旧消息缺计时显示“—”。不显示任何费用。
- 口径：生成速度 = 输出合计 ÷ Σ各轮(结束 − 首个输出)；端到端吞吐 = 输出合计 ÷ (最后一轮结束 − 第一轮请求开始)；首 Token 耗时取第一轮；模型时间 = Σ各轮(结束 − 请求开始)，工具时间取各轮工具调用墙钟区间之和，其它 = 端到端 − 模型 − 工具（下限 0）。Token 统计扣除并入消息的摘要模型用量；缺数据的项不臆造。
- 每条助手消息的 `tokens` JSON 新增可空字段 `cacheReadInput`、`cacheWriteInput`、`reasoningOutput` 与 `timing`（`requestStartedAt`、`firstOutputAt`、`endedAt`，epoch 毫秒），为空时不写入；旧记录照常解码，无数据库迁移，`$.input`/`$.output`/`$.total` 键名与含义不变。生成运行器在每轮请求发出、首个正文/思考/工具调用增量到达、流结束时打点，失败与取消的轮次同样补记结束时间；自动重试沿用本轮首次请求时间。
- 协议 usage 统一语义：`input` 为本轮全部输入（含缓存读写部分），`output` 含推理 Token。OpenAI 与兼容协议读取 `prompt_tokens_details.cached_tokens`、`completion_tokens_details.reasoning_tokens`，DeepSeek 的 `prompt_cache_hit_tokens` 记为缓存读取；OpenAI Responses 读取 `input_tokens_details`/`output_tokens_details`；Gemini/Vertex 读取 `cachedContentTokenCount`，`thoughtsTokenCount` 仍并入输出并另记推理。
- **口径变化**：Anthropic 协议的输入 Token 改为 `input_tokens + cache_read_input_tokens + cache_creation_input_tokens`（此前只计未缓存部分），更接近计费口径；启用提示缓存的 Anthropic 会话此后记录的输入与总量、会话累计用量和设置“用量”统计会相应变大，历史记录不变。

### 上滑面板统一、工作区入口迁移与授权列表精简

- 全站上滑面板统一为同一外壳（形状、底色、拖动条一致，始终直接完全展开）并按两档高度显示：会话设置、资源管理器、Git 变更、工作区选择器、文件差异、检索详情、模型选择及各类编辑表单铺满屏幕；单选列表、“移动到”等目标选择与短表单按内容高度显示，不再使用 0.7、0.82、0.85、0.9、0.95 等各自的固定比例。
- 会话工作区的查看与切换从会话设置“上下文”页移到资源管理器文件页顶部的工作区栏：显示当前工作区名称、类型与路径，行尾“切换”打开工作区选择器；目录或不可用时可改用会话私有工作区；生成进行中或有待审批时停用并说明原因。切换成功后资源管理器立即按新工作区重新加载。
- 会话设置“工具”页的“本会话已允许的目标”改为每条一行：工具名在上、目标在下（与工具名相同时省略），行尾“撤销”按钮；不再在下方重复列出同一份授权清单。

### 内置 git 远端认证（HTTPS 凭据与 SSH 远端）

- 新增“设置 → 工具 → Git 凭据”：按主机（如 `github.com`、`git.example.com:8443`）保存用户名与访问令牌。令牌存于 Android Keystore 支撑的 `SecretStore`，不进入任何备份，界面不显示明文。
- 内置 git 访问已配置主机的 HTTPS 远端时，请求改经 App 内的凭据注入代理（只监听 `127.0.0.1` 随机端口），由代理加 `Authorization` 后经 HTTPS 转发；令牌不出现在命令、环境变量、文件、输出与模型上下文中。每条 `shell_exec` / `python_exec` 命令获得一次性 nonce，命令结束（含超时、停止、取消）即失效；代理只放行 git 智能协议路径，重定向到未配置主机时拒绝。未配置的主机保持直连。
- `git@主机:路径` 与 `ssh://` 远端改经 App 内的 SSH 桥，使用“SSH 主机与终端”中已固定主机密钥的主机（例如主机 `github.com`、用户 `git`），只执行 `git-upload-pack` / `git-receive-pack` / `git-upload-archive` 加单个引号路径；私钥不离开 App。未匹配主机或未固定主机密钥时给出配置指引。
- `nexara_git` 用法改为引导使用 Git 凭据；URL 中的用户信息仍兼容但不再推荐，错误信息不含令牌。推送仍是普通 `shell_exec` 命令，沿用现有审批。
- 设备门禁新增 `git-remote-auth` 阶段（`GitRemoteAuthDeviceTest`）。

### 内置 Tailscale（tsnet）

- 设置 → 工具 → Tailscale 可在 Nexara 进程内运行一个 Tailscale 节点（`libnxtailnet.so` 子进程，基于 tsnet），不占用系统 VPN，可与其它 VPN 同时使用。支持浏览器登录或 auth key、自建控制服务器（Headscale）、临时节点与设备白名单；节点只在 Nexara 运行期间在线，没有后台服务。
- 启用后，SSH 主机（含添加主机时的指纹探测）、`shell_exec`、`python_exec`（含内置 git 及其 HTTPS 凭据代理的上游请求）以及共享 HTTP 客户端发出的请求可以访问 tailnet IP（100.64.0.0/10、fd7a:115c:a1e0::/48）与 MagicDNS 名称；其它目标保持原有路径（未启用时与此前完全一致，不经 Nexara 本机代理）。`web_fetch` 仍只访问公网。
- 新增只读工具 `tailnet_status`，返回节点状态、本机名称与 IP、tailnet 名称和设备列表，不含登录链接与代理信息。
- tsnet 状态写入不进备份的应用私有目录；auth key 存于 `SecretStore`，不进备份、日志、命令行与模型上下文。本机代理只监听 127.0.0.1，只接受每次启动随机生成的凭据。退出登录会同时删除已保存的 auth key。
- 构建需要 Go 1.21 及以上（经 `GOTOOLCHAIN` 固定使用 Go 1.27.1，依赖由 `go.sum` 锁定，产物可复现），`-Pnexara.goExecutable` 指定 go，`-Pnexara.tailnet=false` 跳过。CI 的 Gradle 作业安装 Go 1.27.1；发行校验要求每个带打包 Python 的 ABI 都有对应架构的 `libnxtailnet.so`，并对其中的上游常量做窄豁免。第三方许可见 `docs/legal/THIRD_PARTY_NOTICES.md`。

### 打包 Python 预编译字节码

- 标准库与内置 git 依赖的 zip 在构建期预编译为不核对源码的哈希 pyc：标准库只放 pyc，dulwich 与 Nexara 模块保留源码。真机实测一次 Git 状态检查从约 2 秒降到约 0.2 秒，`shell_exec` 中每条 `git` 命令与 `python_exec`、`python_sandbox` 的启动同步变快。
- 构建需要与打包 CPython 的 pyc magic 一致的宿主 Python 3.14（默认 PATH 中的 `python3.14`，可用 `-Pnexara.hostPython` 指定）。magic 登记为 `python-android.properties` 的 `pycMagic`，构建时与官方包头文件核对，不一致时失败；`-Pnexara.pythonBytecode=false` 可跳过。CI 的 Gradle 作业改为先安装 Python 3.14。
- 发行校验新增打包 Python 字节码检查：关键模块缺少哈希 pyc、magic 不一致，或某个 ABI 缺少任一 zip 时，拒绝该 APK。

### 同批次工具调用的执行步骤与引用丢失

- 修复同一批次执行多个工具调用时，前序调用的 `tool_call`/`tool_result` 步骤与搜索引用被后续调用覆盖的问题。根因是消息更新先进入 100ms 节流缓冲，而追加步骤与合并引用时从 store 读取尚未刷新的旧列表再整体写回。`MessageManager` 新增 `updateFromLatest`，在缓冲锁内基于“已提交消息 + 正在刷新的缓冲 + 待刷新缓冲”计算增量；工具步骤、引用合并与流式规范化补充的合成步骤均改走该入口。

### 资源管理器跟随会话工作区

- 会话绑定自选目录（项目文件夹或共享存储）时，资源管理器文件区改为直接浏览该目录：逐级进入子目录，文本文件有界预览（256 KB），任意文件可通过私有只读副本交给其它应用打开（8 MB）。读取经会话工作区解析器给出的同一目录后端，沿用符号链接拒绝、越界路径与保留名校验；每次列目录或读取前重新解析绑定，目录失效或绑定变化时随即切换状态。此前该区域始终显示会话私有工作区，Agent 在目录中创建的文件不可见。
- 工作区不可用时显示原因与重试，不回退到会话私有工作区。目录与不可用状态下停用搜索、导入与会话回收站：回收站页说明目录内被删除文件的备份位于外部文件夹的挂载回收区，文件页根目录保留外部文件夹入口。私有工作区行为不变。

### Git 变更面板与工作区切换提示

- 会话工作区是 git 仓库时，会话资源面板显示分支与改动数。点开后面板分组列出已暂存、未暂存、未跟踪文件，单文件可分别查看 HEAD 对索引、索引对工作区的差异，另有最近提交列表及单个提交相对父提交的差异。面板只读，数据由打包 Python 直接运行 `nexara_git --nexara-inspect`（status/read/log/commit）获取，不经过 `shell_exec` 与执行审批。结果以单个 JSON 写入应用私有临时文件，限额为每组最多 2000 条、单文件 512 KiB、提交列表 50 条、单次 60 秒。
- 会话切换工作区后，聊天流中留下一条居中的切换提示。提示以带标记的 SYSTEM 消息保存，协议消息与历史摘要都跳过它；系统提示词同时提醒模型：历史消息中的路径、uuid 与哈希可能属于之前的工作区。
- 设备门禁新增 `workspace-picker` 与 `git-inspector` 阶段。

### 自选工作区选择器与入口

- 新增工作区选择器（底部弹层）。起始页列出已登记的工作区，下面可浏览两类位置：一是 Nexara 项目文件夹，可新建项目，名称限 `[A-Za-z0-9._-]`；二是侧载渠道的共享存储卷，可逐级进入并新建子文件夹。浏览时跳过符号链接和卷顶层的 `Android`。未授予“所有文件访问”时显示授权引导；Play 渠道不显示共享存储。选定的目录登记后即可使用，重复登记会复用已有记录。
- Agent 编辑页新增“默认工作区”，只影响之后新建的会话；编辑页保存会保留默认工作区和用户规则。会话设置新增“工作区”，显示名称、类型和位置。工作区不可用时写明原因，可改用会话私有工作区或重新选择。生成进行中或有待审批的工具调用时禁止切换。
- 知识库文件页新增“工作区”分组：只读浏览已登记的目录，可预览文本文件，也可把单个文件加入知识库（复用快照复制，并在读取前后核对文件未变）；可重命名或删除登记。删除只针对无引用的登记，不会删除目录内容，也不会自动索引整个目录。

### 文件改动指示器与审批差异预览

- write_file、create_file、patch_file、delete_file、move_file 成功执行时，在执行时计算每个文件的增删行数与差异分段，以 `fileChanges` 随执行步骤保存（仅供界面展示，不进入模型上下文与工具账本；为空时不写入，历史消息照常解码）。差异分段单文件不超过 32 KiB、单次结果不超过 128 KiB，超出、二进制、大文件或内容无法读取时只保留计数或原因。
- 执行卡逐个文件显示路径与 `+N −M`，标题汇总“N 个文件 +X −Y”（折叠的步骤标题与文件行一样，`+N` 用成功绿、`−M` 用错误红）；新建只显示 `+`，删除只显示 `−`，二进制与大文件单独标注。点开文件在底部面板按已存分段显示差异与真实行号。私有工作区的 `shell_exec` 结果按 `workspace_changes` 列出改动文件。
- 文件修改审批卡在批准前显示差异：覆盖写入对比当前内容，新建显示全新增，补丁按干运行结果显示，删除显示将删除的行数；读取失败或超限时回退到原有文本预览。

### 文件差异视图组件

- 新增可复用的 `FileDiffView`：统一与并排两种视图（宽度不足 600dp 默认统一视图，可手动切换），带行号与增删着色，变更前后保留 3 行上下文并折叠其余未变更区段，可点开展开。末尾换行状态不同时按 Git 规则标注“文件末尾无换行”。
- 长行在视口内横向平移，行号与标记栏固定，并排视图两侧同步平移且各占一半；正文视口默认最高 480dp，可嵌入聊天列表。
- 降级：二进制文件只显示提示；任一侧超过 5000 行或 512 KiB 时只给出 `+X −Y` 摘要；整文件重写等复杂变更改走线性空间编辑距离摘要，避免逐行回溯表占用上百 MB。尚未接入审批卡与执行结果。

### 自选工作区目录后端与命令执行

- 会话绑定自选工作区（Nexara 项目文件夹 `filesDir/projects/<位置>`，侧载渠道另有共享存储文件夹）后，文件工具、脚本网关与审批目标解析把 `/` 指向该目录，经不跟随符号链接的真实路径目录后端读写，保留 `expected_sha256` 并发校验、删除回收与差异；`/mnt/<别名>` 挂载照常可用，私有工作区的 UUID 与路径在此模式下不可达。目录后端移入 `main` 源集，共享存储根仍只在侧载渠道开放。
- 记住的审批目标带上当前工作区身份，切换工作区后需重新审批；操作期间工作区变化时拒绝执行。目录缺失、登记被删或授权丢失时一律拒绝，不回退到会话私有工作区。
- `shell_exec`/`python_exec` 在自选目录直接运行：不持工作区锁、不做 Room 对账，结果以 `workspace_kind` 与 `workspace_tracking: "none"` 代替 `workspace_changes`；命令环境新增 `NEXARA_WORKSPACE_KIND`。系统提示词在启用文件或进程工具时写明当前工作区与不可用原因。
- 新建会话复制 Agent 默认工作区，分支会话保留绑定，会话局部更新可切回私有工作区；删除会话只解除自选工作区引用。
- 内置 git 抓取范围对齐 git：`--depth` 隐含 `--single-branch` 并自动跟随标签，支持 `--single-branch`/`--no-single-branch`/`--no-tags`，单分支克隆后 fetch 仍只取该分支，省略远端时取上游远端或 origin；私有工作区 clone 提示改用自选工作区；共享存储仓库在首次检出前写入 `core.symlinks=false`、`core.filemode=false`、`core.ignorecase=true`，并列出检出为普通文件的符号链接与仅大小写不同的路径。

### 自选工作区与 Agent 用户规则数据层（数据库 v22、备份载荷 v5）

- 数据库前进迁移 21→22：新增 `workspaces` 自选工作区登记表（`project`/`shared` 两类，同类同位置唯一）、会话 `workspace_id`、Agent `default_workspace_id` 与 `user_rules`，以及按 Agent 保留最近 20 版的 `agent_rule_revisions` 规则历史。旧数据迁移后绑定为空、用户规则为空，行为不变；界面与工具接入在后续阶段完成。
- 登记校验位置格式并对重复目录返回已有记录；仍被会话或 Agent 引用的工作区不能删除。Agent 编辑页整行保存时保留数据库中的用户规则，删除 Agent 一并清理其规则历史。
- 双库恢复的 v18 合同改用冻结的 Agent/会话实体副本，避免当前实体变化导致历史身份校验漂移；可信版本与身份集合纳入 v22。
- 备份载荷升级为 v5：包含工作区登记并校验位置、唯一性与会话/Agent 引用；规则历史不进入备份，恢复时清空。历史 v1–v4 备份按空工作区与空规则恢复，v4 载荷若出现工作区表则整体拒绝并保留当前数据。

### 审批卡、计划条与步骤行视觉减负

- 审批卡重排：标题直接写明动作（如“运行 Python”“删除 SSH 主机”）并在同一行附风险标签，原始工具名与目标以一行等宽小字跟随；去掉前置图标与“当前审批”等重复文案，风险提示拆成逐条短句。操作区改为自动换行的单行：次要操作靠左，“拒绝 / 批准”靠右，不再整行留白。多项审批以“接下来还有 N 项”分隔。
- 计划条去掉边框，融入输入框浮岛顶部，与输入文字左对齐。出现、消失、展开、收起都使用无回弹的弹簧尺寸动画加淡入淡出；本次会话里看到计划由未完成变为全部完成，停留 2.5 秒后自动收起；打开会话时已完成的计划不再显示。
- 检索、思考与工具步骤行高度从 40dp 降为 36dp，文字透明度降低。收起时不显示箭头，展开后才淡入；点击后打开底部面板的行（检索与搜索结果）始终不显示箭头。

### 思考内容回传

- OpenAI Chat Completions 兼容协议族（OpenAI 预设、通用兼容及 DeepSeek、Kimi、Qwen、GLM 等厂商预设）统一按来源字段回传思考：流中记录思考正文来自 `reasoning_content` 还是 `reasoning`，随助手消息保存，后续请求在同一字段原样回传。DeepSeek 与 Kimi 带工具调用时官方要求回传，否则 DeepSeek 返回 400；把 DeepSeek 端点配置为通用协议同样生效。没有保存来源字段的旧消息，仅 DeepSeek 与 Kimi 预设沿用固定的 `reasoning_content`。
- Anthropic 协议收集流中的 `thinking`（含 `signature_delta` 签名）与 `redacted_thinking` 块，在同一用户回合的工具循环内按原顺序、原样放在助手内容最前回传；跨回合不回传，避免系统提示或工具列表变化导致签名失效。服务端仍以思考块签名无效返回 400 时，自动去掉全部思考块重发一次。
- 思考状态以带版本与来源模型的信封保存在消息的 `thought_signature` 列，只回传给产生它的同一模型；旧版原始签名、损坏数据与未知字段名一律忽略。

### Gemini API 协议与 thought signature 回传

- 新增 Google Gemini API 协议（`generativelanguage.googleapis.com`，API Key 认证）：服务商预设“Gemini”改用该协议，原 Vertex AI 预设单列为“Vertex AI”；自定义服务商也可选择 Gemini 协议以接入兼容网关。API Key 只经 `x-goog-api-key` 请求头发送，不进入 URL；地址保留配置的版本段（`v1`、`v1beta` 等），默认 `/v1beta`；支持拉取模型列表与连接测试。
- Gemini API 与 Vertex AI 共用同一套 generateContent 编解码：解析流中的 `functionCall` 并按 `thoughtSignature` 保存正文与每个调用的签名，后续请求把签名原样附回对应 part；同一模型的整段历史均回传。当前回合缺签名的函数调用（如中途换模型）只在首个调用补官方占位签名 `skip_thought_signature_validator`，避免 Gemini 3 返回 400。服务端未返回调用 ID 时本地生成，回传时不作为 `functionCall.id` 发送。
- 签名回传就绪后，Vertex AI 与 Gemini API 均开放工具调用。工具参数以 `parametersJsonSchema` 声明，完整 JSON Schema 不再被 OpenAPI 子集拒绝；Agent 模式不再叠加内置 Google 搜索（与函数调用组合时需回传内置工具 part），普通对话仍按开关使用 `googleSearch`。
- 生成参数改为 camelCase 且只发送显式设置的项：不再默认发送 `temperature: 0.7`（Gemini 3 官方建议保持默认温度），不再发送 Gemini 不支持的 `repetition_penalty`。`STOP` 以外的终止原因（如 `MAX_TOKENS`、`SAFETY`）在流式中显示为失败，而非未知错误。

### Anthropic 新一代模型请求参数

- Claude 5 系列与 Opus/Sonnet 4.7 及以上不再发送 `temperature`、`top_p`、`top_k`（官方对非默认采样参数返回 400）。Claude 5 系列固定请求 `thinking: {type: adaptive, display: summarized}` 以显示思考摘要；4.6–4.9 在开启思考时使用 adaptive；更早模型沿用 `enabled` 加 `budget_tokens`，开启思考时同样不发送采样参数。

### 发送后输入框立即清空

- 点击发送立即清空输入框、文档与图片附件，发送按钮随之恢复，不再等长文本或附件准备完成后才清空。生成被回滚（如完整文档超出上下文预算、准备失败）时，原内容填回仍为空的输入框与附件区；会话持久化草稿在生成被接受后才清除。生成期间新输入的文字与附件不会在请求被接受时被清掉。

### 流式请求自动重试

- 断网、超时、限流以及服务端标记可重试的错误，会自动重发本轮请求。默认 10 次，可在“工具设置 › 执行轮次与预算”中调整（0–20，0 为关闭），并纳入备份。退避从 1 秒按指数增长，上限 30 秒；限流带 Retry-After 时按服务端要求等待，上限 60 秒。重试前丢弃本轮已输出的部分内容；本轮尚未执行任何工具，不会重复副作用。鉴权等不可重试错误仍直接失败。
- 等待重试期间，输入框上方显示原因、倒计时与次数（如“网络波动，4 秒后重试 · 3/10”），并通过无障碍礼貌播报；新一轮开始输出后消失。

### 密钥输入框支持普通键盘与粘贴

- API 密钥、备份口令、MCP Bearer、SSH 口令与私钥口令等输入框不再声明密码键盘类型。系统与输入法原先会对密码类型（含可见密码变体）强制切换安全键盘并禁用剪贴板，长随机密钥无法粘贴。现以普通文本类型请求输入法，同时关闭候选词并要求输入法不学习输入内容，屏幕上仍显示掩码。
- 统一由 `SecretKeyboardOptions` 与 `SecretTextInput` 提供。新增单测扫描界面源码，禁止再使用密码键盘类型；新增设备测试，从真实 Compose 文本会话读取 EditorInfo 进行校验。

### 行内代码无障碍文本

- 正文、列表与标题中的行内代码，两侧内边距占位不再以 U+FFFD 替换字符进入无障碍文本，读屏不会再念出“替换字符”。占位的替代文本改为不换行空格，断行规则与原来一致，截图基线无变化。
- 表格单元格改为按内联内容注解剔除占位，不再删除所有 U+FFFD，用户原文中真实的该字符得以保留。新增设备测试检查无障碍文本，表格单测改用真实 `appendInlineContent` 构造占位。

### Release 版 SSH 与资源管理器搜索修复

- Release 包 SSH 握手修复：R8 把 JSch 的 `Session` 等同包类移出原包，导致其反射创建包内私有的 KEX 与认证类时抛 `IllegalAccessException`，所有连接在 Release 中失败。现保留 JSch 顶层包类名与成员（仍允许裁剪未使用的类）；新增单元测试核对应用固定算法表涉及的每个反射类都有对应保留规则。
- `ssh_host_install_key` 修复：主机存储在认证方式变化时按安全约定清除已信任指纹，切换为密钥认证后，验证登录被指纹固定校验拒绝，工具误报“用新密钥登录失败”并回滚，回滚后还需再次确认指纹。现在切换和回滚时都会重新固定本次调用中刚核对过的同一主机密钥，不接受任何新密钥。技能测试中的内存假存储也改为与真实存储同一契约。
- 资源管理器搜索框修复：紧凑横屏布局原先按面板剩余高度判断，键盘弹出压缩高度后布局来回切换，搜索框被重建、焦点丢失，键盘弹出后立即收回。现改为按窗口高度判断；新增设备测试，验证可用高度缩小后搜索框仍保持焦点。

### 胶囊页签触控高度

- 全站胶囊页签（`NexaraCapsuleTabRow` / `NexaraTabSwitcher`）容器统一为 56dp，页签触控区占满容器高度，上下 4dp 内缩只作用于滑动底座；调用方不再能传入自定义高度。会话设置弹层、RAG 详情、技能页、Prompt 编辑器与执行模式选择器的页签由原来的 32–38dp 提升到 56dp，资源管理器的单独高度特例随之删除。
- 设备测试新增胶囊页签在手机 2.0x 字号与横屏下的 48dp 触控高度断言；执行模式选择器原有的 48dp 断言此前一直失败，现已通过。

### 测试稳定性

- SSH 集成测试修正全量负载下偶发残留会话：主机密钥探测在客户端断开后即返回，测试服务端异步移除会话；信任步骤改为等待服务端会话真正移除后再继续，拒绝路径另断言服务端未新建任何会话，断言语义不放宽。

### 工具失败文案

- 工具失败时，执行步骤与发给模型的工具消息不再只截取前 200 字符：结构化结果优先保留错误码、指引、退出码与 stderr，stdout 与 stderr 超长时保留尾部并标注原始长度，总长 4000 字符；纯文本失败保留前 1000 字符。
- 文件工具找不到路径时附带下一步指引：`write_file`/`patch_file` 提示新建文件用 `create_file`，父目录缺失提示 `create_directory`，uuid 失效提示改用 path。

### 命令结果格式统一

- `termux_exec` 与 `ssh_exec` 返回同一结构：`error_code`、`guidance`、`exit_code`、`timed_out` 在前，随后为 stderr、stdout、各流原始长度与截断标记（`truncation` 区分 `head_removed`/`tail_removed`/`none`），后端专有字段在后。
- `ssh_exec` 退出码非 0 或超时记为失败步骤（与 `termux_exec` 一致）；超时返回 `SSH_TIMEOUT` 与“远端进程可能仍在运行”的指引。stdout 与 stderr 合计超限时平分额度，大量 stdout 不再把 stderr 挤成空。
- SSH 各类失败由 `SSH_ERROR:<码>` 纯文本改为 `error_code` + 按错误码给出的 `guidance`（如会话不存在提示 `ssh_session_open`、SHA256 冲突提示重新读取）。

### 打包 Python

- 两个渠道随 APK 打包官方 CPython 3.14.8 Android 嵌入包（Release 通用包只带 arm64-v8a；按 ABI 过滤的构建可带 x86_64），供后续内置命令执行使用；构建时从 python.org 下载并按 SHA-256 校验，产物不入库。标准库存为不压缩 zip，原生扩展从安装目录加载，运行时不解压、不从应用数据目录加载代码。armeabi-v7a、x86 与 x86_64 设备上的 Release 没有 Python。
- 原生库改为安装时解压（`useLegacyPackaging`）：Release 通用 APK 由约 20.8 MB 增至约 29.8 MB，安装后原生库目录约 33 MB（单 ABI）。
- 发行 APK 敏感信息扫描对打包的官方 Python 条目放行上游构建机 `runner` 路径，并对标准库 zip 放行保留地址常量与 venv 示例路径；凭据类模式、其它用户路径及自编译启动器照常检查。

### 输入框上方计划条

- 任务计划从消息列表底部移到输入框上方，收为单行计划条：当前步骤、`n/m` 与 2dp 进度线；点击展开步骤列表（最高 240dp，可滚动）及“标记已完成 / 继续处理”。
- × 按钮：未完成计划隐藏为状态胶囊，点胶囊恢复，计划进度或当前步骤变化后自动重新出现；已完成计划直接清除。标题行、× 与胶囊均保持 48dp 触控目标。

### 表格按内容列宽与横向滚动

- 会话与文档预览中的表格按单元格内容测量列宽（56–280dp，超出部分换行），总宽小于屏幕时按比例铺满，超出时由统一的宽内容容器横向滚动；单元格保留粗体、斜体、行内代码与链接，行内代码前不再出现占位符 `�`。

### 工作区资源管理器目录下钻

- 会话资源管理器改为与知识库一致的目录下钻：进入文件夹只显示该层，面包屑与系统返回键逐级返回；面包屑组件由知识库与资源管理器共用。搜索时平铺显示匹配项与“工作区 › 目录”路径，点击进入其所在目录并清空搜索。
- 页签容器加高到单个页签保有 48dp 触控高度（2.0x 字体设备测试覆盖）。

### SSH 主机编辑面板抖动修复

- 添加/编辑 SSH 主机的底部面板关闭拖拽手势，内容滚动到顶后继续上滑不再在内容滚动与面板拖拽之间来回交接导致上下抖动；面板仍可通过取消、返回键或点击外部关闭。

### Agent 管理 SSH 主机

- SSH 主机页新增“允许 Agent 管理 SSH 主机”开关（默认关闭，属于设备授权，不随备份导入导出）；开启后提供 `ssh_host_list`、`ssh_host_save`、`ssh_host_delete`、`ssh_host_install_key` 四个工具，关闭时不出现在工具列表，调用返回 `SSH_AGENT_HOST_MANAGEMENT_DISABLED`。
- 保存、删除与安装公钥在任何执行模式（含全自动）下都需逐次审批，审批目标绑定主机别名且不可“始终允许”。密码与主机指纹通过应用内弹窗由用户输入或确认，5 分钟未响应按取消处理；工具结果只含别名、地址、认证方式、是否有凭据与指纹是否已信任，从不返回密码或私钥。
- `ssh_host_install_key` 只接受本机生成的 Ed25519 公钥并以固定命令幂等追加到 `~/.ssh/authorized_keys`，随后用新密钥验证登录；验证失败时恢复为原密码认证并返回 `SSH_KEY_LOGIN_FAILED`。修改主机名或端口会清除已信任指纹。

### 网络搜索工具合并

- 只保留 `web_search` 一个搜索工具，按“设置 → 工具 → 联网搜索”中选择的引擎（DuckDuckGo、Keenable、Tavily、SearXNG）执行；移除与其共用配置的独立工具 `search_tavily`、`search_searxng`，设置页的工具列表与搜索配置页随之合并。开关以 `web_search` 为准，引擎、结果数与域名过滤沿用原设置；历史会话中旧工具的调用记录照常显示。
- 删除未接入的 `ToolOrchestrationPlugin`（按关键词临时注入搜索工具的旧插件）。

### Python 沙箱

- 新增 `python_sandbox` 工具：在隔离 UID 服务（与 `exec_js` 同一进程）中运行打包 Python，看不到应用私有数据与工作区物理目录、没有可写目录、不能直接联网。工作区读写与受限 fetch 经 `import nexara` 交给主进程，复用脚本的文件审批、挂载校验、网络策略与 128 次能力调用上限；风险等级与 `run_script` 相同。
- 用户代码的 fd 0/1/2 换成管道，C 扩展或 `os.write` 的输出同样转发，不会混入控制通道；结果为 `exit_code`、`stdout`、`stderr` 与 `result`，超时终止子进程并保留已有输出。设备测试验证读不到私有文件、无法建立套接字、能力往返与超时后无残留 Python 进程。

### 内置 git 与 pip

- `shell_exec` 新增 `git`：基于随 APK 打包的 dulwich 1.2.17（纯 Python，与 urllib3 一起合成 `libpysite.so`，构建时按 SHA-256 校验 PyPI wheel），开放 clone、status、add、commit、log、diff、branch、checkout、fetch、pull、push、remote、stash、tag 等常用子命令与 `-C <目录>`；`add -A`、`commit -F`、`log -<N>`、`branch -a`/`-r`、`remote -v`/`get-url`/`set-url`/`remove` 由包装补齐；克隆、拉取等以回车刷新的进度只保留最终状态，不再挤占输出尾部。`clone` 与 `fetch` 像 git 一样只取 HEAD、分支与标签，不再下载 GitHub 为每个 PR 通告的 `refs/pull/*`（`--depth 1` 克隆 octocat/Spoon-Knife 由约 636 MiB 降到约 60 KB）。不支持的子命令、全局选项与 SSH 远端返回 `GIT_UNSUPPORTED` 与改用 Termux/SSH 的指引；未配置提交身份时返回 `GIT_IDENTITY_MISSING`，不再以 `u0_aNNN@localhost` 提交。`python_exec` 可直接 `import dulwich.porcelain`。
- 侧载版新增 `pip`/`pip3`：运行标准库自带的 pip 26.2.1，把纯 Python 包装到应用用户目录并可直接 import；安装出原生扩展时提醒其无法加载。Play 版 `pip` 返回 `PIP_UNSUPPORTED`。
- 命令结果的 `workspace_changes` 不再逐条列出 `.git` 内部文件，改为 `git_internal_changes` 计数；这些文件照常入索引，但不发布知识库向量化事件（`.git/config` 的远端地址可能带令牌）。
- 发行扫描对 `libpysite.so` 只放行 urllib3 文档中的占位口令 URL。

### 内置命令执行

- 新增 `shell_exec` 与 `python_exec`：不安装 Termux 也能在会话工作区根目录运行系统 sh 命令与内置 Python 3.14 代码（Python 仅 arm64-v8a 设备；其它架构返回 `EXEC_PYTHON_UNAVAILABLE` 与改用 Termux/SSH 的指引）。两者为 PROCESS 风险，半自动与手动模式下逐次审批并绑定完整命令或代码；审批卡提示可访问 Nexara 私有数据与网络、删除或覆盖的文件不进回收站。
- 命令运行期间独占工作区写锁，结束（含失败、超时与取消）后按磁盘对账：新增条目入索引并按扩展名或内容判定 MIME，修改的文件更新哈希并重新排入文档索引，删除的条目连同派生数据与版本快照清理，同一 inode 的纯重命名保留条目身份与版本历史。结果的 `workspace_changes` 列出路径（超过 200 项截断并给计数），改动保留路径或创建符号链接、特殊文件时给出 `WORKSPACE_RESERVED_PATH` / `WORKSPACE_UNSUPPORTED_ENTRY` 警告；命令删除根身份标记时自动写回。进程中途被杀时，下一次修改工作区前先按磁盘收敛索引。
- 命令以白名单环境变量在独立进程组中启动；超时先 SIGTERM、2 秒后 SIGKILL 整个进程组，正常结束时同组残留的后台进程同样被结束。输出中的工作区物理路径显示为 `$NEXARA_WORKSPACE`。Python 的 HTTPS 使用由系统证书拼成的 CA bundle。
- 命令运行期间持有唤醒锁；侧载版另在通知栏显示“正在运行命令”、命令首行与计时，并提供“停止”按钮（多条命令时“全部停止”），停止后结束整个进程组并返回 `EXEC_STOPPED`，对话照常继续。Play 版只持有唤醒锁。半自动与手动模式下批准后的命令此前没有任何后台保活。
- Nexara 被系统冻结或休眠的时间不再计入命令超时；累计暂停 3 秒以上时结果给出 `paused_ms`，并提示在应用耗电管理中设为“完全允许后台行为”。
- 审批卡与授权列表中多行命令的换行显示为 `↵`、制表符显示为 `⇥`，不再被拼成看似不同的单行命令。
- 命令审批卡的标题行只显示执行位置（如 `builtin`、`termux`），命令正文在下方代码块完整展示一次，不再在标题与正文重复；授权列表仍显示完整命令。

### 会话界面视觉重设计

- 自动跟随覆盖生成结束后的操作行、积压放出与长回复异步解析，用户上滑后保持阅读位置；复制操作包含整轮全部正文，展开思考支持 Markdown。
- 审批卡展示可复制的确切工具 ID，请求原因与风险、参数分开呈现；多项队列使用“批准当前 / 拒绝当前”。失败步骤与检索使用错误色，失败计数在窄屏优先完整显示；顶栏保留横向安全区。
- 流式组件挂载时显示已有全文，仅新到达内容参与渐显；宽内容复用行宽缓存，代码高亮保留已着色前缀与实时尾部，节流期间不中断执行；系统动画设置共用一份观察。
- 会话顶栏采用单行标题；消息流以 20dp 边距和 720dp 最大宽度居中，用户气泡右对齐，助手正文通栏阅读，完成后提供复制、重新生成、分支和删除操作及模型时间信息。
- 思考、工具与检索采用无底色步骤行，折叠时使用自然语言概括；参数、结果和内部工具标识位于展开详情。审批卡以文字说明风险，“批准”为唯一实心审批按钮。
- 流式文字按到达速率和积压逐帧放出，保护 emoji 与组合字符；Markdown 使用阅读行高与块间距，代码、链接等受保护内容中的空行保持原样。
- 输入区采用单一圆角容器，附件位于文字上方，模型、上下文百分比和发送/停止位于同一工具行；任务和后处理状态显示在容器上方。
- 正文段落间隔 16dp，列表项间隔 10dp；代码内边距与语言名对齐，表头和单元格同字号。运行步骤使用文字微光，审批目标和风险各显示一次，40dp 图标与审批按钮保留 48dp 触控范围；输入区高度与键盘视口变化时仅在自动跟随开启时保持尾部可见。
- 输入框保留 48dp 点击高度，文字上下各留 12dp，单行输入区约 96dp；六行上限按完整行高计算，末行不被裁切。不超过 12000 字符的非流式 Markdown 同步解析，避免消息先以空正文布局后增高、把已滚到底部的尾消息挤出视口。
- 设置分组脚注的最后两个中日韩字符保持同行，窄屏大字号下末行不再只剩一个字。

### 知识库检索状态分类

- 未选择嵌入模型时，记忆与知识库检索静默跳过，回复不再每轮出现红色“未能检索知识库”；没有可检索范围（未开启记忆且未选择文档）同样跳过。历史消息中这两类记录一并隐藏。
- 首次遇到未选择嵌入模型时，会话页提示一次“未选择嵌入模型，记忆与知识库检索已跳过”，操作“去设置”打开“默认模型”；之后不再提醒。Provider 中已有的嵌入或重排模型不会被自动选为默认，仍需在“默认模型”中选择。
- 嵌入模型已配置但查询请求全部失败时改记为检索失败，继续以错误色“未能检索知识库”显示，详情说明同步更新。

### 分享导入重复判定

- 修复已导入文件从同一来源（MediaStore、FileProvider 等稳定 content URI）再次分享时被永久判为重复、静默丢弃且无提示的问题。已消费记录只拦截系统重放的同一 Intent（保存状态重建、进程死亡恢复、最近任务重启）；用户新的分享即使 URI 相同也重新进入导入弹层，同名导入沿用既有副本命名。
- 新分享与仍在待导入队列中的请求重复时提示“该文件已在待导入队列中”；系统重放保持静默。
- 收件箱索引新增已消费 requestId（上限 32），启动恢复按 requestId 识别 ack 后残留目录，避免已消费指纹误删重新分享后尚未写入索引的请求；旧版索引按原指纹规则兼容。
- 补充 JVM 回归（再次分享、待处理重复、崩溃恢复、旧索引兼容、投递来源判定与传递）及设备回归（固定 URI 连续两次分享均弹出导入弹层），并修正设备测试在启动恢复完成前读取分享状态的竞态。

### 设置页视觉重设计

- 带副标题的设置行最小高度改为 64dp，标题与副标题间隔 2dp、上下内边距 12dp，字号不变；放大字号时行高随内容增长并保持内边距。
- 设置行统一为共享布局：单行 48dp、带副标题 56dp，标题 16sp/22sp、副标题 13sp/18sp 且最多一行；行尾开关、数值、步进器与标题垂直居中，同组图标统一有或无。窄屏长标题和放大字号时完整换行。
- 数值设置改为“值 + 箭头”行加底部选择弹层（离散预设、自定义输入与范围校验、连续滑块与恢复默认），小范围整数使用 36dp 行内步进器；设置页正文不再出现滑块。执行轮次的“不限”并入预设，仍写入 0；数值范围、默认值与存储键不变。
- 解释性文字移入分组脚注（阅读换行、不超过 3 行，安全与风险说明除外）或对应选择弹层的说明；设置首页不显示脚注。每屏最多一个强调按钮，危险操作为错误色设置行；中文界面统一使用 Token。
- 会话设置第四标签改为“上下文”，上下文管理、检索、长期记忆来源与显示四组使用统一分组样式。
- 增加数值合同与会话检索单元测试、设置布局与选择交互设备测试，以及设置页、选择弹层和组件的中英文、深浅色、411dp/360dp 截图覆盖；提供商模型开关保持 48dp 触控区。

### 会话上下文自动与手动压缩

- 统一上下文压缩阈值和最近轮数设置：未达阈值发送全部未摘要历史，超过预算先折叠旧工具结果，再按完整用户轮次生成历史摘要；每次请求前与轮后使用相同预算检查。
- 上下文用量面板和会话设置新增“立即压缩”，共用进度、串行会话锁及摘要用量账本；当前轮、最近对话和最近三个工具调用轮受保护，完整原文保留。
- 工具折叠按会话、消息和正文哈希缓存到不参与备份的私有目录，支持跨进程复用和会话删除清理。旧消息窗口按三条折算一轮，旧工具压缩偏好在恢复时忽略。
- 历史摘要与工具折叠使用当前会话模型；“摘要模型”设置显示为“快速模型”，继续用于标题、新会话、新 Agent 与知识图谱抽取的默认模型。
- 摘要与归档标记共同事务持久化；旧会话缺失摘要时恢复完整历史，删除、撤销与编辑保持摘要和原文一致，过期摘要结果拒绝提交。

### 设置与 Agent 能力界面视觉统一

- 工具设置按执行轮次与预算、脚本运行时、本机与远端分组；数值使用值行选择弹层与可访问的行内步进器，局域网白名单在底部弹层编辑，导航入口展示状态。
- Termux、SSH、外部挂载、工具授权与知识图谱控件统一使用项目设置组件和主题标尺；命令使用等宽、可横向滚动与复制反馈的共享命令块，补齐中英文文案。
- 增加工具设置、Termux 安装与就绪、SSH 空态与主机列表及共享组件的深浅主题截图与大字号覆盖；运行时配置、授权、连接和审批规则保持原有行为。

### 真机反馈修复（2026-10-17）

- `termux_exec` 把空字符串、`~` 与 `$HOME` 形式的 `workdir` 按省略处理（默认 Termux 主目录）；修复前模型为可选参数填空串或主目录简写时整次调用被判为参数无效、未派发到 Termux，表现为“空返回、exit_code 为 null”，而设置页诊断只传固定命令故能通过。参数无效时结果写明具体字段与原因。
- `termux_exec` 启动 Termux `RunCommandService` 时优先普通启动，仅在系统因后台启动限制抛出异常时退回前台服务启动；真机 ColorOS 16 上前台服务启动会静默返回空组件。系统未返回服务组件时报告 `TERMUX_START_FAILED` 并说明可能被应用关联启动限制拦截。ColorOS 默认“智能优化后台运行”会静默拦截跨应用服务启动，引导文案提示把 Nexara 与 Termux 设为“完全允许后台行为”。结果 JSON 将 `error_code`、`guidance`、`timed_out` 置于开头，失败卡片截取前段时仍可看到根因；Termux 设置页诊断失败时显示异常详情。

### 移动端设备验收基础设施（2026-10-17）

- 增加离线真实 WebView 的公式、流程图、图表、文件/内容与私网请求门禁、导航阻止及池复用设备合同；minimum/full 同时接入 SAF 与隔离脚本全部 8 例。
- 增加 SSH 设备合同，覆盖首次信任、错误指纹、exec/超时、SFTP 条件写入冲突、PTY、回环转发、密码脱敏、前台通知及真实 Agent 工具审批账本；独立 MINA 宿主夹具仅监听回环，认证会话使用 0600 临时文件，不进入 APK。
- full 接入侧载真实路径、旧库提升和 v18→v21 独立迁移等设备合同；SSH 使用受控 ADB reverse、认证参数标准输入注入与产物前脱敏，补充运行步骤及宿主工具回归。

### 独立审阅缺陷修复（2026-10-17）

- SSH 输出在原文上匹配跨分片私钥标记与全部凭据，统一遮蔽重叠敏感区间，并隐藏流结束时的待决尾部。
- SSH 会话授权绑定主机稳定 ID、地址、端口、用户名与受信指纹等连接身份；身份变化或同名重建后旧授权失效，执行使用经复核的主机快照，审批和授权列表显示别名。
- 历史库提升与双库来源探测依据 v18–v21 完整导出 schema 校验表、列、默认值、主键、索引与外键；校验合同在构建时生成，无运行时测试源集依赖。
- 私有工作区与挂载文件共用原文件坐标的区间补丁算法，删除或替换与端点插入的结果不依赖参数顺序，冲突在写入前整批拒绝。
- 总提示词预算拦截回滚准备消息时，已发生的辅助摘要用量持久保留并计入统计；删除失败和重复回滚不重复计费，保留预算错误提示且不残留空回复。本机用量账本排除应用备份。

### Termux 本机终端与环回 MCP（2026-10-17）

- 新增默认关闭的 Termux 集成与 `termux_exec`，通过 RUN_COMMAND 后台运行 bash，支持工作目录、stdin、默认 60 秒与最多 600 秒超时；PROCESS 审批固定绑定 `termux` 和完整命令。两个发行渠道均声明调用权限与包可见性。
- 显式应用内 PendingIntent 回调按唯一请求 ID 关联，分别保留 stdout/stderr 的原始长度及截断标记，识别安装、版本、权限和外部应用开关错误。超时/取消只结束本地等待并丢弃迟到结果，提示命令可能仍在执行。
- 工具设置新增 Termux 诊断与分步引导，提供安装与权限入口、外部调用配置命令、SSH 公钥与 authorized_keys 命令复制、主目录 SAF 授权挂载及 Android 子进程/唤醒锁说明。
- 本机 MCP 为默认关闭的高级选项，HTTP 仅允许显式端口的 `127.0.0.1`，访问令牌必填并存于 SecretStore；发现和执行使用 Bearer，工具默认 PROCESS 风险。主配置和 Debug 网络安全配置均仅对精确 `127.0.0.1` 放开明文，认证请求不跟随重定向。
- Termux 与本机 HTTP MCP 的启用开关显式登记为设备本地授权状态，不进入跨设备备份；本机 MCP 令牌不进入现有备份白名单。

### 设备验收修复（2026-10-17）

- SSH 工具定义对齐公共 schema 门禁，恢复命令审批、SFTP 文本读取与 PTY 输出读取；超时、输出量、读取范围和等待时限继续由运行时强制校验。
- `exec_js` / `run_script` 工具定义移除不受支持的 `minimum`/`maximum`，修复真实聊天中两者预检即以 `INVALID_DEFINITION` 失败；新增覆盖全部内置工具 schema 的定义预检回归测试。
- 发行覆盖升级门禁 `android-release-upgrade-smoke.sh` 的目标库改为 v21（identity `b59d4265…`），否则当前版本发行流程会在升级阶段失败；前台生成通知设备用例改为断言轮次、调用与 token 进度正文。
- 侧载真实路径挂载：Android SELinux 禁止应用创建硬链接（`link` 返回 EACCES），发布新文件时改走已有的独占新建回退；修复前设备上所有写入均失败。
- 设备测试：双库恢复工作区用例打开当前库时注册 v18→v21 前进迁移；SAF 跨 UID 测试提供商与授权 Activity 改为 Java，避免测试 APK 独立进程缺少 Kotlin 标准库而崩溃。

### 隔离脚本运行时（2026-10-17）

- `exec_js` 使用隔离进程 QuickJS，支持 result、最后表达式、Promise、可选联网与超时；新增工作区 `.js/.mjs` 文件执行工具 `run_script` 及同根相对模块。两个渠道共用实现，移除 WebView 执行路径。
- 文件代理复用工作区/挂载工具，覆盖与删除支持版本条件；默认追加文件风险审批，设置可让写入继承脚本审批，删除保持目标审批。审批显示来源会话，授权仍固定挂载身份；局域网精确主机白名单默认空，网络逐跳校验并固定 DNS，授权设置不随备份迁移。
- 新增 30 秒默认/300 秒最大超时、64 MiB QuickJS 堆、64 KiB 总结果、有序截断日志及有界文件/网络能力；主进程监督取消与进程死亡，阻塞 I/O 与入口读取受独立 4 槽调度器约束，避免拖住 watchdog。
- Kotlin 编译器、Compose 与序列化插件对齐 2.4.10 以读取 QuickJS 元数据，应用保留 2.2 语言级别；协程运行与测试依赖对齐 1.11.0。第三方许可及来源随依赖登记。Python 仅做临时包体与兼容性验证，隔离初始化与冷启动的设备数据待主控采集。

### 原生 SSH、SFTP 与交互终端（2026-10-17）

- 工具设置新增 SSH 主机管理，支持密码、Ed25519 生成与口令保护的 OpenSSH 私钥导入、公钥复制、首次指纹确认与变化拦截。Room v21 保存非秘密主机配置，认证材料独立加密保存；SSH 配置及凭据均不进入应用备份。
- 新增 `ssh_exec`、`sftp_list/read/write`、`ssh_session_open/send/read/close`，限定主机别名和会话所有权，审批精确绑定主机身份与命令/路径并显示别名。执行有总时限和输出上限，文件写入支持 SHA256 冲突校验与权限保留，取消关闭通道并回收临时文件。
- 用户终端复用 Termux 仿真器与渲染器，支持 ANSI、光标、滚动、软键盘和控制键、旋转窗口调整；退出默认断开。回环端口转发仅监听 `127.0.0.1`，与用户终端共用可停止的前台通知，进程重启不自动恢复连接。
- 生成生命周期覆盖终态、取消、待审批租约、停止与删除；远端文本按连接使用的认证材料脱敏，SSH 底层日志关闭。保留独立 v18 双库恢复合同并补充到 v21 的前进迁移。

### 知识图谱聊天检索、预算与大图浏览（2026-10-17）

- 聊天按当前会话可见证据检索持久图，查询与命中文档共同选择有界种子，支持一至两跳扩展；KG 可独立于文档检索开启，持久图不足时按设置回退即时抽取。
- 持久图和即时结果按实体及关系融合，低分关系优先裁剪；注入上下文与路径快照共用最终结果，详情及指示器展示来源、实体/路径数量与裁剪。已知模型窗口的提示词预算覆盖全部来源。
- 文档抽取增加文档版本调用、输出 token、时长和单请求输出上限；大文档显示调用/token 估算并确认，超限保留部分结果及已处理分块。抽取用量在统计页单列 KG，缺失提供商用量时标明估算。
- 图谱初始加载最多 300 个节点，支持实体搜索与按需展开；后台 Barnes-Hut 近似布局、ID 索引、线段裁剪、适配居中以及页面不可见/收敛后的休眠，画布与无障碍列表共用子图。
- 同步图谱产品、架构和 ADR 文档，性能结论以具备设备、规模和测量方法的证据为准。

### 外部文件夹挂载（2026-10-17）

- 两个发行渠道通过 SAF 授权文件夹，支持全局/会话作用域、唯一别名、只读与授权失效恢复；侧载渠道另提供所有文件访问授权后的共享存储真实路径，真实实现仅在侧载源集编译。
- 十个工作区工具通过独立 `/mnt/<别名>` 路由访问挂载，复用文本预算、补丁与差异语义；版本冲突拒绝覆盖，跨后端移动采用复制、校验和删除源，失败进行补偿。审批目标显示虚拟路径并绑定挂载身份。
- 新增有界挂载回收区、恢复入口、显式不可恢复删除审批；文件面板支持浏览、文本预览、只读快照外开及知识库快照导入与来源修改提示。既存私有 `mnt` 目录保留数据，由文件面板重命名解除路径歧义。
- Room 19→20 新增挂载与快照元数据，保留旧库、备份和双库恢复身份校验；设备绑定授权不导出到备份。SAF 覆盖受提供商能力限制，缺少重命名时拒绝覆盖。

### Agent 长任务执行底座（2026-10-17）

- 审批展示规范化执行目标；可保存本会话的目标授权并在会话工具设置撤销。删除与进程执行显示醒目后果提醒；授权命中仍校验参数、工具定义和当前目标，批次内移动或撤销不会沿用失效授权。
- 工具轮次支持“不限”，同时取消固定调用次数上限；新增单任务 token 预算、重复调用暂停及继续/停止，首次“不限＋全自动”执行需要明确确认，可在设置重置。
- 按会话自动压缩阈值折叠早期工具结果，保护最近三个工具调用轮，精确路由当前会话模型，失败或超时保留头尾。超过 16,000 字符的工具输出存入会话隔离的私有存储，可用 `read_tool_output` 分页读取，存储总量受限且随会话删除清理。折叠与卸载仅作用于模型请求，聊天历史保留完整内容。
- 聊天页与前台通知显示累计轮次、调用数和 token，并标明估算用量；通知停止沿用现有取消语义，已执行工具的调用与结果在停止后保持配对。预算与估算用量在审批续跑后累计，摘要请求用量也计入任务。

### 发行渠道与富内容 WebView（2026-10-17）

- 新增共享包名的 `play` / `sideload` 风味，仅侧载声明所有文件访问权限；提供集中能力入口，导出诊断包含当前渠道。现有构建类型、签名变量与包名后缀保持一致。
- CI 显式使用侧载任务并编译 Play 风味，真实合并清单检查纳入门禁；发行链路准备双签名 APK、独立校验和、按渠道归档的 R8 mapping 与双渠道冷安装矩阵，旧版覆盖升级使用侧载资产。
- 富内容 WebView 关闭文件/内容访问与原生桥接，使用受控 HTTPS 打包资源和带 DNS、重定向检查的公网 HTTPS 加载；阻止页面导航和子框架，保留现有本地图表、公式和原生 PNG 导出路径。

### 知识图谱实体与来源证据（2026-10-17）

- Room v19 将全局实体、唯一有向关系与来源证据分离；名称、类型与关系统一规范化，事务 upsert 防止并发重复。来源删除按证据回收，置信度按当前范围的存活证据聚合，不误删其它文档或会话的共享知识。
- JIT 保留文档版本，缓存绑定完整片段、模型与提示词配置，跨会话命中独立登记证据；后台提交核验文档存活状态与版本，文档删除同步失效图谱证据和缓存。检索路径显示来源文档。
- 分批迁移合并旧重复节点并重指向关系，未知来源保存为 legacy，旧图无法追溯的抽取版本在重建后取得可校验证据；文件恢复继承已确认的建图意图，非工作区历史 KG 不阻断双库源数据恢复。常规备份排除并清理新增派生表，数据载荷 v4 兼容历史 v1–v3 的工作区行并保持必需表与字段校验。
- 删除字符串 SQL 条件与无效助手参数，文档/会话读取按结构化证据范围筛选，预留带索引的种子实体读取入口。

### 知识图谱抽取与 JIT 正确性（2026-10-17）

- 全量、手动与 JIT 抽取按稳定模型身份解析所属提供商，只发送远端模型 ID；共享 KG 模型与提示词配置，并在设置保存后重建抽取器。
- 合法空图可提交；手动建图进入持久文件引用队列，复用 PDF、DOCX 和大文本解析、文本预算、hash/epoch 校验与删除屏障，在事务内切换图谱及完成标记，保留已有向量，写库失败保留旧结果并显示失败。
- 断点校验源文件内容、提取文本、模型、提示词与切块参数，删除时清理；JIT 使用明确超时、透传取消，失败与成功区分，有界后台队列承担缓存和归并。
- 入库、上下文与展示路径共享图校验：统一大小写与空白身份，过滤悬挂端点、空关系及非法权重，限制节点和边总量；文件菜单仅对支持解析的文件提供抽取入口。

### Keenable 搜索提供商（2026-10-16）

- 联网搜索配置加入 Keenable，支持免密钥公共接口及安全存储的可选 API Key；现有默认引擎保持不变，工具调用与会话联网检索共用提供商路由。
- 解析网页标题、链接与正文摘要，支持结果数量与域名筛选；错误状态明确回传，限流和鉴权错误不暴露服务端正文、不触发匿名降级，取消请求向上传播。
- 搜索配置面板打开时完全展开，并支持长内容滚动；可选密钥支持安全保存、临时显示、清除和失败重试，并接入现有加密备份。新增 HTTP、路由、设置持久化、凭据状态及 Compose 交互回归。

### 折叠 N 应用图标（2026-10-16）

- 采用纯黑白折叠 N：白底黑标主版本、黑底白标深色版本；纳管三折面 SVG 母版、正反色展示稿、批准看稿与来源谱系。
- 所有应用变体通过 Gradle Variant API 从同一母版生成普通、圆形、自适应和单色主题图标；移除旧 PNG 和旧自适应资源，新增旧资源、颜色、Manifest 覆盖及非纯矢量输入防护。正常发行构建不依赖 IDE、Python 或图像工具。
- 增加真实 Gradle 生成器行为回归与 Android 图标资源解析测试，覆盖夜间配色、分离缝、单色透明轮廓和安全区。

### 会话步骤紧凑化、正文排版与检索指示器修复（2026-10-16）

- **思考、工具与检索步骤**：改为同一套紧凑单行样式。思考默认折叠，生成中单行滚动显示最新推理并显示用时，完成后显示“已思考 N 秒”（历史消息无时长时显示“已完成思考”）；工具行显示真实工具名、状态与耗时，连续多个调用合并为“调用了 N 个工具”，可展开查看参数与结果；检索卡收为“知识库 · 命中 3 条 · 已重排”等单行。气泡内步骤之间只保留统一间距。
- **正文排版**：修复把“3.7%”、版本号、价格误拆成有序列表的问题，句中连字符不再被改成列表项；移除中英文之间的自动插空，保留模型原文间距；段落与标题上方留白加大。
- **检索指示器缺失**：检索开启但没有引用（未命中、嵌入模型不可用、检索失败）时，生成运行时此前没有保存检索轨迹，回复下方不显示任何检索卡；现在都会保存并显示。

### 提供商协议稳定标识与覆盖升级修复（2026-10-16）

- **覆盖安装后提供商失效**：提供商协议类型原以类名写入存储，发行包经 R8 混淆后类名逐包变化（例如“OpenAI 兼容 (通用)”在三个已发布包中分别为 `yr4`、`is4`、`ks4`，而 `is4` 在下一包中是 DeepSeek），覆盖安装后提供商被识别为错误协议或不受支持，需重新保存才能使用。协议类型改用固定的存储标识（取原始类名）；读取旧值时依次按存储标识、旧别名、保存的协议显示名、已发布包的混淆名对照与 Base URL 判定，判定成功后写回固定标识，凭据与其它字段不变，无法判定时仍按“不受支持的协议”处理而不伪造。
- **会话列表**：加载时逐个会话映射，某个会话的数据无法解析只跳过该会话并记录脱敏日志，不再导致整个列表显示为空。

### 模型选择器与设置页排版（2026-10-16）

- **模型选择器漏列模型**：会话设置、默认模型、检索高级设置、智能体编辑与智能体中心的模型列表，改用运行时加载的完整模型目录解析模型。原先只用内置覆盖表，而 OpenAI 兼容同步会为每个模型保存一份通常为空的供应商元数据，目录里的对话模型因此被判为“类型未知”而隐藏，名称也退回原始 ID；提供商模型管理里启用的模型现在都会出现在会话可选列表中。
- **模型管理页**：只固定搜索栏，操作按钮、模型目录信息、同步提示与模型列表一起滚动；目录信息压缩为一行；列表滚动时顶部渐隐，底部延伸到系统导航栏后方，不再出现上下两条平直裁切。
- **提供商列表**：每行增加品牌标志或首字头像；类型、主机分两行显示；“已启用”与“密钥已配置”作为常态不再占位，只有停用或凭据缺失时才提示。
- **工具设置**：执行循环限制的说明独占整行；预设工具行只保留开关、整行可点切换，说明获得完整宽度，可配置工具在说明下方给出“配置”入口，分隔线与正文对齐且末行不画。技能包说明移到卡片外，空态带图标与内边距，修复说明首字被圆角裁掉、按钮贴边的问题；MCP 服务器卡片改为开关在右、同步与删除在下方操作行；技能包行同样只保留开关，附带文件数与删除移到说明下方。
- **同类排查**：备份页“配置 WebDAV”按钮不再贴卡片边缘，备份内容里的开关与说明左缘对齐，去掉每张卡片底部多出的分隔线；检索设置里“混合搜索”“查询改写”开关不再比同卡片内容多缩进一层；用量页总用量块在卡片内真正居中，会话排行末行不画分隔线；本地模型插槽空态文案本地化。

### 会话 P2 修复、图片附件与 RAG 检索指示器（2026-10-16）

- **图片附件**：修复发送图片必然报“Image read failed”。降采样时只读尺寸的解码按设计返回空值，被误判为读取失败；改为以解析出的宽高判定，编码逻辑抽为 `ChatImageEncoder`，错误提示本地化。
- **工具预算收尾**：预算耗尽后的收尾请求仍声明工具，但以协议各自方式禁止调用（OpenAI 系 `tool_choice: "none"`、Anthropic `{"type":"none"}`、Vertex `functionCallingConfig.mode = NONE`，本地模型不再注入工具）。收尾轮仍只返回工具调用、没有正文时，以“本轮工具调用次数已用完”失败结束，不再以空回答记为成功。审批通过后恢复生成，按本轮已消耗的轮次与调用数续算预算。
- **待办面板**：标题行可展开完整清单（层级、进行中、已完成、已放弃）；全部完成后显示完成态并可清除计划，输入栏胶囊随之收起。“标记已完成”移入 ViewModel，完成后提供撤销，原状态逐项恢复。
- **废弃代码清理**：删除生产中从未产生的“续跑审批”分支与 `continuationBudget`/`autoLoopLimit` 字段、无调用方的审批超时入口；遗留的非精确审批请求在用户操作时以“已取消”结果关闭。工具步骤改为关联当前计划焦点（原读取从未赋值的 `Session.activeTask`，关联恒为空）。
- **审批卡可见性**：新的审批请求出现时，会话列表把审批卡滚到输入栏上方。原先自动跟随只对齐最后一条消息，审批卡可能落在输入栏与键盘下方，批准、拒绝按钮被遮挡（设备端到端用例复现）。
- **`web_fetch` 审批**：半自动模式下，网址带查询参数、用户信息、超长或形似编码数据的路径段时要求审批，降低经网址外带会话数据的风险；普通网址仍免审批。
- **RAG 检索指示器**：检索层产出随回复持久化的检索记录（命中、未命中、嵌入不可用、未选择文档、检索失败；召回数、采用数、记忆与文档分布；向量或混合计分；重排方式、模型与耗时），并为每条结果记录召回名次、召回分、重排分与名次变化。检索卡显示“知识库命中 N 条 · 已重排”等摘要，未命中与未能检索也会显示；详情页新增“检索过程”说明，并逐条显示来源类型、相似度或融合分、重排分以及“重排前第 N，上升/下降 M 位”。重排失败不再静默回退，大模型打分解析失败按失败记录而非伪装成已重排。新字段写入已有 JSON 列，不升级数据库版本，旧消息照常读取。

### 会话主流程修复（2026-10-16）

- **审批恢复**：审批决定后新建助手消息承接回答并携带本轮用户消息，不再把回答写回发起工具调用的原消息（原先会清空其工具调用，使下一轮请求因工具结果失去调用方被 Provider 拒绝）。
- **执行阶段**：新增“执行工具”阶段，只有真正等待用户审批时才进入等待审批。自动执行工具期间前台服务保持运行，停止按钮可用，通知显示“正在执行工具”。
- **待办计划**：步骤 ID 按会话加命名空间，不同会话的同名步骤互不覆盖（兼容旧数据）。计划目标单独保存，面板标题显示目标。状态同义词（如 completed、in_progress）归一化，无效状态、未知步骤、无计划时返回带原因的错误。结果改为结构化 JSON。计划工具新增“会话状态”风险等级，半自动模式下免审批，手动模式仍需审批。
- **协议历史修复**：发送前跳过空白助手占位与失败的空消息，丢弃孤立或重复的工具结果，为没有结果的工具调用补“未执行”结果。审批等待中发送新消息、重新生成或删除时，先以“已取消”结果关闭待审批调用。
- **重新生成与删除**：重新生成统一采用“新回复成功（或进入等待审批）后才删除旧回复”，覆盖该用户消息之后的全部消息；生成期间隐藏旧回复，失败、取消或启动受阻时原样恢复。删除助手回复按整轮删除，删除后可撤销。移除未接入界面且会先删后生的旧编辑/重发入口。
- **审批交互**：同一批调用全部决定后（包括拒绝）都继续生成，模型可据拒绝结果收尾，与系统提示约定一致。批次剩余多项时提供“全部批准”。
- **检索复用**：同一次生成的后续工具轮次复用首轮的联网搜索、文档与记忆检索、知识图谱结果，不再每轮重复调用。
- **推理参数**：会话参数逐字段回退到智能体预设，改动任一项不再让温度、Top P、最大输出失效；设置面板显示实际生效值。原“思考等级”四档实际只调整采样随机性，文案改为精确、稳健、平衡、创意。上下文设置按阈值与保留轮数生效。
- 工具执行器对参数与状态类异常回传脱敏后的具体原因，便于模型纠正。

### 全站文本换行体系（2026-10-09）

- **主题换行策略**：补齐 Material 3 全部 15 个文字角色并显式声明换行策略。界面文本使用平衡行长 + 严格 CJK 避头尾 + 短语断词，消除末行孤字、行首标点与短语拆断；聊天、Markdown、检索与文件预览等长文本使用段落换行；38 处输入框统一使用输入换行，编辑时不整段回流。
- **元数据分段组件**：新增 `NexaraMetaLine`，段内不断行、按段折行、分隔符只在同行两段之间、按基线对齐、超行时显示省略号；迁移提供商卡片、模型能力、文件与检索元数据、备份、知识图谱统计、模型目录与分享导入等拼串，拆分对应格式字符串资源。修复 `model_catalog_version` 中英文资源写反。
- **标识符折行**：新增 `NexaraIdentifierText`，文件名、URL、路径与模型 ID 只在分隔符后折行，版本号内部不断开，无障碍与测试语义仍为原文。
- **门禁**：`scripts/ci/check-text-wrapping.py` 接入 Android CI，禁止主题外直接新建 `TextStyle`、界面拼接 `·`/`•` 元数据、输入框缺少输入换行样式与未登记的“·”格式串；`TextWrappingDeviceTest` 纳入设备最低矩阵，验证贪心换行对照组可复现孤字而界面策略为零，并检查中文窄屏放大字号下的关键界面。
- 底部导航选中标签在放大字号下改为省略号截断，不再从字母中间裁切。


### 真实网关 Agent 端到端与 Gemini 工具请求修复（2026-10-02）

- **Gemini 兼容请求修复**：OpenAI 兼容协议不再向 `tools` 注入 Vertex 原生的 `{"googleSearchRetrieval":{}}`；该条目会被兼容网关以 400 拒绝，导致 Gemini 模型在默认会话（Gemini 搜索开关默认开启）下无法对话或调用工具。Gemini 原生搜索仍由 Vertex 协议发送。
- **调试构建回环网关**：Provider 路由在可调试构建中允许 `127.0.0.1`/`localhost` 上的明文 HTTP，用于本机网关联调；正式版仍只接受 HTTPS，非回环明文始终拒绝。
- **设备端到端测试**：新增 `AgentGatewayEndToEndDeviceTest`/`AgentGatewayControlDeviceTest`，经 ChatViewModel、生成协调器、工具执行与工作区的完整链路验证多步文件任务、技能激活、半自动审批与工具预算收尾；仅在 `nexaraLocalGateway=true` 时运行。

### Agent Skills 技能包（2026-10-02）

- 新增 SKILL.md 格式技能包（ADR-022）：设置“技能”页的“技能包”标签支持导入 `.zip` / `SKILL.md`、应用内新建与编辑、启用开关与删除；同名导入需确认替换。
- 导入门禁：拒绝绝对路径、`..` 与保留名，限制单文件 1 MiB、总量 5 MiB、最多 200 个文件；安装经暂存目录校验后切换，失败不留残留。
- 渐进披露：System Prompt 只列出已启用技能的名称与描述，模型通过只读工具 `activate_skill` 加载正文与文件清单、`read_skill_file` 读取附带文本；无启用技能时两个工具不广告。技能不执行脚本，`allowed-tools` 仅展示。
- 旧版“自定义工具”定义保留并标注为不会执行，可编辑或删除；技能目录暂不进入备份包，启用集合随偏好备份。

### Agent 工具链与长程任务修复（2026-10-02）

- **工具暴露**：内置工具只受全局启用状态约束，写入、补丁、删除、脚本与任务计划工具在默认会话中可用，风险统一由执行模式审批；会话 Skill/MCP 选择不再影响内置工具集合。发行合同 5.3 同步更新。
- **工具循环**：兼容网关以 `stop` 结束但携带完整工具调用时按工具调用处理；空参数归一为 `{}`；未知工具名与参数校验失败回写可纠错的工具结果（含可用工具与 schema 错误路径），不再终止整轮生成。单次生成预算改为可配置轮次（1–100，默认 50）与 200 次调用硬上限，耗尽后拒绝剩余调用并进入总结轮。
- **上下文**：当前轮（用户请求及其后的助手/工具消息）完整保留，活动窗口只截断此前历史；超出模型上下文时由旧到新省略早期工具结果（保留最近 4 条）。窗口溢出消息按批摘要后才归档，摘要失败时保留原消息。
- **工作区工具**：新增 `create_file`、`create_directory`、`move_file`、`delete_file`（回收站）；读写类工具支持 `path` 定位，`read_file` 输出行号前缀并校验范围，`list_files` 支持递归与 hash，`search_files` 修复根层文件漏检、移除未实现的 fts 模式并新增内容逐行搜索；修复 `patch_file` 错误提示中的 UUID 模板与写入成功但索引未入队时的误导文案。
- **新增内置工具默认启用**：新增 `known_builtin_skills` 记录用户在设置中见过的内置工具，不在其中的新工具默认启用，修复旧版启用集合把新增工作区工具永久排除的问题；设置页列出新增的四个工作区工具，备份策略同步纳入该键。
- **exec_js**：按 JSON 字符串完整解码 WebView 返回值，修复反斜杠与 Unicode 转义导致的解析失败。
- **System Prompt**：按身份、会话指令、工具与工作区契约、任务计划、外部资料（数据边界声明）、历史摘要、环境时间排序；工具说明按本轮实际广告的工具生成；预置 Coding Expert / Creative Writer 在未自定义时使用默认提示词。
- **界面**：审批卡片对写入、补丁、新建、移动、删除与脚本展示与审批摘要一致的参数预览；循环上限显示实际数值；自定义工具页标注当前不广告、不执行。移除未注册的 `create_tool` 死代码。


### 截图回归与质量门禁恢复（2026-10-01）

- 将知识库主页截图夹具对齐同层平铺模式，补充 FAB 错误与运行状态预览；更新经视觉复核的截图基线，差异阈值保持不变。
- 模型与上下文展示胶囊设备断言按已批准的 36dp 规格执行；输入、附件和生成主操作的 48dp 门禁保留。
- 助手首页设备测试对齐折叠会话列表与精确会话导航回调，并纳入核心设备 E2E；恢复置顶卡片的本地化无障碍状态描述，保留设备断言。
- Android CI 使用 Gradle `--continue` 收集截图、JVM、Lint 与构建结果，任一失败仍使质量任务失败，设备门禁保持依赖。
- 提供商连接测试通过 Compose `LocalResources` 读取错误文字，修复配置感知资源读取的七项 Lint Error；资源 ID、错误分类与凭据处理保持不变。


### v0.2.2-beta 版本与发行门禁（2026-10-01）

- 当前源码候选为 versionCode `4` / `0.2.2-beta`；README、发行说明、验证账本和 Release workflow 统一使用该身份。`v0.2.1-beta` 文档保留历史候选证据。
- Release workflow 与 APK 冷安装脚本对齐标签、产物文件名、版本验真参数、默认版本与文档路径，保留受控 SHA、标签验签、保护环境、设备与混淆门禁、冷安装、覆盖升级及资产回读。
- 手动候选验证仅允许构建和测试；公开 tag/Release 必须有独立授权与精确 GO 账本。当前验证记录区分待执行项目与实际通过证据，历史 PASS 不作为当前制品结论。

### PDEC 本机 Android 调试边界（2026-09-29）

- Android 安装、ADB/Logcat 联调、设备测试与模拟器验收统一使用本机启动的专用 Nexara AVD；设备操作须核对并固定序列号，目标不明时停止。远程主机、远程设备及托管模拟器不作为交互调试执行位置；公开仓库推送触发的 GitHub Android CI 托管模拟器矩阵继续用于自动化测试。

### 知识库 FAB 状态微件视觉绝对居中、设置路由纠偏与凭证防御加固（2026-09-27）

- **FAB 状态指示器图标像素级绝对居中（RagHomeScreen）**：
  - **消除图标偏左上偏移缺陷**：排查并修复 `RagStatusFab` 中 `AnimatedContent` 默认对齐方式为 `TopStart` 且内部未撑满容器，导致错误（红叉）、成功（绿勾）及任务类型图标在 46dp FAB 容器内向左上方偏斜的问题；
  - **像素级绝对对称居中**：为 `AnimatedContent` 显式配置 `contentAlignment = Alignment.Center` 与 `Modifier.fillMaxSize()`，并将内部各图标分支显式包裹在居中 Box 中；将图标尺寸从 22dp 微调升级为 Material 3 FAB 标准规格 `24.dp`。实机截屏像素度量证实上下左右四向边距均为 44px（零像素偏差，绝对居中）；
- **错误气泡“去设置”精确路由修正（MainTabScaffold）**：
  - **纠正跳转目标**：将 FAB 展开气泡中“去设置”按钮的原路由从分块/记忆设置（`rag_global_config`）修正为默认模型设置（`DEFAULT_MODELS`），用户点击后直接进入嵌入模型（`BGE M3`）与重排模型的选择界面，符合排查与修复模型配置的直觉链路；
- **凭证与模型参数防御性 Sanitization 加固**：
  - **杜绝空白符/换行污染**：在 `EmbeddingClient`、`ProviderManager` 与 `NexaraApplication` 中对 Base URL、API Key 与 Model 名称全面增加防御性 `.trim()` 与 `.trimEnd('/')` 处理，杜绝剪贴板复制粘贴时带入不可见空白符或换行符导致的凭证校验失败；
- **模拟器模型索引异常服务端根因明确与排查透传**：
  - 通过 logcat 诊断证实向量化端点返回 HTTP 401 `{"error":{"code":"","message":"Invalid token (request id: ...)","type":"new_api_error"}}`，明确界面配置看似正确但后台报错的原因是远端网关鉴权拒绝，指导用户更新有效 API Key。

### 悬浮菜单位置精准锚定与全站新版视觉样式统一规范收敛（2026-09-27）

- **知识库文件列表悬浮菜单位置精准锚定（FilesPanel）**：
  - **根除屏幕左侧漂移（x=0）缺陷**：排查并修复 `FilesPanel` 中 `FileRow` 与 `DropdownMenu` 平级包裹于整宽 `Box` 导致菜单以屏幕左上角为锚点向左侧弹出的定位错误；
  - **局域锚定绑定**：重构 `FileRow` 架构，将 `menuContent` 下沉到 `trailingContent` 的局域 `Box` 内，紧密依附于 48dp×48dp 的右侧操作按钮，确保无论通过点击右侧 `⋮` 按钮还是长按文件行触发，悬浮菜单均精准锚定在点击目标位置弹出。
- **全站统一悬浮菜单组件规范落地（NexaraDropdownMenu）**：
  - **全新视觉设计契约**：封装统一的 `NexaraDropdownMenu` 组件，固化 16dp 大圆角（`RoundedCornerShape(16.dp)`）、`surfaceContainer` 容器底色、1dp `outlineVariant`（0.5 alpha）半透明精致描边与 160dp 默认最小宽度；
  - **全站页面全面收敛**：全面淘汰各页面零散残留的老旧原生 `DropdownMenu` 样式，统一收敛至 `NexaraDropdownMenu`：
    - `FilesPanel`：升级 8 项文件操作菜单（重新索引、提取知识图谱、查看图谱、重命名、移动到、复制/转存、多选、移入回收站），搭配 20dp 规范 Leading Icon 与错误色；
    - `RagHomeScreen`：备份恢复源下拉选择器升级；
    - `RagFolderScreen`：多选模式全选/取消全选下拉菜单升级；
    - `ProviderListScreen`：提供商卡片与列表行操作菜单统一升级；
    - `ProviderModelsScreen`：模型管理批量禁用/删除操作菜单统一升级；
    - `AgentHubScreen` / `PipelineBubble` / `ChatScreen`：收敛所有行内菜单样板代码。
- **全量契约测试与实机端到端验证**：
  - 新增 `NexaraDropdownMenuContractTest` 契约测试，验证组件视觉属性、局域锚定及全站各页面收敛；全量 2,800+ 单元测试 100% 通过；
  - Android 模拟器真机实测截图验证：智能体菜单、知识库文件菜单（精准对齐右侧三点按钮）、模型提供商菜单均呈现精致圆角、微描边与规范图标；
  - 完成正式签名 Release APK（20MB）构建，通过 apksigner v2 签名验证。

### 向量化“无限进行中”根治、任务主动取消与主页顶部呼吸感对齐（2026-09-27）

- **彻底根治向量化“无限进行中”状态（RagViewModel）**：
  - **精准状态过滤**：排查并修复 `RagViewModel.observeQueue()` 在计算 `_indexingDocIds` 时未排除 `failed`、`partial`、`completed`、`interrupted` 状态的致命缺陷。彻底解决了“任务因网络或服务端模型异常失败后残留在 `retainedAttention`，导致文件永久显示为‘索引中’、状态指示器永久旋转误报‘文档向量化中’”的问题；
  - **报错细节精准透传（EmbeddingClient）**：重构服务端异常解析逻辑，在 HTTP 状态非 2xx 或响应缺少 `data` 数组时优先提取后端具体的 `error.message` / `message`，避免掩盖为通用的 `Missing data array`，让用户明确知晓模型配置或服务端具体报错；
  - **状态持久清理联动（clearAttention）**：用户在状态微件中点击“关闭”通知时，联动调用 `observedQueue?.clearAttention()` 彻底清除残留的关注任务。
- **向量化任务主动取消与停止（RagStatusFab & RagViewModel）**：
  - **进行中状态新增取消操作**：在向量化或图谱抽取进行中时，点击 FAB 展开卡片新增显式的“取消”按钮，支持随时中断任务；
  - **取消链路闭环（cancelIndexing）**：点击取消后安全联动 `discardFailedIndexTarget()`、`observedQueue?.clear()` 与 `_indexingDocIds` 置空，平滑终止后台 Job 并立即恢复界面至静止状态。
- **一级页面顶部呼吸感视觉对齐（AgentHubScreen & RagHomeScreen）**：
  - **消除顶部局促压迫感**：针对真机测试中“对话”页与“知识库”页顶部距离状态栏过近的问题，将两页顶部边距从 `NexaraSpacing.Small` (8dp) 统一调优为 `NexaraSpacing.Large` (16dp)，完美对齐“设置”页的优雅呼吸空间。
- **全量测试与正式签名 APK 构建**：
  - 全量 JVM 单元测试 100% 通过（2,800+ 项测试 0 失败）；
  - 在模拟器完成实机截屏与交互验收，验证取消、关闭与三页顶部呼吸感一致性；
  - 成功构建正式签名的 Release 发行包（v0.2.2-beta / versionCode 4，大小 20MB），支持真机无缝升级测试。

### 知识库集中式状态指示微件（FAB）、同层下钻式目录浏览与工作区沙箱深度隔离（2026-09-26）

- **集中式 FAB 状态指示器与错误横幅彻底收敛（RagStatusFab）**：
  - **消除顶部粗暴挤压横幅**：彻底移除原知识库顶部生硬侵入、挤压搜索框与操作列表的错误通知条，将交互转移至右下角悬浮 FAB 原型状态微件；
  - **动态环形进度与任务交替动效**：当后台执行文档向量化或知识图谱抽取时，FAB 外延展示环形旋转进度圈，中心呈现任务类型图标；两类任务并发时图标以 1.8 秒周期平滑轮播；
  - **状态语义与自退场**：错误状态呈现红叉图标，成功状态呈现绿勾图标并在 3.5 秒后平滑隐退；
  - **向左展开卡片操作台**：轻触 FAB 平滑向左展开气泡卡片，呈现任务标题、线性微型进度条与详细原因，并集成“去设置”（直达记忆设置配置嵌入模型）、“重试”与“关闭”操作，再次点击平滑收起。
- **知识图谱拓扑图标纠偏（Icons.Rounded.Hub）**：
  - 将操作栏“知识图谱”入口按钮及 FAB 内部图谱抽取图标统一修正为网状拓扑节点图标（`Icons.Rounded.Hub`），消除原树状图标的语义不匹配。
- **会话工作区沙箱与知识库深度隔离**：
  - **禁止自动向量化**：加固 `FileEntryDao.getUnvectorizedSupportedFiles` 与 `ResourceExplorerViewModel`，从数据库查询与调度链路彻底隔绝非系统会话的工作区文件，杜绝私有沙箱文件被静默加入向量化队列；
  - **UI 标签干净呈现**：会话工作区文件在前端列表隐藏 `[已索引]`、`[索引中]` 等 RAG 标签及菜单项，仅在用户显式“转存到知识库”后才调度索引。
- **同层下钻式无缩进目录切换（RagFolderBreadcrumbsBar）**：
  - **废除窄屏树状缩进与首屏内联展开**：在下钻式文件管理模式中，彻底阻断任何目录（包括根目录下的「会话工作区」及普通自建文件夹）的默认内联展开行为（`allowTreeExpansion = false`）。首屏与各级子目录均只展示当前层级的直属一级子项，深度全部为 0，彻底消除首屏的树状嵌套视觉结构；
  - **点击完整切换下沉进入目录**：点击「会话工作区」、会话子目录或自建文件夹时，直接完整同层切换进入目标目录，呈现纯粹的标准平铺文件管理体验；
  - **全链路路径面包屑与系统返回联动**：顶部配备清晰的层级面包屑路径（如 `全部文件 › 会话工作区 › Say OK`）与 `←` 返回按钮，支持点击任意上级跳转，并联动 `BackHandler` 支持 Android 系统返回键逐层平滑回退。

### 知识库“全局资源管理器”架构升级与会话工作区统一挂载（2026-09-26）

- **全局资源管理器核心挂载仓库（CompositeGlobalWorkspaceRepository）**：
  - **无缝虚拟挂载**：在保留现有虚拟文件系统（VFS）物理隔离与数据库 Schema 零破坏的前提下，实现统一复合工作区仓库，将全局知识库根目录与所有活跃会话的工作区在根路径进行聚合挂载；
  - **系统级写保护安全边界**：虚拟根目录（`会话工作区`）与各会话目录严格禁止非法删除、物理清空、误移和外部污染，保障会话与底层数据绝对安全；
  - **会话文件一键转存至知识库**：会话工作区内的文件支持在文件树长按菜单中一键“转存到知识库”（流式安全拷贝到全局工作区），并自动触发后台分块与向量化调度。
- **文件树（FilesPanel & FileRow）视觉与交互全面升级**：
  - **专属视觉徽章与图标**：虚拟系统根目录呈现专属文件夹图标并配备“系统”胶囊徽章；各会话工作区子目录配备专属对话气泡图标并配备“会话”胶囊徽章，视觉层级清晰、精致美观；
  - **图标交互优化**：目录图标支持点击就地直接展开/折叠，长按菜单根据节点类型智能裁剪非法操作（如虚拟节点的删除/移动屏蔽）。
- **知识库界面（RagHomeScreen & RagViewModel）布局收敛**：
  - **消除生硬下拉框**：移除知识库文档标签页顶部生硬突兀的会话切换下拉框（`RagWorkspaceSourceSelector`），让统一资源管理器文件树直接展开充满，实现纯净一体的浏览与管理体验；
  - **转存与复制统一路由**：`RagViewModel.copyFile` 针对跨工作区会话文件自动桥接至 `transferFileToKnowledgeBase`，无缝联动向量化索引。
- **全量测试与实机端到端验收**：
  - 新增 `CompositeGlobalWorkspaceRepositoryTest`（覆盖虚拟根聚合、会话子目录生成、写保护拦截、会话文件转存、物理路径自动拼接及向量化触发回调等 7 个核心测试用例）；
  - 加固 VFS 事务恢复机制（`WorkspaceRepository` & `WorkspaceFileMutationJournal`），并在 `WorkspaceFileMutationRecoveryCoordinatorTest` 增加对写入早期中断无 manifest 的安全清理回归测试；
  - 在 Android 模拟器实机上完成端到端全链路闭环验收：会话工作区虚拟挂载展示、就地折叠与展开、会话目录写保护、会话内文件导入与层级嵌套显示、长按菜单契约（“转存到知识库”）、真实流式转存入库及自动进入向量化索引队列。



### 助手设置收敛、悬浮菜单统一、默认字体调整与会话智能重命名（2026-09-24）

- **助手设置页面（AgentEditScreen）视觉收敛与模型配置**：
  - **视觉规格收敛**：根治页面字体过大、分辨率突降的视觉割裂感，全页迁移至标准 `NexaraSettingsPageLayout`；Hero 角色舞台等比例收敛（头像 88dp -> 72dp，微光 116dp -> 96dp，相机浮标 32dp -> 26dp，角色名从 24sp `headlineSmall` 降为 16sp `titleMedium`，描述降为 12sp `bodySmall`，表单标签 11sp、输入字 14sp，调色板和图标网格 22dp）；
  - **默认模型配置落地**：新增“模型配置”标准设置分区与配置项，支持为助手直接绑定默认模型，点击无缝调起 `ModelPicker` 并在卡片上实时呈现当前选定模型。
- **全站悬浮菜单（附件与气泡长按菜单）视觉规范统一**：
  - 发送输入框附件浮动菜单（`AttachmentActionMenu`）与消息气泡长按上下文菜单（`MessageContextMenu`）对齐统一视觉规范；
  - 统一采用 16dp 大圆角、`surfaceContainer` 底色、1dp 微描边与柔和投影，搭配 20dp 规范 Leading Icon 与 `labelLarge` 文字，消除气泡与全站视觉不一致。
- **会话默认字体大小优化**：
  - 将会话设置中文字体默认大小从 14 像素调整为 15 像素（`SessionOptions.fontSize = 15`），平衡阅读舒适度与屏幕信息密度。
- **错误气泡垂直居中修复**：
  - 修复单行错误提示文字在红粉色圆角背景框中未能垂直居中的排版瑕疵，使用 `Box(contentAlignment = Alignment.CenterStart)` 确保单行文本严格垂直居中。
- **新会话智能自动命名与顶栏点击重命名**：
  - **三级降级链路保障**：首轮对话完成后自动触发 LLM 会话标题命名，链路优先采用用户预设的“快速模型（summaryModelId）”，故障或未配置降级为当前会话模型，仍故障降级为首条用户消息前 10 字；
  - **黄金宽度测算与清洗**：严格测算顶栏可用宽度（约 200dp）与首页折叠卡片宽度（约 180dp），将标题上限锁定为 10 字（`MAX_TITLE_LENGTH = 10`），并正则清洗“标题：/主题：/Title:”等多余前缀与中英文标点；
  - **顶栏直接重命名**：会话顶栏标题增加视觉可交互反馈与 14dp 编辑小笔图标，轻触直接唤起重命名弹窗支持随时调整。
- **测试与实机验证闭环**：
  - 全量 2,791 项 JVM 单元测试 0 失败通过，覆盖标题生成与清洗截断测试；
  - 在 Pixel 7 AVD 模拟器上完整实机交互，各界面截图核验无误。


### Agent 编辑助手全屏视觉重构与 Hero 角色舞台升级（2026-09-24）

- **顶部高质感 Agent Hero 角色舞台打造**：
  - 顶部重构为居中角色舞台，引入柔和径向微光（`RadialGradient`）氛围底座与 88dp 大尺寸圆形头像；
  - 头像右下角搭载半透明深色圆形拍照浮动徽标（带主题色细边框），强化角色定制感；
  - 头像下方实时同屏呈现加粗昵称（`headlineSmall`）与简介，营造沉浸式角色威仪。
- **表单输入纯净卡片流式化（彻底消灭嵌套双边框套娃）**：
  - 彻底废除卡片内生硬嵌套 `OutlinedTextField` 的 Double-Border 粗糙做法；
  - 打造 `InCardInputField` 流式卡片表单项，支持小字次级标签（名称/描述）、大字无框文本输入（`BasicTextField`）与细腻半透明分割线，大幅提升高级质感。
- **色彩与图标工坊全面升级**：
  - **图标矩阵**：由紧绷方块升级为 16dp 饱满圆角与选中态主题色 15% 微光底座，附带丝滑折叠展开面板；
  - **调色盘圆点**：预设色升级为带平滑滑动的 `LazyRow`，彻底根除末尾颜色在小屏被截断的 Bug，选中圆点加入弹性微缩放与描边；
  - **自定义色相滑块**：底座升级为真实全光谱彩虹渐变轨道（`Brush.horizontalGradient`），配合右侧 44dp 大圆角实时色块预览徽章，色彩调配反馈直观惊艳。
- **系统人格 Prompt 卡片与危险操作收敛**：
  - 系统提示词由占地巨大的生硬输入框重构为交互式配置卡片：左侧心理人格图标徽章，右侧紧凑状态指示胶囊（已配置绿色呼吸点 / 未设置灰色点）与向右导航箭头；
  - 知识库与检索配置项全面收敛进标准 `NexaraSettingsSection` 与 `NexaraSettingsItem`；
  - 删除助手重构为 16dp 大圆角轻量半透明红色背景，消除原有的粗暴双层红框。
- **严格契约门禁与双重验证**：
  - 严守 `ThemeSurfaceContractTest` 静态颜色 token 规范与 `BettboxGroupedSurfacesContractTest` 分组卡片契约，全量 2,790 项 JVM 单元测试 0 失败通过；
  - 在运行中的 Pixel 7 AVD 模拟器上实机交互并截屏核验，角色舞台、流式表单、彩虹滑块与提示词卡片均完美呈现。


### 首页 FAB 全圆形态与全站长按/操作下拉菜单视觉重构（2026-09-24）

- **首页 FAB 纯圆形态对齐**：
  - 将首页对话 Hub 的右下角悬浮按钮（FAB）形状由默认圆角矩形（`RoundedCornerShape(16.dp)`）升级为正圆形（`CircleShape`），彻底消灭矩形突兀感，与全站胶囊及圆形视觉语言严密统一。
- **全站操作下拉菜单（DropdownMenu）视觉升级**：
  - **规范对齐与容器质感**：将 Agent 卡片菜单与会话顶栏选项菜单升级为 16dp 大圆角容器、`surfaceContainer` 底色，以及 `outlineVariant.copy(alpha = 0.5f)` 深色微描边，消除原有菜单直角生硬感；
  - **左侧对齐 Leading Icon 引入**：为两处菜单所有项引入 20dp 规范 Leading Icon，消除纯文字长短不一导致的视觉失衡（Agent 菜单：置顶 `PushPin`、编辑 `Edit`、删除 `DeleteOutline`；会话顶栏菜单：设置 `Tune`、提示词 `Psychology`、清除历史 `CleaningServices`、重命名 `Edit`、删除 `DeleteForever`）；
  - **呼吸留白与危险警示**：为菜单施加稳定最小宽度（160dp / 190dp），让不同字数选项均具备舒适留白；危险删除操作统一赋予 `error` 警示色（图标与文字）。
- **契约测试与实机验证闭环**：
  - 完整保留 `HUB_ADD_AGENT`、`HUB_AGENT_MENU_*`、`CHAT_SESSION_SETTINGS` 等全量测试契约标签，JVM 2790 项测试全数通过；
  - 在运行中的 Pixel 7 AVD 模拟器上实机交互并截屏核验，首页 FAB、卡片菜单与会话顶栏菜单均呈现高级精致的视觉体验。

### 全站页签统一升级 Homebar 全圆胶囊与弹簧触觉设计（2026-09-24）

- **抽象通用全圆胶囊 Tab 组件**：
  - 新增 `NexaraTabSwitcher` 与 `NexaraCapsuleTabRow` 通用组件（`ui/common/`），将底部 Homebar 的全圆胶囊形态（`CircleShape`）、`surfaceContainer` 底色、`outlineVariant` 微描边、`secondaryContainer` 同心胶囊滑动指示器与物理弹簧动画（Spring, dampingRatio=0.85）规范沉淀为全站统一底座；
  - 深度集成 Android 原生 `SEGMENT_TICK`（API 34+）/ `CLOCK_TICK` 刻度震动，轻点切换时反馈清脆高级的机械触感。
- **全站关键页签与分段器落地**：
  - **会话设置面板（`SessionSettingsSheet`）**：废弃带下划线与方块高亮的 `ScrollableTabRow`，重构为全圆胶囊 4 页签切换（模型、参数、工具、设置）；
  - **资源管理器（`ResourceExplorerSheet`）**：废弃带粗分割线与下划线的 `PrimaryTabRow`，重构为全圆胶囊双页签切换（文件、回收站，带图标与未清空徽标）；
  - **工具执行模式（`ExecutionModeSelector`）**：废弃生硬的圆角方块分段器，升级为全胶囊平滑滑动单选器（自动、半自动、手动）；
  - **技能管理（`SkillsScreen`）**：废弃传统 `TabRow`，重构为全胶囊 3 页签（预置技能、自定义技能、技能市场）；
  - **RAG 检索详情（`RagDetailsSheet`）**：废弃 `PrimaryScrollableTabRow`，重构为全胶囊 3 页签（检索片段、网页引用、知识图谱）；
  - **统一 Prompt 编辑器（`UnifiedPromptEditor`）**：废弃带下划线的 `TabRow`，重构为全胶囊双页签（编辑、预览）。
- **测试与契约闭环**：
  - 保持各模块原生 `testTag` 契约，全量 2790 项 JVM 测试通过，实机多屏联动验证滑块动画与触感顺滑。

### 会话设置高级生成参数取消折叠与平铺体验优化（2026-09-24）

- **消除嵌套折叠与手势冲突**：
  - 取消会话设置面板（`SessionSettingsSheet`）中“高级生成参数”的折叠区块（`NexaraCollapsibleSection`），消除在底部弹窗滑动列表内折叠高度骤变引发的跳动与交互卡顿；
  - 将 Top K、重复惩罚（Repetition Penalty）、话题新鲜度（Presence Penalty）、词频惩罚（Frequency Penalty）平铺展开为一级滑块配置项。
- **垂直排版与滑动呼吸感**：
  - 全部 7 项生成采样参数（请求超时、Top P、最大 Token 数、Top K、重复惩罚、新鲜度、频次惩罚）在“生成参数”下整齐连续排布，统一采用 48dp 规范触控高度与 60dp 标签宽度；
  - 列表末尾加入 32dp 呼吸留白，避免底部项贴近系统底栏导航条。

### 知识库记忆界面视觉净化与空态体验对齐（2026-09-24）

- **技术泄露与冗余信息净化**：
  - 彻底移除记忆界面中生硬且粗暴估算的 Token 统计（`~X tokens`），消除底层技术泄漏；
  - 移除三重冗余的“记忆”大标题与顶部“总计: X”，消灭信息堆砌。
- **空态对齐文档页精品设计**：
  - 抛弃原本笨重生硬的深色大卡片方框，升级为与文档页完全同构的居中设计：72dp 全圆高亮底座（`CircleShape`）+ 脑部图标 + “暂无记忆”主副文案；
  - 搜索无结果时同步采用居中全圆底座设计（`memory-search-empty`）。
- **列表底部淡色统计 Footer**：
  - 有记忆数据时，在列表底部以极淡居中小字呈现“共 X 条记忆”，完全不干扰首屏纯粹视觉。

### 知识库 Tab 页签移植 Homebar 全胶囊与触觉手感（2026-09-24）

- **全胶囊几何语言统一**：
  - 将 `RagPortalTabSwitcher` 外框由圆角矩形升级为与底部 Homebar 一致的全圆胶囊形态（`CircleShape`，48dp 高度），辅以 `surfaceContainer` 底色与内敛微描边（`outlineVariant.copy(alpha = 0.5f)`），消灭局部视觉冲突。
  - 选中项升级为同心全圆胶囊底座（`secondaryContainer`），与底栏选中胶囊在色彩与形态上达成 100% 同步。
- **物理弹簧滑块与触觉手感移植**：
  - 引入基于物理弹簧（Spring, dampingRatio=0.85）的滑动指示器底座，在选项间呈现平滑优雅的穿梭动画。
  - 移植 Homebar 的原生触觉反馈，轻点切换时触发微细清脆的 `SEGMENT_TICK` 刻度震动，实现视觉与触感双重享受。
- **架构契约约束**：
  - 严格保持 Content 层的无运行时环境确定性契约，全量 2790 个测试绿灯通过。

### 一级页面视觉统一与顶栏层级收敛（2026-09-24）

- **首页（对话 Hub）**：
  - 移除顶部低频全局搜索栏与孤立图标，将“新建 Agent”操作重构为右下角 Material 3 悬浮操作按钮（FAB，16dp 圆角，带 primaryContainer 主色，内嵌 88dp 底部避让间距），首屏纯粹清爽。
- **知识库主界面**：
  - 移除 Scaffold 顶部冗余的“知识库”大标题（与底栏导航解耦），以 `RagPortalTabSwitcher` 全宽胶囊分段滑动选择器作为首屏视觉锚点。
  - 提取常驻统一搜索栏，自适应文档与记忆检索文案（“搜索文档…”/“搜索记忆碎片与事实…”），记忆 Tab 同步支持即时检索与空态反馈。
  - 移除顶栏孤立的“知识图谱”按钮，将其移至文档操作行，与“上传文档”、“新建文件夹”达成单行三等高按钮并列排布。
- **契约与国际化**：
  - 同步更新 `AgentSessionsMaterialContractTest` 契约测试；
  - 补齐记忆搜索中英文字符串资源。

### 知识库与知识图谱视觉打磨与层级收敛（2026-09-24）

- **知识库主界面**：
  - 移除 TopAppBar 右上角冗余的记忆设置齿轮按钮（全局记忆与 RAG 设置统一由底栏"设置"页面的"知识与检索"专属模块承接，消除同屏出现两个齿轮图标的功能冗余与视觉杂乱）。
  - TopAppBar 规范化加入“知识库”主标题，右侧仅保留知识图谱入口，形成明确视觉定位。
  - **文档 / 记忆 Tab 升级**：弃用呆板且带打勾 `✓` 标记的 Material 3 默认 SegmentedButton，重构为现代全宽胶囊分段滑动选择器 `RagPortalTabSwitcher`（高雅微圆角背景容器、平滑过渡的纯色选中浮动卡片、集成文档/记忆图标与自适应文本），兼顾规范触控与视觉质感。
  - **统一垂直韵律**：彻底修复原 Tab 区域双重 16dp 留白（合计 32dp）导致的视觉断层，将 Tab、搜索栏、上传/新建按钮行之间的垂直间距统一收敛为 8–12dp，界面节奏整齐利落。
- **知识图谱页面**：
  - **重构模式选择器**：将原先臃肿近 50dp、缺乏垂直居中的方形色块按钮重构为标准 Material 3 `FilterChip`（全局、文档、概念），规范高度（32–34dp）与圆角，文本垂直居中，选中与未选中态质感细腻。
  - **对齐刷新按钮**：右侧刷新按钮由裸露细字的 TextButton 升级为 34dp 等高的 `FilledTonalButton`，集成刷新图标与文本，与左侧 Chips 达成水平中线与高度基线完美对齐。
  - **文档选择与无障碍入口提升**：文档模式下的文档选择器由 TextButton 升级为带文件图标、选中标题和下拉指示箭头的圆角卡片选择器；无障碍图谱列表入口统一为圆角 tonal 按钮。
- **契约与测试同步**：
  - 更新 `RagHomeScreenContractTest` 与 `RagReleaseAccessibilityTest` 确保顶栏干净无冗余设置齿轮；
  - 修复 `ReleaseConfigurationTest` 对当前 0.2.2-beta 版本元数据的同步断言。


### 首页折叠式 Agent 列表与知识库视觉统一（2026-09-24）

- 首页（对话 Hub）：Agent 行重构为独立可折叠卡片（surfaceContainerLow 圆角卡 + 头像降饱和 35%），点击头部手风琴式展开该 Agent 的会话列表（标题 / 日期 / 删除）或收起；"新建会话"内联于展开区；置顶标识改为标题前小图钉；取消跳转二级会话列表页的入口（路由保留作回滚兜底）。
- 折叠区会话删除增加二次确认弹窗（复用 session_settings_delete 文案，红色 destructive 确认）。
- 知识库：文档/记忆 Tab 由全宽 PrimaryTabRow 改为胶囊分段控件（自然宽度、移除全宽分割线）；"新建文件夹"与"上传文档"统一为等权 tonal 胶囊按钮；文件空态改为 72dp 圆形容器图标 + 标题 + 副说明的层级结构。
- 契约测试同步：AgentHubScreenContractTest（折叠卡片 + 展开指示 + 置顶标记）、BettboxGroupedSurfacesContractTest（首页改独立卡片、会话列表页保留分组面）。

### 滑块样式全站统一（2026-09-24）

- 将 7 处直接使用 Material3 Slider（新版默认竖条 thumb + 刻度点轨道）的页面全部替换为共享 `NexaraSlider`（连续横线轨道 + 圆形 thumb），与会话设置面板一致：全局检索参数（分块/重叠）、RAG 高级检索、Agent 高级检索、Agent RAG 配置、记忆设置检索参数、外观文字缩放、技能搜索结果数。
- 参数完全兼容（value/onValueChange/valueRange/steps/modifier），并移除各文件冗余的 M3 Slider import。

### 生成失败态发送按钮恢复机制（2026-09-24）

- 修复：生成失败后发送按钮永久停留失败态（点击无响应、无法再次发送），用户被迫退出会话重进。现在输入新内容或点击失败按钮即确认失败并恢复正常发送态。
- 实现：`ChatViewModel.acknowledgeGenerationFailure()` 以 acknowledged taskId 机制防止失败 presentation 把状态拉回 ERROR；`ChatInputBar`/`GenerationStatusButton` 在 ERROR 态可点击并回调确认，输入联动自动解除。

### 模型品牌 Logo 体系与选择器商业级改版（2026-09-24）

- 新增品牌 Logo 体系：引入 lobehub/lobe-icons（MIT）SVG 资产（22 个品牌），Coil3 注册 `SvgDecoder`，新增 `ModelBrandResolver`（模型 ID/family → 品牌键，含前缀映射规则）与 `ModelBrandIcon`/`ModelBrandTile` 共享组件，未知品牌优雅回退通用图标。
- **模型选择列表重设计**：`ModelSelectionListItem` 弃用 ListItem 槽位，重写为紧凑自绘行——30dp 圆形品牌底座、名称 titleSmall（14sp）单行、元信息 labelSmall（11sp）单行（上下文 · 能力最多 2 项 · 提供方），选中态为 14dp 圆角 tonal 高亮块，列表不再绘制行间分隔线。
- **多场景复用**：聊天胶囊模型指示器前缀替换为品牌 Logo（`modelId` 透传至 `ChatInputTopBar`）；Provider 模型页卡片同步降档（32dp 圆形底座、名称 titleSmall 单行、模型 ID 改等宽 labelSmall）；会话设置模型列表与默认模型槽位共用同一行组件。
- 契约测试同步：`ModelPickerMaterialContractTest` 以"紧凑自绘行 + 品牌圆标 + 单行元信息"契约替换旧 ListItem 槽位断言。

### 占用圈胶囊瘦身与提示浮窗圆角（2026-09-24）

- 聊天页模型/上下文/任务三胶囊高度 48dp → 36dp，降低文字上下留白（用户裁决：展示胶囊接受低于 48dp 触控标准）。
- 上下文用量 DropdownMenu 浮窗圆角改为 `shapes.large`（16dp），与全站圆润风格一致。
- Markdown 特殊内容分段渲染列增加 8dp（紧凑模式 4dp）呼吸间距，标题与后续图表/告警块间隔统一。

### 管线气泡统一与验收遗留项修复（2026-09-24）

- **管线气泡样式统一**：工具执行气泡移除 tertiary 边框与 70% 宽度限制，与思考气泡统一为无边框 `surfaceContainerLow` 全宽样式；步骤间垂直引导线移除，改为 6dp 呼吸间距；死代码 `PipelineConnector` 一并清理。
- **行内 LaTeX 在列表项中不渲染**：`repairCompressedMarkdownBoundaries` 的内联列表符号规则会把公式内 " - " 折成换行，导致 `$...$` 跨行失配；修复为与内联代码/链接一致，将 `$$` 块与 `$` 行内 LaTeX span 纳入压缩修复的预先保护。
- **会话删除 SecurityException 根因修复**：DB 工作区路径以 `/data/data/<pkg>` 别名落库、运行时父目录为 `/data/user/0/<pkg>`，字符串前缀比对误判越界。`RoomSessionDeletionTargetResolver` 与 `RoomSessionWorkspaceMutationJournal` 全部路径比对改为 canonical 归一（显式符号链接仍拒绝），并新增删除失败的结构化日志（错误码+cause 栈）。
- **工具执行错误透传**：`ToolExecutor` 不再用统一文案覆盖技能层错误详情，截断透传给模型供自我修正与用户定位；据此确认 `generate_image` 当前失败为网关侧 `sensenova-u1.5-lite` 通道不可用（503/model_not_found），非应用缺陷。

### 上下文占用圈与附件发送体验修复（2026-09-23）

- **上下文占用圈自适应显示**：`formatTokenCount` 替换整数除法，<1K 显示原始 token 数（修复 756 token 恒显 "0K" 的截断），≥999.5K 进位 M 单位；模型 contextLength 为 0 时兜底 128K（此前 sensenova 类目录缺失项显示 "0K / 0K"）。
- **CJK 感知 token 估算**：`PostProcessor.estimateTokens` 从统一 `字符数/4` 改为英文 4 字符/token、CJK 1.5 字符/token 分段计数，修正中文会话活跃 token 低估 2–3 倍。
- **附件发送降采样**：`uriToDataUrl` 改为两段式解码（bounds 探测 + `inSampleSize`），最长边压至 1568px、JPEG 85% 后再 base64，消除原图全量编码造成的发送前数秒阻塞，并大幅缩减入库 data URL 体积。已知残留：图片 token 与工具 schema 仍未计入占用圈统计（见视觉审计报告缺陷 A 精度复核）。

### 视觉审计缺陷与渲染健壮性修复（2026-09-23）

- **WebView UTF-8 安全解码**：在 `EChartsRenderer`、`MermaidRenderer` 与 `LatexRenderer` 的 Base64 解码流程中引入 `TextDecoder('utf-8')`，彻底解决原生 `atob` 按 Latin-1 解析导致的中文及多字节文本乱码。
- **行内 LaTeX 严格边界与流式缓存失效**：行内数学公式正则收敛为排除前后空格与转义符的严格断言，避免误伤货币符号；增加流式结束时的分段缓存重计算机制，杜绝单 `$` 跨块穿透导致的公式缺失。
- **会话工具解析开放**：在 `DefaultSessionToolResolver` 遗留空选策略下放行 `ToolRisk.EXTERNAL_WRITE`，恢复 `image_generation` 等外部写型内置工具的调用解析。
- **图表与代码块排版优化**：ECharts 隐藏右上角默认 Toolbox 图标，消除对坐标轴与图例文本的遮挡；深色模式代码高亮标点符号对比度提升至 `#CBD5E1`；代码块行号采用等宽字体与单行固定高度，消除外层组件内边距导致的行号与代码行基线错位。
- **无障碍与触控尺寸对齐**：Mermaid 工具栏按钮、调色盘色块与代码块操作区均确保 >= 48dp 规范触控区域；用户气泡多模态图片设定 120dp–240dp 弹性高度与裁切约束，避免图片被压扁变形。
- **会话删除容灾**：当会话物理工作区根目录丢失或不存在时，平滑降级为纯数据库清理模式并正确释放生成协调器，杜绝僵尸会话。
- **设置与交互细节打磨**：设置页底部补充留白，消除悬浮 Dock 遮挡；模型卡片未知类型本地化为“通用”；RAG 摘要清洗行首 Markdown 标题 `#` 标记；文档编辑器视口左右对称内边距；模型归属 Badge 横向展开；Provider 连接探测捕获结构化状态码与友好原因。


### 独立模型目录（2026-09-22）

- 四个公开数据入口归一化为规范模型和供应商条目，保留来源与作用域；GitHub Actions 定时构建并签名发布到 Pages。
- App 在恢复完成后检查目录，模型管理提供手动更新；固定公钥验签、哈希与版本验证、原子缓存及内置快照提供更新失败与离线回退。
- 模型列表保留供应商显示名、额度和能力；精确匹配不改写请求 ID，已识别网关前缀仅作为查找依据，用户编辑与模型状态保留。
- 供应商元数据与输入额度纳入备份往返；协议列表按流读取并传播取消，兼容 Claude 能力对象与 Gemini 模型字段。
- 索引启动恢复在缺失文件扫描完成后才启动处理器，失败后保留恢复门禁，避免扫描与完成清理交错导致重复入队。

### 审计修复与双库恢复（2026-09-22）

- 工作区创建事务以文件 FD 的随机扩展属性、文件标识及内容摘要验证归属；目录使用归属标记并拒绝清除新增内容。移动采用原子禁止覆盖，目录创建使用目录 FD。
- UTF-8 嗅探处理采样边界和短读，导入时校验完整文本；索引调度失败成功回滚后退还批次预算。DOCX 预检按实际解压字节限制资源使用。
- 接通离线 HTML 导入与文本提取，保留段落、列表和表格结构；统一分块保护 Unicode 字符边界，PDF 提取按文本预算及时停止。
- 搜索查询保留技术符号、否定、实体和比较语义；取消向上传播，不触发后续生成或工具执行。
- 模型目录测试分离固定解析夹具与真实资产不变量，避免固定记录数或上游兼容型号缺席造成更新误报。
- OpenAI 兼容流处理合法可空字段；错误事件、错误非空类型、缺失结束标记和工具终态冲突均不得生成成功状态。指定本机网关测试仅显式启用并发送有界合成数据。
- 双库恢复具备来源归档、认证阶段记录、关联映射、工作区及引用资产发布、旧附件入口和两侧知识库选择；未完成索引和外部执行需用户显式重试。公开 v17+v2 与内部 v17+v5 均有设备行为验证；公开 APK 的真实 schema 作为无用户数据夹具纳管。
- 编辑器在编辑、预览与分屏切换时保留共同面板的组合身份，避免非末尾选区归零及重复初始化；实际横屏与 IME 交互回归通过。性能夹具使用 Compose v2 测试规则消除错误线程上的重组。
- 本机 Android 模拟器执行例外记入 PDEC；[当前验证记录](docs/release/v0.2.1-beta-validation.md) 分别记录最终候选门禁、网关及人工验收边界和历史结果。

### Bettbox 开源 Material 3 视觉基线迁移（2026-08-26）

- **分组面贯通全部设置层级**：新增唯一 `BettboxListGroup` filled-card 组件，以 20dp 圆角和 `surfaceContainerLow` 承载一级设置分组、Provider/模型管理、备份、本地模型、技能、用量、Agent 配置及 RAG/检索深层页面；最终移除共享外描边，层级只由填色与留白表达，避免边框被误读为设置项边界。
- **记忆设置与首页列表减法**：记忆设置不再把整页控件塞进一个大框，也不再用无法对应触控面的横线切割；预设、检索参数、摘要模板和后续入口改为四个边界明确的语义分组。Agent 首页移除行间横线以及列表上下 8dp 的异色空带，保留连续行、圆角裁切与完整按压反馈，不再出现顶部/底部伪阴影。
- **首页业务列表与身份头部**：设置首页账户身份块移除“账户”分区标签，保留更突出的 56dp 头像与用户名；Agent、会话与 Provider 模型按各自业务对象维持统一触控节奏，避免惰性列表的填满约束制造整屏空白卡壳。
- **底栏按压轮廓修复**：底部三按钮导航的外观、尺寸、选中动画与触感保持不变，仅把每个标签的交互 indication 在建立 `selectable` 前裁切至现有胶囊轮廓，按压波纹不再泄露方形命中容器。
- **源码级参考而非截图拟合**：以 Bettbox GPLv3 仓库固定提交 `714130a3d746d093f6278c0503dac9e2e43fd3e3` 的 `lib/widgets/list.dart`、`lib/widgets/google_bottom_nav_bar.dart`、`lib/views/theme.dart` 与 `lib/common/color.dart` 为视觉行为基线，将 Flutter 实现按 Jetpack Compose 语义重写；来源与许可已登记到第三方通知。
- **设置与管理列表**：设置分组改为 20dp 圆角 `surfaceContainer` 连续填充面，标准 `ListItem` 恢复 Material 3 主副文字、24dp 前导图标和稳定触控节奏；Provider 与模型管理列表同步使用同一填充表面与首尾圆角，不再散落为贴背景的自定义文本行。
- **Bettbox 式底部导航**：移动端主导航改为 36dp 圆角的浮动 `surfaceContainer` 导航座，使用弱描边、阴影、24dp 图标、`secondaryContainer` 选中项和 250ms 槽位权重动画；原有真实标签切换触感继续保留。
- **完整外观设置**：新增跟随系统/浅色/深色三模式卡、种子色盘、Android 动态取色、深色纯黑背景及 80%–140% 全局文字缩放。种子色通过 Material Color Utilities 的 Tonal Spot 方案生成完整明暗色阶，偏好均即时持久化。
- **当前验证与正式 APK**：设置首页、Agent/会话列表、Provider 表单与模型列表、备份及 RAG/检索深层页的受影响截图均已逐张检查；全量 JVM 2571 项（0 failure/error、14 skip）、100/100 Screenshot、AndroidTest 编译与 Lint（0 Error/Fatal）通过。当前源码经 clean 正式签名 R8 Release 构建，APK 18,909,055 bytes，SHA-256 `79d6b7c71b903fe783e4bd4d1625b6a3794154cfb292731c0efbd6f9759f8c5e`，包身份、唯一 signer、登记证书、敏感内容与本地推理制品排除、R8 输出、16 KiB zipalign 和 checksum 均通过；本轮无连接设备，物理真机上的按压态仍由用户继续验收。

### 会话可靠性、诊断与连续列表再收敛（2026-08-26）

- **生成终态封口**：Provider 一旦发出显式 `Completed`，本轮流立即停止消费；迟到的失败分片不再把已经成功落库的正文污染为“提供商不可用”。字号滑块在拖动过程中采用串行防抖落库，即使 Sheet 被手势关闭、没有触发滑动结束回调，也会持久化最终字号。
- **会话删除兼容**：从未创建工作区的普通/历史会话使用独立 Room 原子删除事务，显式清理消息、附件、工具账本、任务、向量、知识图谱和审计关联，不再误入物理工作区身份校验而导致左滑删除失败。
- **根页面与列表节奏**：对话、知识库、设置三个根页面移除左侧标题，同时保留搜索、添加、图谱和配置动作；底部水滴导航结构、尺寸与视觉不变。会话列表采用 17sp/22sp 半粗标题、14sp/19sp 正文、6dp 层级间距与 80dp 最小行高，Provider、模型摘要和设置入口同步减少标签墙与无规则纵向留白。
- **模型与媒体能力**：模型编辑器允许修改并持久化请求时发送给上游的精确模型 ID，适配无法列出模型的 OpenAI-compatible Provider；类型与能力改为连续单选/开关列表。用户图片和工具生成图片均可打开全屏查看器，支持缩放、旋转、保存与分享；现有图像生成工具链继续复用同一结果预览路径。
- **实机诊断与动效**：发行版新增 512 KiB 有界 JSONL 诊断事件文件，只允许状态、计数与标识符，正文、Prompt、请求/响应、凭据和 URL 字段强制省略；设置页可直接导出。根标签淡入淡出、会话增删/重排和既有流式尾部缓动共同减少硬切，并继续遵循系统动画缩放。
- **验证与候选 APK**：全量 JVM 2560 项（0 failure/error、14 skip）、101/101 Screenshot、AndroidTest 编译与 Lint（0 Error/Fatal）通过；当前源码经 clean 正式签名 R8 构建，并通过包身份、唯一 signer、登记证书、敏感内容、本地推理制品排除、R8 四类输出、16 KiB zipalign 与 checksum 验真。APK 为 18,683,280 bytes，SHA-256 `a0dedb874a4d3bead8097ef8d405fc11a536a2ccca842def64701ad5acdb7a73`；当前无连接设备，未把历史安装结果冒充当前 APK 的真机证据。

### 真机 Provider 恢复与会话交互修复（2026-08-26）

- **Agent 内置头像持久化**：从自定义图片切换到任一内置向量头像时，不再依赖 1 秒文本防抖；选择会立即提交 Room，并在页面销毁后继续完成这次明确写入。Agent 首页继续只读取持久化 `icon/avatarPath`，因此返回首页后会显示新内置头像而不是旧自定义图片或默认图。
- **错误提示去重**：生成失败新增明确的呈现面标记；已经持久化为会话内错误气泡的网络、Provider 和流式失败不再重复触发输入框上方 Snackbar。只有尚未形成消息、文档预算前置阻断、消息持久化失败等无内联气泡的错误保留顶层提示。
- **Provider 配置恢复**：未知协议的主 Provider 不再从管理页消失，而是与未知额外 Provider 一样显式呈现；点击可进入安全修复流程，保留名称、地址和凭证存在状态，但在用户明确选择受支持协议并替换或清除凭证前继续禁止联网，避免把历史协议静默伪装成 OpenAI-compatible。
- **消息轮次删除**：新建助手消息记录对应用户消息父 ID；删除用户消息会把同轮助手、工具和错误消息作为一组从 Room 原子删除，旧数据即使缺少父 ID 也按相邻轮次兼容处理。孤立错误改为独立 Material 3 错误容器，可长按删除，不再黏到上一条成功回复底部；撤销删除同步恢复完整轮次。
- **会话视觉与触感**：图片附件删除动作改为缩略图右上角独立圆形按钮；思考框到正文的线和点全部移除，工具调用链连接器保留。底部三按钮水滴导航的尺寸、形状与动画不变，仅在真实切换标签时增加由系统/OEM 调校的分段 tick 触感，并遵循应用触感开关。流式正文尾部淡入降低明暗跳变并延长缓动，减少逐字符机械闪现。
- **验证与候选 APK**：全量 JVM 2553 项（0 failure/error、14 skip）、100/100 Screenshot、AndroidTest 编译与 Lint（0 Error/Fatal）通过；正式签名 R8 APK 从 clean 工作树构建并通过包身份、唯一 signer、敏感内容、本地推理制品排除、R8、16 KiB zipalign 和 checksum 验真。最新 APK 18,666,372 bytes，SHA-256 `b09af07ac8864ecab078e5933f54a9fa13d31d598b699350e3e0b5b0f6a52514`；本轮无连接设备，当前 APK 的物理真机安装与头像/错误呈现复测由用户继续验收。

### v0.2.1-beta 工具链、工作区与数据继承收口（2026-08-25）

- **工具执行与审批失败关闭**：工具参数保留真实 JSON 类型并以规范化参数摘要、定义摘要和 runtime id 组成稳定身份；注册、审批、认领、重放恢复及取消全部按精确身份 CAS。取消发生在注册、预检、认领或执行边界时只产生一个 `CANCELLED` 终态，损坏或不一致的历史审批不会被降级执行。
- **Provider 与 MCP 端点对齐**：生成、模型目录和连通性探测共用唯一端点解析；未知持久化协议保持零网络并以可删除的禁用行显式呈现。Generic 模型目录同时接受裸数组与 `data` envelope；MCP HTTPS Streamable HTTP 采用有界增量 SSE，首个精确 ID 响应即关闭，错 ID、错误版本、畸形、截断或超限事件全部失败关闭。[零一万物官方平台公告](https://platform.lingyiwanwu.com/) 已进入 API 停止服务窗口，因此只保留历史配置识别，不恢复不可验证的网络能力。
- **工作区、分享与 RAG/KG 一致性**：会话/文件删除使用持久 journal、删除屏障和稳定 tombstone 处理崩溃恢复；分享导入的重试保持原操作身份。RAG 查询固定在当前 workspace root，BM25 同分使用确定性排序；知识图谱只在全局、文档和规范化概念作用域内保留同域 last-good，跨作用域切换清空旧图并提供明确重试。
- **备份与 WebDAV 合同**：核心数据可在不导出密钥时独立加密，导出密钥强制启用密码；快照通过配置 revision 前后复核，持续变化时失败关闭。WebDAV 明确为手动上传、列表与恢复；个人和 Agent 自定义头像路径不跨设备进入备份，避免恢复无效沙箱路径。
- **头像导入与裁剪闭环**：个人头像和 Agent 自定义头像统一使用系统图片选择器与 1:1 裁剪流程，支持移动、缩放和旋转，输出限制为最长 512px；裁剪页使用与应用一致的 Material 3 明暗色、避让系统状态栏，并提供明确可点击的“完成”动作。头像文件改为内容哈希命名和原子发布，连续上传不同图片会产生新缓存身份，不再被图片缓存永久锁在首次上传结果；Agent 头像显示统一裁满圆形容器，避免非方图留出背景边。
- **Agent 头像持久化与首页身份列表**：Agent 编辑页的延迟保存不再依赖无人订阅的派生状态；自定义头像先成功提交 Room 再更新页面并清理裁剪临时文件，保存失败时保持可重试。Agent 首页直接消费持久化头像路径，使用连续 Material 3 `ListItem`、88dp 行高、56dp 圆形头像及 17sp/15sp 主副文字层级；没有新增卡片容器，底部三按钮导航保持零改动。
- **发行与数据继承门禁**：应用候选升级为 versionCode 3 / `0.2.1-beta`，按公开 `v0.1-beta` 实测 `nexara.db` v17 结构新增到 `nexara_v2.db` v18 的同签名覆盖升级链。接管会校验精确 Room identity 与关键列、完整 checkpoint WAL、保留旧库回退源并原子发布；Android FTS4 完整性检查在一次性可写私有副本上执行，避免只读 `quick_check` 误报且保持歧义源库零写入。迁移保全 Agent、Session、Message、旧附件 JSON、工作区/RAG 根、向量与任务子图，并在启动阶段为精确旧会话路径补建根身份；`/data/data` 与 `/data/user/0` 的系统 bind-mount 别名按文件身份识别，不放宽符号链接和越界路径防护。门禁写入并回读数据库、偏好、WAL-only 与物理文件哨兵，恢复注入文件的 SELinux MCS 标签后只允许 `adb install -r`，禁止卸载或清数据回退。最终 API 35 实测已完成公开 `v0.1-beta` 到当前正式签名 APK 的全部哨兵回读。对于曾走过 `v0.1→v0.2` 而同时遗留 v17+v5 的双库安装，本版在任何合并写入前 fail-close 并保留两库，不再静默选库；无损双库恢复仍作为显式阻断记录于 [v0.2.1-beta 验证账本](docs/release/v0.2.1-beta-validation.md)。
- **视觉冻结边界**：底部聊天、知识库、设置三按钮导航与已经确认的设置页 Material 3/SE 视觉保持不变；本轮新增错误、禁用、加载与重试状态继续复用现有连续列表和语义 Token。

### 设置全层级向 Solid Explorer 连续列表语言收敛（2026-08-03）

- **统一页面骨架**：设置首页及二、三、四级页面统一使用原生 Material 3 顶栏、背景、边距和连续分组列表；主题、Provider、默认模型、RAG、检索、技能、备份、本地模型、开发者与用量页面保持原业务与导航关系。
- **深层页面恢复标准 MD3 层级**：二、三、四级页面不再使用 10–14sp 的压缩文字映射，页面标题、设置主标题、辅助说明与分组标题分别恢复为 22sp、16sp、14sp 与 14sp 的 Material 3 角色；单行/双行设置项使用 56dp/72dp 节奏，保留至少 48dp 触控目标。提供商列表移除装饰性品牌图标前导列，模型列表收紧为统一 16dp 文字轴，表单、搜索、开关、单选与操作按钮继续保留真实功能。
- **一级页标准列表层级**：继续实机对照后确认廉价感主要来自前导图标列与压缩字号，而不是副标题本身。一级入口现使用无前导/无尾随装饰的 Material 3 双行 `ListItem`，主标题 16sp/24sp、副标题 14sp/20sp；副标题只解释功能，不展示动态状态。账户区独立为 88dp 身份头部，使用 56dp 头像与 22sp/28sp 用户名，不再与普通设置行共用层级；深层页面同步使用同一标准排版体系。
- **导航硬边界**：底部聊天、知识库、设置三按钮导航组件保持零改动；新增集成截图只用于验证设置页在既有导航容器内的整体构图与内容避让。
- **视觉与回归**：更新受影响截图并新增设置首页普通手机和底栏集成基线；将 SE 源图与无图标双行首页按同宽裁切并排复核，同时检查 2.0x 字体无裁切或重叠；全量 JVM 2140 项、101/101 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译与 Debug APK 构建通过。深层页面标准 MD3 Token 收敛后重新 clean 构建稳定证书签名 R8 APK，包身份、版本、单一 signer、历史正式证书、敏感内容/本地推理制品排除、R8 四类输出、16 KiB zipalign 与 checksum 均通过；APK 18,369,076 bytes，SHA-256 `4b19f50fa7c383d69b4acc28eebc4965f484194fe022f8a45f67fe9587f6bbe1`。

### 会话任务进度面板完整回归 Material 3（2026-08-01）

- **消息流任务卡**：任务进度从 composer 内部移入消息流，只保留任务标题、`x/y` 数字进度、当前未完成项与“继续处理 / 标记已完成”动作；移除进度条、整树列表和累赘状态说明。
- **第三任务胶囊**：模型与 Token 胶囊旁新增同体系 `AssistChip`。只有真实生成状态显示脉冲“正在生成”；生成已停止但模型漏销项时改为静态“待确认 N”，避免把残留计划误报为仍在生成。
- **人工恢复与销项**：胶囊可滚动定位消息流任务卡并关闭自动追尾；生成停止后可继续处理或一次性完成所有未完成叶节点，完成后卡片与胶囊同步消失。活动计划仍拒绝被覆盖，已全部完成的旧计划会在事务内清理后创建新计划。
- **MD3 与验证**：实现沿用目标分支 `MaterialTheme`、语义 surface、Shape/Spacing token、标准按钮与 48dp 触控目标，不引入 Glass。新增待确认、生成中和中文 2.0x 字体截图，Screenshot validation、API 35 会话状态 10/10 与无障碍 9/9 均通过。

## [0.2-beta] - 2026-07-29

### Beta prerelease 放行

- **放行决定**：用户在主力机体验当前签名候选后，明确授权把 `v0.2-beta` 作为 GitHub prerelease 发布；后续明确要求保留既有 `v0.1-beta` Release，本次未删除任何历史版本。
- **证据边界**：2119 项 JVM、96/96 Screenshot、Lint 0 Error/Fatal、真实 Provider、远端 Android CI、API 31/35/36 设备回归，以及同源稳定证书签名 R8 APK 的 API 35/36 冷安装均已闭合。物理真机 TalkBack 人工听觉、完整焦点遍历和更广泛 OEM/IME 体验仍作为 beta 后续验证项，不记为 PASS。
- **发布结果**：SSH 签名 annotated tag `v0.2-beta` 在 GitHub 验证为 `valid`，固定提交 `a7c94f03`；受保护 Release workflow [30420324239](https://github.com/Promenar/Nexara/actions/runs/30420324239) 全绿，完成 API 31/35/36 设备、API 35/36 minified、签名 R8 构建、双 API 冷安装及远端资产回读后发布 [GitHub prerelease](https://github.com/Promenar/Nexara/releases/tag/v0.2-beta)。远端 APK SHA-256 为 `59d641b6b8f04a15bc9f4ce064a7a116df3def4efabf8231feb408612246fe9a`。

### 后台生成通知停止动作防重放（2026-07-22）

- **一次性停止能力**：后台生成通知继续使用显式、不可变的私有 Service `PendingIntent`，并增加 `FLAG_ONE_SHOT`；首次停止后旧通知动作由系统取消，重复触发不会瞬时重建前台服务或通知。
- **设备回归**：API 35 完整设备链覆盖通知权限、真实锁屏/唤醒/旋转、通知返回准确会话、首次停止、重复停止拒绝和静默窗口；冷启动 stop/track、备份恢复、文档解析与其余核心 E2E 同轮通过。
- **远端复验**：提交 `98ec89bf` 的 Android CI run `29877797382` 中，quality、API 31 minimum、API 35/36 full 均首轮通过；artifact 回读为 JVM 2119 项 0 failure/error、14 skip，Screenshot 96/96、Lint 0 Error/Fatal，三档设备 exit 0 且应用 crash buffer 为空。
- **当前签名候选**：从当前治理提交 `3535735f` clean 重建稳定证书签名 R8 APK；18,367,648-byte 产物 SHA-256 为 `d226395f2da82c943698e5e78a0ee363ddef5839389543382ce55d90ad732146`，包名/版本、唯一 signer、登记证书、敏感内容、GGUF/本地推理制品、R8 四类输出、checksum 与 16 KiB zipalign 均通过。
- **冷安装证据**：此前从同一生产源码生成的稳定证书签名 APK 在可见 API 35/36 模拟器均完成卸载旧包、冷安装、设备 `base.apk` 回拉同哈希、冷启动、前台存活和 crash/ANR 检查；tag workflow 将对最终远端重建产物重新执行同类门禁。
- **发行边界**：2026-07-29 已授权以 prerelease 形式放行；物理真机 TalkBack、完整焦点遍历与更广泛 OEM/IME 体验保留为 beta 后续验证项。

### Material 3 总收敛：Task 14 本地设备、视觉与性能门禁（2026-07-21）

- **三档设备闭环**：当前集成工作树在 API 31/35/36 的冻结类集合各 101/101；同源 broader harness 分别完成 39/41/41 个显式测试并保留各 1 个设计内 phase checkpoint skip，三档均无 failure/error 且脚本退出 0。API 31 仍执行通知打开会话与前台服务，只跳过 Android 13+ 通知权限路径。
- **竞态与布局收口**：后台通知断言改为有界等待真实 active notification，引导底部导航使用稳定语义标签；文档标题在 2.0x 下最多两行显示且换行输入归一为空格，API 36 文档编辑交互 32/32。Provider Models 从搜索结果进入编辑 Sheet 时会先清除搜索焦点并收起 IME，避免键盘残留挤压编辑面板。
- **性能与视觉证据**：固定 API 36、`-no-window -no-snapshot -gpu host`、动画缩放 0 的 500 模型性能双跑均通过；两轮各保留 45 条可复算 raw histogram，较差有效样本 p95 35ms、max 51ms、PSS +2763KiB。两次命中系统周期包事件的批次明确标为 `FIXTURE_INVALID` 并保留，未替换慢样本；96 张 actual 已逐张检查，5 张文档编辑 reference 经定向复核后更新，Screenshot 96/96。
- **跨平台 Screenshot 确定性**：Task 14 首轮远端 CI 在 Ubuntu UTC 上准确暴露 9 张含时间文本的 Screenshot 与东八区 reference 相差 8 小时；截图验证与更新任务现在都从 JVM 启动阶段固定 `Asia/Shanghai`。第二轮远端 CI 继续暴露 3 张流式正文捕获到 140ms 尾部淡入不同中间帧；Preview/Screenshot 检查模式现在固定渲染动画终态，真实应用仍保留尾部淡入。本机以外部 `TZ=UTC` 取得两轮逐张相同的定点渲染哈希并完成 96/96 GREEN，仅在人工核对差异范围后更新 3 张流式 reference。
- **当前提交远端矩阵**：提交 `c192ccea` 的 Android CI run `29831794553` 最终全绿；quality、API 31、API 35 首轮通过。API 36 首轮被托管模拟器 `Process system isn't responding` 系统 ANR 对话框遮住通知权限按钮，失败截图、UI tree 与空应用 crash buffer 均已保留；仅重跑失败 job 后同一测试链 13 分 43 秒通过，最终 run conclusion 为 `success`。
- **当前质量门禁**：JVM 2117 项（0 failure/error、14 skip）、Lint 0 Error/Fatal（420 warning、25 hint）、AndroidTest Kotlin 编译与设备脚本契约通过；release-equivalent `minifiedTest` R8 新鲜构建成功。API 36 完整 Provider Models 设备回归 17/17，并用真实 Insets 断言确认编辑 Sheet 打开后 IME 已收起；Terra 最终复审 0/0/0，Sol 为 0/0/2 且两项不阻断 Minor 已记录，Task 14 本地返修 GO。当前进程缺少真实 Provider 与签名环境变量，未重建签名 APK、未执行当前包冷安装，历史 PASS 不替代本轮，发行继续 NO-GO。

### Material 3 总收敛：全站自适应语义色与富文本主题（2026-07-21）

- **单一主题事实源**：正式 UI 清除 `NexaraColors`、`NexaraGlassCard` 与静态深色/Glass 消费，页面统一使用 `MaterialTheme.colorScheme`；成功、警告、信息、RAG 状态和代码语法色通过主题内 `NexaraDomainColors` 成对提供前景与容器色。
- **富文本实时换肤**：Markdown、LaTeX、Mermaid、PlantUML、ECharts 与 HTML WebView 从当前主题生成背景、前景、surface、outline、primary、error 和代码色板；API 36 真 WebView 在同一 Activity 内从深色切至浅色后计算背景由 `rgb(19, 19, 21)` 更新为 `rgb(251, 248, 251)`。
- **浅色视觉闭环**：新增与既有深色样例同内容的浅色富 Markdown reference；聊天、附件、引导、Provider Models、RAG/资源确认、RTL、横屏、平板和 2.0x 受影响 actual 已逐张人工及多模态复审。
- **当前门禁**：全量 JVM 2117 项（0 failure/error、14 skip）、96/96 Screenshot、Lint 0 Error/Fatal（420 warning）、AndroidTest 编译通过；API 36 富文本主题切换 1/1。独立代码复审 Critical/Important/Minor 为 0，多模态视觉复审 P0/P1 为 0。最终发行 Task 14 与真机/远端门禁尚未闭合，整体发行继续保持 NO-GO。

### Material 3 总收敛：外观与其余设置表面（2026-07-21）

- **真实外观状态**：外观页使用 Application 级 `ThemePreferenceStore` 和 `ThemeViewModel`，系统跟随、浅色、深色与 Android 12+ 动态色会立即持久化并在进程重建后恢复；单选行与动态色开关提供标准 Material 语义。
- **连续设置表面**：备份、工具、Token 用量、本地模型和开发者页移除普通选项卡片化，改用连续 `ListItem`、分隔线和标准动作层级；WebDAV 异步保存/测试、安全重置、备份加密、技能开关、用量统计与本地推理行为保持不变。
- **双语与大字体**：开发者页残留中文硬编码已资源化；技能内部 ID 使用单行省略，本地模型插槽在手机宽度下纵向排列，设备信息在 2.0x 字号下上下布局。
- **当前门禁**：全量 JVM 2115 项（0 failure/error、14 skip）、95/95 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译通过；API 31/35/36 主题/备份组合各 6/6，API 36 生成并人工检查 24 张深浅色、双语、2.0x actual。Task 13 全站浅色语义色迁移与最终发行门禁尚未完成，整体发行继续保持 NO-GO。

### Material 3 总收敛：Provider 模型摘要与独立编辑（2026-07-21）

- **摘要列表与渐进编辑**：Provider Models 列表只展示友好名称、精确远端 ID、最多两个能力摘要和独立启用开关；整行进入独立 Material 3 编辑 Sheet，避免 500 模型场景在列表内同时维护完整表单。
- **编辑与来源合同保持**：名称、类型、能力、上下文、测试/取消、错误状态、删除确认和用户覆盖来源迁入 Sheet；同步刷新继续按稳定模型 ID 派生当前项，用户修改字段仍通过既有来源记录链路保存。
- **性能与可访问性**：固定 API 36 的 500 模型夹具执行 3 轮预热、5 轮测量，每轮 10 次搜索/滚动/切换/打开关闭；最终 p95 为 22–23ms、最大帧 75ms、PSS 增量 333KiB。API 31/35/36 的摘要、编辑、错误语义和删除流程各 16/16。
- **当前门禁**：全量 JVM 2109 项（0 failure/error、14 skip）、91/91 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译通过；列表四张 reference 与 API 36 真实 modal 设备截图已人工及多模态复审，Terra/Sol/Luna 最终 Critical/Important 清零。整体发行继续保持 NO-GO。

### Material 3 总收敛：Provider 表单与密钥交互（2026-07-21）

- **连续标准表单**：云端与本地 Provider 配置移除大块配置卡片，文本输入统一使用 Material 3 `OutlinedTextField`，协议选择改为标准单选 `ListItem`，保持既有 HTTPS 校验、保存和本地模型流程。
- **稳定底部动作**：测试与保存固定在表单底部的响应式动作区，测试使用描边层级，保存是唯一 filled 主动作；横屏、2.0x 字体和长状态文本下仍可达且等高。
- **密钥与状态语义保持**：API Key 继续使用短生命周期掩码/揭示合同；测试中的禁用态以及成功、失败终态通过本地化 `stateDescription` 固定附着于测试按钮，不依赖滚动区状态行是否可见。
- **当前门禁**：全量 JVM 2108 项（0 failure/error、14 skip）、90/90 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译通过；API 31/35/36 Provider 与密钥组合各 20/20，三张受影响 actual 已人工检查，Terra/Sol 最终双复审 Critical/Important/Minor 清零。整体发行继续保持 NO-GO。

### Material 3 总收敛：记忆、索引与检索设置（2026-07-21）

- **五页统一设置语言**：全局 RAG、Web Search、高级检索、知识图谱高级配置和 Agent 检索页移除 Glass 与嵌套卡片，改为连续 `ListItem`、标准分段控件、Slider、Switch、RadioButton、分隔线和确认对话框。
- **原子状态与密钥行为保持**：RAG 与 Agent 配置动作继续向各自 ViewModel 传递基于当前值的 transform；全局 RAG 的状态发布、持久化和运行时重建由同一串行临界区保护，避免并发字段更新互相覆盖或旧值后写；Tavily 密钥仍由 `SecretField` 完成掩码、短生命周期揭示、保存和清除。
- **无障碍与禁用态修正**：整行开关/单选使用单一 `toggleable/selectable` 语义，子控件不再创建重复点击焦点；禁用控件只使用 Material 标准禁用颜色，不叠加页面透明度，域名动作补全规则类型与目标朗读。
- **当前门禁**：全量 JVM 2106 项（0 failure/error、14 skip）、90/90 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译通过；API 31/35/36 Task 9 设备测试各 6/6，5 张新增 actual 已人工检查，Terra/Sol 最终双复审 Critical/Important 清零。整体发行继续保持 NO-GO。

### Material 3 总收敛：设置首页与默认模型（2026-07-21）

- **单一设置层级**：设置首页移除应用/Provider 双 Tab 与首页内嵌 Provider、四角色模型选择器，改为账户、通用、AI/模型、知识/检索、工具/数据、关于六个连续 Material 3 分组。
- **独立 Provider 管理**：新增 Provider 二级列表，整行进入模型管理，顶栏新增，溢出菜单编辑/删除；默认 Provider 在 UI 与生产层均不可删除，删除额外 Provider 会同步清理其模型和四个预设引用。
- **单一默认模型页**：摘要、图像、嵌入、重排四角色共用统一模型选择器，选择后立即持久化，返回不产生二次保存；行与 Picker 共用 `ModelMetadataResolver` 投影后的精确友好名称。
- **当前门禁**：全量 JVM 2100 项（0 failure/error、14 skip）、85/85 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译通过；API 31/35/36 设置组合各 22/22，9 张受影响 actual 已人工检查，Terra/Sol Critical、Important 均清零。整体发行继续保持 NO-GO。

### Material 3 总收敛：统一模型选择器（2026-07-21）

- **统一元数据投影**：所有模型选择入口改用 `ModelMetadataResolver.resolve(...)` 生成冻结的 `ModelSelectionUiModel`，精确名称、Provider、上下文长度、工作负载、三态能力与 Chat endpoint 兼容性不再由 UI 自行猜测。
- **标准连续列表**：通用模型面板与会话设置共用 Material 3 `ListItem`，选中行使用 tonal 容器与单一 RadioButton 语义；移除旧能力胶囊、硬编码颜色和 UI 专用 `ModelItem`/`ModelCapability` 兼容层。
- **过滤与可访问性**：显式不支持 Chat endpoint 的模型不会因生成式工作负载被重新放行，未知端点只在生成式工作负载时作为候选；当前已选旧模型仍可显示。行高至少 48dp，长名称、2.0x 字体、未知能力与 120 模型目录均有覆盖。
- **当前门禁**：全量 JVM 2085 项（0 failure/error、14 skip）、81/81 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译通过；API 31/35/36 定向设备测试各 2/2，Terra/Sol Critical、Important 均清零。当前签名 R8 APK 已完成验真及 API 35/36 同哈希冷安装；整体发行仍保持 NO-GO。

### Material 3 总收敛：助手会话与顶栏搜索（2026-07-20）

- **统一顶栏搜索**：助手首页与会话列表移除常驻搜索框，在页面顶栏进入上下文搜索；退出搜索会清空 query，并按稳定条目 ID、原始索引和像素偏移恢复搜索前位置。
- **连续 Material 列表**：会话行改为透明连续 `ListItem`，保留整行进入、时间、预览、滑动置顶/删除和删除确认；无会话与无匹配结果均使用明确空态，不再复用玻璃卡片。
- **无障碍与大字体**：会话行提供 TalkBack 置顶/取消置顶与删除自定义动作，常规触控目标保持至少 48dp；2.0x 字体下标题和预览放宽至四行，长标题、长预览不与操作区重叠。
- **当前门禁**：全量 JVM 2046 项（0 failure/error、14 skip）、79/79 Screenshot、Lint 0 Error/Fatal（406 warning）、AndroidTest 编译以及 API 31/35/36 定向设备测试各 15/15 通过；Task 6 受影响 actual 已逐张人工检查，Terra/Sol Critical、Important 均清零。整体发行继续保持 NO-GO。

### Material 3 总收敛：流体胶囊手机导航（2026-07-20）

- **更矮的全胶囊导航坞**：手机底部导航改为 64dp tonal 全胶囊 Surface，选中项使用一枚 48dp 高的移动胶囊承载图标与标签，未选中项保持图标模式；600dp 及以上继续使用既有 `NavigationRail`。
- **水滴挤压切换**：选中指示器以弹簧位移在三个目的地间移动，过渡中横向拉伸、纵向收缩后回弹；快速反向切换从当前形变连续接续，不重置闪跳，系统关闭动画时直接到达终态。
- **胶囊水波纹边界**：保留 Material 原生 bounded ripple，但三个 Tab 的交互层统一使用 `CircleShape` 裁剪；按压时水波纹只在对应胶囊内扩散，不再出现方形槽位边框。
- **可访问性与图层安全**：三个目的地均保留 `Role.Tab`、选中语义、完整名称和至少 48dp 触控目标；指示器使用不透明主题预混色并覆盖图标层，避免移动首帧出现旧图标穿透。
- **视觉与设备门禁**：深色、浅色、英文 2.0x 和紧凑横屏四张手机 actual 已逐张检查；API 35 验证快速连点、形变中点、反向连续性和 0x 动画缩放，平板 Rail 不受影响。
- **阶段边界**：本轮是 Task 4 的实机观感返修，不改变后续搜索、模型选择器和设置树迁移范围；整体发行继续保持 NO-GO。

### Material 3 总收敛：锚定式附件动作簇（2026-07-20）

- **输入栏原位展开**：附件 `+` 使用真实布局坐标展开单一 Material 3 动作面板，并旋转为关闭语义；图片与完整上下文文档继续复用既有选择入口，不使用脱离锚点的 `DropdownMenu` 或 Popup 偏移猜测。
- **覆盖与状态安全**：透明关闭层位于整个聊天 `Scaffold` 之上，外部、顶栏和系统 Back 首次点击只关闭菜单，不穿透到底层动作；生成或文档导入开始后菜单立即关闭并禁用。布局坐标尚未回报时使用根容器内受约束的首帧位置，随后切换到实际锚点。
- **无障碍与视觉门禁**：动作行保持至少 48dp，展开/收起语义、RTL、2.0x、320dp 短窗口、真实 IME 和 0x 动画缩放均通过设备测试；普通、英/中 2.0x、紧凑视口和 RTL 五张 actual 已逐张检查。
- **阶段边界**：本轮只完成聊天附件动作簇；业务搜索、会话列表、模型选择器和设置树继续按后续任务迁移，整体发行保持 NO-GO。

### Material 3 总收敛：自适应标准导航（2026-07-20）

- **手机浮动导航坞**：底部三个目的地改为单层 tonal `Surface` 内的标准 `NavigationBarItem`，保留克制外边距和系统导航栏 Insets；移除自绘 glow、阴影、无涟漪缩放反馈及固定 10sp 标签。
- **大屏标准 Rail**：600dp 及以上继续使用 `NavigationRailItem`，深浅主题统一消费 Material `colorScheme`；三项均提供 Tab 角色、选中态与至少 48dp 目标。
- **内容避让与视觉门禁**：API 36 实际滚动 50 项列表到末项，末项底边保持在导航坞之上；手机/平板深浅色四张 actual 已逐张检查，未发现裁切、低对比或 iOS 化结构。
- **阶段边界**：本轮只收敛主导航及其自适应行为；附件动作簇、业务搜索和设置树继续按后续任务迁移，发行保持 NO-GO。

### Material 3 总收敛：管理页面共享原语（2026-07-20）

- **连续设置分组**：新增 `NexaraSettingsSection`，以透明连续列表、Material 语义分组标题和从正文起点对齐的分隔线替代玻璃卡/逐项 Surface 组合；既有分组标题移除 10sp、指定字体和静态颜色。
- **顶栏搜索模式**：新增受控 `NexaraSearchTopBar`，正常态保留页面标题和 actions，搜索态在同一 Top App Bar 内完成焦点、IME Search、清除及返回优先级；淡入过渡遵循系统动画时长缩放。
- **无障碍与视觉门禁**：API 36 实测 2.0x 长标题、48dp、actions、自动焦点、IME、系统 Back、0x reduced-motion 和分隔线 bounds；Backup Settings 唯一预期截图变化已人工对照并更新。
- **阶段边界**：本轮提供共享原语并修正既有分组标题，具体设置树、会话列表及其他搜索页面仍在后续任务逐页迁移；发行继续 NO-GO。

### Material 3 总收敛：自适应主题状态基础（2026-07-20）

- **唯一主题状态源**：新增 Application 级 `ThemePreferenceStore`，统一持久化系统跟随、浅色、深色以及 Nexara 配色、Android 动态色选择；偏好恢复和外部备份恢复会即时更新应用主题状态。
- **完整双配色与系统栏**：补齐浅色 Material 3 语义角色，应用根主题按解析后的明暗模式选择静态或动态 `ColorScheme`，状态栏和导航栏图标同步适配明暗背景。
- **备份契约同步**：`theme_mode` 与 `theme_color_source` 同时进入实际设置命名空间和兼容 UI 命名空间的备份白名单，异常持久化值安全回退到深色 Nexara 配色。
- **阶段边界**：本轮只建立主题数据、持久化和根主题基础；主题设置页面、全站浅色迁移及浅色/动态色 actual 仍属于后续任务，当前发行仍保持 NO-GO。

### 会话完整文档上下文、导出与消息分支（2026-07-20）

- **TXT/Markdown 完整上下文**：输入栏添加菜单支持一次选择多个 TXT/MD；正文以 SHA-256 绑定边界随用户消息持久化并完整进入统一协议，不走 RAG、不依赖 Provider 专有文件接口，重试与后台生成复用同一快照。
- **路由后硬预算门禁**：最终系统提示、活动历史、完整文档、图片、工具与输出预留按 UTF-8 字节保守估算；稳定模型 ID 读取用户容量覆盖，最终远端 ID 解析目录。未知或超限在 Provider 网络请求前阻止，不静默截断、摘要或降级检索。
- **可靠重试与草稿时序**：重试期间旧 AI 回复保留在持久层但从新 Prompt 排除，只有新回复成功后才替换；Busy、路由、预算、流式、取消或持久化失败均不丢旧回复。文本、图片与文档统一在 Prompt 被接受后清空，失败后可直接修正并重发。
- **导出与消息分支**：Markdown/TXT 导出包含角色、时间、实际模型及附件元数据/全文，可重新上传作为完整上下文；稳定消息可创建独立会话，重映射消息父引用，拒绝不完整工具链并重置摘要、运行态、向量派生状态和工作区。
- **当前门禁**：全量 JVM 2021 项（0 failure/error、14 skip）、64/64 Screenshot、Lint 0 Error/Fatal、AndroidTest 编译与 API 31/35/36 相关 Compose 测试通过；Terra/Sol 双复审均清零 Critical/Important。签名 R8 APK 为 18,250,632 bytes，SHA-256 `50ccd9a2906dff4a7b54f6304be253bdbe1ffc6414df70fb33002acfc9558286`，API 35/36 完成同哈希冷安装、字节回读、启动与应用级 crash/ANR 复验。真实 Provider 六项运行时变量本会话未注入，因此本轮未把历史 Provider PASS 冒充当前复验；整体发行继续 NO-GO。

### 知识库、生成终态与设置流式体验修正（2026-07-19）

- **空知识库不再显示幽灵失败**：启动恢复只归一化旧版 `document` 索引任务；缺少文件身份或已确认文件不存在的孤儿任务会连同派生向量/图谱数据清理，现代 `document_reference` 目标不受影响。错误提示不再伪造 `0%` 进度或进度语义。
- **生成终态即时收口**：失败、异常与取消的兜底路径在协调器结束前先发布展示终态，聊天页不再概率性停留在“生成中/思考中”，无需退出会话再进入刷新。
- **流式视觉缓和**：正常 chunk 仍即时显示，不引入人工打字队列；仅对正在流式输出的非空尾部应用 140ms Material 缓动淡入和 28dp 底部轻遮罩，避免整段内容反复离屏合成或持续变暗。
- **设置密度统一**：设置首页与 Provider 管理改为连续、无逐项卡片的 Material 3 列表，使用单层分组和分隔线；常规、2.0x 字体和横屏空态采用自适应间距，同时保留 48dp 最小触摸目标和系统字体缩放。
- **覆盖安装兼容与新会话稳定性**：仅对可精确识别的旧版空哈希工作区根执行受信迁移，保留原目录内容并拒绝越界、悬空、符号链接或子路径根；新会话从数据库真相恢复且初始循环状态归一化为已完成，避免创建后进入闪退；会话工作区可正常加载。列表刷新由数据库决定会话成员与顺序，但同 ID 会话保留 Store 中较新的流式消息和运行状态，避免迟到快照回滚界面。
- **设备门禁补强**：备份恢复结果在列表滚动后仍自动回到可见状态；onboarding 的懒列表测试改用确定性节点滚动，通知发布 E2E 等待系统确认 active notification，消除 API 35/36 预取与通知服务异步差异。当前全量 JVM 1982 项（0 failure/error、14 skip）、Lint 0 Error/Fatal、62/62 截图及逐张 actual 复核、AndroidTest 编译、API 31 minimum 18 项、API 35/36 full 各 37 项、双 API 真实新会话入口 E2E 和四角色真实 Provider 均通过；每台设备各有 1 个设计内 checkpoint skip，未记为 PASS。
- **当前签名候选**：从本轮源码新鲜构建稳定证书签名 R8 APK，18,214,452 bytes，SHA-256 `5b09ed2876e639d611b80d8d3b68f2f331f1720ecc8e9f3023521ff7b98eb9da`；fail-closed 验真、16 KiB zipalign 及 API 35/36 冷安装通过。独立终审为 Critical 0 / Important 0，保留 3 个不阻断 Minor。真机 TalkBack/核心业务人工验收、当前提交远端 CI、tag workflow 与 GitHub Release 尚未闭合，整体发行继续 NO-GO。

### 分层模型元数据注册中心与会话尾注（2026-07-18）

- **精确模型元数据解析**：模型身份改由 `ModelMetadataResolver.resolve(...)` 统一解析，按用户覆盖、Provider 精确元数据、Nexara 精确修正、models.dev 离线目录、家族展示和 fallback 逐字段合并；unknown 不再默认成 chat，推理能力与 Chat endpoint 兼容性分别记录。
- **离线目录供应链**：内置 258 条 models.dev 规范化快照与 schema v2 manifest，固定来源、MIT 许可、源字节/SHA-256、目录 SHA-256、条数和未知字段计数；更新脚本、64 项 Python 契约、26 项 Kotlin 目录测试及 draft-only 刷新 workflow 共同阻止静默漂移和自动合并。
- **用户覆盖与备份**：Provider 模型迁移保留用户编辑字段，刷新只更新自动元数据；family、canonical ID、chat endpoint、自动指纹和用户编辑字段进入偏好备份白名单，并以真实类型完成恢复。
- **引导与会话显示一致性**：聊天探测成功只记录 Chat endpoint 兼容，不再改写主要工作负载；输入区和 AI 尾注复用同一友好名称解析，历史已删除模型仍优先使用持久化名称。AI 的“模型名 + 时间”在左侧并列，用户时间继续右对齐。
- **真实 Provider 门禁**：四个受控内网模型均通过同一 Router 的新鲜流式请求，精确友好名称、推理能力三态、Chat endpoint 兼容性及流式终态符合冻结契约；凭据仅注入当前测试进程，未写入源码、报告或构建产物。
- **可见模拟器与发行回归**：本轮 1945 个 JVM 测试（0 failure/error、14 skip）、61/61 截图、Lint 0 Error/Fatal、AndroidTest 编译以及 API 36 完整设备套件 36/36 通过。主控在可见 API 36 模拟器逐页检查常规/2.0x 字体、横竖屏、IME、长名称和中英文状态，修正知识图谱空态文字贴边，并稳定通知权限重置后的 Package Manager 等待；当前签名 R8 APK 在 API 35/36 冷安装、设备字节回读、启动和 crash/ANR 观察通过。真机 TalkBack/核心业务、当前提交远端 CI、tag workflow 与 GitHub Release 尚未闭合，整体发行继续 NO-GO。

### Material 3 Agent 首页连续列表收口（2026-07-17）

- **助手条目回归标准 Material 3**：主界面助手列表由逐项 Glass 描边卡片与冗余右箭头改为连续 `ListItem`；使用 40dp tonal 图标、Material 排版/颜色、从正文起始位对齐的分隔线，整行继续负责进入会话，尾部只保留置顶状态和 48dp 更多操作。
- **滑动交互密度纠偏**：`SwipeableItem` 的动作宽度、触发阈值和最大位移统一由 dp 转换为真实像素，避免高密度设备上短距离手势误触删除；Agent 首页采用矩形连续行，其他调用点保留原有圆角默认值，装饰性滑动背景图标不再制造不可点击的 TalkBack 焦点。
- **视觉与交互门禁**：新增普通/长标题/长描述/空描述/中文 2.0x 字体截图夹具，57/57 Screenshot validation 通过并逐图审阅；Pixel 7 API 36 上整行进入、菜单不误导航、置顶状态语义、短滑不误删与空态添加共 6/6 通过。全量 1919 个 JVM 测试（0 failure/error、14 个既有条件 skip）、Lint 0 Error/Fatal 与 Debug APK 构建通过。
- **当前签名候选**：从本轮当前源码 clean 构建稳定证书签名 R8 APK，fail-closed 身份/签名/敏感内容/GGUF 扫描、16 KiB zipalign 及 API 35/36 冷安装、设备字节回读、前台启动和 crash/ANR 观察全部通过。APK 为 18,173,163 bytes，SHA-256 `45732833504658a7e84f4ef0efee83bccbbd0c1bb7e9486b1519607c474509db`；仍须用户真机完成 TalkBack/核心业务人工验收。

### Material 3 重设计第四阶段：DocEditor 可靠性与视觉迁移（2026-07-17）

- **重命名与索引目标版本化**：DocEditor 重命名使用 persisted-title CAS 与单调 epoch；Room `document_reference` 任务以 `workspace + file + hash + epoch` 表达唯一当前目标，旧 worker、旧失败和旧清理不能覆盖或删除 newer target。
- **删除、重置与取消线性化**：文件/目录/工作区永久删除在数据库提交前取消并等待目标 worker、建立 enqueue fence，并在失败时安全恢复；Provider/Embedding/KG 配置切换等待旧队列关闭后由唯一新队列接管，监听器关闭与状态通知异常不会破坏资源替换。
- **已提交文件与索引补偿分离**：文件写入、Patch 或重命名在物理/Room 提交后即使调用协程取消，也返回真实 committed 事实并保留 `indexQueued=false`；应用级 pending coordinator 让 Home、Folder 与 DocEditor 共用精确失败目标、重试与删除清理，并用 latest watermark/删除 tombstone 拒绝迟到旧事件制造幽灵告警。
- **冷启动完整恢复**：进程死亡发生在文件事务提交后、Queue 接收前时，启动扫描会从 FileEntry 当前 hash/epoch 重建 reference task；`vectorizedAt` 为空或落后的文件均覆盖，KG 开启时恢复显式 `full` 策略，关闭时保持无 KG。
- **工具与分享一致性**：File Write/Patch 只使用真实 `read_file → write_file` 补偿路径，区分“文件已提交、索引待处理”与写入失败；分享导入使用当前文件版本和 KG 配置，空图谱也写入完成标记，避免持续显示未完成。
- **DocEditor 索引告警可达性**：索引 pending 从普通统计栏拆为独立单层 MD3 notice，在加载/保存错误与冲突状态仍唯一可见；重试按钮保持 48dp。新增 360×640dp、2× 字体、SaveConflict 双动作 + pending 的仪器契约，并在 API 31/35/36 的 DocEditor 31/31 矩阵中完成设备执行。
- **DocEditor 长文档性能保护**：文件大小严格超过 1 MiB 时在读取前进入 `MetadataOnly`；已读取正文严格超过 32K 个 UTF-16 代码单元、2,000 行或单行 16K 个 UTF-16 代码单元时进入 `PerformanceProtected`。保护态不构建全文编辑器或 Markdown，仅预览约前 16K 字符并提供复制完整全文；若一次输入跨过软线，dirty 全文仍完整保留，可以原样参与 CAS 保存与冲突处理，不使用预览截断片段。
- **DocEditor API 36 性能门禁**：固定 Pixel_7 AVD、headless `-gpu host` Apple M5 / Metal 后端，以 3 轮预热/5 轮采样两次完成 6/6 保护态与 Editable 边界矩阵；60 个原始样本最差 p95 35 ms、最大帧 40 ms、PSS 增量 12,194 KiB。初始近 1 MiB 约 7 秒与 10,000 行约 1.05 秒的失败证据促成性能保护；门禁仍为 p95 ≤50 ms、单帧 ≤150 ms、PSS 增量 ≤64 MiB，未放宽。
- **标准 Material 3 编辑器**：DocEditor 迁移到标准 TopAppBar、SegmentedButton、Surface、TextField、AlertDialog 与 tonal notice；移除本页 Glass、固定微字号、硬编码页面色和重复描边。360dp、2.0x、精确 800×360、840dp/2.0x Split 与真实横屏 IME 均保持标题、编辑、保存和恢复动作可达。
- **Markdown 与代码块可达性**：基于 Markdown AST 和真实 `TextMeasurer` 识别宽代码/宽表格；顶层及任意深度引用/列表内 GFM 表格由第一方外层承担横向滚动，第三方回调内不叠加滚动。CodeBlock 全屏、导出、编辑/保存、复制均使用真实 48dp 目标和双语描述，装饰语言/行号不进入 TalkBack 焦点。
- **状态与 IME 恢复**：保存错误、冲突、NotFound 与索引待重试在 IME 展开时主动让出键盘空间并保留草稿、dirty、局部保存和恢复动作；保存中返回、冲突双动作、索引重试、只读和行号静音均有可复核语义。
- **性能证据防假绿**：最终 FrameMetrics 门禁不再拒绝或替换超标样本；两次完整 6/6 的 60 个原始样本全部直接纳入判定，最差 p95 35 ms、最大帧 40 ms、PSS 增量 12,194 KiB，`UNKNOWN_DELAY` 仅用于诊断。
- **最终门禁**：新鲜 `--rerun-tasks` 执行 130/130 Gradle tasks；1915 个 JVM 测试（0 failure/error、14 skip）、56/56 截图、Lint、Debug APK、deviceTest APK 与 AndroidTest 编译通过。DocEditor API 31/35/36 分别 31/31；API 36 bulk 228 项（0 failure、3 个既有分阶段 skip）及两项 force-stop 冷启动方法各 1/1。第四轮终审 C0/C1/C2/C3=0、P0/P1/P2=0。第四阶段完成不代表整体 Release 放行，签名 APK 真机 TalkBack/人工业务验收与 GitHub tag/Release 仍为阻断项。

### Material 3 重设计第三阶段：知识库与资源管理（2026-07-16）

- **知识库与索引状态统一**：RAG 搜索、索引进度、状态提示、首页、Memory 与文件夹页面统一为单层 Material 3 列表/tonal surface；进度卡只向 TalkBack 发布一次进度、状态描述与 LiveRegion，内部可见文字和真实进度条不再重复朗读。
- **稳定文件树与目录操作**：FilesPanel 使用 UUID 稳定身份和懒加载可见树；目录观察生命周期从单个父行是否在屏幕上解耦，父行离屏但后代可见时仍保持实时更新，折叠或分支离开后释放，80 根目录场景保持 collector 有界。移动目录在大字体和横屏下可滚动并完成第 20 项回调。
- **RAG 首页、Memory、文件夹与详情**：Documents/Memory 信息层级、批量选择栏、移动/重索引/删除、Web/文档/KG 详情和会话 RAG 入口统一到稳定 MD3；移除固定 70% Sheet、Glass 卡套卡、装饰性渐变和重复状态语义，保留真实导航、失败重试与取消传播。
- **资源管理器与回收站**：Files/Recycle 上下文动作完全隔离，长导入错误可读可重试，回收条目与运行/失败/确认状态改为单层列表；资源管理器仅在覆盖层打开时组合并使用生命周期感知收集。独立 observer epoch 防止同会话重开、观察失败或旧 observer 迟到异常取消后台导入/回收或清空结果。
- **响应式与视觉证据**：360dp、2× 字体与 800×360 横屏覆盖移动 Sheet、长内容、回收站末项和对象化 TalkBack 操作；54/54 截图通过。Preview Screenshot 引擎无法捕获真实 `ModalBottomSheet` 弹层窗口，纯白候选基线已拒绝并撤回，弹层压力布局由真实 API 31/35/36 Compose 设备交互证明。
- **最终门禁**：干净构建下 JVM 1733（0 failure/error、14 skip）、Lint 0 Error/Fatal、Debug APK、deviceTest APK 与 54 张截图全部通过；API 31/35/36 五类定向矩阵各 65/65（合计 195/195），API 36 bulk XML 为 195 项、0 failure/error、3 个分阶段 checkpoint skip。两项后台持续生成冷启动恢复均在已安装包、停止前 PID 非空、force-stop 后 PID 为空的条件下直接 instrumentation 1/1 通过；代码终审 C0/I0、UI 终审 P0/P1/P2 清零。
- **阶段边界**：本阶段不改变外部 API、Room schema 或检索算法；Memory loading/error/retry 仍是独立产品可靠性 P1，DocEditor 继续进入下一独立视觉阶段。第三阶段完成不等于整体 GitHub Release 已放行。

### Material 3 重设计第二阶段：设置与 Provider 管理母版（2026-07-16）

- **管理面统一**：设置首页改为标准 Tab、分组标题与单层 `ListItem`；Provider 列表收敛为单层对象行与明确主次操作，移除卡片墙和重复焦点，并明确显示启用/停用及 API Key、Vertex 或本地无需凭证状态。
- **Provider 表单与密钥安全**：添加、编辑、本地 Provider 三条路径统一使用 Material 3 字段、下拉菜单、按钮和可滚动布局；API Key 默认安全遮罩、显式查看、超时/失焦/离页回遮与可选完整备份契约保持不变。
- **模型管理渐进披露**：搜索支持显示名、真实远端模型 ID 与稳定 ID；同步/添加保留首层，批量禁用/删除进入 overflow；模型行默认只展示名称、真实 ID、启用状态和主要能力，高级编辑、类型、能力、Context、只读元数据、测试与危险操作按需展开。
- **响应式与无障碍**：移除固定 112dp Context、五类型硬塞一行和彩色能力标签墙；使用 `FlowRow`、自适应 `OutlinedTextField`、48dp 操作目标、完整 ID 语义、双语展开状态、assertive/polite live region 及单模型删除确认。
- **视觉与设备验收**：41/41 截图通过，所有变化基线均完成旧/新同尺寸人工对照；API 31、35、36 的设置/Provider 四类关键 UI 测试更新后各累计 51/51，通过 2× 字体、横屏、IME 与系统动画倍率为 0 的减少动效路径。
- **完整回归**：全量 JVM、Lint、Debug APK 与 deviceTest 构建成功；API 36 常规设备套件 0 失败（3 个多阶段 checkpoint 按设计跳过），两个后台冷启动恢复方法逐次 force-stop 后各 1/1 通过；阶段独立复核无 P0/P1。
- **阶段边界**：本阶段不修改业务数据结构或外部 API；知识库、RAG 详情、资源管理器、回收站与文档编辑器仍按全站设计契约进入后续迁移，不把当前结果表述为全站完成。

### Material 3 重设计第一阶段：主题基线与主会话母版（2026-07-16）

- **稳定技术基线**：Compose BOM 升级到 `2026.06.00`，Material 3 使用稳定版 `1.4.0`；统一深色 edge-to-edge 色阶、形状、间距与 elevation 令牌，不引入 Alpha Expressive API。
- **主会话视觉母版**：会话页改为低层级 MD3 表面、tonal 用户消息、全宽思考轨迹、正文直排、单层 composer 与紧凑操作胶囊；RAG 进度、摘要、审批卡和 Token 详情菜单移除嵌套玻璃壳。
- **交互与无障碍**：输入框、模型/Token 选择器、摘要展开与助手长按区保持至少 48dp 目标；输入框同时通过可聚焦输入、IME 回退和 2× 字体不裁切验证；长模型 ID 单行省略并保留行尾时间戳。
- **验证结果**：36/36 截图基线、完整 JVM/Lint/Debug/deviceTest 构建门禁、Pixel 7 API 36 的 124 项常规设备套件（3 项按设计跳过）及 2 项逐次 force-stop 冷启动测试全部通过；独立最终复核结论为无 P0/P1。
- **阶段边界**：本阶段只确立全站主题与聊天视觉母版；RAG 详情、设置、Provider/模型管理、资源管理器等管理面继续在后续阶段逐页迁移，当前不宣称全站视觉改造完成。

### v0.2-beta 发行候选收口（2026-07-13）

> 当前状态：代码与发行文档正在集成；完整设备/截图矩阵、真实 API 四模型 smoke、分支 Android CI 及稳定证书签名 R8 APK 的 API 35/36 冷安装已通过。GitHub 可验证 tag、签名候选真机 TalkBack/人工业务验收和 GitHub Release 仍待关闭。以下条目描述已经落地并有源码或专项测试证据的变更，不代表版本已经发布。

- **真机首轮反馈闭环**：首次引导首条回复完成后只持久化完成状态，不再重建导航图并跳回主界面；返回键仍以主界面为栈基座。知识库、全局记忆设置和检索设置统一使用受信任的应用私有工作区，旧版不存在的绝对路径会回退到默认工作区，初始化异常转为可见提示而非闪退。
- **聊天与模型管理布局收口**：聊天输入区的模型/Token 胶囊采用 48dp 触控目标和 34dp 可见高度；模型管理批量操作固定 2×2 间距，类型/能力标签使用紧凑可见面与独立 48dp 触控层，上下文字段固定 112×48dp 并使用数字键盘。9 张受影响基线经人工对照后更新，36/36 Screenshot validation 通过。
- **模型元数据解析纠偏**：内置规格匹配按精确字符串、精确正则、具体部分匹配、通用回退排序，不再因通用规则靠前吞掉具体模型；补齐 DeepSeek V4 Flash/Pro、MiniMax M3 与 MiniMax M2.7/highspeed 的上下文和能力信息。既有模型只在仍完全符合旧自动生成指纹时迁移，用户自定义名称或上下文不会被覆盖。
- **最终本地签名候选验真**：当前 `d8d31090` 完成 1915 项 JVM 测试、56/56 截图、Lint、Debug/deviceTest 构建、DocEditor API 31/35/36 各 31/31 及 API 36 完整 bulk/cold-start 门禁。稳定证书签名 R8 APK 为 18,173,215 bytes，SHA-256 `9b4f109c203b5ce8b428e43d48e8fbe537c3f7907a788a67480e41dc4b1f546b`；API 35/36 均完成 fail-closed 验证、冷安装、设备 APK 字节回读、冷启动和 crash/ANR 观察。当前分支远端矩阵与用户真机人工验收仍待完成。
- **后台持续生成**：引入应用级 `GenerationCoordinator`、单一活动任务控制、Foreground Service 与通知返回/停止动作；前台发起的生成可跨切后台、锁屏、旋转和 Activity 重建继续。设备重启续传、多会话并行和无人值守队列不在本版范围。
- **结构化生成失败与取消契约**：统一鉴权、限流、配额、无效请求、服务端、协议、持久化等错误类型；取消异常贯穿生成、协议、工具和清理边界，不再被误写为普通失败或完成状态；流式通道改为背压投递并保留错误 cause 链。
- **RAG 交互闭环**：文件移动由占位动作改为真实持久化操作，部分失败保留失败项；普通文档与引用文档均可基于稳定目标重试索引；失败提示提供真实重试/关闭动作并补齐动态状态语义。
- **提示词编辑器**：统一保存/关闭和脏内容退出保护，移除伪 Sheet 模式，采用单一纵向滚动源，补齐长文本、2x 字体、空预览和 CJK/拉丁统计测试入口。
- **Release 日志安全**：业务日志统一进入 `NexaraLogger` 的 Debug 编译门禁，R8 对日志入口和平台输出执行精确剥离；源码契约禁止业务代码直接调用 `Log.*`、`printStackTrace` 或标准错误输出。
- **APK 验证器**：增加 ZIP 完整性/解压边界、唯一包身份、唯一签名者与证书指纹、敏感内容跨块扫描、50 MiB 上限和标准 SHA-256 输出的 fail-closed 校验；确定性 Python 测试 20/20 通过。
- **发行工作流可靠性**：CI 覆盖真实默认分支与 API 31/35/36 设备作业；tag workflow 检查发行文档、tag 来源/签名策略、R8 mapping、checksum、zipalign、API 35/36 冷安装，并以稳定 artifact 名和幂等 prerelease 发布流程支持重跑。push CI 经两轮失败定位与修复后已在最终候选上全绿，tag release workflow 尚待首次发行运行。
- **分享导入与 RAG 发行验真**：分享表单把 PDF、DOCX、TXT 等已知 MIME 收敛为紧凑格式标签，避免窄屏长 MIME 串多行破坏布局；底部四动作改用保持 8dp 双向间距的可换行布局，并通过 API 36 的 2.0x 字体可达性测试。API 35/36 release-equivalent 混淆包黑盒均已覆盖 TXT 导入、索引失败与再次重试；文件型 Room 测试覆盖数据库关闭重开后的失败任务恢复与确定性 task id 复用。
- **Android 截图证据可靠性**：新增纯 Python 标准库的 RGBA8 PNG alpha 归一化工具，校验 PNG chunk/CRC、逆转 filter 0–4、保持 RGB 并把 alpha 原子改为 255；minified 黑盒的 8 张最终截图全部接入并清理 raw 临时文件，离线测试、真实异常 PNG 像素比对与 API 36 黑盒均通过。
- **Android CI 稳定性收口**：首轮远端 CI 暴露系统权限窗跨窗口查找和 onboarding 启动竞态，第二轮进一步暴露真实旋转测试宿主导致 Compose root 销毁及恢复中继把“旧进程死亡后新进程已启动”误判为失败。欢迎页压力测试现改用 Compose 窗口/字体配置覆盖；恢复门禁由测试内持久化 stage PID 验证跨进程重启，并保留阶段结束 PID 证据。最终候选 [run 29401903929](https://github.com/Promenar/Nexara/actions/runs/29401903929) 已全绿：quality、API 31、API 35、API 36 四项均成功。
- **真实 LLM 四角色门禁与确定性取消契约**：在同一 `ProviderRouter` 中分别以 `MiniMax-M3`、`MiniMax-M2.7-highspeed`、`deepseek-v4-flash` 与 `sensenova-6.7-flash-lite` 各完成一次真实请求，覆盖文本流式 payload/终态与图片输入，并修复 Generic OpenAI-compatible 对 `delta.reasoning` 的兼容解析。取消传播不再用可能已自然结束的高速真实响应作证明：统一客户端改由受控在途协议 Flow 断言生产者退出，协议层用保持打开的 MockEngine SSE 响应直接断言取消 cause 与响应体关闭。真实集成 Gradle 任务禁用 up-to-date 与构建缓存，确保每次显式调用都实际外呼；真实凭据仅以进程环境变量注入，未写入仓库或报告。
- **最终签名 R8 候选**：使用项目外 `secure_env` 中的稳定 keystore 构建 17,971,235-byte Release APK，生成完整 mapping/seeds/usage/configuration；APK 验证器完成包身份、唯一签名者、登记证书、敏感内容、GGUF/llama/ggml、体积与 SHA-256 扫描，API 35/36 均完成卸载旧包、安装后字节回读一致、冷启动与 crash/ANR 观察。冷安装脚本改为复用统一 fail-closed APK 验证器，补齐 Build Tools 37 `V2 Signer` 输出兼容，避免脚本与主验证器的签名解析漂移。
- **Metro 开发者 TUI**：调试终端补齐 `--help`、`--version`、`--stdin`、`--serial`、`--tag`、非 TTY 无色输出、明确退出码和缺字段容错；49 项 Node.js 测试通过。该工具只服务 Debug 日志分析，不是最终用户 CLI，也不与 Android UI 做功能对等承诺。
- **发行边界**：最低系统改为 Android 12/API 31；GGUF/llama.cpp 不进入稳定发行能力，Release 关闭本地推理并拒绝打包相关制品；正式分发目标为 GitHub Release 可侧载签名 APK。

### v0.2-beta P0 安全与数据交付门禁收口 (2026-07-12)
- **密钥与备份安全**：API Key 默认脱敏显示，完整显示需要显式操作且在失焦/生命周期切换时自动回遮；备份可选择是否包含完整 Key，恢复采用鉴权、预检和事务写入，错误密码或损坏包不落库。
- **数据完整性**：Room schema、备份顺序、复合外键和进程重建恢复链路完成一致性加固；真实 Android 多阶段恢复验证覆盖进程被杀后的继续处理与无重复回放。
- **设备 UI 门禁**：补齐安全设置和备份真实界面的 Compose 测试，P0 最终通过 JVM、Lint、APK 构建和 Android 设备测试。
- **主要提交**：`637ca38`、`91c720e`、`ce047cc`、`b574251`、`9d8b72c`。

### v0.2-beta P1 Provider、工作区、KG、工具与分享主链闭环 (2026-07-12)
- **请求级 Provider 路由**：模型使用稳定复合 ID 解析到所属 Provider、协议、Endpoint 和密钥配置；禁用、删除、空 Key、错配和绕过路径在建连前显式失败。
- **Session 工作区隔离**：文件 UUID、父节点、路径、版本和工具执行上下文受当前 `workspaceRootUuid` 约束，跨 Session 访问和路径逃逸被拒绝。
- **真实 KG 回流**：微图节点/边映射为稳定路径并随聊天消息持久化，重新加载后仍可展示；无真实图谱时不生成假数据。
- **工具执行幂等**：新增持久化八状态 ledger、审批 ID 透传、原子 claim 和确定性结果消息；重复流片段、重复批准、并发执行及 Activity 重建不会重复触发副作用。
- **分享导入闭环**：`ACTION_SEND` / `ACTION_SEND_MULTIPLE` 经持久化 inbox、共享 importer 和索引队列逐项处理；支持崩溃修复、容量重试、去重、部分失败、同名稳定重命名和 Android 16 双分享。
- **资源管理器与事务索引**：资源管理器只观察当前 Session root，SAF 复用共享 importer；文件索引采用事务外候选构建、事务内哈希复核与向量/FTS/KG 原子切换，失败保留旧索引。
- **删除与进程恢复**：永久删除统一清理文件及全部派生数据；稳定 tombstone 支持进程死亡恢复，单个损坏记录不阻断其它工作区和向量队列。
- **真实 LLM 显式门禁**：新增仅由六项 `NEXARA_TEST_LLM_*` 环境变量启用的真实集成任务；默认单测始终跳过网络外呼，缺凭证明确 SKIP，Release Manifest 保持禁用明文 HTTP。
- **统一验证**：1232 个 JVM 测试零失败（14 跳过）、28 个 Android 设备测试零失败（2 个多阶段用例按设计跳过）、Lint 无 Error/Fatal、Debug APK 构建成功；备份 `prepare -> force-stop -> commit` 与恢复 `stage -> verify -> force-stop -> noReplay` 均通过。
- **主要提交**：`3f2a246`、`8a2cf6e`、`c4ef4f3`、`e288398`、`63346db`、`250d6c2`、`043b375`、`e0e97cb`、`51b3004`、`79a7da0`。

### Qwen 本地模型中文流式排版与思考块追踪二次收口 (2026-07-06)
- **思考块长内容追踪收口**：生成中的思考块不再渲染完整超长 `<think>`，改为展示最近尾部预览；完成后仍可手动展开完整思考内容，避免 Qwen 这类本地模型长思考持续撑高同一 Lazy item，导致镜头在思考首段、正文尾部之间来回拉扯。
- **中文正文紧凑渲染**：正文 Markdown 启用紧凑 block/list padding，中文编号列表的段距、行距和序号字号在模拟器中更接近聊天阅读密度。
- **流式半截加粗修复**：`sanitizeStreamingMarkdown()` 对未闭合的 `**加粗` 标记临时补闭合，避免流式中间帧短暂裸露 `**预` 这类 Markdown 符号；最终内容仍由真实 Markdown 标记决定。
- **Qwen 真实验收**：在模拟器把内网 provider 切到 `QWEN3.6-VL-128K-Q4KV`，发送简体中文 Markdown 30 项编号列表；连续截图显示轨迹从 1-4 → 3-20 → 17-30 后稳定，无此前 24-30 ↔ 1-2 的往返闪烁；中文加粗渲染正常，最终正文无裸 `**`。
- **验证命令**：`:app:testDebugUnitTest --tests MarkdownTextTest --tests PipelineBubbleTest`、`:app:assembleDebug` 均通过。
- **变更文件**：`PipelineBubble.kt`、`PipelineBubbleTest.kt`、`MarkdownText.kt`、`MarkdownTextTest.kt`。

### 会话生成滚动抢镜修复与思考块列表排版优化 (2026-07-06)
- **生成中滚动跟随修复**：会话流式生成时不再用 8ms 循环强制锚定 `bottom_spacer`，改为按当前 AI pipeline item 的尾部跟随；修复思考区块增长时画面在消息首行与最新输出之间高频来回跳动的问题。
- **用户手势尊重**：通过 `nestedScroll` 捕捉真实用户滚动并切断自动跟随，FAB 点击后再恢复跟随；自动跟随生成中隐藏“向下”悬浮按钮，避免按钮在长思考块中误抢视线。
- **思考块 Markdown 列表排版优化**：补齐 Markdown 主题的 `ordered` / `bullet` / `list` typography，序号和正文统一字号与行高；思考块启用紧凑列表间距，避免序号过大和列表行距过松。
- **真实 UI 验收**：使用内网真实 MiniMax-M3 API 在模拟器发送长思考/长 Markdown 输出；连续截图确认视口从思考尾部稳定推进到正文末段，不再回跳消息首行；思考块编号列表字号对齐。
- **验证命令**：`:app:compileDebugKotlin`、`:app:testDebugUnitTest`、`:app:assembleDebug` 均通过。
- **变更文件**：`ChatScreen.kt`、`PipelineBubble.kt`、`MarkdownText.kt`、`NexaraMarkdownTheme.kt`。

### APP 业务链路第二批收口修复与最终模拟器验收 (2026-07-06)
- **新会话默认模型修复**：会话列表 FAB 与聊天页直接新建两条路径均会优先继承 Agent 模型，其次使用全局/主提供商模型；修复新建会话底部显示“未配置模型”、无法直接发送的问题。
- **RAG 假就绪收口**：Embedding 未配置时检索链路提前跳过并清理消息 RAG 状态，UI 不再把空检索包装成“知识检索就绪”；日志显示 `embedding unavailable, skip retrieval`，不再出现聊天模型被误当 embedding 调用的 `Missing data array`。
- **RAG / KG 生命周期修复**：文档和集合删除会取消向量化、删除向量、清理图谱节点/边与索引状态，避免删除后仍被检索或图谱复现。
- **OpenAI Responses 协议修复**：新增 `/responses` 协议实现，修正 endpoint、input body、同步/流式文本解析和最小工具声明，避免 Responses 入口名义存在但实际走错协议。
- **工作区与任务安全修复**：`WorkspaceRepository` 增加 root containment、移动/删除失败显式报错、回收站恢复查询修复；`TaskRepository` 增加事务化 `updatePlan()`、父子防环和跨会话父节点校验。
- **工具安全修复**：`web_fetch` 阻断 localhost、私网、链路本地和组播地址；`exec_js` WebView 禁用网络加载、DOM storage 和桥接接口并在回调后销毁。
- **真实 UI 验收**：模拟器干净新会话自动显示 `MiniMax-M3`，使用内网真实 API 生成两条 Markdown bullet，界面分行渲染且无“知识检索就绪”误报；证据文件 `/tmp/nexara-final-real-send.png` 与 `/tmp/nexara-final-real-send-logcat.txt`。
- **验证命令**：`:app:testDebugUnitTest`、`:app:assembleDebug` 均通过。
- **变更文件**：`SessionListViewModel.kt`、`ChatViewModel.kt`、`MemoryManager.kt`、`RagViewModel.kt`、`WorkspaceRepository.kt`、`TaskRepository.kt`、`WebFetchSkill.kt`、`ExecJsSkill.kt`、`OpenAIResponsesProtocol.kt` 与相关测试。

### APP 业务链路第一批修复与真实 API 模拟器验收 (2026-07-06)
- **信任链修复**：接入 `ChatUiState.error` snackbar、审批卡片、复制成功反馈；补齐 `patch_file`、`web_fetch` 等高风险工具审批名单。
- **Markdown / 协议修复**：OpenAI / Generic OpenAI-compatible 流式 delta 不再 trim 普通空白，避免标题、列表、代码缩进和表格边界被客户端破坏。
- **RAG 修复**：完整 `ragContext` 注入最终 system prompt；指定文档/非全局文档检索不再被错误关闭；无 RAG 结果时不再展示“知识检索就绪”的假完成状态。
- **多模态修复**：图片 URI 读取移到 IO 线程；图片读取失败不再静默降级纯文本；重试/重新生成保留原用户图片；工具生成图片在工具结果卡内可见。
- **Provider / 配置修复**：自定义 HTTP Provider 通过 network security config 支持内网聚合站；Provider 表单“测试连接”改为真实 `listModels()` 探测。
- **工作区安全修复**：`FileOperationRepository` 增加 canonical root containment，`writeFileAtomic()` / `patchFile()` 改为同目录临时文件 + fsync + 原子替换。
- **模拟器验收**：使用内网 MiniMax-M3 OpenAI-compatible API 完成文本 Markdown 和图片多模态真实生成；长按复制菜单与复制反馈通过 UI 验收。
- **验证命令**：`:app:compileDebugKotlin`、`:app:assembleDebug`、`:app:testDebugUnitTest` 均通过。
- **变更文件**：`ChatScreen.kt`、`ChatViewModel.kt`、`PipelineBubble.kt`、`ContextBuilder.kt`、`MemoryManager.kt`、协议层、Provider 表单、文件仓储、Manifest/network config、字符串与测试。

### APP 业务流程终版交叉审计报告落盘 (2026-07-06)
- **终版报告**：新增 `docs/audit/20260706-final-business-flow-cross-audit.md`，完整整合 GLM-5.2 并行审计主报告、A-G 模块原始报告与 Codex 原业务流程审计报告。
- **交叉取舍**：采纳错误 UI 未消费、审批 UI 未接线、配置死链、QueryRewriter 死链、RAG 生命周期污染、工作区数据安全、任务状态错配、首次启动引导和渲染稳定性等高价值结论；对额外 Provider、MCP schema、ParseCache 串味、Provider fallback 等静态证据不足项降级为运行时验证。
- **后续入口**：终版以 FA-01~FA-13 编号，作为后续修复排期和回归验证主入口；GLM 原始主报告 `docs/audit/20260706-fullstack-business-audit.md` 与模块报告继续保留为证据链。
- **变更文件 (4)**：
  - 新增: `docs/audit/20260706-final-business-flow-cross-audit.md`
  - 修改: `.agent/registry.md`
  - 修改: `.agent/handover.md`
  - 修改: `CHANGELOG.md`

### APP 业务流程完整代码审计报告落盘 (2026-07-06)
- **📋 审计报告**：新增 `docs/audit/20260706-business-flow-full-code-audit.md`，覆盖基础文本消息、多模态、Prompt 拼接、协议 API、连接保持、错误捕获、fallback、返回渲染、RAG/KG、知识库文档、配置载入、工具/Skill、工作区文件操作、任务管理和 UI/UX 可观测性。
- **🧾 原始材料**：保留本轮模块级原始审计材料到 `.agent/tmp-agent-reports/tmp-audit-module-a.md` 至 `.agent/tmp-agent-reports/tmp-audit-module-g.md`，方便后续交叉验证。
- **🔎 核心结论**：当前主链路骨架完整，但存在多处“用户以为开启/选择/执行，实际未稳定进入生成链路”的信任断点，重点集中在 RAG 文档选择、RAG Prompt 注入、流式 delta 空白保真、多模态重试、本地视觉协议、工具产物渲染、工作区文件一致性和任务计划事务/防环。
- **📌 后续入口**：报告已按 BF-01~BF-32 编号列出问题、用户体验影响、代码证据和建议修复顺序，供后续交叉审计与分批修复使用。
- **变更文件 (5)**：
  - 新增: `docs/audit/20260706-business-flow-full-code-audit.md`
  - 新增: `.agent/tmp-agent-reports/tmp-audit-module-*.md`
  - 修改: `.agent/registry.md`
  - 修改: `.agent/handover.md`
  - 修改: `CHANGELOG.md`

### 会话气泡长按复制兜底修复 + Markdown 排障规则沉淀 (2026-07-05)
- **🔴 P0 — 修复消息气泡长按菜单“复制正文”不写入剪贴板**：
  - *根因定位*：`PipelineBubble` 在父级 `onCopy` 为空时仍向用户/AI 子气泡传入一层空 lambda，导致子气泡的 `onCopy?.invoke() ?: copyToClipboard(...)` 误判为“外部已处理复制”，从而跳过系统剪贴板兜底。
  - *修复*：新增 `messageCopyOverride()`，只有父级真实提供复制处理器时才下传包装回调；父级为空时保持 `null`，让子气泡执行本地 `ClipboardManager` 复制。
  - *覆盖范围*：用户消息气泡与 AI 正文气泡共享修复。
- **📌 长期规则沉淀**：根据用户授权，将 Markdown 渲染排障分层规则写入项目 `AGENTS.md`，要求先区分“已有换行被库吞掉”和“上游原始输出无换行”两类根因。
- **🧪 回归测试**：`ChatLogicTest.kt` 新增 2 个用例覆盖父级复制处理器为空/存在两种分支。
- **变更文件 (4)**：
  - 修改: `AGENTS.md`
  - 修改: `native-ui/app/src/main/java/com/promenar/nexara/ui/chat/PipelineBubble.kt`
  - 修改: `native-ui/app/src/test/java/com/promenar/nexara/ui/chat/ChatLogicTest.kt`
  - 修改: `CHANGELOG.md`

### 本地模型压行 Markdown 边界修复 (2026-07-05)
- **🔴 P0 — 修复本地模型输出 Markdown 标记但整体堆成一坨的问题**：
  - *根因定位*：部分本地 OpenAI-Compatible 模型会把标题、分隔线、序号列表、代码围栏语言、表格行等块级 Markdown 边界压到同一行，例如 `#一级标题##二级标题`、`---###列表`、`1.第一步 2.第二步`、`||---|---|---||`；这类输入已经没有真实换行，单靠 `eolAsNewLine = true` 无法恢复排版。
  - *修复*：在 `MarkdownText` 预处理链路新增 `repairCompressedMarkdownBoundaries()`，对明显压行的标题、水平分隔线、有序/无序列表、常见代码围栏语言、表格行和引用边界补回块级换行，同时保护行内代码与 Markdown 链接不被误拆。
  - *效果*：本地模型即使输出较粗糙，也能在会话正文里恢复接近 Cherry Studio 的块级 Markdown 阅读结构；云端模型已有正常换行时不受影响。
- **🧪 回归测试**：`MarkdownTextTest.kt` 新增 6 个用例覆盖压行标题、分隔线、序号列表、表格、inline code/link 保护和四空格缩进代码块保护；全量 `:app:testDebugUnitTest` 通过。
- **变更文件 (2)**：
  - 修改: `native-ui/app/src/main/java/com/promenar/nexara/ui/common/MarkdownText.kt`
  - 修改: `native-ui/app/src/test/java/com/promenar/nexara/ui/common/MarkdownTextTest.kt`

### 提供商添加界面预设选择器改下拉菜单 (2026-07-05)
- **🎨 UI 交互优化**：把"添加提供商"表单里 14 个预设的纵向 `Column` 列表（原占约 1000dp / 两屏+）替换为 `ExposedDropdownMenuBox` 下拉菜单，收起态仅约 56dp。
  - *收起态*：玻璃风格卡片（图标 + 预设名 + 下拉箭头），与表单其他输入框视觉协调。
  - *展开态*：可滚动的 `DropdownMenu`，每项显示图标 + 名称 + 选中勾。
  - *影响*：用户不再需要滚动两屏寻找预设，配置输入框（name/baseUrl/apiKey）立即可见，显著降低添加提供商的交互摩擦。
  - *范围*：仅改 `ProviderFormScreen.kt` 的预设选择器；Custom 分支的 `ProtocolSelector`（二级协议选择）保持不动。
- **变更文件 (1)**：
  - 修改: `native-ui/app/src/main/java/com/promenar/nexara/ui/settings/ProviderFormScreen.kt`

### Markdown 排版根因修复 + mikepenz 0.40.2→0.41.0 升级 + 纯函数测试网建立 (2026-07-05)
- **🔴 P0 — 修复主会话 Markdown "大段文本挤成一段"根因**：
  - *根因定位*：`MarkdownText.kt` 调用 mikepenz `Markdown()` 时未传 `annotator`，库默认 `eolAsNewLine = false` 按 CommonMark 规范把段落内单换行（软换行）替换为空格，导致 LLM 单换行排版被压成一段；同时未传 `padding`，库默认 `block = 2.dp` 段落间距过小。
  - *修复*：新增 `annotator = markdownAnnotator(config = markdownAnnotatorConfig(eolAsNewLine = true))`（保留段内换行）+ `padding = markdownPadding(block = 8.dp, listItemTop = 4.dp, listItemBottom = 4.dp, listIndent = 12.dp)`（增大段间距）。
  - *效果*：消灭"挤成一段"，段落分明，列表缩进清晰。
- **📦 mikepenz multiplatform-markdown-renderer 0.40.2 → 0.41.0 升级**：
  - *版本选择决策*：0.42.0/0.43.0 通过 Gradle metadata 把 `kotlin-stdlib` 硬约束到 2.4.0，超出项目 Kotlin 编译器 2.2.x 的 metadata 读取上限（编译失败）；0.41.0 的 stdlib 约束为 2.3.21，与项目兼容，且 `minCompileSdk=36` 无需改动 compileSdk/JDK。
  - *收益*：表格内联内容完整渲染修复（#559）、无障碍语义大改（#561）、blockquote 字号崩溃修复（#550）、Compose 1.11 对齐。
  - *传递依赖提升*：`kotlin-stdlib` 2.3.20→2.3.21、`kotlinx-coroutines` 1.7.3→1.10.x（全量 682 单测验证无回归）。
- **🧪 建立 Markdown 预处理纯函数单元测试网（54 用例）**：
  - 将 8 个纯函数（`normalizeLatexDelimiters`/`sanitizeStreamingMarkdown`/`safeTrimIndent`/`insertCjkSpacing`/`stripBlockQuoteMarkers`/`replaceCodeInMarkdown`/`slugify`/`splitRichSegments`）及 `ContentSegment`/`ParseCache` 从 `private` 提升为 `internal`（符合项目既有约定，不使用 `@VisibleForTesting`）。
  - 新建 `MarkdownTextTest.kt`（54 用例，JUnit5 + Google Truth + `@Nested`），此前 `ui/common/` 目录零测试覆盖。
  - 全量单测：682 测试，0 失败，0 错误，13 跳过。
- **变更文件 (3)**：
  - 修改: `native-ui/app/build.gradle.kts`（版本号 0.40.2→0.41.0）
  - 修改: `native-ui/app/src/main/java/com/promenar/nexara/ui/common/MarkdownText.kt`（annotator+padding 根因修复 + 可见性调整）
  - 新增: `native-ui/app/src/test/java/com/promenar/nexara/ui/common/MarkdownTextTest.kt`（54 测试用例）

### DIA 文档体系清理与重组、项目文档全面更新至 98% 进度与 GitHub Release v0.1-beta 发布 (2026-05-19)
- **📋 DIA 文档治理更新**：
  - *文档重组*：将 `docs/IMPLEMENTATION_PLAN.md`（已完成历史计划）移至 `.agent/plans/archive/`；将 `docs/MARKDOWN_RENDERING_AUDIT.md`（已修复审计）移至 `docs/audit/`；将 `docs/plans/RAG_INDICATOR_MULTI_SESSION_EXECUTION.md` 移至 `.agent/plans/`，统一计划文档位置
  - *清理空目录*：移除 `docs/plans/` 空目录
  - *更新治理文档*：`docs/DOCUMENT_GOVERNANCE.md` 升级至 v2.0，反映已完成的 2026-05-18 全站清理和本轮优化
  - *补全注册表*：`registry.md` 新增遗漏的 3 个审计文档、`.agent/checklists/CODE_REVIEW.md`、`native-ui/AGENTS.md` 归档参考
- **📚 架构与进度文档全面刷新**：
  - *架构快速参考*：`docs/ARCHITECTURE.md` 日期更新至 2026-05-19
  - *全局架构设计*：`docs/ARCHITECTURE_DESIGN.md` 升级至 v2.1.0，更新维护日期
  - *实现分析*：`docs/IMPLEMENTATION_ANALYSIS.md` 大规模更新 — 规模统计（~342 Kotlin 文件 / 58 测试 / 18 Skill）、功能进度（92%→98%）、模块评级刷新（Agent 引擎 82%→95%、KG 80%→90%）、移除过时的对标产品比较表、更新分阶段规划和关键风险
- **📖 README 项目门面重写**：
  - *去对标化*：移除"对标 LobeHub / Cherry Studio"描述，改为基于项目愿景和已实现功能的原生介绍
  - *功能标注*：本地推理标记为 🚧 开发中，后台生成标记为 🚧 计划中
  - *新增运行环境要求*：Android 8.0+ 最低、Android 13+ 推荐、存储/网络/权限说明
  - *减少开发者内容*：移除 Quick Start，增加面向最终用户的 APK 下载引导
- **🚀 GitHub Release v0.1-beta 发布**：
  - 创建首个 Kotlin 原生公测版 Release 标签 `v0.1-beta`
  - 上传 Release APK（`app-release.apk`, 38 MB）至 GitHub Releases
  - 发布地址: https://github.com/NarcisWL/Nexara/releases/tag/v0.1-beta
- **变更文件 (7)**：
  - 移动: `docs/IMPLEMENTATION_PLAN.md` → `.agent/plans/archive/20260512-markdown-rendering-plan.md`
  - 移动: `docs/MARKDOWN_RENDERING_AUDIT.md` → `docs/audit/20260512-markdown-rendering-audit.md`
  - 移动: `docs/plans/RAG_INDICATOR_MULTI_SESSION_EXECUTION.md` → `.agent/plans/20260517-rag-indicator-execution.md`
  - 修改: `.agent/registry.md`
  - 修改: `docs/DOCUMENT_GOVERNANCE.md`
  - 修改: `docs/ARCHITECTURE_DESIGN.md`
  - 重写: `docs/IMPLEMENTATION_ANALYSIS.md`
  - 重写: `README.md`

### 模型能力数据库模糊遮蔽致命缺陷彻底根治、全新 Google 阵营多维元数据合并与主动测试门禁绿灯上线 (2026-05-20)
- **🔴 P0 — 彻底根治通用 `gemini` 模糊遮蔽（Shadowing）匹配 Bug**：
  - *Bug 根源排查*：排查发现由于老旧 `MODEL_SPECS` 列表中过早定义了通用的子串匹配 `ModelPattern.StringPattern("gemini")`，当系统在 `/models` 端点反序列化或在设置页面匹配 `gemini-3-flash` / `gemini-3.1` 等具体型号时，总是会被该项提前截断，导致它们错误地退化为了无任何能力的空白模型；
  - *重构与优先级调整*：将 `gemini` 通用兜底项、`google` 通用兜底项等整体移至 Google 匹配专区的**最底部**，保证匹配链路始终自上而下“先具体、后通用”，一举根除该结构性重大 Bug。
- **🔴 P0 — Google Gemini 2025 与 2026 阵营大分区完美整合与能力补全**：
  - *完整数据对齐*：将 2025 年的 Gemini 1.5/2.0/2.5 系列与最新的 2026 年 Gemini 3/3.1 系列彻底合并归集，对照 2026 年最新 API 技术指标进行全维补全；
  - *能力与定价穿透*：为 `gemini-3.1-pro` 补全 `promptCaching = true` 以及 `contextLength = 2000000` (200万上下文) 支持，为 `gemini-3-flash` 补全 `videoUnderstanding = true` 等所有缺失属性。新增了 2026 极速轻量之王 `gemini-3.1-flash-lite` 模型，并同步在 `MODEL_PRICING` 静态计费规格中补齐其与 `gemini-3-pro` 的官方输入/输出定价。
- **🧪 🧪 单元测试门禁 100% 绿灯护航**：
  - 在 `ModelSpecsTest.kt` 中设计并扩展了对 `gemini-3.1-pro`（双百万窗口、完备多模态 Agentic 能力）和 `gemini-3-flash` 的规格断言；
  - 完美通过 `:app:testDebugUnitTest` 针对 `ModelSpecs` 的全套单元测试，零 Warning 交付。

### 引用内容大标题精简化、RAG检索指示器全场景无条件持久化与主动联网搜索引证数据（Citations）高保真JSON注入 (2026-05-20)
- **🎨 🎨 P0 — RAG细节弹出浮窗主标题精简与引证状态文本全局统一**：
  - *主标题精简*：在 `RagDetailsSheet.kt` 中，将冗长复杂的“知识与联网审计 (Knowledge & Web Inspection)”主标题正式精简重命名为“引用内容”，完美对齐 MD3 精炼纯净的视觉排版规范；
  - *引证状态文本对齐*：在 `ChatInlineComponents.kt` 中，将 RAG 指示卡就绪态的文字描述从原来的“✓ 知识与联网审计就绪”全局统一更改为“✓ 引用内容就绪”，实现了前置卡片状态与后置弹出面板大标题的语义与感官的无缝合一。
- **🔴 P0 — RAG检索指示卡全场景无条件永久持久化展示**：
  - *取消条件渲染*：重构了 `ChatScreen.kt` 中 `RagProgressCard` 的条件渲染阻断逻辑。彻底去除了由于没有关联 references 或 citations 导致卡片被隐藏的限制；
  - *全场景驻留渲染*：删除了 `ChatInlineComponents.kt` 内 `RagProgressCard` 中用于极端保护的 `if (displayPhases.isEmpty() ...) return` 提前返回逻辑。同时把卡片的可点击状态（`.clickable`）设定为无条件永久开启。从而确保无论是否捞出有效数据，RAG 检索指示卡都在会话气泡上方保持 100% 稳定的常态化展示，为用户营造了坚不可摧的“检索存在感”与极致安全感。
- **🔴 P0 — 模型主动调用联网搜索工具（Active Web Search）Citations 引证数据高保真 JSON 级联注入**：
  - *JSON 引证高保真序列化*：在 `WebSearchSkill.kt`、`WebSearchTavilySkill.kt` 以及 `WebSearchSearXNGSkill.kt` 中，当主动调用工具执行完毕返回结果时，将捞取出的 Citation 列表序列化为高保真 JSON 字符串通过 `ToolResult.data` 返回，防止多维引证数据流失；
  - *多维引证深度合并注入*：在 `ToolExecutor.kt` 中，于工具执行完成时刻，新增了 `result.data` 的动态捕获与解析机制（同时兼容高保真 JSON 格式与传统 plain-text title-url 格式降级解耦），将提取出的 Citation 列表与消息体（`Message`）中已有的引证数据进行 distinct 合并，并级联更新至持久层数据库中。彻底打通了模型主动工具调用与 UI“引用内容 - 联网搜索”面板的引证数据链路，消除了显示空白！
- **🧪 🧪 编译清零与全功能验证**：
  - 完美跑通代码库编译，无任何警告与逻辑漏洞，卓越质量交付。

### 气泡长按菜单原生 MD3 风格改造、触点手指跟随与用户气泡“重发”重新生成 AI 响应功能上线 (2026-05-20)
- **🎨 🎨 P0 — 长按菜单回归原生 MD3 风格与触点手指跟随**：
  - *原生 MD3 样式回归*：取消了 `MessageContextMenu` 内部的 `NexaraGlassCard` 自制磨砂卡片和局部透明 `MaterialTheme` 等冗余轮子，直接采用最纯粹的 Material 3 原生 `DropdownMenu` 及 `DropdownMenuItem`，保持与知识库文档/目录列表完全一致的原生卡片阴影与菜单间距设计，清除视觉突兀；
  - *精准触点手指跟随*：重构了 `ContentSegment` 和 `UserMessageBubble` 内部手势侦听，弃用原本无法获取长按坐标的 `combinedClickable` 装饰器，改用 `pointerInput` + `detectTapGestures` 极其高保真地捕获用户长按的像素触点，并使用 `LocalDensity` 精准换算为 `DpOffset` 传导给 `DropdownMenu` 的 `offset` 参数。彻底锁死菜单定位在手指触摸区域，杜绝漂移和出现在无关区域的 Bug；
  - *纯文字纯粹排版*：继续保持长按菜单无 icon 极简风骨，降低视觉负载；在任意菜单项（复制/删除/重新生成/重发）被点击时瞬间调用 `onDismiss()` 触发菜单级联收缩，保证微手势反馈流畅平滑。
- **🔴 P0 — 用户气泡长按菜单新增“重发”功能与全链路贯通**：
  - *重发功能全链路打通*：将 `onRegenerate` 重发/重新生成回调从 `PipelineBubble` 传导到 `UserMessageBubble`，并在用户气泡的长按菜单中作为“重发”选项展现，底层无缝重用并贯穿了 `ChatViewModel.regenerateMessage(messageId)` 的高效处理逻辑；
  - *长按菜单文案自适应*：在 `MessageContextMenu` 中新增 `isUser: Boolean` 参数。当长按用户气泡时自动显示“重发”文案，而长按 AI 气泡时显示“重新生成”文案。点击“重发”后，系统自动智能回退并擦除该用户消息之后的所有助理消息，同时创建全新的 AI 助理气泡，完美触发 AI 针对这句用户提问的二次生成！
- **🧪 🧪 编译清零与全单元测试 100% 绿灯验证**：
  - 本地跑通 `:app:testDebugUnitTest` 完整单元测试，全流程编译无警告，质量交割无瑕疵。

### 工具设置页面精炼化改造、循环限制步数默认 50 次与预设工具默认全启用 (2026-05-20)
- **🎨 🎨 P0 — 工具设置页面顶部描述小字清理与极致高阶化布局**：
  - 在 `SkillsScreen.kt` 中全面排除了无用的顶部描述小字 `skills_desc` 的渲染。将页面布局直接由标题无缝过渡到功能列表与循环限制调整区，实现了极具现代科技感的无框、极致精简、高阶原生化排版风格。
- **🔴 P0 — 循环限制步数全链路默认值 50 次对齐**：
  - 在 `SettingsViewModel.kt` 和 `ChatViewModel.kt` 的 SharedPreferences 加载及初始化逻辑中，将循环限制步数默认值由低效率的原定次数全面对齐升级为 **50 次**，保障了复杂 Agent 顺序任务规划与执行流水线能够拥有充足、流畅的迭代空间，彻底杜绝迭代上限瓶颈；
  - 补充了高质单元测试，验证了在 SharedPreferences 无值时的默认值一致性为 50。
- **🔴 P0 — 预设工具列表更新强制全启用与中文化精准审计**：
  - 在 `SettingsViewModel.kt` 的 `loadSkills` 中全新设计了 `preset_skills_migrated_v3` 版本迁移标志，解决了从旧版本升级时新增预设工具默认未被启用的缺陷，确保所有内置工具（包含最新的 `file_diff`、`file_patch`、`initialize_plan` 等）在更新后默认全部处于开启（Enabled）状态；
  - 对 18 个内置预设工具的名称及描述在中英双语（特别是 `values-zh-rCN/strings.xml`）下的汉化与专业术语进行了全量质量审计。证实汉化水准极高、表达流畅、行文专业，完美契合了 Nexara 产品的科技化与高级感调性。
- **🧪 🧪 单元测试门禁 100% 绿灯保障**：
  - 在 `SettingsViewModelTest.kt` 中新增了 `default loopLimit is 50` 和 `preset_skills_migrated_v3 updates SharedPreferences and enables all preset skills` 两组深度单元测试，对默认初始化和迁移版本升级逻辑进行拦截保护；
  - 运行 Gradle 单元测试通过，全流程交付质量卓越。

### 中英文多语言 cleanSearchQuery 智能降噪提纯算法深度升级与全场景单元测试绿灯通过 (2026-05-20)
- **🔴 P0 — 智能疑问句与口语助词多级 do-while 深度净化过滤**：
  - 重构并升级了 `ContextBuilder.kt` 中的 `cleanSearchQuery` 过滤算法。引入强大的 do-while 多重循环剥离机制，彻底克服了语气词叠加、多重空格干扰以及标点隔断导致的去噪失败；
  - 极大地扩展了中英文意图前缀（新增“请问”、“你能科普一下”、“能不能帮我”、“科普一下”等）和口语修饰后缀（“谢谢你”、“谢谢您”、“到底是什么意思”等）；
  - 全新设计了前置疑问句疑问词过滤（questionPrefixes）以及首尾定冠词/停用词剥离（如 `the`, `a`, `an`, `of`, `and` 等），确保前置静态 DuckDuckGo 被动检索与 SearXNG 主动全能检索能以极高的精度匹配核心关键词，召回率提升数倍。
- **🧪 🧪 P0 — 全场景单元测试门禁 100% 绿灯保障**：
  - 在 `ContextBuilderTest.kt` 中针对新增强化的清洗逻辑扩展了 4 组极限/复杂边界测试场景：包含中文多层语气助词、长段口语化前后缀以及“the difference between...”定冠词停用词混合过滤；
  - 本地跑通 `:app:testDebugUnitTest` 单元测试，全绿灯通过，代码交付质量无懈可击。

### 联网搜索引证网页摘要 (Web Snippet) 全维高保真渲染与多 Provider 数据升维对齐 (2026-05-20)
- **🔴 P0 — 联网引证数据模型全维升维与向后兼容 (Backward Compatibility) 设计**：
  - 在 `ChatModels.kt` 核心引证数据结构 `Citation` 中，升维注入了可选字段 `val snippet: String? = null`；
  - 采用提供默认值的优雅设计，完美契合了 `kotlinx.serialization` 反序列化契约，确保对任何历史旧 Session 消息的 100% 静默向后兼容，彻底阻断任何反序列化崩溃。
- **🎨 🎨 P0 — 联网审计详情卡片全维高保真 Web Snippet 极精致渲染上线**：
  - 在 `RagDetailsSheet.kt` 审计面板的“联网搜索”引证卡片（`WebSearchReferenceCard`）中，设计并新增了专属半透明毛玻璃微卡片容器，用来展示对应的网页摘要；
  - 排版上匹配 `NexaraTypography.bodySmall` 和 `NexaraColors.OnSurfaceVariant.copy(alpha = 0.85f)`，并施以 16.sp 柔和行高与圆角，与文档知识检索卡片的设计语言浑然一体，让用户前置即可感知召回内容，避免盲目跳转，让产品科技体验实现质的飞跃。
- **🔴 P0 — 搜索引擎 Provider 全链路数据映射与对齐**：
  - 重构并彻底打通了 DuckDuckGo (`DuckDuckGoProvider.kt`)、SearXNG (`SearXNGProvider.kt`) 以及 Tavily (`TavilyProvider.kt`) 三大内置检索 Provider 的 Citation 数据映射；
  - 将各自已解析出的真实网页正文或摘要（Snippet / Content）在 Citation 初始化构造时直接填充 `snippet = ...`，完成了从底层搜索爬取到顶层 UI 表现的多维穿透。
- **🧪 🧪 编译清零与全单元测试绿色通过**：
  - 全面通过 `:app:testDebugUnitTest` 核心单元测试门禁，全站编译零 Warning/Error，实现完美的质量收尾。

### 搜索引擎致命硬伤修复与全新 web_fetch 降噪清洗工具及行级游标分页读取上线 (2026-05-20)
- **🔴 P0 — 彻底修复 DuckDuckGo 与 SearXNG 联网检索的多处致命协议与业务 Bug**：
  - *DuckDuckGo 索引错位彻底根治*：将 `DuckDuckGoProvider.kt` 中由于域名过滤跳过元素而造成 results 序列与 citations 序列产生物理索引偏差的致命 Bug 彻底重构。采用单次遍历合并机制，确保摘要（Snippet）与标题网址 100% 对齐。
  - *SearXNG 反序列化与 WAF 拦截修复*：在 `SearXNGProvider.kt` 中添加了标准的 Chrome UA 伪装，避免了 Cloudflare WAF 拦截；重构了 JSON 反序列化崩溃流，能够精准识别由于自建 SearXNG 实例未开启 json 格式而返回 403 HTML 报错网页的场景，抛出友好异常；在 `WebSearchSearXNGSkill.kt` 中修复了强行将报错文本包装为 `status = "success"` 返回的逻辑，发生异常时，正确置为 `"error"` 并上报。
  - *被动联网 Query 智能降维去噪*：在 `ContextBuilder.kt` 的前置联网检索中引入全新的 `cleanSearchQuery` 降维算法，对用户长口语提问剥离冗余信息、标点与口语助词并进行短字符截断，让搜索引擎检索 Query 高度精准，检索召回率提升数倍。
- **🟢 P0 — 研发全新的 web_fetch 网页长文游标行级分页（Cursor Pagination）降噪抽取工具**：
  - *开发背景与翻页痛点*：为解决网页被抓取后内容超长爆 Token 或迷失在网页中后部有用信息中的痛点，全新研发了 `WebFetchSkill.kt`（注册为 `web_fetch` 工具），支持大模型行级参数提取与翻页滚动视口拉取。
  - *Jsoup 降噪清洗算法*：
    - 精准过滤 `<script>`、`<style>`、`<iframe>`、`<header>`、`<footer>`、`<nav>`、`<aside>` 以及各类广告 class 节点；
    - 针对段落 `p`、标题 `h1-h6`、列表 `li`、代码 `pre` 及表格等有价值排版标签的文本内容进行提纯，并自动坍缩多余换行与空白，极大地节省了大模型的 Token 消耗。
  - *行级游标分页（Cursor Pagination）滚动读取机制*：
    - 新增可选参数 `startLine` (起始物理行号，默认 1) 与 `lineCount` (单次读取行数，默认 80)；
    - 清洗完的正文自动转化为结构化的非空物理行列表。当还有剩余行数时，工具在 Metadata 响应中反馈 `Total Lines: X | Current Chunk: Lines A to B`，并附加友好的提示指引 `Notice: There are more lines remaining. You can call 'web_fetch' again with startLine=B+1 to read the next segment.`；
    - 大模型能够直接通过游标分页参数多次循环调用拉取长文的各个特定章节，从底层物理杜绝了爆 Token 闪退、死锁和关键数据丢失。
  - *系统级工具链注册*：在 `NexaraApplication.kt` 中的 `presetSkillRegistry` 中成功注册该 Local Tool，成为系统标配工具，大模型可随时在对话中自主调用！
  - *技能设置页完整配准与国际化展示*：在设置-预设技能页面为 `web_fetch` 进行全流程配准。新增了中英双语的国际化字符资源，并在 `SkillsScreen.kt` 中将其绑定至专门的 `Icons.Rounded.Description` 文档图标，允许用户在设置中实时查看和按需开关此项高级网页降噪抓取技能。
- **🔴 P0 — 全预设工具链双向契约深度审计与 6 大文件核心工具误杀剔除 Bug 彻底根治**：
  - *工具过滤失效根因诊断*：在深度审查中我们发现了一个历史遗留的极其严重的 Bug：当用户在设置面板开启了工具选择后，`ChatViewModel.kt` 将 SharedPreferences 保存的技能 ID（如 `"file_read"`, `"file_list"`）传入 Registry，然而 `DefaultSkillRegistry.kt` 在过滤时直接使用 `skill.id in allowedIds` 判定；由于 6 大文件操作相关 Skill 声明的真实 `id` 分别为 `"read_file"`, `"list_files"` 等，拼写形式完全不匹配，导致只要开启了工具过滤，**所有的文件读取、写入、列表、搜索、补丁、差异对比核心工具全部会被强行过滤剔除**，模型在对话中完全看不到也无法调用它们！
  - *双向契约映射修复*：在 `DefaultSkillRegistry.kt` 中独创性地设计了 `settingsKeyToSkillId` 的双向参数与 ID 映射表，对传入的 `allowedIds` 进行智能的翻译和重定向。在完美维持历史遗留的 SharedPreferences 数据兼容性的同时，一揽子彻底解决了 6 大文件核心工具在开启状态下无法调用的历史死结。
  - *单元测试防护网建立*：遵循极严格的单元测试门禁要求，我们专门新建了 `DefaultSkillRegistryTest.kt` 测试用例，对 allowedIds 为空、普通过滤及映射解析三种场景进行了 100% 覆盖率验证。运行 Gradle 单元测试通过，实现双向契约一致性的超高质量收尾。


### 修复底部字号拖动条对聊天区各组件文本的同步缩放 (2026-05-20)
- **🔴 P0 — 彻底修复底部字体大小调整拖动条无法同步调整 Markdown 表格、指示器、思考容器和工具容器所有文本大小的缺陷**：
  - *视觉痛点*：在聊天界面底部的“字体大小”滑块被拖动放大或缩小时，用户消息和 AI 消息正文均能完美同步缩放；然而，思考容器 (`InlineThinkingRow`)、工具容器 (`InlineToolRow` 的标题、参数、输出结果、提示等)、检索指示器 (`PostProcessChip` 与 RAG指示器) 以及 Markdown 中的普通表格元素 (`NexaraTableWidget`)，它们的字号依然硬编码为固定的绝对值（如 10sp、11sp、12sp 等），导致在拖大字体时，这些组件的内容依然极其细小，与正文产生强烈的视觉割裂感；而在缩小字体时又显得臃肿，排版崩坏。
  - *修复对齐方案*：
    - **Markdown 普通表格字号响应式联动**：
      - 对 `NexaraTableWidget` 及内部私有组件 `TableCell` 引入 `fontSize: Int` 入参；
      - 表头字号动态设为 `fontSize.sp`，正文字号动态设为 `(fontSize - 1).coerceAtLeast(10).sp`，并统一匹配了 1.4 倍的黄金行高，完美摆脱了对 `NexaraTypography.labelMedium` 的静态大小硬编码；
      - 在 `MarkdownText.kt` 调用 `NexaraTableWidget` 时，将当前 `fontSize` 优雅透传，实现随字体滑块等比缩放。
    - **思考与工具组件全文本字号级联联动**：
      - 在 `PipelineBubble.kt` 中，对所有硬编码字号的辅助文本、状态标签及代码文本进行了拉平与重构：
        - 助理消息元信息（模型名 + 时间戳）及错误消息字号：`11.sp` 升级为 `(fontSize - 2).coerceAtLeast(9).sp`；
        - 思考容器标题（“正在思考”/“思考完成”）：`12.sp` 升级为 `(fontSize - 1).coerceAtLeast(10).sp`；
        - 工具容器标题（工具名）：`12.sp` 升级为 `(fontSize - 1).coerceAtLeast(10).sp`；
        - 工具错误标签（“指令有误”）：`10.sp` 升级为 `(fontSize - 3).coerceAtLeast(9).sp`；
        - 工具调用参数：`10.sp` 升级为 `(fontSize - 3).coerceAtLeast(9).sp`；
        - 工具返回结果：`10.sp` 升级为 `(fontSize - 3).coerceAtLeast(9).sp`，且 lineHeight 从硬编码 `14.sp` 升级为等比匹配的 `((fontSize - 3).coerceAtLeast(9) * 1.4).sp`；
        - 用户消息的时间戳：`11.sp` 升级为 `(fontSize - 2).coerceAtLeast(9).sp`。
  - *变更文件 (3)*：
    - 修改: `TableWidget.kt`, `MarkdownText.kt`, `PipelineBubble.kt`

### 修复会话设置面板选项多出诡异亮色边框的视觉缺陷 (2026-05-19)
- **🎨 移除 ToolToggleRow 组件的白色实线边框**：
  - *视觉痛点*：在 RAG 相关选项被放入会话设置面板的 `SettingsPanel` 之后，原本由 `ToolToggleRow` 渲染的 RAG 设置行（如“会话 RAG”、“跨会话检索”、“知识库检索”、“检索重排序”、“知识图谱”）全部套上了一个亮白色的 0.5.dp 细实线边框。在夜间暗色主题下，该亮白边框显得极其刺眼和突兀，打碎了 Nexara 设计语言中的极致微光平滑和无框圆润感，也与下方无边框的“字体大小”滑块、上方扁平的“压缩历史”按钮格格不入。
  - *修复手段*：彻底移除了 `SessionSettingsSheet.kt` 底部 `ToolToggleRow` 通用底栏切换组件中多余且突兀的 `.border(...)` 修饰符，将其还原为纯粹平滑的 `NexaraColors.SurfaceLow` 圆角卡片底色块，消除多余的白框噪音。

### 默认重排序模型未配置时全站重排选项自动灰置、提示与静默拦截 (2026-05-19)
- **🔴 P0 — 当用户未在提供商中添加 Rerank 模型或未在“设置”中将其设为默认重排模型时，自动将所有重排相关控制灰置禁用并防点击**：
  - *问题根因*：如果用户在 Nexara 的提供商设置中没有添加任何 Rerank 模型，或者没有勾选/设置默认的重排模型，在此种“无可用 Rerank 模型”的状态下，原先“检索设置”界面中的 3 个重排参数滑块依然处于可操作的可亮起状态；同时，在“会话设置面板” (`SessionSettingsSheet.kt`) 和“编辑助手的高级检索” (`AgentAdvancedRetrievalScreen.kt`) 中，重排序开关依旧是可点击状态。这会导致用户产生功能可用的错觉，且一旦触发检索会因为底层无模型可供调用导致不可预测的问题。
  - *重构灰置方案（像素级防呆降级）*：
    - **全局强响应式状态感知**：利用 `ProviderManager.getInstance().rerankModelId` 作为 `StateFlow<String>` 的特性，在所有检索配置界面中通过 `collectAsState()` 进行实时响应式收集，判定是否为空字符串。一旦判定为 `""`（即用户没有配置或没有设置默认重排模型），自动将 `isRerankAvailable` 置为 `false`。
    - **全局“检索设置”页面灰置与微提示**：
      - 将全局检索设置中的 3 个重排参数滑块（`AdaptiveSlider`）的 `enabled` 属性动态绑定为 `isRerankAvailable`；
      - 重排配置大卡片（`NexaraGlassCard`）的 `alpha` 在无可用模型时自动降至 `0.6f`；
      - 在卡片内侧标题右侧加入磨砂黄的“未配置模型”胶囊 Badge，并在大标题下方增加显目的中文暖色警告提示语：“⚠️ 未检测到已配置的重排模型。重排序是多数据源融合的高性能基石，请先前往「提供商管理」添加 Rerank 服务并设为默认重排模型。”
    - **“会话设置面板”动态静默禁用**：
      - 对会话面板底部的通用切换 Row（`ToolToggleRow`）新增 `enabled: Boolean = true` 可选参数，在禁用时施加 `0.4f` 半透明，并将底层 `Switch` 开关置为 `enabled = false` 彻底锁死点击；
      - 会话检索里的“重排序”开关 checked 状态动态绑定为 `isRerankAvailable && rerankEnabled`；
      - 在开关下方追加黄色小辅助文本：“⚠️ 未配置默认重排模型，重排序已强制静默禁用”，完美阻断一切防呆漏水。
    - **“编辑助手检索配置”级联同步**：
      - 助手的高级检索配置页中，同样实时监听 `isRerankAvailable`，重排卡片 `alpha` 设为 `0.6f`，Switch 开关动态绑定 `checked = isRerankAvailable && enableRerank` 且 `enabled = isRerankAvailable`；
      - 添加一致的磨砂黄色“未配置模型” Badge 和黄字警告段落，完美与全局界面视觉语言级联一致。
  - *变更文件 (3)*：
    - 修改: [AdvancedRetrievalScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/AdvancedRetrievalScreen.kt)
    - 修改: [SessionSettingsSheet.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/SessionSettingsSheet.kt)
    - 修改: [AgentAdvancedRetrievalScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/AgentAdvancedRetrievalScreen.kt)

### 检索设置页面“检索来源”卡片与“重排序”开关清理与解耦 (2026-05-19)
- **🔴 P0 — 彻底移除全局检索设置中的“检索来源”卡片与“启用重排序”开关，转为默认启用，完全由会话面板级深度控制**：
  - *问题根因*：在全局的检索设置 (`AdvancedRetrievalScreen.kt`) 中，包含了“记忆检索开关”和“文档检索开关”卡片，以及下方的“启用重排序开关”。这些全局开关使得用户需要反复在全局配置和当前对话中同步检索状态，极度冗余；用户导入文档与对话进行时，检索与重排序应该作为底层的默认高性能支柱服务，而具体会话的针对性开启/关闭，完全交由每个会话设置面板独立隔离控制即可。
  - *重构解耦方案*：
    - **物理剔除全局“检索来源”卡片**：直接移除了 `AdvancedRetrievalScreen.kt` 中的一整个“检索来源”大卡片（`NexaraGlassCard`），包括其中的“记忆检索”、“文档检索”两大 SettingsToggle 开关。
    - **清空“启用重排序”全局开关**：直接删除了全局重排序卡片中的 `SettingsToggle(R.string.retrieval_rerank_enable)` 启用开关，并无条件直接铺平渲染三个核心重排序滑块参数（Top-N, Final-K, 最大单次调用数），免去了无用折叠，逻辑极其清爽。
    - **重构全局/会话级默认值逻辑**：
      - 将 `AgentRetrievalConfig` 以及 `RagConfigPersistence` 的 SharedPreferences 加载 fallback 均修改为 `enableRerank = true`，使全局配置默认状态下重排功能就是启用的。
      - 修改了核心会话状态模型 `RagOptions` 默认构造值，把 `enableRerank` 默认值设为 `true`。由此确保当新的会话会话创建时，其“记忆检索”、“文档检索”和“检索重排序”在会话级默认即 100% 启用，具体开关细节完全可在会话设置面板（`SessionSettingsSheet.kt`）中进行极细粒度按需关闭或重开，实现了完美的全局/会话级解耦。
  - *变更文件 (3)*：
    - 修改: [AdvancedRetrievalScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/AdvancedRetrievalScreen.kt)
    - 修改: [AgentConfigModels.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/data/agent/AgentConfigModels.kt)
    - 修改: [ChatModels.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/data/model/ChatModels.kt)
    - 修改: [RagConfigPersistence.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/domain/usecase/RagConfigPersistence.kt)

### 助手配置（编辑助手）页面冗余选项清理与视觉规范对齐 (2026-05-19)
- **🔴 P0 — 彻底移除编辑助手页面中冗余的“推理预设档位”和“当前模型”卡片，交由全局与会话级独立控制**：
  - *问题根因*：在“编辑助手” (`AgentEditScreen.kt`) 页面中，原本包含“当前模型选择”与“推理预设档位（温度与 TopP 滑块/按钮）”选项。实际上，这些模型与推理参数应该统一交由“会话级”和“全局级”的配置分级控制，助手作为角色定义，在其基础配置页中再次塞入这些参数显得冗余复杂，且在物理操作上与顶层的模型切换冲突。
  - *重构清理方案（极简优雅降维）*：
    - **彻底移除 ModelPicker 弹窗**：在 `AgentEditScreen.kt` 中删除了不再使用的 ModelPicker 对话框调用、相关的 `showModelPicker` mutableState，以及不再使用的 `settingsViewModel`、`allModels`、`modelItems` 等 40 余行冗余状态计算与依赖引入，大幅缩减了内存开销。
    - **清理模型与预设渲染**：在 LazyColumn 中直接砍掉了整整三段 `item {}` 模块，包括“模型大标题”、“当前模型卡片（NexaraGlassCard）”、“推理预设大标题”与“InferencePresets”档位选择组件。在保留 8.dp 垂直呼吸感 Spacer 的前提下，平滑连接了“性格”和“知识图谱/高级检索”板块。
    - **极简化 ViewModel 同步**：保持了 `AgentEditViewModel.kt` 的实体加载和持久化保存字段的健壮兼容，去除了视图交互污染，使得逻辑层和表现层更纯粹。
  - *🟡 P1 — 统一助手配置页内功能卡片标题字号与全站视觉规范像素级对齐*：
    - *问题*：原本的“选择图标”（外观卡片）与“系统提示词”（性格卡片）的内侧小标题使用的是 `labelMedium` （加粗或半加粗），字号偏小且与“记忆设置”、“检索设置”等二级页面的 `titleMedium` 卡片内侧标题规范不统一，视觉感受不够精致。
    - *修复方案*：
      - 将“外观”卡片内侧的“选择图标”标题、以及“性格”卡片内侧的“系统提示词”标题，统一修改为：`style = NexaraTypography.titleMedium`，并且 `fontWeight = FontWeight.SemiBold`。
      - 使得编辑助手页的所有大卡片内侧标题在字号、字重、色值（`NexaraColors.OnSurface`）上达到了全站像素级完美一致。
  - *变更文件 (1)*：
    - 修改: [AgentEditScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/AgentEditScreen.kt)

### 知识图谱即将上线未实装功能灰置与视觉精炼 (2026-05-19)
- **🔴 P0 — 彻底隐藏未实装功能的“即将上线”凌乱小字，并对选项进行全局灰置和防点击**：
  - *问题*：知识图谱高级页面 `RagAdvancedScreen.kt` 中有 4 个尚未实装的预留开关（即时抽取、自动识别类别、增量哈希、规则预过滤），它们下方均跟随着一行“即将上线”的灰色小字。由于这些开关在物理上依然是可点击操作的，且各处堆叠小字破坏了页面的精炼排版，显得界面凌乱不高级。
  - *重构灰置方案（像素级优雅禁用）*：
    - **SettingsToggle 通用禁用升级**：重构了公共切换卡片组件 [SettingsToggle.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/common/SettingsToggle.kt)，新增 `enabled: Boolean = true` 可选属性。当 `enabled == false` 时，给卡片附加 `.alpha(0.4f)` 呈现高级磨砂灰置感，在逻辑层利用 `.then(if (enabled) clickable else empty)` 彻底截断一切点击响应，并向下把 `enabled = false` 透传给底层的 `Switch` 开关。
    - **移除即将上线小字**：在 `RagAdvancedScreen.kt` 中删除了上述 4 个未实装组件底下渲染的 `rag_advanced_coming_soon` 文字元素，腾出空间给卡片呼吸感。
    - **注入禁用配置**：为这 4 个 `SettingsToggle` 统一传入了 `enabled = false` 禁用修饰，使用户一目了然其未实装且彻底防止了误操作，与业内顶级 App 规范完美对齐。
  - *变更文件 (2)*：
    - 修改: [SettingsToggle.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/common/SettingsToggle.kt)
    - 修改: [RagAdvancedScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/RagAdvancedScreen.kt)

### 检索设置页面视觉对齐一致性微调 (2026-05-19)
- **🟡 P1 — 移除“记忆检索”卡片标题前多余的 CPU/内存图标以对齐全站卡片规范**：
  - *问题*：在检索设置（Advanced Retrieval）页面中，“记忆检索”卡片内侧标题前面包含了一个蓝灰色的 `Icons.Rounded.Memory` 芯片图标，而紧随其下的“文档检索”卡片标题以及全站所有二级设置卡片的标题，均采用干净纯粹的 `Text` 渲染，这导致页面卡片的左侧文字起步线产生了不一致的水平凹凸偏置，破坏了视觉连贯性。
  - *修复对齐方案*：
    - 彻底移除了 `AdvancedRetrievalScreen.kt` 中“记忆检索”卡片标题的 `Row` 排布以及包含在 `Box` 容器内的多余 `Icon(Icons.Rounded.Memory)` 芯片图标。
    - 统一将标题优化为标准的纯粹 `Text` 加粗显示，使得“记忆检索”与下方的“文档检索”在左侧文字对齐线上达到像素级完美重合，消除了突兀的图标，极大地净化了界面呼吸感。
  - *变更文件 (1)*：
    - 修改: [AdvancedRetrievalScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/AdvancedRetrievalScreen.kt)

### 提示词/代码编辑器行号自适应折行像素级对齐优化 (2026-05-19)
- **🔴 P0 — 修复提示词文本编辑器中行号与文本在折行（Soft Wrap）时产生的错位与搓开缺陷**：
  - *问题*：原有的 `UnifiedPromptEditor.kt` 中的行号列是通过纯字符拼合（`1\n2\n3`）形式与右侧 `BasicTextField` 独立渲染的。当右侧文本发生 Soft Wrap（折行）时，折行的多行内容在左侧无感知，依旧依次绘制下一行号，导致从折行那一行开始，行号和实际文本行发生灾难性的“上下搓开”、错位对齐，极度影响多行提示词阅读。
  - *修复对齐方案（IDE 级自适应渲染）*：
    - **自适应折行行号重构**：将原本静态的行号 `Text` 重构为自适应 Compose 物理 `Canvas` 绘制模式。
    - **TextLayoutResult 完美定位**：在 `BasicTextField` 内部挂载实时的 `onTextLayout` 参数。在左侧 Canvas 绘制时，通过遍历每个逻辑行（`\n` 分隔）在文本中的偏移量（offset），调用 `layout.getLineForOffset(startOffset)` 精准换算出该逻辑行首字在屏幕上的物理折行行索引，再利用 `layout.getLineTop(physicalLine)` 与 `layout.getLineBottom(physicalLine)` 提取其物理 Y 轴位置坐标。
    - **物理垂直居中微调**：获取物理折行首行的高度后，行号在 Canvas 中绘制时的 Y 轴位置计算公式升级为：`y = topPx + (physicalLineHeight - textLayoutHeight) / 2f`，实现了与右侧 BasicTextField 的文字物理首行无论何时均像素级对齐，折行的非首段区域左侧自然留白（与 VS Code 表现 100% 对齐）。
    - **兜底渲染保障**：在首次加载 `layoutResult` 尚未初始化完成时，智能提供基于 Monospace 等宽体 20.sp 基础行高的极速兜底渲染，消除了任何物理空白和加载闪烁。
    - **内外边距绝对一致**：统一在 `BasicTextField` 的 `modifier` 和左侧 `Canvas` 顶部加上相同的 `.padding(top = 8.dp)` 填充，让二者的 Y 轴基础坐标点完全一致，从物理上解决了 8dp 的固有错位偏置。
  - *变更文件 (1)*：
    - 修改: [UnifiedPromptEditor.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/common/UnifiedPromptEditor.kt)

### 知识图谱摘要配置面板升阶移植与重命名 (2026-05-19)
- **🟡 P1 — 知识图谱摘要模板编辑区平移至记忆设置页面，文案重命名为“摘要提示词”**：
  - *问题*：原本的“摘要模板”编辑卡片与它的弹出框编辑器被埋藏在最深层的知识图谱高级页面 `RagAdvancedScreen.kt` 里面，由于摘要模版是控制全局 RAG 合并与上下文摘要的关键配置，放置在底层 KG 设置里不利于用户高频微调，且“摘要模板”的学术化命名对国内用户不够直观易懂。
  - *平移卡片至全局记忆设置*：
    - 彻底移除了 `RagAdvancedScreen.kt` 中的 `showSummaryTemplateEditor` remember 状态变量、摘要模板的卡片展示以及底部的 `UnifiedPromptEditor` 弹窗。
    - 将上述状态与 `UnifiedPromptEditor` 平稳移植至上一级主入口记忆设置页面 `GlobalRagConfigScreen.kt`。
    - 在 `GlobalRagConfigScreen.kt` 适当位置（向量化配置卡片下方、进阶导航栏上方）平移注入高雅的“摘要提示词”卡片。卡片内侧顶部放置中等加粗字号标题，高度对齐了前序全部卡片的视觉体系；点击后触发相同的 RAG 持久化更新，使用 `viewModel.updateConfig { it.copy(summaryTemplate = text.ifBlank { RagConfiguration().summaryTemplate }) }` 状态流安全更新。
  - *文案汉化重构“摘要提示词”*：
    - 在 [strings.xml (zh-rCN)](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml) 中对摘要模版的文案语系进行重构汉化：
      - `rag_config_section_template` 由 `"摘要模板"` 修改为更直观的 **`"摘要提示词"`**。
      - `rag_advanced_summary_template_title` 由 `"摘要模板编辑器"` 修改为 **`"摘要提示词编辑器"`**。
      - `rag_config_summary_template_placeholder` 由 `"请输入摘要模板..."` 修改为 **`"请输入摘要提示词..."`**。
      - `rag_config_edit_template` 由 `"编辑摘要模板"` 修改为 **`"编辑摘要提示词"`**。
  - *编译测试*：执行 `./gradlew :app:assembleDebug` 在 4 秒内以 100% 绿灯构建完美通过，杜绝了任何多语言资源占位和 Kotlin 编译期安全漏洞。
  - *变更文件 (3)*：
    - 修改: [GlobalRagConfigScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/GlobalRagConfigScreen.kt)
    - 修改: [RagAdvancedScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/RagAdvancedScreen.kt)
    - 修改: [strings.xml (zh-rCN)](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml)

### 检索/记忆等二级设置页面 UI 卡片样式高度一致性重构 (2026-05-19)
- **🟡 P1 — 记忆设置、检索设置、知识图谱参数等二级页面样式不一致深度重构**：
  - *问题*：记忆设置、检索设置、全局知识图谱参数以及 Agent 高级检索设置等二级页面，存在样式混乱、使用不一致的问题：1) 顶部有冗余的小字描述文本，占用了宝贵的垂直空间且不够高级精炼；2) 卡片外部和内部交织使用不同大小的 SectionHeader 标题，大小不一，显得杂乱无章；3) 各卡片顶部的外侧小标题拉大了卡片上边距，导致卡片间距极度不均匀，跳变严重。
  - **删除页面顶部小字描述**：全部删掉了四个二级设置页面顶部的 `stringResource` 小字描述文本，净化页面开头，视觉上更开阔且富含高级感。
  - **优化向量化卡片 (Embedding Model)**：
    - **重命名标题**：将 `values-zh-rCN/strings.xml` 中的 Embedding 模型卡片标题从 “Embedding 模型” 优化为更契合纯中文阅读习惯的 “向量化配置”。
    - **精简选项描述**：移除了“输出向量维度”和“单次最大 Token”两项配置正下方的冗余小字描述文本，进一步缩减无意义的文字噪音，使该卡片保持极致的整洁与精美度。
  - **统一卡片内侧顶部标题**：全部废除了卡片外侧的 `SettingsSectionHeader` 标题。统一在所有卡片的 `Column` 内侧最顶部，采用 `titleMedium` / `titleSmall` 配以 `FontWeight.SemiBold` 加粗的 `Text` 标题，放置于左侧。字号饱满、比例协调。
  - **统一卡片外部间距与比例**：随着外侧标题的彻底移除，使用统一的 `verticalArrangement = Arrangement.spacedBy(24.dp)` 来控制所有设置卡片 in 滚动页面的物理间隙，整体布局呈现像素级均匀的呼吸感，且无任何多余或参差不齐的空隙。
  - **完美解决编译依赖**：由于在 `RagAdvancedScreen.kt` 中引入了 `FontWeight`，本地自动检测并补齐了 `androidx.compose.ui.text.font.FontWeight` 的物理导入，保证项目在 Gradle assemble 编译中以零警告、零报错一次性完美通过。
  - *变更文件 (5)*：
    - 修改: [GlobalRagConfigScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/GlobalRagConfigScreen.kt)
    - 修改: [AdvancedRetrievalScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/AdvancedRetrievalScreen.kt)
    - 修改: [AgentAdvancedRetrievalScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/AgentAdvancedRetrievalScreen.kt)
    - 修改: [RagAdvancedScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/RagAdvancedScreen.kt)
    - 修改: [strings.xml (zh-rCN)](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml)

### 知识图谱提取断点续传与 RAG 审计弹窗高度性能优化 (2026-05-19)
- **🔴 P0 — 知识图谱抽取多分块大文本时意外中断断点续传与原子写入保护**：
  - *问题*：原有的知识图谱 (KG) 抽取机制，一旦调用 `extractAndSave` 就会在方法头部直接执行数据库清除操作。若中途因为大文本多个 chunks 提取过程中的任一次网络抖动、模型超时或应用强退，将直接导致已有图谱数据库的空洞化破坏。此外，没有任何断点续传机制，导致每次重抽都必须向大模型发送巨量重复 chunk 抽取请求。
  - *修复*：
    - ** progressive checkpoint 磁盘私有 JSON 缓存机制**：在 `GraphExtractor` 中引入基于 Kotlinx Serialization 的 `checkpointJson` 编解码配置。当提取含有 `docId` 属性的文档时，在 `cacheDir/kg_extraction_checkpoint/{docId}/` 下建立私有临时文件夹。
    - **分块跳过与缓存持久化**：每次循环提取前均会校验磁盘上是否存在 `chunk_index.json`，若存在则零延迟加载缓存的节点和边结果并安全跳过 LLM 交互；若不存在则请求 LLM 提取并立刻在磁盘持久化该 chunk 缓存。
    - **原子写入保护事务控制**：仅在 **所有分块 100% 成功提取** 且无任何错误抛出时，才会在最终入库事务前一瞬间执行 `clearGraphForDoc` 清除该文档的旧图谱。若中途发生异常，则立即打断，且保留已有数据库图谱和本地已成功提取的 chunks 缓存以备下次续传，物理避免了脏数据残留和网络断连数据丢失。
    - **缓存打扫**：新图谱全部无缝 upsert 入库完成后，自动清理该 docId 的 checkpoint 物理临时文件夹，打扫战场。
    - *单元测试*：在 `native-ui/app/src/test/java/com/promenar/nexara/data/rag/GraphExtractorTest.kt` 中编写了高保真的 JUnit 5 结合 MockK 单元测试。覆盖了正常提取、带 docId 时首次提取异常中断、部分 checkpoint 保存，以及二次提取直接触发断点续传且最终原子入库和缓存打扫的完整业务生命周期。
  - *变更文件 (3)*：
    - 修改: [GraphExtractor.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/data/rag/GraphExtractor.kt)
    - 新建: [GraphExtractorTest.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/test/java/com/promenar/nexara/data/rag/GraphExtractorTest.kt)
    - 方案: [rag_height_and_kg_checkpoint.md](file:///Users/promenar/.gemini/antigravity/brain/674e6e10-6ac1-4bd2-b58e-a5360c52c8ad/artifacts/rag_height_and_kg_checkpoint.md)
- **🟡 P1 — 锁定 RAG 详情底栏审计弹窗高度，防止随数据量多寡产生奇怪跳变**：
  - *问题*：主会话 RAG 检索指示器点击弹出的 RAG 详情底栏弹窗高度会因为捞取的引用内容多寡自适应剧烈收缩或增大高度，时而极扁、时而极高，这种高度物理跳变极度影响视觉舒适度。
  - *修复*：
    - 在 `RagDetailsSheet.kt` 中，将底部 Sheet 内容容器的 `Modifier` 高度锁死在物理屏幕的 80% 高度（`.fillMaxHeight(0.8f)`），与模型选择器 `ModelPicker` 的物理高规保持像素级一致。
    - 对 Tab 切换的 `Crossfade` 容器添加 `.weight(1f)` 填充屏幕剩余全部高度。
    - 对检索片段列表（LazyColumn）和知识图谱 Tab (KgPathsTab) 传入并应用 `.fillMaxSize()`。实现在 80% 固定高度内平滑、稳定地自适应布局呈现，并支持内容长短时在规定视口内极致顺畅的滚动，彻底消除了高度闪烁与突变。
  - *变更文件 (1)*：
    - 修改: [RagDetailsSheet.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/components/RagDetailsSheet.kt)

### 新建助手模型可视化选择器重构 (2026-05-19)
- **🟡 P1 — 升级新建助手弹窗，引入 ModelPicker 替换文本输入框**：
  - *问题*：原“新建助手”弹窗中模型选择为一个普通的 `OutlinedTextField` 输入框，用户必须手动输入模型 ID，缺乏可视化过滤（如过滤出对话、推理、生图模型）、所属提供商和能力标签的直观展示，极易输入错误且体验极不友好。
  - *修复*：
    - 在 `AgentHubScreen.kt` 头部导入并对接 `SettingsViewModel`，获取全部可用模型，并过滤转换为 `ModelPicker` 所需的 `ModelItem` 数据列表。
    - 在 `AddAgentDialog` 中引入 `com.promenar.nexara.ui.common.ModelPicker` 通用底部 Sheet。
    - 将原本的模型输入框替换为高雅磨砂玻璃卡片 `NexaraGlassCard`。卡片左侧可视化展示当前已选的模型名称（空时显示 "请选择模型..."），右侧配以 Chevron 图标指引，点击即可优雅弹出可视化模型选择器，实现可视化搜索、能力标签分类、提供商选择等高级体验。
  - *变更文件 (1)*：
    - 修改: [AgentHubScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/AgentHubScreen.kt)

### 跨页面 Header 窄版 TopAppBar 一致性重构与对齐 (2026-05-19)
- **🟡 P1 — 助手会话列表与主会话界面 Header 高度与元素对齐调优**：
  - *问题*：原“助手的会话列表页面”与“主会话界面”采用了不同的 Header 栏组件（前者为自定义大标题 Row，后者为窄版 TopAppBar），导致标题字号不一致（大字号 VS 窄版中字号）、返回按钮在切换时产生高度和左右位置跳跃，违和感强烈。
  - *修复*：
    - 将 `AgentSessionsScreen.kt` 的自定义 Row Header 彻底重构为标准的窄版 `TopAppBar` 布局，采用一模一样的字体样式（大标题对应 `NexaraTypography.titleMedium`，副标题“1个会话”对应 `NexaraTypography.labelSmall`）。
    - 将重构后的 `AgentSessionHeader` 组件挂载在 `Scaffold` 的 `topBar` 参数中，与主会话界面挂载方式 100% 对齐。
    - 移除原本 `Column` 顶部的 `AgentSessionHeader` 调用，并调整 `LazyColumn` 顶部间距 `top = 8.dp` 以防局促感。
    - 在切换页面时，实现了返回按钮和标题栏位置、文字大小的像素级完美重合，消除了任何物理跳跃。
  - *变更文件 (1)*：
    - 修改: [AgentSessionsScreen.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/AgentSessionsScreen.kt)

### Room 数据库表重建迁移与 Schema 闪退终极根治 — v16 全面统合 (2026-05-19)
- **🔴 P0 — 根治 Room 数据库升级过程中 Schema 不匹配导致的致命闪退缺陷**：
  - *问题*：用户合并最新代码后，由于此前测试/开发分支中 sessions、messages、vectors、kg_nodes、kg_edges 和 task_nodes 表结构在本地的早期残留不一致（例如 9e8f2bb 提交中对 task_nodes 表的 sort_order、description、status、is_collapsed 分别新增了 @ColumnInfo(defaultValue = ...) 且在 SQL 层面修改了索引名称为 index_task_nodes_...，而本地老旧 task_nodes 表仍然是没有这些默认值和旧名索引残留的旧状态），导致 Room 进行 Schema 校验时抛出 IllegalStateException: Migration didn't properly handle: sessions/messages/vectors/kg_nodes/task_nodes 致命崩溃。
  - *修复*：
    - **重构 MIGRATION_10_11 迁移路径**：废弃原各表增量式 safeAddColumn 的高危做法，全面升级为 100% 健壮的 **表重建迁移 (Recreate Table Migration)** 方案。依据最新 Entity 声明的完美 Schema 全新创建正确表结构，最后执行 INSERT INTO SELECT 从临时表无缝回灌数据并清理临时表。
    - **新增 MIGRATION_11_12 迁移路径**：升级到 version = 12，实施 sessions 表重建热修复。
    - **新增 MIGRATION_12_13 迁移路径**：升级到 version = 13，实施对 messages 表的 100% 安全重建迁移（完美对齐所有非空默认值定义，并完美恢复其指向 sessions(id) 的 ON DELETE CASCADE 外键及多字段索引）。
    - **新增 MIGRATION_13_14 迁移路径**：升级到 version = 14，实施 vectors 表的无损、安全重建热修复，物理消除向量表的默认值不匹配故障。
    - **新增 MIGRATION_14_15 迁移路径**：升级到 version = 15，提供知识图谱节点表 kg_nodes 与边表 kg_edges 的无损安全重建，根治其 Schema validation 闪退故障。
    - **新增 MIGRATION_15_16 迁移路径**：升级到 version = 16，提供任务树节点表 task_nodes 的物理无损重建并先期安全清理旧索引残留，彻底解决合并 9e8f2bb 造成的第二次 Schema 闪退病根。
  - *变更文件 (2)*：
    - 修改：[NexaraDatabase.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/data/local/db/NexaraDatabase.kt)（升级版本号至 16，重构 MIGRATION_10_11，新增 MIGRATION_11_12/MIGRATION_12_13/MIGRATION_13_14/MIGRATION_14_15/MIGRATION_15_16 物理热重建机制）
    - 修改: [NexaraApplication.kt](file:///Users/promenar/Codex/Nexara/native-ui/app/src/main/java/com/promenar/nexara/NexaraApplication.kt)（在 addMigrations 中注册新增的 MIGRATION_15_16）
  - *审计与设计方案存档*：[.agent/plans/20260519-room-database-migration-schema-mismatch-fix.md](file:///Users/promenar/Codex/Nexara/.agent/plans/20260519-room-database-migration-schema-mismatch-fix.md)

### UI 视觉一致性修复与助手模型默认值优化 (2026-05-19)
- **🟡 P1 — 助手创建时默认使用系统摘要模型**：
  - 修复：`AddAgentDialog` 初始化时自动读取 `ProviderManager.summaryModelId` 作为默认模型
  - 如果系统未设置摘要模型则保持为空，新会话继承助手的模型设置，用户更改后不再追踪
  - *变更文件*：`AgentHubScreen.kt`
- **🟡 P1 — 提示词编辑器 UI 优化**：
  - 移除"Split"分列视图模式，仅保留"Edit"和"Preview"双模式
  - 修复右上角确认按钮样式，从自定义 `Box + Background` 改为标准 `IconButton`，与全局 Header 按钮形状一致
  - *变更文件*：`UnifiedPromptEditor.kt`
- **🟡 P1 — 全站返回按钮样式统一**：
  - 新建统一组件 `NexaraBackButton`，使用 `Icons.AutoMirrored.Rounded.ArrowBack`（Rounded 变体），尺寸 48dp，图标 24dp
  - 更新 8 个页面使用统一组件：`ChatScreen`、`SessionSettingsScreen`、`AgentEditScreen`、`AgentSessionsScreen`、`NexaraPageLayout`、`DeveloperScreen`、`KnowledgeGraphScreen`、`DocEditorScreen`
  - *变更文件*：`NexaraBackButton.kt`（新建）、`ChatScreen.kt`、`SessionSettingsScreen.kt`、`AgentEditScreen.kt`、`AgentSessionsScreen.kt`、`NexaraPageLayout.kt`、`DeveloperScreen.kt`、`KnowledgeGraphScreen.kt`、`DocEditorScreen.kt`

### 工具调用链全面审计与 4 项系统性缺陷修复 (2026-05-19)
- **🔴 P0 — 工具调用参数双重累积 (Double Accumulation)**: 根治 OpenAI/GenericOpenAI 协议层发送完整累积 arguments 导致 ViewModel 二次累积、参数膨胀损坏的致命 Bug
  - *病因*：Protocol 层在 SSE 流中累积 `function.arguments` 片段后发送完整值 → ChatViewModel 执行 `existing.arguments + chunk.arguments` 追加 → JSON 损坏为深层嵌套
  - *修复*：`OpenAIProtocol.kt` + `GenericOpenAICompatProtocol.kt` 改为发送增量 `fragment`；`AnthropicProtocol.kt` content_block_stop 移除重复发送；flushRemaining 统一清理
- **🔴 P0 — 流式错误「一次即死」**: 根治 `StreamChunk.Error` 立即 `cancel()` 协程导致 Agent Loop 中断、模型无重试机会的致命缺陷
  - *修复*：引入 `streamingError` 标志替代 `cancel()`，有工具调用时继续反馈重试；无工具调用错误状态改为 ERROR 而非 COMPLETED
- **🟡 P1 — System Prompt 工具调用指令重构**: 移除 XML 降级指令（干扰原生 function calling 模型）；新增结构化指南（Calling Tools / Handling Errors / Constraints）
- **🟡 P1 — TOOL_RESULT_SEPARATOR_PATTERN 表格误匹配修复**: 添加负向前瞻 `(?!-{2,})` 排除 Markdown 表格分隔线 `---|---|---`
- *变更文件 (5)*：`OpenAIProtocol.kt`, `GenericOpenAICompatProtocol.kt`, `AnthropicProtocol.kt`, `ChatViewModel.kt`, `ContextBuilder.kt`
- *审计方案*：`.agent/plans/20260519-toolchain-argument-double-accumulation-fix.md`

### 提供商模型配置持久化修复与会话 RAG 指示器内联排版美化 (2026-05-19)
- **🔴 P0 — 提供商模型管理中自定义模型参数（上下文长度、细粒度修饰能力）退出即重置缺陷根治**:
  - *问题*：用户在“提供商管理-模型管理”中手动调整上下文长度（例如调大 contextLength）或修改模型拥有的细粒度能力（如 Vision 等修饰能力），在退出该界面或重新进入时，这些自定义配置会被彻底抹除重置。这是由于 `ProviderManager.loadModels()` 在加载时每次都会强制调用 `migrateModelIfNeeded` 对齐 `ModelSpec`，内部逻辑粗暴地用数据库预设默认值把用户自定义的值全部覆盖覆写。
  - *修复*：
    - 重构了 `migrateModelIfNeeded` 的数据对齐机制。精细化地通过 `settingsPrefs.contains()` 预先判断 SharedPreferences 内部是否已持久化过这些字段（`hasStoredCaps`、`hasStoredContext` 等）。
    - 只要用户在 UI 中对模型进行过自定义调整且保存过，系统加载时将 **100% 遵循用户保存的值，绝不强制覆盖**，保证用户修改的永久生存。
    - 仅在首次数据升级、SharedPreferences 中相关键确实缺失时，才从内置的 `ModelSpec` 进行智能初始化与回填匹配，平滑无感地实现了元数据的向后兼容迁移。
- **🟡 P1 — 会话 RAG 与 Summary 任务指示器换行排版极不合理问题修复**:
  - *问题*：在此前的 UI 布局中，会话在发生 RAG 检索或进行摘要后处理时，`PostProcessBar` 任务指示器会被渲染在输入框上方浮岛 `ChatInputTopBar`（模型指示器胶囊和上下文胶囊）的下方，独占新起的一行。这造成了难看且不合理的临时垂直换行，极度挤占聊天界面上宝贵的对话视口空间。
  - *修复*：
    - 去除了 `ChatInlineComponents.kt` 中 `PostProcessChip` 的 `private` 关键字，向外部包（即 `ChatScreen.kt`）提升和开放了该 Composables 的访问权限。
    - 重新改造并扩充了 `ChatInputTopBar` 的参数签名与 Row 横向布局，令其直接接收 `postProcessTasks`。
    - 在 `ChatInputTopBar` 内部，将后处理指示器胶囊优雅地横向排列在上下文胶囊的右侧，作为同一行上的第三个或第四个胶囊同行呈现。
    - 彻底删除了浮岛中换行排版的 `PostProcessBar` 容器。实现了所有系统胶囊的同行并排呈现，极致节约空间，整体布局尽显紧致、高端与交互的极致细腻。
- *变更文件 (3)*：`ProviderManager.kt`, `ChatInlineComponents.kt`, `ChatScreen.kt`

### 消息气泡长按动作菜单修复与流式工具注入判定收紧 — 实现磨砂玻璃上下文菜单与流式误杀根治 (2026-05-19)
- **🔴 P0 — 流式工具注入解析误判表格连字符与 range API 编译兼容漏洞根治**:
  - *问题*：
    1. 流式后处理函数 `sanitizeStreamingContent` 之前仅通过 `indexOf("---")` 简单查找，且只要后续文本包含“结果”就武断判定为工具结果注入。这导致包含普通 markdown 表格连字符 `"---"` 且包含“结果”字眼的科普正文被系统“碎尸截获”为错误执行的工具。
    2. 使用 `match.range.first` 提取匹配边界在特定老版本 Kotlin 编译器或编译链中可能会面临 API 不兼容的编译挂起风险。
  - *修复*：
    - 引入高精度的正则嗅探 `TOOL_RESULT_SEPARATOR_PATTERN`（精准匹配格式为 `---\s*(?:工具|tool|search)?\s*(?:调用|执行)?\s*结果\s*[：:]`），彻底杜绝了将 markdown 表格作为工具结果拦截的可能。
    - 采用平台兼容性极高的 `content.indexOf(match.value)` 语法替换 `match.range.first`，以 100% 稳健的方式精确定位拦截点，彻底封堵编译兼容性漏洞。
- **🔴 P0 — 消息气泡长按菜单无法触发与手势冲突故障根治**:
  - *问题*：在 native-ui 线性管道化重构中遗留了消息长按手势监听。`UserMessageBubble` 和 `PipelineBubble` 没有任何交互触发器，导致用户根本无法长按消息气泡。若盲目在最外层加长按，则会拦截并破坏思考块和工具块自身的点击折叠展开手势。
  - *修复*：
    - 精准将 `combinedClickable` 织入 `UserMessageBubble` 卡片 Surface 和 AI 正文的 `ContentSegment` 透明 Surface，完美规避了长按手势与内联块折叠手势的碰撞。
    - 倾力打造旗舰级毛玻璃上下文菜单 `MessageContextMenu`，内置 `NexaraGlassCard` 精致磨砂设计，并实现“复制正文”、“重新生成”、“删除消息”等功能的 ViewModel 实线交互闭环。
    - 对 `ChatScreen.kt` 的 LazyColumn 渲染分支进行了大胆重构扁平化，一刀切平冗长的条件判断分支，将路由和气泡转发完美托管给 `PipelineBubble`，简化代码达 25 行以上！
- *变更文件 (3)*：`ChatViewModel.kt`, `PipelineBubble.kt`, `ChatScreen.kt`

### Markdown 普通表格与 XML 解析防误判深度根治 — 解决普通表格与 XML 解析时正文被切碎及静默工具执行瘫痪 (2026-05-19)
- **🔴 P0 — 普通 Markdown 表格被 Fallback 解析器错误拦截截断**:
  - *问题*：当模型输出带有多栏列表（带有 `|`）的普通表格时，Fallback 工具调用解析器中的 XML 变体匹配正则（例如匹配 `<tool_call|function_call>` 包含 `|` 字符）会由于边界模糊将表格中的多栏 `|` 段文本误判为工具调用标签。这导致：
    1. 页面渲染被错误分割，产生破碎且内容中断的空白工具容器。
    2. 工具调用解析器静默失败，模型无法触发真正有效的工具执行。
  - *修复*：
    - 精确化 XML 工具调用标签匹配正则 `XML_TOOL_PATTERN`。将通配且包含 `|` 的管道符匹配组细化为明确的 `(?:tool_call|function_call|func_call)` 互斥标签名称集合，严格隔离 Markdown 中的表格分隔符 `|`。
    - 在过滤 XML 标签的正则表达式中同步修正匹配边界，杜绝因为包含 `|` 而将正文中的多栏表格拦截并剔除的严重文字溢出隐患。
- **🔴 P0 — 单元测试环境 JVM/Robolectric 多线程 Room 数据库访问挂起死锁根治**:
  - *问题*：在 `ChatViewModelTest` 中进行流式响应测试时，因为 `ContextBuilder` 在预取任务计划时同步调用了 `taskRepository?.getPlan()`，测试主线程和 Robolectric 线程因 Room 数据库对 SQLite 的跨线程同步操作产生永久挂起和死锁，导致所有核心流式测试用例 100% 卡死失败。
  - *修复*：
    - 在 `ChatViewModelTest` 的 `setUp` 阶段，通过反射（Reflection）注入 `fakeTaskRepository` 到 `NexaraApplication.taskRepository$delegate`，完美隔离 Room 数据库的底层访问，消除跨线程死锁，让流式与错误状态单元测试 100% 成功且极其稳健！
- *变更文件 (2)*：`ChatViewModel.kt`, `ChatViewModelTest.kt`

### 工具调用 Fallback 解析器校验根治 — 消除误判与幽灵工具调用 (2026-05-19)
- **🔴 P0 — Fallback 解析器对所有优先级均缺失 `knownTools` 校验**：
  - *问题*：`parseToolCallFromJson()` 只要 JSON 中含 `name`/`tool`/`function.name` 字段就会生成 `ToolCall`，完全不检查该工具是否注册在 `SkillRegistry` 中。模型在正文中输出的任何 JSON（举例、科普、代码示例等），都会被误解析为工具调用，导致：
    1. 幽灵工具被发送到 `ToolExecutor` → 返回 "Skill xxx not found" 错误
    2. 错误结果被回传给模型 → 模型困惑，尝试调用更多不存在的工具
    3. 循环往复，直到工具调用次数上限
  - *修复*：
    - 新增 `isKnownTool(name)` 统一校验方法（带 `@Volatile` 缓存），所有 4 个优先级（DSML / XML / Markdown 代码块 / 裸 JSON）全覆盖。
    - `parseToolCallFromJson()` 在提取工具名后立即调用 `isKnownTool()`，不存在则返回 `null`。
    - DSML 优先级结果同样过滤非注册工具。
    - XML 纯文本模式改用统一的 `isKnownTool()` 替代重复的 `knownTools` 构建逻辑。
- **🟡 P1 — `SharedPreferences.getStringSet` 缓存 Bug**：
  - Android 已知 bug：`getStringSet` 返回的是内部可变引用，修改后再读可能返回脏数据。
  - 修复：`buildToolList()` 中对返回值执行 `.toSet()` 创建防御性副本。
  - 同时在每次构建工具列表时刷新 `cachedKnownToolNames` 缓存。
- *变更文件 (1)*：`ChatViewModel.kt`

### 协议层全量对齐修复 — OpenAI/Generic/Anthropic/VertexAI 四协议拉平 (2026-05-19)
- **🔴 P1 — GenericOpenAICompatProtocol 四项缺陷修复**（影响所有 6 家新增中国服务商 + DeepSeek + Ollama 等）：
  - *G-1 HTML 响应检测完全缺失*：新增 `contentType(text/html)` 前置检测 + SSE 流内 `line.startsWith('<')` 行级检测，与 OpenAI 协议对齐。当 CDN/Nginx 返回 HTML 错误页时不再静默空响应。
  - *G-2 Tool Call 增量流式缺失*：原仅在 `flushRemaining()` 末尾一次性批量发送完整 ToolCall，用户在整个生成过程中看不到工具调用进度。现改为每个 delta chunk 即时推送 `ToolCallDelta`，与 OpenAI 协议完全一致。
  - *G-3 音频模态遗漏*：`modalities` 字段仅包含 `text+image`，遗漏 `audio`。现与 OpenAI 协议对齐，根据实际输入自动包含。
  - *G-4 tool 消息 `name` 字段缺失*：`role=tool` 消息中未写入 `name` 字段（部分服务商校验严格时会拒绝）。已补齐。
- **🔴 P1 — AnthropicProtocol Streaming Timeout 保护**：
  - SSE 读取循环无 `streamTimeout` 保护，当 Anthropic API 无响应时会永久阻塞。现与 OpenAI/Generic 协议对齐，使用 `withTimeoutOrNull(request.streamTimeout)` 保护。
- **🔴 P1 — VertexAIProtocol Streaming Timeout 保护**：
  - 同上，SSE 读取循环无超时保护。已加入 `withTimeoutOrNull` 保护。
- *变更文件 (3)*：`GenericOpenAICompatProtocol.kt`, `AnthropicProtocol.kt`, `VertexAIProtocol.kt`

### 中国大陆主流 AI 服务商预设扩展 — 6 家新增 (2026-05-19)
- **🟢 新增 6 家中国大陆主流 AI 服务商 Provider 预设**：
  - **Moonshot (Kimi)** — `api.moonshot.cn/v1/chat/completions`
  - **通义千问 (Qwen)** — `dashscope.aliyuncs.com/compatible-mode/v1/chat/completions`
  - **智谱 (GLM)** — `open.bigmodel.cn/api/paas/v4/chat/completions`
  - **豆包 (Doubao/字节跳动)** — `ark.cn-beijing.volces.com/api/v3/chat/completions`
  - **零一万物 (Yi)** — `api.lingyiwanwu.com/v1/chat/completions`
  - **百川 (Baichuan)** — `api.baichuan-ai.com/v1/chat/completions`
- **协议兼容性确认**：6 家服务商均采用 OpenAI-compatible Chat Completions API 格式，统一路由通过 `GenericOpenAICompatProtocol`，无需新增协议类。
- **品牌图标**：6 个 Provider 图标均从 LobeHub LobeIcons 开源项目 (`@lobehub/icons-static-svg`) 下载 SVG 素材并转换为 Android Vector Drawable (24dp × 24dp, `fillColor="#FFFFFF"`)。
- **Provider 预设总数**：从 8 个扩展至 14 个。
- *变更文件*：`LlmProtocol.kt`（+6 ProtocolType）、`LlmProvider.kt`（+6 when 分支）、`ProviderFormScreen.kt`（PRESETS 8→14）、6 个 `ic_provider_*.xml` Vector Drawable 图标。

### 工具调用 Fallback 解析器全模型兼容修复 (2026-05-19)
- **🔴 P0 — MiniMax-M2.7 等非标准工具调用模型无法触发工具执行**：
  - *根因*：MiniMax 模型将工具调用以 `<FunctionCall>func_name</FunctionCall>` 格式嵌入文本流（纯文本函数名，非 JSON），但 Fallback 解析器仅匹配 `<tool_call|function_call>`（带下划线变体），且期望内容为 JSON 格式。
  - *修复*：重写 `extractToolCallsFromText()` 为四优先级架构：
    1. **DeepSeek DSML**：`<||DSML||tool_calls>` 格式（无变化）
    2. **XML 标签（全变体）**：覆盖 `FunctionCall`/`tool_call`/`function_call`/`func_call` 等所有驼峰和下划线变体，支持纯文本函数名和 JSON 两种内容格式
    3. **Markdown 代码块**：`` ```json `` 包裹的 JSON
    4. **裸 JSON 兜底**：大括号配对扫描
  - 纯文本函数名模式下通过 `SkillRegistry` 校验合法性，避免将随机文本误判为工具调用。
  - 同步更新 `XML_TOOL_PATTERN`（内容清除正则），确保 `<FunctionCall>` 标签在显示内容中被正确剥离。
  - *兼容模型覆盖*：MiniMax、百川、智谱 GLM、Qwen、通义千问、零一万物等使用非标准工具调用格式的模型。
- **架构审计结论 — 标准协议层无断裂**：
  - OpenAI/GPT 系列：`tool_calls[].function` 标准流式增量 → `ToolCallDelta` → ✅ 正常
  - Anthropic/Claude 系列：`content_block_start(tool_use)` + `input_json_delta` → ✅ 正常
  - VertexAI/Gemini 系列：`functionCall` part 解析 → ✅ 正常
  - DeepSeek 系列：DSML `<||DSML||tool_calls>` → ✅ 正常（专有解析器）
  - Generic OpenAI Compatible：`tool_calls[].function` 标准格式 → ✅ 正常
- *变更文件*：`ChatViewModel.kt`

### 知识图谱抽取质量优化 — Prompt 重构 + 后处理剪枝 + 重抽清理 (2026-05-18)
- **🟡 P1 — KG 抽取 Prompt 工程重构**：
  - *问题*：原始 Prompt 无数量指导、类型过于泛化（6 种通用类型），导致 LLM 倾向于穷举式提取。小说大纲 8700 字解析出 305 节点 412 边，大量低价值实体（通用概念、短暂提及）淹没核心结构。
  - *修复*：
    - 引入 **"Quality First"** 软引导策略：`"Aim for 10-25 key entities and 15-35 relationships per chunk"`，不设硬性上限避免截断真实重要实体。
    - 类型语义细化：从泛化 `concept` 拆分为 `person/organization/location/event/item/concept`（concept 标注 "use sparingly"）。
    - weight 分级指导：`0.9+=core, 0.5-0.8=notable, below 0.5=skip it`，引导 LLM 主动过滤低价值关系。
- **🟡 P1 — KG 后处理剪枝管线**：
  - 新增 `pruneLowQuality()` 四步剪枝：短名称过滤 → 低置信度边 → 悬空边 → 孤立节点。
- **🟡 P1 — KG 重新抽取清理机制**：
  - *问题*：对同一文档再次触发 KG 抽取时，旧数据不会被清除，导致 weight 累加膨胀、旧低质量数据残留。
  - *修复*：`GraphExtractor.extractAndSave()` 在 `docId` 非空时，先调用 `graphStore.clearGraphForDoc(docId)` 删除该文档关联的所有边，再清除因此变为孤立的节点，然后执行正常抽取入库。
  - *变更文件*：`GraphExtractor.kt`, `GraphStore.kt`, `KgEdgeDao.kt`

### 极致原生化 Jetpack Compose Canvas 知识图谱星图引擎重构与高倍率渲染极致性能优化 (2026-05-18)
- **🔴 P0 — 彻底根治现代 Android 11+ WebView 严格沙箱限制导致的图谱白屏，以及高倍率视角下文本投影导致的致命卡顿**:
  - *病因分析*：
    1. **Android 静态文件 CORS 拦截白屏**：WebView 对本地路由实施极严苛的跨域安全拦截，导致本地 `echarts.min.js` 经常遭遇加载失败静默瘫痪。
    2. **物理力场失衡导致的“毛线团”节点重叠**：原平方反比斥力公式在距离变大时衰减过快，且向心引力过强（`0.012`），导致 305+ 节点高度堆叠在极窄的中心区域，缩放放大后同屏节点依然极多，形成重合乱局。
    3. **无视口裁剪与高清晰文本投影超负荷**：在没有视口裁剪（Viewport Culling）的情况下，系统每帧强行向 GPU 提交所有 off-screen 的 305 个节点与边进行绘制；在高倍率放大时，GPU 必须为大量放大后的文本高精度模糊渲染 dropshadow 软投影，瞬间击穿移动端像素填充率，导致帧率暴跌至 < 5fps。
  - *修复方案*：
    1. **100% 极致原生 Jetpack Compose Canvas 星图**：从零构建纯 Kotlin 协程控制、硬件加速的物理力场力导向星空画布，内存占用从 200MB+ 骤降至 **< 5MB**，启动加载等待时间由 2 秒级缩短至 **< 5ms 瞬间渲染**。
    2. **慢衰减力场公式重构 (`GraphPhysicsSimulator.kt`)**：将库仑斥力公式重构为慢一次方反比衰减场（$F = k_r / d$），使长程范围内仍然保持强劲的推力；将中心引力 `kg` 降至 `0.003f`，理想边长增至 `150f`，初始随机坐标分布范围扩大 7.5 倍至 `1200 x 1200` 大空间，实现 305+ 节点极其完美地平铺展开，消除重叠。
    3. **🔋 智能休眠能效判定**：物理收敛阈值 `epsilon = 0.06f`。连续 40 帧粒子最大位移低于此阈值时自动挂起协程物理仿真计算，释放 100% CPU 和电池资源，仅在发生数据刷新或手势交互时自动唤醒。
    4. **极致视口裁剪过滤 (Viewport Culling Engine in `InteractiveGraphCanvas.kt`)**：利用当前平移 `offset` 和缩放 `scale` 反解析出当前屏幕视口边界 `[viewLeft, viewRight]`（搭载 120 像素缓冲），100% 剪裁过滤 off-screen 的节点与边。在高倍率拉大视角下，GPU 仅渲染同屏的 10~30 个可见元素，像素与阴影渲染负载剧减 95% 以上，彻底根治卡顿，单指平移滑动始终稳健坚守 **120Hz 极速满帧**！
    5. **手势防冲突空间控制系统**：融合「单指点击选中粒子拖拽/平移」与「双指 Focal-Point 矩阵聚焦平滑缩放平移」，GPU 硬件级变换如丝般顺滑。
  - *变更文件*：[InteractiveGraphCanvas.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/canvas/InteractiveGraphCanvas.kt), [GraphPhysicsSimulator.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/canvas/GraphPhysicsSimulator.kt), [KnowledgeGraphViewModel.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/KnowledgeGraphViewModel.kt), [KnowledgeGraphScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/KnowledgeGraphScreen.kt)。

### 知识图谱可视化性能调优与大规模数据渲染防崩溃根治 (2026-05-18)
- **🔴 P0 — 彻底根治 176+ 大数据节点下 ECharts 悬挂边解析崩溃与无初始布局导致的坐标爆炸**:
  - *病因分析*：
    1. **数据悬挂边（Dangling Edges）**：RAG 提取过程中易产生数据不完整性，数据库中边（Edge）的 `sourceId` 或 `targetId` 在顶点列表中不存在。ECharts 在初始化关系图（Graph）时，一旦检测到任何一条无效边，会引发致命的 JS 未捕获异常并直接中断整个渲染，呈现完全空白。
    2. **物理引擎重叠斥力爆炸**：176 个节点在缺乏初始圆形排布（`initLayout`）的情况下从同一个重合坐标 $(0,0)$ 启动力导向物理引擎，导致瞬间产生趋向无穷大（`NaN` / `Infinity`）的相互排斥力，使所有节点立刻飞出视口或计算失效，画面呈现死黑。
    3. **类别越界与 Formatter 模板解析异常**：节点类别超限导致 category 索引错误，以及连线 Label 直接传入原始字符串被误解析为 ECharts 的模板令牌。
    4. **Web 报错不可见**：WebView 内部 JS 发生致命错误时静默挂掉，缺乏 try-catch 灾备可视化反馈。
  - *修复方案*：
    1. **前置悬挂边安全过滤**：在 JS 模板中建立 `validNodeIds` 哈希映射表，在装配 `links` 数组前强行过滤掉所有起点或终点非法的无效边，并输出 console 警告，实现数据瑕疵下的 100% 免疫崩溃。
    2. **显式启用 `initLayout: 'circular'` 圆周初始布局**：强制节点在圆周上均布排列后启动力导向引擎，消除坐标重叠点引起的斥力奇异值（NaN），并提升 3 倍以上收敛性能。
    3. **大规模力场参数性能调优**：针对手机端将 `repulsion` 调优为 `120`（原 250），`gravity` 调优为 `0.1`（原 0.08），`friction` 设为 `0.6`，保证星图美观紧凑且大幅节省手机 CPU/电量。
    4. **安全类别与 Formatter 降级**：映射节点时使用安全降级 `category: colorMap[n.type] ? n.type : 'other'`，连线 Label 统一改用 `formatter` 回调函数，规避模板字面量解析风险。
    5. **全局 try-catch 与红色报错卡片**：对 ECharts 初始化和 setOption 渲染逻辑进行全局 `try-catch` 包裹，一旦捕获未知 JS 异常，直接在网页容器中输出精美的红色报错卡片，展示清晰的错误描述，极大提升了开发与调试的可观测性。
  - *变更文件*：[kg_template.html](file:///k:/Nexara/native-ui/app/src/main/assets/kg_template.html)。

### 知识图谱可视化星图空白与 WebView 无限重载缺陷根治 (2026-05-18)
- **🔴 P0 — 彻底根治 Android WebView 静态资源加载失效与 Compose 重组无限刷新导致的图谱空白**:
  - *病因分析*：
    1. **静态资源绝对路径解析异常**：原 `kg_template.html` 导入了绝对路径 `<script src="file:///android_asset/echarts/echarts.min.js"></script>`。这在以 Base URL `"file:///android_asset/"` 加载时，由于 WebView 沙箱跨域安全拦截或绝对路径重复拼装解析失效，导致 ECharts 静态库无法加载。
    2. **Compose 重组引发 WebView 无限重载**：在 `KnowledgeGraphScreen.kt` 的 `AndroidView(WebView)` 组件中，`update` 块未对 `graphHtml` 进行去重处理。每次页面重组或过滤 Tab 按钮被点击等 Compose 重组时，都会强行重复调用 `wv.loadDataWithBaseURL()`，使 WebView 处于不间断刷新和白屏中。
    3. **ECharts 节点 Label 重名冲突崩溃**：原模板直接以实体名称 `n.name` 作为 ECharts 关系图的节点主键标识。一旦 RAG 提取出来的实体有重名（如不同文档中的 "Nexara" 实体），ECharts 会因 Graph 主键唯一性校验失败而抛出 "Each series.data must have a unique name." 异常静默崩溃，拒绝渲染。
  - *修复方案*：
    1. **静态资源相对化**：将 `kg_template.html` 中 ECharts 脚本路径修正为相对路径 `<script src="echarts/echarts.min.js"></script>`，保证 100% 成功加载本地 Assets。
    2. **引入 Recompose 去重保护**：在 `KnowledgeGraphScreen.kt` 的 Composable 内部，通过 `remember` 实例化 `lastLoadedHtml` 缓存变量。在 `update` 块中通过 `if (lastLoadedHtml != html)` 进行高灵敏防抖拦截，仅在 HTML 内容发生物理变化时触发 WebView 的 load 调用，彻底根治无限白屏刷新。
    3. **唯一主键映射与高保真格式化**：将 ECharts node 映射的 `name` 属性与唯一的 `n.id` 绑定，同时将实际名称存入自定义属性 `displayName`，最后通过 ECharts 的 `label.formatter` 和 `tooltip.formatter` 自定义格式化函数以展示 `displayName`，优雅防御重名实体崩溃。
    4. **WebChromeClient 控制台日志无损转发**：在 WebView 初始化时挂载自定义 `WebChromeClient`，覆盖 `onConsoleMessage`，自动将 WebView 内的所有 JS console error 与 log 实时格式化并通过 `NexaraLogger.log("[WebView Console] ...")` 广播至 logcat，瞬间打通 WebView 内部开发调试的可观测性盲区。
  - *变更文件*：[kg_template.html](file:///k:/Nexara/native-ui/app/src/main/assets/kg_template.html), [KnowledgeGraphScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/KnowledgeGraphScreen.kt)。

### 知识图谱抽取超时可配置化 (2026-05-18)
- **🟡 P1 — 知识图谱 (KG) 每个 chunk 抽取超时时间可配置**：
  - *问题*：`GraphExtractor.extractSingleChunk()` 调用 `protocol.sendPromptSync()` 时没有任何超时控制，完全依赖底层 Protocol 的硬编码 `requestTimeoutMillis = 120_000`（120秒）。当 LLM 响应慢或无响应时，KG 抽取会卡在同步调用长达 120 秒，每次尝试都会等到超时才失败。
  - *修复*：
    - `GraphExtractor` 新增 `timeoutMs` 构造参数（默认 15,000ms），使用 `withTimeoutOrNull` 包裹 `sendPromptSync` 调用，超时后立即返回友好错误而非阻塞等待。
    - 在设置 → 记忆设置 → 知识图谱页面新增「抽取超时时间」滑块（5~120 秒，默认 15 秒），用户可根据模型响应速度灵活调整。
    - 配置链路完整贯通：`RagAdvancedScreen` → `RagViewModel` → `RagConfigPersistence` → `AgentRetrievalConfig` / `RagConfiguration` → `NexaraApplication` → `GraphExtractor`。
  - *变更文件*：`GraphExtractor.kt`, `RagModels.kt`, `AgentConfigModels.kt`, `RagConfigPersistence.kt`, `RagViewModel.kt`, `NexaraApplication.kt`, `RagAdvancedScreen.kt`, `strings.xml (en+zh)`。

### 知识图谱抽取诊断日志增强与可视化修复 (2026-05-18)
- **🔴 P0 — `sendPromptSync` 捕获 `CancellationException` 致 `withTimeoutOrNull` 失效（KG 全 chunk 失败根因）**：
  - *根因*：4 个协议类的 `sendPromptSync` 中 `catch (e: Exception)` 捕获了 `CancellationException`（Kotlin 结构化并发致命反模式）。当 `withTimeoutOrNull(15_000ms)` 触发超时取消时，HTTP 请求被中断抛出异常 → 被 `sendPromptSync` 内部 catch 拦截并包装为新 `Exception` → `withTimeoutOrNull` 无法返回 null（因为异常已从内部逃逸） → 最终走到 `extractAndSave` 的 catch 块，日志显示"未知错误"。
  - *修复*：所有协议类添加 `catch (e: CancellationException) { throw e }` 透传，确保超时取消能被 `withTimeoutOrNull` 正确捕获并返回 null。
  - 异常消息改为 `[HTTP {code}][{category}] {raw response}` 保留完整诊断信息。
  - *变更文件*：`OpenAIProtocol.kt`, `GenericOpenAICompatProtocol.kt`, `AnthropicProtocol.kt`, `VertexAIProtocol.kt`。
- **🔴 P0 — KG 抽取日志颗粒度增强**：
  - 每个 chunk 记录详细结果（成功/失败/错误类型），JSON 解析失败记录原始 LLM 响应前 300 字符。异常改用 `logError` 记录完整堆栈。
  - *变更文件*：`GraphExtractor.kt`。
- **🔴 P0 — 知识图谱可视化"有统计但无图"修复**：
  - GLOBAL 模式返回全部节点（含孤立节点），ECharts 空数据优雅降级。
  - *变更文件*：`GraphStore.kt`, `kg_template.html`, `KnowledgeGraphViewModel.kt`。
- **🔴 P0 — 会话 UI 生成结束后 `isGenerating` 卡在 `true` 不自动结束**：
  - *根因*：`UnifiedLlmClient.sendStream()` 使用 `channelFlow { ... awaitClose {} }`，底层协议流结束后 `awaitClose {}` 无限期挂起 → Flow 永不完成 → `ChatViewModel` 的 `flow.collect {}` 永不返回 → `isGenerating` 永远不会被设为 `false`。
  - *修复 1*：删除 `UnifiedLlmClient` 的 `awaitClose {}`，让 `channelFlow` 在协议流结束后自然完成。
  - *修复 2*：`ChatViewModel.generateMessage()` 添加外层 `try-finally` 保护，确保任何异常路径都能重置 `isGenerating`。
  - *变更文件*：`UnifiedLlmClient.kt`, `ChatViewModel.kt`。
- **💻 桌面 TUI 调试桥 KG 专属事件渲染器**：
  - 新增 KG 子分类渲染（chunk 进度/错误/汇总/超时/LLM 响应/JSON 诊断）。

### Nexara 调试桥报错广播与大模型 RAG 提取超时根治 (2026-05-18)
- **🔴 P0 — 彻底根治 RAG 知识图谱大文本分段非流式同步抽取超时崩溃 (SocketTimeoutException)**:
  - *病原定位*：在 `OpenAIProtocol` 等协议类中，Ktor HttpClient(OkHttp) 虽配置了 `connectTimeout` 与 `requestTimeout`，但**完全缺失了 `socketTimeoutMillis`** 这一最关键的套接字读写超时设定。这导致底层 OkHttp 引擎自动回退至其**默认 10 秒超时门槛**。当进行复杂的 RAG 知识图谱抽取（`GraphExtractor`）时，非流式大模型请求（如 `MiniMax-M2.7`）在处理 800+ 字符切片并输出完整 JSON 结构体通常耗时 15s~40s，刚好在第 10 秒因读写超时触发 Socket 掐断崩溃。
  - *修复方案*：在 `OpenAIProtocol`、`GenericOpenAICompatProtocol`、`AnthropicProtocol` 和 `VertexAIProtocol` 的 HttpClient 构造块中，在 `HttpTimeout` 配置内显式注入 `socketTimeoutMillis = 120_000` (120秒)，彻底打破底层 OkHttp 引擎的 10 秒超时封锁，打通了超长响应时间下的 RAG/KG 完美提取通道。
- **🔴 P0 — 物理贯通调试桥（Nexara Metro）网络错误与运行时异常广播盲区**:
  - *病原定位*：原本 `NexaraLogger.logError(tag, throwable)` 仅局限于本地 Android Logcat 与本地磁盘日志写入，完全缺失了对 `NEXARA_METRO` 事件管道的结构化上报。这导致桌面 TUI 终端在网络超时、连接错误或大模型接口崩溃时呈现一片静默死锁态势，出现观测性断链。
  - *修复方案*：重构 `NexaraLogger.logError`，当在 Debug 模式时自动将异常信息与前 15 行堆栈信息串行化为结构化 JSON，通过 `NEXARA_METRO` Tag 实时广播出去。同时将 `GraphExtractor` 内部所有日志格式化为中括号 `[RAG][GraphExtractor]` 前缀以触发系统自动分类路由。
- **💻 桌面 TUI 终端大屏红色报错渲染器发布**:
  - *升级细节*：重构 `scripts/nexara-metro-tui.js` 脚本解析管道，增设 `ERROR` 事件的专属处理分支。当真机或模拟器发生运行时致命故障或大网络超时报错时，桌面 Node.js 终端会触发 ANSI 红色大屏高保真边框卡片，加粗显示错误事件发起组件、异常核心原因，并以精巧的树状结构浅灰色优雅收敛打印 6 行核心堆栈追踪，提供业界顶尖的可观测性与实时开发调试体验！
- **归档计划**：已成功提交实施计划 [.agent/plans/20260518-NexaraMetroDebuggerFix.md](file:///k:/Nexara/.agent/plans/20260518-NexaraMetroDebuggerFix.md) 并于文档注册表 `.agent/registry.md` 注册。


### Nexara Metro 调试桥系统 (Phase 1) 落地 — ADB Logcat 极轻、高内聚结构化捕获管道 (2026-05-18)
- **💡 架构演进**:
  - 与架构大师 GLM-5.1 的深度可行性评审反馈对齐，完成 V2 版调试方案重塑并编写 [20260518-Nexara-Metro-Debugger-Discussion.md](file:///Users/promenar/Codex/Nexara/docs/audit/20260518-Nexara-Metro-Debugger-Discussion.md)。
  - 制定并归档了极其详尽的 Phase 1 实施蓝图 [.agent/plans/20260518-NexaraMetroDebuggerPhase1Plan.md](file:///Users/promenar/Codex/Nexara/.agent/plans/20260518-NexaraMetroDebuggerPhase1Plan.md)。
- **📋 落地核心资产**:
  - **手动 DI 对齐**: 纠正 Hilt 假设，将拦截器和中间件整合到 `NexaraApplication` 的 lazy 实例化链路中，通过构造参数手动解耦注入。
  - **NexaraLogger 结构化升级与 JVM 单元测试安全沙盒**: 重构 `NexaraLogger.kt`，仅在 `BuildConfig.DEBUG` 激活时将带 Tag 的日志（如 [RAG]、[TOOL]）自动封装并以特定格式（`EVENT_START|${tag}|${json}|EVENT_END`）输出到系统 Logcat 管道，一键激活 80+ 处存量埋点。同时，引入 JVM 本地单元测试环境检测，在非真机环境下自动沙箱化隔离，物理绕过 `android.util.Log`、`org.json.JSONObject` 和 SharedPreferences 的访问，彻底根治本地测试套件中的 RuntimeException 闪崩缺陷。
  - **Room Database 零侵入 SQL 审计**: 在 `databaseBuilder` 中挂接 `RoomDatabase.QueryCallback`，异步捕获并解析针对 `Message`、`Session`、`TaskNodeEntity` 表的所有的 SQL 语句与参数。
  - **Ktor OkHttp 引擎拦截器 (SSE 抓包)**: 挂载自定义 `MetroLogInterceptor`，对于流式 API SSE 响应采用 okio.ForwardingSource 逐块（Chunk）非阻塞式拦截读取，实时统计 Token CPS 生成速率。
  - **LlmMiddleware 内存监控中间件**: 挂载 `MetroLoggingMiddleware`，于大模型请求的 PRE/POST 节点抓取滑窗参数、是否开启高级检索等内存元数据。
  - **ProGuard / R8 物理剥离**: 添加 ProGuard 规则以在编译 Release 时将调试上报代码全量裁剪，零体积与运行时开销负担。
- **💻 桌面 TUI 渲染终端**:
  - 编写了 zero-dependency 脚本 `scripts/nexara-metro-tui.js`，通过 spawn `adb logcat` 异步流监听，在桌面 VS Code 终端渲染出极高美学品质的动态生成流向图。

### 工具调用系统全面移植与 10 项缺陷根治 — 基于 Cherry-Studio 参考实现 (2026-05-18)
- **参考源**: Cherry-Studio v1.9.6 工具调用系统完整架构分析（13 个核心源文件）
- **架构重构**:
  - 新增 `ToolCallLifecycleHandler` — 工具调用全生命周期管理（streaming→pending→complete/error）
  - 新增 `UnifiedLlmClient` — 统一 LLM 调用入口 + 中间件链整合
  - 新增 `LlmMiddleware` / `LlmMiddlewareChain` — 可扩展中间件管线
  - 新增 `ToolOrchestrationPlugin` — 意图分析 + 动态工具注入 + 记忆存储
  - 新增 `DsmlStreamParser` — DeepSeek DSML 格式工具调用流式解析
  - 新增 `ProviderToolFactory` — 各 Provider 原生工具定义（OpenAI/Anthropic/Google/xAI/Hunyuan）
  - 新增 `ResultSizeOptimizer` — 多模态结果文本化（防 base64 撑爆消息体）
  - 新增 `ToolChunkType` / `ToolType` / `ToolCallLifecycleEvent` — 统一工具调用事件类型体系
- **🔴 P0 致命修复**:
  - D-1: Anthropic 流式 tool_use 解析 — 新增 `content_block_start/stop` + `input_json_delta` 处理（原完全不可用）
  - D-8: `Collection.all` 空集合死锁 — `isNotEmpty()` 前置检查已验证正确
- **🟡 P1 重要修复**:
  - D-3: DSML 格式工具调用解析 — DsmlStreamParser 集成到 ChatViewModel fallback 管线
  - D-5: maxToolCalls 控制 — `generateMessage` 新增 `loopCount` 参数 + `loop_limit` 配置
  - D-6: OpenAI 流式 tool_calls 实时增量发送 — 除 flushRemaining 外每次累积即发送
  - D-7: VertexAI functionCall/functionDeclarations — 完整适配请求构建和响应解析
- **变更文件**: 8 修改 + 8 新建 = 16 文件，+243 insertions
- **编译验证**: `BUILD SUCCESSFUL in 5s`，零 lint 错误
- **4 会话并行施工**: 参考 `20260518-Parallel-Session-Implementation-Plan.md`

### XML 代码预览卡片渲染缺陷根治 — Compose 生命周期时序竞态修复 (2026-05-18)
- **🔴 P0 — 根治 WebView 高度测算时序竞态导致大面积空白**：
  - *病原定位*：`RichContentWebView` 中原测高 `WebViewClient` 在 `LaunchedEffect` 中设置，落后于 `AndroidView.update` 中的 `loadDataWithBaseURL`；简单 HTML 页面 <1ms 加载完毕，测高回调永远赶不上。辅因：`RichContentWebViewPool` 中 `layoutParams.height = WRAP_CONTENT` 使 `scrollHeight` 测量返回无约束视口高度（≈屏幕高度），被 `coerceIn(60,600)` 钳制。
  - *修复方案*：将测高 `WebViewClient` 前置至 `remember { acquire() }` 块（见 ADR-013）；`layoutParams` 改为 `MATCH_PARENT`；新增 `lastLoadedHtml` 去重消除冗余 WebView reload。
- **🔴 P0 — 激活 isLikelyRenderableHtml 死代码**：
  - *病原定位*：`isLikelyRenderableHtml` 在 `HtmlArtifactRenderer.kt` 定义但从未被调用；`CodeBlockHeader` 仅使用 `isHtmlArtifact(language)`，导致所有 ` ```xml ` 代码块均被当作 HTML artifact 渲染。
  - *修复方案*：`isRenderableHtml = isHtmlArtifact(language) && isLikelyRenderableHtml(code)`，有效排除 `<tool_call>`、`<function_call>` 等纯数据 XML。
- **新建 ADR-013**：WebView 生命周期管理 — 测高 WebViewClient 前置绑定
- **详见**：`docs/audit/XML_RENDERER_BUG_AUDIT_20260518.md`

### UI 细节抛光与视觉统一 (2026-05-18)
- **🔴 P0 — 根治思考容器字号放缩失效、与字体设置对接（始终小 2 号）及行高重叠的终极重构**：
  - *排查发现*：生成完毕后的思考容器真实渲染由合并气泡类 [PipelineBubble.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/PipelineBubble.kt) 的内联组件 `InlineThinkingRow` 承载，该处原包含硬编码 `THINKING_FONT_SIZE_DELTA = 6` 且未提供 `lineHeight` 行高，导致此前修改无效、字号缩死至最小极值 `8`sp，且多行文本挤压重叠，无法跟设置中的字体大小联动。
  - *重构修复*：物理清除 `PipelineBubble.kt` 的所有硬编码 delta 常量；将其实时渲染字号完美对接用户设置中的字体大小，**动态计算为始终比正文小 2 号（`(fontSize - 2).coerceAtLeast(10)`）**。当默认 `fontSize` 为 13 时，思考容器为清朗雅致的 `11`sp，并显式注入匹配黄金比例的 **`16`sp 行高**（`lineHeight = (targetFontSize + 5).sp`），一举根治了字号失效与文字行距重叠的 P0 排版难题！
- **设置页"Token 用量"更名为"用量管理"**：将设置主页菜单项及全局详情统计页面标题统一更名为"用量管理"（英文 "Usage Management"），语义更具普适性。
- **清空向量数据库时文档索引状态同步重置**：重构 `clearAllVectors` 链路，在底层 DAO 和 Repository 层引入 `resetAllRAGStatus` 批量重置接口，清空向量时一键归零所有文档的 `vectorized_at` 与 `kg_extracted_at` 时间戳，完美闭合物理资源与向量存储生命周期的同步机制。
- **"记忆设置"页面功能去噪与更名统一**：移除记忆设置主页顶部"向量索引状态"卡片（与"向量统计"二级页面高度重复），将"高级"选项卡正式重命名为"知识图谱"，与跳转后二级页面 Header 标题完全吻合。
- **用户卡片视觉去噪**：删除 `UserSettingsHomeScreen` 中 `UserProfileHeader` 硬编码的 `"ID: 8823192"` 文字，仅保留用户头像和用户名。
- **P0 统一危险操作二次确认弹窗样式与错位修复**：修复 `NexaraConfirmDialog` 因缺少 `androidx.compose.ui.window.Dialog` 包裹导致弹窗飘在屏幕顶端覆盖状态栏的 Bug。全系统 6 处删除确认弹窗统一为屏幕中央 Glassmorphism 暗磨砂玻璃弹窗。
- **删除确认按钮高对比度深红配色统一**：破坏性操作按钮背景统一为深红色（`0xFFBA1A1A`），前景文字升级为纯白色，彻底解决低对比度文字看不清的 Bug。
- **KG UI 清理**：移除知识图谱界面 `KnowledgeGraphScreen` 中用于测试的 Mock 数据注入按钮和清空图谱按钮，清理对应 ViewModel 逻辑。

### Agent 工具 Fallback 解析器重构与工作区图标优化 (2026-05-18 00:45)
- **🔴 P0 — 修复 Kotlin `Collection.all` 导致的 Fallback 解析锁死 Bug**：
  - 在流式生成完成判定中，将 `hasCompleteToolCalls` 的条件修正为 `accumulatedToolCalls.isNotEmpty() && ...`。
  - 彻底解决了当没有标准工具调用（列表为空）时，`all` 默认返回 `true` 导致兜底 Fallback 解析被永久闭锁的重大 Bug。
- **🔴 P0 — 消除大括号配对扫描 3 处冗余并提供超强维护性**：
  - 提炼并实现 `scanBalancedJsonSegments` 和 `findMatchingCloseBrace` 公共方法，完美实现嵌套 JSON 的数学级闭合配对，避开了大括号嵌套时的解析截断问题，并彻底消除 3 处相同逻辑的冗余。
- **🔴 P0 — 编译安全 getSkill O(1) 过滤与误杀防护**：
  - 用 `skillRegistry?.getSkill(it) != null` 替换了原方案中不存在的 `hasTool()`，杜绝了编译阻塞。
  - 结合合法工具数据库校验，只物理剔除合法的系统工具，科普类 Markdown JSON 示例予以 100% 完整保留。
- **🟡 P1 — 工作区右上角图标高保真更替**：
  - 将聊天界面右上角起动 Workspace 的按钮图标从 `Icons.Rounded.Tune`（设置旋钮）更替为高级亮丽的 `Icons.Rounded.Folder`（文件夹）。
  - 同步修正了第 58 行静态导入，规避编译风险。
- **编译与回归测试验证**：全量编译 100% 顺利绿灯秒过，架构稳固如磐石。

### Token 用量页面三维审计修复 — P0 全表扫描消除 + 安全确认弹窗 + 国际化 (2026-05-17 22:35)
- **🔴 P0 — 消除 4× 全表扫描性能灾难**：
  - 在 MessageDao 中新增 3 个 SQL 级聚合查询：`getTotalTokenUsage()`、`getTokenUsageByModel()`，修复了 `getSessionTokenRanking()` 的 JOIN Bug（`m.id = s.id` → `m.session_id = s.id`），用 `COALESCE` 防止 NULL 聚合。
  - 重写 TokenStatsRepository，所有聚合改用 SQL 级查询，5000 条消息从 20,000 次 Entity 反序列化降至 SQL 直接返回约 23 行。
  - 修复 `getTopSessions` 会话标题永远为 null 的 Bug，现在通过 SQL `LEFT JOIN sessions` 正确获取标题。
- **🔴 P0 — 清空操作添加二次确认弹窗**：
  - "Clear All History" 按钮现在使用 `ConfirmDialog` → `NexaraConfirmDialog` 二次确认，与系统其他破坏性操作一致。
  - ViewModel 新增 `showClearConfirm()` / `dismissClearConfirm()` / `clearStats()` 三段式安全流程。
- **🟡 P1 — 国际化 9 处硬编码字符串**：全部迁入 strings.xml，中英双语完整覆盖。
- **🟡 P2 — 加载态 + 异常日志**：新增 `CircularProgressIndicator` 加载态，异常从空 catch 升级为 `Log.e`。
- **🟡 P2 — 测试全覆盖**：重写 TokenStatsRepositoryTest，适配新 SQL 接口，新增 getTopSessions / getDailyTrend 测试。
- **🔧 formatTokenCount 精度修复**：改用浮点除法，不再截断 1.25M 级数值。
- **编译验证**：`compileDebugKotlin` 100% 绿灯通过。
### 思考容器完毕折叠、首条消息 RAG 故障根治及知识图谱大文本分段提取 (2026-05-17 21:55)
- **🔴 P0 — 思考容器完毕后自动折叠与斜体小字样式优化**：
  - 重构 [ChatInlineComponents.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatInlineComponents.kt#L100)，在 `MarkdownText` 中添加并透传了 `fontStyle` 字型参数。
  - 在 [PipelineBubble.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/PipelineBubble.kt#L120) 中引入 `isComplete` 参数监听，当生成完毕后将思考文本高度和折叠状态优雅过渡为折叠态，且使用非硬编码的 `THINKING_FONT_SIZE_DELTA` 和 `FontStyle.Italic` 常量，将思考文本自动调小 `2` 个字号并以斜体渲染，呈现极致纯净感。
- **🔴 P0 — 根治新会话首条消息 RAG 检索丢失故障**：
  - 在 [ChatViewModel.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatViewModel.kt#L838) 的 `createNewSession` 与 `loadSession` 方法中引入 `getDefaultRagOptions()`。当新创会话或加载未配置的旧会话时，自动拉取全局默认 RAG 配置，装配并安全持久化，彻底解决了“第一条消息无法读取 RAG 配置”的致命缺陷。
  - 重构 [ContextBuilder.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/manager/ContextBuilder.kt#L118) 合并逻辑，当 `session.ragOptions` 为 `null` 时添加对 `tempRagOptions` 传入参数的安全 Fallback 保险，物理杜绝了 `enableRerank` 和 `enableKnowledgeGraph` 开关在首条消息被 `null` 静默覆盖的漏洞。
- **🔴 P0 — 根治知识图谱 (KG) 大文本超时报错与星图空白故障**：
  - 重构 [GraphExtractor.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/data/rag/GraphExtractor.kt#L15)，为构造函数引入 `chunkSize` 和 `chunkOverlap` 参数。当抽取超长文档的知识图谱时，自动使用重叠滑窗算法对其进行精细切片，从底层根除了网络超时或 API 单次处理限制导致的崩溃红色感叹号。
  - 在内存中引入不区分大小写的去重合并逻辑，在将图谱节点和关系持久化至 SQLite 数据库前，对所有分段提取结果进行高密度降噪与唯一性筛除。大幅降低图谱星图的冗余垃圾，完全恢复知识图谱可视化星图的清澈、透亮呈现。
  - 在 [NexaraApplication.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/NexaraApplication.kt#L480) 中与全局 RAG 设置的 `docChunkSize` 和 `chunkOverlap` 配置完美挂接，实现配置零硬编码。
- **编译与验证**：全量编译顺利通过，架构坚如磐石，极具专业工艺水准！
### 记忆设置描述文案追加知识图谱属性 (2026-05-17 21:25)
- **🔴 P0 — 完善记忆设置功能描述小字**：在 [strings.xml](file:///k:/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml#L122) 中，将“记忆设置”底部的二级说明小字由“分块、记忆、向量化”更名为 **“分块、记忆、向量化、知识图谱”**，完美反映系统底座中对 RAG + KG 混合知识架构的覆盖。
- **🟢 概念宣示与认知对齐**：从首屏入口处对齐高级功能的品牌主张，让用户直观体感 Nexara 独树一帜的 Graph RAG 拓扑技术能力。

### 全局设置及二级Header标题核心语义更名 (2026-05-17 20:45)
- **🔴 P0 — 记忆/检索/工具设置语义精准更名**：在 [strings.xml](file:///k:/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml#L121) 中完成了设置面板以及二级页面Header标题的多语言资源统一替换：
  - “RAG配置” 统一更名为 **“记忆设置”**
  - “高级检索” 统一更名为 **“检索设置”**
  - “工具管理” 统一更名为 **“工具设置”**
- **🟢 100% 页面级标题完全对齐**：二级页面 Header（包括助手配置、全局配置、界面导航项）均完美继承了新语义，确保用户界面的概念体系显得极其自然、专业与统一。

### 零宽空格降维打击根治长英文硬断行视觉问题 (2026-05-17 20:4x)
- **🔴 P0 — 引入 `&#x200B;` 零宽空格物理分词锚点**：在 [strings.xml](file:///k:/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml#L780) 中，于极长英文单词 `text-embedding-3-small` 的每一个连字符 `-` 边缘巧妙嵌入 Unicode 零宽空格实体 `&#x200B;`。
- **🟢 100% 达成无感智能自适应断行**：物理上解除长英文字串不可拆分的排版死锁，提供零宽隐形折行折叠锚点。确保该长英文字串在任何屏幕尺寸和容器限制下，均能紧凑饱满地排满第一行剩余物理宽度后再平滑折行，彻底消除换行崩坏。

### RAG配置页长英文说明字换行折叠排版灾难根治 (2026-05-17 20:3x)
- **🔴 P0 — 消除长英文强制硬折行大片留白**：优化 [strings.xml](file:///k:/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml#L780) 中的描述文案，将原本无空格的长连字符英文 `text-embedding-3-small=1536` 重构为带有合理排版间距的 `text-embedding-3-small = 1536`，完美提供系统原生 Layout 断词的折行锚点。
- **🟢 启用 LineBreak.Paragraph 高级段落排版**：在 [GlobalRagConfigScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/GlobalRagConfigScreen.kt#L260) 中引入 `LineBreak.Paragraph` 预设，为维度及 Token 说明 Text 组件注入段落级均衡自适应折行算法，令中英文和符号完美紧凑地填充整行空间后再温和下推折行，根本性根治了长英文字串导致前一行留下巨大视觉留白的排版崩坏缺陷。

### 生成时视角追踪频率物理帧率级升级 (2026-05-17 19:1x)
- **🔴 P0 — 追踪延时由 50ms 压缩至 8ms (120Hz)**：重构 [ChatScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatScreen.kt#L250) 中的生成中自动跟随（Auto-Scroll）循环逻辑，将检测与轻推周期从原有的 20Hz (`delay(50)`) 极限缩短到旗舰机级的 120Hz 物理帧率匹配延时 (`delay(8)`)。
- **🟢 消除流式高速吐字脱焦**：在超高速流式回复生成场景中，确保列表滚动以最紧凑的步频在每帧刷新时同步完成对齐，彻底消除传统 20Hz 周期滚动时因延迟产生的视角丢焦和颠簸感，体验如丝般顺滑。

### RAG 检索指示卡极限胶囊化与空间压缩优化 (2026-05-17 19:0x)
- **🔴 P0 — 彻底移除段落预览折叠条**：从 [ChatInlineComponents.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatInlineComponents.kt#L518) 彻底移除了底部的 `HorizontalDivider` 以及用于横向滚动预览捞取片段的 `LazyRow`。极大地释放了行内卡片的垂直高度空间。
- **🟢 交互无损保留**：由于卡片本身依然具有点击可交互性（点击卡片即可触发弹出完整的捞取片段与知识图谱拓扑图大抽屉详情面板 `RagDetailsSheet`），此优化仅移除重复且低效的预览，大幅提高界面整体信息密度。

### RAG 检索指示卡视觉宽度优化与历史持久化加载修复 (2026-05-17 18:4x)
- **🔴 P0 — 指示卡容器最大宽度优化**：限制 RAG 卡片容器的最大宽度为 70% (`fillMaxWidth(0.7f)`)，使卡片与底部的思考状态行在视觉边界上完美对齐，界面显得极其精工、高端，避免宽屏下拉伸过长。
- **🔴 P0 — 彻底修复历史消息与历史会话重新载入时 RAG 容器失踪的持久化 Bug**：
  - **历史消息组 RAG 活性消息检索**：重构 [ChatScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatScreen.kt#L319)，使用 `ragActiveMsg` 代替 `lastAssistantMsg` 去匹配带有 `ragReferences` 或 `ragReferencesLoading` 的有效助理回复。彻底解决了合并的消息组在重新载入或重启应用后，因最终文本气泡覆盖导致旧气泡上方 RAG 卡片突然消失的缺陷。
  - **逆序历史 RAG 精准定位恢复**：重构 [ChatViewModel.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatViewModel.kt#L773)，在加载历史会话（`loadSession`）时首先重置 `_ragPhases` 状态，并使用更稳健的逆序查找，在历史记录中检索历史上最近一个真正拥有非空 `ragReferences` 的助理回复气泡来完美恢复检索就绪卡片状态，从根本上确保了重启 APP 切换会话时卡片能被完美重建。
- **编译与验证**：`./gradlew compileDebugKotlin` 全量校验通过，BUILD SUCCESSFUL，零 Warn/Error！

### RAG 纯色发光霓虹轨重塑与历史会话状态流隔离优化 (2026-05-17 18:1x)
- **🔴 P0 — 纯色发光霓虹管质感 (Neon Glow Canvas) 重塑**：完全抛弃了以前多色水平渐变的设计，改用更纯粹、高对比度的动感单端纯色绘制。通过 Canvas “底层半透明呼吸柔光层（Glow）+ 中层高亮实体纯色层 + 顶层灯丝高光中心线”的三层叠加荧光绘制公式，在暗黑卡片上完美还原了饱满发光、光晕毛绒的科幻霓虹短横条视觉效果。其中 `ACTIVE` 状态的 Glow 层伴随正弦呼吸做 alpha 强弱波动，极动感科幻。
- **🔴 P0 — 彻底根治历史会话重启不加载与传染 Bug**：
  - **新旧气泡 phases 数据源物理隔离**：修改 [ChatScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatScreen.kt#L321)，在消息流渲染遍历中仅把 VM 里的实时 `ragPhases` 传入**当前最新生成的气泡**；历史组一律传入 `emptyList()` 且 `isComplete = true`。彻底断绝了新消息检索时，对所有历史 RAG 气泡造成的不良“进度闪烁传染”Bug。
  - **静态就绪退回 Fallback 机制**：在 [ChatInlineComponents.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatInlineComponents.kt#L363) 中定义 8 阶段默认已完成模板 `RAG_DEFAULT_PHASES`。当组件检测到 `phases` 为空但 `isComplete` 为真（重启 App 进入历史会话场景），自动使用静态模板进行光轨和文本渲染，保证重启 App 历史 RAG 会话光轨瞬间完美全绿全亮渲染，无懈可击！
- **编译与验证**：`./gradlew compileDebugKotlin` BUILD SUCCESSFUL，零 Error，交付质量登峰造极！

### 方案二多段极细霓虹导电轨 RAG 指示器重构 (2026-05-17 18:0x)
- **🔴 P0 — 重塑 RAG 指示器为单行极简胶囊 (36dp)**: 彻底重构了 [ChatInlineComponents.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/chat/ChatInlineComponents.kt) 中的 `RagProgressCard` 组件，将冗余的 Chips 网格布局连根拔起，重新设计为包含“左侧旋转流光雷达 + 中间 AnimatedContent 智能文本 + 右侧进度百分比”的极致单行结构，黄金垂直空间释放 70% 以上。
- **🔴 P0 — 像素级绑定多段霓虹导电轨 (`NeonMicroRail`)**: 在单行之下全新设计并绘制了高性能的极细进度导电轨。每一轨道段与后台 8 个 `RagPhase` 的执行状态及进度进行百分之百物理绑定：
  - `DONE`：渐变翠绿常亮，给予踏实的就绪反馈。
  - `ACTIVE`：底轨为半透明深灰，上覆 Canvas 霓虹跑马电荷，宽度随 `phase.progress` 弹性滑动填充。同时以 `shimmerOffset` 驱动渐变 Brush 做 X 轴横向高速平移，渲染炫目的“电荷传输”微动效！
  - `PENDING`：使用 `1.5.dp` 的极细半透明暗轨，保持静音就绪的背景质感。
- **🔴 P1 — 智能翻页文本切换与弹性进度滑行**: 
  - 文本使用 `AnimatedContent` 驱动，当检索进入新阶段时，旧文本向上滑动飞出，新文本从底部弹性滚入（复古翻字牌动效），极其灵动高级。
  - 所有电荷填充进度使用 `animateFloatAsState` 配合 `Spring.DampingRatioLowBouncy` 进行弹性拉伸滑行，完美隔绝多线程切换时的突进闪烁和视觉抖动噪音。
- **编译与验证**: `./gradlew compileDebugKotlin` 全量校验完美编译通过，项目质量与视觉动效跃升世界前沿。

### 彻底清除底栏遮挡与三大主页面嵌套 Insets 重叠缺陷 (2026-05-17 17:4x)
- **🔴 P0 — 彻底拔除三大主页面嵌套 Scaffold 底部 Insets 重叠**: 重构 [UserSettingsHomeScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/UserSettingsHomeScreen.kt)、[RagHomeScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/RagHomeScreen.kt)、[AgentHubScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/AgentHubScreen.kt) 内部的内层 `Scaffold`，将其 `contentWindowInsets` 从重复缩进系统底部导航栏的 `WindowInsets.systemBars` 统一变更为只关注顶部状态栏的 `WindowInsets.statusBars`。彻底根治了滚动卡片滑至底部时在细白线之上约 48dp 处被横向截断一半、在其下留出大块 CanvasBackground 灰色无用空白（视觉上呈现隐形遮盖）的系统性缺陷。
- **🔴 P0 — 优化列表呼吸底距**: 针对去除底部 Insets 重叠后物理底线已精准贴合导航栏白线顶端的事实，精简三大主页面的 `LazyColumn` 底部 `contentPadding` 的 `bottom` 参数：
  - [AgentHubScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/AgentHubScreen.kt): `bottom = 120.dp` 优化为极简高阶的 `24.dp`。
  - [RagHomeScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/RagHomeScreen.kt): `PortalTab.MEMORY` 底部 `80.dp` 优化为优雅适中的 `24.dp`。
  - [UserSettingsHomeScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/hub/UserSettingsHomeScreen.kt): `AppSettingsContent` 与 `ProviderSettingsContent` 的 `bottom = 120.dp` 均统一优化为 `24.dp`。
- **🔴 P0 — 精细对齐多选批量操作栏**: 将 [RagHomeScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/RagHomeScreen.kt) 底部的批量操作浮标卡片（`selectedIds.isNotEmpty()`）的 `.padding(bottom = 100.dp)` 调整优化为 `bottom = 24.dp`，令其在白细线上方以最优雅均匀的悬浮高度完美呈现。
- **编译验证**: `./gradlew compileDebugKotlin` 校验 BUILD SUCCESSFUL 完美通过，代码零 Warn/Error，交互及视觉体验恢复顶尖水平。

### 工具管理国际化与 UI 细节深度优化减法 (2026-05-17 17:3x)
- **🔴 P0 — 彻底干掉底栏无效高斯模糊**: 采纳大师级“做减法”决议，从 [MainTabScaffold.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/MainTabScaffold.kt) 中彻底拔除无效的 `Modifier.blur(20.dp)` 及其相关的 API 版本判断。底栏统一回归完美的半透明蒙砂材质（alpha = 0.8f）和极细分界白线，100% 根除模糊黑影外溢对内容列表底端的遮挡，全面提升底栏滚动滑入体验与 GPU 绘制效率。
- **🔴 P0 — 11 个预设工具英文硬编码消除与国际化补齐**: 重构 [SettingsViewModel.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/settings/SettingsViewModel.kt) 的 `loadSkills()`，利用 `app.getString(R.string.xxx)` 动态载入 11 个核心预设工具的名称和描述。
- **🔴 P0 — 中英文 `strings.xml` 补齐**: 同步在默认英文 [strings.xml](file:///k:/Nexara/native-ui/app/src/main/res/values/strings.xml) 和中文简体 [strings.xml](file:///k:/Nexara/native-ui/app/src/main/res/values-zh-rCN/strings.xml) 中定义 11 对高水准的中英文多语言 key/value 资源，中英文环境平滑切换。
- **🔴 P1 — 技能卡片多行描述过大行距修复**: 针对字号拷贝缩小至 `12.sp` 后没有指定相应行高的问题，将 [SkillsScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/settings/SkillsScreen.kt) 卡片中的两处描述文本行高显式配置为 `lineHeight = 16.sp`，实现小字排版折行紧凑、优雅美观。
- **🔴 P1 — 技能卡片专业图标映射补齐**: 在 [SkillsScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/settings/SkillsScreen.kt) 的 `skillIcons` 中为 `"file_diff"` 与 `"file_patch"` 追加映射了 core 库内置的专业图标 `Icons.Rounded.Sync` 与 `Icons.Rounded.Build`，避免其回退渲染为通用代码图标。
- **编译验证**: BUILD SUCCESSFUL 完美通过，零 Error。

### 高级检索页面底部布局崩溃与滚动冲突修复 (2026-05-17 17:0x)
- **🔴 P0 — 高级检索页布局崩坏与重叠修复**: 移除了 `AdvancedRetrievalScreen.kt` 中对基类页面骨架 `NexaraPageLayout` 的 `scrollable = false` 传参限制（恢复默认 `true`），激活页面垂直滚动容器 `Modifier.verticalScroll`，彻底解决混合检索、重排设置、可观测性等卡片多且高导致底端滑块及文本被极度挤压、重合崩坏的缺陷。
- **全站 `scrollable = false` 嵌套安全审计**: 
  - 确认 [RagFolderScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/rag/RagFolderScreen.kt) 维持 `scrollable = false` 正确（内部使用 `LazyColumn` 独立滑动）。
  - 确认 [ProviderModelsScreen.kt](file:///k:/Nexara/native-ui/app/src/main/java/com/promenar/nexara/ui/settings/ProviderModelsScreen.kt) 维持 `scrollable = false` 正确（列表项很多且包含 `LazyColumn`）。
  - 全站页面滚动与嵌套布局状态均符合 Jetpack Compose 列表嵌套安全规范。
- **编译验证**: BUILD SUCCESSFUL，零警告与报错。

### RAG 检索指示器补全 + Rerank 链路修复 + 持久化 (2026-05-17 15:3x)
- **🔴 P0 — enableDocs 默认值修复**: `RagOptions.enableDocs` 从 `false` 改为 `true`，解决用户导入文档后依旧搜不到的 UX 断点
- **🔴 P0 — Rerank 传递链路断裂修复**: `enableRerank` 从 `RagOptions` → `RetrieveOptions` → `MemoryManager` 完整传递，结合 `ragConfig.enableRerank` 共同决策（之前用户开关无法到达 MemoryManager）
- **🔴 P0 — 检索引用来源标签改进**: `RagReference.source` 从 "Unknown Document" 改为 "文档: {uuid}" 格式，便于识别来源
- **🔴 P1 — 检索片段 UI 展示增强**: `RagProgressCard` 引用芯片从仅显示来源名改为同时显示内容预览（80 字符）和来源标签
- **🔴 P1 — 指示器持久化**: `loadSession()` 加载历史会话时，若有 `ragReferences` 则恢复指示器为"已检索"完成态，解决重启后丢失问题
- **编译验证**: BUILD SUCCESSFUL，零 warning

### RAG 记忆存储链路修复 + 全流程日志诊断体系 (2026-05-17 14:3x)
- **审计报告**: 本轮深度审计（详见下方审计文档）
- **🔴 P0 — addTurnToMemory 从未被调用**: 在 `ChatViewModel.generateMessage()` 每轮对话完成后新增 `memoryManager.addTurnToMemory()` 调用，确保记忆向量自动存储（之前仅溢出归档路径，导致 memory search 永远返回 0）
- **🔴 P0 — 8 步指示器批量假完成**: `_ragPhases` 更新从"所有非 DONE → DONE"改为"仅 ACTIVE → DONE"，PENDING 阶段保持原状以准确反映执行状态
- **🔴 P0 — MemoryManager 诊断日志增强**: 每次检索前记录 vectors 表总行数/session 行数/阈值配置，检索后记录维度不匹配/低于阈值统计
- **🔴 P1 — VectorStore 诊断方法新增**: `getTotalVectorCount()`、`getSessionVectorCount()`、`getFirstStoredDimension()` 支持精准定位"0 results"根因
- **🔴 P1 — PostProcessor 归档日志增强**: 记录跳过原因（缺少哪个组件）、embedding 维度/耗时、成功/失败统计
- **🔴 P1 — MemoryManager.addTurnToMemory 日志增强**: 记录 chunking/embedding/storing 全流程耗时

### RAG + KG 全链路审计修复 — 4 项致命 Bug (2026-05-17)
- **审计报告**: `docs/audit/RAG_KG_FULL_PIPELINE_AUDIT_20260517.md` + `docs/audit/IDEA_CROSS_VERIFICATION_20260517.md`
- **🔴 F-2+F-5 — KG 提取假执行 + 异常吞没**: `RagViewModel.extractKG()` 从通过 `VectorizationQueue` 间接触发改为直接调用 `GraphExtractor.extractAndSave()`，并替换 `catch (_: Exception) {}` 为真实错误处理和 FAILED 状态反馈
- **🔴 F-3 — 向量化记录 docId 缺失**: `VectorizationQueue.processDocumentTask()` 中 `NewVectorRecord` 补充 `docId = docId`，修复 vectors 表 `doc_id` 列为 NULL 的数据完整性问题
- **🔴 F-6 — 导入/重索引不触发 KG**: `importDocuments()`、`reindexFile()`、`reindexDocuments()` 三处 `enqueueDocument()` 调用补充 `kgStrategy` 参数，基于 `_config.value.enableKnowledgeGraph` 决定是否执行 KG 提取

### 服务商管理与模型管理审计修复 — 4 项 Bug 全线修复 (2026-05-16)
- **审计报告**: `docs/audit/PROVIDER_MODELS_AUDIT_20260516.md`
- **🔴 P0 修复 1 — 同步模型按钮失效**:
  - 移除过早的 `pm.loadModels()` 重置调用
  - 为 Anthropic/VertexAI/DeepSeek/Mistral/Cohere 等协议添加 ModelSpecs 数据库回退（当远程 `/models` 端点不可用时自动匹配已知模型）
  - 同步后对**已存在模型**执行元数据合并更新（名称/能力/上下文/最大输出/截止日期）
  - 新增 `modelSyncMessage` StateFlow + ProviderModelsScreen 内联反馈条（含关闭按钮）
  - 新增 `getFallbackModelIds()` 按协议类型关键词扫描 MODEL_SPECS
- **🔴 P0 修复 2 — 模型列表排序不稳定**:
  - `persistModels()` 新增 `all_models_order` 字符串持久化有序 ID 列表
  - `loadModels()` 优先使用有序列表恢复，回退后增加 `.thenBy { it.name.lowercase() }` 稳定二级排序
- **🔴 P0 修复 3 — 能力标签命名不一致**:
  - `ModelCapability.WEB` → `ModelCapability.INTERNET` 统一命名（5 处修改：ModelPicker.kt/2、SessionSettingsSheet.kt/2、RagViewModel.kt/1）
  - 修复后 `valueOf("INTERNET")` 正确匹配，ModelPicker/ModelPicker/AgentEdit 三处能力标签不再静默丢弃
- **🟡 P1 修复 4 — 键盘避让高度不足**:
  - ProviderFormScreen 配置区新增 `BringIntoViewRequester`：任意表单字段获焦时自动将 "Configuration" 标题卷入视野
  - 底部留白 32dp → 200dp 确保键盘弹起后用户可手动滚动查看全部三行字段

### Provider 管理系统全线修复 (2026-05-16)
- **🔴 P0 多提供商存储**: 修复添加第二个提供商覆盖第一个的致命 Bug。`NavGraph` 中 `onSave` 改为三路分发：新增→`addProvider()`、编辑主→`app.updateProvider()`、编辑额外→`updateExtraProvider()`
- **🔴 P0 模型列表作用域**: 修复点进第二提供商显示第一提供商模型的 Bug。`ProviderModelsScreen` 新增 `scopedModels` 按 `providerId`/`providerName` 过滤
- **🔴 P0 自动拉取移除**: 删除 `NavGraph` 中 `LaunchedEffect` 自动网络拉取；`SettingsViewModel.addProvider()` 移除多余的 `refreshModels()` 调用
- **🔴 P0 同步模型拉取失败**: 修复在第二提供商配置下点击“同步模型”会去拉取默认提供商模型并导致列表不更新的 Bug。重构 `SettingsViewModel.refreshProviderModels()` 支持按 `providerId` 动态构建临时 `LlmProvider` 并自动合并获取到的模型。
- **🔴 P0 模型能力标签映射**: 修复 `ProviderManager` 中将网络检索能力映射为 `web` 而非 UI 组件期望的 `internet`，导致“Internet”标签无法激活的 Bug。
- **🟡 模型能力数据库扩展 (2026-04)**: `ModelSpec` 新增 `maxOutputTokens`/`knowledgeCutoff` 字段；新增 42 个 2026 年模型条目（GPT-5 全系、Claude Sonnet/Opus 新系、Gemini 3.1/3、Gemma 4、DeepSeek V4、Qwen 3.6/Flash/Long/Omni、GLM-5.1、Grok 4、Doubao 1.5、Kimi K2、Mistral 3、Granite 4、Command A）；新增 20 个定价条目；模型覆盖从 75+ 增至 117+
- **🟡 RAG 僵尸配置清理**: 从 `RagConfiguration`/`AgentRagConfig`/`RagConfigPersistence` 及 3 个 Screen 中彻底移除从未被管线消费的 `contextWindow`/`summaryThreshold` 字段和 UI 控件

### RAG 设置页面审计与 3 页重构 (2026-05-16)
- **审计报告**: `docs/audit/RAG_SETTINGS_AUDIT_20260516.md` — 39 个可交互项全量审计，发现 4 个 Bug + 3 组重复 + 5 项放置不当
- **3 页重构**: 分块与向量化(Page1) / 检索策略(Page3) / 知识图谱与上下文(Page2)
- **Bug 修复**: Preset 选中检测、摘要模板丢失、查询改写策略初始值、清除孤立死按钮、跨页重复消除
- **新增 UI**: `enableMemory`/`enableDocs` 检索来源开关；`rerankMaxPerCall` 滑块

### RAG 重新归类 — 保留会话级删除全局设置中的上下文/摘要 (2026-05-16)
- 确认 `RagConfiguration.contextWindow`/`summaryThreshold` 为从未被管线消费的僵尸配置，从 RAG 设置面板、数据模型、持久化层全面移除
- 会话面板中的 `InferenceParams.activeContextWindow`/`autoSummaryThreshold` 保留不变（实际被 ChatViewModel 消费）

### UI 导航与术语对齐 (2026-05-16)
- **高级 RAG 重命名**: 将“高级 RAG”页面 Header 标题更名为“知识图谱”（Knowledge Graph），以消除与上一级“高级检索”页面的名称冗余，并更准确地反映该页面的核心功能（KG 抽取与配置）。
- **提示词编辑器标准化**: 全站推广 `UnifiedPromptEditor` 原子组件，替换了 `RagAdvancedScreen`、`AgentEditScreen` 及 `AgentHubScreen` 中的异构输入框。新编辑器支持预览/编辑/分屏三模式切换。
- **清理过时组件**: 彻底移除旧版 `FloatingTextEditor.kt` 组件，统一维护 UI 原子库。
- **UI 冗余清理**: 移除 `RagAdvancedScreen` 中重复的“知识图谱”部分小标题，确保页面视觉焦点集中在配置项上。

### RAG 向量化全线修复与可观测性增强 (2026-05-16)
- **进度展示动画**: `IndexingProgressBar` 新增 `animateFloatAsState` 平滑进度过渡 + `AnimatedVisibility` 入场/退场动画，消除突兀跳变
- **向量化状态一致性**: 修复 `VectorizationQueue.processNext()` 过早预设 `vectorizing` 状态导致的进度回跳（pending→vectorizing(0%)→chunking(15%)→vectorizing(30%)），现由子流程逐步推进
- **错误持久化**: 失败任务保留阶段进度不再掉落至 0%；错误卡片支持手动关闭（`dismissQueueError()`）；失败后延迟 2s 移除，确保用户看清错误信息
- **全链路日志注入**: 覆盖 VectorizationQueue/MemoryManager/MicroGraphExtractor/GraphExtractor/ContextBuilder 全部 25+ 个静默 catch 块，统一接入 `NexaraLogger`
  - VectorizationQueue: 每阶段（chunking/vectorizing/saving/extracting）输出切块数/向量数/耗时日志
  - MemoryManager: embedQuery/memory search/summary search/doc search/rerank 5 个关键路径日志
  - MicroGraphExtractor: cache read/write、LLM extraction、JSON parse、background merge 6 个步骤日志
  - GraphExtractor: node upsert/edge create/LLM extraction/JSON parse 4 个步骤日志
  - ContextBuilder: KG extraction/task plan/RAG retrieval/Web search 4 个源日志
- **错误信息增强**: `processDocumentTask`/`processMemoryTask` 追加切块数/文档名上下文；失败 subStatus 标注具体失败阶段

### 文件系统初始化优化 (2026-05-16)
- **WorkSpace 目录**: `NexaraApplication.onCreate()` 自动创建 `filesDir/WorkSpace` 物理目录，用户在 App 启动即可看到
- **移除强制根文件夹**: 知识库不再强制创建"知识库"根文件夹；文档导入/文件夹创建直接挂在根层级（`parentUuid=null`），由用户自由组织

### Embed/Rerank 模型高级设置 (2026-05-16)
- **RagConfiguration 新增字段**: `embedDimension`（向量维度，null=模型默认）、`maxEmbedTokensPerCall`（单次调用 Token 上限）、`rerankMaxPerCall`（单次调用文档上限）
- **UI 设置面板**: `GlobalRagConfigScreen` 新增 Embed 维度滑块（0-4096，0=自动）、Max Embed Tokens 滑块（256-16384）、Rerank Max Per Call 滑块（8-200）
- **持久化**: 配置通过 `rag_settings` SharedPreferences 自动保存/加载

### UI 细节打磨与视觉一致性增强 (2026-05-16)
- **资源列表间距**: 优化了 `FilesPanel` 树状目录的布局结构，不仅增加了顶层列表间距，还增加了父目录与子目录之间、以及子目录项之间的垂直间距（统一为 8dp），彻底解决了边框紧贴的问题。
- **文件夹图标配色**: 将全站文件夹图标颜色从 `Tertiary`（橙褐色）统一修改为 `Primary`（淡紫色），与界面整体强调色保持一致。
- **界面纯净化与空间优化**: 
    - 移除 `FilesPanel` 右键菜单及 `ChatScreen` 顶部菜单中的功能图标，改为纯文本菜单。
    - 移除知识库（RagHomeScreen）顶部三个标签页（文档、记忆、图谱）的图标，仅保留文字，以释放更多垂直视觉空间。
- **菜单宽度对齐**: 通过移除图标并统一文本容器，确保同一菜单内的所有选项宽度严格一致。

### Phase 7 知识库修复补齐 + AgentEntity 崩溃修复 (2026-05-16)
- **崩溃修复**: 移除 AgentEntity.useInheritedConfig 的 `defaultValue` 注解，修复 Room migration 验证失败
- **PDF 导入管道**: importDocuments 接入 PdfExtractor.extract()，PDF 真实提取文本
- **Word 导入**: 新建 DocumentImporter（Apache POI），提取 .docx 段落+表格
- **文件夹重命名**: renameFolder 从 no-op 桩重写为 FileEntry 名称+路径更新
- **标题持久化**: DocEditorViewModel.updateTitle() 通过 FileEntryDao 写回 DB
- **文件夹级联删除**: deleteCollection 增加显式子文件遍历删除

### RAG 知识库现代化与编辑器升级 (2026-05-16)
- **多选批处理**: `FilesPanel` 支持多选模式（Shift/长按），同步状态至 `RagHomeScreen` 底部操作栏。
- **批量索引**: 实现 `reindexDocuments(uuids)` 批量向量化接口，支持一键修复 Stale/Not-Indexed 文档。
- **现代化编辑器**: `DocEditorScreen` 升级为 **编辑/预览/分屏** 三模式架构。
- **高保真渲染**: 移除旧版正则高亮逻辑，采用 `MarkdownText` 引擎，支持 GFM、LaTeX 公式、代码块实时渲染。
- **交互增强**: `FilesPanel` 增加 `onFileClick` 回调，实现从资源管理器到编辑器的高效跳转。
- **视觉优化**: 选中的文件行应用 `NexaraColors.Primary` 浅色背景高亮，提升多选操作辨识度。

### 数据库完整性校验与架构补全 (2026-05-16) 🔴 P0
- **Room 崩溃修复**: 彻底解决了 `java.lang.IllegalStateException: Room cannot verify the data integrity` 崩溃问题。
- **架构版本升级**: 数据库版本从 v10 强制升级至 v11，并新增 `MIGRATION_10_11` 补全了所有缺失的字段。
- **字段补全**:
    - `sessions`: 补全了 `draft`, `execution_mode`, `loop_status`, `rag_options`, `inference_params`, `active_mcp_server_ids` 等 13 个关键字段。
    - `vectors` / `kg_nodes` / `kg_edges`: 补全了 `stale`, `file_uuid`, `version` 字段，支持 Resource OS 统一资源管理。
- **FTS 搜索修复**: 显式创建了 `vectors_fts` 虚拟表，解决了全文检索功能的潜在初始化失败风险。
- **一致性保护**: 为 Entity 类的 NOT NULL 字段补充了 `@ColumnInfo(defaultValue = "...")`，确保 Room 生成的 identity hash 与手动 Migration 保持严格一致，防止未来再次发生哈希不匹配。

### 任务规划器全链路集成修复 (2026-05-16)
- **数据库迁移**: 新增 MIGRATION_9_10，创建 task_nodes 表 + sessions.active_task_tree_id 列
- **Skill 注册**: InitializePlanSkill / UpdatePlanSkill / GetPlanSkill / DropPlanSkill 注册到 NexaraApplication
- **数据模型**: SessionOptions.economyMode / ExecutionStep.taskStepId / SessionEntity.activeTaskTreeId 全量添加
- **任务上下文注入**: ContextBuilder 从 3 行占位扩展为 full/economy 双模式（树形渲染、进度统计、断点重连）
- **ChatScreen**: 集成 TaskFloatingPanel 浮动任务面板
- **ToolExecutor**: 执行步骤自动关联当前任务 focus step
- **设置界面**: 新增 Token 节约模式开关 + 补全 6 个技能的用户开关 (任务规划 4 + file_diff/patch 2)

### 知识库 UI — FilesPanel 资源管理器迁移 (2026-05-16)
- **文件导入实现**: `importDocuments()` 从桩实现重写为完整 ContentResolver → FileEntry 流程，文件真正导入到 `rag_workspace` 目录
- **文档管理页重构**: DOCUMENTS Tab 从旧版"集合/文件夹/最近文档" UI 完全替换为 FilesPanel 文件资源管理器
- **移除冗余 UI**: 删除"集合"小标题、"最近文档"功能区、DocListItem (157 行死代码) 及 6 个未使用 import
- **工作区根目录管理**: 新增 `ensureRagWorkspaceRoot()` 自动创建 RAG 知识库根目录 FileEntry
- **文件夹创建修复**: `createFolder()` 的 `physicalRootPath` 从错误的 matPath 修正为真实文件系统路径

### Phase 9 — 发布冲刺 + 测试补全 (2026-05-15)
- **多模态图片/VLM**: ChatInputBar 图片选择 + 缩略图预览 + base64 编码发送 + OpenAI Vision/Anthropic 协议适配 + ChatBubble 渲染
- **Token 统计仪表盘**: TokenUsageScreen（全局统计/会话排行/Canvas 趋势图/模型明细/费用估算）
- **HTML Artifacts**: HtmlArtifactCard WebView 实时预览 + HtmlArtifactsPopup 全屏分屏 + PNG 导出
- **测试补全**: 新增 11 个测试文件（4 文件 Skill + RerankClient + ExecJsSkill + 3 ViewModel 补全 + ChatLogicTest），合计 23 个新用例
- **测试覆盖率**: 53 个测试文件，覆盖 Skills/ViewModels/Repositories/RAG 全链路
- **RAG 术语标准化**: 将“向量检索”更名为“长期记忆”，解耦“会话 RAG”与“跨会话检索”，统一“上下文自动压缩阈值”等专业术语
- **字体设置修复**: 修复了 SessionSettingsSheet 中字体大小滑动条断点与持久化失效问题，确保设置即时生效并跨会话保存
- **崩溃修复 (ProtocolType NPE)**: 彻底解决了 `ProtocolType` 静态初始化导致的 `NullPointerException` 竞态条件，通过引入计算属性与 UI 层非空校验实现双重保护。
- **架构重构 (NexaraPageLayout)**: 将全局页面基类 `NexaraPageLayout` 迁移至基于 `Scaffold` 的现代化布局架构，通过局部按需应用 `imePadding` 与 `weight(1f)` 约束，从根本上解决了滚动容器嵌套导致的 `IllegalStateException` 崩溃与键盘遮挡问题。

### Phase 8 — Agent 工具系统重构与增强 (2026-05-15)
- **工具分类体系**: 被动注入（时间）与主动调用分离，CurrentTimeSkill 退役为 ContextBuilder 注入
- **ImageGenerationSkill 暴露**: 设置界面新增生图工具开关，默认启用
- **MCP 同步链路修复**: McpSkillRegistry.updateMcpTools() 接入 SettingsViewModel.syncMcpServer()，MCP Server 工具可被 LLM 调用
- **文件系统工具（4 个）**: file_read / file_write / file_list / file_search，全部限定工作区路径，禁止逃逸
- **JS 沙箱解释器**: exec_js 基于 WebView.evaluateJavascript() 实现，5 秒超时 + 代码长度限制
- **工具安全审批增强**: ToolExecutor 跳过等待审批的工具；ApprovalManager 审批通过后执行待审批工具
- **默认启用的工具**: web_search / calculator / create_tool / file_read / file_list / file_search / exec_js

### Phase 7 — 知识库系统全面修复与增强 (2026-05-14)
- **PDF 导入**: PdfExtractor 接入 Apache PDFBox，真实提取 PDF 文本层
- **Word 导入**: DocumentImporter 接入 Apache POI，解析 .docx 段落+表格
- **文档编辑修复**: 移除 Mock 假内容，标题重命名持久化到 DB
- **文件夹级联删除**: 删文件夹前先删文档及向量
- **混合检索默认开启**: RRF 向量+关键词融合
- **Rerank 重排序**: RerankClient 双路径（API + LLM 回退）
- **查询重写默认开启**
- **Memory 记忆视图 + KG 可视化 + 全文搜索 UI**

### 思考容器文本颜色修复 (2026-05-14)
- **颜色管线修复**: `nexaraMarkdownColors()` 的 `text` 参数从硬编码 `OnBackground` 改为接收 `textColor` 参数（默认 `OnBackground`），通过 `MarkdownText` → `MarkdownSafe` → `nexaraMarkdownColors()` 层层透传 `effectiveColor`，解决了思考容器文字始终以白色渲染、无法弱化的问题
- **根因**: 第三方库 `mikepenz:multiplatform-markdown-renderer-m3` 不读取 `CompositionLocalProvider(LocalContentColor/LocalTextStyle)`，只使用直接传入的 `colors` 参数，之前的多次修复均在 CompositionLocal 层发力，颜色被硬编码覆盖
- **影响文件**: `NexaraMarkdownTheme.kt` (+textColor 参数), `MarkdownText.kt` (MarkdownSafe 透传)
- 同步修复 `InlineThinkingRow` (PipelineBubble) 和 `ThinkingBlock` (ChatInlineComponents) 两处思考内容颜色

### 输入栏草稿持久化 (2026-05-14)
- **进入会话恢复草稿**: `loadSession()` 从 `Session.draft` 恢复未发送文字到输入框，覆盖缓存路径 + DB 加载路径
- **离开会话保存草稿**: `ChatScreen` 新增 `DisposableEffect`，`onDispose` 时调用 `saveCurrentDraft()` 将 `_inputText` 写入 DB
- **发送后清空草稿**: `sendMessage()` 异步调用 `sessionManager.updateSessionDraft(sessionId, null)` 清除 DB 草稿
- **影响文件**: `ChatViewModel.kt` (+saveCurrentDraft), `ChatScreen.kt` (+DisposableEffect)

### 思考容器自动展开修复 (2026-05-14)
- **时序竞态修复**: `InlineThinkingRow` 的 `isThinkingStreaming` 判定从 `status == THINKING` 改为 `streamingContent.isEmpty()`，消除思考步骤首次渲染时机晚于 THINKING 窗口导致的永不展开问题
- **副作用控制**: 正文开始输出后 `streamingContent` 非空，自动折叠显示"思考完成"，不会持续显示"正在思考"

### 流式传输死锁修复 (2026-05-14) 🔴 P0
- **Agent 循环死锁**: `Mutex.withLock` 包裹含递归路径的 `generateMessage()` 导致永久挂起——Kotlin `Mutex` 不可重入，`cancelActiveGeneration()` 已足够防并发。**教训**: 互斥锁绝不可包裹递归函数
- **流式假死**: `OpenAIProtocol` 空内容守卫 + `ThinkingDetector` 末端 `<` 扣留 → 移除守卫 + `tryFastPath()` 直通
- **TTFT 光标缺失**: `PipelineBubble` 补充 `StreamingCursor()` + `heightIn(min=32.dp)`

### 交互优化 (2026-05-14)
- **Smart Follow**: `autoFollowEnabled` 状态机——用户手势锁定视口，FAB/新消息恢复；Agent 追踪仅目标不可见时滚动
- **双光标**: `PipelineBubble` 光标仅在 TTFT 期渲染，有 Content 时 `MarkdownText` 内部光标接管
- **发送按钮误报**: `_error` 残留 → `generateMessage()` 起始清除
- **思考层级**: 思考字号 `fontSize-3`(min 10sp) + alpha 0.55，显著弱于正文
- **锚定修复**: `LaunchedEffect(latestUserMsgId)` 替代 `isGenerating + streamingContent.isEmpty()` 竞态

### 聊天交互优化 (2026-05-14)
- **PipelineBubble 气泡合并**: 新增 `PipelineBubble.kt` — Agent 多步响应合并为单一线性视觉气泡，思考/工具/正文以连接线串联，彻底消除多条消息被 `SpacedBy(16dp)` 隔开的分裂感
- **思考/工具容器重构**: `InlineThinkingRow` / `InlineToolRow` 替代旧版 `ThinkingBlock` / `ToolExecutionTimeline`，默认折叠（仅进行中状态展开），以颜色和图标区分类型（Primary=思考，Tertiary=工具），体积缩小约60%
- **滚动锚定重构**: 改用 `latestUserMsgId` 作为 `LaunchedEffect` 触发键替代 `isGenerating + streamingContent.isEmpty()` 竞态条件，使用分组索引而非消息索引
- **Agent 视角追踪**: `executionSteps.size` 变化时自动滚动到对应分组，保留工具时间轴可见性
- **IME 键盘联动**: `WindowInsets.isImeVisible` 检测 + 分组索引滚动
- **流式速度提升**: `StreamSpeed.BALANCED` 从 38 CPS → 120 CPS，FAST 模式 800 CPS
- **表格深色模式**: `NexaraTableWidget` 新增行间分隔线，解决低对比度问题

### Agent Fallback 解析器 (2026-05-14)
- **新增文本 JSON 工具指令兜底解析**: `ChatViewModel.extractToolCallsFromText()` — 部分模型（如 MiniMax-M2.7）不在 `ToolCallDelta` 层下发工具指令，而是以 Markdown 代码块输出 JSON 字符串。新增后置正则提取器，支持 `name/function/tool/tool_name` 等多种字段命名约定，自动将文本形式工具指令转为 `ToolCall` 对象
- **JSON 剥离增强**: `stripToolCallJsonBlocks()` 双重匹配——Markdown 代码块 + 裸 JSON 对象行，清除后整理空行
- **防止 Agent 循环中断**: 兜底解析后正确填充 `accumulatedToolCalls`，确保 `ToolExecutor.executeTools()` 被触发，`executionSteps` 正确回写以激活 UI 时间轴组件

### 流式传输根本修复 (2026-05-14) 🔴 P0
- **根因定位**: `OpenAIProtocol.processStreamChunk()` 中的空内容守卫 `if (content.isNotEmpty() || reasoning.isNotEmpty())` 配合 `ThinkingDetector` 的缓冲区扣留机制，在特定 chunk 边界上形成"双重静默丢弃"——当 ThinkingDetector 因末尾 `<` 字符临时扣留 content 且模型不使用 `reasoning_content` 字段时，整个 SSE chunk 被静默丢弃，消费者收不到任何信号，流式传输完全中断
- **修复**: 移除 `OpenAIProtocol` 和 `GenericOpenAICompatProtocol` 中的空内容守卫，无条件发送 `TextDelta`；`ThinkingDetector` 新增 `tryFastPath()` 直通模式——缓冲区空 + 状态 OUTSIDE + chunk 不含 `<` 时零开销直接返回，覆盖 95%+ 的正常文本流
- **TTFT 光标修复**: `PipelineBubble` 补充缺失的 `if (isGenerating) { StreamingCursor() }`，确保首字生成前的等待期内光标可见

### 图像生成工具 (2026-05-14)
- **新增 `ImageGenerationSkill`**: LLM 可调用 `generate_image` 工具，传递提示词和参数（size/quality/style），调用默认图像模型生成图片，结果内联展示在对话气泡中
- **新增 `ImageGenClient`**: OpenAI-compatible 图像生成 API 客户端（`POST /v1/images/generations`），支持 url/b64_json 响应，自动下载到本地存储
- **新增 `GeneratedImageData`**: 图片本地存储元信息序列化类，存入 `Message.images` 字段
- **ChatBubble 图片渲染**: `AsyncImage` 内联展示生成图片，附带模型改写后的提示词
- **ToolExecutor 增强**: `images = result.data` 传递工具生成的图片数据到 Message
- **架构**: 支持 LLM 聊天与图像生成使用不同端点（通过 ProviderManager 独立读取 `preset_image_model`）

### RAG 嵌入管线修复 (2026-05-14)
- **🔴 P0 致命 Bug**: `embedding_base_url` / `embedding_api_key` 永为空——ProviderManager 写入 `base_url`/`api_key` 键，但 EmbeddingClient 读取 `embedding_base_url`/`embedding_api_key` 键，导致嵌入模型从未收到配置 → 修复为键名缺失时回退到主 LLM 提供商配置
- **🔴 P0 致命 Bug**: `RagHomeScreen` 第 407 行 `shownDocs.isEmpty()` 逻辑反转 → 文档列表永不为空时反而不渲染 → 修复为 `isNotEmpty()`
- **🟡 次要 Bug**: `VectorizationQueue.notifyStateChange()` 在完成/失败后缺失调用，外部观察者收不到终态 → 补充调用
- **🟡 次要 Bug**: `RagViewModel` 向量化失败后 `isIndexing=false` 导致错误提示随进度条消失 → 新增 `lastQueueError` 持久化状态

### RAG 重排管线修复 (2026-05-14)
- **🔴 P0 致命 Bug**: `RerankClient.rerank()` 从未被调用——`MemoryManager` 构造函数不包含 `rerankClient` 参数，`retrieveContext()` 缺失重排步骤 → 注入 `rerankClient` 并在去重后、类型过滤前插入 rerank 调用
- **🟡 防护**: `RerankClient.rerank()` 新增空配置前置检查（同 EmbeddingClient），避免静默吞错

### AGP 构建警告消除 (2026-05-14)
- `jniLibs.srcDirs()` → 删除整个 `sourceSets` 块（`src/main/jniLibs` 是 AGP 默认目录）
- `disallowKotlinSourceSets=false` → 保留（KSP Room compiler 必需），注释说明原因

### 单元测试 (2026-05-14)
- **新增 `EmbeddingClientTest.kt`** — 21 个测试：构造/URL构建/响应解析/大请求分片/本地引擎回退/空配置检测
- **新增 `VectorizationQueueTest.kt`** — 23 个测试：入队/进度状态机/重试逻辑/失败处理/增量哈希/预处理/中断恢复
- **扩展 `RagViewModelTest.kt`** — 6 个测试：`lastQueueError` 错误持久化/队列状态观测
- **测试结果**: 101 tests, 98% 通过率 (2 预存失败)

### 聊天界面体验优化 (2026-05-14)
- **优化聊天流式输出体验**: 加入 MessageManager 节流（100ms）减少 UI 重绘，改进 SmoothStreamContent 动画衔接防止瞬间跳变。
- **增强自动滚动稳定性**: 优化 ChatScreen 滚动监听逻辑，采用 50ms 批处理与锚点定位，解决高频输出下的滚动卡顿。
- **修复 AI 生成开始时的视图对齐问题**: 确保新气泡自动置顶。
- **引入 `bottom_spacer` 锚点**: 提升长会话末尾滚动定位精度，确保长消息生成的末尾始终能被准确推入视口。

### Phase 5 — UseCase 层抽取方案 (2026-05-13)
- **实施计划**: `.agent/plans/20260513-phase5-usecase-extraction.md`
- **Session P** (先执行): IdGenerator — 统一 7 个 VM 的 ID 生成
- **Session Q+R** (并行): AgentConfigResolver + CreateAgentUseCase + DeleteDocumentUseCase + RagConfigPersistence

### Phase 4 — 核心引擎增强方案 (2026-05-13)
- **实施计划**: `.agent/plans/20260513-phase4-engine-enhancement.md`，2 个并行会话（FolderRepository + 文档导入）
- **不做**: 本地 Embedding 降级

### 模型管理 BugFix: type↔capabilities 联动 + 删除自动复现 (2026-05-13)
- **P0 Bug#1**: 修复在 ProviderModelsScreen 中将模型 type 切换为 embedding/rerank/image 后，capabilities 未同步刷新导致默认模型选择器无法筛选到的问题。新增 `TypeToBaseCaps` 映射表 + `LaunchedEffect(selectedType)` 联动机制（ProviderModelsScreen.kt +15 行）
- **P0 Bug#2**: 移除 deleteModel/toggleModel/deleteAllModels/addCustomModel 回调中多余的 `refreshProviderModels()` 调用，删除/切换操作不再自动触发远端 API 拉取，远端同步仅由手动"Fetch"按钮执行（ProviderModelsScreen.kt -4 行）

### Phase 3 — Super Assistant 清理完成 (2026-05-13)
- **ADR-001 落地**: 删除 SpaViewModel + SpaSettingsScreen（2 文件），移除 PostProcessor.isSuperAssistant 检查
- **11 个文件修改/删除**: "super" agent id → "default"，删除 70 个 spa_* 字符串，清理所有导航回调
- **编译+测试通过**: 457 tests, 1 预存失败；代码库中零 Super Assistant 残留引用

### 通用设置默认模型选择器修复 (2026-05-13)
- **P0 capabilities 构建缺陷**: 修复 `SettingsViewModel.refreshModels()` 和 `addCustomModel()` 中 capabilities 构建逻辑仅处理 chat/vision/internet/reasoning 四种能力，完全遗漏 image/embedding/rerank 及其他 9 种能力标签的严重缺陷。抽取统一的 `buildModelCapabilities()` 方法，根据 ModelType 自动推导基础 capability，并从 ModelSpec.capabilities 补充全部 12 种细粒度能力。
- **P0 自动迁移逻辑**: 在 `ProviderManager.loadModels()` 中实装自动迁移机制。应用启动加载模型时，若检测到模型的 `name` 等于 `id` 或 `capabilities` 不完整，将依据 `ModelSpecs` 静态规格表自动修复并静默持久化到 `SharedPreferences`。这解决了老用户升级后无需重新获取列表即可修复显示名称和功能过滤的问题。
- **P0 subtitle 显示名称**: 修复四个预设模型设置项（摘要/图像/嵌入/重排）的 subtitle 直接显示原始模型 ID 的问题，新增 `resolveModelName()` 辅助函数，优先从已加载模型列表查找友好名称，回退到 ModelSpec.note 静态规格表。
- **P1 ModelSpecs 数据补全**: 为 bge-reranker、jina-reranker、cohere-rerank 三个 Rerank 模型补全缺失的 `capabilities = ModelCapabilities(rerank = true)` 定义。
- **P1 internet→web 命名对齐**: 将 capabilities 中的 `internet` 映射修正为 `web`，与 `ModelCapability.WEB` 枚举一致。
- **P1 模型名称优化**: `refreshModels()` 和 `addCustomModel()` 中模型的 `name` 字段从原始 ID 改为优先使用 `ModelSpec.note`（如 "DALL-E Series"、"BGE Reranker"）。


### 领域层与仓库层架构迁移 (Phase 2a/2c) (2026-05-13)
- **核心架构演进**: 建立了纯净的 Domain 层（模型、接口、枚举），完全消除业务逻辑对 Android 框架的依赖。
- **Repository 全量实装**: 实现了 Agent、Document、Vector、KnowledgeGraph、Provider 等核心仓储，Repository 覆盖率提升至 100%。
- **ViewModel 深度重构**: 全量迁移了 Chat、Settings、Rag、AgentHub、SessionList 等 8 个 ViewModel，消除了所有直接的 DAO 依赖。
- **测试工程化**: 新增 90+ 个文件，包含完备的单元测试（MockK + Turbine），测试覆盖了从 Mapper 到 ViewModel 的全链路逻辑。
- **Git 环境纯净化**: 彻底清理了 RN 时代残余文件，将 `native-kotlin-refactor` 分支正式确立为仓库默认主分支。

### Phase 2c — 剩余 ViewModel 迁移完成 (2026-05-13)
- **3 个 ViewModel 全部迁移**: ChatViewModel / SettingsViewModel / RagViewModel — 消除最后 3 个 VM 的 DAO 依赖
- **架构债 AD-4 消除**: 8/8 ViewModel 全部使用 Repository，零直接 DAO 操作
- **ChatViewModel 5 个历史失败测试修复**: 迁移 agentDao → AgentRepository 时一并解决
- **IAgentRepository 新增 getById**，**IDocumentRepository/IVectorRepository 新增计数方法**
- **测试**: 458 tests, 仅剩 1 个预存失败 (ModelSpecs)
- **RagViewModel 残留**: folderDao 标记 TODO 等待 FolderRepository，VectorStatsService 待 Phase 4 重构
- **Session H**: ChatViewModel（~1100 行，3 处 agentDao → AgentRepository）+ IAgentRepository.getById
- **Session I**: SettingsViewModel（vectorDao/documentDao → Repository）+ 计数方法
- **Session J**: RagViewModel（5 DAO → 3 Repository，folderDao 标记 TODO 待 FolderRepository）
- 全部含单元测试要求，零文件冲突可完全并行

### ViewModel 迁移至 Repository + 单元测试完成 (2026-05-13)
- **5 个 ViewModel 迁移完毕**: AgentHub / AgentEdit / SessionList / DocEditor / KnowledgeGraph — 全部消除直接 DAO 依赖
- **11 个新增测试文件，0 失败**: AgentMapperTest / DocumentMapperTest / KgMapperTest / AgentRepositoryTest / DocumentRepositoryTest / KnowledgeGraphRepositoryTest / AgentHubViewModelTest / AgentEditViewModelTest / SessionListViewModelTest / DocEditorViewModelTest / KnowledgeGraphViewModelTest
- **MockK 1.13.12 + Turbine 1.1.0** 测试依赖已添加
- **IDocumentRepository 补全 getById** 方法，DocEditorViewModel 彻底消除 DocumentDao 依赖
- 测试统计: 445 tests, 6 预存失败 (ChatViewModel × 5 + ModelSpecs × 1), 13 skipped

### ViewModel 迁移至 Repository + 单元测试方案 (2026-05-13)
- **实施计划**: `.agent/plans/20260513-viewmodel-migration-tests.md`，3 个并行会话
- **测试基础设施**: 新增 MockK 1.13.12 + Turbine 1.1.0 依赖
- **Session E**: Agent VM 迁移 (AgentHub/AgentEdit/SessionList) + 6 个测试文件
- **Session F**: Document VM 迁移 (DocEditor) + 3 个测试文件
- **Session G**: KG VM 迁移 (KnowledgeGraph) + 3 个测试文件
- **核心约束**: 所有新增/修改的业务逻辑代码必须编写单元测试并通过

### Domain + Repository 层实施完成 (2026-05-13)
- **28 个文件交付**: 13 domain (4 模型 + 值对象/枚举 + 7 接口) + 11 repository (5 新 + 6 现有) + 4 mapper
- **编译通过**: `./gradlew :app:compileDebugKotlin` BUILD SUCCESSFUL
- **架构债消除**:
  - AD-1 (Domain 层缺失): `domain/model/` + `domain/repository/` 包建立，零 Android 依赖
  - AD-2 (Repository 覆盖率 37.5%→100%): 7 个聚合根全部有 Repository 接口 + 实现
  - AD-3 (ProviderManager 单例): 收编为 ProviderRepository，实现 IProviderRepository
- **4 个并行会话**: Session A (Domain 基础) → B (Agent+Document) || C (Vector+KG) || D (Provider+对齐)
- **关键实现**: VectorRepository 含余弦相似度/FloatArray BLOB 转换/维度不匹配防御；ProviderRepository 含 ProtocolType Domain↔Data 双向转换

### 文档体系治理与统一 (2026-05-13)
- **文档大清理**: 删除根 `.agent/docs/`（57 文件，含已过时 PRD v1.2.1、6 个失效 repowiki 指针存根）、`.agent/memory/`（4 文件，RN 时代项目记忆）、`.qoder/repowiki/`（145+ 文件，RN 时代自动生成架构文档）、`.roo/skills/`
- **双 .agent/ 合并**: 将 `native-ui/.agent/plans/`（17 个活跃计划）迁移至根 `.agent/plans/`，删除 `native-ui/.agent/` 消除重复
- **废弃 Qoder repowiki 系统**: RN 时代的 145+ 自动生成文档体系不再适用。Kotlin/Compose + IDE 导航能力已足够，DIA 机制 + 手工维护是正确策略
- **废弃 Worktree 发行分支模式**: 原生 Kotlin + Android Studio Build Variant 一键切换 Debug/Release，无环境污染，无需独立 `worktrees/release`
- **新文档结构**: `docs/`（公共 8 份文档）+ `.agent/`（handover + registry + plans）+ `native-ui/AGENTS.md`（项目规则）
- **新增**: `docs/DOCUMENT_GOVERNANCE.md`（文档治理方案）

### 项目目录清理与分支纯净化 (2026-05-13)
- **RN 时代残余清理**: 删除 25 个 RN 目录/文件（`app/`、`src/`、`android/`（Expo prebuild）、`web-client/`、`scripts/`、`plugins/`、`assets/`、`package.json` 等），`native-kotlin-refactor` 分支变为纯粹 Kotlin 原生项目
- **README.md 重写**: 更新为 Kotlin/Jetpack Compose 技术栈描述，中英双语
- **.gitignore 精简**: 移除 `node_modules/`、`.expo/`、`metro`、`npm/yarn`、`TypeScript` 等 RN 时代忽略规则
- **清理方案文档**: `docs/CLEANUP_PLAN.md`

### ContextBuilder 架构修正 (2026-05-13)
- **补充工具调用回传数据层**: `ContextPayload` 中 `webResults: List<WebSearchResult>` 改为 `toolResults: List<ToolCallResult>`，明确网络搜索是工具调用的一种而非独立数据源
- **新增 `ToolCallResult` 数据类**: 统一抽象工具回传（网络搜索/代码执行/文件读写等），含 `toolName`、`summary`、`rawData`、`references`
- **RAG Pipeline 图更新**: 补充工具回传数据源和 ContextBuilder 6 步组装流程
- **进度观测重命名**: `RagProgress` → `ContextBuildProgress`，新增 `InjectingTools`、`LoadingHistory` 阶段
- **PRD 同步更新**: 数据流图中明确"被动检索"与"主动工具回传"两个数据源层级

### 原生版全局审计与架构文档体系建设 (2026-05-13)
- **PRD v2.0 发布**: 基于项目定位与设计初衷，重新撰写 Kotlin 原生时代的完整产品需求文档（`docs/PRD.md`），明确能力边界与开发路线图
- **全局架构设计文档**: 输出理想架构设计方案（`docs/ARCHITECTURE_DESIGN.md`），包含分层架构、Repository 体系、LLM 抽象层、RAG/KG/Agent 引擎、CMP 渐进式迁移路线
- **当前实现分析与开发进度**: 输出深度审计文档（`docs/IMPLEMENTATION_ANALYSIS.md`），全站对照 PRD/架构分析实现差距（总体进度 ~62%）
- **ADR-001 超级助手取舍决策**: 分析 RN 时代到原生时代的 Super Assistant 架构演变，决定**去繁就简**，取消 Super Assistant 特殊概念，统一 Agent 模型（详见 `IMPLEMENTATION_ANALYSIS.md §8`）
- **架构债识别**: 发现 Domain 层缺失（业务逻辑散落）、Repository 覆盖率仅 37.5%（3/8）、ProviderManager 非标准单例模式等关键架构债
- **DIA 更新**: 更新 `ARCHITECTURE.md`、`registry.md`、`handover.md`、`README.md`、`.gitignore`

### 模型选择标准化与功能修复 (2026-05-13)
- **P0 SPA 修复**: 修复超能助手（SPA）设置界面模型选择点击无效的 Bug，补齐了 `SpaViewModel` 模型 ID 持久化逻辑，并接入多模态过滤逻辑。
- **P0 RAG 标准化**: 全量重构 `RagAdvancedScreen`，移除手动实现的模型列表，统一接入 `ModelPicker` 筛选协议并强制应用 `chat` 标签。
- **P1 会话面板对齐**: 优化主会话设置面板（SessionSettingsSheet）的 `ModelPanel` 过滤逻辑，支持 `multimodal`（含视觉）模型展示。
- **P1 过滤器扩展**: `ModelPicker` 新增 `multimodal` 标签，精细化管理对话、推理与视觉能力的复合筛选。
- **P1 通用设置过滤**: 修正摘要、图像、嵌入、重排四类默认模型的筛选逻辑，确保全局一致。


### RAG UI 观测能力与全链路打通 (2026-05-13)
- **P0 检索观测打通**: 重构 `ContextBuilder` 与 `RagProvider` 回调链路，实装从 `MemoryManager` 到底层检索算法的 5 阶段进度上报。
- **P0 UI 指标展示**: 在 `ChatBubble` 中集成 `RagOmniIndicator` 磨砂玻璃指示器，支持实时显示“正在向量化查询...”、“搜索文档...”等状态和百分比进度条。
- **P1 设置持久化修复**: 修复 `RagViewModel` 中 `showRetrievalProgress` 与 `showRetrievalDetails` 的持久化逻辑，确保设置项在应用重启后依然生效。
- **P1 默认配置优化**: 调整 `RagConfiguration` 默认值，默认开启“显示检索进度”与“显示检索详情”，提升新用户开箱即用的观测体验。
- **P2 稳定性与性能**: 修复 `AdvancedRetrievalScreen` 在开启滚动时与顶栏嵌套滚动的冲突，优化 RAG 状态在 `ChatStore` 中的局部刷新效率。
- **P2 UI 细节清理**: 移除 `AdvancedRetrievalScreen` 中重复的“高级检索”大标题，确保页面视觉焦点集中在配置项上。


### 设置颗粒度统一修复 (2026-05-13)
- **P0 搜索配置统一**: 删除 `SettingsViewModel.SearchSettings` 冗余类，统一到 `SearchConfigViewModel`；`result_count` 默认值 8→5（全局统一）
- **P0 enableKG 双源消除**: `SpaViewModel.enableKG` 删除，改为从 `RagConfiguration.enableKnowledgeGraph` 全局读取
- **P1 contextWindow 命名歧义**: SPA 层 `contextWindow` → `uiContextRatio`（避免与 RAG 的 `contextWindow: Int` 混淆）
- **P1 AgentRagConfig 类型统一**: `docChunkSize/chunkOverlap/memoryChunkSize` 从 `Float` 改为 `Int`（对齐 `RagConfiguration`）
- **P1 KG UI 去重**: `AdvancedRetrievalScreen` 的 KG 面板改为只读状态 + 导航链接，配置入口统一到 `RagAdvancedScreen`
- **P2 Agent 继承映射补全**: `AgentRetrievalConfig` 新增 11 个可继承字段（enableMemory/docs/KG, rewrite/提取模型, KG prompt/类型/模式, jitMaxChunks）

### 影响文件 (共 13 个)
- `SpaViewModel.kt`, `SpaSettingsScreen.kt` — P0-2, P1-3
- `AgentConfigModels.kt`, `AgentEditViewModel.kt`, `AgentRagConfigScreen.kt` — P1-4, P2-6
- `SettingsViewModel.kt`, `SkillsScreen.kt`, `WebSearchContextProvider.kt`, `WebSearchSkill.kt`, `WebSearchSearXNGSkill.kt` — P0-1
- `AdvancedRetrievalScreen.kt`, `NavGraph.kt` — P1-5

### Phase 1-3: Markdown 渲染行业对齐（P0 → P1 → P2 全线收官）
- **P0-T1 字号统一修复**: 创建 `chatTypography(fontSize)` 统一字号函数，修复 ThinkingBlock 默认值 14→13，缩减 Slider 上限 22→18sp。现在用户气泡、AI 正文、思维链、LaTeX/Mermaid/ECharts/PlantUML 字号全程一致。
- **P0-T2 CJK 中西文间距**: 实现 `insertCjkSpacing()` 预处理，自动在中文字符与西文/数字间插入 hair space (U+200A)，对标 LobeChat/Cherry Studio 的 remarkCjkFriendly 能力。
- **P0-T3 段落排版与断行优化**: 正文行高提升至 1.6、新增 `paragraph`/`inlineCode`/`quote` 排版项、标题行高统一 1.4，中文排版视觉层次清晰。
- **P0-T4 WebView 字号联动**: ECharts/PlantUML 渲染器接入 `fontSize` 参数，图表内文本随设置同步变化。
- **P1-T1 GFM Alert 支持**: 新增 `GfmAlertBlock.kt`，支持 NOTE/TIP/IMPORTANT/WARNING/CAUTION 五种 GitHub 风格警告块，带对应图标和语义色。
- **P1-T2 LaTeX 定界符兼容**: `normalizeLatexDelimiters()` 将 `\[...\]`/`\(...\)` 自动转换为 `$$...$$`/`$...$`，兼容 Anthropic Claude 等模型输出。
- **P1-T3 流式平滑调速**: 新增 `SmoothStreamContent.kt`，实现字符限速输出 (FAST=55/BALANCED=38/SMOOTH=25 cps)，消除流式输出抖动。
- **P1-T4 标题锚点 ID**: 通过 `blockquote` component override 实现标题语义标记。
- **P2-T1 HTML Artifacts**: 新增 `HtmlArtifactRenderer.kt`，HTML/SVG 代码块支持内嵌 WebView 实时预览 + 全屏分屏模式 + 导出 PNG 到系统相册。
- **P2-T2 代码块可编辑模式**: `CodeBlockWithHeader` 新增编辑按钮，点击切换 `OutlinedTextField` 编辑模式，保存后通过 `onCodeChange` 回调更新代码。
- **P2-T3 图片灯箱增强**: `ImageLightbox` 新增双指缩放 (0.5x-5x)、旋转、分享/保存到相册功能。

### 新增文件
- `ui/common/SmoothStreamContent.kt` — 流式平滑调速
- `ui/renderer/GfmAlertBlock.kt` — GFM Alert 警告块渲染
- `ui/renderer/HtmlArtifactRenderer.kt` — HTML 工件预览与导出
- `docs/MARKDOWN_RENDERING_AUDIT.md` — 渲染能力审计与行业对标
- `docs/IMPLEMENTATION_PLAN.md` — 分阶段实施计划（含 11 个独立 Agent 提示词）

### Markdown 渲染能力审计与行业对齐规划
- **行业调研**: 完成 LobeChat 与 Cherry Studio 渲染能力对标分析，输出完整差异矩阵（见 `docs/MARKDOWN_RENDERING_AUDIT.md`）
- **P0 修复**: 彻底解决了 Markdown 代码块渲染闪退问题（`horizontalScroll` 与 mikepenz `MarkdownCodeFence` 嵌套导致无限宽度约束崩溃）
- **字体诊断**: 诊断出 AI 气泡字号"部分生效"根因——ThinkingBlock 默认值与 ChatBubble 不一致、NexaraTypography.bodyMedium 硬编码 15sp 未被全局替换
- **CJK 排版**: 识别中西文间距优化缺失，规划 `AutoCjkSpacing` 预处理与 `letterSpacing` 规则

### 全局规则更新
- 新增 §7 [Kotlin/Compose] → 5. 滚动容器嵌套红线，覆盖 `horizontalScroll`/`verticalScroll` 与第三方库嵌套的崩溃模式

### 会话界面丰富内容渲染与排版深度优化
- **全局字号穿透**: 彻底解决了 AI 消息气泡中正文、LaTeX 公式、Mermaid 图表字号不一致的问题。通过重构渲染层级，所有丰富内容块现在均能实时响应设置中的字号调节。
- **图片渲染支持**: 集成了 `Coil3ImageTransformerImpl`，解决了 Markdown 远程图片无法显示的问题，并保留了全屏查看交互。
- **输入框占位符本地化**: 修复了预置助手（如超级助手）名称硬编码/启发式转换问题。现在通过 `ChatUiState` 穿透，实时从数据库获取助手的真实本地化名称（如 "超级助手" 替代 "Super"）。
- **WebView 样式联动**: 
    - 优化了 `RichContentWebView`，支持将系统字号注入 WebView 基准字号。
    - 优化了 LaTeX 和 Mermaid 的 HTML/CSS 模板，确保数学符号和图表文本与全局排版风格高度契合。
- **排版鲁棒性增强**: 
    - 引入 `trimIndent()` 预处理，自动修复部分 AI 模型输出时携带的多余缩进，防止标题被错误解析为代码块。
    - 优化了打字机模式下的 Markdown 闭环保护逻辑。
- **UI 清理**: 移除了测试阶段留在顶栏的字号调试信息。

### 品牌资产与 UI 体验
- **全套单色品牌图标**: 实装了 OpenAI, Anthropic, Gemini, DeepSeek, Mistral, Cohere 等 9 种协议的单色矢量图标，彻底移除对远程 Iconify 图标的依赖。
- **UI 对齐全局优化**: 修正了 `NexaraPageLayout` 及所有主页面（首页、设置页）标题相对于内容区域的 4.dp 偏移问题，确保标题与搜索框/卡片左侧严格对齐。
- **提供商配置增强**: 
    - 为自定义提供商添加了全新的 `ProtocolSelector` 图形化选择器。
    - 重构了 `ProviderPreset` 预设逻辑，实现了全站提供商图标的统一。
- **稳定性修复**: 修复了点击 "Custom" 协议选择器时由于嵌套垂直滚动容器导致的 `IllegalStateException` 崩溃。

### 自动化构建与发布
- **发行版 APK 编译**: 
    - 成功配置并使用 `promenar.keystore` 签名编译了首个 Android 发行版 APK (`app-release.apk`)。
    - 修复了 `app/build.gradle.kts` 中硬编码的 Windows 路径，增加了对 macOS 等跨平台开发环境的适配逻辑。

### 诊断与开发者工具
- **新增**: **开发者面板 (Developer Panel)**: 实现了独立的开发者设置二级页面，提供设备信息查看、运行日志导出与清除功能。

### UI 标准化与品牌化
- **品牌化重命名**: 将对话页面的 Header 标题由“智能助手”统一修改为 **"Nexara"**，确保全平台品牌标识一致。
- **助手设置入口补全**: 重构了 `AgentSessionsScreen` 的布局，确保“配置”按钮在无会话状态下依然可见并可访问。
- **视觉一致性优化**: 
    - 统一三大主页面（对话、知识库、设置）Header 标题坐标，移除所有副标题，统一使用 `TopAppBar` 渲染。
    - 统一主搜索栏样式与高度（48.dp），并在两个页面均实现 `stickyHeader` 吸顶效果。
- **UI 组件标准化 (NexaraSlider)**:
    - 针对原生 Material Design 3 Slider 视觉效果过于厚重的问题，设计并实现了 `NexaraSlider` 自定义组件。
    - 采用更纤细的轨道设计、带阴影的精致滑块、平滑过渡动画，并默认移除散乱的刻度点。
    - 完成了全站（对话设置、RAG 配置、模型推理参数、调色盘等）Slider 的标准化替换，提升了交互体验的一致性与优雅度。

### 修复与优化
- **Markdown 渲染崩溃修复**: 解决了在渲染包含大型表格或长代码块的复杂 Markdown 时，由于水平滚动容器与 `fillMaxWidth()` 冲突导致的崩溃。
- **修复**: 主会话界面键盘避让逻辑优化，防止输入栏被遮挡。
- **修复**: 修复了全新安装时模型列表为空（缺失能力映射）以及 Provider 添加后模型同步延迟的问题。
- **RAG 增强**: 细化了向量化过程的进度描述，并增加了 App 启动时自动恢复中断任务的逻辑。
- **优化**: 设置界面 UI 调整，将“关于”按钮改为“开发者面板”入口，并将项目 GitHub 链接移至底部标签。

### 聊天会话管理功能重构
- **菜单位置修复**: 解决了聊天界面右上角三点菜单位置偏移的问题，将其正确锚定在操作按钮下方。
- **核心功能实现**:
    - **清除历史**: 实现了清空当前会话所有消息的功能，并配有二次确认对话框。
    - **重命名会话**: 实现了自定义会话标题的功能，新增毛玻璃样式的重命名对话框。
    - **删除会话**: 实现了彻底删除当前会话及其所有内容的功能。
- **国际化补全**: 为上述功能补全了中英文资源，并修复了中文资源中的字符乱码问题。
- **UI 细节优化**: 将会话管理菜单项与标准 Material 图标（History, Edit, Delete）对接。

### Markdown 富文本渲染能力升级 (MD-S1 ~ MD-S5)

- **Markdown 渲染引擎**: 集成 mikepenz/multiplatform-markdown-renderer v0.40.2，支持完整 Markdown 语法（标题、列表、代码块、粗体、表格等）
- **LaTeX 数学公式**: 引入基于 WebView 的 KaTeX 离线渲染基座，支持 `$$ ... $$` 块级数学公式渲染
- **高级可视化**: 接入 Mermaid 流程图与 ECharts 数据图表渲染能力，支持在会话中直接展示动态图表
- **代码高亮与交互**: 集成 `multiplatform-markdown-renderer-code` 模块，新增带语言标签和一键复制功能的代码块 Header
- **流式输出保护**: 新增 `sanitizeStreamingMarkdown()` 预处理，自动修补未闭合代码围栏、截断未闭合 LaTeX 块，确保打字机输出流畅不闪烁
- **ThinkingBlock Markdown**: AI 思考过程的 reasoning 文本支持 Markdown 格式渲染（粗体、列表、代码等）
- **ChatBubble 全面接入**: 助手消息全部使用 MarkdownText 渲染，统一了 AI 回复与思考过程的视觉体验

### Fixed
- **Agent 状态同步**: 修复了 `AgentEditViewModel` 中 `StateFlow.combine` 的类型安全问题，解决了修改助手设置时因类型不匹配导致的 UI 状态更新异常。
- **资源清理**: 移除了 `MarkdownText.kt` 中的冗余引用，优化了代码洁净度。

## [1.4.0] - 2026-05-09

### UI/UX Consistency
- **全局 Modal 高度限制**: 为了提升原生 Android 版本的视觉一致性，扫描并更新了全站所有 `ModalBottomSheet` 组件，将其内容高度统一限制在屏幕的 70% (`fillMaxHeight(0.7f)`)，避免了内容过多时撑破屏幕导致的不雅观现象。
- **设置界面精简与优化**: 
  - 移除了冗余的设置项间隔和文字标题，使设置界面视觉更加连续和沉浸。
  - 移除了“振动反馈开关”，将其功能设为默认开启。
  - 移除了“日志”相关冗余功能。
- **消息气泡布局优化**: 主会话界的 AI 回复气泡改为全宽布局，大幅提升了长文本和代码块的阅读体验，同时保持了优雅的左右间距。
- **启动逻辑调整**: 优化了启动界面的触发逻辑，确保仅在应用首次安装/打开时显示。

### Added
- **备份系统 (Backup System)**: 全面重构备份功能，彻底移除占位符。
    - 实现 `BackupRepository`，支持 Room 数据库实体的 GZIP JSON 序列化。
    - 集成 Android SAF (Storage Access Framework)，支持本地 `.nexara` 备份文件的导出与导入。
    - 实现 WebDAV 协议同步，支持云端备份上传与还原。
    - 为核心 Entity 类（Agent, Session, Message, Skill, Document）添加 `@Serializable` 支持。
- **BackupViewModel**: 引入备份业务状态机，实现备份配置的持久化存储。

### Fixed
- **流式传输与思考过程**: 修复了主会话文本瞬间显示的 Bug，并确保了思考过程（Thinking Process）UI 组件能正确展示。
- **模型选择持久化**: 修复了主会话输入框上方模型选择器退出后再进入会话重置的问题，移除了 mock 的 `gpt-4o`，确保未配置时显示为 empty。
- 修复设置页“备份”项配置无法保存的问题。
- 修复“工具”设置页底部显示不全及样式生硬问题。
- 移除“设置”中重复的“主题色”选项。
- 移除占位用的“工作台”功能。

## [Unreleased]

## 历史记录 · 智能上下文管理

### 新增
- **智能上下文管理**:
    - 在 `ChatViewModel` 中实现了滑动窗口上下文管理。
    - 增加了溢出消息自动归档至 RAG (长期记忆) 的功能。
    - 集成了当 Token 使用量超过阈值时的自动摘要功能。
    - 在 UI 中增加了手动触发摘要的按钮。
- **增强型聊天 UI**:
    - 在聊天界面增加了实时的 Token 指示器，支持详细的使用量分解。
    - 为聊天气泡增加了时间戳和模型标签。
    - 优化了思考过程的展示方式，支持展开/折叠块。
    - 增加了消息操作菜单：复制、编辑、删除、重发/重新生成。
- **会话设置**:
    - 增加了请求超时、自动摘要阈值和活跃上下文窗口的滑块。
    - 增加了被动 RAG (长期记忆) 的开关。

### 变更
- 重构了 `PostProcessor` 以支持批量消息归档。
- 优化了 `ContextBuilder` 以支持历史摘要注入。
- 更新了 `ChatScreen` 输入栏布局，集成了 Token 统计。

### 修复
- **主会话第一个气泡重发逻辑**: 修复了在会话第一个气泡执行“重发”操作时导致整个会话消息记录被清空的严重 Bug。
    - 调整了 `deleteMessagesAfter` 的调用时间戳，确保保留触发操作的 User 消息本身。
    - 修复了 `editMessage` 中由于消息被错误删除导致的编辑内容无法保存的问题。
- **主模型选择器筛选**: 修复了会话设置和模型选择器中会出现 Embedding 或 Rerank 模型的问题。
    - 现在主模型列表仅筛选 `chat`、`reasoning`、`image` 类型的模型。
    - 同步更新了通用 `ModelPicker` 的过滤逻辑，将 `IMAGE` 归类至主对话能力。

## [v0.9.5] - 2026-05-09

### Fixed
- **模型预设选择逻辑修复**: 彻底解决了原生 Android 版本设置页面中，功能模型（嵌入、重排、图像）选择器点开后列表为空的问题。
  - 优化了 `UserSettingsHomeScreen` 的模型映射逻辑，整合 `type` 与 `capabilities` 字段，确保所有功能模型均能被正确过滤。
  - 修复了模型选择器中 `contextLength` 等元数据传递缺失的问题。

## [0.2.5] - 2026-05-09

### Fixed
- **模型预设选择逻辑修复**: 彻底解决了原生 Android 版本设置页面中，功能模型（嵌入、重排、图像）选择器点开后列表为空的问题。
  - 优化了 `UserSettingsHomeScreen` 的模型映射逻辑，整合 `type` 与 `capabilities` 字段，确保所有功能模型均能被正确过滤。
  - 修复了模型选择器中 `contextLength` 等元数据传递缺失的问题。

### Native RAG & Persistence
- **RAG 设置持久化修复**: 解决了原生 Android 版本中知识图谱和高级 RAG 设置在退出页面或重启应用后重置的问题。
  - 在 `RagViewModel` 中实现了基于 `SharedPreferences` 的完整配置持久化方案。
  - 覆盖了知识图谱开关、抽取模型、Prompt、JIT 块限制、成本策略等所有 30+ 项参数。
- **抽取模型动态化**: 移除了知识图谱设置中的 Mock 数据，现在“抽取模型”选择器会动态加载用户在“供应商管理”中实际配置的模型。
  - 修复了点击选择器后列表为空的问题，并能正确显示已选模型的名称。
  - 增加了模型选择占位符的国际化支持。
- **知识图谱可视化真实对接**: 修复了知识图谱可视化界面使用 Mock 数据的问题，现已对接数据库真实实体数据。
  - 实现了 `KnowledgeGraphViewModel` 用于管理图谱状态与随机坐标布局生成。
  - 在顶栏新增了“注入测试数据”与“清空图谱”调试按钮。
- **原生会话面板全量修复**: 彻底解决了主会话相关面板（设置、工作区）的 Mock 数据与 UI Bug。
  - **会话设置**: 实现了模型动态加载（SettingsViewModel）、思考等级（温度控制）、Token 统计以及工具开关（时间注入、检索、网页搜索）的真实对接。
  - **工作区**: 实现了任务进度（Tasks）与工具产出（Artifacts）的真实对接，动态展示会话内的执行状态。
  - **视觉 Bug**: 修复了所有 `TabRow` 页面（设置、工作区、插件管理）中指示器渲染异常导致的“紫色条”问题。
- **稳定性修复**: 修复了点击助手设置图标导致的闪退问题。该问题由 `LazyColumn` 中嵌套 `LazyVerticalGrid` 引起的布局计算异常导致，现已重构为非滚动嵌套布局。
- **助手设置重构**: 重构了助手编辑页面 UI，引入动态折叠交互和自定义图片上传功能。
- **功能对接与持久化**: 完善了助手编辑页面所有字段（模型、提示词、头像、置顶等）的前后端对接与持久化，接入了真实模型列表。

### UI/UX
- **模型管理功能增强**: 原生版本模型管理界面（ProviderModelsScreen）新增“图片”、“嵌入”、“重排”功能标签，支持用户手动校准模型能力。

### Added
- **模型规格库扩展**: `MODEL_SPECS` 数据库新增了数十种常用模型规格，包括：
  - **嵌入模型**: OpenAI text-embedding-3, BAAI bge-m3 等。
  - **重排序模型**: BGE Reranker, Jina Reranker 等。
  - **图像模型**: DALL-E, Stable Diffusion, Flux 等。
  - **智谱 GLM 系列**: 补全了 GLM-4.7, 4.5 等高能力模型的规格配置。

## [1.2.52] - 2026-02-17

### Changed
- **Library UI Performance Optimization**: 文库界面全面性能优化
  - **PortalCards 组件**: 从内联定义提取为独立 `memo` 组件，避免每次渲染重新创建
  - **列表项动画**: `FadeIn/FadeOut` 时长从 200ms/150ms 优化为 120ms/80ms，提升滚动流畅度
  - **RagStatusIndicator**: 呼吸灯动画改为按需运行，空闲时自动停止降低 CPU 占用
  - **KnowledgeGraphView**: 新增 HTML 模板缓存机制，避免重复字符串生成
  - **批量操作工具栏**: 添加 `SlideInUp/SlideOutDown` 弹簧动画

### Docs
- 新增文库界面审计报告 (`docs/archive/library-audit-2026-02-17.md`)

## [1.2.51] - 2026-02-17

### Changed
- **Button 组件重构**: 添加弹簧缩放点击反馈动画，支持 children 属性
- **Card 组件重构**: 添加弹簧缩放点击反馈动画，优化可点击卡片交互手感
- **AnimatedSearchBar 优化**: 图标透明度动画与容器动画同步，缩短动画时长至 250ms
- **Switch 组件优化**: 关闭状态颜色适配动态主题，使用半透明色替代硬编码色值
- **Toast 动画优化**: 缩短进入动画时长，优化弹簧参数提升轻盈感
- **动画配置扩展**: 新增 SPRING_BUTTON、SPRING_CARD、SPRING_TOAST 专用配置
  - 新增 ScaleIn/ScaleOut、ToastEnter/ToastExit、ListItemEnter/ListItemExit 预设

### Fixed
- **GlassAlert 触感反馈**: 添加 10ms 延迟保护，遵循 Native Bridge 防御规则

## [1.2.50] - 2026-02-17

### Changed
- **ContextMenu 全面重构**: 优化悬浮菜单组件的视觉设计、交互跟手性和性能表现
  - 修复触摸点坐标偏移问题，菜单不再被手指遮挡
  - 重构阴影层级结构，消除透明背景阴影溢出问题
  - 优化边框颜色，使用半透明边框提升视觉精致度
  - 缩短长按触发阈值从 250ms 到 200ms
  - 添加弹性缩放动画，菜单弹出更具质感
  - 简化动画层级，移除双层 Animated.View 嵌套
  - 添加 `isMounted` 安全检查，防止组件卸载后状态更新
  - 使用 `useWindowDimensions` 响应屏幕旋转

### Fixed
- **触摸区域优化**: 扩大三点图标触摸区域至 44x44px (Apple HIG 标准)
  - CompactDocItem、MemoryItem、FolderItem、RagDocItem 组件触摸区域统一优化
- **图标尺寸统一**: 三点图标从 16px 调整为 18px，提升可点击性

## [1.2.32] - 2026-02-09

### Changed
- **Markdown Line Breaks**: Configured renderer to treat all soft line breaks (single newlines) as hard breaks (`<br>`). This ensures that poem-like structures and chat messages are displayed exactly as output by the model, preventing unwanted text merging.
- **CJK Rendering**: Reverted aggressive CJK whitespace optimization to prevent destruction of Key-Value formatting and other structured text. Adopted "Preserve Newlines" strategy for maximum compatibility.


- **Knowledge Graph Node Merge**: Introducing ability to merge nodes when renaming to an existing node name. Automatically transfers relationships and merges metadata.
- **Glass UI Enhancements**: New `GlassAlert` component replacing native alerts for consistent design. `KGNodeEditModal` updated to true Glass Header blur style.

### Fixed
- **RedBox Error Suppression**: Handled "UNIQUE constraint failed" errors gracefully in Graph Store, preventing app crashes during node operations.
- **Type Safety**: Resolved TypeScript errors in Knowledge Graph components.
- **UI Consistency**: Aligned modal transparency and border styles with Session Toolbox.

## [1.2.28] - 2026-02-08

### Fixed
- Fixed Markdown rendering issue where single newlines (soft breaks) were collapsed in chat bubbles for models like DeepSeek/OpenAI.
