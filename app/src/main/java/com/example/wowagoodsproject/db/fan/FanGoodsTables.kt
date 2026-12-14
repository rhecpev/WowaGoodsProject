package com.example.wowagoodsproject.db.fan

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.wowagoodsproject.component.GoodsStatus

/*
 * 2차창작 굿즈 DB 의 굿즈·구매예정·받은 기록 표(3.6, DB 13). 공식 굿즈(GoodsTables.kt)와 같은 구조다.
 */

/** 2차창작 굿즈 줄. 앱 코드는 이것 대신 구매예정을 합친 [FanGoodsEntity] 를 쓴다. */
@Entity(tableName = "tb_fan_goods")
data class FanGoodsRow(
    @PrimaryKey(autoGenerate = true)
    val fanGoodsId: Int = 0,
    val fanGoodsReleaseDate: String = "",
    val fanGoodsSeries: String = "",
    val fanGoodsPrice: String = "",
    val fanGoodsChara: String = "",
    val fanGoodsCategory: String = "",
    val fanGoodsImgPath: String = "",
    val fanGoodsIsGotten: Boolean = false,
    /** GOTTEN 또는 NOT_GOTTEN */
    val fanGoodsStatus: String = GoodsStatus.NOT_GOTTEN.name,
    val fanGoodsMemo: String = "",
    /** 보유 수량. 보유가 아니면 1. */
    val fanGoodsQuantity: Int = 1,
    val fanGoodsIsWish: Boolean = false,
    val fanGoodsIsExcluded: Boolean = false
)

@Entity(
    tableName = "tb_fan_goods_purchase",
    indices = [Index("fanGoodsId")],
    foreignKeys = [ForeignKey(
        entity = FanGoodsRow::class,
        parentColumns = ["fanGoodsId"],
        childColumns = ["fanGoodsId"],
        onUpdate = ForeignKey.CASCADE,
        onDelete = ForeignKey.CASCADE
    )]
)
data class FanGoodsPurchaseEntity(
    @PrimaryKey(autoGenerate = true)
    val purchaseId: Int = 0,
    val fanGoodsId: Int = 0,
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    val receiveDate: String = "",
    val shippingDate: String = "",
    val quantity: Int = 1
)

/** 받은 구매 한 건. 굿즈를 지워도 남도록 굿즈 정보를 함께 적고 외래 키로 묶지 않는다. */
@Entity(tableName = "tb_fan_goods_purchase_hist", indices = [Index("fanGoodsId"), Index("purchaseId")])
data class FanGoodsPurchaseHistEntity(
    @PrimaryKey(autoGenerate = true)
    val histId: Int = 0,
    val purchaseId: Int = 0,
    val fanGoodsId: Int = 0,
    val fanGoodsSeries: String = "",
    val fanGoodsChara: String = "",
    val fanGoodsCategory: String = "",
    val fanGoodsPrice: String = "",
    val fanGoodsMemo: String = "",
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    val receiveDate: String = "",
    val shippingDate: String = "",
    val quantity: Int = 1,
    val receivedDate: String = ""
)

data class FanGoodsWithPurchase(
    @Embedded val goods: FanGoodsRow,
    @Embedded(prefix = "p_") val purchase: FanGoodsPurchaseEntity?
)

private const val FAN_GOODS_PURCHASE_SELECT =
    "SELECT g.*, p.purchaseId AS p_purchaseId, p.fanGoodsId AS p_fanGoodsId, p.purchaseStore AS p_purchaseStore, " +
        "p.purchaseDate AS p_purchaseDate, p.receiveDate AS p_receiveDate, p.shippingDate AS p_shippingDate, p.quantity AS p_quantity " +
        "FROM tb_fan_goods g"

internal const val FAN_GOODS_WITH_PURCHASE = "$FAN_GOODS_PURCHASE_SELECT LEFT JOIN tb_fan_goods_purchase p " +
    "ON p.purchaseId = (SELECT MIN(purchaseId) FROM tb_fan_goods_purchase WHERE fanGoodsId = g.fanGoodsId)"

internal const val FAN_GOODS_PENDING_ORDERS = "$FAN_GOODS_PURCHASE_SELECT JOIN tb_fan_goods_purchase p ON p.fanGoodsId = g.fanGoodsId"

