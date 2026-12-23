package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.component.withBottomOverlap
import com.example.wowagoodsproject.component.bottomOverlapPadding
import com.example.wowagoodsproject.component.ButtonShape
import com.example.wowagoodsproject.component.softCard
import com.example.wowagoodsproject.component.SectionHeader
import com.example.wowagoodsproject.component.CardRadius

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.CalendarMonth
import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.MonthCalendar
import com.example.wowagoodsproject.component.encodeGoodsImagePath
import com.example.wowagoodsproject.component.hasExtraPurchase
import com.example.wowagoodsproject.component.todayString
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.i18n.AppLocale
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.ui.theme.AppStyles

/** 수집 달력에 찍는 일정 종류 */
enum class PendingEventKind { PURCHASE, RECEIVE, SHIPPING }

data class PendingEvent(val goods: GoodsItem, val kind: PendingEventKind) {
    internal val quantitySuffix: String
        get() = when {
            goods.hasExtraPurchase -> " ×${goods.extraQuantity}"
            goods.quantity > 1 -> " ×${goods.quantity}"
            else -> ""
        }
}

/** 굿즈들의 구매일·수령예정일·배송 시작일을 날짜별로 묶는다. 날짜는 "yyyy-MM-dd". */
internal fun pendingEventsByDate(items: List<GoodsItem>): Map<String, List<PendingEvent>> {
    val out = LinkedHashMap<String, MutableList<PendingEvent>>()
    fun add(date: String, event: PendingEvent) {
        if (CalendarMonth.of(date) == null) return
        out.getOrPut(date) { mutableListOf() }.add(event)
    }
    items.forEach { g ->
        add(g.purchaseDate, PendingEvent(g, PendingEventKind.PURCHASE))
        add(g.shippingDate, PendingEvent(g, PendingEventKind.SHIPPING))
        add(g.receiveDate, PendingEvent(g, PendingEventKind.RECEIVE))
    }
    return out
}

@Composable
private fun eventColor(kind: PendingEventKind, overdue: Boolean = false): Color = when (kind) {
    PendingEventKind.PURCHASE -> AppStyles.colorPending
    PendingEventKind.SHIPPING -> AppStyles.colorPartialGotten
    PendingEventKind.RECEIVE -> if (overdue) MaterialTheme.colorScheme.error else AppStyles.colorGotten
}

private fun eventLabel(kind: PendingEventKind): String = when (kind) {
    PendingEventKind.PURCHASE -> tr(R.string.cal_event_purchase)
    PendingEventKind.SHIPPING -> tr(R.string.cal_event_shipping)
    PendingEventKind.RECEIVE -> tr(R.string.cal_event_receive)
}

/** 고른 날 제목(예: 2026년 12월 7일 (월)). 앱 언어 형식. */
private fun dayTitle(date: String): String {
    val parts = date.split('-').map { it.toInt() }
    val locale = AppLocale.locale(com.example.wowagoodsproject.App.appContext)
    val cal = java.util.Calendar.getInstance().apply { clear(); set(parts[0], parts[1] - 1, parts[2]) }
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMdEEE")
    return java.text.SimpleDateFormat(pattern, locale).format(cal.time)
}

/**
 * 구매예정 굿즈의 달력 보기. 구매일(파랑)·배송 시작일(주황)·수령예정일(초록, 지나면 빨강)을 월 달력에 점으로 찍고,
 * 날짜를 누르면 그날 일정이 있는 굿즈를 아래(가로 화면은 오른쪽)에 보여 준다. 굿즈를 누르면 상세 창이 열린다.
 * 명조 마이페이지와 배신 굿즈 장르 마이페이지가 같이 쓴다. 필터는 부르는 쪽이 [items] 에 걸어서 넘긴다.
 */
