package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.db.betray.charaNames
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.i18n.DataTr
import java.text.CollationKey
import java.text.Collator
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * 명조 굿즈 목록의 순서(공식 탭 시리즈·캐릭터 탭·검색 탭·마이페이지·세트 구성품).
 *  1차: 시리즈 날짜 최신순 → 같은 날짜면 시리즈명 (같은 시리즈 굿즈끼리 붙어 있게)
 *  2차(시리즈 안):
 *   1. 선호 우선순위(굿즈에 나온 캐릭터 중 가장 앞선 선호 순서)
 *   2. 같은 선호 순위에서는 캐릭터 한 명인 굿즈가 여러 명인 굿즈보다 먼저
 *   3. 캐릭터명 → 4. 카테고리 (앱 언어로 보이는 글자를 그 언어 규칙으로 비교)
 * 시리즈 날짜는 [WuwaSeriesDates](시리즈에만 있는 날짜).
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
        val memo: CollationKey,
        val category: CollationKey
    )

    private val keyOrder = compareByDescending<Key<*>> { it.date }
        .thenBy { it.series }
        .thenBy { it.favorite }
        .thenBy { it.multi }
        .thenBy { it.chara }
        .thenBy { it.memo }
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
        category: (T) -> String,
        /** 공식 굿즈의 세트 이름(메모). 2차창작 메모는 자유 입력이라 넘기지 않는다. 같은 세트의 구성품이 붙어 정렬되게만 쓰고, 묶어서 그리지는 않는다 */
        memo: (T) -> String = { "" }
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
                memo = collator.getCollationKey(memo(g)),
                category = collator.getCollationKey(category(g))
            )
        }
        return keys.sortedWith(keyOrder).map { it.item }
    }

    fun official(list: List<GoodsEntity>, ranks: Map<String, Int>, collator: Collator = collator()): List<GoodsEntity> =
        sort(list, ranks, collator, { it.goodsChara }, { WuwaSeriesDates.of(it) },
            { DataTr.series(it.goodsSeries, true) }, { DataTr.category(it.goodsCategory, true) },
            { DataTr.memo(it.goodsMemo, true) })

    /** 캐릭터 DB 를 따라 채워 둔 [WuwaCharaIcons] 의 선호 순서 */
    fun ranksOf(icons: Map<String, CharaIconInfo>): Map<String, Int> =
        icons.filterValues { it.favoriteOrder > 0 }.mapValues { it.value.favoriteOrder }

    /** 공식·비공식이 섞인 명조 굿즈(구매예정 등) */
    fun <T : GoodsItem> items(list: List<T>, ranks: Map<String, Int>, collator: Collator = collator()): List<T> =
        sort(list, ranks, collator, { it.chara }, { WuwaSeriesDates.of(it) },
            { DataTr.series(it.series, it is GoodsEntity) }, { DataTr.category(it.category, it is GoodsEntity) },
            { if (it is GoodsEntity) DataTr.memo(it.goodsMemo, true) else "" })

    fun fan(list: List<FanGoodsEntity>, ranks: Map<String, Int>, collator: Collator = collator()): List<FanGoodsEntity> =
        sort(list, ranks, collator, { it.fanGoodsChara }, { WuwaSeriesDates.of(it) },
            { DataTr.series(it.fanGoodsSeries, false) }, { DataTr.category(it.fanGoodsCategory, false) })
}

/** 명조 굿즈 목록을 [GoodsSort] 순서로(선호 캐릭터·앱 언어가 바뀌면 다시 정렬) */
@androidx.compose.runtime.Composable
fun <T : GoodsItem> rememberWuwaSorted(list: List<T>): List<T> {
    val icons = WuwaCharaIcons.map
    val locales = androidx.compose.ui.platform.LocalConfiguration.current.locales
    val seriesDates = WuwaSeriesDates.official to WuwaSeriesDates.fan
    return androidx.compose.runtime.remember(list, icons, locales, seriesDates) { GoodsSort.items(list, GoodsSort.ranksOf(icons)) }
}

/**
 * 시리즈 날짜(공식 시리즈 표·비공식 등록 시리즈). 굿즈 정렬·시리즈별 묶음 순서에 쓴다. MainScreen 이 DB 를 따라 채운다.
 * 날짜는 시리즈에만 있다. 시리즈 날짜가 없으면 빈 값(맨 뒤)으로 둔다.
 */
object WuwaSeriesDates {
    var official by androidx.compose.runtime.mutableStateOf<Map<String, String>>(emptyMap())
    var fan by androidx.compose.runtime.mutableStateOf<Map<String, String>>(emptyMap())

    fun of(g: GoodsItem): String = when (g) {
        is GoodsEntity -> official[g.goodsSeries.trim()].orEmpty()
        is FanGoodsEntity -> fan[g.fanGoodsSeries.trim()].orEmpty()
        else -> ""
    }
}
