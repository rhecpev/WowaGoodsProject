package com.example.wowagoodsproject.i18n

import com.example.wowagoodsproject.component.ItemShape
import com.example.wowagoodsproject.component.cardBorder

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.drop
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.R
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 마이페이지 '언어' 줄. 화면 테마 묶음의 제목 줄과 같은 모양으로 왼쪽에 "언어", 오른쪽(지금 언어가 보이던 자리)에
 * 지금 언어만 보인다. 누르면 화면 전체를 회색으로 덮고, 언어 자리 위에만 슬롯머신 같은 작은 휠이 떠오른다
 * (줄 높이는 그대로라 아래 내용이 밀리지 않는다). 휠을 굴려 가운데에 멈춘 언어로 바뀌고(위아래 칸을 눌러도 그 자리로
 * 굴러간다), 가운데 칸이나 회색 부분을 누르면 바꾸지 않고 닫힌다.
 * 언어 이름은 늘 그 언어로 적는다(한국어, English, 日本語, 简体中文).
 */
@Composable
fun LanguageBlock() {
    val context = LocalContext.current
    val selected = remember { AppLocale.selected(context) }
    var active by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(Rect.Zero) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr(R.string.language_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            // 평소: 지금 언어 한 칸만. 누르면 휠이 떠오른다.
            Row(
                modifier = Modifier
                    .width(WHEEL_WIDTH)
                    .height(WHEEL_ITEM_HEIGHT + 12.dp)
                    .onGloballyPositioned { anchor = Rect(it.positionOnScreen(), it.size.toSize()) }
                    .clickable(role = Role.DropdownList) { active = true },
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selected.nativeName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.UnfoldMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (active) {
            WheelOverlay(anchor = anchor, onDismiss = { active = false }) {
                LanguageWheel(selected = selected, onClose = { active = false }) { lang ->
                    // 굿즈 번역 칸을 비우고 새 언어로 다시 채운다(진행 창은 MainActivity 가 띄운다)
                    context.findActivity()?.let { GoodsTr.switchLanguage(it, lang) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** 지금 고른 언어 이름(늘 그 언어로 적는다) */
@Composable
fun currentLanguageName(): String {
    val context = LocalContext.current
    return remember { AppLocale.selected(context) }.nativeName
}

/** 언어 고르기 창: 국기와 언어 이름 칸을 2x2 로 놓고, 누르면 그 언어로 바꾸고 닫는다. 마이페이지 설정의 '언어' 동그라미가 쓴다. */
@Composable
fun LanguagePickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val selected = remember { AppLocale.selected(context) }
    com.example.wowagoodsproject.component.AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.language_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppLanguage.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { lang ->
                            LanguageCell(
                                lang = lang,
                                isSelected = lang == selected,
                                onClick = {
                                    onDismiss()
                                    // 굿즈 번역 칸을 비우고 새 언어로 다시 채운다(진행 창은 MainActivity 가 띄운다)
                                    if (lang != selected) context.findActivity()?.let { GoodsTr.switchLanguage(it, lang) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size < 2) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr(R.string.common_close)) } }
    )
}

/** 국기 + 언어 이름 칸. 지금 언어는 강조색 바탕·테두리 */
@Composable
private fun LanguageCell(lang: AppLanguage, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (isSelected) primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .semantics { this.selected = isSelected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = lang.flag, fontSize = 30.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = lang.nativeName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

/**
 * 화면 전체를 회색으로 덮고 [anchor](창 기준 위치) 가운데에 맞춰 [content] 를 띄운다. 회색 부분을 누르거나 뒤로 가면 닫힌다.
 * 팝업 창은 앱 창과 같은 좌표라 창 왼쪽 위에 붙여 창 크기만큼 채운다.
 */
@Composable
private fun WheelOverlay(anchor: Rect, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    // 카드 높이 = 휠 + 위아래 여백(6dp씩)
    val wheelHeightPx = with(density) { (WHEEL_ITEM_HEIGHT * WHEEL_VISIBLE + 12.dp).toPx() }
    val wheelWidthPx = with(density) { WHEEL_WIDTH.toPx() }
    // 팝업 창과 앱 창은 상태 표시줄 등으로 원점이 다를 수 있어, 둘 다 화면 기준 좌표로 맞춘다.
    var origin by remember { mutableStateOf<Offset?>(null) }
    // 회색 막은 서서히 짙어지고, 휠 카드는 살짝 커지며 나타난다.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(180)) }
    Popup(
        popupPositionProvider = object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
        },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionOnScreen() }
                .background(Color.Black.copy(alpha = 0.45f * appear.value))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
        ) {
            val o = origin ?: return@Box
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (anchor.right - wheelWidthPx - o.x).roundToInt(),
                            (anchor.center.y - wheelHeightPx / 2 - o.y).roundToInt()
                        )
                    }
                    .width(WHEEL_WIDTH)
                    .graphicsLayer {
                        alpha = appear.value
                        val sc = 0.92f + 0.08f * appear.value
                        scaleX = sc
                        scaleY = sc
                    }
                    // 휠 안을 누른 것은 회색 부분 누르기(닫기)로 넘기지 않는다.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            ) {
                Surface(
                    shape = ItemShape, border = cardBorder(),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) { content() } }
            }
        }
    }
}

