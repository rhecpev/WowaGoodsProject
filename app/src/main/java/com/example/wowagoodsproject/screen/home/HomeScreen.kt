package com.example.wowagoodsproject.screen.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.CalendarToday
import com.example.wowagoodsproject.component.horizontalEdgeFade
import com.example.wowagoodsproject.component.pageBackground
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.runtime.*
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.charaLabel
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.series.SeriesEntity
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.ui.theme.AppStyles

/**
 * 홈: 맨 위 오른쪽에 보유예정 · 소식 단추, 아래로 묶음들(마이페이지 '홈 화면 순서'에서 순서를 바꾼다).
 * 머리 줄과 본문은 한 장의 옅은 색 바탕으로 이어 구분선을 두지 않는다. 묶음은 둥근 카드.
 * - 선호 캐릭터 수집 현황: 보유 굿즈의 캐릭터 비율 게이지(마이페이지와 같다). '전체 보기'는 보유 굿즈 목록으로.
 * - 최신 시리즈: 좌우로 넘기는 카드 줄. '전체 보기'는 공식 탭으로.
 * 캐릭터마다 공식 수집률을 보여 주던 예전 선호 캐릭터 묶음([FavoriteCollectionCard])은 캐릭터별 화면 맨 위로 옮겼다.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(),
    unreadNews: Int = 0,
    onOpenPending: () -> Unit,
    onOpenNews: () -> Unit,
    /** 선호 캐릭터 수집 현황 카드의 보유 굿즈 게이지(마이페이지와 같은 값) */
    myPageViewModel: com.example.wowagoodsproject.screen.mypage.MyPageViewModel,
    /** 선호 캐릭터 수집 현황 '전체 보기': 캐릭터별 화면 */
    onOpenCharas: () -> Unit,
    /** 선호 캐릭터 줄을 누르면 그 캐릭터 화면 */
    onOpenChara: (CharaEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onSeeAllSeries: () -> Unit,
    /** 공식 묶음 끝에서 당겨 공식 탭으로 갈 때(오른쪽에서 밀려 들어오는 전환) */
    onPullSeries: () -> Unit = onSeeAllSeries,
    /** 순서 바꾸기를 마쳤을 때(저장·취소): 마이페이지 설정으로 돌아간다 */
    onReorderDone: () -> Unit = {},
    /** 순서 바꾸기를 취소했을 때(기기 뒤로 가기 포함) */
    onReorderCancel: () -> Unit = onReorderDone
) {
    val recentSeries by viewModel.recentSeries.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val savedOrder by HomeSectionOrder.order.collectAsState()
    // 마이페이지 '홈 화면 순서'를 누르면 이 화면이 순서 바꾸기 모드로 열린다: 묶음을 끌어서 바꾸고 저장·취소
    val editing by HomeSectionOrder.editing.collectAsState()
    var editOrder by remember(editing) { mutableStateOf(savedOrder) }
    var dragging by remember { mutableStateOf(false) }
    val order = if (editing) editOrder else savedOrder
    val context = androidx.compose.ui.platform.LocalContext.current
    // 다른 탭으로 나가면 순서 바꾸기는 저장하지 않고 끝낸다. 저장·취소도 여기서 끝낸다(먼저 끝내면 옮겨 가기 전에 화면이 들썩인다)
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { HomeSectionOrder.editing.value = false } }
    // 기기 뒤로 가기는 '취소'와 같다(홈이 첫 화면이라 그냥 두면 앱이 닫힌다)
    androidx.activity.compose.BackHandler(enabled = editing) { onReorderCancel() }

    // 머리 줄과 본문을 한 장의 옅은 색 바탕으로 이어 구분선 없이 일체감을 준다
    Column(modifier = Modifier.fillMaxSize().pageBackground()) {
        // 보유예정과 소식은 스크롤해도 위에 고정한다. 아래 선 없이 바탕과 이어진다.
        com.example.wowagoodsproject.component.PageHeader(title = tr(R.string.nav_home)) {
            IconButton(onClick = onOpenPending) {
                Icon(Icons.Default.LocalShipping, contentDescription = tr(R.string.common_pending_goods))
            }
            IconButton(onClick = onOpenNews) {
                BadgedBox(badge = { if (unreadNews > 0) Badge() }) {
                    Icon(Icons.Default.Notifications, contentDescription = tr(R.string.common_news))
                }
            }
        }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            // 묶음을 끄는 동안은 화면이 스크롤되지 않게
            .verticalScroll(rememberScrollState(), enabled = !dragging)
            .padding(bottom = AppStyles.paddingLarge)
    ) {

        // 묶음을 순서대로(구분선 없이 묶음 머리말로 나눈다). 선호 캐릭터가 없어도 묶음은 남기고 정하는 길(화살표)을 안내한다.
        com.example.wowagoodsproject.component.ReorderableColumn(
            items = order,
            key = { it.id },
            editing = editing,
            onMove = { from, to -> editOrder = HomeSectionOrder.move(editOrder, from, to - from) },
            label = { it.label },
            spacing = if (editing) 12.dp else 0.dp,
            onDraggingChange = { dragging = it },
            modifier = if (editing) Modifier.padding(horizontal = 8.dp) else Modifier
        ) { section ->
          // 순서 바꾸기 중에는 오른쪽 위 손잡이가 화살표를 가리지 않게 비켜 둔다
          Column(modifier = if (editing) Modifier.padding(end = 40.dp, bottom = 12.dp) else Modifier) {
            when (section) {
                HomeSectionOrder.Section.FAVORITES -> {
                    HomeFavoriteShareCard(
                        myPageViewModel,
                        favorites = favorites,
                        loaded = loaded,
                        onSeeAll = onOpenCharas,
                        onOpenChara = onOpenChara,
                        roundedBar = true,
                        sampleIfEmpty = editing,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
                    )
                }
                HomeSectionOrder.Section.RECENT_SERIES -> {
                    SectionHeader(title = section.label, actionLabel = tr(R.string.home_go_official), onAction = onSeeAllSeries)
                    // 세로 두 줄, 가로로 넘긴다. 위→아래, 왼쪽→오른쪽 순서(최신이 왼쪽 위).
                    // 카드 폭은 세로 폰에서 두 칸 반쯤 보이게(오른쪽에 다음 카드가 걸쳐 보여 넘길 수 있음을 알린다).
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val cardWidth = ((maxWidth - 16.dp * 2 - 12.dp) / 2.3f).coerceIn(SERIES_CARD_MIN_WIDTH, 280.dp)
                        // 오른쪽 끝에서 더 당기면 화살표가 나타나고, 충분히 당겼다 놓으면 공식 탭으로 간다
                        PullToOpenRow(onOpen = onPullSeries) { pullModifier ->
                        val rowState = androidx.compose.foundation.lazy.rememberLazyListState()
                        LazyRow(
                            state = rowState,
                            modifier = pullModifier.horizontalEdgeFade(rowState),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentSeries.chunked(2), key = { col -> col.first().series.seriesNm }) { col ->
                                Column(modifier = Modifier.width(cardWidth), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    // 카드 높이를 글자 수와 상관없이 같게 맞춘다(사진 칸 + 글자 칸 고정)
                                    val cardHeight = cardWidth * SERIES_CARD_IMAGE_RATIO_INV + seriesCardTextHeight()
                                    col.forEach { s ->
                                        HomeSeriesCard(s, onClick = { onOpenSeries(s.series) }, modifier = Modifier.fillMaxWidth().height(cardHeight))
                                    }
                                    // 홀수 개면 마지막 칸 아래를 비워 둔다(높이를 맞춘다)
                                    if (col.size == 1) Spacer(modifier = Modifier.fillMaxWidth().height(cardHeight))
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
    // 순서 바꾸기 중에는 하단 메뉴를 숨기고 그 자리에 저장·취소 줄을 둔다(MainScreen 이 메뉴를 숨긴다)
    if (editing) com.example.wowagoodsproject.component.ReorderBar(
        onReset = if (editOrder != HomeSectionOrder.DEFAULT) ({ editOrder = HomeSectionOrder.DEFAULT }) else null,
        onCancel = onReorderCancel,
        onSave = {
            HomeSectionOrder.set(context, editOrder)
            onReorderDone()
        }
    )
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    com.example.wowagoodsproject.component.SectionHeader(
        title = title,
        modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = AppStyles.paddingLarge + 4.dp, bottom = 6.dp)
    ) { SeeAllLink(actionLabel, onAction) }
}

/** 홈 카드 바탕: 공통 둥근 카드 */
@Composable
private fun HomeCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    com.example.wowagoodsproject.component.SoftCard(modifier = modifier, content = content)

/** 카드·묶음 머리말 오른쪽의 '전체 보기 >' */
@Composable
private fun SeeAllLink(actionLabel: String, onClick: () -> Unit, showText: Boolean = false) =
    com.example.wowagoodsproject.component.SeeAllLink(
        if (showText) tr(R.string.home_see_all) else null, onClick, contentDescription = actionLabel
    )

/**
 * 홈 맨 위 '선호 캐릭터 수집 현황' 카드. '전체 보기'는 캐릭터별 화면.
 * 선호 캐릭터마다 공식 수집률 줄(사진 · 왕관 · 막대 · 보유/구매예정/미보유/수집제외 · %), 셋까지 보이고 화살표로 펼친다.
 * 막대 색은 마이페이지 보유 굿즈 게이지의 캐릭터 색과 같다. 선호 캐릭터가 없으면 정하는 길을 안내한다.
 */
@Composable
fun HomeFavoriteShareCard(
    myPageViewModel: com.example.wowagoodsproject.screen.mypage.MyPageViewModel,
    favorites: List<HomeChara>,
    onSeeAll: () -> Unit,
    onOpenChara: (CharaEntity) -> Unit,
    modifier: Modifier = Modifier,
    /** '전체 보기'의 읽어 주는 이름(어디로 가는지) */
    seeAllLabel: String = tr(R.string.home_go_charas),
    /** 켜면 제목 아래 전체 보유 굿즈 캐릭터 비율 게이지(마이페이지) */
    showOwnedGauge: Boolean = false,
    /** 카드 제목 */
    title: String = tr(R.string.home_fav_share),
    /** 첫 값을 받기 전이면 '선호 캐릭터 없음' 안내를 띄우지 않는다(받고 나서 줄이 나타난다) */
    loaded: Boolean = true,
    /** 끄면 캐릭터 줄의 수집제외 수를 숨긴다(홈: 보유 · 구매예정 · 미보유만) */
    showStatusCounts: Boolean = true,
    /** 켜면 수집 막대 양 끝을 둥글게(홈) */
    roundedBar: Boolean = false,
    /** 켜면 선호 캐릭터가 없을 때 안내 대신 예시 줄을 보여 준다(홈 순서 바꾸기) */
    sampleIfEmpty: Boolean = false
) {
    val o = com.example.wowagoodsproject.screen.mypage.rememberOwnedShares(myPageViewModel)
    // 홈 전용: 수집제외 굿즈도 게이지·% 분모에 넣을지(앱을 다시 열어도 유지)
    var includeExcluded by remember { mutableStateOf(HomeFavPrefs.includeExcluded) }
    val charaList by myPageViewModel.charaList.collectAsState()
    val samples = remember(sampleIfEmpty, loaded, favorites, charaList) {
        if (sampleIfEmpty && loaded && favorites.isEmpty()) sampleFavorites(charaList) else emptyList()
    }
    val sampleColors by com.example.wowagoodsproject.component.rememberCharaColors(
        remember(samples) { samples.map { it.chara.charaNm } }, remember(samples) { samples.map { it.chara } }
    )
    val rows = samples.ifEmpty { favorites }
    val shown = if (!showOwnedGauge && includeExcluded) rows.map { it.copy(countExcluded = true) } else rows
    HomeCard(modifier) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                // 홈은 화살표만, 마이페이지(게이지 카드)는 글자도
                SeeAllLink(seeAllLabel, onSeeAll, showText = showOwnedGauge)
            }
            if (!showOwnedGauge && rows.isNotEmpty()) {
                // 수집제외 항목 포함 토글: 켜면 수집제외 굿즈까지 분모에 넣어 게이지와 %를 다시 센다
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .toggleable(
                            value = includeExcluded,
                            role = androidx.compose.ui.semantics.Role.Switch,
                            onValueChange = { includeExcluded = it; HomeFavPrefs.includeExcluded = it }
                        )
                ) {
                    Text(
                        text = tr(R.string.home_fav_include_excluded),
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.Switch(
                        checked = includeExcluded,
                        onCheckedChange = null,
                        modifier = Modifier.scale(0.75f)
                    )
                }
            }
            if (showOwnedGauge) {
                com.example.wowagoodsproject.screen.mypage.OwnedGoodsGaugeBar(o, modifier = Modifier.padding(end = 8.dp, top = 4.dp, bottom = 12.dp))
                // 게이지 · 범례와 선호 캐릭터 줄 사이 얇은 실선.
                // outlineVariant 는 카드 위 대비가 1.3 안팎이라 다크에서 안 보여, 헤더 선 색(모든 테마 ≈1.8~1.9)을 1px 로 쓴다
                androidx.compose.material3.HorizontalDivider(
                    thickness = androidx.compose.ui.unit.Dp.Hairline,
                    color = AppStyles.headerDivider,
                    modifier = Modifier.padding(end = 8.dp, bottom = 4.dp)
                )
            }
            if (!loaded) {
                Spacer(modifier = Modifier.height(8.dp))
            } else if (rows.isEmpty()) {
                // 선호 캐릭터가 없으면 정하는 길(캐릭터별 화면)을 안내한다
                Text(
                    text = tr(R.string.home_fav_empty),
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp, top = 4.dp, bottom = 8.dp)
                )
            } else {
                if (samples.isNotEmpty()) Text(
                    text = tr(R.string.home_fav_sample),
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp, top = 4.dp)
                )
                // 홈은 제목과 캐릭터 줄 사이를 넉넉히 띄운다(마이페이지는 게이지·선이 이미 사이에 있다)
                Spacer(modifier = Modifier.height(if (showOwnedGauge) 4.dp else 12.dp))
                FavoriteCollectionCard(
                    favorites = shown,
                    colors = if (samples.isNotEmpty()) sampleColors else o.colors,
                    onOpenChara = onOpenChara,
                    showTitle = false,
                    showStatusCounts = showStatusCounts,
                    roundedBar = roundedBar,
                    horizontalPadding = 0.dp,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}

/** 선호 캐릭터가 없을 때 홈 순서 바꾸기에서 보여 줄 예시 줄. 캐릭터는 실제 목록에서, 수는 지어낸 값이다(저장하지 않는다). */
private fun sampleFavorites(charas: List<CharaEntity>): List<HomeChara> =
    charas.filter { it.charaUrl.isNotEmpty() }.take(3)
        .zip(listOf(intArrayOf(18, 3, 9, 2), intArrayOf(12, 2, 14, 1), intArrayOf(6, 4, 20, 3))) { c, n ->
            HomeChara(chara = c, gotten = n[0], pending = n[1], notGotten = n[2], excluded = n[3])
        }

/**
 * 선호 캐릭터 공식 수집률 묶음(예전 홈 '선호 캐릭터' 묶음과 같은 모양). 캐릭터별 화면 맨 위에 둔다.
 * 캐릭터마다 한 줄(사진 · 막대 · 보유/구매예정/미보유/수집제외 · %, 줄 사이 점선), 셋까지 보이고 아래 화살표로 펼친다.
 * [horizontalPadding] 은 줄 좌우 여백(감싸는 목록에 이미 여백이 있으면 줄인다).
 */
@Composable
fun FavoriteCollectionCard(
    favorites: List<HomeChara>,
    colors: Map<String, Color>,
    onOpenChara: (CharaEntity) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
    /** 끄면 '선호 캐릭터' 제목 없이 줄만(홈 카드 안에 넣을 때) */
    showTitle: Boolean = true,
    /** 끄면 줄마다 수집제외 수를 숨긴다(보유 · 구매예정 · 미보유만) */
    showStatusCounts: Boolean = true,
    /** 켜면 수집 막대 양 끝을 둥글게 */
    roundedBar: Boolean = false
) {
    if (favorites.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    // 펼치면 1등 캐릭터 줄이 화면 맨 위에 오게 스크롤한다(펼친 채로 돌아왔을 때는 움직이지 않는다)
    val firstRowRequester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    var firstRowCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val windowHeight = androidx.compose.ui.platform.LocalView.current.height.toFloat()
    var expandTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(expandTick) {
        if (expandTick > 0) {
            // 늘어난 높이가 자리 잡은 뒤에
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            val c = firstRowCoords?.takeIf { it.isAttached } ?: return@LaunchedEffect
            val width = c.size.width.toFloat()
            // 줄 윗부분이 화면 위로 가려져 있으면 줄 위끝만, 아니면 화면보다 긴 영역을 보이라고 하면
            // 스크롤 쪽은 그 위끝을 화면 맨 위에 맞춘다
            val topHidden = c.positionInWindow().y < c.boundsInWindow().top
            val height = if (topHidden) 1f else windowHeight * 2
            firstRowRequester.bringIntoView(androidx.compose.ui.geometry.Rect(0f, 0f, width, height))
        }
    }
    // 펼친 목록의 끝이 화면 아래로 넘어가면, 접는 화살표를 화면 아래 끝에 붙여 따라오게 띄운다(굿즈 목록의 시리즈 머리처럼)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val stickMarginPx = with(density) { 8.dp.toPx() }
    val minRowsPx = with(density) { 64.dp.toPx() }
    var rowsTop by remember { mutableFloatStateOf(0f) }
    var arrowHeight by remember { mutableFloatStateOf(0f) }
    var arrowLift by remember { mutableFloatStateOf(0f) }
    Column(
        modifier = modifier.fillMaxWidth().onGloballyPositioned { c ->
            if (!expanded) { arrowLift = 0f; return@onGloballyPositioned }
            val fullBottom = c.positionInWindow().y + c.size.height
            val visibleBottom = c.boundsInWindow().bottom
            // 화살표는 첫 줄 아래보다 위로는 올라가지 않는다
            val maxLift = (c.size.height - arrowHeight - rowsTop - minRowsPx).coerceAtLeast(0f)
            arrowLift = (fullBottom - visibleBottom + stickMarginPx).coerceIn(0f, maxLift)
        }
    ) {
        if (showTitle) Text(
            text = tr(R.string.home_favorites),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            modifier = Modifier.padding(start = horizontalPadding, end = horizontalPadding, top = 8.dp, bottom = 8.dp)
        )
        Column(modifier = Modifier.onGloballyPositioned { rowsTop = it.positionInParent().y }) {
            (if (expanded) favorites else favorites.take(3)).forEachIndexed { i, it ->
                // 캐릭터 줄 사이 점선(홈은 위아래로 띄워 줄을 또렷이 가른다)
                if (i > 0) DottedDivider(Modifier.padding(horizontal = horizontalPadding, vertical = if (roundedBar) 8.dp else 0.dp))
                Box(
                    modifier = if (i == 0) Modifier
                        .bringIntoViewRequester(firstRowRequester)
                        .onGloballyPositioned { c -> firstRowCoords = c }
                    else Modifier
                ) {
                    HomeCharaRow(it, rank = i + 1, color = colors[it.chara.charaNm], horizontalPadding = horizontalPadding, showStatusCounts = showStatusCounts, roundedBar = roundedBar, onClick = { onOpenChara(it.chara) })
                }
            }
        }
        if (favorites.size > 3) {
            // 스크롤할 때마다 다시 그리지 않게, 떠 있는지 바뀔 때만 반영한다
            val floating by remember { derivedStateOf { arrowLift > stickMarginPx } }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { arrowHeight = it.size.height.toFloat() }
                    .offset { androidx.compose.ui.unit.IntOffset(0, -arrowLift.toInt()) },
                contentAlignment = Alignment.Center
            ) {
                // 떠 있을 때는 아래 줄과 겹치므로 동그란 바탕을 깐다
                Box(
                    modifier = Modifier
                        .then(
                            if (floating) Modifier
                                .shadow(3.dp, CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                            else Modifier
                        )
                        .clip(CircleShape)
                        .clickable { expanded = !expanded; if (expanded) expandTick++ }
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = tr(if (expanded) R.string.home_fav_less else R.string.home_fav_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}


/** 최신 시리즈 카드 최소 폭: 이 폭으로 한 줄 칸 수를 정한다 */
private val SERIES_CARD_MIN_WIDTH = 130.dp

/** 최신 시리즈 카드 사진 칸의 가로:세로 = 16:9. 높이를 폭에서 구할 때 쓰는 역수(9/16) */
private const val SERIES_CARD_IMAGE_RATIO_INV = 9f / 16f

/**
 * 카드 글자 칸(이름 두 줄 + 날짜 한 줄 + 위아래 여백)의 높이. 카드마다 같아야 줄이 맞으므로 고정값이다.
 * 글자 크기 설정을 키우면 그만큼(1.5배까지) 같이 늘려 잘리지 않게 한다.
 */
@Composable
private fun seriesCardTextHeight(): androidx.compose.ui.unit.Dp =
    64.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.5f)

private fun HomeChara.fraction(): Float = if (total > 0) gotten.toFloat() / total else 0f
private fun HomeChara.complete(): Boolean = total > 0 && gotten == total
/** 보유 + 구매예정 비율(막대의 옅은 부분 끝) */
private fun HomeChara.fractionWithPending(): Float = if (total > 0) ((gotten + pending).toFloat() / total).coerceAtMost(1f) else 0f

@Composable
private fun CharaAvatar(item: HomeChara, size: androidx.compose.ui.unit.Dp) {
    Image(
        painter = rememberAsyncImagePainter(model = item.chara.charaUrl.ifEmpty { null }),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

/** 막대(바탕선 위 채운 막대, 마이페이지 수집 현황과 같은 선 스타일). 바탕선 두께는 막대와 같다. */
@Composable
internal fun CollectBar(item: HomeChara, color: Color?, thick: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, rounded: Boolean = false) {
    // 둥글게 할 때는 바탕선째 알약 모양으로 잘라 채운 막대 왼쪽 끝도 함께 둥글게 한다
    val shape = if (rounded) androidx.compose.foundation.shape.RoundedCornerShape(50) else androidx.compose.ui.graphics.RectangleShape
    Box(modifier = modifier.height(thick).clip(shape), contentAlignment = Alignment.CenterStart) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thick)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        val barColor = if (item.complete()) AppStyles.colorGotten else color ?: MaterialTheme.colorScheme.primary
        // 구매예정: 보유 막대 뒤로 같은 색을 옅게(마이페이지 수집 현황과 같다)
        if (item.pending > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.fractionWithPending())
                    .height(thick)
                    .background(barColor.copy(alpha = com.example.wowagoodsproject.component.PENDING_BAR_ALPHA), shape)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(item.fraction())
                .height(thick)
                .background(barColor, shape)
        )
    }
}

/** 수집률 */
@Composable
internal fun CountPercent(item: HomeChara, emphasized: Boolean = false) {
    val base = if (item.complete()) AppStyles.colorGotten else MaterialTheme.colorScheme.primary
    // 강조(홈)는 칸 가운데, 그 밖은 오른쪽 끝. 칸 폭은 줄마다 같게 둔다
    Column(horizontalAlignment = if (emphasized) Alignment.CenterHorizontally else Alignment.End, modifier = Modifier.width(if (emphasized) HOME_PERCENT_WIDTH else 40.dp)) {
        Text(
            // 버림: 다 모았을 때만 100%
            text = "${(item.fraction() * 100).toInt()}%",
            // 강조(홈): 더 크고 두껍게, 색은 글자색 쪽으로 섞어 진하게
            style = if (emphasized) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                else AppStyles.textCardSmall.copy(fontWeight = FontWeight.Bold),
            color = if (emphasized) androidx.compose.ui.graphics.lerp(base, MaterialTheme.colorScheme.onSurface, 0.25f) else base,
            maxLines = 1
        )
    }
}

/** 선호 캐릭터 한 줄([rank] 는 선호 순위, 1부터): 사진 | 막대, 그 아래 보유 · 구매예정 · 미보유 · 수집제외 수 | % */
@Composable
private fun HomeCharaRow(item: HomeChara, rank: Int, color: Color?, horizontalPadding: androidx.compose.ui.unit.Dp, showStatusCounts: Boolean, roundedBar: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        // 홈 모양은 막대를 왕관 바로 아래 높이에 두려고 위에 맞춘다(%는 사진 세로 가운데에 따로 맞춘다)
        verticalAlignment = if (roundedBar) Alignment.Top else Alignment.CenterVertically
    ) {
        // 1·2·3등은 사진 오른쪽 위에 작은 금·은·동 왕관(사진 위에서도 보이게 동그란 바탕)
        Box {
            CharaAvatar(item, 52.dp)
            if (com.example.wowagoodsproject.component.rankCrownColor(rank) != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(18.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.wowagoodsproject.component.RankCrown(rank, Modifier.size(13.dp))
                }
            }
        }
        // 막대와 아래 숫자 줄은 폭이 같다. 사진 · 막대와 숫자 · % 를 한 줄에서 세로 가운데로 맞춘다.
        // 홈 모양(둥근 막대)은 %를 크게. 왕관(사진 오른쪽 위로 3dp 튀어나옴)과 막대가 붙지 않게 사이를 띄운다
        Spacer(modifier = Modifier.width(14.dp))
        CharaCollectStats(
            item, color,
            Modifier.weight(1f).then(if (roundedBar) Modifier.padding(top = HOME_BAR_TOP) else Modifier),
            showStatusCounts, roundedBar
        )
        Spacer(modifier = Modifier.width(if (roundedBar) HOME_PERCENT_GAP else 8.dp))
        if (roundedBar) {
            Box(modifier = Modifier.height(52.dp), contentAlignment = Alignment.Center) {
                CountPercent(item, emphasized = true)
            }
        } else {
            CountPercent(item)
        }
    }
}

/** 수집 현황 막대 · 보유/구매예정/미보유/수집제외 수(선호 캐릭터 수집 현황 · 캐릭터별 목록 줄) */
@Composable
internal fun CharaCollectStats(item: HomeChara, color: Color?, modifier: Modifier = Modifier, showStatusCounts: Boolean = true, roundedBar: Boolean = false) {
    Column(modifier = modifier) {
        CollectBar(item, color, 8.dp, Modifier.fillMaxWidth(), rounded = roundedBar)
        Spacer(modifier = Modifier.height(6.dp))
        Row {
            // 홈: 맨 앞에 전체 수. 수집제외를 포함하면 그 수를 '+n' 으로 덧붙인다
            if (roundedBar) StatusCount(
                tr(R.string.common_all), item.gotten + item.pending + item.notGotten,
                MaterialTheme.colorScheme.onSurface, Modifier.weight(1f),
                extra = if (item.countExcluded && item.excluded > 0) item.excluded else 0
            )
            StatusCount(tr(R.string.common_status_gotten), item.gotten, AppStyles.colorGotten, Modifier.weight(1f))
            StatusCount(tr(R.string.common_status_pending), item.pending, AppStyles.colorPending, Modifier.weight(1f))
            StatusCount(tr(R.string.common_status_none), item.notGotten, AppStyles.colorNotGotten, Modifier.weight(1f))
            // 홈은 수집제외 칸을 빼고 전체 수의 '+n' 으로만 보인다
            if (showStatusCounts && !roundedBar) StatusCount(tr(R.string.common_status_excluded), item.excluded, AppStyles.colorExcluded, Modifier.weight(1f))
        }
    }
}

/** 홈 선호 캐릭터 줄: 막대와 % 사이 간격, % 칸 폭 */
private val HOME_PERCENT_GAP = 16.dp
/** 홈 선호 캐릭터 줄: 사진 위끝에서 막대 위끝까지. 왕관(위로 3dp 튀어나온 18dp)의 아래끝 15dp 바로 밑 */
private val HOME_BAR_TOP = 18.dp
private val HOME_PERCENT_WIDTH = 46.dp

/** 홈 선호 캐릭터 수집 현황의 '수집제외 항목 포함' 설정 */
internal object HomeFavPrefs {
    private const val KEY = "home_fav_include_excluded"
    private val prefs get() = com.example.wowagoodsproject.App.appContext
        .getSharedPreferences("wowa_prefs", android.content.Context.MODE_PRIVATE)
    var includeExcluded: Boolean
        get() = prefs.getBoolean(KEY, false)
        set(v) { prefs.edit().putBoolean(KEY, v).apply() }
}

/** 캐릭터 줄 사이의 점선 */
@Composable
internal fun DottedDivider(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.outlineVariant
    androidx.compose.foundation.Canvas(modifier = modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(0f, size.height / 2),
            end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2),
            strokeWidth = 1.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
        )
    }
}

@Composable
private fun StatusCount(label: String, n: Int, color: Color, modifier: Modifier, extra: Int = 0) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            // [extra] 는 수집제외 색으로 '+n' 을 덧붙인다
            text = if (extra > 0) androidx.compose.ui.text.buildAnnotatedString {
                append("$n")
                withStyle(androidx.compose.ui.text.SpanStyle(color = AppStyles.colorExcluded)) { append("+$extra") }
            } else androidx.compose.ui.text.AnnotatedString("$n"),
            style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1
        )
    }
}

/** 최신 시리즈 카드: 사진, 이름, 날짜 · 보유/전체 */
@Composable
private fun HomeSeriesCard(item: HomeSeries, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = rememberAsyncImagePainter(model = item.series.seriesUrl.ifEmpty { null }),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            // 선호 캐릭터 굿즈가 있는 시리즈
            if (item.hasFavorite) {
                // 선호 캐릭터 표시와 같은 하트(캐릭터 칩의 하트), 사진 위에서도 보이게 동그란 바탕 위에
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(24.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Favorite,
                        contentDescription = tr(R.string.home_series_has_favorite),
                        tint = com.example.wowagoodsproject.ui.theme.AppStyles.colorFavorite,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = DataTr.series(item.series.seriesNm),
                style = AppStyles.textCardTitle.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.series.seriesDate.isNotBlank()) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = listOf(item.series.seriesDate, if (item.total > 0) "${item.gotten}/${item.total}" else "")
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 이만큼 당겼다 놓으면 연다 */
private val PULL_OPEN_DISTANCE = 48.dp

/**
 * 가로 목록 오른쪽 끝에서 더 당기는 동작. 당긴 만큼 목록이 왼쪽으로 밀리고 비운 자리 가운데에 화살표가 나타난다.
 * [PULL_OPEN_DISTANCE] 이상 당겼다 놓으면 [onOpen]. [content] 에는 목록에 붙일 수정자를 준다.
 */
@Composable
private fun PullToOpenRow(onOpen: () -> Unit, content: @Composable (Modifier) -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val threshold = with(density) { PULL_OPEN_DISTANCE.toPx() }
    val maxPull = threshold * 1.6f
    val pull = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnOpen by androidx.compose.runtime.rememberUpdatedState(onOpen)
    val connection = remember(threshold) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            // 당겨 둔 채 되돌리면 목록보다 먼저 당김을 줄인다
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (pull.value <= 0f || available.x <= 0f) return androidx.compose.ui.geometry.Offset.Zero
                val used = minOf(available.x, pull.value)
                scope.launch { pull.snapTo(pull.value - used) }
                return androidx.compose.ui.geometry.Offset(used, 0f)
            }
            // 끝에 닿아 남은 왼쪽 끌기만 당김으로 쓴다(손가락으로 끌 때만, 관성은 제외)
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (source != androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput || available.x >= 0f) return androidx.compose.ui.geometry.Offset.Zero
                // 멀리 당길수록 덜 따라온다
                val resist = 0.8f * (1f - pull.value / maxPull).coerceIn(0.1f, 1f)
                scope.launch { pull.snapTo((pull.value - available.x * resist).coerceAtMost(maxPull)) }
                return androidx.compose.ui.geometry.Offset(available.x, 0f)
            }
            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (pull.value <= 0f) return androidx.compose.ui.unit.Velocity.Zero
                // 열 때는 당긴 자리 그대로 화면째 밀려 나간다(되돌리면 튄다)
                if (pull.value >= threshold) currentOnOpen() else pull.animateTo(0f)
                return available
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth().nestedScroll(connection)) {
        content(Modifier.offset { androidx.compose.ui.unit.IntOffset(-pull.value.toInt(), 0) })
        val progress = (pull.value / threshold).coerceIn(0f, 1f)
        if (pull.value > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(with(density) { pull.value.toDp() })
                    .padding(end = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    // 다 당기면 강조색으로 바뀌어 놓으면 열린다는 것을 알린다
                    tint = if (progress >= 1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp).graphicsLayer { alpha = progress; scaleX = 0.6f + 0.4f * progress; scaleY = 0.6f + 0.4f * progress }
                )
            }
        }
    }
}
