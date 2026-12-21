package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.db.official.finishOrder
import com.example.wowagoodsproject.db.fan.finishOrder
import com.example.wowagoodsproject.db.official.editOrder
import com.example.wowagoodsproject.db.fan.editOrder
import com.example.wowagoodsproject.db.official.shipOrder
import com.example.wowagoodsproject.db.fan.shipOrder

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import com.example.wowagoodsproject.db.fan.setShipping
import com.example.wowagoodsproject.db.fan.setQuantity
import com.example.wowagoodsproject.db.fan.applyStatus
import com.example.wowagoodsproject.db.fan.savePending
import com.example.wowagoodsproject.db.fan.togglePending
import com.example.wowagoodsproject.db.fan.toggleGotten
import com.example.wowagoodsproject.db.official.setShipping
import com.example.wowagoodsproject.db.official.setQuantity
import com.example.wowagoodsproject.db.official.applyStatus
import com.example.wowagoodsproject.db.official.savePending
import com.example.wowagoodsproject.db.official.bulkSetStatus
import com.example.wowagoodsproject.db.official.togglePending
import com.example.wowagoodsproject.db.official.toggleGotten
import com.example.wowagoodsproject.component.PurchaseInfoEdit
import com.example.wowagoodsproject.component.PurchaseInfo
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.PendingInfoFilter
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import android.content.Intent
import com.example.wowagoodsproject.UpdateManager
import com.example.wowagoodsproject.component.GoodsStatus

class MyPageViewModel : ViewModel() {

    private val _charaList = MutableStateFlow<List<CharaEntity>>(emptyList())
    val charaList: StateFlow<List<CharaEntity>> = _charaList

    private val _officialGottenGoods = MutableStateFlow<List<GoodsEntity>>(emptyList())
    val officialGottenGoods: StateFlow<List<GoodsEntity>> = _officialGottenGoods

    private val _allSeriesGoods = MutableStateFlow<List<GoodsEntity>>(emptyList())
    val allSeriesGoods: StateFlow<List<GoodsEntity>> = _allSeriesGoods

    private val _fanGottenGoods = MutableStateFlow<List<FanGoodsEntity>>(emptyList())
    val fanGottenGoods: StateFlow<List<FanGoodsEntity>> = _fanGottenGoods

    // 위시 굿즈(3.6). 마이페이지 '위시 굿즈' 목록은 보유 굿즈 목록과 같은 화면에 이 목록을 넣어 보여 준다.
    private val _officialWishGoods = MutableStateFlow<List<GoodsEntity>>(emptyList())
    val officialWishGoods: StateFlow<List<GoodsEntity>> = _officialWishGoods
    private val _fanWishGoods = MutableStateFlow<List<FanGoodsEntity>>(emptyList())
    val fanWishGoods: StateFlow<List<FanGoodsEntity>> = _fanWishGoods

    private val _pendingOfficialGoods = MutableStateFlow<List<GoodsEntity>>(emptyList())
    val pendingOfficialGoods: StateFlow<List<GoodsEntity>> = _pendingOfficialGoods

    private val _pendingFanGoods = MutableStateFlow<List<FanGoodsEntity>>(emptyList())
    val pendingFanGoods: StateFlow<List<FanGoodsEntity>> = _pendingFanGoods

