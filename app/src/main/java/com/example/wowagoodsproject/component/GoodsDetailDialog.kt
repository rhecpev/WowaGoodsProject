package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.GoodsTr
import com.example.wowagoodsproject.i18n.memoLabel
import com.example.wowagoodsproject.i18n.priceLabel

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
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
    /** 지금 상태. 넘기면 [isGotten]·[isPending] 대신 이것을 본다(수집제외까지 보여 주려면 넘긴다). */
    goodsStatus: GoodsStatus? = null,
    /** 위시 표시가 켜져 있는지([GoodsItem.isWish]) */
    isWish: Boolean = false,
    /** 넘기면 종류(카테고리) 이름 옆에 위시 하트를 둔다. 보통 { toggleGoodsWish(굿즈) } */
    onToggleWish: (() -> Unit)? = null,
    /** 수집제외 표시가 켜져 있는지([GoodsItem.isExcluded]) */
    isExcluded: Boolean = false,
    /** 넘기면 위시 하트 옆에 수집제외 버튼(미보유일 때만 누를 수 있다). 보통 { toggleGoodsExcluded(굿즈) } */
    onToggleExcluded: (() -> Unit)? = null,
    /**
     * 넘기면 상태 줄이 이 콜백으로 상태를 바로 적는다.
     * 없으면 옛 토글 콜백([onToggleGotten]·[onSetPending])만 쓰고 미보유 / 구매예정 / 보유 세 칸만 둔다.
     */
    onSetStatus: ((GoodsStatus) -> Unit)? = null,
    /** 보유 굿즈의 '추가 구매'(3.6). 넘기면 보유일 때 수량 아래에 추가 구매 구역을 둔다. [com.example.wowagoodsproject.db.extraPurchaseOf] */
    extraPurchase: ExtraPurchase? = null,
    memo: String = "",
    /** false 면 사용자가 직접 적은 굿즈(비공식·배신): 메모는 그대로, 종류·시리즈는 번역표와 글자가 똑같을 때만 번역 */
    official: Boolean = true,
    /** 고른 언어로 미리 넣어 둔 종류·메모·가격(공식 굿즈, [GoodsItem.categoryTr]). 비어 있으면 이름 번역표로 보여 준다 */
    categoryTr: String = "",
    memoTr: String = "",
    priceTr: String = "",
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
    beforeQuantity: Int = quantity,
    /**
     * 순서 바꾸기 모드(마이페이지 '굿즈 상세 순서'): 이 굿즈의 상세를 그대로 띄우고 위에 저장·취소 줄을 둔다.
     * 묶음(굿즈 정보 · 세트 굿즈 · 구매 정보)을 끌어서 바꾸고, 저장·취소하면 닫는다.
     */
    reorderSections: Boolean = false,
    /** 순서를 저장한 뒤. 비우면 [onDismiss] */
    onReorderSaved: (() -> Unit)? = null
){

    val encodedPath = encodeGoodsImagePath(imgPath)
    val imageModel: Any? = if (encodedPath.startsWith("http")) {
        encodedPath
    } else if (encodedPath.isNotEmpty()) {
        File(encodedPath)
    } else null

    val status = goodsStatus ?: when {
        isGotten -> GoodsStatus.GOTTEN
        isPending -> GoodsStatus.PENDING
        else -> GoodsStatus.NOT_GOTTEN
    }
    // 태블릿 옆 칸은 상세를 연 채 다른 굿즈를 누르면 같은 자리에서 내용만 바뀐다.
    // 앞 굿즈의 화면 상태(스크롤·먼저 반영한 상태 등)가 남지 않게 굿즈가 바뀌면 새로 시작한다.
    val identity = listOf(itemKey, imgPath, series, chara, category, price, memo)
    // 누르자마자 선택이 옮겨간 것처럼 보이게 먼저 반영하고, DB 값이 돌아오면 그 값으로 맞춘다.
    var shownStatus by remember(status, identity) { mutableStateOf(status) }
    var shownWish by remember(isWish, identity) { mutableStateOf(isWish) }
    var shownExcluded by remember(isExcluded, identity) { mutableStateOf(isExcluded) }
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
    // 순서 바꾸기 모드: 저장 전까지의 순서와 끄는 중인지(끄는 동안은 정보 쪽 스크롤을 멈춘다)
    var editOrder by remember { mutableStateOf(DetailSectionOrder.order.value) }
    var dragging by remember { mutableStateOf(false) }

    val onSelectStatus: (GoodsStatus) -> Unit = { target ->
        if (target == GoodsStatus.PENDING && onSavePendingInfo != null) {
            // 구매 정보를 받은 뒤에 상태를 바꾼다. 취소하면 그대로 둔다.
            showPurchaseDialog = true
        } else {
            shownStatus = target
            applyStatusChange(status, target, onToggleGotten, onSetPending, onSetStatus)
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
        AppAlertDialog(

            onDismissRequest = { showDeleteConfirm = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(tr(R.string.detail_delete_title)) },
            text = { Text(tr(R.string.detail_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false; onDelete() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { ButtonLabel(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { ButtonLabel(tr(R.string.common_cancel)) }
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
    // 순서 바꾸기(마이페이지 '굿즈 상세 순서')는 창이 아니라 한 페이지로 연다: 위 제목 줄, 가운데 상세, 아래 저장·취소 줄.
    val sheetContent: @Composable ColumnScope.() -> Unit = {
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
            // 순서 바꾸기: 상세 전체가 한 화면에 들어오게 축소판(배율을 낮춘 밀도)으로 그려 끌기 쉽게 한다. 저장·취소 줄은 원래 크기.
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            val shownDensity = if (reorderSections) androidx.compose.ui.unit.Density(baseDensity.density * REORDER_SCALE, baseDensity.fontScale) else baseDensity
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides shownDensity) {
            HeroImage(
                model = imageModel,
                status = if (readOnly) statusChange?.let { it.second ?: it.first } ?: shownStatus else shownStatus,
                excluded = !readOnly && shownExcluded,
                onClick = { showFullImage = true },
                modifier = Modifier
                    .fillMaxWidth()
                    // 패널(가로)처럼 낮은 화면에서는 사진을 줄여 정보가 보이게
                    .height(heroHeight).softCard(CardRadius.item)
            )
            Spacer(modifier = Modifier.height(20.dp))
            DetailBody(
                official = official,
                series = series,
                chara = chara,
                category = category,
                price = price,
                memo = memo,
                categoryTr = categoryTr,
                memoTr = memoTr,
                priceTr = priceTr,
                status = shownStatus,
                wish = shownWish,
                // 위시와 수집제외는 함께 켜지지 않는다: 한쪽을 켜면 다른 쪽은 꺼진 것으로 먼저 보인다
                onToggleWish = if (readOnly) null else onToggleWish?.let { t -> { shownWish = !shownWish; if (shownWish) shownExcluded = false; t() } },
                excluded = shownExcluded,
                onToggleExcluded = if (readOnly) null else onToggleExcluded?.let { t -> { shownExcluded = !shownExcluded; if (shownExcluded) shownWish = false; t() } },
                onSelectStatus = onSelectStatus,
                extraPurchase = if (readOnly) null else extraPurchase,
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
                reorder = if (!reorderSections) null else DetailReorder(
                    order = editOrder,
                    onMove = { a, b ->
                        val from = editOrder.indexOf(a)
                        editOrder = DetailSectionOrder.move(editOrder, from, editOrder.indexOf(b) - from)
                    },
                    onDragging = { dragging = it }
                ),
                // 정보가 화면에 다 들어가면 그 높이만큼만 차지하고, 넘칠 때만 남은 높이 안에서 스크롤한다.
                modifier = Modifier
                    .weight(1f, fill = false)
                    .nestedScroll(keepSheet)
                    // 끝에서 더 끌 때 내용이 늘어나는 효과(오버스크롤)를 끈다. 시트 안에서는 시트와 같이 출렁여 움찔거려 보인다.
                    .verticalScroll(androidx.compose.runtime.key(identity) { rememberScrollState() }, enabled = !dragging, overscrollEffect = null)
            )
            }
        }
      }
    }
    if (reorderSections) {
        androidx.activity.compose.BackHandler(onBack = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .pageBackground()
        ) {
            com.example.wowagoodsproject.navigation.TopBar(title = tr(R.string.mypage_detail_order), onBack = if (com.example.wowagoodsproject.LocalInSetup.current) null else onDismiss)
            Column(modifier = Modifier.fillMaxWidth().weight(1f)) { sheetContent() }
            com.example.wowagoodsproject.component.ReorderBar(
                onReset = if (editOrder != DetailSectionOrder.DEFAULT) ({ editOrder = DetailSectionOrder.DEFAULT }) else null,
                onCancel = onDismiss,
                onSave = { DetailSectionOrder.set(context, editOrder); (onReorderSaved ?: onDismiss)() }
            )
        }
    } else AdaptiveSheet(
        onDismiss = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        panelCloseButton = true,
        content = sheetContent
    )
}

/** 굿즈 상세 순서 바꾸기에서 상세를 줄여 그리는 배율 */
private const val REORDER_SCALE = 0.6f

/**
 * 보기 전용 상태: "보유 상태" 제목 아래 지금 → 불러온 뒤 배지(바뀌지 않으면 지금 상태 하나)와 한 줄 설명.
 * 상태 버튼 자리에 같은 구역 모양(제목 + 선)으로 둔다.
 */
@Composable
private fun ReadOnlyStatus(status: GoodsStatus, change: Pair<GoodsStatus?, GoodsStatus?>?, quantity: Int, beforeQuantity: Int) {
    fun label(s: GoodsStatus) = statusLabel(s)
    SectionTitle(tr(R.string.detail_status_title))
    DetailCard {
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
                // 한국어 조사: 받침으로 끝나는 '구매예정'은 '으로'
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
    /** 수집제외면 사진 위 배지를 '수집제외'로 */
    excluded: Boolean = false,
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
                .padding(8.dp)
                // 수집제외는 사진을 흐리게(목록과 같다)
                .alpha(if (excluded) EXCLUDED_ALPHA else 1f),
            contentScale = ContentScale.Fit
        )
        GottenStatusBadge(
            status = if (excluded) GottenStatus.EXCLUDED else status.asGottenStatus(),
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
    categoryTr: String,
    memoTr: String,
    priceTr: String,
    status: GoodsStatus,
    wish: Boolean = false,
    /** 있으면 종류 이름 옆에 위시 하트 */
    onToggleWish: (() -> Unit)? = null,
    excluded: Boolean = false,
    /** 있으면 위시 하트 옆에 수집제외 버튼(미보유일 때만 누를 수 있다) */
    onToggleExcluded: (() -> Unit)? = null,
    onSelectStatus: (GoodsStatus) -> Unit,
    extraPurchase: ExtraPurchase? = null,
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
    reorder: DetailReorder? = null,
    modifier: Modifier = Modifier
) {
    // 수집제외가 켜져 있으면 수집제외 버튼만 남기고 나머지를 흐리게(누르는 것은 그대로)
    val dim = if (excluded && !readOnly) Modifier.alpha(EXCLUDED_ALPHA) else Modifier
    Column(modifier = modifier) {
        // 시리즈명은 링크처럼 보여주고 누르면 해당 시리즈 화면으로 이동한다(보기 전용은 이동하지 않는다).
        Row(
            modifier = dim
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
        // 카테고리를 굿즈 이름처럼 크게. 구매예정이면 오른쪽에 배송 시작/배송 중 단추(목록 단추와 같은 동작)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 위시 하트는 종류 이름 바로 옆(상태와 따로 켜고 끈다). 이름이 길면 이름이 줄고 하트는 남는다
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = GoodsTr.pick(categoryTr) { DataTr.category(category, official) }.ifEmpty { "-" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false).then(dim)
                )
                if (onToggleWish != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(modifier = dim) {
                        WishHeart(on = wish, onToggle = onToggleWish, enabled = status != GoodsStatus.GOTTEN)
                    }
                }
                if (onToggleExcluded != null) {
                    ExcludeToggle(on = excluded, enabled = status == GoodsStatus.NOT_GOTTEN, onToggle = onToggleExcluded)
                }
            }
            if (purchaseInfo != null && onToggleShipping != null) {
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = dim) { ShippingToggleBox(shippingDate = shippingDate, onToggle = onToggleShipping) }
            }
        }

        Column(modifier = dim) {
        // 굿즈 정보 · 세트 굿즈 · 구매 정보: 마이페이지 '굿즈 상세 순서'에서 정한 순서로 그린다(없는 묶음은 건너뛴다).
        val savedOrder by DetailSectionOrder.order.collectAsState()
        // 없는 묶음(구매예정이 아님·세트 구성품이 아님)은 빼고 그린다. 순서 바꾸기 모드면 끌어서 바꾼다.
        val shown = (reorder?.order ?: savedOrder).filter {
            when (it) {
                DetailSectionOrder.Section.GOODS -> true
                DetailSectionOrder.Section.PURCHASE -> purchaseInfo != null
                DetailSectionOrder.Section.SET -> setGoods != null
            }
        }
        ReorderableColumn(
            items = shown,
            key = { it.id },
            editing = reorder != null,
            onMove = { from, to -> reorder?.onMove?.invoke(shown[from], shown[to]) },
            label = { it.label },
            spacing = if (reorder != null) 8.dp else 0.dp,
            onDraggingChange = { reorder?.onDragging?.invoke(it) },
            handleScale = 1f / REORDER_SCALE
        ) { section ->
          Column(modifier = if (reorder != null) Modifier.padding(start = 10.dp, end = 40.dp / REORDER_SCALE, bottom = 10.dp) else Modifier) {
            DetailSectionContent(
                section = section, chara = chara, price = price, priceTr = priceTr, memo = memo, memoTr = memoTr,
                official = official, onReportClick = onReportClick, readOnly = readOnly, quantity = quantity,
                status = status, statusChange = statusChange, purchaseInfo = purchaseInfo, onEditPurchase = onEditPurchase,
                shippingDate = shippingDate, onToggleShipping = onToggleShipping, setGoods = setGoods,
                setComponentTotal = setComponentTotal, setComponentGotten = setComponentGotten, onSetClick = onSetClick
            )
          }
        }

        Spacer(modifier = Modifier.height(SECTION_GAP))
        if (readOnly) ReadOnlyStatus(status, statusChange, quantity, beforeQuantity)
        else {
            StatusSegmentedButtons(current = status, onSelect = onSelectStatus)
        }

        // 수량은 가지고 있거나 살 예정인 굿즈에만 의미가 있다.
        if (!readOnly && onQuantityChange != null && (status == GoodsStatus.GOTTEN || status == GoodsStatus.PENDING)) {
            Spacer(modifier = Modifier.height(12.dp))
            QuantityStepper(quantity = quantity, onChange = onQuantityChange)
        }

        // 추가 구매: 보유 굿즈를 더 사기로 한 것
        if (extraPurchase != null && status == GoodsStatus.GOTTEN) ExtraPurchaseSection(extraPurchase)

        // 수정 · 삭제(직접 등록한 굿즈만)
        if (showDelete || onEditClick != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onEditClick != null) {
                    TextButton(onClick = onEditClick) {
                        Icon(imageVector = Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        ButtonLabel(tr(R.string.detail_edit_this))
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
                        ButtonLabel(tr(R.string.detail_delete_this))
                    }
                }
            }
        }
        }
    }
}

private const val MAX_QUANTITY = MAX_GOODS_QUANTITY

/** 수집제외일 때 흐리게 하는 정도 */
private const val EXCLUDED_ALPHA = 0.4f

/**
 * 보유 굿즈의 '추가 구매'(3.6).
 * 아직 없으면 오른쪽 끝에 작은 '추가 구매' 단추. 누르면 구매 정보를 받아 추가 구매 예정(1개)으로 둔다.
 * 추가 구매 중이면 '추가 구매 예정' 구매 정보(배송 단추 포함)·추가 수량, 그리고 '받았어요'(보유 수량에 더함)·'추가 구매 취소'.
 */
@Composable
private fun ExtraPurchaseSection(extra: ExtraPurchase) {
    var showDialog by remember { mutableStateOf(false) }
    if (showDialog) {
        val editing = extra.quantity > 0
        PurchaseInfoDialog(
            initial = extra.info,
            title = tr(R.string.extra_purchase_dialog),
            confirmText = if (editing) tr(R.string.common_save) else tr(R.string.extra_purchase_confirm),
            prefillToday = !editing,
            onDismiss = { showDialog = false },
            onConfirm = { edit ->
                showDialog = false
                extra.onSave(edit.applyTo(extra.info))
            }
        )
    }
    if (extra.quantity <= 0) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { showDialog = true }, shape = ButtonShape) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                ButtonLabel(tr(R.string.extra_purchase), style = MaterialTheme.typography.labelLarge)
            }
        }
        return
    }
    Spacer(modifier = Modifier.height(SECTION_GAP))
    PurchaseInfoSummary(
        info = extra.info,
        onEdit = { showDialog = true },
        shippingDate = extra.shippingDate,
        showShipping = true,
        title = tr(R.string.extra_purchase_title),
        titleTrailing = { ShippingToggleBox(shippingDate = extra.shippingDate, onToggle = extra.onToggleShipping) }
    )
    Spacer(modifier = Modifier.height(8.dp))
    QuantityStepper(quantity = extra.quantity, onChange = extra.onQuantity, label = tr(R.string.extra_quantity))
    Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
        TextButton(
            onClick = extra.onCancel,
            shape = ButtonShape,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
        ) { ButtonLabel(tr(R.string.extra_cancel)) }
        TextButton(onClick = extra.onReceive, shape = ButtonShape) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            ButtonLabel(tr(R.string.extra_received))
        }
    }
}

