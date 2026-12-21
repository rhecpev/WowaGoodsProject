package com.example.wowagoodsproject.screen.character

import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import androidx.compose.ui.platform.LocalContext
import com.example.wowagoodsproject.component.BulkStatusButtons
import com.example.wowagoodsproject.component.BulkSelectionSlot
import com.example.wowagoodsproject.component.BulkSelection
import com.example.wowagoodsproject.component.SubTabStrip
import com.example.wowagoodsproject.component.SidePanelLayout
import com.example.wowagoodsproject.component.BulkStatusArea
import com.example.wowagoodsproject.component.GridColumnsBar
import com.example.wowagoodsproject.component.rememberGridColumns
import com.example.wowagoodsproject.component.rememberGoodsSelection
import com.example.wowagoodsproject.component.swipeToChangeTab
import com.example.wowagoodsproject.component.purchaseInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.wowagoodsproject.component.ActiveFilter
import com.example.wowagoodsproject.component.ActiveFilterChips
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.EmptyState
import com.example.wowagoodsproject.component.FanGoodsListContent
import com.example.wowagoodsproject.component.FilterBar
import com.example.wowagoodsproject.component.FilterViewModel
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsDetailViewModel
import com.example.wowagoodsproject.component.GoodsListContent
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.ListModeViewModel
import com.example.wowagoodsproject.component.SearchField
import com.example.wowagoodsproject.component.SetGoodsDetailDialog
import com.example.wowagoodsproject.component.filterFanGoodsList
import com.example.wowagoodsproject.component.filterGoodsList
import com.example.wowagoodsproject.component.seriesOptions
import com.example.wowagoodsproject.component.GoodsFilterDialog
import com.example.wowagoodsproject.component.findSetGoods
import com.example.wowagoodsproject.component.getSetComponents
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.navigation.TopBarAction
import com.example.wowagoodsproject.ui.theme.AppStyles
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import com.example.wowagoodsproject.component.pageBase
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.example.wowagoodsproject.component.LocalGoodsListBackground
import com.example.wowagoodsproject.screen.home.HomeChara

