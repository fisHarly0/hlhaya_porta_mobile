package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PhotoCapture
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.portaHorizontalScrollGuard
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum

/**
 * Horizontal multi-image attachment strip inside FloatingComposer:
 * - Shows 1..MAX_PHOTOS thumbnails with per-item remove button and tap-to-zoom preview.
 * - Includes an inline `+` append tile while slots remain, guarded against outer drawer misfires.
 */
@Composable
internal fun ComposerPhotoStrip(
    previews: List<ImageBitmap>,
    photoCount: Int,
    maxPhotos: Int = PhotoCapture.MAX_PHOTOS,
    onPreviewAt: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onAddMore: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val scrollState = rememberScrollState()
    val count = maxOf(previews.size, photoCount).coerceAtMost(maxPhotos)
    if (count <= 0) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .portaHorizontalScrollGuard(scrollState)
            .horizontalScroll(scrollState)
            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (idx in 0 until count) {
            val bmp = previews.getOrNull(idx)
            Box(modifier = Modifier.size(62.dp)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(56.dp)
                        .clip(shapes.s)
                        .background(colors.surfaceContainer)
                        .border(1.dp, colors.outline, shapes.s)
                        .clickable(role = Role.Button) {
                            PortaHaptics.tick(view)
                            onPreviewAt(idx)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "已选图片 ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.Image, "已选图片 ${idx + 1}", tint = colors.primary, modifier = Modifier.size(22.dp))
                    }
                    if (count > 1) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(3.dp)
                                .clip(shapes.xs)
                                .background(colors.bg.copy(alpha = 0.78f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = "${idx + 1}",
                                color = colors.text,
                                style = PortaType.labelSmall.tnum(),
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(colors.text)
                        .clickable(role = Role.Button) {
                            PortaHaptics.tick(view)
                            onRemoveAt(idx)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "移除第 ${idx + 1} 张图片",
                        tint = colors.bg,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        if (count < maxPhotos) {
            Box(modifier = Modifier.size(62.dp)) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(56.dp)
                        .clip(shapes.s)
                        .background(colors.surfaceContainer)
                        .border(1.dp, colors.outline, shapes.s)
                        .semantics { contentDescription = "继续添加图片（已选 $count/$maxPhotos 张）" }
                        .clickable(role = Role.Button) {
                            PortaHaptics.tick(view)
                            onAddMore()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "$count/$maxPhotos",
                        color = colors.textTertiary,
                        style = PortaType.labelSmall.tnum(),
                    )
                }
            }
        }
    }
}

internal data class PhotoGridSpec(val columns: Int, val visibleCount: Int, val overflowCount: Int)

internal fun resolvePhotoGridSpec(totalPhotos: Int, maxVisible: Int = 9): PhotoGridSpec {
    val safeTotal = totalPhotos.coerceAtLeast(0).coerceAtMost(PhotoCapture.MAX_PHOTOS)
    if (safeTotal <= 1) return PhotoGridSpec(columns = 1, visibleCount = safeTotal, overflowCount = 0)
    if (safeTotal == 2 || safeTotal == 4) return PhotoGridSpec(columns = 2, visibleCount = safeTotal, overflowCount = 0)
    val shown = safeTotal.coerceAtMost(maxVisible.coerceAtLeast(1))
    return PhotoGridSpec(columns = 3, visibleCount = shown, overflowCount = (safeTotal - shown).coerceAtLeast(0))
}

/**
 * Adaptive 1..20 photo grid rendered above user message bubbles (collapses >9 photos into 3x3 + "+N" badge).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MessagePhotoGrid(
    photos: List<ImageBitmap>,
    interactive: Boolean = true,
    onZoomAt: (Int) -> Unit = {},
    onLongPress: (() -> Unit)? = null,
) {
    if (photos.isEmpty()) return
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val capped = photos.take(PhotoCapture.MAX_PHOTOS)
    val spec = resolvePhotoGridSpec(capped.size)

    if (spec.visibleCount == 1) {
        val single = capped[0]
        val clickMod = if (interactive) {
            Modifier.combinedClickable(onClick = { onZoomAt(0) }, onLongClick = onLongPress)
        } else Modifier
        Image(
            bitmap = single,
            contentDescription = if (interactive) "已发送图片" else "正在发送的图片",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 220.dp)
                .heightIn(min = 96.dp, max = 220.dp)
                .clip(shapes.s)
                .border(1.dp, colors.outline, shapes.s)
                .then(clickMod),
        )
        return
    }

    val tileSize: Dp = if (spec.columns == 2) 110.dp else 74.dp
    val rows = capped.take(spec.visibleCount).chunked(spec.columns)
    var globalIdx = 0

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowItems.forEach { bmp ->
                    val idx = globalIdx++
                    val showOverflow = spec.overflowCount > 0 && idx == spec.visibleCount - 1
                    val clickMod = if (interactive) {
                        Modifier.combinedClickable(onClick = { onZoomAt(idx) }, onLongClick = onLongPress)
                    } else Modifier
                    Box(
                        modifier = Modifier
                            .size(tileSize)
                            .clip(shapes.s)
                            .border(1.dp, colors.outline, shapes.s)
                            .then(clickMod),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = bmp,
                            contentDescription = if (interactive) {
                                if (showOverflow) "已发送图片 ${idx + 1}，还有 ${spec.overflowCount} 张" else "已发送图片 ${idx + 1}"
                            } else "正在发送的图片 ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (showOverflow) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.56f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "+${spec.overflowCount}",
                                    color = Color.White,
                                    style = PortaType.titleMedium.tnum(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Multi-photo zoom & browse dialog supporting swipe navigation, arrow buttons, thumbnail rail,
 * and optional removal when inspecting unsent attachments in FloatingComposer.
 */
@Composable
internal fun MultiPhotoPreviewDialog(
    bitmaps: List<ImageBitmap>,
    initialIndex: Int = 0,
    onRemoveAt: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    if (bitmaps.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val density = LocalDensity.current
    var currentIndex by remember(initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, bitmaps.lastIndex))
    }
    val safeIndex = currentIndex.coerceIn(0, bitmaps.lastIndex)
    LaunchedEffect(bitmaps.size) {
        if (currentIndex > bitmaps.lastIndex) currentIndex = bitmaps.lastIndex.coerceAtLeast(0)
    }
    val swipeThresholdPx = with(density) { 42.dp.toPx() }
    val currentBmp = bitmaps[safeIndex]

    StudioDialog(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (bitmaps.size > 1) "图片预览（${safeIndex + 1}/${bitmaps.size}）" else "图片预览",
                color = colors.text,
                style = PortaType.titleMedium.tnum(),
            )
            if (bitmaps.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.ChevronLeft,
                        contentDescription = "上一张",
                        tint = if (safeIndex > 0) colors.text else colors.textTertiary.copy(alpha = 0.4f),
                        modifier = Modifier
                            .size(26.dp)
                            .clip(shapes.xs)
                            .clickable(enabled = safeIndex > 0) {
                                PortaHaptics.tick(view)
                                currentIndex = (safeIndex - 1).coerceAtLeast(0)
                            },
                    )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "下一张",
                        tint = if (safeIndex < bitmaps.lastIndex) colors.text else colors.textTertiary.copy(alpha = 0.4f),
                        modifier = Modifier
                            .size(26.dp)
                            .clip(shapes.xs)
                            .clickable(enabled = safeIndex < bitmaps.lastIndex) {
                                PortaHaptics.tick(view)
                                currentIndex = (safeIndex + 1).coerceAtMost(bitmaps.lastIndex)
                            },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 380.dp)
                .clip(shapes.m)
                .background(colors.surfaceContainer)
                .pointerInput(bitmaps.size, safeIndex) {
                    if (bitmaps.size <= 1) return@pointerInput
                    var dragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragX += dragAmount
                        },
                        onDragEnd = {
                            if (dragX <= -swipeThresholdPx && safeIndex < bitmaps.lastIndex) {
                                PortaHaptics.tick(view)
                                currentIndex = safeIndex + 1
                            } else if (dragX >= swipeThresholdPx && safeIndex > 0) {
                                PortaHaptics.tick(view)
                                currentIndex = safeIndex - 1
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = currentBmp,
                contentDescription = "图片大图预览 ${safeIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
            )
        }

        if (bitmaps.size > 1) {
            val thumbScroll = rememberScrollState()
            val thumbStepPx = with(density) { 48.dp.toPx() }
            LaunchedEffect(safeIndex, thumbScroll.maxValue) {
                val targetPx = ((safeIndex - 2).coerceAtLeast(0) * thumbStepPx).toInt()
                thumbScroll.animateScrollTo(targetPx.coerceIn(0, thumbScroll.maxValue))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .portaHorizontalScrollGuard(thumbScroll)
                    .horizontalScroll(thumbScroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                bitmaps.forEachIndexed { idx, thumb ->
                    val selected = idx == safeIndex
                    Image(
                        bitmap = thumb,
                        contentDescription = "切换到第 ${idx + 1} 张",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(shapes.xs)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) colors.primary else colors.outline,
                                shape = shapes.xs,
                            )
                            .clickable {
                                PortaHaptics.tick(view)
                                currentIndex = idx
                            },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (onRemoveAt != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("移除此图", primary = false, outlined = true, modifier = Modifier.weight(1f)) {
                    val removingLast = bitmaps.size <= 1
                    onRemoveAt(safeIndex)
                    if (removingLast) onDismiss()
                    else currentIndex = safeIndex.coerceAtMost((bitmaps.size - 2).coerceAtLeast(0))
                }
                StudioPillButton("完成", primary = true, modifier = Modifier.weight(1f), onClick = onDismiss)
            }
        } else {
            PortaButton("关闭", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
