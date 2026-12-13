# Porta Mobile

Android 和 iOS 共用一个独立移动仓，以对话为主。桌面应用、Web 和本地服务留在同级的 `hlhaya_porta`。移动仓不需要读取桌面工作区来构建。

| 目录 | 内容 | 当前状态 |
| --- | --- | --- |
| [android](android/README.md) | 原生 Java，Android 8.0 起 | 0.2.1 调试包，Android 14 模拟器验收 |
| [ios](ios/README.md) | SwiftUI，iOS 17 起 | 0.1.0 源码初版，待 Xcode 编译及上机 |
| [shared](shared/presentation.json) | 主题、快捷操作与对话约定 | 更改后运行 `node scripts/check-mobile.mjs` |
| [artwork](artwork) | 项目自有图标与矢量参考 | 独立副本，随移动端维护 |

## 交互

应用打开后直接进入对话。左上角为会话记录，支持本机搜索，右上角新建。初次使用由用户提供兼容服务，登录信息不会内置在安装包。表单保存在手机端，聊天会将问题和最近的对话发送给所选服务，电脑无需开机。两端各自保存历史，没有内建跨设备同步。

默认跟随系统，可切换浅色和深色。启动时从中心点拼出完整 Porta 图标，再进入当前对话。可点击跳过或在外观设置中重播，也允许在设置里关闭，并响应系统的减少动态效果设置。按操作系统单独维护原生界面，使用共享检查约束入口和颜色。按平台分别管理版本、签名和出包。请保留调试证书及分发私钥在仓外。

## 本地验证

从本仓运行 `node scripts/check-mobile.mjs`。此脚本检查关键交互文案、颜色、工程引用和常见回归。Android 编译和模拟器测试见 [Android 说明](android/README.md)。iOS 需要另行在 Mac 上构建。覆盖范围、失败记录和参考来源见 [验收记录](docs/verification.md)。
