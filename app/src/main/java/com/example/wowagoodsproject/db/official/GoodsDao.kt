package com.example.wowagoodsproject.db.official

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.todayDateString
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/**
 * 공식 굿즈 읽기·쓰기. 읽을 때는 굿즈 줄에 첫 구매예정 줄을 조인해 [GoodsEntity] 로 돌려주고,
 * 쓸 때는 [GoodsEntity] 를 굿즈 줄과 구매예정 줄로 나눠 적는다([save]).
 */
@Dao
abstract class GoodsDao(private val database: GoodsDatabase) {
    @Query("$GOODS_PENDING_ORDERS ORDER BY p.purchaseId")
    protected abstract fun joinedPendingOrders(): Flow<List<GoodsWithPurchase>>

    @Query("$GOODS_PENDING_ORDERS WHERE p.purchaseId = :purchaseId")
    protected abstract suspend fun joinedPendingOrder(purchaseId: Int): GoodsWithPurchase?

    fun pendingOrdersFlow(): Flow<List<GoodsEntity>> = joinedPendingOrders().map { rows -> rows.map { it.toEntity() } }

    suspend fun pendingOrder(purchaseId: Int): GoodsEntity? = joinedPendingOrder(purchaseId)?.toEntity()


    // ── 읽기 ─────────────────────────────────────────────────────────────

    @Query("$GOODS_WITH_PURCHASE ORDER BY g.goodsReleaseDate DESC")
    protected abstract suspend fun joinedAll(): List<GoodsWithPurchase>

    @Query("$GOODS_WITH_PURCHASE ORDER BY g.goodsReleaseDate DESC")
    protected abstract fun joinedAllFlow(): Flow<List<GoodsWithPurchase>>

    @Query("$GOODS_WITH_PURCHASE WHERE g.goodsSeries IN (:series) ORDER BY g.goodsReleaseDate DESC")
    protected abstract suspend fun joinedBySeriesIn(series: List<String>): List<GoodsWithPurchase>

    @Query("$GOODS_WITH_PURCHASE WHERE g.goodsSeries = :series ORDER BY g.goodsReleaseDate DESC")
    protected abstract suspend fun joinedBySeries(series: String): List<GoodsWithPurchase>

    @Query("$GOODS_WITH_PURCHASE WHERE g.goodsUid = :uid")
    protected abstract suspend fun joinedByUid(uid: Int): GoodsWithPurchase?

    @Query("$GOODS_WITH_PURCHASE WHERE g.goodsSeries = :series AND g.goodsChara = :chara AND g.goodsCategory = :category AND g.goodsMemo = :memo AND g.goodsPrice = :price LIMIT 1")
    protected abstract suspend fun joinedByUniqueKey(series: String, chara: String, category: String, memo: String, price: String): GoodsWithPurchase?

    /** 글자 일부도 맞는다("양양" → "양양현령"). 부르는 쪽에서 hasChara 로 한 번 더 거른다. */
    @Query("$GOODS_WITH_PURCHASE WHERE g.goodsChara LIKE '%' || :chara || '%'")
    protected abstract suspend fun joinedByChara(chara: String): List<GoodsWithPurchase>

    open suspend fun getAll(): List<GoodsEntity> = joinedAll().map { it.toEntity() }

    /**
     * 전체 굿즈 흐름은 한 번만 읽어 나눠 쓴다. 앱을 켜면 홈·공식·캐릭터·마이페이지·검색·번역이 한꺼번에 구독하는데,
     * 따로 읽으면 굿즈 수천 개 조인 쿼리가 여러 번 겹쳐 돌아 첫 화면이 몇 초 늦게 채워졌다.
     * 마지막 구독이 끝나고 5초 뒤에 쿼리를 멈추고 들고 있던 값도 버린다(다시 구독하면 옛 값 없이 새로 읽는다).
     */
    private val sharedAll: Flow<List<GoodsEntity>> by lazy {
        joinedAllFlow()
            .map { list -> list.map { it.toEntity() } }
            .flowOn(Dispatchers.Default)
            .shareIn(database.sharingScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)
    }

