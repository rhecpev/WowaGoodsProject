package com.example.wowagoodsproject.i18n

import com.example.wowagoodsproject.App
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File

/**
 * 공식 굿즈 데이터의 이름 번역(캐릭터·시리즈·종류·메모·가격·나라). 3.6부터 이름표 → 번역을 통째로 찾기만 한다.
 *
 * DB·백업에는 늘 한글 값(이름표)이 들어가고, 화면에 보여 줄 때만 이 표로 바꾼다. 표에 없는 값은 한글 그대로 보인다.
 * 공식 굿즈 한 개 한 개의 종류·메모·가격은 이 표가 아니라 굿즈 줄의 번역 칸([GoodsTr] 가 채움)을 먼저 쓴다.
 * 이 표는 그 밖의 곳(필터 칩·고르기 목록·변경 기록·소식·캐릭터·시리즈 이름)에 쓴다.
 *
 * 번역표는 wuwa-goods-data 저장소의 i18n/names_<언어>.json 이다(i18n/build.py 가 만든다. 메모·종류·가격처럼
 * 낱말을 쪼개 번역해야 하는 값도 저장소에서 미리 다 번역해 넣는다). 앱에 들어 있는 사본(assets/i18n)을 쓰다가
 * 데이터 업데이트 때 받은 것(filesDir/i18n)이 더 새것이면 그걸 쓴다. 지금 언어 하나만 메모리에 올린다.
 */
object DataTr {
    const val DIR = "i18n"
    /** 번역 파일이 있는 언어. 3.6부터 한국어도 받는다(한국어 표시도 이름표와 따로 고칠 수 있게). */
    val LANGS = listOf("ko", "en", "ja", "zh")

    /** 이름 번역표 파일 이름 */
    fun namesFile(lang: String) = "names_$lang.json"

    private class Table(
        val chara: Map<String, String>,
        val series: Map<String, String>,
        val category: Map<String, String>,
        val memo: Map<String, String>,
        val country: Map<String, String>,
        val price: Map<String, String>,
        val lang: String,
        /** 한자 읽는 법(일본어·중국어만) */
        val reading: Reading?
    )

    /** 읽어 둔 언어와 그 표. 둘을 한 참조로 묶어, 다시 읽는 중에도 언어와 표가 어긋나 보이지 않게 한다. */
    private class Loaded(val lang: String, val table: Table?)

    @Volatile
    private var loaded: Loaded? = null

    /** 언어가 바뀌었거나 새 표를 받았을 때 다시 읽게 한다. */
    fun reload() {
        synchronized(this) { loaded = null }
    }

    private fun current(): Table? {
        val lang = AppLocale.dataLanguage()
        loaded?.let { if (it.lang == lang) return it.table }
        synchronized(this) {
            loaded?.let { if (it.lang == lang) return it.table }
            val t = read(lang)
            loaded = Loaded(lang, t)
            return t
        }
    }

    /** 받아 둔 표와 앱 사본 중 버전이 높은 쪽 */
    private fun root(lang: String): JsonObject? {
        val ctx = App.appContext
        val bundled = runCatching {
            ctx.assets.open("$DIR/${namesFile(lang)}").bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
        }.getOrNull()
        val file = File(File(ctx.filesDir, DIR), namesFile(lang))
        val downloaded = if (file.exists() && file.length() > 0) {
            runCatching { file.bufferedReader().use { JsonParser.parseReader(it).asJsonObject } }.getOrNull()
        } else null
        if (downloaded == null) return bundled
        if (bundled == null) return downloaded
        return if (versionOf(downloaded) >= versionOf(bundled)) downloaded else bundled
    }

    internal fun versionOf(root: JsonObject): Long = runCatching { root.get("version")?.asLong ?: 0L }.getOrDefault(0L)

    /** 앱 시작·언어 변경 때 지금 언어 표를 미리 읽어 둔다(IO 스레드에서 부른다). */
    fun warmUp() {
        runCatching { current() }
    }

