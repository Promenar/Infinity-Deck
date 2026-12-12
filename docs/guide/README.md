# Infinity Deck 使用指南

本目录是 **Infinity Deck** 仓库与官网文档中心的单一事实源。首页只呈现核心能力与快速上手路径，全部功能说明、使用方式与技术边界按专题拆分如下：

| 专题 | 涵盖内容 |
|---|---|
| [安装、升级与数据迁移](install-and-upgrade.md) | 系统要求、APK 与 SHA-256 校验安装、侧载版与 Play 版差异、跨设备一键扫码同步与加密备份 |
| [模型提供商、多协议路由与本地推理](models-and-providers.md) | BYOK 多协议接入、OpenRouter OAuth、媒体协议路由、公网/Tailscale 分组、端侧 GGUF 推理与用量监控 |
| [智能体、多步计划与后台自动化](agents-and-workflows.md) | 对话型与智能体型、任务计划卡、子代理并行、分支会话、异步交互与保密输入、后台保活、定时任务、技能包与 MCP |
| [影视短片制作面板与多模态创作](creative-studio.md) | 七大制片阶段（总览/剧本/资产/分镜/出片/后处理/剪辑）、视觉资产一致化、变更对照审批、ComfyUI 与 FFmpeg 管线 |
| [离线录音听写、声纹识别与混合知识库](recording-and-knowledge.md) | Sherpa-ONNX 离线流式听写、说话人分段与声纹库、热词加权、三模式纪要整理、问资料混合检索、知识图谱与主动记忆 |
| [工作台细节与交互设计](workspace-craft.md) | 多角色跑团剧场、会话状态面板（StateBoard）、交互画布与多屏原型、防误触口袋触摸锁、聊天壁纸工作室、`.idpet` 会话宠物与折叠屏三栏自适应 |
| [执行环境与网络连接](execution-environments.md) | 免 Root Alpine Linux 与 PTY 终端、内置 Tailscale 与 Alpine 无感接入、内置用户态多协议代理、SSH/SFTP、Agent 浏览器、隔离脚本与 Termux |
| [工作区、Git 检视器与远程目录挂载](workspaces.md) | 统一「资源」管理器、三类本地工作区、Git 检视器与多 Worktree、SFTP 远程目录挂载与传输管理器 |
| [密钥存储、隐私边界与开源合规](security-privacy.md) | Android Keystore、防截屏保密输入卡、加密备份、跨设备同步 TLS 保护、分级执行保护、脱敏诊断与 GPL-3.0 |
| [开发构建、测试门禁与发行流程](development.md) | 环境前提、多核并行测试与截图校验、本机签名出包、GitHub Release 文案规范与 ADB 脱敏调试桥 |

其它参考文档：[仓库首页](../../README.md) · [系统架构](../ARCHITECTURE.md) · [发行渠道构建](../distribution-builds.md) · [GitHub Release 文案规范](../release-notes-style.md) · [完整更新日志](../../CHANGELOG.md)
