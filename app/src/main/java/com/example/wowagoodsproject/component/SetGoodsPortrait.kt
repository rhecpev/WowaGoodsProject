package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.PendingGoodsNotifier
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.db.betray.charaNames
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.toggleGoodsExcluded
import com.example.wowagoodsproject.db.toggleGoodsWish
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.categoryLabel
import com.example.wowagoodsproject.i18n.memoLabel
import com.example.wowagoodsproject.i18n.priceLabel
import com.example.wowagoodsproject.i18n.tr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import coil.compose.rememberAsyncImagePainter

/**
 * 세트 창의 세로 화면 내용: 구성품 사진 줄 → 고른 구성품 상세 → 일괄 변경.
 * 상태를 바꿔도 사진 크기와 위치가 움직이지 않게, 상태에 따라 쓰지 않는 단추도 자리는 남긴다.
 */
@Composable
internal fun SetGoodsPortraitBody(
    components: List<GoodsEntity>,
    selected: GoodsEntity?,
    highlightChara: String?,
    highlightCategory: String?,
    onSelect: (GoodsEntity) -> Unit,
    onChangeStatus: (GoodsEntity, GoodsStatus) -> Unit,
    onImageClick: (Any) -> Unit,
    onOpenDetail: ((GoodsEntity) -> Unit)?,
    onEditPurchase: ((GoodsEntity) -> Unit)?,
    onQuantityChange: ((GoodsEntity, Int) -> Unit)?,
    bulkOpen: Boolean,
    onBulkOpenChange: (Boolean) -> Unit,
    onBulkChange: (GoodsStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    var wheelOpen by remember(selected?.goodsUid) { mutableStateOf(false) }
    var bodyAt by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var wheelAt by remember { mutableStateOf<LayoutCoordinates?>(null) }
    BackHandler(enabled = wheelOpen) { wheelOpen = false }

    Column(
        modifier = modifier
            .onGloballyPositioned { bodyAt = it }
            // 휠이 펼쳐져 있으면 바깥을 누를 때 바꾸지 않고 접기만 한다.
            .pointerInput(wheelOpen) {
                if (!wheelOpen) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val body = bodyAt?.takeIf { it.isAttached }
                    val wheel = wheelAt?.takeIf { it.isAttached }
                    if (body != null && wheel != null) {
                        val rest = body.localBoundingBoxOf(wheel, clipBounds = false)
                        val extra = 30.dp.toPx()
                        val inside = down.position.x in rest.left..rest.right &&
                            down.position.y in (rest.top - extra)..(rest.bottom + extra)
                        if (!inside) {
                            down.consume()
                            wheelOpen = false
                        }
                    }
                }
            }
    ) {
        ComponentIconRow(components, selected?.goodsUid, highlightChara, highlightCategory, onSelect)
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            // 펼친 휠이 아래 일괄 변경 줄 위에 그려지게 한다
            modifier = Modifier.fillMaxWidth().weight(1f).zIndex(1f),
            contentAlignment = Alignment.Center
        ) {
            if (selected == null) SelectHint()
            else key(selected.goodsUid) {
                PortraitComponentDetail(
                    comp = selected,
                    wheelOpen = wheelOpen,
                    onWheelOpenChange = { wheelOpen = it },
                    onWheelPlaced = { wheelAt = it },
                    onChangeStatus = { onChangeStatus(selected, it) },
                    onImageClick = onImageClick,
                    onOpenDetail = onOpenDetail?.let { open -> { open(selected) } },
                    onEditPurchase = onEditPurchase?.let { edit -> { edit(selected) } },
                    onQuantityChange = onQuantityChange?.let { change -> { q -> change(selected, q) } }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // 누르면 줄이 상태 단추로 바뀐다. 높이가 같아 위쪽 내용이 움직이지 않는다.
        Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
            if (bulkOpen) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tr(R.string.common_all),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) { BulkStatusButtons(components = components, onSelect = onBulkChange) }
                    IconButton(onClick = { onBulkOpenChange(false) }) {
                        Icon(Icons.Default.Close, contentDescription = tr(R.string.common_close), modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                TextButton(onClick = { onBulkOpenChange(true) }, shape = ButtonShape, modifier = Modifier.fillMaxWidth()) {
                    ButtonLabel(tr(R.string.set_bulk_change), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 구성품 사진을 캐릭터 아이콘처럼 동그랗게 한 줄로 늘어놓는다. 오른쪽 아래 점은 보유 상태 색. */
@Composable
private fun ComponentIconRow(
    components: List<GoodsEntity>,
    selectedId: Int?,
    highlightChara: String?,
    highlightCategory: String?,
    onSelect: (GoodsEntity) -> Unit
) {
    val state = rememberLazyListState()
    LaunchedEffect(selectedId) {
        val index = components.indexOfFirst { it.goodsUid == selectedId }
        if (index < 0) return@LaunchedEffect
        val info = state.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index }
        if (item == null || item.offset < 0 || item.offset + item.size > info.viewportEndOffset) state.animateScrollToItem(index)
    }
    LazyRow(state = state, modifier = Modifier.fillMaxWidth().horizontalEdgeFade(state), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(components, key = { it.goodsUid }) { component ->
            val selected = component.goodsUid == selectedId
            val highlighted = (highlightChara != null || highlightCategory != null) &&
                (highlightChara == null || hasChara(component.chara, highlightChara)) &&
                (highlightCategory == null || component.category == highlightCategory)
            val status = component.displayStatus()
            val label = (charaNames(component.chara).map { charaLabel(it) } + component.categoryLabel() + statusLabel(component.status))
                .joinToString(" ")
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .selectable(
                        selected = selected,
                        interactionSource = null,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(component) }
                    )
                    .semantics { contentDescription = label }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(model = goodsImageModel(component.imgPath)),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .alpha(if (component.status == GoodsStatus.NOT_GOTTEN) 0.45f else 1f)
                    )
                }
                val ring = when {
                    selected -> MaterialTheme.colorScheme.primary
                    highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    else -> Color.Transparent
                }
                Box(modifier = Modifier.matchParentSize().border(3.dp, ring, CircleShape))
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                        .padding(2.dp)
                        .background(status.color(), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun PortraitComponentDetail(
    comp: GoodsEntity,
    wheelOpen: Boolean,
    onWheelOpenChange: (Boolean) -> Unit,
    onWheelPlaced: (LayoutCoordinates) -> Unit,
    onChangeStatus: (GoodsStatus) -> Unit,
    onImageClick: (Any) -> Unit,
    onOpenDetail: (() -> Unit)?,
    onEditPurchase: (() -> Unit)?,
    onQuantityChange: ((Int) -> Unit)?
) {
    // 누르자마자 바뀌어 보이게 먼저 반영하고, DB 값이 돌아오면 그 값으로 맞춘다.
    var shownStatus by remember(comp.status) { mutableStateOf(comp.status) }
    var shownQuantity by remember(comp.quantity) { mutableIntStateOf(comp.quantity) }
    var shownWish by remember(comp.goodsIsWish) { mutableStateOf(comp.goodsIsWish) }
    var shownExcluded by remember(comp.goodsIsExcluded) { mutableStateOf(comp.goodsIsExcluded) }

    val icons = LocalCharaIcons.current ?: WuwaCharaIcons.map
    val translate = LocalTranslateChara.current
    val names = remember(comp.chara, icons, translate) {
        sortCharasForCard(charaNames(comp.chara), icons) { if (translate) DataTr.chara(it) else it }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ComponentPhoto(
            model = goodsImageModel(comp.imgPath),
            onClick = onImageClick,
            onOpenDetail = onOpenDetail,
            modifier = Modifier.fillMaxWidth().weight(1f),
            innerPadding = 4
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (names.isNotEmpty()) {
                RepresentativeChara(names, icons)
                Spacer(modifier = Modifier.width(10.dp))
            }
            // 카테고리 아래에 가격 · 메모. 메모가 길면 아랫줄을 옆으로 밀어 본다.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = comp.categoryLabel(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val infoScroll = rememberScrollState()
                // 둘 다 없어도 줄은 남겨 구성품을 바꿀 때 사진 크기가 흔들리지 않게 한다
                Text(
                    text = listOf(comp.priceLabel(), if (comp.memo.isNotEmpty()) comp.memoLabel().replace('\n', ' ') else "")
                        .filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.horizontalEdgeFade(infoScroll).horizontalScroll(infoScroll)
                )
            }
            // 위시와 수집제외는 함께 켜지지 않는다. 수집제외는 미보유일 때만 누를 수 있다.
            WishHeart(
                on = shownWish,
                onToggle = { shownWish = !shownWish; if (shownWish) shownExcluded = false; toggleGoodsWish(comp) },
                enabled = shownStatus != GoodsStatus.GOTTEN
            )
            Spacer(modifier = Modifier.width(8.dp))
            ExcludeToggle(
                on = shownExcluded,
                enabled = shownStatus == GoodsStatus.NOT_GOTTEN,
                onToggle = { shownExcluded = !shownExcluded; if (shownExcluded) shownWish = false; toggleGoodsExcluded(comp) }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                StatusWheel(
                    status = shownStatus,
                    open = wheelOpen,
                    onOpenChange = onWheelOpenChange,
                    onSelect = { target ->
                        // 구매예정은 구매 정보를 받은 뒤에 바뀐다
                        if (target != GoodsStatus.PENDING) shownStatus = target
                        onChangeStatus(target)
                    },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 132.dp)
                        .onGloballyPositioned(onWheelPlaced)
                )
                if (onEditPurchase != null) {
                    Box(modifier = Modifier.size(40.dp)) {
                        if (shownStatus == GoodsStatus.PENDING) {
                            // 수령예정일이 지났거나 배송이 오래 걸리면 빨갛게
                            val late = isReceiveOverdue(comp.receiveDate) || PendingGoodsNotifier.isShippingOverdue(comp.shippingDate)
                            IconButton(onClick = onEditPurchase, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = tr(R.string.detail_edit_purchase),
                                    tint = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (onQuantityChange != null) {
                val owned = shownStatus != GoodsStatus.NOT_GOTTEN
                QuantityControl(
                    quantity = shownQuantity,
                    onChange = { shownQuantity = it; onQuantityChange(it) },
                    enabled = owned,
                    buttonSize = 40.dp,
                    modifier = Modifier.alpha(if (owned) 1f else 0.4f)
                )
            }
        }
    }
}

/**
 * 대표 캐릭터 한 명(선호 캐릭터가 있으면 그 캐릭터, 없으면 이름순 첫 번째).
 * 여러 명이면 오른쪽 위에 + 를 달고, 누르면 아이콘 위에 전체를 띄운다. 바깥을 누르거나 뒤로 가면 닫힌다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepresentativeChara(names: List<String>, icons: Map<String, CharaIconInfo>) {
    var open by remember { mutableStateOf(false) }
    val first = icons[names.first()]
    val several = names.size > 1
    val allNames = names.map { charaLabel(it) }.joinToString(", ")
    Box(
        modifier = Modifier
            // 원형으로 자르면 모서리의 + 와 하트가 잘리므로 자르지 않고, 네모난 눌림 표시도 뺀다
            .then(
                if (several) Modifier.clickable(interactionSource = null, indication = null, role = Role.Button) { open = true }
                else Modifier
            )
            .semantics { contentDescription = allNames }
    ) {
        CharaAvatar(first?.image.orEmpty(), (first?.favoriteOrder ?: 0) > 0, 32.dp)
        if (several) {
            // 선호 하트가 오른쪽 아래에 있어 + 는 오른쪽 위에 둔다
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(14.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .padding(1.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(1.dp)
            )
        }
        if (open) {
            val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
            Popup(
                popupPositionProvider = remember(gap) { AbovePosition(gap) },
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = ItemShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = cardBorder(),
                    shadowElevation = 8.dp
                ) {
                    FlowRow(
                        modifier = Modifier
                            .widthIn(max = 280.dp)
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        names.forEach { name ->
                            val icon = icons[name]
                            CharaChip(name, icon?.image.orEmpty(), (icon?.favoriteOrder ?: 0) > 0, count = null, horizontal = false, avatarSize = 44.dp)
                        }
                    }
                }
            }
        }
    }
}

/** 누른 것 바로 위에 왼쪽을 맞춰 띄운다. 위에 자리가 없으면 아래에 띄운다. */
private class AbovePosition(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val above = anchorBounds.top - gap - popupContentSize.height
        return IntOffset(x, if (above >= 0) above else anchorBounds.bottom + gap)
    }
}
