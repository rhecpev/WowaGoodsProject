package com.example.wowagoodsproject

import android.app.Application
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.i18n.AppLocale
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.GoodsTr
import com.example.wowagoodsproject.i18n.categoryLabel
import com.example.wowagoodsproject.i18n.memoLabel
import com.example.wowagoodsproject.i18n.priceLabel
import com.example.wowagoodsproject.screen.search.filterWords
import com.example.wowagoodsproject.screen.search.searchWords
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * 3.6 굿즈 번역 칸: 고른 언어의 굿즈별 번역(goods_<언어>.json)을 DB 번역 칸에 넣고, 화면·검색은 그 칸을 그대로 쓴다.
 * 원래 칸(한글 이름표)은 그대로 남는다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class GoodsTrTest {

    private val dao get() = App.database.goodsDao()

    private fun setLanguage(tag: String) {
        AppLocale.testOverride = tag
        DataTr.reload()
    }

    private fun writeGoodsFile(lang: String, body: String) {
        val dir = File(App.appContext.filesDir, DataTr.DIR).apply { mkdirs() }
        File(dir, GoodsTr.goodsFile(lang)).writeText("""{"version": 1, "goods": {$body}}""")
    }

    @Before
    fun setUp() = runBlocking {
        TestDb.setUp()
        // 같은 한글 메모 'sd세트' 두 개: 1번만 일본어를 따로 적었다(굿즈별 예외)
        dao.insert(GoodsEntity(goodsUid = 1, goodsSeries = "1.0버전", goodsChara = "감심", goodsCategory = "인형", goodsMemo = "sd세트", goodsPrice = "59위안"))
        dao.insert(GoodsEntity(goodsUid = 2, goodsSeries = "1.0버전", goodsChara = "금희", goodsCategory = "인형", goodsMemo = "sd세트", goodsPrice = "59위안"))
        writeGoodsFile("ja", """"1": ["ぬいぐるみ", "セセット", "59元"], "2": ["ぬいぐるみ", "SDセット", "59元"]""")
        writeGoodsFile("ko", """"1": ["인형", "sd세트", "59위안"], "2": ["인형", "sd세트", "59위안"]""")
        Unit
    }

    @After
    fun tearDown() {
        File(App.appContext.filesDir, DataTr.DIR).deleteRecursively()
        AppLocale.testOverride = null
        DataTr.reload()
        TestDb.tearDown()
    }

    private suspend fun byUid(uid: Int) = dao.getAll().single { it.goodsUid == uid }

    @Test
    fun 고른_언어의_굿즈별_번역이_번역_칸에_들어가고_이름표는_그대로다() = runBlocking {
        setLanguage("ja")
        assertEquals(2, GoodsTr.apply())
        val one = byUid(1)
        val two = byUid(2)
        assertEquals(listOf("ぬいぐるみ", "セセット", "59元"), listOf(one.goodsCategoryTr, one.goodsMemoTr, one.goodsPriceTr))
        // 같은 한글 메모라도 예외를 적지 않은 굿즈는 표 번역
        assertEquals("SDセット", two.goodsMemoTr)
        // 이름표는 그대로(세트 판정·필터·변경 감지·백업용)
        assertEquals(listOf("sd세트", "인형", "59위안"), listOf(one.goodsMemo, one.goodsCategory, one.goodsPrice))
        // 화면 표시
        assertEquals(listOf("ぬいぐるみ", "セセット", "59元"), listOf(one.categoryLabel(), one.memoLabel(), one.priceLabel()))
        // 다시 맞춰도 바꿀 것이 없으면 쓰지 않는다
        assertEquals(0, GoodsTr.apply())
    }

    @Test
    fun 언어를_바꾸면_그_언어로_다시_채우고_그전까지는_옛_언어_칸을_쓰지_않는다() = runBlocking {
        setLanguage("ja")
        GoodsTr.apply()
        setLanguage("ko")
        // 아직 한국어로 다시 채우기 전: 일본어 칸 대신 이름 번역표(한국어는 원래 값)로 보인다
        assertEquals("sd세트", byUid(1).memoLabel())
        assertEquals(2, GoodsTr.apply())
        assertEquals("sd세트", byUid(1).goodsMemoTr)
    }

    @Test
    fun 검색은_고른_언어의_보이는_글로만_찾는다() = runBlocking {
        setLanguage("ja")
        GoodsTr.apply()
        val all = dao.getAll()
        assertEquals(listOf(1), all.filterWords(searchWords("セセット")).map { it.goodsUid })
        assertEquals(listOf(2), all.filterWords(searchWords("sdセット")).map { it.goodsUid })
        assertEquals(listOf(1, 2), all.filterWords(searchWords("ぬいぐるみ 59元")).map { it.goodsUid }.sorted())
        // 캐릭터는 이름 번역표(일본어)로 찾는다
        assertEquals(listOf(1), all.filterWords(searchWords("鑑心")).map { it.goodsUid })
        // 한국어 메모로는 찾지 않는다(고른 언어로만)
        assertEquals(emptyList<Int>(), all.filterWords(searchWords("sd세트")).map { it.goodsUid })
        // 비공식 굿즈는 적은 글 그대로
        val fan = listOf(FanGoodsEntity(fanGoodsSeries = "코믹", fanGoodsChara = "감심", fanGoodsCategory = "키링", fanGoodsMemo = "자작"))
        assertEquals(1, fan.filterWords(searchWords("자작")).size)
    }

    @Test
    fun 번역을_아직_못_받았으면_칸을_건드리지_않는다() = runBlocking {
        setLanguage("en")
        assertEquals(0, GoodsTr.apply())
        assertEquals("", byUid(1).goodsMemoTr)
        // 이름 번역표(앱 사본)로 보인다
        assertEquals("Plush", byUid(1).categoryLabel())
    }

    @Test
    fun 언어를_바꾸면_번역_칸을_비우고_새_언어로_다시_채운다_받기_실패해도_받아둔_파일로() = runBlocking {
        GoodsTr.download = { throw java.io.IOException("인터넷 없음") }
        try {
            setLanguage("ko")
            GoodsTr.apply()
            assertEquals("sd세트", byUid(1).goodsMemoTr)
            setLanguage("ja")
            val ok = GoodsTr.refill(clear = true)
            assertTrue(ok)
            assertEquals("セセット", byUid(1).goodsMemoTr)
            assertEquals("SDセット", byUid(2).goodsMemoTr)
            assertTrue(GoodsTr.active())
            assertEquals(null, GoodsTr.switching.value)
            // 받아 둔 것도 없는 언어: 칸은 비고, 실패로 알린다
            setLanguage("zh")
            assertFalse(GoodsTr.refill(clear = true))
            assertEquals("", byUid(1).goodsMemoTr)
            assertFalse(GoodsTr.active())
            assertTrue(GoodsTr.switchFailed.value)
            GoodsTr.switchFailed.value = false
        } finally {
            GoodsTr.download = { com.example.wowagoodsproject.UpdateManager.downloadTranslations(it, apply = false) }
        }
    }
}
