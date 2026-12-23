package com.example.wowagoodsproject.db.official

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.wowagoodsproject.component.GoodsStatus

/*
 * 공식 굿즈 DB 의 표(3.6, DB 15).
 *
 * - tb_goods: 굿즈 한 줄. 상태는 보유/미보유만, 수량은 보유 수량.
 * - tb_goods_purchase: 구매예정 한 건씩. 굿즈 번호로 굿즈에 붙는다(인덱스·외래 키). 추가 구매도 여기 한 줄을 넣는다.
 * - tb_goods_purchase_hist: 받은 구매 기록. 받으면 구매예정 줄을 여기로 옮기고 지운다. 취소한 구매는 남기지 않는다.
 *   원본에서 굿즈가 사라져도 무엇을 샀는지 알 수 있게 굿즈 정보도 함께 적어 두고, 굿즈와 외래 키로 묶지 않는다.
 */

/** 공식 굿즈 줄. 앱 코드는 이것 대신 구매예정을 합친 [GoodsEntity] 를 쓴다. */
@Entity(tableName = "tb_goods", indices = [Index("goodsSeries")])
data class GoodsRow(
    val goodsReleaseDate: String = "",
    val goodsSeries: String = "",
    val goodsPrice: String = "",
    val goodsChara: String = "",
    val goodsCategory: String = "",
    /** 2.0까지 쓰던 보유 여부. 상태와 같이 맞춘다. */
    val goodsIsGotten: Boolean = false,
    /** GOTTEN 또는 NOT_GOTTEN. 구매예정은 구매예정 줄이 있는지로 안다. */
    val goodsStatus: String = GoodsStatus.NOT_GOTTEN.name,
    val goodsUrl: String = "",
    val goodsMemo: String = "",
    /** 보유 수량. 보유가 아니면 1. */
    val goodsQuantity: Int = 1,
    @PrimaryKey
    val goodsUid: Int = 0,
    val goodsCategoryTr: String = "",
    val goodsMemoTr: String = "",
    val goodsPriceTr: String = "",
    val goodsIsWish: Boolean = false,
    val goodsIsExcluded: Boolean = false,
    val goodsSearch: String = ""
)

/** 구매예정 한 건. 날짜는 "yyyy-MM-dd", 안 정했으면 빈 문자열. */
@Entity(
    tableName = "tb_goods_purchase",
    indices = [Index("goodsUid")],
    foreignKeys = [ForeignKey(
        entity = GoodsRow::class,
        parentColumns = ["goodsUid"],
        childColumns = ["goodsUid"],
        // 임시 번호 굿즈가 진짜 번호를 받으면(rekey) 따라가고, 굿즈가 지워지면 함께 지워진다.
        // 업데이트로 사라지는 굿즈의 구매예정은 지우기 전에 변경된 굿즈 쪽(tb_changed_purchase)으로 옮겨 둔다.
        onUpdate = ForeignKey.CASCADE,
        onDelete = ForeignKey.CASCADE
    )]
)
data class GoodsPurchaseEntity(
    @PrimaryKey(autoGenerate = true)
    val purchaseId: Int = 0,
    val goodsUid: Int = 0,
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    val receiveDate: String = "",
    val shippingDate: String = "",
    val quantity: Int = 1
)

/** 받은 구매 한 건. [purchaseId] 는 옮기기 전 구매예정 줄의 번호(되돌리기로 다시 구매예정이 될 때 쓴다). */
@Entity(tableName = "tb_goods_purchase_hist", indices = [Index("goodsUid"), Index("purchaseId")])
data class GoodsPurchaseHistEntity(
    @PrimaryKey(autoGenerate = true)
    val histId: Int = 0,
    val purchaseId: Int = 0,
    val goodsUid: Int = 0,
    val goodsSeries: String = "",
    val goodsChara: String = "",
    val goodsCategory: String = "",
    val goodsPrice: String = "",
    val goodsMemo: String = "",
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    /** 받을 예정이던 날 */
    val receiveDate: String = "",
    val shippingDate: String = "",
    val quantity: Int = 1,
    /** 실제로 받은 날(받음으로 바꾼 날). 3.6 전 기록을 옮긴 줄은 모르므로 빈 문자열. */
    val receivedDate: String = ""
)

/**
 * 사라진 굿즈의 기록을 굿즈에 옮겼다는 표시(3.9, DB 17). 굿즈와 변경 기록은 DB 가 달라 한 번에 쓸 수 없어서,
 * 굿즈 쪽 저장과 함께 적고 변경 기록에 '연결됨'을 적은 뒤 지운다. 남아 있으면 그 사이에 앱이 꺼진 것이다.
 */
@Entity(tableName = "tb_goods_connect")
data class GoodsConnectEntity(
    @PrimaryKey
    val changedId: Int,
    val targetUid: Int
)

/** 굿즈 줄 + 첫 구매예정 줄(없으면 null). [GoodsDao] 의 조인 결과. */
data class GoodsWithPurchase(
    @Embedded val goods: GoodsRow,
    @Embedded(prefix = "p_") val purchase: GoodsPurchaseEntity?
)

/** 굿즈 줄에 첫 구매예정 줄을 붙여 읽는 SELECT. 끝에 WHERE·ORDER BY 를 붙여 쓴다. */
private const val GOODS_PURCHASE_SELECT =
    "SELECT g.*, p.purchaseId AS p_purchaseId, p.goodsUid AS p_goodsUid, p.purchaseStore AS p_purchaseStore, " +
        "p.purchaseDate AS p_purchaseDate, p.receiveDate AS p_receiveDate, p.shippingDate AS p_shippingDate, p.quantity AS p_quantity " +
        "FROM tb_goods g"