    /** 날짜가 지난 구매예정 굿즈가 있는지. 앱을 켜 둔 채 자정이 지나도 다시 계산하도록 오늘 날짜 흐름을 함께 본다. */
    val pendingOverdue: StateFlow<Boolean> by lazy {
        combine(pendingOfficialGoods, pendingFanGoods, todayFlow()) { official, fan, today ->
            hasOverduePending(official + fan, today)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    }

    /** 마이페이지에 확인할 것이 있는지(미처리 변경 기록, 날짜가 지난 구매예정 굿즈). 하단 탭의 빨간 점. */
    val needsAttention: StateFlow<Boolean> by lazy {
        combine(changedGoodsCount, pendingOverdue) { changed, overdue ->
            changed > 0 || overdue
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    }

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab

    private val _currentSection = MutableStateFlow<String?>(null)
    val currentSection: StateFlow<String?> = _currentSection

    private val _selectedCharaFilter = MutableStateFlow<String?>(null)
    val selectedCharaFilter: StateFlow<String?> = _selectedCharaFilter

    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter

    private val _selectedSeriesFilter = MutableStateFlow<String?>(null)
    val selectedSeriesFilter: StateFlow<String?> = _selectedSeriesFilter

    fun setSeriesFilter(series: String?) {
        _selectedSeriesFilter.value = series
    }

    /** 구매예정 목록에서만 쓰는 구매 정보 필터. null 이면 전체. */
    private val _pendingInfoFilter = MutableStateFlow<PendingInfoFilter?>(null)
    val pendingInfoFilter: StateFlow<PendingInfoFilter?> = _pendingInfoFilter

    fun setPendingInfoFilter(filter: PendingInfoFilter?) {
        _pendingInfoFilter.value = filter
    }

    private val _showFilterDialog = MutableStateFlow(false)
    val showFilterDialog: StateFlow<Boolean> = _showFilterDialog

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting

    private val _importProgress = MutableStateFlow(0f)
    val importProgress: StateFlow<Float> = _importProgress

    private fun reportImport(fraction: Float) {
        _importProgress.value = fraction.coerceIn(0f, 1f)
    }

    private val _latestVersion = MutableStateFlow<String?>(null)
    val latestVersion: StateFlow<String?> = _latestVersion

    private val _unreadNewsCount = MutableStateFlow(0)
    val unreadNewsCount: StateFlow<Int> = _unreadNewsCount

    /** 마이페이지 변경된 굿즈 중 아직 처리하지 않은 기록 수. 들어가면 처음 보이는 미처리 목록의 개수와 같다. */
    private val _changedGoodsCount = MutableStateFlow(0)
    val changedGoodsCount: StateFlow<Int> = _changedGoodsCount

    init {
        loadCharaList()
        observeGoods()
        checkLatestVersion()
        observeUnreadNews()
    }

    /** 다른 탭·데이터 입력·백그라운드 업데이트로 굿즈가 바뀌면 보유/구매예정 목록을 바로 다시 만든다. */
    private fun observeGoods() {
        viewModelScope.launch {
            App.database.goodsDao().getAllFlow()
                .combine(App.fanDatabase.fanGoodsDao().getAllFlow()) { goods, fan -> goods to fan }
                .collectLatest { (goods, fan) -> applyGoods(goods, fan) }
        }
        viewModelScope.launch {
            App.database.goodsDao().pendingOrdersFlow().collectLatest { orders ->
                _pendingOfficialGoods.value = orders.filter { it.goodsCategory != CATEGORY_SET }
            }
        }
        viewModelScope.launch {
            App.fanDatabase.fanGoodsDao().pendingOrdersFlow().collectLatest { _pendingFanGoods.value = it }
        }
    }

    private fun observeUnreadNews() {
        viewModelScope.launch {
            App.newsDatabase.newsDao().getUnreadCountFlow().collectLatest {
                _unreadNewsCount.value = it
            }
        }
        viewModelScope.launch {
            App.changedGoodsDatabase.changedGoodsDao().uncheckedCountFlow().collectLatest {
                _changedGoodsCount.value = it
            }
        }
    }

    /** '현재 버전'을 눌러 확인한 최신 버전 */
    fun setLatestVersion(tag: String) { _latestVersion.value = tag }

    private fun checkLatestVersion() {
        viewModelScope.launch {
            val result = UpdateManager.checkAppUpdate()
            if (result != null) {
                _latestVersion.value = result.tag
            } else {
                // 하루 안 지났으면 SharedPreferences에서 캐시된 값 읽기
                val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
                _latestVersion.value = prefs.getString("cached_latest_version", null)
            }
        }
    }

    fun loadCharaList() {
        viewModelScope.launch {
            App.charaDatabase.charaDao().getAllFlow().collectLatest {
                _charaList.value = it
            }
        }
    }

    private val _charaCollection = MutableStateFlow<Map<String, Pair<Int, Int>>>(emptyMap())
    /** 캐릭터별 공식 굿즈 수집 현황(보유, 전체). 캐릭터별 탭의 퍼센트와 같은 기준. */
    val charaCollection: StateFlow<Map<String, Pair<Int, Int>>> = _charaCollection

    private val _charaPending = MutableStateFlow<Map<String, Int>>(emptyMap())
    /** 캐릭터별 구매예정 공식 굿즈 수. 수집 현황 막대에 보유 뒤로 이어 그린다. */
    val charaPending: StateFlow<Map<String, Int>> = _charaPending

    private fun applyGoods(allGoods: List<GoodsEntity>, allFanGoods: List<FanGoodsEntity>) {
        _charaCollection.value = com.example.wowagoodsproject.component.charaCollection(allGoods)
        _charaPending.value = com.example.wowagoodsproject.component.charaPending(allGoods)
        // 세트 굿즈는 카운트/목록에서 제외하고 낱개 굿즈만 집계한다.
        // 구매예정은 '구매예정 굿즈' 페이지에서 따로 보므로 여기서는 보유만 센다.
        val gottenGoods = allGoods.filter {
            it.goodsCategory != CATEGORY_SET && it.goodsStatus == GoodsStatus.GOTTEN.name
        }
        _officialGottenGoods.value = gottenGoods
        // 구매예정 굿즈도 상세/세트 팝업에서 최신 값을 찾을 수 있게 그 시리즈를 함께 담는다.
        val seriesSet = allGoods
            .filter { it.status == GoodsStatus.GOTTEN || it.status == GoodsStatus.PENDING || it.isWish }
            .map { it.goodsSeries }.toSet()
        _allSeriesGoods.value = allGoods.filter { it.goodsSeries in seriesSet }
        _fanGottenGoods.value = allFanGoods.filter { it.isGotten }
        // 위시 굿즈: 위시 표시를 켠 굿즈(상태와 상관없이)
        _officialWishGoods.value = allGoods.filter { it.goodsCategory != CATEGORY_SET && it.isWish }
        _fanWishGoods.value = allFanGoods.filter { it.isWish }


    }

    /**
     * 고른 구매예정 굿즈에 구입처/구매일/수령예정일을 한 번에 적어 넣는다.
     * null 인 항목은 건드리지 않고, 빈 문자열은 지우라는 뜻이다.
     */
    fun applyPurchaseInfo(
        officialIds: Set<Int>,
        fanIds: Set<Int>,
        edit: PurchaseInfoEdit
    ) {
        if (edit.isEmpty) return
        viewModelScope.launch {
            officialIds.forEach { App.database.goodsDao().editOrder(it, edit) }
            fanIds.forEach { App.fanDatabase.fanGoodsDao().editOrder(it, edit) }
        }
    }

    /**
     * 고른 구매예정 굿즈의 배송 시작일을 적는다. 빈 문자열이면 배송 시작을 취소한다.
     * [onlyNotStarted] 가 true 면 이미 배송이 시작된 굿즈는 날짜를 그대로 둔다.
     */
    fun setShipping(officialIds: Set<Int>, fanIds: Set<Int>, date: String, onlyNotStarted: Boolean = false) {
        viewModelScope.launch {
            officialIds.forEach { App.database.goodsDao().setShipping(it, date, onlyNotStarted) }
            fanIds.forEach { App.fanDatabase.fanGoodsDao().setShipping(it, date, onlyNotStarted) }
        }
    }

    fun shipOrders(officialIds: Set<Int>, fanIds: Set<Int>, date: String, onlyNotStarted: Boolean = false) {
        viewModelScope.launch {
            officialIds.forEach { App.database.goodsDao().shipOrder(it, date, onlyNotStarted) }
            fanIds.forEach { App.fanDatabase.fanGoodsDao().shipOrder(it, date, onlyNotStarted) }
        }
    }

    // 아래 쓰기 함수들은 DB 의 최신 값을 다시 읽어 저장한다(GoodsWrites.kt / FanGoodsWrites.kt).
    // 목록은 DB 변경을 지켜보는 observeGoods 가 알아서 다시 만든다.
    fun toggleOfficialGotten(goods: GoodsEntity) {
        viewModelScope.launch { App.database.goodsDao().toggleGotten(goods.goodsUid) }
    }

    fun setOfficialPending(goods: GoodsEntity) {
        viewModelScope.launch { App.database.goodsDao().togglePending(goods.goodsUid) }
    }
    /** 세트 구성품 + 세트 자신을 한 번에 같은 상태로 바꾼다. [info] 가 있으면 구성품에 구매 정보도 적는다. */
    fun bulkSetOfficialStatus(setGoods: GoodsEntity, status: GoodsStatus, info: PurchaseInfo? = null) {
        viewModelScope.launch { App.database.goodsDao().bulkSetStatus(setGoods.goodsUid, status, info) }
    }
    /** 구매예정으로 바꾸면서(또는 이미 구매예정이면 그대로) 구매 정보를 저장한다. */
    fun saveOfficialPendingInfo(goods: GoodsEntity, info: PurchaseInfo) {
        viewModelScope.launch { App.database.goodsDao().savePending(goods.goodsUid, info) }
    }

    fun saveFanPendingInfo(goods: FanGoodsEntity, info: PurchaseInfo) {
        viewModelScope.launch { App.fanDatabase.fanGoodsDao().savePending(goods.fanGoodsId, info) }
    }

    /** 다중 선택한 굿즈를 한 번에 같은 상태로 바꾼다. [edit] 는 구매예정일 때 입력한 구매 정보. */
    fun applyOfficialStatus(targets: List<GoodsEntity>, status: GoodsStatus, edit: PurchaseInfoEdit? = null) {
        viewModelScope.launch { App.database.goodsDao().applyStatus(targets.map { it.goodsUid }, status, edit) }
    }

    /**
     * 구매예정 목록의 일괄 변경: 공식·2차창작을 함께 같은 상태로 바꾼다(되돌리기 스낵바는 하나).
     * 추가 구매 중인 보유 굿즈는 보유를 건드리지 않는다: 보유로 → 추가분을 받음, 그 밖의 상태로 → 추가 구매만 취소.
     */
    fun applyStatus(official: List<GoodsEntity>, fan: List<FanGoodsEntity>, status: GoodsStatus) {
        viewModelScope.launch {
            com.example.wowagoodsproject.component.undoableStatusChange(status, official.size + fan.size) {
                val officialDao = App.database.goodsDao()
                val fanDao = App.fanDatabase.fanGoodsDao()
                official.forEach { officialDao.finishOrder(it, status) }
                fan.forEach { fanDao.finishOrder(it, status) }
            }
        }
    }

    fun applyFanStatus(targets: List<FanGoodsEntity>, status: GoodsStatus, edit: PurchaseInfoEdit? = null) {
        viewModelScope.launch { App.fanDatabase.fanGoodsDao().applyStatus(targets.map { it.fanGoodsId }, status, edit) }
    }

    fun setOfficialQuantity(goods: GoodsEntity, quantity: Int) {
        viewModelScope.launch { App.database.goodsDao().setQuantity(goods.goodsUid, quantity) }
    }

    fun setFanQuantity(goods: FanGoodsEntity, quantity: Int) {
        viewModelScope.launch { App.fanDatabase.fanGoodsDao().setQuantity(goods.fanGoodsId, quantity) }
    }

    fun toggleFanGotten(goods: FanGoodsEntity) {
        viewModelScope.launch { App.fanDatabase.fanGoodsDao().toggleGotten(goods.fanGoodsId) }
    }

    fun setFanPending(goods: FanGoodsEntity) {
        viewModelScope.launch { App.fanDatabase.fanGoodsDao().togglePending(goods.fanGoodsId) }
    }


    fun setSelectedTab(tab: Int) {
        _selectedTab.value = tab
    }

    fun setSection(section: String?) {
        _currentSection.value = section
    }

    /** 목록(보유·구매예정·위시)을 닫을 때 걸어 둔 필터를 모두 푼다 */
    fun clearGoodsFilters() {
        setCharaFilter(null)
        setCategoryFilter(null)
        setSeriesFilter(null)
        setPendingInfoFilter(null)
    }

    fun setCharaFilter(chara: String?) {
        _selectedCharaFilter.value = chara
    }

    fun setCategoryFilter(category: String?) {
        _selectedCategoryFilter.value = category
    }

    fun setShowFilterDialog(show: Boolean) {
        _showFilterDialog.value = show
    }


    /** 백업 zip 을 [zipFile] 에 만든다. 추출과 테스트가 함께 쓴다. */
    internal suspend fun writeBackupZip(zipFile: File, onProgress: (Float) -> Unit = {}, selection: ExportSelection = ExportSelection.ALL) =
        BackupZip.write(zipFile, onProgress, selection)

    // ── 용량 정리 ──
    private val _storageItems = MutableStateFlow<List<CleanItem>?>(null)
    /** 용량 정리 항목. null 이면 아직 재는 중. */
    val storageItems: StateFlow<List<CleanItem>?> = _storageItems

    private val _isCleaning = MutableStateFlow(false)
    val isCleaning: StateFlow<Boolean> = _isCleaning

    fun scanStorage(context: Context) {
        _storageItems.value = null
        viewModelScope.launch { _storageItems.value = StorageCleaner.scan(context) }
    }

    /** 마이페이지에 들어올 때 다시 잰다. 기존 값은 지우지 않아 '최대 n' 표시가 깜빡이지 않는다. */
    fun refreshStorage(context: Context) {
        viewModelScope.launch { _storageItems.value = StorageCleaner.scan(context) }
    }

    /** [targets] 를 지우고 실제로 확보한 크기를 알린 뒤 다시 잰다. */
    fun cleanStorage(context: Context, targets: Set<CleanTarget>) {
        if (_isCleaning.value || targets.isEmpty()) return
        _isCleaning.value = true
        viewModelScope.launch {
            val freed = try {
                StorageCleaner.clean(context, targets)
            } finally {
                _isCleaning.value = false
            }
            Toast.makeText(App.appContext, tr(R.string.mypage_freed, StorageCleaner.formatBytes(freed)), Toast.LENGTH_SHORT).show()
            _storageItems.value = StorageCleaner.scan(context)
        }
    }

    private val _exportPreview = MutableStateFlow<ExportPreview?>(null)
    /** 추출 전 확인 시트에 보여 줄 내용. null 이면 세는 중. */
    val exportPreview: StateFlow<ExportPreview?> = _exportPreview

    /** 추출 확인 시트에서 고를 수 있는 배신 굿즈 장르(번호, 이름, 굿즈 수) */
    data class ExportGenre(val genreId: Int, val name: String, val goods: Int)

    private val _exportGenres = MutableStateFlow<List<ExportGenre>>(emptyList())
    val exportGenres: StateFlow<List<ExportGenre>> = _exportGenres

    private val _exportSelection = MutableStateFlow(ExportSelection.ALL)
    /** 추출 범위. 전체 추출(명조 + 모든 장르) 또는 장르 선택(명조 체크 여부 + 고른 장르) */
    val exportSelection: StateFlow<ExportSelection> = _exportSelection

    /** 확인 시트를 열 때마다 지금 DB 로 다시 센다. 범위는 전체로 되돌린다. */
    fun loadExportPreview() {
        _exportSelection.value = ExportSelection.ALL
        _exportPreview.value = null
        viewModelScope.launch {
            val dao = App.betrayDatabase.betrayDao()
            val goodsByGenre = dao.allGoods().groupingBy { it.genreId }.eachCount()
            _exportGenres.value = dao.genres().map { ExportGenre(it.genreId, it.genreNm, goodsByGenre[it.genreId] ?: 0) }
            val preview = ExportPreview.load(ExportSelection.ALL)
            // 세는 동안 범위를 바꿨으면 늦게 끝난 전체 결과로 덮지 않는다.
            if (_exportSelection.value == ExportSelection.ALL) _exportPreview.value = preview
        }
    }

    /** 추출 범위를 바꾸고 다시 센다. */
    fun setExportSelection(selection: ExportSelection) {
        _exportSelection.value = selection
        // 다 셀 때까지 앞 범위의 숫자·확인 단계가 보이지 않게 비워 '세는 중'으로 둔다.
        _exportPreview.value = null
        viewModelScope.launch {
            val preview = ExportPreview.load(selection)
            // 세는 동안 범위가 또 바뀌었으면 늦게 끝난 결과는 버린다.
            if (_exportSelection.value == selection) _exportPreview.value = preview
        }
    }

    private val _isExporting = MutableStateFlow(false)
    /** 추출 중에는 진행 팝업을 띄우고, 두 번 눌러도 한 번만 추출한다. */
    val isExporting: StateFlow<Boolean> = _isExporting

    private val _exportProgress = MutableStateFlow(0f)
    val exportProgress: StateFlow<Float> = _exportProgress

    fun exportData(context: Context, selection: ExportSelection = _exportSelection.value) {
        if (_isExporting.value) return
        _isExporting.value = true
        _exportProgress.value = 0f
        viewModelScope.launch {
            try {
                val written = BackupExport.export(context, selection) { _exportProgress.value = it }
                withContext(Dispatchers.Main) {
                    Toast.makeText(App.appContext, exportDoneMessage(written), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(App.appContext, tr(R.string.mypage_export_failed, e.message.orEmpty()), Toast.LENGTH_SHORT).show()
                }
            } finally {
                _isExporting.value = false
            }
        }
    }

    /** 불러오기 전 확인: 고른 파일과 항목별 비교. null 이면 확인 창 닫힘 */
    private val _importPlan = MutableStateFlow<Pair<Uri, ImportPlan>?>(null)
    val importPlan: StateFlow<Pair<Uri, ImportPlan>?> = _importPlan

    /** 파일을 골랐다: 바로 불러오지 않고 지금 데이터와 견줘 확인 창을 띄운다. */
    /** 고른 파일을 읽는 중이면 0~1, 아니면 null */
    private val _inspectProgress = MutableStateFlow<Float?>(null)
    val inspectProgress: StateFlow<Float?> = _inspectProgress

    fun inspectImport(context: Context, uri: Uri) {
        if (_inspectProgress.value != null) return
        _inspectProgress.value = 0f
        viewModelScope.launch {
            try {
                val plan = withContext(Dispatchers.IO) {
                    val size = fileSizeOf(context, uri)
                    val input = context.contentResolver.openInputStream(uri) ?: throw IllegalStateException(tr(R.string.mypage_cannot_open))
                    input.use { ImportPreviewer.inspect(it, totalBytes = size) { f -> _inspectProgress.value = f } }
                }
                _importPlan.value = uri to plan
            } catch (e: Exception) {
                Toast.makeText(App.appContext, tr(R.string.mypage_import_failed, e.message.orEmpty()), Toast.LENGTH_LONG).show()
            } finally {
                _inspectProgress.value = null
            }
        }
    }

    fun dismissImportPlan() { _importPlan.value = null }

    fun importData(context: Context, uri: Uri, parts: RestoreParts = RestoreParts.ALL) {
        _importPlan.value = null
        viewModelScope.launch {
            _isImporting.value = true
            _importProgress.value = 0f
            try {
                val report = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException(tr(R.string.mypage_cannot_open))
                    input.use { BackupZip.restore(it, context.filesDir, parts) { p -> reportImport(p) } }
                }
                // 토스트 대신 결과 창을 띄운다.
                ImportResultBus.show(report)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(App.appContext, tr(R.string.mypage_import_failed, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                }
            } finally {
                _isImporting.value = false
            }
        }
    }

}

private fun todayString(): String =
    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())

/**
 * 오늘 날짜("yyyy-MM-dd"). 날짜가 바뀌었을 때만 새 값을 낸다.
 * 1분마다 깨지 않고 다음 자정(조금 뒤)까지 잔다. 기기 시각·시간대를 바꾸는 경우를 위해 길어도 1시간마다는 다시 본다.
 */
internal fun todayFlow(): kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.flow {
    while (true) {
        emit(todayString())
        kotlinx.coroutines.delay(millisUntilNextDay().coerceIn(1_000L, 60 * 60_000L))
    }
}.distinctUntilChanged()

/** 다음 자정 2초 뒤까지 남은 시간(ms). */
internal fun millisUntilNextDay(now: java.util.Calendar = java.util.Calendar.getInstance()): Long {
    val next = (now.clone() as java.util.Calendar).apply {
        add(java.util.Calendar.DAY_OF_YEAR, 1)
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 2)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    return next.timeInMillis - now.timeInMillis
}

/**
 * 목록 카드·알림과 같은 기준으로 날짜가 지난 구매예정 굿즈가 있는지 본다.
 * 수령 예정일이 지났거나, 배송 시작 후 [PendingGoodsNotifier.SHIPPING_ALERT_DAYS]일이 지난 경우.
 * 구매일은 구매예정으로 바꿀 때 오늘로 미리 채워지므로 기준에 넣지 않는다.
 * 날짜는 "yyyy-MM-dd" 라 글자 비교가 곧 날짜 비교다.
 */
internal fun hasOverduePending(
    goods: List<com.example.wowagoodsproject.component.GoodsItem>,
    today: String = todayString()
): Boolean =
    goods.any { g ->
        (g.receiveDate.isNotEmpty() && g.receiveDate < today) ||
            com.example.wowagoodsproject.PendingGoodsNotifier.isShippingOverdue(g.shippingDate)
    }
