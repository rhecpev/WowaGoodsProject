package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.component.clipImported
import com.example.wowagoodsproject.db.betray.BetrayGoodsPurchaseEntity
import com.example.wowagoodsproject.db.betray.BetrayGoodsPurchaseHistEntity
import com.example.wowagoodsproject.db.changed.ChangedGoodsEntity
import com.example.wowagoodsproject.db.changed.PurchaseHistErrorEntity
import com.example.wowagoodsproject.db.fan.FanGoodsPurchaseEntity
import com.example.wowagoodsproject.db.fan.FanGoodsPurchaseHistEntity
import com.example.wowagoodsproject.db.official.GoodsPurchaseEntity
import com.example.wowagoodsproject.db.official.GoodsPurchaseHistEntity

/*
 * 백업의 구매예정·받은 기록(3.6). 굿즈 줄에는 그 굿즈의 목록을 붙이고([PurchaseBackup], [PurchaseHistBackup]),
 * 굿즈가 없어진 받은 기록은 purchase_history.json(공식·2차창작)과 betray_goods.json 의 history 에 둔다.
 * 변경된 굿즈 기록과 걸려 있던 구매는 changed_goods.json 에 둔다.
 *
 * 옛 앱·웹은 이 목록을 모르고 굿즈 줄의 예전 칸(상태·구입처·수량…)만 읽는다. 그래서 예전 칸도 늘 채운다:
 * 구매예정은 첫 구매예정 줄, 보유 굿즈의 구입처·구매일·수령일은 마지막 받은 기록에서 가져온다.
 * 새 앱은 목록이 있는 줄이면 목록을 쓰고 예전 칸의 구매 정보는 보지 않는다. 목록이 없는 줄(옛 백업, 웹 백업)은
 * 예전 칸으로 되살린다: 구매예정·추가 구매는 구매예정 줄로, 구매 정보가 적힌 보유 굿즈는 받은 기록 한 줄로.
 */

/** 구매예정 한 줄. nullable 인 이유는 [OfficialGoodsBackup] 과 같다. */
data class PurchaseBackup(
    val purchaseStore: String? = null,
    val purchaseDate: String? = null,
    val receiveDate: String? = null,
    val shippingDate: String? = null,
    val quantity: Int? = null
) {
    val qty: Int get() = (quantity ?: 1).coerceAtLeast(1)
    val store: String get() = clipImported(purchaseStore.orEmpty())

    fun toOfficial(uid: Int) = GoodsPurchaseEntity(goodsUid = uid, purchaseStore = store, purchaseDate = purchaseDate.orEmpty(),
        receiveDate = receiveDate.orEmpty(), shippingDate = shippingDate.orEmpty(), quantity = qty)

    fun toFan(id: Int) = FanGoodsPurchaseEntity(fanGoodsId = id, purchaseStore = store, purchaseDate = purchaseDate.orEmpty(),
        receiveDate = receiveDate.orEmpty(), shippingDate = shippingDate.orEmpty(), quantity = qty)

    fun toBetray(id: Int) = BetrayGoodsPurchaseEntity(goodsId = id, purchaseStore = store, purchaseDate = purchaseDate.orEmpty(),
        receiveDate = receiveDate.orEmpty(), shippingDate = shippingDate.orEmpty(), quantity = qty)

    companion object {
        fun of(p: GoodsPurchaseEntity) = PurchaseBackup(p.purchaseStore, p.purchaseDate, p.receiveDate, p.shippingDate, p.quantity)
        fun of(p: FanGoodsPurchaseEntity) = PurchaseBackup(p.purchaseStore, p.purchaseDate, p.receiveDate, p.shippingDate, p.quantity)
        fun of(p: BetrayGoodsPurchaseEntity) = PurchaseBackup(p.purchaseStore, p.purchaseDate, p.receiveDate, p.shippingDate, p.quantity)
    }
}

/**
 * 받은 구매 한 건. 굿즈를 지워도 남는 기록이라 굿즈 정보(시리즈·캐릭터…)도 함께 적는다.
 * [goodsUid] 는 공식 굿즈 번호, [goodsId] 는 2차창작·배신 굿즈 번호(굿즈가 없어진 기록만), [genreId]·[goodsKind] 는 배신 굿즈만.
 */