internal const val GOODS_WITH_PURCHASE = "$GOODS_PURCHASE_SELECT LEFT JOIN tb_goods_purchase p " +
    "ON p.purchaseId = (SELECT MIN(purchaseId) FROM tb_goods_purchase WHERE goodsUid = g.goodsUid)"

internal const val GOODS_PENDING_ORDERS = "$GOODS_PURCHASE_SELECT JOIN tb_goods_purchase p ON p.goodsUid = g.goodsUid"

/** 굿즈 줄과 구매예정 줄을 합친다 */
fun GoodsWithPurchase.toEntity(): GoodsEntity {
    val owned = goods.goodsStatus == GoodsStatus.GOTTEN.name
    val p = purchase
    return GoodsEntity(
        goodsReleaseDate = goods.goodsReleaseDate,
        goodsSeries = goods.goodsSeries,
        goodsPrice = goods.goodsPrice,
        goodsChara = goods.goodsChara,
        goodsCategory = goods.goodsCategory,
        goodsIsGotten = owned,
        goodsStatus = when {
            owned -> GoodsStatus.GOTTEN.name
            p != null -> GoodsStatus.PENDING.name
            else -> GoodsStatus.NOT_GOTTEN.name
        },
        goodsUrl = goods.goodsUrl,
        goodsMemo = goods.goodsMemo,
        goodsPurchaseDate = p?.purchaseDate.orEmpty(),
        goodsPurchaseStore = p?.purchaseStore.orEmpty(),
        goodsReceiveDate = p?.receiveDate.orEmpty(),
        goodsQuantity = if (owned || p == null) goods.goodsQuantity else p.quantity,
        goodsShippingDate = p?.shippingDate.orEmpty(),
        goodsUid = goods.goodsUid,
        goodsExtraQuantity = if (owned && p != null) p.quantity else 0,
        goodsCategoryTr = goods.goodsCategoryTr,
        goodsMemoTr = goods.goodsMemoTr,
        goodsPriceTr = goods.goodsPriceTr,
        goodsIsWish = goods.goodsIsWish,
        goodsIsExcluded = goods.goodsIsExcluded && !owned && p == null,
        goodsPurchaseId = p?.purchaseId ?: 0,
        goodsSearch = goods.goodsSearch
    )
}

/** 저장할 굿즈 줄 */
fun GoodsEntity.toRow(): GoodsRow {
    val owned = goodsStatus == GoodsStatus.GOTTEN.name
    return GoodsRow(
        goodsReleaseDate = goodsReleaseDate,
        goodsSeries = goodsSeries,
        goodsPrice = goodsPrice,
        goodsChara = goodsChara,
        goodsCategory = goodsCategory,
        goodsIsGotten = owned,
        goodsStatus = if (owned) GoodsStatus.GOTTEN.name else GoodsStatus.NOT_GOTTEN.name,
        goodsUrl = goodsUrl,
        goodsMemo = goodsMemo,
        goodsQuantity = if (owned) goodsQuantity else 1,
        goodsUid = goodsUid,
        goodsCategoryTr = goodsCategoryTr,
        goodsMemoTr = goodsMemoTr,
        goodsPriceTr = goodsPriceTr,
        goodsIsWish = goodsIsWish,
        goodsIsExcluded = goodsIsExcluded && goodsStatus == GoodsStatus.NOT_GOTTEN.name,
        goodsSearch = goodsSearch
    )
}

/**
 * 이 굿즈가 가져야 할 구매예정 줄(번호 제외). 구매예정이면 그 수량, 추가 구매 중인 보유 굿즈면 추가 수량으로 한 줄.
 * 그 밖에는 null(구매예정 줄이 없어야 한다).
 */
fun GoodsEntity.wantedPurchase(): GoodsPurchaseEntity? {
    val quantity = when {
        goodsStatus == GoodsStatus.PENDING.name -> goodsQuantity
        goodsStatus == GoodsStatus.GOTTEN.name && goodsExtraQuantity > 0 -> goodsExtraQuantity
        else -> return null
    }
    return GoodsPurchaseEntity(
        purchaseId = goodsPurchaseId,
        goodsUid = goodsUid,
        purchaseStore = goodsPurchaseStore,
        purchaseDate = goodsPurchaseDate,
        receiveDate = goodsReceiveDate,
        shippingDate = goodsShippingDate,
        quantity = quantity.coerceAtLeast(1)
    )
}

/** 받은 구매 기록 한 줄. 굿즈 정보도 함께 적는다. */
fun GoodsPurchaseEntity.toHist(goods: GoodsRow, receivedDate: String) = GoodsPurchaseHistEntity(
    purchaseId = purchaseId,
    goodsUid = goodsUid,
    goodsSeries = goods.goodsSeries,
    goodsChara = goods.goodsChara,
    goodsCategory = goods.goodsCategory,
    goodsPrice = goods.goodsPrice,
    goodsMemo = goods.goodsMemo,
    purchaseStore = purchaseStore,
    purchaseDate = purchaseDate,
    receiveDate = receiveDate,
    shippingDate = shippingDate,
    quantity = quantity,
    receivedDate = receivedDate
)

/** 이력 줄을 다시 구매예정 줄로(되돌리기) */
fun GoodsPurchaseHistEntity.toPurchase() = GoodsPurchaseEntity(
    purchaseId = purchaseId,
    goodsUid = goodsUid,
    purchaseStore = purchaseStore,
    purchaseDate = purchaseDate,
    receiveDate = receiveDate,
    shippingDate = shippingDate,
    quantity = quantity
)
