package com.example.wowagoodsproject.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/** 휠에서 고를 수 있는 연도: 2020년(명조 굿즈 이전 여유)부터 올해 + 3년까지 */
internal fun wheelYears(): List<Int> = (2020..Calendar.getInstance().get(Calendar.YEAR) + 3).toList()

/** 앱 언어로 연·월·일 글자(예: 2026년 / 2026 / 2026年, 12월 / Dec / 12月, 7일 / 7 / 7日) */
private fun wheelLabel(skeleton: String, locale: Locale, year: Int, month: Int, day: Int): String {
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    val cal = Calendar.getInstance().apply { clear(); set(year, month, day) }
    return java.text.SimpleDateFormat(pattern, locale).format(cal.time)
}

/**
 * 연 · 월 · 일 룰렛(휠) 세 개. 위아래로 굴리면 가운데 줄에 멈추고, 멈춘 값으로 [onChange] 를 부른다.
 * 달이 바뀌어 그 날짜가 없어지면(31일 → 2월) 그 달의 마지막 날로 맞춘다.
 * 가운데 줄은 위아래 얇은 선으로 표시한다(앱의 선 스타일).
 *
 * @param date "yyyy-MM-dd"
 * @param visibleRows 한 번에 보이는 줄 수(홀수)
 */
@Composable
fun DateWheelPicker(
    date: String,
    onChange: (String) -> Unit,
    locale: Locale,
    modifier: Modifier = Modifier,
    visibleRows: Int = 5,
    rowHeight: Dp = 40.dp
) {
    val month = CalendarMonth.of(date) ?: CalendarMonth.today()
    val day = date.substringAfterLast('-').toIntOrNull()?.coerceIn(1, month.dayCount) ?: 1
    val years = remember { wheelYears().let { if (month.year in it) it else (it + month.year).sorted() } }
    val latestOnChange by rememberUpdatedState(onChange)

    fun emit(y: Int, m: Int, d: Int) {
        val target = CalendarMonth(y, m)
        latestOnChange(target.dateString(d.coerceIn(1, target.dayCount)))
    }

    Box(modifier = modifier.fillMaxWidth().height(rowHeight * visibleRows), contentAlignment = Alignment.Center) {
        // 가운데(고른 줄) 위아래 선
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(rowHeight * (visibleRows / 2) - 1.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(rowHeight))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
        Row(modifier = Modifier.fillMaxSize()) {
            Wheel(
                count = years.size,
                index = years.indexOf(month.year).coerceAtLeast(0),
                label = { wheelLabel("y", locale, years[it], 0, 1) },
                onSelect = { emit(years[it], month.month, day) },
                visibleRows = visibleRows, rowHeight = rowHeight,
                modifier = Modifier.weight(1.3f)
            )
            Wheel(
                count = 12,
                index = month.month,
                label = { wheelLabel("MMM", locale, 2000, it, 1) },
                onSelect = { emit(month.year, it, day) },
                visibleRows = visibleRows, rowHeight = rowHeight,
                modifier = Modifier.weight(1f)
            )
            // 날 수가 달마다 달라 달이 바뀌면 휠을 새로 만든다.
            key(month.year, month.month) {
                Wheel(
                    count = month.dayCount,
                    index = day - 1,
                    label = { wheelLabel("d", locale, 2000, 0, it + 1) },
                    onSelect = { emit(month.year, month.month, it + 1) },
                    visibleRows = visibleRows, rowHeight = rowHeight,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * 휠 하나. 위아래에 빈 줄을 두어 첫 값과 마지막 값도 가운데에 올 수 있게 하고, 굴리기를 놓으면 가장 가까운 줄에 붙는다.
 * 가운데에서 멀수록 옅게 보인다. 줄을 누르면 그 줄로 굴러간다.
 */
@Composable
private fun Wheel(
    count: Int,
    index: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
    visibleRows: Int,
    rowHeight: Dp,
    modifier: Modifier
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = index)
    val scope = rememberCoroutineScope()
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val centerIndex by remember {
        derivedStateOf {
            (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0).coerceIn(0, count - 1)
        }
    }
    val latestOnSelect by rememberUpdatedState(onSelect)
    // 밖에서 값이 바뀌면(달력에서 날짜를 고름 등) 그 줄로 옮긴다.
    LaunchedEffect(index) {
        if (!state.isScrollInProgress && centerIndex != index) state.scrollToItem(index)
    }
    // 굴리기가 멈추면 가운데 줄 값을 알린다.
    // 지금 값(index)은 늘 최신으로 비교한다(처음 값과 비교하면 한 칸 굴렸다 되돌렸을 때 알리지 않아 날짜가 안 바뀌었다).
    val latestIndex by rememberUpdatedState(index)
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect { if (centerIndex != latestIndex) latestOnSelect(centerIndex) }
    }
    val pad = rowHeight * (visibleRows / 2)
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = pad),
        modifier = modifier.fillMaxHeight()
    ) {
        items(count) { i ->
            val distance = kotlin.math.abs(i - centerIndex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .clickable { scope.launch { state.animateScrollToItem(i) } },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(i),
                    style = if (distance == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    fontWeight = if (distance == 0) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (distance == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.alpha(
                        when (distance) {
                            0 -> 1f
                            1 -> 0.6f
                            else -> 0.3f
                        }
                    )
                )
            }
        }
    }
}
