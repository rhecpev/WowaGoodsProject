package com.example.wowagoodsproject

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.ChangeText

import com.example.wowagoodsproject.db.official.modify
import androidx.room.withTransaction
import android.content.Context
import android.util.Log
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.hasChara
import com.example.wowagoodsproject.db.changed.ChangedGoodsEntity
import com.example.wowagoodsproject.db.news.NewsEntity
import com.example.wowagoodsproject.db.news.NewsType
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.openIncompleteSet
import com.example.wowagoodsproject.db.patchnote.PatchNoteEntity
import com.example.wowagoodsproject.db.series.SeriesEntity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object UpdateManager {

    data class UpdateProgress(val label: String = "", val fraction: Float = 0f) {
        val percent: Int get() = (fraction * 100).toInt().coerceIn(0, 100)
    }

    private val _progress = MutableStateFlow(UpdateProgress())
    val progress: StateFlow<UpdateProgress> = _progress

    private val _isRunning = MutableStateFlow(false)
    /** 데이터 동기화가 돌고 있는지(오전 5시 백그라운드 업데이트 포함). */
    val isRunning: StateFlow<Boolean> = _isRunning

    private val _showProgress = MutableStateFlow(false)
    /** 화면을 막고 진행률을 보여 줄 동기화(첫 설치, 수동 업데이트)가 돌고 있는지. 오전 5시 업데이트는 조용히 돈다. */
    val showProgress: StateFlow<Boolean> = _showProgress

    private val updateMutex = Mutex()

    /** 백업을 불러오는 동안 데이터 업데이트가 끼어들지 않게 한다(되돌릴 때 업데이트한 내용까지 되돌아가지 않게). */
    suspend fun <T> withoutUpdate(block: suspend () -> T): T = updateMutex.withLock { block() }

    /** 파일별 진행률 가중치. goods.json 이 가장 크므로 비중을 높게 준다. */
    private val steps = listOf(
        Triple("characters.json", R.string.update_step_chara, 0.15f),
        Triple("series.json", R.string.update_step_series, 0.20f),
        Triple("goods.json", R.string.update_step_goods, 0.65f)
    )

    fun resetProgress() {
        _progress.value = UpdateProgress()
    }

    /**
     * 캐릭터 → 시리즈 → 굿즈 순으로 전체 동기화하고 바뀐 항목 수를 돌려준다.
     * 오전 5시 업데이트(ScheduledUpdateWorker), 수동 업데이트(UpdateWorker), 첫 설치 때 앱 시작이 함께 쓰며,
     * 동시에 두 번 돌지 않는다. 성공하면 마이페이지에 보여줄 마지막 업데이트 시각/변경 개수를 저장한다.
     * 새 소식이 쌓이면 소식 알림을 띄운다.
     *
     * @param showProgress false 면 진행률 팝업 없이 조용히 돈다(오전 5시 업데이트).
     */
    suspend fun runFullUpdate(showProgress: Boolean = true): Int = updateMutex.withLock {
        _isRunning.value = true
        _showProgress.value = showProgress
        resetProgress()
        try {
            val results = listOf(updateCharacters(), updateSeries(), updateGoods())
            // 데이터 번역표(i18n/*.json)는 진행률에 넣지 않고 조용히 받는다. 못 받아도 앱 사본으로 보인다.
            // 네트워크·파일 쓰기라 다른 단계처럼 IO 스레드에서 돈다(첫 설치 때는 메인 스레드에서 불린다).
            try {
                withContext(Dispatchers.IO) { updateTranslations() }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e // 작업이 멈추는 중이면 그대로 알린다
            } catch (e: Exception) {
                Log.d("UpdateManager", "번역표 받기 실패: ${e.message}")
            }
            val total = results.sumOf { it.first + it.second + it.third }
            val timeStr = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date())
            App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE).edit()
                .putString("last_update_time", timeStr)
                .putInt("last_update_total", total)
                .apply()
            total
        } finally {
            _isRunning.value = false
            _showProgress.value = false
        }
    }

    /** localFraction 은 해당 파일 내부에서의 진행률(0f~1f). 전체 진행률로 환산해 보고한다. */
    private fun report(fileName: String, stage: String, localFraction: Float) {
        val index = steps.indexOfFirst { it.first == fileName }
        if (index < 0) return
        val base = steps.take(index).fold(0f) { acc, step -> acc + step.third }
        val fraction = (base + steps[index].third * localFraction.coerceIn(0f, 1f)).coerceIn(0f, 1f)
        val next = UpdateProgress(tr(R.string.update_progress_label, tr(steps[index].second), stage), fraction)
        if (next.label != _progress.value.label || next.percent != _progress.value.percent) {
            _progress.value = next
        }
    }

    /** 루프를 돌면서 from~to 구간의 진행률을 함께 보고한다. */
    private inline fun <T> List<T>.forEachReporting(
        fileName: String,
        stage: String,
        from: Float,
        to: Float,
        action: (T) -> Unit
    ) {
        if (isEmpty()) {
            report(fileName, stage, to)
            return
        }
        forEachIndexed { i, item ->
            action(item)
            report(fileName, stage, from + (to - from) * (i + 1) / size)
        }
    }

    /** 파일을 마지막으로 바꾼 커밋. 내용은 이 커밋 주소로 받는다: main 주소는 잠시 옛 내용이 캐시돼 새 날짜와 어긋날 수 있다. */
    private class RemoteCommit(val date: String, val sha: String)

    private const val RAW_BASE = "https://raw.githubusercontent.com/rhecpev/wuwa-goods-data"
    private const val MAIN_REF = "refs/heads/main"

    private fun getLastCommit(owner: String, repo: String, path: String): RemoteCommit? {
        return try {
            val url = URL("https://api.github.com/repos/$owner/$repo/commits?path=$path&per_page=1")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("User-Agent", "WowaGoods-Android")
            connection.setRequestProperty("Accept", "application/vnd.github+json")

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.d("UpdateManager", "$path 수정 날짜 확인 실패: HTTP ${connection.responseCode} (API 호출 제한 가능)")
                return null
            }

            val json = connection.inputStream.bufferedReader().readText()
            val jsonArray = org.json.JSONArray(json)
            if (jsonArray.length() > 0) {
                val latest = jsonArray.getJSONObject(0)
                RemoteCommit(latest.getJSONObject("commit").getJSONObject("committer").getString("date"), latest.getString("sha"))
            } else null
        } catch (e: Exception) {
            Log.d("UpdateManager", "$path 수정 날짜 확인 실패: ${e.message}")
            null
        }
    }

    /**
     * 원격 파일이 바뀐 경우에만 sync 를 실행한다.
     * - 수정 날짜를 못 가져오면(API 제한/네트워크 오류) 스킵하지 않고 그냥 동기화한다.
     * - 수정 날짜는 sync 가 성공한 뒤에만 저장한다. (실패 시 다음 실행에서 재시도)
     */
    private suspend fun syncIfChanged(
        fileName: String,
        prefsKey: String,
        /** 받을 주소의 판(커밋 번호, 모르면 main) */
        sync: suspend (ref: String) -> Triple<Int, Int, Int>
    ): Triple<Int, Int, Int> = withContext(Dispatchers.IO) {
        val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
        report(fileName, tr(R.string.update_stage_checking), 0f)
        val commit = getLastCommit("rhecpev", "wuwa-goods-data", fileName)
        val lastModified = commit?.date

        if (lastModified != null && lastModified == prefs.getString(prefsKey, "")) {
            Log.d("UpdateManager", "$fileName 변경 없음")
            report(fileName, tr(R.string.update_stage_latest), 1f)
            return@withContext Triple(0, 0, 0)
        }
        if (lastModified == null) {
            Log.d("UpdateManager", "$fileName 수정 날짜 미확인 - 동기화 그대로 진행")
        }

        report(fileName, tr(R.string.update_stage_downloading), 0.05f)
        val result = sync(commit?.sha ?: MAIN_REF)

        if (lastModified != null) {
            prefs.edit().putString(prefsKey, lastModified).apply()
        }
        report(fileName, tr(R.string.update_stage_done), 1f)
        result
    }

    private data class UpdateData<T>(
        val added: MutableList<String> = mutableListOf(),
        val updated: MutableList<String> = mutableListOf(),
        val deleted: MutableList<String> = mutableListOf()
    ) {
        fun toTriple() = Triple(added.size, updated.size, deleted.size)
    }

    /** 앱을 켤 때 MainActivity 와 마이페이지가 거의 함께 부른다. 한 번만 읽고 같은 결과를 나눠 쓴다. */
    private val appUpdateLock = kotlinx.coroutines.sync.Mutex()
    private var appUpdateResult: Pair<String, AppUpdater.Release?>? = null

    suspend fun checkAppUpdate(): AppUpdater.Release? = appUpdateLock.withLock {
        // 플레이로 깐 플레이 빌드는 깃허브 릴리즈를 확인하지 않는다(플레이 스토어가 업데이트를 맡는다).
        if (!AppUpdater.checksRelease) return@withLock null
        val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault()).format(java.util.Date())
        appUpdateResult?.takeIf { it.first == today }?.let { return@withLock it.second }
        try {
            // 읽기에 성공했을 때만 나눠 쓸 결과로 둔다. 실패(인터넷 끊김 등)는 다음 호출이 다시 확인한다.
            checkAppUpdateOnce().also { appUpdateResult = today to it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("AppUpdate", "에러: ${e.message}")
            null
        }
    }

    /**
     * 지금 바로 다시 읽는다(마이페이지 '현재 버전', 새 버전 알림). 결과는 앱 시작 확인과 나눠 쓴다.
     * 앱 시작 확인과 같이 돌면 하나가 끝난 뒤 다른 하나가 그 결과를 쓴다.
     */
    suspend fun refreshAppUpdate(): AppUpdater.Release = appUpdateLock.withLock {
        val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault()).format(java.util.Date())
        val release = AppUpdater.fetchLatest()
        App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE).edit()
            .putString("last_app_update_check_date", today).apply()
        appUpdateResult = today to release.takeIf { it.isNewer }
        release
    }

    /** 실패하면 예외를 던진다 */
    private suspend fun checkAppUpdateOnce(): AppUpdater.Release? {
        return withContext(Dispatchers.IO) {
            run {
                val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
                val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault()).format(java.util.Date())
                val lastCheckDate = prefs.getString("last_app_update_check_date", "")
                if (lastCheckDate == today) return@withContext null

                // APK 주소까지 한 번에 읽는다(GitHub API 는 로그인 없이 시간당 60번까지라 두 번 부르지 않는다).
                val release = AppUpdater.fetchLatest()
                prefs.edit().putString("last_app_update_check_date", today).apply()
                release.takeIf { it.isNewer }
            }
        }
    }

    suspend fun updateCharacters(): Triple<Int, Int, Int> = syncIfChanged("characters.json", "characters_last_modified_v2") { ref ->
        val json = fetchJson("$RAW_BASE/$ref/characters.json")
        report("characters.json", tr(R.string.update_stage_comparing), 0.4f)
        val remoteCharas: List<CharaEntity> = parseRemoteList(json, "characters.json")
        val update = UpdateData<CharaEntity>()
        // 최초로 받은 목록은 바뀐 것이 아니므로 이력에 남기지 않는다.
        var isFirstLoad = false
        // 한 트랜잭션으로 묶는다. 읽기부터 안에서 해야, 그사이 사용자가 바꾼 선호 표시를 옛 값으로 덮어쓰지 않는다.
        App.charaDatabase.withTransaction {
            val localCharas = App.charaDatabase.charaDao().getAll()
            isFirstLoad = localCharas.isEmpty()
            val localMap = localCharas.associateBy { it.charaNm }
            val remoteNameSet = remoteCharas.map { it.charaNm }.toSet()

            remoteCharas.forEachReporting("characters.json", tr(R.string.update_stage_applying), 0.4f, 0.9f) { remoteChara ->
                val localChara = localMap[remoteChara.charaNm]
                if (localChara == null) {
                    App.charaDatabase.charaDao().insert(remoteChara.copy(charaId = 0))
                    update.added.add(ChangeText.logName(ChangeText.Log.CHARA_ADDED, ChangeText.Field.CHARA, remoteChara.charaNm))
                } else if (localChara.charaUrl != remoteChara.charaUrl) {
                    App.charaDatabase.charaDao().update(
                        localChara.copy(charaUrl = remoteChara.charaUrl)
                    )
                    update.updated.add(ChangeText.logName(ChangeText.Log.CHARA_URL, ChangeText.Field.CHARA, remoteChara.charaNm) + "\n  " + ChangeText.arrow(ChangeText.Field.RAW, localChara.charaUrl, remoteChara.charaUrl))
                }
            }

            localCharas.forEachReporting("characters.json", tr(R.string.update_stage_cleaning), 0.9f, 1f) { localChara ->
                if (localChara.charaNm !in remoteNameSet) {
                    App.charaDatabase.charaDao().delete(localChara)
                    update.deleted.add(ChangeText.logName(ChangeText.Log.CHARA_DELETED, ChangeText.Field.CHARA, localChara.charaNm))
                }
            }
        }

        if (!isFirstLoad) savePatchNote(update.added + update.updated + update.deleted)
        update.toTriple()
    }

    // v3: 추가일(seriesAdded)을 채우려고, 원본이 그대로여도 이 버전으로 올린 뒤 한 번은 받는다.
    suspend fun updateSeries(): Triple<Int, Int, Int> = syncIfChanged("series.json", "series_last_modified_v3") { ref ->
        val json = fetchJson("$RAW_BASE/$ref/series.json")
        report("series.json", tr(R.string.update_stage_comparing), 0.4f)
        val remoteSeries: List<SeriesEntity> = parseRemoteList(json, "series.json")
        val update = UpdateData<SeriesEntity>()
        var isFirstLoad = false
        // 한 트랜잭션으로 묶어 빠르게 쓰고, 도중에 앱이 꺼져도 반만 바뀐 채로 남지 않게 한다.
        App.seriesDatabase.withTransaction {
            val localSeries = App.seriesDatabase.seriesDao().getAll()
            isFirstLoad = localSeries.isEmpty()
            val localMap = localSeries.associateBy { "${it.seriesNm}|${it.seriesCountry}" }
            val remoteKeySet = remoteSeries.map { "${it.seriesNm}|${it.seriesCountry}" }.toSet()

            // 이름·국가만 바뀐 시리즈는 새로 들어온 것으로 보여도 읽음 상태를 이어받는다.
            // 날짜·캐릭터가 같은 시리즈가 여럿이면 어느 것이 바뀐 것인지 알 수 없으므로 사라진 쪽·새 쪽이 하나씩일 때만.
            fun sameInfo(s: SeriesEntity) = Triple(s.seriesAdded, s.seriesDate, s.seriesCharas)
            val goneSeries = localSeries.filter { "${it.seriesNm}|${it.seriesCountry}" !in remoteKeySet && it.seriesAdded.isNotEmpty() }
                .groupBy(::sameInfo)
            val newSeries = remoteSeries.filter { "${it.seriesNm}|${it.seriesCountry}" !in localMap }.groupBy(::sameInfo)

            remoteSeries.forEachReporting("series.json", tr(R.string.update_stage_applying), 0.4f, 0.9f) { remote ->
                val key = "${remote.seriesNm}|${remote.seriesCountry}"
                val local = localMap[key]
                if (local == null) {
                    val renamedFrom = goneSeries[sameInfo(remote)]?.singleOrNull()
                        ?.takeIf { newSeries[sameInfo(remote)]?.size == 1 }
                    // 처음 받는 목록은 모두 읽음, 그 뒤로 들어온 시리즈는 안 읽음
                    App.seriesDatabase.seriesDao().insert(
                        remote.copy(seriesId = 0, seriesIsRead = isFirstLoad || renamedFrom?.seriesIsRead == true)
                    )
                    update.added.add(ChangeText.logName(ChangeText.Log.SERIES_ADDED, ChangeText.Field.SERIES, remote.seriesNm))
                } else if (
                    local.seriesUrl != remote.seriesUrl ||
                    local.seriesCharas != remote.seriesCharas ||
                    local.seriesDate != remote.seriesDate ||
                    local.seriesAdded != remote.seriesAdded
                ) {
                    App.seriesDatabase.seriesDao().update(
                        local.copy(
                            seriesUrl = remote.seriesUrl,
                            seriesCharas = remote.seriesCharas,
                            seriesDate = remote.seriesDate,
                            seriesAdded = remote.seriesAdded
                        )
                    )
                    if (local.seriesUrl != remote.seriesUrl)
                        update.updated.add(ChangeText.logName(ChangeText.Log.SERIES_URL, ChangeText.Field.SERIES, remote.seriesNm) + "\n  " + ChangeText.arrow(ChangeText.Field.RAW, local.seriesUrl, remote.seriesUrl))
                    if (local.seriesCharas != remote.seriesCharas)
                        update.updated.add(ChangeText.logName(ChangeText.Log.SERIES_CHARAS, ChangeText.Field.SERIES, remote.seriesNm) + "\n  " + ChangeText.arrow(ChangeText.Field.CHARA, local.seriesCharas, remote.seriesCharas))
                }
            }

            localSeries.forEachReporting("series.json", tr(R.string.update_stage_cleaning), 0.9f, 1f) { local ->
                val key = "${local.seriesNm}|${local.seriesCountry}"
                if (key !in remoteKeySet) {
                    App.seriesDatabase.seriesDao().delete(local)
                    update.deleted.add(ChangeText.logName(ChangeText.Log.SERIES_DELETED, ChangeText.Field.SERIES, local.seriesNm))
                }
            }
        }

        if (!isFirstLoad) savePatchNote(update.added + update.updated + update.deleted)
        update.toTriple()
    }

    // v3: 굿즈 번호(goodsUid)를 채우려고, 원본이 그대로여도 이 버전으로 올린 뒤 한 번은 받는다.
    suspend fun updateGoods(): Triple<Int, Int, Int> = syncIfChanged("goods.json", "goods_last_modified_v3") { ref ->
        val json = fetchJson("$RAW_BASE/$ref/goods.json")
        report("goods.json", tr(R.string.update_stage_comparing), 0.4f)
        applyGoodsSync(parseRemoteList(json, "goods.json"))
    }

    /** 내려받은 원본 굿즈 목록을 폰에 반영하고 (추가, 변경, 삭제) 수를 돌려준다. 내려받기와 떼어 놓아 테스트가 바로 부른다. */
    internal suspend fun applyGoodsSync(remoteGoods: List<GoodsEntity>): Triple<Int, Int, Int> {
        requireGoodsUids(remoteGoods)
        recoverRemovedRecords()
        val localGoods = App.database.goodsDao().getAll()
        val plan = planGoodsSync(localGoods, remoteGoods)

        // 소식 생성용 자료. 최초 설치(로컬이 비어 있음)에는 소식과 업데이트 이력을 만들지 않는다.
        val isFirstLoad = localGoods.isEmpty()
        val favorites = App.charaDatabase.charaDao().getAll()
            .filter { it.charaIsFavorite }
            .map { it.charaNm }
        val newsTime = System.currentTimeMillis()
        val news = mutableListOf<NewsEntity>()
        val localKeys = localGoods.map { it.contentKey() }.toSet()
        // 번호가 바뀐 굿즈는 삭제+추가로 처리되므로, 느슨한 키로 대체 항목을 찾는다.
        val remoteByLooseKey = remoteGoods.groupBy { it.looseKey() }
        // 이번에 사라지는 로컬 굿즈의 느슨한 키. 같은 키로 새로 들어온 굿즈는 신규가 아니라 정보가 바뀐 것이다.
        val replacedLooseKeys = plan.deletes.map { it.looseKey() }.toSet()

        val update = UpdateData<GoodsEntity>()
        // 변경 기록과 그 소식. 기록은 다른 DB 라 굿즈 트랜잭션이 실패해도 되돌려지지 않으므로,
        // 여기 모아 두었다가 굿즈 저장이 끝난 뒤에 넣는다. 그래야 재시도 때 같은 기록이 겹쳐 쌓이지 않는다.
        val changedRecords = mutableListOf<Pair<ChangedGoodsEntity, NewsEntity>>()
        // 사라지는 굿즈에 걸려 있던 구매예정(기록 순서와 같은 자리). 기록을 넣은 뒤 hist_error 에 넣는다.
        val removedPurchases = mutableMapOf<Int, List<com.example.wowagoodsproject.db.official.GoodsPurchaseEntity>>()

        // 한 트랜잭션으로 묶어 빠르게 쓰고, 도중에 앱이 꺼져도 반만 바뀐 채로 남지 않게 한다.
        App.database.withTransaction {
            plan.updates.forEachReporting("goods.json", tr(R.string.update_stage_applying), 0.4f, 0.6f) { (local, remote) ->
                // 업데이트는 새벽에 조용히 돌기도 해서 그사이 사용자가 바꾼 값이 있을 수 있다.
                // 시작할 때 읽어 둔 값을 통째로 저장하지 않고 원본 칸만 고친다.
                // 기본 키가 굿즈 번호라, 번호를 처음 받거나(임시 번호) 원본에서 번호가 바뀐 굿즈는 키부터 옮긴다.
                // 새 번호는 다른 굿즈가 쓰고 있지 않다: 그 번호의 굿즈가 폰에 있었다면 번호로 먼저 짝지어졌다.
                if (local.goodsUid != remote.goodsUid) App.database.goodsDao().rekey(local.goodsUid, remote.goodsUid)
                val latest = App.database.goodsDao().modify(remote.goodsUid) { it.withSourceOf(remote) } ?: local

                val details = sourceChanges(local, remote)
                // 번호나 사진 주소만 바뀐 굿즈는 기록하지 않는다.
                if (details.isEmpty()) return@forEachReporting
                update.updated.add(goodsLog(ChangeText.Log.GOODS_CHANGED, local) + "\n  ${details.joinToString("\n  ")}")

                if (latest.tracksChanges() && remote.goodsCategory != CATEGORY_SET) {
                    // 원본 칸은 바뀌기 전, 사용자 칸은 지금 값
                    val before = local.copy(goodsStatus = latest.goodsStatus, goodsIsWish = latest.goodsIsWish, goodsQuantity = latest.goodsQuantity)
                    val status = com.example.wowagoodsproject.component.recordStatusOf(before.goodsStatus, before.goodsIsWish)
                    val detail = (details + ChangeText.kept(status)).joinToString("\n")
                    // 마이페이지의 변경된 굿즈에 남긴다. 상태는 그대로라 되돌릴 것은 없다.
                    changedRecords.add(
                        changedRecord(before, remote, newsTime, detail).copy(statusKept = true) to
                            newsOf(NewsType.CHANGED_GOODS, newsTime, remote, detail)
                    )
                }
            }

            plan.inserts.forEachReporting("goods.json", tr(R.string.update_stage_adding), 0.6f, 0.9f) { remote ->
                App.database.goodsDao().insert(remote.copy(goodsStatus = GoodsStatus.NOT_GOTTEN.name))
                update.added.add(goodsLog(ChangeText.Log.GOODS_ADDED, remote))

                if (!isFirstLoad &&
                    remote.goodsCategory != CATEGORY_SET &&
                    remote.looseKey() !in replacedLooseKeys &&
                    matchesFavorite(remote.goodsChara, favorites)
                ) {
                    news.add(newsOf(NewsType.NEW_GOODS, newsTime, remote))
                }
            }

            plan.deletes.forEachReporting("goods.json", tr(R.string.update_stage_cleaning), 0.9f, 1f) { local ->
                // 사라지기 직전의 최신 값(상태·수량·구매 정보). 업데이트하는 사이 구매예정으로 바꾼 굿즈도 빠뜨리지 않는다.
                val latest = App.database.goodsDao().getByUid(local.goodsUid) ?: local
                if (!isFirstLoad &&
                    latest.tracksChanges() &&
                    local.goodsCategory != CATEGORY_SET
                ) {
                    // 구매예정 줄은 굿즈와 함께 지워지므로 미리 읽어 둔다. 받은 기록은 남아 있다가 연결할 때 옮긴다.
                    removedPurchases[changedRecords.size] = App.database.goodsDao().purchasesOf(local.goodsUid)
                    changedRecords.add(removedGoodsRecord(latest, localKeys, remoteByLooseKey, newsTime))
                }
                App.database.goodsDao().delete(local)
                update.deleted.add(goodsLog(ChangeText.Log.GOODS_DELETED, local))
            }
            // 새 구성품이 들어온 '보유' 세트는 미보유로 바꾸고, 왜 풀렸는지 소식과 이력에 남긴다.
            val joined = plan.inserts + plan.updates
                .filter { (l, r) -> l.goodsSeries != r.goodsSeries || l.goodsMemo != r.goodsMemo || l.goodsCategory != r.goodsCategory }
                .map { it.second }
            joined.filter { it.goodsMemo.isNotEmpty() }.map { it.goodsSeries to it.goodsMemo }.distinct().forEach { (series, memo) ->
                val (set, missing) = App.database.goodsDao().openIncompleteSet(series, memo) ?: return@forEach
                val details = listOf(ChangeText.setOpened) + missing.map { ChangeText.setMissing(it.goodsChara, it.goodsCategory) }
                news.add(0, newsOf(NewsType.CHANGED_GOODS, newsTime, set, details.joinToString("\n")))
                update.updated.add(goodsLog(ChangeText.Log.GOODS_CHANGED, set) + "\n  ${details.joinToString("\n  ")}")
            }
            // 굿즈와 변경 기록은 DB 가 달라 한 번에 쓸 수 없다. 저장 직후 앱이 꺼져도 되살릴 수 있게 먼저 적어 둔다.
            stashRemovedRecords(changedRecords.mapIndexedNotNull { i, (record, _) ->
                if (record.statusKept) null else record to removedPurchases[i].orEmpty().map { it.toHistError() }
            })
        }

        // 굿즈는 이미 저장됐으므로, 작업이 취소돼도 기록과 소식은 끝까지 남긴다
        withContext(NonCancellable) {
            changedRecords.forEachIndexed { index, (record, newsItem) ->
                val dao = App.changedGoodsDatabase.changedGoodsDao()
                val changedId = App.changedGoodsDatabase.withTransaction {
                    val id = dao.insert(record).toInt()
                    removedPurchases[index]?.takeIf { it.isNotEmpty() }?.let { purchases ->
                        dao.insertPurchases(purchases.map { it.toHistError(id) })
                    }
                    id
                }
                news.add(newsItem.copy(newsChangedId = changedId))
            }
            stashRemovedRecords(emptyList())
            saveNews(news)
            if (!isFirstLoad) savePatchNote(update.added + update.updated + update.deleted)
        }
        return update.toTriple()
    }

    private fun com.example.wowagoodsproject.db.official.GoodsPurchaseEntity.toHistError(changedId: Int = 0) =
        com.example.wowagoodsproject.db.changed.PurchaseHistErrorEntity(
            changedId = changedId,
            purchaseStore = purchaseStore,
            purchaseDate = purchaseDate,
            receiveDate = receiveDate,
            shippingDate = shippingDate,
            quantity = quantity
        )

    private const val REMOVED_STASH_KEY = "removed_goods_stash"

    /** 사라지는 굿즈의 기록을 변경 DB 에 넣기 전까지 적어 둔다(빈 목록이면 지운다). 바로 디스크에 써야 해서 commit 을 쓴다. */
    @android.annotation.SuppressLint("ApplySharedPref")
    private fun stashRemovedRecords(
        records: List<Pair<ChangedGoodsEntity, List<com.example.wowagoodsproject.db.changed.PurchaseHistErrorEntity>>>
    ) {
        val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
        if (records.isEmpty()) {
            if (prefs.contains(REMOVED_STASH_KEY)) prefs.edit().remove(REMOVED_STASH_KEY).commit()
            return
        }
        val json = Gson().toJson(records.map { (r, p) -> com.example.wowagoodsproject.screen.mypage.ChangedGoodsBackup.of(r, p) })
        prefs.edit().putString(REMOVED_STASH_KEY, json).commit()
    }

    /**
     * 지난 업데이트가 굿즈만 저장하고 꺼졌으면 적어 둔 기록을 변경된 굿즈에 넣는다.
     * 굿즈가 아직 있으면 저장 전에 꺼진 것이라 버리고(이번에 다시 기록한다), 이미 들어간 기록은 건너뛴다.
     */
    private suspend fun recoverRemovedRecords() {
        val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
        val json = prefs.getString(REMOVED_STASH_KEY, null) ?: return
        val type = object : TypeToken<List<com.example.wowagoodsproject.screen.mypage.ChangedGoodsBackup?>>() {}.type
        val stash: List<com.example.wowagoodsproject.screen.mypage.ChangedGoodsBackup?> =
            runCatching { Gson().fromJson<List<com.example.wowagoodsproject.screen.mypage.ChangedGoodsBackup?>>(json, type) }.getOrNull().orEmpty()
        val dao = App.changedGoodsDatabase.changedGoodsDao()
        withContext(NonCancellable) {
            App.changedGoodsDatabase.withTransaction {
                val saved = dao.getAll().map { it.changedTime to it.oldUid }.toSet()
                stash.filterNotNull().forEach { item ->
                    val record = item.toEntity().copy(changedId = 0)
                    if ((record.changedTime to record.oldUid) in saved) return@forEach
                    if (App.database.goodsDao().getByUid(record.oldUid) != null) return@forEach
                    dao.insertPurchases(item.purchaseEntities(dao.insert(record).toInt()))
                }
            }
            stashRemovedRecords(emptyList())
        }
    }

    /** 같은 번호의 굿즈에서 원본 칸이 무엇이 바뀌었는지. 번호나 사진 주소만 바뀐 경우는 빈 목록이다. */
    private fun sourceChanges(local: GoodsEntity, remote: GoodsEntity): List<String> {
        val changes = mutableListOf<String>()
        // 문장이 아니라 항목·한글 원래 값으로 남기고, 보일 때 지금 언어로 만든다(ChangeText).
        fun compare(field: ChangeText.Field, old: String, new: String) {
            if (old != new) changes.add(ChangeText.change(field, old, new))
        }
        compare(ChangeText.Field.SERIES, local.goodsSeries, remote.goodsSeries)
        compare(ChangeText.Field.CHARA, local.goodsChara, remote.goodsChara)
        compare(ChangeText.Field.CATEGORY, local.goodsCategory, remote.goodsCategory)
        compare(ChangeText.Field.PRICE, local.goodsPrice, remote.goodsPrice)
        compare(ChangeText.Field.MEMO, local.goodsMemo, remote.goodsMemo)
        compare(ChangeText.Field.DATE, local.goodsReleaseDate, remote.goodsReleaseDate)
        // 사진 주소는 새 값으로 저장만 하고 알리지 않는다. 저장소 폴더만 옮겨도 주소가 바뀐다.
        return changes
    }

    /** 업데이트 이력에 적는 굿즈 한 줄(시리즈 - 캐릭터 - 카테고리 - 가격). 보일 때 지금 언어로 바뀐다. */
    private fun goodsLog(kind: ChangeText.Log, g: GoodsEntity) =
        ChangeText.logGoods(kind, g.goodsSeries, g.goodsChara, g.goodsCategory, g.goodsPrice)

    /**
     * 보유/구매예정 굿즈가 사라질 때 호출한다.
     * 같은 시리즈·캐릭터·카테고리의 대체 항목을 찾아 무엇이 바뀌었는지 정리한 뒤
     * tb_changed_goods 에 넣을 기록과 그 소식을 돌려준다. 넣는 것은 굿즈 저장이 끝난 뒤 부르는 쪽이 한다.
     */
    private fun removedGoodsRecord(
        local: GoodsEntity,
        localKeys: Set<String>,
        remoteByLooseKey: Map<String, List<GoodsEntity>>,
        newsTime: Long
    ): Pair<ChangedGoodsEntity, NewsEntity> {
        val looseKey = "${local.goodsSeries}|${local.goodsChara}|${local.goodsCategory}"
        val replacement = remoteByLooseKey[looseKey].orEmpty().firstOrNull { candidate ->
            "$looseKey|${candidate.goodsPrice}|${candidate.goodsMemo}" !in localKeys
        }
        val status = com.example.wowagoodsproject.component.recordStatusOf(local.goodsStatus, local.goodsIsWish)

        val details = mutableListOf<String>()
        if (replacement == null) {
            details.add(ChangeText.removed(status))
        } else {
            if (local.goodsPrice != replacement.goodsPrice)
                details.add(ChangeText.change(ChangeText.Field.PRICE, local.goodsPrice, replacement.goodsPrice))
            if (local.goodsMemo != replacement.goodsMemo)
                details.add(ChangeText.change(ChangeText.Field.MEMO, local.goodsMemo, replacement.goodsMemo))
            if (details.isEmpty()) details.add(ChangeText.info)
            details.add(ChangeText.reset(status))
        }
        val detail = details.joinToString("\n")

        return changedRecord(local, replacement, newsTime, detail) to
            newsOf(NewsType.CHANGED_GOODS, newsTime, replacement ?: local, detail)
    }

    /**
     * 원본이 바뀌거나 사라질 때 '변경된 굿즈'에 남길 굿즈: 보유·구매예정, 그리고 위시 표시를 켠 굿즈(수집제외는 빼고).
     * 그 밖의 미보유와 수집제외는 사용자가 따로 챙기지 않는 굿즈라 남기지 않는다.
     */
    private fun GoodsEntity.tracksChanges() = status.let {
        it == GoodsStatus.GOTTEN || it == GoodsStatus.PENDING || goodsIsWish
    }

    /** 바뀌기 전 굿즈([local], 사용자 기록 포함)와 바뀐 뒤 굿즈([new], 완전 삭제면 null)의 기록 */
    private fun changedRecord(local: GoodsEntity, new: GoodsEntity?, time: Long, detail: String) = ChangedGoodsEntity(
        changedTime = time,
        oldSeries = local.goodsSeries,
        oldChara = local.goodsChara,
        oldCategory = local.goodsCategory,
        oldPrice = local.goodsPrice,
        oldMemo = local.goodsMemo,
        oldUrl = local.goodsUrl,
        oldStatus = com.example.wowagoodsproject.component.recordStatusOf(local.goodsStatus, local.goodsIsWish),
        newSeries = new?.goodsSeries ?: "",
        newChara = new?.goodsChara ?: "",
        newCategory = new?.goodsCategory ?: "",
        newPrice = new?.goodsPrice ?: "",
        newMemo = new?.goodsMemo ?: "",
        newUrl = new?.goodsUrl ?: "",
        newUid = new?.goodsUid ?: 0,
        changedDetail = detail,
        // 보유 수량만. 구매예정은 hist_error 에 따로 남긴다.
        oldQuantity = if (local.status == GoodsStatus.GOTTEN) local.goodsQuantity else 1,
        oldIsWish = local.goodsIsWish,
        oldUid = local.goodsUid
    )

    /** 굿즈의 캐릭터 문자열에 선호 캐릭터가 한 명으로 들어 있는지. 글자 일부만 같은 다른 캐릭터는 아니다. */
    private fun matchesFavorite(goodsChara: String, favorites: List<String>): Boolean =
        favorites.any { hasChara(goodsChara, it) }

    private fun newsOf(
        type: NewsType,
        time: Long,
        goods: GoodsEntity,
        detail: String = ""
    ) = NewsEntity(
        newsType = type.name,
        newsTime = time,
        newsSeries = goods.goodsSeries,
        newsChara = goods.goodsChara,
        newsCategory = goods.goodsCategory,
        newsPrice = goods.goodsPrice,
        newsImgUrl = goods.goodsUrl,
        newsDetail = detail
    )

    private suspend fun saveNews(news: List<NewsEntity>) {
        if (news.isEmpty()) return
        // 한 번에 너무 많이 쌓이지 않도록 상한을 둔다.
        val saved = news.take(MAX_NEWS_PER_RUN)
        App.newsDatabase.newsDao().insertAll(saved)
        // 소식에 무언가 새로 쌓이면 알림으로도 알린다.
        NewsNotifier.notifyNews(App.appContext, saved)
    }

    private const val MAX_NEWS_PER_RUN = 200

    private suspend fun savePatchNote(contentLines: List<String>) {
        if (contentLines.isNotEmpty()) {
            App.patchNoteDatabase.patchNoteDao().insert(
                PatchNoteEntity(
                    patchTime = System.currentTimeMillis(),
                    patchContent = contentLines.joinToString("\n")
                )
            )
        }
    }

    /**
     * 원격 목록을 읽는다. 비어 있으면 로컬 항목(사용자의 보유/구매예정 상태 포함)이 모두 지워지므로
     * 원본 데이터가 잘못 올라온 것으로 보고 동기화를 멈춘다. 수정 날짜를 저장하지 않으니 다음 실행에서 다시 시도한다.
     */
    private inline fun <reified T> parseRemoteList(json: String, fileName: String): List<T> {
        val type = object : TypeToken<List<T>>() {}.type
        val list: List<T>? = Gson().fromJson(json, type)
        if (list.isNullOrEmpty()) throw IllegalStateException(tr(R.string.update_empty_file, fileName))
        return list
    }

    /**
     * 지금 언어의 번역(wuwa-goods-data/i18n/names_<언어>.json 이름 번역, goods_<언어>.json 굿즈별 번역)을 받아
     * filesDir/i18n 에 두고 굿즈 번역 칸을 맞춘다. 저장소의 i18n 폴더가 바뀌었을 때만 받는다.
     * 다른 언어는 받지 않는다(언어를 바꾸면 [com.example.wowagoodsproject.i18n.GoodsTr] 가 그때 받는다).
     */
    private suspend fun updateTranslations() {
        val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
        val lang = com.example.wowagoodsproject.i18n.AppLocale.dataLanguage()
        // 바뀐 시각을 모르면(깃허브 호출 제한 등) 이번에는 받지 않는다. 받아 둔 것이 없으면 그래도 받는다.
        val commit = getLastCommit("rhecpev", "wuwa-goods-data", "i18n")
        val lastModified = commit?.date
        val have = com.example.wowagoodsproject.i18n.GoodsTr.read(lang) != null
        if (have && (lastModified == null || lastModified == prefs.getString("$I18N_PREFS_KEY$lang", ""))) {
            com.example.wowagoodsproject.i18n.GoodsTr.apply() // 새로 들어온 굿즈의 칸을 채운다
            return
        }
        downloadTranslations(lang, ref = commit?.sha ?: MAIN_REF)
        if (lastModified != null) prefs.edit().putString("$I18N_PREFS_KEY$lang", lastModified).apply()
    }

    /** [lang] 의 이름 번역·굿즈 번역을 받아 저장하고 다시 읽게 한다. 받은 글이 번역 파일이 아니면 저장하지 않는다. */
    internal suspend fun downloadTranslations(lang: String, apply: Boolean = true, ref: String = MAIN_REF) {
        val dir = java.io.File(App.appContext.filesDir, com.example.wowagoodsproject.i18n.DataTr.DIR).apply { mkdirs() }
        val files = listOf(
            com.example.wowagoodsproject.i18n.DataTr.namesFile(lang),
            com.example.wowagoodsproject.i18n.GoodsTr.goodsFile(lang)
        )
        // 둘 다 받은 뒤에 한꺼번에 바꿔 넣어, 한쪽만 새것이 되지 않게 한다.
        val texts = files.map { name ->
            val text = withContext(Dispatchers.IO) {
                fetchJson("$RAW_BASE/$ref/i18n/$name")
            }
            val ok = runCatching { com.google.gson.JsonParser.parseString(text).asJsonObject.has("version") }.getOrDefault(false)
            if (!ok) throw IllegalStateException("i18n/$name 형식이 아닙니다")
            name to text
        }
        // 앱 시작과 전체 업데이트가 함께 받을 수 있어, 쓰기는 하나씩 한다(같은 임시 파일을 쓴다)
        translationsLock.withLock {
            withContext(Dispatchers.IO) {
                texts.forEach { (name, text) ->
                    val tmp = java.io.File(dir, "$name.tmp")
                    tmp.writeText(text)
                    val target = java.io.File(dir, name)
                    if (!tmp.renameTo(target)) { target.writeText(text); tmp.delete() }
                }
            }
        }
        com.example.wowagoodsproject.i18n.DataTr.reload()
        if (apply) com.example.wowagoodsproject.i18n.GoodsTr.apply()
    }

    private val translationsLock = kotlinx.coroutines.sync.Mutex()

    /** 언어마다 붙여 쓴다(i18n_last_modified_v2_en …). 3.5 까지의 i18n_last_modified 와는 받는 파일이 달라 따로 둔다. */
    private const val I18N_PREFS_KEY = "i18n_last_modified_v2_"

    private fun fetchJson(urlStr: String): String {
        android.util.Log.d("UpdateManager", "fetchJson: $urlStr")
        val url = URL(urlStr)
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        val result = connection.inputStream.bufferedReader().readText()
        android.util.Log.d("UpdateManager", "fetchJson 완료: ${result.length}자")
        return result
    }
}