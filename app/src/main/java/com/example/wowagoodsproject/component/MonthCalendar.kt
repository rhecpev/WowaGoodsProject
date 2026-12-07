package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.ui.theme.AppStyles
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.AppLocale
import com.example.wowagoodsproject.i18n.tr
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

/**
 * 달력에서 보는 한 달. [month] 는 0(1월)~11(12월). 날짜는 앱 어디서나 "yyyy-MM-dd" 문자열로 다룬다.
 */
data class CalendarMonth(val year: Int, val month: Int) {
    fun plus(months: Int): CalendarMonth {
        val total = year * 12 + month + months
        return CalendarMonth(Math.floorDiv(total, 12), Math.floorMod(total, 12))
    }

    fun dateString(day: Int): String = "%04d-%02d-%02d".format(Locale.ROOT, year, month + 1, day)

    val dayCount: Int
        get() = Calendar.getInstance().run { clear(); set(year, month, 1); getActualMaximum(Calendar.DAY_OF_MONTH) }

    /** 1일의 요일(Calendar.SUNDAY..SATURDAY) */
    val firstWeekday: Int
        get() = Calendar.getInstance().run { clear(); set(year, month, 1); get(Calendar.DAY_OF_WEEK) }

    companion object {
        fun today(): CalendarMonth = Calendar.getInstance().let { CalendarMonth(it.get(Calendar.YEAR), it.get(Calendar.MONTH)) }

        /** "yyyy-MM-dd" 에서 그 달. 형식이 틀리면 null */
        fun of(date: String): CalendarMonth? {
            val parts = date.split('-')
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (m !in 1..12) return null
            return CalendarMonth(y, m - 1)
        }
    }
}

/** 오늘 날짜 "yyyy-MM-dd" */
internal fun todayString(): String = Calendar.getInstance().let {
    CalendarMonth(it.get(Calendar.YEAR), it.get(Calendar.MONTH)).dateString(it.get(Calendar.DAY_OF_MONTH))
}

/** 달력 맨 위 제목(예: 2026년 12월 / December 2026 / 2026年12月 / 2026年12月). 앱 언어 형식. */
private fun monthTitle(month: CalendarMonth, locale: Locale): String {
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM")
    val cal = Calendar.getInstance().apply { clear(); set(month.year, month.month, 1) }
    return java.text.SimpleDateFormat(pattern, locale).format(cal.time)
}

/**
 * 깔끔한 월 달력: 위에 '월 연도'와 ‹ › , 얇은 선, 작은 회색 요일 줄, 테두리 없는 날짜 숫자.
 * 고른 날은 채운 원, 오늘은 색 글자로 보여 준다. 좌우로 밀어도 달이 넘어간다.
 *
 * 구매 정보의 날짜 고르기([CalendarDatePickerDialog])와 구매예정 굿즈의 달력 보기가 같이 쓴다.
 *
 * @param markers 날짜마다 아래에 찍을 점 색(최대 3개). 없으면 빈 목록.
 */
