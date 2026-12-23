package com.example.wowagoodsproject.screen.betray

import com.example.wowagoodsproject.component.withBottomOverlap
import com.example.wowagoodsproject.i18n.DataTr

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.component.BulkSelection
import com.example.wowagoodsproject.component.BulkSelectionSlot
import com.example.wowagoodsproject.component.BulkStatusArea
import com.example.wowagoodsproject.component.BulkStatusButtons
import com.example.wowagoodsproject.component.CategoryChoiceGrid
import com.example.wowagoodsproject.component.CharaChoiceGrid
import com.example.wowagoodsproject.component.EmptyState
import com.example.wowagoodsproject.component.FilterBar
import com.example.wowagoodsproject.component.FilterDialogFrame
import com.example.wowagoodsproject.component.FilterType
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.ListModeViewModel
import com.example.wowagoodsproject.component.SearchField
import com.example.wowagoodsproject.component.SidePanelLayout
import com.example.wowagoodsproject.component.rememberGoodsSelection
import com.example.wowagoodsproject.component.rememberGridColumns
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.betray.BetrayKind
import com.example.wowagoodsproject.db.betray.charaNames
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.navigation.TopBarAction
import com.example.wowagoodsproject.screen.search.FilterPicker
import com.example.wowagoodsproject.screen.search.filterWords
import com.example.wowagoodsproject.screen.search.resultSection
import com.example.wowagoodsproject.screen.search.searchWords

/*
 * 배신 굿즈 굿즈 검색. 명조 굿즈 검색(SearchScreen)과 같은 모양:
 * 검색창 → 캐릭터·카테고리 고르기 → 보유 상태 필터·다중 선택 → 공식 / 2차창작 구역으로 나눈 결과.
 * 데이터는 이 장르 배신 굿즈만 쓴다.
 */

/** 가로 화면에서 캐릭터·카테고리 고르기 버튼을 세우는 줄의 폭(명조 검색과 같다) */
private val PICKER_COLUMN_WIDTH = 140.dp

