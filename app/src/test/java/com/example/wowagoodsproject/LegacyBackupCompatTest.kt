package com.example.wowagoodsproject

import android.app.Application
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.screen.mypage.BackupZip
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 출시한 버전마다 앱이 실제로 만들던 백업 zip 을 그 버전의 칸 그대로 적어 두고, 지금 앱이 똑같이 되살리는지 본다.
 * 칸 목록은 git 태그(1.0~3.1)와 3.5 커밋의 백업 코드에서 옮겼다.
 *
 * DB 구조를 바꿔도(구매예정 테이블 등) 이 파일의 픽스처와 기대값은 고치지 않는다.
 * 저장 위치가 바뀌면 [official]·[fan]·[betray] 처럼 '지금 보이는 상태'를 읽는 함수만 고친다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LegacyBackupCompatTest {

    private val goodsDao get() = App.database.goodsDao()
    private val fanDao get() = App.fanDatabase.fanGoodsDao()
    private val charaDao get() = App.charaDatabase.charaDao()
    private val betrayDao get() = App.betrayDatabase.betrayDao()
    private lateinit var filesDir: File

    @Before
    fun setUp() = runBlocking {
        TestDb.setUp()
        filesDir = File(TestDb.context.filesDir, "restore").apply { deleteRecursively(); mkdirs() }
        // 기기에 받아 둔 원본 굿즈(사용자 기록 없음)
        listOf(
            GoodsEntity(goodsUid = 1, goodsSeries = "1.0버전", goodsChara = "감심", goodsCategory = "인형", goodsPrice = "59위안", goodsMemo = "단품"),
            GoodsEntity(goodsUid = 2, goodsSeries = "1.0버전", goodsChara = "감심", goodsCategory = "키링", goodsPrice = "29위안", goodsMemo = "단품"),
            GoodsEntity(goodsUid = 3, goodsSeries = "1.0버전", goodsChara = "금희", goodsCategory = "아크릴", goodsPrice = "39위안", goodsMemo = ""),
            GoodsEntity(goodsUid = 4, goodsSeries = "2.0버전", goodsChara = "장리", goodsCategory = "배지", goodsPrice = "15위안", goodsMemo = "랜덤"),
            GoodsEntity(goodsUid = 5, goodsSeries = "2.0버전", goodsChara = "장리", goodsCategory = "엽서", goodsPrice = "10위안", goodsMemo = ""),
            GoodsEntity(goodsUid = 6, goodsSeries = "2.0버전", goodsChara = "카멜리아", goodsCategory = "인형", goodsPrice = "89위안", goodsMemo = "")
        ).forEach { goodsDao.insert(it) }
        listOf("감심", "금희", "장리", "카멜리아").forEach { charaDao.insert(CharaEntity(charaNm = it)) }
    }

    @After
    fun tearDown() = TestDb.tearDown()

    // ── 지금 보이는 상태 읽기(저장 구조가 바뀌면 여기만 고친다) ─────────────

    /** 사용자가 보는 굿즈 한 개의 기록 */
    private data class Kept(
        val status: String,
        val quantity: Int = 1,
        val store: String = "",
        val purchaseDate: String = "",
        val receiveDate: String = "",
        val shippingDate: String = "",
        val extra: Int = 0,
        val wish: Boolean = false,
        val excluded: Boolean = false
    )

    private val none = Kept("NOT_GOTTEN")

    /**
     * 3.6 부터 보유 굿즈의 구매 정보는 받은 기록 표에 있다. 사용자에게 보이는 값(마지막 받은 기록)으로 읽는다.
     * (기록 형식이 바뀌어 읽는 곳만 고쳤다. 기대값은 그대로다.)
     */
    private fun shown(status: String, extra: Int, store: String, date: String, receive: String, last: Triple<String, String, String>?) =
        if (status == "GOTTEN" && extra == 0) last ?: Triple("", "", "") else Triple(store, date, receive)

    private suspend fun official(): Map<Int, Kept> = goodsDao.getAll().associate { g ->
        val last = goodsDao.histOf(g.goodsUid).lastOrNull()?.let { Triple(it.purchaseStore, it.purchaseDate, it.receiveDate) }
        val (store, date, receive) = shown(g.goodsStatus, g.goodsExtraQuantity, g.goodsPurchaseStore, g.goodsPurchaseDate, g.goodsReceiveDate, last)
        g.goodsUid to Kept(
            g.goodsStatus, g.goodsQuantity, store, date, receive,
            g.goodsShippingDate, g.goodsExtraQuantity, g.goodsIsWish, g.goodsIsExcluded
        )
    }

    private suspend fun FanGoodsEntity.kept(): Kept {
        val last = fanDao.histOf(fanGoodsId).lastOrNull()?.let { Triple(it.purchaseStore, it.purchaseDate, it.receiveDate) }
        val (store, date, receive) = shown(fanGoodsStatus, fanGoodsExtraQuantity, fanGoodsPurchaseStore, fanGoodsPurchaseDate, fanGoodsReceiveDate, last)
        return Kept(
            fanGoodsStatus, fanGoodsQuantity, store, date, receive,
            fanGoodsShippingDate, fanGoodsExtraQuantity, fanGoodsIsWish, fanGoodsIsExcluded
        )
    }

    /** 2차창작: 시리즈+종류 → 기록 */
    private suspend fun fan(): Map<String, Kept> = fanDao.getAll().associate { "${it.fanGoodsSeries}/${it.fanGoodsCategory}" to it.kept() }

    private suspend fun BetrayGoodsEntity.kept(): Kept {
        val last = betrayDao.histOf(goodsId).lastOrNull()?.let { Triple(it.purchaseStore, it.purchaseDate, it.receiveDate) }
        val (store, date, receive) = shown(goodsStatus, goodsExtraQuantity, goodsPurchaseStore, goodsPurchaseDate, goodsReceiveDate, last)
        return Kept(
            goodsStatus, goodsQuantity, store, date, receive,
            goodsShippingDate, goodsExtraQuantity, goodsIsWish, goodsIsExcluded
        )
    }

    /** 배신: 종류 → 기록 */
    private suspend fun betray(): Map<String, Kept> = betrayDao.allGoods().associate { it.goodsCategory to it.kept() }

    private suspend fun favorites(): List<String> =
        charaDao.getAll().filter { it.charaIsFavorite }.sortedBy { it.charaFavoriteOrder }.map { it.charaNm }

    // ── 준비 ─────────────────────────────────────────────────────────────

    private fun zipOf(vararg entries: Pair<String, String>, images: List<String> = emptyList()): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry()
            }
            images.forEach { name ->
                zip.putNextEntry(ZipEntry("images/$name")); zip.write(byteArrayOf(1, 2, 3, 4)); zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun restore(bytes: ByteArray) = runBlocking { BackupZip.restore(ByteArrayInputStream(bytes), filesDir) }

    private fun img(name: String) = "/data/user/0/com.example.wowagoodsproject/files/$name"

    // ── 1.0 ~ 2.0 ────────────────────────────────────────────────────────

    @Test
    fun v1_0_과_2_0_보유_여부와_메모만_있다() = runBlocking {
        restore(zipOf(
            "fan_goods.json" to """[{"fanGoodsId":1,"fanGoodsReleaseDate":"","fanGoodsSeries":"c104","fanGoodsPrice":"3000","fanGoodsChara":"감심","fanGoodsCategory":"키링","fanGoodsImgPath":"${img("a.jpg")}","fanGoodsIsGotten":true,"fanGoodsMemo":"메모"},
                {"fanGoodsId":2,"fanGoodsReleaseDate":"","fanGoodsSeries":"c104","fanGoodsPrice":"","fanGoodsChara":"금희","fanGoodsCategory":"엽서","fanGoodsImgPath":"","fanGoodsIsGotten":false,"fanGoodsMemo":""}]""",
            "official_gotten.json" to """[{"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"인형","goodsIsGotten":true,"goodsMemo":"단품"},
                {"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"키링","goodsIsGotten":false,"goodsMemo":"단품"},
                {"goodsSeries":"1.0버전","goodsChara":"금희","goodsCategory":"아크릴","goodsIsGotten":true,"goodsMemo":""}]""",
            images = listOf("a.jpg")
        ))
        assertEquals(mapOf(1 to Kept("GOTTEN"), 2 to none, 3 to Kept("GOTTEN"), 4 to none, 5 to none, 6 to none), official())
        assertEquals(mapOf("c104/키링" to Kept("GOTTEN"), "c104/엽서" to none), fan())
        assertEquals(File(filesDir, "a.jpg").absolutePath, fanDao.getAll().single { it.fanGoodsCategory == "키링" }.fanGoodsImgPath)
        assertEquals(emptyList<String>(), favorites())
    }

    @Test
    fun v1_1_에서_1_8_메모가_없고_2차창작_가격이_숫자다() = runBlocking {
        restore(zipOf(
            "fan_goods.json" to """[{"fanGoodsId":1,"fanGoodsReleaseDate":"","fanGoodsSeries":"c104","fanGoodsPrice":15000,"fanGoodsChara":"감심","fanGoodsCategory":"키링","fanGoodsImgPath":"","fanGoodsIsGotten":true},
                {"fanGoodsId":2,"fanGoodsReleaseDate":"","fanGoodsSeries":"c104","fanGoodsPrice":0,"fanGoodsChara":"감심","fanGoodsCategory":"엽서","fanGoodsImgPath":"","fanGoodsIsGotten":false}]""",
            "official_gotten.json" to """[{"goodsSeries":"2.0버전","goodsChara":"장리","goodsCategory":"배지","goodsIsGotten":true}]"""
        ))
        assertEquals(Kept("GOTTEN"), official()[4])
        assertEquals(mapOf("c104/키링" to Kept("GOTTEN"), "c104/엽서" to none), fan())
        assertEquals(setOf("15000", ""), fanDao.getAll().map { it.fanGoodsPrice }.toSet())
    }

    // ── 2.1 ──────────────────────────────────────────────────────────────

    @Test
    fun v2_1_상태_가격_구매일_구입처와_선호_캐릭터() = runBlocking {
        restore(zipOf(
            "fan_goods.json" to """[{"fanGoodsId":7,"fanGoodsReleaseDate":"","fanGoodsSeries":"c105","fanGoodsPrice":"5000원","fanGoodsChara":"감심","fanGoodsCategory":"스티커","fanGoodsImgPath":"","fanGoodsIsGotten":false,"fanGoodsStatus":"PENDING","fanGoodsMemo":"","fanGoodsPurchaseDate":"2025-08-01","fanGoodsPurchaseStore":"부스"}]""",
            "official_gotten.json" to """[{"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"인형","goodsStatus":"GOTTEN","goodsMemo":"단품","goodsPrice":"59위안","goodsPurchaseDate":"2025-07-01","goodsPurchaseStore":"공식몰"},
                {"goodsSeries":"1.0버전","goodsChara":"금희","goodsCategory":"아크릴","goodsStatus":"PENDING","goodsMemo":"","goodsPrice":"39위안","goodsPurchaseDate":"2025-07-02","goodsPurchaseStore":"타오바오"},
                {"goodsSeries":"2.0버전","goodsChara":"장리","goodsCategory":"엽서","goodsStatus":"NOT_GOTTEN","goodsMemo":"","goodsPrice":"10위안","goodsPurchaseDate":"","goodsPurchaseStore":""}]""",
            "favorite_charas.json" to """["장리","감심"]"""
        ))
        val o = official()
        assertEquals(Kept("GOTTEN", store = "공식몰", purchaseDate = "2025-07-01"), o[1])
        assertEquals(Kept("PENDING", store = "타오바오", purchaseDate = "2025-07-02"), o[3])
        assertEquals(none, o[5])
        assertEquals(mapOf("c105/스티커" to Kept("PENDING", store = "부스", purchaseDate = "2025-08-01")), fan())
        assertEquals(listOf("장리", "감심"), favorites())
    }

    // ── 2.2 ~ 2.5 ────────────────────────────────────────────────────────

    @Test
    fun v2_2_에서_2_5_수령예정일_수량_배송_시작일() = runBlocking {
        restore(zipOf(
            "fan_goods.json" to """[{"fanGoodsId":3,"fanGoodsReleaseDate":"2025-09-01","fanGoodsSeries":"c106","fanGoodsPrice":"","fanGoodsChara":"금희","fanGoodsCategory":"아크릴","fanGoodsImgPath":"${img("b.png")}","fanGoodsIsGotten":true,"fanGoodsStatus":"GOTTEN","fanGoodsMemo":"","fanGoodsPurchaseDate":"","fanGoodsPurchaseStore":"","fanGoodsReceiveDate":"","fanGoodsQuantity":4,"fanGoodsShippingDate":""},
                {"fanGoodsId":4,"fanGoodsReleaseDate":"","fanGoodsSeries":"c106","fanGoodsPrice":"","fanGoodsChara":"금희","fanGoodsCategory":"키링","fanGoodsImgPath":"","fanGoodsIsGotten":false,"fanGoodsStatus":"PENDING","fanGoodsMemo":"","fanGoodsPurchaseDate":"2025-10-01","fanGoodsPurchaseStore":"통판","fanGoodsReceiveDate":"2025-12-01","fanGoodsQuantity":2,"fanGoodsShippingDate":"2025-11-01"}]""",
            "official_gotten.json" to """[{"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"키링","goodsStatus":"GOTTEN","goodsMemo":"단품","goodsPrice":"29위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":3,"goodsShippingDate":""},
                {"goodsSeries":"2.0버전","goodsChara":"장리","goodsCategory":"배지","goodsStatus":"PENDING","goodsMemo":"랜덤","goodsPrice":"15위안","goodsPurchaseDate":"2025-10-02","goodsPurchaseStore":"공식몰 \"특가\"","goodsReceiveDate":"2026-01-10","goodsQuantity":2,"goodsShippingDate":"2025-12-20"}]""",
            "favorite_charas.json" to """["금희"]""",
            images = listOf("b.png")
        ))
        val o = official()
        assertEquals(Kept("GOTTEN", quantity = 3), o[2])
        assertEquals(Kept("PENDING", 2, "공식몰 \"특가\"", "2025-10-02", "2026-01-10", "2025-12-20"), o[4])
        assertEquals(mapOf(
            "c106/아크릴" to Kept("GOTTEN", quantity = 4),
            "c106/키링" to Kept("PENDING", 2, "통판", "2025-10-01", "2025-12-01", "2025-11-01")
        ), fan())
    }

    // ── 2.6 ~ 3.0 ────────────────────────────────────────────────────────

    /** 2.6부터 공식 굿즈를 모두(미보유 포함) 적고, 굿즈 번호와 예전 보유 칸을 함께 적는다 */
    private val official26 = """[
        {"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"인형","goodsStatus":"GOTTEN","goodsMemo":"단품","goodsPrice":"49위안","goodsPurchaseDate":"2025-07-01","goodsPurchaseStore":"공식몰","goodsReceiveDate":"","goodsQuantity":2,"goodsShippingDate":"","goodsUid":1,"goodsIsGotten":true},
        {"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"키링","goodsStatus":"NOT_GOTTEN","goodsMemo":"단품","goodsPrice":"29위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":1,"goodsShippingDate":"","goodsUid":2,"goodsIsGotten":false},
        {"goodsSeries":"1.0버전","goodsChara":"금희","goodsCategory":"아크릴","goodsStatus":"PENDING","goodsMemo":"","goodsPrice":"39위안","goodsPurchaseDate":"2025-11-11","goodsPurchaseStore":"타오바오","goodsReceiveDate":"2026-02-01","goodsQuantity":1,"goodsShippingDate":"","goodsUid":3,"goodsIsGotten":false},
        {"goodsSeries":"2.0버전","goodsChara":"장리","goodsCategory":"배지","goodsStatus":"PENDING","goodsMemo":"랜덤","goodsPrice":"15위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":5,"goodsShippingDate":"2026-01-05","goodsUid":4,"goodsIsGotten":false},
        {"goodsSeries":"2.0버전","goodsChara":"장리","goodsCategory":"엽서","goodsStatus":"NOT_GOTTEN","goodsMemo":"","goodsPrice":"10위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":1,"goodsShippingDate":"","goodsUid":5,"goodsIsGotten":false},
        {"goodsSeries":"2.0버전","goodsChara":"카멜리아","goodsCategory":"인형","goodsStatus":"GOTTEN","goodsMemo":"","goodsPrice":"89위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":1,"goodsShippingDate":"","goodsUid":6,"goodsIsGotten":true}]"""

    private val expected26 = mapOf(
        // 백업 뒤 가격이 바뀌었어도(49 → 59위안) 번호로 짝을 찾는다
        1 to Kept("GOTTEN", 2, "공식몰", "2025-07-01"),
        2 to none,
        3 to Kept("PENDING", 1, "타오바오", "2025-11-11", "2026-02-01"),
        4 to Kept("PENDING", 5, shippingDate = "2026-01-05"),
        5 to none,
        6 to Kept("GOTTEN")
    )

    private val fan26 = """[{"fanGoodsId":11,"fanGoodsReleaseDate":"","fanGoodsSeries":"c107","fanGoodsPrice":"","fanGoodsChara":"장리","fanGoodsCategory":"스티커","fanGoodsImgPath":"${img("fan_c.webp")}","fanGoodsIsGotten":false,"fanGoodsStatus":"PENDING","fanGoodsMemo":"","fanGoodsPurchaseDate":"2025-12-01","fanGoodsPurchaseStore":"부스 A-12","fanGoodsReceiveDate":"","fanGoodsQuantity":1,"fanGoodsShippingDate":"2025-12-24"}]"""

    @Test
    fun v2_6_과_3_0_굿즈_번호로_짝을_찾는다() = runBlocking {
        restore(zipOf(
            "fan_goods.json" to fan26,
            "official_gotten.json" to official26,
            "favorite_charas.json" to """["카멜리아","장리"]""",
            images = listOf("fan_c.webp")
        ))
        assertEquals(expected26, official())
        assertEquals(mapOf("c107/스티커" to Kept("PENDING", 1, "부스 A-12", "2025-12-01", shippingDate = "2025-12-24")), fan())
        assertEquals(listOf("카멜리아", "장리"), favorites())
    }

    // ── 3.1 ~ 3.5 ────────────────────────────────────────────────────────

    private val betray31 = """{"genres":[{"genreId":1,"genreNm":"원신","genreOrder":0,"genreImgPath":"","genreIconPath":""}],
        "goods":[
          {"genreId":1,"goodsKind":"OFFICIAL","goodsRegDate":"2026-01-01","goodsSeries":"1주년","goodsPrice":"","goodsChara":"푸리나","goodsCategory":"인형","goodsImgPath":"${img("bt_a.jpg")}","goodsStatus":"GOTTEN","goodsMemo":"","goodsPurchaseDate":"2026-01-02","goodsPurchaseStore":"미호요몰","goodsReceiveDate":"","goodsQuantity":2,"goodsShippingDate":"","goodsId":31},
          {"genreId":1,"goodsKind":"FAN","goodsRegDate":"2026-01-03","goodsSeries":"","goodsPrice":"","goodsChara":"푸리나","goodsCategory":"키링","goodsImgPath":"","goodsStatus":"PENDING","goodsMemo":"","goodsPurchaseDate":"","goodsPurchaseStore":"통판","goodsReceiveDate":"2026-03-01","goodsQuantity":1,"goodsShippingDate":"","goodsId":32}],
        "favorites":[{"genreId":1,"charaNm":"푸리나","favoriteOrder":1}],
        "charas":[{"genreId":1,"charaNm":"푸리나","charaImgPath":""}],
        "series":[{"genreId":1,"seriesNm":"1주년","seriesImgPath":"","seriesIconPath":"","seriesDate":"2026-01-01"}]}"""

    @Test
    fun v3_1_에서_3_5_2차창작_시리즈와_배신_굿즈() = runBlocking {
        restore(zipOf(
            "fan_goods.json" to fan26,
            "official_gotten.json" to official26,
            "favorite_charas.json" to """["감심"]""",
            "fan_series.json" to """[{"seriesNm":"c107","seriesImgPath":"${img("s.jpg")}","seriesIconPath":"","seriesDate":"2025-12-30"}]""",
            "betray_goods.json" to betray31,
            images = listOf("fan_c.webp", "s.jpg", "bt_a.jpg")
        ))
        assertEquals(expected26, official())
        assertEquals(listOf("c107" to "2025-12-30"), fanDao.allSeries().map { it.seriesNm to it.seriesDate })
        assertEquals(mapOf(
            "인형" to Kept("GOTTEN", 2, "미호요몰", "2026-01-02"),
            "키링" to Kept("PENDING", 1, "통판", receiveDate = "2026-03-01")
        ), betray())
        assertEquals(listOf("원신"), betrayDao.genres().map { it.genreNm })
        assertEquals(listOf("푸리나"), betrayDao.allFavorites().map { it.charaNm })
        assertEquals(listOf("1주년"), betrayDao.allSeries().map { it.seriesNm })
    }

    @Test
    fun 배신_굿즈_번호가_없는_3_1_개발본_백업도_받는다() = runBlocking {
        restore(zipOf(
            "official_gotten.json" to official26,
            "betray_goods.json" to betray31.replace(",\"goodsId\":31", "").replace(",\"goodsId\":32", "")
        ))
        assertEquals(setOf("인형", "키링"), betray().keys)
    }

    // ── 3.6 개발본(출시 전) ──────────────────────────────────────────────

    @Test
    fun v3_6_개발본_추가_구매와_위시_수집_안_함_상태값() = runBlocking {
        restore(zipOf(
            "official_gotten.json" to """[
                {"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"인형","goodsStatus":"GOTTEN","goodsMemo":"단품","goodsPrice":"59위안","goodsPurchaseDate":"2026-11-01","goodsPurchaseStore":"공식몰","goodsReceiveDate":"2026-12-20","goodsQuantity":1,"goodsShippingDate":"2026-12-01","goodsUid":1,"goodsIsGotten":true,"goodsExtraQuantity":2},
                {"goodsSeries":"1.0버전","goodsChara":"감심","goodsCategory":"키링","goodsStatus":"WISH","goodsMemo":"단품","goodsPrice":"29위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":1,"goodsShippingDate":"","goodsUid":2,"goodsIsGotten":false},
                {"goodsSeries":"1.0버전","goodsChara":"금희","goodsCategory":"아크릴","goodsStatus":"EXCLUDED","goodsMemo":"","goodsPrice":"39위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":1,"goodsShippingDate":"","goodsUid":3,"goodsIsGotten":false},
                {"goodsSeries":"2.0버전","goodsChara":"장리","goodsCategory":"배지","goodsStatus":"PENDING","goodsMemo":"랜덤","goodsPrice":"15위안","goodsPurchaseDate":"","goodsPurchaseStore":"","goodsReceiveDate":"","goodsQuantity":1,"goodsShippingDate":"","goodsUid":4,"goodsIsGotten":false,"goodsIsWish":true}]""",
            "fan_goods.json" to """[
                {"fanGoodsId":21,"fanGoodsReleaseDate":"","fanGoodsSeries":"c108","fanGoodsPrice":"","fanGoodsChara":"감심","fanGoodsCategory":"키링","fanGoodsImgPath":"","fanGoodsIsGotten":true,"fanGoodsStatus":"GOTTEN","fanGoodsMemo":"","fanGoodsPurchaseDate":"2026-11-03","fanGoodsPurchaseStore":"부스","fanGoodsReceiveDate":"","fanGoodsQuantity":2,"fanGoodsShippingDate":"","fanGoodsExtraQuantity":1,"fanGoodsIsWish":false},
                {"fanGoodsId":22,"fanGoodsReleaseDate":"","fanGoodsSeries":"c108","fanGoodsPrice":"","fanGoodsChara":"감심","fanGoodsCategory":"엽서","fanGoodsImgPath":"","fanGoodsIsGotten":false,"fanGoodsStatus":"WISH","fanGoodsMemo":"","fanGoodsPurchaseDate":"","fanGoodsPurchaseStore":"","fanGoodsReceiveDate":"","fanGoodsQuantity":1,"fanGoodsShippingDate":"","fanGoodsExtraQuantity":0},
                {"fanGoodsId":23,"fanGoodsReleaseDate":"","fanGoodsSeries":"c108","fanGoodsPrice":"","fanGoodsChara":"감심","fanGoodsCategory":"부채","fanGoodsImgPath":"","fanGoodsIsGotten":false,"fanGoodsStatus":"EXCLUDED","fanGoodsMemo":"","fanGoodsPurchaseDate":"","fanGoodsPurchaseStore":"","fanGoodsReceiveDate":"","fanGoodsQuantity":1,"fanGoodsShippingDate":"","fanGoodsExtraQuantity":0}]"""
        ))
        val o = official()
        assertEquals(Kept("GOTTEN", 1, "공식몰", "2026-11-01", "2026-12-20", "2026-12-01", extra = 2), o[1])
        assertEquals(Kept("NOT_GOTTEN", wish = true), o[2])
        assertEquals(Kept("NOT_GOTTEN", excluded = true), o[3])
        assertEquals(Kept("PENDING", wish = true), o[4])
        assertEquals(mapOf(
            "c108/키링" to Kept("GOTTEN", 2, "부스", "2026-11-03", extra = 1),
            "c108/엽서" to Kept("NOT_GOTTEN", wish = true),
            "c108/부채" to Kept("NOT_GOTTEN", excluded = true)
        ), fan())
    }

    // ── 지금 만든 백업을 지금 앱이 되살린다 ───────────────────────────────

    @Test
    fun 지금_만든_백업을_비운_뒤_불러오면_모든_기록이_그대로다() = runBlocking {
        restore(zipOf("official_gotten.json" to official26, "fan_goods.json" to fan26, "betray_goods.json" to betray31,
            images = listOf("fan_c.webp", "bt_a.jpg")))
        // 3.6 기록도 섞는다
        goodsDao.update(goodsDao.getByUid(2)!!.copy(goodsIsWish = true))
        goodsDao.update(goodsDao.getByUid(5)!!.copy(goodsIsExcluded = true))
        goodsDao.update(goodsDao.getByUid(1)!!.copy(goodsExtraQuantity = 1, goodsShippingDate = "2026-12-10"))
        val beforeOfficial = official()
        val beforeFan = fan()
        val beforeBetray = betray()

        val zip = File(TestDb.context.cacheDir, "now.zip").apply { delete() }
        BackupZip.write(zip)
        goodsDao.resetAllGotten()
        fanDao.deleteAll()
        betrayDao.deleteAllGoods()
        betrayDao.deleteAllGenres()
        restore(zip.readBytes())

        assertEquals(beforeOfficial, official())
        assertEquals(beforeFan, fan())
        assertEquals(beforeBetray, betray())
    }
}