fun FanGoodsWithPurchase.toEntity(): FanGoodsEntity {
    val owned = goods.fanGoodsStatus == GoodsStatus.GOTTEN.name
    val p = purchase
    return FanGoodsEntity(
        fanGoodsId = goods.fanGoodsId,
        fanGoodsReleaseDate = goods.fanGoodsReleaseDate,
        fanGoodsSeries = goods.fanGoodsSeries,
        fanGoodsPrice = goods.fanGoodsPrice,
        fanGoodsChara = goods.fanGoodsChara,
        fanGoodsCategory = goods.fanGoodsCategory,
        fanGoodsImgPath = goods.fanGoodsImgPath,
        fanGoodsIsGotten = owned,
        fanGoodsStatus = when {
            owned -> GoodsStatus.GOTTEN.name
            p != null -> GoodsStatus.PENDING.name
            else -> GoodsStatus.NOT_GOTTEN.name
        },
        fanGoodsMemo = goods.fanGoodsMemo,
        fanGoodsPurchaseDate = p?.purchaseDate.orEmpty(),
        fanGoodsPurchaseStore = p?.purchaseStore.orEmpty(),
        fanGoodsReceiveDate = p?.receiveDate.orEmpty(),
        fanGoodsQuantity = if (owned || p == null) goods.fanGoodsQuantity else p.quantity,
        fanGoodsShippingDate = p?.shippingDate.orEmpty(),
        fanGoodsExtraQuantity = if (owned && p != null) p.quantity else 0,
        fanGoodsIsWish = goods.fanGoodsIsWish,
        fanGoodsIsExcluded = goods.fanGoodsIsExcluded && !owned && p == null,
        fanGoodsPurchaseId = p?.purchaseId ?: 0
    )
}

fun FanGoodsEntity.toRow(): FanGoodsRow {
    val owned = fanGoodsStatus == GoodsStatus.GOTTEN.name
    return FanGoodsRow(
        fanGoodsId = fanGoodsId,
        fanGoodsReleaseDate = fanGoodsReleaseDate,
        fanGoodsSeries = fanGoodsSeries,
        fanGoodsPrice = fanGoodsPrice,
        fanGoodsChara = fanGoodsChara,
        fanGoodsCategory = fanGoodsCategory,
        fanGoodsImgPath = fanGoodsImgPath,
        fanGoodsIsGotten = owned,
        fanGoodsStatus = if (owned) GoodsStatus.GOTTEN.name else GoodsStatus.NOT_GOTTEN.name,
        fanGoodsMemo = fanGoodsMemo,
        fanGoodsQuantity = if (owned) fanGoodsQuantity else 1,
        fanGoodsIsWish = fanGoodsIsWish,
        fanGoodsIsExcluded = fanGoodsIsExcluded && fanGoodsStatus == GoodsStatus.NOT_GOTTEN.name
    )
}

/** 이 굿즈가 가져야 할 구매예정 줄. [id] 는 굿즈 번호(새로 넣은 굿즈는 받은 번호). */
fun FanGoodsEntity.wantedPurchase(id: Int = fanGoodsId): FanGoodsPurchaseEntity? {
    val quantity = when {
        fanGoodsStatus == GoodsStatus.PENDING.name -> fanGoodsQuantity
        fanGoodsStatus == GoodsStatus.GOTTEN.name && fanGoodsExtraQuantity > 0 -> fanGoodsExtraQuantity
        else -> return null
    }
    return FanGoodsPurchaseEntity(
        purchaseId = fanGoodsPurchaseId,
        fanGoodsId = id,
        purchaseStore = fanGoodsPurchaseStore,
        purchaseDate = fanGoodsPurchaseDate,
        receiveDate = fanGoodsReceiveDate,
        shippingDate = fanGoodsShippingDate,
        quantity = quantity.coerceAtLeast(1)
    )
}

fun FanGoodsPurchaseEntity.toHist(goods: FanGoodsRow, receivedDate: String) = FanGoodsPurchaseHistEntity(
    purchaseId = purchaseId,
    fanGoodsId = fanGoodsId,
    fanGoodsSeries = goods.fanGoodsSeries,
    fanGoodsChara = goods.fanGoodsChara,
    fanGoodsCategory = goods.fanGoodsCategory,
    fanGoodsPrice = goods.fanGoodsPrice,
    fanGoodsMemo = goods.fanGoodsMemo,
    purchaseStore = purchaseStore,
    purchaseDate = purchaseDate,
    receiveDate = receiveDate,
    shippingDate = shippingDate,
    quantity = quantity,
    receivedDate = receivedDate
)
