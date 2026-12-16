package com.example.wowagoodsproject.db.fan

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.todayDateString
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 2차창작 굿즈 읽기·쓰기. 공식 굿즈의 [com.example.wowagoodsproject.db.official.GoodsDao] 처럼
 * 읽을 때 첫 구매예정 줄을 조인하고, 쓸 때 굿즈 줄과 구매예정 줄로 나눈다.
 */
@Dao
abstract class FanGoodsDao {
    @Query("$FAN_GOODS_PENDING_ORDERS ORDER BY p.purchaseId")
    protected abstract fun joinedPendingOrders(): Flow<List<FanGoodsWithPurchase>>

    @Query("$FAN_GOODS_PENDING_ORDERS WHERE p.purchaseId = :purchaseId")
    protected abstract suspend fun joinedPendingOrder(purchaseId: Int): FanGoodsWithPurchase?

    fun pendingOrdersFlow(): Flow<List<FanGoodsEntity>> = joinedPendingOrders().map { rows -> rows.map { it.toEntity() } }

    suspend fun pendingOrder(purchaseId: Int): FanGoodsEntity? = joinedPendingOrder(purchaseId)?.toEntity()


    // ── 읽기 ─────────────────────────────────────────────────────────────

    @Query("$FAN_GOODS_WITH_PURCHASE ORDER BY g.fanGoodsReleaseDate DESC")
    protected abstract suspend fun joinedAll(): List<FanGoodsWithPurchase>

    @Query("$FAN_GOODS_WITH_PURCHASE ORDER BY g.fanGoodsReleaseDate DESC")
    protected abstract fun joinedAllFlow(): Flow<List<FanGoodsWithPurchase>>

    @Query("$FAN_GOODS_WITH_PURCHASE WHERE g.fanGoodsId = :id")
    protected abstract suspend fun joinedById(id: Int): FanGoodsWithPurchase?

    @Query("$FAN_GOODS_WITH_PURCHASE WHERE g.fanGoodsChara LIKE '%' || :chara || '%'")
    protected abstract suspend fun joinedByChara(chara: String): List<FanGoodsWithPurchase>

    open suspend fun getAll(): List<FanGoodsEntity> = joinedAll().map { it.toEntity() }

    /** 2차창작 굿즈가 바뀔 때마다(다른 화면·데이터 입력 포함) 새 목록을 보낸다. */
    open fun getAllFlow(): Flow<List<FanGoodsEntity>> = joinedAllFlow().map { list -> list.map { it.toEntity() } }

    open suspend fun getById(id: Int): FanGoodsEntity? = joinedById(id)?.toEntity()

    /** 글자 일부도 맞는다. 부르는 쪽에서 hasChara 로 한 번 더 거른다. 순서는 GoodsSort 가 정한다 */
    open suspend fun getByChara(chara: String): List<FanGoodsEntity> = joinedByChara(chara).map { it.toEntity() }

    /** 적힌 구입처만(구입처 추천). 구매예정과 받은 기록 모두에서, 겹치는 값도 그대로 */
    @Query("SELECT purchaseStore FROM tb_fan_goods_purchase WHERE purchaseStore != '' UNION ALL SELECT purchaseStore FROM tb_fan_goods_purchase_hist WHERE purchaseStore != ''")
    abstract suspend fun purchaseStores(): List<String>

    @Query("SELECT DISTINCT fanGoodsCategory FROM tb_fan_goods")
    abstract suspend fun getAllCategories(): List<String>

    @Query("SELECT DISTINCT fanGoodsCategory FROM tb_fan_goods WHERE fanGoodsCategory != ''")
    abstract suspend fun getFanCategories(): List<String>

    // ── 굿즈 줄 ──────────────────────────────────────────────────────────

    @Query("SELECT * FROM tb_fan_goods WHERE fanGoodsId = :id")
    protected abstract suspend fun rowById(id: Int): FanGoodsRow?

    @Insert
    protected abstract suspend fun insertRow(row: FanGoodsRow): Long

    @Update
    protected abstract suspend fun updateRow(row: FanGoodsRow)

    @Query("DELETE FROM tb_fan_goods WHERE fanGoodsId = :id")
    protected abstract suspend fun deleteRow(id: Int)

    // ── 구매예정·받은 기록 ────────────────────────────────────────────────

    @Query("SELECT * FROM tb_fan_goods_purchase WHERE fanGoodsId = :id ORDER BY purchaseId")
    abstract suspend fun purchasesOf(id: Int): List<FanGoodsPurchaseEntity>

    @Query("SELECT * FROM tb_fan_goods_purchase ORDER BY purchaseId")
    abstract suspend fun allPurchases(): List<FanGoodsPurchaseEntity>

    @Insert
    abstract suspend fun insertPurchase(purchase: FanGoodsPurchaseEntity): Long

    @Update
    protected abstract suspend fun updatePurchase(purchase: FanGoodsPurchaseEntity)

    @Query("DELETE FROM tb_fan_goods_purchase WHERE purchaseId = :purchaseId")
    protected abstract suspend fun deletePurchase(purchaseId: Int)

    @Query("SELECT EXISTS(SELECT 1 FROM tb_fan_goods_purchase WHERE purchaseId = :purchaseId)")
    protected abstract suspend fun purchaseExists(purchaseId: Int): Boolean

    @Query("SELECT * FROM tb_fan_goods_purchase_hist ORDER BY histId")
    abstract suspend fun allHist(): List<FanGoodsPurchaseHistEntity>

