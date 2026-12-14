package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.db.fan.FanGoodsEntity

@Composable
fun FanGoodsListContent(
    goods: List<FanGoodsEntity>,
    isGridMode: Boolean,
    gridColumns: Int,
    onGoodsClick: (FanGoodsEntity) -> Unit,
    /** null 이면 선택 모드가 아니다. */
    selectedIds: Set<Int>? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    /** 이 값이 바뀌면 목록을 맨 위에서 새로 시작한다(보유 상태 필터를 바꿀 때) */
    scrollResetKey: Any? = null,
    /** 시리즈별로 묶어 머리말 아래 들여 써서 보여 줄지(시리즈 하나만 보는 화면은 끈다) */
    groupBySeries: Boolean = false,
    /** 있으면 굿즈마다 위시 하트를 단다 */
    onToggleWish: ((FanGoodsEntity) -> Unit)? = null
) {
    // key { } 는 인라인이라 그 안에서 return@key 를 쓰면 dex 변환(R8)이 깨진다. 몸통을 따로 두고 부르기만 한다.
    key(scrollResetKey) {
        // 명조 굿즈 순서(선호 단일 → 선호 여러 명 → 나머지)는 여기서 맞춘다
        FanGoodsListBody(rememberWuwaSorted(goods), isGridMode, gridColumns, onGoodsClick, selectedIds, contentPadding, groupBySeries, onToggleWish)
    }
}

@Composable
private fun FanGoodsListBody(
    goods: List<FanGoodsEntity>,
    isGridMode: Boolean,
    gridColumns: Int,
    onGoodsClick: (FanGoodsEntity) -> Unit,
    selectedIds: Set<Int>?,
    contentPadding: PaddingValues,
    groupBySeries: Boolean,
    onToggleWish: ((FanGoodsEntity) -> Unit)?
) {
    if (goods.isEmpty()) {
        EmptyState(icon = Icons.Outlined.Palette, title = tr(R.string.empty_fan_goods))
        return
    }

    // 보기 방식을 바꾸면 줌 애니메이션으로 넘긴다(ViewSwitchAnimation.kt)
    ProvideGoodsCardImageSize(gridColumns) {
    if (groupBySeries) {
        // 명조 공식 목록과 같은 부품(시리즈 묶음·머리말 고정·사진이 날아가는 보기 전환·자리 잇기)
        GroupedGoodsList(
            goods = goods, isGridMode = isGridMode, gridColumns = gridColumns, onGoodsClick = onGoodsClick,
            idOf = { it.fanGoodsId }, dateOf = { WuwaSeriesDates.of(it) }, official = { false },
            empty = {},
            isSelected = selectedIds?.let { ids -> { g: FanGoodsEntity -> g.fanGoodsId in ids } },
            contentPadding = contentPadding,
            onToggleWish = onToggleWish
        )
    } else {
    GridListSwitch(isGridMode) { grid ->
        if (grid) {
            // 시리즈가 바뀌면 새 줄에서 시작해 줄 사이에 이중선을 넣는다.
            val rows = remember(goods, gridColumns) { chunkBySeries(goods, gridColumns) }
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
                itemsIndexed(rows) { rowIndex, rowItems ->
                    if (isSeriesStartRow(rows, rowIndex)) SeriesBoundaryDivider()
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { item ->
                            Box(modifier = Modifier.weight(1f)) {
                                GoodsGridItem(
                                    official = false,
                                    imgPath = item.imgPath,
                                    series = item.series,
                                    chara = item.chara,
                                    category = item.category,
                                    price = item.price,
                                    isGotten = item.isGotten,
                                    gottenStatus = item.displayStatus(),
                                    memo = item.memo,
                                    categoryTr = item.categoryTr,
                                    memoTr = item.memoTr,
                                    priceTr = item.priceTr,
                                    quantity = item.quantity,
                                    selected = selectedIds?.let { item.fanGoodsId in it },
                                    wish = item.isWish,
                                        onToggleWish = onToggleWish?.let { w -> { w(item) } },
                                    onClick = { onGoodsClick(item) }
                                )
                            }
                        }
                        repeat(gridColumns - rowItems.size) {
                            Box(modifier = Modifier.weight(1f))
                        }
                    }
                    if (rowIndex < rows.lastIndex && !isSeriesStartRow(rows, rowIndex + 1)) {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
                itemsIndexed(goods) { index, item ->
                    GoodsListItem(
                        official = false,
                        imgPath = item.imgPath,
                        series = item.series,
                        chara = item.chara,
                        category = item.category,
                        price = item.price,
                        isGotten = item.isGotten,
                        gottenStatus = item.displayStatus(),
                        memo = item.memo,
                        categoryTr = item.categoryTr,
                        memoTr = item.memoTr,
                        priceTr = item.priceTr,
                        quantity = item.quantity,
                        selected = selectedIds?.let { item.fanGoodsId in it },
                        wish = item.isWish,
                                        onToggleWish = onToggleWish?.let { w -> { w(item) } },
                        onClick = { onGoodsClick(item) }
                    )
                    if (index < goods.lastIndex) {
                        if (isSeriesStart(goods, index + 1)) SeriesBoundaryDivider()
                        else HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
    }

}
}
