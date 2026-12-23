package com.example.wowagoodsproject.db

import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.betray.setStatus
import com.example.wowagoodsproject.db.betray.saveExtraPurchase
import com.example.wowagoodsproject.db.betray.finishOrder
import com.example.wowagoodsproject.db.betray.editOrder
import com.example.wowagoodsproject.db.betray.setExtraQuantity
import com.example.wowagoodsproject.db.betray.receiveExtra
import com.example.wowagoodsproject.db.betray.cancelExtra
import com.example.wowagoodsproject.db.betray.setShipping
import com.example.wowagoodsproject.db.fan.saveExtraPurchase
import com.example.wowagoodsproject.db.fan.finishOrder
import com.example.wowagoodsproject.db.fan.editOrder
import com.example.wowagoodsproject.db.fan.setExtraQuantity
import com.example.wowagoodsproject.db.fan.receiveExtra
import com.example.wowagoodsproject.db.fan.cancelExtra
import com.example.wowagoodsproject.db.fan.setShipping
import com.example.wowagoodsproject.db.official.saveExtraPurchase
import com.example.wowagoodsproject.db.official.finishOrder
import com.example.wowagoodsproject.db.official.editOrder
import com.example.wowagoodsproject.db.official.setExtraQuantity
import com.example.wowagoodsproject.db.official.receiveExtra
import com.example.wowagoodsproject.db.official.cancelExtra
import com.example.wowagoodsproject.db.official.setShipping
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.fan.setStatus
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.official.setStatus
import com.example.wowagoodsproject.db.official.setWish
import com.example.wowagoodsproject.db.fan.setWish
import com.example.wowagoodsproject.db.betray.setWish
import com.example.wowagoodsproject.db.official.setExcluded
import com.example.wowagoodsproject.db.fan.setExcluded
import com.example.wowagoodsproject.db.betray.setExcluded
import com.example.wowagoodsproject.db.official.savePending
import com.example.wowagoodsproject.db.official.setQuantity
import com.example.wowagoodsproject.db.fan.savePending
import com.example.wowagoodsproject.db.fan.setQuantity
import com.example.wowagoodsproject.db.betray.savePending
import com.example.wowagoodsproject.db.betray.setQuantity
import com.example.wowagoodsproject.db.fan.deleteWithImage
import com.example.wowagoodsproject.db.betray.deleteWithImage
import com.example.wowagoodsproject.component.PurchaseInfo
import com.example.wowagoodsproject.component.isPendingPurchase
import com.example.wowagoodsproject.component.todayDateString
import androidx.room.withTransaction
import com.example.wowagoodsproject.component.PurchaseInfoEdit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/*
 * 굿즈 상세의 상태 줄이 상태를 바로 적는 곳(3.6).
 * 공식·2차창작·배신 굿즈 어느 것이든 받아 맞는 DB 에 적는다. 쓰기 자체는 각 Writes 파일의 setStatus 를 거치므로
 * 최신 값 다시 읽기·세트 상태 맞추기·되돌리기 스낵바가 그대로 따라온다.
 * 상세 창을 닫아도 끝까지 적히게 화면 범위가 아닌 앱 범위에서 돈다.
 */

private val statusScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/** [goods] 의 상태를 [status] 로 바꾼다. */
fun setGoodsStatus(goods: GoodsItem, status: GoodsStatus) {
    statusScope.launch { writeGoodsStatus(goods, status) }
}

suspend fun writeGoodsStatus(goods: GoodsItem, status: GoodsStatus) {
    // 구매예정이 여러 줄인 굿즈를 '보유로' 바꾸면 화면에 보이던 그 줄을 받은 것이다
    val receiving = status == GoodsStatus.GOTTEN && goods.status == GoodsStatus.PENDING && goods.openPurchaseId != null
    when (goods) {
        is GoodsEntity -> App.database.goodsDao().let { dao ->
            if (receiving && dao.pendingOrder(goods.goodsPurchaseId) != null) dao.finishOrder(goods, status)
            else dao.setStatus(goods.goodsUid, status)
        }
        is FanGoodsEntity -> App.fanDatabase.fanGoodsDao().let { dao ->
            if (receiving && dao.pendingOrder(goods.fanGoodsPurchaseId) != null) dao.finishOrder(goods, status)
            else dao.setStatus(goods.fanGoodsId, status)
        }
        is BetrayGoodsEntity -> App.betrayDatabase.betrayDao().let { dao ->
            if (receiving && dao.pendingOrder(goods.goodsPurchaseId) != null) dao.finishOrder(goods, status)
            else dao.setStatus(goods.goodsId, status)
        }
    }
}

/** 화면이 보이고 있는 구매예정 줄의 번호. 없으면 null(DB 함수는 첫 줄을 쓴다) */
private val GoodsItem.openPurchaseId: Int?
    get() = when (this) {
        is GoodsEntity -> goodsPurchaseId
        is FanGoodsEntity -> fanGoodsPurchaseId
        is BetrayGoodsEntity -> goodsPurchaseId
        else -> 0
    }.takeIf { it != 0 }

