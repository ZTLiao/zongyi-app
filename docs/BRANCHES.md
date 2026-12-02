# 分支定位与隔离规则

## 分支谱系

两条功能分支从 `e0d2ddf`（优化播放器）分叉，**互不继承**。`feature/1.0.0` 已通过 `--no-ff` 合并进 `main`；原 `feature/1.0.1` 已重命名为 `feature/ads`，旧分支名已删除。

```
e0d2ddf
├── feature/1.0.0 ──no-ff 合并──> main（主线，含离线缓存/长按倍速）
└── feature/1.0.1 ──重命名──> feature/ads  → v1.0.1-ads  广告版（功能精简）
```

## 分支对照

| 项目 | `feature/1.0.0` | `feature/ads` |
|---|---|---|
| 定位 | 功能最完整 | 含广告，功能精简 |
| versionCode / versionName | 1 / 1.0.0 | 2 / 1.0.1 |
| 广告 | 无 | Adsterra Direct Link：开屏全屏 + 详情页 banner（WebView） |
| 应用内更新 | 无 | 有（Gitee `update.json` 零服务端方案） |
| 直播 / 赛事 / 回看 | 有 | 无 |
| TV 焦点适配 | 有 | 无 |
| CrashGuard | 有 | 无 |
| AI 能力 | AppFunctions + HTTP 桥完整 | 精简 |
| Jsoup | 本地重定位版（防电视系统旧版遮蔽） | 官方 `org.jsoup:1.18.3` |
| Release tag | `v1.0.0-full` | `v1.0.1-ads` |
| APK 资产 | `zongyi-1.0.0-full.apk` | `zongyi-1.0.1-ads.apk` |

## 隔离规则（必须遵守）

1. `feature/1.0.0` 已合并进 `main`，主线以 `main` 为准；`feature/ads` 是独立广告产品线，**禁止合并进 main**。旧分支名 `feature/1.0.1` 已删除，不要再用。
2. 公共修复需分别落到两条分支；可 `git cherry-pick <commit>` 后逐文件解决冲突。
3. 文档只写本分支事实：广告配置、WebView 明文流量等说明**只属于 `feature/ads`**。
4. 发布必须用独立 tag 和独立 APK 资产名，不能覆盖另一条分支的产物。

## 当前推荐

- 需要全部能力（直播/TV/完整 AI/崩溃防护）→ 主线用 `main`，发布包用 `feature/1.0.0`
- 需要广告变现与应用内更新 → 用 `feature/ads`，并接受功能精简
