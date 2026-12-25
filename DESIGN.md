# Porta Mobile 设计规范 v2（Porta Studio 2）

本文件是 Porta Android 端界面的唯一视觉依据。改任何 `android/src/main/kotlin/com/hlhaya/porta/ui/**` 之前先读完。产品事实见 `PRODUCT.md`。

## 0. 为什么要重做（现状诊断）

旧界面显得廉价，原因不是单个页面，而是同时混用了太多语言：

1. **装饰性等宽字体**：`MonoTag`、`[ ONLINE ]`、`PENDING CARDS` 这类英文终端标签贴在中文标题旁，等宽只是在扮演「技术感」。
2. **字号层级太平**：`label` 15sp 与 `body` 16sp 几乎一样大；`micro` 11sp 还用 SemiBold，显得挤和重。
3. **圆角失控**：2 / 6 / 10 / 12 / 14 / 16 / 18 / 20 / 22 / 28dp 并存。
4. **强调色泛滥**：墨绿、铜色、六边形勾、毛玻璃、液态按压同时出现，没有主次。
5. **深色主题霓虹化**：深色下的 `#3AE8A5` 太亮；所谓「终端黑夜」只是把深色换成绿黑，并不是主站终端页。
6. **反馈组件不对**：自绘提示胶囊代替 Snackbar，几乎所有选择都用居中弹窗而不是底部面板。
7. **信息密度不均**：个人中心五个分段挤在一行，长表单里塞满状态横幅。

重做原则：**保留**六边形标志与开场动画；**替换**其余视觉；**不改**功能、数据与交互逻辑。

## 1. 外观体系（四模式 ThemeSpec）

应用仅提供 **四种外观模式**（统一由 `PortaThemeSpec` 驱动，业务组件零 `if (terminal)` 分支）：

| 模式 | 定位与配色 | 几何与交互特征 | 入口规则 |
| --- | --- | --- | --- |
| **白天（Day）** | 继承终端日间的温润暖纸与深森绿（`#F5F2E9` 底 / `#FCFBF7` 卡片 / `#00703F` 主色 / `#0B1F15` 墨色字） | 圆角柔和几何、联体无框卡片组（外 `20dp` / 内 `4dp` / `3dp` 物理留白）、指尖径向按压光晕、弹簧动效与毛玻璃 | 默认显示 |
| **黑夜（Night）** | 深石墨暗场（`#131416` 底 / `#1C1E21` 卡片 / `#3AE8A5` 薄荷绿 / `#E8B05A` 暖金） | 同上：圆角联体无框卡片组、指尖径向按压光晕、弹簧动效与毛玻璃 | 默认显示 |
| **自定义（Custom）** | 8 款经典名色预设（克莱因蓝 `#002FA7`、马尔斯绿 `#01847F`、勃艮第红 `#800020`、普鲁士蓝 `#003153`、爱马仕橙 `#D85622`、莫兰迪绿 `#4E6E5D`、蒂芙尼蓝 `#0A9E9A`、拜占庭紫 `#5B3CC4`）+ 浅色/深色基底 + 自定义 `#RRGGBB` | 自动按相对亮度与 HSL 合成满足 WCAG AA 对比度的完整圆角语义色板 | 默认显示 |
| **终端（Terminal）** | 1:1 对标主站 `terminal-tokens.json`（`#000000` 纯黑底 / `#03100A` 面板 / `#00FF9C` 磷光绿） | **`0dp` 锐利直角**、`1dp` 磷光线框 + `8%` 底色、全等宽字族、`110ms` 阶跃切帧、零模糊零阴影 | **隐藏模式**：在「关于 Porta」连续点击「版本信息」**13 次**（第 9–12 次倒计时提示）打开专属「终端协议」隐藏页并解锁，支持一键重新隐藏 |

同时融合两版核心优势：
- **布局与交互（保留 v2 升级）**：无框 56dp 居中模型顶栏、极简无建议卡首页（仅六边形徽标 + 自然问候语）、单悬浮输入岛与深色方块停止键、直边侧栏（内联可折叠项目 + 真实时间分组会话 + 底部账号直达栏）、全站下拉跟手 `PortaBottomSheet`、底部 `PortaSnackbar`、可横滑下划线五标签个人中心与双列商店网格。
- **材质与对话区质感（恢复 v1 精髓，终端模式自动切直角线框）**：圆角模式下采用外 `20dp` / 内 `4dp` / `3dp` 物理留白的联体无框卡片组与指尖径向按压光晕；对话区恢复 `PORTA · 模型名` 抬头、带单行预览的卡片式折叠思考框及胶囊操作芯片。