    private fun read(lang: String): Table? = runCatching {
        val root = root(lang) ?: return null
        fun map(name: String): Map<String, String> {
            val obj = root.getAsJsonObject(name) ?: return emptyMap()
            val m = HashMap<String, String>(obj.size() * 2)
            for ((k, v) in obj.entrySet()) if (v.isJsonPrimitive && k.isNotEmpty()) m[k] = v.asString
            return m
        }
        Table(
            chara = map("chara"), series = map("series"), category = map("category"), memo = map("memo"),
            country = map("country"), price = map("price"), lang = lang,
            reading = if (Reading.supports(lang)) runCatching { Reading.of(lang, readingTable(lang), root.getAsJsonObject("reading")) }.getOrNull() else null
        )
    }.getOrNull()

    private fun readingTable(lang: String): JsonObject? = runCatching {
        App.appContext.assets.open("$DIR/${Reading.file(lang)}").bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
    }.getOrNull()

    /**
     * 화면에 보이는 [shown] 의 한자를 [query](가나·병음)로 읽을 수 있으면 그 자리, 아니면 null.
     * 일본어·중국어가 아니면 늘 null.
     */
    fun readingRange(shown: String, query: String): IntRange? = current()?.reading?.find(shown, query)

    /** 검색용 글에 넣을 [shown] 의 읽는 법 줄([SearchText]). 일본어·중국어가 아니거나 한자가 없으면 빈 글. */
    internal fun readingLines(shown: String): String = current()?.reading?.lines(shown).orEmpty()

    /** 받은 이름 번역표의 버전(없으면 0). 업데이트할 때 새 표를 받을지 정하는 데 쓴다. */
    fun downloadedVersion(lang: String): Long {
        val file = File(File(App.appContext.filesDir, DIR), namesFile(lang))
        if (!file.exists()) return 0L
        return runCatching { versionOf(JsonParser.parseString(file.readText()).asJsonObject) }.getOrDefault(0L)
    }

    /** 캐릭터 이름. "감심,카멜리아" 처럼 여러 명이면 한 명씩 바꾼다. */
    fun chara(value: String): String = charaIn(current(), value)

    /** 화면에 여러 캐릭터를 늘어놓을 때 쓰는 구분자. 저장값은 그대로 쉼표다. */
    const val CHARA_SEPARATOR = " · "

    private fun charaIn(t: Table?, value: String): String {
        if (value.isEmpty()) return value
        t?.chara?.get(value)?.let { return it }
        if (!value.contains(',')) return value
        return value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            .joinToString(CHARA_SEPARATOR) { name -> t?.chara?.get(name) ?: name }
    }

    private val VERSION_SERIES = Regex("""^([\d.~&]+)버전$""")

    /** 시리즈. "3.8버전" 같은 버전 시리즈는 표에 없어도(새 버전이 막 올라왔을 때) 규칙으로 바꾼다. */
    fun series(value: String): String {
        val t = current() ?: return value
        if (value.isEmpty()) return value
        t.series[value]?.let { return it }
        VERSION_SERIES.find(value)?.let { m ->
            val v = m.groupValues[1]
            return when (t.lang) {
                "ko" -> value
                "ja" -> "Ver.$v"
                "zh" -> "${v}版本"
                else -> "Ver. $v"
            }
        }
        return value
    }

    /** 종류. 사용자가 적은 종류도 공식 종류와 같은 글자면 번역된다. */
    fun category(value: String): String {
        val t = current() ?: return value
        return if (value.isEmpty()) value else t.category[value] ?: value
    }

    /** 메모(단품·한정판·타입1 …). 저장소에서 데이터의 모든 메모를 미리 번역해 둔다. 없으면 그대로. */
    fun memo(value: String): String {
        val t = current() ?: return value
        return if (value.isEmpty()) value else t.memo[value] ?: value
    }

    // ── 사용자가 직접 적은 굿즈(비공식·배신)용 ──────────────────────────────
    // 비공식·배신 굿즈의 시리즈·메모·가격은 사용자가 직접 적은 글이라 번역하지 않고 그대로 보여 준다.
    // 종류는 공식 종류 목록에서 고를 수 있으므로 번역표의 종류와 글자가 통째로 같을 때만 번역한다.
    // 캐릭터 이름은 chara() 로 늘 번역한다. official 이 true 면 공식 굿즈와 같게 번역한다.

    fun series(value: String, official: Boolean): String = if (official) series(value) else value

