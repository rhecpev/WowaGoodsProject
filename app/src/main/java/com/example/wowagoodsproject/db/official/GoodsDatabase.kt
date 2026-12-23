package com.example.wowagoodsproject.db.official

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.wowagoodsproject.db.convertIntegerColumnToText

@Database(entities = [GoodsRow::class, GoodsPurchaseEntity::class, GoodsPurchaseHistEntity::class, GoodsConnectEntity::class], version = 17)
abstract class GoodsDatabase : RoomDatabase() {
    internal val sharingScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun close() {
        sharingScope.cancel()
        super.close()
    }

    abstract fun goodsDao(): GoodsDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsMemo TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.convertIntegerColumnToText("tb_goods", "goodsPrice")
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsStatus TEXT NOT NULL DEFAULT 'NOT_GOTTEN'")
                db.execSQL("UPDATE tb_goods SET goodsStatus = 'GOTTEN' WHERE goodsIsGotten = 1")
            }
        }

        /** 구매예정 굿즈의 구매일/구입처 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsPurchaseDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsPurchaseStore TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 구매예정 굿즈의 수령예정일 */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsReceiveDate TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 보유/구매예정 수량 */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsQuantity INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** 구매예정 굿즈의 배송 시작일 */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsShippingDate TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 원본 데이터의 굿즈 번호. 기존 굿즈는 다음 데이터 업데이트 때 내용으로 짝을 찾아 채운다. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsUid INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 9: 시리즈·굿즈 번호 인덱스(데이터는 그대로, 찾는 속도만) */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_goods_goodsSeries` ON `tb_goods` (`goodsSeries`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_goods_goodsUid` ON `tb_goods` (`goodsUid`)")
            }
        }

        /** 10(3.6): 보유 굿즈의 추가 구매 수량 */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsExtraQuantity INTEGER NOT NULL DEFAULT 0")
            }
        }
        /** 3.6: 고른 언어의 표시용 종류·메모·가격. 비워 두면 앱이 받은 번역에서 채운다. */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsCategoryTr TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsMemoTr TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsPriceTr TEXT NOT NULL DEFAULT ''")
            }
        }
        /** 17(3.9): 변경 기록을 굿즈에 옮기는 중이라는 표시([GoodsConnectEntity]) */
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_goods_connect` (`changedId` INTEGER NOT NULL, `targetUid` INTEGER NOT NULL, PRIMARY KEY(`changedId`))")
            }
        }
        /** 16(3.8): 고른 언어의 검색용 글(읽는 법 포함). 비워 두면 앱이 번역 칸과 함께 채운다. */
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsSearch TEXT NOT NULL DEFAULT ''")
            }
        }
        /**
         * 15(3.6): 구매예정을 굿즈 줄에서 떼어 구매예정 표(tb_goods_purchase)로, 받은 구매는 받은 기록 표(tb_goods_purchase_hist)로.
         * - 구매예정 굿즈 → 미보유 굿즈 + 구매예정 한 줄(수량·구매 정보·배송일)
         * - 추가 구매 중인 보유 굿즈 → 보유 굿즈 + 구매예정 한 줄(추가 수량·구매 정보)
         * - 구매 정보가 적힌 보유 굿즈(추가 구매 없음) → 받은 기록 한 줄(받은 날은 모름)
         * 굿즈 줄에는 보유/미보유와 보유 수량만 남긴다.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_goods_purchase` (`purchaseId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goodsUid` INTEGER NOT NULL, `purchaseStore` TEXT NOT NULL, `purchaseDate` TEXT NOT NULL, `receiveDate` TEXT NOT NULL, `shippingDate` TEXT NOT NULL, `quantity` INTEGER NOT NULL, FOREIGN KEY(`goodsUid`) REFERENCES `tb_goods`(`goodsUid`) ON UPDATE CASCADE ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_goods_purchase_goodsUid` ON `tb_goods_purchase` (`goodsUid`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_goods_purchase_hist` (`histId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `purchaseId` INTEGER NOT NULL, `goodsUid` INTEGER NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsPrice` TEXT NOT NULL, `goodsMemo` TEXT NOT NULL, `purchaseStore` TEXT NOT NULL, `purchaseDate` TEXT NOT NULL, `receiveDate` TEXT NOT NULL, `shippingDate` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `receivedDate` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_goods_purchase_hist_goodsUid` ON `tb_goods_purchase_hist` (`goodsUid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_goods_purchase_hist_purchaseId` ON `tb_goods_purchase_hist` (`purchaseId`)")

                db.execSQL("INSERT INTO tb_goods_purchase (goodsUid, purchaseStore, purchaseDate, receiveDate, shippingDate, quantity) " +
                    "SELECT goodsUid, goodsPurchaseStore, goodsPurchaseDate, goodsReceiveDate, goodsShippingDate, " +
                    "MAX(1, CASE WHEN goodsStatus = 'PENDING' THEN goodsQuantity ELSE goodsExtraQuantity END) FROM tb_goods " +
                    "WHERE goodsStatus = 'PENDING' OR (goodsStatus = 'GOTTEN' AND goodsExtraQuantity > 0) ORDER BY goodsUid")
                db.execSQL("INSERT INTO tb_goods_purchase_hist (purchaseId, goodsUid, goodsSeries, goodsChara, goodsCategory, goodsPrice, goodsMemo, purchaseStore, purchaseDate, receiveDate, shippingDate, quantity, receivedDate) " +
                    "SELECT 0, goodsUid, goodsSeries, goodsChara, goodsCategory, goodsPrice, goodsMemo, goodsPurchaseStore, goodsPurchaseDate, goodsReceiveDate, '', goodsQuantity, '' FROM tb_goods " +
                    "WHERE goodsStatus = 'GOTTEN' AND goodsExtraQuantity <= 0 AND (goodsPurchaseStore != '' OR goodsPurchaseDate != '' OR goodsReceiveDate != '') ORDER BY goodsUid")

                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_goods_new` (`goodsReleaseDate` TEXT NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsPrice` TEXT NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsIsGotten` INTEGER NOT NULL, `goodsStatus` TEXT NOT NULL, `goodsUrl` TEXT NOT NULL, `goodsMemo` TEXT NOT NULL, `goodsQuantity` INTEGER NOT NULL, `goodsUid` INTEGER NOT NULL, `goodsCategoryTr` TEXT NOT NULL, `goodsMemoTr` TEXT NOT NULL, `goodsPriceTr` TEXT NOT NULL, `goodsIsWish` INTEGER NOT NULL, `goodsIsExcluded` INTEGER NOT NULL, PRIMARY KEY(`goodsUid`))")
                db.execSQL("INSERT INTO tb_goods_new (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsQuantity, goodsUid, goodsCategoryTr, goodsMemoTr, goodsPriceTr, goodsIsWish, goodsIsExcluded) " +
                    "SELECT goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, " +
                    "CASE WHEN goodsStatus = 'GOTTEN' THEN 1 ELSE 0 END, " +
                    "CASE WHEN goodsStatus = 'GOTTEN' THEN 'GOTTEN' ELSE 'NOT_GOTTEN' END, " +
                    "goodsUrl, goodsMemo, CASE WHEN goodsStatus = 'GOTTEN' THEN goodsQuantity ELSE 1 END, goodsUid, goodsCategoryTr, goodsMemoTr, goodsPriceTr, goodsIsWish, " +
                    "CASE WHEN goodsStatus = 'NOT_GOTTEN' THEN goodsIsExcluded ELSE 0 END FROM tb_goods")
                db.execSQL("DROP TABLE tb_goods")
                db.execSQL("ALTER TABLE tb_goods_new RENAME TO tb_goods")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_goods_goodsSeries` ON `tb_goods` (`goodsSeries`)")
            }
        }
        /**
         * 14(3.6): 기본 키를 기기마다 매기던 goodsId 에서 원본 데이터의 굿즈 번호 goodsUid 로 바꾼다.
         * 번호가 없거나(2.6 전에 받아 두고 아직 업데이트를 받지 않은 굿즈) 번호가 겹치는 줄은 임시 번호 -goodsId 를 받는다.
         * 임시 번호 굿즈는 다음 굿즈 업데이트에서 내용으로 짝을 찾아 진짜 번호로 바뀐다(planGoodsSync).
         * 알림 기록도 새 번호로 옮긴다([com.example.wowagoodsproject.PendingGoodsNotifier.remapOfficialIds]).
         */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `tb_goods_new` (`goodsReleaseDate` TEXT NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsPrice` TEXT NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsIsGotten` INTEGER NOT NULL, `goodsStatus` TEXT NOT NULL, `goodsUrl` TEXT NOT NULL, `goodsMemo` TEXT NOT NULL, `goodsPurchaseDate` TEXT NOT NULL, `goodsPurchaseStore` TEXT NOT NULL, `goodsReceiveDate` TEXT NOT NULL, `goodsQuantity` INTEGER NOT NULL, `goodsShippingDate` TEXT NOT NULL, `goodsUid` INTEGER NOT NULL, `goodsExtraQuantity` INTEGER NOT NULL, `goodsCategoryTr` TEXT NOT NULL, `goodsMemoTr` TEXT NOT NULL, `goodsPriceTr` TEXT NOT NULL, `goodsIsWish` INTEGER NOT NULL, `goodsIsExcluded` INTEGER NOT NULL, PRIMARY KEY(`goodsUid`))")
                // 옛 번호 → 새 번호. 같은 번호가 여럿이면 가장 먼저 들어온 줄만 그 번호를 갖는다.
                db.execSQL("CREATE TEMP TABLE goods_id_map AS SELECT goodsId AS oldId, CASE WHEN goodsUid > 0 AND goodsId = (SELECT MIN(g2.goodsId) FROM tb_goods g2 WHERE g2.goodsUid = g.goodsUid) THEN goodsUid ELSE -goodsId END AS newId FROM tb_goods g")
                db.execSQL("INSERT INTO tb_goods_new (goodsUid, goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsExtraQuantity, goodsCategoryTr, goodsMemoTr, goodsPriceTr, goodsIsWish, goodsIsExcluded) SELECT m.newId, goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsExtraQuantity, goodsCategoryTr, goodsMemoTr, goodsPriceTr, goodsIsWish, goodsIsExcluded FROM tb_goods g JOIN goods_id_map m ON m.oldId = g.goodsId")
                val newIdOf = HashMap<Int, Int>()
                db.query("SELECT oldId, newId FROM goods_id_map").use { c -> while (c.moveToNext()) newIdOf[c.getInt(0)] = c.getInt(1) }
                db.execSQL("DROP TABLE goods_id_map")
                db.execSQL("DROP TABLE tb_goods")
                db.execSQL("ALTER TABLE tb_goods_new RENAME TO tb_goods")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tb_goods_goodsSeries` ON `tb_goods` (`goodsSeries`)")
                // 알림 기록(SharedPreferences)은 DB 밖이라 실패해도 굿즈 이전은 그대로 둔다
                runCatching {
                    com.example.wowagoodsproject.PendingGoodsNotifier.remapOfficialIds(com.example.wowagoodsproject.App.appContext, newIdOf)
                }
            }
        }
        /** 13(3.6): 수집제외를 상태 값에서 떼어 따로 둔 표시 */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsIsExcluded INTEGER NOT NULL DEFAULT 0")
                // 3.6 개발 중 상태 값으로 적었던 수집제외는 미보유 + 수집제외 표시로 옮긴다
                db.execSQL("UPDATE tb_goods SET goodsIsExcluded = 1, goodsStatus = 'NOT_GOTTEN', goodsIsGotten = 0 WHERE goodsStatus = 'EXCLUDED'")
            }
        }
        /** 12(3.6): 위시를 상태 값에서 떼어 따로 둔 표시 */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tb_goods ADD COLUMN goodsIsWish INTEGER NOT NULL DEFAULT 0")
                // 3.6 개발 중 상태 값으로 적었던 위시는 미보유 + 위시 표시로 옮긴다
                db.execSQL("UPDATE tb_goods SET goodsIsWish = 1, goodsStatus = 'NOT_GOTTEN', goodsIsGotten = 0 WHERE goodsStatus = 'WISH'")
            }
        }
    }
}