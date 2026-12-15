# Porta Mobile 0.9.0 对话核心交接

目标为完成可独立验证的移动对话核心。Android 工程预览为 0.9.0-dev.1，构建 10。iOS 提供同一组源码接口，待 macOS 工程验收后独立编号。桌面版本独立。以下分组是开发范围，未补造中间版本的发行历史。

| 阶段 | 交付能力 | 前端接入状态 |
| --- | --- | --- |
| 0.5 | 历史归档、消息定位、图片、临时对话、加密导入导出 | 保持已有入口 |
| 0.6 | 重生成、取消、流式进度、原回答保护 | 接回答菜单及生成状态 |
| 0.7 | 版本列表、切换、旧轮次分支、本地保存 | 接版本选择器和分支确认 |
| 0.8 | 语音听写、文本与 DOCX 读取、长文选段 | 接系统选择器、录音状态和预览确认 |
| 0.9 | 空间与请求失效、草稿和统计保护、兼容旧数据、回归与包检查 | 完成两端原生联调后再评估正式交付 |

后续调整见 [0.10.0 核心交接](mobile-core-0100.md)，其中的上下文与备份规则适用于构建 11 起的版本。

## 回答操作

所有会话操作从主线程发起。回答菜单展开时获取操作对象，完成、取消、换空间、重绘或页面消失后丢弃。不要在渲染、重组、滚动、恢复后台时调用生成接口。

| 操作 | Android，com.hlhaya.porta 包内 | iOS，主线程 ChatStore |
| --- | --- | --- |
| 打开菜单 | `AnswerActions a = activity.answerAt(line)`。line 是全会话从零起算的助手消息下标，不能用当前渲染窗口的相对位置 | `let a = try store.answerVersions(line.id)`，传助手消息的 UUID |
| 展示列表 | `a.versions.answers`、`selected`、`forks` 和 `needsPhoto` | `a.answers`、`a.selected`、`a.forks`，图片问题有 `[图片] ` 前缀 |
| 切换版本 | `a.select(index)`，处理 `AnswerVersions.Rejected.issue` | `try store.selectAnswer(a,index:index)` |
| 请求另一版 | 用户确认后调用一次 `a.regenerate(listener)`。主线程收到累计 `progress(text)`，终态为 `completed(index)` 或 `rejected(issue)`。index 是结果会话下标 | `try store.regenerate(a,stream:stream)`。用 `regenerating` 定位原回答，`partial` 和 `thought` 是暂态，结束时 `pending` 归空，失败读 `error` |
| 取消 | `a.cancel()`，系统返回也可取消 | `store.stop()` |

- 索引从 0 开始，展示序号加一。切换不发请求。重新生成会向当前模型发送该问题与之前至多 10 轮当前选中正文，可能计费。前一条回答、后续轮次、未选版本、草稿和思考字段不会随请求发送。禁止自动重试。取消无法保证远端停止计费。
- 最后一轮在原会话操作。较早的回答在成功后分支，保留源会话及后续内容，原草稿仍归源会话。选择已选版本不需要分支。临时会话仅允许修改末轮，临时回答不写本机书库或活动统计。
- 每个问题最多 20 版，包含最初回答。新增候选前检查 524288 个 UTF-16 单元的额外版本预算。达到限制仍可切换已有候选。需要分支时检查 100 个会话的容量，包含回收站。图片问题不再持有图像，需重新选图并明确发送。旧数据用文本标记识别，手工以相同标记开头的提问也保守处理。
- 请求期间禁用新的生成、版本切换和附件操作，保留停止。旧回答维持原样，累计进度不能拼接两次。停止、断流、错空间、权限失效均不覆盖原回答。收到已过期回调不应重开页面。
- 当服务返回长度截断、内容过滤、工具调用或无法识别的结束原因时，按未完成处理。Android 重新生成收到 `rejected(INCOMPLETE)`，iOS 从 `error` 读取提示，`interrupted` 可含本次正文。原回答、草稿、候选和成功计数保持原样。服务仍可能收费。
- 发生断流或长度截断时，保留收到的有效正文供本次复制。对过滤或工具调用，最后一帧包含的文字不会追加到预览。未完成的文字不能作为已发送内容进入上下文，也不要自动补发。
- 旧消息缺少可选字段时按第 1 版读取。每个候选独立保存正文和可用的思考字段。当前版沿用旧正文位置，其余保存在 otherAnswers，answerIndex 表示当前版本位置。搜索、复制、续聊、Markdown 和 PORTA1 备份仅取选中正文。降级时旧客户端可能在重写历史后丢失未选版本，迁移前保留测试副本。

