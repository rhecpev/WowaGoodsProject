package com.example.wowagoodsproject.screen.search

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 한 줄로 접혔을 때 검색창이 차지하는 비율. 나머지를 캐릭터·카테고리가 반씩 나눈다 */
private const val DOCKED_SEARCH_SHARE = 0.42f

/**
 * 세로 화면 검색 머리 부분 접기. 목록을 내리면 캐릭터·카테고리 고르기가 검색창 오른쪽으로 올라와 한 줄이 되고,
 * 목록 맨 위에서 더 당기거나 [expand] 를 부르면 다시 두 줄로 펼친다. 캐릭터 화면의 아이콘 줄 접기와 같은 움직임.
 */
@Stable
internal class SearchHeaderState(private val scope: CoroutineScope) {
    /** 접으면 줄어드는 높이(px) */
    private var range by mutableIntStateOf(0)
    /** 지금 접힌 높이(px). 0 이면 다 펼침 */
    private var offset by mutableFloatStateOf(0f)
    internal val progress: Float get() = if (range == 0) 0f else (offset / range).coerceIn(0f, 1f)
    private var job: Job? = null

    /** 조금이라도 접혔는지(고르기 버튼을 좁은 모양으로) */
    val moving by derivedStateOf { progress > 0f }
    /** 반 넘게 접혔는지(검색창을 좁은 모양으로) */
    val docked by derivedStateOf { progress > 0.5f }

    /** 목록을 더 내릴 수 있는지. 굿즈가 적어 스크롤할 것이 없으면 접지 않는다 */
    var canScroll: () -> Boolean = { true }

    fun expand() = animateTo(0f)

    private fun animateTo(target: Float) {
        job?.cancel()
        if (offset == target) return
        job = scope.launch { animate(offset, target) { v, _ -> offset = v } }
    }

    /** 다 펼쳤을 때 잰 높이만 쓴다(접히는 동안 버튼 모양이 바뀌어 높이가 달라질 수 있다) */
    internal fun measured(value: Int) {
        if (offset == 0f && range != value) range = value
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput) job?.cancel()
            if (available.y >= 0f || offset >= range) return Offset.Zero
            if (offset == 0f && !canScroll()) return Offset.Zero
            val before = offset
            offset = (before - available.y).coerceAtMost(range.toFloat())
            return Offset(0f, before - offset)
        }

        // 맨 위에 닿은 뒤 손으로 더 당길 때만 펼친다.
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || available.y <= 0f || offset <= 0f) return Offset.Zero
            val before = offset
            offset = (before - available.y).coerceAtLeast(0f)
            return Offset(0f, before - offset)
        }

        // 반쯤 접힌 채로 손을 떼면 가까운(또는 밀던) 쪽으로 마저 움직인다.
        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (offset > 0f && offset < range) {
                val collapse = if (available.y != 0f) available.y < 0f else progress >= 0.5f
                animateTo(if (collapse) range.toFloat() else 0f)
            }
            return Velocity.Zero
        }
    }
}

@Composable
internal fun rememberSearchHeaderState(): SearchHeaderState {
    val scope = rememberCoroutineScope()
    return remember { SearchHeaderState(scope) }
}

/** 검색창과 캐릭터·카테고리 고르기. 펼치면 두 줄, 접으면 한 줄이고 그 사이를 [state] 만큼 이어서 움직인다. */
@Composable
internal fun CollapsingSearchHeader(
    state: SearchHeaderState,
    search: @Composable () -> Unit,
    chara: @Composable () -> Unit,
    category: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        // 고르기 버튼이 검색창보다 위에 그려지도록 뒤에 둔다
        content = { Box { search() }; Box { chara() }; Box { category() } },
        modifier = modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val p = state.progress
        // 너비를 먼저 줄여 자리를 비운 뒤 버튼이 올라오게 해서 덜 겹친다
        val side = (p * 2f).coerceAtMost(1f)
        val edge = 16.dp.roundToPx()
        val top = 8.dp.roundToPx()
        val gapY = 4.dp.roundToPx()
        val gap = 16.dp.roundToPx()
        val dockedGap = 8.dp.roundToPx()

        val full = (constraints.maxWidth - edge * 2).coerceAtLeast(0)
        val dockedRoom = (full - dockedGap * 2).coerceAtLeast(0)
        val dockedSearch = (dockedRoom * DOCKED_SEARCH_SHARE).roundToInt()
        val dockedPicker = (dockedRoom - dockedSearch) / 2
        val openPicker = ((full - gap) / 2).coerceAtLeast(0)

        fun width(w: Int) = Constraints(minWidth = w, maxWidth = w)
        val pickerWidth = lerp(openPicker, dockedPicker, side)
        val s = measurables[0].measure(width(lerp(full, dockedSearch, side)))
        val a = measurables[1].measure(width(pickerWidth))
        val b = measurables[2].measure(width(pickerWidth))
        val rowHeight = maxOf(a.height, b.height)
        state.measured(rowHeight + gapY)

        val openHeight = top + s.height + gapY + rowHeight + gapY
        val dockedHeight = top + s.height + gapY
        layout(constraints.maxWidth, lerp(openHeight, dockedHeight, p)) {
            s.place(edge, top)
            val y = lerp(top + s.height + gapY, top + (s.height - rowHeight) / 2, p)
            a.place(lerp(edge, edge + dockedSearch + dockedGap, side), y)
            b.place(lerp(edge + openPicker + gap, edge + dockedSearch + dockedGap + dockedPicker + dockedGap, side), y)
        }
    }
}
