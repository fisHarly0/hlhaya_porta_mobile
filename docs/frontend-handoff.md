# 移动端界面交接

接手范围为 Android 原生 Java 和 iOS SwiftUI 的视觉、布局、动效与交互。沿用 Porta 自有标识。先确定要修的路径，记录基线，再动界面。不要把桌面工作台或服务配置搬上手机首屏。

| 入口 | Android | iOS |
| --- | --- | --- |
| 标识组装、进场与主题 | Opening、PortaMark、Motion、Ui | Opening.swift、PortaApp.swift |
| 对话、输入法、滚动与回复 | ChatPage、Keyboard、Transcript、ScrollFollow、ReplyBody、ThoughtPanel | PortaApp.swift、ReadingStyles.swift、RichReply.swift |
| 历史、个人记录 | HistoryDrawer、PersonalPage | PortaApp.swift、Personal.swift 中的 View |

Android 文件位于 `android/src/main/java/com/hlhaya/porta/`，Swift 源码位于 `ios/Porta/`。先读 [shared/presentation.json](../shared/presentation.json) 与[授权说明](account.md)。新增 Swift 文件必须加入 Xcode 构建阶段。

**协作边界**　MainActivity、ChatStore 和 Personal.swift 混有状态或请求代码。UI 任务优先抽出视图，在现有事件回调处接线。改请求、密钥、文件权限、SSE、分区、消息裁剪、持久化、模型选择或扣费语义，单独列明契约与风险并请工程侧复核。保留思考内容只在接收侧展示的规则。

**额外验收**　冷启动看标识组装到首帧的衔接，点跳过立即可输入。实测键盘开合、中文组合输入、手势返回、底部安全区、连续发送和回到底部。Android 与 iOS 各自标明证据，不能用另一端代验。不能运行的平台保留待验证项。详见[贡献说明](../CONTRIBUTING.md)。

## 同一套对照场景

请保存改动前后的证据。只用虚构数据，标注提交、平台、主题、窗口或设备、字号、动画开关、网络条件。视觉改动附同尺寸截图，动画、键盘和滚动附原速录屏。性能结论须给出相同负载下的前后测量和采样方法，区分模拟器与真机。

| 操作 | 通过条件 |
| --- | --- |
| 冷启动、返回前台、减弱动态效果 | 首屏可用，无闪白、重复开场或遮挡。关闭动画仍能进入对话 |
| 空白对话、长标题、窄屏、大字号、深浅主题 | 主操作可达，正文不截断，焦点可见，图标有可读名称，状态不只靠颜色 |
| 打开 40 轮虚构历史，在长代码块、表格和引用间滚动 | 历史定位不跳动，正文可选择，代码不挤出页面。向上阅读时新内容不夺走位置 |
| 流式返回、停止、断网、重试 | 回复和状态一致，草稿可恢复，停止后迟到片段不回填，不自动重发或重复扣费 |
| 授权 A，查看记录，退出，授权 B，模拟用量超时 | B 不显示 A 的余额、模型、草稿或消息。未知用量与零值不同，热力图可读取单日明细 |
| 返回、关闭或取消弹窗，切换主题和输入法 | 焦点与草稿保留，无重复提交，返回路径明确 |

**交付格式**写明改动文件、入口、复现步骤、预期与实测、证据位置、未验证项、风险和回退。一次只交一个完整交互路径。体验结论交产品负责人确认。不要顺便改契约、提交无关改动或编辑索引正文。
