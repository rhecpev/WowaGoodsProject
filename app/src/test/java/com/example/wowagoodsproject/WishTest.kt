package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.LEGACY_EXCLUDED_STATUS
import com.example.wowagoodsproject.component.LEGACY_WISH_STATUS
import com.example.wowagoodsproject.component.recordStatusOf
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.screen.mypage.BetrayBackup
import com.example.wowagoodsproject.screen.mypage.FanGoodsBackup
import com.example.wowagoodsproject.screen.mypage.OfficialGoodsBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 위시 표시(3.6): 상태와 따로 둔 칸. 백업 쓰기·읽기와 옛 상태 값 "WISH" 받기 */
class WishTest {

    @Test
    fun 공식_백업은_위시를_켠_굿즈만_적고_되살린다() {
        val wished = GoodsEntity(goodsUid = 1, goodsSeries = "S", goodsStatus = "NOT_GOTTEN", goodsIsWish = true)
        val b = OfficialGoodsBackup.of(wished)
        assertEquals(true, b.goodsIsWish)
        assertNull(OfficialGoodsBackup.of(wished.copy(goodsIsWish = false)).goodsIsWish)

        val restored = b.applyTo(GoodsEntity(goodsUid = 1, goodsSeries = "S"))
        assertEquals("NOT_GOTTEN", restored.goodsStatus)
        assertTrue(restored.goodsIsWish)
    }

    @Test
    fun 보유와_위시가_겹친_백업은_보유만_복원한다() {
        val official = OfficialGoodsBackup(goodsSeries = "S", goodsStatus = "GOTTEN", goodsIsWish = true)
        val fan = FanGoodsBackup(fanGoodsStatus = "GOTTEN", fanGoodsIsWish = true)
        val betray = BetrayBackup.BetrayGoodsBackup(genreId = 1, goodsStatus = "GOTTEN", goodsIsWish = true)
        assertFalse(official.restoredWish)
        listOf(official.applyTo(GoodsEntity(goodsUid = 1)), fan.toEntity(""), betray.toEntity("")).forEach {
            assertEquals(GoodsStatus.GOTTEN, it.status)
            assertFalse(it.isWish)
        }
    }

    @Test
    fun 위시만_켠_미보유_줄도_되살릴_줄로_본다() {
        val b = OfficialGoodsBackup(goodsSeries = "S", goodsStatus = "NOT_GOTTEN", goodsIsWish = true)
        assertTrue(b.isOwned)
        assertFalse(OfficialGoodsBackup(goodsSeries = "S", goodsStatus = "NOT_GOTTEN").isOwned)
    }

    @Test
    fun 옛_상태_값_WISH_는_미보유와_위시로_받는다() {
        val b = OfficialGoodsBackup(goodsSeries = "S", goodsStatus = LEGACY_WISH_STATUS)
        assertEquals(GoodsStatus.NOT_GOTTEN, b.restoredStatus)
        assertTrue(b.restoredWish)
        assertTrue(b.isOwned)
        val g = b.applyTo(GoodsEntity(goodsUid = 1, goodsSeries = "S"))
        assertEquals("NOT_GOTTEN", g.goodsStatus)
        assertTrue(g.goodsIsWish)

        val fan = FanGoodsBackup(fanGoodsStatus = LEGACY_WISH_STATUS).toEntity("")
        assertEquals("NOT_GOTTEN", fan.fanGoodsStatus)
        assertTrue(fan.fanGoodsIsWish)

        val betray = BetrayBackup.BetrayGoodsBackup(genreId = 1, goodsStatus = LEGACY_WISH_STATUS).toEntity("")
        assertEquals("NOT_GOTTEN", betray.goodsStatus)
        assertTrue(betray.goodsIsWish)
    }

    @Test
    fun 배신_백업도_위시를_적고_읽는다() {
        val entity = com.example.wowagoodsproject.db.betray.BetrayGoodsEntity(goodsId = 3, genreId = 1, goodsStatus = "PENDING", goodsIsWish = true)
        val backup = BetrayBackup.of(emptyList(), listOf(entity), emptyList()).goods!!.single()!!
        assertEquals(true, backup.goodsIsWish)
        val back = backup.toEntity("")
        assertEquals("PENDING", back.goodsStatus)
        assertTrue(back.goodsIsWish)
    }

