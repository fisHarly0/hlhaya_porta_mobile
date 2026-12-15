# Porta Mobile 0.10.0 工程交接

Android 工程预览为 0.10.0-dev.1，构建 11。iOS 版本号独立，尚未在 Xcode 编译。保留[原回答操作和输入接口](mobile-core-090.md)。本轮不改变页面、动画或原来的选择项，新增入口待界面联调。下面的方法都需要在当前空间和会话仍然有效时调用。

## 上下文

| 操作 | Android | iOS |
| --- | --- | --- |
| 预览发送范围 | 已保存对话取得 `ChatContext.Control control = activity.contextControl()`，调用 `control.preview(prompt)` | `try store.contextPreview()` |
| 显式选择 | `control.setExtended(true)`，关闭传 false。重绘或切换后重新取对象 | `try store.setExtendedContext(true,chat:id)`，关闭传 false。捕获弹出设置时的原会话 ID |
| 重新生成 | `answerAt(line).versions.context()` 提供原问题之前的窗口 | `try target.context(store.current)` 已排除原问题和后续消息，原问题另行发送 |

默认不超过 10 轮。单条会话经用户确认后放宽至 64 轮。提示用户这会发送更早内容并可能增加用量。新会话、分支和导入记录默认关闭，原会话切换模型时保留。长上下文不能由页面打开、后台恢复或历史导入自动开启。

窗口从本次提问开始计算，再向前逐对纳入最近的用户与助手正文。每条按 UTF-8 字节数加 32 字节余量，预算为 98,304 字节。缺失、角色错序或超过剩余额度即停，不跳过中间轮次拼接更早内容。当前问题始终保留。可读出包含轮数、略去轮数和字节预算用量。为零轮时应提示仅发送当前问题。此预算不代表最终请求体大小、模型 token 数或图片成本，不做远程摘要，不触发额外请求。

## 加密迁移

默认导出仍使用 PORTA1。只有在用户明确选择包含全部已保存回答时，才调用下列接口。恢复流程兼容两种版本，共用原有选择器、空间核对、恢复码和追加确认。

- Android 设置页调用 `activity.backupAllVersions()`，底层为 `ChatArchive.export(book,scope,code,true)`。
- iOS 由备份页在后台调用 `try ChatArchive.export(chats,scope:scope,allVersions:true)`，恢复预览继续走 `ChatArchive.restore` 和 `store.appendBackup`。

PORTA2 以自己的六字节标头作附加认证数据。每条会话的 `lines` 保存选中正文，`versions` 每轮一项，`selected` 为从零起算的位置，`others` 按原顺序保存其他正文。将当前回答插回所选位置得到完整列表，每轮最多 20 版。仍受文件 4 MiB、100 条会话、单会话 800 条主线消息、全文件 20000 条主线消息约束。超限时不静默退回仅当前版本。

分支是独立对话，原数据没有父子关系图。按标题、主线正文和版本表逐份匹配并补足缺少的副本。不同版本集合会另行追加，完全相同的备份重复恢复不会再增加数量。普通备份仍按主线去重。已删除、未发送及临时内容不导出，见[数据边界](../SECURITY.md)。旧客户端只能读取 PORTA1。

## 请求与用量

Android 从 `activity.requestDays()` 取日期倒序的只读副本。缺少的计数字段按零处理。iOS 从 `store.requestDays` 按日期键读取。日期为台北自然日，展示近 90 天。只覆盖升级后本设备在当前空间的聊天请求。查询余额、模型列表、切换已有候选和临时会话不计入。现有成功热力图和官方账单各自保持原口径。

| 字段 | 展示规则 |
| --- | --- |
| `completed`、`failed`、`interrupted`、`cancelled` | 四种终态互斥。总尝试次数为四者之和。截断、过滤、工具调用及流式中断归入 interrupted |
| `possiblyBilled` | 已交给网络层、结果未完成的子集，和前述终态有重叠。引导核对服务方账单 |
| `reported`、`knownTokens` | 有有效用量的尝试次数和已知总量。若 5 次只有 3 次有用量，显示“已知用量，覆盖 3/5”。完全缺失时显示“未知” |

统计取本次响应最后一个有效的 `usage.total_tokens`。不会为了获取用量而重发或额外请求。中断后未收到的尾帧无法计入。应用被强制结束时，本机统计也可能不完整。实际扣费只采用服务方返回的数据，见[个人记录约定](account.md)。

## 回归

- Android 独立自测包的 `CoreChecks` 和 `ArchiveChecks` 包含长对话、断流、去重、旧格式与跨空间反例。禁止在真实账户重放测试请求。
- 在 macOS 仓库根目录用下列方式单独编译合成数据检查，测试入口不加入应用目标。Mac 验收还需要用 Xcode 编译并验证真实应用存储和切换。

```sh
(
  set -eu
  work="$(mktemp -d)"
  trap 'rm -f "$work/reply-checks"; rmdir "$work"' EXIT
  xcrun swiftc -swift-version 5 -parse-as-library ios/Porta/{Service,Conversation,RequestLog,AnswerVersions,ChatArchive,Reply}.swift ios/Tests/ReplyChecks.swift -o "$work/reply-checks"
  "$work/reply-checks"
)
```

验收结果、剩余限制和回退说明见[验证记录](verification.md)。
