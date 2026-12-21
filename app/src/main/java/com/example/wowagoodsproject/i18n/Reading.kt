package com.example.wowagoodsproject.i18n

import com.google.gson.JsonObject
import java.util.concurrent.ConcurrentHashMap

/**
 * 한자 읽는 법으로 찾기(일본어 가나 · 중국어 병음).
 *  - 일본어: 낱말 → 가타카나. 「今汐」를 "こんし"·"コンシ" 로 찾는다.
 *  - 중국어: 글자 → 병음. 「今汐」를 "jinxi"·"jin xi", 첫 글자 "jx" 로 찾는다. 읽는 법이 여럿인 글자는 낱말로 따로 적는다.
 *
 * 표는 앱의 assets/i18n/readings_<언어>.json 이다. 새 캐릭터 등은 데이터 저장소의 names_<언어>.json 에
 * "reading": {"한자": "읽는 법"} 을 넣으면 앱 업데이트 없이 더해진다(같은 낱말이면 그쪽을 쓴다).
 * 읽는 법이 둘이면 "インリン|ギンリン" 처럼 | 로 나눈다. 중국어는 글자마다 띄어 쓴다("chang li").
 */
internal class Reading(private val pinyin: Boolean, private val words: Map<String, String>, private val chars: Map<Char, String>) {

    /** 읽는 법으로 바꾼 글 하나. 바꾼 글의 각 글자가 원래 글의 어디([from] 부터 [to] 앞까지)에서 왔는지 함께 둔다. */
    private class Spelled(val text: String, val from: IntArray, val to: IntArray, val starts: BooleanArray)

    private class Builder {
        private val sb = StringBuilder()
        private val from = ArrayList<Int>()
        private val to = ArrayList<Int>()
        private val starts = ArrayList<Boolean>()

        fun add(s: String, a: Int, b: Int, start: Boolean = true) = apply {
            s.forEachIndexed { i, c -> sb.append(c); from += a; to += b; starts += start && i == 0 }
        }

        fun build() = Spelled(sb.toString(), from.toIntArray(), to.toIntArray(), starts.toBooleanArray())
    }

    private val longest = words.keys.maxOfOrNull { it.length } ?: 0
    private val cache = ConcurrentHashMap<String, List<Spelled>>()

    /** [text] 를 [query] 로 읽을 수 있으면 원래 글에서 그 자리, 아니면 null */
    fun find(text: String, query: String): IntRange? {
        val q = DataTr.kanaFold(query.lowercase()).filterNot { it.isWhitespace() || it == '\'' }
        // 중국어는 영문자, 일본어는 가나로 칠 때만 읽는 법을 본다(한자·한글은 글자 그대로 찾는다)
        if (q.isEmpty() || q.none { if (pinyin) it in 'a'..'z' else it in 'ァ'..'ヺ' }) return null
        if (text.none(::isHan)) return null
        for (s in cache.getOrPut(text) { spell(text) }) {
            var at = s.text.indexOf(q)
            while (at >= 0) {
                // 병음은 글자가 시작하는 곳부터 맞아야 한다("an" 이 "tan" 에 걸리지 않게)
                if (!pinyin || s.starts[at]) return s.from[at] until s.to[at + q.length - 1]
                at = s.text.indexOf(q, at + 1)
            }
        }
        return null
    }

    private fun spell(text: String): List<Spelled> {
        val full = Builder()
        val initials = Builder()
        val others = ArrayList<Spelled>()
        var i = 0
        var prevHan = false
        while (i < text.length) {
            val word = wordAt(text, i)
            val end = i + (word?.length ?: 1)
            val readings = word?.let { words.getValue(it).split('|') }
                ?: chars[text[i]]?.let { listOf(it) }
                ?: listOf(DataTr.kanaFold(text[i].lowercase()))
            fun Builder.addReading(r: String) = apply {
                val parts = r.split(' ')
                // 병음은 한 글자에 하나씩이라 자리를 글자마다 나눈다
                if (pinyin && parts.size == end - i) parts.forEachIndexed { k, p -> add(p, i + k, i + k + 1) }
                else add(r.filterNot { it.isWhitespace() }, i, end)
            }
            full.addReading(readings[0])
            readings.drop(1).forEach { others += Builder().addReading(it).build() }
            if (pinyin) {
                // 첫 글자로 찾기는 이어진 한자의 맨 앞에서만 시작한다. 아무 데서나 맞추면 "sd"·"ld" 같은 말에 엉뚱한 굿즈가 걸린다.
                val han = isHan(text[i])
                val parts = readings[0].split(' ')
                if (han) parts.forEachIndexed { k, p ->
                    if (p.isNotEmpty()) initials.add(p.take(1), minOf(i + k, end - 1), minOf(i + k + 1, end), start = !prevHan && k == 0)
                } else initials.add(" ", i, end, start = false)
                prevHan = han
            }
            i = end
        }
        return buildList {
            add(full.build())
            addAll(others)
            if (pinyin) add(initials.build())
        }
    }

