package com.hlhaya.porta.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaApplication
import com.hlhaya.porta.ui.MainActivity
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.AppearancePrefs
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaTheme
import com.hlhaya.porta.ui.theme.PortaType
import java.io.File
import kotlin.math.hypot

/**
 * Full-screen interactive problem cropper launched after camera capture or Plan B MediaProjection screenshot.
 */
class CropRegionActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_PATH = "porta_crop_path"
        private const val EXTRA_OPEN_FLOATING = "porta_crop_floating"

        fun intent(ctx: Context, filePath: String, openFloating: Boolean): Intent =
            Intent(ctx, CropRegionActivity::class.java).apply {
                putExtra(EXTRA_PATH, filePath)
                putExtra(EXTRA_OPEN_FLOATING, openFloating)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
    }

    private var sourcePath: String = ""
    private var openFloating: Boolean = true
    private var loadedBitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sourcePath = intent.getStringExtra(EXTRA_PATH).orEmpty()
        openFloating = intent.getBooleanExtra(EXTRA_OPEN_FLOATING, true)
        val bmp = decodeRotated(sourcePath)
        loadedBitmap = bmp
        if (bmp == null) {
            cleanupSource()
            PortaApplication.controller(this).toast("无法读取截图或照片。")
            if (openFloating) FloatingOverlayService.restoreBall(this)
            finish()
            return
        }
        val defaultPrompt = OverlayPrefs.solvePrompt(this)
        val hasSavedRect = OverlayPrefs.hasSavedCropRect(this)
        val initialRect = OverlayPrefs.lastCropRect(this)
        val initialPreset = OverlayPrefs.lastCropPresetIndex(this, 5)
        setContent {
            PortaTheme(prefs = AppearancePrefs(theme = 2)) {
                CropRegionScreen(
                    bitmap = bmp,
                    defaultSolvePrompt = defaultPrompt,
                    hasSavedRect = hasSavedRect,
                    initialRect = initialRect,
                    initialPreset = initialPreset,
                    openFloating = openFloating,
                    onCancel = {
                        cleanupSource()
                        if (openFloating) FloatingOverlayService.restoreBall(this)
                        finish()
                    },
                    onSubmit = { normRect, prompt, presetIndex, toFloating, persistRect ->
                        submitCropped(bmp, normRect, prompt, presetIndex, toFloating, persistRect)
                    },
                )
            }
        }
    }

    private fun submitCropped(
        bmp: Bitmap,
        normRect: FloatArray,
        prompt: String,
        presetIndex: Int,
        toFloating: Boolean,
        persistRect: Boolean,
    ) {
        OverlayPrefs.setLastCropPresetIndex(this, presetIndex)
        if (persistRect && !OverlayMath.isFullScreenRect(normRect)) {
            OverlayPrefs.saveCropRect(this, normRect)
        }
        val px = OverlayMath.computeCropPixels(normRect, bmp.width, bmp.height)
        val cropped = runCatching { Bitmap.createBitmap(bmp, px[0], px[1], px[2], px[3]) }.getOrDefault(bmp)
        if (cropped === loadedBitmap) {
            loadedBitmap = null
        }
        cleanupSource()
        val ctrl = PortaApplication.controller(this)
        ctrl.attachBitmap(cropped, prompt, true)
        if (toFloating && OverlayPrefs.canDrawOverlays(this)) {
            FloatingOverlayService.showAnswer(this)
        } else {
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
        }
        finish()
    }

    private fun cleanupSource() {
        if (sourcePath.isNotEmpty()) runCatching { File(sourcePath).delete() }
        sourcePath = ""
    }

    override fun onDestroy() {
        cleanupSource()
        loadedBitmap?.let { if (!it.isRecycled) it.recycle() }
        loadedBitmap = null
        super.onDestroy()
    }

    private fun decodeRotated(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > 2048) sample *= 2
        val raw = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val ori = runCatching {
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val m = Matrix()
        when (ori) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.setRotate(270f)
            else -> return raw
        }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        if (rotated != raw) raw.recycle()
        return rotated
    }
}

private enum class CropDragMode { NONE, TL, TR, BL, BR, MOVE }

