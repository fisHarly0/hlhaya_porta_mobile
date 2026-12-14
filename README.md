# Porta Mobile

[贡献与验收](CONTRIBUTING.md) · [工程标准](docs/standards.md) · [界面交接](docs/frontend-handoff.md)

以独立对话为主的 Android 与 iOS 客户端，使用同一套配色和交互约定。桌面应用、Web 和本地服务位于独立的 `hlhaya_porta` 仓。手机聊天不依赖桌面进程，也不需要访问桌面源码才能构建。

当前阶段为本地测试，尚未公开发布。移动端代码采用 [MIT](LICENSE)。品牌说明及参考实现见 [来源与许可](THIRD_PARTY_NOTICES.md)，数据处理、导出和反馈注意事项见 [安全说明](SECURITY.md)。

打开「设置 → 个人记录」查看本机活动，或用 hlhaya 个人密钥打开独立的官方对话。官方模型、余额、近 90 天热力图和扣费明细由站点返回。查看[授权和本地数据边界](docs/account.md)。

| 目录 | 内容 | 验证范围 |
| --- | --- | --- |
| [android](android/README.md) | 原生 Java，Android 8.0 起 | 0.4.0 调试包，Android 14 隔离模拟器。0.3.3 另有真机帧时间记录 |
| [ios](ios/README.md) | SwiftUI，iOS 17 起 | 开发中，未用 Xcode 编译及上机 |
| [shared](shared/presentation.json) | 开场、主题、历史与对话入口 | `node scripts/check-mobile.mjs` |
| [artwork](artwork) | 项目自有图标与矢量参考 | 随移动端维护 |

## 交互

启动时用中心光点和折面组装应用标志，再进入对话。支持跟随系统、浅色与深色。开场可关闭、跳过或重播，遵循系统减少动态效果设置。

左上角为本机历史，右上角新建。对话可以搜索、置顶、重命名、移入回收站和恢复。首次使用由用户提供 HTTPS 模型服务。支持流式回复、长文阅读、引用和从历史问题新开分支。应用不会自动重试计费请求。手机与电脑各自保存数据，没有默认云同步。Android 额外提供模型列表、余额查询、文本文件插入、Markdown 导出和手动电脑配对。

模型返回独立的思考内容或摘要时，正文上方会显示可展开的预览。答复完成后可在本机历史里重看。复制、分享、引用和续聊只使用正文。

长对话支持分批浏览，生成时仅更新末段。Android 上翻补页保持阅读位置，点向下箭头恢复跟随。复制后可在按钮原位看到短暂的对勾。可阅读常见 Markdown 段落、表格、引用和数学公式。代码块支持基础语法高亮，可在原缩进横滑和自动换行间切换。Android 可在正文上右滑打开历史。同步范围与设备实测情况见各平台说明。

## 本地验证

从本仓运行 `node scripts/check-mobile.mjs`。此脚本检查关键交互文案、颜色、工程引用和常见回归。Android 编译和模拟器测试见 [Android 说明](android/README.md)。iOS 需要另行在 Mac 上构建。覆盖范围、失败记录和参考来源见 [验收记录](docs/verification.md)。
