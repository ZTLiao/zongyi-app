# 分支定位与隔离规则

## 分支谱系

```
e0d2ddf
├── feature/1.0.0 ──no-ff 合并──> main（主线：1.0.0 全功能 + 离线缓存/长按倍速）
└── feature/1.0.1 ──重命名──> feature/ads（广告版，独立产品线）
```

## 分支对照

| 项目 | `main` | `feature/1.0.0` | `feature/ads` |
|---|---|---|---|
| 定位 | 主线，已合并 1.0.0 全部功能 | 完整功能版发布线 | 广告版（原 `feature/1.0.1`） |
| versionCode / versionName | 1 / 1.0.0 | 1 / 1.0.0 | 2 / 1.0.1 |
| 广告 | 无 | 无 | Adsterra Direct Link：开屏全屏 + 详情页 banner（WebView） |
| 应用内更新 | 无 | 无 | 有（Gitee `update.json` 零服务端方案） |
| 直播 / 赛事 / 回看 | 有 | 有 | 无 |
| TV 焦点适配 | 有 | 有 | 无 |
| CrashGuard | 有 | 有 | 无 |
| AI 能力 | AppFunctions + HTTP 桥完整 | 完整 | 精简 |
| Jsoup | 本地重定位版 | 本地重定位版 | 官方 `org.jsoup:1.18.3` |
| 离线缓存 / 长按倍速 | 有 | 无 | 无 |
| Release tag | 无独立 Release | `v1.0.0-full` | `v1.0.1-ads` |
| APK 资产 | — | `zongyi-1.0.0-full.apk` | `zongyi-1.0.1-ads.apk` |

## 隔离规则（必须遵守）

1. `feature/1.0.0` 已通过 `--no-ff` 合并进 `main`；后续主线开发以 `main` 为准。
2. `feature/ads`（原 `feature/1.0.1`）是独立广告产品线，**禁止合并进 main 或 feature/1.0.0**。
3. 公共修复可分别 cherry-pick 到 `main` 与 `feature/ads`，但广告/WebView/明文流量说明只属于 `feature/ads`。
4. 发布 tag 与资产名保持映射：`v1.0.0-full` / `zongyi-1.0.0-full.apk`，`v1.0.1-ads` / `zongyi-1.0.1-ads.apk`。
5. 旧分支名 `feature/1.0.1` 已删除，不要再引用。

## 推荐

- 完整能力主线 → `main`
- 无广告发布包 → `feature/1.0.0` / `v1.0.0-full`
- 广告变现 → `feature/ads` / `v1.0.1-ads`
