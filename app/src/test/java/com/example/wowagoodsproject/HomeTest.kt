package com.example.wowagoodsproject

import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.series.SeriesEntity
import com.example.wowagoodsproject.screen.home.HomeViewModel
import com.example.wowagoodsproject.component.GottenStatus
import com.example.wowagoodsproject.component.showListWishHeart
import org.junit.Assert.assertEquals
import org.junit.Test

/** 홈: 선호 캐릭터 수집 현황과 최신 시리즈 */
class HomeTest {

    private fun g(series: String, chara: String, status: String, category: String = "인형", excluded: Boolean = false) =
        GoodsEntity(goodsSeries = series, goodsChara = chara, goodsCategory = category, goodsStatus = status, goodsIsExcluded = excluded)

    @Test
    fun 선호_캐릭터만_선호_순서대로_상태별로_센다() {
        val charas = listOf(
            CharaEntity(charaNm = "장리", charaIsFavorite = true, charaFavoriteOrder = 2),
            CharaEntity(charaNm = "금희", charaIsFavorite = false),
            CharaEntity(charaNm = "감심", charaIsFavorite = true, charaFavoriteOrder = 1)
        )
        val goods = listOf(
            g("A", "감심", "GOTTEN"),
            g("A", "감심, 장리", "PENDING"),
            g("A", "감심", "WISH"),            // 3.6 개발 중의 옛 상태 값: 미보유로 센다
            g("A", "감심", "NOT_GOTTEN", excluded = true), // 수집 안 함은 세지 않는다
            g("A", "감심", "NOT_GOTTEN", category = "세트"), // 세트 묶음은 세지 않는다
            g("B", "장리", "NOT_GOTTEN")
        )
        val (favs, _) = HomeViewModel.build(charas, goods, emptyList())
        assertEquals(listOf("감심", "장리"), favs.map { it.chara.charaNm })
        assertEquals(listOf(1, 1, 1, 3), favs[0].let { listOf(it.gotten, it.pending, it.notGotten, it.total) })
        assertEquals(listOf(0, 1, 1, 2), favs[1].let { listOf(it.gotten, it.pending, it.notGotten, it.total) })
    }

    @Test
    fun 최신_시리즈는_날짜_최신순으로_보유와_전체를_센다() {
        val series = (1..20).map { SeriesEntity(seriesId = it, seriesNm = "S$it", seriesDate = "2025-01-%02d".format(it)) }
        val goods = listOf(g("S20", "감심", "GOTTEN"), g("S20", "감심", "NOT_GOTTEN"), g("S20", "감심", "NOT_GOTTEN", excluded = true))
        val (_, recent) = HomeViewModel.build(emptyList(), goods, series)
        assertEquals(HomeViewModel.RECENT_SERIES_COUNT, recent.size)
        assertEquals("S20", recent.first().series.seriesNm)
        assertEquals(1 to 2, recent.first().let { it.gotten to it.total })
    }

    @Test
    fun 선호_캐릭터_굿즈가_있는_시리즈에만_하트() {
        val charas = listOf(CharaEntity(charaNm = "감심", charaIsFavorite = true, charaFavoriteOrder = 1))
        val series = listOf(
            SeriesEntity(seriesId = 1, seriesNm = "A", seriesDate = "2025-01-01"),
            SeriesEntity(seriesId = 2, seriesNm = "B", seriesDate = "2025-02-01")
        )
        val goods = listOf(g("A", "장리, 감심", "NOT_GOTTEN"), g("B", "장리", "NOT_GOTTEN"))
        val (_, recent) = HomeViewModel.build(charas, goods, series)
        assertEquals(mapOf("A" to true, "B" to false), recent.associate { it.series.seriesNm to it.hasFavorite })
    }

    @Test
    fun 목록_하트는_위시가_켜졌거나_미보유일_때만_보인다() {
        // 꺼져 있으면 미보유에만 빈 하트
        assertEquals(listOf(GottenStatus.NOT_GOTTEN), GottenStatus.entries.filter { showListWishHeart(it, wish = false) })
        // 켜져 있으면 어떤 상태든 채운 하트(눌러 끈다)
        assertEquals(GottenStatus.entries, GottenStatus.entries.filter { showListWishHeart(it, wish = true) })
    }
}
