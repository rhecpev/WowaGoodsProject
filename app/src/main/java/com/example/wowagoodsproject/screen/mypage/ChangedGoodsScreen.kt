package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.component.AppAlertDialog
import com.example.wowagoodsproject.component.ButtonShape

import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChangeCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.component.EmptyState
import com.example.wowagoodsproject.component.CardRadius
import com.example.wowagoodsproject.component.softCard
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.ProcessFilter
import com.example.wowagoodsproject.component.ProcessFilterBar
import com.example.wowagoodsproject.component.SetGoodsDetailDialog
import com.example.wowagoodsproject.component.encodeGoodsImagePath
import com.example.wowagoodsproject.component.displayStatus
import com.example.wowagoodsproject.component.PickerSplitBody
import com.example.wowagoodsproject.component.findSetGoods
import com.example.wowagoodsproject.component.getSetComponents
import com.example.wowagoodsproject.component.purchaseInfo
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.ui.theme.AppStyles
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 데이터 업데이트로 바뀐 보유·구매예정 굿즈를 모아 본다.
 * 소식은 지우거나 한 번에 200개까지만 쌓이지만, 이 기록은 사용자가 지우기 전까지 남는다.
 * 카드는 기록 당시가 아니라 굿즈의 지금 값으로 그리고, 여기서 다이얼로그로 고친 굿즈에는 확인 표시를 한다.
 */
