package com.example.wowagoodsproject.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.screen.search.FilterPicker

/**
 * 굿즈 목록에 걸 수 있는 필터. 휴대폰은 필터 창([GoodsFilterDialog]), 태블릿은 왼쪽 칸([GoodsFilterPanel])이 같은 것을 그린다.
 * 각 항목의 뜻은 [GoodsFilterDialog] 와 같다.
 */
class GoodsFilterSpec(
    val charaList: List<CharaEntity>,
    val categoryList: List<String>,
    val selectedChara: String?,
    val selectedCategory: String?,
    val onChara: (String?) -> Unit,
    val onCategory: (String?) -> Unit,
    val onClear: () -> Unit,
    /** 목록이 열렸을 때만 부른다 */
    val scopeGoods: () -> List<GoodsItem>,
    val seriesList: List<String> = emptyList(),
    val selectedSeries: String? = null,
    val onSeries: ((String?) -> Unit)? = null,
    val showChara: Boolean = true,
    val useSeriesDb: Boolean = true,
    val kindChoice: KindChoice? = null
)

@Composable
fun GoodsFilterDialog(spec: GoodsFilterSpec, widthSizeClass: WindowWidthSizeClass, onDismiss: () -> Unit) = GoodsFilterDialog(
    widthSizeClass = widthSizeClass,
    charaList = spec.charaList,
    categoryList = spec.categoryList,
    selectedCharaFilter = spec.selectedChara,
    selectedCategoryFilter = spec.selectedCategory,
    onCharaSelect = spec.onChara,
    onCategorySelect = spec.onCategory,
    onClearFilter = spec.onClear,
    onDismiss = onDismiss,
    seriesList = spec.seriesList,
    selectedSeriesFilter = spec.selectedSeries,
    onSeriesSelect = spec.onSeries,
    showChara = spec.showChara,
    scopeGoods = spec.scopeGoods(),
    useSeriesDb = spec.useSeriesDb,
    kindChoice = spec.kindChoice
)

/**
 * 태블릿 굿즈 목록의 왼쪽 칸. 검색 탭([SearchFilterPanel])과 같은 모양이다:
 * (공식·비공식) → 캐릭터 → 시리즈 → 카테고리 → 위시 → 상태. 없는 것은 건너뛴다.
 */
@Composable
fun GoodsFilterPanel(
    spec: GoodsFilterSpec,
    selectionMode: Boolean,
    options: List<PanelOption> = emptyList(),
    wish: PanelOption? = null
) = FilterPanelFrame {
    var open by remember { mutableStateOf<FilterTab?>(null) }
    val close = { open = null }

    spec.kindChoice?.let { kind ->
        PanelOptionCard(kind.labels.mapIndexed { i, label -> PanelOption(label, null, kind.selected == i) { kind.onSelect(i) } }, locked = selectionMode || !kind.enabled)
    }
    if (spec.showChara) CharaFilterDropdown(
        expanded = open == FilterTab.CHARA, onDismiss = close,
        charas = spec.charaList.favoriteFirst(), selected = spec.selectedChara, onSelect = spec.onChara
    ) { PanelPicker(FilterTab.CHARA, spec.selectedChara, { open = it }) { spec.onChara(null) } }

    // 고를 시리즈가 하나뿐이면(한 시리즈만 보는 화면) 뺀다
    val onSeries = spec.onSeries
    if (onSeries != null && (spec.seriesList.size > 1 || spec.selectedSeries != null)) SeriesFilterDropdown(
        expanded = open == FilterTab.SERIES, onDismiss = close,
        series = spec.seriesList,
        scopeGoods = { spec.scope(series = false) },
        useSeriesDb = spec.useSeriesDb, selected = spec.selectedSeries, onSelect = onSeries
    ) { PanelPicker(FilterTab.SERIES, spec.selectedSeries, { open = it }) { onSeries(null) } }

    val officialCategories = if (open == FilterTab.CATEGORY) remember { spec.scopeGoods().filterIsInstance<GoodsEntity>().mapTo(HashSet()) { it.category } } else emptySet()
    CategoryFilterDropdown(
        expanded = open == FilterTab.CATEGORY, onDismiss = close,
        categories = spec.categoryList,
        scopeGoods = { spec.scope(category = false) },
        // 공식 굿즈의 종류만 번역한다
        label = { DataTr.category(it, it in officialCategories) },
        selected = spec.selectedCategory, onSelect = spec.onCategory
    ) { PanelPicker(FilterTab.CATEGORY, spec.selectedCategory, { open = it }) { spec.onCategory(null) } }

    if (wish != null) PanelWishCard(wish, locked = selectionMode)
    if (options.isNotEmpty()) PanelOptionCard(options, locked = selectionMode)
}

/** 대표 사진을 고를 굿즈: 걸어 둔 다른 필터까지 적용한 것 */
private fun GoodsFilterSpec.scope(series: Boolean = true, category: Boolean = true): List<GoodsItem> = scopeGoods().filter { g ->
    (selectedChara == null || hasChara(g.chara, selectedChara)) &&
        (!series || selectedSeries == null || g.series.trim() == selectedSeries) &&
        (!category || selectedCategory == null || g.category == selectedCategory)
}

@Composable
private fun PanelPicker(tab: FilterTab, value: String?, onOpen: (FilterTab) -> Unit, onClear: () -> Unit) =
    FilterPicker(label = tab.label, value = value, onClick = { onOpen(tab) }, onClear = onClear, modifier = Modifier.fillMaxWidth(), stacked = true)

/** 보유 상태 필터를 왼쪽 칸 항목으로 */
fun statusPanelOptions(selected: FilterType, onSelect: (FilterType) -> Unit, goods: List<GoodsItem>): List<PanelOption> =
    statusOptions(goods).map { (type, label, count) -> PanelOption(label, count, selected == type) { onSelect(type) } }

fun wishPanelOption(on: Boolean, onChange: (Boolean) -> Unit, goods: List<GoodsItem>) =
    PanelOption(tr(R.string.common_status_wish), goods.count { it.isWish }, on) { onChange(!on) }

/** [PendingInfoFilterBar] 의 왼쪽 칸 항목 */
fun pendingPanelOptions(selected: PendingInfoFilter?, onSelect: (PendingInfoFilter?) -> Unit, goods: List<GoodsItem>): List<PanelOption> =
    listOf(PanelOption(tr(R.string.common_all), goods.size, selected == null) { onSelect(null) }) +
        PendingInfoFilter.entries.map { f -> PanelOption(f.label, goods.count(f.matches), selected == f) { onSelect(f) } }

/** [WishStatusFilterBar] 의 왼쪽 칸 항목 */
fun wishStatusPanelOptions(selected: GoodsStatus?, onSelect: (GoodsStatus?) -> Unit, goods: List<GoodsItem>): List<PanelOption> =
    wishStatusOptions(goods).map { (status, label, count) -> PanelOption(label, count, selected == status) { onSelect(status) } }
