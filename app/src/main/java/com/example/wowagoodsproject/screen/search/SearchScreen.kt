package com.example.wowagoodsproject.screen.search

import com.example.wowagoodsproject.component.softCard

import com.example.wowagoodsproject.component.displayStatus
import com.example.wowagoodsproject.component.seriesGroupedItems
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.SearchText
import com.example.wowagoodsproject.i18n.GoodsTr

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.wowagoodsproject.component.BulkStatusButtons
import com.example.wowagoodsproject.component.BulkSelectionSlot
import com.example.wowagoodsproject.component.BulkSelection
import com.example.wowagoodsproject.component.GridColumnsBar
import com.example.wowagoodsproject.component.rememberGridColumns
import com.example.wowagoodsproject.component.BulkStatusArea
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.CategoryChoiceGrid
import com.example.wowagoodsproject.component.CharaChoiceGrid
import com.example.wowagoodsproject.component.EmptyState
import com.example.wowagoodsproject.component.FilterBar
import com.example.wowagoodsproject.component.FilterDialogFrame
import com.example.wowagoodsproject.component.FilterType
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsDetailViewModel
import com.example.wowagoodsproject.component.GoodsGridItem
import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.GoodsListItem
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.ListModeViewModel
import com.example.wowagoodsproject.component.SearchField
import com.example.wowagoodsproject.component.SetGoodsDetailDialog
import com.example.wowagoodsproject.component.SidePanelLayout
import com.example.wowagoodsproject.component.asGottenStatus
import com.example.wowagoodsproject.component.findSetGoods
import com.example.wowagoodsproject.component.getSetComponents
import com.example.wowagoodsproject.component.purchaseInfo
import com.example.wowagoodsproject.component.rememberGoodsSelection
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.navigation.TopBarAction

/**
 * 굿즈 검색 탭. 공식/2차창작 굿즈를 한꺼번에 찾는다.
 * 맨 위 검색창에 글자를 넣으면 시리즈·캐릭터·카테고리·메모·가격에 그 낱말이 모두 들어 있는 굿즈를 찾는다.
 * 그 아래 왼쪽에서 캐릭터, 오른쪽에서 카테고리를 고르면 둘 다 맞는 굿즈만 남긴다. 셋 중 하나만 써도 된다.
 * 그 결과를 보유 상태로 한 번 더 거를 수 있고, 다중 선택으로 여러 굿즈의 상태를 한꺼번에 바꿀 수 있다.
 */
