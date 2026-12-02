# 综艺盒子（ZongYiBox）

> **当前分支：`feature/1.0.1` — 广告版（功能精简）。**
> 完整功能版在独立分支 `feature/1.0.0`，两条分支互不合并。分支差异与发布映射见 [docs/BRANCHES.md](docs/BRANCHES.md)。

综艺追更/播放 Android 客户端。原生播放器 + WebView 广告落地页；站点 HTML 仅做结构化解析，不执行站点脚本。

## 技术栈

- **语言**：Kotlin 2.0.21 / AGP 8.9.1 / Gradle 8.14.2（wrapper）
- **UI**：View 体系 + ViewBinding（Material 3 风格暗色主题）
- **播放**：GSYVideoPlayer 14.0（Media3/Exo 内核），原生 HLS 解码渲染
- **网络/解析**：OkHttp + Jsoup 1.18.3（官方包，HTML 结构化解析）
- **广告**：Adsterra Direct Link（SmartLink，WebView 接入，无第三方 SDK），开屏全屏广告 + 详情页底部 banner，收益支持 USDT 提现
- **更新**：Gitee `update.json` 零服务端应用内更新

## 功能

| 模块 | 说明 |
|---|---|
| 首页 | Banner 轮播 + 更新/大陆/港台/日韩/欧美版块 |
| 分类 | 4 分类 × 排序（更新/人气/评分）× 年份筛选 + 无限滚动分页 |
| 搜索 | 关键词搜索 + 分页 |
| 详情 | 简介出演 + 13 条线路切换 + 每线路分集列表 + 底部广告 banner |
| 播放器 | HLS 流解析、清晰度切换、多线路切换、上下集/选集、倍速(0.5~3x)、亮度/音量/快进手势、双击暂停、断点续播、观看历史 |
| 我的 | 观看历史（含进度百分比）、收藏、检查更新 |
| AI | AppFunctions（Android MCP）与 HTTP 桥，能力集较 1.0.0 精简 |

**本分支不包含**：直播/赛事/回看、TV 焦点适配、CrashGuard、本地重定位 Jsoup。需要这些能力请用 `feature/1.0.0`。

## 构建与测试

```bash
./gradlew test
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

详见 [docs/BUILD.md](docs/BUILD.md)。签名配置不入库；GitHub Release 流程见 [docs/RELEASES.md](docs/RELEASES.md)。

## 应用内更新（零服务端）

Gitee 公开仓库当版本接口：仓库根目录只放 `update.json`（App 读这一个），APK 放该仓库的「发行版」附件（仓库 raw 对大文件要求登录，附件 CDN 不受限）。一次性配置与发版流程见 `docs/update.md`：

```bash
GITEE_TOKEN=你的令牌 tools/publish_update.sh --upload --changelog "· 修复xxx"
```

> 注意：这是 **Gitee 应用内更新** 通道；**GitHub Release** 是独立分发通道，两者不要混用。

## 文档索引

- [docs/BRANCHES.md](docs/BRANCHES.md)：分支定位、功能矩阵、发布映射、隔离规则
- [docs/BUILD.md](docs/BUILD.md)：环境、构建、签名、产物命名
- [docs/RELEASES.md](docs/RELEASES.md)：Release tag、资产命名、发布与验证
- [docs/update.md](docs/update.md)：Gitee 应用内更新配置与发版
- [docs/ai-api.md](docs/ai-api.md)：AI 接入接口
- [docs/ai-agent-plugin.md](docs/ai-agent-plugin.md)：Android AI 操作插件技术方案
- [docs/recon.md](docs/recon.md)：站点逆向记录

## 已知边界

- **广告配置**：在 https://publishers.adsterra.com 后台创建 Direct Link（SmartLink），把链接填入 `app/src/main/java/com/zongyi/box/ads/AdManager.kt` 的 `SMARTLINK_URL`（开屏 + 详情页 banner 共用）；若日后拿到正式 Banner 广告标签，填入 `BANNER_TAG_URL` 可让详情页横幅切换为 WebView 渲染标签。收款方式选 USDT 加密提现（TRC20/ERC20/BEP20），最低提现 $100。**注**：Adsterra 落地页常为 http 明文且域名随广告计划变化，故 `usesCleartextTraffic` 与 `network_security_config` 均放开明文（本 App 不传敏感数据，风险可控）
- 各线路分集数可能不一致（某线路更新滞后），App 已按线路独立展示分集数
- 播放失败优先切换线路（站点线路源可用性波动大）
- 首次播放需请求播放页提取 m3u8 直链，线路切换/选集会重新请求