@Composable
private fun CropRegionScreen(
    bitmap: Bitmap,
    defaultSolvePrompt: String,
    hasSavedRect: Boolean,
    initialRect: FloatArray,
    initialPreset: Int,
    openFloating: Boolean,
    onCancel: () -> Unit,
    onSubmit: (FloatArray, String, Int, Boolean, Boolean) -> Unit,
) {
    val colors = LocalPortaColors.current
    val img = remember(bitmap) { bitmap.asImageBitmap() }
    var rect by remember { mutableStateOf(initialRect.copyOf()) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var selectedPreset by remember { mutableIntStateOf(initialPreset) }
    val presets = remember(defaultSolvePrompt) {
        listOf(
            "速答" to OverlayPrefs.QUICK_ANSWER_PROMPT,
            "解题步骤" to defaultSolvePrompt,
            "翻译中文" to "请准确识别并翻译图中文字为流畅的简体中文。",
            "提取文字" to "请按原有排版准确提取图中的全部文字与公式。",
            "仅发图" to "",
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0D))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StudioTextButton("取消", onClick = onCancel)
            Text("框选题目", color = Color.White, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            StudioTextButton("整屏直发") {
                onSubmit(floatArrayOf(0f, 0f, 1f, 1f), presets[selectedPreset].second, selectedPreset, openFloating, false)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .onSizeChanged { boxSize = it }
                .pointerInput(boxSize) {
                    var mode = CropDragMode.NONE
                    detectDragGestures(
                        onDragStart = { pos ->
                            if (boxSize.width <= 0 || boxSize.height <= 0) return@detectDragGestures
                            val w = boxSize.width.toFloat()
                            val h = boxSize.height.toFloat()
                            val lx = rect[0] * w; val ty = rect[1] * h; val rx = rect[2] * w; val by = rect[3] * h
                            val hitR = 44.dp.toPx()
                            mode = when {
                                hypot(pos.x - lx, pos.y - ty) <= hitR -> CropDragMode.TL
                                hypot(pos.x - rx, pos.y - ty) <= hitR -> CropDragMode.TR
                                hypot(pos.x - lx, pos.y - by) <= hitR -> CropDragMode.BL
                                hypot(pos.x - rx, pos.y - by) <= hitR -> CropDragMode.BR
                                pos.x in lx..rx && pos.y in ty..by -> CropDragMode.MOVE
                                else -> CropDragMode.NONE
                            }
                        },
                        onDragEnd = { mode = CropDragMode.NONE },
                        onDragCancel = { mode = CropDragMode.NONE },
                        onDrag = { change, drag ->
                            if (mode == CropDragMode.NONE || boxSize.width <= 0 || boxSize.height <= 0) return@detectDragGestures
                            change.consume()
                            val dx = drag.x / boxSize.width.toFloat()
                            val dy = drag.y / boxSize.height.toFloat()
                            val r = rect.copyOf()
                            when (mode) {
                                CropDragMode.TL -> { r[0] += dx; r[1] += dy }
                                CropDragMode.TR -> { r[2] += dx; r[1] += dy }
                                CropDragMode.BL -> { r[0] += dx; r[3] += dy }
                                CropDragMode.BR -> { r[2] += dx; r[3] += dy }
                                CropDragMode.MOVE -> {
                                    val wSpan = r[2] - r[0]; val hSpan = r[3] - r[1]
                                    val nl = (r[0] + dx).coerceIn(0f, 1f - wSpan)
                                    val nt = (r[1] + dy).coerceIn(0f, 1f - hSpan)
                                    r[0] = nl; r[1] = nt; r[2] = nl + wSpan; r[3] = nt + hSpan
                                }
                                CropDragMode.NONE -> Unit
                            }
                            rect = OverlayMath.clampCropRect(r[0], r[1], r[2], r[3])
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = img,
                contentDescription = "待框选图片",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lx = rect[0] * size.width; val ty = rect[1] * size.height
                val rx = rect[2] * size.width; val by = rect[3] * size.height
                val scrim = Color.Black.copy(alpha = 0.56f)
                drawRect(scrim, Offset.Zero, Size(size.width, ty))
                drawRect(scrim, Offset(0f, by), Size(size.width, size.height - by))
                drawRect(scrim, Offset(0f, ty), Size(lx, by - ty))
                drawRect(scrim, Offset(rx, ty), Size(size.width - rx, by - ty))
                drawRect(colors.accent, Offset(lx, ty), Size(rx - lx, by - ty), style = Stroke(width = 2.dp.toPx()))
                val handle = 9.dp.toPx()
                for (pt in listOf(Offset(lx, ty), Offset(rx, ty), Offset(lx, by), Offset(rx, by))) {
                    drawCircle(colors.accent, radius = handle, center = pt)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEachIndexed { idx, (label, _) ->
                    val active = idx == selectedPreset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) colors.accentSoft else colors.panel)
                            .border(1.dp, if (active) colors.accent else colors.hairline, RoundedCornerShape(10.dp))
                            .clickable { selectedPreset = idx }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(label, color = if (active) colors.accent else colors.text, style = PortaType.caption, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasSavedRect) {
                    CropShortcutChip("沿用上次框") { rect = initialRect.copyOf() }
                }
                CropShortcutChip("全图") { rect = floatArrayOf(0f, 0f, 1f, 1f) }
                CropShortcutChip("居中框") { rect = OverlayPrefs.DEFAULT_CROP_RECT.copyOf() }
                if (hasSavedRect) {
                    Text("已记忆上次选区", color = colors.subText, style = PortaType.micro)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("发到主对话", primary = false, modifier = Modifier.weight(1f)) {
                    onSubmit(rect, presets[selectedPreset].second, selectedPreset, false, true)
                }
                StudioPillButton("悬浮解答", primary = true, modifier = Modifier.weight(1.3f)) {
                    onSubmit(rect, presets[selectedPreset].second, selectedPreset, true, true)
                }
            }
        }
    }
}

@Composable
private fun CropShortcutChip(label: String, onClick: () -> Unit) {
    val colors = LocalPortaColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.panelHi)
            .border(1.dp, colors.hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(label, color = colors.subText, style = PortaType.micro, fontWeight = FontWeight.Medium)
    }
}