每套外观是一份 `PortaThemeSpec`，包含：

```kotlin
data class PortaThemeSpec(
    val id: String,                 // "studio-light" / "studio-dark" / "terminal-day" / "terminal-night"
    val colors: PortaColors,        // 见第 2 节，Material 3 角色 + Porta 扩展
    val shapes: PortaShapes,        // 见第 4 节
    val typeFamily: FontFamily,     // Studio = 系统字体；终端 = 等宽
    val motion: MotionStyle,        // SPRING（Studio）/ STEPS（终端）
    val allowBlur: Boolean,         // Studio 深浅 = true；终端 = false
    val allowShadow: Boolean,       // Studio 浅色 = true（仅浮层）；其余 = false
)
```

扩展自定义：以后新增外观只需新增一份 `PortaThemeSpec`，不允许在业务组件里写 `if (terminal)` 分支。颜色差异只在 `ui/theme/` 内解决。

去掉的旧设置：**对比度三档**（改为固定满足 WCAG AA 的单一档）、**毛玻璃开关**（由外观决定）。动效速度保留。

## 2. 颜色

所有颜色只来自 `LocalPortaColors`。组件里禁止写 `Color(0x...)`。

### 2.1 角色定义

| 角色 | 用途 |
| --- | --- |
| `bg` | 页面底色 |
| `surface` | 卡片、列表组容器、底部面板 |
| `surfaceContainer` | 输入框、用户气泡、次级容器 |
| `surfaceContainerHigh` | 按下、选中、悬浮输入岛 |
| `outline` | 1dp 分隔线、输入框描边 |
| `outlineStrong` | 选中描边、焦点 |
| `text` | 主文字 |
| `textSecondary` | 次要文字（对 `bg` ≥ 4.5:1） |
| `textTertiary` | 占位、禁用（对 `bg` ≥ 3:1，只用于 ≥14sp） |
| `primary` / `onPrimary` | 唯一主操作、选中态、链接 |
| `primaryContainer` / `onPrimaryContainer` | 选中行、提示条、次级强调 |
| `money` | 金额、倍率、价格（替代旧 copper，只用于数字） |
| `success` / `warning` / `danger` / `info` | 状态；各配 `*Container` 浅底 |
| `codeBg` / `codeText` | 代码块 |
| `scrim` | 遮罩 |

兼容旧代码：`PortaColors` 现有字段名保留为别名（`panel→surface`、`panelHi→surfaceContainerHigh`、`accent→primary`、`accentSoft→primaryContainer`、`copper/copperText→money`、`subText→textSecondary`、`hairline/border→outline`、`surfaceSunken→surfaceContainer`、`error→danger`），先全局换值，再逐页改用新名字。

### 2.2 Studio 浅色（默认）

中性暖白，不再是黄纸色。

| 角色 | 值 |
| --- | --- |
| bg | `#FAFAF8` |
| surface | `#FFFFFF` |
| surfaceContainer | `#F2F2EF` |
| surfaceContainerHigh | `#EAEAE6` |
| outline | `#E3E3DE` |
| outlineStrong | `#C9C9C2` |
| text | `#141614` |
| textSecondary | `#5E625E` |
| textTertiary | `#8E928D` |
| primary / onPrimary | `#0F6E4C` / `#FFFFFF` |
| primaryContainer / onPrimaryContainer | `#E3F2EA` / `#0A4A33` |
| money | `#9A5B12` |
| success / warning / danger / info | `#1E7A4E` / `#A8650B` / `#C2362F` / `#2F6BD8` |
| codeBg / codeText | `#F4F4F1` / `#1F2A24` |
| scrim | `#000000` @ 32% |

### 2.3 Studio 深色（默认深色）

中性炭黑，主色降饱和，不再霓虹。

