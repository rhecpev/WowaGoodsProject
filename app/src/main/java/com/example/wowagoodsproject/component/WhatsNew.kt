package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.ui.theme.AppStyles
import com.example.wowagoodsproject.i18n.tr

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import com.example.wowagoodsproject.R
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.BuildConfig

/**
 * 변경점 한 묶음. 제목 아래에 항목을 점으로 늘어놓는다.
 * [beforeImage]/[afterImage] 를 주면 제목 아래에 이전 버전·이번 버전 화면 사진을 나란히 보여 준다(한쪽만 있어도 된다).
 */
data class ReleaseSection(
    val title: String,
    val items: List<String>,
    @DrawableRes val beforeImage: Int? = null,
    @DrawableRes val afterImage: Int? = null
)

/**
 * 버전별 변경점. 새 버전을 낼 때 여기에 추가하면
 * 업데이트 후 처음 앱을 열 때 한 번 보여 주고, 마이페이지 → 앱 정보 → 변경점에서 다시 볼 수 있다.
 */
object ReleaseNotes {

    // 문구는 strings.xml(i18n/strings_09_release.txt). 언어를 바꾸면 그 언어로 다시 읽도록 매번 만든다.
    private val notes: Map<String, List<ReleaseSection>> get() = mapOf(
        "3.9" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_9_01),
                items = listOf(tr(R.string.rn_3_9_02), tr(R.string.rn_3_9_03), tr(R.string.rn_3_9_04), tr(R.string.rn_3_9_05))
            ),
            ReleaseSection(
                tr(R.string.rn_3_9_06),
                items = listOf(tr(R.string.rn_3_9_07), tr(R.string.rn_3_9_08))
            ),
            ReleaseSection(
                tr(R.string.rn_3_9_09),
                items = listOf(tr(R.string.rn_3_9_10), tr(R.string.rn_3_9_11), tr(R.string.rn_3_9_12), tr(R.string.rn_3_9_13))
            )
        ),
        "3.8" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_8_01),
                items = listOf(tr(R.string.rn_3_8_02), tr(R.string.rn_3_8_03))
            ),
            ReleaseSection(
                tr(R.string.rn_3_8_04),
                items = listOf(tr(R.string.rn_3_8_05), tr(R.string.rn_3_8_06))
            ),
            ReleaseSection(
                tr(R.string.rn_3_8_07),
                items = listOf(tr(R.string.rn_3_8_08), tr(R.string.rn_3_8_09))
            ),
            ReleaseSection(
                tr(R.string.rn_3_8_10),
                items = listOf(tr(R.string.rn_3_8_11), tr(R.string.rn_3_8_12), tr(R.string.rn_3_8_13), tr(R.string.rn_3_8_14))
            )
        ),
        "3.7" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_7_01),
                items = listOf(tr(R.string.rn_3_7_02), tr(R.string.rn_3_7_03), tr(R.string.rn_3_7_04))
            ),
            ReleaseSection(
                tr(R.string.rn_3_7_05),
                items = listOf(tr(R.string.rn_3_7_06), tr(R.string.rn_3_7_07), tr(R.string.rn_3_7_08))
            ),
            ReleaseSection(
                tr(R.string.rn_3_7_09),
                items = listOf(tr(R.string.rn_3_7_10), tr(R.string.rn_3_7_11), tr(R.string.rn_3_7_12))
            ),
            ReleaseSection(
                tr(R.string.rn_3_7_13),
                items = listOf(tr(R.string.rn_3_7_14), tr(R.string.rn_3_7_15), tr(R.string.rn_3_7_16), tr(R.string.rn_3_7_17), tr(R.string.rn_3_7_18))
            ),
            ReleaseSection(
                tr(R.string.rn_3_7_19),
                items = listOf(tr(R.string.rn_3_7_20), tr(R.string.rn_3_7_21))
            )
        ),
        "3.6" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_6_16),
                items = listOf(tr(R.string.rn_3_6_17))
            ),
            ReleaseSection(
                tr(R.string.rn_3_6_11),
                items = listOf(tr(R.string.rn_3_6_12), tr(R.string.rn_3_6_13), tr(R.string.rn_3_6_14), tr(R.string.rn_3_6_15))
            ),
            ReleaseSection(
                tr(R.string.rn_3_6_01),
                items = listOf(tr(R.string.rn_3_6_02), tr(R.string.rn_3_6_03))
            ),
            ReleaseSection(
                tr(R.string.rn_3_6_04),
                items = listOf(tr(R.string.rn_3_6_05), tr(R.string.rn_3_6_06), tr(R.string.rn_3_6_07), tr(R.string.rn_3_6_08), tr(R.string.rn_3_6_09), tr(R.string.rn_3_6_10))
            )
        ),
        "3.5" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_5_01),
                items = listOf(tr(R.string.rn_3_5_02), tr(R.string.rn_3_5_03))
            ),
            ReleaseSection(
                tr(R.string.rn_3_5_04),
                items = listOf(tr(R.string.rn_3_5_05), tr(R.string.rn_3_5_06))
            ),
            ReleaseSection(
                tr(R.string.rn_3_5_07),
                items = listOf(tr(R.string.rn_3_5_08), tr(R.string.rn_3_5_09))
            ),
            ReleaseSection(
                tr(R.string.rn_3_5_10),
                items = listOf(tr(R.string.rn_3_5_11), tr(R.string.rn_3_5_12), tr(R.string.rn_3_5_13))
            ),
            ReleaseSection(
                tr(R.string.rn_3_5_14),
                items = listOf(tr(R.string.rn_3_5_24), tr(R.string.rn_3_5_25), tr(R.string.rn_3_5_15), tr(R.string.rn_3_5_16), tr(R.string.rn_3_5_17))
            ),
            ReleaseSection(
                tr(R.string.rn_3_5_18),
                items = listOf(tr(R.string.rn_3_5_19))
            ),
            ReleaseSection(
                tr(R.string.rn_3_5_20),
                items = listOf(tr(R.string.rn_3_5_21), tr(R.string.rn_3_5_22), tr(R.string.rn_3_5_23))
            )
        ),
        "3.4" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_4_01),
                items = listOf(tr(R.string.rn_3_4_02))
            ),
            ReleaseSection(
                tr(R.string.rn_3_4_03),
                items = listOf(tr(R.string.rn_3_4_04))
            ),
            ReleaseSection(
                tr(R.string.rn_3_4_05),
                items = listOf(tr(R.string.rn_3_4_06))
            )
        ),
        "3.3" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_3_01),
                items = listOf(tr(R.string.rn_3_3_02), tr(R.string.rn_3_3_03), tr(R.string.rn_3_3_04), tr(R.string.rn_3_3_05))
            ),
            ReleaseSection(
                tr(R.string.rn_3_3_06),
                items = listOf(tr(R.string.rn_3_3_07), tr(R.string.rn_3_3_08))
            )
        ),
        "3.2" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_2_01),
                items = listOf(tr(R.string.rn_3_2_02), tr(R.string.rn_3_2_03))
            ),
            ReleaseSection(
                tr(R.string.rn_3_2_04),
                items = listOf(tr(R.string.rn_3_2_13), tr(R.string.rn_3_2_12), tr(R.string.rn_3_2_05), tr(R.string.rn_3_2_06), tr(R.string.rn_3_2_07), tr(R.string.rn_3_2_08))
            ),
            ReleaseSection(
                tr(R.string.rn_3_2_09),
                items = listOf(tr(R.string.rn_3_2_10), tr(R.string.rn_3_2_11))
            )
        ),
        "3.1" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_1_01),
                items = listOf(
                    tr(R.string.rn_3_1_02),
                    tr(R.string.rn_3_1_03),
                    tr(R.string.rn_3_1_04),
                    tr(R.string.rn_3_1_05),
                    tr(R.string.rn_3_1_06)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_1_07),
                items = listOf(
                    tr(R.string.rn_3_1_08),
                    tr(R.string.rn_3_1_09),
                    tr(R.string.rn_3_1_10),
                    tr(R.string.rn_3_1_11),
                    tr(R.string.rn_3_1_12),
                    tr(R.string.rn_3_1_13)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_1_14),
                items = listOf(
                    tr(R.string.rn_3_1_15),
                    tr(R.string.rn_3_1_16),
                    tr(R.string.rn_3_1_17)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_1_18),
                items = listOf(
                    tr(R.string.rn_3_1_19),
                    tr(R.string.rn_3_1_20),
                    tr(R.string.rn_3_1_21),
                    tr(R.string.rn_3_1_22),
                    tr(R.string.rn_3_1_23)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_1_24),
                items = listOf(
                    tr(R.string.rn_3_1_25),
                    tr(R.string.rn_3_1_26),
                    tr(R.string.rn_3_1_27),
                    tr(R.string.rn_3_1_28)
                )
            )
        ),
        "3.0" to listOf(
            ReleaseSection(
                tr(R.string.rn_3_0_01),
                beforeImage = R.drawable.whatsnew_3_0_design_before,
                afterImage = R.drawable.whatsnew_3_0_design_after,
                items = listOf(
                    tr(R.string.rn_3_0_02),
                    tr(R.string.rn_3_0_03),
                    tr(R.string.rn_3_0_04),
                    tr(R.string.rn_3_0_05),
                    tr(R.string.rn_3_0_06)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_0_07),
                beforeImage = R.drawable.whatsnew_3_0_mypage_before,
                afterImage = R.drawable.whatsnew_3_0_mypage_after,
                items = listOf(
                    tr(R.string.rn_3_0_08),
                    tr(R.string.rn_3_0_09),
                    tr(R.string.rn_3_0_10),
                    tr(R.string.rn_3_0_11),
                    tr(R.string.rn_3_0_12)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_0_13),
                beforeImage = R.drawable.whatsnew_3_0_chara_before,
                afterImage = R.drawable.whatsnew_3_0_chara_after,
                items = listOf(
                    tr(R.string.rn_3_0_14),
                    tr(R.string.rn_3_0_15),
                    tr(R.string.rn_3_0_16)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_0_17),
                beforeImage = R.drawable.whatsnew_3_0_filter_before,
                afterImage = R.drawable.whatsnew_3_0_filter_after,
                items = listOf(
                    tr(R.string.rn_3_0_18),
                    tr(R.string.rn_3_0_19),
                    tr(R.string.rn_3_0_20)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_0_21),
                afterImage = R.drawable.whatsnew_3_0_set_after,
                items = listOf(
                    tr(R.string.rn_3_0_22),
                    tr(R.string.rn_3_0_23),
                    tr(R.string.rn_3_0_24),
                    tr(R.string.rn_3_0_25),
                    tr(R.string.rn_3_0_26)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_3_0_27),
                listOf(
                    tr(R.string.rn_3_0_28),
                    tr(R.string.rn_3_0_29),
                    tr(R.string.rn_3_0_30),
                    tr(R.string.rn_3_0_31)
                )
            )
        ),
        "2.6" to listOf(
            ReleaseSection(
                tr(R.string.rn_2_6_01),
                listOf(
                    tr(R.string.rn_2_6_02),
                    tr(R.string.rn_2_6_03),
                    tr(R.string.rn_2_6_04)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_6_05),
                listOf(
                    tr(R.string.rn_2_6_06),
                    tr(R.string.rn_2_6_07),
                    tr(R.string.rn_2_6_08)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_6_09),
                listOf(
                    tr(R.string.rn_2_6_10),
                    tr(R.string.rn_2_6_11),
                    tr(R.string.rn_2_6_12),
                    tr(R.string.rn_2_6_13),
                    tr(R.string.rn_2_6_14)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_6_15),
                listOf(
                    tr(R.string.rn_2_6_16),
                    tr(R.string.rn_2_6_17),
                    tr(R.string.rn_2_6_18),
                    tr(R.string.rn_2_6_19),
                    tr(R.string.rn_2_6_20),
                    tr(R.string.rn_2_6_21),
                    tr(R.string.rn_2_6_22)
                )
            )
        ),
        "2.5" to listOf(
            ReleaseSection(
                tr(R.string.rn_2_5_01),
                listOf(
                    tr(R.string.rn_2_5_02),
                    tr(R.string.rn_2_5_03),
                    tr(R.string.rn_2_5_04)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_5_05),
                listOf(
                    tr(R.string.rn_2_5_06),
                    tr(R.string.rn_2_5_07),
                    tr(R.string.rn_2_5_08)
                )
            )
        ),
        "2.4" to listOf(
            ReleaseSection(
                tr(R.string.rn_2_4_01),
                listOf(
                    tr(R.string.rn_2_4_02),
                    tr(R.string.rn_2_4_03)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_4_04),
                listOf(
                    tr(R.string.rn_2_4_05),
                    tr(R.string.rn_2_4_06),
                    tr(R.string.rn_2_4_07)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_4_08),
                listOf(
                    tr(R.string.rn_2_4_09),
                    tr(R.string.rn_2_4_10),
                    tr(R.string.rn_2_4_11),
                    tr(R.string.rn_2_4_12),
                    tr(R.string.rn_2_4_13)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_4_14),
                listOf(
                    tr(R.string.rn_2_4_15),
                    tr(R.string.rn_2_4_16)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_4_17),
                listOf(
                    tr(R.string.rn_2_4_18),
                    tr(R.string.rn_2_4_19)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_4_20),
                listOf(
                    tr(R.string.rn_2_4_21),
                    tr(R.string.rn_2_4_22)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_4_23),
                listOf(
                    tr(R.string.rn_2_4_24),
                    tr(R.string.rn_2_4_25),
                    tr(R.string.rn_2_4_26)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_4_27),
                listOf(tr(R.string.rn_2_4_28))
            )
        ),
        "2.3" to listOf(
            ReleaseSection(
                tr(R.string.rn_2_3_01),
                listOf(
                    tr(R.string.rn_2_3_02),
                    tr(R.string.rn_2_3_03),
                    tr(R.string.rn_2_3_04)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_3_05),
                listOf(tr(R.string.rn_2_3_06))
            ),
            ReleaseSection(
                tr(R.string.rn_2_3_07),
                listOf(
                    tr(R.string.rn_2_3_08),
                    tr(R.string.rn_2_3_09),
                    tr(R.string.rn_2_3_10)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_3_11),
                listOf(tr(R.string.rn_2_3_12))
            ),
            ReleaseSection(
                tr(R.string.rn_2_3_13),
                listOf(tr(R.string.rn_2_3_14))
            )
        ),
        "2.2" to listOf(
            ReleaseSection(
                tr(R.string.rn_2_2_01),
                listOf(
                    tr(R.string.rn_2_2_02),
                    tr(R.string.rn_2_2_03),
                    tr(R.string.rn_2_2_04)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_2_05),
                listOf(tr(R.string.rn_2_2_06))
            ),
            ReleaseSection(
                tr(R.string.rn_2_2_07),
                listOf(tr(R.string.rn_2_2_08))
            ),
            ReleaseSection(
                tr(R.string.rn_2_2_09),
                listOf(
                    tr(R.string.rn_2_2_10),
                    tr(R.string.rn_2_2_11)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_2_12),
                listOf(
                    tr(R.string.rn_2_2_13),
                    tr(R.string.rn_2_2_14),
                    tr(R.string.rn_2_2_15)
                )
            ),
            ReleaseSection(
                tr(R.string.rn_2_2_16),
                listOf(tr(R.string.rn_2_2_17))
            )
        )
    )

    private const val PREFS = "wowa_prefs"
    private const val KEY_SEEN_VERSION = "whats_new_seen_version"

    val currentVersion: String get() = BuildConfig.VERSION_NAME.removeSuffix("-test").removeSuffix("-qa")

    /** 적어 둔 모든 버전의 변경점. 최신 버전이 앞 */
    fun allVersions(): List<Pair<String, List<ReleaseSection>>> =
        notes.entries.sortedWith { a, b -> compareVersions(b.key, a.key) }.map { it.key to it.value }

    /** "3.1" 과 "3.0.1" 처럼 점으로 나뉜 숫자를 앞에서부터 견준다 */
    internal fun compareVersions(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = (x.getOrNull(i) ?: 0) - (y.getOrNull(i) ?: 0)
            if (d != 0) return d
        }
        return 0
    }

    /** 지금 버전의 변경점. 적어 둔 게 없으면 null. */
    fun forCurrentVersion(): List<ReleaseSection>? = notes[currentVersion]

    /** 이 버전으로 업데이트한 뒤 아직 변경점을 보여 주지 않았는지 */
    fun shouldShow(context: Context): Boolean =
        forCurrentVersion() != null && seenVersion(context) != currentVersion

    /** 봤다고 기록한다. 첫 설치처럼 보여 줄 필요가 없을 때도 부른다. */
    fun markSeen(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SEEN_VERSION, currentVersion)
            .apply()
    }

    private fun seenVersion(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SEEN_VERSION, null)
}