## 语音与文件

语音和文件只生成一次性预览。前端允许取消，只有确认选段后才改草稿，发送仍由用户主动触发。切换会话、普通与临时空间、发送消息、关闭页面时应取消未完成操作，丢弃旧预览。

| 操作 | Android | iOS |
| --- | --- | --- |
| 听写 | `activity.dictate(listener)` 调用系统语音识别活动，监听 `ready(preview)` 和 `failed(issue)`。不支持时保留键盘输入 | `let ticket = try store.importTicket()`，然后 `store.inputs.dictate(ticket:ticket,finish:...)`。用户收音完成时调用 `endSpeech()`，丢弃调用 `cancel()` |
| 文件 | `activity.chooseDocument(listener)`。旧的短文本快捷插入入口仍可使用 | 先取 ticket，再用系统 fileImporter 选择文件，`try await store.inputs.read(url,ticket:ticket)` |
| 预览与确认 | `preview.material.pages` 从零起算。调用 `preview.insert(page,from,to)`，UTF-16 左闭右开，false 表示未写入。取消调用 `preview.discard()` | `preview.material.pages`。调用 `try store.appendExcerpt(preview,page:n,range:range)`，范围为 NSRange，nil 表示整页。取消调用 `store.inputs.cancel()` |

- Android 失败状态包括取消、不可用、无效内容和输入区忙碌。语音请求优先离线，实际处理方式取决于[系统识别器](https://developer.android.com/reference/android/speech/RecognizerIntent)。进入前提示可能联网。应用不新增录音权限。iOS 使用 [Speech](https://developer.apple.com/documentation/speech/recognizing-speech-in-live-audio) 和麦克风，主动触发时请求权限，要求本机识别，不可用则返回失败。录音最多 60 秒，停止后最多等 8 秒，切后台和音频中断时释放。两端不写音频文件。
- 支持 UTF-8、带 BOM 的 UTF-16 文本，包括 Markdown、CSV、JSON 和源码。DOCX 仅阅读 word/document.xml 正文段落，不执行宏或加载外链，不提取图片、脚注和版式。并非脱敏工具，确认前应检查敏感内容。PDF、旧 DOC、图片 OCR 不在本轮范围。
- 文件上限 4 MiB，正文最多 1048576 个 UTF-16 单元。DOCX 限 256 个条目、8 MiB 展开预算、正文 XML 4 MiB，拒绝 DTD 和实体声明。按约 6000 单元分页，优先换行断页。原稿与摘录合计不能超过 8000 单元，超出让用户缩小选区，不静默截断。

## 联调验收

[测试记录](verification.md) 区分主机、Android 设备、iOS 工程和人工交互。交给前端的首批验收场景为原回答已复制后切版本、生成一半按返回、前一轮生成后分支回看、语音权限拒绝、文件选段过长、切账号后迟到的预览。使用虚构对话，断言无隐式请求、无跨空间写入，联调包与日常包分离。

数据区与接口实现参考同项目桌面端的消息候选数量限制。查阅了本地 cccodroid 的 Apache-2.0 源码，未发现可直接替换的同类会话接口，没有复制代码或新增生产依赖。
