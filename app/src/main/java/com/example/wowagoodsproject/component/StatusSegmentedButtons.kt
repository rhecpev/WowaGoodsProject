package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.ui.theme.AppStyles

fun statusColor(status: GoodsStatus): Color = when (status) {
    GoodsStatus.GOTTEN -> AppStyles.colorGotten
    GoodsStatus.PENDING -> AppStyles.colorPending
    GoodsStatus.NOT_GOTTEN -> AppStyles.colorNotGotten
}

/** 상태 이름(보유·미보유·구매예정) */
fun statusLabel(status: GoodsStatus): String = when (status) {
    GoodsStatus.GOTTEN -> tr(R.string.common_status_gotten)
    GoodsStatus.PENDING -> tr(R.string.common_status_pending)
    GoodsStatus.NOT_GOTTEN -> tr(R.string.common_status_none)
}

/**
 * 미보유 / 구매예정 / 보유 중 하나를 고르는 선 탭 한 줄.
 * "보유로 변경", "구매예정 취소" 같은 토글 버튼 여러 개 대신 현재 상태를 한눈에 보고 바로 바꿀 수 있다.
 * 칸을 똑같이 나누고, 고른 칸만 그 상태 색으로 글자와 밑줄을 칠한다. 아래에 얇은 기준선을 깐다.
 * 위시·수집제외는 칸이 아니라 따로 켜는 표시다([WishHeart]·[ExcludeToggle]).
 *
 * @param current 현재 상태. null 이면 아무 칸도 선택되지 않는다(여러 굿즈를 한 번에 다룰 때 상태가 섞인 경우).
 */
@Composable
fun StatusSegmentedButtons(
    current: GoodsStatus?,
    onSelect: (GoodsStatus) -> Unit,
    modifier: Modifier = Modifier,
    /** false 면 구매예정 칸을 뺀다(구매 정보를 받지 않는 곳). */
    showPending: Boolean = true
) {

    val options = listOfNotNull(
        GoodsStatus.NOT_GOTTEN,
        if (showPending) GoodsStatus.PENDING else null,
        GoodsStatus.GOTTEN
    ).map { it to statusLabel(it) }
    Column(modifier = modifier.fillMaxWidth().softCard(CardRadius.item).selectableGroup()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEach { (status, label) ->
                val selected = current == status
                val color = statusColor(status)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (selected) color.copy(alpha = 0.10f) else Color.Transparent)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { if (!selected) onSelect(status) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 2.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) color else Color.Transparent)
                    )
                }
            }
        }
    }
}

/**
 * 세그먼트에서 고른 목표 상태를 콜백으로 옮긴다.
 * [onSetStatus] 가 있으면 그대로 넘기고, 없으면 옛 토글 콜백으로 옮긴다
 * (toggleGotten: 보유 ↔ 미보유 / 그 외 → 보유, setPending: 구매예정 ↔ 미보유 / 그 외 → 구매예정).
 */
fun applyStatusChange(
    current: GoodsStatus,
    target: GoodsStatus,
    onToggleGotten: () -> Unit,
    onSetPending: () -> Unit,
    onSetStatus: ((GoodsStatus) -> Unit)? = null
) {
    // [current] 는 DB 값이 돌아오기 전이면 옛 값일 수 있다. 목표를 그대로 적는 쪽은 견주지 않아야 바로 되돌린 변경이 빠지지 않는다.
    if (onSetStatus != null) { onSetStatus(target); return }
    if (target == current) return
    when (target) {
        GoodsStatus.GOTTEN -> onToggleGotten()
        GoodsStatus.PENDING -> onSetPending()
        GoodsStatus.NOT_GOTTEN -> if (current == GoodsStatus.GOTTEN) onToggleGotten() else onSetPending()
    }
}
