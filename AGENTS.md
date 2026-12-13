# Porta Mobile 开发约定

本仓放 Android 和 iOS 原生客户端。桌面、Web 和后端在独立的 hlhaya_porta 仓。手机独立对话不依赖桌面进程。每个平台独立维护版本、发布签名与本机存储。

- 先查看 README.md 和 docs/verification.md。变更对话入口、快捷操作和主题时核对 shared/presentation.json 与两端实现。在根目录运行 `node scripts/check-mobile.mjs`。
- Android 构建执行 `pwsh -NoProfile -File android/build.ps1`。隔离测试使用 `-SelfTest`。仅在指定模拟器中执行 android/README.md 的测试命令，交付调试包不含模拟服务。
- iOS 工程和构建说明见 ios/README.md。工程引用检查与 Xcode 实际编译分别记录。
- 构建产物、临时依赖和签名私钥放在源码仓外。不要把个人密钥、账号或真实对话写入代码、日志或测试数据。更换服务时要隔离旧历史，不自动重试可能付费的请求。
- 外观变更验收覆盖打开应用、输入、键盘弹起、切换主题及减少动态效果。证据写入 docs/verification.md。
