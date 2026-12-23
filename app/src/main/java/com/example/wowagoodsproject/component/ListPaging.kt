package com.example.wowagoodsproject.component

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos

/** 한 번에 더 붙이는 카드 수 */
private const val LIST_PAGE = 30

/** 끝에서 이만큼 남으면 다음 묶음을 미리 붙인다(스크롤이 끊기지 않게). */
private const val LOAD_AHEAD = 5

/** 긴 카드 목록을 [LIST_PAGE] 개씩 나눠 보인다. 목록에는 앞에서 [shown] 개만 넣는다. */
class ListPaging internal constructor(private val listState: LazyListState) {
    // 다른 화면에 다녀와도 보던 자리가 남도록 스크롤 위치까지는 처음부터 넣는다.
    var shown by mutableIntStateOf(listState.firstVisibleItemIndex + LIST_PAGE)
        private set

    internal suspend fun loadWhileScrolling() {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last -> if (last >= shown - LOAD_AHEAD) shown += LIST_PAGE }
    }

    /** 아직 붙이지 않은 자리여도 거기까지 붙인 뒤 옮긴다. */
    suspend fun scrollTo(index: Int) {
        if (index >= shown) {
            shown = index + LIST_PAGE
            withFrameNanos { }
        }
        listState.animateScrollToItem(index)
    }
}

@Composable
fun rememberListPaging(listState: LazyListState): ListPaging {
    val paging = remember(listState) { ListPaging(listState) }
    LaunchedEffect(paging) { paging.loadWhileScrolling() }
    return paging
}
