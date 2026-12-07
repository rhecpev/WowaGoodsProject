package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.ui.theme.AppStyles
import java.io.File

/**
 * 굿즈 상세. 화면 아래에서 올라오는 바텀시트로 띄운다.
 * 큰 이미지 → 시리즈(누르면 이동)·캐릭터 → (세트 정보) → (구매 정보) → 가격/카테고리/메모 → 보유 상태 세그먼트 순.
 *
 * [onSavePendingInfo] 를 넘기면 '구매예정'을 고를 때 구입처/구매일/수령예정일 입력 다이얼로그를 먼저 띄우고,
 * 확인하면 상태와 구매 정보를 함께 저장한다. 구매예정인 동안은 구매 정보를 보여주고 고칠 수 있다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoodsDetailDialog(
    imgPath: String,
    series: String,
    chara: String,
    category: String,
    price: String,
    isGotten: Boolean,
    isPending: Boolean = false,
    memo: String = "",
    /** false 면 사용자가 직접 적은 굿즈(비공식·배신): 메모는 그대로, 종류·시리즈는 번역표와 글자가 똑같을 때만 번역 */
    official: Boolean = true,
    setGoods: GoodsItem? = null,
    setComponentTotal: Int = 0,
    setComponentGotten: Int = 0,
    onSetClick: () -> Unit = {},
    onDismiss: () -> Unit,
    onToggleGotten: () -> Unit,
    onSetPending: () -> Unit,
    onDelete: () -> Unit,
    showDelete: Boolean = true,
    /** 넘기면 '이 굿즈 수정' 버튼을 둔다(직접 등록한 굿즈만). 누르면 팝업을 닫고 부른다 */
    onEdit: (() -> Unit)? = null,
    onSeriesClick: (String) -> Unit = {},
    purchaseInfo: PurchaseInfo = PurchaseInfo(),
    onSavePendingInfo: ((PurchaseInfo) -> Unit)? = null,
    /** 구매예정 굿즈의 배송 시작일. 빈 문자열이면 배송 전. */
    shippingDate: String = "",
    /** 넘기면 구매 정보 아래에 배송 시작/취소 버튼을 둔다. */
    onToggleShipping: (() -> Unit)? = null,
    quantity: Int = 1,
    onQuantityChange: ((Int) -> Unit)? = null,
    /** 어떤 굿즈인지(종류·id). 내용이 같은 두 굿즈 사이를 옮겨도 화면 상태를 새로 시작하게 한다. [goodsIdentity] */
    itemKey: Any? = null,
    /**
     * 보기 전용(불러오기 확인 등). 상태 버튼·수량·구매 정보 수정·수정/삭제·시리즈 이동을 숨기고,
     * 상태 자리에 [statusChange](지금 → 불러온 뒤, 한쪽이 null 이면 그쪽에 없음) 또는 지금 상태를 보여 준다.
     */
    readOnly: Boolean = false,
    statusChange: Pair<GoodsStatus?, GoodsStatus?>? = null,
    /** 보기 전용: [statusChange] 의 지금 수량([quantity] 는 불러온 뒤 수량) */
    beforeQuantity: Int = quantity
){

    val encodedPath = encodeGoodsImagePath(imgPath)
    val imageModel: Any? = if (encodedPath.startsWith("http")) {
        encodedPath
    } else if (encodedPath.isNotEmpty()) {
        File(encodedPath)
    } else null

    val status = when {
        isGotten -> GoodsStatus.GOTTEN
        isPending -> GoodsStatus.PENDING
        else -> GoodsStatus.NOT_GOTTEN
    }
    // 태블릿 옆 칸은 상세를 연 채 다른 굿즈를 누르면 같은 자리에서 내용만 바뀐다.
    // 앞 굿즈의 화면 상태(스크롤·먼저 반영한 상태 등)가 남지 않게 굿즈가 바뀌면 새로 시작한다.
    val identity = listOf(itemKey, imgPath, series, chara, category, price, memo)
    // 누르자마자 선택이 옮겨간 것처럼 보이게 먼저 반영하고, DB 값이 돌아오면 그 값으로 맞춘다.
    var shownStatus by remember(status, identity) { mutableStateOf(status) }
    var showDeleteConfirm by remember(identity) { mutableStateOf(false) }
    var showFullImage by remember(identity) { mutableStateOf(false) }
    var showPurchaseDialog by remember(identity) { mutableStateOf(false) }
    // 누르자마자 숫자가 바뀌어 보이게 먼저 반영하고, DB 값이 돌아오면 그 값으로 맞춘다.
    var shownQuantity by remember(quantity, identity) { mutableIntStateOf(quantity) }
    val onChangeQuantity: ((Int) -> Unit)? = onQuantityChange?.let { save ->
        { q -> shownQuantity = q; save(q) }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = androidx.compose.ui.platform.LocalContext.current

    val onSelectStatus: (GoodsStatus) -> Unit = { target ->
        if (target == GoodsStatus.PENDING && onSavePendingInfo != null) {
            // 구매 정보를 받은 뒤에 상태를 바꾼다. 취소하면 그대로 둔다.
            showPurchaseDialog = true
        } else {
            shownStatus = target
            applyStatusChange(status, target, onToggleGotten, onSetPending)
        }
    }
    val shownPurchaseInfo =
        if (shownStatus == GoodsStatus.PENDING && onSavePendingInfo != null) purchaseInfo else null

    if (showPurchaseDialog && onSavePendingInfo != null) {
        val editing = status == GoodsStatus.PENDING
        PurchaseInfoDialog(
            initial = purchaseInfo,
            title = if (editing) tr(R.string.detail_edit_purchase) else tr(R.string.detail_mark_pending),
            confirmText = if (editing) tr(R.string.common_save) else tr(R.string.detail_to_pending),
            prefillToday = !editing,
            onDismiss = { showPurchaseDialog = false },
            onConfirm = { edit ->
                showPurchaseDialog = false
                shownStatus = GoodsStatus.PENDING
                onSavePendingInfo(edit.applyTo(purchaseInfo))
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            // 앱 전체 기준: 팝업도 둥근 모서리 없이 각지게.
            shape = RectangleShape,
            onDismissRequest = { showDeleteConfirm = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(tr(R.string.detail_delete_title)) },
            text = { Text(tr(R.string.detail_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false; onDelete() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(tr(R.string.common_cancel)) }
            }
        )
    }

    if (showFullImage && imageModel != null) {
        FullScreenImageViewer(
            model = imageModel,
            onDismiss = { showFullImage = false }
        )
    }

    // 태블릿 옆 칸은 목록과 다른 자리에서 그려지므로, 연 화면의 캐릭터 정보(배신 장르 등)를 들고 들어간다.
    val charaIcons = LocalCharaIcons.current
    val translateChara = LocalTranslateChara.current
    // 세로: 아래에서 올라오는 시트, 가로: 오른쪽 절반 패널(사진 위 · 정보 아래)
    AdaptiveSheet(
        onDismiss = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        panelCloseButton = true
    ) {
      androidx.compose.runtime.CompositionLocalProvider(LocalCharaIcons provides charaIcons, LocalTranslateChara provides translateChara) {
        val keepSheet = remember { KeepSheetWhileScrollingConnection() }
        val heroHeight = minOf(260f, LocalConfiguration.current.screenHeightDp * 0.4f).dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 이미지는 제자리에 두고 아래 정보 쪽만 스크롤한다(가로 화면은 오른쪽 절반 패널).
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            HeroImage(
                model = imageModel,
                status = if (readOnly) statusChange?.let { it.second ?: it.first } ?: shownStatus else shownStatus,
                onClick = { showFullImage = true },
                modifier = Modifier
                    .fillMaxWidth()
                    // 패널(가로)처럼 낮은 화면에서는 사진을 줄여 정보가 보이게
                    .height(heroHeight)
            )
            Spacer(modifier = Modifier.height(20.dp))
            DetailBody(
                official = official,
                series = series,
                chara = chara,
                category = category,
                price = price,
                memo = memo,
                status = shownStatus,
                onSelectStatus = onSelectStatus,
                purchaseInfo = shownPurchaseInfo,
                onEditPurchase = { showPurchaseDialog = true },
                shippingDate = shippingDate,
                onToggleShipping = onToggleShipping,
                quantity = shownQuantity,
                onQuantityChange = onChangeQuantity,
                setGoods = setGoods,
                setComponentTotal = setComponentTotal,
                setComponentGotten = setComponentGotten,
                onSetClick = onSetClick,
                showDelete = showDelete && !readOnly,
                onDeleteClick = { showDeleteConfirm = true },
                onEditClick = if (readOnly) null else onEdit?.let { e -> { onDismiss(); e() } },
                // 공식 굿즈만: 그 굿즈 정보를 채운 제보 폼을 연다(직접 적은 굿즈는 사용자가 고치면 된다).
                onReportClick = if (readOnly || !official) null else {
                    { ReportForm.openForGoods(context, series, chara, category, price, imgPath) }
                },
                onSeriesClick = onSeriesClick,
                readOnly = readOnly,
                statusChange = statusChange,
                beforeQuantity = beforeQuantity,
                // 정보가 화면에 다 들어가면 그 높이만큼만 차지하고, 넘칠 때만 남은 높이 안에서 스크롤한다.
                modifier = Modifier
                    .weight(1f, fill = false)
                    .nestedScroll(keepSheet)
                    // 끝에서 더 끌 때 내용이 늘어나는 효과(오버스크롤)를 끈다. 시트 안에서는 시트와 같이 출렁여 움찔거려 보인다.
                    .verticalScroll(androidx.compose.runtime.key(identity) { rememberScrollState() }, overscrollEffect = null)
            )
        }
      }
    }
}

/**
 * 보기 전용 상태: "보유 상태" 제목 아래 지금 → 불러온 뒤 배지(바뀌지 않으면 지금 상태 하나)와 한 줄 설명.
 * 상태 버튼 자리에 같은 구역 모양(제목 + 선)으로 둔다.
 */
@Composable
private fun ReadOnlyStatus(status: GoodsStatus, change: Pair<GoodsStatus?, GoodsStatus?>?, quantity: Int, beforeQuantity: Int) {
    fun label(s: GoodsStatus) = when (s) {
        GoodsStatus.GOTTEN -> tr(R.string.common_status_gotten)
        GoodsStatus.PENDING -> tr(R.string.common_status_pending)
        GoodsStatus.NOT_GOTTEN -> tr(R.string.common_status_none)
    }
    SectionTitle(tr(R.string.detail_status_title))
    LinedSection {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (change != null) StatusChangeBadges(change.first?.asGottenStatus(), change.second?.asGottenStatus(), quantity, beforeQuantity)
            else GottenStatusBadge(status = status.asGottenStatus(), quantity = quantity)
        }
    }
    change?.let { (b, a) ->
        Text(
            when {
                b == null -> tr(R.string.detail_change_added)
                a == null -> tr(R.string.detail_change_removed)
                b == a -> tr(R.string.detail_change_quantity, beforeQuantity, quantity)
                else -> tr(if (a == GoodsStatus.PENDING) R.string.detail_change_status_euro else R.string.detail_change_status_ro, label(b), label(a))
            },
            style = AppStyles.textCardSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/**
 * 내용을 스크롤하던 손짓이 맨 위에 닿았을 때 남은 움직임이 바텀시트로 넘어가 시트가 닫히는 것을 막는다.
 * 내용이 조금이라도 스크롤된 손짓은 맨 위에서 멈추고, 처음부터 맨 위에서 아래로 끄는 손짓만 시트를 내린다.
 */
internal class KeepSheetWhileScrollingConnection : NestedScrollConnection {
    /** 이번 손짓(끌기 + 이어지는 플링)에서 내용이 스크롤됐는지 */
    private var contentScrolled = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y != 0f) contentScrolled = true
        // 위로 끄는 남은 움직임(available.y < 0)은 시트에 넘기지 않는다. 시트는 이미 끝까지 올라와 있어
        // 더 올라갈 데가 없는데, 넘기면 시트가 제자리에서 움찔거린다.
        return if (contentScrolled || available.y < 0f) available else Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val scrolled = contentScrolled
        contentScrolled = false
        // 위로 튕긴 남은 속도도 시트에 넘기지 않는다. 넘기면 끝까지 올라온 시트가 그 속도로 위로 튀었다가
        // 돌아오며 움찔거린다(시트 정착 애니메이션이 스프링이라 속도만큼 넘쳐 나간다).
        return if (scrolled || available.y < 0f) available else Velocity.Zero
    }
}

@Composable
private fun HeroImage(
    model: Any?,
    status: GoodsStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = model != null, onClick = onClick)
    ) {
        Image(
            painter = rememberAsyncImagePainter(model = rememberDetailImageRequest(model)),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentScale = ContentScale.Fit
        )
        GottenStatusBadge(
            status = status.asGottenStatus(),
            filled = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        )
    }
}

