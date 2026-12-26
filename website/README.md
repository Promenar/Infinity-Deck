# Infinity Deck 官网

产品官网，静态站点，线上地址 <https://infinityware.work>。默认以简体中文（`/`）发布并附带主流浏览器语言检测回落逻辑；`/en/` 保留轻量英文说明与中文入口桥接。

## 技术栈

- [Astro](https://astro.build) 静态生成，输出纯 HTML、CSS 与原生 TypeScript 脚本。
- [marked](https://marked.js.org) 在构建期直接读取仓库根的 `docs/guide/*.md`（十篇专题指南单一事实源）、`docs/release-notes/v<版本>.md` 与 `CHANGELOG.md`。
- 零第三方字体与 CDN 依赖；全站支持零 CDN `⌘K` 即时检索与实机截图全清灯箱。
- 首页首屏采用原生 WebGL2 4-Level HDR 织光丝带引擎（`src/scripts/silk-ribbon.ts`），支持点击/按钮在 `∞` 丝带与字标间形态切换，并在页面隐藏、滑出首屏或 `prefers-reduced-motion` 时自动休眠。
- 首页和下载页共用「光匣」。点击图标切换 APK 与 DMG 预览，悬停或聚焦下载链接时同步选中对应平台。下载仍由链接直接触发。校验纹路由当前安装包的 SHA-256 逐位生成，复制时局部点亮。核对安装包请使用完整校验值。
- 下载区进入视口才初始化 WebGL2。离屏或页面隐藏时停绘，减少动态时显示静帧，图形上下文不可用时保留原图标。热更新只提供校验文件时，预览隐藏旧摘要和刻线，校验区改用新版文件链接。

## 目录

| 路径 | 内容 |
| --- | --- |
| `src/layouts/Base.astro` | 全站顶栏、移动端抽屉、`⌘K` 搜索弹窗、截图灯箱与页脚 |
| `src/views/` | 首页（`Home`）、三栏文档中心（`Docs`）、版本演进与实机画廊（`Changelog`）、下载页（`Download`）、404 与英文桥接页（`EnglishNotice`） |
| `src/pages/` | 静态路由入口（含 `/docs/[slug]/`、`/guides/[slug]/` 旧链接迁移与 `sitemap.xml.js`） |
| `src/components/DownloadPanel.astro` | 下载台（首页与下载页共用，加载后自动检测 GitHub 最新 Release） |
| `src/scripts/package-preview.ts`、`src/scripts/package-glass.ts`、`src/lib/package-etch.mjs` | 光匣交互与生命周期、玻璃层片着色器、校验刻纹映射 |
| `src/lib/docs.mjs` | 十篇 `docs/guide/*.md` 解析、目录提取、链接改写与 `⌘K` 搜索索引生成 |
| `src/lib/` | 资源哈希版本化（`asset.mjs`）、更新日志解析（`changelog.mjs`）与 Release 读取（`release.mjs`） |
| `src/data/gallery.mjs` | 7 大实机工作流画框、4 项日常交互细节、16 张 `v0.87.0-beta` 画廊与历史里程碑归档配置 |
| `src/data/release-snapshot.json` | 构建时读不到 GitHub API 时使用的 Release 回退快照 |
| `src/scripts/` | 客户端脚本：首屏 WebGL2 织光丝带（`silk-ribbon.ts`）、全站交互（`site.ts`）、下载区热更新（`download.ts`） |
| `public/media/v087/` | OPPO Find N5 `v0.87.0-beta` 全新脱敏实拍图（16 张 WebP，无圆角裁边遮挡） |
| `public/media/archive/` | 历史版本里程碑快照（`v061/`）与历史宣传片封面；大体积 `.mp4` 影片不进 Git，发布构建前从本地 `promo/` 同步 |
| `public/pets/` | 下载页托管的 `.idpet` 会话宠物包与缩略图，登记在 `src/data/pets.mjs` |
| `skills/` & `public/skills/` | 官方技能源目录及由 `scripts/build-skills.mjs` 生成的 ZIP 与 `index.json` |
| `public/_headers` | Cloudflare Pages 缓存与安全响应头 |

## 本地开发

需要 Node.js 22.23.4 或更高版本（Cloudflare Pages 按 `.node-version` 使用 Node 24）。

```bash
cd website
npm ci
npm run dev       # http://localhost:4321
npm test          # 运行 30 项站点、文档、画廊、宠物、技能与 sitemap 单测
node scripts/build-skills.mjs # 重新打包官方技能目录和压缩包
npm run snapshot  # 用 GitHub 最新 Release 刷新 src/data/release-snapshot.json
npm run build     # 输出静态站点到 dist/
npm run preview   # 本地预览 dist/
```

构建时会请求 GitHub API 读取最新 Release；设置 `GITHUB_TOKEN` 可避开匿名限流，失败时自动回退到 `src/data/release-snapshot.json`。页面加载后，`src/scripts/download.ts` 会在浏览器端再查一次最新 Release 并就地替换下载地址。

## 媒体与宣传片同步

- `public/media/v087/*.webp`、`public/media/archive/v061/*.webp` 与 `*-poster.webp` 均纳入 Git 仓库，引用时一律经 `versioned()` 附加内容 SHA-256 前 10 位哈希防缓存污染。
- 历史宣传片（`v039-promo-zh.mp4`、`v038-promo-zh.mp4`）与后续实拍的新版短片（`v087-promo-zh.mp4`）因单体体积较大不入 Git 历史，构建部署前从本地 `promo/` 复制到 `public/media/archive/` 或 `public/media/v087/` 即可在 `/changelog/` 启用在线视频播放（缺省时自动降级展示高清封面图，不阻断测试与构建）。

## 部署：Cloudflare Pages

本仓库的 GitHub Pages 已用于托管 App 的签名模型目录（`model-catalog-publish.yml` 整站部署，App 固定读取 `promenar.github.io/Infinity-Deck/model-catalog/`）。官网由 Cloudflare Pages 独立托管。

| 项目 | 值 |
| --- | --- |
| Pages 项目 | `infinity-workbench`（直接上传方式，生产分支 `main`） |
| 默认地址 | <https://infinity-workbench.pages.dev> |
| 自定义域名 | <https://infinityware.work>（代理 CNAME → `infinity-workbench.pages.dev`） |

### 发布

在本机构建后通过 Wrangler 上传生产包（令牌仅经环境变量提供，严禁写入脚本或提交）：

```bash
cd website
npm test && npm run build
CLOUDFLARE_API_TOKEN=… CLOUDFLARE_ACCOUNT_ID=… \
  npx wrangler@4.152.0 pages deploy dist --project-name infinity-workbench --branch main \
  --commit-hash "$(git rev-parse HEAD)" --commit-message "<说明>"
```

`--branch main` 发布到生产域名；替换为其它分支名会生成预览子域地址，不影响线上。
