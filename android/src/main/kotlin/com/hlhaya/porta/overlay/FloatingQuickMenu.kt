package com.hlhaya.porta.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating shortcut styling modeled after ReveriePaint's QuickActionWindow (Morandi dark frosted
 * GRID_3 card) combined with an iOS AssistiveTouch-style edge-docking translucent dot.
 */
internal object FloatingQuickMenu {
    // ReveriePaint MorandiDarkColors + Porta emerald accent
    val PANEL_BG: Int = Color.parseColor("#F21E1E22")
    val TILE_BG: Int = Color.parseColor("#B82A2A2E")
    val HAIRLINE: Int = Color.parseColor("#2EFFFFFF")
    val TEXT_PRIMARY: Int = Color.parseColor("#FFF5F5F7")
    val TEXT_SUB: Int = Color.parseColor("#FF8E8E93")
    val ICON_COLOR: Int = Color.parseColor("#FFE4E4E8")
    val ACCENT: Int = Color.parseColor("#FF10B981")

    enum class Action(val label: String) {
        SCREEN_ASK("识屏问答"),
        CAMERA_ASK("拍照识图"),
        CLIPBOARD_ASK("剪贴板"),
        QUICK_CHAT("悬浮快问"),
        NEW_CHAT("新建对话"),
        OPEN_MAIN("主界面"),
    }

    private fun dp(ctx: Context, v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics)

    private fun dpInt(ctx: Context, v: Float): Int = dp(ctx, v).toInt()

