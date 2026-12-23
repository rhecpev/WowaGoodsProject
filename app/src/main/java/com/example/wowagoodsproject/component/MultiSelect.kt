package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.foundation.layout.*
import androidx.room.withTransaction
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.betray.setExcluded
import com.example.wowagoodsproject.db.betray.setWish
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.fan.setExcluded
import com.example.wowagoodsproject.db.fan.setWish
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.setExcluded
import com.example.wowagoodsproject.db.official.setWish
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.ui.theme.AppStyles

/**
 * 다중 선택 모드를 켜고 끄는 큰 버튼(아이콘 + 글자). 켜져 있으면 아이콘이 강조색이 된다.
 * [vertical] 이면(가로 화면의 왼쪽 줄) 왼쪽에 맞추고, 좁으면 글자를 두 줄까지 쓴다.
 */
@Composable
fun MultiSelectToggle(
    selectionMode: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false
) {
    Row(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(horizontal = if (vertical) 8.dp else 12.dp, vertical = 10.dp),
        horizontalArrangement = if (vertical) Arrangement.Start else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Checklist,
            contentDescription = null,
            tint = if (selectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        ButtonLabel(
            tr(if (selectionMode) R.string.multi_end else R.string.multi_start),
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            maxLines = if (vertical) 2 else 1
        )
    }
}

/** 상태 필터 아래 카드 줄: 다중 선택 버튼 하나가 줄 전체를 쓴다(위시 버튼이 없는 화면). */
@Composable
fun MultiSelectCard(selectionMode: Boolean, onToggle: () -> Unit) {
    MultiSelectToggle(
        selectionMode, onToggle,
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).softCard(CardRadius.item)
    )
}

/**
 * 다중 선택 중일 때 목록 위에 붙는 줄: 선택 개수 / 전체 선택, 그리고 보유·미보유·구매예정 일괄 변경 버튼.
 * 구매예정을 누르면 구매 정보 입력 다이얼로그를 먼저 띄운다.
 * [vertical] 이면(가로 화면) 목록 옆에 세우는 세로 줄로 그리고, 버튼도 위아래로 쌓는다.
 * [showSummary] 를 끄면 선택 개수 / 전체 선택 줄을 빼고 버튼만 그린다.
 * 그 줄을 필터 칩 자리에 따로 넣는 화면([BulkSelectionSummary])에서 쓴다.
 * [embedded] 는 [vertical] 일 때만 쓴다. 따로 세우는 줄이 아니라 왼쪽 필터 줄 안(칩 자리)에 넣을 때 켜며,
 * 바탕·폭·스크롤을 스스로 잡지 않고 감싸는 줄의 것을 따른다.
 *
 * @param selectedItems 화면에 보이면서 선택된 굿즈
 * @param onApply 고른 상태와(구매예정일 때만) 입력한 구매 정보. 손대지 않은 항목은 null 이라 기존 값을 둔다.
 */
