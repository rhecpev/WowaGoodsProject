package com.example.wowagoodsproject.i18n

import android.content.Context
import android.util.Log
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.UpdateManager
import com.google.gson.JsonParser
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * 공식 굿즈 한 개 한 개의 표시용 종류·메모·가격(번역 칸)을 고른 언어로 채운다(3.6).
 *
 * 데이터 저장소의 i18n/goods_<언어>.json(한국어 포함, build.py 가 만들고 관리자 페이지에서 굿즈별로 고칠 수 있다)을
 * 받아 두었다가 굿즈 번호(goodsUid)로 맞춰 DB 의 번역 칸에 넣고, 읽는 법까지 담은 검색용 글([SearchText])도 함께 넣는다. 화면·검색은 번역 칸을 그대로 쓰므로
 * 그릴 때나 검색할 때 번역을 찾지 않는다. 원래 칸(한글 이름표)은 건드리지 않는다.
 *
 * 형식: {"version": 123, "goods": {"<goodsUid>": ["종류", "메모", "가격"], ...}}
 *
 * 굿즈 목록이 바뀔 때(데이터 업데이트·백업 불러오기)와 언어를 바꿀 때 다시 맞춘다. 맞출 것이 없는 줄은 쓰지 않는다.
 */
object GoodsTr {
    private const val PREFS = "wowa_prefs"
    private const val KEY_APPLIED_LANG = "goods_tr_lang"

    fun goodsFile(lang: String) = "goods_$lang.json"

    /** 번역 칸을 마지막으로 채운 언어. 지금 언어와 다르면(언어를 막 바꿨음) 번역 칸 대신 이름 번역표로 보여 준다. */
    @Volatile
    private var appliedLang: String? = null

    private fun prefs() = App.appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun appliedLang(): String? =
        appliedLang ?: runCatching { prefs().getString(KEY_APPLIED_LANG, null) }.getOrNull().also { appliedLang = it }

    /** 번역 칸이 지금 언어로 채워져 있는지 */
    fun active(): Boolean = appliedLang() == AppLocale.dataLanguage()

    /** 번역 칸 값이 있고 지금 언어 것이면 그것, 아니면 [fallback](이름 번역표). */
    inline fun pick(tr: String, fallback: () -> String): String = if (tr.isNotEmpty() && active()) tr else fallback()

