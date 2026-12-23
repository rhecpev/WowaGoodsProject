package com.example.wowagoodsproject.db.fan

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.PurchaseInfo
import com.example.wowagoodsproject.component.PurchaseInfoEdit
import com.example.wowagoodsproject.component.purchaseInfo
import com.example.wowagoodsproject.component.recordBeforeChange
import com.example.wowagoodsproject.component.undoableStatusChange

/*
 * 2차창작 굿즈를 바꾸는 작업은 모두 여기를 거친다.
 * 공식 굿즈(GoodsWrites.kt)와 같은 이유로, 화면이 들고 있던 값이 아니라
 * id 로 DB 의 최신 값을 다시 읽어 바꿀 칸만 고친 뒤 저장한다(트랜잭션 안에서).
 */

/**
 * 굿즈를 지우고, 다른 굿즈가 쓰지 않는 사진 파일도 지운다.
 * 사진은 앱 폴더에 굿즈마다 복사해 두므로 지우지 않으면 저장 공간에 계속 쌓인다.
 */
suspend fun FanGoodsDao.deleteWithImage(goods: FanGoodsEntity) {
    delete(goods)
    deleteUnusedImages(listOf(goods.fanGoodsImgPath))
}

/** [paths] 중 이제 어느 2차창작 굿즈도 쓰지 않는 사진 파일을 지운다. */
suspend fun FanGoodsDao.deleteUnusedImages(paths: Collection<String>) {
    val used = com.example.wowagoodsproject.db.allUsedImagePaths()
    withContext(Dispatchers.IO) {
        paths.filter { it.isNotEmpty() && it !in used }.forEach { File(it).delete() }
    }
}

/** 최신 값을 읽어 [change] 만 반영해 저장한다. 굿즈가 없어졌으면 null. */
suspend fun FanGoodsDao.modify(
    id: Int,
    receiveExtra: Boolean = false,
    purchaseId: Int? = null,
    change: (FanGoodsEntity) -> FanGoodsEntity
): FanGoodsEntity? =
    App.fanDatabase.withTransaction {
        val fresh = (if (purchaseId == null) getById(id) else pendingOrder(purchaseId)?.takeIf { it.fanGoodsId == id })
            ?: return@withTransaction null
        // 보유가 되면 위시는 꺼진다(보유와 위시는 함께 켜질 수 없다)
        val updated = change(fresh).let { if (it.status == GoodsStatus.GOTTEN && it.fanGoodsIsWish) it.copy(fanGoodsIsWish = false) else it }
        if (updated != fresh) {
            val receive = updated.status == GoodsStatus.GOTTEN && (fresh.status == GoodsStatus.PENDING || receiveExtra)
            update(updated, receive)
            val after = if (fresh.fanGoodsPurchaseId == 0 && updated.wantedPurchase() != null)
                updated.copy(fanGoodsPurchaseId = getById(id)?.fanGoodsPurchaseId ?: 0)
            else updated
            recordBeforeChange(fresh, after)
        }
        updated
    }

suspend fun FanGoodsDao.setStatus(id: Int, status: GoodsStatus, info: PurchaseInfo? = null) {
    undoableStatusChange(status, 1) {
        App.fanDatabase.withTransaction {
            modify(id) { fresh ->
                val changed = fresh.withStatus(status.name)
                if (info != null) changed.withPurchaseInfo(info) else changed
            }
            if (status == GoodsStatus.NOT_GOTTEN) clearRemainingOrders(id)
        }
    }
}

/** 보유 ↔ 미보유. 보유가 아니면(미보유·구매예정 등) 보유로 바꾼다. 판단도 최신 상태로 한다. */
suspend fun FanGoodsDao.toggleGotten(id: Int) {
    val current = getById(id) ?: return
    setStatus(id, if (current.status == GoodsStatus.GOTTEN) GoodsStatus.NOT_GOTTEN else GoodsStatus.GOTTEN)
}

/**
 * 미보유로 바꾼 굿즈에 남은 구매예정 줄을 모두 취소한다. 한 줄씩 [modify] 로 지워 되돌리기에도 모두 남는다.
 */
private suspend fun FanGoodsDao.clearRemainingOrders(id: Int) {
    repeat(purchasesOf(id).size) {
        modify(id) { it.withStatus(GoodsStatus.NOT_GOTTEN.name) }
    }
}

/** 구매예정 ↔ 미보유. 구매예정이 아니면 구매예정으로 바꾼다. */
suspend fun FanGoodsDao.togglePending(id: Int) {
    val current = getById(id) ?: return
    setStatus(id, if (current.status == GoodsStatus.PENDING) GoodsStatus.NOT_GOTTEN else GoodsStatus.PENDING)
}

/** 구매예정으로 바꾸면서(이미 구매예정이면 정보만) 구매 정보를 저장한다. */
suspend fun FanGoodsDao.savePending(id: Int, info: PurchaseInfo) = setStatus(id, GoodsStatus.PENDING, info)

suspend fun FanGoodsDao.setQuantity(id: Int, quantity: Int, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { it.copy(fanGoodsQuantity = quantity) }
}

/** 구매 정보 일부만 고친다. [edit] 에서 null 인 칸은 그대로 둔다. */
suspend fun FanGoodsDao.applyPurchaseInfo(id: Int, edit: PurchaseInfoEdit) {
    modify(id) { it.withPurchaseInfo(edit.applyTo(it.purchaseInfo)) }
}

