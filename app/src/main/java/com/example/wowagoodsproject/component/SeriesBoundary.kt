package com.example.wowagoodsproject.component

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 시리즈 비교용 값. 앞뒤 공백 차이는 같은 시리즈로 본다.
 * 이름이 같아도 공식과 2차창작(명조 비공식·배신 2차창작)은 다른 시리즈로 본다(구매예정처럼 섞인 목록에서 한 묶음으로 합쳐지지 않게).
 */
fun seriesGroupKey(goods: GoodsItem): String {
    // 시리즈를 비워 둔 것과 '미분류'라고 적은 것은 같은 묶음(미분류)
    val name = goods.series.trim().let { if (it.equals(UNCLASSIFIED_SERIES, ignoreCase = true)) "" else it }
    return if (isFanKind(goods)) "fan|$name" else name
}

/** 시리즈를 정하지 않은 굿즈의 시리즈 이름(저장값은 빈 칸 또는 이 글자) */
private const val UNCLASSIFIED_SERIES = "미분류"

private fun seriesKey(goods: GoodsItem): String = seriesGroupKey(goods)

/** 2차창작(비공식)인지: 명조 비공식 굿즈, 배신 2차창작 굿즈 */
internal fun isFanKind(g: GoodsItem): Boolean = when (g) {
    is com.example.wowagoodsproject.db.fan.FanGoodsEntity -> true
    is com.example.wowagoodsproject.db.betray.BetrayGoodsEntity -> g.kind == com.example.wowagoodsproject.db.betray.BetrayKind.FAN
    else -> false
}

/** [index] 번째 굿즈가 바로 앞 굿즈와 다른 시리즈로 넘어가는 자리인지. 첫 굿즈는 아니다. */
fun <T : GoodsItem> isSeriesStart(goods: List<T>, index: Int): Boolean =
    index > 0 && seriesKey(goods[index]) != seriesKey(goods[index - 1])

/**
 * 그리드 줄 나누기. 이어지는 같은 시리즈끼리 묶은 뒤 [columns] 개씩 자른다.
 * 한 줄에 두 시리즈가 섞이지 않아서 시리즈가 바뀌는 곳에 줄 단위로 구분선을 넣을 수 있다.
 */
fun <T : GoodsItem> chunkBySeries(goods: List<T>, columns: Int): List<List<T>> {
    if (goods.isEmpty()) return emptyList()
    val runs = mutableListOf<MutableList<T>>()
    goods.forEachIndexed { index, item ->
        if (index == 0 || isSeriesStart(goods, index)) runs.add(mutableListOf())
        runs.last().add(item)
    }
    return runs.flatMap { it.chunked(columns.coerceAtLeast(1)) }
}

/** [rows] 의 [index] 번째 줄이 앞 줄과 다른 시리즈로 시작하는지. */
fun <T : GoodsItem> isSeriesStartRow(rows: List<List<T>>, index: Int): Boolean =
    index > 0 && seriesKey(rows[index].first()) != seriesKey(rows[index - 1].first())

/** 시리즈 사이에는 카드 간격보다 넓은 여백과 한 줄의 구분선을 둔다. */
@Composable
fun SeriesBoundaryDivider(modifier: Modifier = Modifier, verticalPadding: Dp = 0.dp) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = 16.dp, vertical = verticalPadding + 6.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

/**
 * 시리즈별 묶음: 같은 시리즈를 한데 모은다. 시리즈는 발매일(그 시리즈 굿즈 중 가장 늦은 날) 최신순 → 앱 언어로 본 시리즈명,
 * 시리즈 안 굿즈는 받은 순서 그대로 둔다.
 */
fun groupGoodsBySeries(goods: List<com.example.wowagoodsproject.db.official.GoodsEntity>): List<com.example.wowagoodsproject.db.official.GoodsEntity> =
    groupBySeries(goods) { it.goodsReleaseDate }

/**
 * [groupGoodsBySeries] 의 모든 굿즈판. [dateOf] 는 굿즈(또는 그 시리즈)의 발매일.
 * 공식과 2차창작이 섞여 있으면(구매예정) 공식 묶음을 모두 먼저, 그다음 2차창작 묶음을 둔다.
 */
fun <T : GoodsItem> groupBySeries(goods: List<T>, dateOf: (T) -> String): List<T> {
    val groups = LinkedHashMap<String, MutableList<T>>()
    goods.forEach { groups.getOrPut(seriesKey(it)) { mutableListOf() }.add(it) }
    val collator = GoodsSort.collator()
    data class Group<T>(val fan: Boolean, val date: String, val name: java.text.CollationKey, val list: List<T>)
    return groups.values
        .map { list ->
            val first = list.first()
            Group(isFanKind(first), list.maxOf(dateOf), collator.getCollationKey(com.example.wowagoodsproject.i18n.DataTr.series(first.series.trim(), isOfficialItem(first))), list)
        }
        .sortedWith(compareBy<Group<T>> { it.fan }.thenByDescending { it.date }.thenBy { it.name })
        .flatMap { it.list }
}

