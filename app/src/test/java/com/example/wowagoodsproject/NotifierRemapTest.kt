package com.example.wowagoodsproject

import android.app.Application
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 공식 굿즈 기본 키가 goodsId → goodsUid 로 바뀔 때(DB 14) 알림 기록 옮기기 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NotifierRemapTest {

    private val context: Context = TestDb.context

    @Test
    fun 꺼_둔_공식_알림은_새_번호로_옮기고_알린_기록은_지워_다시_띄운다() {
        val prefs = context.getSharedPreferences("receive_overdue", Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet("muted_keys", setOf("r:o:5:2026-01-01", "s:f:5:2026-01-02", "r:o:99:2026-01-03"))
            .putStringSet("notified_slots", setOf("r:o:5:2026-01-01|2", "s:f:5:2026-01-02|1"))
            .commit()

        PendingGoodsNotifier.remapOfficialIds(context, mapOf(5 to 3001, 6 to -6))

        // 공식 5번 → 3001번. 2차창작은 그대로. 이제 없는 굿즈(99)의 기록은 버린다.
        assertEquals(setOf("r:o:3001:2026-01-01", "s:f:5:2026-01-02"), prefs.getStringSet("muted_keys", null))
        assertEquals(setOf("s:f:5:2026-01-02|1"), prefs.getStringSet("notified_slots", null))
    }
}
