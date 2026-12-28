# 移动端验收记录

## 2026-12-28 · Build 18（`0.15.0-dev.7`）：20 图多选识图与九宫格折叠、同账号跨模型与跨通道无缝续聊、苹果式环形悬浮菜单、顶栏防遮挡及零闪烁主题直切

基线为 `feat/android-compose-ui@f134567`。完成本轮线上多图识图反馈与真机交互优化：
- **单轮 20 张多图识别与九宫格预览**：从单图升级为端到端多图管线（`ACTION_OPEN_DOCUMENT` 多选、`ACTION_SEND_MULTIPLE` 系统批量分享、横向可滚附图条与独立移除），单轮上限提至 `20` 张（总字节预算 `20 MiB`，超 `6` 张或第 `6` 槽起自动切换 `1280px / q76` 紧凑编码）；消息气泡超 `9` 张自动折叠为 `3 × 3` 九宫格并叠加 `+N` 角标，点击可左右滑动翻阅全图且缩略轨自动跟随（临时对话仅驻 `64` 图上限内存 LRU，绝不落盘）。
- **同账号跨模型、跨分组与跨通道无缝继承对话**：打通同一 `hlhaya` 账号（`uid:<id>`）下官方模型广场与全部专用通道密钥的底层会话空间对象（原位对象转移复用同一 `JSONObject`，异账号严格哈希隔离，备份作用域统一）；广场同组一键直切模型免二次弹窗，广场模式下可直接查看和切换账号通道密钥，冷启动优先恢复原激活通道密钥防掉回 `LOCAL`；每轮及每个重生成候选版本独立记录作答模型名称（且绝不泄漏进请求消息体）。
- **苹果 AssistiveTouch 风格环形悬浮快捷菜单**：点击边缘虚化悬浮球即围绕中心收起核按 `60°` 等分（轨道半径 `80dp`）绽放 6 颗圆形功能按钮（`识屏问答`、`拍照识图`、`剪贴板`、`主界面`、`新建对话`、`悬浮快问`），贴边自动向内安全夹紧；点击中心核或圆盘外部收起，点击底部独立胶囊或长按中心核关闭悬浮球服务。
- **挖孔屏顶栏防遮挡与主题零闪烁直切**：按顶栏与底部输入岛实测像素高度加系统 `statusBars` / `navigationBars` 安全下限（软键盘弹起时扣除 `imeBottomDp` 防止与列表 `imePadding` 二次叠加）动态留出余量，彻底解决首条气泡被顶栏半遮无法下拉到顶及 `↓` 回底按钮压住操作栏的问题；移除 `PortaSlidingSegment` 多余的白光扫掠并将 `PortaThemeStore` 升级为 Compose 同帧同步快照，四模式主题点击无闪烁直切。
- **真机实测与两轮独立审查**：两轮对抗审查（多图管线 + 本轮 5 项新改动）均收敛至 **0 阻塞缺陷**；真机 `OnePlus PJE110`（Android 16 / SDK 36，序列号 `2955b5ce`）实跑 `VisionSmoke`（7/7）+ `OverlayAndFlowSmoke`（8/8）+ `CommerceSmoke`（11/11）合计 **26/26 通过**（0.45s），真机覆盖安装冷启动 `294ms` 并经用户实机体验确认。
- **Build 18 Release 交付包（`<mobile-build-root>/Porta-standard-release.apk`，未入库）**：
  - `versionCode=18`，`versionName=0.15.0-dev.7`，R8 单 DEX 混淆压缩后 **`2,061,606` 字节**（1.97 MB）
  - SHA-256：`6fc135791948ba817ca151b911332f6c2b22b8678e3876a4c631c294e2ecad44`
  - `apksigner`：v2/v3 通过，与 Build 17 同证书 `e696543ebf4839e0bd434f7429891147fc16f7dbaca30ecda49dacb521bbced4`（支持端内无损自动更新）；`DEX_COUNT=1`，零测试/自测符号混入。

## 2026-12-26 · Build 17（`0.15.0-dev.6`）：四模式主题与隐藏终端、悬浮球框选拍题、撕日历签到弹窗、简约卡袋 5×2 抽卡与 API 站新版全量兼容

基线为 `feat/android-compose-ui@4575ad5`。整合本阶段全部移动端能力与高工艺界面精修：
- **主题与全局排版**：支持白天、黑夜、自定义主色（克莱因蓝等 8 组色彩预设与自由 Hex）与隐藏终端模式（关于页连点版本号 13 次解锁）；加固重登邮箱清洗与会话容错、即时对话气泡与切后台流式恢复、防误触滑动轨迹。
- **悬浮球拍题与效率工具**：边缘虚化吸附悬浮球支持拍照识题、屏幕框选识题、记忆选区与悬浮小窗流式解答；支持任意应用系统分享直入、下拉快捷磁贴、消息排队与断点续写及脱敏诊断包。
- **电脑端同款每日签到撕日历弹窗**：仅对已登录且当日持有可签签到卡的用户弹出；支持多签到卡标签切换、六孔撕日历飘字动效、全周期日格条、区分限时额度与永久充值余额的入账回执及全勤奖反馈、签后自动切卡/关闭与未知网络错误幂等 `operation_id` 保留。
- **简约卡袋选池与 5×2 线上同款翻牌抽卡**：顶部四段实时资产条、纯色齿封卡袋左右滑动选池与撕封口开包过渡、底部固定实时花费双按钮栏、四级顺序抵扣确认单（支持一键保留或改回通用券重算）及一行五张摆两行（5×2）的 L1 翻牌桌。
- **API 站新版兼容**：接入卡包五段余额结构比例条、五源待激活权益置顶队列、站内信三路随信赠礼礼券直接激活、商店主钱包余额直购与订阅直发生效，以及 Claude 5.6 / Gemini 4 / GPT-6.3 模型目录；手机端钱包充值继续严格仅保留兑换码入口。

- **两轮发版前独立审查**：Round 1 检出的 5 项阻塞与 5 项体验细节（签到自动切卡闭包与手动操作取消、签到弹窗未知网络错误幂等 `operation_id`、通用券重算竞态与异常退路、站内信未读计数防重扣、记录奖池中文名本地化）在 Round 2 全部复审确认 `CLOSED`（0 阻塞、0 回归）。
- **离线门禁与仓库规范**：`version.mjs`、`check-mobile.mjs`（12/12）、`acceptance.test.mjs`（4/4）、`acceptance.mjs`（全部新增/修改业务文件 `<= 500` 行）及 `repo-release-check`（L3 开源级 0 FAIL）全部通过；Kotlin 全变体编译 **0 报错 0 警告**。
- **未在真机复跑项**：发版打包时本机未连接 `adb` 设备，新增 UI 与端内用例（`OverlayAndFlowSmoke`、`CommerceSmoke`）已完成完整离线编译与静态/契约核验，真机手势与线上真实资产扣减待升级后实机复核。
- **Build 17 Release 交付包（`<mobile-build-root>/Porta-standard-release.apk`，未入库）**：
  - `versionCode=17`，`versionName=0.15.0-dev.6`，R8 单 DEX 混淆压缩后 **`2,045,218` 字节**（1.95 MB）
  - SHA-256：`9887d7ad4a5f842f6281f2c3893ebc09e30ef3400cb0089ddc1e783c8fb7b48e`
  - `apksigner`：v2/v3 通过，与 Build 16 同证书 `e696543ebf4839e0bd434f7429891147fc16f7dbaca30ecda49dacb521bbced4`（支持端内无损自动更新）；`DEX_COUNT=1`，零测试/自测符号混入。

## 2026-12-22 · Build 16（`0.15.0-dev.5`）：订阅签到与固定厚度叠卡、GPT 风格商店、官方通道多模态识图与已发图片展示

基线为 `feat/android-compose-ui@64552de`。合入以下本地提交：`b002ad9` / `cc47ae0`（订阅签到、650ms 扫光卡面、限量商店，钱包充值严格仅保留兑换码）、`a56fa0a`（钱包叠卡）、`7e3c89b`（O(1) 固定厚度叠卡 + GPT 风格商店方案卡）、`61b8859`（叠卡丝滑展开/收起过渡）、`faeb8df`（放开官方通道密钥多模态识图、零权限系统拍照、缩略图预览与纯图片发送）、`051a634`（已发图片在消息流内直接展示并支持点击放大，临时对话仅存内存绝不落盘）。

- **真机 `OnePlus PJE110` 仪器测试**：`faeb8df` 阶段完成 `VisionSmoke` 2/2（0.036s）+ `CommerceSmoke` 6/6（0.054s）+ `PortaSmoke` 19/19（22.364s），合计 **27/27 通过**；覆盖安装后冷启动 `COLD` 855ms、热恢复 `HOT` 68ms、`logcat` 零报错。
- **未在真机复跑项**：最终 `051a634`（已发图片消息流展示 + `PhotoStore`）因收尾时无 `adb` 连接，已完成离线门禁、`VisionSmoke`（3 项）编译与三包构建，真机复测与真实拍照/识图联调待用户升级后验证；广场直连后端 `/api/v1/porta/chat/completions` 当前仅支持纯文本，界面已显式提示切至通道密钥使用识图。
- **Build 16 Release 交付包（`<mobile-build-root>/Porta-standard-release.apk`，未入库）**：
  - `versionCode=16`，`versionName=0.15.0-dev.5`，R8 单 DEX 混淆压缩后 **`1,797,938` 字节**（1.71 MB）
  - SHA-256：`de59ea33ea6d1285f44b212d6f63fa95df833096c7c3b1471b5bd9b17ac775a1`
  - `apksigner`：v2/v3 通过，与 Build 15 同证书 `e696543ebf4839e0bd434f7429891147fc16f7dbaca30ecda49dacb521bbced4`（支持端内无损自动更新）；`DEX_COUNT=1`，零测试/自测符号混入。

## 2026-12-20 · 真机反馈收口：重登录加固、切回后台假红停止键修复、DS/ChatGPT 对话流与防误触滑动交互（`feat/android-compose-ui`）

基线为 `feat/android-compose-ui@83543d4`。针对真实用户反馈的四项问题完成洁净室原创改造（新增 `EmptyHomeStage.kt`、`PortaGestures.kt`、`SwipeToQuote.kt`，更新 `AccountSessionVault.java`、`OfficialHttp.java`、`OfficialAccountOps.java`、`OfficialAccount.java`、`AccountFlow.java`、`PortaController.java`、`PortaSnapshot.kt`、`PortaApp.kt`、`ChatScreen.kt`、`FloatingComposer.kt`、`TranscriptList.kt`、`TranscriptWidgets.kt`、`WorkspaceDrawer.kt`、`PlazaAccountViews.kt`、`PlazaSheet.kt` 及 `PortaSmoke.kt`，全部修改/新增文件严格 `<= 500` 行）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 切屏/后台返回前台恢复（`PortaController` / `FloatingComposer` / `TranscriptList`） | `ON_RESUME` 静默余额同步与 `/v1/usage` 报告拉取走独立 `reportRequest`，绝不占用对话生成槽 `request` 或触发 `generating`，右下角不误现红色停止按钮，聊天流不误现假思考态 | `PortaController` 已拆分 `request`（仅对话生成）、`connectRequest`（通道拉取）与 `reportRequest`（完全静默后台拉取），并将 `io` 升级为 4 线程有界池避免队头阻塞；`FloatingComposer` 停止红键仅绑定 `snapshot.generating`；`PortaSmoke#resumeStateDecouplingAndLoginErrorHardening` 已编入自测测试包 |
| 更新后重新登录与条款/会话恢复（`AccountFlow` / `OfficialAccount` / `OfficialHttp` / `AccountSessionVault` / `PlazaAccountViews`） | 自动恢复刷新令牌成功后立即落盘防止轮换丢失；登录不再阻塞于 3 个慢用量接口，单把失效 Key 仅解绑通道不注销整个账号；Unicode 不可见空白清洗、条款变更 409 自动续弹、`code/reason`/中文报错精准映射、瞬态断连单次重试及 Keystore 损坏自愈 | 实时探针核验线上 `api.hlhaya.cn` 的 `/api/v1/settings/public`、`/api/v1/auth/login-agreement/accept`（Cookie 下发）与 `/api/v1/auth/login`（带/不带 Cookie 响应）；宿主 JDK 21 直接执行编译产物校验 `OfficialHttp.sanitizeInput` / `mapError` / `describeNetworkError` 全部断言通过 |
| 对话气泡先弹出 → 思考过程 → 流式作答（`PortaController` / `ChatScreen` / `TranscriptList` / `TranscriptWidgets`） | 点击发送立即以 `pendingPrompt` 弹出用户气泡并视觉清空输入栏（同时底层安全保留草稿以便失败/取消回填），下方立即展示计时「思考中…」胶囊 → 实时展开左轨思考卡 → 正文开始后自动平滑折叠为「已深度思考（用时 Xs）」并流式输出正文 | `ChatScreen` / `TranscriptList` / `TranscriptWidgets` / `PortaSnapshot` 全链路接线并编入双变体 APK；`check-mobile.mjs` 12/12（含临时对话写守卫与思考字段隔离）全过 |
| 防误触手指滑动交互（`PortaGestures` / `SwipeToQuote` / `PortaApp` / `WorkspaceDrawer` / `EmptyHomeStage`） | 聊天页右滑 1:1 跟手拉出 `WorkspaceDrawer`（含背景视差缩放、左缘胶囊与阈值触感），已开抽屉左滑跟手收回；消息左滑橡皮筋拉出引用徽标并回填输入框；空首页微幅被动磁吸倾斜；严守 20dp 系统返回边缘、1.65x/1.85x 横向锁定锥角、长按超时与多指取消、且让位于横向滚动代码块/表格/公式与 TalkBack | 宿主 JDK 21 直接执行编译后的 `SwipeGuardRules` 全量断言通过（边缘区排除、对角竖滑拒锁、长按超时、速度/位移提交、橡皮筋有界单调）；`PortaSmoke#swipeGestureAntiMisfireRules` 已编入测试包 |
| 离线门禁、双变体与测试包构建、v2/v3 验签与 DEX 纯净隔离 | 全套跨端契约、文件行限、编译零报错、同证书 v2/v3 签名及交付包零测试标记 | `check-mobile.mjs` 12/12、`acceptance.test.mjs` 4/4、`acceptance.mjs` 全过；Gradle `assembleStandardDebug` + `assembleSelftestDebug` + `assembleSelftestDebugAndroidTest` 全部成功；`apksigner` v2/v3 通过且同证书 `e696543ebf4839e0bd434f7429891147fc16f7dbaca30ecda49dacb521bbced4`；13 DEX 隔离通过（`Porta-standard-debug.apk` `20,296,430` 字节，`Porta-selftest-debug.apk` `20,329,445` 字节，位于 `<mobile-build-root>/`） |

