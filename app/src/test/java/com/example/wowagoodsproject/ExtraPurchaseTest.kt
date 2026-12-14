package com.example.wowagoodsproject

import android.app.Application
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.PurchaseInfo
import com.example.wowagoodsproject.component.isPendingPurchase
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.cancelExtra
import com.example.wowagoodsproject.db.official.receiveExtra
import com.example.wowagoodsproject.db.official.saveExtraPurchase
import com.example.wowagoodsproject.db.official.setExtraQuantity
import com.example.wowagoodsproject.db.official.setQuantity
import com.example.wowagoodsproject.db.official.setShipping
import com.example.wowagoodsproject.db.official.setStatus
import com.example.wowagoodsproject.screen.mypage.FanGoodsBackup
import com.example.wowagoodsproject.screen.mypage.OfficialGoodsBackup
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 3.6 추가 구매: 보유 굿즈를 더 사기로 한 것 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ExtraPurchaseTest {

    private val dao get() = App.database.goodsDao()

    @Before
    fun setUp() = runBlocking {
        TestDb.setUp()
        dao.insert(GoodsEntity(goodsUid = 1, goodsSeries = "S", goodsChara = "A", goodsCategory = "인형"))
        Unit
    }

    @After
    fun tearDown() = TestDb.tearDown()

    private suspend fun g() = dao.getAll().single()

    @Test
    fun 보유가_아니면_추가_구매를_시작하지_않는다() = runBlocking {
        dao.saveExtraPurchase(g().goodsUid, PurchaseInfo(purchaseStore = "샵"))
        assertEquals(0, g().goodsExtraQuantity)
        assertFalse(g().isPendingPurchase)
    }

    @Test
    fun 추가분을_받으면_보유_수량에_더해지고_구매예정에서_빠진다() = runBlocking {
        val id = g().goodsUid
        dao.setStatus(id, GoodsStatus.GOTTEN)
        dao.setQuantity(id, 2)
        dao.saveExtraPurchase(id, PurchaseInfo(purchaseStore = "샵", receiveDate = "2026-12-20"))
        dao.setExtraQuantity(id, 3)
        dao.setShipping(id, "2026-12-11")
        g().let {
            assertEquals(listOf("GOTTEN", 2, 3, "샵", "2026-12-11"), listOf(it.goodsStatus, it.goodsQuantity, it.goodsExtraQuantity, it.goodsPurchaseStore, it.goodsShippingDate))
            assertTrue(it.isPendingPurchase)
        }
        dao.receiveExtra(id)
        g().let {
            assertEquals(listOf("GOTTEN", 5, 0, ""), listOf(it.goodsStatus, it.goodsQuantity, it.goodsExtraQuantity, it.goodsShippingDate))
            assertFalse(it.isPendingPurchase)
        }
    }

    @Test
    fun 추가_구매를_취소하면_보유는_그대로다() = runBlocking {
        val id = g().goodsUid
        dao.setStatus(id, GoodsStatus.GOTTEN)
        dao.saveExtraPurchase(id, PurchaseInfo())
        dao.cancelExtra(id)
        assertEquals(listOf("GOTTEN", 1, 0), listOf(g().goodsStatus, g().goodsQuantity, g().goodsExtraQuantity))
    }

    @Test
    fun 미보유로_바꾸면_추가_구매도_끝난다() = runBlocking {
        val id = g().goodsUid
        dao.setStatus(id, GoodsStatus.GOTTEN)
        dao.saveExtraPurchase(id, PurchaseInfo())
        dao.setShipping(id, "2026-12-11")
        dao.setStatus(id, GoodsStatus.NOT_GOTTEN)
        assertEquals(listOf(0, ""), listOf(g().goodsExtraQuantity, g().goodsShippingDate))
    }

    @Test
    fun 백업에_추가_구매가_남고_되살아난다() = runBlocking {
        val id = g().goodsUid
        dao.setStatus(id, GoodsStatus.GOTTEN)
        dao.saveExtraPurchase(id, PurchaseInfo(purchaseStore = "샵"))
        dao.setExtraQuantity(id, 2)
        dao.setShipping(id, "2026-12-11")
        val json = Gson().toJson(OfficialGoodsBackup.of(g()))
        val restored = Gson().fromJson(json, OfficialGoodsBackup::class.java).applyTo(GoodsEntity(goodsUid = 9))
        assertEquals(listOf("GOTTEN", 2, "샵", "2026-12-11"), listOf(restored.goodsStatus, restored.goodsExtraQuantity, restored.goodsPurchaseStore, restored.goodsShippingDate))

        // 추가 구매가 없으면 칸을 적지 않는다(옛 백업과 같은 모양)
        dao.cancelExtra(id)
        assertFalse(Gson().toJson(OfficialGoodsBackup.of(g())).contains("goodsExtraQuantity"))

        // 2차창작은 굿즈 줄을 그대로 적으므로 칸이 따라온다
        val fan = FanGoodsEntity(fanGoodsStatus = "GOTTEN", fanGoodsIsGotten = true, fanGoodsExtraQuantity = 4)
        val back = Gson().fromJson(Gson().toJson(fan), FanGoodsBackup::class.java).toEntity("")
        assertEquals(4, back.fanGoodsExtraQuantity)
    }
}
