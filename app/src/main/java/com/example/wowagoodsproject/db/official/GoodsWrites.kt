package com.example.wowagoodsproject.db.official

import androidx.room.withTransaction
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.MAX_GOODS_QUANTITY
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.PurchaseInfo
import com.example.wowagoodsproject.component.PurchaseInfoEdit
import com.example.wowagoodsproject.component.purchaseInfo
import com.example.wowagoodsproject.component.recordBeforeChange
import com.example.wowagoodsproject.component.undoableStatusChange

/*
 * 공식 굿즈를 바꾸는 작업은 모두 여기를 거친다.
 *
 * 화면이 들고 있는 굿즈 값은 다른 탭·데이터 입력·백그라운드 업데이트 뒤에 옛 값일 수 있다.
 * 그 값을 통째로 저장하면 그사이 바뀐 수량·구매 정보가 옛 값으로 되돌아가므로,
 * 항상 id 로 DB 의 최신 값을 다시 읽어 바꿀 칸만 고친 뒤 저장한다(트랜잭션 안에서).
 */

/** 최신 값을 읽어 [change] 만 반영해 저장한다. 굿즈가 없어졌으면 null. */
suspend fun GoodsDao.modify(
    id: Int,
    receiveExtra: Boolean = false,
    purchaseId: Int? = null,
    change: (GoodsEntity) -> GoodsEntity
): GoodsEntity? =
    App.database.withTransaction {
        val fresh = (if (purchaseId == null) getByUid(id) else pendingOrder(purchaseId)?.takeIf { it.goodsUid == id })
            ?: return@withTransaction null
        // 보유가 되면 위시는 꺼진다(보유와 위시는 함께 켜질 수 없다)
        val updated = change(fresh).let { if (it.status == GoodsStatus.GOTTEN && it.goodsIsWish) it.copy(goodsIsWish = false) else it }
        if (updated != fresh) {
            val receive = updated.status == GoodsStatus.GOTTEN && (fresh.status == GoodsStatus.PENDING || receiveExtra)
            update(updated, receive)
            val after = if (fresh.goodsPurchaseId == 0 && updated.wantedPurchase() != null)
                updated.copy(goodsPurchaseId = getByUid(id)?.goodsPurchaseId ?: 0)
            else updated
            recordBeforeChange(fresh, after)
        }
        updated
    }

/**
 * 세트 굿즈의 보유 상태를 구성품에 맞춘다(수집제외를 뺀 구성품이 모두 보유면 보유, 아니면 미보유).
 */
internal suspend fun GoodsDao.syncSetStatus(series: String, memo: String) {
    if (memo.isEmpty()) return
    val allGoods = getBySeries(series)
    val set = allGoods.find { it.goodsCategory == CATEGORY_SET && it.goodsMemo == memo } ?: return
    val counted = allGoods
        .filter { it.goodsCategory != CATEGORY_SET && it.goodsMemo == memo && !it.goodsIsExcluded }
    val allGotten = counted.isNotEmpty() && counted.all { it.goodsStatus == GoodsStatus.GOTTEN.name }
    modify(set.goodsUid) {
        when {
            allGotten -> it.withStatus(GoodsStatus.GOTTEN.name)
            else -> it.withStatus(GoodsStatus.NOT_GOTTEN.name)
        }
    }
}

/**
 * '보유' 세트에 보유하지 않은 구성품(수집제외는 뺌)이 있으면 세트를 미보유로 바꾼다.
 * 바꿨으면 세트와 없는 구성품을, 바꿀 것이 없으면 null 을 돌려준다.
 */
internal suspend fun GoodsDao.openIncompleteSet(series: String, memo: String): Pair<GoodsEntity, List<GoodsEntity>>? {
    val same = getBySeries(series).filter { it.goodsMemo == memo }
    val set = same.find { it.goodsCategory == CATEGORY_SET }?.takeIf { it.goodsStatus == GoodsStatus.GOTTEN.name } ?: return null
    val missing = same.filter { it.goodsCategory != CATEGORY_SET && !it.goodsIsExcluded && it.goodsStatus != GoodsStatus.GOTTEN.name }
    if (missing.isEmpty()) return null
    syncSetStatus(series, memo)
    return set to missing
}