@Composable
internal fun BetraySearch(
    genreName: String,
    goods: List<BetrayGoodsEntity>,
    viewModel: BetrayViewModel,
    listMode: ListModeViewModel,
    widthSizeClass: WindowWidthSizeClass,
    onSeriesClick: (BetrayGoodsEntity) -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val favorites by viewModel.favorites.collectAsState()
    val registeredCharas by viewModel.charas.collectAsState()
    // 시리즈 머리말·묶음 순서에 쓰는 시리즈 발매일(등록한 시리즈 정보)
    val registeredSeries by viewModel.series.collectAsState()
    val seriesDates = remember(registeredSeries) { registeredSeries.associate { it.seriesNm.trim() to it.seriesDate } }
    val isGridMode by listMode.isGridMode.collectAsState()
    val gridColumns = rememberGridColumns(listMode, widthSizeClass)
    val isLandscape = widthSizeClass != WindowWidthSizeClass.Compact
    // 태블릿은 왼쪽 한 칸에 캐릭터·카테고리·위시·상태를 세로로 쌓는다
    val tabletPanel = com.example.wowagoodsproject.navigation.useFloatingNav()
    val sideTabs = isLandscape || tabletPanel
    val selection = rememberGoodsSelection()
    BackHandler(enabled = selection.mode) { selection.exit() }

    var query by rememberSaveable { mutableStateOf("") }
    var charaFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf(FilterType.ALL) }
    var wishOnly by rememberSaveable { mutableStateOf(false) }
    var showCharaDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<Int?>(null) }

    fun BetrayGoodsEntity.hasChara(name: String?) = name == null || name in charaNames(goodsChara)
    fun BetrayGoodsEntity.hasCategory(name: String?) = name == null || goodsCategory == name
    fun BetrayGoodsEntity.hasStatus(type: FilterType) = when (type) {
        FilterType.ALL -> true
        FilterType.GOTTEN -> status == GoodsStatus.GOTTEN
        FilterType.NOT_GOTTEN -> status == GoodsStatus.NOT_GOTTEN && !isExcluded
        FilterType.PENDING -> status == GoodsStatus.PENDING
        FilterType.EXCLUDED -> isExcluded
    }

    val words = remember(query) { searchWords(query) }
    val hasFilter = words.isNotEmpty() || charaFilter != null || categoryFilter != null
    val textMatched = remember(goods, words) { goods.filterWords(words) }
    val results = remember(textMatched, charaFilter, categoryFilter, hasFilter) {
        if (!hasFilter) emptyList() else textMatched.filter { it.hasChara(charaFilter) && it.hasCategory(categoryFilter) }
    }
    val shown = remember(results, statusFilter, wishOnly) { sortForList(results.filter { it.hasStatus(statusFilter) && (!wishOnly || it.isWish) }) }
    val shownOfficial = shown.filter { it.kind == BetrayKind.OFFICIAL }
    val shownFan = shown.filter { it.kind == BetrayKind.FAN }

    // 고를 수 있는 값은 다른 쪽 필터에 맞는 굿즈에 실제로 있는 것만(명조 검색과 같다).
    val charaChoices = remember(textMatched, categoryFilter, favorites, registeredCharas) {
        val names = textMatched.filter { it.hasCategory(categoryFilter) }.flatMap { charaNames(it.goodsChara) }.toSet()
        betrayCharas(goods, favorites, registeredCharas).filter { it.name in names }.mapIndexed { i, c -> c.asCharaEntity(i + 1) }
    }
    val categoryChoices = remember(textMatched, charaFilter) {
        textMatched.filter { it.hasChara(charaFilter) }.map { it.goodsCategory }.filter { it.isNotBlank() }.distinct().sorted()
    }

    // 태블릿은 창 대신 단추 아래에 목록을 띄운다([CharaFilterDropdown])
    if (showCharaDialog && !tabletPanel) {
        var search by remember { mutableStateOf("") }
        FilterDialogFrame(
            title = tr(R.string.common_character),
            onDismiss = { showCharaDialog = false },
            onClear = if (charaFilter != null) ({ charaFilter = null; showCharaDialog = false }) else null
        ) {
            SearchField(query = search, onQueryChange = { search = it }, placeholder = tr(R.string.filter_chara_search))
            Spacer(modifier = Modifier.height(12.dp))
            CharaChoiceGrid(
                charas = charaChoices.filter { DataTr.matches(it.charaNm, it.charaNm, search) },
                selectedName = charaFilter,
                onSelect = { c -> charaFilter = if (charaFilter == c.charaNm) null else c.charaNm; showCharaDialog = false },
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (showCategoryDialog && !tabletPanel) {
        var search by remember { mutableStateOf("") }
        FilterDialogFrame(
            title = tr(R.string.common_category),
            onDismiss = { showCategoryDialog = false },
            onClear = if (categoryFilter != null) ({ categoryFilter = null; showCategoryDialog = false }) else null
        ) {
            SearchField(query = search, onQueryChange = { search = it }, placeholder = tr(R.string.filter_category_search))
            Spacer(modifier = Modifier.height(12.dp))
            CategoryChoiceGrid(
                // 공식 종류와 같은 이름만 번역하고, 직접 적은 종류는 그대로 둔다.
                categories = categoryChoices.filter { DataTr.matches(it, DataTr.category(it, false), search) },
                scopeGoods = textMatched.filter { it.hasChara(charaFilter) },
                label = { DataTr.category(it, false) },
                selected = categoryFilter,
                onSelect = { cat -> categoryFilter = if (categoryFilter == cat) null else cat; showCategoryDialog = false },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // 상세: 상태를 바꾼 뒤에도 최신 값을 보이도록 id 로 다시 찾는다.
    goods.find { it.goodsId == selectedId }?.let { g ->
        GoodsDetailDialog(
            goods = g,
            onDismiss = { selectedId = null },
            onSeriesClick = { selectedId = null; onSeriesClick(g) }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = tr(R.string.goods_search),
            subtitle = genreName,
            onBack = onExit,
            actions = {
                TopBarAction(
                    icon = if (isGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    contentDescription = tr(R.string.common_toggle_view),
                    onClick = { listMode.toggleGridMode() }
                )
            }
        )
        val picked = selection.visible(shown) { it.goodsId }
        val bulk = BulkSelection(
            selectedItems = picked,
            allSelected = shown.isNotEmpty() && picked.size == shown.size,
            onSelectAll = { selection.selectAll(shown.map { it.goodsId }) },
            onClearSelection = { selection.clear() },
            onApply = { status, edit ->
                viewModel.applyStatus(picked, status, edit)
                selection.exit()
            }
        )
        SearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = tr(R.string.goods_search_placeholder),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
        )
        val charaPicker: @Composable (Modifier) -> Unit = { m ->
            FilterPicker(label = tr(R.string.common_character), value = charaFilter, onClick = { showCharaDialog = true }, onClear = { charaFilter = null }, modifier = m, stacked = tabletPanel)
        }
        val categoryPicker: @Composable (Modifier) -> Unit = { m ->
            FilterPicker(label = tr(R.string.common_category), value = categoryFilter, onClick = { showCategoryDialog = true }, onClear = { categoryFilter = null }, modifier = m, stacked = tabletPanel)
        }
        SidePanelLayout(
            sidePanel = sideTabs,
            panelWidth = if (tabletPanel) com.example.wowagoodsproject.component.SEARCH_PANEL_WIDTH else 124.dp,
            tabsWidth = PICKER_COLUMN_WIDTH,
            tabs = if (tabletPanel) null else ({
                if (sideTabs) {
                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        charaPicker(Modifier.fillMaxWidth())
                        categoryPicker(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        charaPicker(Modifier.weight(1f))
                        categoryPicker(Modifier.weight(1f))
                    }
                }
            }),
            panel = {
                if (tabletPanel) com.example.wowagoodsproject.component.SearchFilterPanel(
                    filterType = statusFilter,
                    onFilterChange = { statusFilter = it },
                    goodsList = results,
                    wishOnly = wishOnly,
                    onWishOnlyChange = { wishOnly = it },
                    selectionMode = selection.mode,
                    chara = {
                        com.example.wowagoodsproject.component.CharaFilterDropdown(
                            expanded = showCharaDialog, onDismiss = { showCharaDialog = false },
                            charas = charaChoices, selected = charaFilter, onSelect = { charaFilter = it }
                        ) { charaPicker(Modifier.fillMaxWidth()) }
                    },
                    category = {
                        com.example.wowagoodsproject.component.CategoryFilterDropdown(
                            expanded = showCategoryDialog, onDismiss = { showCategoryDialog = false },
                            categories = categoryChoices,
                            scopeGoods = { textMatched.filter { it.hasChara(charaFilter) } },
                            label = { DataTr.category(it, false) }, selected = categoryFilter, onSelect = { categoryFilter = it }
                        ) { categoryPicker(Modifier.fillMaxWidth()) }
                    }
                ) else FilterBar(
                    filterType = statusFilter,
                    onFilterChange = { statusFilter = it },
                    wishOnly = wishOnly,
                    onWishOnlyChange = { wishOnly = it },
                    goodsList = results,
                    selectionMode = selection.mode,
                    onToggleSelection = { selection.toggleMode() },
                    vertical = sideTabs,
                    selectionContent = { BulkSelectionSlot(bulk, vertical = sideTabs) }
                )
            }
        ) {
            BulkStatusArea {
                if (tabletPanel) com.example.wowagoodsproject.component.SelectionListHeader(
                    selectionMode = selection.mode, onToggleSelection = { selection.toggleMode() }, bulk = bulk
                )
                if (selection.mode && !sideTabs) BulkStatusButtons(bulk)
                when {
                    !hasFilter -> EmptyState(
                        icon = Icons.Default.Search,
                        title = tr(R.string.search_start),
                        message = tr(R.string.search_start_msg)
                    )
                    shown.isEmpty() -> EmptyState(
                        icon = Icons.Outlined.SearchOff,
                        title = tr(R.string.common_no_results),
                        message = tr(R.string.search_try_other)
                    )
                    // 보기 방식을 바꾸면 줌 애니메이션으로 넘긴다(ViewSwitchAnimation.kt)
                    else -> {
                    val groupedOfficial = remember(shownOfficial, seriesDates) { com.example.wowagoodsproject.component.groupBySeries(shownOfficial) { seriesDates[it.goodsSeries.trim()].orEmpty() } }
                    val groupedFan = remember(shownFan, seriesDates) { com.example.wowagoodsproject.component.groupBySeries(shownFan) { seriesDates[it.goodsSeries.trim()].orEmpty() } }
                    // 그리드/리스트를 바꿔도 보던 굿즈 자리를 이어 가고, 보유 상태 필터를 바꾸면 맨 위에서 새로 시작한다
                    val stateOf = com.example.wowagoodsproject.component.rememberGroupedSwitchStates(listOf(groupedOfficial, groupedFan), isGridMode, gridColumns, titled = true, resetKey = statusFilter to wishOnly)
                    com.example.wowagoodsproject.component.GridListSwitch(isGridMode) { grid ->
                        LazyColumn(modifier = Modifier.fillMaxSize(), state = stateOf(grid), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp).withBottomOverlap()) {
                            val onClick: (BetrayGoodsEntity) -> Unit = { g ->
                                if (selection.mode) selection.toggle(g.goodsId) else selectedId = if (selectedId == g.goodsId) null else g.goodsId
                            }
                            val selectedOf: (BetrayGoodsEntity) -> Boolean? = { g -> if (selection.mode) g.goodsId in selection.ids else null }
                            resultSection(tr(R.string.common_official), groupedOfficial, grid, gridColumns, { "official_${it.goodsId}" }, selectedOf, onClick, dateOf = { seriesDates[it.goodsSeries.trim()].orEmpty() })
                            resultSection(tr(R.string.common_fan), groupedFan, grid, gridColumns, { "fan_${it.goodsId}" }, selectedOf, onClick, dateOf = { seriesDates[it.goodsSeries.trim()].orEmpty() })
                        }
                    }
                    }
                }
            }
        }
    }
}
