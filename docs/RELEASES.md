# 发布说明

## Release 矩阵

| 分支 | Tag | 标题 | APK 资产 |
|---|---|---|---|
| `feature/1.0.0` | `v1.0.0-full` | ZongYiBox 1.0.0 · 完整功能版（无广告） | `zongyi-1.0.0-full.apk` |
| `feature/1.0.1` | `v1.0.1-ads` | ZongYiBox 1.0.1 · 广告版 | `zongyi-1.0.1-ads.apk` |

两个 Release 独立存在，资产名带分支标识，禁止互相覆盖。

> 本分支的 GitHub Release 与 `docs/update.md` 中的 **Gitee 应用内更新** 是两条独立通道：前者用于 GitHub 分发，后者供 App 内版本检查。不要把其中一个的地址写进另一个配置。

## 发布前检查

1. 当前分支正确（`git branch --show-current` 应为 `feature/1.0.1`）
2. `./gradlew test` 通过
3. `./gradlew assembleRelease` 通过，确认 APK 已签名
4. APK 重命名为 `zongyi-1.0.1-ads.apk`
5. Release notes 只描述广告版内容，不混写完整版能力

## 发布流程

### 方式 A：GitHub CLI（推荐）

```bash
git tag -a v1.0.1-ads -m "ZongYiBox 1.0.1 广告版"
git push origin v1.0.1-ads
gh release create v1.0.1-ads zongyi-1.0.1-ads.apk \
  --repo ZTLiao/zongyi-app \
  --title "ZongYiBox 1.0.1 · 广告版" \
  --notes "广告版：Adsterra 开屏 + 详情页 banner、应用内更新；直播/TV/CrashGuard 已精简。"
```

### 方式 B：GitHub REST API

```bash
curl -X POST https://api.github.com/repos/ZTLiao/zongyi-app/releases \
  -H "Authorization: Bearer $TOKEN" \
  -H "Accept: application/vnd.github+json" \
  -d '{"tag_name":"v1.0.1-ads","name":"ZongYiBox 1.0.1 · 广告版","body":"广告版：Adsterra 开屏 + 详情页 banner、应用内更新。","draft":false,"prerelease":false}'
# 再用返回的 upload_url 上传 APK（Content-Type: application/vnd.android.package-archive）
```

## 验证

```bash
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.1-ads
```

确认 tag 存在、资产名为 `zongyi-1.0.1-ads.apk`、状态为公开。