@Composable
fun MonthCalendar(
    month: CalendarMonth,
    onMonthChange: (CalendarMonth) -> Unit,
    selectedDate: String?,
    onDateClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    markers: (String) -> List<Color> = { emptyList() },
    /** true 면 날짜 칸을 낮춰 가로 화면처럼 낮은 곳에서도 한 달이 다 보이게 한다 */
    compact: Boolean = false
) {
    // 맨 위 '월 연도'를 누르면 연·월·일 룰렛(DateWheelPicker)으로 바뀐다. 다시 누르면 달력으로.
    var wheelMode by rememberSaveable { mutableStateOf(false) }
    val latestWheelMode by rememberUpdatedState(wheelMode)
    val cellHeight = if (compact) DAY_CELL_HEIGHT_COMPACT else DAY_CELL_HEIGHT
    val circle = if (compact) DAY_CIRCLE_COMPACT else DAY_CIRCLE
    val locale = AppLocale.locale(com.example.wowagoodsproject.App.appContext)
    val firstDayOfWeek = remember(locale) { Calendar.getInstance(locale).firstDayOfWeek }
    val weekdayNames = remember(locale) {
        val names = DateFormatSymbols.getInstance(locale).shortWeekdays // 1(일)~7(토)
        (0 until 7).map { names[(firstDayOfWeek - 1 + it) % 7 + 1] }
    }
    val today = remember { todayString() }
    val latestMonth by rememberUpdatedState(month)
    val latestOnMonthChange by rememberUpdatedState(onMonthChange)

    Column(
        modifier = modifier.pointerInput(Unit) {
            // 손가락을 일정 거리 이상 옆으로 밀면 한 달 넘긴다(한 번 밀 때 한 달만).
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    if (latestWheelMode) return@detectHorizontalDragGestures
                    val threshold = 60.dp.toPx()
                    if (total <= -threshold) latestOnMonthChange(latestMonth.plus(1))
                    else if (total >= threshold) latestOnMonthChange(latestMonth.plus(-1))
                },
                onHorizontalDrag = { _, amount -> total += amount }
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClickLabel = tr(R.string.cal_pick_by_wheel)) { wheelMode = !wheelMode }
                    .padding(start = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monthTitle(month, locale),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    if (wheelMode) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!wheelMode) IconButton(onClick = { onMonthChange(month.plus(-1)) }) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = tr(R.string.cal_prev_month),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!wheelMode) IconButton(onClick = { onMonthChange(month.plus(1)) }) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = tr(R.string.cal_next_month),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        if (wheelMode) {
            val wheelDate = selectedDate?.takeIf { CalendarMonth.of(it) == month }
                ?: month.dateString(if (CalendarMonth.of(today) == month) today.takeLast(2).toInt() else 1)
            DateWheelPicker(
                date = wheelDate,
                onChange = { date ->
                    CalendarMonth.of(date)?.let(onMonthChange)
                    onDateClick(date)
                },
                locale = locale,
                visibleRows = if (compact) 3 else 5,
                rowHeight = if (compact) 36.dp else 40.dp
            )
            return@Column
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdayNames.forEach { name ->
                Text(
                    text = name.uppercase(locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        // 1일 앞의 빈칸 수: 주의 첫 요일부터 1일 요일까지
        val leading = (month.firstWeekday - firstDayOfWeek + 7) % 7
        val cells = leading + month.dayCount
        val rows = (cells + 6) / 7
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val day = row * 7 + col - leading + 1
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day in 1..month.dayCount) {
                            val date = month.dateString(day)
                            DayCell(
                                height = cellHeight,
                                circle = circle,
                                day = day,
                                selected = date == selectedDate,
                                isToday = date == today,
                                markers = markers(date),
                                onClick = { onDateClick(date) }
                            )
                        } else {
                            Spacer(modifier = Modifier.height(cellHeight))
                        }
                    }
                }
            }
        }
    }
}

private val DAY_CELL_HEIGHT = 46.dp
private val DAY_CIRCLE = 36.dp
private val DAY_CELL_HEIGHT_COMPACT = 34.dp
private val DAY_CIRCLE_COMPACT = 28.dp

/** 이보다 낮은 화면이면 날짜 고르기 창의 제목을 빼고 날짜 칸을 낮춘다 */
private const val CALENDAR_COMPACT_HEIGHT_DP = 560

@Composable
private fun DayCell(
    height: androidx.compose.ui.unit.Dp,
    circle: androidx.compose.ui.unit.Dp,
    day: Int,
    selected: Boolean,
    isToday: Boolean,
    markers: List<Color>,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .height(height)
            .clip(RectangleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(circle)
                .then(
                    if (selected) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = day.toString(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    selected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
        // 점은 숫자 아래 한 줄. 없어도 자리를 남겨 줄 높이를 맞춘다.
        Row(
            modifier = Modifier.height(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            markers.take(3).forEach { color ->
                Box(modifier = Modifier.size(4.dp).background(color, CircleShape))
            }
        }
    }
}

/**
 * 날짜 하나를 고르는 창. 앱의 다른 팝업처럼 각진 창 안에 [MonthCalendar] 를 둔다.
 * 낮은 화면(가로)에서는 달력 부분만 스크롤된다.
 *
 * @param initialDate "yyyy-MM-dd" 또는 빈 문자열(미정)
 */
@Composable
fun CalendarDatePickerDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selected by remember { mutableStateOf(initialDate.ifEmpty { null }) }
    var month by remember { mutableStateOf(CalendarMonth.of(initialDate) ?: CalendarMonth.today()) }
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < CALENDAR_COMPACT_HEIGHT_DP
    AlertDialog(
        // 구매 정보 창 위에 뜨므로 그 창과 같은 둥근 모서리
        shape = AppStyles.noticeDialogShape,
        onDismissRequest = onDismiss,
        // 제목은 따로 두지 않는다: 달력 위 '월 연도'가 제목 역할.
        text = {
            Column(modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                MonthCalendar(
                    month = month,
                    onMonthChange = { month = it },
                    selectedDate = selected,
                    onDateClick = { selected = it },
                    compact = compact
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { selected?.let(onConfirm) ?: onDismiss() }, enabled = selected != null) {
                Text(tr(R.string.common_ok))
            }
        },
        dismissButton = {
            Row {
                // 오늘이 있는 달로 바로 돌아가 오늘을 고른다.
                TextButton(onClick = { month = CalendarMonth.today(); selected = todayString() }) {
                    Text(tr(R.string.cal_today))
                }
                TextButton(onClick = onDismiss) { Text(tr(R.string.common_cancel)) }
            }
        }
    )
}
