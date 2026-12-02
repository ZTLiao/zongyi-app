# 分支定位与隔离规则

## 分支谱系

两条功能分支从 `e0d2ddf`（优化播放器）分叉，**互不继承**：

```
e0d2ddf
├── feature/1.0.0  → v1.0.0-full  完整功能版（无广告）
└── feature/1.0.1  → v1.0.1-ads   广告版（功能精简）
```

## 分支对照

| 项目 | `feature/1.0.0` | `feature/1.0.1` |
|---|---|---|
| 定位 | 功能最完整 | 含广告，功能精简 |
| versionCode / versionName | 1 / 1.0.0 | 2 / 1.0.1 |
| 广告 | 无 | Adsterra Direct Link：开屏全屏 + 详情页 banner（WebView） |
| 应用内更新 | 无 | 有（Gitee `update.json` 零服务端方案） |
| 直播 / 赛事 / 回看 | 有 | 无 |
| TV 焦点适配 | 有 | 无 |
| CrashGuard | 有 | 无 |
| AI 能力 | AppFunctions + HTTP 桥完整 | 保留接口，能力集精简 |
| Jsoup | 本地重定位版（防电视系统旧版遮蔽） | 官方 `org.jsoup:1.18.3` |
| Release tag | `v1.0.0-full` | `v1.0.1-ads` |
| APK 资产 | `zongyi-1.0.0-full.apk` | `zongyi-1.0.1-ads.apk` |

## 隔离规则（必须遵守）

1. **禁止 merge / rebase 互通**：`1.0.1` 不是 `1.0.0` 的升级版，而是并行产品线。合并会把广告带进完整版，或把直播/TV 带进广告版。
2. 公共修复需分别落到两条分支；可 `git cherry-pick <commit>` 后逐文件解决冲突。
3. 文档只写本分支事实：广告配置、WebView 明文流量等说明**只属于 `feature/1.0.1`**。
4. 发布必须用独立 tag 和独立 APK 资产名，不能覆盖另一条分支的产物。

## 当前推荐

- 需要全部能力（直播/TV/完整 AI/崩溃防护）→ 用 `feature/1.0.0`
- 需要广告变现与应用内更新 → 用 `feature/1.0.1`，并接受功能精简