    /** 받아 둔 굿즈 번역(굿즈 번호 → [종류, 메모, 가격]). 아직 못 받았으면 null. */
    internal fun read(lang: String): Map<Int, Array<String>>? {
        val file = File(File(App.appContext.filesDir, DataTr.DIR), goodsFile(lang))
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val goods = file.bufferedReader().use { JsonParser.parseReader(it).asJsonObject }.getAsJsonObject("goods")
            val m = HashMap<Int, Array<String>>(goods.size() * 2)
            for ((k, v) in goods.entrySet()) {
                val uid = k.toIntOrNull() ?: continue
                val a = v.asJsonArray
                m[uid] = Array(3) { i -> if (i < a.size() && !a[i].isJsonNull) a[i].asString else "" }
            }
            m
        }.getOrNull()
    }

    /**
     * 지금 언어의 굿즈 번역을 DB 번역 칸에 맞춘다. 받은 번역이 없으면 아무것도 바꾸지 않는다(이름 번역표로 보인다).
     * 번역에 없는 굿즈(막 올라온 굿즈)는 칸을 비워 이름 번역표로 보이게 한다.
     * @return 고친 줄 수
     */
    suspend fun apply(onProgress: ((done: Int, total: Int) -> Unit)? = null): Int = mutex.withLock { applyLocked(onProgress) }

    private suspend fun applyLocked(onProgress: ((done: Int, total: Int) -> Unit)? = null): Int {
        val lang = AppLocale.dataLanguage()
        val map = read(lang) ?: return 0
        val dao = App.database.goodsDao()
        val search = SearchText()
        val changes = dao.getAll().mapNotNull { g ->
            val t = map[g.goodsUid]
            val c = t?.get(0).orEmpty()
            val m = t?.get(1).orEmpty()
            val p = t?.get(2).orEmpty()
            val s = search.forColumn(g, c, m, p)
            if (c == g.goodsCategoryTr && m == g.goodsMemoTr && p == g.goodsPriceTr && s == g.goodsSearch) null
            else arrayOf(g.goodsUid.toString(), c, m, p, s)
        }
        // 몇백 줄씩 나눠 써서 진행률을 알리고, 그사이 다른 쓰기(상태 바꾸기)도 끼어들 수 있게 한다.
        changes.chunked(500).forEachIndexed { i, chunk ->
            App.database.withTransaction {
                chunk.forEach { dao.setTr(it[0].toInt(), it[1], it[2], it[3], it[4]) }
            }
            onProgress?.invoke(minOf((i + 1) * 500, changes.size), changes.size)
        }
        if (appliedLang() != lang) {
            appliedLang = lang
            prefs().edit().putString(KEY_APPLIED_LANG, lang).apply()
        }
        return changes.size
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 번역 파일 받기(테스트에서 인터넷 없이 바꿔 끼운다) */
    @androidx.annotation.VisibleForTesting
    internal var download: suspend (String) -> Unit = { UpdateManager.downloadTranslations(it, apply = false) }

    /** 번역 칸 채우기·번역 받기는 한 번에 하나씩(언어 바꾸기와 자동 맞추기가 겹치지 않게) */
    private val mutex = Mutex()

    /** 언어 바꾸기 진행 상황. null 이면 바꾸는 중이 아니다. 화면은 이 동안 진행 창으로 막는다. */
    data class Switching(val fraction: Float, val label: String)

    private val _switching = MutableStateFlow<Switching?>(null)
    val switching: StateFlow<Switching?> = _switching

    /** 번역을 못 받고 끝났으면 true(화면이 한 번 알리고 지운다) */
    val switchFailed = MutableStateFlow(false)

    /**
     * 마이페이지에서 언어를 바꾼다: 고른 언어를 저장하고(화면은 새 언어로 다시 그려진다), 굿즈 번역 칸을 비운 뒤
     * 새 언어의 번역을 받아 다시 채운다. 굿즈가 많으면 오래 걸려 그동안 [switching] 으로 진행 창을 띄운다.
     */
    fun switchLanguage(activity: android.app.Activity, language: AppLanguage) {
        if (AppLocale.selected(activity) == language) return
        AppLocale.set(activity, language)
        // 액티비티를 다시 만드는 동안에도 진행 창이 바로 뜨게 먼저 알린다
        _switching.value = Switching(0f, tr(R.string.language_switch_clearing))
        scope.launch { refill(clear = true) }
    }

    /**
     * 지금 언어의 굿즈 번역을 받아 번역 칸을 채우며 [switching] 으로 진행률을 알린다(언어 바꾸기·첫 설치).
     * [clear] 면 먼저 번역 칸을 모두 비운다(앞 언어 값이 남지 않게).
     * 번역을 받지 못하면(인터넷 없음) 이름 번역표(앱 사본)로 보이고, 다음에 켤 때·데이터 업데이트 때 다시 받는다.
     * @return 번역을 채웠으면 true
     */
    suspend fun refill(clear: Boolean): Boolean {
        val lang = AppLocale.dataLanguage()
        var ok = true
        try {
            mutex.withLock {
                if (clear) {
                    _switching.value = Switching(0f, tr(R.string.language_switch_clearing))
                    App.database.goodsDao().clearTr()
                    appliedLang = null
                    prefs().edit().remove(KEY_APPLIED_LANG).apply()
                }
                _switching.value = Switching(0.1f, tr(R.string.language_switch_downloading))
                try {
                    download(lang)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.d("GoodsTr", "번역 받기 실패: ${e.message}")
                    ok = read(lang) != null // 예전에 받아 둔 것이 있으면 그걸로 채운다
                }
                _switching.value = Switching(0.4f, tr(R.string.language_switch_applying))
                applyLocked { done, total ->
                    _switching.value = Switching(
                        0.4f + 0.6f * done / total.coerceAtLeast(1),
                        tr(R.string.language_switch_applying_count, done, total)
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("GoodsTr", "번역 채우기 실패: ${e.message}")
            ok = false
        } finally {
            _switching.value = null
        }
        if (!ok) switchFailed.value = true
        return ok
    }

    private val requests = MutableStateFlow(0)

    @Volatile
    private var started = false

    /** 이번에 켜진 동안 받으려 해 본 언어. 인터넷이 없을 때 굿즈가 바뀔 때마다 다시 받으려 하지 않게 한다. */
    private val triedDownload = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * 앱이 켜질 때(액티비티를 새로 만들 때마다, 언어가 바뀌었을 수 있다) 부른다. 처음 한 번은 굿즈 목록을 지켜보기 시작하고,
     * 그 뒤로는 다시 맞추라고만 알린다. 지금 언어 번역을 아직 못 받았으면 받아 온다.
     */
    @OptIn(FlowPreview::class)
    fun start() {
        requests.value++
        if (started) return
        synchronized(this) {
            if (started) return
            started = true
        }
        scope.launch {
            // 상태만 바뀌어도 목록이 다시 흐르지만, 번역 칸은 맞출 것이 없으면 쓰지 않아 금방 끝난다.
            combine(App.database.goodsDao().getAllFlow(), requests) { _, _ -> }
                .debounce(500)
                .collectLatest {
                    runCatching {
                        val lang = AppLocale.dataLanguage()
                        if (_switching.value != null) return@runCatching // 언어 바꾸기가 맡는다
                        if (read(lang) == null && triedDownload.add(lang)) {
                            mutex.withLock { download(lang) }
                        }
                        apply()
                    }.onFailure { Log.d("GoodsTr", "굿즈 번역 맞추기 실패: ${it.message}") }
                }
        }
    }
}