| 角色 | 值 |
| --- | --- |
| bg | `#0E0F10` |
| surface | `#16181A` |
| surfaceContainer | `#1D1F22` |
| surfaceContainerHigh | `#25282B` |
| outline | `#2A2D31` |
| outlineStrong | `#3A3E43` |
| text | `#ECEDEE` |
| textSecondary | `#A0A5AA` |
| textTertiary | `#6E7378` |
| primary / onPrimary | `#5CCB9C` / `#04140D` |
| primaryContainer / onPrimaryContainer | `#14332A` / `#BFEBD6` |
| money | `#E2B262` |
| success / warning / danger / info | `#5CCB9C` / `#E6B24D` / `#FF7A72` / `#7FA8FF` |
| codeBg / codeText | `#121416` / `#D8E0DB` |
| scrim | `#000000` @ 60% |

### 2.4 终端夜间（对标主站 `terminal-tokens.json`）

| 角色 | 值（主站变量） |
| --- | --- |
| bg | `#000000`（`--term-bg`） |
| surface | `#03100A`（`--term-panel`） |
| surfaceContainer / High | `#03100A` / `#062016`（`--term-raised`） |
| outline / outlineStrong | `#00331F`（`line-soft`） / `#004D2F`（`line`） |
| text | `#00E08A`（`--term-text`） |
| textSecondary / Tertiary | `#00A869`（`dim`） / `#00915A`（`faint`） |
| primary | `#00FF9C`（`--term-fg`） |
| onPrimary | `#000000` |
| primaryContainer / on | `#062016` / `#E6FFF2`（`bright`） |
| money / warning | `#FFCC1A` |
| success / danger / info | `#4DFFB5` / `#FF5252` / `#5C9DFF` |
| codeBg / codeText | `#03100A` / `#00E08A` |

### 2.5 终端日间（对标主站 `palette-variables.json` → `terminalDay`）

| 角色 | 值 |
| --- | --- |
| bg | `#F5F2E9` |
| surface / surfaceContainer / High | `#F0ECE2` / `#ECE8DC` / `#E3DECF` |
| outline / outlineStrong | `#D6D9CC` / `#B7C4B4` |
| text | `#0B1F15` |
| textSecondary / Tertiary | `#3D5E4D` / `#4D6B5B` |
| primary / onPrimary | `#00703F` / `#F5F2E9` |
| primaryContainer / on | `#DCEBE1` / `#04331D` |
| money / warning | `#8A5A00` |
| success / danger / info | `#00703F` / `#B3261E` / `#1F57C3` |

### 2.6 终端风格的额外规则（来自主站规范）

- **不做大面积实心绿块**：按钮、选中项一律「1dp 主色描边 + `bright` 文字 + 极淡主色底（`primary` @ 8%）」；实心主色只给小于一个字宽的东西（光标、开关滑块、勾选、进度条、状态点）。
- 直角：除 `CircleShape`（头像、状态点、加载圈）外所有圆角为 0。
- 无投影、无渐变、无毛玻璃；层级只靠 1dp 描边和亮度。
- 状态切换用硬切（110ms，`steps` 感），位移用标准缓动。

## 3. 字体与字号

### 3.1 字体

- Studio：系统字体（`FontFamily.Default`，中文由系统回落 MiSans / OPPO Sans / Noto Sans CJK）。
- 终端：`FontFamily.Monospace`，整套界面统一。
- 等宽字体在 Studio 下只用于：代码、Token 数、金额与倍率等需要对齐的数字（数字也可用 `tnum` 代替）。**禁止**把英文大写标签当装饰。

### 3.2 字号（替换 `PortaType`，全部映射到 Material 3 `Typography`）

| 角色 | 字号 / 行高 | 字重 | 用途 |
| --- | --- | --- | --- |
| `displaySmall` | 32 / 40 sp | SemiBold | 余额等单个大数字 |
| `headlineSmall` | 24 / 32 | SemiBold | 首页问候语、空状态标题 |
| `titleLarge` | 20 / 28 | SemiBold | 页面标题 |
| `titleMedium` | 16 / 24 | Medium | 列表标题、卡片标题、对话框标题 |
| `bodyLarge` | 16 / 26 | Regular | 对话正文、输入框 |
| `bodyMedium` | 14 / 20 | Regular | 次要说明、列表副标题 |
| `bodySmall` | 12 / 16 | Regular | 时间、注脚 |
| `labelLarge` | 14 / 20 | Medium | 按钮、分段、标签页 |
| `labelMedium` | 12 / 16 | Medium | 分组小标题、徽标 |
| `labelSmall` | 11 / 16 | Medium | 角标数字（仅此用途） |

规则：

