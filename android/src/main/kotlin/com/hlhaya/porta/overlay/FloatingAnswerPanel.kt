package com.hlhaya.porta.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.PortaUiState
import org.json.JSONObject

/**
 * Compact draggable Morandi frosted floating mini-answer panel shared by FloatingOverlayService.
 */
internal class FloatingAnswerPanel(
    private val context: Context,
    private val controller: PortaController,
    private val autoFillClipboard: Boolean = false,
    private val onDragBy: (Int, Int) -> Unit,
    private val onOpenMain: () -> Unit,
    private val onClose: () -> Unit,
) {
    private val bgColor = Color.parseColor("#F21E1E22")
    private val panelColor = Color.parseColor("#FF2A2A2E")
    private val borderColor = Color.parseColor("#2EFFFFFF")
    private val textColor = Color.parseColor("#FFF5F5F7")
    private val subColor = Color.parseColor("#FF8E8E93")
    private val accentColor = Color.parseColor("#FF10B981")
    private val errorColor = Color.parseColor("#FFD46A6A")

    val root: LinearLayout
    private val titleView: TextView
    private val bodyView: TextView
    private val scrollView: ScrollView
    private val clipPromptRow: LinearLayout
    private val inputView: EditText
    private val sendBtn: TextView
    private var lastAnswerText = ""
    private var isGenerating = false
    private var pendingClipRead = false

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics
    ).toInt()

    private fun rounded(fill: Int, radiusDp: Int, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radiusDp).toFloat()
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    init {
        root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(bgColor, 18, borderColor)
            elevation = dp(12).toFloat()
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        // Draggable Header
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        titleView = TextView(context).apply {
            text = "PORTA · 悬浮解答"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setSingleLine(true)
        }
        header.addView(titleView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(actionChip("粘贴") { readClipboardIntoInput() })
        header.addView(spacer(5))
        header.addView(actionChip("复制") {
            if (lastAnswerText.isNotBlank()) {
                val cm = context.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("Porta", lastAnswerText))
                controller.toast("已复制悬浮解答")
            }
        })
        header.addView(spacer(5))
        header.addView(actionChip("主窗口") { onOpenMain() })
        header.addView(spacer(5))
        header.addView(actionChip("收起") { onClose() })

        var downX = 0f; var downY = 0f
        header.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { downX = ev.rawX; downY = ev.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt()
                    val dy = (ev.rawY - downY).toInt()
                    if (dx != 0 || dy != 0) {
                        onDragBy(dx, dy)
                        downX = ev.rawX; downY = ev.rawY
                    }
                    true
                }
                else -> false
            }
        }
        root.addView(header)

        // Scrollable answer area
        bodyView = TextView(context).apply {
            text = "点击悬浮快捷球「识屏问答」或「拍照识图」，或在下方直接输入。"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setLineSpacing(0f, 1.3f)
            setTextIsSelectable(true)
        }
        scrollView = ScrollView(context).apply {
            background = rounded(panelColor, 12)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            addView(bodyView)
        }
        root.addView(scrollView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220)))

        // Compact clipboard quick-prompt chips (shown when clipboard is prefilled)
        clipPromptRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(0, dp(8), 0, 0)
        }
        listOf(
            "总结要点" to "请用不超过 5 条要点总结以下内容：\n",
            "翻译中文" to "请准确翻译以下内容为流畅的简体中文：\n",
            "解释说明" to "请用通俗清晰的语言解释以下内容：\n",
        ).forEachIndexed { idx, (label, prefix) ->
            if (idx > 0) clipPromptRow.addView(spacer(6))
            clipPromptRow.addView(actionChip(label) {
                val raw = inputView.text.toString().trim()
                if (raw.isNotEmpty()) {
                    clipPromptRow.visibility = View.GONE
                    inputView.setText("")
                    controller.draft(prefix + raw)
                    controller.send()
                }
            })
        }
        root.addView(clipPromptRow)

        // Quick follow-up composer
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        inputView = EditText(context).apply {
            hint = "追问或直接输入…"
            setHintTextColor(subColor)
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = rounded(panelColor, 12, borderColor)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            maxLines = 2
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = EditorInfo.IME_ACTION_SEND
        }
        sendBtn = TextView(context).apply {
            text = "发送"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(accentColor, 12)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                if (isGenerating) {
                    controller.stop()
                } else {
                    val draft = inputView.text.toString().trim()
                    if (draft.isNotEmpty()) {
                        inputView.setText("")
                        controller.draft(draft)
                        controller.send()
                    }
                }
            }
        }
        row.addView(inputView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(spacer(6))
        row.addView(sendBtn)
        root.addView(row)

        if (autoFillClipboard) triggerClipboardPrefill()
    }

    fun triggerClipboardPrefill() {
        pendingClipRead = true
        if (root.hasWindowFocus()) {
            pendingClipRead = false
            readClipboardIntoInput()
            return
        }
        val listener = object : ViewTreeObserver.OnWindowFocusChangeListener {
            override fun onWindowFocusChanged(hasFocus: Boolean) {
                if (hasFocus && pendingClipRead) {
                    pendingClipRead = false
                    if (root.viewTreeObserver.isAlive) root.viewTreeObserver.removeOnWindowFocusChangeListener(this)
                    readClipboardIntoInput()
                }
            }
        }
        root.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        root.postDelayed({
            if (pendingClipRead) {
                pendingClipRead = false
                if (root.viewTreeObserver.isAlive) root.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
                readClipboardIntoInput()
            }
        }, 420L)
    }

    private fun readClipboardIntoInput() {
        val cm = context.getSystemService(ClipboardManager::class.java)
        val clip = cm?.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString().orEmpty().trim()
        } else ""
        if (text.isEmpty()) {
            controller.toast("剪贴板暂无文字内容")
            return
        }
        inputView.setText(text)
        inputView.setSelection(text.length)
        clipPromptRow.visibility = View.VISIBLE
    }

    fun bind(state: PortaUiState) {
        val obj = runCatching { JSONObject(state.json) }.getOrNull() ?: return
        isGenerating = obj.optBoolean("generating", false)
        val model = obj.optString("model", "").substringAfterLast('/').take(18)
        val stream = obj.optString("stream", "")
        val thought = obj.optString("thought", "")
        val rt = obj.optJSONObject("runtime")
        val started = rt?.optLong("turnStartedMs", 0L) ?: 0L
        val elapsedSec = if (isGenerating && started > 0L) ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(0L) else 0L
        val interrupted = rt?.optJSONObject("interrupted")

        titleView.text = buildString {
            append("PORTA")
            if (model.isNotBlank()) append(" · ").append(model)
            if (isGenerating && elapsedSec > 0L) append(" · ").append(elapsedSec).append('s')
        }
        sendBtn.text = if (isGenerating) "停止" else "发送"
        sendBtn.background = rounded(if (isGenerating) errorColor else accentColor, 12)

        val msgs = obj.optJSONArray("messages")
        val lastAssistant = if (msgs != null) {
            var found = ""
            for (i in msgs.length() - 1 downTo 0) {
                val m = msgs.optJSONObject(i) ?: continue
                if (m.optString("role") == "assistant") {
                    found = m.optString("content", "")
                    break
                }
            }
            found
        } else ""

        val display = when {
            stream.isNotBlank() -> { lastAnswerText = stream; stream }
            isGenerating && thought.isNotBlank() -> "正在思考…\n\n$thought"
            isGenerating -> "正在识别并生成解答…"
            interrupted != null && interrupted.optString("text").isNotBlank() -> {
                val t = interrupted.optString("text")
                lastAnswerText = t
                "[已中断]\n$t"
            }
            lastAssistant.isNotBlank() -> { lastAnswerText = lastAssistant; lastAssistant }
            state.event.isNotBlank() -> state.event
            else -> "点击悬浮快捷球「识屏问答」或「拍照识图」，或在下方直接输入。"
        }
        if (bodyView.text.toString() != display) {
            bodyView.text = display
            if (isGenerating) scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun actionChip(label: String, onClick: () -> Unit): TextView = TextView(context).apply {
        text = label
        setTextColor(subColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        background = rounded(panelColor, 8)
        setPadding(dp(8), dp(4), dp(8), dp(4))
        setOnClickListener { onClick() }
    }

    private fun spacer(dpWidth: Int): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(dp(dpWidth), 1)
    }
}
