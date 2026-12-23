package com.example.wowagoodsproject.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val WheelOptions = listOf(GoodsStatus.NOT_GOTTEN, GoodsStatus.PENDING, GoodsStatus.GOTTEN)
private val WheelRow = 36.dp
private const val WHEEL_HOLD_MS = 180L

/**
 * 보유 상태 휠. 평소에는 지금 상태 한 칸만 보이고, 꾹 누르거나 끌면 그 자리에서 세 칸으로 펼쳐진다.
 * 펼친 칸은 위아래로 넘쳐 겹쳐 그려지므로 다른 항목을 밀지 않는다(부모가 자르지 않아야 한다).
 * 놓으면 가운데 온 상태를 [onSelect] 로 알리고 접힌다. 짧게 누르면 펼친 채로 두어 칸을 눌러 고를 수 있다.
 */
@Composable
fun StatusWheel(
    status: GoodsStatus,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onSelect: (GoodsStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    ValueWheel(
        count = WheelOptions.size,
        index = WheelOptions.indexOf(status),
        label = { statusLabel(WheelOptions[it]) },
        color = { statusColor(WheelOptions[it]) },
        open = open,
        onOpenChange = onOpenChange,
        onSelect = { onSelect(WheelOptions[it]) },
        description = statusLabel(status),
        actions = WheelOptions.filter { it != status }.map { option ->
            CustomAccessibilityAction(statusLabel(option)) { onSelect(option); true }
        },
        modifier = modifier
    )
}

/** 휠의 틀. [StatusWheel] 과 굿즈 상세의 수량 휠이 함께 쓴다. 값은 0 부터 [count] 앞까지의 자리로 다룬다. */
@Composable
internal fun ValueWheel(
    count: Int,
    index: Int,
    label: @Composable (Int) -> String,
    color: @Composable (Int) -> androidx.compose.ui.graphics.Color,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onSelect: (Int) -> Unit,
    description: String,
    actions: List<CustomAccessibilityAction>,
    modifier: Modifier = Modifier,
    /** 튕겼을 때 얼마나 더 굴러갈지(초). 칸이 많은 휠은 크게 */
    flingSeconds: Float = 0.09f,
    /** 펼친 채 가운데(지금 값)를 눌렀을 때. null 이면 접기만 한다 */
    onTapCurrent: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val pos = remember { Animatable(index.toFloat()) }
    val isOpen by rememberUpdatedState(open)
    val setOpen by rememberUpdatedState(onOpenChange)
    val current by rememberUpdatedState(index)
    val last by rememberUpdatedState(count - 1)
    val tapCurrent by rememberUpdatedState(onTapCurrent)
    val select by rememberUpdatedState(onSelect)

    // 접혀 있을 때는 늘 실제 상태에 맞춘다(구매 정보 입력을 취소하면 원래 칸으로 돌아온다).
    LaunchedEffect(index, open) { if (!open) pos.animateTo(index.toFloat(), tween(160)) }

    val height by animateDpAsState(if (open) WheelRow * 3 else 44.dp, tween(160), label = "wheel")
    val center = pos.value.roundToInt().coerceIn(0, count - 1)
    val centerColor = color(center)

    Box(modifier = modifier.height(48.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .requiredHeight(height)
                .shadow(if (open) 8.dp else 0.dp, ItemShape)
                .clip(ItemShape)
                .background(MaterialTheme.colorScheme.surface)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (open) 0f else 0.5f))
                .clearAndSetSemantics {
                    contentDescription = description
                    customActions = actions
                }
                .pointerInput(Unit) {
                    val row = WheelRow.toPx()
                    val slop = 6.dp.toPx()
                    fun settle(target: Int) {
                        val to = target.coerceIn(0, last)
                        scope.launch {
                            pos.animateTo(to.toFloat(), tween((140 + abs(to - pos.value) * 20).roundToInt().coerceAtMost(500)))
                            setOpen(false)
                            if (to != current) select(to)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val wasOpen = isOpen
                        val start = pos.value
                        val tappedRow = ((down.position.y - size.height / 2f) / row).roundToInt()
                        scope.launch { pos.stop() }
                        val hold: Job? = if (wasOpen) null else scope.launch {
                            delay(WHEEL_HOLD_MS)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            setOpen(true)
                        }
                        // 펼쳐지며 칸의 위쪽 끝이 움직이므로 좌표 대신 움직인 거리를 더한다.
                        val velocity = VelocityTracker()
                        var moved = 0f
                        var dragging = false
                        var released = false
                        velocity.addPosition(down.uptimeMillis, Offset.Zero)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUp()) {
                                change.consume()
                                released = true
                                break
                            }
                            if (change.isConsumed) break
                            moved += change.positionChangeIgnoreConsumed().y
                            velocity.addPosition(change.uptimeMillis, Offset(0f, moved))
                            if (!dragging && abs(moved) > slop) {
                                dragging = true
                                hold?.cancel()
                                if (!isOpen) setOpen(true)
                            }
                            if (dragging) {
                                change.consume()
                                val to = (start - moved / row).coerceIn(-0.3f, last + 0.3f)
                                scope.launch { pos.snapTo(to) }
                            }
                        }
                        hold?.cancel()
                        when {
                            !released -> setOpen(false)
                            dragging -> settle((start - (moved + velocity.calculateVelocity().y * flingSeconds) / row).roundToInt())
                            wasOpen && tappedRow == 0 && tapCurrent != null -> { setOpen(false); tapCurrent?.invoke() }
                            wasOpen -> settle(start.roundToInt() + tappedRow)
                            else -> setOpen(true)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(WheelRow)
                    .clip(ButtonShape)
                    .background(centerColor.copy(alpha = 0.16f))
            )
            // 가운데와 그 위아래만 그린다(수량처럼 칸이 많아도 가볍게)
            for (i in (center - 2).coerceAtLeast(0)..(center + 2).coerceAtMost(count - 1)) {
                val selected = i == center
                Text(
                    text = label(i),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) centerColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 22.dp)
                        .graphicsLayer {
                            val d = i - pos.value
                            translationY = d * WheelRow.toPx()
                            rotationX = -18f * d
                            alpha = if (open) (if (abs(d) > 1.6f) 0f else 1f - abs(d) * 0.35f) else if (selected) 1f else 0f
                        }
                )
            }
            if (!open) {
                Icon(
                    Icons.Default.UnfoldMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(16.dp)
                )
            }
        }
    }
}

/** 휠이 펼쳐져 있으면 바깥을 누를 때 그 자리의 것을 누르지 않고 접기만 한다. 휠을 담은 칸 전체에 붙인다. */
@Composable
internal fun Modifier.closeWheelOnOutsideTap(open: Boolean, wheelAt: () -> LayoutCoordinates?, onClose: () -> Unit): Modifier {
    val body = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val wheelNow by rememberUpdatedState(wheelAt)
    val close by rememberUpdatedState(onClose)
    return onGloballyPositioned { body[0] = it }.pointerInput(open) {
        if (!open) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val area = body[0]?.takeIf { it.isAttached }
            val wheel = wheelNow()?.takeIf { it.isAttached }
            if (area != null && wheel != null) {
                val rest = area.localBoundingBoxOf(wheel, clipBounds = false)
                val extra = 30.dp.toPx()
                val inside = down.position.x in rest.left..rest.right &&
                    down.position.y in (rest.top - extra)..(rest.bottom + extra)
                if (!inside) {
                    down.consume()
                    close()
                }
            }
        }
    }
}