    fun category(value: String, official: Boolean): String = category(value)

    fun memo(value: String, official: Boolean): String = if (official) memo(value) else value

    /** 비공식·배신 굿즈 가격은 사용자가 적은 그대로 두되, 입력 화면에서 고른 단위(원·위안·엔)만 언어에 맞게 바꾼다. */
    fun price(value: String, official: Boolean): String = when {
        official -> price(value)
        com.example.wowagoodsproject.component.splitPrice(value).second != null -> price(value)
        else -> value
    }

    /**
     * 화면에 보이는 종류 이름(번역된 이름)이 공식 종류의 번역이면 그 한글 이름. 한국어 화면이거나 아니면 null.
     * 종류를 새로 적을 때, 목록에 보이는 'Set'·'Badge' 를 그대로 쳐도 '세트'·'뱃지'와 같은 것으로 다루려고 쓴다.
     */
    fun categoryKey(display: String): String? {
        val t = current() ?: return null
        val q = display.trim()
        if (q.isEmpty()) return null
        return t.category.entries.firstOrNull { it.value.equals(q, ignoreCase = true) }?.key
    }

    /** 무엇인지 모르는 값(필터 칩 등): 캐릭터 → 시리즈 → 종류 순으로 찾아 본다. */
    fun any(value: String): String {
        val t = current() ?: return value
        return t.chara[value] ?: t.series[value] ?: t.category[value] ?: series(value).takeIf { it != value } ?: chara(value)
    }

    fun country(value: String): String {
        val t = current() ?: return value
        return t.country[value] ?: value
    }

    private val PRICE_NUMBER = Regex("""^([\d.,~\s]+)(.*)$""")
    private val MAN_WON = Regex("""(\d+)만원""")

    /**
     * 가격. 데이터의 가격은 저장소에서 통째로 번역해 둔다. 표에 없는 값(사용자가 적은 가격 등)은
     * "59위안" → 숫자는 두고 단위만 바꾼다. 그것도 아니면 그대로.
     */
    fun price(value: String): String {
        val t = current() ?: return value
        if (value.isEmpty()) return value
        t.price[value]?.let { return it }
        // "3만원" 은 숫자로 풀어 둔다. 기기 언어에 따라 숫자 모양이 바뀌지 않도록 로케일을 고정한다.
        val v = MAN_WON.replace(value.trim()) { m ->
            // 사용자가 적은 아주 큰 수는 넘치지 않게 그대로 둔다
            m.groupValues[1].toLongOrNull()?.takeIf { it <= Long.MAX_VALUE / 10000 }
                ?.let { String.format(java.util.Locale.ROOT, "%,d원", it * 10000) } ?: m.value
        }
        val m = PRICE_NUMBER.find(v) ?: return value
        val number = m.groupValues[1].trim()
        val unit = m.groupValues[2].trim()
        if (unit.isEmpty()) return v
        val u = t.price[unit] ?: return value
        // 단위 번역에 %s 가 있으면 숫자 자리(예: "%s元"), 없으면 숫자 뒤에 붙인다.
        return if (u.contains("%s")) u.replace("%s", number) else "$number $u"
    }

    /**
     * 이름 하나가 검색어와 맞는지(지금 언어 번역 또는 한글 이름표). 캐릭터·종류·시리즈 고르기 목록 검색에 쓴다.
     * 3.6부터 고른 언어로만 찾는다(다른 언어 표를 읽지 않는다). 일본어·중국어는 한자 읽는 법으로도 찾는다([Reading]).
     */
    fun matches(original: String, translated: String, query: String): Boolean {
        val q = kanaFold(query.trim().lowercase())
        if (q.isEmpty()) return true
        return kanaFold(translated.lowercase()).contains(q) || kanaFold(original.lowercase()).contains(q) ||
            readingRange(translated, q) != null
    }

    /** 일본어 히라가나를 가타카나로 맞춰 「かんしん」으로도 「カンシン」이 찾아지게 한다. */
    fun kanaFold(s: String): String {
        if (s.none { it in 'ぁ'..'ゖ' }) return s
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(if (c in 'ぁ'..'ゖ') c + 0x60 else c)
        return sb.toString()
    }
}
