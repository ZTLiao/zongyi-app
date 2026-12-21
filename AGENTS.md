# AGENTS.md — 项目协作与发布规范

> 本文件是给 AI / Agent / 新协作者的操作手册。**优先级高于其他文档**。
> 执行任何修改、构建、合并、发版前，先读本文件 + `README.md` + `docs/BRANCHES.md` + `docs/RELEASES.md`。

## 0. 一句话原则

`main` 是唯一主线与唯一发布源；`feature/ads` 是独立广告产品线，**禁止合并进主线，禁止再打包/发布 Release**。

---

## 1. 项目与分支

```text
e0d2ddf
├── feature/1.0.0 ──no-ff 合并──> main（主线，当前 1.3.0-full，待发布）
└── feature/1.0.1 ──重命名──> feature/ads（广告版，独立产品线）
```

| 分支 | 定位 | 当前版本 | 能否发 Release |
|---|---|---|---|
| `main` | 主线完整版，无广告；含直播/TV/CrashGuard/完整 AI/离线缓存(按片名分组/零网络)/长按倍速/平板兼容、Omofun动漫站源 | 1.3.0 (7) | ✅ 唯一发布源 |
| `feature/1.0.0` | 历史无广告发布线，已合并进 main | 1.0.0 (1) | ⚠️ 仅历史 tag，不再新增 |
| `feature/ads` | 广告版（原 `feature/1.0.1`），功能精简 | 1.0.1 (2) | ❌ **禁止打包/发布** |

**硬规则**
1. 禁止把 `feature/ads` 合并进 `main` 或 `feature/1.0.0`。
2. 旧分支名 `feature/1.0.1` 已删除，不要再引用。
3. 公共修复分别 cherry-pick 到 `main` 与 `feature/ads`，不要整分支合并。
4. 广告、WebView、明文流量说明只属于 `feature/ads`；主线文档不得混入。

---

## 2. 发布边界（重点：广告分支不要打包 Release）

### 允许
- 从 `main` 打无广告完整版：`v1.3.0-full` / `zongyi-1.3.0-full.apk`（当前待发布）；
  已发布的 `v1.2.0-full` / `zongyi-1.2.0-full.apk`、`v1.1.2-full` / `zongyi-1.1.2-full.apk`、`v1.1.1-full` / `zongyi-1.1.1-full.apk` 与 `v1.0.0-full` / `zongyi-1.0.0-full.apk` 仅作历史保留。

### 禁止
- **禁止从 `feature/ads` 新建、更新、重新打包任何 GitHub Release。**
- `v1.0.1-ads` / `zongyi-1.0.1-ads.apk` 仅作为历史资产保留；即使被外部删除，也不要主动恢复，除非用户明确要求。
- 不要把 Gitee `update.json` 应用内更新通道与 GitHub Release 分发通道混用；应用内更新只属于 `feature/ads`。

> 如果用户要求“给广告版打包 Release”，先明确提醒此规则并请求确认，不要直接执行。

---

## 3. 构建与验证 SOP

环境：JDK 17、Android SDK（`local.properties` 的 `sdk.dir`）、Gradle wrapper 8.14.2。