/**
 * [goods] 의 최신 값을 읽어 [write] 를 부른다. 읽기와 쓰기를 한 트랜잭션으로 묶어,
 * 버튼을 빠르게 두 번 눌러도 둘째가 첫째의 결과를 보고 판단한다.
 */
private suspend fun withFresh(
    goods: GoodsItem,
    official: suspend (GoodsEntity) -> Unit,
    fan: suspend (FanGoodsEntity) -> Unit,
    betray: suspend (BetrayGoodsEntity) -> Unit
) {
    val order = goods.openPurchaseId
    when (goods) {
        is GoodsEntity -> App.database.withTransaction {
            val dao = App.database.goodsDao()
            (order?.let { dao.pendingOrder(it) } ?: dao.getByUid(goods.goodsUid))?.let { official(it) }
        }
        is FanGoodsEntity -> App.fanDatabase.withTransaction {
            val dao = App.fanDatabase.fanGoodsDao()
            (order?.let { dao.pendingOrder(it) } ?: dao.getById(goods.fanGoodsId))?.let { fan(it) }
        }
        is BetrayGoodsEntity -> App.betrayDatabase.withTransaction {
            val dao = App.betrayDatabase.betrayDao()
            (order?.let { dao.pendingOrder(it) } ?: dao.goodsById(goods.goodsId))?.let { betray(it) }
        }
    }
}

/**
 * 위시 하트(목록·굿즈 상세·세트 창 공통): [goods] 의 위시 표시를 뒤집는다. 판단은 DB 의 최신 값으로 한다
 * (화면이 들고 있는 값이 옛 값이어도 두 번 눌러 같은 값이 되지 않게).
 */
fun toggleGoodsWish(goods: GoodsItem) {
    statusScope.launch {
        withFresh(
            goods,
            { App.database.goodsDao().setWish(it.goodsUid, !it.goodsIsWish) },
            { App.fanDatabase.fanGoodsDao().setWish(it.fanGoodsId, !it.fanGoodsIsWish) },
            { App.betrayDatabase.betrayDao().setWish(it.goodsId, !it.goodsIsWish) }
        )
    }
}

/** 수집제외 버튼(굿즈 상세·세트 창): [goods] 의 수집제외 표시를 뒤집는다(미보유일 때만 켜진다). 판단은 DB 의 최신 값으로. */
fun toggleGoodsExcluded(goods: GoodsItem) {
    statusScope.launch {
        withFresh(
            goods,
            { App.database.goodsDao().setExcluded(it.goodsUid, !it.goodsIsExcluded) },
            { App.fanDatabase.fanGoodsDao().setExcluded(it.fanGoodsId, !it.fanGoodsIsExcluded) },
            { App.betrayDatabase.betrayDao().setExcluded(it.goodsId, !it.goodsIsExcluded) }
        )
    }
}

/** 구매예정으로 바꾸면서 구매 정보를 적는다. 이미 구매예정이면 화면에 보이던 그 줄의 정보만 고친다. */
fun saveGoodsPending(goods: GoodsItem, info: PurchaseInfo) {
    val order = goods.openPurchaseId.takeIf { goods.status == GoodsStatus.PENDING }
    val edit = PurchaseInfoEdit(info.purchaseStore, info.purchaseDate, info.receiveDate)
    statusScope.launch {
        when (goods) {
            is GoodsEntity -> App.database.goodsDao().let { dao ->
                if (order != null && dao.pendingOrder(order) != null) dao.editOrder(order, edit) else dao.savePending(goods.goodsUid, info)
            }
            is FanGoodsEntity -> App.fanDatabase.fanGoodsDao().let { dao ->
                if (order != null && dao.pendingOrder(order) != null) dao.editOrder(order, edit) else dao.savePending(goods.fanGoodsId, info)
            }
            is BetrayGoodsEntity -> App.betrayDatabase.betrayDao().let { dao ->
                if (order != null && dao.pendingOrder(order) != null) dao.editOrder(order, edit) else dao.savePending(goods.goodsId, info)
            }
        }
    }
}

fun setGoodsQuantity(goods: GoodsItem, quantity: Int) {
    // 구매예정의 수량은 구매 줄마다 따로다
    val order = goods.openPurchaseId.takeIf { goods.status == GoodsStatus.PENDING }
    statusScope.launch {
        when (goods) {
            is GoodsEntity -> App.database.goodsDao().setQuantity(goods.goodsUid, quantity, order)
            is FanGoodsEntity -> App.fanDatabase.fanGoodsDao().setQuantity(goods.fanGoodsId, quantity, order)
            is BetrayGoodsEntity -> App.betrayDatabase.betrayDao().setQuantity(goods.goodsId, quantity, order)
        }
    }
}

