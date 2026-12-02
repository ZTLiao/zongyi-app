# 发布说明

## Release 矩阵

| 分支 | Tag | 标题 | APK 资产 |
|---|---|---|---|
| `feature/1.0.0` | `v1.0.0-full` | ZongYiBox 1.0.0 · 完整功能版（无广告） | `zongyi-1.0.0-full.apk` |
| `feature/1.0.1` | `v1.0.1-ads` | ZongYiBox 1.0.1 · 广告版 | `zongyi-1.0.1-ads.apk` |
| `main` | 无 | 基线/历史分支 | 不发布 |

两个 Release 独立存在，资产名带分支标识，禁止互相覆盖。`main` 不创建 Release。

## 发布前检查

1. 当前分支正确（`git branch --show-current`）
2. `./gradlew test` 通过
3. `./gradlew assembleRelease` 通过，APK 已签名
4. APK 按分支重命名（见上表）
5. Release notes 只描述本分支内容

## 发布方式

```bash
git tag -a v1.0.0-full -m "ZongYiBox 1.0.0 完整功能版（无广告）"
git push origin v1.0.0-full
gh release create v1.0.0-full zongyi-1.0.0-full.apk \
  --repo ZTLiao/zongyi-app \
  --title "ZongYiBox 1.0.0 · 完整功能版（无广告）" \
  --notes "完整功能版：直播/TV/完整 AI/崩溃防护，无广告。"
```

广告版把 tag、资产名、标题和 notes 换成 `v1.0.1-ads` 对应值即可。也可用 GitHub REST API，详见功能分支上的同名文档。

## 验证

```bash
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.0-full
curl -sS https://api.github.com/repos/ZTLiao/zongyi-app/releases/tags/v1.0.1-ads
```

确认两个 tag 各自存在、资产名正确、状态为公开。