@Composable
fun BulkStatusBar(
    selectedItems: List<GoodsItem>,
    allSelected: Boolean,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onApply: (GoodsStatus, PurchaseInfoEdit?) -> Unit,
    vertical: Boolean = false,
    showSummary: Boolean = true,
    embedded: Boolean = false,
    /** 버튼 카드의 좌우 바깥 여백 */
    sidePadding: androidx.compose.ui.unit.Dp = 8.dp
) {
    var showPurchaseDialog by remember { mutableStateOf(false) }
    val count = selectedItems.size

    if (showPurchaseDialog) {
        // 고른 굿즈들의 값이 하나로 같을 때만 미리 채워 준다.
        val common = PurchaseInfo(
            purchaseStore = selectedItems.map { it.purchaseStore }.distinct().singleOrNull() ?: "",
            purchaseDate = selectedItems.map { it.purchaseDate }.distinct().singleOrNull() ?: "",
            receiveDate = selectedItems.map { it.receiveDate }.distinct().singleOrNull() ?: ""
        )
        PurchaseInfoDialog(
            initial = common,
            title = tr(R.string.detail_mark_pending),
            confirmText = tr(R.string.detail_to_pending),
            targetCount = count,
            requireChange = false,
            returnAll = false,
            // 이미 구매예정인 굿즈가 섞여 있으면 그 굿즈의 '구매일 미정'을 오늘로 바꾸지 않게 미리 넣지 않는다.
            prefillToday = selectedItems.all { it.purchaseDate.isEmpty() && it.status != GoodsStatus.PENDING },
            onDismiss = { showPurchaseDialog = false },
            onConfirm = { edit ->
                showPurchaseDialog = false
                onApply(GoodsStatus.PENDING, edit)
            }
        )
    }

    val scope = rememberCoroutineScope()
    val eligible = selectedItems.filter { it.status == GoodsStatus.NOT_GOTTEN && !it.isExcluded }
    val wishable = selectedItems.filter { it.status != GoodsStatus.GOTTEN }
    val statusButtons = listOf(
        BulkAction(statusLabel(GoodsStatus.GOTTEN), statusColor(GoodsStatus.GOTTEN), count > 0) {
            onApply(GoodsStatus.GOTTEN, null)
        },
        BulkAction(statusLabel(GoodsStatus.NOT_GOTTEN), statusColor(GoodsStatus.NOT_GOTTEN), count > 0) {
            onApply(GoodsStatus.NOT_GOTTEN, null)
        },
        BulkAction(statusLabel(GoodsStatus.PENDING), statusColor(GoodsStatus.PENDING), count > 0) {
            showPurchaseDialog = true
        },
        // 위시: 고른 굿즈가 모두 위시면 끄고, 하나라도 아니면 모두 켠다(켜면 수집제외는 풀린다).
        // 보유 굿즈는 위시를 켤 수 없어 보유가 아닌 것만 대상으로 한다.
        BulkAction(tr(R.string.common_status_wish), AppStyles.colorWish, wishable.isNotEmpty()) {
            scope.launch {
                wishSelected(wishable, on = !wishable.all { it.isWish })
                onClearSelection()
            }
        },
        BulkAction(tr(R.string.common_status_excluded), GottenStatus.EXCLUDED.color(), eligible.isNotEmpty()) {
            scope.launch {
                excludeSelected(eligible)
                onClearSelection()
            }
        }
    )

    if (vertical) {
        val stacked: @Composable ColumnScope.() -> Unit = {
            Text(
                text = if (count > 0) tr(R.string.multi_n_selected, count) else tr(R.string.multi_tap_to_select_nl),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = if (count > 0) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = if (allSelected) onClearSelection else onSelectAll) {
                ButtonLabel(if (allSelected) tr(R.string.multi_deselect_all) else tr(R.string.multi_select_all))
            }
            // 박스 없이 상태 색 글자만 두고 칸 사이를 가로선으로 나눈다.
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            statusButtons.forEach { action ->
                LineActionButton(
                    label = action.label,
                    color = action.color,
                    enabled = action.enabled,
                    onClick = action.onClick,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        if (embedded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = stacked
            )
            return
        }
        Surface(
            modifier = Modifier
                .width(VERTICAL_BULK_WIDTH)
                .fillMaxHeight(),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = stacked
            )
        }
        return
    }

    // 바탕은 칠하지 않는다(화면 바탕 위에 흰 띠처럼 떠 보인다)
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        if (showSummary) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BulkSelectionSummary(count, allSelected, onSelectAll, onClearSelection)
            }
        }
        // 상태별 동작은 세로선으로 나눈다.
        // 다섯 칸이 좁으므로 바깥 여백은 줄이고, 칸 안에 여백을 두어 글자가 세로선에 붙지 않게 한다.
        Row(
            modifier = Modifier.padding(horizontal = sidePadding).softCard(CardRadius.item).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            statusButtons.forEachIndexed { index, action ->
                if (index > 0) {
                    VerticalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                LineActionButton(
                    label = action.label,
                    color = action.color,
                    enabled = action.enabled,
                    onClick = action.onClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private data class BulkAction(val label: String, val color: Color, val enabled: Boolean, val onClick: () -> Unit)

private suspend fun wishSelected(items: List<GoodsItem>, on: Boolean) {
    val official = items.filterIsInstance<GoodsEntity>()
    val fan = items.filterIsInstance<FanGoodsEntity>()
    val betray = items.filterIsInstance<BetrayGoodsEntity>()

    if (official.isNotEmpty()) App.database.withTransaction {
        val dao = App.database.goodsDao()
        official.forEach { dao.setWish(it.goodsUid, on) }
    }
    if (fan.isNotEmpty()) App.fanDatabase.withTransaction {
        val dao = App.fanDatabase.fanGoodsDao()
        fan.forEach { dao.setWish(it.fanGoodsId, on) }
    }
    if (betray.isNotEmpty()) App.betrayDatabase.withTransaction {
        val dao = App.betrayDatabase.betrayDao()
        betray.forEach { dao.setWish(it.goodsId, on) }
    }
}

private suspend fun excludeSelected(items: List<GoodsItem>) {
    val official = items.filterIsInstance<GoodsEntity>()
    val fan = items.filterIsInstance<FanGoodsEntity>()
    val betray = items.filterIsInstance<BetrayGoodsEntity>()

    if (official.isNotEmpty()) App.database.withTransaction {
        val dao = App.database.goodsDao()
        official.forEach { dao.setExcluded(it.goodsUid, true) }
    }
    if (fan.isNotEmpty()) App.fanDatabase.withTransaction {
        val dao = App.fanDatabase.fanGoodsDao()
        fan.forEach { dao.setExcluded(it.fanGoodsId, true) }
    }
    if (betray.isNotEmpty()) App.betrayDatabase.withTransaction {
        val dao = App.betrayDatabase.betrayDao()
        betray.forEach { dao.setExcluded(it.goodsId, true) }
    }
}

/** 박스 없는 동작 버튼: 색 글자만 있고 누르는 영역은 칸 전체. 잠기면 흐리게 보인다. */
@Composable
internal fun LineActionButton(
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        ButtonLabel(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            // 한 줄에 다섯 칸이 들어가므로 긴 이름(영어 'Not collecting' 등)은 두 줄로
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 다중 선택 중의 안내 한 줄: "N개 선택됨"(아직 없으면 고르라는 안내) + 전체 선택/선택 해제.
 * [BulkStatusBar] 의 첫 줄이고, 세로 화면에서는 잠긴 필터 칩 대신 그 자리에 넣어 쓴다.
 */
@Composable
fun RowScope.BulkSelectionSummary(
    count: Int,
    allSelected: Boolean,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit
) {
    // 전체 선택 버튼이 왼쪽, 안내 문구가 오른쪽
    TextButton(onClick = if (allSelected) onClearSelection else onSelectAll) {
        ButtonLabel(if (allSelected) tr(R.string.multi_deselect_all) else tr(R.string.multi_select_all))
    }
    Text(
        text = if (count > 0) tr(R.string.multi_n_selected, count) else tr(R.string.multi_tap_to_select),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (count > 0) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        textAlign = androidx.compose.ui.text.style.TextAlign.End,
        modifier = Modifier.weight(1f).padding(end = 8.dp)
    )
}

/**
 * 한 화면이 다중 선택 일괄 변경에 넘기는 값 묶음.
 *
 * @param selectedItems 화면에 보이면서 선택된 굿즈
 * @param allSelected 화면에 보이는 굿즈가 모두 선택됐는지
 * @param onApply 고른 상태와(구매예정일 때만) 입력한 구매 정보
 */
class BulkSelection(
    val selectedItems: List<GoodsItem>,
    val allSelected: Boolean,
    val onSelectAll: () -> Unit,
    val onClearSelection: () -> Unit,
    val onApply: (GoodsStatus, PurchaseInfoEdit?) -> Unit
)

/**
 * 다중 선택 중에 잠긴 필터 칩 대신 그 자리에 넣는 내용([FilterBar] 의 selectionContent).
 * 세로 화면은 안내 한 줄(버튼은 [BulkStatusButtons] 로 목록 위에 따로 둔다),
 * [vertical] 이면(가로 화면의 왼쪽 줄) 안내와 버튼을 모두 위아래로 쌓는다.
 */
@Composable
fun BulkSelectionSlot(bulk: BulkSelection, vertical: Boolean) {
    if (vertical) {
        BulkStatusBar(
            selectedItems = bulk.selectedItems,
            allSelected = bulk.allSelected,
            onSelectAll = bulk.onSelectAll,
            onClearSelection = bulk.onClearSelection,
            onApply = bulk.onApply,
            vertical = true,
            embedded = true
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BulkSelectionSummary(bulk.selectedItems.size, bulk.allSelected, bulk.onSelectAll, bulk.onClearSelection)
        }
    }
}

/** 세로 화면에서 목록 바로 위에 두는 보유·미보유·구매예정 버튼 줄. 안내 줄은 [BulkSelectionSlot] 이 맡는다. */
@Composable
fun BulkStatusButtons(bulk: BulkSelection, sidePadding: androidx.compose.ui.unit.Dp = 8.dp) {
    BulkStatusBar(
        selectedItems = bulk.selectedItems,
        allSelected = bulk.allSelected,
        onSelectAll = bulk.onSelectAll,
        onClearSelection = bulk.onClearSelection,
        onApply = bulk.onApply,
        showSummary = false,
        sidePadding = sidePadding
    )
}

private val VERTICAL_BULK_WIDTH = 124.dp

/** 일괄 변경 버튼 줄([BulkStatusButtons])과 목록을 담는 틀. 안에 줄 → 목록 순서로 넣는다. */
@Composable
fun BulkStatusArea(content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) { content() }
}

/**
 * 한 화면의 다중 선택 상태. 굿즈 id 로 기억한다.
 * 필터로 가려진 굿즈가 선택에 남아 있어도 [visible] 로 화면에 보이는 것만 골라 쓴다.
 */
class GoodsSelection {
    var mode by mutableStateOf(false)
        private set
    var ids by mutableStateOf(emptySet<Int>())
        private set

    fun toggleMode() {
        mode = !mode
        ids = emptySet()
    }

    fun exit() {
        mode = false
        ids = emptySet()
    }

    fun toggle(id: Int) {
        ids = if (id in ids) ids - id else ids + id
    }

    fun selectAll(allIds: Collection<Int>) {
        ids = allIds.toSet()
    }

    fun clear() {
        ids = emptySet()
    }

    fun <T> visible(items: List<T>, idOf: (T) -> Int): List<T> = items.filter { idOf(it) in ids }
}

@Composable
fun rememberGoodsSelection() = remember { GoodsSelection() }

/** 목록 항목의 선택 표시(동그라미 / 체크) */
@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    Icon(
        imageVector = if (selected) Icons.Default.CheckCircle else Icons.Outlined.Circle,
        contentDescription = if (selected) tr(R.string.common_selected) else tr(R.string.common_not_selected),
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        modifier = modifier
            .size(24.dp)
            .background(MaterialTheme.colorScheme.surface, CircleShape)
    )
}

/** 일괄 변경 뒤 보여줄 안내 문구 */
fun bulkStatusMessage(count: Int, status: GoodsStatus): String = when (status) {
    GoodsStatus.GOTTEN -> tr(R.string.multi_done_gotten, count)
    GoodsStatus.NOT_GOTTEN -> tr(R.string.multi_done_not_gotten, count)
    GoodsStatus.PENDING -> tr(R.string.multi_done_pending, count)
}