/** 시리즈명은 명조 공식 굿즈만 번역한다(2차창작·배신은 사용자가 지은 이름 그대로) */
private fun isOfficialItem(g: GoodsItem) = g is com.example.wowagoodsproject.db.official.GoodsEntity

/**
 * 시리즈별로 묶은 목록([groupBySeries] 를 거친 [goods])을 그린다: 시리즈마다 머리말(위에 붙어 따라옴) 아래에 들여 쓴 굿즈 칸.
 * 그리드면 [columns] 개씩 한 줄. 굿즈 칸 모양은 [card] 가 정한다(시리즈 줄은 빼고 그리면 된다).
 * 굿즈 목록 화면(GoodsListContent)과 같은 모양이다. 거기는 보기 전환 애니메이션 때문에 머리말을 겹쳐 그리고, 여기는 stickyHeader 를 쓴다.
 * @param keyPrefix 한 목록에 묶음이 여럿일 때(검색의 공식·2차창작) 머리말 key 가 겹치지 않게
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun <T : GoodsItem> androidx.compose.foundation.lazy.LazyListScope.seriesGroupedItems(
    goods: List<T>,
    isGrid: Boolean,
    columns: Int,
    dateOf: (T) -> String,
    key: ((T) -> Any)? = null,
    keyPrefix: String = "",
    card: @Composable (T) -> Unit
) {
    val runs = chunkBySeries(goods, Int.MAX_VALUE)
    val cols = columns.coerceAtLeast(1)
    runs.forEachIndexed { gi, run ->
        val first = run.first()
        stickyHeader(key = "${keyPrefix}series_h_${gi}_${seriesKey(first)}") {
            Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
                SeriesGroupHeader(first.series, dateOf(first), isOfficialItem(first), fan = isFanKind(first))
            }
        }
        if (isGrid) {
            val rows = run.chunked(cols)
            itemsIndexed(rows, key = key?.let { k -> { _: Int, row: List<T> -> k(row.first()) } }) { _, rowItems ->
                androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth().padding(horizontal = gridSidePadding(cols))) {
                    rowItems.forEach { item -> androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) { card(item) } }
                    repeat(cols - rowItems.size) { androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) }
                }
            }
        } else {
            itemsIndexed(run, key = key?.let { k -> { _: Int, item: T -> k(item) } }) { _, item ->
                card(item)
            }
        }
        if (gi < runs.lastIndex) item(key = "${keyPrefix}series_b_$gi") { SeriesBoundaryDivider() }
    }
}

/** 시리즈별 묶음 보기의 시리즈 머리말: 시리즈 아이콘 · 이름 · 발매일. 2차창작([fan]) 묶음은 이름 앞에 '비공식 · ' */
@Composable
fun SeriesGroupHeader(
    series: String,
    date: String,
    official: Boolean = true,
    fan: Boolean = false,
    /** 머리말 둘레 여백. 창 안의 좁은 목록(불러오기 확인)은 더 좁게 준다 */
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().padding(contentPadding),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        SectionMarker()
        Spacer(Modifier.padding(start = 8.dp))
        androidx.compose.material3.Text(
            // 시리즈를 정하지 않은 묶음은 '미분류'(다른 화면과 같은 이름)
            text = (if (series.isBlank() || series.trim().equals(UNCLASSIFIED_SERIES, ignoreCase = true)) com.example.wowagoodsproject.i18n.tr(com.example.wowagoodsproject.R.string.common_unclassified)
            else com.example.wowagoodsproject.i18n.DataTr.series(series, official))
                .let { name -> if (fan) com.example.wowagoodsproject.i18n.tr(com.example.wowagoodsproject.R.string.common_fan) + " · " + name else name },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (date.isNotBlank()) {
            Spacer(Modifier.padding(start = 8.dp))
            androidx.compose.material3.Text(
                text = date,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** 붙어 따라오는 시리즈 머리말의 대략 높이(보기를 바꿀 때 보던 굿즈가 머리말 밑에 가리지 않게 그만큼 내려 둔다) */
private val SERIES_HEADER_APPROX_HEIGHT = 40.dp

/**
 * [seriesGroupedItems] 로 그린 목록(구역 [sections] 를 차례로, [titled] 면 구역마다 맨 앞에 제목 한 줄)의
 * 목록 항목 순번 ↔ 굿즈 순번(구역들을 이어 붙인 순번).
 */
internal class GroupedLayout(sections: List<List<GoodsItem>>, titled: Boolean, grid: Boolean, columns: Int) {
    /** 항목 순번 → 그 항목이 가리키는 굿즈(제목·머리말은 묶음 첫 굿즈, 구분선은 다음 묶음 첫 굿즈) */
    val itemToGoods = ArrayList<Int>()
    /** 굿즈 순번 → 보기를 바꿨을 때 맨 위에 둘 항목 순번과, 그 항목이 머리말인지 */
    val goodsToItem = ArrayList<Pair<Int, Boolean>>()

    init {
        val cols = columns.coerceAtLeast(1)
        var base = 0
        sections.filter { it.isNotEmpty() }.forEach { section ->
            if (titled) itemToGoods.add(base)
            val runs = chunkBySeries(section, Int.MAX_VALUE)
            var g = base
            runs.forEachIndexed { ri, run ->
                val headerItem = itemToGoods.size
                itemToGoods.add(g)
                if (grid) {
                    run.chunked(cols).forEachIndexed { rowIndex, row ->
                        val item = itemToGoods.size
                        itemToGoods.add(g)
                        // 묶음 첫 줄의 굿즈는 머리말부터 보이게, 나머지는 그 줄로
                        repeat(row.size) { goodsToItem.add(if (rowIndex == 0) headerItem to true else item to false) }
                        g += row.size
                    }
                } else {
                    run.forEachIndexed { k, _ ->
                        val item = itemToGoods.size
                        itemToGoods.add(g)
                        goodsToItem.add(if (k == 0) headerItem to true else item to false)
                        g++
                    }
                }
                if (ri < runs.lastIndex) itemToGoods.add(g)
            }
            base += section.size
        }
    }
}

/** [seriesGroupedItems] 로 그린 목록을 구역들을 이어 붙인 순번 [goodsIndex] 굿즈가 화면 가운데쯤 오게 옮긴다. */
internal suspend fun scrollToGroupedGoods(
    state: androidx.compose.foundation.lazy.LazyListState,
    sections: List<List<GoodsItem>>,
    goodsIndex: Int,
    isGrid: Boolean,
    columns: Int,
    titled: Boolean
) {
    val (item, isHeader) = GroupedLayout(sections, titled, isGrid, columns).goodsToItem.getOrNull(goodsIndex) ?: return
    // 묶음 첫 줄은 머리말 순번을 돌려주므로 굿즈가 있는 다음 항목으로 옮긴다
    val row = if (isHeader) item + 1 else item
    state.scrollToItem(row)
    val info = state.layoutInfo
    val shown = info.visibleItemsInfo.firstOrNull { it.index == row } ?: return
    state.animateScrollBy((shown.offset - (info.viewportSize.height - shown.size) / 2).toFloat())
}

/**
 * 시리즈별 묶음 목록에서 그리드/리스트를 바꿔도 보던 굿즈가 새 보기 맨 위에 오게 하는 스크롤 상태들.
 * 보기마다 따로 상태를 두고(바꿀 때 두 목록이 잠깐 함께 그려진다), 바뀌는 순간 이전 보기에서 맨 위에 다 보이던 굿즈를 찾아 옮긴다.
 * [resetKey] 가 바뀌면(보유 상태 필터 등) 맨 위에서 새로 시작한다.
 * @return 보기(true = 그리드)별 스크롤 상태
 */
@Composable
fun rememberGroupedSwitchStates(
    sections: List<List<GoodsItem>>,
    isGrid: Boolean,
    columns: Int,
    titled: Boolean = false,
    resetKey: Any? = null
): (Boolean) -> androidx.compose.foundation.lazy.LazyListState {
    val states = androidx.compose.runtime.remember(resetKey) { mutableMapOf<Boolean, androidx.compose.foundation.lazy.LazyListState>() }
    fun stateOf(grid: Boolean) = states.getOrPut(grid) { androidx.compose.foundation.lazy.LazyListState() }
    val last = androidx.compose.runtime.remember(resetKey) { booleanArrayOf(isGrid) }
    val headerPx = with(androidx.compose.ui.platform.LocalDensity.current) { SERIES_HEADER_APPROX_HEIGHT.roundToPx() }
    if (last[0] != isGrid) {
        val old = stateOf(last[0])
        val info = old.layoutInfo
        // 붙어 있는 머리말(첫 항목보다 앞 순번)은 빼고, 위가 잘리지 않은 첫 항목
        val firstFull = info.visibleItemsInfo.firstOrNull { it.index >= old.firstVisibleItemIndex && it.offset >= 0 }?.index ?: old.firstVisibleItemIndex
        val goodsIndex = GroupedLayout(sections, titled, last[0], columns).itemToGoods.getOrNull(firstFull)
        if (goodsIndex != null) {
            val target = GroupedLayout(sections, titled, isGrid, columns).goodsToItem.getOrNull(goodsIndex)
            if (target != null) {
                val (item, isHeader) = target
                stateOf(isGrid).requestScrollToItem(item, if (isHeader) 0 else -headerPx)
            }
        }
        last[0] = isGrid
    }
    return ::stateOf
}
