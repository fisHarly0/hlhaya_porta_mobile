# 来源与许可

本仓的客户端程序采用 [MIT](LICENSE)。Porta 标志来自项目自有图稿 `artwork/06-p01.svg`。许可证中的代码使用许可不表示官方认可第三方构建，请勿以官方名义分发改版或冒充官方签名。

## 交互参考

- [cccodroid](https://github.com/greyoak111/cccodroid)，本地查阅版本 `de93e43`，© 2026 greyoak111 and contributors，Apache-2.0。阅读了 `gateway/web/app/01-core.js`、`03-perm-status.js`、`05-composer.js`、`07-sessions.js` 及 Android 分享入口，同时查阅了 `02-chat-view.js` 的 TextBlock、safeSplit、ThinkBlock 的折叠预览、批量显示进度，以及 `19-boot.js` 的侧滑判向与横向滚动避让。参考其阅读时暂停跟随、按围栏外空行分段、表格横向滚动、历史分组、回收站和系统分享等交互。Porta 以原生视图独立实现，没有打包其源文件、网关、字体、开发环境或第三方组件。
- ChatGPT、Claude 的移动对话体验用于评估导航、留白与长文阅读。两者的商标、界面素材及客户端代码不随本项目分发。

## 构建与系统依赖

Android 使用系统 API、JDK、Android SDK、AAPT2、D8 和 apksig。iOS 使用 SwiftUI、Foundation 与系统钥匙串。构建工具、签名材料和移动操作系统不随源码仓提供。新增第三方代码或素材前应核对其来源、授权、修改说明与署名要求。

## Android Compose 分支

AndroidX Compose（BOM 2026.05.00）、Activity 1.12.4、Core 1.17.0、Lifecycle 2.9.4、Kotlin 运行库和 Haze 1.5.3 由 Gradle 解析。保留各项目的 Apache License 2.0 和适用的版权及 NOTICE。Haze 的来源是 [Chris Banes / Haze](https://github.com/chrisbanes/haze)。Junit 4.13.2 仅用于测试，按 EPL-1.0 分发。公开分发前按实际打包清单核对传递依赖与许可证副本。
