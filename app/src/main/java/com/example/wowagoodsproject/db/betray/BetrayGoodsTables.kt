package com.example.wowagoodsproject.db.betray

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.wowagoodsproject.component.GoodsStatus

/*
 * 배신 굿즈 DB 의 굿즈·구매예정·받은 기록 표(3.6, DB 9). 공식 굿즈(GoodsTables.kt)와 같은 구조다.
 */

/** 배신 굿즈 줄. 앱 코드는 이것 대신 구매예정을 합친 [BetrayGoodsEntity] 를 쓴다. */
@Entity(tableName = "tb_betray_goods", indices = [Index("genreId")])
data class BetrayGoodsRow(
    @PrimaryKey(autoGenerate = true)
    val goodsId: Int = 0,
    val genreId: Int = 0,
    val goodsKind: String = BetrayKind.OFFICIAL.name,
    val goodsRegDate: String = "",
    val goodsSeries: String = "",
    val goodsPrice: String = "",
    val goodsChara: String = "",
    val goodsCategory: String = "",
    val goodsImgPath: String = "",
    /** GOTTEN 또는 NOT_GOTTEN */
    val goodsStatus: String = GoodsStatus.NOT_GOTTEN.name,
    val goodsMemo: String = "",
    /** 보유 수량. 보유가 아니면 1. */
    val goodsQuantity: Int = 1,
    val goodsIsWish: Boolean = false,
    val goodsIsExcluded: Boolean = false
)

@Entity(
    tableName = "tb_betray_goods_purchase",
    indices = [Index("goodsId")],
    foreignKeys = [ForeignKey(
        entity = BetrayGoodsRow::class,
        parentColumns = ["goodsId"],
        childColumns = ["goodsId"],
        onUpdate = ForeignKey.CASCADE,
        onDelete = ForeignKey.CASCADE
    )]
)
data class BetrayGoodsPurchaseEntity(
    @PrimaryKey(autoGenerate = true)
    val purchaseId: Int = 0,
    val goodsId: Int = 0,
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    val receiveDate: String = "",
    val shippingDate: String = "",
    val quantity: Int = 1
)

/** 받은 구매 한 건. 굿즈를 지워도 남도록 굿즈 정보를 함께 적는다. 장르를 지우면 함께 지운다. */
@Entity(tableName = "tb_betray_goods_purchase_hist", indices = [Index("goodsId"), Index("purchaseId"), Index("genreId")])
data class BetrayGoodsPurchaseHistEntity(
    @PrimaryKey(autoGenerate = true)
    val histId: Int = 0,
    val purchaseId: Int = 0,
    val goodsId: Int = 0,
    val genreId: Int = 0,
    val goodsKind: String = "",
    val goodsSeries: String = "",
    val goodsChara: String = "",
    val goodsCategory: String = "",
    val goodsPrice: String = "",
    val goodsMemo: String = "",
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    val receiveDate: String = "",
    val shippingDate: String = "",
    val quantity: Int = 1,
    val receivedDate: String = ""
)

data class BetrayGoodsWithPurchase(
    @Embedded val goods: BetrayGoodsRow,
    @Embedded(prefix = "p_") val purchase: BetrayGoodsPurchaseEntity?
)

private const val BETRAY_GOODS_PURCHASE_SELECT =
    "SELECT g.*, p.purchaseId AS p_purchaseId, p.goodsId AS p_goodsId, p.purchaseStore AS p_purchaseStore, " +
        "p.purchaseDate AS p_purchaseDate, p.receiveDate AS p_receiveDate, p.shippingDate AS p_shippingDate, p.quantity AS p_quantity " +
        "FROM tb_betray_goods g"

internal const val BETRAY_GOODS_WITH_PURCHASE = "$BETRAY_GOODS_PURCHASE_SELECT LEFT JOIN tb_betray_goods_purchase p " +
    "ON p.purchaseId = (SELECT MIN(purchaseId) FROM tb_betray_goods_purchase WHERE goodsId = g.goodsId)"