@Composable
private fun DetailBody(
    series: String,
    chara: String,
    category: String,
    price: String,
    memo: String,
    official: Boolean,
    status: GoodsStatus,
    onSelectStatus: (GoodsStatus) -> Unit,
    purchaseInfo: PurchaseInfo?,
    onEditPurchase: () -> Unit,
    shippingDate: String,
    onToggleShipping: (() -> Unit)?,
    quantity: Int,
    onQuantityChange: ((Int) -> Unit)?,
    setGoods: GoodsItem?,
    setComponentTotal: Int,
    setComponentGotten: Int,
    onSetClick: () -> Unit,
    showDelete: Boolean,
    onDeleteClick: () -> Unit,
    onEditClick: (() -> Unit)?,
    onSeriesClick: (String) -> Unit,
    onReportClick: (() -> Unit)? = null,
    readOnly: Boolean = false,
    statusChange: Pair<GoodsStatus?, GoodsStatus?>? = null,
    beforeQuantity: Int = quantity,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        // 시리즈명은 링크처럼 보여주고 누르면 해당 시리즈 화면으로 이동한다(보기 전용은 이동하지 않는다).
        Row(
            modifier = Modifier
                .then(if (readOnly) Modifier else Modifier.clickable { onSeriesClick(series) })
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = DataTr.series(series, official),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!readOnly) Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = tr(R.string.detail_go_series),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        // 카테고리를 굿즈 이름처럼 크게. 구매예정이면 오른쪽에 배송 시작/배송 중 네모 단추(목록 단추와 같은 동작)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = DataTr.category(category, official).ifEmpty { "-" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (purchaseInfo != null && onToggleShipping != null) {
                Spacer(modifier = Modifier.width(12.dp))
                ShippingToggleBox(shippingDate = shippingDate, onToggle = onToggleShipping)
            }
        }

        // 굿즈 정보: 캐릭터 · 가격 · 메모(줄마다 밑줄)
        Spacer(modifier = Modifier.height(SECTION_GAP))
        // '굿즈 정보' 제목 오른쪽 끝에 '정보가 틀려요'(공식 굿즈만)를 작은 회색 글자로 붙인다.
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(tr(R.string.detail_goods_info), modifier = Modifier.weight(1f))
            if (onReportClick != null) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .clickable(onClick = onReportClick)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Feedback,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        tr(R.string.detail_report_wrong),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        LinedSection {
            // 캐릭터: 이름표 아래에 시리즈 카드처럼 사진 + 이름 칸(선호 우선순위 → 이름순, 선호는 테두리·하트)
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CardFieldIcon(CardField.CHARA, 18.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr(R.string.common_character),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GoodsCharaChips(chara, modifier = Modifier.padding(top = 8.dp), horizontal = false)
            }
            LineDivider()
            InfoLine(label = tr(R.string.common_price), value = DataTr.price(price, official).ifEmpty { "-" }, field = CardField.PRICE)
            if (memo.isNotEmpty()) {
                LineDivider()
                InfoLine(label = tr(R.string.common_memo), value = DataTr.memo(memo, official), field = CardField.MEMO)
            }
            if (readOnly && quantity > 1 && (statusChange?.second ?: status) != GoodsStatus.NOT_GOTTEN) {
                LineDivider()
                InfoLine(label = tr(R.string.detail_quantity), value = tr(R.string.common_count, quantity), field = CardField.QUANTITY)
            }
        }

        // 구매예정이면 굿즈 정보 바로 아래에 구매 정보
        if (purchaseInfo != null) {
            Spacer(modifier = Modifier.height(SECTION_GAP))
            PurchaseInfoSummary(
                info = purchaseInfo,
                onEdit = onEditPurchase,
                shippingDate = shippingDate,
                showShipping = onToggleShipping != null
            )
        }

        // 세트 구성품이면 어느 세트인지
        if (setGoods != null) {
            Spacer(modifier = Modifier.height(SECTION_GAP))
            SetGoodsSummary(
                setGoods = setGoods,
                componentTotal = setComponentTotal,
                componentGotten = setComponentGotten,
                onClick = onSetClick
            )
        }

        Spacer(modifier = Modifier.height(SECTION_GAP))
        if (readOnly) ReadOnlyStatus(status, statusChange, quantity, beforeQuantity)
        else StatusSegmentedButtons(current = status, onSelect = onSelectStatus)

        // 수량은 가지고 있거나 살 예정인 굿즈에만 의미가 있다.
        if (!readOnly && onQuantityChange != null && status != GoodsStatus.NOT_GOTTEN) {
            Spacer(modifier = Modifier.height(12.dp))
            QuantityStepper(quantity = quantity, onChange = onQuantityChange)
        }

        // 수정 · 삭제(직접 등록한 굿즈만)
        if (showDelete || onEditClick != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onEditClick != null) {
                    TextButton(onClick = onEditClick) {
                        Icon(imageVector = Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr(R.string.detail_edit_this))
                    }
                }
                if (showDelete) {
                    TextButton(
                        onClick = onDeleteClick,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr(R.string.detail_delete_this))
                    }
                }
            }
        }
    }
}

