package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.ui.theme.AppStyles
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** 다이얼로그에서 돌려주는 값. null 인 항목은 손대지 않았다는 뜻이다(일괄 적용 때 섞인 값이 덮이지 않게). */
data class PurchaseInfoEdit(
    val purchaseStore: String?,
    val purchaseDate: String?,
    val receiveDate: String?
) {
    val isEmpty get() = purchaseStore == null && receiveDate == null && purchaseDate == null

    /** 손대지 않은 항목은 [base] 값을 그대로 쓴다. */
    fun applyTo(base: PurchaseInfo) = PurchaseInfo(
        purchaseStore = purchaseStore ?: base.purchaseStore,
        purchaseDate = purchaseDate ?: base.purchaseDate,
        receiveDate = receiveDate ?: base.receiveDate
    )
}

/**
 * 구입처/구매일/수령예정일 입력 다이얼로그.
 *
 * @param targetCount 여러 굿즈에 한 번에 적용할 때의 개수. null 이면 굿즈 한 개를 다룬다.
 * @param requireChange true 면 아무것도 바꾸지 않았을 때 적용 버튼을 막는다(일괄 적용용).
 *   false 면 빈 채로도 확인할 수 있다(구매예정으로 바꿀 때).
 * @param returnAll true 면 손대지 않은 항목도 현재 값으로 돌려준다. false 면 손대지 않은 항목은 null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseInfoDialog(
    initial: PurchaseInfo,
    onDismiss: () -> Unit,
    onConfirm: (PurchaseInfoEdit) -> Unit,
    title: String = tr(R.string.purchase_input_title),
    confirmText: String = tr(R.string.purchase_apply),
    targetCount: Int? = null,
    requireChange: Boolean = targetCount != null,
    returnAll: Boolean = !requireChange,
    /**
     * 구매일이 비어 있으면 오늘 날짜를 미리 넣는다. 구매예정으로 '처음 바꿀 때'만 부르는 쪽이 켠다.
     * 이미 구매예정인 굿즈의 정보 수정에서 켜면 '구매일 미정'이 열기만 해도 오늘로 바뀐다.
     * 여러 개면 '고른 굿즈가 모두 구매일이 비었을 때'만 켠다(서로 다른 날짜를 오늘로 덮지 않게).
     */
    prefillToday: Boolean = false
) {
    val prefillDate = prefillToday && initial.purchaseDate.isEmpty()
    var store by remember { mutableStateOf(initial.purchaseStore) }
    var receiveDate by remember { mutableStateOf(initial.receiveDate) }
    var purchaseDate by remember { mutableStateOf(if (prefillDate) todayDateString() else initial.purchaseDate) }
    var storeTouched by remember { mutableStateOf(false) }
    var receiveTouched by remember { mutableStateOf(false) }
    // 오늘로 미리 넣은 구매일은 적용할 값이다.
    var purchaseTouched by remember { mutableStateOf(prefillDate) }
    // 구입처 추천(지금까지 적은 구입처)
    val stores = rememberPurchaseStores()
    var storeFocused by remember { mutableStateOf(false) }
    var suggestOpen by remember { mutableStateOf(true) }
    val anyTouched = storeTouched || receiveTouched || purchaseTouched

    val countNote: @Composable () -> Unit = {
        if (targetCount != null) {
            Text(
                text = tr(R.string.purchase_apply_to_n, targetCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    val fields: @Composable () -> Unit = {
        // 입력 칸 바로 아래에 지금까지 적은 구입처(입력할 때마다 걸러지고 겹치는 글자는 강조). 고르면 채우고 닫는다.
        StoreSuggestBox(
            expanded = storeFocused && suggestOpen,
            query = store,
            stores = stores,
            onPick = { store = it; storeTouched = true; suggestOpen = false },
            onDismiss = { suggestOpen = false }
        ) {
            com.example.wowagoodsproject.component.UnderlineTextField(
                value = store,
                onValueChange = { store = limitTyped(it, store, InputLimits.STORE); storeTouched = true; suggestOpen = true },
                label = { Text(tr(R.string.detail_store)) },
                placeholder = { Text(tr(R.string.purchase_store_input)) },
                leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                supportingText = limitNotice(store, InputLimits.STORE)?.let { { Text(it) } },
                isError = limitNotice(store, InputLimits.STORE) != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().onFocusChanged { storeFocused = it.isFocused }
            )
        }
        DatePickField(
            label = tr(R.string.detail_purchase_date),
            icon = Icons.Default.CalendarMonth,
            date = purchaseDate,
            onDateChange = { purchaseDate = it; purchaseTouched = true }
        )
        DatePickField(
            label = tr(R.string.detail_receive_date),
            icon = Icons.Default.MoveToInbox,
            date = receiveDate,
            onDateChange = { receiveDate = it; receiveTouched = true }
        )
    }
    val confirmButton: @Composable () -> Unit = {
        TextButton(
            onClick = {
                val all = returnAll
                onConfirm(
                    PurchaseInfoEdit(
                        purchaseStore = if (all || storeTouched) store.trim() else null,
                        receiveDate = if (all || receiveTouched) receiveDate else null,
                        purchaseDate = if (all || purchaseTouched) purchaseDate else null
                    )
                )
            },
            enabled = !requireChange || anyTouched
        ) { Text(confirmText) }
    }
    val dismissButton: @Composable () -> Unit = {
        TextButton(onClick = onDismiss) { Text(tr(R.string.common_cancel)) }
    }

    // 가로 화면처럼 낮은 화면에서는 제목·입력칸·버튼을 위아래로 쌓으면 화면을 넘친다.
    // 그때는 제목을 왼쪽, 입력칸과 버튼을 오른쪽에 두어 높이를 줄인다.
    if (LocalConfiguration.current.screenHeightDp < PURCHASE_DIALOG_STACKED_HEIGHT_DP) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(0.9f),
                shape = AppStyles.noticeDialogShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(0.34f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        countNote()
                    }
                    Column(modifier = Modifier.weight(0.66f)) {
                        // 아주 낮은 화면에서도 버튼이 밀려나지 않도록 입력칸 쪽만 스크롤할 수 있게 둔다.
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) { fields() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            dismissButton()
                            confirmButton()
                        }
                    }
                }
            }
        }
        return
    }

    AlertDialog(
        shape = AppStyles.noticeDialogShape,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                countNote()
                fields()
            }
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

