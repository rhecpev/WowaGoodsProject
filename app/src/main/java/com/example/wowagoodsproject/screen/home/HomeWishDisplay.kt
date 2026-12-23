package com.example.wowagoodsproject.screen.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.navigation.usesFloatingNav
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

/**
 * 홈 위시 굿즈 카드의 보기 방식(리스트/그리드)과 그리드 한 줄 개수.
 * 설정 탭 '홈 - 위시 굿즈 보기'를 누르면 실제 홈을 바꾸기 모드로 열어 미리 보며 고르고 저장한다([SeriesColumns] 와 같은 방식).
 */
object HomeWishDisplay {
    const val COLUMNS_MIN = 2
    const val COLUMNS_MAX = 6
    private const val KEY_GRID = "home_wish_grid"
    private const val KEY_COLUMNS = "home_wish_columns"
    private val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)

    // 고른 적이 없으면 태블릿은 그리드, 휴대폰은 리스트
    val isGrid = MutableStateFlow(prefs.getBoolean(KEY_GRID, usesFloatingNav(App.appContext.resources.configuration)))
    val columns = MutableStateFlow(prefs.getInt(KEY_COLUMNS, 4).coerceIn(COLUMNS_MIN, COLUMNS_MAX))

    /** 홈에서 바꾸는 중인지(하단 메뉴 대신 조절 줄이 온다) */
    val editing = MutableStateFlow(false)
    /** 바꾸는 중 미리 보이는 값. 저장해야 [isGrid]·[columns] 에 남는다 */
    val draftGrid = MutableStateFlow(false)
    val draftColumns = MutableStateFlow(4)

    fun startEdit() {
        draftGrid.value = isGrid.value
        draftColumns.value = columns.value
        editing.value = true
    }

    fun save() {
        isGrid.value = draftGrid.value
        columns.value = draftColumns.value
        prefs.edit().putBoolean(KEY_GRID, isGrid.value).putInt(KEY_COLUMNS, columns.value).apply()
    }

    /** 설정 줄 아래 작은 글씨: "리스트" 또는 "그리드 · 한 줄 4개" */
    @Composable
    fun summary(): String {
        val grid by isGrid.collectAsState()
        val n by columns.collectAsState()
        return if (grid) "${tr(R.string.view_mode_grid)} · ${tr(R.string.grid_per_row, n.toString())}" else tr(R.string.view_mode_list)
    }
}

/** 홈 위시 보기 바꾸기 중 하단 메뉴 자리의 조절 줄: 리스트/그리드 + (그리드) 한 줄 개수 + 취소·저장 */
@Composable
fun HomeWishDisplayBar(onDone: () -> Unit) {
    val grid by HomeWishDisplay.draftGrid.collectAsState()
    val columns by HomeWishDisplay.draftColumns.collectAsState()
    androidx.activity.compose.BackHandler(onBack = onDone)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                tr(R.string.home_wish_view),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf(false to tr(R.string.view_mode_list), true to tr(R.string.view_mode_grid)).forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = grid == value,
                        onClick = { HomeWishDisplay.draftGrid.value = value },
                        shape = SegmentedButtonDefaults.itemShape(i, 2)
                    ) { Text(label) }
                }
            }
            if (grid) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    text = tr(R.string.grid_per_row, columns.toString()),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(80.dp)
                )
                Slider(
                    value = columns.toFloat(),
                    onValueChange = { HomeWishDisplay.draftColumns.value = it.roundToInt().coerceIn(HomeWishDisplay.COLUMNS_MIN, HomeWishDisplay.COLUMNS_MAX) },
                    valueRange = HomeWishDisplay.COLUMNS_MIN.toFloat()..HomeWishDisplay.COLUMNS_MAX.toFloat(),
                    steps = HomeWishDisplay.COLUMNS_MAX - HomeWishDisplay.COLUMNS_MIN - 1,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDone, colors = colors) { ButtonLabel(tr(R.string.common_cancel)) }
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(onClick = { HomeWishDisplay.save(); onDone() }, colors = colors) {
                    ButtonLabel(tr(R.string.common_save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
