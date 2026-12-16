package com.example.wowagoodsproject.screen.character

import com.example.wowagoodsproject.component.AppAlertDialog

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr

/** ⇄ 모양 버튼(위는 왼쪽, 아래는 오른쪽 화살표). 다른 아이콘처럼 강조색 한 가지로 채운다(테두리 = 안쪽). */
@Composable
internal fun SwapArrowsButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    fill: Color = MaterialTheme.colorScheme.primary,
    stroke: Color = fill
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val u = this.size.width / 24f
            fun p(x: Float, y: Float) = Offset(x * u, y * u)
            // 화살표 하나 = 몸통 + 머리(꺾인 선). 굵은 선(테두리 색) 위에 가는 선(채움 색)을 겹쳐 속이 빈 화살표로 그린다.
            val arrows = listOf(
                Path().apply {
                    moveTo(p(20f, 7f).x, p(20f, 7f).y); lineTo(p(4f, 7f).x, p(4f, 7f).y)
                    moveTo(p(8.5f, 2.5f).x, p(8.5f, 2.5f).y); lineTo(p(4f, 7f).x, p(4f, 7f).y); lineTo(p(8.5f, 11.5f).x, p(8.5f, 11.5f).y)
                },
                Path().apply {
                    moveTo(p(4f, 17f).x, p(4f, 17f).y); lineTo(p(20f, 17f).x, p(20f, 17f).y)
                    moveTo(p(15.5f, 12.5f).x, p(15.5f, 12.5f).y); lineTo(p(20f, 17f).x, p(20f, 17f).y); lineTo(p(15.5f, 21.5f).x, p(15.5f, 21.5f).y)
                }
            )
            val outer = Stroke(width = (if (fill == stroke) 2.4f else 3.6f) * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val inner = Stroke(width = 1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            arrows.forEach { drawPath(it, stroke, style = outer) }
            arrows.forEach { drawPath(it, fill, style = inner) }
        }
    }
}

/** 순서 창 한 줄에 놓는 캐릭터 수 */
private const val ORDER_COLUMNS = 4

/**
 * 선호 캐릭터 순서 바꾸기 창: 캐릭터를 그리드로 놓고 1번부터 순서대로 선으로 잇는다.
 * 줄마다 방향을 바꿔(지그재그) 선이 끊기지 않고 이어진다. 캐릭터를 길게 눌러 끌면 놓는 자리로 옮겨지고,
 * 저장하면 [onSave] 에 새 순서(이름)를 넘긴다.
 */
@Composable
internal fun FavoriteOrderDialog(
    favorites: List<CharaEntity>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val order = remember { mutableStateListOf<CharaEntity>().apply { addAll(favorites) } }
    var dragName by remember { mutableStateOf<String?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var grab by remember { mutableStateOf(Offset.Zero) }
    val haptic = LocalHapticFeedback.current
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.chara_reorder_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState(), enabled = dragName == null)) {
                Text(
                    text = tr(R.string.chara_reorder_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cols = ORDER_COLUMNS
                    val cellW = maxWidth / cols
                    val avatar = (cellW - 16.dp).coerceAtMost(56.dp)
                    val cellH = avatar + 30.dp
                    val rows = (order.size + cols - 1) / cols
                    val density = LocalDensity.current
                    val cw = with(density) { cellW.toPx() }
                    val ch = with(density) { cellH.toPx() }
                    val avatarCenterY = with(density) { (4.dp + avatar / 2).toPx() }
                    // 순서 i 의 칸 왼쪽 위. 홀수 줄은 오른쪽에서 왼쪽으로(지그재그)
                    fun slot(i: Int): Offset {
                        val r = i / cols
                        val c = if (r % 2 == 0) i % cols else cols - 1 - i % cols
                        return Offset(c * cw, r * ch)
                    }
                    // 손가락 위치 → 순서
                    fun slotAt(p: Offset): Int {
                        val r = (p.y / ch).toInt().coerceIn(0, (rows - 1).coerceAtLeast(0))
                        val c = (p.x / cw).toInt().coerceIn(0, cols - 1)
                        val inRow = if (r % 2 == 0) c else cols - 1 - c
                        return (r * cols + inRow).coerceIn(0, order.lastIndex)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(cellH * rows)) {
                        // 1 → 2 → 3 … 사진 가운데를 잇는 선
                        Canvas(modifier = Modifier.matchParentSize()) {
                            if (order.size >= 2) {
                                val path = Path()
                                val inset = 3.dp.toPx()
                                for (i in order.indices) {
                                    val p = slot(i) + Offset(cw / 2, avatarCenterY)
                                    if (i == 0) { path.moveTo(p.x, p.y); continue }
                                    // 줄이 바뀌면 이름을 가로지르지 않게 칸 바깥 가장자리를 따라 내려간다
                                    if (i % cols == 0) {
                                        val prev = slot(i - 1)
                                        val edgeX = if (prev.x > 0f) prev.x + cw - inset else inset
                                        path.lineTo(edgeX, prev.y + avatarCenterY)
                                        path.lineTo(edgeX, p.y)
                                    }
                                    path.lineTo(p.x, p.y)
                                }
                                drawPath(path, lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                        order.forEachIndexed { index, chara ->
                            key(chara.charaNm) {
                                val dragging = dragName == chara.charaNm
                                val animated by animateOffsetAsState(slot(index), label = "slot")
                                val pos = if (dragging) dragPos - grab else animated
                                Column(
                                    modifier = Modifier
                                        .offset { IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) }
                                        .width(cellW)
                                        .height(cellH)
                                        .zIndex(if (dragging) 1f else 0f)
                                        .graphicsLayer { if (dragging) { scaleX = 1.12f; scaleY = 1.12f } }
                                        .pointerInput(chara.charaNm) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { local ->
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    dragName = chara.charaNm
                                                    grab = local
                                                    dragPos = slot(order.indexOf(chara)) + local
                                                },
                                                onDrag = { change, delta ->
                                                    change.consume()
                                                    dragPos += delta
                                                    val from = order.indexOf(chara)
                                                    val to = slotAt(dragPos)
                                                    if (from >= 0 && to != from) order.add(to, order.removeAt(from))
                                                },
                                                onDragEnd = { dragName = null },
                                                onDragCancel = { dragName = null }
                                            )
                                        }
                                        .padding(top = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(modifier = Modifier.size(avatar)) {
                                        Image(
                                            painter = rememberAsyncImagePainter(model = chara.charaUrl.ifEmpty { null }),
                                            contentDescription = DataTr.chara(chara.charaNm),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .border(
                                                    if (dragging) 3.dp else 2.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    CircleShape
                                                ),
                                            contentScale = ContentScale.Crop
                                        )
                                        // 순서 번호
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(20.dp)
                                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = DataTr.chara(chara.charaNm),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val names = order.map { it.charaNm }
                if (names != favorites.map { it.charaNm }) onSave(names)
                onDismiss()
            }) { Text(tr(R.string.common_save), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(R.string.common_cancel)) } }
    )
}