    open fun getAllFlow(): Flow<List<GoodsEntity>> = sharedAll

    /** 여러 시리즈의 굿즈를 한 번에(시리즈마다 따로 읽지 않게). 인자는 999개까지라 부르는 쪽이 나눠 부른다 */
    open suspend fun getBySeriesIn(series: List<String>): List<GoodsEntity> = joinedBySeriesIn(series).map { it.toEntity() }

    open suspend fun getBySeries(series: String): List<GoodsEntity> = joinedBySeries(series).map { it.toEntity() }

    open suspend fun getByUid(uid: Int): GoodsEntity? = joinedByUid(uid)?.toEntity()

    open suspend fun getByUniqueKey(series: String, chara: String, category: String, memo: String = "", price: String = ""): GoodsEntity? =
        joinedByUniqueKey(series, chara, category, memo, price)?.toEntity()

    /** 순서는 GoodsSort 가 정한다 */
    open suspend fun getByChara(chara: String): List<GoodsEntity> = joinedByChara(chara).map { it.toEntity() }

    @Query("SELECT COUNT(*) FROM tb_goods")
    abstract suspend fun count(): Int

    @Query("SELECT DISTINCT goodsCategory FROM tb_goods WHERE goodsCategory != ''")
    abstract suspend fun getAllCategories(): List<String>

    /** 적힌 구입처만(구입처 추천). 구매예정과 받은 기록 모두에서, 많이 쓴 순으로 세려고 겹치는 값도 그대로 */
    @Query("SELECT purchaseStore FROM tb_goods_purchase WHERE purchaseStore != '' UNION ALL SELECT purchaseStore FROM tb_goods_purchase_hist WHERE purchaseStore != ''")
    abstract suspend fun purchaseStores(): List<String>

    // ── 굿즈 줄 ──────────────────────────────────────────────────────────

    @Query("SELECT * FROM tb_goods WHERE goodsUid = :uid")
    protected abstract suspend fun rowByUid(uid: Int): GoodsRow?

    @Insert
    protected abstract suspend fun insertRow(row: GoodsRow)

    @Update
    protected abstract suspend fun updateRow(row: GoodsRow)

    @Query("DELETE FROM tb_goods WHERE goodsUid = :uid")
    protected abstract suspend fun deleteRow(uid: Int)

    /** 고른 언어의 표시용 값을 채운다([com.example.wowagoodsproject.i18n.GoodsTr]). 원래 칸·사용자 칸은 건드리지 않는다. */
    @Query("UPDATE tb_goods SET goodsCategoryTr = :category, goodsMemoTr = :memo, goodsPriceTr = :price, goodsSearch = :search WHERE goodsUid = :uid")
    abstract suspend fun setTr(uid: Int, category: String, memo: String, price: String, search: String)

    /** 번역 칸을 모두 비운다(언어를 바꿀 때 새 언어로 다시 채우기 전에) */
    @Query("UPDATE tb_goods SET goodsCategoryTr = '', goodsMemoTr = '', goodsPriceTr = '', goodsSearch = ''")
    abstract suspend fun clearTr()

    /**
     * 기본 키(굿즈 번호)를 바꾼다. 임시 번호였던 옛 굿즈가 업데이트에서 진짜 번호를 받을 때와,
     * 원본에서 번호가 바뀐 같은 굿즈를 내용으로 찾았을 때 쓴다. [new] 는 다른 줄이 쓰고 있지 않아야 한다.
     * 구매예정 줄은 외래 키로 따라오고, 받은 기록은 여기서 함께 옮긴다.
     */
    @Transaction
    open suspend fun rekey(old: Int, new: Int) {
        rekeyRow(old, new)
        rekeyHist(old, new)
    }

