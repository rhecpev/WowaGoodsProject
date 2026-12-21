package com.example.wowagoodsproject.i18n

import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity

/**
 * 검색용 글. 굿즈 하나의 캐릭터·시리즈·종류·메모·가격을 고른 언어로 줄마다 하나씩 적고, 일본어·중국어면 한자 읽는 법 줄을 더한다.
 *
 *   今汐 / コンシ / VER.1.0 …
 *
 * 공식 굿즈는 이 글을 DB 의 goodsSearch 칸에 미리 넣어 두므로([GoodsTr]) 검색할 때는 글자 비교만 한다.
 * 사용자가 적은 굿즈(비공식·배신)와 아직 칸을 채우지 못한 굿즈는 검색할 때 같은 글을 만든다.
 * 한 번 쓰고 버린다(스레드 하나에서만 쓴다). 같은 값은 굿즈가 몇 개든 한 번만 만든다.
 */
internal class SearchText {
    private val useTr = GoodsTr.active()
    private val lines = HashMap<String, String>()
    private val charas = HashMap<String, String>()
    private val series = HashMap<String, String>()

    /** 굿즈의 검색용 글. 미리 넣어 둔 것이 지금 언어 것이면 그것 */
    fun of(g: GoodsItem): String {
        if (useTr && g.searchText.isNotEmpty()) return g.searchText
        val official = g is GoodsEntity
        return build(
            // 배신 굿즈는 명조 이름 번역표로 바꾸지 않는다(종류만 번역)
            chara = if (g is BetrayGoodsEntity) g.chara else chara(g.chara),
            series = if (official) series(g.series) else g.series,
            category = if (useTr && g.categoryTr.isNotEmpty()) g.categoryTr else DataTr.category(g.category, official),
            memo = if (useTr && g.memoTr.isNotEmpty()) g.memoTr else DataTr.memo(g.memo, official),
            price = if (useTr && g.priceTr.isNotEmpty()) g.priceTr else DataTr.price(g.price, official)
        )
    }

    /** 공식 굿즈의 DB 칸에 넣을 글. 번역이 빈 칸은 이름 번역표로 */
    fun forColumn(g: GoodsEntity, categoryTr: String, memoTr: String, priceTr: String): String = build(
        chara = chara(g.goodsChara),
        series = series(g.goodsSeries),
        category = categoryTr.ifEmpty { DataTr.category(g.goodsCategory) },
        memo = memoTr.ifEmpty { DataTr.memo(g.goodsMemo) },
        price = priceTr.ifEmpty { DataTr.price(g.goodsPrice) }
    )

    private fun chara(name: String) = charas.getOrPut(name) { DataTr.chara(name) }
    private fun series(name: String) = series.getOrPut(name) { DataTr.series(name) }

    /** 화면에 보이는 값으로 만든다 */
    fun build(chara: String, series: String, category: String, memo: String, price: String): String =
        buildString {
            for (shown in arrayOf(chara, series, category, memo, price)) {
                if (shown.isEmpty()) continue
                if (isNotEmpty()) append('\n')
                append(lines.getOrPut(shown) { line(shown) })
            }
        }

    companion object {
        /** 값 하나: 소문자·가타카나로 맞춘 글 + 읽는 법 줄 */
        fun line(shown: String): String {
            val plain = DataTr.kanaFold(shown.lowercase())
            val reading = DataTr.readingLines(shown)
            return if (reading.isEmpty()) plain else "$plain\n$reading"
        }

        /** 검색용 글 [text] 가 낱말 [word](소문자·가타카나로 맞춘 것)와 맞는지 */
        fun hit(text: String, word: String): Boolean = word in text || Reading.pinyinHit(text, word)
    }
}