/** 변경점 다이얼로그. 내용이 길어 스크롤된다. */
@Composable
fun WhatsNewDialog(
    version: String,
    sections: List<ReleaseSection>,
    onDismiss: () -> Unit
) {
    // 섹션 하나가 한 페이지. 옆으로 밀어 넘기거나 아래 이전/다음 버튼으로 넘긴다.
    val pagerState = rememberPagerState { sections.size }
    val scope = rememberCoroutineScope()
    // 사진이 있는 섹션이 있으면 페이지를 화면 높이에 맞춰 키운다(낮은 가로 화면에서는 줄어들고 페이지 안에서 스크롤).
    val hasImages = sections.any { it.beforeImage != null || it.afterImage != null }
    val screenHeight = LocalConfiguration.current.screenHeightDp
    // 팝업의 제목·페이지 표시·버튼·여백이 약 250dp 를 쓰므로, 그만큼은 남겨야 낮은 가로 화면에서도 아래가 잘리지 않는다.
    // 사진이 없어도 낮은 가로 화면에서는 줄인다(320dp 고정이면 페이지 표시·버튼이 화면 밖으로 밀린다).
    val pageHeight = if (hasImages) {
        minOf(screenHeight * 0.6f, screenHeight - 250f).dp.coerceIn(120.dp, 560.dp)
    } else minOf(320f, screenHeight - 250f).dp.coerceAtLeast(120.dp)
    var zoomed by remember { mutableStateOf<Int?>(null) }
    zoomed?.let { res -> FullScreenImageViewer(model = res, onDismiss = { zoomed = null }) }
    val page = pagerState.currentPage
    val isLast = page >= sections.lastIndex

    AppAlertDialog(

        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.whatsnew_title, version)) },
        text = {
            Column {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 16.dp,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(pageHeight)
                ) { index ->
                    val section = sections[index]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (section.beforeImage != null || section.afterImage != null) {
                            BeforeAfterImages(
                                before = section.beforeImage,
                                after = section.afterImage,
                                onZoom = { zoomed = it }
                            )
                        }
                        section.items.forEach { item ->
                            Row {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(14.dp)
                                )
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                if (sections.size > 1) {
                    Spacer(modifier = Modifier.height(12.dp))
                    // 페이지 표시: 짧은 선을 늘어놓고 지금 페이지만 길고 진하게.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        sections.indices.forEach { i ->
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .width(if (i == page) 20.dp else 10.dp)
                                    .height(3.dp)
                                    .background(
                                        if (i == page) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${page + 1} / ${sections.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        },
        dismissButton = if (page > 0) {
            {
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(page - 1) } }) {
                    ButtonLabel(tr(R.string.common_prev))
                }
            }
        } else null,
        confirmButton = {
            TextButton(onClick = {
                if (isLast) onDismiss() else scope.launch { pagerState.animateScrollToPage(page + 1) }
            }) { ButtonLabel(if (isLast) tr(R.string.common_ok) else tr(R.string.common_next)) }
        }
    )
}

/**
 * 변경점 페이지의 비포·애프터 사진. 이전 버전(회색 선)·이번 버전(강조색 선) 이름표 아래에 화면 사진을 나란히 둔다.
 * 한쪽만 있으면 그 사진만 절반 폭으로 둔다. 누르면 전체 화면으로 크게 본다.
 */
@Composable
internal fun BeforeAfterImages(
    @DrawableRes before: Int?,
    @DrawableRes after: Int?,
    onZoom: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(before to tr(R.string.whatsnew_before), after to tr(R.string.whatsnew_after)).forEach { (res, label) ->
            Column(modifier = Modifier.weight(1f)) {
                if (res != null) {
                    val isAfter = res == after
                    val lineColor = if (isAfter) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = lineColor
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 4.dp)
                            .height(2.dp)
                            .background(lineColor)
                    )
                    Image(
                        painter = painterResource(res),
                        contentDescription = if (isAfter) tr(R.string.whatsnew_after_desc) else tr(R.string.whatsnew_before_desc),
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            .clickable { onZoom(res) }
                    )
                }
            }
        }
    }
}
