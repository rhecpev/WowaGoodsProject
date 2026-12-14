package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.categoryLabel
import com.example.wowagoodsproject.i18n.memoLabel
import com.example.wowagoodsproject.i18n.priceLabel

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.ui.theme.AppStyles
import java.io.File

/**
 * 세트 굿즈와 구성품 목록.
 * 제목 줄에 세트 정보(사진·이름·시리즈·가격·보유 수)를 늘 보여 준다.
 * 세로 화면: 위에 고른 구성품 정보 + 상태 선택, 아래에 구성품 목록, 맨 아래 일괄 변경.
 * 가로 화면: 왼쪽 목록, 오른쪽 상세. 일괄 변경은 제목 줄에 둔다.
 * 사진은 누르면 전체 화면으로 크게 본다.
 *
 * [onSavePendingInfo]/[onBulkSavePending] 을 넘기면 '구매예정'을 고를 때 구매 정보 입력 다이얼로그를 먼저 띄운다.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SetGoodsDetailDialog(
    setGoods: GoodsEntity,
    components: List<GoodsEntity>,
    initialComponent: GoodsEntity? = null,
    onDismiss: () -> Unit,
    onToggleGotten: (GoodsEntity) -> Unit,
    onSetPending: (GoodsEntity) -> Unit = {},
    onBulkSetStatus: (GoodsStatus) -> Unit = {},
    highlightChara: String? = null,
    highlightCategory: String? = null,
    onSavePendingInfo: ((GoodsEntity, PurchaseInfo) -> Unit)? = null,
    onBulkSavePending: ((PurchaseInfo) -> Unit)? = null,
    /** 구성품 하나의 보유 수량을 바꾼다(세트 자체 수량이 아님). null 이면 수량 칸을 두지 않는다. */
    onQuantityChange: ((GoodsEntity, Int) -> Unit)? = null,
    /**
     * 태블릿 칸 보기에서 오른쪽 구성품 상세의 시리즈명을 눌렀을 때. 부르는 쪽이 세트를 닫고
     * 그 구성품 상세만 남긴 채 시리즈로 옮겨 간다.
     */
    onSeriesClick: ((GoodsEntity) -> Unit)? = null,
    /** 구성품 상세의 상태 줄(수집 안 함 포함)이 상태를 바로 적는다. */
    onSetStatus: (GoodsEntity, GoodsStatus) -> Unit = { g, s -> com.example.wowagoodsproject.db.setGoodsStatus(g, s) }
){
    // 구매 정보를 받는 중인 대상. 구성품 하나면 그 굿즈, 일괄 변경이면 null 인 채로 bulkPending 이 켜진다.
    var pendingTarget by remember { mutableStateOf<GoodsEntity?>(null) }
    var bulkPending by remember { mutableStateOf(false) }

    var selectedComponent by remember(initialComponent) { mutableStateOf(initialComponent) }
    val currentComponent = selectedComponent?.let { selected ->
        components.find { it.goodsUid == selected.goodsUid }
    }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val gottenCount = components.count { it.isGotten }

    // 구성품 순서: 지금 거르고 있는 캐릭터·카테고리에 맞는 것 먼저 → 굿즈 목록과 같은 순서
    // (선호 캐릭터 우선순위 → 캐릭터 한 명인 것 → 캐릭터명 → 카테고리). 보유 상태로는 섞지 않아 상태를 바꿔도 줄이 튀지 않는다.
    val charaIcons = LocalCharaIcons.current ?: WuwaCharaIcons.map
    val sortedComponents = remember(components, highlightChara, highlightCategory, charaIcons) {
        val ranks = charaIcons.filterValues { it.favoriteOrder > 0 }.mapValues { it.value.favoriteOrder }
        GoodsSort.official(components, ranks).sortedByDescending { component ->
            val charaHit = highlightChara != null && hasChara(component.chara, highlightChara)
            val categoryHit = highlightCategory != null && component.category == highlightCategory
            when {
                charaHit && categoryHit -> 2
                charaHit || categoryHit -> 1
                else -> 0
            }
        }
    }

    val onChangeStatus: (GoodsEntity, GoodsStatus) -> Unit = { comp, target ->
        if (target == GoodsStatus.PENDING && onSavePendingInfo != null) {
            pendingTarget = comp
        } else {
            applyStatusChange(
                current = comp.status,
                target = target,
                onToggleGotten = { onToggleGotten(comp) },
                onSetPending = { onSetPending(comp) },
                // 수집 안 함도 고를 수 있게 상태를 바로 적는다
                onSetStatus = { onSetStatus(comp, it) }
            )
        }
    }
    val onBulkChange: (GoodsStatus) -> Unit = { target ->
        if (target == GoodsStatus.PENDING && onBulkSavePending != null) bulkPending = true
        else onBulkSetStatus(target)
    }

    pendingTarget?.let { comp ->
        if (onSavePendingInfo != null) {
            PurchaseInfoDialog(
                initial = comp.purchaseInfo,
                title = if (comp.status == GoodsStatus.PENDING) tr(R.string.detail_edit_purchase) else tr(R.string.detail_mark_pending),
                confirmText = if (comp.status == GoodsStatus.PENDING) tr(R.string.common_save) else tr(R.string.detail_to_pending),
                prefillToday = comp.status != GoodsStatus.PENDING,
                onDismiss = { pendingTarget = null },
                onConfirm = { edit ->
                    pendingTarget = null
                    onSavePendingInfo(comp, edit.applyTo(comp.purchaseInfo))
                }
            )
        }
    }
    // 사진을 누르면 크게 본다. 세트 사진과 구성품 사진 모두.
    var fullImage by remember { mutableStateOf<Any?>(null) }
    fullImage?.let { model ->
        FullScreenImageViewer(model = model, onDismiss = { fullImage = null })
    }

    if (bulkPending && onBulkSavePending != null) {
        // 구성품들의 값이 하나로 같을 때만 미리 채워 준다.
        val common = PurchaseInfo(
            purchaseStore = components.map { it.purchaseStore }.distinct().singleOrNull() ?: "",
            receiveDate = components.map { it.receiveDate }.distinct().singleOrNull() ?: "",
            purchaseDate = components.map { it.purchaseDate }.distinct().singleOrNull() ?: ""
        )
        PurchaseInfoDialog(
            initial = common,
            title = tr(R.string.set_pending_n, components.size),
            confirmText = tr(R.string.detail_to_pending),
            // 구성품마다 다른 구매일을 오늘로 덮지 않게, 모두 비었고 아직 구매예정이 아닐 때만 오늘을 넣는다.
            prefillToday = components.all { it.purchaseDate.isEmpty() && it.status != GoodsStatus.PENDING },
            onDismiss = { bulkPending = false },
            onConfirm = { edit ->
                bulkPending = false
                onBulkSavePending(edit.applyTo(common))
            }
        )
    }

    // 가로 2번 모드(메뉴 | 목록 | 상세): 창을 띄우지 않고 [메뉴 | 세트 구성품 | 구성품 상세] 로 바꾼다.
    // 가운데 칸은 목록 자리를 덮고, 오른쪽 칸에는 고른 구성품 상세를 굿즈 상세 위에 올린다(닫으면 원래 상세로 돌아간다).
    val inPanes = MiddlePane(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SetInfoHeader(
                    setGoods = setGoods,
                    componentTotal = components.size,
                    componentGotten = gottenCount,
                    onImageClick = { fullImage = it },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = tr(R.string.common_close))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))
            ComponentList(
                components = sortedComponents,
                selectedId = currentComponent?.goodsUid,
                highlightChara = highlightChara,
                highlightCategory = highlightCategory,
                onSelect = { selectedComponent = if (selectedComponent?.goodsUid == it.goodsUid) null else it },
                onChangeStatus = onChangeStatus,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = tr(R.string.set_bulk_change),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            BulkStatusButtons(components = components, onSelect = onBulkChange)
        }
    }
    if (inPanes) {
        // 오른쪽 칸은 단일 굿즈 상세와 똑같은 창(같은 부품)으로 고른 구성품을 보여 준다.
        // 닫기·뒤로 가기는 세트 전체를 닫는다(가운데 칸도 함께, 아래 깔린 원래 굿즈 상세로 돌아간다).
        val comp = currentComponent
        if (comp != null) {
            GoodsDetailDialog(
                itemKey = goodsIdentity(comp),
                imgPath = comp.imgPath,
                series = comp.series,
                chara = comp.chara,
                category = comp.category,
                price = comp.price,
                isGotten = comp.isGotten,
                goodsStatus = comp.status,
                isWish = comp.isWish,
                onToggleWish = { com.example.wowagoodsproject.db.toggleGoodsWish(comp) },
                isExcluded = comp.isExcluded,
                onToggleExcluded = { com.example.wowagoodsproject.db.toggleGoodsExcluded(comp) },
                extraPurchase = com.example.wowagoodsproject.db.extraPurchaseOf(comp),
                onSetStatus = { s -> onSetStatus(comp, s) },
                isPending = comp.status == GoodsStatus.PENDING,
                memo = comp.goodsMemo,
                categoryTr = comp.categoryTr,
                memoTr = comp.memoTr,
                priceTr = comp.priceTr,
                onDismiss = onDismiss,
                onToggleGotten = { onToggleGotten(comp) },
                onSetPending = { onSetPending(comp) },
                onDelete = {},
                showDelete = false,
                purchaseInfo = comp.purchaseInfo,
                onSavePendingInfo = onSavePendingInfo?.let { save -> { info -> save(comp, info) } },
                quantity = comp.quantity,
                onQuantityChange = onQuantityChange?.let { change -> { q -> change(comp, q) } },
                onSeriesClick = { onSeriesClick?.invoke(comp) }
            )
        } else {
            AdaptiveSheet(onDismiss = onDismiss, panelCloseButton = true) {
                SelectHint(modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp))
            }
        }
        return
    }

    // 화면을 돌리면 아래에 깔린 굿즈 상세가 시트 ↔ 오른쪽 패널로 바뀌며 창을 새로 만들어 이 창 위로 올라온다
    // (세트 창이 상세 밑에 가려져 다시 눌러도 반응이 없어 보였다). 방향이 바뀌면 이 창도 새로 띄워 맨 위로 올린다.
    androidx.compose.runtime.key(configuration.orientation) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f),
            shape = RectangleShape, // 앱 전체 기준: 팝업 틀도 각지게
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
            ) {
                // 세트 정보는 구성품을 골랐든 안 골랐든 늘 제목 줄에 보인다. 사진을 누르면 크게 본다.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SetInfoHeader(
                        setGoods = setGoods,
                        componentTotal = components.size,
                        componentGotten = gottenCount,
                        onImageClick = { fullImage = it },
                        modifier = Modifier.weight(1f)
                    )
                    // 가로 화면은 높이가 모자라서 일괄 변경을 제목 줄에 붙여 왼쪽 상세 칸 높이를 확보한다.
                    if (isLandscape) {
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(R.string.set_bulk_change),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                            BulkStatusButtons(components = components, onSelect = onBulkChange)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = tr(R.string.common_close))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // 왼쪽 구성품 목록, 오른쪽 고른 구성품 상세.
                        ComponentList(
                            components = sortedComponents,
                            selectedId = currentComponent?.goodsUid,
                            highlightChara = highlightChara,
                            highlightCategory = highlightCategory,
                            onSelect = { selectedComponent = if (selectedComponent?.goodsUid == it.goodsUid) null else it },
                            onChangeStatus = onChangeStatus,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        // 사진·정보는 위에서 스크롤하고, 보유 상태 버튼은 칸 맨 아래에 고정해 스크롤 없이 누른다.
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (currentComponent != null) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    SelectedComponentDetail(
                                        comp = currentComponent,
                                        large = true,
                                        onChangeStatus = { onChangeStatus(currentComponent, it) },
                                        onImageClick = { fullImage = it },
                                        onEditPurchase = if (onSavePendingInfo != null) {
                                            { pendingTarget = currentComponent }
                                        } else null,
                                        onQuantityChange = onQuantityChange?.let { change -> { q -> change(currentComponent, q) } }
                                    )
                                }
                            } else {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    SelectHint()
                                }
                            }
                        }
                    }
                } else {
                    // 세로: 고른 구성품 상세가 내용 칸의 위 절반, 구성품 목록·일괄 변경이 아래 절반.
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        if (currentComponent != null) {
                            SelectedComponentDetail(
                                comp = currentComponent,
                                large = false,
                                onChangeStatus = { onChangeStatus(currentComponent, it) },
                                onImageClick = { fullImage = it },
                                onEditPurchase = if (onSavePendingInfo != null) {
                                    { pendingTarget = currentComponent }
                                } else null,
                                onQuantityChange = onQuantityChange?.let { change -> { q -> change(currentComponent, q) } }
                            )
                        } else {
                            SelectHint()
                        }
                    }
                    Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        Spacer(modifier = Modifier.height(12.dp))
                        ComponentList(
                            components = sortedComponents,
                            selectedId = currentComponent?.goodsUid,
                            highlightChara = highlightChara,
                            highlightCategory = highlightCategory,
                            onSelect = { selectedComponent = if (selectedComponent?.goodsUid == it.goodsUid) null else it },
                            onChangeStatus = onChangeStatus,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = tr(R.string.set_bulk_change),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        BulkStatusButtons(components = components, onSelect = onBulkChange)
                    }
                }
            }
        }
    }
    }
}