- 未验证项：本机当前未连接真机且 SDK 未安装本地模拟器二进制，故新增 `PortaSmoke` 端内用例及真实 Android 120Hz 手势手感、真实线上账号密码/2FA 覆盖升级重登录与后台切屏恢复尚待真机联调复核；暂未递增版本号/构建号或发布至线上更新接口。
- 回退方式：改动严格收敛于 `feat/android-compose-ui` 独立提交序列（`b545ba2` -> `bf05d2c` -> `4728cee`），未改变 `Vault` 本地数据格式，可随时按提交无损回退。

### 三轮独立只读审查收敛记录（`83543d4..4728cee`）

按独立上下文审查协议完成三轮闭环：

| 轮次 | 审查范围 | 发现与处理 | 结论 |
| --- | --- | --- | --- |
| Round 1 | `83543d4..45a6dd7`（双独立视角：Core/Auth/Concurrency/Security + Compose UI/Turn Flow/Gestures） | 识别 10 项阻塞缺陷（临时对话隔离/回调代际、4 线程池并发竞争与 RT 轮换持久化、Plaza 续期发送态分裂、`regenerate` 单 Key 401 误登出与英文枚举、`SwipeToQuote` 过期闭包、抽屉松手跳帧竞态、手势 `try/finally` 与 `ACTION_CANCEL`、长回复滚底、父容器 `Initial` 截断竖滚、IME 排除区）及多项卫生项；全部修复并提交 `bf05d2c`（16 个文件，全部 `<= 500` 行） | 需复审 |
| Round 2 | `b545ba2..bf05d2c` | Round 1 核心与 UI 阻塞项基本闭环；捕获 1 项新回归 `R2-01`（抽屉手动拖关至 `<= 0.002f` 提前卸载导致 `finally` 硬编码弹回全开）及 5 项边界加固 `R2-02`~`R2-06`（401 提示覆盖、登出/撤销顺序、`close()` 保留合法 RT 写入、用户拖拽判定、`isLoginAuthPath` 精确匹配）；全部最小修复并提交 `4728cee`（9 个文件，全部 `<= 500` 行） | 需 Round 3 |
| Round 3 | `bf05d2c..4728cee` | 逐条确认 `R2-01`~`R2-06` 全部 `CLOSED`，`git diff --check` 零错误、零硬编码盘符路径、全部改动文件 `<= 500` 行、无新阻塞缺陷 | **收敛（0 阻塞）** |

- 复审后最新验证产物（位于 `<mobile-build-root>/`，未入库）：
  - `Porta-standard-debug.apk`：`20,364,931` 字节，SHA-256 `EBFEEE6731F4C2BF5BB20183BBE6EDA7E91E46119AE867497EA540609E05A0E8`（`apksigner` v2/v3 通过，同证书 `e696543ebf4839e0bd434f7429891147fc16f7dbaca30ecda49dacb521bbced4`，13 DEX 零测试符号隔离）。
  - 离线门禁：`check-mobile.mjs` 12/12、`acceptance.test.mjs` 4/4、`acceptance.mjs` 全过；Gradle `--no-daemon --offline` 三包构建 `BUILD SUCCESSFUL`；宿主 JDK 21 `VerifyJvm` + `VerifyJvm2` 针对真实编译产物全部断言通过。
- 后续非阻塞保留项（`DEFERRED`）：`regenerate()` 前的 Plaza 预续期（`C1-10`）、`accountBusy` 期间输入框与 `FullScreenComposerSheet` 锁定、重生成思考流透传。

### Build 15（`0.15.0-dev.4`）真机实测与正式发版包

- **真机 `OnePlus PJE110` 仪器测试**：首轮发现 `PortaSmoke.kt` 残留 1 处旧 4 参数反射调用 `OfficialHttp.mapError`（已改为直调 5 参数方法并提交 `9208844`，生产代码零改动）；复跑全量 **`PortaSmoke` 19/19 通过**（`OK (19 tests)`，23.029s），含硬件 Keystore 往返、前台解耦与续期取消、并发 JWT 刷新与防误触规则。测后已卸载全部临时 `selftest` 包。
- **正式包覆盖升级与启停回归**：`adb install -r` 覆盖原 Build 14（保留既有用户数据 `firstInstallTime`），冷启动 `COLD` 905ms、切后台返回 `HOT` 89ms、进程 PID 稳定且 `logcat` 零报错。
- **Build 15 Release 交付包（`<mobile-build-root>/Porta-standard-release.apk`，未入库）**：
  - `versionCode=15`，`versionName=0.15.0-dev.4`，R8 单 DEX 混淆压缩后 **`1,732,366` 字节**（1.65 MB）
  - SHA-256：`11bc001505950f53d400597b27dae7277d9687c3c1b74555c588d182037a522f`
  - `apksigner`：v2/v3 通过，与 Build 14 同证书 `e696543ebf4839e0bd434f7429891147fc16f7dbaca30ecda49dacb521bbced4`（支持端内无损自动更新）；`DEX_COUNT=1`，零测试/自测符号混入。

## 2026-12-16 · Android Compose Studio v2 八大页面全量落地、三轮视觉精修与压测（`feat/android-compose-ui`）

基线为 `feat/android-compose-ui@f67520e`（Gradle 9.5.0、AGP 9.3.1、Kotlin Compose 2.4.10、Compose BOM 2026.05.00、Haze 1.5.3，纯 MIT / Apache-2.0 洁净室原创实现；Java 8 归档线保留在 `main@24501fe`）。完成全部 8 个正式页面、Haze 24dp 实时毛玻璃浮岛、V8.1 `<H> → PORTA` Compose 开场仪式、液态弹簧触控反馈、三套视觉主题（暖纸浅色 `#F5F2E9` / 深石墨暗色 `#131416` / 可选终端暗夜 `#000000`）与 `PortaController` 全功能接线（26 个 Kotlin 文件，全部 `<= 500` 行，Kotlin 编译器 **0 报错 0 警告**）。

同时排查并修复 1 处 Astra 控制器桥接回归：`PortaController.java:217` 的 `addMemory` 原传入空字符串 `""` 作为 `source`，导致 `Memories.clean(..., optional = false)` 必抛异常；已对齐旧版 `MemorySheets.java:320` 传入 `"用户手动确认"`（单行修复，未改变存储/加密/网络/计费契约）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 三轮全场景 Compose 视觉审计与 8 大固定 `PortaTags`（`PortaUiAudit`） | 覆盖 `OPENING / HOME / INPUT / SEND / DRAWER / SETTINGS / PERSONAL / PLAZA` 全链路：暖纸浅色首页、软键盘弹起 `2×2` 不压扁、多行输入胶囊与 QQ 式全屏写作台、富文本（嵌套加粗内嵌代码、平衡花括号 LaTeX 公式 `ζ = c / (2√(m · k)) ≈ 0.82`、4 列自适应无裁切表格、语法高亮代码与像素对齐行号查看器、思考摘要预览）、毛玻璃滚屏与顶/底防撞渐隐、抽屉对话/项目与左滑关闭、联体卡片设置、5 协议全称与单价、三层显式记忆、90/365/7 天热力图、广场门禁、深石墨暗色与终端暗夜 | 隔离 Android 14 模拟器 `net_api34`（1080×2400，420 dpi）三轮构建、实拍与逐张目检闭环；终版锁包全套端内测试 `PortaSmoke`（8 项）+ `PortaUiAudit`（24 帧全流程）**9/9 全部通过**（`OK (9 tests)`，69.08s），24 张实拍归档于本机 `<local-evidence-dir>/screenshots\compose-v2\round3` |
| 极端条件压测：深色系统默认浅色冷启、减弱动效 `0.0`、`1.3x` 大字号 | 纯净交付包在系统强开深色（`cmd uimode night yes`）下冷启默认暖纸浅色、零连接文案泄露；`animator_duration_scale=0.0` 下开场与首页不卡死；`font_scale=1.3` 全页无裁切重叠 | `Porta-standard-debug.apk` 深色系统冷启实拍 `21-clean-standard-dark-os-default-light.png` 目检通过（`COLD`，直接呈现浅色暖纸）；减弱动效 `PortaSmoke#home` 通过（`OK (1 test)`，23.8s）；`font_scale=1.3` 全套 `PortaUiAudit` 通过（`OK (1 test)`，64.9s） |
| 离线门禁、零警告构建、v2/v3 验签与纯净 DEX 隔离 | 全套脚本单测、行数限制、13 组跨端契约、`git diff --check` 全过；交付包零测试/夹具符号且双包同证 | `acceptance.test.mjs` 4/4、`acceptance.mjs`（26 个 `.kt` 全部 `<= 500` 行）、`check-mobile.mjs` 13/13、`git diff --check` 全过；Kotlin 编译零警告；`apksigner` v2/v3 及证书指纹 `e696543ebf4839e0bd434f7429891147fc16f7dbaca30ecda49dacb521bbced4` 一致；12 个 DEX 均无测试类或 `porta.invalid` 残留 |

- 最终锁定产物（位于 `<mobile-build-root>/`，未入库）：
  - `Porta-standard-debug.apk`：`19,624,168` 字节（18.71 MB），SHA-256 `3712FDEF172554FAB9EC6176594495FB43B8074789306EA6ED7A799BCD903A13`
  - `Porta-selftest-debug.apk`：`19,645,052` 字节（18.74 MB），SHA-256 `4E5CB2752529A0B689396E1B13A4A60302DFA471F610921E7A6C939FE4FE463E`
- 测后模拟器已安全关停（`QEMU_RUNNING=0`）；未触碰已连接真机 `2955b5ce`。
- 未验证项：OnePlus `PJE110` 真机 120Hz OLED 触感/手势/实时毛玻璃肉眼实测与覆盖安装体验、真实外部多协议 HTTPS 端点流式回复、真实系统 SAF 导入导出 PORTA3 与语音听写、生产 `api.hlhaya.cn` 开启 `PORTA_ENABLED=true` 后的正式 App Link 浏览器 OAuth 回跳与扣费联调、iOS 端 SwiftUI 同步（Windows 无 Xcode）及独立上下文第三方复审。
- 回退方式：`feat/android-compose-ui` 为独立分支，随时可切回 `main@24501fe` 恢复原 Java 8 版本；或按单个 Compose UI 文件与 `PortaController.java:217` 单行回退。

## 2026-12-15 · 第六阶段（真机实测问题收口：默认浅色、矢量自适应图标、多行与 QQ 式全屏输入及上下文内联体验）

基线为 Android `0.15.0-dev.2` 构建 13 工作树。针对 OnePlus `PJE110`（Android 16 · API 36 · 1264×2780 · 120Hz OLED）真机实测暴露出的默认深色、旧版白框图标、多行输入框比例失调与弹窗软键盘避让问题，完成纯前端体验与视觉升级（新增 `ComposerSheet.java` 与 `mipmap-anydpi-v26/ic_launcher.xml` 自适应矢量图标套件，更新 `MainActivity / ChatPage / ChatSheets / StatsSheets / MemorySheets / HistoryDrawer / PersonalPage / Transcript / ReaderSheet / AndroidManifest.xml / values-night/style.xml`，全部文件均未超行限）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 默认浅色模式与冷启启动窗（`MainActivity / values-night/style.xml`） | 首次安装或重置后默认启用浅色暖纸主题（`theme=1`，`#F5F2E9`），在深色系统手机上冷启不闪黑；仍支持设置页自由切回深色或跟随系统 | 隔离模拟器在系统强开深色（`cmd uimode night yes`）下冷启纯净包，实拍 `70-clean-default-light-on-dark-os.png` 确认直接以浅色暖纸进入首页；`SmokeTest` 切深色再切浅色并持久化 `theme=1` 全过 |
| 矢量自适应桌面图标（`mipmap-anydpi-v26/ic_launcher.xml`） | 同步定稿 V8.1 彭罗斯六角标（松墨绿 `#0E6B47` × 温润铜珀 `#C07D2A` × 清瓷浅青 `#92BAA9` + `0.75×` 内六角）与全铺满暖纸底（`#F5F2E9`），支持 Android 13+ 单色主题图标，消除旧 PNG 在 ColorOS / Pixel 桌面上的套框留白 | 模拟器应用抽屉实拍 `78-launcher-icon-emu.png` 目检通过，圆形蒙版边缘全铺满无白框、内六角清晰锐利 |
| 双层多行输入卡片与 QQ 式全屏输入页（`ChatPage / ComposerSheet`） | 1 行保持紧凑卡片；≥2 行或长文自动在右上角浮现「⤢ 展开全屏输入」按钮并在底栏展示「X 行 · Y 字 · 全屏」胶囊，正文享全宽不挤压；点击展开进入独立全屏长文工作台（支持行数/字数实时统计、快捷导入文档/听写、收起保草稿、直接发送，底部栏贴合软键盘） | 模拟器实拍 `71 / 72 / 73`（浅色）与 `77`（深色弹键盘实拍）逐张目检通过，键盘上方工具栏对齐精准无遮挡 |
| 侧栏品牌统一、聊天页项目标识条、轮次内联徽标与随手存记忆（`HistoryDrawer / ChatPage / Transcript / MemorySheets / ReaderSheet / PersonalPage`） | 侧栏标题统一为宽字距等宽 `PORTA`；归属项目的对话在顶栏下方展示可点击「项目 · 名称」条；被固定/排除的轮次在气泡上方显示内联徽标（与气泡合入同一容器避免影响向上翻页锚点），长按提问或自由选词页可一键打开显式记忆确认单；热力图选中日框色改为翡翠绿 | 模拟器实拍 `74 / 75 / 76` 目检通过；`ScrollChecks` 验证将内联徽标与气泡合入统一 `wrap` 后向上补页锚点 `SCROLL PASS anchor=184` 稳定通过 |
| 离线门禁、全套 7 组模拟器回归与纯净交付包核验 | 全部静态契约、7 组模拟器测试无回退；纯净包 DEX 零测试符号且实机可升级安装 | `version.mjs`、5/5 脚本单测、`acceptance.mjs`、11/11 `check-mobile.mjs`、`git diff --check` 全过；`emulator-5554` 实跑 `SmokeTest Light 1.0 (314)`、`Dark OS 1.0 (314)`、`Reduce Motion 0.0 (309)`、`ScrollChecks (anchor=184)`、`Playback`、`HistoryChecks`、`FrameProbe (200 samples)` 全过；纯净包 `Porta-0.15.0-dev.2-debug.apk`（291,796 字节，DEX 521,860 字节，`TEST_HITS=0`，v2/v3 验签通过，SHA-256 `2629E9DE8B95792C801F512B9BDA16E2D729BD93099D8365402806BE28F59FF7`） |

- 实拍证据位于本机 `<local-evidence-dir>/screenshots\v6-final`（9 张 1080×2400 截图），未入库；模拟器测后已关闭（`QEMU_RUNNING=0`）。
- 此前真机 `PJE110`（Android 16）首测帧率基线：`gfxinfo` 817 帧掉帧率 `0.61%`（50% `5ms` / 90% `11ms` / 99% `16ms`），冷启 `310ms`。
- 未验证项：本次新自适应图标与 QQ 式全屏输入在 `PJE110`（ColorOS Android 16）上的真机肉眼手感与输入法实打待用户复核；真实外部多协议端点与线上 `api.hlhaya.cn` OAuth 回跳仍待服务端上线联调；iOS 端同步待 macOS 环境验证。
- 回退方式：纯 Android 前端视图、图标资源与默认主题值改动，未更改任何持久化数据结构或后端接口；按对应前端文件回退即可无损恢复至第五阶段。

