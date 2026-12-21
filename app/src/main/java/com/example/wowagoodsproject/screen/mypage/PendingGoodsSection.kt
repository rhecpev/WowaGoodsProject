package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.component.ButtonShape

import com.example.wowagoodsproject.component.asGottenStatus
import com.example.wowagoodsproject.component.seriesGroupedItems
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import com.example.wowagoodsproject.PendingGoodsNotifier
import androidx.compose.material.icons.filled.MoveToInbox
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import coil.compose.rememberAsyncImagePainter
import androidx.compose.ui.text.style.TextAlign
import com.example.wowagoodsproject.component.BulkSelectionSummary
import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.SeriesBoundaryDivider
import com.example.wowagoodsproject.component.chunkBySeries
import com.example.wowagoodsproject.component.isSeriesStart
import com.example.wowagoodsproject.component.isSeriesStartRow
import com.example.wowagoodsproject.component.PurchaseInfo
import com.example.wowagoodsproject.component.PurchaseInfoDialog
import com.example.wowagoodsproject.component.PurchaseInfoEdit
import com.example.wowagoodsproject.component.SelectionMark
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.LineActionButton
import com.example.wowagoodsproject.component.statusColor
import com.example.wowagoodsproject.component.statusLabel
import com.example.wowagoodsproject.component.hasExtraPurchase
import com.example.wowagoodsproject.component.encodeGoodsImagePath
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.ui.theme.AppStyles

/**
 * 구매예정 목록의 다중 선택 일괄 변경에 필요한 값과 동작 묶음. [rememberPendingBulk] 가 만든다.
 *
 * @param notShippedCount 고른 굿즈 중 아직 배송 전인 개수. 0 이면 배송 시작을 누를 수 없다.
 */
class PendingBulk(
    val selectedCount: Int,
    val allSelected: Boolean,
    val notShippedCount: Int,
    val onSelectAll: () -> Unit,
    val onClearSelection: () -> Unit,
    val onStartShipping: () -> Unit,
    val onEditPurchase: () -> Unit,
    /** 고른 굿즈를 보유 / 미보유로 한 번에 바꾼다 */
    val onSetStatus: (GoodsStatus) -> Unit
)

/**
 * 화면에 보이는 구매예정 굿즈와 선택 상태로 [PendingBulk] 를 만든다.
 * 구매 정보 입력 다이얼로그도 여기서 띄운다(버튼이 필터 줄에 있든 목록 위에 있든 한 곳에서 관리한다).
 *
 * @param onApply 고른 굿즈에 구입처/구매일/수령예정일을 한 번에 적어 넣는다.
 * @param onStartShipping 고른 굿즈 중 아직 배송 전인 것들을 오늘 날짜로 배송 시작한다.
 * @param onSetStatus 고른 굿즈를 보유 / 미보유로 바꾼다.
 */
@Composable
fun rememberPendingBulk(
    officialGoods: List<GoodsEntity>,
    fanGoods: List<FanGoodsEntity>,
    selectedOfficialIds: Set<Int>,
    selectedFanIds: Set<Int>,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onApply: (officialIds: Set<Int>, fanIds: Set<Int>, edit: PurchaseInfoEdit) -> Unit,
    onStartShipping: (officialIds: Set<Int>, fanIds: Set<Int>) -> Unit,
    onSetStatus: (official: List<GoodsEntity>, fan: List<FanGoodsEntity>, status: GoodsStatus) -> Unit
): PendingBulk {
    // 필터로 가려진 굿즈가 선택에 남아 있어도 화면에 보이는 것만 다룬다.
    val visibleOfficial = officialGoods.filter { it.goodsPurchaseId in selectedOfficialIds }
    val visibleFan = fanGoods.filter { it.fanGoodsPurchaseId in selectedFanIds }
    val officialIds = visibleOfficial.map { it.goodsPurchaseId }.toSet()
    val fanIds = visibleFan.map { it.fanGoodsPurchaseId }.toSet()
    return rememberPendingBulkFor(
        totalCount = officialGoods.size + fanGoods.size,
        selected = visibleOfficial + visibleFan,
        onSelectAll = onSelectAll,
        onClearSelection = onClearSelection,
        onApply = { edit -> onApply(officialIds, fanIds, edit) },
        onStartShipping = { onStartShipping(officialIds, fanIds) },
        onSetStatus = { status -> onSetStatus(visibleOfficial, visibleFan, status) }
    )
}

