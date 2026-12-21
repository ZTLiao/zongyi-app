# 综艺盒子（ZongYiBox）

> **当前主线：`main` — 无广告完整版 `1.3.0`（versionCode 7，离线缓存加固 + Omofun动漫站源）。**
> 最新已发布 Release：`v1.2.0-full` / `zongyi-1.2.0-full.apk`；下一个完整版：`v1.3.0-full` / `zongyi-1.3.0-full.apk`。广告版在独立分支 `feature/ads`，不参与主线合并。

综艺追更/播放 Android 客户端。纯原生 Kotlin 实现，不执行站点脚本，不使用广告 SDK。

## 技术栈

- **语言**：Kotlin 2.0.21 / AGP 8.9.1 / Gradle 8.14.2（wrapper）
- **UI**：View 体系 + ViewBinding（Material 3 风格暗色主题）
- **播放**：GSYVideoPlayer 14.0（Media3/Exo 内核），原生 HLS 解码渲染
- **网络/解析**：OkHttp + 本地重定位版 Jsoup（`org.jsoup` → `com.zongyi.jsoup`，避免电视/盒子系统旧版 Jsoup 遮蔽）
- **存储**：Gson + 文件（历史/收藏/缓存，轻量零依赖）

## 功能

| 模块 | 说明 |
|---|---|
| 首页 | Banner 轮播 + 更新/大陆/港台/日韩/欧美版块 |
| 分类 | 4 分类 × 排序（更新/人气/评分）× 年份筛选 + 无限滚动分页 |
| 直播 | 直播/赛事列表、回看、直播播放器（含 TV 焦点适配） |
| 搜索 | 关键词搜索 + 分页 |
| 详情 | 简介出演 + 13 条线路切换 + 每线路分集列表 |
| 播放器 | HLS 流解析、清晰度切换、多线路切换、上下集/选集、倍速(0.5~3x)、长按 3x 倍速、亮度/音量/快进手势、双击暂停、断点续播、观看历史、整集缓存下载（离线播放） |
| 我的 | 观看历史（含进度百分比）、收藏、整集缓存 |
| 稳定性 | CrashGuard 崩溃记录与查看、AI AppFunctions / HTTP 桥 |
| 设备兼容 | 平板/大屏（sw600dp）方向自适应；横竖屏硬件特性非必需，避免单一方向平板被判定不兼容 |

## 分支与发布

| 分支 | 定位 | 最新版本 | Release tag | APK 资产 |
|---|---|---|---|---|
| `main` | **主线 / 当前完整版** | 1.3.0 (7)（待发布） | `v1.3.0-full`（待发布） | `zongyi-1.3.0-full.apk` |
| `feature/1.0.0` | 历史无广告发布线 | 1.0.0 (1) | `v1.0.0-full` | `zongyi-1.0.0-full.apk` |
| `feature/ads` | 广告版（原 `feature/1.0.1`） | 1.0.1 (2) | `v1.0.1-ads` | `zongyi-1.0.1-ads.apk` |

- `feature/1.0.0` 已通过 `--no-ff` 合并进 `main`；主线后续以 `main` 为准。
- `feature/ads` 是独立广告产品线，**禁止合并进 main**。
- 旧分支名 `feature/1.0.1` 已删除；tag 与资产名保持不变。

## 快速开始

```bash
# 需要 JDK 17 与 Android SDK（local.properties 指向 sdk.dir）
./gradlew test
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

签名配置与本地 SDK 路径不入库。构建细节见 [docs/BUILD.md](docs/BUILD.md)，发布约定见 [docs/RELEASES.md](docs/RELEASES.md)。

## 文档索引

| 文档 | 说明 |
|---|---|
| [AGENTS.md](AGENTS.md) | Agent / 协作者操作手册（优先级最高；广告分支禁止打包 Release） |
| [docs/BRANCHES.md](docs/BRANCHES.md) | 分支定位、功能矩阵、隔离规则 |
| [docs/BUILD.md](docs/BUILD.md) | 环境、构建、签名、产物命名 |
| [docs/RELEASES.md](docs/RELEASES.md) | Release 矩阵、发布流程与验证 |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | 版本变更记录 |
| [docs/ai-api.md](docs/ai-api.md) | AI 接入接口（AppFunctions / HTTP 桥） |
| [docs/ai-agent-plugin.md](docs/ai-agent-plugin.md) | Android AI 操作插件技术方案（设计稿） |
| [docs/recon.md](docs/recon.md) | 站点逆向记录 |

## 已知边界

- 各线路分集数可能不一致（某线路更新滞后），App 已按线路独立展示分集数
- 播放失败优先切换线路（站点线路源可用性波动大）
- 首次播放需请求播放页提取 m3u8 直链，线路切换/选集会重新请求
- 站点模板变更时需更新 `app/src/test/resources/fixtures/` 快照并修正解析器
- 本主线不含广告；广告、应用内更新、WebView 明文流量配置仅存在于 `feature/ads`
