package com.example.wowagoodsproject.screen.series

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import com.example.wowagoodsproject.component.BulkStatusButtons
import com.example.wowagoodsproject.component.BulkSelectionSlot
import com.example.wowagoodsproject.component.BulkSelection
import com.example.wowagoodsproject.component.SidePanelLayout
import com.example.wowagoodsproject.component.BulkStatusArea
import com.example.wowagoodsproject.component.SubTabLayout
import com.example.wowagoodsproject.component.GridColumnsBar
import com.example.wowagoodsproject.component.rememberGridColumns
import com.example.wowagoodsproject.component.rememberGoodsSelection
import com.example.wowagoodsproject.component.swipeToChangeTab
import com.example.wowagoodsproject.component.purchaseInfo
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material.icons.filled.Search
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.wowagoodsproject.component.pageBackground
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.component.ActiveFilter
import com.example.wowagoodsproject.component.ActiveFilterChips
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.CharaChoiceGrid
import com.example.wowagoodsproject.component.FilterBar
import com.example.wowagoodsproject.component.FilterDialogFrame
import com.example.wowagoodsproject.component.FilterType
import com.example.wowagoodsproject.component.FilterViewModel
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsDetailViewModel
import com.example.wowagoodsproject.component.GoodsFilterDialog
import com.example.wowagoodsproject.component.GoodsListContent
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.ListModeViewModel
import com.example.wowagoodsproject.component.SearchField
import com.example.wowagoodsproject.component.SetGoodsDetailDialog
import com.example.wowagoodsproject.component.filterGoodsList
import com.example.wowagoodsproject.component.findSetGoods
import com.example.wowagoodsproject.component.getSetComponents
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.navigation.TopBarAction
import com.example.wowagoodsproject.ui.theme.AppStyles
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun SeriesScreen(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: SeriesViewModel = viewModel(),
    filterViewModel: FilterViewModel = viewModel(),
    detailViewModel: GoodsDetailViewModel = viewModel(),
    listModeViewModel: ListModeViewModel = viewModel(),
    /**
     * 뒤로 가기(기기 뒤로·제목 줄 화살표)로 시리즈를 닫을 때. 받은 닫기 함수를 언제 부를지 정한다.
     * 다른 화면에서 시리즈를 열고 들어왔으면 그 화면으로 옮긴 뒤에 닫아, 떠나는 동안 시리즈 목록이 비치지 않게 한다.
     */
    onSeriesBack: ((close: () -> Unit) -> Unit)? = null,
    /** 시리즈 개수 바꾸기를 마쳤을 때(저장·취소): 마이페이지로 돌아간다 */
    onColumnsEditDone: () -> Unit = {}
) {
    val filteredList by viewModel.filteredSeriesList.collectAsState()
    // 한 줄에 놓는 시리즈 수(마이페이지 '시리즈 개수')
    // 마이페이지 '시리즈 개수'로 들어와 바꾸는 중이면 막대로 고른 개수를 바로 보여 준다(저장 전)
    val savedSeriesColumns by com.example.wowagoodsproject.component.SeriesColumns.count.collectAsState()
    val columnsEditing by com.example.wowagoodsproject.component.SeriesColumns.editing.collectAsState()
    val columnsDraft by com.example.wowagoodsproject.component.SeriesColumns.draft.collectAsState()
    val seriesColumns = if (columnsEditing) columnsDraft else savedSeriesColumns
    val selectedTab by viewModel.selectedTab.collectAsState()
    val allCharaList by viewModel.allCharaList.collectAsState()
    val selectedCharaFilter by viewModel.selectedCharaFilter.collectAsState()
    val selectedSeries by viewModel.selectedSeries.collectAsState()
    val seriesGoods by viewModel.seriesGoods.collectAsState()
    val filterType by filterViewModel.filterType.collectAsState()
    val wishOnly by filterViewModel.wishOnly.collectAsState()
    val selectedGoods by detailViewModel.selectedGoods.collectAsState()
    val isGridMode by listModeViewModel.isGridMode.collectAsState()
    val seriesCharaCountMap by viewModel.seriesCharaCountMap.collectAsState()
    val seriesList by viewModel.seriesList.collectAsState()
    val titleQuery by viewModel.titleQuery.collectAsState()
    val goodsFocus by viewModel.goodsFocus.collectAsState()

    val selectedGoodsCharaFilter by filterViewModel.selectedCharaFilter.collectAsState()
    val selectedGoodsCategoryFilter by filterViewModel.selectedCategoryFilter.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    val isLandscape = widthSizeClass != WindowWidthSizeClass.Compact
    var showCharaFilterDialog by remember { mutableStateOf(false) }
    var selectedSetGoods by remember { mutableStateOf<GoodsEntity?>(null) }
    var setDialogComponent by remember { mutableStateOf<GoodsEntity?>(null) }
    var showGoodsFilterDialog by remember { mutableStateOf(false) }
    // 검색어가 남아 있으면 시리즈 상세에서 돌아왔을 때도 검색창을 열어 둔다.
    var showTitleSearch by remember { mutableStateOf(titleQuery.isNotEmpty()) }
    val titleSearchFocus = remember { FocusRequester() }

    val sortedCharaList = allCharaList
        .sortedWith(compareByDescending<CharaEntity> { it.charaIsFavorite }.thenBy { it.charaNm })
        .filter { DataTr.matches(it.charaNm, DataTr.chara(it.charaNm), searchQuery) }

    val gridColumns = rememberGridColumns(listModeViewModel, widthSizeClass)

    val goodsCharaList = seriesGoods
        .flatMap { it.chara.split(",").map { c -> c.trim() } }
        .distinct()
        .filter { it.isNotEmpty() }
        .sortedWith(
            compareByDescending<String> { charaNm -> allCharaList.find { it.charaNm == charaNm }?.charaIsFavorite == true }
                .thenBy { it }
        )
    val goodsCategoryList = seriesGoods
        .map { it.category }
        .distinct()
        .filter { it.isNotEmpty() && it != CATEGORY_SET }
        .sorted()

    val filteredGoods = filterGoodsList(
        list = filterViewModel.applyFilter(seriesGoods, filterType, wishOnly).second,
        charaFilter = selectedGoodsCharaFilter,
        categoryFilter = selectedGoodsCategoryFilter
    )
    val AllSeriesGoods = filterGoodsList(
        list = filterViewModel.applyFilter(seriesGoods, filterType, wishOnly).first,
        charaFilter = selectedGoodsCharaFilter,
        categoryFilter = selectedGoodsCategoryFilter
    )

    val context = LocalContext.current
    val selection = rememberGoodsSelection()

    val focusGoodsId = goodsFocus?.findIn(filteredGoods)?.goodsUid
    // 시리즈 굿즈를 다 읽었는데도 못 찾으면(원본에서 삭제된 굿즈 등) 강조를 포기한다.
    // 효과 안에서 seriesGoods 를 다시 읽으면 위의 focusGoodsId 보다 새 값이 읽혀 아직 찾기 전인데 지워질 수 있어,
    // 같은 화면 그리기에서 계산한 값끼리 비교한다.
    val focusGoodsLoaded = goodsFocus?.let { focus ->
        seriesGoods.isNotEmpty() && seriesGoods.all { it.series == focus.series }
    } == true
    LaunchedEffect(goodsFocus, focusGoodsId, focusGoodsLoaded) {
        if (goodsFocus != null && focusGoodsId == null && focusGoodsLoaded) viewModel.clearGoodsFocus()
    }

    val closeSeries: () -> Unit = {
        selection.exit()
        viewModel.clearSelectedSeries()
        filterViewModel.setFilter(FilterType.ALL)
        filterViewModel.clearGoodsFilter()
    }
    val backFromSeries: () -> Unit = {
        onSeriesBack?.invoke(closeSeries) ?: closeSeries()
    }

    // 하단 메뉴를 다시 눌러 시리즈 목록으로 돌아온 경우에도 다중 선택을 끝낸다.
    LaunchedEffect(selectedSeries == null) { if (selectedSeries == null) selection.exit() }

    BackHandler(enabled = selectedSeries != null) { backFromSeries() }
    // 나중에 등록한 BackHandler 가 먼저 받으므로, 선택 중이면 뒤로가기는 선택만 끝낸다.
    BackHandler(enabled = selection.mode) { selection.exit() }

    // 세트 다이얼로그에서 상태를 바꿔도 아래에 깔린 굿즈 상세가 최신 값을 보여주도록 다시 조회한다.
    val displayedGoods = selectedGoods?.let { selected ->
        (selected as? GoodsEntity)?.let { sel -> seriesGoods.find { it.goodsUid == sel.goodsUid } } ?: selected
    }

    displayedGoods?.let { goods ->
        val officialGoods = goods as? GoodsEntity
        val parentSet = officialGoods?.let { findSetGoods(it, seriesGoods) }
        val setComponents = parentSet?.let { getSetComponents(it, seriesGoods) } ?: emptyList()
        GoodsDetailDialog(
            itemKey = com.example.wowagoodsproject.component.goodsIdentity(goods),
            imgPath = goods.imgPath,
            series = goods.series,
            chara = goods.chara,
            category = goods.category,
            price = goods.price,
            isGotten = goods.isGotten,
            goodsStatus = goods.status,
            isWish = goods.isWish,
            onToggleWish = { com.example.wowagoodsproject.db.toggleGoodsWish(goods) },
            isExcluded = goods.isExcluded,
            onToggleExcluded = { com.example.wowagoodsproject.db.toggleGoodsExcluded(goods) },
            extraPurchase = com.example.wowagoodsproject.db.extraPurchaseOf(goods),
            onSetStatus = { s -> com.example.wowagoodsproject.db.setGoodsStatus(goods, s) },
            memo = (goods as? GoodsEntity)?.goodsMemo ?: "",
            categoryTr = goods.categoryTr,
            memoTr = goods.memoTr,
            priceTr = goods.priceTr,
            setGoods = parentSet,
            setComponentTotal = setComponents.size,
            setComponentGotten = setComponents.count { it.isGotten },
            onSetClick = {
                setDialogComponent = officialGoods
                selectedSetGoods = parentSet
            },
            onDismiss = { detailViewModel.dismissDialog() },
            // 상태를 바꿔도 시트를 닫지 않고 바뀐 값을 바로 보여준다.
            onToggleGotten = { officialGoods?.let { viewModel.toggleGotten(it) } },
            onSetPending = { officialGoods?.let { viewModel.setPending(it) } },
            isPending = (goods as? GoodsEntity)?.status == GoodsStatus.PENDING,
            purchaseInfo = goods.purchaseInfo,
            onSavePendingInfo = officialGoods?.let { og -> { info -> viewModel.savePendingInfo(og, info) } },
            quantity = goods.quantity,
            onQuantityChange = officialGoods?.let { og -> { q -> viewModel.setQuantity(og, q) } },
            onDelete = {},
            showDelete = false,
            onSeriesClick = { seriesName ->
                detailViewModel.dismissDialog()
                val series = seriesList.find { it.seriesNm == seriesName }
                // 다른 시리즈로 옮겨 가면 지금 시리즈에 걸어 둔 필터·선택은 푼다.
                if (series != null && series.seriesNm != selectedSeries?.seriesNm) {
                    selection.exit()
                    filterViewModel.setFilter(FilterType.ALL)
                    filterViewModel.clearGoodsFilter()
                    viewModel.selectSeries(series)
                }
            }
        )
    }

    selectedSetGoods?.let { setGoods ->
        SetGoodsDetailDialog(
            setGoods = setGoods,
            components = getSetComponents(setGoods, seriesGoods),
            initialComponent = setDialogComponent,
            onDismiss = { selectedSetGoods = null; setDialogComponent = null },
            onToggleGotten = { component -> viewModel.toggleGotten(component) },
            onSetPending = { component -> viewModel.setPending(component) },
            onBulkSetStatus = { status ->
                viewModel.bulkSetStatus(setGoods, status)
                selectedSetGoods = null
                setDialogComponent = null
            },
            highlightChara = selectedGoodsCharaFilter,
            highlightCategory = selectedGoodsCategoryFilter,
            onSavePendingInfo = { component, info -> viewModel.savePendingInfo(component, info) },
            onBulkSavePending = { info ->
                viewModel.bulkSetStatus(setGoods, GoodsStatus.PENDING, info)
                selectedSetGoods = null
                setDialogComponent = null
            },
            onQuantityChange = { component, q -> viewModel.setQuantity(component, q) },
            // 태블릿 칸 보기에서 구성품 시리즈명: 세트를 닫고 그 구성품 상세만 남긴다(구성품은 지금 시리즈 안이다).
            onSeriesClick = { component ->
                selectedSetGoods = null
                setDialogComponent = null
                detailViewModel.selectGoods(component)
            }
        )
    }

    // 시리즈 목록용 캐릭터 필터 팝업
    if (showCharaFilterDialog) {
        FilterDialogFrame(
            title = tr(R.string.series_find_by_chara),
            onDismiss = { showCharaFilterDialog = false },
            onClear = if (selectedCharaFilter != null) {
                { viewModel.setCharaFilter(null); showCharaFilterDialog = false }
            } else null
        ) {
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = tr(R.string.filter_chara_search)
            )
            Spacer(modifier = Modifier.height(12.dp))
            CharaChoiceGrid(
                charas = sortedCharaList,
                selectedName = selectedCharaFilter?.charaNm,
                onSelect = { chara ->
                    viewModel.setCharaFilter(if (selectedCharaFilter?.charaNm == chara.charaNm) null else chara)
                    showCharaFilterDialog = false
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // 굿즈용 통합 필터 팝업
    if (showGoodsFilterDialog) {
        GoodsFilterDialog(
            widthSizeClass = widthSizeClass,
            charaList = allCharaList.filter { chara -> goodsCharaList.contains(chara.charaNm) },
            categoryList = goodsCategoryList,
            selectedCharaFilter = selectedGoodsCharaFilter,
            selectedCategoryFilter = selectedGoodsCategoryFilter,
            onCharaSelect = { filterViewModel.setCharaFilter(it) },
            onCategorySelect = { filterViewModel.setCategoryFilter(it) },
            onClearFilter = { filterViewModel.clearGoodsFilter() },
            onDismiss = { showGoodsFilterDialog = false },
            // 이 시리즈의 굿즈에서만 카테고리 대표 사진을 고른다.
            scopeGoods = seriesGoods
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
        val series = selectedSeries
        if (series != null) {
            TopBar(
                title = DataTr.series(series.seriesNm),
                subtitle = listOf(series.seriesDate, DataTr.country(series.seriesCountry))
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                onBack = backFromSeries,
                actions = {
                    TopBarAction(
                        icon = Icons.Default.FilterList,
                        contentDescription = tr(R.string.common_filter),
                        onClick = { showGoodsFilterDialog = true },
                        active = selectedGoodsCharaFilter != null || selectedGoodsCategoryFilter != null
                    )
                    TopBarAction(
                        icon = if (isGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = tr(R.string.common_toggle_view),
                        onClick = { listModeViewModel.toggleGridMode() }
                    )
                }
            )
            ActiveFilterChips(
                filters = listOfNotNull(
                    selectedGoodsCharaFilter?.let { ActiveFilter(it) { filterViewModel.setCharaFilter(null) } },
                    selectedGoodsCategoryFilter?.let { ActiveFilter(it) { filterViewModel.setCategoryFilter(null) } }
                ),
                onClearAll = { filterViewModel.clearGoodsFilter() }
            )
            // 다중 선택으로 고른 굿즈와 일괄 변경 동작
            val picked = selection.visible(filteredGoods) { it.goodsUid }
            val bulk = BulkSelection(
                selectedItems = picked,
                allSelected = filteredGoods.isNotEmpty() && picked.size == filteredGoods.size,
                onSelectAll = { selection.selectAll(filteredGoods.map { it.goodsUid }) },
                onClearSelection = { selection.clear() },
                onApply = { status, edit ->
                    viewModel.applyStatus(picked, status, edit)
                    selection.clear()
                }
            )
            val statusFilter: @Composable () -> Unit = {
                FilterBar(
                    filterType = filterType,
                    onFilterChange = { filterViewModel.setFilter(it) },
                    wishOnly = wishOnly,
                    onWishOnlyChange = filterViewModel::setWishOnly,
                    goodsList = AllSeriesGoods,
                    selectionMode = selection.mode,
                    onToggleSelection = { selection.toggleMode() },
                    vertical = isLandscape,
                    // 다중 선택 중에는 잠긴 필터 칩 대신 그 자리에 선택 조작을 보여준다.
                    selectionContent = { BulkSelectionSlot(bulk, vertical = isLandscape) }
                )
            }
            val goodsArea: @Composable () -> Unit = {
                GridColumnsBar(listModeViewModel, widthSizeClass)
                BulkStatusArea {
                    // 안내 줄은 필터 칩 자리에 있다. 가로 화면에서는 버튼도 왼쪽 줄 안에 있어 여기에 둘 것이 없다.
                    if (selection.mode && !isLandscape) BulkStatusButtons(bulk)
                    GoodsListContent(
                        goods = filteredGoods,
                        scrollResetKey = filterType to wishOnly,
                        isGridMode = isGridMode,
                        gridColumns = gridColumns,
                        onGoodsClick = {
                            if (selection.mode) selection.toggle(it.goodsUid) else detailViewModel.toggleGoods(it)
                        },
                        selectedIds = if (selection.mode) selection.ids else null,
                        focusId = focusGoodsId,
                        onFocusShown = { viewModel.clearGoodsFocus() },
                        onToggleWish = { g -> com.example.wowagoodsproject.db.toggleGoodsWish(g) }
                    )
                }
            }
            // 가로 화면에서는 상태 필터를 왼쪽에 세로로 세워 목록이 쓸 높이를 넓힌다.
            SidePanelLayout(sidePanel = isLandscape, panel = statusFilter, content = goodsArea)
        } else Column(modifier = Modifier.fillMaxSize().pageBackground()) {
            // 홈과 같은 구분선 없는 머리 줄. 바탕이 본문과 이어진다.
            com.example.wowagoodsproject.component.PageHeader(
                title = tr(R.string.common_official),
                actions = {
                    TopBarAction(
                        icon = Icons.Default.Search,
                        contentDescription = tr(R.string.series_title_search),
                        onClick = {
                            // 닫을 때는 검색어도 지워서 보이지 않는 조건이 남지 않게 한다.
                            if (showTitleSearch) viewModel.setTitleQuery("")
                            showTitleSearch = !showTitleSearch
                        },
                        active = showTitleSearch || titleQuery.isNotEmpty()
                    )
                    TopBarAction(
                        icon = Icons.Default.FilterList,
                        contentDescription = tr(R.string.series_chara_filter),
                        onClick = { showCharaFilterDialog = true },
                        active = selectedCharaFilter != null
                    )
                }
            )
            if (showTitleSearch) {
                SearchField(
                    query = titleQuery,
                    onQueryChange = { viewModel.setTitleQuery(it) },
                    placeholder = tr(R.string.series_title_search),
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .focusRequester(titleSearchFocus)
                )
                // 아이콘을 눌러 막 열었을 때만 바로 입력할 수 있게 포커스를 준다.
                LaunchedEffect(Unit) {
                    if (titleQuery.isEmpty()) titleSearchFocus.requestFocus()
                }
            }
            ActiveFilterChips(
                filters = listOfNotNull(
                    selectedCharaFilter?.let { ActiveFilter(it.charaNm) { viewModel.setCharaFilter(null) } }
                )
            )
            // 가로 화면에서는 나라 탭을 왼쪽에 세로로 쌓아 목록이 쓸 높이를 넓힌다.
            SubTabLayout(
                tabs = viewModel.countries.map { if (it == "전체") tr(R.string.common_all) else DataTr.country(it) },
                selectedIndex = selectedTab,
                onSelect = { viewModel.setSelectedTab(it) },
                vertical = isLandscape,
                modifier = Modifier
                    .fillMaxSize()
                    .swipeToChangeTab(selectedTab, viewModel.countries.size) { viewModel.setSelectedTab(it) },
                tabTextStyle = MaterialTheme.typography.labelSmall,
                fitHorizontally = true
            ) {
                if (filteredList.isEmpty()) {
                    // 바탕을 칠하지 않아 화면 그라데이션과 이어지고, 빈 화면은 공통 안내 모양을 쓴다
                    com.example.wowagoodsproject.component.EmptyState(
                        icon = if (titleQuery.isNotBlank()) Icons.Default.SearchOff else Icons.Outlined.CollectionsBookmark,
                        title = if (titleQuery.isNotBlank()) tr(R.string.search_no_results_query, titleQuery.trim()) else tr(R.string.series_none)
                    )
                } else {
                    val tabScrollPositions by viewModel.tabScrollPositions.collectAsState()

                    key(selectedTab) {
                        val currentTabPosition = tabScrollPositions[selectedTab] ?: Pair(0, 0)
                        val listState = rememberLazyListState(
                            initialFirstVisibleItemIndex = currentTabPosition.first,
                            initialFirstVisibleItemScrollOffset = currentTabPosition.second
                        )

                        LaunchedEffect(Unit) {
                            snapshotFlow {
                                Pair(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                            }
                                .distinctUntilChanged()
                                .collect { (index, offset) ->
                                    viewModel.saveTabScrollPosition(selectedTab, index, offset)
                                }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(com.example.wowagoodsproject.component.seriesGridGap(seriesColumns))
                        ) {
                            // 두 개 이상이면 사진 위주의 작은 카드를 한 줄에 여럿
                            if (seriesColumns > 1) items(filteredList.chunked(seriesColumns)) { row ->
                                com.example.wowagoodsproject.component.SeriesGridRow(row, seriesColumns) { series ->
                                    com.example.wowagoodsproject.component.SeriesCompactCard(
                                        title = DataTr.series(series.seriesNm),
                                        info = listOf(series.seriesDate, DataTr.country(series.seriesCountry)).filter { it.isNotBlank() }.joinToString(" · "),
                                        image = series.seriesUrl.ifEmpty { null },
                                        columns = seriesColumns,
                                        onClick = {
                                            if (!columnsEditing) {
                                                viewModel.saveScrollPosition(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                                                viewModel.selectSeries(series)
                                            }
                                        }
                                    )
                                }
                            } else itemsIndexed(filteredList) { index, series ->
                                val charas = viewModel.getCharasForSeries(series)
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        if (!columnsEditing) {
                                            viewModel.saveScrollPosition(
                                                listState.firstVisibleItemIndex,
                                                listState.firstVisibleItemScrollOffset
                                            )
                                            viewModel.selectSeries(series)
                                        }
                                    },
                                    // 둥근 카드: 옅은 반투명 면 + 가는 테두리(홈 카드와 같다)
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ) {
                                    if (isLandscape) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(200.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.5f)
                                                    .fillMaxHeight()
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = series.seriesUrl.ifEmpty { null }),
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Fit
                                                )
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(AppStyles.paddingMedium)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = DataTr.series(series.seriesNm),
                                                        style = AppStyles.textCardTitle
                                                    )
                                                    Text(
                                                        text = listOf(series.seriesDate, DataTr.country(series.seriesCountry)).filter { it.isNotBlank() }.joinToString(" · "),
                                                        style = AppStyles.textCardSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                                                HorizontalDivider()
                                                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                                                if (charas.isEmpty()) {
                                                    Text(
                                                        text = tr(R.string.series_no_charas),
                                                        style = AppStyles.textCardSmall
                                                    )
                                                } else {
                                                    LazyRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(
                                                            AppStyles.paddingMedium
                                                        )
                                                    ) {
                                                        val sortedCharas =
                                                            charas.sortedWith(favoriteFirst)
                                                        items((sortedCharas.size + 1) / 2) { index ->
                                                            Column(
                                                                verticalArrangement = Arrangement.spacedBy(
                                                                    AppStyles.paddingSmall
                                                                )
                                                            ) {
                                                                val charaTop =
                                                                    sortedCharas.getOrNull(index * 2)
                                                                if (charaTop != null) {
                                                                    val count =
                                                                        seriesCharaCountMap["${series.seriesNm}|${charaTop.charaNm}"]
                                                                            ?: Pair(0, 0)
                                                                    SeriesCharaChip(chara = charaTop, count = count, horizontal = true)
                                                                }
                                                                val charaBottom =
                                                                    sortedCharas.getOrNull(index * 2 + 1)
                                                                if (charaBottom != null) {
                                                                    val count =
                                                                        seriesCharaCountMap["${series.seriesNm}|${charaBottom.charaNm}"]
                                                                            ?: Pair(0, 0)
                                                                    SeriesCharaChip(chara = charaBottom, count = count, horizontal = true)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Column {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(200.dp)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = series.seriesUrl.ifEmpty { null }),
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            Column(modifier = Modifier.padding(AppStyles.paddingMedium)) {
                                                // 이름 · (달력) 날짜 · 나라, 오른쪽에 들어가는 화살표
                                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = DataTr.series(series.seriesNm),
                                                            style = AppStyles.textCardTitle,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(
                                                                Icons.Default.CalendarToday,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = listOf(series.seriesDate, DataTr.country(series.seriesCountry)).filter { it.isNotBlank() }.joinToString(" · "),
                                                                style = AppStyles.textCardSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                                                HorizontalDivider()
                                                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                                                if (charas.isEmpty()) {
                                                    Text(
                                                        text = tr(R.string.series_no_charas),
                                                        style = AppStyles.textCardSmall
                                                    )
                                                } else {
                                                    LazyRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(
                                                            AppStyles.paddingMedium
                                                        )
                                                    ) {
                                                        items(charas.sortedWith(favoriteFirst)) { chara ->
                                                            val count =
                                                                seriesCharaCountMap["${series.seriesNm}|${chara.charaNm}"]
                                                                    ?: Pair(0, 0)
                                                            SeriesCharaChip(chara = chara, count = count, horizontal = false)
                                                        }
                                                        if (charas.size == 1) {
                                                            item { Spacer(modifier = Modifier.weight(1f)) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    // 하단 메뉴 자리(MainScreen 이 숨긴다)에 개수 막대와 저장·취소 줄
    if (columnsEditing) com.example.wowagoodsproject.component.SeriesColumnsBar(onDone = onColumnsEditDone)
    }
}

/** 선호 캐릭터를 정해 둔 우선순위대로 먼저, 나머지는 원래 순서(안정 정렬)대로. */
private val favoriteFirst: Comparator<CharaEntity> =
    compareByDescending<CharaEntity> { it.charaIsFavorite }
        .thenBy { if (it.charaIsFavorite) it.charaFavoriteOrder else 0 }

/** 시리즈 카드 안의 캐릭터 한 칸([CharaChip]): 사진 · 이름 · (보유/전체) */
@Composable
private fun SeriesCharaChip(chara: CharaEntity, count: Pair<Int, Int>, horizontal: Boolean) =
    com.example.wowagoodsproject.component.CharaChip(chara.charaNm, chara.charaUrl, chara.charaIsFavorite, count, horizontal)
