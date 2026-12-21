# 发布说明

## Release 矩阵

| 分支 | Tag | 标题 | APK 资产 | 状态 |
|---|---|---|---|---|
| `main` | `v1.3.0-full` | ZongYiBox 1.3.0 · 完整功能版（无广告，离线缓存加固） | `zongyi-1.3.0-full.apk` | 待发布 |
| `main` | `v1.2.0-full` | ZongYiBox 1.2.0 · 完整功能版（无广告，新增 Omofun动漫） | `zongyi-1.2.0-full.apk` | 上一已发布 |
| `main` | `v1.1.2-full` | ZongYiBox 1.1.2 · 完整功能版（无广告，平板兼容） | `zongyi-1.1.2-full.apk` | 历史完整版 |
| `main` | `v1.1.1-full` | ZongYiBox 1.1.1 · 完整功能版（无广告） | `zongyi-1.1.1-full.apk` | 历史完整版 |
| `main` | `v1.1.0-full` | ZongYiBox 1.1.0 · 完整功能版（无广告） | `zongyi-1.1.0-full.apk` | 历史完整版 |
| `feature/1.0.0` | `v1.0.0-full` | ZongYiBox 1.0.0 · 完整功能版（无广告） | `zongyi-1.0.0-full.apk` | 历史版本 |
| `feature/ads`（原 `feature/1.0.1`） | `v1.0.1-ads` | ZongYiBox 1.0.1 · 广告版 | `zongyi-1.0.1-ads.apk` | 独立广告线，不再打包 |

资产名带版本与分支标识，禁止互相覆盖。`feature/ads` 的 Gitee `update.json` 是应用内更新通道，与 GitHub Release 分发通道独立，不要混用。

## 发布前检查

1. 当前分支正确（`git branch --show-current` 应为 `main`）
2. `app/build.gradle.kts` 的 `versionCode` / `versionName` 已升级（当前 7 / 1.3.0）
3. `./gradlew test` 通过
4. `./gradlew assembleRelease` 通过，APK 已签名（`apksigner verify`，v1 + v2）
5. APK 重命名为 `zongyi-1.3.0-full.apk`
6. Release notes 注明完整版能力，不混入广告版内容

## 发布流程（当前完整版）

本机未安装 `gh`，统一走 GitHub REST API：凭证从 Git 凭据管理器读取（不落盘、不回显），
`POST /repos/ZTLiao/zongyi-app/releases` 创建 Release，再用返回的 `upload_url` 上传 APK，
`Content-Type` 设为 `application/vnd.android.package-archive`。

```bash
git tag -a v1.3.0-full -m "ZongYiBox 1.3.0 完整功能版（无广告，离线缓存加固）"
git push origin v1.3.0-full
# 然后用 REST API 创建 Release 并上传 zongyi-1.3.0-full.apk
```

发布说明须注明完整版能力，不混入广告版内容。

## 验证

```bash
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.3.0-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.2.0-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.1.1-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.0-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.1-ads
```

确认 tag 存在、资产名正确、`draft=false`。公开 API 有速率限制，必要时使用已认证请求。详见 [CHANGELOG.md](CHANGELOG.md)。
