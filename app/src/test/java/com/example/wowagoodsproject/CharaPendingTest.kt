package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.charaCollection
import com.example.wowagoodsproject.component.charaPending
import com.example.wowagoodsproject.component.collectCountText
import com.example.wowagoodsproject.db.official.GoodsEntity
import org.junit.Assert.assertEquals
import org.junit.Test

/** 선호 캐릭터 수집 현황의 구매예정 수와 "보유(+구매예정)/전체" 글자 */
class CharaPendingTest {

    private fun g(chara: String, status: String, category: String = "인형", excluded: Boolean = false) =
        GoodsEntity(goodsChara = chara, goodsCategory = category, goodsStatus = status, goodsIsExcluded = excluded)

    @Test
    fun 구매예정은_보유와_따로_세고_세트와_수집_안_함은_뺀다() {
        val goods = listOf(
            g("감심", "GOTTEN"), g("감심", "PENDING"), g("감심,금희", "PENDING"), g("감심", "NOT_GOTTEN"),
            g("감심", "PENDING", category = "세트"), g("금희", "NOT_GOTTEN", excluded = true)
        )
        assertEquals(mapOf("감심" to 2, "금희" to 1), charaPending(goods))
        assertEquals(1 to 4, charaCollection(goods)["감심"])
    }

    @Test
    fun 구매예정이_있을_때만_괄호로_붙인다() {
        assertEquals("1(+2)/4", collectCountText(1, 2, 4))
        assertEquals("1/4", collectCountText(1, 0, 4))
    }
}
