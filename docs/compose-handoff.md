# Android Compose 交接 · 构建 13

`feat/android-compose-ui` 的入口是 `android/src/main/kotlin/com/hlhaya/porta/ui/MainActivity.kt` 和 `PortaApp.kt`。前端在同一目录实现八个页面。占位壳只显示加载、解密错误和就绪标志，不会自动发消息或打开登录。旧页面名单在 `android/legacy-views.txt`，Gradle 不编译这些文件。完整 Java 版在 `24501fe`。iOS 保持 0.10.0 源码，尚未在 macOS/Xcode 实编。

## 接线

宿主持有 `com.hlhaya.porta.PortaController`，主线程调用。`state()` 返回 `PortaUiState`，`observe(listener)` 会立即交付当前值，以后收到变更。只有一个订阅者，像 `PortaApp` 那样在根组合订阅，退出时 `observe(null)`。页面共享这一份状态。`ready=false` 等待解密，`busy=true` 禁止并发提交。`event` 为提示，消费后 `clearEvent()`。`space` 取 `LOCAL`、`OFFICIAL`、`TEMPORARY`。

`json` 是只读快照字符串。用 `JSONObject(state.json)` 解析，缺项按空值处理，不能把它写入日志或崩溃报告。业务层不把服务密钥和 OAuth 令牌放进快照。切换空间后丢弃先前的选择、图片与页面缓存。

| 字段 | 用法 |
| --- | --- |
| `appearance` | `theme` 默认 1 浅色，`contrast`、`speed` 默认 1，`glass` 默认开，`terminalDark` 默认关。`intro` 控制开场，`introSeen` 区分首次，`stream` 是流式设置 |
| `index`, `messages`, `versions`, `draft` | 消息按 `role` 和 `content` 显示。`reasoning_summary` 和 `reasoning_content` 只供阅读。`versions` 每项含 `line`、`count`、`selected`。`stream`、`thought` 是当前累计值，直接替换，不要拼接 |
| `extended`, `extract`, `pins` | 长窗口、短摘和按轮次编号的标记，未标记视为 NORMAL |
| `hasPhoto`, `preview` | 是否有图片，以及待插入材料的分页文字。`preview` 不会自动发送 |
| `projects`, `project` | 项目列表与当前 ID，无项目时按空串处理 |
| `globalMemory`, `projectMemory`, `sessionMemory` | 当前可见三层记录，保留 `id`、`revision` 用于更新。项目、会话层需要已有相应记录 |
| `model`, `models`, `profiles`, `prices`, `activity`, `limits` | 当前模型、候选、协议配置、单价、365 天报表和预算。`limits` 存纳美元，设置方法接收美元 |
| `groups`, `group`, `balance` | 官方目录、已选组 ID、格式化余额。以服务返回币种为准 |

## 操作

- `draft(text)` 更新草稿。`send()` 发送，`stop()` 仅停止等待，服务端可能计费。`retry()` 使用当前草稿，必须由用户主动触发。`regenerate(line)`、`selectVersion(line,version)` 使用从零计的助手消息行和版本。`branch(question)`、`editQuestion(question,text)` 按用户行创建分支，原对话不改。`markdown()` 导出当前正文。
- `newChat()`、`openChat(i)`、`temporary(enable)`。退出临时模式前由 UI 确认丢弃。`search(term,deleted,archive)` 返回 JSON 数组，每项 `index/line/title/preview`，`line=-1` 表示会话命中。`history(i,action,title)` 支持 `archive`、`pin`、`rename`、`trash`、`restore`、`erase`。永久删除只针对回收站，先确认。
- `createProject(name)`、`configureProject(id,name,prompt,background,model)`、`archiveProject(id,value)`、`deleteProject(id)`、`moveProject(id)`、`startProjectChat(id)`。先用 `recoveryCode()` 生成恢复码并让用户妥善保存，再 `exportProject(id,memory,code)`。`importProject(code)` 打开系统选择器后在当前空间校验 PORTA3 并追加。不要记录恢复码。
- `addMemory(scope,category,label,text)`、`reviseMemory(scope,id,revision,category,label,text,enabled)`、`deleteMemory(scope,id,revision)`。scope 取 `global/project/session`，category 取 `PREFERENCE/PERSONAL/BACKGROUND/CONSTRAINT/DECISION`。`extended(enabled)` 从默认 10 轮切至最多 64 轮，仍受正文预算限制。`extracts(enabled)` 设置短摘。`mark(turn,mode)` 从零计轮，取 `NORMAL/PIN/EXCLUDE`。
- `configure(url,key,model,confirmed)` 保存本机服务。先传 false，切换已有凭据会提示，用户明确同意清空旧资料后才可传 true。`profile(model,protocol,bytes,maxOutput,effort)` 支持 `CHAT/RESPONSES/ANTHROPIC/GEMINI/DEEPSEEK`。`price(model,input,output)` 使用每百万 Token 美元单价。`budgets(daily,monthly)` 设置日月预算。
- `login()` 打开系统浏览器，宿主把授权回跳交给 `callback(uri)`。`selectGroup(group,model)`、`refresh()`、`logout()` 分别选组、刷新及退出。不要把本机密钥带入官方分组。
- `document()`、`dictate()`、`pickPhoto()`、`removePhoto()`。`insert(page,start,end)` 按 UTF-16 半开区间插入预览。宿主转发 `result(status,data)`、`pause()`、`close()`，页面无需处理系统返回码。
- `appearance(theme,contrast,speed,glass,terminalDark,intro,seen)` 一次保存外观参数。页面负责具体渲染与系统减少动效适配。

## 前端验收

用 `PortaTags` 的 `HOME`、`OPENING`、`INPUT`、`SEND`、`DRAWER`、`SETTINGS`、`PERSONAL`、`PLAZA`。目前只有 HOME 挂在实际控件上。`ChatScreen.kt`、`OpeningOverlay.kt`、`PortaMarkCanvas.kt` 到位后跨端脚本会自动增加对应检查。旧 Java 契约仍在，不能用它替代新页面实测。

根目录运行 `pwsh -NoProfile -File android/build.ps1`。构建产物默认位于 `build/android`（可通过 `HLHAYA_PORTA_MOBILE_BUILD_ROOT` 或 `-BuildRoot` 指定到任意目录）。设置 `$env:ANDROID_SERIAL` 为专用模拟器后加 `-Connected`，只装 selftest 和 androidTest。测试会写入模拟数据。`-Offline` 仅用现有缓存。测试入口在 `android/src/androidTest/java/com/hlhaya/porta/PortaSmoke.kt`。