/** 구성품 상태가 이미 하나로 맞춰져 있으면 그 칸을 선택된 상태로 보여준다(섞여 있으면 선택 없음). */
@Composable
private fun BulkStatusButtons(components: List<GoodsEntity>, onSelect: (GoodsStatus) -> Unit) {
    StatusSegmentedButtons(
        current = components.map { it.status }.distinct().singleOrNull(),
        onSelect = onSelect
    )
}

/** 굿즈 이미지 경로를 Coil/전체화면 뷰어가 쓰는 모델로 바꾼다. 없으면 null. */
internal fun goodsImageModel(imgPath: String): Any? {
    val encodedPath = encodeGoodsImagePath(imgPath)
    return when {
        encodedPath.startsWith("http") -> encodedPath
        encodedPath.isNotEmpty() -> File(encodedPath)
        else -> null
    }
}

/** 둥근 모서리 이미지 칸. 이미지가 있으면 눌러서 크게 본다. */
@Composable
private fun ZoomableThumb(
    model: Any?,
    onClick: (Any) -> Unit,
    modifier: Modifier,
    corner: Int,
    innerPadding: Int
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = model != null) { model?.let(onClick) }
    ) {
        Image(
            painter = rememberAsyncImagePainter(model = model),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.dp),
            contentScale = ContentScale.Fit
        )
    }
}