internal const val BETRAY_GOODS_PENDING_ORDERS = "$BETRAY_GOODS_PURCHASE_SELECT JOIN tb_betray_goods_purchase p ON p.goodsId = g.goodsId"

fun BetrayGoodsWithPurchase.toEntity(): BetrayGoodsEntity {
    val owned = goods.goodsStatus == GoodsStatus.GOTTEN.name
    val p = purchase
    return BetrayGoodsEntity(
        goodsId = goods.goodsId,
        genreId = goods.genreId,
        goodsKind = goods.goodsKind,
        goodsRegDate = goods.goodsRegDate,
        goodsSeries = goods.goodsSeries,
        goodsPrice = goods.goodsPrice,
        goodsChara = goods.goodsChara,
        goodsCategory = goods.goodsCategory,
        goodsImgPath = goods.goodsImgPath,
        goodsStatus = when {
            owned -> GoodsStatus.GOTTEN.name
            p != null -> GoodsStatus.PENDING.name
            else -> GoodsStatus.NOT_GOTTEN.name
        },
        goodsMemo = goods.goodsMemo,
        goodsPurchaseDate = p?.purchaseDate.orEmpty(),
        goodsPurchaseStore = p?.purchaseStore.orEmpty(),
        goodsReceiveDate = p?.receiveDate.orEmpty(),
        goodsQuantity = if (owned || p == null) goods.goodsQuantity else p.quantity,
        goodsShippingDate = p?.shippingDate.orEmpty(),
        goodsExtraQuantity = if (owned && p != null) p.quantity else 0,
        goodsIsWish = goods.goodsIsWish,
        goodsIsExcluded = goods.goodsIsExcluded && !owned && p == null,
        goodsPurchaseId = p?.purchaseId ?: 0
    )
}

fun BetrayGoodsEntity.toRow(): BetrayGoodsRow {
    val owned = goodsStatus == GoodsStatus.GOTTEN.name
    return BetrayGoodsRow(
        goodsId = goodsId,
        genreId = genreId,
        goodsKind = goodsKind,
        goodsRegDate = goodsRegDate,
        goodsSeries = goodsSeries,
        goodsPrice = goodsPrice,
        goodsChara = goodsChara,
        goodsCategory = goodsCategory,
        goodsImgPath = goodsImgPath,
        goodsStatus = if (owned) GoodsStatus.GOTTEN.name else GoodsStatus.NOT_GOTTEN.name,
        goodsMemo = goodsMemo,
        goodsQuantity = if (owned) goodsQuantity else 1,
        goodsIsWish = goodsIsWish,
        goodsIsExcluded = goodsIsExcluded && goodsStatus == GoodsStatus.NOT_GOTTEN.name
    )
}

/** 이 굿즈가 가져야 할 구매예정 줄. [id] 는 굿즈 번호(새로 넣은 굿즈는 받은 번호). */
fun BetrayGoodsEntity.wantedPurchase(id: Int = goodsId): BetrayGoodsPurchaseEntity? {
    val quantity = when {
        goodsStatus == GoodsStatus.PENDING.name -> goodsQuantity
        goodsStatus == GoodsStatus.GOTTEN.name && goodsExtraQuantity > 0 -> goodsExtraQuantity
        else -> return null
    }
    return BetrayGoodsPurchaseEntity(
        purchaseId = goodsPurchaseId,
        goodsId = id,
        purchaseStore = goodsPurchaseStore,
        purchaseDate = goodsPurchaseDate,
        receiveDate = goodsReceiveDate,
        shippingDate = goodsShippingDate,
        quantity = quantity.coerceAtLeast(1)
    )
}

fun BetrayGoodsPurchaseEntity.toHist(goods: BetrayGoodsRow, receivedDate: String) = BetrayGoodsPurchaseHistEntity(
    purchaseId = purchaseId,
    goodsId = goodsId,
    genreId = goods.genreId,
    goodsKind = goods.goodsKind,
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
