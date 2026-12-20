# ADR · Android 页面迁移到 Compose

2026-12-16 采用路线 B。保留 Java 业务模型、网络协议、加密存储和对话数据。新页面由 Kotlin 调用 `PortaController`，旧版页面源码在仓内保留，`legacy-views.txt` 列出不参与构建的旧类型。首个版本只提供可启动的占位页。Haze 1.5.3 已接入依赖，具体模糊效果和低版本替代背景由界面负责人实现。

使用 Gradle 9.5.0、AGP 9.3.1 内置 Kotlin、Compose 编译插件 2.4.10、BOM 2026.05.00、JVM 17、compileSdk 36、minSdk 26、targetSdk 34。构建脚本使用环境变量或参数传入的 JDK 21、Gradle 缓存（`GRADLE_USER_HOME`）、Android SDK（`ANDROID_HOME`）与输出目录（默认 `build/android`，支持 `HLHAYA_PORTA_MOBILE_BUILD_ROOT` / `-BuildRoot` 覆盖）。同一调试密钥签发 `com.hlhaya.porta` 和 `com.hlhaya.porta.selftest`，仅后者装入六组核心检查。测试运行器使用独立测试 APK。

本机旧版 12 月 15 日 23:39 的 Java 调试包为 291,796 字节。新标准包 18,663,601 字节，增加 18,371,805 字节。隔离包 18,734,553 字节。比较的是未压缩优化的调试构建，不能推算商店下载大小。保留现有引擎以避免更换存储和网络实现。后续在正式构建中单独验证裁剪、图标依赖和无障碍效果。

项目沿用 MIT。Compose、AndroidX 和 Haze 按 Apache-2.0 保留原许可及声明，分发前检查传递依赖和 NOTICE，见 THIRD_PARTY_NOTICES.md。不引入 ReveriePaint 或 RikkaHub 的代码和素材。

## 回退

`main` 上的 `24501fe` 为完整 Java 8 存档。在工作树干净且无需保留当前分支运行状态时切回该提交并运行其 `android/build.ps1`。需要局部比对使用 `git show 24501fe:android/src/main/java/com/hlhaya/porta/MainActivity.java`。旧宿主、草稿、授权接口和构建脚本配套使用。不要直接将单个旧页面覆盖到迁移分支。生产设备降级前先验证备份和数据兼容性。