- 所有文字用 `sp`，必须在系统字体 1.3 倍下不截断、不重叠。
- 字间距保持默认，中文不加字距；英文标题最多 `-0.2sp`。
- 层级靠字号 + 颜色两级拉开，不靠加粗堆叠。

## 4. 间距、形状、层级

### 4.1 间距（4dp 网格）

| Token | 值 | 用途 |
| --- | --- | --- |
| `gutter` | 16dp（≥600dp 宽为 24dp） | 屏幕左右边距 |
| `sectionGap` | 28dp | 分组之间 |
| `headerToContent` | 8dp | 分组标题到内容 |
| `rowPaddingV` | 12dp | 列表行上下内边距 |
| `stackGap` | 12dp | 同组卡片之间 |
| `inline` | 8dp | 图标与文字、按钮之间 |

列表行最小高度：单行 56dp，双行 64dp，三行 76dp。触控目标 ≥ 48dp。

### 4.2 形状（Studio；终端全部为 0）

| Token | 值 | 用途 |
| --- | --- | --- |
| `xs` | 6dp | 徽标、小标签 |
| `s` | 10dp | 代码块、缩略图 |
| `m` | 14dp | 输入框、按钮（非胶囊）、列表组容器 |
| `l` | 20dp | 卡片、用户气泡 |
| `xl` | 28dp | 底部面板顶角、对话框、悬浮输入岛 |
| `full` | 50% | 胶囊按钮、头像、状态点 |

只允许这 6 档。删除其余所有圆角值。

### 4.3 层级

- 层级只声明一次：要么 1dp `outline` 描边，要么阴影，不能两者叠加。
- Studio 浅色：页面内容无阴影；浮层（底部面板、菜单、悬浮输入岛）用 `0dp/4dp/16dp/0.08` 的柔和投影。
- Studio 深色：无阴影，浮层用更亮一级的 `surfaceContainerHigh`。
- 毛玻璃（Haze）只用于两处：滚动内容之下的顶栏与悬浮输入岛。其余全部去掉。

## 5. 动效

| 场景 | Studio | 终端 |
| --- | --- | --- |
| 页面前进/后退 | 共享轴 X：位移 8% + 淡入，300ms，强调减速；返回 250ms | 110ms 硬切淡入 |
| 标签页/分段切换 | 淡入淡出交替（fade through），210ms | 硬切 |
| 底部面板 | 弹簧（阻尼 0.9，刚度 380）上滑 | 150ms 线性上滑 |
| 列表项出现 | 不做逐条入场动画 | 同左 |
| 按压 | 缩放 0.97 + 背景加深 | 背景改为 `primary` @ 12% |
| 发送消息 | 用户气泡从输入框位置上浮落定；320ms 后思考行淡入 | 气泡直接出现，思考行闪现 |

- 全应用只有两个「作者时刻」：开场动画、发送消息。其他地方安静。
- 遵守系统「移除动画」与应用内动效速度设置：关闭时一律瞬切。
- 去掉：`portaTouchLean` 倾斜、液态按压 `PortaLiquidIndication` 的扩散高光（改用 M3 默认 ripple 的外观色）。

## 6. 组件规范

### 6.1 顶栏

- 高 56dp。左：导航图标（菜单或返回，48dp 触控）；中：标题（`titleMedium`）；右：最多 2 个图标按钮。
- 对话页的标题就是**模型选择器**：模型名 + 下拉箭头，点开底部面板选模型。不再用胶囊包裹。
- 二级页面用左对齐 `titleLarge` 大标题，滚动后收为 56dp 小标题。

### 6.2 按钮

| 类型 | 外观 | 场景 |
| --- | --- | --- |
| 主按钮 | `primary` 实底，高 48dp，`full` 胶囊 | 每屏最多 1 个 |
| 色调按钮 | `primaryContainer` 底 | 次要但常用 |
| 描边按钮 | 1dp `outlineStrong` | 取消、次级 |
| 文字按钮 | 无底，`primary` 文字 | 行内操作 |
| 图标按钮 | 40dp 圆，48dp 触控 | 工具栏 |

禁用态：内容 38% 透明度，不改颜色。加载态：按钮内 16dp 进度圈替换文字，宽度不变。

### 6.3 输入框

- Studio：`surfaceContainer` 底，无描边，`m` 圆角，高 52dp，聚焦时 1.5dp `primary` 描边；标签在框外上方 `labelMedium textSecondary`。
- 错误：描边变 `danger`，下方 `bodySmall danger` 写明原因与做法。