private const val MAX_QUANTITY = 99

/** 수량 − / + 버튼. 가운데 숫자를 누르면 직접 입력한다. 굿즈 상세와 2차창작 등록 화면이 함께 쓴다. */
@Composable
fun QuantityStepper(quantity: Int, onChange: (Int) -> Unit) {
    var showInput by remember { mutableStateOf(false) }
    if (showInput) {
        QuantityInputDialog(
            initial = quantity,
            onDismiss = { showInput = false },
            onConfirm = { showInput = false; if (it != quantity) onChange(it) }
        )
    }
    LinedSection {
        Row(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr(R.string.detail_quantity),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onChange(quantity - 1) }, enabled = quantity > 1) {
                Icon(Icons.Default.Remove, contentDescription = tr(R.string.detail_quantity_minus))
            }
            Text(
                text = tr(R.string.common_count, quantity),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .clickable { showInput = true }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            )
            IconButton(onClick = { onChange(quantity + 1) }, enabled = quantity < MAX_QUANTITY) {
                Icon(Icons.Default.Add, contentDescription = tr(R.string.detail_quantity_plus))
            }
        }
    }
}

/** 수량 직접 입력. 숫자만 받고 1~[MAX_QUANTITY] 범위일 때만 확인할 수 있다. */
@Composable
private fun QuantityInputDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember {
        mutableStateOf(TextFieldValue("$initial", selection = TextRange(0, "$initial".length)))
    }
    val value = text.text.toIntOrNull()
    val valid = value != null && value in 1..MAX_QUANTITY
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        // 앱 전체 기준: 팝업도 둥근 모서리 없이 각지게.
        shape = RectangleShape,
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.detail_quantity_input)) },
        text = {
            com.example.wowagoodsproject.component.UnderlineTextField(
                value = text,
                onValueChange = { new ->
                    if (new.text.length <= 2 && new.text.all { it.isDigit() }) text = new
                },
                label = { Text(tr(R.string.detail_quantity)) },
                suffix = { Text(tr(R.string.detail_quantity_suffix)) },
                supportingText = { Text(tr(R.string.detail_quantity_range, MAX_QUANTITY)) },
                isError = text.text.isNotEmpty() && !valid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(value!!) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value!!) }, enabled = valid) { Text(tr(R.string.common_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr(R.string.common_cancel)) }
        }
    )
}