## 2026-12-15 · 第五阶段（构建 12–13 后端能力前端完整接线与真机模拟器目检）

基线为 Android `0.15.0-dev.2` 构建 13 工作树。纯 Android 前端 UI 与交互接线（新增 `WorkspaceSheets.java`、`MemorySheets.java`、`ProjectBackupSheet.java`、`ModelSheets.java`、`StatsSheets.java`、`PlazaSheet.java`，更新 `Glyph / ChatFiles / ChatPage / ChatSheets / HistoryDrawer / SettingsPage / PersonalPage / MainActivity`，零后端存储/协议/加解密改动；全部新增与改动文件均在 500 行内，`MainActivity.java` 维持 558 行未超上限）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 项目工作区、三层显式记忆、逐轮上下文标记与 PORTA3 快照（`WorkspaceSheets / MemorySheets / ProjectBackupSheet / ChatSheets`） | 抽屉与「＋」工具面板进入项目与记忆：支持创建/设定/归档/删除项目（保留对话）、移动对话归属、项目内搜索、三层显式记忆（全局/项目/当前对话）增改删查、上下文短摘开关与逐轮 PIN/EXCLUDE 标记、PORTA3 导出（记忆默认关闭需显式勾选 + `FLAG_SECURE` 恢复码）及后台解密预览导入 | 模拟器深/浅双色实测创建项目 `Porta-Mobile`、进入详情、切换逐轮固定、展开短摘与 PORTA3 导出面板、进入项目记忆三层切换；17 张 1080×2400 实拍截图逐张目检通过，二轮抛光修复了短列表弹窗留白、标题孤字换行与 Markdown `**` 符号残留 |
| 自定义模型多协议方言与本机单价配置（`ModelSheets / SettingsPage`） | 仅自定义服务开放，支持 `CHAT / DEEPSEEK / RESPONSES / ANTHROPIC / GEMINI` 五类显式协议、`16–96 KiB` 上下文上限、Anthropic 必填输出上限自动预填 `4096`、Responses 专属推理强度、Gemini 路径字符校验与每百万 Tokens 美元单价 | 模拟器深色（`Responses`）与浅色（`Anthropic`）交互实点并目检 `57 / 58 / 63` 截图，协议切换提示、动态表单显隐与单价双栏均排版清晰无裁切 |
| 365 天本机活动统计、JSON 导出与日/月 USD 预算控制（`StatsSheets / PersonalPage`） | 个人记录页新增 365 天统计与预算卡，支持 `7/30/90/365` 天切换、按实测覆盖率显示（缺失不补零）、确认后 SAF 导出 JSON 报告、复制摘要、日/月 USD 上限及一键关闭恢复 | 模拟器深/浅双色实点并目检 `59 / 60 / 61 / 64` 截图，文案诚实提示未设单价/未知费用拦截与归零恢复路径 |
| 官方 `hlhaya` 浏览器 PKCE 授权与模型广场（`PlazaSheet / PersonalPage`） | 完整实现分组优先/跨分组模型搜索、倍率与 `fixed_sale_rate` 诚实展示、CNY 钱包余额及进入前二次确认；严格遵循 `mobile-core-0150.md` 门禁（`PlazaSheet.LOGIN_ENABLED = false`），站点完成 `porta-android` 注册与 HTTPS App Link 上线前不展示可点登录按钮，保留个人密钥可用入口 | 实拍 `59 / 64` 目检「待站点接入」说明卡与个人密钥卡清晰隔离；官方个人密钥回归（A/B/C/D 账号隔离）在 `SmokeTest` 全过；真实线上浏览器回跳与扣费流程待站点注册上线后联调 |
| 离线门禁、全套 7 组模拟器回归与纯净交付包核验 | 全套脚本与跨端契约、7 组模拟器测试无回退；交付包 DEX 零测试符号且冷启正常 | `version.mjs`、5/5 脚本单测、`acceptance.mjs`、11/11 `check-mobile.mjs`、`git diff --check` 全过；`emulator-5554`（Android 14，1080×2400）实跑 `SmokeTest Light 1.0 (314)`、`Dark 1.0 (314)`、`Reduce Motion 0.0 (309)`、`ScrollChecks (anchor=184)`、`Playback`、`HistoryChecks`、`FrameProbe (176 samples)` 全过；交付包 `Porta-0.15.0-dev.2-debug.apk`（283,207 字节，DEX 505,496 字节，`TEST_HITS=0`，v2/v3 验签通过，SHA-256 `91B3FFC2680C45009E683BC5AA8D4388292104231E3780ECBBF88B910B9ADF34`）冷启实拍 `66-clean-debug-home-dark` 目检通过 |

- 实拍证据位于本机 `<local-evidence-dir>/screenshots\v5-final`（17 张 1080×2400 截图），未入库；模拟器测后已关闭（`QEMU_RUNNING=0`）。
- 未验证项：真实外部 HTTPS 多协议接口（DeepSeek / Responses / Anthropic / Gemini）联调返回、真实 SAF 系统文件选择器读写 PORTA3 `.porta` 与 365 天 `.json` 实机往返、真实 `api.hlhaya.cn` 站点注册 `porta-android` 后的浏览器 OAuth 回跳与模型广场实点扣费、iOS 端移植（本轮仅 Android，对应构建 12–13 后端范围）。
- 回退方式：纯 Android 前端视图与事件接线，未修改任何后端持久化字段或加解密协议；移除 6 个新增 Sheet 类及对应入口调用即可无损退回第四阶段界面。

## 2026-12-15 · 第四阶段（`<H>` → `PORTA` 双态开场动画与 API 站终端日夜色系统一）

基线为 Android `0.15.0-dev.2` 构建 13 工作树。将定稿 V8.1 的 `<H>` → `PORTA` 双态开场动效与 `hlhaya` API 站点终端日夜配色体系（方案③ 柔光翡翠 × 温润铜珀，方案 A 折面排布 + `0.75×` 净空内六角）落地到 Android 原生绘制器、启动页资源与全局界面，并同步对齐 `shared/presentation.json`、iOS SwiftUI `Opening.swift` / `PortaApp.swift` 与 `scripts/check-mobile.mjs` 跨端契约（`MainActivity.java` 557 行、`PortaMark.java` 479 行、`Opening.java` 246 行、`Ui.java` 301 行，均未超上限）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| `<H>` → `PORTA` 双态开场与彭罗斯几何（`PortaMark.java` / `Opening.java`） | 首次冷启播放 2750ms 完整仪式（终端 `_` 步进敲出 `logo.svg` 等比 `<H>` → 外圈 `<>` 张开合拢的同时 `H` 145ms 磁吸旋收成原点并激出六角细环与弹性内六角 → 大写等宽 `PORTA` → 无重落入首页）；后续日常冷启自动精简为 980ms 原点旋绽直入首页；设置「重播开场」始终重放完整仪式；减弱动效直接跳过 | 隔离模拟器全套回归通过：`ReaderChecks.checkMark` 在浅色与深色模式下逐点核验 `t=0` 光标、`t=760` `<H>` 三字符、`t=1780` 完整落锁三折面色值与中心圆核、`t=410` 日常快启及 `dock=1` 首页静态标志与 `x=150` 内六角净空；`FrameProbe (-e reader 6)` 实采集 `PORTA_FRAME,opening` 150 帧样本；实拍 `35-opening-typed-dark.png` 与 `37-home-dark.png` 目检通过 |
| API 站点终端日夜配色全局统一（`Ui.java` / `values*/style.xml` / 全页） | 夜间对齐 `terminal-tokens.json`（`#000000` 纯黑底、`#03100A` 面板、`#3AE8A5` 柔光翡翠、`#E0A342` 温润铜珀、`#0E4A33` 细边）；白天对齐 `terminal-day-tokens.json`（`#F5F2E9` 纸底、`#ECE8DC` 面板、`#0E6B47` 松墨绿、`#C07D2A` 铜珀、`#92BAA9` 清瓷浅青内退面，零外发光） | 实拍 `37-home-dark`、`34-personal-dark`（90 天热力图暗空态 `#0E291E` 与磷光绿阶清晰可辨）、`31-reading-dark`（白天纸底代码/公式）、`32-drawer-dark`（白天抽屉）、`33-settings-dark`（白天设置）6 张 1080×2400 截图逐张目检通过；浅色冷启首次系统启动窗（`38/39/40`）在 `pm clear` 后因软件 Keystore 首次建钥滞留于 `#F5F2E9` + `#0E6B47` 系统种子页，验证了启动窗无白屏闪烁，白天完整欢迎页待后续直接从首页再补拍确认 |
| 隔离模拟器全套自动化测试（`emulator-5554` / `net_api34`，Android 14，1080×2400，420 dpi） | 浅色、深色、减弱动效 0.0、滚动锚点、流式回放、历史归档与开场帧率探针全过 | 7 项全部通过：`SmokeTest (Light 1.0)` `PASS checks=314 mockPOSTs=6`；`SmokeTest (Dark 1.0)` `PASS checks=314 mockPOSTs=6`；`SmokeTest (Reduce Motion 0.0)` `PASS checks=309 mockPOSTs=6`；`ScrollChecks (-e reader 8)` `SCROLL PASS anchor=184 hold=9392 reading=263`；`Playback (-e reader 5)` `PLAYBACK PASS`；`HistoryChecks (-e reader 10)` `PASS history`；`FrameProbe (-e reader 6)` `150` 帧样本 |
| 离线门禁、纯净交付包与 iOS 契约同步 | 版本、贡献规则、11 组跨端移动契约与格式校验全过；可交付 APK DEX 不含测试类 | `version.mjs`、5/5 脚本单测、`acceptance.mjs`、11/11 `check-mobile.mjs`（含 `06-p01.svg` 原始三折面坐标、双态时长 `2750/980`、封印点 `1780` 与飞行曲线反例测试）与 `git diff --check` 全过；交付包 `Porta-0.15.0-dev.2-debug.apk`（v2/v3 验签通过，SHA-256 `91B1CF2E9F18BF7AEFFE89A9B1D61C324D275C6D54328C547738B094B4F9CB8B`）确认 DEX 零测试符号 |

- 实拍证据位于本机 `<local-evidence-dir>/screenshots\v4`（6 张已目检通过截图），未入库；模拟器测后已关闭（0 个 QEMU 进程残留）。
- 未验证项：iOS 端 `Opening.swift` 与 `PortaApp.swift` 仅完成静态契约对齐，因当前为 Windows 主机未在 macOS Xcode 实编运行；真机 120Hz OLED 肉眼观感与二次冷启 980ms 实机录屏；独立上下文复审。
- 回退方式：改动严格限定在表现层、开场绘制与主题令牌（`PortaMark / Opening / Ui / MainActivity` 状态键 `introSeen`、启动样式资源与 `shared/presentation.json` / iOS 对应视图），未改变本机聊天数据结构或后端网络契约；按文件回退即可恢复至第三阶段外观。

## 2026-12-15 · 第三阶段（Android 前端完整收口、核心交互接线与全套端内自测）

基线为 Android `0.15.0-dev.2` 构建 13 工作树。仅修改 Android 前端 UI 与表现层（新增 `ChatSheets.java`，更新 `Glyph / PortaDialog / BackupFiles / PhotoAttachment / ChatPage / Transcript / MainActivity`，未修改任何后端业务、存储、网络协议、测试夹具或 iOS 源码；`MainActivity.java` 555 行未超上限，新文件均在 500 行内）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 隔离模拟器全套自动化测试（`emulator-5554` / `net_api34`，Android 14，1080×2400，420 dpi） | 动效 1.0 与减弱动效 0.0 全套回归、长对话滚动锚点、流式思考回放、历史归档与第 41 轮续聊全部通过 | 全部通过：`SmokeTest (1.0)` `PASS checks=295 mockPOSTs=6`；`SmokeTest (0.0)` `PASS checks=290 mockPOSTs=6`（测后恢复 1.0）；`ScrollChecks (-e reader 8)` `SCROLL PASS anchor=184 hold=9392 reading=263`；`Playback (-e reader 5)` `PLAYBACK PASS`；`HistoryChecks (-e reader 10)` `PASS history` |
| 全屏沉浸代码查看器与自由选择文字（`-e reader 3` 实点） | 代码块右上角展开进入全屏（行号开关、`A-`/`A+`、折行切换、复制），回复工具栏「自由选择文字」独立页可拖选任意段落 | 实拍 `20 / 24 / 25` 逐张目检通过，行号槽、语法着色、控制胶囊与排版均无裁切或错位 |
| 上下文发送范围、回答版本与重生成、升级版「＋」工具面板 | 「＋」面板分离呈现添加图片、语音听写、导入文档选段、上下文范围、临时对话与快速起草（独立图标无重复）；上下文页展示实时轮次/96 KiB 预算条与 64 轮开关；回答工具栏接入版本与重生成面板 | 实拍 `21 / 22 / 23` 逐张目检通过，图标区分清晰、开关与进度条层次自然 |
| 官方 hlhaya 个人记录看板（`-e reader 9` 实拍） | 展示钱包余额（`18.50 USD`）、3 列等宽数字 KPI、横向可滑 90 天活跃热力图（5 阶色标 + 左缘 14dp 柔和渐隐 + 当日详情卡）、模型占比条与官方服务区 | 实拍 `28 / 28b` 逐张目检通过 |
| 消除旧式 `AlertDialog` 与零散 UI 退化 | `PortaDialog` 增加 `FLAG_SECURE` 支持并替换 `BackupFiles` 两处旧式 `AlertDialog`；新增临时对话编辑感顶栏、圆角图片预览芯片及加密备份 PORTA1/PORTA2 选择单 | 编译、离线门禁与全套 `SmokeTest` 回归通过；上述 4 处触发态实拍留待后续交互复核（其中 `FLAG_SECURE` 弹窗按系统安全机制不可截屏） |
| 离线门禁与纯净交付包检查 | 版本、贡献规则、11 组移动契约与格式校验全过；可交付包 DEX 不含任何测试类 | `version.mjs`、5/5 脚本单测、`acceptance.mjs`、11/11 `check-mobile.mjs` 与 `git diff --check` 全过；交付包 `Porta-0.15.0-dev.2-debug.apk`（234,055 字节，DEX 395,000 字节，v2/v3 验签通过，SHA-256 `ECC856A45C74E99D4E13AF5E284A1F4BDF13AAB306A936A93C7735FC23BBDBF0`）确认零测试符号 |

