package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.GroupedLayout
import com.example.wowagoodsproject.db.official.GoodsEntity
import org.junit.Assert.assertEquals
import org.junit.Test

/** 시리즈별 묶음 목록의 항목 순번 ↔ 굿즈 순번(그리드/리스트를 바꿀 때 보던 굿즈 자리 잇기) */
class GroupedLayoutTest {
    // A 시리즈 5개, B 시리즈 3개
    private val goods = (0 until 8).map { GoodsEntity(goodsUid = it, goodsSeries = if (it < 5) "A" else "B") }

    @Test fun listMapping() {
        val l = GroupedLayout(listOf(goods), titled = false, grid = false, columns = 2)
        // [머리말A, a0..a4, 이중선, 머리말B, b5..b7]
        assertEquals(listOf(0, 0, 1, 2, 3, 4, 5, 5, 5, 6, 7), l.itemToGoods)
        assertEquals(0 to true, l.goodsToItem[0])
        assertEquals(3 to false, l.goodsToItem[2])
        assertEquals(7 to true, l.goodsToItem[5])
        assertEquals(10 to false, l.goodsToItem[7])
    }

    @Test fun gridMapping() {
        val g = GroupedLayout(listOf(goods), titled = false, grid = true, columns = 2)
        // [머리말A, (a0 a1), (a2 a3), (a4), 이중선, 머리말B, (b5 b6), (b7)]
        assertEquals(listOf(0, 0, 2, 4, 5, 5, 5, 7), g.itemToGoods)
        assertEquals(0 to true, g.goodsToItem[1])
        assertEquals(2 to false, g.goodsToItem[3])
        assertEquals(5 to true, g.goodsToItem[6])
        assertEquals(7 to false, g.goodsToItem[7])
    }

    @Test fun titledSections() {
        val a = goods.take(5); val b = goods.drop(5)
        val l = GroupedLayout(listOf(a, b), titled = true, grid = false, columns = 2)
        // [제목, 머리말A, a0..a4, 제목, 머리말B, b5..b7]
        assertEquals(listOf(0, 0, 0, 1, 2, 3, 4, 5, 5, 5, 6, 7), l.itemToGoods)
        assertEquals(8 to true, l.goodsToItem[5])
    }
}