    @Query("UPDATE tb_goods SET goodsUid = :new WHERE goodsUid = :old")
    protected abstract suspend fun rekeyRow(old: Int, new: Int)

    @Query("UPDATE tb_goods_purchase_hist SET goodsUid = :new WHERE goodsUid = :old")
    protected abstract suspend fun rekeyHist(old: Int, new: Int)

    /**
     * 사라진 굿즈([old])의 받은 기록을 다른 굿즈([new])로 옮긴다(변경된 굿즈 연결).
     * [old] 번호의 굿즈가 지금 있으면 그 굿즈의 기록이므로 옮기지 않는다.
     */
    @Transaction
    open suspend fun moveHistOfRemoved(old: Int, new: Int) {
        if (old == 0 || old == new || rowByUid(old) != null) return
        rekeyHist(old, new)
    }

    // ── 구매예정·받은 기록 ────────────────────────────────────────────────

    @Query("SELECT * FROM tb_goods_purchase WHERE goodsUid = :uid ORDER BY purchaseId")
    abstract suspend fun purchasesOf(uid: Int): List<GoodsPurchaseEntity>

    @Query("SELECT * FROM tb_goods_purchase ORDER BY purchaseId")
    abstract suspend fun allPurchases(): List<GoodsPurchaseEntity>

    @Insert
    abstract suspend fun insertPurchase(purchase: GoodsPurchaseEntity): Long

    @Update
    protected abstract suspend fun updatePurchase(purchase: GoodsPurchaseEntity)

    @Query("DELETE FROM tb_goods_purchase WHERE purchaseId = :purchaseId")
    protected abstract suspend fun deletePurchase(purchaseId: Int)

    @Query("SELECT * FROM tb_goods_purchase_hist ORDER BY histId")
    abstract suspend fun allHist(): List<GoodsPurchaseHistEntity>

    @Query("SELECT * FROM tb_goods_purchase_hist WHERE goodsUid = :uid ORDER BY histId")
    abstract suspend fun histOf(uid: Int): List<GoodsPurchaseHistEntity>

    @Insert
    abstract suspend fun insertHist(hist: GoodsPurchaseHistEntity): Long

    @Insert
    abstract suspend fun insertAllHist(hist: List<GoodsPurchaseHistEntity>)

    @Query("DELETE FROM tb_goods_purchase_hist WHERE purchaseId = :purchaseId")
    protected abstract suspend fun deleteHistOfPurchase(purchaseId: Int)

    @Query("DELETE FROM tb_goods_purchase_hist")
    abstract suspend fun deleteAllHist()

    // ── 쓰기 ─────────────────────────────────────────────────────────────

    @Transaction
    open suspend fun insert(goods: GoodsEntity) {
        insertRow(goods.toRow())
        goods.wantedPurchase()?.let { insertPurchase(it.copy(purchaseId = reusablePurchaseId(it.purchaseId))) }
    }

    @Transaction
    open suspend fun update(goods: GoodsEntity, receive: Boolean? = null) {
        val before = rowByUid(goods.goodsUid) ?: return
        val orders = purchasesOf(goods.goodsUid)
        val order = if (goods.goodsPurchaseId == 0) orders.firstOrNull()
            else orders.find { it.purchaseId == goods.goodsPurchaseId }
        updateRow(goods.toRow())
        val wanted = goods.wantedPurchase()
        when {
            wanted != null && order == null -> insertPurchase(wanted.copy(purchaseId = reusablePurchaseId(wanted.purchaseId)))
            wanted != null && order != null -> {
                val next = wanted.copy(purchaseId = order.purchaseId)
                if (next != order) updatePurchase(next)
            }
            wanted == null && order != null -> {
                val received = receive ?: (before.goodsStatus != GoodsStatus.GOTTEN.name && goods.isGotten)
                if (received) insertHist(order.toHist(before, todayDateString()))
                deletePurchase(order.purchaseId)
            }
        }
    }

