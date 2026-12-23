package com.example.wowagoodsproject.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 태블릿의 떠 있는 하단 메뉴가 본문 아래쪽을 덮는 높이(시스템 줄 포함). 메뉴가 떠 있지 않으면 0.
 * 본문은 화면 끝까지 그려 메뉴 뒤로 지나가고, 스크롤 영역만 이만큼 안쪽 여백을 두어 마지막 항목을 메뉴 위로 올릴 수 있게 한다.
 */
val LocalBottomOverlap = compositionLocalOf { 0.dp }

/** 시스템 줄 높이. 바깥에서 이미 비켜 둔 화면이 화면 끝까지 다시 넓힐 때([extendBottom]) 쓴다. */
val LocalSystemBottom = compositionLocalOf { 0.dp }

/** 목록 안쪽 여백에 떠 있는 메뉴 높이를 더한다 */
@Composable
fun PaddingValues.withBottomOverlap(): PaddingValues {
    val overlap = LocalBottomOverlap.current
    if (overlap == 0.dp) return this
    val dir = LocalLayoutDirection.current
    return PaddingValues(calculateStartPadding(dir), calculateTopPadding(), calculateEndPadding(dir), calculateBottomPadding() + overlap)
}

/** verticalScroll 바로 뒤에 붙여, 스크롤 내용 끝에 떠 있는 메뉴 높이만큼 여백을 둔다 */
@Composable
fun Modifier.bottomOverlapPadding(): Modifier = padding(bottom = LocalBottomOverlap.current)

/** 부모가 비워 둔 아래 여백까지 넓혀 그린다. 부모가 보는 크기는 그대로다. */
fun Modifier.extendBottom(extra: Dp): Modifier = layout { measurable, constraints ->
    val add = extra.roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = constraints.maxHeight + add, maxHeight = constraints.maxHeight + add))
    layout(placeable.width, constraints.maxHeight) { placeable.place(0, 0) }
}