/** 상태를 [status] 로 바꾸고, 구성품이면 세트 상태도 맞춘다. [info] 가 있으면 구매 정보도 적는다. */
suspend fun GoodsDao.setStatus(id: Int, status: GoodsStatus, info: PurchaseInfo? = null) = undoableStatusChange(status, 1) {
    App.database.withTransaction {
        val updated = modify(id) { fresh ->
            val changed = fresh.withStatus(status.name)
            if (info != null) changed.withPurchaseInfo(info) else changed
        } ?: return@withTransaction
        if (status == GoodsStatus.NOT_GOTTEN) clearRemainingOrders(id)
        if (updated.goodsCategory != CATEGORY_SET) syncSetStatus(updated.goodsSeries, updated.goodsMemo)
    }
}

/** 보유 ↔ 미보유. 보유가 아니면(미보유·구매예정) 보유로 바꾼다. 판단도 최신 상태로 한다. */
suspend fun GoodsDao.toggleGotten(id: Int) {
    val current = getByUid(id) ?: return
    setStatus(id, if (current.status == GoodsStatus.GOTTEN) GoodsStatus.NOT_GOTTEN else GoodsStatus.GOTTEN)
}

/**
 * 미보유로 바꾼 굿즈에 남은 구매예정 줄을 모두 취소한다. 한 줄씩 [modify] 로 지워 되돌리기에도 모두 남는다.
 */
private suspend fun GoodsDao.clearRemainingOrders(id: Int) {
    repeat(purchasesOf(id).size) {
        modify(id) { it.withStatus(GoodsStatus.NOT_GOTTEN.name) }
    }
}

/** 구매예정 ↔ 미보유. 구매예정이 아니면 구매예정으로 바꾼다. */
suspend fun GoodsDao.togglePending(id: Int) {
    val current = getByUid(id) ?: return
    setStatus(id, if (current.status == GoodsStatus.PENDING) GoodsStatus.NOT_GOTTEN else GoodsStatus.PENDING)
}

/** 구매예정으로 바꾸면서(이미 구매예정이면 정보만) 구매 정보를 저장한다. */
suspend fun GoodsDao.savePending(id: Int, info: PurchaseInfo) = setStatus(id, GoodsStatus.PENDING, info)

/** [purchaseId] 를 넘기면 여러 구매예정 중 그 줄만 고친다(아래 함수들도 같다). null 이면 첫 줄 */
suspend fun GoodsDao.setQuantity(id: Int, quantity: Int, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { it.copy(goodsQuantity = quantity) }
}

/** 구매 정보 일부만 고친다. [edit] 에서 null 인 칸은 그대로 둔다. */
suspend fun GoodsDao.applyPurchaseInfo(id: Int, edit: PurchaseInfoEdit) {
    modify(id) { it.withPurchaseInfo(edit.applyTo(it.purchaseInfo)) }
}

/** 배송 시작일을 적는다(빈 문자열이면 취소). [onlyNotStarted] 면 이미 배송 중인 굿즈는 그대로 둔다. */
suspend fun GoodsDao.setShipping(id: Int, date: String, onlyNotStarted: Boolean = false, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { if (onlyNotStarted && it.goodsShippingDate.isNotEmpty()) it else it.copy(goodsShippingDate = date) }
}