    @Query("SELECT * FROM tb_fan_goods_purchase_hist WHERE fanGoodsId = :id ORDER BY histId")
    abstract suspend fun histOf(id: Int): List<FanGoodsPurchaseHistEntity>

    @Insert
    abstract suspend fun insertHist(hist: FanGoodsPurchaseHistEntity): Long

    @Insert
    abstract suspend fun insertAllHist(hist: List<FanGoodsPurchaseHistEntity>)

    @Query("DELETE FROM tb_fan_goods_purchase_hist WHERE purchaseId = :purchaseId")
    protected abstract suspend fun deleteHistOfPurchase(purchaseId: Int)

    @Query("DELETE FROM tb_fan_goods_purchase_hist")
    abstract suspend fun deleteAllHist()

    // ── 쓰기 ─────────────────────────────────────────────────────────────

    /** 굿즈를 넣고 번호를 돌려준다. [FanGoodsEntity.fanGoodsId] 가 0 이면 새 번호를 받는다. */
    @Transaction
    open suspend fun insert(fanGoods: FanGoodsEntity): Long {
        val id = insertRow(fanGoods.toRow())
        fanGoods.wantedPurchase(id.toInt())?.let { insertPurchase(it.copy(purchaseId = reusablePurchaseId(it.purchaseId))) }
        return id
    }

    @Transaction
    open suspend fun insertAll(fanGoodsList: List<FanGoodsEntity>) {
        fanGoodsList.forEach { insert(it) }
    }

    @Transaction
    open suspend fun update(fanGoods: FanGoodsEntity, receive: Boolean? = null) {
        val before = rowById(fanGoods.fanGoodsId) ?: return
        val orders = purchasesOf(fanGoods.fanGoodsId)
        val order = if (fanGoods.fanGoodsPurchaseId == 0) orders.firstOrNull()
            else orders.find { it.purchaseId == fanGoods.fanGoodsPurchaseId }
        updateRow(fanGoods.toRow())
        val wanted = fanGoods.wantedPurchase()
        when {
            wanted != null && order == null -> insertPurchase(wanted.copy(purchaseId = reusablePurchaseId(wanted.purchaseId)))
            wanted != null && order != null -> {
                val next = wanted.copy(purchaseId = order.purchaseId)
                if (next != order) updatePurchase(next)
            }
            wanted == null && order != null -> {
                val received = receive ?: (before.fanGoodsStatus != GoodsStatus.GOTTEN.name && fanGoods.isGotten)
                if (received) insertHist(order.toHist(before, todayDateString()))
                deletePurchase(order.purchaseId)
            }
        }
    }

    @Transaction
    open suspend fun restoreStatus(before: FanGoodsEntity, after: FanGoodsEntity) {
        val current = rowById(before.fanGoodsId) ?: return
        val original = before.toRow()
        val restoreWish = before.status != GoodsStatus.GOTTEN &&
            (if (before.isWish != after.isWish) before.isWish else current.fanGoodsIsWish)
        updateRow(current.copy(
            fanGoodsStatus = original.fanGoodsStatus,
            fanGoodsIsGotten = original.fanGoodsIsGotten,
            fanGoodsQuantity = original.fanGoodsQuantity,
            // 상태를 바꾸며 꺼진 위시(보유가 되며 꺼짐)도 되돌린다
            fanGoodsIsWish = restoreWish,
            fanGoodsIsExcluded = original.fanGoodsStatus == GoodsStatus.NOT_GOTTEN.name && !restoreWish &&
                (if (before.isExcluded != after.isExcluded) original.fanGoodsIsExcluded else current.fanGoodsIsExcluded)
        ))
        val wanted = before.wantedPurchase()
        if (wanted != null) {
            if (purchaseExists(wanted.purchaseId)) updatePurchase(wanted)
            else insertPurchase(wanted.copy(purchaseId = reusablePurchaseId(wanted.purchaseId)))
        } else if (after.fanGoodsPurchaseId != 0) {
            deletePurchase(after.fanGoodsPurchaseId)
        }
    }

    private suspend fun reusablePurchaseId(id: Int): Int {
        if (id <= 0 || purchaseExists(id)) return 0
        deleteHistOfPurchase(id)
        return id
    }

    /** 굿즈를 지운다. 구매예정 줄은 함께 지워지고 받은 기록은 남는다. */
    @Transaction
    open suspend fun delete(fanGoods: FanGoodsEntity) {
        deleteRow(fanGoods.fanGoodsId)
    }

    /** 굿즈를 모두 지운다(구매예정 줄도 함께). 받은 기록은 불러오는 쪽이 따로 다룬다. */
    @Query("DELETE FROM tb_fan_goods")
    abstract suspend fun deleteAll()

    // ── 등록한 시리즈 ──
    @Query("SELECT * FROM tb_fan_series ORDER BY seriesNm")
    abstract fun seriesFlow(): Flow<List<FanSeriesEntity>>

    @Query("SELECT * FROM tb_fan_series ORDER BY seriesNm")
    abstract suspend fun allSeries(): List<FanSeriesEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertSeries(series: FanSeriesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAllSeries(series: List<FanSeriesEntity>)

    @Query("DELETE FROM tb_fan_series WHERE seriesNm = :seriesNm")
    abstract suspend fun deleteSeries(seriesNm: String)

    @Query("DELETE FROM tb_fan_series")
    abstract suspend fun deleteAllSeries()
}
