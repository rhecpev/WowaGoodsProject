package com.example.wowagoodsproject.db.fan

import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.goodsStatusOf
import com.example.wowagoodsproject.component.PurchaseInfo

/**
 * 앱이 다루는 2차창작 굿즈 한 개. 굿즈 줄([FanGoodsRow])과 첫 구매예정 줄([FanGoodsPurchaseEntity])을 합친 모습이다(3.6, DB 13).
 * 칸의 뜻은 공식 굿즈의 [com.example.wowagoodsproject.db.official.GoodsEntity] 와 같다. 나누고 합치는 일은 [FanGoodsDao] 가 한다.
 */
data class FanGoodsEntity(
    val fanGoodsId: Int = 0,
    val fanGoodsReleaseDate: String = "",
    val fanGoodsSeries: String = "",
    val fanGoodsPrice: String = "",
    val fanGoodsChara: String = "",
    val fanGoodsCategory: String = "",
    val fanGoodsImgPath: String = "",
    val fanGoodsIsGotten: Boolean = false,
    val fanGoodsStatus: String = GoodsStatus.NOT_GOTTEN.name,
    val fanGoodsMemo: String = "",
    val fanGoodsPurchaseDate: String = "",
    val fanGoodsPurchaseStore: String = "",
    val fanGoodsReceiveDate: String = "",
    val fanGoodsQuantity: Int = 1,
    val fanGoodsShippingDate: String = "",
    /** 추가 구매 수량(3.6, DB 10). [GoodsItem.extraQuantity] */
    val fanGoodsExtraQuantity: Int = 0,
    /** 위시 표시(3.6, DB 11). 상태와 따로 둔다. [GoodsItem.isWish] */
    val fanGoodsIsWish: Boolean = false,
    /** 수집제외 표시(3.6, DB 12). 미보유일 때만. [GoodsItem.isExcluded] */
    val fanGoodsIsExcluded: Boolean = false,
    /** 지금 보이는 구매예정 줄의 번호. 0 이면 없다. 되돌리기에 쓴다. */
    val fanGoodsPurchaseId: Int = 0
) : GoodsItem {
    override val imgPath get() = fanGoodsImgPath
    override val series get() = fanGoodsSeries
    override val chara get() = fanGoodsChara
    override val category get() = fanGoodsCategory
    override val price get() = fanGoodsPrice
    override val isGotten get() = fanGoodsStatus == GoodsStatus.GOTTEN.name
    override val status get() = goodsStatusOf(fanGoodsStatus)
    override val memo get() = fanGoodsMemo
    override val purchaseDate get() = fanGoodsPurchaseDate
    override val purchaseStore get() = fanGoodsPurchaseStore
    override val receiveDate get() = fanGoodsReceiveDate
    override val quantity get() = fanGoodsQuantity
    override val shippingDate get() = fanGoodsShippingDate
    override val extraQuantity get() = fanGoodsExtraQuantity
    override val isWish get() = fanGoodsIsWish
    override val isExcluded get() = fanGoodsIsExcluded

}

fun FanGoodsEntity.withPurchaseInfo(info: PurchaseInfo) = copy(
    fanGoodsPurchaseStore = info.purchaseStore,
    fanGoodsReceiveDate = info.receiveDate,
    fanGoodsPurchaseDate = info.purchaseDate
)

/**
 * 상태를 바꾼다. 보유·구매예정이 아니게 되면(미보유·위시·수집제외) 수량도 1로 되돌리고, 구매예정에서 벗어나면 배송 시작일을 지운다.
 * 예전 칸인 fanGoodsIsGotten 도 함께 맞춰, 이 칸을 보는 옛 버전 백업과 어긋나지 않게 한다.
 */
fun FanGoodsEntity.withStatus(status: String) = copy(
    fanGoodsStatus = status,
    fanGoodsIsGotten = status == GoodsStatus.GOTTEN.name,
    // 수집제외 표시는 미보유일 때만 남는다
    fanGoodsIsWish = fanGoodsIsWish && status != GoodsStatus.GOTTEN.name,
    fanGoodsIsExcluded = fanGoodsIsExcluded && status == GoodsStatus.NOT_GOTTEN.name,
    fanGoodsQuantity = if (status == GoodsStatus.GOTTEN.name || status == GoodsStatus.PENDING.name) fanGoodsQuantity else 1,
    fanGoodsShippingDate = if (status == GoodsStatus.PENDING.name || (status == GoodsStatus.GOTTEN.name && fanGoodsExtraQuantity > 0)) fanGoodsShippingDate else "",
    fanGoodsExtraQuantity = if (status == GoodsStatus.GOTTEN.name) fanGoodsExtraQuantity else 0
)
