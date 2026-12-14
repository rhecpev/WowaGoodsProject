package com.example.wowagoodsproject.db

import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.betray.setStatus
import com.example.wowagoodsproject.db.betray.saveExtraPurchase
import com.example.wowagoodsproject.db.betray.setExtraQuantity
import com.example.wowagoodsproject.db.betray.receiveExtra
import com.example.wowagoodsproject.db.betray.cancelExtra
import com.example.wowagoodsproject.db.betray.setShipping
import com.example.wowagoodsproject.db.fan.saveExtraPurchase
import com.example.wowagoodsproject.db.fan.setExtraQuantity
import com.example.wowagoodsproject.db.fan.receiveExtra
import com.example.wowagoodsproject.db.fan.cancelExtra
import com.example.wowagoodsproject.db.fan.setShipping
import com.example.wowagoodsproject.db.official.saveExtraPurchase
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
    when (goods) {
        is GoodsEntity -> App.database.goodsDao().setStatus(goods.goodsUid, status)
        is FanGoodsEntity -> App.fanDatabase.fanGoodsDao().setStatus(goods.fanGoodsId, status)
        is BetrayGoodsEntity -> App.betrayDatabase.betrayDao().setStatus(goods.goodsId, status)
    }
}

/**
 * 위시 하트(목록·굿즈 상세·세트 창 공통): [goods] 의 위시 표시를 뒤집는다. 판단은 DB 의 최신 값으로 한다
 * (화면이 들고 있는 값이 옛 값이어도 두 번 눌러 같은 값이 되지 않게).
 */
fun toggleGoodsWish(goods: GoodsItem) {
    statusScope.launch {
        when (goods) {
            is GoodsEntity -> App.database.goodsDao().let { dao ->
                dao.getByUid(goods.goodsUid)?.let { dao.setWish(it.goodsUid, !it.goodsIsWish) }
            }
            is FanGoodsEntity -> App.fanDatabase.fanGoodsDao().let { dao ->
                dao.getById(goods.fanGoodsId)?.let { dao.setWish(it.fanGoodsId, !it.fanGoodsIsWish) }
            }
            is BetrayGoodsEntity -> App.betrayDatabase.betrayDao().let { dao ->
                dao.goodsById(goods.goodsId)?.let { dao.setWish(it.goodsId, !it.goodsIsWish) }
            }
        }
    }
}

/** 수집 안 함 버튼(굿즈 상세·세트 창): [goods] 의 수집 안 함 표시를 뒤집는다(미보유일 때만 켜진다). 판단은 DB 의 최신 값으로. */
fun toggleGoodsExcluded(goods: GoodsItem) {
    statusScope.launch {
        when (goods) {
            is GoodsEntity -> App.database.goodsDao().let { dao ->
                dao.getByUid(goods.goodsUid)?.let { dao.setExcluded(it.goodsUid, !it.goodsIsExcluded) }
            }
            is FanGoodsEntity -> App.fanDatabase.fanGoodsDao().let { dao ->
                dao.getById(goods.fanGoodsId)?.let { dao.setExcluded(it.fanGoodsId, !it.fanGoodsIsExcluded) }
            }
            is BetrayGoodsEntity -> App.betrayDatabase.betrayDao().let { dao ->
                dao.goodsById(goods.goodsId)?.let { dao.setExcluded(it.goodsId, !it.goodsIsExcluded) }
            }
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
    return when (goods) {
        is GoodsEntity -> com.example.wowagoodsproject.component.ExtraPurchase(
            goods.extraQuantity, goods.purchaseInfoOrEmpty(), goods.shippingDate,
            onSave = { run { official.saveExtraPurchase(goods.goodsUid, it) } },
            onQuantity = { run { official.setExtraQuantity(goods.goodsUid, it) } },
            onReceive = { run { official.receiveExtra(goods.goodsUid) } },
            onCancel = { run { official.cancelExtra(goods.goodsUid) } },
            onToggleShipping = { run { official.setShipping(goods.goodsUid, if (goods.shippingDate.isEmpty()) com.example.wowagoodsproject.component.todayDateString() else "") } }
        )
        is FanGoodsEntity -> com.example.wowagoodsproject.component.ExtraPurchase(
            goods.extraQuantity, goods.purchaseInfoOrEmpty(), goods.shippingDate,
            onSave = { run { fan.saveExtraPurchase(goods.fanGoodsId, it) } },
            onQuantity = { run { fan.setExtraQuantity(goods.fanGoodsId, it) } },
            onReceive = { run { fan.receiveExtra(goods.fanGoodsId) } },
            onCancel = { run { fan.cancelExtra(goods.fanGoodsId) } },
            onToggleShipping = { run { fan.setShipping(goods.fanGoodsId, if (goods.shippingDate.isEmpty()) com.example.wowagoodsproject.component.todayDateString() else "") } }
        )
        is BetrayGoodsEntity -> com.example.wowagoodsproject.component.ExtraPurchase(
            goods.extraQuantity, goods.purchaseInfoOrEmpty(), goods.shippingDate,
            onSave = { run { betray.saveExtraPurchase(goods.goodsId, it) } },
            onQuantity = { run { betray.setExtraQuantity(goods.goodsId, it) } },
            onReceive = { run { betray.receiveExtra(goods.goodsId) } },
            onCancel = { run { betray.cancelExtra(goods.goodsId) } },
            onToggleShipping = { run { betray.setShipping(goods.goodsId, if (goods.shippingDate.isEmpty()) com.example.wowagoodsproject.component.todayDateString() else "") } }
        )
        else -> null
    }
}

/** 추가 구매 중이면 그 구매 정보, 아니면 빈 값(보유 굿즈에 남은 예전 구매예정 때의 정보를 추가분 것으로 보이지 않게) */
private fun com.example.wowagoodsproject.component.GoodsItem.purchaseInfoOrEmpty() =
    if (extraQuantity > 0) com.example.wowagoodsproject.component.PurchaseInfo(purchaseStore, purchaseDate, receiveDate)
    else com.example.wowagoodsproject.component.PurchaseInfo()