/**
 * [rememberPendingBulk] 의 공통 버전. 굿즈 종류(명조 공식·2차창작, 배신 굿즈)와 상관없이 고른 굿즈 목록으로 만든다.
 * 구매 정보 입력 다이얼로그도 여기서 띄운다.
 *
 * @param totalCount 화면에 보이는 구매예정 굿즈 수(전체 선택 표시용)
 * @param selected 화면에 보이는 것 중 고른 굿즈
 */
@Composable
fun rememberPendingBulkFor(
    totalCount: Int,
    selected: List<GoodsItem>,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onApply: (edit: PurchaseInfoEdit) -> Unit,
    onStartShipping: () -> Unit,
    onSetStatus: (GoodsStatus) -> Unit
): PendingBulk {
    var showPurchaseDialog by remember { mutableStateOf(false) }

    if (showPurchaseDialog) {
        // 고른 굿즈들의 현재 값. 하나로 같을 때만 다이얼로그에 미리 채워 준다.
        PurchaseInfoDialog(
            initial = PurchaseInfo(
                purchaseStore = selected.map { it.purchaseStore }.distinct().singleOrNull() ?: "",
                receiveDate = selected.map { it.receiveDate }.distinct().singleOrNull() ?: "",
                purchaseDate = selected.map { it.purchaseDate }.distinct().singleOrNull() ?: ""
            ),
            targetCount = selected.size,
            // 이미 구매예정인 굿즈의 정보 수정이라 '구매일 미정'을 오늘로 바꾸지 않는다.
            prefillToday = false,
            onDismiss = { showPurchaseDialog = false },
            onConfirm = { edit ->
                showPurchaseDialog = false
                onApply(edit)
            }
        )
    }

    return PendingBulk(
        selectedCount = selected.size,
        allSelected = totalCount > 0 && selected.size == totalCount,
        notShippedCount = selected.count { it.shippingDate.isEmpty() },
        onSelectAll = onSelectAll,
        onClearSelection = onClearSelection,
        // 이미 배송 중인 굿즈는 시작일을 그대로 두고, 배송 전인 것만 오늘로 시작한다(부르는 쪽이 처리).
        onStartShipping = onStartShipping,
        onEditPurchase = { showPurchaseDialog = true },
        onSetStatus = onSetStatus
    )
}

/**
 * 다중 선택 중에 잠긴 필터 칩 대신 그 자리에 넣는 내용([PendingInfoFilterBar] 의 selectionContent).
 * 세로 화면은 안내 한 줄(버튼은 목록 위의 [PendingBulkButtons]),
 * [vertical] 이면(가로 화면의 왼쪽 줄) 안내와 버튼을 모두 위아래로 쌓는다.
 */
@Composable
fun PendingBulkSlot(bulk: PendingBulk, vertical: Boolean) {
    if (!vertical) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BulkSelectionSummary(bulk.selectedCount, bulk.allSelected, bulk.onSelectAll, bulk.onClearSelection)
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (bulk.selectedCount > 0) tr(R.string.multi_n_selected, bulk.selectedCount) else tr(R.string.multi_tap_to_select_nl),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = if (bulk.selectedCount > 0) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = if (bulk.allSelected) bulk.onClearSelection else bulk.onSelectAll) {
            ButtonLabel(if (bulk.allSelected) tr(R.string.multi_deselect_all) else tr(R.string.multi_select_all))
        }
        PendingBulkStatusButtons(bulk, vertical = true)
        PendingBulkActionButtons(bulk, buttonModifier = Modifier.fillMaxWidth())
    }
}

/**
 * 보유 / 미보유 일괄 변경. 다른 목록의 일괄 변경 줄([com.example.wowagoodsproject.component.BulkStatusBar])과
 * 같은 모양(박스 없는 상태 색 글자, 칸 사이 얇은 선)이다. 구매예정은 이미 그 상태라 뺀다.
 */