/** 제목 줄의 세트 정보: 사진(누르면 크게) + 세트 이름 + 시리즈·가격 + 구성품 보유 수. */
@Composable
private fun SetInfoHeader(
    setGoods: GoodsEntity,
    componentTotal: Int,
    componentGotten: Int,
    onImageClick: (Any) -> Unit,
    modifier: Modifier = Modifier
) {
    val ownedColor = when {
        componentTotal > 0 && componentGotten == componentTotal -> AppStyles.colorGotten
        componentGotten > 0 -> AppStyles.colorPartialGotten
        else -> AppStyles.colorNotGotten
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        ZoomableThumb(
            model = goodsImageModel(setGoods.imgPath),
            onClick = onImageClick,
            modifier = Modifier.size(64.dp),
            corner = 0,
            innerPadding = 4
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = setGoods.memoLabel().ifEmpty { tr(R.string.common_set) },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (setGoods.series.isNotEmpty()) CardFieldRow(CardField.SERIES, 14.dp) {
                Text(
                    text = DataTr.series(setGoods.series),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (setGoods.price.isNotEmpty()) CardFieldRow(CardField.PRICE, 14.dp) {
                Text(
                    text = setGoods.priceLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CardFieldRow(CardField.ITEMS, 14.dp) {
                Text(
                    text = tr(R.string.detail_set_summary, componentTotal, componentGotten),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ownedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 구성품을 아직 고르지 않았을 때 상세 칸의 안내. */
@Composable
private fun SelectHint(modifier: Modifier = Modifier) {
    // 구성품을 고르지 않았을 때 상세 칸 가운데에 아이콘과 '굿즈 미선택'
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = Icons.Outlined.TouchApp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = tr(R.string.set_no_selection),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun SelectedComponentDetail(
    comp: GoodsEntity,
    large: Boolean,
    onChangeStatus: (GoodsStatus) -> Unit,
    onImageClick: (Any) -> Unit,
    /** 구매예정 구성품의 구매 정보 고치기. null 이면 수정 버튼 없이 보여 주기만 한다. */
    onEditPurchase: (() -> Unit)? = null,
    /** 이 구성품의 보유 수량 바꾸기. 미보유이거나 null 이면 수량 칸을 두지 않는다. */
    onQuantityChange: ((Int) -> Unit)? = null
) {
    val model = goodsImageModel(comp.imgPath)
    // 누르자마자 숫자가 바뀌어 보이게 먼저 반영하고, DB 값이 돌아오면 그 값으로 맞춘다(굿즈 상세와 같은 방식).
    var shownQuantity by remember(comp.goodsUid, comp.quantity) { mutableIntStateOf(comp.quantity) }
    // 위시 하트도 누르자마자 바뀌어 보이게 먼저 반영한다
    var shownWish by remember(comp.goodsUid, comp.goodsIsWish) { mutableStateOf(comp.goodsIsWish) }
    var shownExcluded by remember(comp.goodsUid, comp.goodsIsExcluded) { mutableStateOf(comp.goodsIsExcluded) }
    // 위시와 수집 안 함은 함께 켜지지 않는다
    val toggleWish = { shownWish = !shownWish; if (shownWish) shownExcluded = false; com.example.wowagoodsproject.db.toggleGoodsWish(comp) }
    val toggleExcluded = { shownExcluded = !shownExcluded; if (shownExcluded) shownWish = false; com.example.wowagoodsproject.db.toggleGoodsExcluded(comp) }
    // 수집 안 함은 미보유일 때만 누를 수 있다(아닐 때는 반투명)
    val canExclude = comp.status == GoodsStatus.NOT_GOTTEN
    val quantityRow: @Composable () -> Unit = {
        if (onQuantityChange != null && comp.status != GoodsStatus.NOT_GOTTEN) {
            Spacer(modifier = Modifier.height(4.dp))
            QuantityStepper(quantity = shownQuantity, onChange = { q -> shownQuantity = q; onQuantityChange(q) })
        }
    }

    Column {
        if (large) {
            // 가로 화면: 보유 상태 버튼은 감싸는 칸 맨 아래에 따로 고정해 둔다(여기서는 그리지 않는다).
            // 위시 하트는 굿즈 상세처럼 종류 이름 바로 옆
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = comp.categoryLabel(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                WishHeart(on = shownWish, onToggle = toggleWish)
                ExcludeToggle(on = shownExcluded, enabled = canExclude, onToggle = toggleExcluded)
            }
            Spacer(modifier = Modifier.height(8.dp))
            ZoomableThumb(
                model = model,
                onClick = onImageClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                corner = 0,
                innerPadding = 8
            )
            Spacer(modifier = Modifier.height(4.dp))
            GoodsCharaChips(comp.chara, modifier = Modifier.padding(vertical = 4.dp))
            DetailRow(label = tr(R.string.common_category), value = comp.categoryLabel(), field = CardField.CATEGORY, underline = true)
            DetailRow(label = tr(R.string.common_price), value = comp.priceLabel(), field = CardField.PRICE, underline = true)
            if (comp.memo.isNotEmpty()) DetailRow(label = tr(R.string.common_memo), value = comp.memoLabel(), field = CardField.MEMO, underline = true)
            quantityRow()
            if (comp.status == GoodsStatus.PENDING) {
                Spacer(modifier = Modifier.height(8.dp))
                ComponentPurchaseInfo(comp = comp, onEdit = onEditPurchase)
            }
        } else {
            // 세로: 위 절반 칸을 다 쓴다. 위 사진, 아래 굿즈 정보 → (구매예정이면) 구매 정보.
            // 위에 사진, 아래에 정보(칸을 반씩). 정보가 넘치면 아래 칸만 스크롤.
            Column(modifier = Modifier.fillMaxSize()) {
                ZoomableThumb(
                    model = model,
                    onClick = onImageClick,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    corner = 0,
                    innerPadding = 4
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                ) {
                    GoodsCharaChips(comp.chara, avatarSize = 32.dp)
                    // 세로: 위시 하트는 캐릭터 아이콘과 종류 사이 한 줄
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WishHeart(on = shownWish, onToggle = toggleWish, size = 20.dp)
                        Text(
                            text = tr(R.string.common_status_wish),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (shownWish) AppStyles.colorWish else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        ExcludeToggle(on = shownExcluded, enabled = canExclude, onToggle = toggleExcluded, size = 20.dp)
                        Text(
                            text = tr(R.string.common_status_excluded),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.alpha(if (canExclude) 1f else 0.35f)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailRow(label = tr(R.string.common_category), value = comp.categoryLabel(), field = CardField.CATEGORY, underline = true)
                    DetailRow(label = tr(R.string.common_price), value = comp.priceLabel(), field = CardField.PRICE, underline = true)
                    if (comp.memo.isNotEmpty()) DetailRow(label = tr(R.string.common_memo), value = comp.memoLabel(), field = CardField.MEMO, underline = true)
                    quantityRow()
                    // 구매예정이면 굿즈 정보 아래에 구매 정보
                    if (comp.status == GoodsStatus.PENDING) {
                        Spacer(modifier = Modifier.height(4.dp))
                        ComponentPurchaseInfo(comp = comp, onEdit = onEditPurchase)
                    }
                }
            }
        }
    }
}

/**
 * 구매예정 구성품의 구매 정보(굿즈 상세 시트와 같은 항목). 제목 줄 오른쪽 '수정'으로 고친다.
 * 정하지 않은 값은 '미정'. 배송은 시작했으면 '배송 중 (날짜~)'(오래 걸리면 빨갛게).
 */
@Composable
private fun ComponentPurchaseInfo(comp: GoodsEntity, onEdit: (() -> Unit)?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tr(R.string.detail_purchase_info),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            if (onEdit != null) {
                TextButton(onClick = onEdit, shape = RectangleShape) {
                    Text(tr(R.string.common_edit))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DetailRow(label = tr(R.string.detail_store), value = comp.purchaseStore.ifEmpty { tr(R.string.detail_undecided) }, field = CardField.STORE, underline = true)
        DetailRow(label = tr(R.string.detail_purchase_date), value = comp.purchaseDate.ifEmpty { tr(R.string.detail_undecided) }, field = CardField.PURCHASE_DATE, underline = true)
        DetailRow(label = tr(R.string.detail_receive_date), value = comp.receiveDate.ifEmpty { tr(R.string.detail_undecided) }, field = CardField.RECEIVE_DATE, underline = true,
            valueColor = if (isReceiveOverdue(comp.receiveDate)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        DetailRow(
            label = tr(R.string.detail_shipping),
            value = if (comp.shippingDate.isEmpty()) tr(R.string.detail_before_shipping) else tr(R.string.detail_shipping_since, comp.shippingDate),
            field = CardField.SHIPPING,
            underline = true,
            valueColor = if (com.example.wowagoodsproject.PendingGoodsNotifier.isShippingOverdue(comp.shippingDate)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ComponentList(
    components: List<GoodsEntity>,
    selectedId: Int?,
    highlightChara: String?,
    highlightCategory: String?,
    onSelect: (GoodsEntity) -> Unit,
    /** 고른 구성품 줄 바로 아래에 펼치는 보유 상태 버튼 */
    onChangeStatus: (GoodsEntity, GoodsStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = tr(R.string.set_items_n, components.size, components.count { it.isGotten }),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        // 구성품이 많아 넘치면 오른쪽 스크롤바로 끌어 옮긴다.
        val listState = rememberLazyListState()
        // 고른 줄 아래에 상태 버튼이 펼쳐지면 그 버튼까지 보이게 살짝 내린다.
        LaunchedEffect(selectedId) {
            val index = components.indexOfFirst { it.goodsUid == selectedId }
            if (index < 0) return@LaunchedEffect
            if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
            // 버튼 줄은 펼쳐지는 애니메이션으로 자라므로, 다 펼쳐질 때까지(약 0.5초) 매 프레임 줄 아래 끝을 따라간다.
            // (한 번만 맞추면 펼쳐지기 전 높이로 재서 맨 아래 구성품은 버튼이 화면 밖에 남았다)
            val start = System.nanoTime()
            while (System.nanoTime() - start < 500_000_000L) {
                androidx.compose.runtime.withFrameNanos { }
                val info = listState.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: continue
                val overflow = item.offset + item.size - info.viewportEndOffset
                // 줄이 화면보다 크면 위가 잘리지 않게 줄 맨 위까지만 올린다
                val limit = item.offset.coerceAtLeast(0)
                if (overflow > 0) listState.dispatchRawDelta(minOf(overflow, limit).toFloat())
            }
        }
        Row(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            items(components, key = { it.goodsUid }) { component ->
                val isSelected = selectedId == component.goodsUid
                val isHighlighted = when {
                    highlightChara != null && highlightCategory != null ->
                        hasChara(component.chara, highlightChara) && component.category == highlightCategory
                    highlightChara != null -> hasChara(component.chara, highlightChara)
                    highlightCategory != null -> component.category == highlightCategory
                    else -> false
                }
                val encodedPath = encodeGoodsImagePath(component.imgPath)
                // 소식 탭처럼 박스 없이 왼쪽에 보유 상태 색 세로선을 긋고 줄 아래를 얇은 선으로 나눈다.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .background(
                            when {
                                isSelected -> MaterialTheme.colorScheme.secondaryContainer
                                isHighlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                else -> Color.Transparent
                            }
                        )
                        .clickable { onSelect(component) }
                ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(component.displayStatus().color())
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .alpha(if (component.status == GoodsStatus.NOT_GOTTEN) 0.45f else 1f)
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
                    Column(modifier = Modifier.weight(1f)) {
                        // 캐릭터(굿즈 상세와 같은 칩, 작게) → 카테고리 → 가격
                        GoodsCharaChips(component.chara, avatarSize = 28.dp, fitWithCount = true)
                        CardFieldRow(CardField.CATEGORY, 14.dp) {
                            Text(
                                text = component.categoryLabel(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CardFieldRow(CardField.PRICE, 14.dp) {
                            Text(
                                text = component.priceLabel(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    GottenStatusBadge(status = component.displayStatus())
                }
                }
                // 이 구성품만 보유 상태 바꾸기: 고른 줄 바로 아래에 펼친다(다시 누르면 접힌다).
                androidx.compose.animation.AnimatedVisibility(visible = isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                            .padding(start = 13.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)
                    ) {
                        StatusSegmentedButtons(current = component.status, onSelect = { onChangeStatus(component, it) })
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        ListScrollbar(state = listState)
        }
    }
}
