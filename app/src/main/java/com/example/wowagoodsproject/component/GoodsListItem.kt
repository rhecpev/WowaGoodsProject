package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import androidx.compose.ui.draw.alpha
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.GoodsTr

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.ui.theme.AppStyles

@Composable
fun GoodsListItem(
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
    /** false 면 시리즈 줄을 뺀다(시리즈별로 묶어 위에 시리즈 머리말이 있는 목록) */
    showSeries: Boolean = true,
    /**
     * 불러오기 확인: 지금 → 불러온 뒤 상태. null 이 아니면 상태 배지 자리에 "보유 → 미보유"처럼 보인다.
     * 한쪽이 null 이면 그쪽에 굿즈가 없다(새로 생김 / 없어짐).
     */
    change: Pair<GottenStatus?, GottenStatus?>? = null,
    /** [change] 의 지금 수량(상태가 같고 수량만 바뀌는 굿즈도 "보유 ×3 → 보유"처럼 보이게) */
    changeBeforeQuantity: Int = 1,
    /** 사진 칸에 붙일 것(보기 전환 애니메이션의 공유 요소 등) */
    imageModifier: Modifier = Modifier,
    /** 글자 칸에 붙일 것(보기 전환 때 글자를 늦게 보이게 하는 등) */
    textModifier: Modifier = Modifier,
    /** 글자 칸 오른쪽에 둘 것(구매예정 목록의 구매 정보를 세로로 층층이) */
    trailing: (@Composable () -> Unit)? = null,
    /** 위시 표시가 켜져 있는지([GoodsItem.isWish]) */
    wish: Boolean = false,
    /** 있으면 상태 배지 옆에 위시 하트를 단다([showListWishHeart]) */
    onToggleWish: (() -> Unit)? = null,
    /** 굿즈를 가리는 값. 하트를 달면 꼭 넘긴다(칸을 다른 굿즈가 이어 쓸 때 앞 굿즈의 하트 모습이 남지 않게) */
    itemKey: Any? = null,
    /** 하트를 보기만 하게(불러오기·추출 확인처럼 상태를 바꿀 수 없는 목록) */
    wishReadOnly: Boolean = false,
    onClick: () -> Unit = {}
){
    val encodedPath = encodeGoodsImagePath(imgPath)
    val status = gottenStatus ?: if (isGotten) GottenStatus.GOTTEN else GottenStatus.NOT_GOTTEN

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (trailing != null || change != null || selected != null) 8.dp else 16.dp, vertical = 4.dp)
            .softCard(CardRadius.item, selected = selected == true)
            .clickable { onClick() }
            .padding(AppStyles.paddingMedium)
            .height(AppStyles.cardImageHeightList),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected != null) {
            SelectionMark(selected = selected)
            Spacer(modifier = Modifier.width(12.dp))
        }
        Box(
            modifier = Modifier
                .width(AppStyles.cardImageWidth)
                .fillMaxHeight()
                .then(imageModifier)
                .clip(ButtonShape)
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
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .then(textModifier)
                .fillMaxHeight()
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            if (showSeries) CardFieldRow(CardField.SERIES, 15.dp) {
                Text(
                    text = DataTr.series(series, official),
                    style = AppStyles.textCardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // 캐릭터는 선호 우선순위 → 이름순, 선호 캐릭터는 굵게
            CardFieldRow(CardField.CHARA, 15.dp) {
                Text(
                    text = rememberCardCharaText(chara),
                    style = AppStyles.textCardSubtitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CardFieldRow(CardField.CATEGORY, 15.dp) {
                Text(
                    text = if (memo.isNotEmpty()) "${GoodsTr.pick(categoryTr) { DataTr.category(category, official) }} · ${GoodsTr.pick(memoTr) { DataTr.memo(memo, official) }}" else GoodsTr.pick(categoryTr) { DataTr.category(category, official) },
                    style = AppStyles.textCardSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardFieldRow(CardField.PRICE, 15.dp, Modifier.weight(1f)) {
                    Text(
                        text = GoodsTr.pick(priceTr) { DataTr.price(price, official) },
                        style = AppStyles.textPrice,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (change == null && trailing != null) {
                    // 구매예정 목록: 모두 구매예정이라 상태 배지는 빼고 수량만
                    if (quantity > 1) Text("×$quantity", style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (change == null) {
                    // 다중 선택 중에도 위시 여부는 보이되, 누르면 선택과 헷갈리니 표시만 한다
                    if (onToggleWish != null && showListWishHeart(status, wish)) {
                        WishHeart(on = wish, onToggle = onToggleWish, size = 20.dp, readOnly = wishReadOnly, itemKey = itemKey)
                    }
                    GottenStatusBadge(status = status, quantity = quantity)
                }
                else StatusChangeBadges(change.first, change.second, quantity, changeBeforeQuantity)
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.fillMaxHeight().widthIn(max = 150.dp), contentAlignment = Alignment.CenterEnd) { trailing() }
        }
    }
}

/** 지금 → 불러온 뒤 상태 배지(수량 포함). null 이면 "없음" */
@Composable
fun StatusChangeBadges(before: GottenStatus?, after: GottenStatus?, quantity: Int = 1, beforeQuantity: Int = 1) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (before != null) GottenStatusBadge(status = before, quantity = beforeQuantity)
        else Text(tr(R.string.common_none), style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.outline)
        Text(" → ", style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.primary)
        if (after != null) GottenStatusBadge(status = after, quantity = quantity)
        else Text(tr(R.string.common_none), style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.outline)
    }
}
