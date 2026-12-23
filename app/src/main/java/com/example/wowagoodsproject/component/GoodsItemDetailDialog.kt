package com.example.wowagoodsproject.component

import androidx.compose.runtime.Composable
import com.example.wowagoodsproject.db.deleteUserGoods
import com.example.wowagoodsproject.db.extraPurchaseOf
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.saveGoodsPending
import com.example.wowagoodsproject.db.setGoodsQuantity
import com.example.wowagoodsproject.db.setGoodsStatus
import com.example.wowagoodsproject.db.toggleGoodsExcluded
import com.example.wowagoodsproject.db.toggleGoodsShipping
import com.example.wowagoodsproject.db.toggleGoodsWish
import com.example.wowagoodsproject.screen.betray.BetrayEditRequest
import com.example.wowagoodsproject.screen.fan.FanEditRequest

/**
 * 모든 화면이 함께 쓰는 굿즈 상세. 보여 줄 내용과 단추는 [goods] 의 종류로만 정해져 어디서 열어도 같다.
 * 상세에 새 항목을 넣을 때는 화면이 아니라 여기에 넣는다. 화면은 닫기·이동만 넘긴다.
 *
 * 쓰기 콜백은 저장 뒤에 할 일이 더 있는 화면(변경된 굿즈의 확인 표시 등)만 바꿔 넘긴다.
 */
@Composable
fun GoodsDetailDialog(
    goods: GoodsItem,
    onDismiss: () -> Unit,
    onSeriesClick: (String) -> Unit,
    /** 세트를 찾을 공식 굿즈 목록. 비우면 세트 묶음을 두지 않는다(세트 창 안의 구성품 상세). */
    setScope: List<GoodsEntity> = emptyList(),
    /** (구성품, 세트) */
    onSetClick: (GoodsEntity, GoodsEntity) -> Unit = { _, _ -> },
    onSetStatus: (GoodsStatus) -> Unit = { setGoodsStatus(goods, it) },
    onSavePendingInfo: (PurchaseInfo) -> Unit = { saveGoodsPending(goods, it) },
    onQuantityChange: (Int) -> Unit = { setGoodsQuantity(goods, it) },
    onToggleShipping: () -> Unit = { toggleGoodsShipping(goods) }
) {
    val official = goods as? GoodsEntity
    val parentSet = official?.let { findSetGoods(it, setScope) }
    val setComponents = parentSet?.let { getSetComponents(it, setScope) } ?: emptyList()
    GoodsDetailDialog(
        official = official != null,
        itemKey = goodsIdentity(goods),
        imgPath = goods.imgPath,
        series = goods.series,
        chara = goods.chara,
        category = goods.category,
        price = goods.price,
        memo = goods.memo,
        categoryTr = goods.categoryTr,
        memoTr = goods.memoTr,
        priceTr = goods.priceTr,
        isGotten = goods.isGotten,
        isPending = goods.status == GoodsStatus.PENDING,
        goodsStatus = goods.status,
        onSetStatus = onSetStatus,
        // onSetStatus 를 넘기므로 옛 토글은 불리지 않는다
        onToggleGotten = {},
        onSetPending = {},
        isWish = goods.isWish,
        onToggleWish = { toggleGoodsWish(goods) },
        isExcluded = goods.isExcluded,
        onToggleExcluded = { toggleGoodsExcluded(goods) },
        extraPurchase = extraPurchaseOf(goods),
        purchaseInfo = goods.purchaseInfo,
        onSavePendingInfo = onSavePendingInfo,
        shippingDate = goods.shippingDate,
        onToggleShipping = onToggleShipping,
        quantity = goods.quantity,
        onQuantityChange = onQuantityChange,
        setGoods = parentSet,
        setComponentTotal = setComponents.size,
        setComponentGotten = setComponents.count { it.isGotten },
        onSetClick = { if (official != null && parentSet != null) onSetClick(official, parentSet) },
        // 수정·삭제는 직접 등록한 굿즈만
        onEdit = when (goods) {
            is FanGoodsEntity -> ({ FanEditRequest.open(goods.fanGoodsId) })
            is BetrayGoodsEntity -> ({ BetrayEditRequest.goods.value = goods })
            else -> null
        },
        showDelete = official == null,
        onDelete = { deleteUserGoods(goods); onDismiss() },
        onDismiss = onDismiss,
        onSeriesClick = onSeriesClick
    )
}
