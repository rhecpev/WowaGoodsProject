package com.example.wowagoodsproject.screen.character

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.component.ActiveFilter
import com.example.wowagoodsproject.component.ActiveFilterChips
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.EmptyState
import com.example.wowagoodsproject.component.softCardPart
import com.example.wowagoodsproject.component.FanGoodsListContent
import com.example.wowagoodsproject.component.FilterBar
import com.example.wowagoodsproject.component.LineTab
import com.example.wowagoodsproject.component.FilterType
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
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.navigation.TopBarAction
import com.example.wowagoodsproject.ui.theme.AppStyles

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
    /** 있으면 캐릭터 목록 위 제목 줄에 뒤로 가기 화살표(홈에서 들어왔을 때) */
    onBack: (() -> Unit)? = null,
    /**
     * 뒤로 가기(기기 뒤로·제목 줄 화살표)로 캐릭터를 닫을 때. 받은 닫기 함수를 언제 부를지 정한다.
     * 홈·마이페이지에서 연 캐릭터면 그 화면으로 옮긴 뒤에 닫아, 떠나는 동안 캐릭터 목록이 비치지 않게 한다.
     */
    onCharaBack: ((close: () -> Unit) -> Unit)? = null,
    /** 목록 맨 위 선호 캐릭터 공식 수집률 카드(예전 홈 묶음)의 값 */
    favoriteCollectionViewModel: com.example.wowagoodsproject.screen.home.HomeViewModel = viewModel()
) {
    val allCharaCollection by favoriteCollectionViewModel.allCharas.collectAsState()
    val favoriteColorOrder by favoriteCollectionViewModel.colorOrder.collectAsState()
    val favoriteColorCharas by favoriteCollectionViewModel.charas.collectAsState()
    // 막대 색: 마이페이지·홈 보유 굿즈 게이지와 같은 캐릭터 색
    val favoriteColors by com.example.wowagoodsproject.component.rememberCharaColors(favoriteColorOrder, favoriteColorCharas)
    val charaList by viewModel.charaList.collectAsState()
    val selectedChara by viewModel.selectedChara.collectAsState()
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

    var searchQuery by remember { mutableStateOf("") }
    var showCategoryFilterDialog by remember { mutableStateOf(false) }
    var selectedSetGoods by remember { mutableStateOf<GoodsEntity?>(null) }
    var setDialogComponent by remember { mutableStateOf<GoodsEntity?>(null) }

    val filteredCharaList = charaList
        .filter { DataTr.matches(it.charaNm, DataTr.chara(it.charaNm), searchQuery) }
        .sortedBy { it.charaNm }
    // 선호 캐릭터는 사용자가 정한 우선순위대로, 나머지는 이름순.
    val favoriteCharas = filteredCharaList.filter { it.charaIsFavorite }
        .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })
    val otherCharas = filteredCharaList.filterNot { it.charaIsFavorite }
    // 전체 선호 순서(이름). 번호는 검색으로 일부만 보여도 이 전체 순서 기준이다.
    val allFavoriteNames = charaList.filter { it.charaIsFavorite }
        .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })
        .map { it.charaNm }

    val charaGridState = rememberLazyGridState()
    var showFavoriteOrder by remember { mutableStateOf(false) }
    if (showFavoriteOrder) {
        FavoriteOrderDialog(
            favorites = charaList.filter { it.charaIsFavorite }
                .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm }),
            onSave = { viewModel.reorderFavorites(it) },
            onDismiss = { showFavoriteOrder = false }
        )
    }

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

    val closeChara: () -> Unit = {
        selection.exit()
        viewModel.clearSelectedChara()
        viewModel.setSelectedTab(0)
        filterViewModel.setFilter(FilterType.ALL)
        filterViewModel.clearGoodsFilter()
    }

    // 하단 메뉴를 다시 눌러 캐릭터 목록으로 돌아온 경우에도 다중 선택을 끝낸다.
    LaunchedEffect(selectedChara == null) {
        if (selectedChara == null) {
            selection.exit()
        }
    }

    val backFromChara: () -> Unit = {
        onCharaBack?.invoke(closeChara) ?: closeChara()
    }
    BackHandler(enabled = selectedChara != null) { backFromChara() }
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
            // 태블릿 칸 보기에서 구성품 시리즈명: 세트를 닫고 그 구성품 상세를 띄운 채 시리즈로 옮겨 간다.
            onSeriesClick = { component ->
                selectedSetGoods = null
                setDialogComponent = null
                detailViewModel.dismissDialog()
                onOpenGoodsInSeries(component)
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        val chara = selectedChara
        if (chara == null) {
            TopBar(title = tr(R.string.tab_by_chara), onBack = onBack)

            // 가로 화면에서는 이름 검색을 왼쪽 세로 줄로 옮겨 목록이 쓸 높이를 넓힌다.
            SidePanelLayout(
                sidePanel = isLandscape,
                panelWidth = CHARA_SEARCH_PANEL_WIDTH,
                panel = {
                    Column(
                        modifier = Modifier.padding(horizontal = if (isLandscape) 8.dp else 16.dp, vertical = 8.dp)
                    ) {
                        SearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = if (isLandscape) tr(R.string.chara_name_search_short) else tr(R.string.filter_chara_search)
                        )
                    }
                }
            ) {
                if (filteredCharaList.isEmpty()) {
                    when {
                        searchQuery.isNotEmpty() -> EmptyState(
                            icon = Icons.Default.SearchOff,
                            title = tr(R.string.search_no_results_query, searchQuery)
                        )
                        else -> EmptyState(icon = Icons.Default.SearchOff, title = tr(R.string.chara_empty))
                    }
                } else {
                    // 선호/그 외가 섞여 있을 때만 구역 제목을 단다.
                    val showSections = favoriteCharas.isNotEmpty() && otherCharas.isNotEmpty()
                    LazyVerticalGrid(
                        // 리스트형 한 줄 카드. 가로 화면도 한 줄에 하나만 둬 선호 순서를 위에서 아래로 읽게 한다.
                        columns = GridCells.Fixed(1),
                        state = charaGridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 선호가 둘 이상이면 제목 옆 ⇄ 로 순서 바꾸기 창을 연다(그 외 구역이 없어도 제목을 단다).
                        val canReorderFavorites = allFavoriteNames.size >= 2 && favoriteCharas.isNotEmpty()
                        if (showSections || canReorderFavorites) sectionHeader(tr(R.string.common_favorite_chara), favoriteCharas.size) {
                            if (canReorderFavorites) SwapArrowsButton(
                                onClick = { showFavoriteOrder = true },
                                contentDescription = tr(R.string.chara_reorder_open),
                                size = 20.dp,
                                modifier = Modifier.padding(start = 2.dp)
                            )
                        }
                        // 순서는 제목 옆 ⇄ 창에서 바꾼다(목록에서 끌어 바꾸지 않는다). 둘 이상이면 순위 번호를 단다.
                        itemsIndexed(favoriteCharas, key = { _, it -> it.charaNm }) { index, item ->
                            CharaCard(
                                chara = item,
                                stats = allCharaCollection[item.charaNm],
                                color = favoriteColors[item.charaNm],
                                first = index == 0,
                                last = index == favoriteCharas.lastIndex,
                                onClick = { viewModel.selectChara(item) },
                                onToggleFavorite = { viewModel.toggleFavorite(item) },
                                orderNumber = if (allFavoriteNames.size >= 2) allFavoriteNames.indexOf(item.charaNm) + 1 else null
                            )
                        }
                        if (showSections) sectionHeader(tr(R.string.chara_other), otherCharas.size)
                        itemsIndexed(otherCharas, key = { _, it -> it.charaNm }) { index, item ->
                            CharaCard(
                                chara = item,
                                stats = allCharaCollection[item.charaNm],
                                color = favoriteColors[item.charaNm],
                                first = index == 0,
                                last = index == otherCharas.lastIndex,
                                onClick = { viewModel.selectChara(item) },
                                onToggleFavorite = { viewModel.toggleFavorite(item) }
                            )
                        }
                    }
                }
            }
        } else {
            val count = charaGoodsCountMap[chara.charaNm] ?: Pair(0, 0)

            TopBar(
                title = DataTr.chara(chara.charaNm),
                subtitle = tr(R.string.chara_official_owned, count.first, count.second),
                onBack = backFromChara,
                actions = {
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
                                    scrollResetKey = filterType to wishOnly,
                                    // 시험: 시리즈별로 묶어 머리말 아래 들여 써서 보여 준다
                                    groupBySeries = true,
                                    isGridMode = isGridMode,
                                    gridColumns = gridColumns,
                                    onGoodsClick = {
                                        if (selection.mode) selection.toggle(it.goodsUid) else detailViewModel.toggleGoods(it)
                                    },
                                    selectedIds = if (selection.mode) selection.ids else null,
                                    onToggleWish = { g -> com.example.wowagoodsproject.db.toggleGoodsWish(g) }
                                )
                            }

                            1 -> {
                                FanGoodsListContent(
                                    goods = filteredFanGoods,
                                    groupBySeries = true,
                                    scrollResetKey = filterType to wishOnly,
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

/** 가로 화면에서 이름 검색창과 전체/선호 버튼을 세우는 줄의 폭 */
private val CHARA_SEARCH_PANEL_WIDTH = 176.dp

private fun LazyGridScope.sectionHeader(title: String, count: Int, afterCount: @Composable RowScope.() -> Unit = {}) {
    item(key = "__header_$title", span = { GridItemSpan(maxLineSpan) }) {
        // 홈 묶음 머리말과 같은 모양(강조 막대 + 굵은 제목 + 개수)
        com.example.wowagoodsproject.component.SectionHeader(
            title = title,
            count = count,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
            afterCount = afterCount
        )
    }
}

/**
 * 캐릭터 목록의 한 줄(선호 캐릭터 수집 현황과 같은 모양).
 * (선호면 ≡ 손잡이 + 순서 번호) + 사진 | 이름 · 선호 하트, 막대, 점선, 보유 · 구매예정 · 미보유 · 수집제외 수 | %
 */
@Composable
private fun CharaCard(
    chara: CharaEntity,
    /** 공식 수집 현황. 아직 못 받았으면 0 */
    stats: com.example.wowagoodsproject.screen.home.HomeChara?,
    /** 막대 색(선호 캐릭터 색). 없으면 기본 색 */
    color: androidx.compose.ui.graphics.Color?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    /** 선호 캐릭터 순서 번호(1부터). 있으면 사진 왼쪽에 번호를 둔다(1·2·3등은 왕관). */
    orderNumber: Int? = null,
    /** 묶음 카드의 첫 줄 · 마지막 줄(둥근 모서리를 닫고, 마지막 줄은 점선을 생략) */
    first: Boolean = false,
    last: Boolean = false
) {
    val item = stats ?: com.example.wowagoodsproject.screen.home.HomeChara(chara, gotten = 0, pending = 0, notGotten = 0)
    // 같은 묶음의 줄들을 한 장의 둥근 카드로 잇는다(홈 선호 캐릭터 카드와 같은 바탕)
    Column(modifier = Modifier.softCardPart(top = first, bottom = last).padding(horizontal = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (orderNumber != null) {
                com.example.wowagoodsproject.component.RankNumber(rank = orderNumber)
                Spacer(modifier = Modifier.width(6.dp))
            }
            Image(
                painter = rememberAsyncImagePainter(model = chara.charaUrl.ifEmpty { null }),
                contentDescription = null,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = DataTr.chara(chara.charaNm),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (chara.charaIsFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (chara.charaIsFavorite) tr(R.string.chara_unfav) else tr(R.string.chara_fav),
                            tint = if (chara.charaIsFavorite) AppStyles.colorFavorite
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                com.example.wowagoodsproject.screen.home.CharaCollectStats(item, color, Modifier.fillMaxWidth())
            }
            Spacer(modifier = Modifier.width(8.dp))
            com.example.wowagoodsproject.screen.home.CountPercent(item)
        }
        // 캐릭터 줄 사이 점선(홈·마이페이지 수집 현황과 같다)
        if (!last) com.example.wowagoodsproject.screen.home.DottedDivider()
    }
}