### 6.4 列表与分组

- 分组容器：`surface` 底 + `m` 圆角（Studio 深色用 `surface`，浅色用 `surface` 配 1dp `outline`）。
- 分组标题：纯中文，`labelMedium textSecondary`，上 28dp、下 8dp，**不再附英文终端标签**。
- 行：左 24dp 图标（`textSecondary`），标题 `titleMedium`（单行时用 `bodyLarge`），副标题 `bodyMedium textSecondary`，右侧值或箭头。行间 1dp `outline` 分隔，从文字起点开始。

### 6.5 选择器

- ≤ 3 个选项：分段控件（高 40dp，`full` 圆角，选中块为 `surface` + 轻投影；终端为描边块）。
- 4–6 个同级页面：可滚动标签页（下划线指示器 2dp `primary`）。
- 长列表选择（模型、分组、项目）：**底部面板**，不用居中弹窗。

### 6.6 反馈

- 短暂反馈：**Snackbar**，贴在输入岛上方（无输入岛时距底 16dp），`surfaceContainerHigh` 底（深色反色），可带一个动作；3 秒消失。替换旧的顶部提示胶囊。
- 需要决定的事（删除、退出、覆盖）才用居中对话框，标题 `titleMedium`，正文 `bodyMedium`，按钮右对齐文字按钮。
- 页内错误：行内提示条 = `dangerContainer` 底 + 图标 + 一句原因 + 「重试」文字按钮。
- 加载：首屏骨架屏（`surfaceContainer` 色块，1.2s 呼吸），局部用 16dp 进度圈。禁止「正在读取…」裸文字占位。
- 空状态：一句标题 + 一句说明 + 一个动作，不放插画。

### 6.7 卡片

- 只一层，不嵌套卡片。`surface` + `l` 圆角。
- 订阅卡、福利卡等「实物卡片」可以有专属卡面，但卡面以外的信息用列表行，不用卡片堆。

## 7. 页面规范

### 7.1 首页（空对话）

- 竖向居中偏上（视觉中心在 42% 高度）：六边形标志 40dp → 16dp → 问候语 `headlineSmall` → 8dp → 一行副标题 `bodyMedium textSecondary`（项目名或余额提示，可为空）。
- 问候语下方 24dp：2×2 建议卡（拍题识图 / 总结要点 / 翻译 / 帮我写），`surfaceContainer` 底、`m` 圆角、高 64dp，左上图标 + 标题 `titleMedium` + 一句 `bodySmall`。点击预填输入框或直接触发对应工具，不直接发送。
- 不显示任何调试或状态文字。

### 7.2 对话页

- **用户消息**：右对齐气泡，`surfaceContainer` 底，`l` 圆角（右下角 6dp），内边距 14×10dp，最大宽度 80%。图片在气泡上方，`s` 圆角，最大 220dp。
- **助手消息**：无气泡，全宽正文 `bodyLarge`，段间距 12dp。不再每条显示「PORTA · 模型名」页眉。
- **思考过程**：正文上方一行可点的「思考中 · 12s」（`bodyMedium textSecondary`，文字流光），完成后变为「已思考 12s」并折叠；展开后思考内容 `bodyMedium textSecondary`，左侧 1dp `outline` 竖线，缩进 12dp。
- **操作行**：回复完成后在正文下方显示 4 个 20dp 图标（复制、重新生成、分享、更多），`textTertiary`，按下变 `text`。版本切换「‹ 2/3 ›」放在操作行右侧。生成中不显示操作行。
- **代码块**：`codeBg`，`s` 圆角，顶部 36dp 条（语言名 `labelMedium` + 复制按钮），等宽 13sp。
- **回到底部**：40dp 圆形图标按钮，`surface` + 浮层投影，居中于输入岛上方 12dp。
- **中断/失败**：行内提示条（见 6.6），按钮「继续生成」「重试」。

### 7.3 输入岛

- 单层胶囊：`surfaceContainerHigh`（滚动内容在下时为毛玻璃），`xl` 圆角，最小高 52dp，最多 6 行后内部滚动；左右各留 12dp 外边距，底部贴合键盘与导航栏。
- 左：「+」图标按钮（打开工具底部面板：拍照、相册、文档、语音、临时对话、上下文）。
- 中：输入区 `bodyLarge`，占位「给 Porta 发消息」。
- 右：发送按钮 36dp 圆，`primary` 实底 + 白色上箭头；不可发送时为 `surfaceContainer` 底 + `textTertiary` 图标；生成中变为 `text` 色实底 + 方形停止图标（不再用红色）。
- 思考强度：作为输入区下方的一行小控件（「思考：自动 ⌄」`labelMedium`），只在支持的模型下出现。
- 附件预览、排队消息：出现在输入岛内部上方，横向滚动缩略图 56dp。

