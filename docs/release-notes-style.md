# GitHub Release 发布说明编写规范

本规范约束 **Infinity Deck** 所有面向用户的 GitHub Release 正文（`docs/release-notes/v<versionName>.md`）。

工程级变更记录继续保留在仓库根 [CHANGELOG.md](../CHANGELOG.md)，用于研发回溯、架构审计与官网完整历史归档；GitHub Release 则只面向下载和升级安装包的用户，用简短、克制、可读的中文讲清“这一版装上之后有什么实际变化”。

---

## 1. 篇幅与结构

- **篇幅控制**：常规版本正文控制在 **150–450 字**（约 3–8 条要点）；跨多个大功能的里程碑版本不超过 **600 字**。
- **跨公开版本合并（必检）**：正式对外推送 GitHub Release 前，必须先核对上一公开 GitHub Release 标签（`gh release list --limit 3` 或 `.agent/registry.md`）。若自上一公开版以来跨越了多个仅本地装机的内部版本（例如 `v0.82.0-beta → v0.87.1-beta`），本版 `docs/release-notes/v<versionName>.md` **必须汇总自上一公开版以来的所有用户可见新功能、体验优化与重要修复**（按里程碑上限 ≤ 600 字），不得只写最后一个补丁版本的局部修复；`CHANGELOG.md` 仍保持各版本独立的工程记录小节。
- **固定分段（按需保留，无对应改动时直接省略空节）**：
  - `### 新功能`：用户可以直接打开、开启或使用的新能力。
  - `### 体验优化`：界面布局、速度、稳定性、可读性或交互细节的可见改进。
  - `### 问题修复`：用户曾可能遇到的异常、报错或兼容性修复。
  - `### 升级说明`：仅在存在权限变动、模型重下、配置迁移或渠道差异时填写。
- **条目写法**：每条不超过两行；先说用户可感知的结果，再补充必要前提（例如仅限侧载版、折叠屏内屏或特定 Android 版本）。
- **安装包清单**：APK 文件名、渠道与 SHA-256 校验表由 `.github/workflows/release.yml` 自动追加，不要在正文中手写。

---

## 2. 禁止出现的内容

面向用户的 Release 正文不得包含以下内容（`scripts/ci/release-metadata.py` 会在读取 `docs/release-notes/v<versionName>.md` 时自动拦截）：

1. **源码路径与文件名**：如 `.kt`、`.ts`、`.tsx`、`.py`、`.xml`、`.gradle`、`native-ui/` 等。
2. **内部实现标识符与设计系统代号**：如内部类名、工具原始 ID、框架 API（`RenderEffect`、`graphicsLayer`、`ViewModel`、`Room Flow`、`labelMedium`、`bodySmall` 等），以及仅供内部设计文档使用的视觉与概念黑话（`熏黑玻璃`、`黑曜石`、`光轨胶囊`、`暗室光学`、`方案 C`、`工程甲板`、`逐条审批` 等）。
3. **夸张与空洞的宣传词**：如 `史诗级`、`革命性`、`颠覆性`、`全面重构`、`彻底重构`、`全站治理`、`零延迟闭环`、`震撼`、`极致体验`、`全面飞跃` 等。
4. **纯研发内部事务**：单元测试增补、CI 流水线重构、截图基线更新、静态门禁调整、仓库文档排版等对安装包用户无直接感知的条目。

---

## 3. 文件位置与自动提取规则

- 发版升版本时，在 `docs/release-notes/v<versionName>.md` 写入本版面向用户的发布说明，同时继续维护 `CHANGELOG.md` 对应 `## [<versionName>] - YYYY-MM-DD` 工程记录。
- `.github/workflows/release.yml` 在版本校验与发布阶段均以 `--check-style` 运行 `scripts/ci/release-metadata.py`：
  1. 存在 `docs/release-notes/v<versionName>.md` 时优先采用该文件，并强制校验公开文案规范（违规直接阻断发版）；
  2. 若缺失对应文件，会回退读取 `CHANGELOG.md` 中精确匹配的 `## [<versionName>]` 小节并同样执行 `--check-style` 校验，因此包含源码路径或超长的工程级 `CHANGELOG` 会被 CI 自动拦截，防止误发冗长工程日志。
- 本地预检命令：

```bash
python3 scripts/ci/release-metadata.py --check-style --notes /tmp/release-notes.md
```

---

## 4. 改写示范（以 `v0.87.0-beta` 为例）

### 避免这样写（工程提交堆砌 + 内部术语）

> 全站三大前端专题治理：重构 `InfinityButtons.kt` 与 170+ 组件落地「微光暗夜光轨胶囊」零实时模糊方案 C，解除 `UniformRowHeight` 76dp 传染膨胀并清零 13 个页面 `SectionGap`，修正 `labelMedium`(12sp) 与 `bodySmall`(13sp) 字号倒挂……

### 推荐这样写（清晰、克制、用户视角）

```markdown
### 体验优化

- 统一全站按钮、弹窗与列表项样式，收紧设置页和卡片里的多余留白，窄屏与大字号下阅读更紧凑。
- 精简各页面的提示文案，去掉界面里直接露出的内部编号、文件字节数等技术字段，并补齐此前遗漏的中英文翻译。
- 修正部分卡片标题小于说明文字的字号问题，主次信息更容易一眼分辨。
```
