package com.example.wowagoodsproject.db.changed

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.GoodsStatus
import androidx.room.withTransaction
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.db.official.GoodsConnectEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.GoodsPurchaseEntity
import com.example.wowagoodsproject.db.official.GoodsPurchaseHistEntity
import com.example.wowagoodsproject.db.official.syncSetStatus
import com.example.wowagoodsproject.db.official.withStatus

/** 바뀐 뒤 굿즈의 내용 키. [com.example.wowagoodsproject.contentKey] 와 같은 형식이다. */
private val ChangedGoodsEntity.newContentKey get() = "$newSeries|$newChara|$newCategory|$newPrice|$newMemo"

/**
 * [findCurrentGoods] 와 같은 규칙으로, 미리 읽어 둔 굿즈 목록에서 찾는다(목록 화면용).
 * [byContent] 의 키는 시리즈|캐릭터|카테고리|가격|메모 이다.
 */
fun ChangedGoodsEntity.matchCurrentGoods(
    byUid: Map<Int, GoodsEntity>,
    byContent: Map<String, GoodsEntity>
): GoodsEntity? {
    if (newUid > 0) byUid[newUid]?.let { return it }
    if (isDeleted) return null
    return byContent[newContentKey]
}

/** 기록이 가리키는 지금의 굿즈. 번호로 먼저 찾아서, 그 뒤에 가격·메모가 또 바뀌었어도 찾는다. */
suspend fun ChangedGoodsEntity.findCurrentGoods(): GoodsEntity? {
    val dao = App.database.goodsDao()
    if (newUid > 0) dao.getByUid(newUid)?.let { return it }
    if (isDeleted) return null
    return dao.getByUniqueKey(
        series = newSeries,
        chara = newChara,
        category = newCategory,
        memo = newMemo,
        price = newPrice
    )
}

/** 보관해 둔 원래 상태를 대체된 굿즈에 다시 적용하고, 사용자에게 보여 줄 결과 문구를 돌려준다. */
suspend fun restoreChangedGoods(changedId: Int): String {
    val record = App.changedGoodsDatabase.changedGoodsDao().getById(changedId)
    if (record == null || !record.canRestore) return tr(R.string.restore_no_record)
    val target = record.findCurrentGoods() ?: return tr(R.string.restore_no_target)
    return connectChangedGoods(changedId, target.goodsUid)
}

private val connectMutex = Mutex()

/**
 * 사라진 굿즈의 상태와 걸려 있던 구매(hist_error)를 [targetUid] 굿즈로 옮긴다(3.6).
 * 대체 항목으로 되돌리기와, 사용자가 고른 다른 굿즈에 연결하기가 같이 쓴다.
 * - 보유였으면 보유·수량을 되돌린다. 위시였으면 위시 표시를 켠다.
 * - 구매예정은 그 굿즈의 구매예정으로(이미 보유한 굿즈면 추가 구매가 된다), 받은 구매는 받은 기록으로 옮긴다.
 * - 사라진 굿즈의 받은 기록도 그 굿즈로 옮긴다.
 */
suspend fun connectChangedGoods(changedId: Int, targetUid: Int): String = connectMutex.withLock {
    // 두 DB 에 나눠 쓰므로, 화면을 닫아 취소돼도 끝까지 쓴다(중간에 멈추면 구매가 두 번 옮겨질 수 있다)
    withContext(NonCancellable) { connectNow(changedId, targetUid) }
}

/** 옮기던 중 앱이 꺼진 연결을 마저 끝낸다. 굿즈 쪽은 이미 저장됐으므로 변경 기록에만 적는다. */
suspend fun finishInterruptedConnects() = connectMutex.withLock {
    withContext(NonCancellable) {
        App.database.goodsDao().allConnects().forEach { connectNow(it.changedId, it.targetUid) }
    }
}