/** 세트 구성품 + 세트 자신을 한 번에 같은 상태로 바꾼다. [info] 가 있으면 구성품에 구매 정보도 적는다. */
suspend fun GoodsDao.bulkSetStatus(setId: Int, status: GoodsStatus, info: PurchaseInfo? = null) = undoableStatusChange(status, 1) {
    App.database.withTransaction {
        val set = getByUid(setId) ?: return@withTransaction
        getBySeries(set.goodsSeries)
            .filter { it.goodsCategory != CATEGORY_SET && it.goodsMemo == set.goodsMemo }
            .forEach { comp ->
                modify(comp.goodsUid) {
                    val changed = it.withStatus(status.name)
                    if (info != null) changed.withPurchaseInfo(info) else changed
                }
                if (status == GoodsStatus.NOT_GOTTEN) clearRemainingOrders(comp.goodsUid)
            }
        modify(set.goodsUid) { it.withStatus(status.name) }
        if (status == GoodsStatus.NOT_GOTTEN) clearRemainingOrders(set.goodsUid)
    }
}

/**
 * 여러 굿즈의 상태를 한 번에 바꾼다(다중 선택 일괄 변경).
 * 세트 굿즈를 고르면 구성품도 같은 상태로 바꾸고, 구성품만 바뀐 세트는 구성품에 맞춰 보유 상태를 다시 계산한다.
 * [edit] 는 구매예정으로 바꿀 때 입력한 구매 정보. 손대지 않은(null) 항목은 굿즈마다 기존 값을 둔다.
 */
suspend fun GoodsDao.applyStatus(ids: List<Int>, status: GoodsStatus, edit: PurchaseInfoEdit? = null) = undoableStatusChange(status, ids.size) {
    App.database.withTransaction {
        val change: (GoodsEntity) -> GoodsEntity = { fresh ->
            val changed = fresh.withStatus(status.name)
            if (edit != null) changed.withPurchaseInfo(edit.applyTo(fresh.purchaseInfo)) else changed
        }
        val targets = ids.mapNotNull { getByUid(it) }
        val done = mutableSetOf<Int>()

        val explicitSets = targets.filter { it.goodsCategory == CATEGORY_SET }
        explicitSets.forEach { set ->
            getBySeries(set.goodsSeries)
                .filter { it.goodsCategory != CATEGORY_SET && it.goodsMemo == set.goodsMemo }
                .forEach { comp -> if (done.add(comp.goodsUid)) modify(comp.goodsUid, change = change) }
            if (done.add(set.goodsUid)) modify(set.goodsUid, change = change)
        }

        val touchedSetKeys = mutableSetOf<Pair<String, String>>()
        targets.filter { it.goodsCategory != CATEGORY_SET }.forEach { goods ->
            if (done.add(goods.goodsUid)) modify(goods.goodsUid, change = change)
            if (goods.goodsMemo.isNotEmpty()) touchedSetKeys += goods.goodsSeries to goods.goodsMemo
        }

        if (status == GoodsStatus.NOT_GOTTEN) done.forEach { clearRemainingOrders(it) }

        // 직접 고른 세트는 위에서 이미 맞췄으니 건너뛴다.
        val explicitKeys = explicitSets.map { it.goodsSeries to it.goodsMemo }.toSet()
        (touchedSetKeys - explicitKeys).forEach { (series, memo) -> syncSetStatus(series, memo) }
    }
}

// ----- 추가 구매(3.6): 보유 굿즈를 더 사기로 한 것 -----

/** 보유 굿즈의 추가 구매를 시작하거나(수량 1) 구매 정보를 고친다. 보유가 아니면 아무것도 하지 않는다. */
suspend fun GoodsDao.saveExtraPurchase(id: Int, info: PurchaseInfo, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) {
        if (it.status != GoodsStatus.GOTTEN) it
        else it.withPurchaseInfo(info).copy(goodsExtraQuantity = it.goodsExtraQuantity.coerceAtLeast(1))
    }
}

suspend fun GoodsDao.setExtraQuantity(id: Int, quantity: Int, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { if (it.goodsExtraQuantity > 0) it.copy(goodsExtraQuantity = quantity.coerceIn(1, MAX_GOODS_QUANTITY)) else it }
}

