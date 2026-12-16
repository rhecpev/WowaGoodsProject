package com.example.wowagoodsproject.db.betray

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.todayDateString
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
abstract class BetrayDao {
    @Query("$BETRAY_GOODS_PENDING_ORDERS ORDER BY p.purchaseId")
    protected abstract fun joinedPendingOrders(): Flow<List<BetrayGoodsWithPurchase>>

    @Query("$BETRAY_GOODS_PENDING_ORDERS WHERE p.purchaseId = :purchaseId")
    protected abstract suspend fun joinedPendingOrder(purchaseId: Int): BetrayGoodsWithPurchase?

    fun pendingOrdersFlow(): Flow<List<BetrayGoodsEntity>> = joinedPendingOrders().map { rows -> rows.map { it.toEntity() } }

    suspend fun pendingOrder(purchaseId: Int): BetrayGoodsEntity? = joinedPendingOrder(purchaseId)?.toEntity()

    // ── 장르 ──
    @Query("SELECT * FROM tb_betray_genre ORDER BY genreOrder, genreId")
    abstract fun genresFlow(): Flow<List<BetrayGenreEntity>>

    @Query("SELECT * FROM tb_betray_genre ORDER BY genreOrder, genreId")
    abstract suspend fun genres(): List<BetrayGenreEntity>

    @Query("SELECT * FROM tb_betray_genre WHERE genreId = :id")
    abstract suspend fun genre(id: Int): BetrayGenreEntity?

    @Insert
    abstract suspend fun insertGenre(genre: BetrayGenreEntity): Long

    @Update
    abstract suspend fun updateGenre(genre: BetrayGenreEntity)

    @Query("DELETE FROM tb_betray_genre WHERE genreId = :id")
    abstract suspend fun deleteGenre(id: Int)

    // ── 굿즈 ── 읽을 때 첫 구매예정 줄을 조인하고, 쓸 때 굿즈 줄과 구매예정 줄로 나눈다(공식 굿즈 GoodsDao 와 같다).
    @Query("$BETRAY_GOODS_WITH_PURCHASE WHERE g.genreId = :genreId ORDER BY g.goodsRegDate DESC, g.goodsId DESC")
    protected abstract fun joinedGoodsFlow(genreId: Int): Flow<List<BetrayGoodsWithPurchase>>

    @Query("$BETRAY_GOODS_WITH_PURCHASE ORDER BY g.genreId, g.goodsRegDate DESC, g.goodsId DESC")
    protected abstract suspend fun joinedAllGoods(): List<BetrayGoodsWithPurchase>

    @Query("$BETRAY_GOODS_WITH_PURCHASE WHERE g.genreId = :genreId")
    protected abstract suspend fun joinedGoodsOf(genreId: Int): List<BetrayGoodsWithPurchase>

    @Query("$BETRAY_GOODS_WITH_PURCHASE WHERE g.goodsId = :id")
    protected abstract suspend fun joinedGoodsById(id: Int): BetrayGoodsWithPurchase?

    open fun goodsFlow(genreId: Int): Flow<List<BetrayGoodsEntity>> = joinedGoodsFlow(genreId).map { list -> list.map { it.toEntity() } }

    open suspend fun allGoods(): List<BetrayGoodsEntity> = joinedAllGoods().map { it.toEntity() }

    open suspend fun goodsOf(genreId: Int): List<BetrayGoodsEntity> = joinedGoodsOf(genreId).map { it.toEntity() }

    open suspend fun goodsById(id: Int): BetrayGoodsEntity? = joinedGoodsById(id)?.toEntity()

    /** 적힌 구입처만(구입처 추천). 구매예정과 받은 기록 모두에서, 겹치는 값도 그대로 */
    @Query("SELECT purchaseStore FROM tb_betray_goods_purchase WHERE purchaseStore != '' UNION ALL SELECT purchaseStore FROM tb_betray_goods_purchase_hist WHERE purchaseStore != ''")
    abstract suspend fun purchaseStores(): List<String>

    @Query("SELECT * FROM tb_betray_goods WHERE goodsId = :id")
    protected abstract suspend fun goodsRowById(id: Int): BetrayGoodsRow?

    @Insert
    protected abstract suspend fun insertGoodsRow(row: BetrayGoodsRow): Long

    @Update
    protected abstract suspend fun updateGoodsRow(row: BetrayGoodsRow)