@Composable
private fun PendingBulkStatusButtons(bulk: PendingBulk, vertical: Boolean) {
    val buttons = listOf(GoodsStatus.GOTTEN, GoodsStatus.NOT_GOTTEN).map { it to statusLabel(it) }
    if (vertical) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        buttons.forEach { (status, label) ->
            LineActionButton(
                label = label,
                color = statusColor(status),
                enabled = bulk.selectedCount > 0,
                onClick = { bulk.onSetStatus(status) },
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        return
    }
    Row(modifier = Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        buttons.forEachIndexed { index, (status, label) ->
            if (index > 0) {
                VerticalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            LineActionButton(
                label = label,
                color = statusColor(status),
                enabled = bulk.selectedCount > 0,
                onClick = { bulk.onSetStatus(status) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** 세로 화면에서 목록 바로 위에 두는 배송 시작 / 구매 정보 버튼 줄. 안내 줄은 [PendingBulkSlot] 이 맡는다. */
@Composable
private fun PendingBulkButtons(bulk: PendingBulk) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            PendingBulkStatusButtons(bulk, vertical = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PendingBulkActionButtons(bulk, buttonModifier = Modifier.weight(1f))
            }
        }
    }
}

/** 배송 시작 / 구매 정보 버튼 두 개. 가로로 놓을지 세로로 쌓을지는 감싸는 쪽이 정한다. */
@Composable
private fun PendingBulkActionButtons(bulk: PendingBulk, buttonModifier: Modifier) {
    TextButton(
        onClick = bulk.onStartShipping,
        enabled = bulk.notShippedCount > 0,
        shape = ButtonShape,
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = buttonModifier
    ) {
        Icon(
            imageVector = Icons.Default.LocalShipping,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        ButtonLabel(tr(R.string.pending_start_shipping))
    }
    TextButton(
        onClick = bulk.onEditPurchase,
        enabled = bulk.selectedCount > 0,
        shape = ButtonShape,
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = buttonModifier
    ) {
        Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        ButtonLabel(tr(R.string.detail_purchase_info))
    }
}

/**
 * 구매예정 굿즈 목록(명조 공식·2차창작).
 * 줄을 누르면 굿즈 상세 팝업이 열려 그 굿즈의 구매 정보와 배송을 바로 고칠 수 있다.
 * 다중 선택 중([selectionMode])에는 줄을 눌러 여러 개를 고른 뒤
 * 구입처/구매일/수령예정일을 한 번에 적어 넣거나 배송 시작으로 표시한다([bulk]).
 * 줄마다 있는 배송 시작/취소 버튼으로 하나씩도 바꿀 수 있다.
 */
@Composable
fun PendingGoodsSection(
    officialGoods: List<GoodsEntity>,
    fanGoods: List<FanGoodsEntity>,
    selectionMode: Boolean,
    selectedOfficialIds: Set<Int>,
    selectedFanIds: Set<Int>,
    onToggleOfficial: (Int) -> Unit,
    onToggleFan: (Int) -> Unit,
    bulk: PendingBulk,
    /** 다중 선택 중에 목록 위에 일괄 변경 버튼 줄을 둘지. 가로 화면에서는 버튼이 왼쪽 필터 줄 안에 있어 끈다. */
    showBulkButtons: Boolean = true,
    /** true 면 줄 대신 카드를 한 줄에 [gridColumns] 개씩 놓는다. */
    isGridMode: Boolean = false,
    gridColumns: Int = 2,
    isFiltered: Boolean = false,
    /** 줄마다 있는 배송 버튼. 배송 전이면 시작, 배송 중이면 취소한다. */
    onToggleShipping: (GoodsItem) -> Unit = {},
    /** 줄을 눌렀을 때. 굿즈 상세 팝업을 연다. */
    onOpenGoods: (GoodsItem) -> Unit = {},
    modifier: Modifier = Modifier,
    /** 스크롤해서 반짝이며 보여 줄 공식 굿즈 id */
    focusId: Int? = null,
    onFocusShown: () -> Unit = {}
) {
    PendingGoodsList(
        // 공식 다음에 2차창작. 각각 명조 굿즈 순서(선호 단일 → 선호 여러 명 → 나머지)로
        items = com.example.wowagoodsproject.component.rememberWuwaSorted(officialGoods) + com.example.wowagoodsproject.component.rememberWuwaSorted(fanGoods),
        selectionMode = selectionMode,
        isSelected = { g ->
            when (g) {
                is GoodsEntity -> g.goodsPurchaseId in selectedOfficialIds
                is FanGoodsEntity -> g.fanGoodsPurchaseId in selectedFanIds
                else -> false
            }
        },
        onToggle = { g ->
            when (g) {
                is GoodsEntity -> onToggleOfficial(g.goodsPurchaseId)
                is FanGoodsEntity -> onToggleFan(g.fanGoodsPurchaseId)
            }
        },
        bulk = bulk,
        showBulkButtons = showBulkButtons,
        isGridMode = isGridMode,
        gridColumns = gridColumns,
        isFiltered = isFiltered,
        onToggleShipping = onToggleShipping,
        onOpenGoods = onOpenGoods,
        modifier = modifier,
        focusId = focusId,
        onFocusShown = onFocusShown
    )
}

/**
 * 구매예정 굿즈 목록의 공통 버전. 명조 마이페이지와 배신 굿즈 장르 마이페이지가 같이 쓴다.
 * 굿즈 종류와 상관없이 [items] 순서대로 놓고, 고르기·열기는 부르는 쪽 함수로 한다.
 */
@Composable
fun PendingGoodsList(
    items: List<GoodsItem>,
    selectionMode: Boolean,
    isSelected: (GoodsItem) -> Boolean,
    onToggle: (GoodsItem) -> Unit,
    bulk: PendingBulk,
    showBulkButtons: Boolean = true,
    isGridMode: Boolean = false,
    gridColumns: Int = 2,
    isFiltered: Boolean = false,
    onToggleShipping: (GoodsItem) -> Unit = {},
    onOpenGoods: (GoodsItem) -> Unit = {},
    modifier: Modifier = Modifier,
    /** 굿즈의 발매일(시리즈 머리말·묶음 순서). 배신 굿즈는 시리즈 정보에서 찾아 넘긴다 */
    dateOf: (GoodsItem) -> String = ::defaultPendingDate,
    focusId: Int? = null,
    onFocusShown: () -> Unit = {}
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.LocalShipping,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isFiltered) tr(R.string.review_no_match)
                    else tr(R.string.pending_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isFiltered) tr(R.string.pending_empty_filter_msg)
                    else tr(R.string.pending_empty_msg),
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (selectionMode && showBulkButtons) PendingBulkButtons(bulk)

        // 다른 굿즈 목록과 같은 칸(시리즈별 묶음 + 굿즈 칸)에 구매 정보를 붙인다:
        // 리스트는 굿즈 정보 오른쪽에 구입처·구매일·수령일을 세로로 층층이, 그리드는 굿즈 정보 아래에.
        // 명조 공식 목록과 같은 부품(시리즈 묶음·머리말 고정·사진이 날아가는 보기 전환·자리 잇기)
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            com.example.wowagoodsproject.component.GroupedGoodsList(
                goods = items, isGridMode = isGridMode, gridColumns = gridColumns,
                onGoodsClick = { goods -> if (selectionMode) onToggle(goods) else onOpenGoods(goods) },
                idOf = { pendingKey(it) }, dateOf = dateOf, official = { !isFanItem(it) },
                empty = {},
                focusKey = focusId?.let { id -> items.firstOrNull { (it as? GoodsEntity)?.goodsUid == id } }?.let { pendingKey(it) },
                onFocusShown = onFocusShown,
                isSelected = if (selectionMode) isSelected else null,
                listTrailing = { goods -> PendingPurchaseInfo(goods, onToggleShipping = { onToggleShipping(goods) }) },
                gridFooter = { goods -> PendingPurchaseInfo(goods, onToggleShipping = { onToggleShipping(goods) }) }
            )
        }
    }
}

/** 굿즈의 발매일(시리즈 머리말·묶음 순서). 배신 굿즈는 부르는 쪽이 시리즈 정보로 넘긴다. */
private fun defaultPendingDate(goods: GoodsItem): String = com.example.wowagoodsproject.component.WuwaSeriesDates.of(goods)

/**
 * 구매예정 굿즈 칸에 붙는 구매 정보: 구입처 · 구매일 · 수령예정일을 세로로 층층이, 배송 중이면 배송 줄.
 * 맨 아래 배송 버튼은 누를 때마다 '배송 시작' ↔ '배송 중'(취소)으로 오간다.
 */
@Composable
private fun PendingPurchaseInfo(goods: GoodsItem, onToggleShipping: () -> Unit) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(Date()) }
    // 날짜를 "yyyy-MM-dd" 문자열로 저장하므로 문자열 비교가 곧 날짜 비교다.
    val overdue = goods.receiveDate.isNotEmpty() && goods.receiveDate < today
    val shipping = goods.shippingDate.isNotEmpty()
    val shippingOverdue = PendingGoodsNotifier.isShippingOverdue(goods.shippingDate)
    Column(verticalArrangement = Arrangement.Center) {
        // 추가 구매 중인 보유 굿즈: 칸의 상태 표시는 '보유'이므로 추가분임을 따로 적는다
        if (goods.hasExtraPurchase) {
            Text(
                tr(R.string.extra_badge, goods.extraQuantity),
                style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.Bold),
                color = AppStyles.colorPending,
                maxLines = 1
            )
        }
        PurchaseChip(
            icon = Icons.Default.Storefront,
            text = goods.purchaseStore.ifEmpty { tr(R.string.pending_filter_no_store) },
            filled = goods.purchaseStore.isNotEmpty()
        )
        PurchaseChip(
            icon = Icons.Default.CalendarMonth,
            text = goods.purchaseDate.ifEmpty { tr(R.string.pending_filter_no_purchase_date) },
            filled = goods.purchaseDate.isNotEmpty()
        )
        PurchaseChip(
            icon = Icons.Default.MoveToInbox,
            // 지난 날짜는 글자를 덧붙이지 않고 날짜만 빨갛게
            text = goods.receiveDate.ifEmpty { tr(R.string.pending_filter_no_receive_date) },
            filled = goods.receiveDate.isNotEmpty(),
            warning = overdue
        )
        // 배송 버튼: 누를 때마다 '배송 시작' ↔ '배송 중' 으로 오간다(배송 중을 누르면 취소). 오래 걸리는 배송은 빨갛게.
        // 칸을 누르면 상세가 열리므로 따로 눌리는 작은 버튼으로 둔다.
        TextButton(
            onClick = onToggleShipping,
            shape = ButtonShape,
            contentPadding = PaddingValues(horizontal = 0.dp),
            colors = ButtonDefaults.textButtonColors(
                contentColor = when {
                    shippingOverdue -> MaterialTheme.colorScheme.error
                    shipping -> AppStyles.colorPending
                    else -> MaterialTheme.colorScheme.primary
                }
            ),
            modifier = Modifier.height(24.dp)
        ) {
            Icon(imageVector = Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(4.dp))
            ButtonLabel(
                if (shipping) tr(R.string.pending_filter_shipping) else tr(R.string.pending_start_shipping),
                style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

/** 2차창작(비공식) 굿즈인지. 배신 굿즈는 종류 칸으로 본다. */
private fun isFanItem(goods: GoodsItem): Boolean = when (goods) {
    is GoodsEntity -> false
    is com.example.wowagoodsproject.db.betray.BetrayGoodsEntity -> goods.kind == com.example.wowagoodsproject.db.betray.BetrayKind.FAN
    else -> true
}

private fun pendingKey(goods: GoodsItem): String = when (goods) {
    is GoodsEntity -> "official-${goods.goodsPurchaseId.takeIf { it > 0 } ?: "goods-${goods.goodsUid}"}"
    is FanGoodsEntity -> "fan-${goods.fanGoodsPurchaseId.takeIf { it > 0 } ?: "goods-${goods.fanGoodsId}"}"
    is com.example.wowagoodsproject.db.betray.BetrayGoodsEntity -> "betray-${goods.goodsPurchaseId.takeIf { it > 0 } ?: "goods-${goods.goodsId}"}"
    else -> goods.hashCode().toString()
}

@Composable
private fun PurchaseChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    filled: Boolean,
    warning: Boolean = false
) {
    val color = when {
        warning -> MaterialTheme.colorScheme.error
        filled -> AppStyles.colorPending
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    // 박스 없이 아이콘 + 색 글자만 둔다. 한글·숫자나 글자 크기가 달라도 칩 높이를 같게 둬
    // 가로로 늘어놓았을 때 아이콘·글자 높이가 어긋나지 않게 한다.
    Row(
        modifier = Modifier.height(PURCHASE_CHIP_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp)
        )
        // 가로 화면 그리드처럼 칸이 좁으면 날짜 숫자가 잘려 보이지 않게, 잘리기 전에 글자 크기부터 줄인다.
        // 최소 크기로도 안 들어갈 때(아주 긴 구입처 이름 등)만 말줄임한다.
        val style = AppStyles.textCardSmall
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(
                minFontSize = PURCHASE_CHIP_MIN_FONT,
                maxFontSize = style.fontSize,
                stepSize = 0.5.sp
            )
        )
    }
}

private val PURCHASE_CHIP_MIN_FONT = 8.sp
private val PURCHASE_CHIP_HEIGHT = 20.dp