### 7.4 侧栏

- 宽 = min(屏宽 × 84%, 320dp)，`bg` 底，右侧无圆角（贴边），抽出时主页面轻微缩放 0.98 并加 `scrim`。
- 顶部：搜索框（`surfaceContainer`，高 44dp）+ 新建对话图标按钮。
- 对话列表按时间分组：今天 / 昨天 / 7 天内 / 30 天内 / 更早，分组标题 `labelMedium textSecondary`。行高 44dp，标题 `bodyLarge` 单行；当前对话 `surfaceContainerHigh` 底 + `m` 圆角。
- 项目：列表上方一个可折叠的「项目」分组，最多显示 3 个，其余「全部项目」。
- 底部：账号行（头像 32dp + 昵称 `titleMedium` + 余额 `bodySmall money`），右侧设置图标。点账号行进个人中心。

### 7.5 设置

- 大标题「设置」+ 分组列表（6.4）。
- 分组：账号（官方账号、模型与服务）、外观（外观与动效）、效率（悬浮窗与工具）、数据（显式记忆、个人记录与预算、导入加密快照）、关于。
- **外观与动效页**：
  - 明暗：分段控件「跟随系统 / 浅色 / 深色」。
  - 风格：两张 160dp 高的预览卡「Studio」「终端」，卡内是该风格的迷你对话缩略（真实组件缩放渲染，不是图片），选中时 2dp `primary` 描边 + 角落勾。
  - 动效：分段「标准 / 快速 / 关闭」；开场动画开关。

### 7.6 个人中心

- 顶部账号区：头像 + 昵称 + 邮箱；下方余额 `displaySmall`（`money` 色，`tnum`）+「兑换码充值」主按钮 + 消息铃铛图标按钮（右上）。
- 下方可滚动标签页：卡包 / 商店 / 抽卡 / 用量 / 本机。标签页内容各自滚动，不再把整页做成一条长滚动。
- **卡包**：待激活（列表行 + 行尾色调按钮「激活」）→ 生效中（叠放卡面，点开展开）→ 卡内额度（三列数字）→ 兑换订阅卡码（输入框 + 按钮）→ 分组订阅 → 历史（折叠）。
- **商店**：两列商品卡（名称、价格 `money`、库存、按钮），订单在页底折叠区。
- **抽卡**：保留现有卡面动画，外围信息改为列表与分段控件。

### 7.7 账号与通道（模型广场）

- 未登录：居中表单。标志 40dp → 标题「登录 hlhaya」`titleLarge` → 分段「账号登录 / 注册 / 个人密钥」→ 输入框 → 主按钮（全宽）→ 注脚 `bodySmall textSecondary`。
- 已登录：账号卡（余额、可用密钥数）→「当前通道」分组 → 通道列表 → 底部「新建专用通道」描边按钮。
- 分组选择、模型选择：底部面板；厂商宫格（GPT / 国模 / Claude / Gemini·Grok）沿用现有交互，按本规范重绘。

## 8. 文案

- 界面只用中文；品牌与模型名（Porta、hlhaya、GPT、Claude、Gemini、Grok、DeepSeek）保持原文。
- 按钮写动作：「激活」「兑换」「新建通道」，不写「确定」。
- 错误写原因 + 做法：「网络中断，已保留你的输入，点重试」。
- 禁止：英文装饰标签、`[ ]` 包裹的状态、emoji、内部用语。

## 9. 验收清单（每一页）

1. 四套外观下截图都无硬编码颜色、对比度达标。
2. 系统字体 1.3 倍下无截断。
3. 系统「移除动画」开启时无动画残留、无闪烁。
4. 返回手势逐层返回，不吞手势。
5. 只出现第 4.2 节的 6 档圆角、第 3.2 节的字号角色。
6. 每页只有一个主按钮。
7. 不出现 `MonoTag` 装饰、英文终端标签、红色停止按钮。
8. 加载、空、错误三种状态都有设计。
