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
        GoodsEntity(goodsUid = id, goodsChara = chara, goodsReleaseDate = date, goodsSeries = series, goodsCategory = category)

    private val charas = listOf(
        CharaEntity(charaNm = "카멜리아", charaIsFavorite = true, charaFavoriteOrder = 2),
        CharaEntity(charaNm = "금희", charaIsFavorite = true, charaFavoriteOrder = 1),
        CharaEntity(charaNm = "장리")
    )

    @Test fun seriesDateFirstThenFavoriteSingleThenFavoriteMultiThenRest() {
        val ranks = GoodsSort.favoriteRanks(charas)
        // 시리즈 날짜: 굿즈 발매일과 달라도 시리즈 날짜로 묶는다
        com.example.wowagoodsproject.component.WuwaSeriesDates.official = mapOf("2주년" to "2026-03-01", "1주년" to "2025-07-01")
        try {
            val list = listOf(
                g(1, "장리", "2025-07-01", series = "1주년"),
                g(2, "카멜리아", "2026-01-01", series = "2주년"),
                g(3, "금희,장리", "2026-03-01", series = "2주년"),
                g(4, "금희", "2025-07-01", series = "1주년"),
                g(5, "금희", "2026-02-01", series = "2주년"),
                g(6, "장리", "2026-06-01", series = "2주년"),
                g(7, "기염", "2026-06-01", series = "2주년"),
                g(8, "장리,기염", "2026-07-01", series = "2주년"),
                g(9, "금희", "2026-03-01", series = "2주년", category = "포카")
            )
            val sorted = GoodsSort.official(list, ranks, GoodsSort.collator(Locale.KOREAN)).map { it.goodsUid }
            // 2주년(최신 시리즈): 선호 단일(금희 키링·포카 → 카멜리아) → 선호 여러 명 → 나머지 단일(가나다) → 나머지 여러 명
            // 1주년: 선호 단일(금희) → 나머지 단일(장리)
            assertEquals(listOf(5, 9, 2, 3, 7, 6, 8, 4, 1), sorted)
        } finally {
            com.example.wowagoodsproject.component.WuwaSeriesDates.official = emptyMap()
        }
    }

    @Test fun namesFollowLanguageRules() {
        val list = listOf(g(1, "x", "2026-01-01", series = "Zeta"), g(2, "x", "2026-01-01", series = "alpha"), g(3, "x", "2026-01-01", series = "Éclair"))
        val sorted = GoodsSort.sort(list, emptyMap(), GoodsSort.collator(Locale.ENGLISH), { it.goodsChara }, { it.goodsReleaseDate }, { it.goodsSeries }, { it.goodsCategory })
        // 대소문자·악센트를 글자 코드 순이 아니라 영어 사전 순으로
        assertEquals(listOf(2, 3, 1), sorted.map { it.goodsUid })
        val ja = listOf(g(1, "x", "2026-01-01", series = "さくら"), g(2, "x", "2026-01-01", series = "アイス"))
        val jaSorted = GoodsSort.sort(ja, emptyMap(), GoodsSort.collator(Locale.JAPANESE), { it.goodsChara }, { it.goodsReleaseDate }, { it.goodsSeries }, { it.goodsCategory })
        // 히라가나·가타카나를 같은 오십음 순으로(あ < さ)
        assertEquals(listOf(2, 1), jaSorted.map { it.goodsUid })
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
