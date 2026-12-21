package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.component.AppAlertDialog

import androidx.compose.runtime.mutableIntStateOf
import com.example.wowagoodsproject.component.SubTabLayout
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import com.example.wowagoodsproject.component.BulkStatusButtons
import com.example.wowagoodsproject.component.BulkSelectionSlot
import com.example.wowagoodsproject.component.BulkSelection
import com.example.wowagoodsproject.component.SubTabStrip
import com.example.wowagoodsproject.component.SidePanelLayout
import com.example.wowagoodsproject.component.BulkStatusArea
import com.example.wowagoodsproject.component.GridColumnsBar
import com.example.wowagoodsproject.component.rememberGridColumns
import com.example.wowagoodsproject.component.WhatsNewDialog
import com.example.wowagoodsproject.isNewerVersion
import androidx.compose.material.icons.automirrored.filled.MenuBook
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import kotlinx.coroutines.launch
import android.os.Build
import android.Manifest
import com.example.wowagoodsproject.component.MultiSelectToggle
import com.example.wowagoodsproject.component.rememberGoodsSelection
import com.example.wowagoodsproject.component.swipeToChangeTab
import com.example.wowagoodsproject.component.purchaseInfo
import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ChangeCircle
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.toSize
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.delay
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.BuildConfig
import com.example.wowagoodsproject.UpdateManager
import com.example.wowagoodsproject.UpdateWorker
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.FanGoodsListContent
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsDetailViewModel
import com.example.wowagoodsproject.component.GoodsFilterDialog
import com.example.wowagoodsproject.component.GoodsListContent
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.ListModeViewModel
import com.example.wowagoodsproject.component.ProgressDialog
import com.example.wowagoodsproject.component.SetGoodsDetailDialog
import com.example.wowagoodsproject.component.filterFanGoodsList
import com.example.wowagoodsproject.component.filterGoodsList
import com.example.wowagoodsproject.component.CompactSearchField
import com.example.wowagoodsproject.screen.search.filterWords
import com.example.wowagoodsproject.component.seriesOptions
import com.example.wowagoodsproject.component.filterPendingInfo
import com.example.wowagoodsproject.component.PendingInfoFilterBar
import com.example.wowagoodsproject.component.findSetGoods
import com.example.wowagoodsproject.component.getSetComponents
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.navigation.TopBarAction
import com.example.wowagoodsproject.component.ActiveFilter
import com.example.wowagoodsproject.component.ActiveFilterChips
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.component.rememberCharaColors
import com.example.wowagoodsproject.component.charaShares
import com.example.wowagoodsproject.component.CharaShareGauge
import com.example.wowagoodsproject.component.pageBackground
import com.example.wowagoodsproject.component.softCard
import com.example.wowagoodsproject.component.FavoriteCollectionList
import com.example.wowagoodsproject.ui.theme.AppStyles
import com.example.wowagoodsproject.ui.theme.AppTheme

