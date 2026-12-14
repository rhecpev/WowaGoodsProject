package com.example.wowagoodsproject

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.component.CharaIconInfo
import com.example.wowagoodsproject.component.GoodsGridItem
import com.example.wowagoodsproject.component.GoodsListItem
import com.example.wowagoodsproject.component.LocalCharaIcons
import com.example.wowagoodsproject.component.sortCharasForCard
import com.example.wowagoodsproject.ui.theme.AppTheme
import com.example.wowagoodsproject.ui.theme.WowaGoodsProjectTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 굿즈 칸의 캐릭터 이름 줄(선호순 → 이름순, 선호는 굵게)을 그려 build/layout-shots/ 에 남긴다. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoodsCardShots {
    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun setUp() = TestDb.setUp()
    @After fun tearDown() = TestDb.tearDown()

    private val icons = mapOf(
        "카르티시아" to CharaIconInfo("", 2),
        "치사" to CharaIconInfo("", 1),
        "에이메스" to CharaIconInfo("", 0),
        "수수" to CharaIconInfo("", 0)
    )

    @Test fun ordersFavoritesThenName() {
        val names = listOf("에이메스", "카르티시아", "수수", "치사")
        assertEquals(listOf("치사", "카르티시아", "수수", "에이메스"), sortCharasForCard(names, icons) { it })
    }

    /** 세트 창: 구성품 줄(높이를 내용에 맞추는 줄)에 캐릭터 칩이 들어가도 그려지는지(예전엔 LazyRow 때문에 튕겼다) */
    private fun setDialog(name: String, qualifiers: String, selected: Boolean) {
        RuntimeEnvironment.setQualifiers(qualifiers)
        val set = com.example.wowagoodsproject.db.official.GoodsEntity(goodsUid = 100, goodsSeries = "2.5버전", goodsCategory = com.example.wowagoodsproject.component.CATEGORY_SET, goodsMemo = "생일 세트", goodsPrice = "50,000원")
        val comps = (1..4).map { i ->
            com.example.wowagoodsproject.db.official.GoodsEntity(goodsUid = i, goodsSeries = "2.5버전", goodsChara = listOf("치사", "카르티시아,에이메스", "수수", "치사,수수,페비,샤콘,젠니,카를로타,유노,아우구스타,여랑자,남랑자,칸타렐라,루파,브렌트,로코코,갈브레나")[i - 1], goodsCategory = listOf("키링", "포카", "아크릴", "캔뱃지")[i - 1], goodsPrice = "${i}0,000원", goodsStatus = if (i % 2 == 0) "GOTTEN" else "PENDING")
        }
        compose.setContent {
            WowaGoodsProjectTheme(theme = AppTheme.LIGHT) {
                CompositionLocalProvider(LocalCharaIcons provides icons) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
                    com.example.wowagoodsproject.component.SetGoodsDetailDialog(set, comps, initialComponent = if (selected) comps[0] else null, onDismiss = {}, onToggleGotten = {})
                }
            }
        }
        compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        val window = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window ?: compose.activity.window
        val view = window.decorView
        val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        File("build/layout-shots").apply { mkdirs() }.let { File(it, "$name.png") }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun setDialogPortrait() = setDialog("set_dialog_port", "w400dp-h860dp-port", selected = true)
    @Test fun setDialogLandscape() = setDialog("set_dialog_land", "w891dp-h411dp-land", selected = true)
    @Test fun setDialogLandscapeNoPick() = setDialog("set_dialog_land_nopick", "w891dp-h411dp-land", selected = false)
    @Test fun setDialogTablet() = setDialog("set_dialog_tablet", "w1280dp-h800dp-land", selected = true)

    /** 굿즈 상세: 시리즈명 크기, 캐릭터 칩(이름은 사진 아래), 구매 정보·굿즈 정보 줄 아이콘 */
    @Test fun detailDialog() = detailShot("detail_dialog", shippingDate = "")
    @Test fun detailDialogShipping() = detailShot("detail_dialog_shipping", shippingDate = "2026-12-05")

    private fun detailShot(name: String, shippingDate: String) {
        RuntimeEnvironment.setQualifiers("w400dp-h860dp-port")
        compose.setContent {
            WowaGoodsProjectTheme(theme = AppTheme.LIGHT) {
                CompositionLocalProvider(LocalCharaIcons provides icons) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
                    com.example.wowagoodsproject.component.GoodsDetailDialog(
                        imgPath = "", series = "2.5버전 굿즈", chara = "에이메스,치사,카르티시아", category = "아크릴 스탠드", price = "15,000원",
                        isGotten = false, isPending = true, memo = "생일",
                        purchaseInfo = com.example.wowagoodsproject.component.PurchaseInfo("애니메이트", "2026-12-01", "2026-12-20"),
                        shippingDate = shippingDate, onToggleShipping = {}, onSavePendingInfo = {},
                        onDismiss = {}, onToggleGotten = {}, onSetPending = {}, onDelete = {}
                    )
                }
            }
        }
        compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        val window = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window ?: compose.activity.window
        val view = window.decorView
        val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        File("build/layout-shots").apply { mkdirs() }.let { File(it, "$name.png") }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** 시리즈별 묶음 목록을 시리즈 중간까지 내렸을 때 시리즈 머리말이 맨 위에 고정되는지 */
    private fun pinned(name: String, grid: Boolean, scrollTo: Int, scrollPx: Int) {
        RuntimeEnvironment.setQualifiers("w400dp-h860dp-port")
        val goods = (1..30).map { i ->
            com.example.wowagoodsproject.db.official.GoodsEntity(goodsUid = i, goodsSeries = if (i <= 20) "2.5버전" else "2.4버전",
                goodsReleaseDate = if (i <= 20) "2026-03-01" else "2026-01-01", goodsChara = "치사", goodsCategory = "키링 $i", goodsPrice = "1,000원")
        }
        compose.setContent {
            WowaGoodsProjectTheme(theme = AppTheme.LIGHT) {
                CompositionLocalProvider(LocalCharaIcons provides icons) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        com.example.wowagoodsproject.component.GoodsListContent(goods = goods, groupBySeries = true, isGridMode = grid, gridColumns = 3, onGoodsClick = {})
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(scrollTo)
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performTouchInput { swipeUp(startY = centerY, endY = centerY - scrollPx, durationMillis = 400) }
        compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        File("build/layout-shots").apply { mkdirs() }.let { File(it, "$name.png") }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun pinnedList() = pinned("pinned_list", grid = false, scrollTo = 5, scrollPx = 60)
    @Test fun pinnedGrid() = pinned("pinned_grid", grid = true, scrollTo = 2, scrollPx = 60)

    @Test fun pendingList() = pendingShot("pending_list", grid = false)
    @Test fun pendingGrid() = pendingShot("pending_grid", grid = true)

    private fun pendingShot(name: String, grid: Boolean) {
        RuntimeEnvironment.setQualifiers("w400dp-h860dp-port")
        val items = (1..6).map { i ->
            com.example.wowagoodsproject.db.official.GoodsEntity(
                goodsUid = i, goodsSeries = if (i <= 3) "2.5버전" else "2.4버전", goodsReleaseDate = if (i <= 3) "2025-08-01" else "2025-06-01",
                goodsChara = listOf("치사", "카르티시아,에이메스", "수수")[i % 3], goodsCategory = "키링", goodsPrice = "${i}0,000원",
                goodsStatus = "PENDING", goodsPurchaseStore = if (i % 2 == 0) "애니메이트" else "",
                goodsPurchaseDate = if (i % 3 == 0) "2025-07-01" else "", goodsReceiveDate = if (i == 1) "2025-01-01" else if (i % 2 == 0) "2026-12-30" else "",
                goodsShippingDate = if (i == 2) "2026-12-01" else ""
            )
        }
        val bulk = com.example.wowagoodsproject.screen.mypage.PendingBulk(0, false, 0, {}, {}, {}, {}, {})
        compose.setContent {
            WowaGoodsProjectTheme(theme = AppTheme.LIGHT) {
                CompositionLocalProvider(LocalCharaIcons provides icons) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        com.example.wowagoodsproject.screen.mypage.PendingGoodsList(
                            items = items, selectionMode = false, isSelected = { false }, onToggle = {}, bulk = bulk,
                            isGridMode = grid, gridColumns = 2
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        File("build/layout-shots").apply { mkdirs() }.let { File(it, "$name.png") }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun cards() {
        RuntimeEnvironment.setQualifiers("w400dp-h860dp-port")
        val many = (1..12).joinToString(",") { listOf("카르티시아", "치사", "에이메스", "수수")[it % 4] + if (it > 4) "$it" else "" }
        compose.setContent {
            WowaGoodsProjectTheme(theme = AppTheme.LIGHT) {
                CompositionLocalProvider(LocalCharaIcons provides icons) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.width(180.dp)) { GoodsGridItem("", "2.5버전", "에이메스,치사", "키링", "15,000원", false, memo = "", compact = false) }
                                Box(Modifier.width(180.dp)) { GoodsGridItem("", "2.5버전", many, "아크릴 스탠드", "30,000원", true, memo = "단체", compact = false) }
                            }
                            GoodsListItem("", "2.5버전", "수수,카르티시아", "캔뱃지", "5,000원", true, memo = "")
                            GoodsListItem("", "2.5버전", many, "포스터", "8,000원", false, memo = "")
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        File("build/layout-shots").apply { mkdirs() }.let { File(it, "goods_cards.png") }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