    @Query("DELETE FROM tb_betray_goods WHERE goodsId = :id")
    protected abstract suspend fun deleteGoodsRow(id: Int)

    @Query("SELECT * FROM tb_betray_goods_purchase WHERE goodsId = :id ORDER BY purchaseId")
    abstract suspend fun purchasesOf(id: Int): List<BetrayGoodsPurchaseEntity>

    @Query("SELECT * FROM tb_betray_goods_purchase ORDER BY purchaseId")
    abstract suspend fun allPurchases(): List<BetrayGoodsPurchaseEntity>

    @Insert
    abstract suspend fun insertPurchase(purchase: BetrayGoodsPurchaseEntity): Long

    @Update
    protected abstract suspend fun updatePurchase(purchase: BetrayGoodsPurchaseEntity)

    @Query("DELETE FROM tb_betray_goods_purchase WHERE purchaseId = :purchaseId")
    protected abstract suspend fun deletePurchase(purchaseId: Int)

    @Query("SELECT EXISTS(SELECT 1 FROM tb_betray_goods_purchase WHERE purchaseId = :purchaseId)")
    protected abstract suspend fun purchaseExists(purchaseId: Int): Boolean

    @Query("SELECT * FROM tb_betray_goods_purchase_hist ORDER BY histId")
    abstract suspend fun allHist(): List<BetrayGoodsPurchaseHistEntity>

    @Query("SELECT * FROM tb_betray_goods_purchase_hist WHERE goodsId = :id ORDER BY histId")
    abstract suspend fun histOf(id: Int): List<BetrayGoodsPurchaseHistEntity>

    @Insert
    abstract suspend fun insertHist(hist: BetrayGoodsPurchaseHistEntity): Long

    @Insert
    abstract suspend fun insertAllHist(hist: List<BetrayGoodsPurchaseHistEntity>)

    @Query("DELETE FROM tb_betray_goods_purchase_hist WHERE purchaseId = :purchaseId")
    protected abstract suspend fun deleteHistOfPurchase(purchaseId: Int)

    @Query("DELETE FROM tb_betray_goods_purchase_hist WHERE genreId = :genreId")
    abstract suspend fun deleteHistOf(genreId: Int)

    @Query("DELETE FROM tb_betray_goods_purchase_hist")
    abstract suspend fun deleteAllHist()

    /** 굿즈를 넣고 번호를 돌려준다. [BetrayGoodsEntity.goodsId] 가 0 이면 새 번호를 받는다. */
    @Transaction
    open suspend fun insertGoods(goods: BetrayGoodsEntity): Long {
        val id = insertGoodsRow(goods.toRow())
        goods.wantedPurchase(id.toInt())?.let { insertPurchase(it.copy(purchaseId = reusablePurchaseId(it.purchaseId))) }
        return id
    }

    @Transaction
    open suspend fun insertAllGoods(goods: List<BetrayGoodsEntity>) {
        goods.forEach { insertGoods(it) }
    }