    /**
     * 검색용 글([SearchText])에 넣을 읽는 법 줄. 한자가 없으면 빈 글.
     * 중국어는 글자마다 앞에 표시를 넣는다([RUN]: 이어진 한자의 첫 글자, [SYLLABLE]: 그다음 글자) — [pinyinHit] 가 쓴다.
     */
    fun lines(text: String): String {
        if (text.none(::isHan)) return ""
        val spelled = cache.getOrPut(text) { spell(text) }
        if (!pinyin) return spelled.joinToString("\n") { it.text }
        // 맨 뒤는 첫 글자 줄이라 빼고(표시로 알 수 있다) 병음 줄만 적는다
        return spelled.dropLast(1).joinToString("\n") { s ->
            buildString {
                s.text.forEachIndexed { i, c ->
                    val at = s.from[i]
                    if (s.starts[i] && isHan(text[at])) append(if (at == 0 || !isHan(text[at - 1])) RUN else SYLLABLE)
                    append(c)
                }
            }
        }
    }

    private fun wordAt(text: String, at: Int): String? {
        if (!isHan(text[at])) return null
        for (n in minOf(longest, text.length - at) downTo 1) {
            val w = text.substring(at, at + n)
            if (w in words) return w
        }
        return null
    }

    private fun isHan(c: Char) = c in '\u3400'..'\u9fff' || c == '々'

    companion object {
        private const val RUN = '\u0002'
        private const val SYLLABLE = '\u0001'

        /** 병음([lines])이 [word] 로 읽히는지: 글자가 시작하는 곳부터 이어서("jinxi", "xi"), 또는 첫 글자만("jx") */
        fun pinyinHit(text: String, word: String): Boolean {
            val q = if ('\'' in word) word.replace("'", "") else word
            if (q.isEmpty() || q.none { it in 'a'..'z' }) return false
            return text.indices.any { i ->
                (text[i] == RUN && (startsAt(text, i, q) || initialsAt(text, i, q))) || (text[i] == SYLLABLE && startsAt(text, i, q))
            }
        }

        private fun startsAt(text: String, at: Int, q: String): Boolean {
            var i = at
            var k = 0
            while (i < text.length && k < q.length) {
                val c = text[i++]
                if (c == RUN || c == SYLLABLE) continue
                if (c != q[k++]) return false
            }
            return k == q.length
        }

        private fun initialsAt(text: String, at: Int, q: String): Boolean {
            var i = at
            for (k in q.indices) {
                if (i >= text.length || (k > 0 && text[i] != SYLLABLE)) return false
                if (i + 1 >= text.length || text[i + 1] != q[k]) return false
                i++
                while (i < text.length && text[i] in 'a'..'z') i++
            }
            return true
        }

        /** 읽는 법이 필요한 언어 */
        fun supports(lang: String) = lang == "ja" || lang == "zh"
        fun file(lang: String) = "readings_$lang.json"

        /** [bundled] 는 앱에 든 표, [extra] 는 받은 이름 번역표의 "reading" */
        fun of(lang: String, bundled: JsonObject?, extra: JsonObject?): Reading {
            val words = HashMap<String, String>()
            for (o in listOf(bundled?.getAsJsonObject("words"), extra)) {
                o?.entrySet()?.forEach { (k, v) ->
                    if (k.isNotEmpty() && v.isJsonPrimitive && v.asString.isNotBlank()) words[k] = DataTr.kanaFold(v.asString.trim().lowercase())
                }
            }
            val chars = HashMap<Char, String>()
            bundled?.getAsJsonObject("chars")?.entrySet()?.forEach { (sound, v) -> v.asString.forEach { chars[it] = sound } }
            return Reading(pinyin = lang == "zh", words = words, chars = chars)
        }
    }
}
