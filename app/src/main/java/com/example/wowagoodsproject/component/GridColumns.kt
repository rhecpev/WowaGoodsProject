package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import android.content.Context
import com.example.wowagoodsproject.App
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.wowagoodsproject.db.official.GoodsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

const val GRID_COLUMNS_MIN = 1
const val GRID_COLUMNS_MAX = 10

/**
 * 이 화면의 그리드 한 줄 개수.
 * 사용자가 정한 값이 있으면 화면 방향과 상관없이 그 개수 그대로 놓고, 없으면 화면 너비에 맞춘다.
 */
@Composable
fun rememberGridColumns(listModeViewModel: ListModeViewModel, widthSizeClass: WindowWidthSizeClass): Int {
    val saved by listModeViewModel.gridColumns.collectAsState()
    if (saved in GRID_COLUMNS_MIN..GRID_COLUMNS_MAX) return saved
    return when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> 2
        WindowWidthSizeClass.Medium -> 3
        else -> 4
    }
}

/** 그리드를 처음 볼 때 한 줄 개수를 바꾸는 곳을 한 번만 알려 준다. 목록이 [request] 하면 앱 틀의 [GridColumnsGuideHost] 가 띄운다. */
object GridColumnsGuide {
    private const val KEY = "grid_columns_guide_seen"
    private val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
    private var seen = prefs.getBoolean(KEY, false)
    val visible = MutableStateFlow(false)

    fun request() {
        if (!seen) visible.value = true
    }

    fun done() {
        seen = true
        visible.value = false
        prefs.edit().putBoolean(KEY, true).apply()
    }
}

/** 굿즈가 있는 목록이 그리드로 그려질 때 부른다 */
@Composable
fun GridColumnsGuideTrigger(isGridMode: Boolean) {
    LaunchedEffect(isGridMode) { if (isGridMode) GridColumnsGuide.request() }
}

/** 첫 그리드 안내 창. '개수 바꾸기'를 누르면 보던 목록 위에서 바로 개수 창([GridColumnsDialog])을 연다. */
@Composable
fun GridColumnsGuideHost(listModeViewModel: ListModeViewModel, widthSizeClass: WindowWidthSizeClass) {
    val visible by GridColumnsGuide.visible.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    if (visible) AppAlertDialog(
        onDismissRequest = { GridColumnsGuide.done() },
        icon = { Icon(Icons.Default.GridView, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(tr(R.string.grid_columns_guide_title)) },
        text = {
            Column {
                Text(tr(R.string.grid_columns_guide_body))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = listOf(tr(R.string.nav_mypage), tr(R.string.mypage_tab_settings), tr(R.string.grid_columns_setting)).joinToString(" → "),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = { TextButton(onClick = { GridColumnsGuide.done() }) { ButtonLabel(tr(R.string.common_ok)) } },
        confirmButton = {
            TextButton(onClick = { GridColumnsGuide.done(); picking = true }) {
                ButtonLabel(tr(R.string.grid_columns_guide_change), fontWeight = FontWeight.Bold)
            }
        }
    )
    if (picking) GridColumnsDialog(listModeViewModel, widthSizeClass, onDismiss = { picking = false })
}

/** 미리보기 굿즈: 굿즈가 가장 많은 공식 시리즈. 시리즈가 섞이면 줄 끝이 비어 개수를 알아보기 어렵다 */
private suspend fun loadGridSample(): List<GoodsEntity> = withContext(Dispatchers.IO) {
    App.database.goodsDao().getAll().groupBy { it.goodsSeries }.values.maxByOrNull { it.size }.orEmpty().take(60)
}

/**
 * 굿즈 그리드 한 줄 개수를 고르는 전체 화면 창(설정 탭 · 첫 그리드 안내).
 * 실제 굿즈 목록을 실제 크기로 보여 주고, 아래 막대를 움직이면 그 개수로 바뀐다. 저장해야 남는다.
 */
@Composable
fun GridColumnsDialog(listModeViewModel: ListModeViewModel, widthSizeClass: WindowWidthSizeClass, onDismiss: () -> Unit) {
    val saved = rememberGridColumns(listModeViewModel, widthSizeClass)
    var draft by rememberSaveable { mutableIntStateOf(saved) }
    // null 이면 읽는 중
    val sample by produceState<List<GoodsEntity>?>(null) { value = loadGridSample() }
    // 바꾸는 곳을 이미 찾았으므로 첫 안내는 띄우지 않는다
    LaunchedEffect(Unit) { GridColumnsGuide.done() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().pageBackground(),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                PageTitle(tr(R.string.grid_columns_setting), Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val goods = sample
                    if (goods == null) CircularProgressIndicator()
                    // 이 창에는 떠 있는 하단 메뉴가 없다
                    else CompositionLocalProvider(LocalBottomOverlap provides 0.dp) {
                        GoodsListContent(goods = goods, isGridMode = true, gridColumns = draft, onGoodsClick = {})
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    GridColumnsSlider(draft) { draft = it }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { ButtonLabel(tr(R.string.common_cancel)) }
                        Spacer(modifier = Modifier.width(4.dp))
                        TextButton(onClick = {
                            // 그대로 저장하면 자동(화면 너비에 맞춤)을 유지한다
                            if (draft != saved) listModeViewModel.setGridColumns(draft)
                            onDismiss()
                        }) { ButtonLabel(tr(R.string.common_save), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

/**
 * 한 줄 개수 막대.
 * 앱의 선 스타일에 맞춰 두꺼운 둥근 트랙 대신 2dp 선 + 칸마다 작은 눈금, 손잡이는 강조색 세로 막대로 그린다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GridColumnsSlider(columns: Int, onChange: (Int) -> Unit) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.outlineVariant
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.GridView,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        // 숫자가 두 자리가 되어도 슬라이더가 밀리지 않게 폭을 잡아 둔다.
        Text(
            text = buildAnnotatedString {
                val (before, after) = tr(R.string.grid_per_row, "\u0000").split("\u0000").let { it[0] to it.getOrElse(1) { "" } }
                append(before)
                withStyle(SpanStyle(color = active, fontWeight = FontWeight.Bold)) { append("$columns") }
                append(after)
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Slider(
            value = columns.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = GRID_COLUMNS_MIN.toFloat()..GRID_COLUMNS_MAX.toFloat(),
            steps = GRID_COLUMNS_MAX - GRID_COLUMNS_MIN - 1,
            interactionSource = interaction,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 20.dp)
                        .background(active)
                )
            },
            track = { state ->
                val range = state.valueRange
                val fraction = ((state.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                ) {
                    val y = size.height / 2f
                    val line = 2.dp.toPx()
                    val activeEnd = size.width * fraction
                    drawLine(inactive, Offset(0f, y), Offset(size.width, y), strokeWidth = line)
                    drawLine(active, Offset(0f, y), Offset(activeEnd, y), strokeWidth = line)
                    // 칸마다 작은 세로 눈금. 지나온 눈금은 강조색.
                    val count = GRID_COLUMNS_MAX - GRID_COLUMNS_MIN
                    val tick = 6.dp.toPx()
                    for (i in 0..count) {
                        val x = size.width * i / count
                        drawLine(
                            color = if (x <= activeEnd) active else inactive,
                            start = Offset(x, y - tick / 2f),
                            end = Offset(x, y + tick / 2f),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            },
            modifier = Modifier.weight(1f)
        )
    }
}
