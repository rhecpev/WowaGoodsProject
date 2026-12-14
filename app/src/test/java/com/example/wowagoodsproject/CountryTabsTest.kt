package com.example.wowagoodsproject

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.component.SubTabLayout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w320dp-h640dp")
class CountryTabsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun englishTabsFit() = verifyTabs(listOf("All", "Version", "China", "Taiwan", "Korea", "Japan", "Other"))

    @Test fun japaneseTabsFit() = verifyTabs(listOf("すべて", "バージョン", "中国", "台湾", "韓国", "日本", "その他"))

    private fun verifyTabs(labels: List<String>) {
        var selected = 0
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(320.dp)) {
                    SubTabLayout(
                        tabs = labels,
                        selectedIndex = 0,
                        onSelect = { selected = it },
                        vertical = false,
                        tabTextStyle = MaterialTheme.typography.labelSmall,
                        fitHorizontally = true
                    ) {}
                }
            }
        }
        labels.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText(labels.last()).performClick()
        compose.runOnIdle { assertEquals(labels.lastIndex, selected) }
    }
}