/**
 * 구매예정 굿즈의 구입처/구매일/수령예정일. 오른쪽 위 버튼으로 고친다.
 * [showShipping] 이면 배송 상태 줄도 보여 준다(배송 시작 단추는 카테고리 오른쪽 [ShippingToggleBox]).
 */
@Composable
private fun PurchaseInfoSummary(
    info: PurchaseInfo,
    onEdit: () -> Unit,
    shippingDate: String = "",
    /** 배송 줄(배송 전 / 배송 중 (날짜~))을 보일지. 배송 시작 단추는 카테고리 오른쪽에 있다. */
    showShipping: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(tr(R.string.detail_purchase_info), modifier = Modifier.weight(1f))
            TextButton(onClick = onEdit, shape = RectangleShape) {
                Text(tr(R.string.common_edit))
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
        LinedSection {
            InfoLine(label = tr(R.string.detail_store), value = info.purchaseStore.ifEmpty { tr(R.string.detail_undecided) }, field = CardField.STORE)
            LineDivider()
            InfoLine(label = tr(R.string.detail_purchase_date), value = info.purchaseDate.ifEmpty { tr(R.string.detail_undecided) }, field = CardField.PURCHASE_DATE)
            LineDivider()
            // 수령예정일이 지났거나 배송이 오래 걸리면 목록처럼 빨갛게
            InfoLine(label = tr(R.string.detail_receive_date), value = info.receiveDate.ifEmpty { tr(R.string.detail_undecided) }, field = CardField.RECEIVE_DATE, warning = isReceiveOverdue(info.receiveDate))
            if (showShipping) {
                LineDivider()
                InfoLine(
                    label = tr(R.string.detail_shipping),
                    value = if (shippingDate.isEmpty()) tr(R.string.detail_before_shipping) else tr(R.string.detail_shipping_since, shippingDate),
                    field = CardField.SHIPPING,
                    warning = com.example.wowagoodsproject.PendingGoodsNotifier.isShippingOverdue(shippingDate)
                )
            }
        }
    }
}

