# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

hlhaya 站点的用户，场景混合、没有明确主次（2026-12-23 用户确认）：

- 日常在手机上问答、写作、翻译；
- 拍题、识屏、悬浮窗快问（课堂与考试场景）；
- 查看余额、卡包、签到、商店与抽卡；
- 管理专用通道与分组、在模型广场切换模型；
- 少量重度用户使用项目空间、显式记忆、分支对话与多模型对比。

## Product Purpose

Porta 是 hlhaya 的官方 Android 客户端：登录 hlhaya 账号后直接对话官方模型，也可以接入自定义 OpenAI 兼容服务。对话记录、项目与记忆只加密存在本机。成功标准是：打开就能问，问完就走；账号、余额、卡包这类事务在手机上一次完成，不需要再去网页。

## Positioning

- 与 hlhaya 站点账号体系、计费分组、订阅卡/签到卡/抽卡/商店直连，这是第三方客户端做不到的。
- 本机加密存储，项目空间与显式记忆不上传。
- 悬浮球识屏与拍题，面向真实的课堂与刷题场景。

## Operating Context

- 单手竖屏为主，平板与折叠屏有常驻侧栏的宽屏布局（≥840dp）。
- 国产 ROM（HyperOS、ColorOS）会冻结后台网络、拦截注入事件，体验必须在这些系统上成立。
- 现有用户里有真实付费用户，文案与界面按正式版标准，不出现「实验性」「方案 B」等内部用语。

## Capabilities and Constraints

- 技术栈：Kotlin + Jetpack Compose（Material3 依赖已在工程内）+ Java 核心层；离线 Gradle 构建，不新增依赖。
- `android/src/main/**` 单文件不超过 500 行；改动后维护 AOCI 仓库认知索引。
- 钱包充值只走兑换码，不做应用内支付。
- 官方广场分组目前仅支持纯文字，识图走官方专用通道或自定义服务。

## Brand Commitments

- 必须保留：Porta 六边形标志（`PortaMarkCanvas.kt` / `BrandMarks.kt`）与开场动画（`OpeningOverlay.kt`）。
- 其余视觉（配色、字体、组件、版式）全部可以重做（2026-12-23 用户确认）。
- 终端风格必须对标 hlhaya 主站的终端页（`harly-api` `main`：`frontend/src/theme/terminal-tokens.json`、`palette-variables.json`、`docs/ui/terminal-ui-standard.md`）。
- 默认提供标准「浅色」与「深色」两套外观，终端风格作为可选外观；外观体系要能扩展自定义。
- 质感参照（用户选择）：ChatGPT / Claude 官方 App 的克制、Apple 原生应用的精致、Arc / Linear 的细节与动效。只作标尺，不照抄。

## Evidence on Hand

- 真实功能均已实现：对话、思考过程、分支、项目、记忆、拍照/识屏、悬浮窗、卡包四路激活、签到、抽卡、商店、私信公告、自动更新。
- 没有用户评价、下载量或媒体报道，任何界面与文案都不得编造这些内容。

## Product Principles

1. 对话第一：首页和对话页只为「问」服务，其余入口退到侧栏与个人中心。
2. 一屏一个主操作：每个页面只有一个最强调的按钮。
3. 事务一次完成：余额、卡包、签到、兑换在手机上闭环，结果用服务端状态说话。
4. 系统可信：遵守 Android 返回手势、窗口边距、字体缩放与减少动画设置。
5. 外观可换、行为不变：所有外观共享同一套组件与交互，只换 token。