    @Transaction
    open suspend fun updateGoods(goods: BetrayGoodsEntity, receive: Boolean? = null) {
        val before = goodsRowById(goods.goodsId) ?: return
        val orders = purchasesOf(goods.goodsId)
        val order = if (goods.goodsPurchaseId == 0) orders.firstOrNull()
            else orders.find { it.purchaseId == goods.goodsPurchaseId }
        updateGoodsRow(goods.toRow())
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
    open suspend fun restoreStatus(before: BetrayGoodsEntity, after: BetrayGoodsEntity) {
        val current = goodsRowById(before.goodsId) ?: return
        val original = before.toRow()
        val restoreWish = before.status != GoodsStatus.GOTTEN &&
            (if (before.isWish != after.isWish) before.isWish else current.goodsIsWish)
        updateGoodsRow(current.copy(
            goodsStatus = original.goodsStatus,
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

    private suspend fun reusablePurchaseId(id: Int): Int {
        if (id <= 0 || purchaseExists(id)) return 0
        deleteHistOfPurchase(id)
        return id
    }

    /** 굿즈를 지운다. 구매예정 줄은 함께 지워지고 받은 기록은 남는다. */
    @Transaction
    open suspend fun deleteGoods(goods: BetrayGoodsEntity) {
        deleteGoodsRow(goods.goodsId)
    }

    @Query("DELETE FROM tb_betray_goods WHERE genreId = :genreId")
    abstract suspend fun deleteGoodsOf(genreId: Int)

    // ── 선호 캐릭터 ──
    @Query("SELECT * FROM tb_betray_favorite WHERE genreId = :genreId ORDER BY favoriteOrder, charaNm")
    abstract fun favoritesFlow(genreId: Int): Flow<List<BetrayFavoriteEntity>>

    @Query("SELECT * FROM tb_betray_favorite ORDER BY genreId, favoriteOrder, charaNm")
    abstract suspend fun allFavorites(): List<BetrayFavoriteEntity>

    @Query("SELECT * FROM tb_betray_favorite WHERE genreId = :genreId ORDER BY favoriteOrder, charaNm")
    abstract suspend fun favoritesOf(genreId: Int): List<BetrayFavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertFavorite(favorite: BetrayFavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAllFavorites(favorites: List<BetrayFavoriteEntity>)

    @Query("DELETE FROM tb_betray_favorite WHERE genreId = :genreId AND charaNm = :charaNm")
    abstract suspend fun deleteFavorite(genreId: Int, charaNm: String)

    @Query("DELETE FROM tb_betray_favorite WHERE genreId = :genreId")
    abstract suspend fun deleteFavoritesOf(genreId: Int)

    // ── 직접 추가한 캐릭터 ──
    @Query("SELECT * FROM tb_betray_chara WHERE genreId = :genreId ORDER BY charaNm")
    abstract fun charasFlow(genreId: Int): Flow<List<BetrayCharaEntity>>

    @Query("SELECT * FROM tb_betray_chara WHERE genreId = :genreId ORDER BY charaNm")
    abstract suspend fun charasOf(genreId: Int): List<BetrayCharaEntity>

    @Query("SELECT * FROM tb_betray_chara ORDER BY genreId, charaNm")
    abstract suspend fun allCharas(): List<BetrayCharaEntity>

    @Query("SELECT * FROM tb_betray_chara WHERE genreId = :genreId AND charaNm = :charaNm")
    abstract suspend fun chara(genreId: Int, charaNm: String): BetrayCharaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertChara(chara: BetrayCharaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAllCharas(charas: List<BetrayCharaEntity>)

    @Query("DELETE FROM tb_betray_chara WHERE genreId = :genreId AND charaNm = :charaNm")
    abstract suspend fun deleteChara(genreId: Int, charaNm: String)

    @Query("DELETE FROM tb_betray_chara WHERE genreId = :genreId")
    abstract suspend fun deleteCharasOf(genreId: Int)

    // ── 등록한 시리즈 ──
    @Query("SELECT * FROM tb_betray_series WHERE genreId = :genreId ORDER BY seriesNm")
    abstract fun seriesFlow(genreId: Int): Flow<List<BetraySeriesEntity>>

    @Query("SELECT * FROM tb_betray_series WHERE genreId = :genreId ORDER BY seriesNm")
    abstract suspend fun seriesOf(genreId: Int): List<BetraySeriesEntity>

    @Query("SELECT * FROM tb_betray_series ORDER BY genreId, seriesNm")
    abstract suspend fun allSeries(): List<BetraySeriesEntity>

    @Query("SELECT * FROM tb_betray_series WHERE genreId = :genreId AND seriesNm = :seriesNm")
    abstract suspend fun series(genreId: Int, seriesNm: String): BetraySeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertSeries(series: BetraySeriesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAllSeries(series: List<BetraySeriesEntity>)

    @Query("DELETE FROM tb_betray_series WHERE genreId = :genreId AND seriesNm = :seriesNm")
    abstract suspend fun deleteSeries(genreId: Int, seriesNm: String)

    @Query("DELETE FROM tb_betray_series WHERE genreId = :genreId")
    abstract suspend fun deleteSeriesOf(genreId: Int)

    @Query("DELETE FROM tb_betray_series")
    abstract suspend fun deleteAllSeries()

    // ── 백업 불러오기 ──
    @Query("DELETE FROM tb_betray_goods")
    abstract suspend fun deleteAllGoods()

    @Query("DELETE FROM tb_betray_favorite")
    abstract suspend fun deleteAllFavorites()

    @Query("DELETE FROM tb_betray_genre")
    abstract suspend fun deleteAllGenres()

    @Query("DELETE FROM tb_betray_chara")
    abstract suspend fun deleteAllCharas()

    @Insert
    abstract suspend fun insertAllGenres(genres: List<BetrayGenreEntity>)
}
