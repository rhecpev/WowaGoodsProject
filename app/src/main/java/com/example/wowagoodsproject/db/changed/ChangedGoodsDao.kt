package com.example.wowagoodsproject.db.changed

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChangedGoodsDao {

    @Query("SELECT * FROM tb_changed_goods ORDER BY changedTime DESC, changedId DESC")
    fun getAllFlow(): Flow<List<ChangedGoodsEntity>>

    @Query("SELECT * FROM tb_changed_goods ORDER BY changedId")
    suspend fun getAll(): List<ChangedGoodsEntity>

    @Query("SELECT * FROM tb_changed_goods WHERE isRestored = 0 ORDER BY changedTime DESC, changedId DESC")
    fun getPendingFlow(): Flow<List<ChangedGoodsEntity>>

    /** 아직 처리(확인 표시)하지 않은 기록 수 */
    @Query("SELECT COUNT(*) FROM tb_changed_goods WHERE isChecked = 0")
    fun uncheckedCountFlow(): Flow<Int>

    @Query("SELECT * FROM tb_changed_goods WHERE changedId = :id LIMIT 1")
    suspend fun getById(id: Int): ChangedGoodsEntity?

    @Insert
    suspend fun insert(changed: ChangedGoodsEntity): Long

    /** 상태를 되돌린 것도 고친 것이므로 처리(확인 표시)로 넘긴다. */
    @Query("UPDATE tb_changed_goods SET isRestored = 1, isChecked = 1 WHERE changedId = :id")
    suspend fun markRestored(id: Int)

    /** 굿즈에 연결했다: 되돌린 것과 같고, 기록은 이제 연결한 굿즈를 가리킨다. */
    @Query("UPDATE tb_changed_goods SET isRestored = 1, isChecked = 1, newUid = :uid, newSeries = :series, newChara = :chara, " +
        "newCategory = :category, newPrice = :price, newMemo = :memo, newUrl = :url WHERE changedId = :id")
    suspend fun markConnected(id: Int, uid: Int, series: String, chara: String, category: String, price: String, memo: String, url: String)

    @Query("UPDATE tb_changed_goods SET isChecked = 1 WHERE changedId IN (:ids)")
    suspend fun markChecked(ids: List<Int>)

    @Delete
    suspend fun delete(changed: ChangedGoodsEntity)

    @Query("DELETE FROM tb_changed_goods")
    suspend fun deleteAll()

    @Query("SELECT * FROM tb_changed_goods WHERE isChecked = 1 AND changedId NOT IN (SELECT changedId FROM tb_purchase_hist_error)")
    suspend fun getChecked(): List<ChangedGoodsEntity>

    /** 확인한 기록을 지운다. 구매 정보(hist_error)가 걸려 있는 기록은 연결하거나 하나씩 지울 때까지 남긴다. */
    @Query("DELETE FROM tb_changed_goods WHERE isChecked = 1 AND changedId NOT IN (SELECT changedId FROM tb_purchase_hist_error)")
    suspend fun deleteChecked()

    // ── 걸려 있던 구매(hist_error) ──
    @Query("SELECT * FROM tb_purchase_hist_error ORDER BY errorId")
    fun purchasesFlow(): Flow<List<PurchaseHistErrorEntity>>

    @Query("SELECT * FROM tb_purchase_hist_error ORDER BY errorId")
    suspend fun allPurchases(): List<PurchaseHistErrorEntity>

    @Query("SELECT * FROM tb_purchase_hist_error WHERE changedId = :changedId ORDER BY errorId")
    suspend fun purchasesOf(changedId: Int): List<PurchaseHistErrorEntity>

    @Insert
    suspend fun insertPurchases(purchases: List<PurchaseHistErrorEntity>)

    @Query("DELETE FROM tb_purchase_hist_error WHERE changedId = :changedId")
    suspend fun deletePurchasesOf(changedId: Int)

    @Insert
    suspend fun insertAll(changed: List<ChangedGoodsEntity>)
}
