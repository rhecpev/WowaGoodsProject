package com.example.wowagoodsproject.db.betray

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** 배신 굿즈 전용 DB. 명조 데이터(공식·2차창작·캐릭터 DB)와 섞이지 않게 따로 둔다. */
@Database(
    entities = [BetrayGenreEntity::class, BetrayGoodsRow::class, BetrayFavoriteEntity::class, BetrayCharaEntity::class, BetraySeriesEntity::class, BetrayGoodsPurchaseEntity::class, BetrayGoodsPurchaseHistEntity::class],
    version = 9
)
abstract class BetrayDatabase : RoomDatabase() {
    abstract fun betrayDao(): BetrayDao

    companion object {
        /** 2: 장르 배경 사진·아이콘 칸 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_betray_genre ADD COLUMN genreImgPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_betray_genre ADD COLUMN genreIconPath TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 4: 사용자가 등록한 시리즈(이름·배경·아이콘) */
        /** 5: 시리즈 날짜(만들 때 입력). 예전 시리즈는 빈 값이라 굿즈 최근 등록일을 계속 보인다 */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tb_betray_series` ADD COLUMN `seriesDate` TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 6(3.6): 보유 굿즈의 추가 구매 수량 */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_betray_goods ADD COLUMN goodsExtraQuantity INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * 9(3.6): 구매예정을 굿즈 줄에서 떼어 구매예정 표로, 구매 정보가 적힌 보유 굿즈는 받은 기록 표로 옮긴다.
         * 공식 굿즈의 GoodsDatabase.MIGRATION_14_15 와 같다. 굿즈 번호(자동 증가)는 지운 번호를 다시 쓰지 않게 이어 간다.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_betray_goods_purchase` (`purchaseId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goodsId` INTEGER NOT NULL, `purchaseStore` TEXT NOT NULL, `purchaseDate` TEXT NOT NULL, `receiveDate` TEXT NOT NULL, `shippingDate` TEXT NOT NULL, `quantity` INTEGER NOT NULL, FOREIGN KEY(`goodsId`) REFERENCES `tb_betray_goods`(`goodsId`) ON UPDATE CASCADE ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_betray_goods_purchase_goodsId` ON `tb_betray_goods_purchase` (`goodsId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_betray_goods_purchase_hist` (`histId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `purchaseId` INTEGER NOT NULL, `goodsId` INTEGER NOT NULL, `genreId` INTEGER NOT NULL, `goodsKind` TEXT NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsPrice` TEXT NOT NULL, `goodsMemo` TEXT NOT NULL, `purchaseStore` TEXT NOT NULL, `purchaseDate` TEXT NOT NULL, `receiveDate` TEXT NOT NULL, `shippingDate` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `receivedDate` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_betray_goods_purchase_hist_goodsId` ON `tb_betray_goods_purchase_hist` (`goodsId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_betray_goods_purchase_hist_purchaseId` ON `tb_betray_goods_purchase_hist` (`purchaseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_betray_goods_purchase_hist_genreId` ON `tb_betray_goods_purchase_hist` (`genreId`)")

                db.execSQL("INSERT INTO tb_betray_goods_purchase (goodsId, purchaseStore, purchaseDate, receiveDate, shippingDate, quantity) " +
                    "SELECT goodsId, goodsPurchaseStore, goodsPurchaseDate, goodsReceiveDate, goodsShippingDate, " +
                    "MAX(1, CASE WHEN goodsStatus = 'PENDING' THEN goodsQuantity ELSE goodsExtraQuantity END) FROM tb_betray_goods " +
                    "WHERE goodsStatus = 'PENDING' OR (goodsStatus = 'GOTTEN' AND goodsExtraQuantity > 0) ORDER BY goodsId")
                db.execSQL("INSERT INTO tb_betray_goods_purchase_hist (purchaseId, goodsId, genreId, goodsKind, goodsSeries, goodsChara, goodsCategory, goodsPrice, goodsMemo, purchaseStore, purchaseDate, receiveDate, shippingDate, quantity, receivedDate) " +
                    "SELECT 0, goodsId, genreId, goodsKind, goodsSeries, goodsChara, goodsCategory, goodsPrice, goodsMemo, goodsPurchaseStore, goodsPurchaseDate, goodsReceiveDate, '', goodsQuantity, '' FROM tb_betray_goods " +
                    "WHERE goodsStatus = 'GOTTEN' AND goodsExtraQuantity <= 0 AND (goodsPurchaseStore != '' OR goodsPurchaseDate != '' OR goodsReceiveDate != '') ORDER BY goodsId")

                var lastId = 0L
                db.query("SELECT seq FROM sqlite_sequence WHERE name = 'tb_betray_goods'").use { c -> if (c.moveToFirst()) lastId = c.getLong(0) }
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_betray_goods_new` (`goodsId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `genreId` INTEGER NOT NULL, `goodsKind` TEXT NOT NULL, `goodsRegDate` TEXT NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsPrice` TEXT NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsImgPath` TEXT NOT NULL, `goodsStatus` TEXT NOT NULL, `goodsMemo` TEXT NOT NULL, `goodsQuantity` INTEGER NOT NULL, `goodsIsWish` INTEGER NOT NULL, `goodsIsExcluded` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO tb_betray_goods_new (goodsId, genreId, goodsKind, goodsRegDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsImgPath, goodsStatus, goodsMemo, goodsQuantity, goodsIsWish, goodsIsExcluded) " +
                    "SELECT goodsId, genreId, goodsKind, goodsRegDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsImgPath, " +
                    "CASE WHEN goodsStatus = 'GOTTEN' THEN 'GOTTEN' ELSE 'NOT_GOTTEN' END, " +
                    "goodsMemo, CASE WHEN goodsStatus = 'GOTTEN' THEN goodsQuantity ELSE 1 END, goodsIsWish, " +
                    "CASE WHEN goodsStatus = 'NOT_GOTTEN' THEN goodsIsExcluded ELSE 0 END FROM tb_betray_goods")
                db.execSQL("DROP TABLE tb_betray_goods")
                db.execSQL("ALTER TABLE tb_betray_goods_new RENAME TO tb_betray_goods")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_betray_goods_genreId` ON `tb_betray_goods` (`genreId`)")
                if (lastId > 0) db.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, $lastId) WHERE name = 'tb_betray_goods'")
            }
        }

        /** 8(3.6): 수집 안 함을 상태 값에서 떼어 따로 둔 표시 */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_betray_goods ADD COLUMN goodsIsExcluded INTEGER NOT NULL DEFAULT 0")
                // 3.6 개발 중 상태 값으로 적었던 수집 안 함은 미보유 + 수집 안 함 표시로 옮긴다
                db.execSQL("UPDATE tb_betray_goods SET goodsIsExcluded = 1, goodsStatus = 'NOT_GOTTEN' WHERE goodsStatus = 'EXCLUDED'")
            }
        }

        /** 7(3.6): 위시를 상태 값에서 떼어 따로 둔 표시 */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_betray_goods ADD COLUMN goodsIsWish INTEGER NOT NULL DEFAULT 0")
                // 3.6 개발 중 상태 값으로 적었던 위시는 미보유 + 위시 표시로 옮긴다
                db.execSQL("UPDATE tb_betray_goods SET goodsIsWish = 1, goodsStatus = 'NOT_GOTTEN' WHERE goodsStatus = 'WISH'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tb_betray_series` (`genreId` INTEGER NOT NULL, `seriesNm` TEXT NOT NULL, " +
                        "`seriesImgPath` TEXT NOT NULL, `seriesIconPath` TEXT NOT NULL, PRIMARY KEY(`genreId`, `seriesNm`))"
                )
            }
        }

        /** 3: 사용자가 추가한 캐릭터(이름·사진) */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tb_betray_chara` (`genreId` INTEGER NOT NULL, `charaNm` TEXT NOT NULL, " +
                        "`charaImgPath` TEXT NOT NULL, PRIMARY KEY(`genreId`, `charaNm`))"
                )
            }
        }
    }
}