data class PurchaseHistBackup(
    val goodsUid: Int? = null,
    val goodsId: Int? = null,
    val genreId: Int? = null,
    val goodsKind: String? = null,
    val goodsSeries: String? = null,
    val goodsChara: String? = null,
    val goodsCategory: String? = null,
    val goodsPrice: String? = null,
    val goodsMemo: String? = null,
    val purchaseStore: String? = null,
    val purchaseDate: String? = null,
    val receiveDate: String? = null,
    val shippingDate: String? = null,
    val quantity: Int? = null,
    val receivedDate: String? = null
) {
    private val qty: Int get() = (quantity ?: 1).coerceAtLeast(1)

    /** 굿즈 정보가 비어 있으면(옛 백업에서 만든 줄) 그 굿즈의 정보로 채운다 */
    fun withGoodsInfo(series: String, chara: String, category: String, price: String, memo: String) = copy(
        goodsSeries = goodsSeries ?: series, goodsChara = goodsChara ?: chara, goodsCategory = goodsCategory ?: category,
        goodsPrice = goodsPrice ?: price, goodsMemo = goodsMemo ?: memo
    )

    fun toOfficial(uid: Int) = GoodsPurchaseHistEntity(
        goodsUid = uid, goodsSeries = goodsSeries.orEmpty(), goodsChara = goodsChara.orEmpty(), goodsCategory = goodsCategory.orEmpty(),
        goodsPrice = goodsPrice.orEmpty(), goodsMemo = goodsMemo.orEmpty(), purchaseStore = clipImported(purchaseStore.orEmpty()),
        purchaseDate = purchaseDate.orEmpty(), receiveDate = receiveDate.orEmpty(), shippingDate = shippingDate.orEmpty(),
        quantity = qty, receivedDate = receivedDate.orEmpty()
    )

    fun toFan(id: Int) = FanGoodsPurchaseHistEntity(
        fanGoodsId = id, fanGoodsSeries = clipImported(goodsSeries.orEmpty()), fanGoodsChara = clipImported(goodsChara.orEmpty()),
        fanGoodsCategory = clipImported(goodsCategory.orEmpty()), fanGoodsPrice = clipImported(goodsPrice.orEmpty()),
        fanGoodsMemo = clipImported(goodsMemo.orEmpty()), purchaseStore = clipImported(purchaseStore.orEmpty()),
        purchaseDate = purchaseDate.orEmpty(), receiveDate = receiveDate.orEmpty(), shippingDate = shippingDate.orEmpty(),
        quantity = qty, receivedDate = receivedDate.orEmpty()
    )

    fun toBetray(id: Int, genre: Int) = BetrayGoodsPurchaseHistEntity(
        goodsId = id, genreId = genre, goodsKind = goodsKind.orEmpty(), goodsSeries = clipImported(goodsSeries.orEmpty()),
        goodsChara = clipImported(goodsChara.orEmpty()), goodsCategory = clipImported(goodsCategory.orEmpty()),
        goodsPrice = clipImported(goodsPrice.orEmpty()), goodsMemo = clipImported(goodsMemo.orEmpty()),
        purchaseStore = clipImported(purchaseStore.orEmpty()), purchaseDate = purchaseDate.orEmpty(), receiveDate = receiveDate.orEmpty(),
        shippingDate = shippingDate.orEmpty(), quantity = qty, receivedDate = receivedDate.orEmpty()
    )

    companion object {
        /** [withUid] 가 false 면 굿즈 줄에 붙이는 기록이라 번호를 적지 않는다 */
        fun of(h: GoodsPurchaseHistEntity, withUid: Boolean = false) = PurchaseHistBackup(
            goodsUid = h.goodsUid.takeIf { withUid }, goodsSeries = h.goodsSeries, goodsChara = h.goodsChara,
            goodsCategory = h.goodsCategory, goodsPrice = h.goodsPrice, goodsMemo = h.goodsMemo,
            purchaseStore = h.purchaseStore, purchaseDate = h.purchaseDate, receiveDate = h.receiveDate,
            shippingDate = h.shippingDate, quantity = h.quantity, receivedDate = h.receivedDate
        )

        fun of(h: FanGoodsPurchaseHistEntity, withId: Boolean = false) = PurchaseHistBackup(
            goodsId = h.fanGoodsId.takeIf { withId }, goodsSeries = h.fanGoodsSeries, goodsChara = h.fanGoodsChara,
            goodsCategory = h.fanGoodsCategory, goodsPrice = h.fanGoodsPrice, goodsMemo = h.fanGoodsMemo,
            purchaseStore = h.purchaseStore, purchaseDate = h.purchaseDate, receiveDate = h.receiveDate,
            shippingDate = h.shippingDate, quantity = h.quantity, receivedDate = h.receivedDate
        )

        fun of(h: BetrayGoodsPurchaseHistEntity, withId: Boolean = false) = PurchaseHistBackup(
            goodsId = h.goodsId.takeIf { withId }, genreId = h.genreId.takeIf { withId }, goodsKind = h.goodsKind,
            goodsSeries = h.goodsSeries, goodsChara = h.goodsChara, goodsCategory = h.goodsCategory,
            goodsPrice = h.goodsPrice, goodsMemo = h.goodsMemo, purchaseStore = h.purchaseStore,
            purchaseDate = h.purchaseDate, receiveDate = h.receiveDate, shippingDate = h.shippingDate,
            quantity = h.quantity, receivedDate = h.receivedDate
        )

        /** 목록이 없는 줄(옛 백업)의 보유 굿즈 구매 정보를 받은 기록 한 줄로. 적힌 것이 없으면 null. */
        fun legacy(store: String?, purchaseDate: String?, receiveDate: String?, quantity: Int?): PurchaseHistBackup? {
            if (store.isNullOrEmpty() && purchaseDate.isNullOrEmpty() && receiveDate.isNullOrEmpty()) return null
            return PurchaseHistBackup(purchaseStore = store, purchaseDate = purchaseDate, receiveDate = receiveDate, quantity = quantity)
        }
    }
}

