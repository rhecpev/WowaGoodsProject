package com.example.wowagoodsproject.db.changed

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [ChangedGoodsEntity::class, PurchaseHistErrorEntity::class], version = 6)
abstract class ChangedGoodsDatabase : RoomDatabase() {
    abstract fun changedGoodsDao(): ChangedGoodsDao

    companion object {
        /** 6(3.9): 사라진 굿즈가 위시였는지. 구매예정이면서 위시였던 옛 기록은 알 수 없어 꺼 둔다. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN oldIsWish INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE tb_changed_goods SET oldIsWish = 1 WHERE oldStatus = 'WISH'")
            }
        }

        /** 되돌릴 때 필요한 수량/구매 정보/배송 시작일 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN oldQuantity INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN oldPurchaseStore TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN oldPurchaseDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN oldReceiveDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN oldShippingDate TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 상태가 유지된 정보 변경 기록과, 바뀐 뒤 굿즈의 번호 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN statusKept INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN newUid INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 변경된 굿즈 화면에서 고친 기록의 확인 표시 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_changed_goods ADD COLUMN isChecked INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * 5(3.6): 사라진 굿즈에 걸려 있던 구매 정보를 기록 줄에서 떼어 hist_error 표로 옮긴다.
         * 아직 되돌리지 않은 구매예정 기록은 구매예정으로, 구매 정보가 적힌 보유 기록은 받은 구매로 옮긴다.
         * 굿즈 번호(oldUid)는 옛 기록에 없어 0 으로 둔다.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_purchase_hist_error` (`errorId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `changedId` INTEGER NOT NULL, `purchaseStore` TEXT NOT NULL, `purchaseDate` TEXT NOT NULL, `receiveDate` TEXT NOT NULL, `shippingDate` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `isReceived` INTEGER NOT NULL, FOREIGN KEY(`changedId`) REFERENCES `tb_changed_goods`(`changedId`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_purchase_hist_error_changedId` ON `tb_purchase_hist_error` (`changedId`)")
                db.execSQL("INSERT INTO tb_purchase_hist_error (changedId, purchaseStore, purchaseDate, receiveDate, shippingDate, quantity, isReceived) " +
                    "SELECT changedId, oldPurchaseStore, oldPurchaseDate, oldReceiveDate, " +
                    "CASE WHEN oldStatus = 'PENDING' THEN oldShippingDate ELSE '' END, " +
                    "MAX(1, oldQuantity), CASE WHEN oldStatus = 'GOTTEN' THEN 1 ELSE 0 END FROM tb_changed_goods " +
                    "WHERE isRestored = 0 AND statusKept = 0 AND (oldStatus = 'PENDING' OR " +
                    "(oldStatus = 'GOTTEN' AND (oldPurchaseStore != '' OR oldPurchaseDate != '' OR oldReceiveDate != ''))) ORDER BY changedId")
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_changed_goods_new` (`changedId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `changedTime` INTEGER NOT NULL, `oldSeries` TEXT NOT NULL, `oldChara` TEXT NOT NULL, `oldCategory` TEXT NOT NULL, `oldPrice` TEXT NOT NULL, `oldMemo` TEXT NOT NULL, `oldUrl` TEXT NOT NULL, `oldStatus` TEXT NOT NULL, `newSeries` TEXT NOT NULL, `newChara` TEXT NOT NULL, `newCategory` TEXT NOT NULL, `newPrice` TEXT NOT NULL, `newMemo` TEXT NOT NULL, `newUrl` TEXT NOT NULL, `changedDetail` TEXT NOT NULL, `oldQuantity` INTEGER NOT NULL, `isRestored` INTEGER NOT NULL, `statusKept` INTEGER NOT NULL, `newUid` INTEGER NOT NULL, `isChecked` INTEGER NOT NULL, `oldUid` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO tb_changed_goods_new (changedId, changedTime, oldSeries, oldChara, oldCategory, oldPrice, oldMemo, oldUrl, oldStatus, newSeries, newChara, newCategory, newPrice, newMemo, newUrl, changedDetail, oldQuantity, isRestored, statusKept, newUid, isChecked, oldUid) " +
                    "SELECT changedId, changedTime, oldSeries, oldChara, oldCategory, oldPrice, oldMemo, oldUrl, oldStatus, newSeries, newChara, newCategory, newPrice, newMemo, newUrl, changedDetail, " +
                    "CASE WHEN oldStatus = 'GOTTEN' THEN oldQuantity ELSE 1 END, isRestored, statusKept, newUid, isChecked, 0 FROM tb_changed_goods")
                var lastId = 0L
                db.query("SELECT seq FROM sqlite_sequence WHERE name = 'tb_changed_goods'").use { c -> if (c.moveToFirst()) lastId = c.getLong(0) }
                db.execSQL("DROP TABLE tb_changed_goods")
                db.execSQL("ALTER TABLE tb_changed_goods_new RENAME TO tb_changed_goods")
                if (lastId > 0) db.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, $lastId) WHERE name = 'tb_changed_goods'")
            }
        }
    }
}