/**
 * 카테고리 오른쪽 네모 단추. 누르면 오늘 배송 시작(→ '배송 중'), 다시 누르면 되돌린다(구매예정 목록 단추와 같은 동작·문구).
 * 배송이 오래 걸리면 빨갛게.
 */
@Composable
private fun ShippingToggleBox(shippingDate: String, onToggle: () -> Unit) {
    val shipping = shippingDate.isNotEmpty()
    val color = when {
        shipping && com.example.wowagoodsproject.PendingGoodsNotifier.isShippingOverdue(shippingDate) -> MaterialTheme.colorScheme.error
        shipping -> com.example.wowagoodsproject.ui.theme.AppStyles.colorPending
        else -> MaterialTheme.colorScheme.primary
    }
    OutlinedButton(
        onClick = onToggle,
        shape = RectangleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (shipping) color.copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color.Transparent,
            contentColor = color
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            tr(if (shipping) R.string.pending_filter_shipping else R.string.pending_start_shipping),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

/** 상세 구역 사이 간격 */
private val SECTION_GAP = 24.dp

/** 구역 제목. 마이페이지 묶음 제목처럼 강조색 굵은 글씨. */
@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(bottom = 6.dp)
    )
}

/** 박스 대신 위아래 얇은 선으로 감싼 정보 구역. 안의 줄 사이는 [LineDivider] 로 나눈다. */
@Composable
private fun LinedSection(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LineDivider()
        content()
        LineDivider()
    }
}

