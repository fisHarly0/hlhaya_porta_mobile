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
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("模型服务连接", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
            StudioIconButton(Icons.Rounded.Close, "关闭", onDismiss, size = 34.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "仅支持 HTTPS 端点，凭据只保存在本机硬件加密空间。更换服务或密钥时会先征得你的确认再隔离旧会话。",
            color = colors.subText,
            style = PortaType.caption,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("服务地址", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
            StudioTextField(value = url, onValueChange = { url = it }, placeholder = "https://api.hlhaya.cn/v1")
            Text("API Key（个人密钥）", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
            StudioTextField(
                value = key,
                onValueChange = { key = it },
                placeholder = "sk-...",
                visualTransformation = PasswordVisualTransformation(),
            )
            Text("默认模型名称", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
            StudioTextField(value = model, onValueChange = { model = it }, placeholder = "例如：gpt-4o / claude-sonnet-4")
        }
        if (needsConfirm) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.errorSoft)
                    .padding(12.dp),
            ) {
                Text(
                    "检测到服务地址或密钥变更。点击「确认替换并清空旧记录」将隔离并清理本机旧会话。",
                    color = colors.error,
                    style = PortaType.caption,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton(
                text = if (needsConfirm) "确认替换" else "保存连接",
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

    StudioDialog(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("协议方言与本机单价", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
            StudioIconButton(Icons.Rounded.Close, "关闭", onDismiss, size = 34.dp)
        }
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("目标模型 ID", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
            StudioTextField(value = modelName, onValueChange = { modelName = it }, placeholder = "输入模型名称")

            Text("请求协议（仅自定义服务生效）", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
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
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (active) colors.accent else colors.panelHi)
                                    .clickable {
                                        PortaHaptics.tick(view)
                                        protocol = proto
                                        if (proto == "ANTHROPIC" && maxOutput.isBlank()) maxOutput = "4096"
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.onAccent else colors.subText,
                                    style = PortaType.caption,
                                    fontWeight = FontWeight.SemiBold,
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
