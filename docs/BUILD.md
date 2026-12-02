# 构建说明

## 环境

- JDK 17（`JAVA_HOME` 指向 JDK 17）
- Android SDK：`local.properties` 中 `sdk.dir=...`（本机配置，不入库）
- Gradle：统一使用仓库 wrapper（8.14.2），无需手动安装
- 签名：本地 `keystore.properties` 或环境变量 `SIGNING_*`，文件不入库

## 常用命令

```bash
./gradlew test              # 单元测试（解析器 fixtures 在 app/src/test/resources/fixtures）
./gradlew assembleRelease   # release APK
./gradlew clean             # 清理构建缓存
```

产物路径：

```text
app/build/outputs/apk/release/app-release.apk
```

## 签名

`app/build.gradle.kts` 从 `keystore.properties` 或环境变量读取：

- `storeFile`
- `storePassword`
- `keyAlias`
- `keyPassword`

四项齐全时生成已签名 release；缺失时生成 `app-release-unsigned.apk`（debug 不受影响）。签名文件 `zongyibox.jks` 与口令严禁提交。

## 关于 Gradle 目录

仓库已不再跟踪整套 Gradle 发行版（`tools/gradle-8.14.2/`，约 146MB），改用 `./gradlew` 自动下载。若需离线构建，可自行把 Gradle 8.14.2 放到本地 `tools/gradle-8.14.2/`，该路径已被 `.gitignore` 忽略，不会入库。

## 分支提示

- `main`：主线，已合并 `feature/1.0.0` 全部功能，含离线缓存/长按倍速；无独立 Release。
- `feature/1.0.0`：无广告发布线，对应 `v1.0.0-full` / `zongyi-1.0.0-full.apk`。
- `feature/ads`：广告版（原 `feature/1.0.1`），对应 `v1.0.1-ads` / `zongyi-1.0.1-ads.apk`，禁止并入 main。

详见 [BRANCHES.md](BRANCHES.md) 与 [RELEASES.md](RELEASES.md)。
