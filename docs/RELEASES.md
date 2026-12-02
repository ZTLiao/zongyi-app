# 发布说明

## Release 矩阵

| 分支 | Tag | 标题 | APK 资产 | 状态 |
|---|---|---|---|---|
| `main` | `v1.1.0-full` | ZongYiBox 1.1.0 · 完整功能版（无广告） | `zongyi-1.1.0-full.apk` | 当前完整版 |
| `feature/1.0.0` | `v1.0.0-full` | ZongYiBox 1.0.0 · 完整功能版（无广告） | `zongyi-1.0.0-full.apk` | 历史版本 |
| `feature/ads`（原 `feature/1.0.1`） | `v1.0.1-ads` | ZongYiBox 1.0.1 · 广告版 | `zongyi-1.0.1-ads.apk` | 独立广告线 |

资产名带版本与分支标识，禁止互相覆盖。`feature/ads` 的 Gitee `update.json` 是应用内更新通道，与 GitHub Release 分发通道独立，不要混用。

## 发布前检查

1. 当前分支正确（`git branch --show-current` 应为 `main`）
2. `app/build.gradle.kts` 的 `versionCode` / `versionName` 已升级
3. `./gradlew test` 通过
4. `./gradlew assembleRelease` 通过，APK 已签名（`apksigner verify`）
5. APK 重命名为 `zongyi-1.1.0-full.apk`
6. Release notes 注明完整版能力，不混入广告版内容

## 发布流程（当前完整版）

```bash
git tag -a v1.1.0-full -m "ZongYiBox 1.1.0 完整功能版（无广告）"
git push origin v1.1.0-full
gh release create v1.1.0-full zongyi-1.1.0-full.apk \
  --repo ZTLiao/zongyi-app \
  --title "ZongYiBox 1.1.0 · 完整功能版（无广告）" \
  --notes "完整功能版：直播/TV/完整 AI/CrashGuard，新增离线缓存与长按倍速，无广告。"
```

若未安装 `gh`，可用 GitHub REST API：以本机 Git 凭据或 PAT 调用 `POST /repos/ZTLiao/zongyi-app/releases` 创建 Release，再用返回的 `upload_url` 上传 APK，`Content-Type` 设为 `application/vnd.android.package-archive`。

## 验证

```bash
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.1.0-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.0-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.1-ads
```

确认 tag 存在、资产名正确、`draft=false`。公开 API 有速率限制，必要时使用已认证请求。详见 [CHANGELOG.md](CHANGELOG.md)。
