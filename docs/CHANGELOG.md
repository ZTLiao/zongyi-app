# 版本变更记录

## 1.1.0-full（2026-12-02）

发布分支：`main`　Tag：`v1.1.0-full`　APK：`zongyi-1.1.0-full.apk`

- 合并 `feature/1.0.0` 全部功能到主线：直播/赛事/回看、TV 焦点适配、CrashGuard、完整 AI（AppFunctions + HTTP 桥）、本地重定位 Jsoup。
- 保留 main 原有能力：整集缓存下载（离线播放）、长按 3x 倍速。
- 播放器冲突修复：TV 焦点沉底方案与缓存入口共存；长按倍速与选速面板兼容。
- 仓库清理：移除整套 Gradle 发行版跟踪，统一 `./gradlew`；构建缓存不再入库。
- 文档体系重建：README + BRANCHES / BUILD / RELEASES / CHANGELOG。
- 无广告、无应用内更新；广告版继续在 `feature/ads` 独立维护。

## 1.0.0-full（历史发布）

发布分支：`feature/1.0.0`　Tag：`v1.0.0-full`　APK：`zongyi-1.0.0-full.apk`

- 完整无广告功能版：直播/TV/CrashGuard/完整 AI/本地重定位 Jsoup。
- 已合并进 `main`，后续新功能以主线为准。

## 1.0.1-ads（独立广告线）

发布分支：`feature/ads`（原 `feature/1.0.1`）　Tag：`v1.0.1-ads`　APK：`zongyi-1.0.1-ads.apk`

- Adsterra Direct Link：开屏全屏广告 + 详情页 banner（WebView）。
- Gitee `update.json` 零服务端应用内更新。
- 功能精简：无直播/TV/CrashGuard；使用官方 Jsoup。
- 禁止合并进主线。
