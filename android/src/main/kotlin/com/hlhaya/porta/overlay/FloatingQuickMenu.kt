package com.hlhaya.porta.overlay

import android.animation.ValueAnimator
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
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Apple / iOS AssistiveTouch-inspired circular radial ring floating shortcut menu
 * paired with an edge-docking translucent orb that dims when idle and wakes on touch.
 */
internal object FloatingQuickMenu {
    const val MENU_WIDTH_DP = 256
    const val MENU_HEIGHT_DP = 288
    const val RING_CENTER_X_DP = 128
    const val RING_CENTER_Y_DP = 126
    private const val DISC_RADIUS_DP = 122f
    private const val ORBIT_RADIUS_DP = 80f
    private const val SATELLITE_SIZE_DP = 60f
    private const val HUB_SIZE_DP = 52f

    val PANEL_BG: Int = Color.parseColor("#EB181A1F")
    val TILE_BG: Int = Color.parseColor("#D9262930")
    val HERO_TILE_BG: Int = Color.parseColor("#DF1C2B27")
    val HAIRLINE: Int = Color.parseColor("#2BFFFFFF")
    val TEXT_PRIMARY: Int = Color.parseColor("#FFF5F5F7")
    val TEXT_SUB: Int = Color.parseColor("#FFA0A0A8")
    val ICON_COLOR: Int = Color.parseColor("#FFE6E6EA")
    val ACCENT: Int = Color.parseColor("#FF10B981")

    enum class Action(val label: String) {
        SCREEN_ASK("识屏问答"),
        CAMERA_ASK("拍照识图"),
        CLIPBOARD_ASK("剪贴板"),
        OPEN_MAIN("主界面"),
        NEW_CHAT("新建对话"),
        QUICK_CHAT("悬浮快问"),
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
     * Circular 360-degree radial ring menu around a central collapse core:
     * - 6 orbital circular buttons evenly spaced every 60 degrees around the center hub
     * - Tap center hub (or outside disc) to collapse back to the floating orb
     * - Subtle detached micro-capsule below the ring (or long-press center hub) to turn off the floating ball
     */
    @SuppressLint("ClickableViewAccessibility")
    fun createQuickMenuView(
        ctx: Context,
        onAction: (Action) -> Unit,
        onCollapse: () -> Unit,
        onCloseService: () -> Unit,
    ): View {
        val totalW = dpInt(ctx, MENU_WIDTH_DP.toFloat())
        val totalH = dpInt(ctx, MENU_HEIGHT_DP.toFloat())
        val cx = dp(ctx, RING_CENTER_X_DP.toFloat())
        val cy = dp(ctx, RING_CENTER_Y_DP.toFloat())
        val discR = dp(ctx, DISC_RADIUS_DP)
        val orbitR = dp(ctx, ORBIT_RADIUS_DP)
        val animate = ValueAnimator.areAnimatorsEnabled()

        val root = FrameLayout(ctx).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(totalW, totalH)
        }

