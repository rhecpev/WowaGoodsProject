package com.example.wowagoodsproject

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 새 버전 안내 창: 하루 한 번, '나중에'면 일주일 뒤, 새 버전이면 바로. */
class UpdatePromptScheduleTest {
    private val day = 20_000L

    @Test fun firstTimeShows() = assertTrue(AppUpdater.offerAllowed(null, 0L, "play:24", day))

    @Test fun shownTodayWaitsUntilTomorrow() {
        // 오늘 띄웠으면(창 밖을 눌러 닫은 경우 포함) 다음 날로 적어 둔다.
        assertFalse(AppUpdater.offerAllowed("play:24", day + 1, "play:24", day))
        assertTrue(AppUpdater.offerAllowed("play:24", day + 1, "play:24", day + 1))
    }

    @Test fun laterWaitsAWeek() {
        val next = day + AppUpdater.LATER_DAYS
        assertFalse(AppUpdater.offerAllowed("play:24", next, "play:24", day + 6))
        assertTrue(AppUpdater.offerAllowed("play:24", next, "play:24", day + 7))
    }

    @Test fun newerVersionIgnoresSnooze() =
        assertTrue(AppUpdater.offerAllowed("play:24", day + AppUpdater.LATER_DAYS, "play:25", day))

    @Test fun todayCountsLocalDays() {
        val now = System.currentTimeMillis()
        assertTrue(AppUpdater.today(now + 86_400_000L) - AppUpdater.today(now) == 1L)
    }
}
