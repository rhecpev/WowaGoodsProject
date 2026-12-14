package com.example.wowagoodsproject

import android.app.Application
import com.example.wowagoodsproject.db.betray.BetrayGenreEntity
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.betray.BetrayGoodsPurchaseEntity
import com.example.wowagoodsproject.db.betray.BetrayGoodsPurchaseHistEntity
import com.example.wowagoodsproject.db.changed.ChangedGoodsEntity
import com.example.wowagoodsproject.db.changed.PurchaseHistErrorEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.fan.FanGoodsPurchaseEntity
import com.example.wowagoodsproject.db.fan.FanGoodsPurchaseHistEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.GoodsPurchaseEntity
import com.example.wowagoodsproject.db.official.GoodsPurchaseHistEntity
import com.example.wowagoodsproject.screen.mypage.BackupZip
import com.google.gson.JsonParser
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
import java.io.File
import java.util.zip.ZipFile

/**
 * 3.6 백업의 구매예정·받은 기록·변경된 굿즈.
 * - 만든 백업을 비운 기기에 불러오면 표의 줄이 모두 그대로 돌아온다.
 * - 같은 백업을 옛 앱(3.5)이 읽는 칸만 보면 지금까지와 같은 값이 들어 있다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PurchaseBackupTest {

    private val goodsDao get() = App.database.goodsDao()
    private val fanDao get() = App.fanDatabase.fanGoodsDao()
    private val betrayDao get() = App.betrayDatabase.betrayDao()
    private val changedDao get() = App.changedGoodsDatabase.changedGoodsDao()
    private lateinit var filesDir: File

    @Before
    fun setUp() = runBlocking {
        TestDb.setUp()
        filesDir = File(TestDb.context.filesDir, "restore").apply { deleteRecursively(); mkdirs() }
        (1..4).forEach {
            goodsDao.insert(GoodsEntity(goodsUid = it, goodsSeries = "1.0버전", goodsChara = "감심", goodsCategory = "굿즈$it", goodsPrice = "${it}0위안"))
        }
    }

    @After
    fun tearDown() = TestDb.tearDown()

    private fun hist(store: String, date: String, received: String) =
        GoodsPurchaseHistEntity(purchaseStore = store, purchaseDate = date, receivedDate = received, quantity = 1)

    /** 굿즈마다 구매예정·받은 기록이 여러 줄이고, 굿즈가 없어진 기록과 변경된 굿즈가 있는 기기 */
    private suspend fun fill() {
        // 1: 구매예정 두 줄, 2: 보유 + 받은 기록 두 줄 + 추가 구매, 3: 받은 기록이 남은 미보유, 99: 굿즈가 없어진 기록
        goodsDao.update(goodsDao.getByUid(1)!!.copy(goodsStatus = "PENDING", goodsQuantity = 2, goodsPurchaseStore = "부스", goodsShippingDate = "2026-12-01"))
        goodsDao.insertPurchase(GoodsPurchaseEntity(goodsUid = 1, purchaseStore = "통판", quantity = 1))
        goodsDao.update(goodsDao.getByUid(2)!!.copy(goodsStatus = "GOTTEN", goodsQuantity = 3))
        goodsDao.insertHist(hist("매장", "2026-01-01", "2026-01-05").copy(goodsUid = 2))
        goodsDao.insertHist(hist("공식몰", "2026-02-01", "2026-02-10").copy(goodsUid = 2))
        goodsDao.insertPurchase(GoodsPurchaseEntity(goodsUid = 2, purchaseStore = "타오바오", quantity = 1))
        goodsDao.insertHist(hist("팝업", "2025-12-01", "").copy(goodsUid = 3))
        goodsDao.insertHist(hist("옛몰", "2025-01-01", "").copy(goodsUid = 99, goodsSeries = "사라진", goodsChara = "감심"))

        val f1 = fanDao.insert(FanGoodsEntity(fanGoodsSeries = "c108", fanGoodsCategory = "키링", fanGoodsStatus = "GOTTEN", fanGoodsQuantity = 2)).toInt()
        fanDao.insertHist(FanGoodsPurchaseHistEntity(fanGoodsId = f1, fanGoodsSeries = "c108", purchaseStore = "부스", quantity = 2))
        fanDao.insertPurchase(FanGoodsPurchaseEntity(fanGoodsId = f1, purchaseStore = "통판", quantity = 1))
        fanDao.insertHist(FanGoodsPurchaseHistEntity(fanGoodsId = 777, fanGoodsSeries = "지운 굿즈", purchaseStore = "행사"))

        betrayDao.insertGenre(BetrayGenreEntity(genreId = 1, genreNm = "원신"))
        val b1 = betrayDao.insertGoods(BetrayGoodsEntity(genreId = 1, goodsCategory = "인형", goodsStatus = "GOTTEN")).toInt()
        betrayDao.insertHist(BetrayGoodsPurchaseHistEntity(goodsId = b1, genreId = 1, goodsCategory = "인형", purchaseStore = "미호요몰"))
        betrayDao.insertPurchase(BetrayGoodsPurchaseEntity(goodsId = b1, purchaseStore = "통판", quantity = 2))
        betrayDao.insertHist(BetrayGoodsPurchaseHistEntity(goodsId = 555, genreId = 1, goodsCategory = "지운 굿즈", purchaseStore = "행사"))

        val c = changedDao.insert(ChangedGoodsEntity(changedId = 7, changedTime = 5L, oldSeries = "사라진", oldStatus = "PENDING", oldUid = 99)).toInt()
        changedDao.insertPurchases(listOf(PurchaseHistErrorEntity(changedId = c, purchaseStore = "부스", quantity = 3)))
    }

    /** 표의 줄(번호 빼고) */
    private suspend fun snapshot(): List<Any> {
        val fanIds = fanDao.getAll().associate { it.fanGoodsId to "${it.fanGoodsSeries}/${it.fanGoodsCategory}" }
        val betrayIds = betrayDao.allGoods().associate { it.goodsId to it.goodsCategory }
        return listOf(
            goodsDao.getAll().sortedBy { it.goodsUid }.map { listOf(it.goodsUid, it.goodsStatus, it.goodsQuantity, it.goodsExtraQuantity) },
            goodsDao.allPurchases().map { it.copy(purchaseId = 0) },
            goodsDao.allHist().map { it.copy(histId = 0, purchaseId = 0) }.sortedBy { it.toString() },
            fanDao.getAll().map { listOf(it.fanGoodsSeries, it.fanGoodsStatus, it.fanGoodsQuantity, it.fanGoodsExtraQuantity) },
            fanDao.allPurchases().map { it.copy(purchaseId = 0, fanGoodsId = 0) to fanIds[it.fanGoodsId] },
            fanDao.allHist().map { it.copy(histId = 0, purchaseId = 0, fanGoodsId = 0) to fanIds[it.fanGoodsId] }.sortedBy { it.toString() },
            betrayDao.allPurchases().map { it.copy(purchaseId = 0, goodsId = 0) to betrayIds[it.goodsId] },
            betrayDao.allHist().map { it.copy(histId = 0, purchaseId = 0, goodsId = 0) to betrayIds[it.goodsId] }.sortedBy { it.toString() },
            changedDao.getAllFlow().first(),
            changedDao.allPurchases().map { it.copy(errorId = 0) }
        )
    }

    private suspend fun wipe() {
        goodsDao.resetAllGotten()
        goodsDao.deleteAllHist()
        fanDao.deleteAll()
        fanDao.deleteAllHist()
        betrayDao.deleteAllGoods()
        betrayDao.deleteAllHist()
        betrayDao.deleteAllGenres()
        changedDao.deleteAll()
    }

    @Test
    fun 만든_백업을_비운_기기에_불러오면_구매예정_받은_기록_변경된_굿즈가_그대로다() = runBlocking {
        fill()
        val before = snapshot()
        val zip = File(TestDb.context.cacheDir, "p.zip").apply { delete() }
        BackupZip.write(zip)
        wipe()
        assertTrue(goodsDao.allHist().isEmpty() && changedDao.getAllFlow().first().isEmpty())
        BackupZip.restore(zip.inputStream(), filesDir)

        val after = snapshot()
        before.zip(after).forEachIndexed { i, (b, a) ->
            // 굿즈가 없어진 2차창작·배신 기록은 번호 없이(0) 돌아온다: 번호는 위에서 이미 0 으로 맞췄다
            assertEquals("표 $i", b, a)
        }
    }

    @Test
    fun 새_백업도_옛_앱이_읽는_칸에는_지금까지와_같은_값이_있다() = runBlocking {
        fill()
        val zip = File(TestDb.context.cacheDir, "old.zip").apply { delete() }
        BackupZip.write(zip)
        val files = ZipFile(zip).use { z -> z.entries().toList().associate { it.name to z.getInputStream(it).bufferedReader().readText() } }

        val official = JsonParser.parseString(files.getValue("official_gotten.json")).asJsonArray.map { it.asJsonObject }
            .associateBy { it["goodsUid"].asInt }
        fun legacy(uid: Int) = official.getValue(uid).let { o ->
            listOf("goodsStatus", "goodsQuantity", "goodsPurchaseStore", "goodsPurchaseDate", "goodsShippingDate", "goodsIsGotten")
                .map { o[it]?.asString }
        }
        // 구매예정: 첫 줄의 구입처·수량·배송 시작일
        assertEquals(listOf("PENDING", "2", "부스", "", "2026-12-01", "false"), legacy(1))
        // 보유 + 추가 구매: 예전처럼 추가 구매 줄의 구입처(옛 앱 규칙)
        assertEquals(listOf("GOTTEN", "3", "타오바오", "", "", "true"), legacy(2))
        assertEquals("1", official.getValue(2)["goodsExtraQuantity"].asString)
        // 받은 기록만 남은 미보유: 구매 정보 없음
        assertEquals(listOf("NOT_GOTTEN", "1", "", "", "", "false"), legacy(3))

        // 2차창작은 3.5 까지 굿즈 줄을 통째로 적었다: 예전 칸이 모두 빈 값 없이 있다
        val fan = JsonParser.parseString(files.getValue("fan_goods.json")).asJsonArray.single().asJsonObject
        listOf("fanGoodsId", "fanGoodsReleaseDate", "fanGoodsSeries", "fanGoodsPrice", "fanGoodsChara", "fanGoodsCategory",
            "fanGoodsImgPath", "fanGoodsIsGotten", "fanGoodsStatus", "fanGoodsMemo", "fanGoodsPurchaseDate", "fanGoodsPurchaseStore",
            "fanGoodsReceiveDate", "fanGoodsQuantity", "fanGoodsShippingDate", "fanGoodsExtraQuantity", "fanGoodsIsWish", "fanGoodsIsExcluded"
        ).forEach { assertTrue(it, fan.has(it) && !fan[it].isJsonNull) }
        assertEquals("통판", fan["fanGoodsPurchaseStore"].asString) // 추가 구매 줄

        // 보유만 있는 굿즈(추가 구매 없음)는 마지막 받은 기록의 구입처를 예전 칸에 적는다
        goodsDao.update(goodsDao.getByUid(2)!!.copy(goodsExtraQuantity = 0))
        BackupZip.write(zip)
        val again = ZipFile(zip).use { z -> z.getInputStream(z.getEntry("official_gotten.json")).bufferedReader().readText() }
        val o2 = JsonParser.parseString(again).asJsonArray.map { it.asJsonObject }.single { it["goodsUid"].asInt == 2 }
        assertEquals(listOf("공식몰", "2026-02-01"), listOf(o2["goodsPurchaseStore"].asString, o2["goodsPurchaseDate"].asString))

        // 새 파일은 옛 앱이 모르는 이름이라 건너뛴다(목록에만 있는지 확인)
        assertTrue(files.containsKey("purchase_history.json") && files.containsKey("changed_goods.json"))
        Unit
    }

    @Test
    fun 변경된_굿즈_파일이_없는_옛_백업은_지금_변경된_굿즈를_그대로_둔다() = runBlocking {
        fill()
        val zip = File(TestDb.context.cacheDir, "nochg.zip").apply { delete() }
        BackupZip.write(zip)
        // changed_goods.json·purchase_history.json 을 뺀 zip(3.5 까지의 백업과 같다)
        val stripped = File(TestDb.context.cacheDir, "stripped.zip").apply { delete() }
        ZipFile(zip).use { z ->
            java.util.zip.ZipOutputStream(stripped.outputStream()).use { out ->
                z.entries().toList().filter { it.name != "changed_goods.json" && it.name != "purchase_history.json" }.forEach {
                    out.putNextEntry(java.util.zip.ZipEntry(it.name)); z.getInputStream(it).copyTo(out); out.closeEntry()
                }
            }
        }
        val records = changedDao.getAllFlow().first()
        BackupZip.restore(stripped.inputStream(), filesDir)
        assertEquals(records, changedDao.getAllFlow().first())
        assertEquals(1, changedDao.allPurchases().size)
    }
}
