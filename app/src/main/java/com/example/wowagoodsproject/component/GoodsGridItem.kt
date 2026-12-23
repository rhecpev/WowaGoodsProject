package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.GoodsTr
import androidx.compose.ui.draw.alpha

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.ui.theme.AppStyles

/** 그리드 칸 이미지의 가로:세로 비율 */
private const val GRID_IMAGE_RATIO = 4f / 3f

private val gridCellPadding = 4.dp
internal fun gridSidePadding(columns: Int) = if (columns <= 3) 12.dp else 4.dp

/** 이미지 영역이 좁으면 글자를 빼고 이미지와 상태 점만 보여준다. */
internal fun isCompactGridCell(width: androidx.compose.ui.unit.Dp) = width - gridCellPadding * 2 < 72.dp

@Composable
fun GoodsGridItem(
    imgPath: String,
    series: String,
    chara: String,
    category: String,
    price: String,
    isGotten: Boolean,
    gottenStatus: GottenStatus? = null,
    memo: String,
    /** false 면 사용자가 직접 적은 굿즈(비공식·배신): 메모는 그대로, 종류·시리즈는 번역표와 글자가 똑같을 때만 번역 */
    official: Boolean = true,
    /** 고른 언어로 미리 넣어 둔 종류·메모·가격(공식 굿즈, [GoodsItem.categoryTr]). 비어 있으면 이름 번역표로 보여 준다 */
    categoryTr: String = "",
    memoTr: String = "",
    priceTr: String = "",
    quantity: Int = 1,
    selected: Boolean? = null,
    /** 사진 칸에 붙일 것(보기 전환 애니메이션의 공유 요소 등) */
    imageModifier: Modifier = Modifier,
    /** 글자 칸에 붙일 것(보기 전환 때 글자를 늦게 보이게 하는 등) */
    textModifier: Modifier = Modifier,
    /**
     * 좁은 칸(글자 없이 사진·상태 점만)인지. 목록이 한 번 재서 넘기면 칸마다 너비를 재지 않는다(그리는 시간이 줄어든다).
     * null 이면 칸이 직접 잰다.
     */
    compact: Boolean? = null,
    /** false 면 시리즈 줄을 뺀다(시리즈별로 묶어 위에 시리즈 머리말이 있는 목록) */
    showSeries: Boolean = true,
    /** 글자 칸 아래에 덧붙일 것(구매예정 목록의 구매 정보) */
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    /** 위시 표시가 켜져 있는지([GoodsItem.isWish]) */
    wish: Boolean = false,
    /** 있으면 사진 오른쪽 아래에 위시 하트를 단다([showListWishHeart]) */
    onToggleWish: (() -> Unit)? = null,
    /** 굿즈를 가리는 값. 하트를 달면 꼭 넘긴다(칸을 다른 굿즈가 이어 쓸 때 앞 굿즈의 하트 모습이 남지 않게) */
    itemKey: Any? = null,
    onClick: () -> Unit = {}
){
    val encodedPath = encodeGoodsImagePath(imgPath)
    val status = gottenStatus ?: if (isGotten) GottenStatus.GOTTEN else GottenStatus.NOT_GOTTEN

    if (compact != null) {
        GridItemBody(encodedPath, series.takeIf { showSeries }, chara, category, price, status, memo, official, categoryTr, memoTr, priceTr, quantity, selected, imageModifier, textModifier, compact, footer, wish, onToggleWish, itemKey, onClick)
        return
    }
    BoxWithConstraints {
        GridItemBody(encodedPath, series.takeIf { showSeries }, chara, category, price, status, memo, official, categoryTr, memoTr, priceTr, quantity, selected, imageModifier, textModifier, isCompactGridCell(maxWidth), footer, wish, onToggleWish, itemKey, onClick)
    }
}

@Composable
private fun GridItemBody(
    encodedPath: String,
    series: String?,
    chara: String,
    category: String,
    price: String,
    status: GottenStatus,
    memo: String,
    official: Boolean,
    categoryTr: String,
    memoTr: String,
    priceTr: String,
    quantity: Int,
    selected: Boolean?,
    imageModifier: Modifier,
    textModifier: Modifier,
    compact: Boolean,
    footer: (@Composable ColumnScope.() -> Unit)?,
    wish: Boolean,
    onToggleWish: (() -> Unit)?,
    itemKey: Any?,
    onClick: () -> Unit
) {
    run {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 1.dp else gridCellPadding)
                .softCard(if (compact) 6.dp else CardRadius.item, selected = selected == true)
                .clickable { onClick() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // 한 줄 개수를 바꿔도 칸 모양이 유지되도록 높이를 너비에 맞춘다.
                    .aspectRatio(GRID_IMAGE_RATIO)
                    .then(imageModifier)
                    // 수집제외는 사진을 흐리게
                    .alpha(if (status == GottenStatus.EXCLUDED) 0.4f else 1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = rememberGoodsCardPainter(encodedPath),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                if (compact) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(3.dp)
                            .size(8.dp)
                            .background(status.color(), androidx.compose.foundation.shape.CircleShape)
                    )
                } else if (footer == null || quantity > 1) {
                    // 구매예정 목록(footer 있음)은 모두 구매예정이라 수량이 여럿일 때만 배지를 단다
                    GottenStatusBadge(
                        status = status,
                        filled = true,
                        quantity = quantity,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                }
                if (onToggleWish != null && !compact && showListWishHeart(status, wish)) {
                    WishHeart(
                        on = wish,
                        onToggle = onToggleWish,
                        itemKey = itemKey,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }
                if (selected != null) {
                    SelectionMark(
                        selected = selected,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (compact) 2.dp else 6.dp)
                    )
                }
            }
            if (compact) return@Column
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Column(
                modifier = textModifier.padding(AppStyles.paddingMedium)
            ) {
                if (series != null) CardFieldRow(CardField.SERIES, 13.dp) {
                    Text(
                        text = DataTr.series(series, official),
                        style = AppStyles.textCardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // 캐릭터는 선호 우선순위 → 이름순, 선호 캐릭터는 굵게
                CardFieldRow(CardField.CHARA, 13.dp) {
                    Text(
                        text = rememberCardCharaText(chara),
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CardFieldRow(CardField.CATEGORY, 13.dp) {
                    Text(
                        text = if (memo.isNotEmpty()) "${GoodsTr.pick(categoryTr) { DataTr.category(category, official) }} · ${GoodsTr.pick(memoTr) { DataTr.memo(memo, official) }}" else GoodsTr.pick(categoryTr) { DataTr.category(category, official) },
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CardFieldRow(CardField.PRICE, 13.dp) {
                    Text(
                        text = GoodsTr.pick(priceTr) { DataTr.price(price, official) },
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (footer != null) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    footer()
                }
            }
        }
    }
}