@Composable
fun MyPageScreen(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: MyPageViewModel = viewModel(),
    listModeViewModel: ListModeViewModel = viewModel(),
    /** 구매예정 굿즈 화면의 보기 방식. 보유 굿즈([listModeViewModel])와 따로 기억한다. */
    pendingListModeViewModel: ListModeViewModel = viewModel(key = "pendingListModeDefault"),
    detailViewModel: GoodsDetailViewModel = viewModel(),
    /** 굿즈 탭 맨 위 선호 캐릭터 수집 현황(홈과 같은 카드)의 값 */
    favoriteCollectionViewModel: com.example.wowagoodsproject.screen.home.HomeViewModel = viewModel(),
    /** 선호 캐릭터 줄을 누르면 그 캐릭터 화면 */
    onOpenChara: (CharaEntity) -> Unit = {},
    onThemeChange: (Int) -> Unit = {},
    onNavigateToPatchNotes: () -> Unit = {},
    /** 버전별 변경점 화면 */
    onNavigateToChangedGoods: () -> Unit = {},
    onNavigateToNews: () -> Unit = {},
    onNavigateToSeries: (String) -> Unit = {},
    /** 공식 굿즈의 시리즈로 옮겨 그 굿즈 상세를 띄운다(세트 창의 구성품 시리즈명). */
    onOpenGoodsInSeries: (GoodsEntity) -> Unit = { onNavigateToSeries(it.goodsSeries) },
    /** 비공식 굿즈의 시리즈 이름을 누르면 비공식 탭의 그 시리즈로 간다 */
    onNavigateToFanSeries: (String) -> Unit = {},
    onNavigateToFanArt: () -> Unit = {},
    onNavigateToBetray: () -> Unit = {},
    /** '홈 화면 순서': 홈으로 가서 순서 바꾸기 모드로 연다 */
    onNavigateToHome: () -> Unit = {},
    /** '시리즈 개수': 공식 탭을 개수 바꾸기 모드로 연다 */
    onEditSeriesColumns: () -> Unit = {},
    /** '굿즈 상세 순서': 순서 바꾸기 페이지를 연다 */
    onOpenDetailOrder: () -> Unit = {},
    /** 선호 캐릭터와 순서를 정하는 화면 열기 */
    onOpenFavorites: () -> Unit = {},
    /** 뒤로 가기로 목록(구매예정 등)을 닫을 때. 홈에서 바로 연 목록이면 홈으로 옮긴 뒤에 닫는다. */
    onSectionBack: ((close: () -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val charaList by viewModel.charaList.collectAsState()
    val charaCollection by viewModel.charaCollection.collectAsState()
    val officialOwnedGoods by viewModel.officialGottenGoods.collectAsState()
    val allSeriesGoods by viewModel.allSeriesGoods.collectAsState()
    val fanOwnedGoods by viewModel.fanGottenGoods.collectAsState()
    val officialWishGoods by viewModel.officialWishGoods.collectAsState()
    val fanWishGoods by viewModel.fanWishGoods.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val isGridMode by listModeViewModel.isGridMode.collectAsState()
    val isPendingGridMode by pendingListModeViewModel.isGridMode.collectAsState()
    // 구매예정 달력(PendingCalendar)은 구매예정 목록 위에 한 겹 더 여는 화면이다:
    // 마이페이지 → 구매예정 목록 → 달력. 뒤로 가기는 달력을 닫고 목록으로 돌아간다. 구매예정을 새로 열면 늘 목록부터.
    var pendingCalendarMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val currentSection by viewModel.currentSection.collectAsState()
    // 마이페이지 첫 화면의 세부 탭(굿즈 · 유저 데이터 · 굿즈 데이터 업데이트 · 설정 · 앱 정보). 하위 화면에 다녀와도 그대로
    var myPageTab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    // '위시 굿즈'(3.6)는 보유 굿즈 목록과 같은 화면이다. 그 화면이 보여 줄 목록만 위시로 바꾼다.
    val wishSection = currentSection == "wish"
    val officialGottenGoods = if (wishSection) officialWishGoods else officialOwnedGoods
    val fanGottenGoods = if (wishSection) fanWishGoods else fanOwnedGoods
    val selectedCharaFilter by viewModel.selectedCharaFilter.collectAsState()
    val selectedCategoryFilter by viewModel.selectedCategoryFilter.collectAsState()
    val selectedSeriesFilter by viewModel.selectedSeriesFilter.collectAsState()
    val showFilterDialog by viewModel.showFilterDialog.collectAsState()
    val selectedGoods by detailViewModel.selectedGoods.collectAsState()
    val latestVersion by viewModel.latestVersion.collectAsState()
    // 플레이로 깐 앱: 플레이에 올라온 새 버전(앱을 켤 때·'현재 버전'을 누를 때 확인한다)
    val playUpdate by com.example.wowagoodsproject.AppUpdater.playUpdate.collectAsState()
    val isImporting by viewModel.isImporting.collectAsState()
    val importProgress by viewModel.importProgress.collectAsState()
    val isExporting by viewModel.isExporting.collectAsState()
    val storageItems by viewModel.storageItems.collectAsState()
    val isCleaning by viewModel.isCleaning.collectAsState()
    var showStorageSheet by remember { mutableStateOf(false) }
    val exportPreview by viewModel.exportPreview.collectAsState()
    var showExportPreview by remember { mutableStateOf(false) }
    // 마이페이지 첫 화면에 올 때마다 정리할 수 있는 크기를 다시 잰다('용량 정리' 옆 표시).
    LaunchedEffect(currentSection) { if (currentSection == null) viewModel.refreshStorage(context) }
    val exportProgress by viewModel.exportProgress.collectAsState()
    val unreadNewsCount by viewModel.unreadNewsCount.collectAsState()
    val changedGoodsCount by viewModel.changedGoodsCount.collectAsState()
    val pendingOfficialGoods by viewModel.pendingOfficialGoods.collectAsState()
    val pendingFanGoods by viewModel.pendingFanGoods.collectAsState()
    val pendingInfoFilter by viewModel.pendingInfoFilter.collectAsState()
    val isUpdating by UpdateManager.isRunning.collectAsState()

    var selectedThemeMode by remember { mutableIntStateOf(App.getThemeMode()) }
    // 구매예정 목록에서 일괄 적용할 굿즈들
    var selectedPendingOfficialIds by remember { mutableStateOf(emptySet<Int>()) }
    var selectedPendingFanIds by remember { mutableStateOf(emptySet<Int>()) }
    var selectedSetGoods by remember { mutableStateOf<GoodsEntity?>(null) }
    var setDialogComponent by remember { mutableStateOf<GoodsEntity?>(null) }
    // 세트 창에서 상세로 넘어온 구성품: 목록을 그 굿즈 자리로 옮기고 반짝인다
    var jumpGoodsId by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(currentSection) { jumpGoodsId = null }

    val prefs = remember { context.getSharedPreferences("wowa_prefs", android.content.Context.MODE_PRIVATE) }
    // 업데이트가 끝나면(isUpdating 이 false 로 바뀌면) 마지막 업데이트 정보를 다시 읽는다.
    val lastUpdateTime = remember(isUpdating) { prefs.getString("last_update_time", null) }
    val lastUpdateTotal = remember(isUpdating) { prefs.getInt("last_update_total", -1) }
    var manualUsedToday by remember { mutableIntStateOf(readManualUpdateCount(prefs)) }

    // 마지막 업데이트 항목을 연속 10번 누르면 수동 업데이트 횟수 제한이 10분간 풀린다.
    var bypassUntil by remember { mutableLongStateOf(prefs.getLong(MANUAL_LIMIT_BYPASS_KEY, 0L)) }
    var bypassTapCount by remember { mutableIntStateOf(0) }
    var lastBypassTapTime by remember { mutableLongStateOf(0L) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // 해제 중에는 남은 시간을 초 단위로 갱신한다.
    LaunchedEffect(bypassUntil) {
        while (bypassUntil > System.currentTimeMillis()) {
            nowMillis = System.currentTimeMillis()
            delay(1000)
        }
        nowMillis = System.currentTimeMillis()
    }
    val bypassRemainMillis = (bypassUntil - nowMillis).coerceAtLeast(0L)
    val isLimitBypassed = bypassRemainMillis > 0L

    val onBypassTap: () -> Unit = {
        val now = System.currentTimeMillis()
        // 연속 탭으로 인정하는 간격
        bypassTapCount = if (now - lastBypassTapTime <= BYPASS_TAP_INTERVAL_MS) bypassTapCount + 1 else 1
        lastBypassTapTime = now

        when {
            bypassTapCount >= BYPASS_TAP_COUNT -> {
                bypassTapCount = 0
                bypassUntil = now + BYPASS_DURATION_MS
                prefs.edit().putLong(MANUAL_LIMIT_BYPASS_KEY, bypassUntil).apply()
                Toast.makeText(
                    context,
                    tr(R.string.mypage_bypass_on),
                    Toast.LENGTH_SHORT
                ).show()
            }

            bypassTapCount >= BYPASS_TAP_COUNT - 3 -> {
                Toast.makeText(
                    context,
                    tr(R.string.mypage_bypass_left, BYPASS_TAP_COUNT - bypassTapCount),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val onManualUpdate: () -> Unit = {
        val count = readManualUpdateCount(prefs)
        val bypassed = bypassUntil > System.currentTimeMillis()

        when {
            // 이미 돌고 있으면 횟수를 차감하지 않는다.
            UpdateManager.isRunning.value -> {
                Toast.makeText(context, tr(R.string.mypage_already_updating), Toast.LENGTH_SHORT).show()
            }

            bypassed || count < MANUAL_UPDATE_LIMIT -> {
                // 제한이 해제된 동안 쓴 횟수는 오늘치에서 차감하지 않는다.
                if (!bypassed) {
                    prefs.edit()
                        .putString("manual_update_date", todayKey())
                        .putInt("manual_update_count", count + 1)
                        .apply()
                    manualUsedToday = count + 1
                }
                // 재시도 대기 중인 이전 요청이 있으면 새 요청으로 바꿔 바로 실행되게 한다.
                WorkManager.getInstance(context).enqueueUniqueWork(
                    MANUAL_UPDATE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<UpdateWorker>().build()
                )
            }

            else -> {
                Toast.makeText(
                    context,
                    tr(R.string.mypage_manual_limit, MANUAL_UPDATE_LIMIT),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        // 바로 불러오지 않고, 지금 데이터와 무엇이 다른지 항목별로 보여 준 뒤 고른 것만 불러온다.
        uri?.let { viewModel.inspectImport(context, it) }
    }

    val selection = rememberGoodsSelection()
    // 공식/2차창작은 id 가 겹칠 수 있으니 탭을 옮기면 선택을 비운다.
    LaunchedEffect(selectedTab) { selection.clear() }
    LaunchedEffect(currentSection) { selection.exit() }

    val clearSection: () -> Unit = {
        viewModel.setSection(null)
        viewModel.clearGoodsFilters()
        selectedPendingOfficialIds = emptySet()
        selectedPendingFanIds = emptySet()
    }
    val backFromSection: () -> Unit = { onSectionBack?.invoke(clearSection) ?: clearSection() }
    BackHandler(enabled = currentSection != null) { backFromSection() }
    // 나중에 등록한 처리기가 먼저 받는다: 달력이 열려 있으면 달력만 닫는다
    BackHandler(enabled = currentSection == "pending" && pendingCalendarMode) { pendingCalendarMode = false }
    LaunchedEffect(currentSection) { if (currentSection != "pending") pendingCalendarMode = false }

    val gridColumns = rememberGridColumns(listModeViewModel, widthSizeClass)
    val pendingGridColumns = rememberGridColumns(pendingListModeViewModel, widthSizeClass)
    val isLandscape = widthSizeClass != WindowWidthSizeClass.Compact

    // 아래 목록들은 굿즈 수만큼 도는 계산이라 화면이 다시 그려질 때마다 하면 안 된다.
    // (테마 변경처럼 화면 전체가 recomposition 될 때 특히 비싸다)
    val favoriteCharaNames = remember(charaList) {
        charaList.filter { it.charaIsFavorite }.map { it.charaNm }.toSet()
    }

    val goodsCharaList = remember(officialGottenGoods, fanGottenGoods, favoriteCharaNames) {
        (officialGottenGoods + fanGottenGoods)
            .flatMap { it.chara.split(",").map { c -> c.trim() } }
            .distinct()
            .filter { it.isNotEmpty() }
            .sortedByDescending { charaNm -> charaNm in favoriteCharaNames }
    }

    val combinedCategoryList = remember(officialGottenGoods, fanGottenGoods) {
        (officialGottenGoods + fanGottenGoods)
            .map { it.category }
            .distinct()
            .filter { it.isNotEmpty() && it != CATEGORY_SET }
            .sorted()
    }

    // 보유·위시 목록의 검색어. 다른 목록으로 옮기면 비운다.
    var goodsQuery by androidx.compose.runtime.saveable.rememberSaveable(currentSection) { mutableStateOf("") }
    val goodsWords = remember(goodsQuery) { com.example.wowagoodsproject.screen.search.searchWords(goodsQuery) }

    val filteredOfficialGoods = remember(officialGottenGoods, selectedCharaFilter, selectedCategoryFilter, selectedSeriesFilter, goodsWords) {
        filterGoodsList(
            list = officialGottenGoods,
            charaFilter = selectedCharaFilter,
            categoryFilter = selectedCategoryFilter,
            seriesFilter = selectedSeriesFilter
        ).filterWords(goodsWords)
    }
    val filteredFanGoods = remember(fanGottenGoods, selectedCharaFilter, selectedCategoryFilter, selectedSeriesFilter, goodsWords) {
        filterFanGoodsList(
            list = fanGottenGoods,
            charaFilter = selectedCharaFilter,
            categoryFilter = selectedCategoryFilter,
            seriesFilter = selectedSeriesFilter
        ).filterWords(goodsWords)
    }

    val combinedSeriesList = remember(officialGottenGoods, fanGottenGoods) {
        seriesOptions(officialGottenGoods + fanGottenGoods)
    }
    val pendingSeriesList = remember(pendingOfficialGoods, pendingFanGoods) {
        seriesOptions(pendingOfficialGoods + pendingFanGoods)
    }

    // 구매예정 목록에도 같은 캐릭터/카테고리 필터를 쓴다. 고를 수 있는 값은 구매예정 굿즈에서 뽑는다.
    val pendingCharaList = remember(pendingOfficialGoods, pendingFanGoods, favoriteCharaNames) {
        (pendingOfficialGoods + pendingFanGoods)
            .flatMap { it.chara.split(",").map { c -> c.trim() } }
            .distinct()
            .filter { it.isNotEmpty() }
            .sortedByDescending { charaNm -> charaNm in favoriteCharaNames }
    }

    val pendingCategoryList = remember(pendingOfficialGoods, pendingFanGoods) {
        (pendingOfficialGoods + pendingFanGoods)
            .map { it.category }
            .distinct()
            .filter { it.isNotEmpty() && it != CATEGORY_SET }
            .sorted()
    }

    // 캐릭터/카테고리만 건 목록. 구매 정보 필터 칩의 숫자는 여기서 센다.
    val charaFilteredPendingOfficial = remember(pendingOfficialGoods, selectedCharaFilter, selectedCategoryFilter, selectedSeriesFilter) {
        filterGoodsList(
            list = pendingOfficialGoods,
            charaFilter = selectedCharaFilter,
            categoryFilter = selectedCategoryFilter,
            seriesFilter = selectedSeriesFilter
        )
    }
    val charaFilteredPendingFan = remember(pendingFanGoods, selectedCharaFilter, selectedCategoryFilter, selectedSeriesFilter) {
        filterFanGoodsList(
            list = pendingFanGoods,
            charaFilter = selectedCharaFilter,
            categoryFilter = selectedCategoryFilter,
            seriesFilter = selectedSeriesFilter
        )
    }
    val filteredPendingOfficial = remember(charaFilteredPendingOfficial, pendingInfoFilter) {
        charaFilteredPendingOfficial.filterPendingInfo(pendingInfoFilter)
    }
    val filteredPendingFan = remember(charaFilteredPendingFan, pendingInfoFilter) {
        charaFilteredPendingFan.filterPendingInfo(pendingInfoFilter)
    }

    // 세트 다이얼로그에서 상태를 바꿔도 아래에 깔린 굿즈 다이얼로그가 최신 값을 보여주도록 다시 조회한다.
    // 구매예정 목록에서 연 굿즈도 배송/구매 정보를 바꾸면 바로 보이도록 구매예정 목록에서도 찾는다.
    val displayedGoods = remember(selectedGoods, allSeriesGoods, fanOwnedGoods, fanWishGoods, pendingFanGoods) {
        selectedGoods?.let { selected ->
            when (selected) {
                is GoodsEntity -> allSeriesGoods.find { it.goodsUid == selected.goodsUid } ?: selected
                is FanGoodsEntity -> (fanOwnedGoods + fanWishGoods + pendingFanGoods)
                    .find { it.fanGoodsId == selected.fanGoodsId } ?: selected
                else -> selected
            }
        }
    }

    displayedGoods?.let { goods ->
        val officialGoods = goods as? GoodsEntity
        val fanGoods = goods as? FanGoodsEntity
        val parentSet = officialGoods?.let { findSetGoods(it, allSeriesGoods) }
        val setComponents = parentSet?.let { getSetComponents(it, allSeriesGoods) } ?: emptyList()
        GoodsDetailDialog(
            official = fanGoods == null,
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
            isPending = goods.status == GoodsStatus.PENDING,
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
            onToggleGotten = {
                officialGoods?.let { viewModel.toggleOfficialGotten(it) }
                fanGoods?.let { viewModel.toggleFanGotten(it) }
                detailViewModel.dismissDialog()
            },
            onSetPending = {
                officialGoods?.let { viewModel.setOfficialPending(it) }
                fanGoods?.let { viewModel.setFanPending(it) }
                detailViewModel.dismissDialog()
            },
            purchaseInfo = goods.purchaseInfo,
            shippingDate = goods.shippingDate,
            onToggleShipping = {
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(Date())
                val date = if (goods.shippingDate.isEmpty()) today else ""
                officialGoods?.let { viewModel.setShipping(setOf(it.goodsUid), emptySet(), date) }
                fanGoods?.let { viewModel.setShipping(emptySet(), setOf(it.fanGoodsId), date) }
            },
            quantity = goods.quantity,
            onQuantityChange = { q ->
                officialGoods?.let { viewModel.setOfficialQuantity(it, q) }
                fanGoods?.let { viewModel.setFanQuantity(it, q) }
            },
            onSavePendingInfo = { info ->
                officialGoods?.let { viewModel.saveOfficialPendingInfo(it, info) }
                fanGoods?.let { viewModel.saveFanPendingInfo(it, info) }
                detailViewModel.dismissDialog()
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
            highlightChara = selectedCharaFilter,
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
                // 달력 보기에는 옮길 목록이 없다. 넣어 두면 나중에 달력을 끌 때 뒤늦게 움직인다
                jumpGoodsId = component.goodsUid.takeIf { id -> !pendingCalendarMode && (if (currentSection == "pending") filteredPendingOfficial else filteredOfficialGoods).any { it.goodsUid == id } }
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

    if (showFilterDialog) {
        val filterCharaNames = if (currentSection == "pending") pendingCharaList else goodsCharaList
        GoodsFilterDialog(
            widthSizeClass = widthSizeClass,
            charaList = charaList.filter { chara -> filterCharaNames.contains(chara.charaNm) },
            categoryList = if (currentSection == "pending") pendingCategoryList else combinedCategoryList,
            selectedCharaFilter = selectedCharaFilter,
            selectedCategoryFilter = selectedCategoryFilter,
            onCharaSelect = { viewModel.setCharaFilter(it) },
            onCategorySelect = { viewModel.setCategoryFilter(it) },
            onClearFilter = {
                viewModel.setCharaFilter(null); viewModel.setCategoryFilter(null); viewModel.setSeriesFilter(null)
            },
            onDismiss = { viewModel.setShowFilterDialog(false) },
            seriesList = if (currentSection == "pending") pendingSeriesList else combinedSeriesList,
            selectedSeriesFilter = selectedSeriesFilter,
            onSeriesSelect = { viewModel.setSeriesFilter(it) },
            // 지금 보는 목록(보유 또는 구매예정)의 굿즈에서만 대표 사진을 고른다.
            scopeGoods = if (currentSection == "pending") pendingOfficialGoods + pendingFanGoods
            else officialGottenGoods + fanGottenGoods
        )
    }


    if (showStorageSheet) {
        StorageCleanSheet(
            items = storageItems,
            cleaning = isCleaning,
            onClean = { targets -> viewModel.cleanStorage(context, targets) },
            onDismiss = { showStorageSheet = false }
        )
    }

    // 데이터 입력·추출은 배신 굿즈 장르 마이페이지와 같은 화면 묶음을 쓴다(BackupFlows.kt).
    val importPlan by viewModel.importPlan.collectAsState()
    val inspectProgress by viewModel.inspectProgress.collectAsState()
    ImportFlow(
        inspectProgress = inspectProgress,
        plan = importPlan,
        isImporting = isImporting,
        importProgress = importProgress,
        onImport = { uri, selected -> viewModel.importData(context, uri, RestoreParts.of(selected)) },
        onDismiss = { viewModel.dismissImportPlan() }
    )
    val exportGenres by viewModel.exportGenres.collectAsState()
    val exportSelection by viewModel.exportSelection.collectAsState()
    ExportFlow(
        show = showExportPreview,
        preview = exportPreview,
        selection = exportSelection,
        genres = exportGenres,
        onSelectionChange = { viewModel.setExportSelection(it) },
        isExporting = isExporting,
        exportProgress = exportProgress,
        onExport = {
            showExportPreview = false
            viewModel.exportData(context)
        },
        onDismiss = { showExportPreview = false }
    )

    // 마이페이지 첫 화면은 홈·공식과 같은 바탕(머리 줄과 본문이 구분선 없이 이어진다)
    Column(modifier = Modifier.fillMaxSize().then(if (currentSection == null) Modifier.pageBackground() else Modifier)) {
        val topActions: @Composable RowScope.() -> Unit = {
                // 필터와 보기 방식 전환은 보유/구매예정 양쪽에 있고, 보기 방식은 화면마다 따로 기억한다.
                if (currentSection == "goods" || currentSection == "wish" || currentSection == "pending") {
                    TopBarAction(
                        icon = Icons.Default.FilterList,
                        contentDescription = tr(R.string.common_filter),
                        onClick = { viewModel.setShowFilterDialog(true) },
                        active = selectedCharaFilter != null || selectedCategoryFilter != null || selectedSeriesFilter != null
                    )
                }
                if (currentSection == "goods" || currentSection == "wish") {
                    TopBarAction(
                        icon = if (isGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = tr(R.string.common_toggle_view),
                        onClick = { listModeViewModel.toggleGridMode() }
                    )
                } else if (currentSection == "pending") {
                    // 달력 보기: 구매일·배송·수령예정일을 월 달력으로. 다시 누르면 목록으로 돌아간다.
                    TopBarAction(
                        icon = Icons.Default.CalendarMonth,
                        contentDescription = tr(R.string.cal_view),
                        onClick = {
                            pendingCalendarMode = !pendingCalendarMode
                            selection.exit()
                            selectedPendingOfficialIds = emptySet()
                            selectedPendingFanIds = emptySet()
                        },
                        active = pendingCalendarMode
                    )
                    if (!pendingCalendarMode) {
                        TopBarAction(
                            icon = if (isPendingGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = tr(R.string.common_toggle_view),
                            onClick = { pendingListModeViewModel.toggleGridMode() }
                        )
                    }
                } else if (currentSection == null) {
                    // 보유예정: 홈과 같은 자리(머리 줄 오른쪽). 늦어진 주문이 있으면 빨간 점
                    val pendingOverdueHeader by viewModel.pendingOverdue.collectAsState()
                    IconButton(onClick = { viewModel.setSection("pending") }) {
                        BadgedBox(badge = { if (pendingOverdueHeader) Badge() }) {
                            Icon(Icons.Default.LocalShipping, contentDescription = tr(R.string.common_pending_goods))
                        }
                    }
                    IconButton(onClick = onNavigateToNews) {
                        BadgedBox(
                            badge = {
                                if (unreadNewsCount > 0) {
                                    Badge()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = tr(R.string.common_news),
                                tint = if (unreadNewsCount > 0) MaterialTheme.colorScheme.primary
                                else LocalContentColor.current
                            )
                        }
                    }
                }
        }
        val topTitle = when (currentSection) {
                "goods" -> tr(R.string.common_owned_goods)
                "wish" -> tr(R.string.common_wish_goods)
                "pending" -> tr(R.string.common_pending_goods)
                else -> tr(R.string.mypage_title)
            }
        if (currentSection == null) {
            com.example.wowagoodsproject.component.PageHeader(title = topTitle, actions = topActions)
        } else TopBar(
            title = topTitle,
            onBack = when {
                currentSection == "pending" && pendingCalendarMode -> ({ pendingCalendarMode = false })
                currentSection != null -> backFromSection
                else -> null
            },
            actions = topActions
        )
        if (currentSection == "goods" || currentSection == "wish" || currentSection == "pending") {
            ActiveFilterChips(
                filters = listOfNotNull(
                    selectedCharaFilter?.let { ActiveFilter(it) { viewModel.setCharaFilter(null) } },
                    selectedSeriesFilter?.let { ActiveFilter(it) { viewModel.setSeriesFilter(null) } },
                    selectedCategoryFilter?.let { ActiveFilter(it) { viewModel.setCategoryFilter(null) } }
                ),
                onClearAll = {
                    viewModel.setCharaFilter(null); viewModel.setCategoryFilter(null); viewModel.setSeriesFilter(null)
                }
            )
        }

        if (currentSection == null) {
            // 줄 하나하나를 따로 만들어 두고, 세로 화면은 묶음 카드로, 가로 화면은 두 칸짜리 표처럼 배치한다.
            val pendingRow: @Composable () -> Unit = {
                val pendingTotal = pendingOfficialGoods.size + pendingFanGoods.size
                // 수령 예정일이 지났거나 배송이 오래 걸리는 구매예정 굿즈가 있으면 빨간 점
                val pendingOverdue by viewModel.pendingOverdue.collectAsState()
                SettingsRow(
                    icon = Icons.Default.LocalShipping,
                    title = tr(R.string.common_pending_goods),
                    alert = pendingOverdue,
                    trailing = if (pendingTotal > 0) {
                        { StatusPill(text = tr(R.string.common_count, pendingTotal), color = AppStyles.colorPending) }
                    } else null,
                    onClick = { viewModel.setSection("pending") }
                )
            }
            val wishRow: @Composable () -> Unit = {
                val wishTotal = officialWishGoods.size + fanWishGoods.size
                SettingsRow(
                    icon = Icons.Default.Favorite,
                    title = tr(R.string.common_wish_goods),
                    trailing = if (wishTotal > 0) {
                        { StatusPill(text = tr(R.string.common_count, wishTotal), color = AppStyles.colorWish) }
                    } else null,
                    onClick = { viewModel.setSection("wish") }
                )
            }
            val changedRow: @Composable () -> Unit = {
                // 아직 처리하지 않은 변경 기록이 있으면 빨간 점
                SettingsRow(
                    icon = Icons.Default.ChangeCircle,
                    title = tr(R.string.common_changed_goods),
                    alert = changedGoodsCount > 0,
                    trailing = if (changedGoodsCount > 0) {
                        { StatusPill(text = tr(R.string.common_count, changedGoodsCount), color = MaterialTheme.colorScheme.primary) }
                    } else null,
                    onClick = onNavigateToChangedGoods
                )
            }
            val fanArtRow: @Composable () -> Unit = {
                SettingsRow(
                    icon = Icons.Default.Palette,
                    title = tr(R.string.common_unofficial),
                    onClick = onNavigateToFanArt
                )
            }
            val betrayRow: @Composable () -> Unit = {
                SettingsRow(
                    icon = Icons.Default.Diversity3,
                    title = tr(R.string.common_betray_goods),
                    onClick = onNavigateToBetray
                )
            }
            // 마이페이지 세부 탭: 굿즈 | 설정(앱 정보 포함).
            // 알릴 것이 있는 줄(빨간 점·새 버전)이 들어 있는 탭은 탭 이름에도 빨간 점을 붙인다.
            val pendingOverdueTab by viewModel.pendingOverdue.collectAsState()
            val hasNewVersionTab = run {
                val latest = latestVersion
                if (com.example.wowagoodsproject.AppUpdater.checksRelease) latest != null && isNewerVersion(latest, BuildConfig.VERSION_NAME)
                else playUpdate != null
            }
            val tabTitles = listOf(
                tr(R.string.common_goods),
                tr(R.string.mypage_tab_settings)
            )
            // 보유예정은 머리 줄 아이콘에 점이 붙으므로 굿즈 탭은 변경된 굿즈만 본다
            val tabAlerts = listOf(changedGoodsCount > 0, hasNewVersionTab)
            SubTabLayout(
                tabs = tabTitles,
                selectedIndex = myPageTab.coerceAtMost(tabTitles.lastIndex),
                onSelect = { myPageTab = it },
                vertical = isLandscape,
                alerts = tabAlerts,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(AppStyles.paddingLarge),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    when (myPageTab.coerceAtMost(tabTitles.lastIndex)) {
                        0 -> {
                            // 홈과 같은 선호 캐릭터 수집 현황. '전체 보기'는 보유 굿즈 목록
                            val favoriteCollection by favoriteCollectionViewModel.favorites.collectAsState()
                            com.example.wowagoodsproject.screen.home.HomeFavoriteShareCard(
                                myPageViewModel = viewModel,
                                favorites = favoriteCollection,
                                loaded = favoriteCollectionViewModel.loaded.collectAsState().value,
                                onSeeAll = { viewModel.setSection("goods") },
                                onOpenChara = onOpenChara,
                                seeAllLabel = tr(R.string.common_owned_goods),
                                showOwnedGauge = true,
                                title = tr(R.string.mypage_collection_status)
                            )
                            // 비공식 · 위시 · 변경된 굿즈: 동그라미 아이콘 한 줄
                            val wishTotal = officialWishGoods.size + fanWishGoods.size
                            Row(
                                modifier = Modifier.fillMaxWidth().softCard().padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                CircleShortcut(Icons.Default.Palette, tr(R.string.common_unofficial), onClick = onNavigateToFanArt, modifier = Modifier.weight(1f))
                                CircleShortcut(
                                    Icons.Default.Favorite, tr(R.string.common_wish_goods),
                                    count = wishTotal, countColor = AppStyles.colorWish,
                                    onClick = { viewModel.setSection("wish") }, modifier = Modifier.weight(1f)
                                )
                                CircleShortcut(
                                    Icons.Default.ChangeCircle, tr(R.string.common_changed_goods),
                                    count = changedGoodsCount, countColor = MaterialTheme.colorScheme.primary,
                                    alert = changedGoodsCount > 0,
                                    onClick = onNavigateToChangedGoods, modifier = Modifier.weight(1f)
                                )
                            }
                            SettingsGroup(title = null) {
                                betrayRow()
                            }
                        }
                        // 설정: 언어·테마·절전 다크, 화면 순서, 그 아래 데이터(유저 데이터·굿즈 데이터 업데이트)
                        1 -> {
                            // 언어 · 테마 · 절전 모드일 때 다크 테마
                            // 설정은 모두 한 줄짜리 목록으로 보여 준다(지금 값은 제목 아래 작은 글씨).
                            SettingsGroup(title = tr(R.string.mypage_tab_settings)) {
                                var languageOpen by remember { mutableStateOf(false) }
                                // 누르면 국기와 언어가 2x2 로 놓인 창이 뜬다
                                SettingsRow(
                                    icon = Icons.Default.Language,
                                    title = tr(R.string.language_title),
                                    subtitle = com.example.wowagoodsproject.i18n.currentLanguageName(),
                                    onClick = { languageOpen = true }
                                )
                                if (languageOpen) com.example.wowagoodsproject.i18n.LanguagePickerDialog(onDismiss = { languageOpen = false })
                                SettingsDivider()
                                SettingsRow(
                                    icon = Icons.Default.Favorite,
                                    // 캐릭터별 탭의 선호 캐릭터 설정 버튼과 같은 그림
                                    iconContent = { com.example.wowagoodsproject.screen.character.SwapArrowsIcon(size = 20.dp) },
                                    title = tr(R.string.fav_chara_setting),
                                    onClick = onOpenFavorites
                                )
                                SettingsDivider()
                                var themeOpen by remember { mutableStateOf(false) }
                                SettingsRow(
                                    icon = Icons.Default.ColorLens,
                                    title = tr(R.string.mypage_theme),
                                    subtitle = AppTheme.fromId(selectedThemeMode).label,
                                    onClick = { themeOpen = true }
                                )
                                if (themeOpen) ThemePickerDialog(
                                    selected = selectedThemeMode,
                                    onSelect = { selectedThemeMode = it; onThemeChange(it) },
                                    onDismiss = { themeOpen = false }
                                )
                                SettingsDivider()
                                // 고른 테마는 그대로 두고 절전 모드인 동안만 다크로 그린다. 켜짐/꺼짐은 오른쪽 스위치로 보여 준다.
                                val darkOnPowerSave by com.example.wowagoodsproject.ui.theme.PowerSaveDark.enabled.collectAsState()
                                SettingsRow(
                                    icon = Icons.Default.DarkMode,
                                    title = tr(R.string.mypage_power_save_dark_short),
                                    subtitle = tr(if (darkOnPowerSave) R.string.common_on else R.string.common_off),
                                    onClick = { com.example.wowagoodsproject.ui.theme.PowerSaveDark.set(context, !darkOnPowerSave) },
                                    trailing = {
                                        Switch(
                                            checked = darkOnPowerSave,
                                            onCheckedChange = { com.example.wowagoodsproject.ui.theme.PowerSaveDark.set(context, it) }
                                        )
                                    }
                                )
                            }
                            SettingsGroup(title = tr(R.string.mypage_group_order)) {
                                // 실제 홈을 순서 바꾸기 모드로 연다
                                SettingsRow(
                                    icon = Icons.Default.Home,
                                    title = tr(R.string.mypage_home_order),
                                    onClick = {
                                        com.example.wowagoodsproject.screen.home.HomeSectionOrder.editing.value = true
                                        onNavigateToHome()
                                    }
                                )
                                SettingsDivider()
                                SettingsRow(
                                    icon = Icons.AutoMirrored.Filled.Sort,
                                    title = tr(R.string.mypage_detail_order),
                                    onClick = onOpenDetailOrder
                                )
                                SettingsDivider()
                                // 공식·비공식 시리즈 목록 한 줄에 놓는 카드 수(실제 공식 탭에서 막대로 1~10)
                                val seriesColumns by com.example.wowagoodsproject.component.SeriesColumns.count.collectAsState()
                                SettingsRow(
                                    icon = Icons.Default.ViewModule,
                                    title = tr(R.string.mypage_series_columns),
                                    subtitle = tr(R.string.common_count, seriesColumns),
                                    onClick = onEditSeriesColumns
                                )
                            }
                            SettingsGroup(title = tr(R.string.mypage_group_user_data)) {
                                // 바로 추출하지 않고 담길 내용을 먼저 보여 준다. 빈 백업을 모르고 넘기지 않게.
                                SettingsRow(
                                    icon = Icons.Default.FileDownload,
                                    title = tr(R.string.mypage_export),
                                    onClick = { viewModel.loadExportPreview(); showExportPreview = true }
                                )
                                SettingsDivider()
                                // 메신저·클라우드로 받은 zip 은 형식이 다르게 붙어 있어 고를 수 없게 되므로 넓게 받는다.
                                // 백업인지는 불러올 때 내용으로 확인한다.
                                SettingsRow(
                                    icon = Icons.Default.FileUpload,
                                    title = tr(R.string.mypage_import),
                                    onClick = {
                                        fileLauncher.launch(
                                            arrayOf("application/zip", "application/x-zip-compressed", "application/x-zip", "application/octet-stream")
                                        )
                                    }
                                )
                                SettingsDivider()
                                // 아래에 지금 정리할 수 있는 최대 크기(고를 수 있는 항목을 모두 지울 때)
                                val maxBytes = storageItems?.sumOf { it.bytes }
                                SettingsRow(
                                    icon = Icons.Default.CleaningServices,
                                    title = tr(R.string.mypage_storage),
                                    subtitle = maxBytes?.takeIf { it > 0 }?.let { StorageCleaner.formatBytes(it) },
                                    onClick = { showStorageSheet = true; viewModel.scanStorage(context) }
                                )
                            }
                            SettingsGroup(title = tr(R.string.mypage_group_goods_update)) {
                                // 아래에 오늘 남은 횟수(제한 해제 중이면 남은 시간)
                                SettingsRow(
                                    icon = Icons.Default.Refresh,
                                    title = tr(R.string.mypage_manual_update),
                                    subtitle = if (isLimitBypassed) formatRemainTime(bypassRemainMillis)
                                    else tr(R.string.mypage_manual_left, (MANUAL_UPDATE_LIMIT - manualUsedToday).coerceAtLeast(0), MANUAL_UPDATE_LIMIT),
                                    subtitleColor = if (isLimitBypassed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    onClick = onManualUpdate
                                )
                                SettingsDivider()
                                SettingsRow(
                                    icon = Icons.Default.History,
                                    title = tr(R.string.mypage_history),
                                    onClick = onNavigateToPatchNotes
                                )
                                SettingsDivider()
                                // 아래에 마지막 업데이트 시각(바뀐 굿즈가 있었으면 강조색, 최신이면 보유 색).
                                // 연속으로 누르면 횟수 제한이 풀리므로 눌림 효과와 화살표를 보여주지 않는다.
                                SettingsRow(
                                    icon = Icons.Default.Schedule,
                                    title = tr(R.string.mypage_last_update),
                                    subtitle = lastUpdateTime?.drop(5) ?: "-",
                                    subtitleColor = when {
                                        lastUpdateTime == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                        lastUpdateTotal > 0 -> MaterialTheme.colorScheme.primary
                                        else -> AppStyles.colorGotten
                                    },
                                    showIndication = false,
                                    showChevron = false,
                                    onClick = onBypassTap
                                )
                            }
                            // 앱 정보: 현재 버전 · 사용 가이드 · 제보
                            SettingsGroup(title = tr(R.string.mypage_group_app_info)) {
                                // 누르면 바로 확인: 최신이면 토스트, 새 버전이면 받아서 설치 화면까지(AppUpdater).
                                // 플레이로 깐 앱은 플레이에 새 버전이 있을 때만 빨간 점.
                                SettingsRow(
                                    icon = Icons.Default.Info,
                                    title = tr(R.string.mypage_version_short),
                                    subtitle = "v${BuildConfig.VERSION_NAME}",
                                    subtitleColor = if (hasNewVersionTab) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    alert = hasNewVersionTab,
                                    showChevron = false,
                                    onClick = {
                                        com.example.wowagoodsproject.AppUpdater.checkNow(context, toastIfLatest = true) { tag -> viewModel.setLatestVersion(tag) }
                                    }
                                )
                                SettingsDivider()
                                // 사용 가이드 사이트(앱 언어로 열린다). 버전별 변경점도 그 사이트에 있다.
                                SettingsRow(
                                    icon = Icons.AutoMirrored.Filled.MenuBook,
                                    title = tr(R.string.mypage_guide),
                                    onClick = { com.example.wowagoodsproject.component.UserGuide.open(context) }
                                )
                                SettingsDivider()
                                var reportOpen by remember { mutableStateOf(false) }
                                SettingsRow(
                                    icon = Icons.Default.Feedback,
                                    title = tr(R.string.mypage_report_short),
                                    onClick = { reportOpen = true }
                                )
                                if (reportOpen) ReportPickerDialog(onDismiss = { reportOpen = false })
                            }
                            // 비영리 안내 문구는 설정 맨 아래에 늘 보인다
                            AppNotice()
                        }
                        else -> {}
                    }
                }
            }
        } else when (currentSection) {
            "pending" -> {
                val hasPending = charaFilteredPendingOfficial.isNotEmpty() || charaFilteredPendingFan.isNotEmpty()
                // 다중 선택으로 고른 굿즈와 일괄 변경 동작(배송 시작, 구매 정보 적용)
                val pendingBulk = rememberPendingBulk(
                    officialGoods = filteredPendingOfficial,
                    fanGoods = filteredPendingFan,
                    selectedOfficialIds = selectedPendingOfficialIds,
                    selectedFanIds = selectedPendingFanIds,
                    onSelectAll = {
                        // 필터가 걸려 있으면 보이는 것만 고른다.
                        selectedPendingOfficialIds = filteredPendingOfficial.map { it.goodsPurchaseId }.toSet()
                        selectedPendingFanIds = filteredPendingFan.map { it.fanGoodsPurchaseId }.toSet()
                    },
                    onClearSelection = {
                        selectedPendingOfficialIds = emptySet()
                        selectedPendingFanIds = emptySet()
                    },
                    onApply = { officialIds, fanIds, edit ->
                        viewModel.applyPurchaseInfo(
                            officialIds = officialIds,
                            fanIds = fanIds,
                            edit = edit
                        )
                        selectedPendingOfficialIds = emptySet()
                        selectedPendingFanIds = emptySet()
                        Toast.makeText(context, tr(R.string.mypage_purchase_applied), Toast.LENGTH_SHORT).show()
                    },
                    onStartShipping = { officialIds, fanIds ->
                        val today = SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(Date())
                        viewModel.shipOrders(officialIds, fanIds, today, onlyNotStarted = true)
                        selectedPendingOfficialIds = emptySet()
                        selectedPendingFanIds = emptySet()
                        Toast.makeText(context, tr(R.string.mypage_shipping_marked), Toast.LENGTH_SHORT).show()
                    },
                    onSetStatus = { official, fan, status ->
                        // 되돌리기 스낵바가 결과를 알린다
                        viewModel.applyStatus(official, fan, status)
                        selectedPendingOfficialIds = emptySet()
                        selectedPendingFanIds = emptySet()
                    }
                )
                if (pendingCalendarMode) {
                    // 달력 보기는 구매 정보 탭 필터 없이, 캐릭터·시리즈·카테고리 필터만 건 구매예정 굿즈 전체를 찍는다.
                    PendingCalendar(
                        items = charaFilteredPendingOfficial + charaFilteredPendingFan,
                        isLandscape = isLandscape,
                        onOpenGoods = { detailViewModel.toggleGoods(it) }
                    )
                    return@Column
                }
                // 가로 화면에서는 구매 정보 필터를 왼쪽 세로 줄로 옮겨 목록이 쓸 높이를 넓힌다.
                SidePanelLayout(
                    sidePanel = isLandscape && hasPending,
                    panel = {
                        if (hasPending) {
                            PendingInfoFilterBar(
                                selected = pendingInfoFilter,
                                onSelect = { viewModel.setPendingInfoFilter(it) },
                                goodsList = charaFilteredPendingOfficial + charaFilteredPendingFan,
                                selectionMode = selection.mode,
                                onToggleSelection = {
                                    selection.toggleMode()
                                    selectedPendingOfficialIds = emptySet()
                                    selectedPendingFanIds = emptySet()
                                },
                                vertical = isLandscape,
                                // 다중 선택 중에는 잠긴 필터 칩 대신 그 자리에 선택 조작을 보여준다.
                                selectionContent = { PendingBulkSlot(pendingBulk, vertical = isLandscape) }
                            )
                        }
                    }
                ) {
                    GridColumnsBar(pendingListModeViewModel, widthSizeClass)
                    PendingGoodsSection(
                        modifier = Modifier.fillMaxSize(),
                        isGridMode = isPendingGridMode,
                        gridColumns = pendingGridColumns,
                        selectionMode = selection.mode,
                        bulk = pendingBulk,
                        // 가로 화면에서는 버튼도 왼쪽 필터 줄 안에 있다.
                        showBulkButtons = !isLandscape,
                        onOpenGoods = { detailViewModel.toggleGoods(it) },
                        focusId = jumpGoodsId,
                        onFocusShown = { jumpGoodsId = null },
                        onToggleShipping = { goods ->
                            val today = SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(Date())
                            val date = if (goods.shippingDate.isEmpty()) today else ""
                            when (goods) {
                                is GoodsEntity -> viewModel.shipOrders(setOf(goods.goodsPurchaseId), emptySet(), date)
                                is FanGoodsEntity -> viewModel.shipOrders(emptySet(), setOf(goods.fanGoodsPurchaseId), date)
                            }
                        },
                        officialGoods = filteredPendingOfficial,
                        fanGoods = filteredPendingFan,
                        isFiltered = selectedCharaFilter != null || selectedCategoryFilter != null ||
                                selectedSeriesFilter != null ||
                                pendingInfoFilter != null,
                        selectedOfficialIds = selectedPendingOfficialIds,
                        selectedFanIds = selectedPendingFanIds,
                        onToggleOfficial = { id ->
                            selectedPendingOfficialIds =
                                if (id in selectedPendingOfficialIds) selectedPendingOfficialIds - id
                                else selectedPendingOfficialIds + id
                        },
                        onToggleFan = { id ->
                            selectedPendingFanIds =
                                if (id in selectedPendingFanIds) selectedPendingFanIds - id
                                else selectedPendingFanIds + id
                        }
                    )
                }
            }

            "goods", "wish" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        // 다중 선택 중에는 탭을 못 바꾸게 막는다.
                        .swipeToChangeTab(selectedTab, 2) { if (!selection.mode) viewModel.setSelectedTab(it) }
                ) {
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
                                tabs = listOf(tr(R.string.common_official_n, filteredOfficialGoods.size), tr(R.string.common_fan_n, filteredFanGoods.size)),
                                selectedIndex = selectedTab,
                                onSelect = { viewModel.setSelectedTab(it) },
                                vertical = isLandscape,
                                enabled = !selection.mode
                            )
                        },
                        panel = {
                            // 보유 목록이라 상태 필터 줄이 없으니 다중 선택 버튼만 두고,
                            // 그 옆 남는 자리에 검색칸을 둔다(가로 화면은 이 줄이 좁아 목록 위에 둔다).
                            // 다중 선택 중에는 그 자리(가로 화면은 버튼 아래)에 선택 조작을 보여준다. 검색어는 그대로 남는다.
                            if (isLandscape) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    MultiSelectToggle(
                                        selectionMode = selection.mode,
                                        onToggle = { selection.toggleMode() }
                                    )
                                    if (selection.mode) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        BulkSelectionSlot(bulk, vertical = true)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MultiSelectToggle(
                                        selectionMode = selection.mode,
                                        onToggle = { selection.toggleMode() }
                                    )
                                    if (selection.mode) {
                                        Box(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                            BulkSelectionSlot(bulk, vertical = false)
                                        }
                                    } else CompactSearchField(
                                        query = goodsQuery,
                                        onQueryChange = { goodsQuery = it },
                                        placeholder = tr(R.string.goods_search),
                                        modifier = Modifier.weight(1f).padding(start = 8.dp, end = 8.dp)
                                    )
                                }
                            }
                        }
                    ) {
                        if (isLandscape) CompactSearchField(
                            query = goodsQuery,
                            onQueryChange = { goodsQuery = it },
                            placeholder = tr(R.string.goods_search),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                        GridColumnsBar(listModeViewModel, widthSizeClass)
                        BulkStatusArea {
                            // 안내 줄은 필터 칩 자리에 있다. 가로 화면에서는 버튼도 왼쪽 줄 안에 있어 여기에 둘 것이 없다.
                            if (selection.mode && !isLandscape) BulkStatusButtons(bulk)

                            val shownEmpty = if (selectedTab == 0) filteredOfficialGoods.isEmpty() else filteredFanGoods.isEmpty()
                            if (goodsWords.isNotEmpty() && shownEmpty) com.example.wowagoodsproject.component.EmptyState(
                                icon = Icons.Default.SearchOff,
                                title = tr(R.string.search_no_results_query, goodsQuery.trim())
                            ) else when (selectedTab) {
                                0 -> {
                                    GoodsListContent(
                                        goods = filteredOfficialGoods,
                                        scrollResetKey = goodsWords,
                                        // 시험: 캐릭터 탭처럼 시리즈별로 묶어 머리말 아래 들여 써서 보여 준다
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
                                        scrollResetKey = goodsWords,
                                        groupBySeries = true,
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


/**
 * 맨 위의 보유 굿즈 요약. 누르면 보유 굿즈 목록으로 들어간다.
 * 박스 없이 위쪽 굵은 강조선과 아래 얇은 선 사이에 제목과 큰 숫자를 둔다.
 */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
    )
}

/** 제목 + 위아래 얇은 선 사이에 설정 줄들을 묶는다(박스 없음). */
/** 마이페이지 맨 아래 안내: 팬이 만든 비영리 비공식 앱이고 게임 관련 권리는 Kuro Games 에 있다(웹 바닥글과 같은 내용) */
@Composable
private fun AppNotice() {
    Text(
        text = tr(R.string.mypage_app_notice),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun SettingsGroup(
    /** null 이면 제목 없이(세부 탭 안에서는 탭 이름이 제목이다) */
    title: String?,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        if (title != null) SectionLabel(title)
        // 둥근 카드 안에 줄들을 묶는다(홈·공식 카드와 같은 바탕)
        Column(
            modifier = Modifier.softCard().padding(horizontal = 12.dp, vertical = 4.dp),
            content = content
        )
    }
}

/**
 * 제목 없이 설정 한 줄만 담는 칸(아래 선으로 구분). 가로 화면에서 줄들을 두 칸으로 나눠 놓을 때 쓴다.
 * [fillHeight] 면 옆 칸과 높이를 맞추고, 내용은 세로 가운데에 둔다.
 */
@Composable
private fun SettingsCard(
    fillHeight: Boolean = false,
    content: @Composable () -> Unit
) {
    // 설정 묶음과 같은 둥근 카드
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .softCard()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = if (fillHeight) Modifier.weight(1f) else Modifier,
            verticalArrangement = Arrangement.Center
        ) { content() }
    }
}

/** 두 칸을 같은 폭, 같은 높이로 나란히 놓는다. */
@Composable
private fun SettingsPairRow(
    left: @Composable () -> Unit,
    right: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) { left() }
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) { right() }
    }
}

/** 아이콘 + 제목/부제 + 오른쪽 표시(배지나 화살표)로 이루어진 설정 한 줄 */
@Composable
internal fun SettingsRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    /** 제목 바로 옆에 붙이는 작은 강조 글자 */
    titleBadge: String? = null,
    /** 확인할 것이 있으면 제목 옆에 빨간 점(소식 아이콘의 배지와 같은 부품) */
    alert: Boolean = false,
    subtitle: String? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showIndication: Boolean = true,
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    /** 있으면 [icon] 대신 그린다 */
    iconContent: (@Composable () -> Unit)? = null
) {
    val clickModifier = if (showIndication) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickModifier)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 아이콘은 배경 없이 강조색으로만. 칸 너비는 그대로 둬 구분선 들여쓰기와 맞춘다.
        Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
            if (iconContent != null) iconContent() else Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (alert) {
                    val desc = tr(R.string.mypage_needs_check)
                    Spacer(modifier = Modifier.width(6.dp))
                    Badge(modifier = Modifier.semantics { contentDescription = desc })
                }
                if (titleBadge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = titleBadge,
                        style = AppStyles.textCardSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = AppStyles.textCardSmall,
                    color = subtitleColor,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(AppStyles.paddingMedium))
        when {
            trailing != null -> trailing()
            showChevron -> Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 아이콘 칸 너비만큼 들여 쓴 줄 구분선 */
@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

/** 동그라미 아이콘 + 아래 이름(+ 개수) 바로가기. [alert] 면 동그라미 오른쪽 위에 빨간 점 */
@Composable
private fun CircleShortcut(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int = 0,
    countColor: Color = MaterialTheme.colorScheme.primary,
    alert: Boolean = false,
    /** 개수 대신 아래에 적을 글(남은 횟수·시각·지금 값 등) */
    caption: String? = null,
    /** 켜짐 상태(토글): 동그라미를 강조색으로 채운다 */
    selected: Boolean = false,
    showIndication: Boolean = true,
    /** 아이콘 대신 동그라미 안에 그릴 것(테마 색 등) */
    iconContent: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (showIndication) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
            )
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BadgedBox(badge = { if (alert) Badge() }) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (iconContent != null) iconContent()
                else Icon(
                    icon, contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = AppStyles.textCardSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        // 개수 줄은 늘 자리를 잡아 세 칸 높이를 맞춘다
        Text(
            text = caption ?: if (count > 0) tr(R.string.common_count, count) else " ",
            style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.Bold),
            color = countColor,
            maxLines = 1
        )
    }
}

/** 테마 고르기 창: 색 동그라미를 누르면 바로 바뀐다 */
@Composable
private fun ThemePickerDialog(selected: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    AppAlertDialog(

        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.mypage_theme)) },
        text = {
            // 3칸씩 줄을 나눠 정사각형 칸으로 깐다
            Column(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                THEME_GRID_ORDER.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { theme ->
                            ThemeTile(
                                theme = theme,
                                selected = selected == theme.id,
                                onSelect = { onSelect(theme.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { ButtonLabel(tr(R.string.common_close)) } }
    )
}

/**
 * 제보 방법 고르기 창: 네모 두 칸을 좌우로 둔다.
 * 왼쪽 = 오류·굿즈 제보(앱 버전·기기 정보를 미리 채운 구글 폼), 오른쪽 = 사진과 함께 메일 제보(폼은 사진을 못 받는다).
 */
@Composable
private fun ReportPickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.mypage_report_short)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                ReportChoiceTile(
                    icon = Icons.Default.Feedback,
                    title = tr(R.string.mypage_report),
                    desc = tr(R.string.mypage_report_desc),
                    onClick = { onDismiss(); com.example.wowagoodsproject.component.ReportForm.open(context) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                ReportChoiceTile(
                    icon = Icons.Default.Email,
                    title = tr(R.string.mypage_report_mail),
                    desc = tr(R.string.mypage_report_mail_desc),
                    onClick = { onDismiss(); com.example.wowagoodsproject.component.ReportForm.email(context) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { ButtonLabel(tr(R.string.common_close)) } }
    )
}

@Composable
private fun ReportChoiceTile(icon: ImageVector, title: String, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = desc,
            style = AppStyles.textCardSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Text(
        text = text,
        style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.Bold),
        color = color,
        maxLines = 1
    )
}

/** 테마 창 칸 순서: 줄마다 밝은 → 어두운. [AppTheme.choices] 에 새 테마가 생기면 맨 뒤에 붙는다. */
private val THEME_GRID_ORDER: List<AppTheme> = listOf(
    AppTheme.LIGHT, AppTheme.SEPIA, AppTheme.DARK,
    AppTheme.SLATE, AppTheme.OCEAN, AppTheme.MIDNIGHT,
    AppTheme.ROSE, AppTheme.LAVENDER, AppTheme.FOREST
).let { it + AppTheme.choices.filter { t -> t !in it } }

/**
 * 눌러서 테마를 바꾸는 정사각형 칸. 가운데 [ThemeSwatch](큰 원 = 배경색, 작은 원 = 메인 색), 아래에 이름.
 * 고른 칸만 강조색 굵은 테두리와 오른쪽 위 체크가 붙는다.
 */
@Composable
private fun ThemeTile(
    theme: AppTheme,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(if (selected) primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                if (selected) 2.5.dp else 1.dp,
                if (selected) primary else MaterialTheme.colorScheme.outlineVariant,
                shape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .semantics { contentDescription = theme.label }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ThemeSwatch(theme, Modifier.size(34.dp)) {
                // 밝은 배경색 원도 칸 바탕과 구분되게 얇은 테두리
                drawCircle(color = Color.Black.copy(alpha = 0.15f), radius = size.minDimension / 2f - 0.5.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = theme.label,
                style = AppStyles.textCardSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                Icons.Default.Check, contentDescription = null,
                tint = primary,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp)
            )
        }
    }
}

/** 테마 색 동그라미: 바깥은 배경색(시스템 테마는 밝음/어둠 반반), 안쪽은 메인 색상. [overlay] 로 위에 더 그린다 */
@Composable
private fun ThemeSwatch(
    theme: AppTheme,
    modifier: Modifier = Modifier,
    overlay: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {}
) {
    Canvas(modifier = modifier) {
        val alt = theme.swatchBackgroundAlt
        if (alt == null) {
            drawCircle(color = theme.swatchBackground)
        } else {
            drawArc(color = theme.swatchBackground, startAngle = 90f, sweepAngle = 180f, useCenter = true)
            drawArc(color = alt, startAngle = 270f, sweepAngle = 180f, useCenter = true)
        }
        drawCircle(color = theme.swatch, radius = size.minDimension / 2f * 0.62f)
        overlay()
    }
}

/** 마지막 업데이트 항목을 연속으로 눌러 수동 업데이트 횟수 제한을 푸는 조건 */
private const val BYPASS_TAP_COUNT = 10
private const val BYPASS_TAP_INTERVAL_MS = 2000L
private const val BYPASS_DURATION_MS = 10 * 60 * 1000L
private const val MANUAL_LIMIT_BYPASS_KEY = "manual_limit_bypass_until"

private const val MANUAL_UPDATE_LIMIT = 3
private const val MANUAL_UPDATE_WORK_NAME = "manual_data_update"

private fun todayKey(): String =
    java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault()).format(java.util.Date())

/** 오늘 쓴 수동 업데이트 횟수. 날짜가 바뀌었으면 0 */
private fun readManualUpdateCount(prefs: SharedPreferences): Int =
    if (prefs.getString("manual_update_date", "") == todayKey()) prefs.getInt("manual_update_count", 0) else 0

private fun formatRemainTime(millis: Long): String {
    val totalSeconds = millis / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

/** 보유 굿즈의 캐릭터 비율과 색(홈 '보유 굿즈' 묶음) */
internal class OwnedShares(
    val total: Int,
    val shares: com.example.wowagoodsproject.component.CharaShares,
    val colors: Map<String, androidx.compose.ui.graphics.Color>,
    val avatars: Map<String, String>,
    /** 선호 캐릭터(우선순위 순) */
    val favorites: List<CharaEntity> = emptyList()
)

@Composable
internal fun rememberOwnedShares(viewModel: MyPageViewModel): OwnedShares {
    val charaList by viewModel.charaList.collectAsState()
    val officialGottenGoods by viewModel.officialGottenGoods.collectAsState()
    val fanGottenGoods by viewModel.fanGottenGoods.collectAsState()
    // 보유 굿즈의 캐릭터 비율. 색은 선호 캐릭터부터(우선순위 순), 그다음 많은 순으로 정해 서로 헷갈리지 않게 한다.
    val favoritesInOrder = remember(charaList) {
        charaList.filter { it.charaIsFavorite }
            .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })
            .map { it.charaNm }
    }
    // 선호와 상관없이 굿즈가 많은 캐릭터 순 상위 5명, 나머지는 etc(범례 1 2 3 / 4 5 etc)
    val shares = remember(officialGottenGoods, fanGottenGoods, favoritesInOrder) {
        charaShares(officialGottenGoods + fanGottenGoods, favoritesInOrder, topCount = 5)
    }
    // 색 순서: 선호 캐릭터 색(홈과 같은 색)을 먼저 정하고, 게이지에 나오는 나머지 캐릭터를 뒤에 붙인다
    val colorOrder = remember(officialGottenGoods, fanGottenGoods, favoritesInOrder, shares) {
        val base = com.example.wowagoodsproject.component.favoriteColorOrder(officialGottenGoods + fanGottenGoods, favoritesInOrder)
        base + shares.top.map { it.name }.filterNot { it in base }
    }
    val charaColors by rememberCharaColors(colorOrder, charaList)
    val avatars = remember(charaList) { charaList.associate { it.charaNm to it.charaUrl } }
    return OwnedShares(
        total = officialGottenGoods.size + fanGottenGoods.size,
        shares = shares,
        colors = charaColors,
        avatars = avatars,
        favorites = favoritesInOrder.mapNotNull { name -> charaList.find { it.charaNm == name } }
    )
}

/**
 * 마이페이지 굿즈 탭 맨 위 '보유 굿즈': 캐릭터 비율 게이지, 막대 오른쪽에 '보유 굿즈 N', 그 아래 선호 캐릭터 수집 현황.
 * 누르면 보유 굿즈 목록으로. (예전엔 홈에 있던 묶음)
 */
@Composable
fun OwnedGoodsGauge(viewModel: MyPageViewModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val o = rememberOwnedShares(viewModel)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp)
    ) {
        OwnedGoodsGaugeBar(o)
        // 선호 캐릭터 수집 현황(캐릭터별 탭의 퍼센트와 같은 값). 게이지 범례와 따로 목록으로 둔다.
        val charaCollection by viewModel.charaCollection.collectAsState()
        val charaPending by viewModel.charaPending.collectAsState()
        if (o.favorites.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            FavoriteCollectionList(favorites = o.favorites, collection = charaCollection, colors = o.colors, pending = charaPending)
        }
    }
}

/** 전체 보유 굿즈 캐릭터 비율 게이지 + 막대 오른쪽 전체 보유 수 */
@Composable
internal fun OwnedGoodsGaugeBar(o: OwnedShares, modifier: Modifier = Modifier) {
    val label: @Composable () -> Unit = {
        Text(
            text = "${o.total}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
    Box(modifier = modifier.fillMaxWidth()) {
        // 보유 굿즈가 없으면 게이지가 안 그려지므로 글자만 둔다
        if (o.shares.total == 0) label()
        else CharaShareGauge(shares = o.shares, colors = o.colors, avatars = o.avatars, barEnd = label, compactLegend = true)
    }
}
