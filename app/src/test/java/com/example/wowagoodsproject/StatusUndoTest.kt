package com.example.wowagoodsproject

import android.app.Application
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.PurchaseInfo
import com.example.wowagoodsproject.component.StatusUndo
import com.example.wowagoodsproject.component.charaCollection
import com.example.wowagoodsproject.component.undoableStatusChange
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.betray.toggleGotten
import com.example.wowagoodsproject.db.betray.setWish
import com.example.wowagoodsproject.db.fan.toggleGotten
import com.example.wowagoodsproject.db.fan.setWish
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.fan.applyStatus
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.applyStatus
import com.example.wowagoodsproject.db.official.savePending
import com.example.wowagoodsproject.db.official.setQuantity
import com.example.wowagoodsproject.db.official.setStatus
import com.example.wowagoodsproject.db.official.setExcluded
import com.example.wowagoodsproject.db.official.setWish
import com.example.wowagoodsproject.db.official.toggleGotten
import com.example.wowagoodsproject.db.writeGoodsStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 3.6 위시 표시·수집제외 상태와 '되돌리기' 스낵바를 실제 DB 로 돌려 본다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class StatusUndoTest {

    private val dao get() = App.database.goodsDao()
    private val fanDao get() = App.fanDatabase.fanGoodsDao()

    @Before
    fun setUp() = runBlocking {
        TestDb.setUp()
        listOf(
            GoodsEntity(goodsUid = 1, goodsSeries = "S", goodsChara = "A", goodsCategory = CATEGORY_SET, goodsMemo = "세트1"),
            GoodsEntity(goodsUid = 2, goodsSeries = "S", goodsChara = "A", goodsCategory = "배지", goodsMemo = "세트1"),
            GoodsEntity(goodsUid = 3, goodsSeries = "S", goodsChara = "B", goodsCategory = "배지", goodsMemo = "세트1"),
            GoodsEntity(goodsUid = 4, goodsSeries = "S", goodsChara = "A", goodsCategory = "인형", goodsMemo = "")
        ).forEach { dao.insert(it) }
        fanDao.insert(FanGoodsEntity(fanGoodsSeries = "F", fanGoodsChara = "A", fanGoodsCategory = "배지"))
        StatusUndo.current.value?.let { StatusUndo.expire(it) }
        Unit
    }

    @After
    fun tearDown() = TestDb.tearDown()

    private suspend fun g(uid: Int) = dao.getAll().single { it.goodsUid == uid }

    @Test
    fun 보유를_되돌리면_수량과_구매_정보까지_그대로_돌아온다() = runBlocking {
        val id = g(4).goodsUid
        dao.savePending(id, PurchaseInfo(purchaseStore = "샵", purchaseDate = "2026-01-01"))
        dao.setQuantity(id, 3)
        val before = g(4)

        dao.setStatus(id, GoodsStatus.NOT_GOTTEN)
        assertEquals(1, g(4).goodsQuantity)
        val event = StatusUndo.current.value
        assertNotNull(event)
        assertEquals("미보유로 바꿨습니다", event!!.message)

        StatusUndo.undoNow(event)
        assertEquals(before, g(4))
        assertNull(StatusUndo.current.value)
    }

    @Test
    fun 구매_정보만_고친_저장은_스낵바를_띄우지_않는다() = runBlocking {
        val id = g(4).goodsUid
        dao.savePending(id, PurchaseInfo(purchaseStore = "샵"))
        StatusUndo.current.value?.let { StatusUndo.expire(it) }
        dao.savePending(id, PurchaseInfo(purchaseStore = "다른 샵"))
        assertNull(StatusUndo.current.value)
    }

    @Test
    fun 구성품을_되돌리면_따라_바뀐_세트도_돌아온다() = runBlocking {
        dao.toggleGotten(g(2).goodsUid)
        dao.toggleGotten(g(3).goodsUid)
        assertEquals("GOTTEN", g(1).goodsStatus)
        val event = StatusUndo.current.value!!
        StatusUndo.undoNow(event)
        assertEquals("NOT_GOTTEN", g(3).goodsStatus)
        assertEquals("NOT_GOTTEN", g(1).goodsStatus)
        assertEquals("GOTTEN", g(2).goodsStatus) // 앞의 변경은 그대로
    }

    @Test
    fun 공식과_2차창작을_함께_바꾸면_스낵바는_하나로_모두_되돌린다() = runBlocking {
        val fanId = fanDao.getAll().single().fanGoodsId
        undoableStatusChange(GoodsStatus.GOTTEN, 2) {
            dao.applyStatus(listOf(g(4).goodsUid), GoodsStatus.GOTTEN)
            fanDao.applyStatus(listOf(fanId), GoodsStatus.GOTTEN)
        }
        val event = StatusUndo.current.value!!
        assertEquals("2개를 보유로 바꿨습니다", event.message)
        assertEquals("GOTTEN", g(4).goodsStatus)
        assertEquals("GOTTEN", fanDao.getById(fanId)!!.fanGoodsStatus)

        StatusUndo.undoNow(event)
        assertEquals("NOT_GOTTEN", g(4).goodsStatus)
        assertEquals("NOT_GOTTEN", fanDao.getById(fanId)!!.fanGoodsStatus)
    }

    @Test
    fun 비공식과_배신도_보유로_되돌리면_위시가_꺼진다() = runBlocking {
        val fanId = fanDao.getAll().single().fanGoodsId
        fanDao.toggleGotten(fanId)
        fanDao.toggleGotten(fanId)
        fanDao.setWish(fanId, true)
        assertEquals(true, fanDao.getById(fanId)!!.isWish)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(GoodsStatus.GOTTEN, fanDao.getById(fanId)!!.status)
        assertEquals(false, fanDao.getById(fanId)!!.isWish)

        val betray = App.betrayDatabase.betrayDao()
        val id = betray.insertGoods(BetrayGoodsEntity(genreId = 1)).toInt()
        betray.toggleGotten(id)
        betray.toggleGotten(id)
        betray.setWish(id, true)
        assertEquals(true, betray.goodsById(id)!!.isWish)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(GoodsStatus.GOTTEN, betray.goodsById(id)!!.status)
        assertEquals(false, betray.goodsById(id)!!.isWish)
    }

    @Test
    fun 배신_굿즈도_되돌린다() = runBlocking {
        val betray = App.betrayDatabase.betrayDao()
        val id = betray.insertGoods(BetrayGoodsEntity(genreId = 1, goodsChara = "X")).toInt()
        betray.toggleGotten(id)
        assertEquals("GOTTEN", betray.goodsById(id)!!.goodsStatus)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals("NOT_GOTTEN", betray.goodsById(id)!!.goodsStatus)
    }

    @Test
    fun 수집_안_함은_수집률_분모에서_빠진다() = runBlocking {
        writeGoodsStatus(g(2), GoodsStatus.GOTTEN)
        dao.setExcluded(g(4).goodsUid, true)
        // 캐릭터 A: 배지(보유) + 인형(수집제외) → 1 / 1
        assertEquals(1 to 1, charaCollection(dao.getAll())["A"])
        // 위시를 켜면 수집제외는 꺼진다
        dao.setWish(g(4).goodsUid, true)
        assertEquals(false, g(4).goodsIsExcluded)
        // 위시를 켠 미보유는 미보유로 센다 → 1 / 2
        assertEquals(1 to 2, charaCollection(dao.getAll())["A"])
    }

    @Test
    fun 수집_안_함_구성품은_빼고_나머지를_모두_모으면_세트가_보유가_된다() = runBlocking {
        dao.setExcluded(g(3).goodsUid, true)
        writeGoodsStatus(g(2), GoodsStatus.GOTTEN)
        assertEquals("GOTTEN", g(1).goodsStatus)
        // 수집제외를 끄면 그 구성품이 다시 세져 세트는 미보유로 돌아간다
        dao.setExcluded(g(3).goodsUid, false)
        assertEquals("NOT_GOTTEN", g(1).goodsStatus)
    }

    @Test
    fun 수집_안_함은_미보유일_때만_켜지고_보유로_바꾸면_꺼진다() = runBlocking {
        val id = g(4).goodsUid
        writeGoodsStatus(g(4), GoodsStatus.GOTTEN)
        dao.setExcluded(id, true)
        assertEquals(false, g(4).goodsIsExcluded) // 보유인 굿즈는 켜지지 않는다
        writeGoodsStatus(g(4), GoodsStatus.NOT_GOTTEN)
        dao.setExcluded(id, true)
        assertEquals(true, g(4).goodsIsExcluded)
        assertEquals("NOT_GOTTEN", g(4).goodsStatus)
        writeGoodsStatus(g(4), GoodsStatus.PENDING)
        assertEquals(false, g(4).goodsIsExcluded) // 미보유가 아니게 되면 꺼진다
    }

    @Test
    fun 세트_보유시_위시를_끄고_되돌리면_복구한다() = runBlocking {
        dao.setWish(g(1).goodsUid, true)
        writeGoodsStatus(g(2), GoodsStatus.GOTTEN)
        assertEquals("NOT_GOTTEN", g(1).goodsStatus)
        writeGoodsStatus(g(3), GoodsStatus.GOTTEN)
        assertEquals("GOTTEN", g(1).goodsStatus)
        assertEquals(false, g(1).goodsIsWish)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(true, g(1).goodsIsWish)
    }

    @Test
    fun 보유는_위시를_거부하고_수량과_스낵바는_그대로다() = runBlocking {
        val id = g(4).goodsUid
        dao.setStatus(id, GoodsStatus.GOTTEN)
        dao.setQuantity(id, 4)
        StatusUndo.current.value?.let { StatusUndo.expire(it) }
        dao.setWish(id, true)
        assertEquals(listOf("GOTTEN", "4", "false"), g(4).let { listOf(it.goodsStatus, "${it.goodsQuantity}", "${it.goodsIsWish}") })
        assertNull(StatusUndo.current.value)
        dao.setWish(id, false)
        assertEquals(false, g(4).goodsIsWish)
    }
}
