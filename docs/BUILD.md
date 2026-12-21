# 构建说明

## 环境

| 项 | 要求 |
|---|---|
| JDK | 17（`JAVA_HOME` 指向 JDK 17） |
| Android SDK | `local.properties` 中 `sdk.dir=...`（本机配置，不入库） |
| Gradle | 仓库 wrapper 8.14.2（`./gradlew`），无需手动安装 |
| 签名 | 本地 `keystore.properties` 或环境变量 `SIGNING_*`，文件不入库 |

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

发布时按分支重命名：主线为 `zongyi-1.3.0-full.apk`，广告版为 `zongyi-1.0.1-ads.apk`。

## 签名

`app/build.gradle.kts` 从 `keystore.properties` 或环境变量读取：

- `storeFile`
- `storePassword`
- `keyAlias`
- `keyPassword`

四项齐全时生成已签名 release；缺失时生成 `app-release-unsigned.apk`（debug 不受影响）。签名同时启用 **v1（JAR signing）+ v2**，覆盖 Android 7.0 以下只认 v1 的设备；证书与历史版本一致，可直接覆盖升级。签名文件 `zongyibox.jks` 与口令严禁提交。

验证签名：

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
```

## 关于 Gradle 目录

仓库已不再跟踪整套 Gradle 发行版（`tools/gradle-8.14.2/`，约 146MB），改用 `./gradlew` 自动下载。若需离线构建，可自行把 Gradle 8.14.2 放到本地 `tools/gradle-8.14.2/`，该路径已被 `.gitignore` 忽略，不会入库。

## 分支提示

- `main`：主线，当前完整版 1.3.0（待发布），对应 `v1.3.0-full`；已发布版本为 1.2.0 / `v1.2.0-full`、1.1.2 / `v1.1.2-full`、1.1.1 / `v1.1.1-full`。
- `feature/1.0.0`：历史无广告发布线，对应 `v1.0.0-full`。
- `feature/ads`：广告版（原 `feature/1.0.1`），对应 `v1.0.1-ads`，禁止并入 main，禁止打包 Release。

详见 [BRANCHES.md](BRANCHES.md) 与 [RELEASES.md](RELEASES.md)。
