# Porta for iOS

这是移动仓的 SwiftUI 初版。目标为 iOS 17 及以上。尚未在 macOS 或真机编译验收，也没有 IPA。工程使用系统框架，未配置开发团队、商店图标与签名证书。

使用 Xcode 打开 `Porta.xcodeproj`，运行 Porta。首次点发送时可以填写 HTTPS 地址、API Key 和模型 ID，保存后手动发送。左上角可以搜索对话，在设置中调整外观。SwiftUI 主界面呈现约 1.72 秒的标志组装与落位动画，提供跳过和重播。iOS 系统静态启动屏与应用内动画分开处理。两端共用视觉和对话约定，各自使用本机存储，尚无跨设备同步。

模拟器构建可从本目录运行 `xcodebuild -project Porta.xcodeproj -target Porta -configuration Debug -sdk iphonesimulator CODE_SIGNING_ALLOWED=NO build`。本机对话使用受保护文件，凭据使用设备钥匙串。切换账号前需先清空本机对话。首轮验证需覆盖首次安装、锁屏、卸载重装、密钥替换、消息取消、服务报错和减少动态效果。模型列表、用量查询和电脑联动目前只在 Android 提供。