/** 추가분을 받았다: 보유 수량에 더하고 추가 구매를 끝낸다. */
suspend fun GoodsDao.finishOrder(order: GoodsEntity, status: GoodsStatus) {
    undoableStatusChange(status, 1) {
        App.database.withTransaction {
            val updated = modify(order.goodsUid, receiveExtra = status == GoodsStatus.GOTTEN, purchaseId = order.goodsPurchaseId) { fresh ->
                if (!fresh.isGotten) fresh.withStatus(status.name)
                else fresh.copy(
                    goodsQuantity = if (status == GoodsStatus.GOTTEN)
                        (fresh.quantity + fresh.extraQuantity).coerceAtMost(com.example.wowagoodsproject.component.MAX_GOODS_QUANTITY)
                    else fresh.quantity,
                    goodsExtraQuantity = 0,
                    goodsShippingDate = ""
                )
            } ?: return@withTransaction
            if (updated.goodsCategory != CATEGORY_SET) syncSetStatus(updated.goodsSeries, updated.goodsMemo)
        }
    }
}

suspend fun GoodsDao.editOrder(purchaseId: Int, edit: PurchaseInfoEdit) {
    val order = pendingOrder(purchaseId) ?: return
    modify(order.goodsUid, purchaseId = purchaseId) { it.withPurchaseInfo(edit.applyTo(it.purchaseInfo)) }
}

suspend fun GoodsDao.shipOrder(purchaseId: Int, date: String, onlyNotStarted: Boolean = false) {
    val order = pendingOrder(purchaseId) ?: return
    modify(order.goodsUid, purchaseId = purchaseId) {
        if (onlyNotStarted && it.shippingDate.isNotEmpty()) it else it.copy(goodsShippingDate = date)
    }
}

suspend fun GoodsDao.receiveExtra(id: Int) {
    val goods = getByUid(id)?.takeIf { it.extraQuantity > 0 } ?: return
    finishOrder(goods, GoodsStatus.GOTTEN)
}

/** 추가 구매를 취소한다(보유는 그대로). */
suspend fun GoodsDao.cancelExtra(id: Int, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { if (it.goodsExtraQuantity <= 0) it else it.copy(goodsExtraQuantity = 0, goodsShippingDate = "") }
}

/** 위시 표시를 켜거나 끈다(상태·수량·구매 정보는 그대로). 켜면 수집제외는 풀린다. 보유 굿즈에는 켤 수 없다. */
suspend fun GoodsDao.setWish(id: Int, on: Boolean) {
    App.database.withTransaction {
        val before = getByUid(id) ?: return@withTransaction
        val updated = modify(id) { if (on && it.status == GoodsStatus.GOTTEN) it else it.copy(goodsIsWish = on, goodsIsExcluded = it.goodsIsExcluded && !on) } ?: return@withTransaction
        // 구성품의 수집제외가 풀렸을 때만 세트 보유 판단을 다시 한다(위시만 바뀐 것은 세트와 상관없다)
        if (before.goodsIsExcluded != updated.goodsIsExcluded && updated.goodsCategory != CATEGORY_SET)
            syncSetStatus(updated.goodsSeries, updated.goodsMemo)
    }
}

/**
 * 수집제외 표시를 켜거나 끈다. 미보유 굿즈에만 켤 수 있고(아니면 그대로), 켜면 위시는 꺼진다.
 * 구성품이면 세트 보유 판단(수집제외 구성품은 빼고 모두 보유면 보유)도 다시 한다.
 */
suspend fun GoodsDao.setExcluded(id: Int, on: Boolean) {
    App.database.withTransaction {
        val before = getByUid(id) ?: return@withTransaction
        val updated = modify(id) {
            if (on && it.status != GoodsStatus.NOT_GOTTEN) it
            else it.copy(goodsIsExcluded = on, goodsIsWish = it.goodsIsWish && !on)
        } ?: return@withTransaction
        if (before.goodsIsExcluded != updated.goodsIsExcluded && updated.goodsCategory != CATEGORY_SET)
            syncSetStatus(updated.goodsSeries, updated.goodsMemo)
    }
}
