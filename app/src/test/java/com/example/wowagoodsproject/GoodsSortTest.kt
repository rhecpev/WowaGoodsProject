package com.example.wowagoodsproject

import android.app.Application
import com.example.wowagoodsproject.component.GoodsSort
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class GoodsSortTest {
    @Before fun setUp() = TestDb.setUp()
    @After fun tearDown() = TestDb.tearDown()

    private fun g(id: Int, chara: String, date: String, series: String = "S", category: String = "키링") =
        GoodsEntity(goodsId = id, goodsChara = chara, goodsReleaseDate = date, goodsSeries = series, goodsCategory = category)

    private val charas = listOf(
        CharaEntity(charaNm = "카멜리아", charaIsFavorite = true, charaFavoriteOrder = 2),
        CharaEntity(charaNm = "금희", charaIsFavorite = true, charaFavoriteOrder = 1),
        CharaEntity(charaNm = "장리")
    )

    @Test fun favoritePriorityThenSingleThenDate() {
        val ranks = GoodsSort.favoriteRanks(charas)
        val list = listOf(
            g(1, "장리", "2026-05-01"),
            g(2, "카멜리아", "2026-01-01"),
            g(3, "금희,장리", "2026-03-01"),
            g(4, "금희", "2025-01-01"),
            g(5, "금희", "2026-02-01"),
            g(6, "장리", "2026-06-01", series = "B"),
            g(7, "장리", "2026-06-01", series = "A")
        )
        val sorted = GoodsSort.official(list, ranks, GoodsSort.collator(Locale.KOREAN)).map { it.goodsId }
        // 금희(1순위) 단일 최신순 → 금희 섞인 굿즈 → 카멜리아(2순위) → 선호 아님(발매일 최신순, 같은 날은 시리즈명)
        assertEquals(listOf(5, 4, 3, 2, 7, 6, 1), sorted)
    }

    @Test fun namesFollowLanguageRules() {
        val list = listOf(g(1, "x", "2026-01-01", series = "Zeta"), g(2, "x", "2026-01-01", series = "alpha"), g(3, "x", "2026-01-01", series = "Éclair"))
        val sorted = GoodsSort.sort(list, emptyMap(), GoodsSort.collator(Locale.ENGLISH), { it.goodsChara }, { it.goodsReleaseDate }, { it.goodsSeries }, { it.goodsCategory })
        // 대소문자·악센트를 글자 코드 순이 아니라 영어 사전 순으로
        assertEquals(listOf(2, 3, 1), sorted.map { it.goodsId })
        val ja = listOf(g(1, "x", "2026-01-01", series = "さくら"), g(2, "x", "2026-01-01", series = "アイス"))
        val jaSorted = GoodsSort.sort(ja, emptyMap(), GoodsSort.collator(Locale.JAPANESE), { it.goodsChara }, { it.goodsReleaseDate }, { it.goodsSeries }, { it.goodsCategory })
        // 히라가나·가타카나를 같은 오십음 순으로(あ < さ)
        assertEquals(listOf(2, 1), jaSorted.map { it.goodsId })
    }

    @Test fun eightThousandGoodsSortQuickly() {
        val names = (1..60).map { "캐릭$it" }
        val list = (1..8000).map { i ->
            val c = if (i % 5 == 0) "${names[i % 60]},${names[(i * 7) % 60]}" else names[i % 60]
            g(i, c, "202${i % 6}-%02d-01".format(1 + i % 12), series = "${i % 300}버전", category = listOf("키링", "포카", "아크릴")[i % 3])
        }
        val ranks = GoodsSort.favoriteRanks(names.take(10).mapIndexed { i, n -> CharaEntity(charaNm = n, charaIsFavorite = true, charaFavoriteOrder = i + 1) })
        // 언어마다 정렬 규칙(Collator)이 달라 걸리는 시간도 따로 잰다.
        for (locale in listOf(Locale.KOREAN, Locale.ENGLISH, Locale.JAPANESE, Locale.SIMPLIFIED_CHINESE)) {
            val collator = GoodsSort.collator(locale)
            GoodsSort.official(list, ranks, collator) // 처음 한 번(클래스 로딩)
            val start = System.nanoTime()
            val sorted = GoodsSort.official(list, ranks, collator)
            val ms = (System.nanoTime() - start) / 1_000_000
            println("8000개 정렬 $locale: ${ms}ms")
            assertEquals(8000, sorted.size)
            assertTrue("8000개 정렬($locale)이 ${ms}ms", ms < 500)
        }
    }
}