```bash
./gradlew test
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

发版前必须：
1. 确认当前分支：`git branch --show-current` 应为 `main`。
2. 确认 `app/build.gradle.kts` 的 `versionCode` / `versionName` 与 tag 一致。
3. `./gradlew test` 与 `./gradlew assembleRelease` 全部通过。
4. 验证签名：
   ```bash
   apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
   ```
5. 验证版本：
   ```bash
   aapt dump badging app/build/outputs/apk/release/app-release.apk | head -1
   ```
6. 重命名为 `zongyi-<version>-full.apk` 后再上传。

不要使用 `tools/gradle-8.14.2/bin/gradle`；仓库已不跟踪 Gradle 发行版，本地离线副本应放在被忽略的 `tools/gradle-8.14.2/`。

---

## 4. GitHub Release SOP

- 本机未安装 `gh` CLI；使用 GitHub REST API，凭证从本机 Git 凭据管理器读取，不落盘、不回显。
- 公开 API 有速率限制；验证 Release 时用已认证请求。
- 创建 Release：`POST /repos/ZTLiao/zongyi-app/releases`。
- 上传资产：用返回的 `upload_url`，`Content-Type: application/vnd.android.package-archive`。
- 资产名必须带版本与分支标识，禁止覆盖其他版本资产。
- 验证三个字段：tag 存在、`draft=false`、资产名正确。

发布矩阵：

| Tag | 分支 | 资产 | 状态 |
|---|---|---|---|
| `v1.2.0-full` | `main` | `zongyi-1.2.0-full.apk` | 上一已发布完整版 |
| `v1.1.2-full` | `main` | `zongyi-1.1.2-full.apk` | 历史完整版 |
| `v1.1.1-full` | `main` | `zongyi-1.1.1-full.apk` | 历史完整版 |
| `v1.1.0-full` | `main` | `zongyi-1.1.0-full.apk` | 历史完整版 |
| `v1.3.0-full` | `main` | `zongyi-1.3.0-full.apk` | 当前完整版（待发布） |
| `v1.0.0-full` | `feature/1.0.0` | `zongyi-1.0.0-full.apk` | 历史 |
| `v1.0.1-ads` | `feature/ads` | `zongyi-1.0.1-ads.apk` | 历史，**不再打包** |

---

## 5. 安全红线

- `keystore.properties`、`local.properties`、`zongyibox.jks`、`*.jks`、`*.keystore` **严禁入库**。
- 外部提交曾多次重新加入这些文件；每次合并后必须检查：
  ```bash
  git ls-tree -r --name-only HEAD | grep -E 'keystore\.properties|local\.properties|\.jks$'
  ```
  若命中，立即 `git rm --cached` 并恢复 `.gitignore` 的签名忽略规则。
- 历史提交（`8599edd`、`f97b57b`、`7225954` 等）仍含签名材料，需轮换签名口令/keystore；不要假装历史是干净的。
- 不要把口令写进代码、文档、CI 配置或 commit message。

---

## 6. 文档维护

| 文件 | 职责 |
|---|---|
| `AGENTS.md` | Agent 操作手册（本文件，优先级最高） |
| `README.md` | 项目总览、分支表、快速开始 |
| `docs/BRANCHES.md` | 分支矩阵与隔离规则 |
| `docs/BUILD.md` | 环境、构建、签名、产物 |
| `docs/RELEASES.md` | Release 矩阵、发布流程、验证 |
| `docs/CHANGELOG.md` | 版本变更记录 |
| `docs/ai-api.md` | 已实现的 AI 接口 |
| `docs/ai-agent-plugin.md` | AI Agent 技术方案**设计稿**，非已上线功能 |
| `docs/recon.md` | 站点结构快照，改版时以 fixtures 与单测为准 |

修改功能或版本时，README、BRANCHES、BUILD、RELEASES、CHANGELOG 一起同步。

---

## 7. 合并冲突经验

将 `feature/1.0.0` 合并进 `main` 时，冲突点及正确解法：

- `PlayerActivity.kt` 的 `setupTopBar()`：
  - 保留 `focus_sink` / `surface_container` / `progress` / `back` 的 TV 焦点处理。
  - 按钮类型以 1.0.0 布局为准：倍速/选集/上一集/下一集/线路均为 `ImageView`。
  - 缓存入口是 main 的 `TextView`（`player_btn_cache`），保留 `startDownload()`。
  - 长按倍速 `onBoostStateChange` 保留，但不要引用不存在的 `speedBtn` / `updateSpeedLabel()`。
  - 倍速面板调用 `showSpeedSheet()`。
- `view_player_custom.xml`：缓存 `TextView` + 线路 `ImageView` 共存。
- README / docs：以主线语义重写，不保留“main 不发布”的旧说法。
- 外部缓存提交曾漏掉 `androidx.appcompat.app.AlertDialog` import，合并后若编译报 `Unresolved reference 'AlertDialog'`，补上该 import。

合并后必须跑完整 `test + assembleRelease`，不要只看冲突是否消失。

---

## 8. 清理经验

- 仓库内曾提交整套 Gradle 8.14.2（约 146MB），已从三分支移除跟踪；本地副本保留但被 `.gitignore` 忽略。
- 可清理：`.gradle/`、`build/`、`app/build/`、`.kotlin/`。
- **禁止删除**：`.workbuddy/`、`recon/`、`keystore.properties`、`local.properties`、`zongyibox.jks`。
- `feature/1.0.1` 曾含 `ui.xml`、`投稿材料清单.md`、`站长联系方式表.csv` 等临时文件，已删除。

---

## 9. 踩坑清单

- Gradle wrapper 原指向 `9.0-milestone-1`，已统一改为 `8.14.2`；构建失败先查 wrapper URL。
- Windows Git Bash 下 `git show "$branch:.gitignore"` 因分支名含 `/` 可能解析失败；用 `git rev-parse` 拿 commit hash 再 `git show "$hash:.gitignore"`。
- `gh` 不存在，发版走 REST API；凭证用 Git 凭据管理器，不要打印 token。
- 公开 GitHub API 易触发速率限制；验证用已认证请求。
- CRLF/LF 警告无害，不要为它单独改文件。
- Release 可能被外部删除；先确认当前状态，不要假设它还在。
- 外部提交可能绕过约定；每次接手都重新核对分支、tag、签名文件与文档版本。

---

## 10. Agent 执行前 / 执行后检查清单

**执行前**
- [ ] 当前分支正确
- [ ] `git status` 干净
- [ ] 已读本文件、README、BRANCHES、RELEASES
- [ ] 确认不触碰 `feature/ads` 发版
- [ ] 检查签名文件是否被跟踪

**执行后**
- [ ] `./gradlew test` 通过
- [ ] `./gradlew assembleRelease` 通过
- [ ] APK 签名与版本已验证
- [ ] 文档与版本号同步
- [ ] tag / 资产名无覆盖
- [ ] `git status` 干净，无签名文件被跟踪
- [ ] 发布结果通过已认证 API 验证