/** 배송 시작일을 적는다(빈 문자열이면 취소). [onlyNotStarted] 면 이미 배송 중인 굿즈는 그대로 둔다. */
suspend fun FanGoodsDao.setShipping(id: Int, date: String, onlyNotStarted: Boolean = false, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { if (onlyNotStarted && it.fanGoodsShippingDate.isNotEmpty()) it else it.copy(fanGoodsShippingDate = date) }
}

/**
 * 여러 2차창작 굿즈의 상태를 한 번에 바꾼다(다중 선택 일괄 변경).
 * [edit] 는 구매예정으로 바꿀 때 입력한 구매 정보. 손대지 않은(null) 항목은 굿즈마다 기존 값을 둔다.
 */
suspend fun FanGoodsDao.applyStatus(ids: List<Int>, status: GoodsStatus, edit: PurchaseInfoEdit? = null) = undoableStatusChange(status, ids.size) {
    App.fanDatabase.withTransaction {
        ids.forEach { id ->
            modify(id) { fresh ->
                val changed = fresh.withStatus(status.name)
                if (edit != null) changed.withPurchaseInfo(edit.applyTo(fresh.purchaseInfo)) else changed
            }
            if (status == GoodsStatus.NOT_GOTTEN) clearRemainingOrders(id)
        }
    }
}

// ----- 추가 구매(3.6): 규칙은 공식 굿즈(GoodsWrites.kt)와 같다 -----

suspend fun FanGoodsDao.saveExtraPurchase(id: Int, info: PurchaseInfo, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) {
        if (it.status != GoodsStatus.GOTTEN) it
        else it.withPurchaseInfo(info).copy(fanGoodsExtraQuantity = it.fanGoodsExtraQuantity.coerceAtLeast(1))
    }
}

suspend fun FanGoodsDao.setExtraQuantity(id: Int, quantity: Int, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { if (it.fanGoodsExtraQuantity > 0) it.copy(fanGoodsExtraQuantity = quantity.coerceIn(1, com.example.wowagoodsproject.component.MAX_GOODS_QUANTITY)) else it }
}

suspend fun FanGoodsDao.finishOrder(order: FanGoodsEntity, status: GoodsStatus) {
    undoableStatusChange(status, 1) {
        App.fanDatabase.withTransaction {
            val updated = modify(order.fanGoodsId, receiveExtra = status == GoodsStatus.GOTTEN, purchaseId = order.fanGoodsPurchaseId) { fresh ->
                if (!fresh.isGotten) fresh.withStatus(status.name)
                else fresh.copy(
                    fanGoodsQuantity = if (status == GoodsStatus.GOTTEN)
                        (fresh.quantity + fresh.extraQuantity).coerceAtMost(com.example.wowagoodsproject.component.MAX_GOODS_QUANTITY)
                    else fresh.quantity,
                    fanGoodsExtraQuantity = 0,
                    fanGoodsShippingDate = ""
                )
            }
        }
    }
}

suspend fun FanGoodsDao.editOrder(purchaseId: Int, edit: PurchaseInfoEdit) {
    val order = pendingOrder(purchaseId) ?: return
    modify(order.fanGoodsId, purchaseId = purchaseId) { it.withPurchaseInfo(edit.applyTo(it.purchaseInfo)) }
}

suspend fun FanGoodsDao.shipOrder(purchaseId: Int, date: String, onlyNotStarted: Boolean = false) {
    val order = pendingOrder(purchaseId) ?: return
    modify(order.fanGoodsId, purchaseId = purchaseId) {
        if (onlyNotStarted && it.shippingDate.isNotEmpty()) it else it.copy(fanGoodsShippingDate = date)
    }
}

suspend fun FanGoodsDao.receiveExtra(id: Int) {
    val goods = getById(id)?.takeIf { it.extraQuantity > 0 } ?: return
    finishOrder(goods, GoodsStatus.GOTTEN)
}

suspend fun FanGoodsDao.cancelExtra(id: Int, purchaseId: Int? = null) {
    modify(id, purchaseId = purchaseId) { if (it.fanGoodsExtraQuantity <= 0) it else it.copy(fanGoodsExtraQuantity = 0, fanGoodsShippingDate = "") }
}

/** 위시 표시를 켜거나 끈다(상태·수량·구매 정보는 그대로). 켜면 수집제외는 풀린다. 보유 굿즈에는 켤 수 없다. */
suspend fun FanGoodsDao.setWish(id: Int, on: Boolean) {
    modify(id) { if (on && it.status == GoodsStatus.GOTTEN) it else it.copy(fanGoodsIsWish = on, fanGoodsIsExcluded = it.fanGoodsIsExcluded && !on) }
}

/** 수집제외 표시를 켜거나 끈다. 미보유 굿즈에만 켤 수 있고(아니면 그대로), 켜면 위시는 꺼진다. */
suspend fun FanGoodsDao.setExcluded(id: Int, on: Boolean) {
    modify(id) {
        if (on && it.status != GoodsStatus.NOT_GOTTEN) it
        else it.copy(fanGoodsIsExcluded = on, fanGoodsIsWish = it.fanGoodsIsWish && !on)
    }
}
