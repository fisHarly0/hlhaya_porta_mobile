package com.hlhaya.porta.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.PortaInlineNotice
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType

private val PROTOCOLS = listOf("CHAT", "DEEPSEEK", "RESPONSES", "ANTHROPIC", "GEMINI")

/** Custom HTTPS service / personal API key setup dialog with explicit account-switch confirmation. */
@Composable
fun ServiceConfigDialog(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var url by remember { mutableStateOf("https://api.hlhaya.cn/v1") }
    var key by remember { mutableStateOf("") }
    var model by remember(snapshot.model) { mutableStateOf(snapshot.model) }
    var needsConfirm by remember { mutableStateOf(false) }

    StudioDialog(onDismiss = onDismiss) {
        Text("自定义服务连接", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "仅支持 HTTPS 端点，凭据保存在本机硬件加密空间。更换服务或密钥时会先征得确认再隔离旧会话。",
            color = colors.textSecondary,
            style = PortaType.bodyMedium,
        )
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StudioTextField(value = url, onValueChange = { url = it }, label = "服务地址", placeholder = "https://api.hlhaya.cn/v1")
            StudioTextField(
                value = key,
                onValueChange = { key = it },
                label = "个人密钥",
                placeholder = "sk-...",
                visualTransformation = PasswordVisualTransformation(),
            )
            StudioTextField(value = model, onValueChange = { model = it }, label = "默认模型", placeholder = "例如：gpt-4o / claude-sonnet-4")
        }
        if (needsConfirm) {
            Spacer(Modifier.height(12.dp))
            PortaInlineNotice(
                message = "检测到服务或密钥变更。继续替换将隔离并清理本机旧会话。",
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, outlined = true, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton(
                text = if (needsConfirm) "替换并隔离旧会话" else "保存连接",
                danger = needsConfirm,
                enabled = url.isNotBlank() && key.isNotBlank() && model.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                if (!needsConfirm) {
                    controller.configure(url.trim(), key.trim(), model.trim(), false)
                    if (controller.state().event.contains("确认")) {
                        needsConfirm = true
                    } else {
                        onDismiss()
                    }
                } else {
                    controller.configure(url.trim(), key.trim(), model.trim(), true)
                    onDismiss()
                }
            }
        }
    }
}

/** Custom model protocol dialect (5 protocols) and local USD/M pricing configurator. */
@Composable
fun ModelProtocolDialog(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    var modelName by remember(snapshot.model) { mutableStateOf(snapshot.model) }
    val existing = snapshot.profiles[modelName]
    val existingPrice = snapshot.prices[modelName]

    var protocol by remember(modelName) { mutableStateOf(existing?.protocol ?: "CHAT") }
    var contextKib by remember(modelName) { mutableStateOf(((existing?.maxBytes ?: 98304) / 1024).coerceIn(16, 96).toString()) }
    var maxOutput by remember(modelName) { mutableStateOf((existing?.maxOutput ?: 0).let { if (it > 0) it.toString() else "" }) }
    var effort by remember(modelName) { mutableStateOf(existing?.effort.orEmpty().ifBlank { "medium" }) }
    var inputPrice by remember(modelName) { mutableStateOf(existingPrice?.input?.toString() ?: "") }
    var outputPrice by remember(modelName) { mutableStateOf(existingPrice?.output?.toString() ?: "") }

    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "协议方言与本机单价",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioTextField(value = modelName, onValueChange = { modelName = it }, label = "目标模型名称", placeholder = "输入模型名称")

            Text("请求协议（仅自定义服务生效）", color = colors.textSecondary, style = PortaType.labelMedium)
            val protoRows = listOf(
                listOf("CHAT" to "Chat", "DEEPSEEK" to "DeepSeek", "RESPONSES" to "Responses"),
                listOf("ANTHROPIC" to "Anthropic", "GEMINI" to "Gemini"),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                protoRows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (proto, label) ->
                            val active = protocol == proto
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shapes.s)
                                    .background(if (active) colors.primaryContainer else colors.surfaceContainer)
                                    .clickable {
                                        PortaHaptics.tick(view)
                                        protocol = proto
                                        if (proto == "ANTHROPIC" && maxOutput.isBlank()) maxOutput = "4096"
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.onPrimaryContainer else colors.textSecondary,
                                    style = PortaType.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = when (protocol) {
                    "DEEPSEEK" -> "DeepSeek：兼容 Chat 流式与用量统计参数（纯文本）"
                    "RESPONSES" -> "OpenAI Responses：store=false，支持推理强度档位（纯文本）"
                    "ANTHROPIC" -> "Anthropic Messages：必须明确最大输出量（纯文本）"
                    "GEMINI" -> "Gemini：请使用不含路径斜杠的纯模型 ID（纯文本）"
                    else -> "OpenAI Chat Completions：默认兼容路径，保留图片能力"
                },
                color = colors.subText,
                style = PortaType.caption,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("上下文上限 (KiB)", color = colors.subText, style = PortaType.caption)
                    Spacer(Modifier.height(4.dp))
                    StudioTextField(
                        value = contextKib,
                        onValueChange = { contextKib = it.filter(Char::isDigit) },
                        placeholder = "16–96",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(if (protocol == "ANTHROPIC") "最大输出（必填）" else "最大输出（可选）", color = colors.subText, style = PortaType.caption)
                    Spacer(Modifier.height(4.dp))
                    StudioTextField(
                        value = maxOutput,
                        onValueChange = { maxOutput = it.filter(Char::isDigit) },
                        placeholder = if (protocol == "ANTHROPIC") "4096" else "0=默认",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }

            if (protocol == "RESPONSES") {
                Text("推理强度（Reasoning Effort）", color = colors.subText, style = PortaType.caption)
                PortaSlidingSegment(
                    options = listOf("low" to "低", "medium" to "中", "high" to "高"),
                    selected = effort,
                    compact = true,
                    onSelect = { effort = it },
                )
            }

            Text("本机单价估算（USD / 百万 Tokens）", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("输入单价 ($/M)", color = colors.subText, style = PortaType.caption)
                    Spacer(Modifier.height(4.dp))
                    StudioTextField(
                        value = inputPrice,
                        onValueChange = { inputPrice = it },
                        placeholder = "例如 3.0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text("输出单价 ($/M)", color = colors.subText, style = PortaType.caption)
                    Spacer(Modifier.height(4.dp))
                    StudioTextField(
                        value = outputPrice,
                        onValueChange = { outputPrice = it },
                        placeholder = "例如 15.0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        StudioPillButton(
            text = "保存协议与单价",
            enabled = modelName.isNotBlank() && (protocol != "ANTHROPIC" || (maxOutput.toIntOrNull() ?: 0) > 0),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val bytes = (contextKib.toIntOrNull() ?: 96).coerceIn(16, 96) * 1024
            val outTokens = maxOutput.toIntOrNull() ?: 0
            val ef = if (protocol == "RESPONSES") effort else ""
            controller.profile(modelName.trim(), protocol, bytes, outTokens, ef)
            val inp = inputPrice.toDoubleOrNull()
            val out = outputPrice.toDoubleOrNull()
            if (inp != null && out != null && inp >= 0.0 && out >= 0.0) {
                controller.price(modelName.trim(), inp, out)
            }
            onDismiss()
        }
    }
}
