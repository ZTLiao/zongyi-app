# 版本变更记录

## 1.3.0-full（2026-12-21）

发布分支：`main`　Tag：`v1.3.0-full`　APK：`zongyi-1.3.0-full.apk`

- **离线缓存零网络加固**：离线播放前校验本地播放列表无 http(s) 地址，本地播放不注入任何网络请求头（空 header + 相对路径本地分片），全程零网络；发现在线分片时给出提示。
- **缓存按片名分组**：缓存目录改为 `filesDir/videos/<片名>/<集>`，非法文件名字符清洗；「我的 → 缓存」按片名分组展示，组头可展开/收起各集，长按或按钮删除整部剧。
- **离线上下集本地切换**：离线播放时上一集/下一集只在同剧已缓存剧集之间切换，不触发网络取流。
- 修复 `CacheTabAdapter` 首次构造未初始化 `rows` 导致缓存列表全空的问题。

## 1.2.0-full（2026-12-20）

发布分支：`main`　Tag：`v1.2.0-full`　APK：`zongyi-1.2.0-full.apk`

- **新增站源 Omofun动漫（www.omofuna.com）**：苹果CMS the4 模板，接入首页/分类（`/type/`）/详情/播放/本地搜索全链路。
- 新增 `HashId` 映射层：将 Omofun 的 24 位 hash ID 双向映射为 Int，兼容既有 Int ID 数据模型、历史与收藏（无需改动 4 个既有源）。
- 新增 `ParserOmo`：适配 the4 模板混淆类名（只依赖 href/title/data-original），播放页 `encrypt=1` 的 URL percent 编码（含 `%uXXXX` 中文）专用解码。
- Omofun 在线搜索被站点验证码拦截，改用本地缓存搜索兜底（首页+分类页已缓存内容按标题/主演过滤）；分类页走 `/type/`（`/show/` 为 JS 空壳）。
- DoH 优先解析新增 `omofuna.com`、`cfhls.top`（图片/静态 CDN）。
- 新增 `ParserOmoTest` 回归测试（8 用例）+ `DomainConfigTest` 扩展守护。

## 1.1.2-full（2026-12-20）

发布分支：`main`　Tag：`v1.1.2-full`　APK：`zongyi-1.1.2-full.apk`

- 平板安装兼容：显式声明 `android.hardware.screen.portrait` / `landscape` 为 `required=false`，消除 Activity 锁定方向产生的隐式必需特性；仅支持单一方向的平板不再被判定为“设备不兼容”。
- 补充 `supports-screens` 大屏声明（small/normal/large/xlarge + anyDensity）。
- `sw600dp` 平板放开为系统方向，避免横屏平板/键盘底座设备被强制竖屏；手机与 TV 方向策略不变。
- 新增 `TabletCompatManifestTest`，守护上述兼容性声明不被回退。
- 签名配置启用 v1（JAR signing）+ v2 双签名，兼容 Android 7.0 以下只认 v1 的设备。
- `minSdk` 由 24 降至 23（Android 6.0）：GSYVideoPlayer 14 的最低要求，扩大老平板/车机覆盖范围。
- 修复站源资源大面积访问不了：综艺盒子的 `www.`/裸域已跳转 PC 版 `v.ijujizy.com`（结构不兼容、解析为空），从候选域名移除；加入现行移动版 `wap.ijujizy.com` 作为故障切换目标。
- 修复播放失败：DoH 优先解析扩展至播放 CDN `cdnlz28.com`/`lzcdn28.com` 及蓝光影院/猴影工坊主域，防运营商 DNS 污染导致 m3u8/分片解析到假 IP。
- 新增 `DomainConfigTest`，守护候选域名不含 PC 版陷阱、DoH 覆盖全部内容站与播放 CDN。
- 全站链路复查（首页/分类/搜索/详情/播放，四源）：补入猴影工坊播放 CDN `ffzy-plays.com` 到 DoH 优先列表（境外 CDN 易被污染）；封面域名 `fffgood.com` 保持系统 DNS（其 DoH A 记录为 0.0.0.0，加入会裂图），并加断言防止误加。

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