@Composable
fun CharacterScreen(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: CharacterViewModel = viewModel(),
    detailViewModel: GoodsDetailViewModel = viewModel(),
    filterViewModel: FilterViewModel = viewModel(),
    listModeViewModel: ListModeViewModel = viewModel(),
    onNavigateToSeries: (String) -> Unit = {},
    /** 공식 굿즈의 시리즈로 옮겨 그 굿즈 상세를 띄운다(세트 창의 구성품 시리즈명). */
    onOpenGoodsInSeries: (GoodsEntity) -> Unit = { onNavigateToSeries(it.goodsSeries) },
    /** 비공식 굿즈의 시리즈 이름을 누르면 비공식 탭의 그 시리즈로 간다 */
    onNavigateToFanSeries: (String) -> Unit = {},
    /** 홈·마이페이지에서 캐릭터를 골라 들어왔을 때 그 화면으로 돌아간다. 없으면 뒤로 가기 화살표도 없다. */
    onBack: (() -> Unit)? = null,
    /** 선호 캐릭터 설정 화면 열기 */
    onOpenFavorites: () -> Unit = {},
    /** 카드 맨 위 공식 수집률 막대의 값 */
    favoriteCollectionViewModel: com.example.wowagoodsproject.screen.home.HomeViewModel = viewModel()
) {
    val allCharaCollection by favoriteCollectionViewModel.allCharas.collectAsState()
    val favoriteColorOrder by favoriteCollectionViewModel.colorOrder.collectAsState()
    val favoriteColorCharas by favoriteCollectionViewModel.charas.collectAsState()
    // 막대 색: 마이페이지·홈 보유 굿즈 게이지와 같은 캐릭터 색
    val favoriteColors by com.example.wowagoodsproject.component.rememberCharaColors(favoriteColorOrder, favoriteColorCharas)
    val charaList by viewModel.charaList.collectAsState()
    val lastChara by viewModel.selectedChara.collectAsState()
    val officialGoods by viewModel.officialGoods.collectAsState()
    val allSeriesGoods by viewModel.allSeriesGoods.collectAsState()
    val fanGoods by viewModel.fanGoods.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val selectedGoods by detailViewModel.selectedGoods.collectAsState()
    val filterType by filterViewModel.filterType.collectAsState()
    val wishOnly by filterViewModel.wishOnly.collectAsState()
    val isGridMode by listModeViewModel.isGridMode.collectAsState()
    val charaGoodsCountMap by viewModel.charaGoodsCountMap.collectAsState()
    val selectedCategoryFilter by filterViewModel.selectedCategoryFilter.collectAsState()
    val selectedSeriesFilter by filterViewModel.selectedSeriesFilter.collectAsState()

    var searching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showCategoryFilterDialog by remember { mutableStateOf(false) }
    var selectedSetGoods by remember { mutableStateOf<GoodsEntity?>(null) }
    var setDialogComponent by remember { mutableStateOf<GoodsEntity?>(null) }
    // 세트 창에서 상세로 넘어온 구성품: 목록을 그 굿즈 자리로 옮기고 반짝인다
    var jumpGoodsId by remember { mutableStateOf<Int?>(null) }

    val filteredCharaList = charaList
        .filter { DataTr.matches(it.charaNm, DataTr.chara(it.charaNm), searchQuery) }
        .sortedBy { it.charaNm }
    val favoriteCharas = filteredCharaList.favoritesInOrder()
    val otherCharas = filteredCharaList.filterNot { it.charaIsFavorite }
    // 보던 캐릭터가 검색에 걸리지 않으면 목록을 비운다. 검색을 지우면 다시 나온다.
    val selectedChara = lastChara?.takeIf { c -> filteredCharaList.any { it.charaNm == c.charaNm } }
    // 앱을 켜고 아직 고른 캐릭터가 없으면 최선호 캐릭터를 연다
    LaunchedEffect(charaList) {
        if (viewModel.selectedChara.value == null) charaList.favoritesInOrder().firstOrNull()?.let(viewModel::selectChara)
    }
    val stripState = rememberLazyListState()
    val header = rememberCharaHeaderState()
    // 검색 결과를 보거나 캐릭터를 새로 골라야 할 때, 다른 캐릭터로 바뀌었을 때는 아이콘 줄을 펼친다
    LaunchedEffect(searching, selectedChara?.charaNm) { header.expand() }

    val categoryList =
        (filterViewModel.applyFilter(officialGoods, filterType, wishOnly).second + filterViewModel.applyFilter(fanGoods, filterType, wishOnly).second)
            .map { it.category }
            .distinct()
            .filter { it.isNotEmpty() && it != CATEGORY_SET }
            .sorted()

    // 시리즈 탭에 보여 줄 값. 보유 상태 필터를 건 목록에서 뽑는다.
    val seriesList = seriesOptions(
        filterViewModel.applyFilter(officialGoods, filterType, wishOnly).second +
                filterViewModel.applyFilter(fanGoods, filterType, wishOnly).second
    )
    val filteredOfficialGoods = filterGoodsList(
        list = filterViewModel.applyFilter(officialGoods, filterType, wishOnly).second,
        categoryFilter = selectedCategoryFilter,
        seriesFilter = selectedSeriesFilter
    )

    val AllFilteredOfficialGoods = filterGoodsList(
        list = filterViewModel.applyFilter(officialGoods, filterType, wishOnly).first,
        categoryFilter = selectedCategoryFilter,
        seriesFilter = selectedSeriesFilter
    )

    val filteredFanGoods = filterFanGoodsList(
        list = filterViewModel.applyFilter(fanGoods, filterType, wishOnly).second,
        categoryFilter = selectedCategoryFilter,
        seriesFilter = selectedSeriesFilter
    )

    val AllFilteredFanGoods = filterFanGoodsList(
        list = filterViewModel.applyFilter(fanGoods, filterType, wishOnly).first,
        categoryFilter = selectedCategoryFilter,
        seriesFilter = selectedSeriesFilter
    )
    val gridColumns = rememberGridColumns(listModeViewModel, widthSizeClass)
    val isLandscape = widthSizeClass != WindowWidthSizeClass.Compact

    val context = LocalContext.current
    val selection = rememberGoodsSelection()
    // 공식/2차창작은 id 가 겹칠 수 있으니 탭을 옮기면 선택을 비운다.
    LaunchedEffect(selectedTab) { selection.clear() }

    LaunchedEffect(selectedChara?.charaNm) { selection.exit() }

    val closeSearch: () -> Unit = { searching = false; searchQuery = "" }
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    BackHandler(enabled = searching) { closeSearch() }
    // 나중에 등록한 BackHandler 가 먼저 받으므로, 선택 중이면 뒤로가기는 선택만 끝낸다.
    BackHandler(enabled = selection.mode) { selection.exit() }

    // 시리즈/카테고리 필터 팝업. 이미 한 캐릭터만 보는 화면이라 캐릭터 탭은 뺀다.
    if (showCategoryFilterDialog) {
        GoodsFilterDialog(
            widthSizeClass = widthSizeClass,
            charaList = emptyList(),
            categoryList = categoryList,
            selectedCharaFilter = null,
            selectedCategoryFilter = selectedCategoryFilter,
            onCharaSelect = {},
            onCategorySelect = { filterViewModel.setCategoryFilter(it) },
            onClearFilter = { filterViewModel.clearGoodsFilter() },
            onDismiss = { showCategoryFilterDialog = false },
            seriesList = seriesList,
            selectedSeriesFilter = selectedSeriesFilter,
            onSeriesSelect = { filterViewModel.setSeriesFilter(it) },
            showChara = false,
            // 이 캐릭터의 굿즈(보유 상태 필터 적용)에서만 대표 사진을 고른다.
            scopeGoods = filterViewModel.applyFilter(officialGoods, filterType, wishOnly).second +
                    filterViewModel.applyFilter(fanGoods, filterType, wishOnly).second
        )
    }

    // 세트 다이얼로그에서 상태를 바꿔도 아래에 깔린 굿즈 상세가 최신 값을 보여주도록 다시 조회한다.
    val displayedGoods = selectedGoods?.let { selected ->
        when (selected) {
            is GoodsEntity -> allSeriesGoods.find { it.goodsUid == selected.goodsUid } ?: selected
            is FanGoodsEntity -> fanGoods.find { it.fanGoodsId == selected.fanGoodsId } ?: selected
            else -> selected
        }
    }

    displayedGoods?.let { goods ->
        val officialGoods = goods as? GoodsEntity
        val fanGoods = goods as? FanGoodsEntity
        val parentSet = officialGoods?.let { findSetGoods(it, allSeriesGoods) }
        val setComponents = parentSet?.let { getSetComponents(it, allSeriesGoods) } ?: emptyList()
        GoodsDetailDialog(
            official = goods !is FanGoodsEntity,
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
            memo = (goods as? GoodsEntity)?.goodsMemo ?: (goods as? FanGoodsEntity)?.fanGoodsMemo
            ?: "",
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
            onToggleGotten = {
                officialGoods?.let { viewModel.toggleOfficialGotten(it) }
                fanGoods?.let { viewModel.toggleFanGotten(it) }
            },
            isPending = goods.status == GoodsStatus.PENDING,
            purchaseInfo = goods.purchaseInfo,
            quantity = goods.quantity,
            onQuantityChange = { q ->
                officialGoods?.let { viewModel.setOfficialQuantity(it, q) }
                fanGoods?.let { viewModel.setFanQuantity(it, q) }
            },
            onSavePendingInfo = { info ->
                officialGoods?.let { viewModel.saveOfficialPendingInfo(it, info) }
                fanGoods?.let { viewModel.saveFanPendingInfo(it, info) }
            },
            onSetPending = {
                officialGoods?.let { viewModel.setOfficialPending(it) }
                fanGoods?.let { viewModel.setFanPending(it) }
            },
            onEdit = fanGoods?.let { g -> { com.example.wowagoodsproject.screen.fan.FanEditRequest.open(g.fanGoodsId) } },
            onDelete = {},
            showDelete = false,
            onSeriesClick = { seriesName ->
                detailViewModel.dismissDialog()
                if (fanGoods != null) onNavigateToFanSeries(seriesName) else onNavigateToSeries(seriesName)
            }
        )
    }

    // 세트 굿즈 다이얼로그
    selectedSetGoods?.let { setGoods ->
        SetGoodsDetailDialog(
            setGoods = setGoods,
            components = getSetComponents(setGoods, allSeriesGoods),
            initialComponent = setDialogComponent,
            onDismiss = { selectedSetGoods = null; setDialogComponent = null },
            onToggleGotten = { component -> viewModel.toggleOfficialGotten(component) },
            onSetPending = { component -> viewModel.setOfficialPending(component) },
            onBulkSetStatus = { status ->
                viewModel.bulkSetOfficialStatus(setGoods, status)
                selectedSetGoods = null
                setDialogComponent = null
            },
            highlightChara = selectedChara?.charaNm,
            highlightCategory = selectedCategoryFilter,
            onSavePendingInfo = { component, info -> viewModel.saveOfficialPendingInfo(component, info) },
            onBulkSavePending = { info ->
                viewModel.bulkSetOfficialStatus(setGoods, GoodsStatus.PENDING, info)
                selectedSetGoods = null
                setDialogComponent = null
            },
            onQuantityChange = { component, q -> viewModel.setOfficialQuantity(component, q) },
            // 큰 사진의 상세 단추: 세트를 닫고 아래 굿즈 상세를 그 구성품으로 바꾼다.
            onOpenDetail = { component ->
                selectedSetGoods = null
                setDialogComponent = null
                detailViewModel.selectGoods(component)
                // 지금 목록에 있는 굿즈일 때만 옮긴다(필터로 빠져 있으면 그대로 둔다)
                jumpGoodsId = component.goodsUid.takeIf { id -> filteredOfficialGoods.any { it.goodsUid == id } }
            },
            // 태블릿 칸 보기에서 구성품 시리즈명: 세트를 닫고 그 구성품 상세를 띄운 채 시리즈로 옮겨 간다.
            onSeriesClick = { component ->
                selectedSetGoods = null
                setDialogComponent = null
                detailViewModel.dismissDialog()
                onOpenGoodsInSeries(component)
            }
        )
    }

    // 검색으로 목록이 잠깐 비어도 스크롤 자리를 남겨 둔다
    val listHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    // 고른 칸을 감싸 목록 위로 이어지는 선 색
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    // 목록은 화면 바탕이 그대로 비친다. 고정 시리즈 머리말만 굿즈가 비치지 않게, 그 높이쯤의 바탕 그라데이션 색으로 칠한다.
    val pageBase = MaterialTheme.colorScheme.pageBase
    val headerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.04f).compositeOver(pageBase)
    // 고른 캐릭터의 굿즈 목록
    val goodsCard: @Composable (Modifier) -> Unit = { modifier ->
        val chara = selectedChara
        // 다른 목록 화면처럼 둥근 모서리·바깥 여백 없이 화면 끝까지 잇는다.
        Column(modifier = modifier) {
            if (chara == null) {
                if (charaList.isEmpty()) EmptyState(icon = Icons.Default.SearchOff, title = tr(R.string.chara_empty))
                else EmptyState(icon = Icons.Default.TouchApp, title = tr(R.string.chara_touch_hint))
            } else CompositionLocalProvider(LocalGoodsListBackground provides headerColor) {
                val count = charaGoodsCountMap[chara.charaNm] ?: Pair(0, 0)
                CharaGauge(
                    allCharaCollection[chara.charaNm]
                        ?: HomeChara(chara, gotten = count.first, pending = 0, notGotten = count.second - count.first),
                    favoriteColors[chara.charaNm],
                    leading = { if (!isLandscape) header.DockSlot(tr(R.string.home_go_charas)) }
                )
                ActiveFilterChips(
                    filters = listOfNotNull(
                        selectedSeriesFilter?.let { ActiveFilter(it) { filterViewModel.setSeriesFilter(null) } },
                        selectedCategoryFilter?.let { ActiveFilter(it) { filterViewModel.setCategoryFilter(null) } }
                    )
                )

                // 다중 선택으로 고른 굿즈와 일괄 변경 동작. 보고 있는 탭(공식/2차창작)의 것만 다룬다.
                val pickedOfficial = selection.visible(filteredOfficialGoods) { it.goodsUid }
                val pickedFan = selection.visible(filteredFanGoods) { it.fanGoodsId }
                val bulk = if (selectedTab == 0) {
                    BulkSelection(
                        selectedItems = pickedOfficial,
                        allSelected = filteredOfficialGoods.isNotEmpty() && pickedOfficial.size == filteredOfficialGoods.size,
                        onSelectAll = { selection.selectAll(filteredOfficialGoods.map { it.goodsUid }) },
                        onClearSelection = { selection.clear() },
                        onApply = { status, edit ->
                            viewModel.applyOfficialStatus(pickedOfficial, status, edit)
                            selection.clear()
                        }
                    )
                } else {
                    BulkSelection(
                        selectedItems = pickedFan,
                        allSelected = filteredFanGoods.isNotEmpty() && pickedFan.size == filteredFanGoods.size,
                        onSelectAll = { selection.selectAll(filteredFanGoods.map { it.fanGoodsId }) },
                        onClearSelection = { selection.clear() },
                        onApply = { status, edit ->
                            viewModel.applyFanStatus(pickedFan, status, edit)
                            selection.clear()
                        }
                    )
                }
                listHolder.SaveableStateProvider("goods") {
                    // 가로 화면에서는 탭·필터를 왼쪽 세로 줄로 옮겨 목록이 쓸 높이를 넓힌다(필터 줄이 맨 왼쪽, 탭 줄이 그 오른쪽).
                    SidePanelLayout(
                        sidePanel = isLandscape,
                        tabs = {
                            // 다중 선택 중에는 탭을 못 바꾸게 막는다.
                            SubTabStrip(
                                tabs = listOf(tr(R.string.common_official_n, AllFilteredOfficialGoods.size), tr(R.string.common_fan_n, AllFilteredFanGoods.size)),
                                selectedIndex = selectedTab,
                                onSelect = { viewModel.setSelectedTab(it) },
                                vertical = isLandscape,
                                enabled = !selection.mode
                            )
                        },
                        panel = {
                            FilterBar(
                                filterType = filterType,
                                onFilterChange = { filterViewModel.setFilter(it) },
                                wishOnly = wishOnly,
                                onWishOnlyChange = filterViewModel::setWishOnly,
                                goodsList = if (selectedTab == 0) AllFilteredOfficialGoods else AllFilteredFanGoods,
                                selectionMode = selection.mode,
                                onToggleSelection = { selection.toggleMode() },
                                vertical = isLandscape,
                                // 다중 선택 중에는 잠긴 필터 칩 대신 그 자리에 선택 조작을 보여준다.
                                selectionContent = { BulkSelectionSlot(bulk, vertical = isLandscape) }
                            )
                        }
                    ) {
                        GridColumnsBar(listModeViewModel, widthSizeClass)
                        BulkStatusArea {
                            // 안내 줄은 필터 칩 자리에 있다. 가로 화면에서는 버튼도 왼쪽 줄 안에 있어 여기에 둘 것이 없다.
                            if (selection.mode && !isLandscape) BulkStatusButtons(bulk)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    // 다중 선택 중에는 탭을 못 바꾸게 막는다.
                                    .swipeToChangeTab(selectedTab, 2) { if (!selection.mode) viewModel.setSelectedTab(it) }
                            ) {
                                when (selectedTab) {
                                    0 -> {
                                        GoodsListContent(
                                            goods = filteredOfficialGoods,
                                            scrollResetKey = Triple(chara.charaNm, filterType, wishOnly),
                                            // 시험: 시리즈별로 묶어 머리말 아래 들여 써서 보여 준다
                                            groupBySeries = true,
                                            isGridMode = isGridMode,
                                            gridColumns = gridColumns,
                                            onGoodsClick = {
                                                if (selection.mode) selection.toggle(it.goodsUid) else detailViewModel.toggleGoods(it)
                                            },
                                            selectedIds = if (selection.mode) selection.ids else null,
                                            focusId = jumpGoodsId,
                                            onFocusShown = { jumpGoodsId = null },
                                            onToggleWish = { g -> com.example.wowagoodsproject.db.toggleGoodsWish(g) }
                                        )
                                    }

                                    1 -> {
                                        FanGoodsListContent(
                                            goods = filteredFanGoods,
                                            groupBySeries = true,
                                            scrollResetKey = Triple(chara.charaNm, filterType, wishOnly),
                                            isGridMode = isGridMode,
                                            gridColumns = gridColumns,
                                            onGoodsClick = {
                                                if (selection.mode) selection.toggle(it.fanGoodsId) else detailViewModel.toggleGoods(it)
                                            },
                                            selectedIds = if (selection.mode) selection.ids else null,
                                            onToggleWish = { g -> com.example.wowagoodsproject.db.toggleGoodsWish(g) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (searching) CharaSearchBar(searchQuery, { searchQuery = it }, closeSearch)
        else TopBar(
            title = tr(R.string.tab_by_chara),
            onBack = onBack,
            actions = {
                TopBarAction(
                    icon = Icons.Default.Search,
                    contentDescription = tr(R.string.filter_chara_search),
                    onClick = { searching = true }
                )
                if (selectedChara != null) {
                    TopBarAction(
                        icon = Icons.Default.FilterList,
                        contentDescription = tr(R.string.common_filter),
                        onClick = { showCategoryFilterDialog = true },
                        active = selectedCategoryFilter != null || selectedSeriesFilter != null
                    )
                    TopBarAction(
                        icon = if (isGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = tr(R.string.common_toggle_view),
                        onClick = { listModeViewModel.toggleGridMode() }
                    )
                }
            }
        )

        val swapButton: @Composable (Modifier) -> Unit = { m ->
            SwapArrowsButton(onClick = onOpenFavorites, contentDescription = tr(R.string.fav_chara_setting), size = 20.dp, modifier = m)
        }
        val strip: @Composable (Modifier) -> Unit = { m ->
            if (filteredCharaList.isEmpty() && charaList.isNotEmpty()) Text(
                text = tr(R.string.search_no_results_query, searchQuery),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = m.then(if (isLandscape) Modifier.width(CHARA_STRIP_WIDTH) else Modifier).padding(horizontal = 8.dp, vertical = 24.dp)
            ) else CharaStrip(
                favorites = favoriteCharas,
                others = otherCharas,
                selectedName = selectedChara?.charaNm,
                vertical = isLandscape,
                state = stripState,
                lineColor = lineColor,
                onPick = { picked ->
                    if (picked.charaNm != lastChara?.charaNm) {
                        // 다른 캐릭터에서 걸어 둔 필터·탭이 남지 않게 처음 상태로 연다
                        filterViewModel.resetAll()
                        viewModel.setSelectedTab(0)
                        viewModel.selectChara(picked)
                    }
                },
                modifier = m,
                header = header.takeIf { !isLandscape },
                lineOverflow = if (isLandscape) 0.dp else STRIP_SIDE_PADDING
            )
        }
        if (isLandscape) {
            Row(modifier = Modifier.fillMaxSize().padding(start = 8.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // 아이콘 줄 오른쪽 선을 단추 옆까지 이어 준다
                    Box(
                        modifier = Modifier.width(CHARA_STRIP_WIDTH).drawBehind {
                            val x = size.width - TAB_LINE.toPx() / 2
                            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), TAB_LINE.toPx())
                        },
                        contentAlignment = Alignment.Center
                    ) { swapButton(Modifier) }
                    strip(Modifier.weight(1f))
                }
                goodsCard(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().then(header.rootModifier())) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = header.headerModifier()) {
                        com.example.wowagoodsproject.component.SectionHeader(
                            title = tr(R.string.common_favorite_chara),
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                            afterCount = { swapButton(Modifier.padding(start = 2.dp)) }
                        )
                        strip(Modifier.padding(horizontal = STRIP_SIDE_PADDING))
                    }
                    goodsCard(Modifier.weight(1f).fillMaxWidth().nestedScroll(header.connection))
                }
                selectedChara?.let { header.Flying(it) }
            }
        }
    }
}

/** 세로 화면에서 아이콘 줄의 좌우 바깥 여백 */
private val STRIP_SIDE_PADDING = 12.dp

/** 상단 제목 자리의 캐릭터 이름 검색칸. 열리면 바로 입력할 수 있다. */
@Composable
private fun CharaSearchBar(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = tr(R.string.filter_chara_search),
            modifier = Modifier.weight(1f).focusRequester(focus)
        )
        TextButton(onClick = onClose) { ButtonLabel(tr(R.string.common_close)) }
    }
}

/** 공식 수집률: 막대 | %, 그 아래 보유/전체 */
@Composable
private fun CharaGauge(item: HomeChara, color: Color?, leading: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        com.example.wowagoodsproject.screen.home.CollectBar(item, color, 10.dp, Modifier.weight(1f), rounded = true)
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 46.dp)) {
            Text(
                // 버림: 다 모았을 때만 100%
                text = "${if (item.total > 0) item.gotten * 100 / item.total else 0}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (item.total > 0 && item.gotten == item.total) AppStyles.colorGotten else MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = "${item.gotten}/${item.total}",
                style = AppStyles.textCardSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