/** 수량 − / + 버튼. 가운데 숫자를 누르면 직접 입력한다. 굿즈 상세와 2차창작 등록 화면이 함께 쓴다. */
@Composable
fun QuantityStepper(quantity: Int, onChange: (Int) -> Unit, label: String = tr(R.string.detail_quantity)) {
    DetailCard {
        Row(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            QuantityControl(quantity = quantity, onChange = onChange)
        }
    }
}

/** 이름표 없는 '− 1개 +' 한 줄. 가운데 숫자를 누르면 직접 입력한다. */
@Composable
internal fun QuantityControl(
    quantity: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** null 이면 기본 크기 */
    buttonSize: androidx.compose.ui.unit.Dp? = null
) {
    var showInput by remember { mutableStateOf(false) }
    if (showInput) {
        QuantityInputDialog(
            initial = quantity,
            onDismiss = { showInput = false },
            onConfirm = { showInput = false; if (it != quantity) onChange(it) }
        )
    }
    val button = if (buttonSize != null) Modifier.size(buttonSize) else Modifier
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(quantity - 1) }, enabled = enabled && quantity > 1, modifier = button) {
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
                .clickable(enabled = enabled) { showInput = true }
                .padding(horizontal = 6.dp, vertical = 6.dp)
        )
        IconButton(onClick = { onChange(quantity + 1) }, enabled = enabled && quantity < MAX_QUANTITY, modifier = button) {
            Icon(Icons.Default.Add, contentDescription = tr(R.string.detail_quantity_plus))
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

    AppAlertDialog(

        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.detail_quantity_input)) },
        text = {
            com.example.wowagoodsproject.component.AppTextField(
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
            TextButton(onClick = { onConfirm(value!!) }, enabled = valid) { ButtonLabel(tr(R.string.common_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { ButtonLabel(tr(R.string.common_cancel)) }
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
    showShipping: Boolean = false,
    title: String = tr(R.string.detail_purchase_info),
    /** 제목 줄 오른쪽 끝(수정 단추 앞)에 붙일 것 */
    titleTrailing: (@Composable () -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(title, modifier = Modifier.weight(1f))
            titleTrailing?.invoke()
            TextButton(onClick = onEdit, shape = ButtonShape) {
                ButtonLabel(tr(R.string.common_edit))
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
        DetailCard {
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
 * 카테고리 오른쪽 단추. 누르면 오늘 배송 시작(→ '배송 중'), 다시 누르면 되돌린다(구매예정 목록 단추와 같은 동작·문구).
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
        shape = ButtonShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (shipping) color.copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color.Transparent,
            contentColor = color
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        ButtonLabel(
            tr(if (shipping) R.string.pending_filter_shipping else R.string.pending_start_shipping),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

/** 상세 구역 사이 간격 */
private val SECTION_GAP = 20.dp

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    SectionHeader(text, modifier.padding(start = 4.dp, bottom = 8.dp))
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().softCard().padding(horizontal = 12.dp), content = content)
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
    val setName = setGoods.memoLabel().ifEmpty { tr(R.string.common_set) }

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(tr(R.string.detail_set_goods))
        DetailCard {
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
                        .size(56.dp).clip(ButtonShape)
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
                            text = setGoods.priceLabel(),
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

/** 굿즈 상세의 묶음 하나(굿즈 정보 · 세트 굿즈 · 구매 정보). 상세와 마이페이지 순서 창의 예시가 같이 쓴다. 없는 묶음은 그리지 않는다. */
@Composable
private fun ColumnScope.DetailSectionContent(
    section: DetailSectionOrder.Section,
    chara: String,
    price: String,
    priceTr: String,
    memo: String,
    memoTr: String,
    official: Boolean,
    onReportClick: (() -> Unit)?,
    readOnly: Boolean,
    quantity: Int,
    status: GoodsStatus,
    statusChange: Pair<GoodsStatus?, GoodsStatus?>?,
    purchaseInfo: PurchaseInfo?,
    onEditPurchase: () -> Unit,
    shippingDate: String,
    onToggleShipping: (() -> Unit)?,
    setGoods: GoodsItem?,
    setComponentTotal: Int,
    setComponentGotten: Int,
    onSetClick: () -> Unit
) {
        when (section) {
            DetailSectionOrder.Section.GOODS -> {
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
                DetailCard {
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
                    InfoLine(label = tr(R.string.common_price), value = GoodsTr.pick(priceTr) { DataTr.price(price, official) }.ifEmpty { "-" }, field = CardField.PRICE)
                    if (memo.isNotEmpty()) {
                        LineDivider()
                        InfoLine(label = tr(R.string.common_memo), value = GoodsTr.pick(memoTr) { DataTr.memo(memo, official) }, field = CardField.MEMO)
                    }
                    if (readOnly && quantity > 1 && (statusChange?.second ?: status).let { it == GoodsStatus.GOTTEN || it == GoodsStatus.PENDING }) {
                        LineDivider()
                        InfoLine(label = tr(R.string.detail_quantity), value = tr(R.string.common_count, quantity), field = CardField.QUANTITY)
                    }
                }
            }
            DetailSectionOrder.Section.PURCHASE -> {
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
            }
            DetailSectionOrder.Section.SET -> {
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
            }
        }
}

/** 굿즈 상세 순서 바꾸기 모드: 저장 전 순서, 두 묶음 자리 바꾸기(a 를 b 자리로), 끄는 중인지 */
internal class DetailReorder(
    val order: List<DetailSectionOrder.Section>,
    val onMove: (DetailSectionOrder.Section, DetailSectionOrder.Section) -> Unit,
    val onDragging: (Boolean) -> Unit
)
