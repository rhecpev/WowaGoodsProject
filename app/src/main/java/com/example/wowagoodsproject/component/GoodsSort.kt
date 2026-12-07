package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.db.betray.charaNames
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.i18n.DataTr
import java.text.CollationKey
import java.text.Collator
import java.util.Locale

/**
 * 여러 시리즈가 섞인 굿즈 목록(캐릭터 탭·검색 탭)의 순서.
 *  1. 선호 캐릭터 우선순위(굿즈에 나온 캐릭터 중 가장 앞선 선호 순서, 선호 캐릭터가 없으면 맨 뒤)
 *  2. 캐릭터 한 명인 굿즈가 여러 명인 굿즈보다 먼저
 *  3. 발매일 최신순
 *  4. 시리즈명 → 5. 캐릭터명 → 6. 카테고리 (앱 언어로 보이는 글자를 그 언어 규칙으로 비교)
 *
 * 비교할 때마다 번역하지 않도록 굿즈마다 키를 한 번만 만든 뒤 정렬한다(8000개도 수십 ms).
 */
object GoodsSort {
    /** 선호 캐릭터 이름 → 우선순위(1부터). 선호가 아니면 없음 */
    fun favoriteRanks(charas: List<CharaEntity>): Map<String, Int> =
        charas.filter { it.charaIsFavorite }
            .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })
            .withIndex().associate { (i, c) -> c.charaNm to i + 1 }

    private class Key<T>(
        val item: T,
        val favorite: Int,
        val multi: Int,
        val date: String,
        val series: CollationKey,
        val chara: CollationKey,
        val category: CollationKey
    )

    private val keyOrder = compareBy<Key<*>> { it.favorite }
        .thenBy { it.multi }
        .thenByDescending { it.date }
        .thenBy { it.series }
        .thenBy { it.chara }
        .thenBy { it.category }

    /** 앱 언어의 정렬 규칙(한국어 가나다, 일본어 오십음, 중국어 병음 등) */
    fun collator(locale: Locale = appLocale()): Collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }

    private fun appLocale(): Locale = runCatching {
        com.example.wowagoodsproject.i18n.AppLocale.locale(com.example.wowagoodsproject.App.appContext)
    }.getOrDefault(Locale.getDefault())

    fun <T> sort(
        list: List<T>,
        ranks: Map<String, Int>,
        collator: Collator,
        chara: (T) -> String,
        date: (T) -> String,
        series: (T) -> String,
        category: (T) -> String
    ): List<T> {
        val keys = list.map { g ->
            val names = charaNames(chara(g))
            Key(
                item = g,
                favorite = names.mapNotNull { ranks[it] }.minOrNull() ?: Int.MAX_VALUE,
                multi = if (names.size <= 1) 0 else 1,
                date = date(g),
                series = collator.getCollationKey(series(g)),
                chara = collator.getCollationKey(names.joinToString(" ") { DataTr.chara(it) }),
                category = collator.getCollationKey(category(g))
            )
        }
        return keys.sortedWith(keyOrder).map { it.item }
    }

    fun official(list: List<GoodsEntity>, ranks: Map<String, Int>, collator: Collator = collator()): List<GoodsEntity> =
        sort(list, ranks, collator, { it.goodsChara }, { it.goodsReleaseDate },
            { DataTr.series(it.goodsSeries, true) }, { DataTr.category(it.goodsCategory, true) })

    fun fan(list: List<FanGoodsEntity>, ranks: Map<String, Int>, collator: Collator = collator()): List<FanGoodsEntity> =
        sort(list, ranks, collator, { it.fanGoodsChara }, { it.fanGoodsReleaseDate },
            { DataTr.series(it.fanGoodsSeries, false) }, { DataTr.category(it.fanGoodsCategory, false) })
}
