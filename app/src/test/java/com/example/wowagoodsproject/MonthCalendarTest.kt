package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.CalendarMonth
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.screen.mypage.PendingEventKind
import com.example.wowagoodsproject.screen.mypage.pendingEventsByDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

/** 3.5 달력(MonthCalendar · PendingCalendar)의 날짜 계산과 일정 묶기 */
class MonthCalendarTest {

    @Test
    fun additionalPurchaseShowsOrderQuantityInsteadOfOwnedQuantity() {
        val goods = GoodsEntity(
            goodsStatus = "GOTTEN",
            goodsQuantity = 3,
            goodsExtraQuantity = 1,
            goodsPurchaseDate = "2026-12-01",
            goodsShippingDate = "2026-12-10",
            goodsReceiveDate = "2026-12-20"
        )
        val events = pendingEventsByDate(listOf(goods)).values.flatten()
        assertEquals(listOf(" ×1", " ×1", " ×1"), events.map { it.quantitySuffix })

        val normalOrder = goods.copy(goodsStatus = "PENDING", goodsQuantity = 2, goodsExtraQuantity = 0)
        val normalEvents = pendingEventsByDate(listOf(normalOrder)).values.flatten()
        assertEquals(listOf(" ×2", " ×2", " ×2"), normalEvents.map { it.quantitySuffix })
    }

    @Test
    fun monthArithmeticCrossesYears() {
        assertEquals(CalendarMonth(2027, 0), CalendarMonth(2026, 11).plus(1))
        assertEquals(CalendarMonth(2025, 11), CalendarMonth(2026, 0).plus(-1))
        assertEquals(CalendarMonth(2024, 10), CalendarMonth(2026, 10).plus(-24))
    }

    @Test
    fun dayCountAndFirstWeekday() {
        assertEquals(29, CalendarMonth(2028, 1).dayCount) // 윤년 2월
        assertEquals(28, CalendarMonth(2026, 1).dayCount)
        assertEquals(31, CalendarMonth(2026, 11).dayCount)
        // 2026-12-01 은 화요일
        assertEquals(Calendar.TUESDAY, CalendarMonth(2026, 11).firstWeekday)
    }

    @Test
    fun parsesAndFormatsDates() {
        assertEquals(CalendarMonth(2026, 11), CalendarMonth.of("2026-12-07"))
        assertEquals("2026-12-07", CalendarMonth(2026, 11).dateString(7))
        assertNull(CalendarMonth.of(""))
        assertNull(CalendarMonth.of("2026-13-01"))
        assertNull(CalendarMonth.of("미정"))
    }

    @Test
    fun groupsPurchaseShippingAndReceiveByDate() {
        val a = FanGoodsEntity(fanGoodsId = 1, fanGoodsPurchaseDate = "2026-12-01", fanGoodsReceiveDate = "2026-12-20")
        val b = FanGoodsEntity(fanGoodsId = 2, fanGoodsPurchaseDate = "2026-12-01", fanGoodsShippingDate = "2026-12-10")
        val c = FanGoodsEntity(fanGoodsId = 3) // 날짜 없음: 달력에 안 찍힌다
        val events = pendingEventsByDate(listOf(a, b, c))
        assertEquals(setOf("2026-12-01", "2026-12-10", "2026-12-20"), events.keys)
        assertEquals(listOf(PendingEventKind.PURCHASE, PendingEventKind.PURCHASE), events.getValue("2026-12-01").map { it.kind })
        assertEquals(PendingEventKind.SHIPPING, events.getValue("2026-12-10").single().kind)
        assertEquals(a, events.getValue("2026-12-20").single().goods)
    }
}