/** 한 칸 높이·휠 폭과 한 번에 보이는 칸 수(가운데 한 칸 + 위아래 두 칸씩) */
private val WHEEL_ITEM_HEIGHT = 36.dp
private val WHEEL_WIDTH = 140.dp
private const val WHEEL_VISIBLE = 5

/**
 * 슬롯머신처럼 위아래로 굴려 고르는 휠. 가운데 칸이 고른 값이고, 가운데에서 멀어질수록 흐리고 작아진다.
 * 굴리기를 멈춰 한 칸에 딱 맞춰지면 그 값으로 [onPick] 한다(처음 보이는 값과 같으면 부르지 않는다).
 */
@Composable
private fun LanguageWheel(selected: AppLanguage, onClose: () -> Unit, modifier: Modifier = Modifier, onPick: (AppLanguage) -> Unit) {
    val items = AppLanguage.entries
    val pad = WHEEL_VISIBLE / 2
    val state = rememberLazyListState(initialFirstVisibleItemIndex = items.indexOf(selected))
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val scope = rememberCoroutineScope()
    val itemPx = with(LocalDensity.current) { WHEEL_ITEM_HEIGHT.toPx() }
    // 맨 위 칸이 반 넘게 지나갔으면 다음 칸이 가운데다.
    val centered by remember {
        derivedStateOf {
            val i = state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0
            i.coerceIn(0, items.lastIndex)
        }
    }
    // 가운데 칸이 바뀔 때마다 짧게 떨려 슬롯이 넘어가는 손맛을 준다(처음 한 번은 빼고).
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state) {
        snapshotFlow { centered }.drop(1).collect { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) items[centered].takeIf { it != selected }?.let(onPick)
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(WHEEL_ITEM_HEIGHT * WHEEL_VISIBLE),
        contentAlignment = Alignment.Center
    ) {
        // 가운데 칸 뒤의 둥근 강조 바탕
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_ITEM_HEIGHT)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = WHEEL_ITEM_HEIGHT * pad),
            modifier = Modifier
                .fillMaxSize()
                // 위아래 끝은 칸 단위가 아니라 부드럽게 사라지게 한다.
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent, 0.3f to Color.Black, 0.7f to Color.Black, 1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            itemsIndexed(items) { index, lang ->
                // 가운데에서 몇 칸 떨어져 있는지(소수, 위는 음수). 멀수록 흐리고 작게, 원통처럼 눕힌다.
                val distance by remember {
                    derivedStateOf {
                        val layout = state.layoutInfo
                        val info = layout.visibleItemsInfo.firstOrNull { it.index == index }
                        if (info == null) 2f else {
                            val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                            (info.offset + info.size / 2f - viewportCenter) / itemPx
                        }
                    }
                }
                val isCenter = index == centered
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WHEEL_ITEM_HEIGHT)
                        .semantics { this.selected = lang == selected }
                        // 가운데 칸을 누르면 바꾸지 않고 접고, 다른 칸은 가운데로 굴린다.
                        .clickable { if (index == centered) onClose() else scope.launch { state.animateScrollToItem(index) } }
                        .graphicsLayer {
                            val signed = distance.coerceIn(-2.5f, 2.5f)
                            val d = abs(signed)
                            alpha = 1f - d * 0.25f
                            scaleX = 1f - d * 0.08f
                            scaleY = 1f - d * 0.08f
                            rotationX = -signed * 18f
                            cameraDistance = 12f * density
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lang.nativeName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        fontWeight = if (isCenter) FontWeight.Bold else FontWeight.Normal,
                        color = if (isCenter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/** 컴포즈의 LocalContext 는 감싼 컨텍스트일 수 있어 안쪽의 액티비티를 찾는다. */
private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
