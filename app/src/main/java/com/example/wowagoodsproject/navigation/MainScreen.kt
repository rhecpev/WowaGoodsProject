package com.example.wowagoodsproject.navigation

import androidx.compose.ui.draw.shadow
import com.example.wowagoodsproject.component.pageBackground
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import com.example.wowagoodsproject.OpenTarget
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import com.example.wowagoodsproject.App
import android.content.res.Configuration
import android.widget.Toast
import com.example.wowagoodsproject.component.AppToast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.add
import com.example.wowagoodsproject.component.pageBase
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.wowagoodsproject.component.FilterType
import com.example.wowagoodsproject.component.FilterViewModel
import com.example.wowagoodsproject.component.GoodsDetailViewModel
import com.example.wowagoodsproject.component.ListModeViewModel
import com.example.wowagoodsproject.screen.character.CharacterViewModel
import com.example.wowagoodsproject.screen.fan.FanArtViewModel
import com.example.wowagoodsproject.screen.mypage.MyPageViewModel
import com.example.wowagoodsproject.screen.series.SeriesViewModel
import com.example.wowagoodsproject.screen.character.CharacterScreen
import com.example.wowagoodsproject.screen.fan.FanArtScreen
import com.example.wowagoodsproject.screen.fan.FanAddScreen
import com.example.wowagoodsproject.screen.mypage.MyPageScreen
import com.example.wowagoodsproject.screen.mypage.PatchNotesScreen
import com.example.wowagoodsproject.screen.mypage.ChangedGoodsScreen
import com.example.wowagoodsproject.screen.mypage.ChangedGoodsViewModel
import com.example.wowagoodsproject.component.ProcessFilter
import com.example.wowagoodsproject.screen.news.NewsScreen
import com.example.wowagoodsproject.screen.news.NewsViewModel
import androidx.compose.foundation.lazy.LazyListState
import com.example.wowagoodsproject.screen.search.SearchScreen
import com.example.wowagoodsproject.screen.search.SearchViewModel
import com.example.wowagoodsproject.screen.series.SeriesScreen
import com.example.wowagoodsproject.screen.series.GoodsFocus
import com.example.wowagoodsproject.screen.betray.BetrayRoot

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun MainScreen(
    onThemeChange: (Int) -> Unit = {},
    openTarget: OpenTarget? = null,
    onOpenTargetHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    // 굿즈 칸의 캐릭터 아이콘(사진·선호 순서)을 캐릭터 DB 에 맞춰 둔다.
    LaunchedEffect(Unit) {
        com.example.wowagoodsproject.App.charaDatabase.charaDao().getAllFlow().collect { list ->
            com.example.wowagoodsproject.component.WuwaCharaIcons.map = list.associate {
                it.charaNm to com.example.wowagoodsproject.component.CharaIconInfo(
                    it.charaUrl, if (it.charaIsFavorite) it.charaFavoriteOrder.coerceAtLeast(1) else 0
                )
            }
        }
    }
    // 시리즈별 묶음은 시리즈 날짜순: 공식 시리즈 표·비공식 등록 시리즈의 날짜를 따라 둔다.
    LaunchedEffect(Unit) {
        com.example.wowagoodsproject.App.seriesDatabase.seriesDao().getAllFlow().collect { list ->
            com.example.wowagoodsproject.component.WuwaSeriesDates.official = list.associate { it.seriesNm.trim() to it.seriesDate }
        }
    }
    LaunchedEffect(Unit) {
        com.example.wowagoodsproject.App.fanDatabase.fanGoodsDao().seriesFlow().collect { list ->
            com.example.wowagoodsproject.component.WuwaSeriesDates.fan = list.associate { it.seriesNm.trim() to it.seriesDate }
        }
    }
    // 데이터 입력·복구가 끝나면 어느 화면에서든 결과 창을 띄운다.
    com.example.wowagoodsproject.screen.mypage.ImportResultHost()
    // 비공식 굿즈 상세의 '이 굿즈 수정' → 수정 화면
    val fanEditId by com.example.wowagoodsproject.screen.fan.FanEditRequest.goodsId.collectAsState()
    LaunchedEffect(fanEditId) {
        val id = fanEditId ?: return@LaunchedEffect
        com.example.wowagoodsproject.screen.fan.FanEditRequest.goodsId.value = null
        navController.navigate("fan_edit/$id")
    }
    val items = listOf(
        BottomNavItem.Home,
        BottomNavItem.Series,
        BottomNavItem.Search,
        BottomNavItem.Character,
        BottomNavItem.MyPage
    )
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val context = LocalContext.current
    val windowSizeClass = calculateWindowSizeClass(context as androidx.activity.ComponentActivity)
    val widthSizeClass = windowSizeClass.widthSizeClass

    val seriesViewModel: SeriesViewModel = viewModel()
    val characterViewModel: CharacterViewModel = viewModel()
    val fanArtViewModel: FanArtViewModel = viewModel()
    val myPageViewModel: MyPageViewModel = viewModel()
    val filterViewModel: FilterViewModel = viewModel(key = "seriesFilter")
    val detailViewModel: GoodsDetailViewModel = viewModel(key = "seriesDetail")
    val listModeViewModel: ListModeViewModel = viewModel(key = "listMode")
    val seriesSelectedSeries by seriesViewModel.selectedSeries.collectAsState()
    val myPageCurrentSection by myPageViewModel.currentSection.collectAsState()
    val unreadNewsCount by myPageViewModel.unreadNewsCount.collectAsState()
    val myPageNeedsAttention by myPageViewModel.needsAttention.collectAsState()
    // 홈 탭: 안 읽은 새소식(시리즈) · 마이페이지 탭: 안 읽은 알림이나 확인할 것이 있을 때 빨간 점
    val unreadSeriesCount by remember { App.seriesDatabase.seriesDao().unreadCountFlow() }.collectAsState(0)
    fun navBadge(item: BottomNavItem): Boolean = when (item.route) {
        BottomNavItem.Home.route -> unreadSeriesCount > 0
        BottomNavItem.MyPage.route -> unreadNewsCount > 0 || myPageNeedsAttention
        else -> false
    }
    // 하단(가로 화면은 왼쪽) 메뉴를 숨기는 화면들. 캐릭터의 굿즈 화면에서는 공식 시리즈 화면처럼 메뉴를 남겨 둔다.
    // 홈 화면 순서를 바꾸는 동안에도 숨긴다(그 자리에 저장·취소 줄이 온다)
    val homeReordering by com.example.wowagoodsproject.screen.home.HomeSectionOrder.editing.collectAsState()
    val seriesColumnsEditing by com.example.wowagoodsproject.component.SeriesColumns.editing.collectAsState()
    val homeWishViewEditing by com.example.wowagoodsproject.screen.home.HomeWishDisplay.editing.collectAsState()
    // 순서·개수 바꾸기는 그 화면에서만 숨긴다. 떠나는 화면까지 숨기면 옮겨 가기 전에 늘어나 들썩인다.
    fun hidesNav(route: String?): Boolean = when (route) {
        null -> false
        BottomNavItem.Home.route -> homeReordering || homeWishViewEditing
        BottomNavItem.Series.route -> seriesColumnsEditing
        BottomNavItem.MyPage.route -> myPageCurrentSection != null
        BottomNavItem.FanArt.route, "detail_order", "favorite_chara", "patch_notes", "news", "betray" -> true
        else -> route.startsWith("fan_add") || route.startsWith("fan_edit")
    }
    val isInSubScreen = hidesNav(currentRoute)
    val currentHidesNav by rememberUpdatedState<(String?) -> Boolean>(::hidesNav)
    // 세로 화면의 아래 여백: 메뉴가 있을 때(메뉴 높이) / 없을 때(시스템 줄). 본문 전체를 줄이지 않고 화면마다 따로 둔다.
    // 본문 크기가 바뀌면 NavHost 가 크기를 서서히 맞추면서 화면이 위아래로 들썩인다.
    var navBarPadding by remember { mutableStateOf(0.dp) }
    var systemBarPadding by remember { mutableStateOf(0.dp) }
    // 태블릿의 떠 있는 메뉴가 덮는 높이(시스템 줄 포함). 0 보다 크면 본문은 비우지 않고 화면 끝까지 그린다
    var navOverlap by remember { mutableStateOf(0.dp) }
    // 태블릿 홈의 위시 상세 칸: 왼쪽에 열리면 -1, 오른쪽이면 1, 닫히면 0. 떠 있는 메뉴를 비어 있는 쪽 절반으로 옮긴다
    var homePaneSide by remember { mutableIntStateOf(0) }
    // 홈 위시 굿즈 상세. 홈 탭을 다시 누르면 닫을 수 있게 여기서 들고 있는다
    val homeWishDetail: com.example.wowagoodsproject.component.GoodsDetailViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(key = "homeWishDetail")
    // 하단 메뉴 바탕은 본문 아래쪽 바탕과 같은 색으로 깔고, 위쪽 그림자로만 갈라 보이게 한다.
    val navBackground = MaterialTheme.colorScheme.pageBase
    val navSelected = MaterialTheme.colorScheme.primary
    val navUnselected = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    // 고른 탭 뒤 알약은 바탕보다 더 짙게(바탕을 짙게 한 만큼 한 단계 올린다)
    val navIndicator = MaterialTheme.colorScheme.surfaceContainerHighest
    val characterFilterViewModel: FilterViewModel = viewModel(key = "characterFilter")
    val characterDetailViewModel: GoodsDetailViewModel = viewModel(key = "characterDetail")
    val fanFilterViewModel: FilterViewModel = viewModel(key = "fanFilter")
    val fanDetailViewModel: GoodsDetailViewModel = viewModel(key = "fanDetail")
    val searchViewModel: SearchViewModel = viewModel()
    // 소식에서 바로가기로 나갔다가 돌아올 때 필터와 스크롤 위치를 이어 가도록 화면 밖에 둔다.
    val newsViewModel: NewsViewModel = viewModel(key = "news")
    var newsListState by remember { mutableStateOf(LazyListState()) }
    val changedGoodsViewModel: ChangedGoodsViewModel = viewModel(key = "changedGoods")
    var changedGoodsListState by remember { mutableStateOf(LazyListState()) }
    val searchDetailViewModel: GoodsDetailViewModel = viewModel(key = "searchDetail")
    // 선호 캐릭터를 연 화면으로 돌아간다. 하단 메뉴로 탭을 옮기거나 다시 누르면 초기화한다.
    var charaReturnRoute by remember { mutableStateOf<String?>(null) }
    fun resetTab(route: String) {
        when (route) {
            BottomNavItem.Home.route -> homeWishDetail.dismissDialog()
            // 굿즈 화면에서 걸어 둔 필터가 다음에 여는 시리즈·캐릭터에 남지 않게 함께 푼다.
            BottomNavItem.Series.route -> {
                seriesViewModel.clearSelectedSeries()
                seriesViewModel.setCharaFilter(null)
                filterViewModel.setFilter(FilterType.ALL)
                filterViewModel.clearGoodsFilter()
            }
            BottomNavItem.Character.route -> {
                charaReturnRoute = null
                // 보던 캐릭터는 그대로 두고 탭·필터만 푼다
                characterViewModel.setSelectedTab(0)
                characterFilterViewModel.setFilter(FilterType.ALL)
                characterFilterViewModel.clearGoodsFilter()
            }
            BottomNavItem.FanArt.route -> {
                fanArtViewModel.setOpenSeries(null)
                fanFilterViewModel.resetAll()
            }
            BottomNavItem.Search.route -> searchViewModel.clearFilters()
            BottomNavItem.MyPage.route -> {
                myPageViewModel.setSection(null)
                myPageViewModel.clearGoodsFilters()
            }
        }
    }

    // 다른 화면에서 시리즈로 이동했으면, 그 시리즈를 뒤로가기로 닫을 때 그 화면으로 돌아간다.
    // 탭 이동은 시작 화면까지 비우므로 그 화면이 뒤 스택에 남지 않아 따로 기억해 둔다.
    var returnRoute by remember { mutableStateOf<ReturnTarget?>(null) }
    // 홈에서 구매예정을 열었으면, 닫을 때 마이페이지 첫 화면을 거치지 않고 홈으로 돌아간다.
    var sectionReturnRoute by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(myPageCurrentSection) { if (myPageCurrentSection == null) sectionReturnRoute = null }
    // 다른 화면에서 비공식 시리즈로 바로 들어왔으면, 시리즈를 닫을 때 비공식 시리즈 목록을 거치지 않고 비공식 화면을 나간다.
    var fanSeriesDirect by remember { mutableStateOf(false) }

    // 떠나는 화면의 상태를 바로 비우면 사라지는 애니메이션 동안 그 화면이 목록 등 다른 모습으로 잠깐 비친다.
    // 그래서 그 화면이 완전히 치워진 뒤(아래 각 화면의 DisposableEffect) 비운다.
    val leaveActions = remember { mutableMapOf<String, MutableList<() -> Unit>>() }
    /** 지금 [route] 화면에 있으면 그 화면이 치워진 뒤 [action] 을, 아니면 바로 한다. 화면을 옮기기 전에 부른다. */
    fun afterLeaving(route: String, action: () -> Unit) {
        if (navController.currentDestination?.route == route) leaveActions.getOrPut(route) { mutableListOf() } += action
        else action()
    }

    /**
     * 탭을 옮긴다. 탭 위에 띄운 화면(변경된 굿즈·소식 등)은 먼저 닫는다.
     * 띄운 채로 옮기면 그 탭 상태에 함께 저장돼, 나중에 그 탭을 열 때 그 화면이 다시 위에 뜬다.
     */
    fun moveToTab(route: String) {
        while (navController.currentDestination?.route in SUB_ROUTES) {
            if (!navController.popBackStack()) break
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    /** 지금 화면을 돌아갈 곳으로 적는다. 시리즈 화면 자체이거나 기억할 수 없는 화면이면 null */
    fun currentOrigin(): ReturnTarget? {
        val cur = navController.currentDestination?.route ?: return null
        if (cur in SUB_ROUTES) {
            val tab = navController.previousBackStackEntry?.destination?.route?.takeIf { it in TAB_ROUTES }
                ?: BottomNavItem.Home.route
            return ReturnTarget(tab, cur)
        }
        return if (cur in TAB_ROUTES && cur != BottomNavItem.Series.route) ReturnTarget(cur) else null
    }

    /** 기억해 둔 화면으로 돌아간다. 그 탭의 상태(연 캐릭터·목록·필터)는 비우지 않는다. */
    fun returnTo(target: ReturnTarget) {
        moveToTab(target.tab)
        target.sub?.let { sub ->
            if (navController.currentDestination?.route != sub) navController.navigate(sub) { launchSingleTop = true }
        }
    }

    fun navigateToSeries(seriesName: String) {
        val origin = currentOrigin()
        // 공식 탭에서 예전에 걸어 둔 굿즈 필터가 새로 여는 시리즈에 남지 않게 푼다.
        filterViewModel.setFilter(FilterType.ALL)
        filterViewModel.clearGoodsFilter()
        moveToTab(BottomNavItem.Series.route)
        val series = seriesViewModel.seriesList.value.find { it.seriesNm == seriesName }
        series?.let { seriesViewModel.selectSeries(it) }
        // 시리즈 화면 안에서 다른 시리즈로 옮긴 경우는 처음 들어온 곳을 그대로 둔다.
        if (origin != null) returnRoute = origin
    }

    /** 공식 굿즈의 시리즈로 옮겨 그 굿즈를 강조하고 상세를 띄운다(세트 창의 구성품 시리즈명). */
    fun openGoodsInSeries(goods: com.example.wowagoodsproject.db.official.GoodsEntity) {
        navigateToSeries(goods.goodsSeries)
        seriesViewModel.focusGoods(GoodsFocus(goods.goodsSeries, goods.goodsChara, goods.goodsCategory, goods.goodsPrice))
        detailViewModel.selectGoods(goods)
    }

    fun navigateToTab(route: String) {
        returnRoute = null
        charaReturnRoute = null
        sectionReturnRoute = null
        // 떠나는 탭이면 화면이 치워진 뒤, 같은 탭이면 바로 비운다.
        fun clear(screen: String, action: () -> Unit) = if (route != screen) afterLeaving(screen, action) else action()
        clear(BottomNavItem.MyPage.route) { myPageViewModel.setSection(null); myPageViewModel.clearGoodsFilters() }
        moveToTab(route)
    }

    /** 비공식 탭의 [seriesName] 시리즈를 연다(다른 탭에서 비공식 굿즈의 시리즈 이름을 눌렀을 때). */
    fun navigateToFanSeries(seriesName: String) {
        if (navController.currentDestination?.route != BottomNavItem.FanArt.route) fanSeriesDirect = true
        fanArtViewModel.setOpenSeries(seriesName.trim().ifEmpty { com.example.wowagoodsproject.screen.fan.NO_FAN_SERIES })
        fanFilterViewModel.resetAll()
        navController.navigate(BottomNavItem.FanArt.route) { launchSingleTop = true }
    }

    // 시리즈 화면에 한 번 도착한 뒤, 다른 탭으로 가거나 시리즈를 다른 방법으로 닫으면 더는 돌아가지 않는다.
    // (도착하기 전에 지우면 안 된다: 시리즈를 고르는 것이 화면 이동보다 먼저 반영돼, 아직 홈인 채로 이 효과가 돌면
    //  돌아갈 곳을 지워 버려 뒤로 가기가 공식 탭 시리즈 목록을 거쳐 홈으로 갔다)
    var returnArrived by remember { mutableStateOf(false) }
    // 홈 공식 묶음을 끝까지 당겨 공식 탭으로 갈 때만 오른쪽에서 밀려 들어오게 한다
    var slideToSeries by remember { mutableStateOf(false) }
    // 설정에서 순서·개수 바꾸기 화면을 오갈 때는 하단 메뉴가 함께 바뀌므로, 겹치는 전환 없이 바로 바꾼다(겹치면 들썩여 보인다)
    var instantMove by remember { mutableStateOf(false) }
    LaunchedEffect(instantMove) { if (instantMove) { kotlinx.coroutines.delay(400); instantMove = false } }
    val openScope = androidx.compose.runtime.rememberCoroutineScope()
    var detailOrderSample by remember { mutableStateOf<com.example.wowagoodsproject.screen.mypage.OrderSample?>(null) }
    val slideSpec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    LaunchedEffect(currentRoute, seriesSelectedSeries, returnRoute) {
        if (returnRoute == null) { returnArrived = false; return@LaunchedEffect }
        if (currentRoute == BottomNavItem.Series.route && seriesSelectedSeries != null) returnArrived = true
        else if (returnArrived) { returnRoute = null; returnArrived = false }
    }

    /** 소식 화면을 새로 연다. 지난번 필터·스크롤 위치는 지운다. */
    fun openNews() {
        newsViewModel.clearFilter()
        newsListState = LazyListState()
        navController.navigate("news") { launchSingleTop = true }
    }

    /** 소식·변경된 굿즈 화면에서 굿즈가 있는 시리즈로 옮겨 그 굿즈를 보여 준다. */
    fun openGoodsFrom(focus: GoodsFocus) {
        if (seriesViewModel.seriesList.value.none { it.seriesNm == focus.series }) {
            // 원본 데이터에서 시리즈가 없어진 경우. 기록은 그대로 남는다.
            AppToast.makeText(context, tr(R.string.series_not_found), Toast.LENGTH_SHORT).show()
            return
        }
        navigateToSeries(focus.series)
        seriesViewModel.focusGoods(focus)
    }

    /** 다른 화면에서 들어온 시리즈를 닫는다: 들어온 화면으로 옮긴 뒤 시리즈 화면이 치워지면 닫는다. */
    val onSeriesBack: (() -> Unit) -> Unit = { close ->
        val target = returnRoute
        if (target == null) close()
        else {
            returnRoute = null
            afterLeaving(BottomNavItem.Series.route, close)
            returnTo(target)
        }
    }
    /** 홈·마이페이지에서 연 캐릭터 화면에서 그 화면으로 돌아간다. 캐릭터는 열어 둔 채로 둔다. */
    fun backFromChara() {
        val route = charaReturnRoute ?: return
        charaReturnRoute = null
        returnTo(ReturnTarget(route))
    }
    /** 캐릭터 화면에서 [chara] 를 연다. 뒤로 가면 [from] 으로 돌아온다. */
    fun openChara(chara: com.example.wowagoodsproject.db.character.CharaEntity, from: String) {
        navigateToTab(BottomNavItem.Character.route)
        characterFilterViewModel.resetAll()
        characterViewModel.setSelectedTab(0)
        characterViewModel.selectChara(chara)
        charaReturnRoute = from
    }
    val onSectionBack: (() -> Unit) -> Unit = { close ->
        val route = sectionReturnRoute
        if (route == null) close()
        else {
            sectionReturnRoute = null
            afterLeaving(BottomNavItem.MyPage.route, close)
            returnTo(ReturnTarget(route))
        }
    }
    val onFanSeriesBack: (() -> Unit) -> Unit = { close ->
        if (!fanSeriesDirect) close()
        else {
            fanSeriesDirect = false
            afterLeaving(BottomNavItem.FanArt.route, close)
            navController.popBackStack()
        }
    }

    // 알림을 눌러 들어오면 해당 위치로 이동한다.
    // 공식 굿즈는 공식 탭의 그 시리즈를 열고 상세를 띄우고, 2차창작은 2차창작 탭에서 상세를 띄운다.
    // 신규 굿즈 알림은 소식 화면을 연다.
    LaunchedEffect(openTarget) {
        val target = openTarget ?: return@LaunchedEffect
        if (target is OpenTarget.News) {
            if (navController.currentDestination?.route != "news") openNews()
        } else if (target is OpenTarget.ImportBackup) {
            // 옛 깃허브판이 넘겨 준 백업: 마이페이지로 가서 평소 불러오기처럼 무엇이 바뀌는지 보여 주고 고른 것만 불러온다.
            navigateToTab(BottomNavItem.MyPage.route)
            myPageViewModel.inspectImport(context, target.uri)
        } else if (target is OpenTarget.BetrayGoods) {
            // 배신 굿즈: 배신 굿즈 화면을 열고, 그 장르 → 시리즈 → 상세 순으로 화면이 받아 연다.
            val goods = App.betrayDatabase.betrayDao().goodsById(target.id)
            if (goods != null) {
                com.example.wowagoodsproject.screen.betray.BetrayOpenRequest.goods.value = goods
                if (navController.currentDestination?.route != "betray") navController.navigate("betray") { launchSingleTop = true }
            }
        } else if (target is OpenTarget.Goods && target.isFan) {
            val goods = App.fanDatabase.fanGoodsDao().getById(target.id)
            // 상세를 닫아도 그 굿즈가 든 시리즈 목록이 보이게 시리즈를 열어 둔다.
            if (goods != null && navController.currentDestination?.route != BottomNavItem.FanArt.route) fanSeriesDirect = true
            goods?.let {
                fanArtViewModel.setOpenSeries(it.fanGoodsSeries.trim().ifEmpty { com.example.wowagoodsproject.screen.fan.NO_FAN_SERIES })
                // 예전에 걸어 둔 필터 때문에 그 굿즈가 목록에서 안 보이지 않게 푼다.
                fanFilterViewModel.resetAll()
            }
            navController.navigate(BottomNavItem.FanArt.route) { launchSingleTop = true }
            goods?.let { fanDetailViewModel.selectGoods(it) }
        } else if (target is OpenTarget.Goods) {
            val goods = App.database.goodsDao().getByUid(target.id)
            if (goods != null) {
                // 앱을 막 켠 경우 시리즈 목록이 아직 비어 있을 수 있어 잠깐 기다린다.
                withTimeoutOrNull(5_000) { seriesViewModel.seriesList.first { it.isNotEmpty() } }
                navigateToSeries(goods.goodsSeries)
                detailViewModel.selectGoods(goods)
            } else {
                navigateToTab(BottomNavItem.Series.route)
            }
        }
        onOpenTargetHandled()
    }

    // 화면들은 한 번만 만들어 두고 세로(하단 메뉴)·가로(왼쪽 메뉴) 배치 사이를 옮겨 다닌다.
    // 그래서 화면을 돌려도 보던 화면의 스크롤 위치, 열어 둔 창, 다중 선택 같은 상태가 그대로 남는다.
    val currentOnThemeChange by rememberUpdatedState(onThemeChange)
    val navHost = remember(navController) {
        movableContentOf { modifier: Modifier, widthSizeClass: WindowWidthSizeClass ->
            /** 화면 하나. 아래 여백은 그 화면이 하단 메뉴를 숨기는지에 따라 스스로 정한다. */
            fun androidx.navigation.NavGraphBuilder.screen(
                route: String,
                arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
                enterTransition: (androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.EnterTransition?)? = null,
                exitTransition: (androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.ExitTransition?)? = null,
                popEnterTransition: (androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.EnterTransition?)? = enterTransition,
                popExitTransition: (androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.ExitTransition?)? = exitTransition,
                content: @Composable (androidx.navigation.NavBackStackEntry) -> Unit
            ) = composable(
                route, arguments,
                enterTransition = enterTransition, exitTransition = exitTransition,
                popEnterTransition = popEnterTransition, popExitTransition = popExitTransition
            ) { entry ->
                val underNav = !currentHidesNav(route) && navOverlap > 0.dp
                val bottom = when {
                    underNav -> 0.dp
                    currentHidesNav(route) -> systemBarPadding
                    else -> navBarPadding
                }
                CompositionLocalProvider(
                    com.example.wowagoodsproject.component.LocalBottomOverlap provides if (underNav) navOverlap else 0.dp,
                    com.example.wowagoodsproject.component.LocalSystemBottom provides systemBarPadding
                ) {
                    Box(Modifier.fillMaxSize().padding(bottom = bottom)) { content(entry) }
                }
            }
            NavHost(
                navController = navController,
                startDestination = BottomNavItem.Home.route,
                contentAlignment = androidx.compose.ui.Alignment.TopStart,
                enterTransition = { if (instantMove) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(700)) },
                exitTransition = { if (instantMove) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(700)) },
                // 모든 탭이 같은 바탕(위쪽만 옅게 물든 그라데이션). 머리 줄은 바탕을 칠하지 않아 본문과 이어진다.
                modifier = modifier.then(Modifier.pageBackground())
            ) {
                screen(
                    BottomNavItem.Home.route,
                    exitTransition = {
                        if (slideToSeries && targetState.destination.route == BottomNavItem.Series.route)
                            androidx.compose.animation.slideOutHorizontally(slideSpec) { -it / 3 } +
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(320))
                        else null
                    },
                    popExitTransition = { null }
                ) {
                    com.example.wowagoodsproject.screen.home.HomeScreen(
                        unreadNews = unreadNewsCount,
                        onOpenPending = {
                            navigateToTab(BottomNavItem.MyPage.route)
                            myPageViewModel.setSection("pending")
                            // 뒤로 가기로 구매예정을 닫으면 홈으로 돌아온다
                            sectionReturnRoute = BottomNavItem.Home.route
                        },
                        onOpenWish = {
                            navigateToTab(BottomNavItem.MyPage.route)
                            myPageViewModel.setSection("wish")
                            sectionReturnRoute = BottomNavItem.Home.route
                        },
                        onOpenSeriesByName = { navigateToSeries(it) },
                        onOpenFanSeries = { navigateToFanSeries(it) },
                        onOpenGoodsInSeries = { openGoodsInSeries(it) },
                        onPaneChange = { homePaneSide = it },
                        wishDetail = homeWishDetail,
                        onOpenNews = { openNews() },
                        // 순서 바꾸기를 마치면 마이페이지로 돌아간다
                        onReorderDone = { instantMove = true; navigateToTab(BottomNavItem.MyPage.route) },
                        onWishViewDone = { instantMove = true; navigateToTab(BottomNavItem.MyPage.route) },
                        // 선호 캐릭터 수집 현황: 막대 색은 마이페이지 보유 굿즈 게이지와 같다. '전체 보기'는 캐릭터별 화면
                        myPageViewModel = myPageViewModel,
                        onOpenCharas = { navigateToTab(BottomNavItem.Character.route) },
                        onOpenChara = { openChara(it, BottomNavItem.Home.route) },
                        // 뒤로 가기로 시리즈를 닫으면 홈으로 돌아온다
                        onOpenSeries = { navigateToSeries(it.seriesNm) },
                        onSeeAllSeries = {
                            slideToSeries = false
                            seriesViewModel.clearSelectedSeries()
                            filterViewModel.resetAll()
                            navigateToTab(BottomNavItem.Series.route)
                        },
                        onPullSeries = {
                            seriesViewModel.clearSelectedSeries()
                            filterViewModel.resetAll()
                            navigateToTab(BottomNavItem.Series.route)
                            slideToSeries = true
                        }
                    )
                }
                screen(
                    BottomNavItem.Series.route,
                    enterTransition = {
                        if (slideToSeries && initialState.destination.route == BottomNavItem.Home.route)
                            androidx.compose.animation.slideInHorizontally(slideSpec) { it }
                        else null
                    },
                    popEnterTransition = { null }
                ) {
                    // 들어온 뒤에는 다음 이동부터 기본 전환으로
                    LaunchedEffect(Unit) { kotlinx.coroutines.delay(400); slideToSeries = false }
                    DisposableEffect(Unit) { onDispose { leaveActions.remove(BottomNavItem.Series.route)?.forEach { it() } } }
                    SeriesScreen(
                        widthSizeClass = widthSizeClass,
                        viewModel = seriesViewModel,
                        filterViewModel = filterViewModel,
                        detailViewModel = detailViewModel,
                        listModeViewModel = listModeViewModel,
                        onSeriesBack = onSeriesBack,
                        onColumnsEditDone = { instantMove = true; navigateToTab(BottomNavItem.MyPage.route) }
                    )
                }
                screen(BottomNavItem.Character.route) {
                    DisposableEffect(Unit) { onDispose { leaveActions.remove(BottomNavItem.Character.route)?.forEach { it() } } }
                    CharacterScreen(
                        widthSizeClass = widthSizeClass,
                        onBack = if (charaReturnRoute != null) ({ backFromChara() }) else null,
                        onOpenFavorites = { navController.navigate("favorite_chara") { launchSingleTop = true } },
                        viewModel = characterViewModel,
                        filterViewModel = characterFilterViewModel,
                        listModeViewModel = listModeViewModel,
                        detailViewModel = characterDetailViewModel,
                        onNavigateToSeries = { navigateToSeries(it) },
                        onOpenGoodsInSeries = { openGoodsInSeries(it) },
                        onNavigateToFanSeries = { navigateToFanSeries(it) }
                    )
                }
                screen(BottomNavItem.FanArt.route) {
                    DisposableEffect(Unit) { onDispose { leaveActions.remove(BottomNavItem.FanArt.route)?.forEach { it() } } }
                    FanArtScreen(
                        onBack = { navController.popBackStack() },
                        onNavigateToAdd = { series -> navController.navigate("fan_add?series=${android.net.Uri.encode(series)}") },
                        widthSizeClass = widthSizeClass,
                        viewModel = fanArtViewModel,
                        filterViewModel = fanFilterViewModel,
                        listModeViewModel = listModeViewModel,
                        detailViewModel = fanDetailViewModel,
                        onNavigateToSeries = { navigateToSeries(it) },
                        onSeriesBack = onFanSeriesBack
                    )
                }
                screen(BottomNavItem.Search.route) {
                    SearchScreen(
                        widthSizeClass = widthSizeClass,
                        viewModel = searchViewModel,
                        detailViewModel = searchDetailViewModel,
                        listModeViewModel = listModeViewModel,
                        onNavigateToSeries = { navigateToSeries(it) },
                        onOpenGoodsInSeries = { openGoodsInSeries(it) },
                        onNavigateToFanSeries = { navigateToFanSeries(it) }
                    )
                }
                screen(BottomNavItem.MyPage.route) {
                    DisposableEffect(Unit) { onDispose { leaveActions.remove(BottomNavItem.MyPage.route)?.forEach { it() } } }
                    MyPageScreen(
                        widthSizeClass = widthSizeClass,
                        viewModel = myPageViewModel,
                        listModeViewModel = listModeViewModel,
                        // 굿즈 탭 선호 캐릭터 줄: 그 캐릭터 화면으로(뒤로 가면 마이페이지)
                        onOpenChara = { openChara(it, BottomNavItem.MyPage.route) },
                        pendingListModeViewModel = listModeViewModel,
                        onThemeChange = { currentOnThemeChange(it) },
                        onNavigateToPatchNotes = { navController.navigate("patch_notes") },
                        onNavigateToChangedGoods = {
                            // 새로 열 때마다 미처리만 보이는 처음 상태로 연다.
                            changedGoodsViewModel.setProcessFilter(ProcessFilter.TODO)
                            changedGoodsListState = LazyListState()
                            navController.navigate("changed_goods") { launchSingleTop = true }
                        },
                        onNavigateToNews = { openNews() },
                        // '홈 화면 순서'에서만 쓴다
                        onNavigateToHome = { instantMove = true; navigateToTab(BottomNavItem.Home.route) },
                        // 실제 홈을 위시 보기 바꾸기 모드로 연다
                        onEditHomeWishView = {
                            instantMove = true
                            com.example.wowagoodsproject.screen.home.HomeWishDisplay.startEdit()
                            navigateToTab(BottomNavItem.Home.route)
                        },
                        // 실제 공식 탭을 시리즈 개수 바꾸기 모드로 연다
                        onEditSeriesColumns = {
                            instantMove = true
                            com.example.wowagoodsproject.component.SeriesColumns.startEdit()
                            seriesViewModel.clearSelectedSeries()
                            filterViewModel.resetAll()
                            navigateToTab(BottomNavItem.Series.route)
                        },
                        onOpenFavorites = { navController.navigate("favorite_chara") { launchSingleTop = true } },
                        // 보여 줄 굿즈를 먼저 읽고 연다(먼저 열면 읽는 동안 빈 화면이 비친다)
                        onOpenDetailOrder = {
                            openScope.launch {
                                val sample = com.example.wowagoodsproject.screen.mypage.loadOrderSample()
                                if (navController.currentDestination?.route != BottomNavItem.MyPage.route) return@launch
                                if (sample == null) AppToast.makeText(context, tr(R.string.empty_goods), Toast.LENGTH_SHORT).show()
                                else {
                                    detailOrderSample = sample
                                    instantMove = true
                                    navController.navigate("detail_order") { launchSingleTop = true }
                                }
                            }
                        },
                        onNavigateToSeries = { navigateToSeries(it) },
                        onOpenGoodsInSeries = { openGoodsInSeries(it) },
                        onNavigateToFanSeries = { navigateToFanSeries(it) },
                        onNavigateToFanArt = {
                            resetTab(BottomNavItem.FanArt.route)
                            fanSeriesDirect = false
                            navController.navigate(BottomNavItem.FanArt.route) { launchSingleTop = true }
                        },
                        onNavigateToBetray = { navController.navigate("betray") { launchSingleTop = true } },
                        onSectionBack = onSectionBack
                    )
                }
                // 배신 굿즈: 자체 하단 메뉴를 가진 앱 속 앱. 명조 쪽 하단 메뉴는 숨긴다.
                screen("betray") {
                    BetrayRoot(widthSizeClass = widthSizeClass, onExit = { navController.popBackStack() })
                }
                screen(
                    "fan_edit/{id}",
                    arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.IntType })
                ) { entry ->
                    FanAddScreen(
                        onNavigateBack = { navController.popBackStack() },
                        editGoodsId = entry.arguments?.getInt("id")
                    )
                }
                screen(
                    "fan_add?series={series}",
                    arguments = listOf(androidx.navigation.navArgument("series") { defaultValue = "" })
                ) { entry ->
                    FanAddScreen(
                        onNavigateBack = { navController.popBackStack() },
                        initialSeries = entry.arguments?.getString("series").orEmpty()
                    )
                }
                // 마이페이지 '굿즈 상세 순서': 실제 굿즈 상세를 한 페이지로 띄워 순서를 바꾼다
                screen("detail_order") {
                    com.example.wowagoodsproject.screen.mypage.DetailOrderDialog(detailOrderSample, onDismiss = { instantMove = true; navController.popBackStack("detail_order", inclusive = true) })
                }
                // 캐릭터 화면의 ⇄, 마이페이지 '선호 캐릭터 설정'
                screen("favorite_chara") {
                    com.example.wowagoodsproject.screen.character.FavoriteCharaScreen(characterViewModel, onBack = { navController.popBackStack() })
                }
                screen("patch_notes") {
                    PatchNotesScreen(onNavigateBack = { navController.popBackStack() })
                }
                screen("news") {
                    NewsScreen(
                        widthSizeClass = widthSizeClass,
                        viewModel = newsViewModel,
                        listState = newsListState,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToGoods = { news ->
                            openGoodsFrom(
                                GoodsFocus(news.newsSeries, news.newsChara, news.newsCategory, news.newsPrice)
                            )
                        }
                    )
                }
                screen("changed_goods") {
                    ChangedGoodsScreen(
                        viewModel = changedGoodsViewModel,
                        listState = changedGoodsListState,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToGoods = { goods ->
                            openGoodsFrom(
                                GoodsFocus(goods.goodsSeries, goods.goodsChara, goods.goodsCategory, goods.goodsPrice)
                            )
                        },
                        onOpenGoodsDetail = { goods -> detailViewModel.selectGoods(goods) }
                    )
                }
            }
        }
    }

    com.example.wowagoodsproject.component.GridColumnsGuideHost(listModeViewModel, widthSizeClass)

    // 가로 2번 모드(8인치 이상 태블릿): 굿즈 상세·필터·고르기 창을 열면 본문 위에 겹치는 오른쪽 절반 칸에 연다.
    // 8인치 미만은 1번 모드: 창이 오른쪽에서 덮어서 나온다(AdaptiveSheet 가 알아서 한다).
    val fixedPane = isLandscape && com.example.wowagoodsproject.component.useFixedSidePane()
    val sidePane = com.example.wowagoodsproject.component.rememberSidePaneState()
    // 태블릿은 메뉴를 하단에 띄우고, 휴대폰은 세로면 하단에 붙이고 가로면 왼쪽에 둔다. 키보드가 올라오면 띄운 메뉴는 숨긴다.
    val floatingNav = useFloatingNav()
    val floatingNavSpace = if (floatingNav && !com.example.wowagoodsproject.component.isTypingInLandscape()) FLOATING_NAV_SPACE else 0.dp
    val showFloatingNav = floatingNavSpace > 0.dp && !isInSubScreen
    // 가로 화면: 휴대폰은 시스템 줄을 바깥에서 비켜 두고, 태블릿은 본문을 화면 끝까지 그린다(키보드가 올라오면 바깥에서 비킨다)
    val landscapeBottom = if (floatingNavSpace > 0.dp) WindowInsets.systemBars.asPaddingValues().calculateBottomPadding() else 0.dp
    if (isLandscape) androidx.compose.runtime.SideEffect {
        navBarPadding = 0.dp
        systemBarPadding = landscapeBottom
        navOverlap = landscapeBottom + floatingNavSpace
    }
    val onSideTabClick: (BottomNavItem) -> Unit = { item ->
        // 2번 모드에서 상세 칸이 열려 있으면 탭을 옮기는 것과 동시에 칸을 바로 없앤다.
        sidePane.closeAllNow()
        if (currentRoute == item.route) {
            resetTab(item.route)
        } else {
            charaReturnRoute = null
            moveToTab(item.route)
        }
    }
    val navShift by androidx.compose.animation.core.animateFloatAsState(
        when {
            // 오른쪽 칸이 본문을 덮으면 메뉴가 가리지 않게 왼쪽 절반으로 옮긴다
            fixedPane && sidePane.isOpen -> 1f
            currentRoute == BottomNavItem.Home.route -> homePaneSide.toFloat()
            else -> 0f
        },
        androidx.compose.animation.core.tween(com.example.wowagoodsproject.component.SIDE_PANE_ANIM_MS),
        label = "navShift"
    )
    val floatingBar: @Composable (Modifier) -> Unit = { m ->
        if (showFloatingNav) BoxWithConstraints(modifier = m.fillMaxWidth()) { FloatingNavBar(
            entries = items.map { item ->
                FloatingNavEntry(
                    label = item.label,
                    selected = currentRoute == item.route,
                    selectedIcon = item.selectedIcon,
                    unselectedIcon = item.unselectedIcon,
                    iconRes = item.iconRes(currentRoute == item.route),
                    badge = navBadge(item),
                    onClick = { onSideTabClick(item) }
                )
            },
            modifier = Modifier.padding(
                start = maxWidth / 2 * (-navShift).coerceAtLeast(0f),
                end = maxWidth / 2 * navShift.coerceAtLeast(0f)
            ).fillMaxWidth()
        ) }
    }
    if (isLandscape) CompositionLocalProvider(
        // 세로 모드의 Scaffold 는 기본 글자/아이콘 색을 onBackground 로 깔아 준다.
        // 가로 모드는 Row 만 써서 이 값이 빠지므로, 색을 따로 안 준 글자가 세로와 달라지지 않게 같은 값을 준다.
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        com.example.wowagoodsproject.component.LocalSidePane provides if (fixedPane) sidePane else null
    ) {
      // 상태를 바꾼 직후 '되돌리기' 스낵바를 화면 아래 가운데에 겹쳐 띄운다
      Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.pageBase)
                .then(
                    if (floatingNav) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)).imePadding()
                    else Modifier.safeDrawingPadding()
                )
        ) {
            if (!isInSubScreen && !floatingNav) {
                NavigationRail(
                    containerColor = navBackground,
                    contentColor = navSelected,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    items.forEach { item ->
                        NavigationRailItem(
                            selected = currentRoute == item.route,
                            onClick = { onSideTabClick(item) },
                            label = { TabLabel(item.label) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (navBadge(item)) {
                                            Badge()
                                        }
                                    }
                                ) {
                                    TabIcon(selected = currentRoute == item.route, selectedIcon = item.selectedIcon, unselectedIcon = item.unselectedIcon, iconRes = item.iconRes(currentRoute == item.route))
                                }
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = navSelected,
                                selectedTextColor = navSelected,
                                unselectedIconColor = navUnselected,
                                unselectedTextColor = navUnselected,
                                indicatorColor = navIndicator
                            )
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            if (fixedPane) {
                // 본문은 늘 전체 폭을 쓴다. 굿즈 등을 누르면 오른쪽 절반 칸이 본문 위에 겹쳐 밀려 나온다(본문 배치는 그대로).
                // 가리지 않은 왼쪽은 계속 누를 수 있어 다른 굿즈를 누르면 칸 내용만 바뀐다.
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    navHost(Modifier.fillMaxSize(), widthSizeClassOf(maxWidth))
                    // 세트 구성품처럼 목록 자리를 바꾸는 가운데 칸은 오른쪽 칸에 가리지 않는 왼쪽 절반에 겹쳐 그린다
                    com.example.wowagoodsproject.component.MiddlePaneHost(
                        sidePane,
                        Modifier.align(androidx.compose.ui.Alignment.CenterStart).fillMaxWidth(0.5f).fillMaxHeight(),
                        bottomInset = landscapeBottom + if (showFloatingNav) floatingNavSpace else 0.dp
                    )
                    floatingBar(Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = landscapeBottom))
                    val paneAnim = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(com.example.wowagoodsproject.component.SIDE_PANE_ANIM_MS)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = sidePane.isOpen,
                        enter = androidx.compose.animation.slideInHorizontally(paneAnim) { it },
                        // 닫을 때(같은 굿즈 다시 누르기·닫기·뒤로)는 밀려 나가고, 탭을 옮길 때는 바로 사라진다
                        exit = if (sidePane.closeInstantly) androidx.compose.animation.ExitTransition.None
                        else androidx.compose.animation.slideOutHorizontally(paneAnim) { it },
                        modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd).fillMaxWidth(0.5f).fillMaxHeight()
                    ) {
                        com.example.wowagoodsproject.component.SidePaneHost(
                            sidePane,
                            // 아래 깔린 본문과 갈라 보이게 그림자를 준다
                            Modifier.fillMaxSize().shadow(12.dp, com.example.wowagoodsproject.component.RightPanelShape),
                            bottomInset = landscapeBottom
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    navHost(Modifier.fillMaxSize(), widthSizeClass)
                    floatingBar(Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = landscapeBottom))
                }
            }
        }
        com.example.wowagoodsproject.component.UndoSnackbarHost(
            Modifier.align(androidx.compose.ui.Alignment.BottomCenter).safeDrawingPadding()
                // 띄운 메뉴를 가리지 않게 그 위에 띄운다(배신 굿즈는 자체 메뉴를 띄운다)
                .padding(bottom = if (showFloatingNav || currentRoute == "betray") floatingNavSpace else 0.dp)
                .widthIn(max = 560.dp)
        )
      }
    } else {
        Scaffold(
            snackbarHost = {
                com.example.wowagoodsproject.component.UndoSnackbarHost(
                    Modifier.padding(bottom = if (showFloatingNav || (floatingNav && currentRoute == "betray")) floatingNavSpace else 0.dp)
                )
            },
            bottomBar = {
                if (!isInSubScreen && !floatingNav) {
                    NavigationBar(
                        modifier = Modifier.bottomNavLook(),
                        containerColor = navBackground,
                        contentColor = navSelected,
                        // 탭 묶음이 화면 양 끝에 붙지 않게 상단 머리 줄과 같은 좌우 여백을 준다
                        windowInsets = androidx.compose.material3.NavigationBarDefaults.windowInsets
                            .add(androidx.compose.foundation.layout.WindowInsets(left = com.example.wowagoodsproject.component.BAR_SIDE_MARGIN, right = com.example.wowagoodsproject.component.BAR_SIDE_MARGIN))
                    ) {
                        items.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = {
                                    if (currentRoute == item.route) {
                                        resetTab(item.route)
                                    } else {
                                        charaReturnRoute = null
                                        moveToTab(item.route)
                                    }
                                },
                                label = { TabLabel(item.label) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (navBadge(item)) {
                                                Badge()
                                            }
                                        }
                                    ) {
                                        TabIcon(selected = currentRoute == item.route, selectedIcon = item.selectedIcon, unselectedIcon = item.unselectedIcon, iconRes = item.iconRes(currentRoute == item.route))
                                    }
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = navSelected,
                                    selectedTextColor = navSelected,
                                    unselectedIconColor = navUnselected,
                                    unselectedTextColor = navUnselected,
                                    // 고른 탭은 색으로만 알린다(뒤에 깔리던 알약 바탕은 안 그린다)
                                    indicatorColor = androidx.compose.ui.graphics.Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            val bottom = innerPadding.calculateBottomPadding()
            val systemBottom = androidx.compose.material3.ScaffoldDefaults.contentWindowInsets.asPaddingValues().calculateBottomPadding()
            androidx.compose.runtime.SideEffect {
                systemBarPadding = systemBottom
                navOverlap = if (floatingNav) systemBottom + floatingNavSpace else 0.dp
                if (!isInSubScreen) navBarPadding = bottom
            }
            Box(modifier = Modifier.fillMaxSize()) {
                navHost(Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()), widthSizeClass)
                floatingBar(Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = systemBottom))
            }
        }
    }
}

/** 폭(dp)으로 화면 크기 구분을 정한다(창 크기 구분과 같은 기준: 600 · 840) */
/** 시리즈를 닫을 때 돌아갈 곳: [tab] 탭과, 그 위에 띄워 있던 [sub] 화면(비공식·소식·변경된 굿즈) */
private data class ReturnTarget(val tab: String, val sub: String? = null)

private val TAB_ROUTES = setOf(
    BottomNavItem.Home.route, BottomNavItem.Series.route, BottomNavItem.Search.route,
    BottomNavItem.Character.route, BottomNavItem.MyPage.route
)
private val SUB_ROUTES = setOf(BottomNavItem.FanArt.route, "news", "changed_goods")

private fun widthSizeClassOf(width: androidx.compose.ui.unit.Dp): WindowWidthSizeClass = when {
    width < 600.dp -> WindowWidthSizeClass.Compact
    width < 840.dp -> WindowWidthSizeClass.Medium
    else -> WindowWidthSizeClass.Expanded
}