- 实拍证据位于本机 `<local-evidence-dir>/screenshots\v3`（8 张已目检 1080×2400 截图），未入库；模拟器测后已关闭。
- 未验证项：真机触感马达与高刷手感、真实系统文件选择器导入 DOCX 分页拖选与系统语音听写、多版本重生成真实流式联调、临时对话顶栏/备份模式选择单/图片预览条交互实拍、Android 8–10、独立上下文复审与 iOS SwiftUI 对齐移植。
- 回退方式：纯 UI 表现层改动，未修改本机存储格式或后端契约；回退新增 `ChatSheets.java` 与相关前端文件改动即可恢复至构建 13 界面状态且不影响已有数据。

## 2026-12-15 · Android 0.15.0-dev.2 构建 13

| 入口与操作 | 预期 | 实际验证 |
| --- | --- | --- |
| 官方授权后刷新目录，分别传人民币、无币种余额和固定售价 | 保留人民币及固定售价，不能把缺少单位的余额当美元 | 虚构会话通过。CoreChecks 255 项，ArchiveChecks 50 项，另运行 libraryAndStreams 27 项，覆盖有重叠 |
| 对比构建 12、13 普通包与 13 自测包 | 签名一致，普通包不含自测夹具 | 三包的 v2、v3 和证书一致性通过，DEX 分离检查通过 |
| 从系统浏览器核对账号、授权、回跳和流式对话 | 授权后只能发送所选分组并能够核对消费 | 本机 Edge 虚构页面验证了换号二次确认、请求来源及返回链接生成。真机回跳、生产用户登录、实际计费及界面接线待验 |

普通调试包 Porta-0.15.0-dev.2-debug.apk 共 229959 字节，SHA-256 为 5B8E67C5FE0321174749ECF5CDF920CA4903D274123271FFF40F3BDBDFAC8BD2。

## 2026-12-15 · Android 0.15.0-dev.1 构建 12

移动仓基线 main 1aa663d，保留此前工作树。合并验证 0.11 至 0.15 工程范围。详见[接入与回退](mobile-core-0150.md)。所有对话与网站响应均为虚构数据，未对外发布，没有付费请求。

| 入口与操作 | 预期 | 实际证据 |
| --- | --- | --- |
| Android 官方访问控制器与主机接口 | 不收密码和长期密钥，拒绝重复回调、错组、外部地址、图片和过期目录 | PlazaChecks 主机及隔离包通过。另以本地管道将 Java 客户端连接到桌面仓 Go 样例，完成授权、目录、一次发送、跨组拒绝和撤销后 401 |
| 书库内创建项目、显式记忆与分支，切换作用域后使用旧对象 | 搜索和提示隔离，旧对象失效，窄作用域优先，删除项目保留聊天 | WorkspaceChecks 通过，含重复和冲突、超限条目、已排除轮次、原回答重新选择与先前问题重生成边界 |
| 项目加密快照与重新导入 | 按需含记忆，身份不同、错误恢复码、篡改或重复文件不可部分导入 | PORTA3 负例通过，原有 ArchiveChecks 50 项通过 |
| 五类模型配置、正常与中断流、年度估值 | 只保存完整正文，累计用量不重复，缺失量不伪造为零 | ProtocolChecks 通过，含协议头和请求体、原生完成信号、缓存口径、未知费用、预算及 365 日清理 |
| Android 14 net_api34 只读模拟器，安装自测包后用 am instrument 运行 SmokeTest | 开场交接、历史检索、续聊、账号切换、临时对话与旧入口保持正常 | 最终隔离包连续两次 PASS checks=295 mockPOSTs=6。reader 10 为 PASS history，reader 5 为 PLAYBACK PASS，reader 8 为 SCROLL PASS anchor=184 hold=9392 reading=263 |
| 旧包与构建 12 调试、自测包比对 | 签名一致，普通包不含夹具 | apksig 验证三包 v2/v3 及相同证书。普通包 DEX 包含业务类和 PORTA3，不含自测类和模拟服务标记 |

首次冷启动与复测时开场交接超时。窗口检查发现前台焦点先后落在 Android SystemUI 无响应与蓝牙进程错误对话框。系统弹窗消失后，同一最终自测包不改变等待时限通过。该结果仅覆盖模拟器交接行为，不能推出手机掉帧情况。未修改个人手机或系统设置。

最终主机结果为 CoreChecks 252、ArchiveChecks 50 和 libraryAndStreams 27，通过 Java 8 目标和 Android 34 API 编译。普通调试 APK 为 `Porta-0.15.0-dev.1-debug.apk`，229959 字节，SHA-256 为 `C281D03B8613BFD008B939AC70C5FDE0F96A4346D2B2FBCB90603B8C463A1CA3`。以此摘要为准，预检产物不交付。

未在实际网站、真实收费模型、正式 App Links、iOS 或个人手机上测试。原有个人密钥页面仍保留，新增官方入口和功能控件尚未由界面负责人接入。未做独立外审。启用前使用测试账号验证授权拒绝、同名模型切组、重复提交、站点撤权与实际扣费。回退先关入口，保留加密备份及现有安装数据，勿卸载旧包。

## 2026-12-14 · 0.10.0 移动核心工程预览

Android 0.10.0-dev.1，构建 11。以下为本地工作树的验证，基线为移动仓 main 的 1aa663d，保留此前未提交的工作。未推送或公开。入口见[两端接口交接](mobile-core-0100.md)，三个新增选择或展示入口尚未做前端接线。

| 入口与操作 | 预期 | 本次实际证据 |
| --- | --- | --- |
| 已有会话调用上下文预览、开启长上下文，重新生成旧回答，再从该对话新开分支 | 默认最多 10 轮，开启后最多 64 轮。按字节缩短，整轮取舍，不包含其他候选或问题之后的内容 | Android CoreChecks 用 80 轮、中文、表情、33,000 个汉字长答、错序角色和失效控制器验证。分支默认关闭，持久化重读原对话开关成功 |
| 生成 PORTA1 和 PORTA2，恢复中间选中的三版回答和同名同文分支，重复恢复、改动标头并使用错误空间 | 恢复正文和候选顺序，分支数保持不变，无草稿、思考、设置或凭据。异常内容拒绝追加 | Android ArchiveChecks 读取独立 Node 样本，通过恢复、重复导入、回收站、篡改、错码、错空间和五类非法版本位置检查。Node 独立解密比对并验证篡改失败。尚未实测 iOS 互导 |
| 普通发送及重生成收到重复用量尾帧、截断、取消、迟到结果与缺失用量，切换至临时或其他空间 | 只记录一次终态，服务未返回的用量不计入已知部分，临时对话无本机统计 | Android CoreChecks 验证回调队列、日志汇总、无效数值、跨空间、只读快照与日期裁剪。没有接入真实账户、账单或模型 |
| 本地构建自测和调试变体，核对构建 10 和 11 的签名及 DEX | 使用同一调试证书，两个新包签名有效，交付包不含自测类或样本 | ApkVerifier 校验 v2、v3 及证书一致。独立检查 classes.dex 确认新接口存在，调试包不含自测入口、测试类及样本标记。未覆盖安装或在设备上运行 |

- JDK 21、Android 34、仅主机验证用 org.json 20240303。CoreChecks 154 项、ArchiveChecks 50 项通过。独立运行 SmokeTest.libraryAndStreams 计数 27，覆盖有重叠。5 项版本与贡献测试、12 组移动静态检查和差异空白检查通过。旧有 MainActivity 与 SmokeTest 仍超过 500 行，未提高既有硬上限。
- 样本、协议和代码复用仓内历史、累计统计、AES-GCM 与平台系统框架。未增加生产依赖。iOS 19 个应用文件及 1 个离线测试文件已用 tree-sitter-swift 解析。Windows 无 Swift 编译器，未执行 Swift 用例、Xcode 构建、原生页面、真机或独立审查。这些仍是公开发布前的验收项。
- 保留交付文件 `Porta-0.10.0-dev.1-debug.apk`，SHA-256 为 `791BC2E75402E1BE8F5FAF7E638BD0F7104E301CA36C92EF342A44EC5E6D5316`。自测包仅作构建检查，SHA-256 为 `3ED0472B91C8D2FF4E7E75B3C0D0059074F17E6390C774C9E6B4E031E0D03514`。
- 回退时先用能读取 PORTA2 的版本保留全部候选，另存 PORTA1 供旧版读取当前回答。备份恢复码分开保管。不要卸载清空资料或直接回退构建号。若要撤回新功能，在更高构建号内关闭新增入口并保持两种格式的读取能力。旧客户端不能保证保留新增统计与上下文选择。

## 2026-12-14 · 构建 11 已包含的回复完整性修复

同一份虚构回复在改动前的 Android 流式与普通 JSON 解码中，除正常的 `stop` 外，`length`、`max_output_tokens`、`content_filter`、`tool_calls`、`error` 也全部返回了可提交的正文。修复后重放这六种输入，只有 `stop` 返回成功。

| 入口与操作 | 预期 | 本次证据 |
| --- | --- | --- |
| 普通发送及流式发送，模拟不同结束原因，并在截断后补发 `[DONE]` | 传输结束不能覆盖先前的失败。非流式缺省原因、旧流结束标记、正常结束后的用量帧仍兼容 | Android CoreChecks.delivery 通过，包含中英文、表情、混合换行、主候选顺序、未知原因、错误对象、工具字段与无效 UTF-8 |
| 连续发两段文字，第二段到达后立即断流或标记长度截断 | 未完成状态含最后一段有效正文。过滤、工具等异常终帧不追加正文 | JVM 检查累计进度和结尾，未在设备上操作复制按钮 |
| 从旧回答重新生成，草稿保留未发送文字，模拟长度截断 | 只请求一次，旧回答、草稿、版本与成功记录不变，不新开分支 | CoreChecks.queue 用两种响应格式验证存储快照与完成、失败回调。未连接真实账户，不能据此判断服务端计费 |

Android 采用 JDK 21、Android 34 和测试用 org.json 20240303。CoreChecks 128 项、ArchiveChecks 28 项通过。SmokeTest.libraryAndStreams 在主机独立执行，27 条计数通过，覆盖范围有重叠。版本与贡献测试 5 项、移动静态检查 11 组通过，含两端错误映射反例。独立包 `com.hlhaya.porta.selftest` 构建与 APK v2/v3 签名校验通过，SHA-256 为 `35E3E9D0B8B70E3680CB16F28C6769A138B1F9067AA0FBF550EA4E5502327A00`。只用于构建检查，未安装，验证后清理。未改既有构建 10 交付物，未做真机、独立审查或发布验收。

iOS 仅完成 18 个应用文件及 1 个测试文件的语法解析和映射检查，Windows 本机没有 Swift 编译器。以下命令供 macOS 在仓库根目录离线回放，测试目录不属于应用编译目标，单独提供个人页的错误类型。通过后仍需在 Xcode 验证实际应用。

```sh
(
  set -eu
  work="$(mktemp -d)"
  trap 'rm -f "$work/reply-checks"; rmdir "$work"' EXIT
  xcrun swiftc -swift-version 5 -parse-as-library ios/Porta/{Service,Conversation,RequestLog,AnswerVersions,ChatArchive,Reply}.swift ios/Tests/ReplyChecks.swift -o "$work/reply-checks"
  "$work/reply-checks"
)
```