/** purchase_history.json: 굿즈가 없어진 받은 기록(공식은 굿즈 번호, 2차창작은 굿즈 정보만) */
data class OrphanHistoryBackup(
    val official: List<PurchaseHistBackup?>? = null,
    val fan: List<PurchaseHistBackup?>? = null
)

/** changed_goods.json: 변경된 굿즈 기록과 걸려 있던 구매. 칸 이름은 [ChangedGoodsEntity] 와 같다. */
data class ChangedGoodsBackup(
    val changedId: Int? = null,
    val changedTime: Long? = null,
    val oldSeries: String? = null,
    val oldChara: String? = null,
    val oldCategory: String? = null,
    val oldPrice: String? = null,
    val oldMemo: String? = null,
    val oldUrl: String? = null,
    val oldStatus: String? = null,
    val newSeries: String? = null,
    val newChara: String? = null,
    val newCategory: String? = null,
    val newPrice: String? = null,
    val newMemo: String? = null,
    val newUrl: String? = null,
    val changedDetail: String? = null,
    val oldQuantity: Int? = null,
    val isRestored: Boolean? = null,
    val statusKept: Boolean? = null,
    val newUid: Int? = null,
    val isChecked: Boolean? = null,
    val oldUid: Int? = null,
    /** 걸려 있던 구매(hist_error) */
    val purchases: List<ChangedPurchaseBackup?>? = null,
    val oldIsWish: Boolean? = null
) {
    data class ChangedPurchaseBackup(
        val purchaseStore: String? = null,
        val purchaseDate: String? = null,
        val receiveDate: String? = null,
        val shippingDate: String? = null,
        val quantity: Int? = null,
        val isReceived: Boolean? = null
    )

    fun toEntity() = ChangedGoodsEntity(
        changedId = changedId ?: 0, changedTime = changedTime ?: 0L,
        oldSeries = oldSeries.orEmpty(), oldChara = oldChara.orEmpty(), oldCategory = oldCategory.orEmpty(),
        oldPrice = oldPrice.orEmpty(), oldMemo = oldMemo.orEmpty(), oldUrl = oldUrl.orEmpty(), oldStatus = oldStatus.orEmpty(),
        newSeries = newSeries.orEmpty(), newChara = newChara.orEmpty(), newCategory = newCategory.orEmpty(),
        newPrice = newPrice.orEmpty(), newMemo = newMemo.orEmpty(), newUrl = newUrl.orEmpty(),
        changedDetail = changedDetail.orEmpty(), oldQuantity = (oldQuantity ?: 1).coerceAtLeast(1),
        isRestored = isRestored == true, statusKept = statusKept == true, newUid = newUid ?: 0,
        isChecked = isChecked == true, oldUid = oldUid ?: 0,
        // 이 칸이 없는 옛 백업은 상태로만 안다
        oldIsWish = oldIsWish ?: (oldStatus == com.example.wowagoodsproject.component.LEGACY_WISH_STATUS)
    )

    fun purchaseEntities(id: Int) = purchases.orEmpty().filterNotNull().map {
        PurchaseHistErrorEntity(
            changedId = id, purchaseStore = clipImported(it.purchaseStore.orEmpty()), purchaseDate = it.purchaseDate.orEmpty(),
            receiveDate = it.receiveDate.orEmpty(), shippingDate = it.shippingDate.orEmpty(),
            quantity = (it.quantity ?: 1).coerceAtLeast(1), isReceived = it.isReceived == true
        )
    }

    companion object {
        fun of(r: ChangedGoodsEntity, purchases: List<PurchaseHistErrorEntity>) = ChangedGoodsBackup(
            r.changedId, r.changedTime, r.oldSeries, r.oldChara, r.oldCategory, r.oldPrice, r.oldMemo, r.oldUrl, r.oldStatus,
            r.newSeries, r.newChara, r.newCategory, r.newPrice, r.newMemo, r.newUrl, r.changedDetail, r.oldQuantity,
            r.isRestored, r.statusKept, r.newUid, r.isChecked, r.oldUid,
            purchases.map { ChangedPurchaseBackup(it.purchaseStore, it.purchaseDate, it.receiveDate, it.shippingDate, it.quantity, it.isReceived) }
                .takeIf { it.isNotEmpty() },
            r.oldIsWish
        )
    }
}