private suspend fun connectNow(changedId: Int, targetUid: Int): String {
    val changedDao = App.changedGoodsDatabase.changedGoodsDao()
    val goodsDao = App.database.goodsDao()
    val record = changedDao.getById(changedId)
    if (record == null || !record.canConnect) {
        goodsDao.deleteConnect(changedId)
        return tr(R.string.restore_no_record)
    }
    goodsDao.connectOf(changedId)?.let { done ->
        // 굿즈 쪽은 지난번에 저장됐다. 다시 옮기면 구매가 겹치므로 표시만 마저 한다.
        // 그사이 굿즈가 또 사라졌으면 옮긴 구매는 그 굿즈의 새 변경 기록에 있다.
        markConnected(record, done.targetUid, goodsDao.getByUid(done.targetUid))
        return tr(R.string.restore_done)
    }
    val purchases = changedDao.purchasesOf(changedId)
    val wasWish = record.oldIsWish || record.oldStatus == com.example.wowagoodsproject.component.LEGACY_WISH_STATUS
    val chosen = App.database.withTransaction {
        val current = goodsDao.getByUid(targetUid) ?: return@withTransaction null
        val updated = current.let {
            val base = when {
                record.oldStatus == GoodsStatus.GOTTEN.name -> it.withStatus(GoodsStatus.GOTTEN.name).copy(goodsQuantity = maxOf(record.oldQuantity, if (it.isGotten) it.goodsQuantity else 0))
                // 이미 보유·구매예정인 굿즈는 그대로 두고 구매만 더한다
                it.status == GoodsStatus.GOTTEN || it.status == GoodsStatus.PENDING -> it
                else -> it.withStatus(GoodsStatus.NOT_GOTTEN.name)
            }
            base.copy(
                // 보유와 위시는 함께 켜질 수 없다
                goodsIsWish = !base.isGotten && (base.goodsIsWish || wasWish),
                goodsIsExcluded = base.goodsIsExcluded && !wasWish && purchases.none { p -> !p.isReceived }
            )
        }
        goodsDao.updateLinkedStatus(updated)
        val target = updated
        purchases.filter { !it.isReceived }.forEach {
            goodsDao.insertPurchase(GoodsPurchaseEntity(
                goodsUid = targetUid,
                purchaseStore = it.purchaseStore,
                purchaseDate = it.purchaseDate,
                receiveDate = it.receiveDate,
                shippingDate = it.shippingDate,
                quantity = it.quantity.coerceAtLeast(1)
            ))
        }
        purchases.filter { it.isReceived }.forEach {
            goodsDao.insertHist(GoodsPurchaseHistEntity(
                goodsUid = targetUid,
                goodsSeries = target.goodsSeries,
                goodsChara = target.goodsChara,
                goodsCategory = target.goodsCategory,
                goodsPrice = target.goodsPrice,
                goodsMemo = target.goodsMemo,
                purchaseStore = it.purchaseStore,
                purchaseDate = it.purchaseDate,
                receiveDate = it.receiveDate,
                shippingDate = it.shippingDate,
                quantity = it.quantity.coerceAtLeast(1)
            ))
        }
        goodsDao.moveHistOfRemoved(record.oldUid, targetUid)
        if (target.goodsCategory != CATEGORY_SET &&
            (target.goodsStatus != current.goodsStatus || target.goodsIsExcluded != current.goodsIsExcluded)
        ) goodsDao.syncSetStatus(target.goodsSeries, target.goodsMemo)
        goodsDao.insertConnect(GoodsConnectEntity(changedId, targetUid))
        target
    } ?: return tr(R.string.restore_no_target)
    markConnected(record, targetUid, chosen)
    return tr(R.string.restore_done)
}

/** 변경 기록에 연결됨을 적고, 옮기던 표시를 지운다. [target] 이 없으면 기록의 원래 값을 둔다. */
private suspend fun markConnected(record: ChangedGoodsEntity, targetUid: Int, target: GoodsEntity?) {
    val dao = App.changedGoodsDatabase.changedGoodsDao()
    App.changedGoodsDatabase.withTransaction {
        dao.deletePurchasesOf(record.changedId)
        dao.markConnected(
            record.changedId, targetUid,
            target?.goodsSeries ?: record.newSeries, target?.goodsChara ?: record.newChara,
            target?.goodsCategory ?: record.newCategory, target?.goodsPrice ?: record.newPrice,
            target?.goodsMemo ?: record.newMemo, target?.goodsUrl ?: record.newUrl
        )
    }
    App.database.goodsDao().deleteConnect(record.changedId)
}
