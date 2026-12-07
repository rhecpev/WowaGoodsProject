package com.example.wowagoodsproject

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.wowagoodsproject.component.CalendarDatePickerDialog
import com.example.wowagoodsproject.component.todayString
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.fan.withStatus
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.screen.mypage.PendingCalendar
import com.example.wowagoodsproject.ui.theme.AppTheme
import com.example.wowagoodsproject.ui.theme.WowaGoodsProjectTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** 3.5 달력(날짜 고르기 창 · 구매예정 달력 보기)을 그려 build/layout-shots/ 에 남긴다(눈으로 확인용). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalendarLayoutShots {

    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun setUp() = TestDb.setUp()
    @After fun tearDown() = TestDb.tearDown()

    private fun shot(name: String) {
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        val window = ShadowDialog.getLatestDialog()?.window ?: compose.activity.window
        val view = window.decorView
        val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        val dir = File("build/layout-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun sampleGoods(): List<FanGoodsEntity> {
        val month = todayString().substring(0, 8) // yyyy-MM-
        return (1..8).map { i ->
            FanGoodsEntity(
                fanGoodsId = i,
                fanGoodsSeries = "2.${i % 4}버전 굿즈",
                fanGoodsChara = listOf("카르티시아", "치사", "에이메스", "수수")[i % 4],
                fanGoodsCategory = listOf("키링", "아크릴 스탠드", "캔뱃지")[i % 3],
                fanGoodsPurchaseStore = if (i % 2 == 0) "애니메이트" else "",
                fanGoodsPurchaseDate = month + "%02d".format(1 + i),
                fanGoodsShippingDate = if (i % 3 == 0) month + "%02d".format(5 + i) else "",
                fanGoodsReceiveDate = month + "%02d".format(10 + i * 2)
            ).withStatus(GoodsStatus.PENDING.name)
        }
    }

    private fun picker(name: String, theme: AppTheme) {
        compose.setContent {
            WowaGoodsProjectTheme(theme = theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
                CalendarDatePickerDialog(initialDate = todayString(), onDismiss = {}, onConfirm = {})
            }
        }
        shot(name)
    }

    private fun pending(name: String, landscape: Boolean, theme: AppTheme) {
        compose.setContent {
            WowaGoodsProjectTheme(theme = theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        PendingCalendar(items = sampleGoods(), isLandscape = landscape, onOpenGoods = {})
                    }
                }
            }
        }
        shot(name)
    }

    /** 날짜 고르기 창에서 맨 위 '월 연도'를 눌러 연·월·일 휠로 바꾼 모습 */
    private fun wheel(name: String, theme: AppTheme) {
        picker(name, theme)
        val now = java.util.Calendar.getInstance()
        val title = "${now.get(java.util.Calendar.YEAR)}년 ${now.get(java.util.Calendar.MONTH) + 1}월"
        compose.onNodeWithText(title).performClick()
        shot(name)
    }

    @Test fun wheelLight() { RuntimeEnvironment.setQualifiers("w400dp-h860dp-port"); wheel("cal_wheel_light", AppTheme.LIGHT) }
    @Test fun wheelLandscape() { RuntimeEnvironment.setQualifiers("w891dp-h411dp-land"); wheel("cal_wheel_land", AppTheme.DARK) }
    @Test fun pickerLight() { RuntimeEnvironment.setQualifiers("w400dp-h860dp-port"); picker("cal_picker_light", AppTheme.LIGHT) }
    @Test fun pickerDark() { RuntimeEnvironment.setQualifiers("w400dp-h860dp-port"); picker("cal_picker_dark", AppTheme.DARK) }
    @Test fun pickerLandscape() { RuntimeEnvironment.setQualifiers("w891dp-h411dp-land"); picker("cal_picker_land", AppTheme.LIGHT) }
    @Test fun pendingPortrait() { RuntimeEnvironment.setQualifiers("w400dp-h860dp-port"); pending("cal_pending_port", false, AppTheme.LIGHT) }
    @Test fun pendingLandscape() { RuntimeEnvironment.setQualifiers("w891dp-h411dp-land"); pending("cal_pending_land", true, AppTheme.DARK) }
}
