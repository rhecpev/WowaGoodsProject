package com.example.wowagoodsproject

import android.app.Application
import com.example.wowagoodsproject.component.MAX_GOODS_QUANTITY
import com.example.wowagoodsproject.db.changed.ChangedGoodsEntity
import com.example.wowagoodsproject.db.changed.PurchaseHistErrorEntity
import com.example.wowagoodsproject.db.changed.connectChangedGoods
import com.example.wowagoodsproject.db.official.finishOrder
import com.example.wowagoodsproject.db.official.shipOrder
import com.example.wowagoodsproject.screen.mypage.pendingEventsByDate
import com.example.wowagoodsproject.db.official.setQuantity
import com.example.wowagoodsproject.db.official.setWish
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.PurchaseInfo
import com.example.wowagoodsproject.component.StatusUndo
import com.example.wowagoodsproject.db.official.GoodsDatabase
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.cancelExtra
import com.example.wowagoodsproject.db.official.receiveExtra
import com.example.wowagoodsproject.db.official.saveExtraPurchase
import com.example.wowagoodsproject.db.official.savePending
import com.example.wowagoodsproject.db.official.setStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 구매예정 표(tb_goods_purchase)와 받은 기록 표(tb_goods_purchase_hist).
 * 구매예정이 받음으로 끝나면 기록으로 옮기고, 취소로 끝나면 남기지 않는다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PurchaseTableTest {

    private val dao get() = App.database.goodsDao()

    @Before
    fun setUp() = runBlocking {
        TestDb.setUp()
        dao.insert(GoodsEntity(goodsUid = 1, goodsSeries = "S", goodsChara = "A", goodsCategory = "인형", goodsPrice = "59위안"))
        dao.insert(GoodsEntity(goodsUid = 2, goodsSeries = "S", goodsChara = "A", goodsCategory = "배지"))
        StatusUndo.current.value?.let { StatusUndo.expire(it) }
        Unit
    }

    @After
    fun tearDown() = TestDb.tearDown()

    private suspend fun g(uid: Int) = dao.getByUid(uid)!!
    private val shop = PurchaseInfo(purchaseStore = "샵", purchaseDate = "2026-12-01", receiveDate = "2026-12-20")

    @Test
    fun 구매예정으로_두면_구매예정_줄이_하나_생기고_굿즈_줄은_미보유다() = runBlocking {
        dao.savePending(1, shop)
        val p = dao.purchasesOf(1).single()
        assertEquals(listOf("샵", "2026-12-01", "2026-12-20", 1), listOf(p.purchaseStore, p.purchaseDate, p.receiveDate, p.quantity))
        assertEquals("PENDING", g(1).goodsStatus)
        assertEquals(p.purchaseId, g(1).goodsPurchaseId)
        // 정보만 고치면 같은 줄을 고친다
        dao.savePending(1, shop.copy(purchaseStore = "다른 샵"))
        assertEquals(listOf(p.purchaseId to "다른 샵"), dao.purchasesOf(1).map { it.purchaseId to it.purchaseStore })
    }

    @Test
    fun 두_주문_중_두번째를_받고_되돌려도_두_주문이_같은_번호로_남는다() = runBlocking {
        dao.savePending(1, shop)
        val changed = App.changedGoodsDatabase.changedGoodsDao()
        val changedId = changed.insert(ChangedGoodsEntity(oldStatus = "PENDING")).toInt()
        changed.insertPurchases(listOf(PurchaseHistErrorEntity(
            changedId = changedId, purchaseStore = "다른 매장", receiveDate = "2026-12-15"
        )))
        connectChangedGoods(changedId, 1)
        val secondOrder = dao.purchasesOf(1).last()
        dao.shipOrder(secondOrder.purchaseId, "2026-12-08")
        val original = dao.purchasesOf(1)
        assertEquals(listOf("", "2026-12-08"), original.map { it.shippingDate })
        val orders = dao.pendingOrdersFlow().first()
        val dates = pendingEventsByDate(orders)
        assertEquals("샵", dates.getValue("2026-12-20").single().goods.purchaseStore)
        assertEquals("다른 매장", dates.getValue("2026-12-15").single().goods.purchaseStore)
        dao.finishOrder(orders.first(), GoodsStatus.GOTTEN)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(original, dao.purchasesOf(1))
        assertTrue(dao.histOf(1).isEmpty())
        dao.finishOrder(orders.last(), GoodsStatus.GOTTEN)
        assertEquals(listOf(original.first()), dao.purchasesOf(1))
        assertEquals("다른 매장", dao.histOf(1).single().purchaseStore)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(original, dao.purchasesOf(1))
        assertTrue(dao.histOf(1).isEmpty())
    }

    @Test
    fun 보유에서_구매예정으로_바꾼_뒤_되돌리면_수령_기록을_남기지_않는다() = runBlocking {
        dao.setStatus(1, GoodsStatus.GOTTEN)
        dao.savePending(1, shop)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(GoodsStatus.GOTTEN, g(1).status)
        assertTrue(dao.purchasesOf(1).isEmpty())
        assertTrue(dao.histOf(1).isEmpty())
    }

    @Test
    fun 보유_기록을_구매예정에_연결하면_주문은_추가_구매로_남는다() = runBlocking {
        dao.savePending(1, shop)
        val original = dao.purchasesOf(1).single()
        val changedId = App.changedGoodsDatabase.changedGoodsDao()
            .insert(ChangedGoodsEntity(oldStatus = "GOTTEN", oldQuantity = 2)).toInt()
        connectChangedGoods(changedId, 1)
        assertEquals(2, g(1).quantity)
        assertEquals(listOf(original), dao.purchasesOf(1))
        assertTrue(dao.histOf(1).isEmpty())
    }

    @Test
    fun 보유_한도에서_받아도_수령_기록을_남기고_되돌릴_수_있다() = runBlocking {
        dao.setStatus(1, GoodsStatus.GOTTEN)
        dao.setQuantity(1, MAX_GOODS_QUANTITY)
        dao.saveExtraPurchase(1, shop)
        val original = dao.purchasesOf(1).single()
        dao.receiveExtra(1)
        assertTrue(dao.purchasesOf(1).isEmpty())
        assertEquals(original.purchaseId, dao.histOf(1).single().purchaseId)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(listOf(original), dao.purchasesOf(1))
        assertTrue(dao.histOf(1).isEmpty())
    }

    @Test
    fun 보유로_되돌리면_미보유일_때_켠_위시를_끈다() = runBlocking {
        dao.setStatus(1, GoodsStatus.GOTTEN)
        dao.setStatus(1, GoodsStatus.NOT_GOTTEN)
        dao.setWish(1, true)
        assertTrue(g(1).isWish)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(GoodsStatus.GOTTEN, g(1).status)
        assertEquals(false, g(1).isWish)
    }

    @Test
    fun 상태를_되돌려도_그_뒤에_켠_위시는_남는다() = runBlocking {
        dao.setStatus(1, GoodsStatus.PENDING)
        dao.setWish(1, true)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(GoodsStatus.NOT_GOTTEN, g(1).status)
        assertTrue(g(1).isWish)
    }

    @Test
    fun 받으면_받은_기록으로_옮기고_구매예정_줄은_지운다() = runBlocking {
        dao.savePending(1, shop)
        dao.setStatus(1, GoodsStatus.GOTTEN)
        assertTrue(dao.purchasesOf(1).isEmpty())
        val h = dao.histOf(1).single()
        assertEquals(listOf("샵", "2026-12-01", "인형", "59위안", 1), listOf(h.purchaseStore, h.purchaseDate, h.goodsCategory, h.goodsPrice, h.quantity))
        assertTrue(h.receivedDate.isNotEmpty())
        assertEquals(listOf("GOTTEN", 1), g(1).let { listOf(it.goodsStatus, it.goodsQuantity) })
    }

    @Test
    fun 취소하면_기록을_남기지_않는다() = runBlocking {
        dao.savePending(1, shop)
        dao.setStatus(1, GoodsStatus.NOT_GOTTEN)
        assertTrue(dao.purchasesOf(1).isEmpty())
        assertTrue(dao.histOf(1).isEmpty())
    }

    @Test
    fun 받은_것을_되돌리면_같은_번호의_구매예정으로_돌아오고_기록에서_빠진다() = runBlocking {
        dao.savePending(1, shop)
        val id = dao.purchasesOf(1).single().purchaseId
        StatusUndo.current.value?.let { StatusUndo.expire(it) }
        dao.setStatus(1, GoodsStatus.GOTTEN)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(listOf(id to "샵"), dao.purchasesOf(1).map { it.purchaseId to it.purchaseStore })
        assertTrue(dao.histOf(1).isEmpty())
        assertEquals("PENDING", g(1).goodsStatus)
    }

    @Test
    fun 취소한_것을_되돌려도_같은_번호로_돌아온다() = runBlocking {
        dao.savePending(1, shop)
        val id = dao.purchasesOf(1).single().purchaseId
        StatusUndo.current.value?.let { StatusUndo.expire(it) }
        dao.setStatus(1, GoodsStatus.NOT_GOTTEN)
        StatusUndo.undoNow(StatusUndo.current.value!!)
        assertEquals(listOf(id), dao.purchasesOf(1).map { it.purchaseId })
    }

    @Test
    fun 추가_구매는_보유인_채로_구매예정_줄을_넣고_받으면_수량에_더하고_기록으로_옮긴다() = runBlocking {
        dao.setStatus(1, GoodsStatus.GOTTEN)
        dao.saveExtraPurchase(1, shop)
        assertEquals(listOf("GOTTEN", 1, 1), g(1).let { listOf(it.goodsStatus, it.goodsQuantity, it.goodsExtraQuantity) })
        assertEquals(1, dao.purchasesOf(1).size)
        dao.receiveExtra(1)
        assertEquals(listOf("GOTTEN", 2, 0), g(1).let { listOf(it.goodsStatus, it.goodsQuantity, it.goodsExtraQuantity) })
        assertTrue(dao.purchasesOf(1).isEmpty())
        assertEquals(listOf("샵"), dao.histOf(1).map { it.purchaseStore })
    }

    @Test
    fun 추가_구매를_취소하면_보유는_그대로고_기록은_없다() = runBlocking {
        dao.setStatus(1, GoodsStatus.GOTTEN)
        dao.saveExtraPurchase(1, shop)
        dao.cancelExtra(1)
        assertEquals(listOf("GOTTEN", 1, 0), g(1).let { listOf(it.goodsStatus, it.goodsQuantity, it.goodsExtraQuantity) })
        assertTrue(dao.purchasesOf(1).isEmpty())
        assertTrue(dao.histOf(1).isEmpty())
    }

    @Test
    fun 굿즈를_지우면_구매예정은_함께_지워지고_받은_기록은_남는다() = runBlocking {
        dao.savePending(1, shop)
        dao.setStatus(1, GoodsStatus.GOTTEN)
        dao.savePending(2, shop)
        dao.delete(g(1))
        dao.delete(g(2))
        assertTrue(dao.allPurchases().isEmpty())
        assertEquals(listOf(1), dao.allHist().map { it.goodsUid })
    }

    @Test
    fun 임시_번호_굿즈가_진짜_번호를_받으면_구매예정과_기록이_따라간다() = runBlocking {
        dao.insert(GoodsEntity(goodsUid = -7, goodsSeries = "S", goodsCategory = "엽서", goodsStatus = "PENDING", goodsPurchaseStore = "샵"))
        dao.insertHist(com.example.wowagoodsproject.db.official.GoodsPurchaseHistEntity(goodsUid = -7, purchaseStore = "옛 샵"))
        dao.rekey(-7, 700)
        assertEquals(listOf("샵"), dao.purchasesOf(700).map { it.purchaseStore })
        assertEquals(listOf("옛 샵"), dao.histOf(700).map { it.purchaseStore })
        assertEquals("PENDING", g(700).goodsStatus)
    }

    @Test
    fun 굿즈_줄과_구매예정_줄을_한_번에_읽는다() = runBlocking {
        dao.savePending(2, shop)
        val byUid = dao.getAll().associateBy { it.goodsUid }
        assertEquals("NOT_GOTTEN", byUid.getValue(1).goodsStatus)
        assertEquals(listOf("PENDING", "샵"), byUid.getValue(2).let { listOf(it.goodsStatus, it.goodsPurchaseStore) })
        assertEquals(listOf("샵"), dao.purchaseStores())
    }

    @Test
    fun DB_14에서_15로_올리면_구매예정과_추가_구매는_구매예정_줄로_보유_구매_정보는_받은_기록으로_옮긴다() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cols = "goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsUid, goodsExtraQuantity, goodsCategoryTr, goodsMemoTr, goodsPriceTr, goodsIsWish, goodsIsExcluded"
        MigrationSchema.create(context, "g14", GoodsDatabase::class.java, 14,
            "INSERT INTO tb_goods ($cols) VALUES ('','S','59위안','A','인형',0,'PENDING','','','2026-11-01','타오바오','2026-12-24',3,'2026-12-01',1,0,'','','',1,0)",
            "INSERT INTO tb_goods ($cols) VALUES ('','S','','A','배지',1,'GOTTEN','','','2026-11-02','공식몰','',2,'2026-12-02',2,4,'','','',0,0)",
            "INSERT INTO tb_goods ($cols) VALUES ('','S','10위안','A','엽서',1,'GOTTEN','','단품','2025-01-01','매장','',5,'',3,0,'','','',0,0)",
            "INSERT INTO tb_goods ($cols) VALUES ('','S','','A','키링',0,'NOT_GOTTEN','','','','','',1,'',4,0,'','','',0,1)")
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "g14")
            .addMigrations(GoodsDatabase.MIGRATION_14_15, GoodsDatabase.MIGRATION_15_16).build()
        val d = db.goodsDao()
        val all = d.getAll().associateBy { it.goodsUid }
        val pending = all.getValue(1)
        assertEquals(listOf("PENDING", 3, "타오바오", "2026-11-01", "2026-12-24", "2026-12-01", true),
            listOf(pending.goodsStatus, pending.goodsQuantity, pending.goodsPurchaseStore, pending.goodsPurchaseDate, pending.goodsReceiveDate, pending.goodsShippingDate, pending.goodsIsWish))
        val extra = all.getValue(2)
        assertEquals(listOf("GOTTEN", 2, 4, "공식몰", "2026-12-02"),
            listOf(extra.goodsStatus, extra.goodsQuantity, extra.goodsExtraQuantity, extra.goodsPurchaseStore, extra.goodsShippingDate))
        val owned = all.getValue(3)
        assertEquals(listOf("GOTTEN", 5, ""), listOf(owned.goodsStatus, owned.goodsQuantity, owned.goodsPurchaseStore))
        val h = d.histOf(3).single()
        assertEquals(listOf("매장", "2025-01-01", 5, "엽서", "단품", ""), listOf(h.purchaseStore, h.purchaseDate, h.quantity, h.goodsCategory, h.goodsMemo, h.receivedDate))
        assertEquals(true, all.getValue(4).goodsIsExcluded)
        assertEquals(2, d.allPurchases().size)
        db.close()
    }

    @Test
    fun 이차창작_DB_12에서_13_배신_DB_8에서_9로_올려도_같은_규칙으로_옮기고_지운_번호는_다시_쓰지_않는다() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val fcols = "fanGoodsId, fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, fanGoodsIsGotten, fanGoodsStatus, fanGoodsMemo, fanGoodsPurchaseDate, fanGoodsPurchaseStore, fanGoodsReceiveDate, fanGoodsQuantity, fanGoodsShippingDate, fanGoodsExtraQuantity, fanGoodsIsWish, fanGoodsIsExcluded"
        MigrationSchema.create(context, "f12", com.example.wowagoodsproject.db.fan.FanGoodsDatabase::class.java, 12,
            "INSERT INTO tb_fan_goods ($fcols) VALUES (3,'','c1','','A','키링','',0,'PENDING','','2026-11-01','부스','',2,'2026-11-20',0,0,0)",
            "INSERT INTO tb_fan_goods ($fcols) VALUES (5,'','c1','','A','엽서','',1,'GOTTEN','','2026-01-01','통판','',1,'',0,0,0)",
            "INSERT INTO tb_fan_goods ($fcols) VALUES (9,'','c1','','A','부채','',0,'NOT_GOTTEN','','','','',1,'',0,0,0)",
            "DELETE FROM tb_fan_goods WHERE fanGoodsId = 9") // 마지막 번호를 지운 상태
        val fdb = Room.databaseBuilder(context, com.example.wowagoodsproject.db.fan.FanGoodsDatabase::class.java, "f12")
            .addMigrations(com.example.wowagoodsproject.db.fan.FanGoodsDatabase.MIGRATION_12_13).build()
        val fd = fdb.fanGoodsDao()
        val f = fd.getAll().associateBy { it.fanGoodsId }
        assertEquals(listOf("PENDING", 2, "부스", "2026-11-20"), f.getValue(3).let { listOf(it.fanGoodsStatus, it.fanGoodsQuantity, it.fanGoodsPurchaseStore, it.fanGoodsShippingDate) })
        assertEquals(listOf("통판"), fd.histOf(5).map { it.purchaseStore })
        val newId = fd.insert(com.example.wowagoodsproject.db.fan.FanGoodsEntity(fanGoodsSeries = "c2"))
        assertEquals(10L, newId) // 지운 9번을 다시 쓰지 않는다
        fdb.close()

        val bcols = "goodsId, genreId, goodsKind, goodsRegDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsImgPath, goodsStatus, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsExtraQuantity, goodsIsWish, goodsIsExcluded"
        val cls = com.example.wowagoodsproject.db.betray.BetrayDatabase::class.java
        MigrationSchema.create(context, "b8", cls, 8,
            "INSERT INTO tb_betray_genre (genreId, genreNm, genreOrder, genreImgPath, genreIconPath) VALUES (1,'원신',1,'','')",
            "INSERT INTO tb_betray_goods ($bcols) VALUES (4,1,'OFFICIAL','','s','','x','인형','','GOTTEN','','2026-10-01','미호요몰','',2,'2026-10-05',1,0,0)",
            "INSERT INTO tb_betray_goods ($bcols) VALUES (6,1,'FAN','','s','','x','키링','','GOTTEN','','2026-02-01','통판','',1,'',0,0,0)")
        val bdb = Room.databaseBuilder(context, cls, "b8").addMigrations(com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_8_9).build()
        val bd = bdb.betrayDao()
        val b = bd.allGoods().associateBy { it.goodsId }
        assertEquals(listOf("GOTTEN", 2, 1, "미호요몰"), b.getValue(4).let { listOf(it.goodsStatus, it.goodsQuantity, it.goodsExtraQuantity, it.goodsPurchaseStore) })
        assertEquals(listOf("통판" to 1), bd.histOf(6).map { it.purchaseStore to it.genreId })
        bdb.close()
    }

    @Test
    fun 변경된_굿즈_DB_4에서_5로_올리면_되돌리지_않은_구매_정보를_hist_error로_옮긴다() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cls = com.example.wowagoodsproject.db.changed.ChangedGoodsDatabase::class.java
        val cols = "changedId, changedTime, oldSeries, oldChara, oldCategory, oldPrice, oldMemo, oldUrl, oldStatus, newSeries, newChara, newCategory, newPrice, newMemo, newUrl, changedDetail, oldQuantity, oldPurchaseStore, oldPurchaseDate, oldReceiveDate, oldShippingDate, isRestored, statusKept, newUid, isChecked"
        MigrationSchema.create(context, "c4", cls, 4,
            "INSERT INTO tb_changed_goods ($cols) VALUES (1,1,'s','a','인형','','','','PENDING','','','','','','','',3,'부스','2026-01-01','','2026-01-05',0,0,0,0)",
            "INSERT INTO tb_changed_goods ($cols) VALUES (2,1,'s','a','키링','','','','GOTTEN','','','','','','','',2,'매장','2025-01-01','',  '',0,0,0,0)",
            "INSERT INTO tb_changed_goods ($cols) VALUES (3,1,'s','a','부채','','','','PENDING','','','','','','','',1,'샵','','','',1,0,0,1)",
            "INSERT INTO tb_changed_goods ($cols) VALUES (4,1,'s','a','컵','','','','GOTTEN','','','','','','','',1,'','','','',0,0,0,0)")
        val db = androidx.room.Room.databaseBuilder(context, cls, "c4")
            .addMigrations(com.example.wowagoodsproject.db.changed.ChangedGoodsDatabase.MIGRATION_4_5, com.example.wowagoodsproject.db.changed.ChangedGoodsDatabase.MIGRATION_5_6).build()
        val dao = db.changedGoodsDao()
        val rows = dao.allPurchases().map { listOf(it.changedId, it.purchaseStore, it.quantity, it.isReceived, it.shippingDate) }
        // 1: 구매예정 → 구매예정, 2: 구매 정보 있는 보유 → 받은 구매, 3: 이미 되돌림 → 없음, 4: 정보 없는 보유 → 없음
        assertEquals(listOf(listOf(1, "부스", 3, false, "2026-01-05"), listOf(2, "매장", 2, true, "")), rows)
        assertEquals(listOf(1, 2, 1, 1), dao.getAllFlow().first().sortedBy { it.changedId }.map { it.oldQuantity })
        assertEquals(5L, dao.insert(com.example.wowagoodsproject.db.changed.ChangedGoodsEntity()))
        db.close()
    }
}