    @Transaction
    open suspend fun restoreStatus(before: GoodsEntity, after: GoodsEntity) {
        val current = rowByUid(before.goodsUid) ?: return
        val original = before.toRow()
        val restoreWish = before.status != GoodsStatus.GOTTEN &&
            (if (before.isWish != after.isWish) before.isWish else current.goodsIsWish)
        updateRow(current.copy(
            goodsStatus = original.goodsStatus,
            goodsIsGotten = original.goodsIsGotten,
            goodsQuantity = original.goodsQuantity,
            // 상태를 바꾸며 꺼진 위시(보유가 되며 꺼짐)도 되돌린다
            goodsIsWish = restoreWish,
            goodsIsExcluded = original.goodsStatus == GoodsStatus.NOT_GOTTEN.name && !restoreWish &&
                (if (before.isExcluded != after.isExcluded) original.goodsIsExcluded else current.goodsIsExcluded)
        ))
        val wanted = before.wantedPurchase()
        if (wanted != null) {
            if (purchaseExists(wanted.purchaseId)) updatePurchase(wanted)
            else insertPurchase(wanted.copy(purchaseId = reusablePurchaseId(wanted.purchaseId)))
        } else if (after.goodsPurchaseId != 0) {
            deletePurchase(after.goodsPurchaseId)
        }
    }

    /** 보유 상태만 옮기며 연결 대상의 구매예정은 유지한다. */
    @Transaction
    open suspend fun updateLinkedStatus(goods: GoodsEntity) {
        updateRow(goods.toRow())
    }

    /** 굿즈를 지운다. 구매예정 줄은 외래 키로 함께 지워진다(받은 기록은 남는다). */
    @Transaction
    open suspend fun delete(goods: GoodsEntity) {
        deleteRow(goods.goodsUid)
    }



    /**
     * 되살릴 구매예정 번호. 받은 기록에 있던 번호면 기록에서 빼고 그 번호를 쓴다. 0 이거나 이미 쓰이는 번호면 새 번호(0).
     */
    private suspend fun reusablePurchaseId(id: Int): Int {
        if (id <= 0) return 0
        if (purchaseExists(id)) return 0
        deleteHistOfPurchase(id)
        return id
    }

    @Query("SELECT EXISTS(SELECT 1 FROM tb_goods_purchase WHERE purchaseId = :purchaseId)")
    protected abstract suspend fun purchaseExists(purchaseId: Int): Boolean

    /**
     * 백업 불러오기 전에 사용자 기록을 비운다: 상태·수량·위시·수집제외, 구매예정 줄 모두.
     * 받은 기록은 백업에 담긴 것이 있을 때만 불러오는 쪽이 따로 비운다.
     */
    @Transaction
    open suspend fun resetAllGotten() {
        resetRows()
        deleteAllPurchases()
        deleteAllConnects()
    }

    @Query("SELECT * FROM tb_goods_connect")
    abstract suspend fun allConnects(): List<GoodsConnectEntity>

    @Query("SELECT * FROM tb_goods_connect WHERE changedId = :changedId")
    abstract suspend fun connectOf(changedId: Int): GoodsConnectEntity?

    @Insert
    abstract suspend fun insertConnect(connect: GoodsConnectEntity)

    @Query("DELETE FROM tb_goods_connect WHERE changedId = :changedId")
    abstract suspend fun deleteConnect(changedId: Int)

    @Query("DELETE FROM tb_goods_connect")
    abstract suspend fun deleteAllConnects()

    @Query("UPDATE tb_goods SET goodsStatus = 'NOT_GOTTEN', goodsIsGotten = 0, goodsIsWish = 0, goodsIsExcluded = 0, goodsQuantity = 1")
    protected abstract suspend fun resetRows()

    @Query("DELETE FROM tb_goods_purchase")
    protected abstract suspend fun deleteAllPurchases()
}
