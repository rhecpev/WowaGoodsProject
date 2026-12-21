package com.example.wowagoodsproject.db.official

import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.goodsStatusOf
import com.example.wowagoodsproject.component.PurchaseInfo

/**
 * 앱이 다루는 공식 굿즈 한 개. 굿즈 줄([GoodsRow])과 그 굿즈의 첫 구매예정 줄([GoodsPurchaseEntity])을 합친 모습이다(3.6, DB 15).
 *
 * - [goodsStatus] 는 화면에 보일 상태다. DB 에는 보유/미보유만 적고, 구매예정 줄이 있는 미보유 굿즈를 구매예정으로 본다.
 * - 구매예정이면 [goodsQuantity]·구매 칸은 구매예정 줄의 값이다. 보유 굿즈에 구매예정 줄이 있으면 추가 구매이고
 *   그 수량이 [goodsExtraQuantity], 구매 칸은 추가분 것이다.
 * - 나누고 합치는 일은 [GoodsDao] 가 한다. 앱 코드는 이 칸들을 고쳐 저장하기만 하면 된다.
 *
 * 기본 키는 원본 데이터의 굿즈 번호 [goodsUid] 다(DB 14). 그 전에는 기기마다 따로 매기는 goodsId 를 썼다.
 */
data class GoodsEntity(
    val goodsReleaseDate: String = "",
    val goodsSeries: String = "",
    val goodsPrice: String = "",
    val goodsChara: String = "",
    val goodsCategory: String = "",
    val goodsIsGotten: Boolean = false,
    val goodsStatus: String = GoodsStatus.NOT_GOTTEN.name,
    val goodsUrl: String = "",
    val goodsMemo: String = "",
    val goodsPurchaseDate: String = "",
    val goodsPurchaseStore: String = "",
    val goodsReceiveDate: String = "",
    val goodsQuantity: Int = 1,
    val goodsShippingDate: String = "",
    /**
     * 원본 데이터(goods.json)가 굿즈마다 붙인 바뀌지 않는 번호이자 기본 키.
     * 음수는 번호를 받기 전의 옛 굿즈에 DB 이전이 붙인 임시 번호로, 다음 굿즈 업데이트에서 진짜 번호로 바뀐다([isUnnumbered]).
     */
    val goodsUid: Int = 0,
    /** 추가 구매 수량(3.6, DB 10). [GoodsItem.extraQuantity] */
    val goodsExtraQuantity: Int = 0,
    /** 고른 언어의 종류·메모·가격(3.6, DB 11). [GoodsItem.categoryTr]. 백업에는 넣지 않는다(받은 번역에서 다시 채운다). */
    val goodsCategoryTr: String = "",
    val goodsMemoTr: String = "",
    val goodsPriceTr: String = "",
    /** 위시 표시(3.6, DB 12). 상태와 따로 둔다. [GoodsItem.isWish] */
    val goodsIsWish: Boolean = false,
    /** 수집제외 표시(3.6, DB 13). 미보유일 때만. [GoodsItem.isExcluded] */
    val goodsIsExcluded: Boolean = false,
    /**
     * 지금 보이는 구매예정 줄의 번호(tb_goods_purchase.purchaseId). 0 이면 구매예정 줄이 없다.
     * 되돌리기가 받은 것·취소한 것을 같은 번호로 되살리는 데 쓴다.
     */
    val goodsPurchaseId: Int = 0,
    /** 고른 언어의 검색용 글(3.8, DB 16). [GoodsItem.searchText]. 번역 칸처럼 백업에는 넣지 않는다. */
    val goodsSearch: String = ""
) : GoodsItem {
    override val imgPath get() = goodsUrl
    override val series get() = goodsSeries
    override val chara get() = goodsChara
    override val category get() = goodsCategory
    override val price get() = goodsPrice
    override val isGotten get() = goodsStatus == GoodsStatus.GOTTEN.name
    override val status get() = goodsStatusOf(goodsStatus)
    override val memo get() = goodsMemo
    override val purchaseDate get() = goodsPurchaseDate
    override val purchaseStore get() = goodsPurchaseStore
    override val receiveDate get() = goodsReceiveDate
    override val quantity get() = goodsQuantity
    override val shippingDate get() = goodsShippingDate
    override val extraQuantity get() = goodsExtraQuantity
    override val categoryTr get() = goodsCategoryTr
    override val memoTr get() = goodsMemoTr
    override val priceTr get() = goodsPriceTr
    override val searchText get() = goodsSearch
    override val isWish get() = goodsIsWish
    override val isExcluded get() = goodsIsExcluded
}

/** 원본 번호를 아직 받지 못한 굿즈(임시 번호) */
val GoodsEntity.isUnnumbered: Boolean get() = goodsUid <= 0

fun GoodsEntity.withPurchaseInfo(info: PurchaseInfo) = copy(
    goodsPurchaseStore = info.purchaseStore,
    goodsReceiveDate = info.receiveDate,
    goodsPurchaseDate = info.purchaseDate
)

/**
 * 상태를 바꾼다. 미보유가 되면 수량도 1로 되돌리고, 구매예정에서 벗어나면 배송 시작일을 지운다.
 * 수집제외 표시는 미보유일 때만 남는다(보유·구매예정이 되면 다시 수집하는 것이다).
 * 예전 칸인 goodsIsGotten 도 함께 맞춰, 이 칸을 보는 옛 버전 백업과 어긋나지 않게 한다.
 */
fun GoodsEntity.withStatus(status: String) = copy(
    goodsStatus = status,
    goodsIsGotten = status == GoodsStatus.GOTTEN.name,
    goodsIsWish = goodsIsWish && status != GoodsStatus.GOTTEN.name,
    goodsIsExcluded = goodsIsExcluded && status == GoodsStatus.NOT_GOTTEN.name,
    goodsQuantity = if (status == GoodsStatus.GOTTEN.name || status == GoodsStatus.PENDING.name) goodsQuantity else 1,
    // 배송일은 구매예정이거나, 보유로 남으며 추가 구매 중일 때만 둔다
    goodsShippingDate = if (status == GoodsStatus.PENDING.name || (status == GoodsStatus.GOTTEN.name && goodsExtraQuantity > 0)) goodsShippingDate else "",
    // 보유가 아니게 되면 추가 구매도 끝난다
    goodsExtraQuantity = if (status == GoodsStatus.GOTTEN.name) goodsExtraQuantity else 0
)
