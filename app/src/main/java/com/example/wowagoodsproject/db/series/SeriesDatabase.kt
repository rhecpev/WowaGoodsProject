package com.example.wowagoodsproject.db.series

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [SeriesEntity::class], version = 3)
abstract class SeriesDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao

    companion object {
        /** 추가일과 읽음 칸 추가. 이미 받아 둔 시리즈는 읽은 것으로 둔다 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_series ADD COLUMN seriesAdded TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_series ADD COLUMN seriesIsRead INTEGER NOT NULL DEFAULT 1")
            }
        }
    }
}