/** 구매 정보 입력창을 위아래로 쌓아도 다 들어가는 최소 화면 높이. 이보다 낮으면 좌우로 나눈다. */
private const val PURCHASE_DIALOG_STACKED_HEIGHT_DP = 480

/** 달력으로만 고르는 값이라 입력창 대신 누를 수 있는 줄로 보여준다. */
@Composable
internal fun DatePickField(
    label: String,
    icon: ImageVector,
    date: String,
    onDateChange: (String) -> Unit,
    /** true 면 다른 입력 칸처럼 왼쪽에 아이콘 + 그 아래 제목, 오른쪽에 날짜와 밑줄(굿즈 등록·시리즈 편집) */
    labelUnderIcon: Boolean = false
) {
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        // 앱 공용 달력 창(MonthCalendar.kt). 요일·월 이름은 앱 언어로 그린다.
        CalendarDatePickerDialog(
            initialDate = date,
            onDismiss = { showDatePicker = false },
            onConfirm = { onDateChange(it); showDatePicker = false }
        )
    }

    if (labelUnderIcon) {
        Box(modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true }) {
            FieldWithIcon({ Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) }, label = label) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = date.ifEmpty { tr(R.string.purchase_pick_date) },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (date.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp)
                        )
                        if (date.isNotEmpty()) {
                            IconButton(onClick = { onDateChange("") }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = tr(R.string.purchase_clear_label, label))
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
        return
    }
    // 다른 입력 칸과 같은 모양: 상자 없이 밑줄 하나. 누르면 달력.
    Column(modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true }) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = date.ifEmpty { tr(R.string.purchase_pick_date) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (date.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
                )
            }
            if (date.isNotEmpty()) {
                IconButton(onClick = { onDateChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = tr(R.string.purchase_clear_label, label))
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}