    @Test
    fun 변경된_굿즈_기록에는_위시만_켠_미보유를_WISH_로_남긴다() {
        assertEquals(LEGACY_WISH_STATUS, recordStatusOf("NOT_GOTTEN", true))
        assertEquals("GOTTEN", recordStatusOf("GOTTEN", true))
        assertEquals("NOT_GOTTEN", recordStatusOf("NOT_GOTTEN", false))
    }

    @Test
    fun 수집_안_함도_켠_굿즈만_적고_되살리며_상태_칸에는_옛_앱이_아는_값만_적는다() {
        val ex = GoodsEntity(goodsUid = 1, goodsSeries = "S", goodsStatus = "NOT_GOTTEN", goodsIsExcluded = true)
        val b = OfficialGoodsBackup.of(ex)
        assertEquals(true, b.goodsIsExcluded)
        assertEquals("NOT_GOTTEN", b.goodsStatus) // 3.5 이하 앱·웹은 미보유로 읽는다
        assertTrue(b.isOwned)
        assertNull(OfficialGoodsBackup.of(ex.copy(goodsIsExcluded = false)).goodsIsExcluded)
        val restored = b.applyTo(GoodsEntity(goodsUid = 1, goodsSeries = "S"))
        assertEquals("NOT_GOTTEN", restored.goodsStatus)
        assertTrue(restored.goodsIsExcluded)
    }

    @Test
    fun 옛_상태_값_EXCLUDED_는_미보유와_수집_안_함으로_받는다() {
        val b = OfficialGoodsBackup(goodsSeries = "S", goodsStatus = LEGACY_EXCLUDED_STATUS)
        assertEquals(GoodsStatus.NOT_GOTTEN, b.restoredStatus)
        assertTrue(b.isOwned)
        val g = b.applyTo(GoodsEntity(goodsUid = 1, goodsSeries = "S"))
        assertEquals(listOf("NOT_GOTTEN", "true", "false"), listOf(g.goodsStatus, "${g.goodsIsExcluded}", "${g.goodsIsWish}"))

        val fan = FanGoodsBackup(fanGoodsStatus = LEGACY_EXCLUDED_STATUS).toEntity("")
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(fan.fanGoodsStatus, "${fan.fanGoodsIsExcluded}"))

        val betray = BetrayBackup.BetrayGoodsBackup(genreId = 1, goodsStatus = LEGACY_EXCLUDED_STATUS).toEntity("")
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(betray.goodsStatus, "${betray.goodsIsExcluded}"))
    }

    @Test
    fun 보유인데_수집_안_함이_켜진_줄은_수집_안_함을_버리고_위시와_함께_켜진_줄은_수집_안_함만_남긴다() {
        val g = OfficialGoodsBackup(goodsSeries = "S", goodsStatus = "GOTTEN", goodsIsExcluded = true)
            .applyTo(GoodsEntity(goodsUid = 1, goodsSeries = "S"))
        assertEquals(listOf("GOTTEN", "false"), listOf(g.goodsStatus, "${g.goodsIsExcluded}"))
        val both = OfficialGoodsBackup(goodsSeries = "S", goodsStatus = "NOT_GOTTEN", goodsIsWish = true, goodsIsExcluded = true)
            .applyTo(GoodsEntity(goodsUid = 1, goodsSeries = "S"))
        assertEquals(listOf("true", "false"), listOf("${both.goodsIsExcluded}", "${both.goodsIsWish}"))
    }

    @Test
    fun 배신_백업도_수집_안_함을_적고_읽는다() {
        val entity = com.example.wowagoodsproject.db.betray.BetrayGoodsEntity(goodsId = 3, genreId = 1, goodsStatus = "NOT_GOTTEN", goodsIsExcluded = true)
        val backup = BetrayBackup.of(emptyList(), listOf(entity), emptyList()).goods!!.single()!!
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(backup.goodsStatus, "${backup.goodsIsExcluded}"))
        assertTrue(backup.toEntity("").goodsIsExcluded)
    }
}