    /**
     * Sleek dark-graphite circle with emerald ring and bold emerald hexagon mark,
     * padded by 4dp so GPU idle blur never clips against the window edge.
     */
    fun createAssistiveOrbView(ctx: Context): View = object : View(ctx) {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6161A1E") }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(ctx, 2f)
            color = ACCENT
        }
        private val hex = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ACCENT
        }
        private val hexPath = Path()

        override fun onDraw(c: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) * 0.40f
            c.drawCircle(cx, cy, r, bg)
            c.drawCircle(cx, cy, r, ring)

            hexPath.reset()
            val hr = r * 0.46f
            for (i in 0 until 6) {
                val a = Math.toRadians((60 * i - 30).toDouble())
                val px = cx + (hr * cos(a)).toFloat()
                val py = cy + (hr * sin(a)).toFloat()
                if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
            }
            hexPath.close()
            c.drawPath(hexPath, hex)
        }
    }.apply {
        contentDescription = "Porta 悬浮快捷球"
    }

    /**
     * ReveriePaint QuickActionWindow-style GRID_3 frosted card with header (collapse dash,
     * title, circular close button) and 3x2 rounded action tiles.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun createQuickMenuView(
        ctx: Context,
        onAction: (Action) -> Unit,
        onCollapse: () -> Unit,
        onCloseService: () -> Unit,
    ): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(PANEL_BG)
                cornerRadius = dp(ctx, 20f)
                setStroke(dpInt(ctx, 1f).coerceAtLeast(1), HAIRLINE)
            }
            elevation = dp(ctx, 14f)
            val pad = dpInt(ctx, 10f)
            setPadding(pad, dpInt(ctx, 8f), pad, pad)
        }

        // Top control bar (RP QuickActionWindow header style)
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpInt(ctx, 2f), 0, dpInt(ctx, 2f), dpInt(ctx, 8f))
        }

        val collapseBtn = FrameLayout(ctx).apply {
            val size = dpInt(ctx, 24f)
            layoutParams = LinearLayout.LayoutParams(size, size)
            contentDescription = "收起为快捷球"
            val dash = View(ctx).apply {
                background = GradientDrawable().apply {
                    setColor(TEXT_SUB)
                    cornerRadius = dp(ctx, 2f)
                }
            }
            addView(dash, FrameLayout.LayoutParams(dpInt(ctx, 12f), dpInt(ctx, 2.5f).coerceAtLeast(2), Gravity.CENTER))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCollapse()
            }
        }
        val title = TextView(ctx).apply {
            text = "Porta 快捷"
            setTextColor(TEXT_SUB)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(dpInt(ctx, 4f), 0, 0, 0)
        }
        val closeBtn = object : View(ctx) {
            private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#33FFFFFF") }
            private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_SUB
                style = Paint.Style.STROKE
                strokeWidth = dp(ctx, 1.5f)
                strokeCap = Paint.Cap.ROUND
            }
            override fun onDraw(c: Canvas) {
                val cx = width / 2f
                val cy = height / 2f
                c.drawCircle(cx, cy, minOf(width, height) / 2f - dp(ctx, 1f), bg)
                val d = dp(ctx, 3.6f)
                c.drawLine(cx - d, cy - d, cx + d, cy + d, stroke)
                c.drawLine(cx + d, cy - d, cx - d, cy + d, stroke)
            }
        }.apply {
            val size = dpInt(ctx, 22f)
            layoutParams = LinearLayout.LayoutParams(size, size)
            contentDescription = "关闭悬浮快捷球"
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCloseService()
            }
        }
        header.addView(collapseBtn)
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(closeBtn)
        card.addView(header)

        // 3x2 GRID_3 action tiles
        val rows = Action.entries.chunked(3)
        val gap = dpInt(ctx, 6f)
        rows.forEachIndexed { rowIdx, rowActions ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowActions.forEachIndexed { colIdx, action ->
                val tile = createTile(ctx, action) {
                    onAction(action)
                }
                val lp = LinearLayout.LayoutParams(dpInt(ctx, 68f), dpInt(ctx, 60f))
                if (colIdx > 0) lp.leftMargin = gap
                row.addView(tile, lp)
            }
            val rlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            if (rowIdx > 0) rlp.topMargin = gap
            card.addView(row, rlp)
        }
        return card
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createTile(ctx: Context, action: Action, onClick: () -> Unit): LinearLayout {
        val tile = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(TILE_BG)
                cornerRadius = dp(ctx, 12f)
                setStroke(dpInt(ctx, 0.8f).coerceAtLeast(1), Color.parseColor("#1AFFFFFF"))
            }
            setPadding(dpInt(ctx, 4f), dpInt(ctx, 7f), dpInt(ctx, 4f), dpInt(ctx, 6f))
        }
        val icon = createIconView(ctx, action)
        tile.addView(icon, LinearLayout.LayoutParams(dpInt(ctx, 22f), dpInt(ctx, 22f)))
        val label = TextView(ctx).apply {
            text = action.label
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            gravity = Gravity.CENTER
            setSingleLine(true)
            setPadding(0, dpInt(ctx, 4f), 0, 0)
        }
        tile.addView(label)

        tile.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.90f).scaleY(0.90f).setDuration(80L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(130L).start()
            }
            false
        }
        tile.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onClick()
        }
        return tile
    }

    private fun createIconView(ctx: Context, action: Action): View = object : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (action == Action.SCREEN_ASK) ACCENT else ICON_COLOR
            style = Paint.Style.STROKE
            strokeWidth = dp(ctx, 1.75f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val path = Path()
        private val rect = RectF()

        override fun onDraw(c: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val m = dp(ctx, 2.5f)
            when (action) {
                Action.SCREEN_ASK -> {
                    val l = dp(ctx, 5f)
                    c.drawLine(m, m + l, m, m, p); c.drawLine(m, m, m + l, m, p)
                    c.drawLine(w - m - l, m, w - m, m, p); c.drawLine(w - m, m, w - m, m + l, p)
                    c.drawLine(m, h - m - l, m, h - m, p); c.drawLine(m, h - m, m + l, h - m, p)
                    c.drawLine(w - m - l, h - m, w - m, h - m, p); c.drawLine(w - m, h - m, w - m, h - m - l, p)
                    c.drawCircle(w / 2f, h / 2f, dp(ctx, 2.3f), p)
                }
                Action.CAMERA_ASK -> {
                    rect.set(m, h * 0.30f, w - m, h - m)
                    c.drawRoundRect(rect, dp(ctx, 2.5f), dp(ctx, 2.5f), p)
                    path.reset()
                    path.moveTo(w * 0.33f, h * 0.30f)
                    path.lineTo(w * 0.40f, h * 0.16f)
                    path.lineTo(w * 0.60f, h * 0.16f)
                    path.lineTo(w * 0.67f, h * 0.30f)
                    c.drawPath(path, p)
                    c.drawCircle(w / 2f, h * 0.59f, dp(ctx, 3.2f), p)
                }
                Action.CLIPBOARD_ASK -> {
                    rect.set(w * 0.22f, h * 0.22f, w * 0.78f, h - m)
                    c.drawRoundRect(rect, dp(ctx, 2f), dp(ctx, 2f), p)
                    rect.set(w * 0.36f, m, w * 0.64f, h * 0.30f)
                    c.drawRoundRect(rect, dp(ctx, 1.5f), dp(ctx, 1.5f), p)
                    c.drawLine(w * 0.34f, h * 0.52f, w * 0.66f, h * 0.52f, p)
                    c.drawLine(w * 0.34f, h * 0.68f, w * 0.58f, h * 0.68f, p)
                }
                Action.QUICK_CHAT -> {
                    rect.set(m, m + dp(ctx, 1f), w - m, h * 0.74f)
                    c.drawRoundRect(rect, dp(ctx, 4f), dp(ctx, 4f), p)
                    path.reset()
                    path.moveTo(w * 0.30f, h * 0.74f)
                    path.lineTo(w * 0.26f, h - m)
                    path.lineTo(w * 0.50f, h * 0.74f)
                    c.drawPath(path, p)
                }
                Action.NEW_CHAT -> {
                    rect.set(m, m, w - m, h - m)
                    c.drawRoundRect(rect, dp(ctx, 3.5f), dp(ctx, 3.5f), p)
                    c.drawLine(w / 2f, h * 0.30f, w / 2f, h * 0.70f, p)
                    c.drawLine(w * 0.30f, h / 2f, w * 0.70f, h / 2f, p)
                }
                Action.OPEN_MAIN -> {
                    rect.set(m, m, w - m, h - m)
                    c.drawRoundRect(rect, dp(ctx, 3f), dp(ctx, 3f), p)
                    c.drawLine(w * 0.34f, h * 0.66f, w * 0.66f, h * 0.34f, p)
                    c.drawLine(w * 0.48f, h * 0.34f, w * 0.66f, h * 0.34f, p)
                    c.drawLine(w * 0.66f, h * 0.34f, w * 0.66f, h * 0.52f, p)
                }
            }
        }
    }
}
