package com.example.wowagoodsproject.i18n

import com.example.wowagoodsproject.App
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 공식 굿즈 데이터(캐릭터·시리즈·종류·메모·가격·나라) 번역.
 *
 * DB·백업에는 늘 한글 값이 들어가고, 화면에 보여 줄 때만 이 표로 바꾼다. 표에 없는 값(새로 올라온 굿즈,
 * 사용자가 직접 적은 값)은 한글 그대로 보인다.
 *
 * 번역표는 wuwa-goods-data 저장소의 i18n/{en,ja,zh}.json 이다(원본은 i18n/source.txt, i18n/build.py 로 만든다).
 * 앱에 들어 있는 사본(assets/i18n)을 쓰다가 데이터 업데이트 때 받은 것(filesDir/i18n)이 더 새것이면 그걸 쓴다.
 * 지금 언어 하나만 메모리(HashMap)에 올린다.
 *
 * 메모·가격·종류는 값이 많고 제각각이라 통째로 없으면 낱말(word·memo·category·chara)을 긴 것부터 맞춰
 * 바꾼다("데니아키보드세트특전" → "Denia Keyboard Set Bonus"). 이 규칙은 build.py 의 segment() 와 같다.
 */
object DataTr {
    const val DIR = "i18n"
    val LANGS = listOf("en", "ja", "zh")

    private class Table(
        val chara: Map<String, String>,
        val series: Map<String, String>,
        val category: Map<String, String>,
        val memo: Map<String, String>,
        val country: Map<String, String>,
        val price: Map<String, String>,
        /** 쪼개 바꿀 때 쓰는 낱말: word + memo + category + chara */
        val words: Map<String, String>,
        val maxWordLength: Int,
        /** 영어는 낱말 사이를 띄운다 */
        val spaced: Boolean,
        val lang: String
    ) {
        /** 쪼개 바꾼 결과. 같은 값을 화면마다 다시 쪼개지 않게 둔다. */
        val segmented = ConcurrentHashMap<String, String>()
    }

    /** 읽어 둔 언어와 그 표. 둘을 한 참조로 묶어, 다시 읽는 중에도 언어와 표가 어긋나 보이지 않게 한다. */
    private class Loaded(val lang: String, val table: Table?)

    @Volatile
    private var loaded: Loaded? = null

    /** 검색용 세 언어 표. 처음 검색할 때 읽어 둔다. */
    @Volatile
    private var searchTables: List<Table>? = null

    /** 언어가 바뀌었거나 새 표를 받았을 때 다시 읽게 한다. */
    fun reload() {
        synchronized(this) {
            loaded = null
            searchTables = null
        }
    }

    /** 세 언어 표(한국어 화면이어도). 어느 언어로 적어도 검색되게 한다. */
    private fun allTables(): List<Table> {
        searchTables?.let { return it }
        synchronized(this) {
            searchTables?.let { return it }
            val cur = current()
            val list = LANGS.mapNotNull { l -> if (cur != null && cur.lang == l) cur else read(l) }
            searchTables = list
            return list
        }
    }

    private fun current(): Table? {
        val lang = AppLocale.dataLanguage()
        if (lang == "ko") return null
        loaded?.let { if (it.lang == lang) return it.table }
        synchronized(this) {
            loaded?.let { if (it.lang == lang) return it.table }
            val t = read(lang)
            loaded = Loaded(lang, t)
            return t
        }
    }

    /** 받아 둔 표와 앱 사본 중 버전이 높은 쪽. 글마다 한 번만 파싱한다(버전 비교용으로 다시 읽지 않는다). */
    private fun root(lang: String): JsonObject? {
        val ctx = App.appContext
        val bundled = runCatching {
            ctx.assets.open("$DIR/$lang.json").bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
        }.getOrNull()
        val file = File(File(ctx.filesDir, DIR), "$lang.json")
        val downloaded = if (file.exists() && file.length() > 0) {
            runCatching { file.bufferedReader().use { JsonParser.parseReader(it).asJsonObject } }.getOrNull()
        } else null
        if (downloaded == null) return bundled
        if (bundled == null) return downloaded
        return if (versionOf(downloaded) >= versionOf(bundled)) downloaded else bundled
    }