@Composable
fun ChangedGoodsScreen(
    onNavigateBack: () -> Unit = {},
    onNavigateToGoods: (GoodsEntity) -> Unit = {},
    /** [onNavigateToGoods] 로 시리즈에 옮긴 뒤 그 굿즈 상세를 띄운다 */
    onOpenGoodsDetail: (GoodsEntity) -> Unit = {},
    viewModel: ChangedGoodsViewModel = viewModel(),
    listState: LazyListState = rememberLazyListState()
) {
    val items by viewModel.items.collectAsState()
    val message by viewModel.message.collectAsState()
    val processFilter by viewModel.processFilter.collectAsState()
    var showClearDialog by remember { mutableStateOf(false) }
    var showClearCheckedDialog by remember { mutableStateOf(false) }
    // 다른 굿즈에 연결할 기록, 구매 정보와 함께 지울지 물을 기록
    var connectTarget by remember { mutableStateOf<ChangedGoodsItem?>(null) }
    var deleteTarget by remember { mutableStateOf<ChangedGoodsItem?>(null) }
    val doneCount = items.count { it.record.isChecked }
    // '확인한 것 삭제'는 구매 정보가 걸려 있는 기록을 남긴다(연결하거나 하나씩 지워야 한다)
    val clearableDoneCount = items.count { it.record.isChecked && it.purchases.isEmpty() }
    val filteredItems = when (processFilter) {
        ProcessFilter.ALL -> items
        ProcessFilter.DONE -> items.filter { it.record.isChecked }
        ProcessFilter.TODO -> items.filter { !it.record.isChecked }
    }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val context = LocalContext.current

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    val scope = rememberCoroutineScope()
    ChangedGoodsDialogs(
        viewModel = viewModel,
        onSeriesClick = onNavigateToGoods,
        onOpenDetail = onOpenGoodsDetail,
        // 그 굿즈의 기록이 목록에 있으면 그 자리로 옮긴다
        onShowInList = { goods ->
            val index = filteredItems.indexOfFirst { it.current?.goodsUid == goods.goodsUid }
            if (index >= 0) scope.launch { listState.animateScrollToItem(index) }
        }
    )

    if (showClearCheckedDialog) {
        AppAlertDialog(

            onDismissRequest = { showClearCheckedDialog = false },
            title = { Text(tr(R.string.changed_clear_checked)) },
            text = { Text(tr(R.string.changed_clear_checked_q, clearableDoneCount)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteChecked()
                    showClearCheckedDialog = false
                }) { ButtonLabel(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearCheckedDialog = false }) { ButtonLabel(tr(R.string.common_cancel)) }
            }
        )
    }

    if (showClearDialog) {
        AppAlertDialog(

            onDismissRequest = { showClearDialog = false },
            title = { Text(tr(R.string.changed_clear_all)) },
            text = {
                val q = tr(R.string.changed_clear_all_q, items.size)
                Text(if (items.any { it.purchases.isNotEmpty() }) q + "\n\n" + tr(R.string.changed_delete_purchase_body) else q)
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAll()
                    showClearDialog = false
                }) { ButtonLabel(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { ButtonLabel(tr(R.string.common_cancel)) }
            }
        )
    }

    deleteTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(tr(R.string.changed_delete_purchase_title)) },
            text = { Text(tr(R.string.changed_delete_purchase_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target.record)
                    deleteTarget = null
                }) { ButtonLabel(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { ButtonLabel(tr(R.string.common_cancel)) }
            }
        )
    }

    connectTarget?.let { target ->
        ConnectGoodsPicker(
            record = target.record,
            goods = viewModel.allGoods.collectAsState().value,
            onPick = { viewModel.connect(target.record, it); connectTarget = null },
            onDismiss = { connectTarget = null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = tr(R.string.common_changed_goods),
            onBack = onNavigateBack,
            actions = {
                if (clearableDoneCount > 0) {
                    TextButton(onClick = { showClearCheckedDialog = true }) { ButtonLabel(tr(R.string.changed_clear_checked)) }
                }
                if (items.isNotEmpty()) {
                    TextButton(onClick = { showClearDialog = true }) { ButtonLabel(tr(R.string.common_delete_all)) }
                }
            }
        )

        if (items.isNotEmpty()) {
            ProcessFilterBar(
                selected = processFilter,
                onSelect = { viewModel.setProcessFilter(it) },
                totalCount = items.size,
                doneCount = doneCount
            )
        }

        if (items.isEmpty()) {
            EmptyState(
                icon = Icons.Default.ChangeCircle,
                title = tr(R.string.changed_empty),
                message = tr(R.string.changed_empty_msg)
            )
        } else if (filteredItems.isEmpty()) {
            EmptyState(
                icon = Icons.Default.ChangeCircle,
                title = if (processFilter == ProcessFilter.DONE) tr(R.string.changed_empty_done) else tr(R.string.changed_empty_todo),
                message = tr(R.string.changed_empty_filter_msg)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                // 홈·공식 목록과 같은 둥근 카드를 간격을 두고 쌓는다
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredItems, key = { it.record.changedId }) { item ->
                    ChangedGoodsCard(
                        item = item,
                        timeText = dateFormat.format(Date(item.record.changedTime)),
                        onGoClick = { item.current?.let(onNavigateToGoods) },
                        onOpen = { item.current?.let { viewModel.openGoods(it) } },
                        onRestore = { viewModel.restore(item.record) },
                        onConnect = { connectTarget = item },
                        onDelete = {
                            // 걸려 있던 구매 정보가 있으면 함께 지워지므로 한 번 묻는다
                            if (item.purchases.isNotEmpty()) deleteTarget = item else viewModel.delete(item.record)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangedGoodsCard(
    item: ChangedGoodsItem,
    timeText: String,
    onGoClick: () -> Unit,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
    onConnect: () -> Unit,
    onDelete: () -> Unit
) {
    val record = item.record
    val current = item.current
    val (kindText, kindColor) = when {
        record.statusKept -> tr(R.string.changed_kind_info) to MaterialTheme.colorScheme.primary
        record.isDeleted -> tr(R.string.changed_kind_deleted) to MaterialTheme.colorScheme.error
        record.isRestored -> tr(R.string.changed_kind_restored) to AppStyles.colorGotten
        else -> tr(R.string.changed_kind_reset) to MaterialTheme.colorScheme.error
    }
    // 지금 굿즈가 있으면 그 값을, 원본에서 사라졌으면 사라지기 전 정보를 보여 준다.
    // 변경 기록은 늘 공식 굿즈라 공식 번역표로 지금 언어에 맞춘다(저장 값은 한국어 원본).
    val chara = DataTr.chara(current?.goodsChara ?: record.oldChara)
    val category = DataTr.category(current?.goodsCategory ?: record.oldCategory)
    val series = DataTr.series(current?.goodsSeries ?: record.oldSeries)
    val price = DataTr.price(current?.goodsPrice ?: record.oldPrice)
    val encodedPath = encodeGoodsImagePath(current?.goodsUrl ?: record.oldUrl)

    // 열 굿즈가 없으면 누를 수 없다. 버튼(바로가기·되돌리기·삭제)은 각자 눌림을 받는다.
    // 홈·공식과 같은 둥근 카드. 왼쪽 세로선은 기록 종류 색.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softCard(CardRadius.item)
            .clickable(enabled = current != null, onClick = onOpen)
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(kindColor)
        )
        Column(modifier = Modifier.padding(start = AppStyles.paddingMedium, top = 4.dp, bottom = 4.dp)) {

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = kindText,
                    style = AppStyles.textCardSmall,
                    fontWeight = FontWeight.Bold,
                    color = kindColor
                )
                Spacer(modifier = Modifier.width(AppStyles.paddingSmall))
                Text(
                    text = timeText,
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = tr(R.string.changed_delete_record),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppStyles.paddingSmall))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (record.isChecked) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = tr(R.string.changed_checked),
                        tint = AppStyles.colorGotten,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(AppStyles.paddingSmall))
                }
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 72.dp)
                        .clip(ButtonShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(
                            model = if (encodedPath.isNotEmpty()) encodedPath else null
                        ),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.width(AppStyles.paddingMedium))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chara,
                        style = AppStyles.textCardTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = category,
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = series,
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (price.isNotBlank()) {
                        Text(
                            text = price,
                            style = AppStyles.textCardSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusLine(current = current, oldStatus = record.oldStatus)
                }

                if (current != null) {
                    TextButton(onClick = onGoClick) { ButtonLabel(tr(R.string.changed_go)) }
                }
            }

            if (record.detailLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    record.detailLines.forEach { line ->
                        Text(
                            text = "· $line",
                            style = AppStyles.textCardSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (item.purchases.isNotEmpty()) {
                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item.purchases.forEach { p ->
                        val where = listOf(p.purchaseStore, p.purchaseDate).filter { it.isNotBlank() }.joinToString(" · ")
                        Text(
                            text = "· " + tr(
                                if (p.isReceived) R.string.changed_received_line else R.string.changed_pending_line,
                                p.quantity, where
                            ).trim(),
                            style = AppStyles.textCardSmall,
                            color = AppStyles.colorPending
                        )
                    }
                }
            }
            if (record.canConnect) {
                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                Row(modifier = Modifier.align(Alignment.End)) {
                    TextButton(onClick = onConnect, shape = ButtonShape) { ButtonLabel(tr(R.string.changed_connect_other)) }
                    if (record.canRestore) {
                        TextButton(onClick = onRestore, shape = ButtonShape) {
                            ButtonLabel(tr(R.string.changed_restore), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    }
}

/** 기록에서 연 굿즈의 상세 다이얼로그와, 그 굿즈가 세트 구성품이면 세트 다이얼로그 */
@Composable
private fun ChangedGoodsDialogs(
    viewModel: ChangedGoodsViewModel,
    onSeriesClick: (GoodsEntity) -> Unit,
    /** 시리즈로 옮긴 뒤 그 굿즈 상세를 띄운다(세트 창의 구성품 시리즈명) */
    onOpenDetail: (GoodsEntity) -> Unit = {},
    /** 세트 창에서 상세로 넘어온 구성품의 자리로 목록을 옮긴다 */
    onShowInList: (GoodsEntity) -> Unit = {}
) {
    val openedGoodsId by viewModel.openedGoodsId.collectAsState()
    val allGoods by viewModel.allGoods.collectAsState()
    var selectedSetGoods by remember { mutableStateOf<GoodsEntity?>(null) }
    var setDialogComponent by remember { mutableStateOf<GoodsEntity?>(null) }

    // 상태를 바꾸면 굿즈 목록이 다시 흘러와 다이얼로그도 최신 값을 보여 준다.
    val openedGoods = allGoods.find { it.goodsUid == openedGoodsId }
    val seriesGoods = remember(allGoods, openedGoods?.goodsSeries, selectedSetGoods?.goodsSeries) {
        val series = selectedSetGoods?.goodsSeries ?: openedGoods?.goodsSeries
        allGoods.filter { it.goodsSeries == series }
    }

    openedGoods?.let { goods ->
        val parentSet = findSetGoods(goods, seriesGoods)
        val setComponents = parentSet?.let { getSetComponents(it, seriesGoods) } ?: emptyList()
        GoodsDetailDialog(
            itemKey = com.example.wowagoodsproject.component.goodsIdentity(goods),
            imgPath = goods.imgPath,
            series = goods.series,
            chara = goods.chara,
            category = goods.category,
            price = goods.price,
            isGotten = goods.isGotten,
            goodsStatus = goods.status,
            isWish = goods.isWish,
            onToggleWish = { com.example.wowagoodsproject.db.toggleGoodsWish(goods) },
            isExcluded = goods.isExcluded,
            onToggleExcluded = { com.example.wowagoodsproject.db.toggleGoodsExcluded(goods) },
            extraPurchase = com.example.wowagoodsproject.db.extraPurchaseOf(goods),
            // 이 화면은 상태를 바꾸면 처리로 넘기고 상세를 닫는다(아래 옛 토글과 같게)
            onSetStatus = { s -> viewModel.setStatus(goods, s); viewModel.dismissGoods() },
            isPending = goods.status == GoodsStatus.PENDING,
            memo = goods.goodsMemo,
            categoryTr = goods.categoryTr,
            memoTr = goods.memoTr,
            priceTr = goods.priceTr,
            setGoods = parentSet,
            setComponentTotal = setComponents.size,
            setComponentGotten = setComponents.count { it.isGotten },
            onSetClick = {
                setDialogComponent = goods
                selectedSetGoods = parentSet
            },
            onDismiss = { viewModel.dismissGoods() },
            onToggleGotten = {
                viewModel.toggleGotten(goods)
                viewModel.dismissGoods()
            },
            onSetPending = {
                viewModel.togglePending(goods)
                viewModel.dismissGoods()
            },
            purchaseInfo = goods.purchaseInfo,
            shippingDate = goods.shippingDate,
            onToggleShipping = { viewModel.toggleShipping(goods) },
            quantity = goods.quantity,
            onQuantityChange = { viewModel.setQuantity(goods, it) },
            onSavePendingInfo = { info ->
                viewModel.savePending(goods, info)
                viewModel.dismissGoods()
            },
            onDelete = {},
            showDelete = false,
            onSeriesClick = {
                viewModel.dismissGoods()
                onSeriesClick(goods)
            }
        )
    }

    selectedSetGoods?.let { setGoods ->
        val components = getSetComponents(setGoods, seriesGoods)
        SetGoodsDetailDialog(
            setGoods = setGoods,
            components = components,
            initialComponent = setDialogComponent,
            onDismiss = { selectedSetGoods = null; setDialogComponent = null },
            onToggleGotten = { component -> viewModel.toggleGotten(component) },
            onSetStatus = { component, s -> viewModel.setStatus(component, s) },
            onSetPending = { component -> viewModel.togglePending(component) },
            onBulkSetStatus = { status ->
                viewModel.bulkSetStatus(setGoods, components, status)
                selectedSetGoods = null
                setDialogComponent = null
            },
            onSavePendingInfo = { component, info -> viewModel.savePending(component, info) },
            onBulkSavePending = { info ->
                viewModel.bulkSetStatus(setGoods, components, GoodsStatus.PENDING, info)
                selectedSetGoods = null
                setDialogComponent = null
            },
            onQuantityChange = { component, q -> viewModel.setQuantity(component, q) },
            // 큰 사진의 상세 단추: 세트를 닫고 아래 굿즈 상세를 그 구성품으로 바꾼다.
            onOpenDetail = { component ->
                selectedSetGoods = null
                setDialogComponent = null
                if (openedGoodsId != component.goodsUid) viewModel.openGoods(component)
                onShowInList(component)
            },
            // 태블릿 칸 보기에서 구성품 시리즈명: 세트를 닫고 그 구성품이 있는 시리즈로 옮겨 상세를 띄운다.
            onSeriesClick = { component ->
                selectedSetGoods = null
                setDialogComponent = null
                viewModel.dismissGoods()
                onSeriesClick(component)
                onOpenDetail(component)
            }
        )
    }
}

/**
 * 굿즈의 지금 상태와 수량. 상태가 기록 당시와 달라졌으면(초기화 등) 원래 상태도 함께 적는다.
 * 원본에서 사라진 굿즈는 사라지기 전 상태만 적는다.
 */
@Composable
private fun StatusLine(current: GoodsEntity?, oldStatus: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (current != null) {
            val quantity = if (current.status != GoodsStatus.NOT_GOTTEN && current.goodsQuantity > 1) " " + tr(R.string.changed_qty_suffix, current.goodsQuantity) else ""
            val now = com.example.wowagoodsproject.component.recordStatusOf(current.goodsStatus, current.goodsIsWish)
            StatusPill(statusLabel(now) + quantity, statusColor(now))
            if (now != oldStatus && oldStatus.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = tr(R.string.changed_was, statusLabel(oldStatus)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (oldStatus.isNotEmpty()) {
            StatusPill(tr(R.string.changed_was_goods, statusLabel(oldStatus)), statusColor(oldStatus))
        }
    }
}

private fun statusLabel(status: String) = when (status) {
    GoodsStatus.PENDING.name -> tr(R.string.update_status_pending)
    GoodsStatus.GOTTEN.name -> tr(R.string.update_status_gotten)
    com.example.wowagoodsproject.component.LEGACY_WISH_STATUS -> tr(R.string.update_status_wish)
    else -> tr(R.string.common_status_none_full)
}

@Composable
private fun statusColor(status: String): Color = when (status) {
    GoodsStatus.PENDING.name -> AppStyles.colorPending
    GoodsStatus.GOTTEN.name -> AppStyles.colorGotten
    com.example.wowagoodsproject.component.LEGACY_WISH_STATUS -> AppStyles.colorWish
    else -> AppStyles.colorNotGotten
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color
    )
}

/**
 * 사라진 굿즈를 연결할 굿즈 고르기. 캐릭터 고르기 창과 같은 틀(FilterDialogFrame·PickerSplitBody)에
 * 검색창과 목록 줄(GoodsListItem)을 쓴다. 같은 시리즈·캐릭터·종류가 먼저 나온다.
 */
@Composable
private fun ConnectGoodsPicker(
    record: com.example.wowagoodsproject.db.changed.ChangedGoodsEntity,
    goods: List<GoodsEntity>,
    onPick: (GoodsEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val sorted = remember(goods, record) {
        goods.filter { it.goodsCategory != com.example.wowagoodsproject.component.CATEGORY_SET }
            .sortedByDescending {
                (if (it.goodsSeries == record.oldSeries) 4 else 0) +
                    (if (it.goodsChara == record.oldChara) 2 else 0) +
                    (if (it.goodsCategory == record.oldCategory) 1 else 0)
            }
    }
    val filtered = remember(sorted, search) {
        if (search.isBlank()) sorted
        else sorted.filter {
            DataTr.matches(it.goodsSeries, DataTr.series(it.goodsSeries), search) ||
                DataTr.matches(it.goodsChara, DataTr.chara(it.goodsChara), search) ||
                DataTr.matches(it.goodsCategory, DataTr.category(it.goodsCategory), search)
        }
    }
    com.example.wowagoodsproject.component.FilterDialogFrame(
        title = tr(R.string.changed_pick_title),
        onDismiss = onDismiss,
        onClear = null
    ) {
        PickerSplitBody(top = {
            com.example.wowagoodsproject.component.SearchField(
                query = search,
                onQueryChange = { search = it },
                placeholder = tr(R.string.changed_pick_search)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }, list = { m ->
            LazyColumn(modifier = m) {
                items(filtered, key = { it.goodsUid }) { g ->
                    com.example.wowagoodsproject.component.GoodsListItem(
                        imgPath = g.imgPath,
                        series = g.series,
                        chara = g.chara,
                        category = g.category,
                        price = g.price,
                        isGotten = g.isGotten,
                        gottenStatus = g.displayStatus(),
                        memo = g.memo,
                        categoryTr = g.categoryTr,
                        memoTr = g.memoTr,
                        priceTr = g.priceTr,
                        quantity = g.quantity,
                        onClick = { onPick(g) }
                    )
                }
            }
        }, bottom = {
            OutlinedButton(shape = ButtonShape, onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { ButtonLabel(tr(R.string.common_cancel)) }
        })
    }
}