@Composable
fun PendingCalendar(
    items: List<GoodsItem>,
    isLandscape: Boolean,
    onOpenGoods: (GoodsItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val events = remember(items) { pendingEventsByDate(items) }
    val today by remember { todayFlow() }.collectAsState(remember { todayString() })
    var month by rememberSaveable(stateSaver = monthSaver) { mutableStateOf(CalendarMonth.today()) }
    var selected by rememberSaveable { mutableStateOf(today) }
    val receiveColor = eventColor(PendingEventKind.RECEIVE)
    val overdueColor = eventColor(PendingEventKind.RECEIVE, overdue = true)
    val purchaseColor = eventColor(PendingEventKind.PURCHASE)
    val shippingColor = eventColor(PendingEventKind.SHIPPING)

    val calendar: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            MonthCalendar(
                month = month,
                onMonthChange = { month = it },
                selectedDate = selected,
                onDateClick = { selected = it },
                // 가로 화면은 높이가 낮아 날짜 칸을 낮춰 한 달이 스크롤 없이 보이게 한다.
                compact = isLandscape && androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 560,
                markers = { date ->
                    val kinds = events[date]?.map { it.kind }?.distinct().orEmpty()
                    listOfNotNull(
                        purchaseColor.takeIf { PendingEventKind.PURCHASE in kinds },
                        shippingColor.takeIf { PendingEventKind.SHIPPING in kinds },
                        (if (date < today) overdueColor else receiveColor).takeIf { PendingEventKind.RECEIVE in kinds }
                    )
                }
            )
            // 점 색 안내
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
            ) {
                Legend(purchaseColor, tr(R.string.cal_event_purchase))
                Legend(shippingColor, tr(R.string.cal_event_shipping))
                Legend(receiveColor, tr(R.string.cal_event_receive))
            }
        }
    }
    val dayList: @Composable (Modifier) -> Unit = { m ->
        DayEventList(
            date = selected,
            events = events[selected].orEmpty(),
            today = today,
            onOpenGoods = onOpenGoods,
            modifier = m
        )
    }

    if (isLandscape) {
        Row(modifier = modifier.fillMaxSize().padding(horizontal = AppStyles.paddingLarge)) {
            calendar(Modifier.weight(1f).verticalScroll(rememberScrollState()).bottomOverlapPadding().padding(vertical = 8.dp))
            VerticalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            dayList(Modifier.weight(1f))
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            calendar(Modifier.padding(horizontal = AppStyles.paddingLarge, vertical = 8.dp))
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            dayList(Modifier.weight(1f).padding(horizontal = AppStyles.paddingLarge))
        }
    }
}

private val monthSaver = androidx.compose.runtime.saveable.Saver<CalendarMonth, Int>(
    save = { it.year * 12 + it.month },
    restore = { CalendarMonth(it / 12, it % 12) }
)

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
        Text(label, style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayEventList(
    date: String,
    events: List<PendingEvent>,
    today: String,
    onOpenGoods: (GoodsItem) -> Unit,
    modifier: Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(dayTitle(date), Modifier.padding(top = 12.dp, bottom = 4.dp))
        if (events.isEmpty()) {
            Text(
                text = tr(R.string.cal_no_events),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp).withBottomOverlap()) {
            items(events) { event ->
                EventRow(event, overdue = event.kind == PendingEventKind.RECEIVE && date < today, onClick = { onOpenGoods(event.goods) })
            }
        }
    }
}

/** 썸네일 + 굿즈 이름 + 일정 종류. */
@Composable
private fun EventRow(event: PendingEvent, overdue: Boolean, onClick: () -> Unit) {
    val goods = event.goods
    val official = goods is GoodsEntity
    val encodedPath = encodeGoodsImagePath(goods.imgPath)
    val color = eventColor(event.kind, overdue)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).softCard(CardRadius.item).clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.size(44.dp).clip(ButtonShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Image(
                    painter = rememberAsyncImagePainter(model = encodedPath.ifEmpty { null }),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DataTr.series(goods.series, official).ifEmpty { DataTr.category(goods.category, official) } +
                            event.quantitySuffix,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(DataTr.chara(goods.chara), DataTr.category(goods.category, official), goods.purchaseStore)
                        .filter { it.isNotEmpty() }.joinToString(" - "),
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
                Text(
                    text = if (overdue) tr(R.string.cal_event_receive_overdue) else eventLabel(event.kind),
                    style = AppStyles.textCardSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = color
                )
            }
        }
    }
}
