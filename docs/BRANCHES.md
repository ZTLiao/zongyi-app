# 分支定位与隔离规则

## 分支谱系

```text
e0d2ddf
├── feature/1.0.0 ──no-ff 合并──> main（主线，当前 1.3.0）
└── feature/1.0.1 ──重命名──> feature/ads（广告版，独立产品线）
```

`feature/1.0.0` 与 `feature/ads` 从 `e0d2ddf` 分叉，互不继承。主线已合并 1.0.0 全部功能，并保留 main 原有的离线缓存/长按倍速。旧分支名 `feature/1.0.1` 已删除。1.2.0 起主线新增 Omofun动漫站源（首页/分类/搜索/详情/播放全链路）；1.3.0 离线缓存加固（按片名分组、零网络、离线上下集本地切换）。广告线均不含。

## 分支对照

| 项目 | `main` | `feature/1.0.0` | `feature/ads` |
|---|---|---|---|
| 定位 | 主线 / 当前完整版 | 历史无广告发布线 | 广告版（原 `feature/1.0.1`） |
| versionCode / versionName | 7 / 1.3.0 | 1 / 1.0.0 | 2 / 1.0.1 |
| 广告 | 无 | 无 | Adsterra Direct Link：开屏全屏 + 详情页 banner（WebView） |
| 应用内更新 | 无 | 无 | 有（Gitee `update.json` 零服务端方案） |
| 直播 / 赛事 / 回看 | 有 | 有 | 无 |
| TV 焦点适配 | 有 | 有 | 无 |
| CrashGuard | 有 | 有 | 无 |
| AI 能力 | AppFunctions + HTTP 桥完整 | 完整 | 精简 |
| Jsoup | 本地重定位版 | 本地重定位版 | 官方 `org.jsoup:1.18.3` |
| 离线缓存 / 长按倍速 | 有（1.3.0 起按片名分组/零网络） | 无 | 无 |
| Omofun动漫站源 | 有（1.2.0 新增） | 无 | 无 |
| Release tag | `v1.3.0-full`（待发布） | `v1.0.0-full` | `v1.0.1-ads` |
| APK 资产 | `zongyi-1.3.0-full.apk` | `zongyi-1.0.0-full.apk` | `zongyi-1.0.1-ads.apk` |

上一已发布主线版本：`v1.2.0-full` / `zongyi-1.2.0-full.apk`（1.2.0，versionCode 6，2026-12-20 发布，Omofun动漫）。

## 隔离规则（必须遵守）

1. 主线开发以 `main` 为准；`feature/1.0.0` 仅保留为历史发布线，不再作为新功能源。
2. `feature/ads` 是独立广告产品线，**禁止合并进 main 或 feature/1.0.0**。
3. 公共修复可分别 cherry-pick 到 `main` 与 `feature/ads`；冲突需逐文件解决，不要整分支合并。
4. 广告配置、WebView、明文流量等说明只属于 `feature/ads`，不要写进主线文档。
5. 发布 tag 与资产名保持映射；新完整版从 `main` 出包，广告版从 `feature/ads` 出包。

## 推荐

- 完整能力 / 新版本 → `main` / `v1.3.0-full`
- 上一已发布完整版 → `main` / `v1.2.0-full`
- 历史无广告包 → `feature/1.0.0` / `v1.0.0-full`
- 广告变现 → `feature/ads` / `v1.0.1-ads`