@Composable
fun SearchScreen(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: SearchViewModel = viewModel(),
    detailViewModel: GoodsDetailViewModel = viewModel(),
    listModeViewModel: ListModeViewModel = viewModel(),
    onNavigateToSeries: (String) -> Unit = {},
    /** 공식 굿즈의 시리즈로 옮겨 그 굿즈 상세를 띄운다(세트 창의 구성품 시리즈명). */
    onOpenGoodsInSeries: (GoodsEntity) -> Unit = { onNavigateToSeries(it.goodsSeries) },
    /** 비공식 굿즈의 시리즈 이름을 누르면 비공식 탭의 그 시리즈로 간다 */
    onNavigateToFanSeries: (String) -> Unit = {},
    /** 있으면 제목 줄에 뒤로 가기 화살표(홈 돋보기로 들어왔을 때) */
    onBack: (() -> Unit)? = null
) {
    val query by viewModel.query.collectAsState()
    val charaFilter by viewModel.charaFilter.collectAsState()
    val categoryFilter by viewModel.categoryFilter.collectAsState()
    val statusFilter by viewModel.statusFilter.collectAsState()
    val wishOnly by viewModel.wishOnly.collectAsState()
    val allCharaList by viewModel.allCharaList.collectAsState()
    val officialGoods by viewModel.officialGoods.collectAsState()
    val fanGoods by viewModel.fanGoods.collectAsState()
    val selectedGoods by detailViewModel.selectedGoods.collectAsState()
    val isGridMode by listModeViewModel.isGridMode.collectAsState()
    val gridColumns = rememberGridColumns(listModeViewModel, widthSizeClass)
    val isLandscape = widthSizeClass != WindowWidthSizeClass.Compact
    val context = LocalContext.current
    // 공식과 2차창작이 한 목록에 섞여 번호가 겹칠 수 있으므로, 2차창작은 먼 음수 칸으로 옮겨 기억한다(selectionKey).
    val selection = rememberGoodsSelection()
    BackHandler(enabled = selection.mode) { selection.exit() }

    var selectedSetGoods by remember { mutableStateOf<GoodsEntity?>(null) }
    var setDialogComponent by remember { mutableStateOf<GoodsEntity?>(null) }
    // 세트 창에서 상세로 넘어온 구성품: 목록을 그 굿즈 자리로 옮긴다
    var jumpGoodsId by remember { mutableStateOf<Int?>(null) }
    var showCharaDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    // 세트 굿즈는 다른 목록처럼 노출하지 않고 구성품만 보여준다.
    val listedOfficial = remember(officialGoods) { officialGoods.filter { it.category != CATEGORY_SET } }
    val words = remember(query) { searchWords(query) }
    val hasFilter = words.isNotEmpty() || charaFilter != null || categoryFilter != null
    // 검색어에 맞는 굿즈. 캐릭터·카테고리 결과와 고를 수 있는 값 모두 이 안에서 찾는다.
    val textMatched = remember(listedOfficial, fanGoods, words) {
        listedOfficial.filterWords(words) to fanGoods.filterWords(words)
    }
    val officialResults = remember(textMatched, charaFilter, categoryFilter) {
        if (!hasFilter) emptyList()
        else textMatched.first.filter { it.hasChara(charaFilter) && it.hasCategory(categoryFilter) }
    }
    val fanResults = remember(textMatched, charaFilter, categoryFilter) {
        if (!hasFilter) emptyList()
        else textMatched.second.filter { it.hasChara(charaFilter) && it.hasCategory(categoryFilter) }
    }
    // 화면에 실제로 보여 줄 목록: 위 결과를 보유 상태로 한 번 더 거른다.
    val shownOfficial = remember(officialResults, statusFilter, wishOnly) { officialResults.filter { it.hasStatus(statusFilter) && (!wishOnly || it.isWish) } }
    val shownFan = remember(fanResults, statusFilter, wishOnly) { fanResults.filter { it.hasStatus(statusFilter) && (!wishOnly || it.isWish) } }

    // 고를 수 있는 값은 다른 쪽 필터에 맞는 굿즈에 실제로 있는 것만 보여 주어, 결과가 없는 조합을 고르지 않게 한다.
    val charaChoices = remember(textMatched, categoryFilter, allCharaList) {
        val names = (textMatched.first + textMatched.second)
            .filter { it.hasCategory(categoryFilter) }
            .flatMap { it.charaNames() }
            .toSet()
        allCharaList.filter { it.charaNm in names }
            .sortedWith(compareByDescending<CharaEntity> { it.charaIsFavorite }.thenBy { it.charaNm })
    }
    // 공식 굿즈의 종류만 번역한다. 2차창작 굿즈의 종류는 직접 적은 글이라 그대로 둔다.
    val officialCategories = remember(textMatched) { textMatched.first.mapTo(HashSet()) { it.category } }
    val searchCategoryLabel: (String) -> String = { DataTr.category(it, it in officialCategories) }
    val categoryChoices = remember(textMatched, charaFilter) {
        (textMatched.first + textMatched.second)
            .filter { it.hasChara(charaFilter) }
            .map { it.category }
            .filter { it.isNotEmpty() && it != CATEGORY_SET }
            .distinct()
            .sorted()
    }

    if (showCharaDialog) {
        var search by remember { mutableStateOf("") }
        FilterDialogFrame(
            title = tr(R.string.common_character),
            onDismiss = { showCharaDialog = false },
            onClear = if (charaFilter != null) {
                { viewModel.setCharaFilter(null); showCharaDialog = false }
            } else null
        ) {
            SearchField(
                query = search,
                onQueryChange = { search = it },
                placeholder = tr(R.string.filter_chara_search)
            )
            Spacer(modifier = Modifier.height(12.dp))
            CharaChoiceGrid(
                charas = charaChoices.filter { DataTr.matches(it.charaNm, DataTr.chara(it.charaNm), search) },
                selectedName = charaFilter,
                onSelect = { chara ->
                    viewModel.setCharaFilter(if (charaFilter == chara.charaNm) null else chara.charaNm)
                    showCharaDialog = false
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showCategoryDialog) {
        var search by remember { mutableStateOf("") }
        FilterDialogFrame(
            title = tr(R.string.common_category),
            onDismiss = { showCategoryDialog = false },
            onClear = if (categoryFilter != null) {
                { viewModel.setCategoryFilter(null); showCategoryDialog = false }
            } else null
        ) {
            SearchField(
                query = search,
                onQueryChange = { search = it },
                placeholder = tr(R.string.filter_category_search)
            )
            Spacer(modifier = Modifier.height(12.dp))
            CategoryChoiceGrid(
                categories = categoryChoices.filter { DataTr.matches(it, searchCategoryLabel(it), search) },
                // 검색어·캐릭터에 맞는 굿즈에서만 대표 사진을 고른다.
                scopeGoods = (textMatched.first + textMatched.second).filter { it.hasChara(charaFilter) },
                selected = categoryFilter,
                onSelect = { cat ->
                    viewModel.setCategoryFilter(if (categoryFilter == cat) null else cat)
                    showCategoryDialog = false
                },
                modifier = Modifier.weight(1f),
                label = searchCategoryLabel
            )
        }
    }

    // 상태를 바꾼 뒤에도 상세 시트가 최신 값을 보여주도록 목록에서 다시 찾는다.
    val displayedGoods = selectedGoods?.let { selected ->
        when (selected) {
            is GoodsEntity -> officialGoods.find { it.goodsUid == selected.goodsUid } ?: selected
            is FanGoodsEntity -> fanGoods.find { it.fanGoodsId == selected.fanGoodsId } ?: selected
            else -> selected
        }
    }

    displayedGoods?.let { goods ->
        val official = goods as? GoodsEntity
        val fan = goods as? FanGoodsEntity
        val parentSet = official?.let { findSetGoods(it, officialGoods) }
        val setComponents = parentSet?.let { getSetComponents(it, officialGoods) } ?: emptyList()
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
            memo = goods.memo,
            categoryTr = goods.categoryTr,
            memoTr = goods.memoTr,
            priceTr = goods.priceTr,
            setGoods = parentSet,
            setComponentTotal = setComponents.size,
            setComponentGotten = setComponents.count { it.isGotten },
            onSetClick = {
                setDialogComponent = official
                selectedSetGoods = parentSet
            },
            onDismiss = { detailViewModel.dismissDialog() },
            onToggleGotten = {
                official?.let { viewModel.toggleOfficialGotten(it) }
                fan?.let { viewModel.toggleFanGotten(it) }
            },
            isPending = goods.status == GoodsStatus.PENDING,
            purchaseInfo = goods.purchaseInfo,
            quantity = goods.quantity,
            onQuantityChange = { q ->
                official?.let { viewModel.setOfficialQuantity(it, q) }
                fan?.let { viewModel.setFanQuantity(it, q) }
            },
            onSavePendingInfo = { info ->
                official?.let { viewModel.saveOfficialPendingInfo(it, info) }
                fan?.let { viewModel.saveFanPendingInfo(it, info) }
            },
            onSetPending = {
                official?.let { viewModel.setOfficialPending(it) }
                fan?.let { viewModel.setFanPending(it) }
            },
            onEdit = fan?.let { g -> { com.example.wowagoodsproject.screen.fan.FanEditRequest.open(g.fanGoodsId) } },
            onDelete = {},
            showDelete = false,
            onSeriesClick = { seriesName ->
                detailViewModel.dismissDialog()
                if (fan != null) onNavigateToFanSeries(seriesName) else onNavigateToSeries(seriesName)
            }
        )
    }

    selectedSetGoods?.let { setGoods ->
        SetGoodsDetailDialog(
            setGoods = setGoods,
            components = getSetComponents(setGoods, officialGoods),
            initialComponent = setDialogComponent,
            onDismiss = { selectedSetGoods = null; setDialogComponent = null },
            onToggleGotten = { component -> viewModel.toggleOfficialGotten(component) },
            onSetPending = { component -> viewModel.setOfficialPending(component) },
            onBulkSetStatus = { status ->
                viewModel.bulkSetOfficialStatus(setGoods, status)
                selectedSetGoods = null
                setDialogComponent = null
            },
            highlightChara = charaFilter,
            highlightCategory = categoryFilter,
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
                jumpGoodsId = component.goodsUid.takeIf { id -> shownOfficial.any { it.goodsUid == id } }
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

    val header = rememberSearchHeaderState()
    // 찾는 조건이 바뀌거나 결과가 없어지면(스크롤할 목록이 없다) 다시 펼친다
    val noResults = shownOfficial.isEmpty() && shownFan.isEmpty()
    LaunchedEffect(query, charaFilter, categoryFilter, statusFilter, wishOnly, noResults) { header.expand() }

    Column(modifier = Modifier.fillMaxSize().then(if (isLandscape) Modifier else Modifier.nestedScroll(header.connection))) {
        TopBar(
            title = tr(R.string.goods_search),
            onBack = onBack,
            actions = {
                TopBarAction(
                    icon = if (isGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    contentDescription = tr(R.string.common_toggle_view),
                    onClick = { listModeViewModel.toggleGridMode() }
                )
            }
        )

        // 다중 선택으로 고른 굿즈와 일괄 변경 동작. 공식과 2차창작을 함께 다룬다.
        val pickedOfficial = selection.visible(shownOfficial) { it.selectionKey() }
        val pickedFan = selection.visible(shownFan) { it.selectionKey() }
        val pickedCount = pickedOfficial.size + pickedFan.size
        val shownCount = shownOfficial.size + shownFan.size
        val bulk = BulkSelection(
            selectedItems = pickedOfficial + pickedFan,
            allSelected = shownCount > 0 && pickedCount == shownCount,
            onSelectAll = {
                selection.selectAll(shownOfficial.map { it.selectionKey() } + shownFan.map { it.selectionKey() })
            },
            onClearSelection = { selection.clear() },
            onApply = { status, edit ->
                viewModel.applyStatus(pickedOfficial, pickedFan, status, edit)
                selection.clear()
            }
        )

        val charaPicker: @Composable (Modifier) -> Unit = { modifier ->
            FilterPicker(
                label = tr(R.string.common_character),
                value = charaFilter,
                onClick = { showCharaDialog = true },
                onClear = { viewModel.setCharaFilter(null) },
                modifier = modifier,
                compact = !isLandscape && header.moving
            )
        }
        val categoryPicker: @Composable (Modifier) -> Unit = { modifier ->
            FilterPicker(
                label = tr(R.string.common_category),
                value = categoryFilter,
                onClick = { showCategoryDialog = true },
                onClear = { viewModel.setCategoryFilter(null) },
                modifier = modifier,
                compact = !isLandscape && header.moving
            )
        }
        if (isLandscape) {
            SearchField(
                query = query,
                onQueryChange = { viewModel.setQuery(it) },
                placeholder = tr(R.string.goods_search_placeholder),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        } else {
            // 목록을 내리면 검색창·캐릭터·카테고리가 한 줄로 접힌다
            CollapsingSearchHeader(
                state = header,
                search = {
                    SearchField(
                        query = query,
                        onQueryChange = { viewModel.setQuery(it) },
                        placeholder = tr(if (header.docked) R.string.goods_search else R.string.goods_search_placeholder),
                        // 접힌 검색창을 누르면 넓게 펼쳐 입력한다
                        modifier = Modifier.onFocusChanged { if (it.isFocused) header.expand() },
                        compact = header.docked,
                        placeholderMaxLines = 1,
                        // 포커스가 남은 채 접혔으면 포커스 이벤트가 오지 않으므로 누름으로도 펼친다
                        onPress = { header.expand() }
                    )
                },
                chara = { charaPicker(Modifier) },
                category = { categoryPicker(Modifier) }
            )
        }

        // 가로 화면에서는 캐릭터·카테고리 고르기와 상태 필터를 왼쪽 세로 줄들로 옮겨 목록이 쓸 높이를 넓힌다.
        // 상태 필터 줄이 맨 왼쪽, 캐릭터·카테고리 줄이 그 오른쪽에 선다.
        SidePanelLayout(
            sidePanel = isLandscape,
            tabsWidth = PICKER_COLUMN_WIDTH,
            tabs = if (isLandscape) ({
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    charaPicker(Modifier.fillMaxWidth())
                    categoryPicker(Modifier.fillMaxWidth())
                }
            }) else null,
            panel = {
                FilterBar(
                    filterType = statusFilter,
                    onFilterChange = { viewModel.setStatusFilter(it) },
                    wishOnly = wishOnly,
                    onWishOnlyChange = viewModel::setWishOnly,
                    goodsList = officialResults + fanResults,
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

                when {
                    !hasFilter -> EmptyState(
                        icon = Icons.Default.Search,
                        title = tr(R.string.search_start),
                        message = tr(R.string.search_start_msg)
                    )
                    shownOfficial.isEmpty() && shownFan.isEmpty() -> EmptyState(
                        icon = Icons.Outlined.SearchOff,
                        title = tr(R.string.common_no_results),
                        message = tr(R.string.search_try_other)
                    )
                    // 보기 방식을 바꾸면 줌 애니메이션으로 넘긴다(ViewSwitchAnimation.kt)
                    else -> com.example.wowagoodsproject.component.ProvideGoodsCardImageSize(gridColumns) {
                    val seriesDates = com.example.wowagoodsproject.component.WuwaSeriesDates.official to com.example.wowagoodsproject.component.WuwaSeriesDates.fan
                    val groupedOfficial = remember(shownOfficial, seriesDates) { com.example.wowagoodsproject.component.groupBySeries(shownOfficial) { com.example.wowagoodsproject.component.WuwaSeriesDates.of(it) } }
                    val groupedFan = remember(shownFan, seriesDates) { com.example.wowagoodsproject.component.groupBySeries(shownFan) { com.example.wowagoodsproject.component.WuwaSeriesDates.of(it) } }
                    // 그리드/리스트를 바꿔도 보던 굿즈 자리를 이어 가고, 보유 상태 필터를 바꾸면 맨 위에서 새로 시작한다
                    val stateOf = com.example.wowagoodsproject.component.rememberGroupedSwitchStates(listOf(groupedOfficial, groupedFan), isGridMode, gridColumns, titled = true, resetKey = statusFilter to wishOnly)
                    SideEffect { header.canScroll = { stateOf(isGridMode).canScrollForward } }
                    LaunchedEffect(jumpGoodsId) {
                        val index = groupedOfficial.indexOfFirst { it.goodsUid == jumpGoodsId }
                        if (index < 0) return@LaunchedEffect
                        try {
                            com.example.wowagoodsproject.component.scrollToGroupedGoods(stateOf(isGridMode), listOf(groupedOfficial, groupedFan), index, isGridMode, gridColumns, titled = true)
                        } finally {
                            jumpGoodsId = null
                        }
                    }
                    com.example.wowagoodsproject.component.GridListSwitch(isGridMode) { grid ->
                        LazyColumn(modifier = Modifier.fillMaxSize(), state = stateOf(grid)) {
                            val onClick: (GoodsItem) -> Unit = { item ->
                                if (selection.mode) selection.toggle(item.selectionKey()) else detailViewModel.toggleGoods(item)
                            }
                            val selectedOf: (GoodsItem) -> Boolean? = { item ->
                                if (selection.mode) item.selectionKey() in selection.ids else null
                            }
                            resultSection(
                                tr(R.string.common_official), groupedOfficial, grid, gridColumns,
                                { "official_${it.goodsUid}" }, selectedOf, onClick,
                                dateOf = { it.goodsReleaseDate },
                                onToggleWish = { g -> com.example.wowagoodsproject.db.toggleGoodsWish(g) }
                            )
                            resultSection(
                                tr(R.string.common_fan), groupedFan, grid, gridColumns,
                                { "fan_${it.fanGoodsId}" }, selectedOf, onClick,
                                dateOf = { it.fanGoodsReleaseDate },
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

/**
 * 다중 선택에서 굿즈를 구분하는 값. 공식은 굿즈 번호(번호를 받기 전 옛 굿즈는 작은 음수 임시 번호)를 그대로 쓰고,
 * 2차창작은 그와 겹치지 않게 -10억 아래로 옮긴다.
 */
private const val FAN_SELECTION_KEY_BASE = -1_000_000_000

private fun GoodsItem.selectionKey(): Int = when (this) {
    is GoodsEntity -> goodsUid
    is FanGoodsEntity -> FAN_SELECTION_KEY_BASE - fanGoodsId
    else -> 0
}

private fun GoodsItem.hasStatus(type: FilterType): Boolean = when (type) {
    FilterType.ALL -> true
    FilterType.GOTTEN -> isGotten
    FilterType.NOT_GOTTEN -> status == GoodsStatus.NOT_GOTTEN && !isExcluded
    FilterType.PENDING -> status == GoodsStatus.PENDING
    FilterType.EXCLUDED -> isExcluded
}

/** 가로 화면에서 캐릭터·카테고리 고르기 버튼을 세우는 줄의 폭 */
private val PICKER_COLUMN_WIDTH = 140.dp

/** 굿즈의 캐릭터 칸("A, B")을 이름별로 나눈다. */
private fun GoodsItem.charaNames(): List<String> =
    chara.split(",").map { it.trim() }.filter { it.isNotEmpty() }

/** [name] 이 null 이면 거르지 않는다. */
private fun GoodsItem.hasChara(name: String?): Boolean = name == null || name in charaNames()

/** [name] 이 null 이면 거르지 않는다. */
private fun GoodsItem.hasCategory(name: String?): Boolean = name == null || category == name

/** 검색창 글자를 띄어쓰기로 나눈 낱말들(소문자). 비어 있으면 검색어로 거르지 않는다. */
internal fun searchWords(query: String): List<String> =
    DataTr.kanaFold(query.trim().lowercase()).split(Regex("\\s+")).filter { it.isNotEmpty() }

/** 낱말이 모두 시리즈·캐릭터·카테고리·메모·가격 어딘가에 들어 있는지. 대소문자는 가리지 않는다. */
internal fun GoodsItem.hasWords(words: List<String>): Boolean = words.isEmpty() || WordMatcher(words).matches(this)

/** 낱말에 맞는 굿즈만 남긴다. 굿즈가 많아도 칸 값마다 한 번씩만 비교한다([WordMatcher]). */
internal fun <T : GoodsItem> List<T>.filterWords(words: List<String>): List<T> {
    if (words.isEmpty()) return this
    val matcher = WordMatcher(words)
    return filter { matcher.matches(it) }
}

/**
 * 검색어 낱말 맞추기. 굿즈의 검색용 글([SearchText]: 고른 언어의 캐릭터·시리즈·종류·메모·가격과 읽는 법)에 낱말이 모두 있는지 본다.
 * 공식 굿즈는 DB 에 미리 넣어 둔 글을 쓰므로 검색할 때 번역이나 읽는 법을 찾지 않는다.
 * 한 번 검색에 쓰고 버린다(스레드 하나에서만 쓴다).
 */
internal class WordMatcher(private val words: List<String>) {
    private val searchText = SearchText()

    fun matches(g: GoodsItem): Boolean {
        val text = searchText.of(g)
        return words.all { SearchText.hit(text, it) }
    }
}

/**
 * 필터 하나를 고르는 버튼. 고르기 전에는 이름([label])만, 고른 뒤에는 고른 값과 지우기(X)를 보여준다.
 * 누르면 고르는 팝업을 연다.
 */
@Composable
internal fun FilterPicker(
    label: String,
    value: String?,
    onClick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    /** 검색창 옆에 한 줄로 접혔을 때: 고른 값(없으면 이름)만 보이고 지우기는 뺀다 */
    compact: Boolean = false
) {
    val selected = value != null
    // 가로 화면의 왼쪽 열(140dp)처럼 좁으면 이름표를 위에 작게 두고 값은 아래 한 줄을 다 쓴다
    // (한 줄에 두면 "カテゴリー"·"Category" 와 지우기 버튼이 자리를 차지해 고른 값이 "P…" 로 잘렸다).
    BoxWithConstraints(modifier = modifier) {
    val narrow = !compact && maxWidth < 150.dp // 가로 화면 열은 140dp, 세로 화면 휴대폰(360dp~)의 버튼은 156dp 이상
    Column(modifier = Modifier.fillMaxWidth().softCard(12.dp, selected).clickable(onClick = onClick).padding(start = 6.dp)) {
        if (narrow) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (narrow) 40.dp else 48.dp)
                .padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!narrow && !compact) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = value?.let { DataTr.any(it) } ?: if (compact) label else tr(R.string.common_all),
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (compact) {
                if (selected) Spacer(modifier = Modifier.width(8.dp))
                else Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp).size(18.dp)
                )
            } else if (selected) {
                IconButton(onClick = onClear, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = tr(R.string.filter_remove_label, label),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
    }
}

/**
 * 구역 제목(이름 + 개수)과 그 아래 굿즈들. 결과가 없으면 구역째로 생략한다.
 * 격자 보기에서는 한 줄에 [gridColumns] 개씩 놓는다.
 */
internal fun <T : GoodsItem> LazyListScope.resultSection(
    title: String,
    goods: List<T>,
    isGridMode: Boolean,
    gridColumns: Int,
    key: (T) -> String,
    /** 다중 선택 중이면 이 굿즈가 선택됐는지, 아니면 null */
    selectedOf: (T) -> Boolean?,
    onClick: (T) -> Unit,
    /** 시리즈 머리말에 적을 발매일 */
    dateOf: (T) -> String,
    /** 있으면 굿즈마다 위시 하트를 단다 */
    onToggleWish: ((T) -> Unit)? = null
) {
    if (goods.isEmpty()) return
    item(key = "__header_$title") {
        // 홈 묶음 머리말과 같은 모양(강조 막대 + 굵은 제목 + 개수)
        com.example.wowagoodsproject.component.SectionHeader(
            title = title,
            count = goods.size,
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
        )
    }
    // 시리즈별로 묶어 머리말 아래 들여 쓴다([goods] 는 groupBySeries 를 거친 목록)
    seriesGroupedItems(goods, isGridMode, gridColumns, dateOf = dateOf, key = key, keyPrefix = "${title}_") { item ->
        if (isGridMode) GoodsGridItem(
            official = item !is FanGoodsEntity,
            imgPath = item.imgPath,
            series = item.series,
            chara = item.chara,
            category = item.category,
            price = item.price,
            isGotten = item.isGotten,
            gottenStatus = item.displayStatus(),
            memo = item.memo,
            categoryTr = item.categoryTr,
            memoTr = item.memoTr,
            priceTr = item.priceTr,
            quantity = item.quantity,
            selected = selectedOf(item),
            showSeries = false,
            wish = item.isWish,
                                        onToggleWish = onToggleWish?.let { w -> { w(item) } },
            onClick = { onClick(item) }
        ) else GoodsListItem(
            official = item !is FanGoodsEntity,
            imgPath = item.imgPath,
            series = item.series,
            chara = item.chara,
            category = item.category,
            price = item.price,
            isGotten = item.isGotten,
            gottenStatus = item.displayStatus(),
            memo = item.memo,
            categoryTr = item.categoryTr,
            memoTr = item.memoTr,
            priceTr = item.priceTr,
            quantity = item.quantity,
            selected = selectedOf(item),
            showSeries = false,
            wish = item.isWish,
                                        onToggleWish = onToggleWish?.let { w -> { w(item) } },
            onClick = { onClick(item) }
        )
    }
}