        val discSize = (discR * 2f).roundToInt()
        val discView = object : View(ctx) {
            private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PANEL_BG }
            private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = dp(ctx, 1f)
                color = HAIRLINE
            }
            private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = dp(ctx, 0.9f)
                color = Color.parseColor("#14FFFFFF")
            }
            private val aura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#1610B981")
            }

            override fun onDraw(c: Canvas) {
                val r = minOf(width, height) / 2f - dp(ctx, 1f)
                val mx = width / 2f
                val my = height / 2f
                c.drawCircle(mx, my, r, fill)
                c.drawCircle(mx, my, orbitR, track)
                c.drawCircle(mx, my, dp(ctx, 31f), aura)
                c.drawCircle(mx, my, r, rim)
            }
        }.apply {
            elevation = dp(ctx, 10f)
        }
        root.addView(
            discView,
            FrameLayout.LayoutParams(discSize, discSize).apply {
                leftMargin = (cx - discR).roundToInt()
                topMargin = (cy - discR).roundToInt()
            },
        )

        root.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                onCollapse()
                true
            } else if (ev.action == MotionEvent.ACTION_UP) {
                val dist = hypot((ev.x - cx).toDouble(), (ev.y - cy).toDouble())
                if (dist > discR) {
                    onCollapse()
                    true
                } else false
            } else true
        }

        // 6 radial action satellites evenly distributed around the ring
        val actions = Action.entries
        val satSize = dpInt(ctx, SATELLITE_SIZE_DP)
        val positions = OverlayMath.radialRingPositions(cx, cy, orbitR, actions.size, startAngleDeg = -90f)
        val satellites = ArrayList<Pair<View, Pair<Float, Float>>>(actions.size)
        actions.forEachIndexed { idx, action ->
            val (sx, sy) = positions[idx]
            val sat = createRadialSatellite(ctx, action) { onAction(action) }.apply {
                elevation = dp(ctx, 12f)
            }
            root.addView(
                sat,
                FrameLayout.LayoutParams(satSize, satSize).apply {
                    leftMargin = (sx - satSize / 2f).roundToInt()
                    topMargin = (sy - satSize / 2f).roundToInt()
                },
            )
            satellites.add(sat to ((cx - sx) to (cy - sy)))
        }

        // Center collapse hub (tap to collapse, long-press to turn off floating ball)
        val hubSize = dpInt(ctx, HUB_SIZE_DP)
        val hubView = createCenterHubView(ctx, onCollapse = onCollapse, onCloseService = onCloseService).apply {
            elevation = dp(ctx, 13f)
        }
        root.addView(
            hubView,
            FrameLayout.LayoutParams(hubSize, hubSize).apply {
                leftMargin = (cx - hubSize / 2f).roundToInt()
                topMargin = (cy - hubSize / 2f).roundToInt()
            },
        )

        // Subtle detached micro-capsule beneath the circular ring for 1-tap service shutdown
        val closePill = TextView(ctx).apply {
            text = "× 关闭悬浮球"
            setTextColor(TEXT_SUB)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DC181A1F"))
                cornerRadius = dp(ctx, 14f)
                setStroke(dpInt(ctx, 0.9f).coerceAtLeast(1), Color.parseColor("#24FFFFFF"))
            }
            elevation = dp(ctx, 10f)
            contentDescription = "关闭悬浮快捷球"
            setPadding(dpInt(ctx, 12f), 0, dpInt(ctx, 12f), 0)
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCloseService()
            }
        }
        val pillW = dpInt(ctx, 98f)
        val pillH = dpInt(ctx, 26f)
        root.addView(
            closePill,
            FrameLayout.LayoutParams(pillW, pillH).apply {
                leftMargin = (cx - pillW / 2f).roundToInt()
                topMargin = (cy + discR + dp(ctx, 8f)).roundToInt()
            },
        )

        if (animate) {
            discView.alpha = 0f
            discView.scaleX = 0.68f
            discView.scaleY = 0.68f
            discView.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(170L).setInterpolator(DecelerateInterpolator()).start()

            closePill.alpha = 0f
            closePill.animate().alpha(1f).setStartDelay(50L).setDuration(150L).start()

            val bloomInterp = OvershootInterpolator(0.82f)
            satellites.forEachIndexed { idx, (view, delta) ->
                view.translationX = delta.first * 0.72f
                view.translationY = delta.second * 0.72f
                view.scaleX = 0.38f
                view.scaleY = 0.38f
                view.alpha = 0f
                view.animate()
                    .translationX(0f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setStartDelay(idx * 10L)
                    .setDuration(200L)
                    .setInterpolator(bloomInterp)
                    .start()
            }
        }
        return root
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createCenterHubView(
        ctx: Context,
        onCollapse: () -> Unit,
        onCloseService: () -> Unit,
    ): View = object : View(ctx) {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F520242B") }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(ctx, 1.6f)
            color = Color.parseColor("#8C10B981")
        }
        private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(ctx, 1.8f)
            strokeCap = Paint.Cap.ROUND
            color = ICON_COLOR
        }

        override fun onDraw(c: Canvas) {
            val mx = width / 2f
            val my = height / 2f
            val r = minOf(width, height) / 2f - dp(ctx, 1.5f)
            c.drawCircle(mx, my, r, bg)
            c.drawCircle(mx, my, r, ring)
            val d = dp(ctx, 4.8f)
            c.drawLine(mx - d, my - d, mx + d, my + d, glyph)
            c.drawLine(mx + d, my - d, mx - d, my + d, glyph)
        }
    }.apply {
        contentDescription = "收起环形快捷菜单"
        setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.90f).scaleY(0.90f).setDuration(75L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
            }
            false
        }
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onCollapse()
        }
        setOnLongClickListener {
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onCloseService()
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createRadialSatellite(ctx: Context, action: Action, onClick: () -> Unit): LinearLayout {
        val isHero = action == Action.SCREEN_ASK
        val tile = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            contentDescription = action.label
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isHero) HERO_TILE_BG else TILE_BG)
                setStroke(
                    dpInt(ctx, 1f).coerceAtLeast(1),
                    if (isHero) Color.parseColor("#5910B981") else Color.parseColor("#24FFFFFF"),
                )
            }
            setPadding(dpInt(ctx, 3f), dpInt(ctx, 5f), dpInt(ctx, 3f), dpInt(ctx, 4f))
        }
        val icon = createIconView(ctx, action)
        tile.addView(icon, LinearLayout.LayoutParams(dpInt(ctx, 20f), dpInt(ctx, 20f)))
        val label = TextView(ctx).apply {
            text = action.label
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
            gravity = Gravity.CENTER
            setSingleLine(true)
            setPadding(0, dpInt(ctx, 2.5f), 0, 0)
        }
        tile.addView(label)

        tile.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(75L).start()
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
