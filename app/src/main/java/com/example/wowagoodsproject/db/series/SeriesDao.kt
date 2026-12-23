package com.example.wowagoodsproject.db.series

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {

    @Query("SELECT * FROM tb_series ORDER BY seriesDate DESC")
    suspend fun getAll(): List<SeriesEntity>

    @Insert
    suspend fun insert(series: SeriesEntity)

    @Update
    suspend fun update(series: SeriesEntity)

    /** 안 읽은 새소식 수(홈 제목 · 하단 메뉴의 빨간 점) */
    @Query("SELECT COUNT(*) FROM tb_series WHERE seriesIsRead = 0")
    fun unreadCountFlow(): kotlinx.coroutines.flow.Flow<Int>

    @Query("UPDATE tb_series SET seriesIsRead = 1 WHERE seriesId = :id")
    suspend fun markRead(id: Int)

    @Delete
    suspend fun delete(series: SeriesEntity)

    @Query("SELECT * FROM tb_series ORDER BY seriesDate DESC")
    fun getAllFlow(): Flow<List<SeriesEntity>>
}