结束原因依据 [Chat Completions 返回字段](https://developers.openai.com/api/reference/resources/chat) 和仓内兼容约定。换行与事件边界参考 [WHATWG 事件流规范](https://html.spec.whatwg.org/multipage/server-sent-events.html#event-stream-interpretation)。未引入生产依赖，未改存储结构。若需撤回，按本节范围一起回退解码、错误处理和对应测试，保留原有工作树改动。已被旧版当成成功的记录没有可靠标记，不能自动修复。

## 2026-12-14 · 0.9.0 对话核心工程预览

移动仓 main 基线 1aa663d，包含工作树内之前的历史、备份和界面改动。此次只加核心、平台适配、事件方法、测试和交接说明。没有新增可见按钮，界面接入按[对话核心交接](mobile-core-090.md)单独验收。未改桌面端、公开仓库或推送版本。

| 入口与操作 | 预期 | 证据及空白 |
| --- | --- | --- |
| 回答菜单调用重新生成，分别正常、失败、取消、切空间后迟到 | 只用原问题前的十轮和原问题，成功才计入记录。原草稿、旧答案不丢失，重复点击不会重复请求 | CoreChecks 的延迟回调及失败替身通过。未请求真实付费模型 |
| 打开旧回答选另一版，再切换尾答版本并重读存储 | 较早回答开分支，不截断原历史。搜索、导出、备份与后续请求仅用当前正文。图片问题不静默降级 | JVM 验证旧记录、序列化、候选上限、分支、临时统计、空间令牌和正文隔离。前端按钮、真实服务返回和重启后的菜单待联调 |
| 语音和文档入口返回预览，选段后确认一次，换聊天后尝试复用 | 只插入原输入框，取消不发送。过长或无效内容失败 | 验证 UTF-16、跨页表情、DOCX 正文、删除修订、实体拒绝、超限、二进制、空听写和草稿合并。真实麦克风授权、系统文件选择及两端预览操作待验 |
| 在带 Markdown 的回复中搜索，继续第 41 轮，按命中消息回看 | 正文标记去除，保留轮次与锚点。发送一条新问题，历史共 82 条消息 | 历史定位与续聊用例在只读 Android 14 隔离模拟器通过，输出 PASS history。原 safe local files 失败已修复 |

- 主机 JDK 21、Android 34 平台与仅测试用 org.json 20240303。CoreChecks 45 项、ArchiveChecks 28 项通过。另将 SmokeTest 的 libraryAndStreams 原方法在主机独立运行，方法内 27 条计数通过，覆盖部分重叠。贡献及版本 5 项、移动静态检查 10 组、git diff --check 通过。iOS 以 tree-sitter-swift 0.7.4 解析 18 个文件及检查 Xcode 工程引用，未在 Xcode 编译、签名或上机。
- 仅在本轮只读 net_api34 的 com.hlhaya.porta.selftest 运行虚构数据。首次越过旧的搜索摘要错误后，主回归在 launch handoff 等待超时。窗口检查发现启动器和系统界面 ANR 弹窗占据焦点，选择系统等待后原包重测通过，结果 PASS checks=295 mockPOSTs=6。历史专项参数 -e reader 10 单独通过。没有修改动画或系统设置。这个环境不能用于判定帧率，未用真机和真实语音。
- Android 0.9.0-dev.1，构建 10。android/build.ps1 的隔离包和调试包均通过 v2 和 v3 验签，只有 INTERNET 权限。开发包 Porta-0.9.0-dev.1-debug.apk 为 197191 字节，SHA-256 为 `0036D5DB13E276D83415341A9CAC1FD655D6805606DB667C2F7B3DD2B5ABF2F5`。核对 DEX 包含四个新实现且无测试入口、检查类及测试域名。独立自测包 SHA-256 为 `86BD096CC5FAE0E743CA82DA490D465107F00EA8B7DE8D0EAD5478451B34CB7A`。调试签名不作生产分发。
- 回退前先在隔离测试资料上验证。可先撤下前端调用并保留兼容读取，早期客户端重写历史可能丢失未选中的版本。对外备份只含当前正文，无法用于恢复全部候选。不得为回退而卸载日常用包。没有独立复审或真实账号测试。

## 2026-12-14 · 第二阶段（Android 全页面前端升级与主流交互补齐）

基线为路径 1 之后的工作树（合并并发后端改动：归档/多命中定位/长对话、加密备份/临时对话/图片附件）。仅修改 Android 前端 UI 与交互表现层（新增 `ReaderSheet.java`、`SettingsPage.java`，更新 `Motion / Ui / Glyph / PortaDialog / ThoughtPanel / ReplyBody / Transcript / HistoryDrawer / PersonalPage / Companion / MainActivity`，未修改任何后端数据契约、密钥/网络/计费逻辑、测试源码或 iOS 源码）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 历史抽屉（浅色 / 深色 / 回收站） | 右侧 26dp 圆角抽屉、衬线品牌头与空间徽章、焦点高亮搜索栏、孔雀绿「新对话」卡片；底部整合槽含「个人记录」直达入口，图标中轴与文字左沿齐平 | 隔离 Android 14 模拟器 `net_api34`（1080×2400，420 dpi）安装纯净可交付 Debug APK 实拍验证；首轮检出的底部三行图标中轴与字阶偏差已一次修齐并复拍确认 |
| 设置页、模型服务与连接电脑（浅色 / 深色） | 拆分 `SettingsPage`，采用分组编辑感卡片与自绘平滑动效开关替代旧式系统 `Switch`；模型服务与连接电脑卡片化并消除残留旧式 `AlertDialog` | 浅色（含顶部与滚底新增备份分组）、深色、模型服务、连接电脑及「清空历史对话」`PortaDialog` 确认弹窗均通过实点击与 1080×2400 截图核对 |
| 个人记录看板与 90 天热力图（本机浅色 / 深色） | 卡片化头部、等宽数字 KPI、横向可滑 20dp 触控热力图（26dp 热区、自动滚至最新一周、左缘 14dp 柔和渐隐、5 阶色标与温润日期明细卡） | 浅色与深色实拍通过；首轮检出的深色 0 次方格偏暗、左缘硬裁切与本机说明单字换行问题已一次修齐并复拍确认 |
| 离线门禁与纯净交付包检查 | 版本、贡献边界、9 组移动静态契约与格式校验全过；可交付包 DEX 不含测试类与模拟地址 | `version.mjs`、`version.test.mjs`（2/2）、`acceptance.test.mjs`（3/3）、`acceptance.mjs`、`check-mobile.mjs`（9/9）与 `git diff --check` 全过；可交付 Debug APK `Porta-0.4.0-debug.apk`（180,807 字节，DEX 279,132 字节，v2/v3 验签通过，SHA-256 `E854B1F77DB23719CB4188ADAB490C67642BAC5B330A4E3827BC4E6E98C0A789`）确认零测试符号 |
| 进程内模拟自测（`SmokeTest` / `ScrollChecks` / `Playback` / `HistoryChecks` 及需模拟数据的全屏代码查看器、自由选字、官方看板） | 全套自动化校验通过并实拍对应页面 | **当前受并发后端阻塞未完成**：独立自测包在 `emulator-5554` 执行时于前置阶段即报 `FAIL safe local files after=30`——原因为并发改动在 `ChatBook.java:119` 变更了搜索预览格式（`"第 N 轮回复 · " + snippet(...)` 且未去除 Markdown 标记），与 `SmokeTest.java:159` 既有断言 `.equals("important")` 冲突，阻断所有后续 UI 与 `reader` 用例；遵照前后端分工边界未越界修改后端及测试文件，待 Astra 修复后补跑全套自测与模拟页实拍 |

- 实拍证据位于本机 `<local-evidence-dir>/screenshots\full-v2`（12 张 1080×2400 实机可交付包截图），未入库；模拟器测后已关闭。
- 已实现待补测项（待 `SmokeTest.java:159` 解阻后实拍/自测验证）：`ReaderSheet` 全屏沉浸代码查看器（行号/折行/字号调节/复制）与自由选字层、`PersonalPage` 官方模式余额与模型占比条、`PortaDialog` 超过 6 个模型时的实时搜索过滤、`Transcript` 滚动自动收键盘与用户气泡长按菜单、`ThoughtPanel` 思考耗时保留、`Motion` 触感反馈与横向转场。
- 其余未验证项：真机触感马达与高刷手感、中文输入法组合上屏、Android 8–10、独立上下文复审；iOS SwiftUI 对齐待 Android 视觉定稿后开展并留待 macOS/Xcode 验证；AOCI 索引待最终定稿提交前统一维护。
- 回退方式：纯 UI 表现层改动，未涉及本机加密存储、备份格式或网络契约；回退前端 UI 文件即可恢复上一版观感且不影响已有本机或官方空间数据。

## 2026-12-14 · 图片、临时对话与加密恢复

本地开发版以 1aa663d 和已有界面、历史改动为基础。未修改发布版本，不用个人资料或付费接口验收。

| 入口 | 操作与预期 | 已验证范围 |
| --- | --- | --- |
| 聊天 → ＋ → 添加图片 | 选带方向信息的图，确认方向、预览和移除。重新选择并附文字发送，之后追问。历史只保留文字和图片标记。失败不重发，切对话、换空间或结束临时会话不携带原图 | 主机验证本轮图文消息、后续纯文本和字段排除。原生解码、预览、失败提示和系统选择器待测 |
| 聊天 → ＋ → 临时对话 | 在原会话留一份草稿，进入后连续问答，切后台再返回，结束后原草稿恢复。重启确认无临时记录，本机统计不增加，切换时不开场重播 | 两端持久化保护有正反静态断言，检查 iOS 开场状态位置。后台恢复、官方授权失效、真机历史和计数待测 |
| 设置 → 加密备份和恢复 | 分开保存恢复码与文件。验证后取消一次，再确认追加，重复导入应跳过。切换密钥、错码、篡改、超限均不写入。现有草稿与回收站不被覆盖 | 主机覆盖独立加密样本、正常往返、错码、错空间、文件篡改、截断、重复、容量、空对话草稿和字段排除。系统文件写入、设备重启与两端交叉导入待测 |

- 在仓库执行 `node --test scripts/acceptance.test.mjs scripts/version.test.mjs`，5 项通过。版本和贡献检查、`node scripts/check-mobile.mjs` 的 9 组检查及 `git diff --check` 通过。加入个人备份误提交的拒绝样本。
- Android 用 `android/build.ps1 -SelfTest` 构建独立测试包，清单只有联网权限，调试签名 v2/v3 通过。APK SHA-256 为 `89961637FAD3ACE03B4EF1F4CA5ACC2FB353608872B2D6B354AC274BCB855838`。从该次编译的 classes 运行 `com.hlhaya.porta.ArchiveChecks`，JDK 21、仅测试使用的 org.json 20240303 与 Android 34 平台类，28 项通过。固定密文来自 Node 的 AES-256-GCM 实现，另做篡改反例。格式参考 [Android 密码算法说明](https://developer.android.com/privacy-and-security/cryptography) 和 [CryptoKit 组合数据约定](https://developer.apple.com/documentation/cryptokit/aes/gcm/sealedbox/combined)。不在仓库保留构建产物。
- iOS 工程引用检查通过。使用 tree-sitter 0.25.2 与 tree-sitter-swift 0.7.4 解析 11 个 Swift 文件，无语法树错误。Windows 主机未运行 Xcode，语法检查不覆盖类型、签名和原生行为。 未在真机或模拟器执行本轮点击和网络回归，未做独立复核或发布。
- 回退时保留旧数据文件，移除本轮入口及配套模块即可。没有修改已有本机存储格式。已导入的对话按普通历史处理，回退版本不会自动删除，使用测试副本验证。外部备份与恢复码单独保管。

## 2026-12-14 · 历史定位与长对话

- 基线 1aa663d 及现有界面修改。历史中归档一条带草稿的置顶对话，普通列表隐藏，搜索和已归档仍能定位，移入回收站后普通搜索不可见，恢复仍保持归档。输入多次出现的词，点更多匹配消息和具体轮次。检查草稿、分支消息定位与无结果状态。
- Android 在 40 轮虚构记录中发送第 41 个问题，预期只请求一次，附带最近 10 轮正文、保留最早记录。测试入口为独立自测包的 instrumentation 参数 -e reader 10。普通对话累计 400 轮或长文预算用尽后不删除历史。归档不释放容量。
- 仓内版本、贡献规则及 8 组移动静态检查通过。独立测试 APK 编译和签名通过。随后历史抽屉图标另有并行更新。只读 Android 14 模拟器安装时 package 服务断开，未完成端内验收。另用 JDK 21 和仅供测试的 org.json 20240303 在主机直接执行自测包编译出的 HistoryChecks.context、ChatBook 和 Relay，归档、恢复、回收站隔离、草稿与消息定位、容量限制、思考字段排除均通过。40 轮后可追加第 41 轮，保留 82 条消息，请求体为第 31 至 40 轮加当前提问。此项不覆盖设备加密写入与点击。iOS 仅验证项目引用和静态约定，未用 Xcode 编译。未使用真实账号，未发布，未独立复审。
- 归档状态是可选字段。撤回时旧客户端会重新列出已归档项并可能在保存时丢弃该标记。先用测试副本复核长历史和草稿，不清空正式资料。

## 2026-12-14 · 路径 1（Android 先行）编辑感视觉体系与对话主界面精修

移动仓基线 `1aa663d`，仅改动 Android UI 层（新增 `PortaDialog.java`，更新 `Ui / Glyph / ActionSheet / ChatPage / ThoughtPanel / ReplyText / ReplyBody / Transcript / MainActivity / HistoryDrawer`，未改动 `shared/presentation.json`、网络/扣费/密钥/多空间契约与 iOS 源码）。测试环境为隔离 Android 14 x86_64 模拟器 `net_api34`（1080×2400，420 dpi，SwiftShader，仅虚构对话与进程内模拟 HTTPS，未接触真机或真实服务）。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 冷启动与空态首页（浅色 / 深色 / 1.3 倍大字号） | 沿用三折面标志与开场落位，顶栏模型胶囊与状态点清晰，2×2 暖铜×孔雀绿编辑感卡片不溢出、不暴露连接设置 | 1080×2400 浅色、深色与 1.3 倍字号对照截图核对通过；重复点击不同快捷起草项改为替换前缀不脏拼接 |
| 对话阅读（`-e reader 3 / 4 / 1`：思考摘要、公式、代码块、表格、引用、清单） | 思考胶囊展开/收起流畅且不挤压下方标题，代码块与表格 360° 连续圆角描边，行内代码与中文留白自然，滚动上下边缘柔和渐隐 | 改版前后同尺寸截图逐项核对通过；首轮检出的代码块/表格顶边描边覆盖与行内代码紧贴中文问题已二次修齐并复拍确认 |
| 流式思考回放与长对话补页锚点（`-e reader 5`、`-e reader 8`） | 等待与思考期标志轻呼吸（减动效关闭），补页与回读不跳位，收尾全文与原数据逐字一致 | `PLAYBACK PASS`；`SCROLL PASS anchor=184 hold=9392 reading=263` |
| 底部工具面板与统一弹窗（`ActionSheet` / `PortaDialog`） | 替代原系统老式 `AlertDialog`，工具面板分离附件与快速起草，错误提示卡片支持手动关闭且保留原报错文案与草稿 | 工具面板截图通过；`SmokeTest` 正常动效 `PASS checks=300 mockPOSTs=6`，系统关闭动画（0 倍）`PASS checks=295 mockPOSTs=6`（测后已恢复 1 倍与 1.0 字号） |
| 离线门禁与交付包检查 | 版本、贡献边界、7 组移动契约通过，交付包不含测试夹具 | `version.mjs`、`version.test.mjs`（2/2）、`acceptance.test.mjs`（3/3）、`acceptance.mjs`（`MainActivity.java` 558→549 行）、`check-mobile.mjs`（7/7）与 `git diff --check` 全过；交付包 `Porta-0.4.0-debug.apk`（156,231 字节，v2/v3 验签通过，SHA-256 `1AE12C08B5034A0455F7488A7C1B1C29D73ADE54FC676DC6E644927FE4490D6F`）DEX 无测试类 |

- 对照证据位于本机 `<local-evidence-dir>/screenshots\before` 与 `after-final`（含 01–08 组 1080×2400 同尺寸截图），未入库。
- 未验证项：真机触控与高刷手感、中文输入法组合上屏真机录屏、Android 8–10、独立上下文复审；iOS 端待 Android 定稿确认后同步移植并留待 macOS/Xcode 验证；AOCI 索引待本路径视觉定稿与提交前按实时 Guide 维护对齐。
- 回退方式：纯 UI 表现层改动，未涉及本机加密存储或契约结构，回退该组 UI 文件即可恢复 `1aa663d` 原观感且不影响已有本机数据。

## 2026-12-14 · 贡献验收与界面交接

- 入口为 CONTRIBUTING.md 和 docs/frontend-handoff.md。对照三份 Issue 表单及 PR 模板，解析 YAML 并检查选项、必填字段、工作流只读权限、脚本路径和新增文档链接。
- 在根目录运行 `node --test scripts/acceptance.test.mjs`。三组通过，覆盖分层、隐私文件、空描述与正常对照。再用本地模拟 PR 事件执行 `node scripts/acceptance.mjs`，完整描述通过，未填写模板、缺失验证标题和空正文均被拒绝。
- 移动端七组离线检查通过。三个旧文件超出 500 行，按现有行数限制增长。此次不改端内逻辑，未重建 Android 或 iOS。
- 仅作者自查。远端工作流、分支保护、私密报告渠道和独立复审均未验证。公开接收贡献前按风险完成复核。撤回时保留应用代码及历史，撤销对应治理提交并按实际源码重新验证索引。

## 2026-12-14 · 0.4.0 个人记录与官方对话

Android 版本号 9，测试环境为 Android 14 隔离模拟器。APK 调试签名 v2、v3 验证通过，检查正式调试包 DEX 无测试入口或模拟凭据。SHA-256 为 `4F499D43FB0966D5F7BB861A5A5C670232AD586CE37F34D93755FF565AD04ECE`。

| 入口与操作 | 期望及实测 |
| --- | --- |
| 设置 → 个人记录，用无效密钥和 A 分别授权 | 先拒绝，后显示钱包及近 90 天。模拟余额 18.50 USD，累计 881 次，461,644 tokens，8.81 USD。已截取页面 |
| A 发送、写草稿、退出，切到 B 后再回到 A | 原本机草稿可见。B 显示 0.00 USD 密钥额度，不见 A 的余额、正文和草稿。A 恢复原草稿和历史。解密测试容器无官方密钥明文 |
| C 模型成功但用量 503，D 用量 403 | C 显示额度暂不可用，D 被拒绝且未创建个人空间 |
| 开关系统动画，执行隔离自测 | 两轮分别通过 300、295 项，各 6 次模拟 POST。首次扩展测试误将字段标签当作输入框，已修正定位重跑 |
| `node scripts/check-mobile.mjs` | 七组通过，包含错误地址、遗漏作用域和串写存储的反例。iOS 仅做源码、工程引用与约束检查 |

本轮未访问生产、未做真实扣费或个人手机操作。iOS 需要 Xcode 编译和设备验证。未独立复审，未发布。回退时先导出新增对话，旧版不会显示官方分区。

## 2026-12-14 · 0.3.4 可展开的思考过程与摘要

移动仓基线 `5298fa2`。Android versionCode 8，本地调试签名。只用 Android 14 隔离模拟器、虚构对话与进程内模拟 HTTPS。图像和视频均为模拟器上的演示。真机记录仅适用于下方的 0.3.3。没有调用真实付费接口，尚未公开。

### 接口与存储

沿用 `POST /v1/chat/completions`。按 [DeepSeek 思考模式](https://api-docs.deepseek.com/zh-cn/guides/thinking_mode/) 读取首个选项的 `delta.reasoning_content` 或 `message.reasoning_content`。同时接受兼容服务单独返回的 `reasoning_summary` 字符串。两者同时出现时优先摘要，流式场景固定使用先出现的有效字段。两种内容不会拼接。没有接入 OpenAI Responses API，不解析正文中的标签，也不会为显示思考另发请求。

成功回复的可选思考字段随本机历史存储，限 8192 个 UTF-16 单元，溢出时追加省略号，避免截断代理对。展示用纯文本。Android 的思考更新每约 80 ms 合并，首个正文到达时补齐最后一个增量。发送、分享、复制整条回复、引用和 Markdown 导出读取正文。停止与错误保留草稿，没有正文时不提交问答。

### 入口、操作和验证结果

| 入口和操作 | 预期 | 实测 |
| --- | --- | --- |
| 发送普通消息、接收带思考的 JSON 回复，再发一条 | 旧记录兼容，新的思考可回看，后续请求仅携带问答正文 | 非流式模拟回复可展开、收起。下一次 POST 有三条消息，未带思考字段或样例思考文字。Markdown 导出也未附带 |
| 按 Android 说明运行 `-e reader 5` | 预览摘要，直接衔接 Markdown 正文，再展开和收起 | PLAYBACK PASS。核对整条原文、保存的摘要、公式与代码。仅一次模拟 POST |
| 未提供思考、思考与正文同帧、服务只返回思考、字段错误、超长或混合两类字段 | 无空面板，不把思考混入正文或冒充回答 | ThoughtChecks 通过，包括截断处的双单元字符、纯文本、摘要优先和首段补齐 |
| 在思考中展开后停止，在正文输出中停止，随后模拟请求失败 | 保存输入草稿，移除未完成思考，旧回调不污染下一条 | 完成两轮后共五次模拟 POST，历史保持四条。普通和关闭动画分别通过 241、236 项检查 |
| 重开应用，点摘要、打开键盘、输入后收起，切换到深色样例 | 历史可重看，键盘起落时不抢走阅读位置 | 冷启动后摘要收起，点击可重看。浅色与深色均保留展开位置和输入的 Hello。720×1560 模拟器中点击 (330,1480)，原来输入栏下沿 4 dp 区域未响应，中心可输入。修复后相同坐标 `mInputShown=true`，验证生成时不打开键盘 |
| 同签名覆盖安装并启动 | 版本更新，首装时间不变 | 模拟器 0.3.3 → 0.3.4 覆盖安装成功，首装时间均为 13:29:25，交付包冷启动可见首页 |
| iOS 查看思考和摘要、切换历史、停止输出 | 与 Android 保持一致 | 更新 SwiftUI 与本机数据字段，检查文案、长度上限和出站字段。Windows 无 Xcode，编译、旧数据迁移和交互均待验证 |

### 帧采样与回归

使用 `android/measure.ps1` 单独测量既有场景，不含录屏或新思考内容。两批使用同一个 0.3.4 自测 APK 和同一模拟器，随后仅调整输入栏点击范围并补充测试，保留全部结果。每一批四轮，完整开场超时帧 51/360 和 15/396，700–1150 ms 的最大间隔分别为 83.3 / 16.7 / 33.3 / 16.7 ms 和 16.7 / 16.7 / 16.7 / 16.7 ms。长对话滚动超时 114/453 和 100/465，流式输出超时 37/618 和 46/606。两次补页和回读检查均为 `SCROLL PASS anchor=120 hold=6604 reading=200`。本轮数据波动明显，滚动超时比例高于 0.3.3 上次模拟器采样。没有随机交错对照，无法据此确认原因或推算真机表现。

### 复现与恢复

- 运行 Android 的正常和独立测试构建、`node scripts/check-mobile.mjs`、`node scripts/read-probe.mjs`、`node scripts/read-frames.mjs`、`git diff --check`。检查包含遗漏处理字段和把思考带入请求的反例。L2 检查 8 项通过、1 项提醒、0 项失败，AOCI 未初始化。作者复核，尚未独立审查。
- 交付 APK 143943 字节，SHA-256 为 `ad0effba04bdc1fe32ef8a2e1cf56c8adf25a6e7051a75529bda4c673aaaa29b`。v2/v3 调试签名验证通过，仅网络权限，交付 DEX 不含自测、模拟服务或采样代码。`Porta-0.3.4-思考演示.mp4` 为 13.45 秒原速录屏节选，录制于修复输入框下沿之前。交付版对应自测包已重新执行相同场景。
- 可用 `5298fa2` 在隔离环境重建无思考区的基线。保留旧问答字段，新增内容为可选字段。不要卸载用户安装或强制降级，修正后用同签名更高版本覆盖。

## 2026-12-14 · 0.3.3 开场衔接和长对话

以移动仓 `2a92356` 为基线。正式包版本 0.3.3，versionCode 7。只做本地调试签名，未公开。测试用独立进程、虚构会话和模拟 HTTPS，不使用真实服务与私人对话。

### 卡顿定位

首次只比较整体卡顿比例，无法判断有无刻意停留。增加 `FrameProbe`，在同一个 Activity、同一个窗口交替运行等长圆点移动和真实首页开场。圆点只做位移。开场使用原来的页面构造与标志绘制。每组四轮，交换先后顺序。成对实验给 0.3.2 的源码快照加同一采样器，包名后缀 `.basetest`，和新版 `.selftest` 共存。模拟器 Android 14 x86_64、4 核，通常 720×1560、320 dpi、60 Hz，动画 1 倍。采样与录屏分开。

**可重复的停顿来自时间安排。** 旧版最后一个字母在 765 ms 完成，标志在 790 ms 停止变化，到 910 ms 才开始位移。首轮四次测得交接附近的最久帧间隔均为 116.7 ms。期间没有新画面要提交，即使主线程空闲也会感到停顿。新版在 716 ms 开始移动，1355 ms 落位。字标淡出、两层标志交接、标题与输入区出现时间也随之调整。整体仍约 1720 ms。历史对话打开时首屏与标志有短暂交叠，避免两者同时透明。

| 同一条件下的四轮实验 | 旧版交接区间每轮最大帧间隔，ms | 新版同一指标，ms |
| --- | --- | --- |
| 宿主显卡，后段高负载 | 100 / 100 / 116.7 / 116.7 | 66.7 / 33.3 / 83.3 / 83.3 |
| SwiftShader，首次对照 | 166.7 / 116.7 / 116.7 / 116.7 | 16.7 / 33.3 / 33.3 / 16.7 |
| SwiftShader，最终包复核 | 同上旧版 | 16.7 / 16.7 / 16.7 / 16.7 |

**仍有独立的环境波动。** 宿主显卡模式下，单个圆点的帧间隔 P90 从起初的 16.7 ms 变为 66.7 ms，切到 360×780、160 dpi 也未消除超时。重启这台隔离模拟器并改用 SwiftShader 后，首组圆点四轮的交接区最大间隔都为 16.7 ms。两项条件同时变化，不能单独归因于显卡、驱动或模拟器。窗口时间戳来自 FrameMetrics，统计场景触发后 700 至 1150 ms 内结束的相邻 Vsync 间隔，含主动静止。超预算只按系统提供的单帧时限计算，不能替代实际呈现帧率。之前 0.3.2 所用的 gfxinfo 统计口径另计。

### 长对话与流式压力测试

测试在同一台 SwiftShader 模拟器上分批执行。每组四轮，构造 40 轮含代码和公式的会话，测量最近一批从底到顶的滚动，以及每帧注入一段累计文本、持续 2.4 秒的回复。UI P90 为每帧动画、测量布局和绘制时间之和的第 90 百分位，不含缓冲交换。超时帧按窗口时限计，分母为实际采到的帧数。

| 场景 | 0.3.2 | 0.3.3 中间版 | 0.3.3 最终包 | UI P90 旧版 → 最终 |
| --- | --- | --- | --- | --- |
| 完整开场 | 16/360 | 17/395 | 11/400 | 0.9 → 0.8 ms |
| 长对话滚动 | 124/432 | 145/373 | 25/553 | 1.4 → 1.2 ms |
| 流式输出 | 36/573 | 116/507 | 18/637 | 6.7 → 3.4 ms |

中间版在滚动与流式压力下变慢。最终版仅在按下时创建按钮动画，长段连续追加时合并相邻更新。滚动按时间推进，按下时停止。回读超过两屏时延迟尾部排版，接近尾部或完成、停止时补齐。录屏和帧采样分开。各批次宿主负载不同，最终包和旧版没有随机交替测试，不能把所有差异归给单项修改或推算真机帧率。

### 功能验收

| 入口和操作 | 预期 | 实测 |
| --- | --- | --- |
| 覆盖安装后打开应用，在设置重播，轻点跳过，再关闭系统动画 | 沿用原数据目录，显示完整标志与首页，能立即跳过 | 0.3.2 → 0.3.3 安装成功，系统首装时间均为 13:29:25。交付包冷启动和设置重播可见标志组装和主页。自测覆盖跳过与减少动态效果。 |
| 40 轮对话回到页首，补入更早的消息 | 每帧最多插入一轮，原先读到的第一行不跳位 | `ScrollChecks` 使用已挂到窗口的视图，补页前后屏幕位置偏差不超过 1 px |
| 按住生成中的回答，回读较早内容，随后点「回到最新」 | 手指下的内容保持原位，远处的增量延后排版，回到末尾显示全部原文 | 独立运行和采样脚本各一次通过。首行坐标 120 px，按住时滚动偏移保持 6604 px，回读后保持 200 px。核对离屏尾句延后出现、点箭头后显示完整尾句、完成后回到底部。 |
| 连续追加短句、强调、公式、代码、分段长文，中途停止 | 复用末段，结构变化重新解析，组合字符完整，停止后可复制 | 纯文本和加粗前后视图身份一致。覆盖修订原文、半截分隔符变成公式、约 2.6 万字符分段、代码围栏、消息停止与请求隔离。分段模拟响应得到 PLAYBACK PASS，最终回复与原文一致。 |
| 点复制、查看代码和历史、唤起键盘 | 复制图标在原位短暂确认，回读不被键盘打断 | 实测点复制代码出现绿色对勾，恢复后能切换换行。第 37 轮标题在输入 Hello 前后及收键盘后位置一致，点箭头回到第 40 轮，保留草稿。 |
| iOS 标志、流式回复和复制按钮 | 落位时钟对齐，生成中根据内容高度跟随，保留减少动态效果 | 工程引用、跨端文案与静态时序检查通过。未运行 Xcode 编译、iOS 模拟器或真机 |

### Android 16 真机复核

经许可在 PJE110 上用独立包 `com.hlhaya.porta.selftest` 测试虚构对话。安装前确认无同名包，采样前核对版本和包摘要，完成后核对安装时间和摘要，卸载并复查。只收集测试窗口的帧时间和断言结果，没有截屏、录屏、读取个人数据或改动手机设置。

- 系统动画 1 倍，应用启动后同窗口重播四轮。700–1150 ms 交接期每轮最大帧间隔均为 8.3 ms。开场共 6/827 帧超时，全部位于前 790 ms。四次为每轮首帧，包含页面布局。首轮另有两帧绘制指令耗时 21.2 和 28.9 ms。移动和落位分别为 0/272、0/189 帧超时。未在手机做旧版对照或进程冷启动计时。
- 40 轮滚动超时 4/883 帧，持续追加超时 4/968 帧，这两组帧间隔 P90 约 11 ms。锚点、按住暂停和回读通过，`SCROLL PASS anchor=153 hold=6769 reading=255`。原始数据在本地性能测试目录的 `phone-6.csv`、`phone-7.csv`、`phone-summary.txt` 和 `phone-scroll.txt`。演示视频来自模拟器。

### 复现与恢复

- 在 `android/README.md` 所述工具链运行正常构建与 `-SelfTest`。执行 `android/measure.ps1`、`node scripts/read-probe.mjs`、`node scripts/read-frames.mjs`、`node scripts/check-mobile.mjs` 和 `git diff --check`。旧版延迟位移、取消跟随时忘记停止回调、缺失帧字段均有负例。初版滚动采样早于首次布局，距离为 0，样本不足而失败。改成首次绘制后启动，重新采集两版本。最终隔离测试正常动画 214 项、关闭系统动画 209 项通过，各 4 次模拟 POST。随后恢复 1 倍。
- 本地 `Porta-0.3.3-性能测试` 含原始帧数据与分组汇总。`before` 首次定位，`old/new` 初测，`quarter` 低分辨率，`a32/a33` 宿主显卡对照，`soft32/soft33` 软件渲染对照，`final` 最终包。6 为开场和圆点，7 为滚动和追加文字。`scroll.txt` 验证手指和锚点。采样不记录正文、按键、系统日志或账户。
- 交付 APK 为 139847 字节，SHA-256 为 `8572af77c53c2c94be9474d069fbf70bc365c800c4c80901b5b81102e5642528`，v2/v3 签名验证通过，仅申请网络权限。DEX 中没有自测类、回放服务或帧采集入口。L2 为 8 项通过、1 项提醒、0 项失败，AOCI 未初始化。作者复核，未独立复审。Windows 环境未编译 iOS。Android 8 至 10 和真实服务尚未验证。不强制降级用户的安装。需要复现时在隔离环境重建 `2a92356`，确认修复后用更高版本号的同签名包覆盖。

## 2026-12-14 · 0.3.2 流式阅读与侧滑

移动仓基线 `9f177f9`。Android 14 x86_64 隔离模拟器，720×1560、320 dpi、60 Hz。仅用虚构数据和模拟 HTTPS。未访问真实手机、个人密钥或收费模型服务。服务设置、历史格式与发送上下文保持兼容。只做本地验收。

| 入口与操作 | 预期 | 实际结果 |
| --- | --- | --- |
| 从 0.3.1 覆盖安装，冷启动，再由设置重播 | 保留旧安装，标志连续落位，关闭动画可直接使用 | `install -r` 成功，versionCode 5 → 6，首装时间同为 12:36:46。交付包冷启动显示首页。正常、跳过和关闭动画路径由隔离包复查。截图 07 和原速录屏 |
| 用隔离包播放一条含中英文、行内公式、独立分式、Python 与加粗结论的消息 | 边收边读，公式排好后可复制，最终原文完整 | 约每 84 ms 送出 5 个字符。首次录屏发现未闭合分式源码短暂闪现。加入占位、保持同一视图与停止还原测试，重录后源码闪现消失。`PLAYBACK PASS`，模拟 POST 1 次，读取本地保存内容与完整响应逐字对比一致 |
| 生成中停止，追加表情、超长回复及不同语言片段 | 取消旧显示回调，停止时展示最新原文，保留完整段落和代码面板 | 覆盖普通文本分帧的组合字符边界、26,000 字符量级追加、围栏内空行和 CRLF。停止后的部分回复可以复制，未进入下一次上下文。短句和代码标记不额外拆帧 |
| 正文向右拖，短拖松手，侧栏向左拖。再在代码区左右滑动 | 侧栏跟随拖动，轻微误触回弹，横滑代码不切换会话 | 截图 05、06。正文短拖回弹、水平代码返回原点、侧栏关闭的全屏截图与初始截图 SHA-256 相同。斜向和速度边界另有自测。真实系统返回手势冲突待真机复核 |
| 明暗主题中点「换行」和「横滑」，复制代码、分式与回复 | 缩进、语法着色和复制范围正确，公式超限或不识别时显示源码 | 截图 01 至 04。核对根号、分数线、上下标、代码数字和关键字。Python、JSON、SQL、未知语言和 33,000 字符退回等宽文字有自测。未知命令、残缺分式、重复上标、过深嵌套、金额及行内代码有反例。公式只实现常用子集 |
| 深色历史中打开 40 轮样例，上翻至第 37 轮，唤起键盘输入 Hello，收起后点向下箭头 | 保持阅读位置，允许手动跟回末尾 | 截图 08 至 11 核对第 37 轮标题位置不变，输入栏停在键盘上方。点击箭头后第 40 轮和草稿均可见 |
| iOS 工程加载回复和历史入口 | 原生代码排版、常用公式、左缘手势、刷新选项进入工程 | SwiftUI 源码与两套工程配置通过引用和约定检查。Windows 未做 Xcode 编译或模拟器测试。手机端公式支持范围有差异，iOS 只处理单层分式和部分上下标 |

### 开场观察

保持约 1720 ms 的标志动画。Android 12 起仅在有合适备选模式时向系统短时请求高刷，结束、超时或暂停时释放。模拟器仅提供 60 Hz，备选列表为空。模拟选择 60、90、120 Hz、无备选以及已在高刷的情况通过。实机高刷新率未测。

1 倍动画，录屏和帧采样分开。先在 0.3.2 连续重播三次，卡顿帧分别为 32/43、27/62、34/43。随后用本仓 `9f177f9` 的 Android 代码改应用包名后缀为 `.baseline`，入口写全名，与当前交付包共存。同一台模拟器内交替版本顺序。每次进设置后先清零 `dumpsys gfxinfo`，点击重播，3.1 秒后保存 `framestats`。以下只统计应用内重播，排除系统启动画面。

| 测试 | 0.3.1 卡顿帧 / 总帧数 | 0.3.2 卡顿帧 / 总帧数 | 结果 |
| --- | --- | --- | --- |
| 每次重启进程再从设置重播 | 38/52、34/46、25/68、27/62 | 26/65、32/39、39/51、28/40 | 124/228（54.39%）→ 125/195（64.10%），新版三组更慢 |
| 保持两版进程，交替唤回前台再重播 | 30/37、23/63、35/38、37/46 | 33/40、26/56、33/44、26/50 | 125/184（67.93%）→ 118/190（62.11%），两组更快、两组更慢 |

使用 `node scripts/read-frames.mjs <样本路径…>` 分开查看摘要和首个窗口带时间戳的有效帧。进程重启组中，两版从 HandleInputStart 到 SyncQueued 的中位数均在 0.4 至 0.5 ms。0.3.2 从 SyncQueued 到 SyncStart 的中位数分别为 6.6、42.1、30.3、44.3 ms，SwapBuffers 到 SwapBuffersCompleted 的中位数为 26.1、41.7、30.3、44.3 ms。后两项包括等待时间，不能直接解释为应用绘制开销。样本间差异较大，无法确认原因，未证实新版提高了流畅度。后续需在固定刷新率与高刷实体机复测。

原始帧文件及分组汇总保存在本地 `Porta-0.3.2-开场测试`。`replay` 为预演，`v31`、`v32` 为重启组，`warm31`、`warm32` 为保持进程组。

### 复现与恢复

- 在 Android 说明中的工具链运行常规构建和 `-SelfTest`。重建后正常动画 `PASS checks=196 mockPOSTs=4`，关闭动画 `PASS checks=191 mockPOSTs=4`，恢复动画 1 倍。隔离包参数 `-e reader 3` 和 `-e reader 4` 为浅深样例，`-e reader 5` 为流式回放。只在测试模拟器运行，会重写测试包样例。演示将交付包设置重播、隔离包流式回复和手势片段按原速拼接。录屏有丢帧，统一视频输出帧率只用于封装，不代表应用帧率。
- `node scripts/check-mobile.mjs`、`node scripts/read-frames.mjs`、`git diff --check` 和 L2 通过。L2 为 8 项通过、1 项提醒、0 项失败，AOCI 未初始化。新增反例覆盖停止后漏掉收尾、抢占水平滚动及强制显示模式。作者复核，未做独立复审。尚无 Android 8 至 10、实体设备、收费端点及 iOS 编译验收。
- `Porta-0.3.2-debug.apk`，135751 字节，SHA-256 为 `632f5b154a58dfe18ca32d3b24aba8c0f523194d71e78c0725c78bf3fec98368`。v2/v3 验签通过，仍只申请网络权限。核对 DEX 中含正式渲染和手势类，不含自测入口、样例凭据或回放服务。未公开。遇到问题可在独立模拟器重建基线，与当前版对照，保留真实设备数据并用兼容的新版本修复，避免卸载或强制降级。
- 参考 [cccodroid](https://github.com/greyoak111/cccodroid) 本地 `de93e43` 的手势排除与批量更新。查阅 [Android 可切换刷新率](https://developer.android.com/reference/android/view/Display.Mode#getAlternativeRefreshRates())、[窗口刷新率偏好](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#preferredRefreshRate) 及 [Apple ProMotion](https://developer.apple.com/documentation/quartzcore/optimizing-iphone-and-ipad-apps-to-support-promotion-displays)。继续用系统控件离线排版。未引入脚本引擎、第三方字体或网络渲染服务。

## 2026-12-14 · 0.3.1 阅读与开场

移动仓基线 `7ebdf0d`。Android 14 x86_64 隔离模拟器，4 核、720×1560、320 dpi、宿主 RTX 4060 Laptop GPU。只运行虚构数据和模拟 HTTPS，未访问个人设备、真实密钥和收费服务。桌面仓、本机数据结构、实际发送的上下文与网络端点保持原样。

| 入口与操作 | 预期 | 验证结果 |
| --- | --- | --- |
| 上一版直接覆盖安装，冷启动、设置中重播、轻点跳过、关闭系统动画 | 保留数据目录，入口清晰，跳过后能直接输入 | 首装时间 08:27:49 保持，版本号 4 → 5。保留原图标的三片折面。检查 1 倍录屏、跳过、字标交接与关闭动画路径 |
| 生成中分批追加正文、代码围栏、空行、跨段 CRLF，再完成或停止 | 完成的段落与横向代码面板原地保留，代码内标记不加样式 | 独立自测包逐批写入 36 段约 2.6 万字符，检查首段视图身份、尾段强调和代码面板身份。验证空行、半截结束围栏、单独复制代码和停止后复制未完成文本 |
| 侧栏搜索早期消息，前后展开并回到最新 | 不因命中靠前而一次生成所有后续行 | 构造 40 轮，从第 3 轮定位时末轮不在页面。加载其后消息可见第 11 轮。跳到最新后第 40 轮可见，第 32 轮在向前展开后可见 |
| 从末尾上翻，点输入框，输入 Hello，收键盘，点向下箭头 | 上翻时保留原位置，输入框在键盘上方，回到底部可以继续读 | 隔离模拟器实际操作。第 37 轮在键盘打开前、打开后和收起后位置一致。向下箭头回到第 40 轮。核对截图 05 至 09。未用实体键盘实测 Ctrl + Enter |
| 阅读 Markdown，切换深浅主题 | 标题与引用有层次，短表格铺开，代码和表格可横向滑动，复制可保留原文 | 浅深色查看标题、任务列表、引用、三列表格、内联代码、代码栏、序号。自动检查损坏的表格保留文字、算式星号、删除线与链接地址。超限表格回落文本，没有完整 CommonMark 一致性测试 |
| iOS 对话查看回复、弹出键盘和重播 | 工程包含原生排版，分段跟随与静态标志交接 | 跨端约定检查及工程文件引用通过。Windows 环境未执行 Xcode 构建、模拟器或真机测试 |

### 开场测量

对照从移动仓 `7ebdf0d` 构建，改包名后缀为 `.baseline` 并展开 Activity 类名，使其与交付包共存。两包各预热一次，1 倍系统动画、不录屏，交替先后次序。每次在设置进入重播前清零 `dumpsys gfxinfo`，3.1 秒后读取第一个进程统计块，避免重复统计同一窗口。保持约 1720 ms 的动作时序。标志与文字分别绘制，组装定型后只做位置、比例和透明度交接。

| 组 | 0.3.0 卡顿帧 / 总数 | P50 / P90 ms | 0.3.1 卡顿帧 / 总数 | P50 / P90 ms |
| --- | --- | --- | --- | --- |
| 1 | 37/64 | 46 / 61 | 22/83 | 21 / 48 |
| 2 | 25/80 | 27 / 48 | 26/81 | 25 / 53 |
| 3 | 34/65 | 42 / 61 | 34/71 | 36 / 53 |
| 4 | 32/68 | 40 / 61 | 32/74 | 32 / 53 |
| 5 | 26/77 | 31 / 57 | 32/73 | 34 / 61 |
| 6 | 36/69 | 36 / 57 | 31/75 | 32 / 57 |

六组重播合计从 190/423（44.92%）降至 177/457（38.73%），改善 6.19 个百分点，四组改善、两组变差。另有五次旧版预演，共 108/415，和后来交替测试有明显差异。不能据此推断所有机型的稳定收益。正式数据与原始帧记录在本地交付的 `Porta-0.3.1-开场测试` 中。录屏与性能测量分开进行，演示用 1 倍速，剪掉进入设置的步骤，在首页短暂停留后接自测包对话操作。视频帧率受录屏负载影响。

另测四组空白会话冷启动，每次先返回系统桌面，然后用 `am start -S -W` 启动，确认结果为 COLD，5 秒后读取帧统计。初次试跑与视频编码重叠，旧版仅有 12 帧，脚本中止。编码完成后整组重新执行，保留全部四组。启动期间模拟器另有非 Porta 的系统音频服务和邮件进程错误，数据只反映当前环境。

| 组 | 0.3.0 TotalTime ms | 0.3.1 TotalTime ms | 0.3.0 卡顿帧 / 总数 | 0.3.1 卡顿帧 / 总数 |
| --- | --- | --- | --- | --- |
| 1 | 1563 | 1522 | 15/36 | 22/39 |
| 2 | 1413 | 1327 | 25/39 | 19/37 |
| 3 | 1215 | 1182 | 29/45 | 14/24 |
| 4 | 1281 | 1178 | 17/34 | 16/31 |

TotalTime 中位数 1347 → 1254.5 ms，含进程启动和首帧，不能代替页面可交互时间。冷启动卡顿帧合计 86/154（55.84%）→ 71/131（54.20%），部分 P90 增大。下一步需在 60 Hz 和高刷新率真机使用有长历史的本地数据复测。原始样本与 `cold.csv` 均留作交付。

### 复现、审查与恢复

- 沿用本机 JDK 21、API 34 和原有 D8、AAPT2、apksig 工具链，未引入运行时库。执行 `pwsh -NoProfile -File android/build.ps1 -SelfTest` 和常规构建，按 Android 说明运行隔离 instrumentation。正常动画 PASS 165，关闭动画 PASS 160，各 4 次模拟 POST。初次 163 / 158 项通过后增加了代码区复用与 CRLF 断点用例。测试入口带参数 `-e reader 1` 或 `-e reader 2` 可在独立测试包生成浅色或深色验收样例，禁止用于实际数据。
- `node scripts/check-mobile.mjs` 及 `node scripts/read-frames.mjs` 通过。旧版 4096 字符降级、无边界搜索和失效的围栏识别均有反例。执行 `git diff --check`、仓库 L2 和作者复核，未做独立复审。L2 为 7 项通过、2 项提醒、0 项失败。AOCI 仍未初始化，MainActivity.java 计 501 行。键盘及渲染分别放在独立类，后续可单独拆分模型设置页。无 Android 8 至 10、iOS、真机、真实付费端点验收。
- 交付调试包 versionCode 5，v2/v3 验签通过，检查 DEX 无测试类和模拟服务。SHA-256 为 `9b0134bf0df0f18bab143e81556d31742f4454144abe9cd899c33abae9b55a8f`。APK 仅本地使用，未公开。回退可在隔离环境用基线重建对照，真实设备保留本机数据并以兼容的新版本覆盖修复。不要卸载或用旧包强制降级。
- 交互来源为 [cccodroid](https://github.com/greyoak111/cccodroid) 本地 `de93e43` 的聊天分段、轻量排版和窗口占位。对照 [Android 软键盘动画](https://developer.android.com/develop/ui/views/layout/sw-keyboard)、[WindowInsetsAnimation.Callback](https://developer.android.com/reference/android/view/WindowInsetsAnimation.Callback) 和 [慢帧分析](https://developer.android.com/topic/performance/vitals/render)。独立原生实现，来源见 [第三方说明](../THIRD_PARTY_NOTICES.md)。

## 2026-12-14 · 0.3.0 会话和历史

基线 `30c8c20`，仅移动仓。开源准备沿用桌面 MIT 文本。对照 [cccodroid](https://github.com/greyoak111/cccodroid) 的本地版本 `de93e43` 阅读会话分组、回收站、暂停滚动与分享方式，选取适合独立客户端的部分重新实现。无第三方应用程序代码、工具包或字体进入安装包。详见 [来源与许可](../THIRD_PARTY_NOTICES.md)。不配置远端，不公开。

| 入口与操作 | 预期 | 实测 |
| --- | --- | --- |
| 旧版读取 / 覆盖安装 | 包名及签名延续、旧消息可读 | 同一 Android 14 x86_64 模拟器，720×1560，0.2.1 覆盖到 0.3.0 安装成功，首次安装时间保留。另以合成旧格式数据经 ChatBook 验证无日期、标题与新增草稿字段。未用真实账号 |
| 新对话 → 发送 → 设置 → 再发送 | 首次配置不得暗中重发，完整 JSON 和 SSE 都能对话 | 本地 HTTPS 替身，首条完整回复、第二条分段回复，验证中文、表情、注释、空段、结束标记、无结束异常和错误包 |
| 生成时点停止，再发另一条模拟失败请求 | 中断时可复制部分文本，重试不串上下文，失败保留草稿 | 停止模拟流、返回 429，检查历史仍为两轮，第四次请求不含第三次的提问及部分回复。请求白名单和最近 10 轮限制通过，无自动重发 |
| 切换、新建、重启、改地址 | 草稿隔离且重启可读，旧凭据不用于新地址 | 既有聊天与未发消息重启均可恢复，密文检查通过，空密钥改地址被拦截。未接触真实服务 |
| 历史 → 搜索、置顶、分支、移入回收站、恢复或彻底删除 | 按最近更新排序，元数据随原对话保留，不串草稿 | 合成数据验证标题、正文、回收站过滤、分支上下文和删除后索引。模拟器点选侧栏、搜索、设置、管理面板、移入回收站再恢复，截图回看后去除摘要中的 Markdown 星号 |
| 文件 → 导出 Markdown → 输入框加号 → 插入文本文件 | 只导出完成的问答与标题，插入后不自动发送 | 隔离模拟器打开系统下载目录，导出 559 字节的虚构会话，核对标题及正文后成功插回草稿。另测 UTF-8 BOM、空内容、NUL 与超长文本。没有申请存储权限 |
| 对话 → 回复操作 / 代码块 / 键盘 | 复制、分享、引用和编辑分支入口可达，代码可单独复制，键盘不遮挡输入框 | 核对浅深色截图、键盘与代码块，断言引用内容和单独复制代码入口。未向其他应用发送消息或交付文件 |
| 启动、跳过、关闭动画、设置 → 重播开场 | 首屏沿用光点，折面交给当前页面，无动画时可直接输入 | 模拟器测普通与关闭系统动画，覆盖重播、跳过和保留草稿。一次发现系统关闭动画后仅删除设置项并未立即恢复播放，后续测量显式设置 1 倍并检查录屏 |
| iOS 新对话输入草稿 → 搜索草稿 → 更换服务 | 首次保存保留问题，切换已有账号先提示处理旧数据 | 复查发现先清空草稿再写钥匙串的风险，已移除自动清空。共享检查覆盖保留草稿与故意加入清空操作的反例，尚未运行 SwiftUI |

### 动画与性能

- 只让标志和字标附近的小块视图重新绘制，位置通过合成属性更新。字距预计算，结束后由静态首页标志接手。首屏仍是 1720 ms 的应用内动画。旧数据读取、解密、写入和网络在后台执行，快照序列化仍在界面线程。长会话按最近八轮首批加载，流式更新合并到约 64 ms 一次，完整回复落位不重建整屏。
- 软件渲染试验使用 SwiftShader，虚拟机 2 核。正常速度、不录屏，每轮从设置重播前清零 `dumpsys gfxinfo`，3 秒后只读取全局统计一次。旧版五次 159/435 帧卡顿。中间版本 110/391，去除窗口底色后 180/290，改用不透明窗口并移除重复页面底色后 174/239。系统负载波动明显，冷启动曾遇到模拟器 System UI 无响应，这组结果不能证明实际设备流畅度改善。
- 用同一台模拟器改为宿主显卡渲染，确认设备报告 NVIDIA GeForce RTX 4060 Laptop。旧版从 `30c8c20` 在临时目录构建，包名附加 `.baseline`，清单指定完整 Activity 类名，方便并排安装。两版各预热一次，正常动画倍率，关闭录屏，交替先后顺序，每组各重播一次。每次重播前重置帧统计，3 秒后保存全局统计与逐帧信息。表中分子为系统标记的卡顿帧，分母为总帧数。P50、P90 单位为毫秒。

| 组 | 0.2.1 卡顿帧 | P50 / P90 | 0.3.0 卡顿帧 | P50 / P90 |
| --- | --- | --- | --- | --- |
| 1 | 37/54 | 61 / 93 | 29/71 | 34 / 53 |
| 2 | 46/64 | 46 / 69 | 34/66 | 32 / 69 |
| 3 | 27/70 | 29 / 73 | 37/54 | 42 / 89 |
| 4 | 41/71 | 46 / 61 | 27/69 | 23 / 65 |
| 5 | 31/80 | 36 / 65 | 39/50 | 61 / 85 |
| 6 | 31/69 | 48 / 69 | 26/64 | 36 / 73 |

合计卡顿帧比例从 213/408（52.21%）降至 192/374（51.34%），四组改善、两组变差。分组 P50 的中位数从 46 ms 降至 35 ms。模拟器上系统桌面也曾无响应，组间波动远超 0.87 个百分点的总体差距。暂不认定开场有稳定的性能收益。重播统计不包含进程冷启动时间，仍需在真机上分开测冷启动和重播。

演示片的开场取自调试包设置中的重播。将系统动画时长放大到 5 倍录制，剪辑时恢复设计节奏，首页稍作停留。后半段为自测包中的虚构会话原速操作。视频只用于展示界面与动作顺序，性能依据另存的 12 份帧记录及统计表。

### 验证与恢复

本次沿用本会话已有的工具链和风险检查。JDK 21、Android API 34、AAPT2 8.7.2、D8、apksig 8.7.2 与 Node 24.22.1，无新增客户端运行库。独立自测只在新建模拟器中拦截合成 HTTPS，交付包 DEX 未见自测类、替身服务或测试令牌。调试包 versionCode 4，v2 与 v3 签名均通过，SHA-256 为 `4edbd725772b6f7b0e2165915f4677e7efc45f79bc4d2c302ee26cfa8a608048`。

- Android 执行 `pwsh -NoProfile -File android/build.ps1 -SelfTest`、`pwsh -NoProfile -File android/build.ps1`。按 [复现步骤](../android/README.md) 跑自测。正常动画 139 项，关闭动画 134 项，每次 4 次模拟 POST。关闭动画时略过 5 个重播断言。初版存在 ClipboardManager 导入歧义，已明确使用内容剪贴板。沙箱数次探测磁盘超时，重试后构建完成。
- `node scripts/check-mobile.mjs` 覆盖首页、标志几何、两端动作、时长和上下文限制。临时破坏图形、旧连接回调约束和消息白名单均应被拒绝。帧统计检查 `node scripts/read-frames.mjs` 验证正常样例、重复窗口块、空计数、越界和只有旧卡顿定义的输入。实测可传入逐次保存的 `adb -s <测试模拟器> shell dumpsys gfxinfo com.hlhaya.porta framestats` 文本文件。每次先清零统计，只播放一次，录屏另测。
- `git diff --check` 与仓库 L2 检查通过。AOCI 未初始化，未更改其他仓库绑定。本轮只有作者自查，没有独立复审、实际付费服务、真机或 Xcode 验证。iOS 仅检查共享约定和工程引用。
- 代码回退可对照 `30c8c20` 在隔离副本复现。Android 保留旧消息数组并增加同位置元数据，iOS 首次读取兼容旧数组，后写保护文件使用新结构。严禁在真实数据上通过卸载或旧版本覆盖来回退。旧版本不能保证识别回收站及草稿。遇到异常先保留原数据，用兼容的新构建恢复。导出 Markdown 为阅读副本，不能当作可还原的完整备份。

## 2026-12-14 · 0.2.1 应用开场

移动仓基线 `1dac13e`。只调整移动端开场和回归检查，保留包名、签名和本地数据格式。应用内单一时钟运行 1720 毫秒，系统启动窗口和进程启动耗时另计。复用应用自有 `artwork/06-p01.svg` 中的三片折面，不引入动画运行库。Android 12 及以上用系统矢量启动图接到首屏，SwiftUI 在界面加载后使用同一组折面和时间节点。参考 [Android 启动屏](https://developer.android.com/develop/ui/views/launch/splash-screen) 及 [Apple 启动屏说明](https://developer.apple.com/documentation/xcode/specifying-your-apps-launch-screen)。

| 操作 | 预期 | 验证 |
| --- | --- | --- |
| 打开 0.2.0，再覆盖安装 0.2.1 并启动 | 沿用包名，启动后中心点展开，折面组装、出现字标、进入对话 | Android 14 x86_64 720×1560，安装成功。最终包冷启动命令 2394 ms。图形测试核对首帧、银灰折面、中心点和落位后背景消失 |
| 从「侧栏 → 设置 → 重播开场」预览，进行中轻触跳过 | 不发起请求，原草稿和历史保留 | 模拟器检查重播和跳过。第一次回看发现字标穿过图标，落位时问候语出现过早。修复为字标跟随图标下沿淡出，问候语后置 |
| 关闭开场开关重启，或系统动画比例为 0 | 直接出现可用输入框 | 交互测试普通模式 86 项、关闭系统动画 81 项通过。后者跳过 5 个只适用于手动重播的断言。每次仅有 3 次模拟 POST，不访问真实服务 |
| 修改一个折面顶点，或使用原始图形 | 跨端检查能拦截几何改变，原始图形通过 | 运行 `node scripts/check-mobile.mjs` 通过。修正测试中丢失 SVG 垂直段横坐标的问题。像素断言改为从折面内部取样，避免取到描边 |

不录屏、系统动画比例 1 倍的单次手动重播，模拟器 `dumpsys gfxinfo` 统计 82 帧、13 帧被标记为卡顿，比例 15.85%。这是软件图形加速模拟器的采样，尚未验证真机流畅度。初次录制时系统进程弹窗遮挡，之后改用应用内重播检查。演示中浅色与深色各取一次系统动画 4 倍时长下的应用内重播，再恢复为设计时长并留出首页停留时间。视频仅作视觉参考，不代表真机帧率。

调试签名 v2/v3 均通过。0.2.1 版本号 3，SHA-256 为 `5bc96b470d205d42a2308a85bf34aae7f617a82d1cab08b7ee5d533cb503fc4f`。保留旧安装包供对照，不要在有重要数据的设备上卸载或强行降级。源码可在本地 Git 比较 `1dac13e`。本轮没有真机、真实计费、独立复审、iOS 编译或远端发布。

## 2026-12-14 · 对话入口、外观和仓库拆分

原桌面仓位于 `hlhaya_porta` 的 `main@360804f`。迁移前 Android 目录未跟踪。将 14 个文件移入移动仓的 `android/`，前后 SHA-256 逐项匹配。构建脚本改从本仓 `artwork/` 读取图标，产物写入 隔离构建目录。旧桌面仓没有移动端构建依赖。本次没有配置移动仓远端或上传。

### Android 0.2.0

以 Android 14 x86_64 隔离模拟器 720×1560 验收。使用 JDK 21、API 34、AAPT2、D8 和 apksig 构建调试包和独立自测包。调试包 `com.hlhaya.porta` 版本号 2，v2/v3 签名验证通过。SHA-256 为 `0fda62e17adfff4a0544c23adc875433c9453d829081b98f13ff39cf4d174df3`。

| 入口与操作 | 预期结果 | 实测 |
| --- | --- | --- |
| 先安装旧版再用 adb install -r 安装新版 | 原包名可覆盖安装 | 0.1.0 到 0.2.0 安装成功，首次安装时间未变。最终移动仓包再次覆盖成功，冷启动 2074 ms。未使用真实账号进行迁移验证 |
| 首屏和顶部按钮 | 首屏仅对话功能，切换模型和新建可达 | 截图核对。旧版文案作为负例，静态检查拦截，当前首页通过 |
| 点快捷写作，未设置模型时点发送，再返回、补配置和保存 | 草稿跟随，手动再次点击才发出 | 模拟网络断言首次保存前后均未 POST |
| 连续追问、模拟 429、重启 | 带入上一轮上下文，失败保留草稿，不自动重发，重启可读历史 | 独立自测包 3 次模拟 POST，验证密文、对话内容与拒绝跨地址借用密钥 |
| 侧栏搜索、切换会话、新建后马上进入设置 | 标题和正文均能匹配，不同会话草稿分开 | 首次复现键盘回调空指针崩溃。改为捕获原输入框并验证挂载与焦点，重复操作通过 |
| 设置里切换外观、关闭动效 | 主题可切换并保存，动画关闭仍能使用 | 屏幕和系统栏颜色检查，键盘弹起后输入框在其上方。系统动画正常和禁用两次运行各 67 项通过，系统设置已恢复 |
| 启动新页面、进入设置，再切深色、点写作 | 折面合拢、标题和快捷操作依次出现 | 最终包录屏 360×780，约 14.6 秒，Windows 媒体组件抽帧核对。首轮原分辨率录屏为空，已重录 |
| 进入模型服务或连接电脑 | 可以查余额，电脑配对保留手动确认 | 本地替身返回 12.5 USD。检查了配对入口和命令格式，没有连接真实服务或发送 Telegram 消息 |

首轮模拟器冷启动时出现系统无响应，恢复后重新验证。首次自测安装曾读到正在签名的包，等待签名完成后重新安装通过。测试与示例聊天都在独立包内，正式调试包不包含测试入口。未做真机、外部付费服务、独立上下文复审或商店发布。保留原 0.1.0 包供对照，降级或卸载会影响本机数据，勿直接在有重要记录的手机上尝试。

### iOS 和跨端约定

`node scripts/check-mobile.mjs` 通过。检查两端首页、主题色、快捷文案、动效开关、iOS 工程对象引用与源文件。iOS 原生工程已有聊天、历史搜索、模型配置、草稿、钥匙串和开场动画。本轮为 Windows 主机，没有 Swift、Xcode 或 iOS 模拟器。静态检查不能证明 Swift 编译通过。使用 iOS 时需先完成 [iOS 验收](../ios/README.md)。

### 参考范围

- [cccodroid](https://github.com/greyoak111/cccodroid) 本地版本 `de93e43`，Apache-2.0。参考主题切换、系统栏一致性和长回答阅读方式，没有复用代码或字体。
- [ChatGPT 移动搜索](https://help.openai.com/en/articles/10056348-finding-your-chats-projects-and-files-in-chatgpt) 参考侧栏搜索标题和正文。
- [Claude 移动端操作](https://support.claude.com/en/articles/10065434-use-dictation-on-claude-mobile) 参考侧栏设置和草稿确认发送的操作顺序。没有接入听写或语音服务。

## 2026-12-16 · Compose 工程入口

从 `24501fe` 切出 `feat/android-compose-ui`。模拟器 emulator-5586 运行 `pwsh -NoProfile -File android/build.ps1 -Offline -Connected`，105 个 Gradle 任务成功，两个包均通过 v2/v3，调试签名指纹匹配指定密钥库。标准包 7 个 DEX 未发现脚本列出的测试标记。首页标志、凭据切换和临时草稿隔离、六组 Java 核心检查共 8 项通过，26.657 秒。随后对自测包 `am start -S -W` 返回 COLD、ok、2355 毫秒，进程保持运行。旧页面的 HistoryViewChecks 只在存档场景保留。未测八页视觉、真实授权扣费、正式签名、真机及 iOS 编译。详见 [交接](compose-handoff.md)。
