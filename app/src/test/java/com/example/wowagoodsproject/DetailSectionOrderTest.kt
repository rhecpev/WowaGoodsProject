package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.DetailSectionOrder
import com.example.wowagoodsproject.component.DetailSectionOrder.Section.GOODS
import com.example.wowagoodsproject.component.DetailSectionOrder.Section.PURCHASE
import com.example.wowagoodsproject.component.DetailSectionOrder.Section.SET
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailSectionOrderTest {
    @Test fun defaultPutsSetBetweenGoodsAndPurchase() =
        assertEquals(listOf(GOODS, SET, PURCHASE), DetailSectionOrder.parse(null))

    @Test fun savedOrderIsRead() =
        assertEquals(listOf(PURCHASE, GOODS, SET), DetailSectionOrder.parse("purchase,goods,set"))

    @Test fun unknownDroppedAndMissingAppended() =
        assertEquals(listOf(SET, GOODS, PURCHASE), DetailSectionOrder.parse("set,wish,set"))

    @Test fun moveUpDownAndEdges() {
        val d = DetailSectionOrder.DEFAULT
        assertEquals(listOf(SET, GOODS, PURCHASE), DetailSectionOrder.move(d, 1, -1))
        assertEquals(listOf(GOODS, PURCHASE, SET), DetailSectionOrder.move(d, 1, +1))
        assertEquals(d, DetailSectionOrder.move(d, 0, -1))
        assertEquals(d, DetailSectionOrder.move(d, 2, +1))
    }

    @Test fun homeOrderDefaultsAndReads() {
        val h = com.example.wowagoodsproject.screen.home.HomeSectionOrder
        val fav = com.example.wowagoodsproject.screen.home.HomeSectionOrder.Section.FAVORITES
        val recent = com.example.wowagoodsproject.screen.home.HomeSectionOrder.Section.RECENT_SERIES
        assertEquals(listOf(recent, fav), h.parse(null))
        assertEquals(listOf(fav, recent), h.parse("favorites,recent_series"))
        // 예전 저장값(보유 굿즈 묶음 "collection")은 버리고 기본 순서로
        assertEquals(listOf(recent, fav), h.parse("collection,recent_series"))
        assertEquals(listOf(fav, recent), h.move(h.DEFAULT, 0, +1))
    }
}
