# 发布说明

## Release 矩阵

| 分支 | Tag | 标题 | APK 资产 |
|---|---|---|---|
| `feature/1.0.0` | `v1.0.0-full` | ZongYiBox 1.0.0 · 完整功能版（无广告） | `zongyi-1.0.0-full.apk` |
| `feature/1.0.1` | `v1.0.1-ads` | ZongYiBox 1.0.1 · 广告版 | `zongyi-1.0.1-ads.apk` |

两个 Release 独立存在，资产名带分支标识，禁止互相覆盖。

## 发布前检查

1. 当前分支正确（`git branch --show-current`）
2. `./gradlew test` 通过
3. `./gradlew assembleRelease` 通过，确认 APK 已签名
4. APK 重命名为上表资产名
5. Release notes 只描述本分支内容，不混写另一分支能力

## 发布流程

### 方式 A：GitHub CLI（推荐）

```bash
git tag -a v1.0.0-full -m "ZongYiBox 1.0.0 完整功能版（无广告）"
git push origin v1.0.0-full
gh release create v1.0.0-full zongyi-1.0.0-full.apk \
  --repo ZTLiao/zongyi-app \
  --title "ZongYiBox 1.0.0 · 完整功能版（无广告）" \
  --notes "完整功能版：直播/TV/完整 AI/崩溃防护，无广告。"
```

广告版把 tag、资产名、标题和 notes 换成 `v1.0.1-ads` 对应值即可。

### 方式 B：GitHub REST API

```bash
# 用本机 Git 凭据或 PAT 获取 token 后调用
curl -X POST https://api.github.com/repos/ZTLiao/zongyi-app/releases \
  -H "Authorization: Bearer $TOKEN" \
  -H "Accept: application/vnd.github+json" \
  -d '{"tag_name":"v1.0.0-full","name":"ZongYiBox 1.0.0 · 完整功能版（无广告）","body":"完整功能版，无广告。","draft":false,"prerelease":false}'
# 再用返回的 upload_url 上传 APK（需设置 Content-Type: application/vnd.android.package-archive）
```

## 验证

```bash
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.0-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.1-ads
```

确认两个 tag 各自存在、资产名正确、状态为公开。