@Composable
private fun LineDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun InfoLine(label: String, value: String, field: CardField? = null, warning: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (field != null) {
            CardFieldIcon(field, 18.dp)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

/** 이 굿즈가 속한 세트 굿즈 요약. 누르면 같은 세트의 굿즈 목록 팝업이 열린다. */
@Composable
private fun SetGoodsSummary(
    setGoods: GoodsItem,
    componentTotal: Int,
    componentGotten: Int,
    onClick: () -> Unit
) {
    val encodedPath = encodeGoodsImagePath(setGoods.imgPath)
    val setName = DataTr.memo(setGoods.memo).ifEmpty { tr(R.string.common_set) }

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(tr(R.string.detail_set_goods))
        LinedSection {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick() }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = setName,
                        style = AppStyles.textCardSubtitle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (setGoods.price.isNotEmpty()) CardFieldRow(CardField.PRICE, 13.dp) {
                        Text(
                            text = DataTr.price(setGoods.price),
                            style = AppStyles.textCardSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CardFieldRow(CardField.ITEMS, 13.dp) { Text(
                        text = tr(R.string.detail_set_summary, componentTotal, componentGotten),
                        style = AppStyles.textCardSmall,
                        color = when {
                            componentTotal > 0 && componentGotten == componentTotal -> AppStyles.colorGotten
                            componentGotten > 0 -> AppStyles.colorPartialGotten
                            else -> AppStyles.colorNotGotten
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    ) }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = tr(R.string.detail_set_view),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onValueClick: (() -> Unit)? = null,
    /** 이름표 앞 아이콘(굿즈 칸과 같은 그림) */
    field: CardField? = null,
    /** 줄 아래 얇은 밑줄(굿즈 상세의 정보 줄처럼) */
    underline: Boolean = false
) {
  Column {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppStyles.paddingSmall),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 아이콘과 이름표는 한 덩어리로 왼쪽에(값은 오른쪽 끝)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (field != null) {
                CardFieldIcon(field, 16.dp)
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = AppStyles.textCardSubtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = AppStyles.textCardSubtitle.copy(
                textDecoration = if (onValueClick != null) TextDecoration.Underline else TextDecoration.None
            ),
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier
                .padding(start = AppStyles.paddingLarge)
                .then(
                    if (onValueClick != null) Modifier.clickable { onValueClick() }
                    else Modifier
                )
        )
    }
    if (underline) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
  }
}

/**
 * 상세 큰 사진 요청. 인터넷 사진이면 목록에서 이미 받은 작은 사진(메모리)을 먼저 보여 주고, 큰 사진이 오면 바꿔 끼운다.
 * 목록 카드는 같은 주소로 작게 읽어 두므로([rememberGoodsCardPainter]) 그 메모리 열쇠를 자리 사진으로 쓴다.
 */
@Composable
private fun rememberDetailImageRequest(model: Any?): Any? {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(model) {
        val url = model as? String
        if (url == null || !url.startsWith("http")) model
        else coil.request.ImageRequest.Builder(context)
            .data(url)
            // 원본을 받는 동안 카드에 떠 있던 사진(목록은 썸네일로 받는다)을 먼저 보여 준다
            .placeholderMemoryCacheKey(goodsPlaceholderKey(context, url))
            .build()
    }
}

/** 수령예정일("yyyy-MM-dd")이 오늘보다 앞이면 true(문자열 비교가 곧 날짜 비교) */
fun isReceiveOverdue(receiveDate: String): Boolean =
    receiveDate.isNotEmpty() && receiveDate < java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.KOREA).format(java.util.Date())
