package com.example.wowagoodsproject.db.fan

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.wowagoodsproject.db.convertIntegerColumnToText

@Database(entities = [FanGoodsRow::class, FanSeriesEntity::class, FanGoodsPurchaseEntity::class, FanGoodsPurchaseHistEntity::class], version = 13)
abstract class FanGoodsDatabase : RoomDatabase() {
    abstract fun fanGoodsDao(): FanGoodsDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsMemo TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.convertIntegerColumnToText("tb_fan_goods", "fanGoodsPrice")
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsStatus TEXT NOT NULL DEFAULT 'NOT_GOTTEN'")
                db.execSQL("UPDATE tb_fan_goods SET fanGoodsStatus = 'GOTTEN' WHERE fanGoodsIsGotten = 1")
            }
        }

        /** 구매예정 굿즈의 구매일/구입처 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsPurchaseDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsPurchaseStore TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 구매예정 굿즈의 수령예정일 */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsReceiveDate TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 보유/구매예정 수량 */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsQuantity INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** 시리즈 날짜(만들 때 입력). 예전 시리즈는 빈 값이라 굿즈 최근 등록일을 계속 보인다 */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tb_fan_series` ADD COLUMN `seriesDate` TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 사용자가 등록한 2차창작 시리즈(이름·배경·아이콘) */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tb_fan_series` (`seriesNm` TEXT NOT NULL, `seriesImgPath` TEXT NOT NULL, " +
                        "`seriesIconPath` TEXT NOT NULL, PRIMARY KEY(`seriesNm`))"
                )
            }
        }

        /** 구매예정 굿즈의 배송 시작일 */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsShippingDate TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 10(3.6): 보유 굿즈의 추가 구매 수량 */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsExtraQuantity INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * 13(3.6): 구매예정을 굿즈 줄에서 떼어 구매예정 표로, 구매 정보가 적힌 보유 굿즈는 받은 기록 표로 옮긴다.
         * 공식 굿즈의 GoodsDatabase.MIGRATION_14_15 와 같다. 굿즈 번호(자동 증가)는 지운 번호를 다시 쓰지 않게 이어 간다.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_fan_goods_purchase` (`purchaseId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fanGoodsId` INTEGER NOT NULL, `purchaseStore` TEXT NOT NULL, `purchaseDate` TEXT NOT NULL, `receiveDate` TEXT NOT NULL, `shippingDate` TEXT NOT NULL, `quantity` INTEGER NOT NULL, FOREIGN KEY(`fanGoodsId`) REFERENCES `tb_fan_goods`(`fanGoodsId`) ON UPDATE CASCADE ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_fan_goods_purchase_fanGoodsId` ON `tb_fan_goods_purchase` (`fanGoodsId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_fan_goods_purchase_hist` (`histId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `purchaseId` INTEGER NOT NULL, `fanGoodsId` INTEGER NOT NULL, `fanGoodsSeries` TEXT NOT NULL, `fanGoodsChara` TEXT NOT NULL, `fanGoodsCategory` TEXT NOT NULL, `fanGoodsPrice` TEXT NOT NULL, `fanGoodsMemo` TEXT NOT NULL, `purchaseStore` TEXT NOT NULL, `purchaseDate` TEXT NOT NULL, `receiveDate` TEXT NOT NULL, `shippingDate` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `receivedDate` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_fan_goods_purchase_hist_fanGoodsId` ON `tb_fan_goods_purchase_hist` (`fanGoodsId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_fan_goods_purchase_hist_purchaseId` ON `tb_fan_goods_purchase_hist` (`purchaseId`)")

                db.execSQL("INSERT INTO tb_fan_goods_purchase (fanGoodsId, purchaseStore, purchaseDate, receiveDate, shippingDate, quantity) " +
                    "SELECT fanGoodsId, fanGoodsPurchaseStore, fanGoodsPurchaseDate, fanGoodsReceiveDate, fanGoodsShippingDate, " +
                    "MAX(1, CASE WHEN fanGoodsStatus = 'PENDING' THEN fanGoodsQuantity ELSE fanGoodsExtraQuantity END) FROM tb_fan_goods " +
                    "WHERE fanGoodsStatus = 'PENDING' OR (fanGoodsStatus = 'GOTTEN' AND fanGoodsExtraQuantity > 0) ORDER BY fanGoodsId")
                db.execSQL("INSERT INTO tb_fan_goods_purchase_hist (purchaseId, fanGoodsId, fanGoodsSeries, fanGoodsChara, fanGoodsCategory, fanGoodsPrice, fanGoodsMemo, purchaseStore, purchaseDate, receiveDate, shippingDate, quantity, receivedDate) " +
                    "SELECT 0, fanGoodsId, fanGoodsSeries, fanGoodsChara, fanGoodsCategory, fanGoodsPrice, fanGoodsMemo, fanGoodsPurchaseStore, fanGoodsPurchaseDate, fanGoodsReceiveDate, '', fanGoodsQuantity, '' FROM tb_fan_goods " +
                    "WHERE fanGoodsStatus = 'GOTTEN' AND fanGoodsExtraQuantity <= 0 AND (fanGoodsPurchaseStore != '' OR fanGoodsPurchaseDate != '' OR fanGoodsReceiveDate != '') ORDER BY fanGoodsId")

                var lastId = 0L
                db.query("SELECT seq FROM sqlite_sequence WHERE name = 'tb_fan_goods'").use { c -> if (c.moveToFirst()) lastId = c.getLong(0) }
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_fan_goods_new` (`fanGoodsId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fanGoodsReleaseDate` TEXT NOT NULL, `fanGoodsSeries` TEXT NOT NULL, `fanGoodsPrice` TEXT NOT NULL, `fanGoodsChara` TEXT NOT NULL, `fanGoodsCategory` TEXT NOT NULL, `fanGoodsImgPath` TEXT NOT NULL, `fanGoodsIsGotten` INTEGER NOT NULL, `fanGoodsStatus` TEXT NOT NULL, `fanGoodsMemo` TEXT NOT NULL, `fanGoodsQuantity` INTEGER NOT NULL, `fanGoodsIsWish` INTEGER NOT NULL, `fanGoodsIsExcluded` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO tb_fan_goods_new (fanGoodsId, fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, fanGoodsIsGotten, fanGoodsStatus, fanGoodsMemo, fanGoodsQuantity, fanGoodsIsWish, fanGoodsIsExcluded) " +
                    "SELECT fanGoodsId, fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, " +
                    "CASE WHEN fanGoodsStatus = 'GOTTEN' THEN 1 ELSE 0 END, " +
                    "CASE WHEN fanGoodsStatus = 'GOTTEN' THEN 'GOTTEN' ELSE 'NOT_GOTTEN' END, " +
                    "fanGoodsMemo, CASE WHEN fanGoodsStatus = 'GOTTEN' THEN fanGoodsQuantity ELSE 1 END, fanGoodsIsWish, " +
                    "CASE WHEN fanGoodsStatus = 'NOT_GOTTEN' THEN fanGoodsIsExcluded ELSE 0 END FROM tb_fan_goods")
                db.execSQL("DROP TABLE tb_fan_goods")
                db.execSQL("ALTER TABLE tb_fan_goods_new RENAME TO tb_fan_goods")
                if (lastId > 0) db.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, $lastId) WHERE name = 'tb_fan_goods'")
            }
        }
        /** 12(3.6): 수집 안 함을 상태 값에서 떼어 따로 둔 표시 */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsIsExcluded INTEGER NOT NULL DEFAULT 0")
                // 3.6 개발 중 상태 값으로 적었던 수집 안 함은 미보유 + 수집 안 함 표시로 옮긴다
                db.execSQL("UPDATE tb_fan_goods SET fanGoodsIsExcluded = 1, fanGoodsStatus = 'NOT_GOTTEN', fanGoodsIsGotten = 0 WHERE fanGoodsStatus = 'EXCLUDED'")
            }
        }

        /** 11(3.6): 위시를 상태 값에서 떼어 따로 둔 표시 */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_fan_goods ADD COLUMN fanGoodsIsWish INTEGER NOT NULL DEFAULT 0")
                // 3.6 개발 중 상태 값으로 적었던 위시는 미보유 + 위시 표시로 옮긴다
                db.execSQL("UPDATE tb_fan_goods SET fanGoodsIsWish = 1, fanGoodsStatus = 'NOT_GOTTEN', fanGoodsIsGotten = 0 WHERE fanGoodsStatus = 'WISH'")
            }
        }
    }
}