    private fun versionOf(root: JsonObject): Long = runCatching { root.get("version")?.asLong ?: 0L }.getOrDefault(0L)

    private fun versionOf(text: String): Long =
        runCatching { versionOf(JsonParser.parseString(text).asJsonObject) }.getOrDefault(0L)

    /**
     * 지금 언어 표를 미리 읽어 둔다(IO 스레드에서 부른다). 처음 그리는 화면이 메인 스레드에서 표를 읽느라 멈추지 않게,
     * 앱 시작과 액티비티를 새로 만들 때(언어가 바뀌었을 수 있음) 부른다. 이미 읽어 둔 언어면 바로 끝난다.
     */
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
        val chara = map("chara")
        val category = map("category")
        val memo = map("memo")
        val words = HashMap<String, String>().apply {
            putAll(chara); putAll(category); putAll(memo); putAll(map("word"))
        }
        Table(
            chara = chara, series = map("series"), category = category, memo = memo,
            country = map("country"), price = map("price"),
            words = words, maxWordLength = words.keys.maxOfOrNull { it.length } ?: 0,
            spaced = lang == "en", lang = lang
        )
    }.getOrNull()

    /** 받은 번역표의 버전(없으면 0). 업데이트할 때 새 표를 받을지 정하는 데 쓴다. */
    fun downloadedVersion(lang: String): Long {
        val file = File(File(App.appContext.filesDir, DIR), "$lang.json")
        if (!file.exists()) return 0L
        return runCatching { versionOf(file.readText()) }.getOrDefault(0L)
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

    /** 시리즈. "3.8버전" 같은 버전 시리즈는 표에 없어도 규칙으로 바꾼다. */
    fun series(value: String): String {
        val t = current() ?: return value
        return seriesIn(t, value)
    }

    private fun seriesIn(t: Table, value: String): String {
        if (value.isEmpty()) return value
        t.series[value]?.let { return it }
        VERSION_SERIES.find(value)?.let { m ->
            val v = m.groupValues[1]
            return when (t.lang) {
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
        return categoryIn(t, value)
    }

    private fun categoryIn(t: Table, value: String): String =
        if (value.isEmpty()) value else t.category[value] ?: segment(t, value)

    /** 메모(단품·한정판·타입1 …). 통째로 없으면 낱말로 쪼개 바꾼다. */
    fun memo(value: String): String {
        val t = current() ?: return value
        return memoIn(t, value)
    }

    private fun memoIn(t: Table, value: String): String =
        if (value.isEmpty()) value else t.memo[value] ?: segment(t, value)

    // ── 사용자가 직접 적은 굿즈(비공식·배신)용 ──────────────────────────────
    // 비공식·배신 굿즈의 시리즈·메모·가격은 사용자가 직접 적은 글이라 번역하지 않고 그대로 보여 준다.
    // 종류는 공식 종류 목록에서 고를 수 있으므로 번역표의 종류와 글자가 통째로 같을 때만 번역한다(낱말로 쪼개지 않는다).
    // 캐릭터 이름은 chara() 로 늘 번역한다. official 이 true 면 공식 굿즈와 같게 번역한다.

    fun series(value: String, official: Boolean): String = if (official) series(value) else value

    fun category(value: String, official: Boolean): String {
        if (official) return category(value)
        return current()?.category?.get(value) ?: value
    }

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

    /** 가격. "59위안" → 숫자는 두고 단위만 바꾼다. 숫자 없는 값(비매품·특전 …)은 통째로 찾거나 쪼개 바꾼다. */
    fun price(value: String): String {
        val t = current() ?: return value
        return priceIn(t, value)
    }

    private fun priceIn(t: Table, value: String): String {
        if (value.isEmpty()) return value
        t.price[value]?.let { return it }
        // "3만원" 은 숫자로 풀어 둔다(낱말로 쪼개면 "3 만 KRW" 처럼 된다).
        // 기기 언어에 따라 숫자 모양이 바뀌지 않도록(아랍 숫자, "30 000" 등) 로케일을 고정한다.
        val v = MAN_WON.replace(value.trim()) { m -> String.format(java.util.Locale.ROOT, "%,d원", m.groupValues[1].toInt() * 10000) }
        val m = PRICE_NUMBER.find(v)
        if (m != null) {
            val number = m.groupValues[1].trim()
            val unit = m.groupValues[2].trim()
            if (unit.isEmpty()) return v
            t.price[unit]?.let { u ->
                // 단위 번역에 %s 가 있으면 숫자 자리(예: "%s元"), 없으면 숫자 뒤에 붙인다.
                return if (u.contains("%s")) u.replace("%s", number) else "$number $u"
            }
        }
        return segment(t, v)
    }

    /** 긴 낱말부터 맞춰 바꾼다. 맞는 낱말이 없는 글자(숫자·모르는 한글)는 그대로 둔다. */
    private fun segment(t: Table, value: String): String {
        t.segmented[value]?.let { return it }
        val d = t.words
        val out = StringBuilder(value.length + 8)
        var i = 0
        var lastToken = false
        var changed = false
        while (i < value.length) {
            var hit: String? = null
            var len = minOf(t.maxWordLength, value.length - i)
            while (len > 0) {
                val k = value.substring(i, i + len)
                if (d.containsKey(k)) { hit = k; break }
                len--
            }
            if (hit != null) {
                if (t.spaced && out.isNotEmpty() && out.last() !in " (-/+") out.append(' ')
                out.append(d[hit])
                i += hit.length
                lastToken = true
                changed = true
            } else {
                val c = value[i]
                if (t.spaced && lastToken && !c.isWhitespace() && c !in ")-,/+") out.append(' ')
                out.append(c)
                lastToken = false
                i++
            }
        }
        val result = if (changed) out.toString() else value
        if (t.segmented.size < 5000) t.segmented[value] = result
        return result
    }

    /**
     * 검색용 글: 한글 원래 값 + 세 언어 번역(소문자, 히라가나는 가타카나로).
     * 화면 언어와 상관없이 한국어·영어·일본어·중국어 어느 것으로 적어도 찾아진다.
     */
    fun searchKey(chara: String, series: String, category: String, memo: String = "", price: String = ""): String {
        val sb = StringBuilder("$chara $series $category $memo $price")
        for (t in allTables()) {
            sb.append(' ').append(charaIn(t, chara)).append(' ').append(seriesIn(t, series))
                .append(' ').append(categoryIn(t, category)).append(' ').append(memoIn(t, memo))
            if (price.isNotEmpty()) sb.append(' ').append(priceIn(t, price))
        }
        return kanaFold(sb.toString().lowercase())
    }

    /** 이름 하나가 검색어와 맞는지(한글 또는 세 언어 번역 어느 것이든). 캐릭터·종류·시리즈 고르기 목록 검색에 쓴다. */
    fun matches(original: String, translated: String, query: String): Boolean {
        val q = kanaFold(query.trim().lowercase())
        if (q.isEmpty()) return true
        fun hit(s: String) = kanaFold(s.lowercase()).contains(q)
        if (hit(original) || hit(translated)) return true
        return allTables().any { t -> hit(nameIn(t, original)) || hit(charaIn(t, original)) }
    }

    /** 무엇인지 모르는 이름(캐릭터·시리즈·종류)의 번역 */
    private fun nameIn(t: Table, value: String): String =
        t.chara[value] ?: t.series[value] ?: t.category[value] ?: seriesIn(t, value)

    /** 일본어 히라가나를 가타카나로 맞춰 「かんしん」으로도 「カンシン」이 찾아지게 한다. */
    fun kanaFold(s: String): String {
        if (s.none { it in 'ぁ'..'ゖ' }) return s
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(if (c in 'ぁ'..'ゖ') c + 0x60 else c)
        return sb.toString()
    }
}
