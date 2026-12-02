# 综艺盒子（ZongYiBox）

> `main` 是**基线/历史分支**，不作为本次发布源。两条独立发布线在 `feature/1.0.0` 与 `feature/1.0.1`，互不合并。

## 分支总览

| 分支 | 定位 | 发布 tag | 说明 |
|---|---|---|---|
| `feature/1.0.0` | 完整功能版（无广告） | `v1.0.0-full` | 直播/TV/CrashGuard/完整 AI、本地重定位 Jsoup |
| `feature/1.0.1` | 广告版（功能精简） | `v1.0.1-ads` | Adsterra 开屏 + banner、应用内更新 |
| `main` | 基线/历史 | 无 | 保留历史实验提交（如长按倍速、整集缓存），不承载本次发布 |

完整分支矩阵与隔离规则见 [docs/BRANCHES.md](docs/BRANCHES.md)。

## 构建

```bash
./gradlew test
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

详见 [docs/BUILD.md](docs/BUILD.md)。发布流程见 [docs/RELEASES.md](docs/RELEASES.md)。

## 文档索引

- [docs/BRANCHES.md](docs/BRANCHES.md)：分支定位、功能矩阵、隔离规则
- [docs/BUILD.md](docs/BUILD.md)：环境、构建、签名
- [docs/RELEASES.md](docs/RELEASES.md)：Release 矩阵与发布约定
- [docs/ai-api.md](docs/ai-api.md)、[docs/ai-agent-plugin.md](docs/ai-agent-plugin.md)：AI 相关
- [docs/recon.md](docs/recon.md)：站点逆向记录

签名材料与本地 SDK 配置不入库；仓库已不再跟踪 Gradle 发行版，统一用 `./gradlew`。
