# 版本变更记录

## 1.1.2-full（2026-12-03，待发布）

发布分支：`main`　Tag：`v1.1.2-full`（待发布）　APK：`zongyi-1.1.2-full.apk`

- 平板安装兼容：显式声明 `android.hardware.screen.portrait` / `landscape` 为 `required=false`，消除 Activity 锁定方向产生的隐式必需特性；仅支持单一方向的平板不再被判定为“设备不兼容”。
- 补充 `supports-screens` 大屏声明（small/normal/large/xlarge + anyDensity）。
- `sw600dp` 平板放开为系统方向，避免横屏平板/键盘底座设备被强制竖屏；手机与 TV 方向策略不变。
- 新增 `TabletCompatManifestTest`，守护上述兼容性声明不被回退。

## 1.1.1-full（2026-12-03）

发布分支：`main`　Tag：`v1.1.1-full`　APK：`zongyi-1.1.1-full.apk`

- 重写 m3u8 广告分片过滤：广告注释/URL 关键字、DISCONTINUITY 区间外部来源、播放列表自身目录指纹、最长连续段判定，判定不可靠时放弃过滤（宁可漏网不误杀）。
- 修复原过滤器会把前贴片+后贴片误判为正片、导致正片被全部删除的严重问题。
- 修复 EXTINF/KEY/MAP 标签归属错位：标签归属其后分片，KEY/MAP 状态跨广告块补齐。
- master 播放列表支持嵌套跟进（最多 4 层）；下载链路兜底分支与 BOM 编码一并兼容。
- 清洗缓存加 10 分钟 TTL，避免广告注入时机变化后一直复用旧结果。
- 新增 7 个对抗性回归用例，覆盖误杀与漏网反例；AI `stream` 接口描述更正为"原始地址，未经广告过滤"。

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
