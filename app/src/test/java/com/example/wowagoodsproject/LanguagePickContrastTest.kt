package com.example.wowagoodsproject

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.wowagoodsproject.ui.theme.AppTheme
import com.example.wowagoodsproject.ui.theme.WowaGoodsProjectTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h600dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguagePickContrastTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @org.junit.Before fun setUp() = TestDb.setUp()
    @org.junit.After fun tearDown() = TestDb.tearDown()

    private fun verify(theme: AppTheme) {
        compose.setContent {
            WowaGoodsProjectTheme(theme) {
                val foreground = LocalContentColor.current
                val background = MaterialTheme.colorScheme.background
                assertEquals(MaterialTheme.colorScheme.onBackground, foreground)
                val light = maxOf(foreground.luminance(), background.luminance())
                val dark = minOf(foreground.luminance(), background.luminance())
                assertTrue("초기 화면 기본 글자색 대비", (light + 0.05f) / (dark + 0.05f) >= 4.5f)
                LanguagePickScreen {}
            }
        }
        compose.waitForIdle()
        val file = File("build/layout-shots/language_" + theme.name.lowercase() + ".png")
        file.parentFile?.mkdirs()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(android.graphics.Canvas(bitmap)) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun dark() = verify(AppTheme.DARK)
    @Test fun light() = verify(AppTheme.LIGHT)
}