/** 배송 시작(오늘) ↔ 취소. 판단은 DB 의 최신 값으로 하고, 살 예정인 굿즈가 아니면 그대로 둔다. */
fun toggleGoodsShipping(goods: GoodsItem) {
    fun next(now: GoodsItem) = if (now.shippingDate.isEmpty()) todayDateString() else ""
    statusScope.launch {
        withFresh(
            goods,
            { if (it.isPendingPurchase) App.database.goodsDao().setShipping(it.goodsUid, next(it), purchaseId = it.openPurchaseId) },
            { if (it.isPendingPurchase) App.fanDatabase.fanGoodsDao().setShipping(it.fanGoodsId, next(it), purchaseId = it.openPurchaseId) },
            { if (it.isPendingPurchase) App.betrayDatabase.betrayDao().setShipping(it.goodsId, next(it), purchaseId = it.openPurchaseId) }
        )
    }
}

/** 직접 등록한 굿즈(2차창작·배신)를 사진과 함께 지운다. 공식 굿즈는 지우지 않는다. */
fun deleteUserGoods(goods: GoodsItem) {
    statusScope.launch {
        when (goods) {
            is FanGoodsEntity -> App.fanDatabase.fanGoodsDao().deleteWithImage(goods)
            is BetrayGoodsEntity -> App.betrayDatabase.betrayDao().deleteWithImage(goods)
        }
    }
}

/**
 * 굿즈 상세의 '추가 구매' 구역에 넘길 값과 동작(3.6). 보유가 아닌 굿즈는 null.
 * 쓰기는 각 Writes 파일의 saveExtraPurchase·setExtraQuantity·receiveExtra·cancelExtra 를 거친다.
 */
fun extraPurchaseOf(goods: com.example.wowagoodsproject.component.GoodsItem): com.example.wowagoodsproject.component.ExtraPurchase? {
    if (goods.status != GoodsStatus.GOTTEN) return null
    fun run(block: suspend () -> Unit) { statusScope.launch { block() } }
    val official = App.database.goodsDao()
    val fan = App.fanDatabase.fanGoodsDao()
    val betray = App.betrayDatabase.betrayDao()
    // 추가 구매가 여러 줄이면 화면에 보이는 그 줄만 바꾼다
    val order = goods.openPurchaseId
    return when (goods) {
        is GoodsEntity -> com.example.wowagoodsproject.component.ExtraPurchase(
            goods.extraQuantity, goods.purchaseInfoOrEmpty(), goods.shippingDate,
            onSave = { run { official.saveExtraPurchase(goods.goodsUid, it, order) } },
            onQuantity = { run { official.setExtraQuantity(goods.goodsUid, it, order) } },
            onReceive = { run { if (order != null) official.finishOrder(goods, GoodsStatus.GOTTEN) else official.receiveExtra(goods.goodsUid) } },
            onCancel = { run { official.cancelExtra(goods.goodsUid, order) } },
            onToggleShipping = { toggleGoodsShipping(goods) }
        )
        is FanGoodsEntity -> com.example.wowagoodsproject.component.ExtraPurchase(
            goods.extraQuantity, goods.purchaseInfoOrEmpty(), goods.shippingDate,
            onSave = { run { fan.saveExtraPurchase(goods.fanGoodsId, it, order) } },
            onQuantity = { run { fan.setExtraQuantity(goods.fanGoodsId, it, order) } },
            onReceive = { run { if (order != null) fan.finishOrder(goods, GoodsStatus.GOTTEN) else fan.receiveExtra(goods.fanGoodsId) } },
            onCancel = { run { fan.cancelExtra(goods.fanGoodsId, order) } },
            onToggleShipping = { toggleGoodsShipping(goods) }
        )
        is BetrayGoodsEntity -> com.example.wowagoodsproject.component.ExtraPurchase(
            goods.extraQuantity, goods.purchaseInfoOrEmpty(), goods.shippingDate,
            onSave = { run { betray.saveExtraPurchase(goods.goodsId, it, order) } },
            onQuantity = { run { betray.setExtraQuantity(goods.goodsId, it, order) } },
            onReceive = { run { if (order != null) betray.finishOrder(goods, GoodsStatus.GOTTEN) else betray.receiveExtra(goods.goodsId) } },
            onCancel = { run { betray.cancelExtra(goods.goodsId, order) } },
            onToggleShipping = { toggleGoodsShipping(goods) }
        )
        else -> null
    }
}

/** 추가 구매 중이면 그 구매 정보, 아니면 빈 값(보유 굿즈에 남은 예전 구매예정 때의 정보를 추가분 것으로 보이지 않게) */
private fun com.example.wowagoodsproject.component.GoodsItem.purchaseInfoOrEmpty() =
    if (extraQuantity > 0) com.example.wowagoodsproject.component.PurchaseInfo(purchaseStore, purchaseDate, receiveDate)
    else com.example.wowagoodsproject.component.PurchaseInfo()
