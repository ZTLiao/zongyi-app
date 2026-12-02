# 分支定位与隔离规则

## 分支谱系

```
e0d2ddf
├── feature/1.0.0  → v1.0.0-full  完整功能版（无广告）
├── feature/1.0.1  → v1.0.1-ads   广告版（功能精简）
└── main            → 基线/历史分支（无 Release）
```

## 分支对照

| 项目 | `feature/1.0.0` | `feature/1.0.1` | `main` |
|---|---|---|---|
| 定位 | 功能最完整 | 含广告，功能精简 | 基线/历史 |
| 发布 tag | `v1.0.0-full` | `v1.0.1-ads` | 无 |
| APK 资产 | `zongyi-1.0.0-full.apk` | `zongyi-1.0.1-ads.apk` | 无 |
| 广告 | 无 | 有（Adsterra WebView） | 不作为发布源 |
| 直播/TV/CrashGuard | 有 | 无 | 历史代码，不作为发布源 |
| 应用内更新 | 无 | 有（Gitee） | 不作为发布源 |

## 隔离规则（必须遵守）

1. `feature/1.0.0` 与 `feature/1.0.1` 从 `e0d2ddf` 分叉，互不继承，**禁止 merge / rebase 互通**。
2. `main` 仅作基线，不向两条功能分支合并；功能修复请分别 cherry-pick。
3. 广告、WebView、明文流量等说明只属于 `feature/1.0.1`。
4. 发布只用功能分支的独立 tag 与独立资产名。

## 推荐

- 完整能力 → `feature/1.0.0`
- 广告变现 → `feature/1.0.1`
- 查历史/实验 → `main`
