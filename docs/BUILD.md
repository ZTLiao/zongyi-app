# 构建说明

## 环境

- JDK 17（`JAVA_HOME` 指向 JDK 17）
- Android SDK：`local.properties` 中 `sdk.dir=...`（本机配置，不入库）
- Gradle：统一使用仓库 wrapper（8.14.2），无需手动安装
- 签名：本地 `keystore.properties` 或环境变量 `SIGNING_*`，文件不入库

## 常用命令

```bash
./gradlew test
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

## 签名

四项齐全时生成已签名 release：`storeFile`、`storePassword`、`keyAlias`、`keyPassword`；缺失时生成未签名 APK，debug 不受影响。签名文件与口令严禁提交。

## 关于 Gradle 目录

仓库已不再跟踪整套 Gradle 发行版（`tools/gradle-8.14.2/`，约 146MB），统一改用 `./gradlew`。本地离线副本放在 `tools/gradle-8.14.2/` 会被忽略，不会入库。

## 分支提示

`main` 是基线/历史分支，不作为发布源。正式构建请使用 `feature/1.0.0` 或 `feature/1.0.1`，详见 [BRANCHES.md](BRANCHES.md)。
