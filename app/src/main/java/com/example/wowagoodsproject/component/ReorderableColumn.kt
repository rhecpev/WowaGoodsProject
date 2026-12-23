package com.example.wowagoodsproject.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.tr

/**
 * 끌어서 순서를 바꾸는 세로 줄(홈 화면 순서·굿즈 상세 순서를 실제 화면에서 바꿀 때).
 * [editing] 이면 칸마다 테두리와 오른쪽 위 손잡이가 생기고, 손잡이를 끌거나 칸을 길게 눌러 끌면 칸이 떠서 따라오며
 * 이웃 칸의 절반을 넘기면 자리가 바뀐다([onMove]). [editing] 이 아니면 평소처럼 그냥 쌓는다.
 * [onDraggingChange] 로 끄는 중인지 알려 준다(감싼 화면이 그동안 스크롤을 멈추게).
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    key: (T) -> String,
    editing: Boolean,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** 칸 이름(손잡이 설명) */
    label: (T) -> String = { "" },
    spacing: Dp = 0.dp,
    onDraggingChange: (Boolean) -> Unit = {},
    /** 손잡이 크기 배율: 줄여 그린 화면(굿즈 상세 순서)에서도 손잡이는 원래 크기로 잡히게 */
    handleScale: Float = 1f,
    itemContent: @Composable (T) -> Unit
) {
    val spacingPx = with(androidx.compose.ui.platform.LocalDensity.current) { spacing.roundToPx() }
    val state = remember { ReorderState() }
    state.keys = items.map(key)
    state.onMove = onMove
    state.onDraggingChange = onDraggingChange
    state.spacingPx = spacingPx

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.forEach { item ->
            val k = key(item)
            key(k) {
                if (!editing) itemContent(item) else {
                val lifted = state.dragging == k
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 칸 높이 + 사이 간격만큼 움직이면 한 칸 옮긴 것
                        .onSizeChanged { state.heights[k] = it.height + state.spacingPx }
                        .zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationY = if (lifted) state.offset else 0f }
                        .then(if (lifted) Modifier.shadow(10.dp, ItemShape) else Modifier)
                        .background(MaterialTheme.colorScheme.background, ItemShape)
                        .border(
                            if (lifted) 2.dp else 1.dp,
                            if (lifted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ItemShape
                        )
                        .pointerInput(k) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { state.start(k) },
                                onDrag = { change, amount -> change.consume(); state.dragBy(k, amount.y) },
                                onDragEnd = { state.end() },
                                onDragCancel = { state.end() }
                            )
                        }
                ) {
                    itemContent(item)
                    // 칸 안을 눌러도 아무 일이 없게 덮는다(순서만 바꾸는 중)
                    Box(modifier = Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                    Icon(
                        imageVector = Icons.Default.DragHandle,
                        contentDescription = tr(R.string.order_drag_handle, label(item)),
                        tint = if (lifted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp * handleScale)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp * handleScale))
                            .padding(4.dp * handleScale)
                            .size(24.dp * handleScale)
                            .pointerInput(k) {
                                detectDragGestures(
                                    onDragStart = { state.start(k) },
                                    onDrag = { change, amount -> change.consume(); state.dragBy(k, amount.y) },
                                    onDragEnd = { state.end() },
                                    onDragCancel = { state.end() }
                                )
                            }
                    )
                }
                }
            }
        }
    }
}

/** 끄는 칸 · 떠 있는 거리 · 칸 높이(사이 간격 포함). 이웃 칸의 절반을 넘기면 자리를 바꾸고 바뀐 만큼 거리를 되돌린다 */
private class ReorderState {
    var dragging by mutableStateOf<String?>(null)
    var offset by mutableFloatStateOf(0f)
    val heights = mutableStateMapOf<String, Int>()
    var keys: List<String> = emptyList()
    var onMove: (Int, Int) -> Unit = { _, _ -> }
    var onDraggingChange: (Boolean) -> Unit = {}
    var spacingPx = 0

    fun start(k: String) { dragging = k; offset = 0f; onDraggingChange(true) }
    fun end() { dragging = null; offset = 0f; onDraggingChange(false) }
    fun dragBy(k: String, dy: Float) {
        offset += dy
        val idx = keys.indexOf(k)
        if (idx < 0) return
        if (offset > 0 && idx < keys.lastIndex) {
            val h = heights[keys[idx + 1]] ?: return
            if (offset > h / 2f) { onMove(idx, idx + 1); offset -= h }
        } else if (offset < 0 && idx > 0) {
            val h = heights[keys[idx - 1]] ?: return
            if (-offset > h / 2f) { onMove(idx, idx - 1); offset += h }
        }
    }
}

/** 순서를 바꾸는 동안 화면 맨 위에 두는 줄: 안내 · 기본값 · 취소 · 저장 */
@Composable
fun ReorderBar(
    onReset: (() -> Unit)?,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = tr(R.string.order_edit_hint)
) {
    // 첫 설정 단계에서는 '이전 · 다음'
    val inSetup = com.example.wowagoodsproject.LocalInSetup.current
    // 하단 메뉴 자리에 두는 줄: 메뉴와 같은 옅은 바탕 + 위 얇은 선. 안내는 흐린 글자, 버튼은 강조색.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            if (onReset != null) TextButton(onClick = onReset, colors = colors) { ButtonLabel(tr(R.string.common_reset_default)) }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onCancel, colors = colors) { ButtonLabel(tr(if (inSetup) R.string.common_prev else R.string.common_cancel)) }
            Spacer(modifier = Modifier.width(4.dp))
            TextButton(onClick = onSave, colors = colors) { ButtonLabel(tr(if (inSetup) R.string.common_next else R.string.common_save), fontWeight = FontWeight.Bold) }
        }
        }
    }
}
