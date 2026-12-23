package com.example.wowagoodsproject

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.wowagoodsproject.db.changed.ChangedGoodsDatabase
import com.example.wowagoodsproject.db.character.CharaDatabase
import com.example.wowagoodsproject.db.betray.BetrayDatabase
import com.example.wowagoodsproject.db.fan.FanGoodsDatabase
import com.example.wowagoodsproject.db.official.GoodsDatabase
import kotlinx.coroutines.flow.first
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 예전 버전에서 쓰던 DB 를 지금 버전으로 올려 본다. 마이그레이션이 틀리면 앱을 켜자마자 꺼진다.
 * - 스키마 파일이 있는 버전(2.1 이후)은 그 파일대로 DB 를 만들어 올린다. 스키마가 맞는지는 Room 이 열 때 확인한다.
 * - 스키마 파일이 없는 버전(1.x~2.0, DB 버전 1~2)은 그때 Room 이 만들던 표를 그대로 만들어 올린다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val goodsMigrations = arrayOf(
        GoodsDatabase.MIGRATION_1_2, GoodsDatabase.MIGRATION_2_3, GoodsDatabase.MIGRATION_3_4, GoodsDatabase.MIGRATION_4_5,
        GoodsDatabase.MIGRATION_5_6, GoodsDatabase.MIGRATION_6_7, GoodsDatabase.MIGRATION_7_8,
        GoodsDatabase.MIGRATION_8_9, GoodsDatabase.MIGRATION_9_10, GoodsDatabase.MIGRATION_10_11,
        GoodsDatabase.MIGRATION_11_12, GoodsDatabase.MIGRATION_12_13, GoodsDatabase.MIGRATION_13_14, GoodsDatabase.MIGRATION_14_15,
        GoodsDatabase.MIGRATION_15_16, GoodsDatabase.MIGRATION_16_17
    )
    private val fanMigrations = arrayOf(
        FanGoodsDatabase.MIGRATION_1_2, FanGoodsDatabase.MIGRATION_2_3, FanGoodsDatabase.MIGRATION_3_4, FanGoodsDatabase.MIGRATION_4_5,
        FanGoodsDatabase.MIGRATION_5_6, FanGoodsDatabase.MIGRATION_6_7, FanGoodsDatabase.MIGRATION_7_8,
        FanGoodsDatabase.MIGRATION_8_9, FanGoodsDatabase.MIGRATION_9_10, FanGoodsDatabase.MIGRATION_10_11, FanGoodsDatabase.MIGRATION_11_12, FanGoodsDatabase.MIGRATION_12_13
    )

    private fun schemaDb(name: String, dbClass: Class<*>, version: Int, vararg inserts: String) =
        MigrationSchema.create(context, name, dbClass, version, *inserts)

    @Test
    fun 공식_굿즈_DB_3에서_8까지_올리면_스키마가_맞고_보유_기록이_남는다() = runBlocking {
        schemaDb("g3", GoodsDatabase::class.java, 3,
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo) VALUES ('2024-07-04','1.0','59위안','감심','인형',1,'GOTTEN','u','단품')")
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "g3").addMigrations(*goodsMigrations).build()
        val g = db.goodsDao().getAll().single()
        // 번호 칸이 생기기 전 굿즈는 DB 14 에서 임시 번호 -goodsId 를 받는다
        assertEquals(listOf("GOTTEN", 1, -1, "", "59위안"), listOf(g.goodsStatus, g.goodsQuantity, g.goodsUid, g.goodsShippingDate, g.goodsPrice))
        db.close()
    }

    @Test
    fun 공식_굿즈_DB_8에서_9로_올리면_인덱스가_생기고_보유_기록이_남는다() = runBlocking {
        schemaDb("g8", GoodsDatabase::class.java, 8,
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsUid) VALUES ('2024-07-04','1.0','59위안','감심','인형',1,'GOTTEN','u','단품','','타오바오','',2,'',77)")
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "g8").addMigrations(*goodsMigrations).build()
        val g = db.goodsDao().getByUid(77)!!
        assertEquals(listOf("GOTTEN", 2), listOf(g.goodsStatus, g.goodsQuantity))
        assertEquals(listOf(g.goodsUid), db.goodsDao().getBySeriesIn(listOf("1.0", "없음")).map { it.goodsUid })
        assertEquals(listOf("타오바오"), db.goodsDao().purchaseStores())
        // 인덱스로 찾는지(표 전체를 훑지 않는지)
        val plan = db.openHelper.readableDatabase.query("EXPLAIN QUERY PLAN SELECT * FROM tb_goods WHERE goodsSeries = '1.0'").use { c ->
            buildString { while (c.moveToNext()) append(c.getString(c.columnCount - 1)) }
        }
        assertTrue(plan, plan.contains("index_tb_goods_goodsSeries"))
        db.close()
    }

    @Test
    fun 위시를_상태로_적던_DB_를_올리면_미보유와_위시_표시로_바뀐다() = runBlocking {
        schemaDb("g11", GoodsDatabase::class.java, 11,
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsUid, goodsExtraQuantity, goodsCategoryTr, goodsMemoTr, goodsPriceTr) VALUES ('','1.0','','감심','인형',0,'WISH','','','','','',1,'',1,0,'','','')",
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsUid, goodsExtraQuantity, goodsCategoryTr, goodsMemoTr, goodsPriceTr) VALUES ('','1.0','','감심','배지',1,'GOTTEN','','','','','',2,'',2,0,'','','')")
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "g11").addMigrations(*goodsMigrations).build()
        val wished = db.goodsDao().getByUid(1)!!
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(wished.goodsStatus, "${wished.goodsIsWish}"))
        val owned = db.goodsDao().getByUid(2)!!
        assertEquals(listOf("GOTTEN", "false", "2"), listOf(owned.goodsStatus, "${owned.goodsIsWish}", "${owned.goodsQuantity}"))
        db.close()

        schemaDb("f10", FanGoodsDatabase::class.java, 10,
            "INSERT INTO tb_fan_goods (fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, fanGoodsIsGotten, fanGoodsStatus, fanGoodsMemo, fanGoodsPurchaseDate, fanGoodsPurchaseStore, fanGoodsReceiveDate, fanGoodsQuantity, fanGoodsShippingDate, fanGoodsExtraQuantity) VALUES ('','c1','','감심','키링','',0,'WISH','','','','',1,'',0)")
        val fdb = Room.databaseBuilder(context, FanGoodsDatabase::class.java, "f10").addMigrations(*fanMigrations).build()
        val f = fdb.fanGoodsDao().getAllFlow().first().single()
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(f.fanGoodsStatus, "${f.fanGoodsIsWish}"))
        fdb.close()

        val cls = com.example.wowagoodsproject.db.betray.BetrayDatabase::class.java
        schemaDb("b6", cls, 6,
            "INSERT INTO tb_betray_genre (genreId, genreNm, genreOrder, genreImgPath, genreIconPath) VALUES (1,'원신',1,'','')",
            "INSERT INTO tb_betray_goods (genreId, goodsKind, goodsRegDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsImgPath, goodsStatus, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsExtraQuantity) VALUES (1,'OFFICIAL','','s','','x','c','','WISH','','','','',1,'',0)")
        val bdb = Room.databaseBuilder(context, cls, "b6").addMigrations(com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_6_7, com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_7_8, BetrayDatabase.MIGRATION_8_9).build()
        val b = bdb.betrayDao().goodsOf(1).single()
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(b.goodsStatus, "${b.goodsIsWish}"))
        bdb.close()
    }

    @Test
    fun 수집_안_함을_상태로_적던_DB_를_올리면_미보유와_수집_안_함_표시로_바뀐다() = runBlocking {
        val cols = "goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsUid, goodsExtraQuantity, goodsCategoryTr, goodsMemoTr, goodsPriceTr"
        schemaDb("gx11", GoodsDatabase::class.java, 11,
            "INSERT INTO tb_goods ($cols) VALUES ('','1.0','','감심','인형',0,'EXCLUDED','','','','','',1,'',1,0,'','','')",
            "INSERT INTO tb_goods ($cols) VALUES ('','1.0','','감심','배지',0,'WISH','','','','','',1,'',2,0,'','','')",
            "INSERT INTO tb_goods ($cols) VALUES ('','1.0','','감심','카드',0,'PENDING','','','','샵','',1,'',3,0,'','','')")
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "gx11").addMigrations(*goodsMigrations).build()
        val ex = db.goodsDao().getByUid(1)!!
        assertEquals(listOf("NOT_GOTTEN", "true", "false"), listOf(ex.goodsStatus, "${ex.goodsIsExcluded}", "${ex.goodsIsWish}"))
        val wish = db.goodsDao().getByUid(2)!!
        assertEquals(listOf("NOT_GOTTEN", "false", "true"), listOf(wish.goodsStatus, "${wish.goodsIsExcluded}", "${wish.goodsIsWish}"))
        val pending = db.goodsDao().getByUid(3)!!
        assertEquals(listOf("PENDING", "false", "샵"), listOf(pending.goodsStatus, "${pending.goodsIsExcluded}", pending.goodsPurchaseStore))
        db.close()

        schemaDb("fx11", FanGoodsDatabase::class.java, 11,
            "INSERT INTO tb_fan_goods (fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, fanGoodsIsGotten, fanGoodsStatus, fanGoodsMemo, fanGoodsPurchaseDate, fanGoodsPurchaseStore, fanGoodsReceiveDate, fanGoodsQuantity, fanGoodsShippingDate, fanGoodsExtraQuantity, fanGoodsIsWish) VALUES ('','c1','','감심','키링','',0,'EXCLUDED','','','','',1,'',0,0)")
        val fdb = Room.databaseBuilder(context, FanGoodsDatabase::class.java, "fx11").addMigrations(*fanMigrations).build()
        val f = fdb.fanGoodsDao().getAllFlow().first().single()
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(f.fanGoodsStatus, "${f.fanGoodsIsExcluded}"))
        fdb.close()

        val cls = BetrayDatabase::class.java
        schemaDb("bx7", cls, 7,
            "INSERT INTO tb_betray_genre (genreId, genreNm, genreOrder, genreImgPath, genreIconPath) VALUES (1,'원신',1,'','')",
            "INSERT INTO tb_betray_goods (genreId, goodsKind, goodsRegDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsImgPath, goodsStatus, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsExtraQuantity, goodsIsWish) VALUES (1,'OFFICIAL','','s','','x','c','','EXCLUDED','','','','',1,'',0,0)")
        val bdb = Room.databaseBuilder(context, cls, "bx7").addMigrations(BetrayDatabase.MIGRATION_7_8, BetrayDatabase.MIGRATION_8_9).build()
        val b = bdb.betrayDao().goodsOf(1).single()
        assertEquals(listOf("NOT_GOTTEN", "true"), listOf(b.goodsStatus, "${b.goodsIsExcluded}"))
        bdb.close()
    }

    @Test
    fun 기본_키를_굿즈_번호로_바꾸면_번호가_없거나_겹치는_줄은_임시_번호를_받고_기록은_그대로다() = runBlocking {
        val cols = "goodsId, goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsUid, goodsExtraQuantity, goodsCategoryTr, goodsMemoTr, goodsPriceTr, goodsIsWish, goodsIsExcluded"
        schemaDb("g13", GoodsDatabase::class.java, 13,
            "INSERT INTO tb_goods ($cols) VALUES (5,'','1.0','59위안','감심','인형',1,'GOTTEN','u','단품','2026-01-01','샵','',3,'',3,1,'인형T','','',1,0)",
            "INSERT INTO tb_goods ($cols) VALUES (6,'','1.0','','감심','키링',0,'PENDING','','','','','2026-02-01',1,'2026-01-20',0,0,'','','',0,0)",
            "INSERT INTO tb_goods ($cols) VALUES (7,'','1.0','','감심','배지',0,'NOT_GOTTEN','','','','','',1,'',3,0,'','','',0,1)")
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "g13").addMigrations(*goodsMigrations).build()
        val all = db.goodsDao().getAll().associateBy { it.goodsUid }
        assertEquals(setOf(3, -6, -7), all.keys)
        val a = all.getValue(3)
        assertEquals(listOf("GOTTEN", 3, "샵", "2026-01-01", 1, true, "인형T"),
            listOf(a.goodsStatus, a.goodsQuantity, a.goodsPurchaseStore, a.goodsPurchaseDate, a.goodsExtraQuantity, a.goodsIsWish, a.goodsCategoryTr))
        val b = all.getValue(-6)
        assertEquals(listOf("PENDING", "2026-02-01", "2026-01-20"), listOf(b.goodsStatus, b.goodsReceiveDate, b.goodsShippingDate))
        assertEquals(true, all.getValue(-7).goodsIsExcluded)
        assertEquals("키링", db.goodsDao().getByUid(-6)!!.goodsCategory)
        db.close()
    }

    @Test
    fun 공식_굿즈_DB_4에서_7까지_어느_버전에서든_8로_올린다() = runBlocking {
        for (v in 4..8) {
            schemaDb("gv$v", GoodsDatabase::class.java, v)
            val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "gv$v").addMigrations(*goodsMigrations).build()
            assertEquals(0, db.goodsDao().count())
            db.close()
        }
    }

    @Test
    fun 이차창작_DB_3에서_7까지() = runBlocking {
        schemaDb("f3", FanGoodsDatabase::class.java, 3,
            "INSERT INTO tb_fan_goods (fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, fanGoodsIsGotten, fanGoodsStatus, fanGoodsMemo) VALUES ('','c1','5000','감심','키링','/x.jpg',1,'GOTTEN','')")
        val db = Room.databaseBuilder(context, FanGoodsDatabase::class.java, "f3").addMigrations(*fanMigrations).build()
        val f = db.fanGoodsDao().getAllFlow().first().single()
        assertEquals(listOf("GOTTEN", 1, "5000"), listOf(f.fanGoodsStatus, f.fanGoodsQuantity, f.fanGoodsPrice))
        db.close()
    }

    @Test
    fun 이차창작_DB_8에서_9로_올리면_시리즈_날짜가_빈_값으로_생기고_시리즈가_남는다() = runBlocking {
        schemaDb("f8", FanGoodsDatabase::class.java, 8,
            "INSERT INTO tb_fan_series (seriesNm, seriesImgPath, seriesIconPath) VALUES ('코믹','/b.webp','')")
        val db = Room.databaseBuilder(context, FanGoodsDatabase::class.java, "f8").addMigrations(*fanMigrations).build()
        val s = db.fanGoodsDao().allSeries().single()
        assertEquals(listOf("코믹", "/b.webp", ""), listOf(s.seriesNm, s.seriesImgPath, s.seriesDate))
        db.close()
    }

    @Test
    fun 배신_굿즈_DB_4에서_5로_올리면_시리즈_날짜가_빈_값으로_생기고_시리즈가_남는다() = runBlocking {
        val cls = com.example.wowagoodsproject.db.betray.BetrayDatabase::class.java
        schemaDb("b4", cls, 4,
            "INSERT INTO tb_betray_genre (genreId, genreNm, genreOrder, genreImgPath, genreIconPath) VALUES (1,'원신',1,'','')",
            "INSERT INTO tb_betray_series (genreId, seriesNm, seriesImgPath, seriesIconPath) VALUES (1,'1주년','','')")
        val db = Room.databaseBuilder(context, cls, "b4").addMigrations(
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_1_2,
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_2_3,
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_3_4,
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_4_5,
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_5_6,
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_6_7,
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_7_8,
            com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_8_9
        ).build()
        val s = db.betrayDao().seriesOf(1).single()
        assertEquals(listOf("1주년", ""), listOf(s.seriesNm, s.seriesDate))
        db.close()
    }

    @Test
    fun 변경_기록_DB_1에서_5까지() = runBlocking {
        schemaDb("c1", ChangedGoodsDatabase::class.java, 1,
            "INSERT INTO tb_changed_goods (changedTime, oldSeries, oldChara, oldCategory, oldPrice, oldMemo, oldUrl, oldStatus, newSeries, newChara, newCategory, newPrice, newMemo, newUrl, changedDetail, isRestored) VALUES (1,'s','c','k','p','m','u','GOTTEN','s','c','k','p2','m','u','d',0)")
        val db = Room.databaseBuilder(context, ChangedGoodsDatabase::class.java, "c1")
            .addMigrations(ChangedGoodsDatabase.MIGRATION_1_2, ChangedGoodsDatabase.MIGRATION_2_3, ChangedGoodsDatabase.MIGRATION_3_4, ChangedGoodsDatabase.MIGRATION_4_5, ChangedGoodsDatabase.MIGRATION_5_6).build()
        val r = db.changedGoodsDao().getAllFlow().first().single()
        assertEquals(listOf(1, false, 0, false, true), listOf(r.oldQuantity, r.statusKept, r.newUid, r.isChecked, r.canRestore))
        db.close()
    }

    @Test
    fun 다른_DB들도_지금_스키마_그대로_열린다() = runBlocking {
        // 시리즈·소식·업데이트 이력은 스키마 파일이 하나뿐이다. 앱의 빌더와 같은 방식으로 열리는지 본다.
        for ((name, cls, v) in listOf(
            Triple("series", com.example.wowagoodsproject.db.series.SeriesDatabase::class.java, 2),
            Triple("news", com.example.wowagoodsproject.db.news.NewsDatabase::class.java, 1),
            Triple("patch", com.example.wowagoodsproject.db.patchnote.PatchNoteDatabase::class.java, 1)
        )) {
            schemaDb(name, cls, v)
            @Suppress("UNCHECKED_CAST")
            val db = Room.databaseBuilder(context, cls as Class<androidx.room.RoomDatabase>, name).build()
            db.openHelper.writableDatabase // 스키마가 다르면 여기서 실패한다
            db.close()
        }
    }

    @Test
    fun 캐릭터_DB_2에서_3으로_올리면_선호_캐릭터에_지금_순서대로_우선순위를_매긴다() = runBlocking {
        schemaDb("chara2", CharaDatabase::class.java, 2,
            "INSERT INTO tb_character (charaId, charaNm, charaUrl, charaIsFavorite) VALUES (1,'감심','',0)",
            "INSERT INTO tb_character (charaId, charaNm, charaUrl, charaIsFavorite) VALUES (2,'금희','',1)",
            "INSERT INTO tb_character (charaId, charaNm, charaUrl, charaIsFavorite) VALUES (3,'카멜리아','',0)",
            "INSERT INTO tb_character (charaId, charaNm, charaUrl, charaIsFavorite) VALUES (4,'장리','',1)",
            "INSERT INTO tb_character (charaId, charaNm, charaUrl, charaIsFavorite) VALUES (5,'카를로타','',1)")
        val db = Room.databaseBuilder(context, CharaDatabase::class.java, "chara2")
            .addMigrations(CharaDatabase.MIGRATION_2_3).build()
        val orders = db.charaDao().getAll().associate { it.charaNm to it.charaFavoriteOrder }
        assertEquals(mapOf("감심" to 0, "금희" to 1, "카멜리아" to 0, "장리" to 2, "카를로타" to 3), orders)
        // 목록은 선호 우선순위 순서로 나온다.
        assertEquals(listOf("금희", "장리", "카를로타", "감심", "카멜리아"),
            db.charaDao().getAllFlow().first().map { it.charaNm })
        db.close()
    }

    // ── 스키마 파일이 없는 옛 DB ─────────────────────────────────────────

    /** 그 버전의 Room 이 만들던 모양 그대로 DB 파일을 만든다. */
    private fun legacyDb(name: String, version: Int, createSql: String, vararg inserts: String) {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        file.delete()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(createSql)
            inserts.forEach { db.execSQL(it) }
            db.version = version
        }
    }

    @Test
    fun 가격이_숫자이던_1_3부터_2_0까지의_공식_굿즈_DB를_올린다() = runBlocking {
        legacyDb(
            "legacy_goods", 2,
            "CREATE TABLE IF NOT EXISTS `tb_goods` (`goodsId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goodsReleaseDate` TEXT NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsPrice` INTEGER NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsIsGotten` INTEGER NOT NULL, `goodsUrl` TEXT NOT NULL, `goodsMemo` TEXT NOT NULL)",
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsUrl, goodsMemo) VALUES ('2024-07-04','1.0',59,'감심','인형',1,'u','단품')",
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsUrl, goodsMemo) VALUES ('2024-07-04','1.0',0,'감심','키링',0,'u','')"
        )
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "legacy_goods").addMigrations(*goodsMigrations).build()
        val all = db.goodsDao().getAll().sortedBy { it.goodsCategory }
        assertEquals(mapOf("인형" to "59", "키링" to ""), all.associate { it.goodsCategory to it.goodsPrice }) // 0 → 빈 값
        assertEquals("GOTTEN", all.single { it.goodsCategory == "인형" }.goodsStatus)
        db.close()
    }

    @Test
    fun 가격이_숫자이던_1_1_1_2의_메모_없는_공식_굿즈_DB_1을_올린다() = runBlocking {
        legacyDb(
            "legacy_goods_v1", 1,
            "CREATE TABLE IF NOT EXISTS `tb_goods` (`goodsId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goodsReleaseDate` TEXT NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsPrice` INTEGER NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsIsGotten` INTEGER NOT NULL, `goodsUrl` TEXT NOT NULL)",
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsUrl) VALUES ('','1.0',100,'감심','인형',1,'u')"
        )
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "legacy_goods_v1").addMigrations(*goodsMigrations).build()
        val g = db.goodsDao().getAll().single()
        assertEquals(listOf("100", "", "GOTTEN"), listOf(g.goodsPrice, g.goodsMemo, g.goodsStatus))
        db.close()
    }

    @Test
    fun 가격이_글자이던_1_0의_공식_굿즈_DB_2도_그대로_올린다() = runBlocking {
        legacyDb(
            "legacy_goods_text", 2,
            "CREATE TABLE IF NOT EXISTS `tb_goods` (`goodsId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goodsReleaseDate` TEXT NOT NULL, `goodsSeries` TEXT NOT NULL, `goodsPrice` TEXT NOT NULL, `goodsChara` TEXT NOT NULL, `goodsCategory` TEXT NOT NULL, `goodsIsGotten` INTEGER NOT NULL, `goodsUrl` TEXT NOT NULL, `goodsMemo` TEXT NOT NULL)",
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsUrl, goodsMemo) VALUES ('','1.0','59위안','감심','인형',1,'u','')"
        )
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "legacy_goods_text").addMigrations(*goodsMigrations).build()
        assertEquals("59위안", db.goodsDao().getAll().single().goodsPrice)
        db.close()
    }

    @Test
    fun 가격이_숫자이던_2차창작_DB_2를_올린다() = runBlocking {
        legacyDb(
            "legacy_fan", 2,
            "CREATE TABLE IF NOT EXISTS `tb_fan_goods` (`fanGoodsId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fanGoodsReleaseDate` TEXT NOT NULL, `fanGoodsSeries` TEXT NOT NULL, `fanGoodsPrice` INTEGER NOT NULL, `fanGoodsChara` TEXT NOT NULL, `fanGoodsCategory` TEXT NOT NULL, `fanGoodsImgPath` TEXT NOT NULL, `fanGoodsIsGotten` INTEGER NOT NULL, `fanGoodsMemo` TEXT NOT NULL)",
            "INSERT INTO tb_fan_goods (fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, fanGoodsIsGotten, fanGoodsMemo) VALUES ('','c1',15000,'감심','키링','/x.jpg',1,'m')"
        )
        val db = Room.databaseBuilder(context, FanGoodsDatabase::class.java, "legacy_fan").addMigrations(*fanMigrations).build()
        val f = db.fanGoodsDao().getAllFlow().first().single()
        assertEquals(listOf("15000", "GOTTEN", "m"), listOf(f.fanGoodsPrice, f.fanGoodsStatus, f.fanGoodsMemo))
        db.close()
    }

    @Test
    fun 추가_구매_칸이_생기는_3_6_DB로_올려도_보유_기록과_구매_정보가_남는다() = runBlocking {
        schemaDb("g9", GoodsDatabase::class.java, 9,
            "INSERT INTO tb_goods (goodsReleaseDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsIsGotten, goodsStatus, goodsUrl, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate, goodsUid) VALUES ('2024-07-04','1.0','59위안','감심','인형',0,'PENDING','u','단품','2026-01-01','타오바오','',2,'2026-01-03',77)")
        val db = Room.databaseBuilder(context, GoodsDatabase::class.java, "g9").addMigrations(*goodsMigrations).build()
        val g = db.goodsDao().getByUid(77)!!
        assertEquals(listOf("PENDING", 2, "2026-01-03", 0), listOf(g.goodsStatus, g.goodsQuantity, g.goodsShippingDate, g.goodsExtraQuantity))
        // 번역 칸(DB 11)은 비어 있다가 받은 번역으로 채워진다
        assertEquals(listOf("", "", ""), listOf(g.goodsCategoryTr, g.goodsMemoTr, g.goodsPriceTr))
        db.close()

        schemaDb("f9", FanGoodsDatabase::class.java, 9,
            "INSERT INTO tb_fan_goods (fanGoodsReleaseDate, fanGoodsSeries, fanGoodsPrice, fanGoodsChara, fanGoodsCategory, fanGoodsImgPath, fanGoodsIsGotten, fanGoodsStatus, fanGoodsMemo, fanGoodsPurchaseDate, fanGoodsPurchaseStore, fanGoodsReceiveDate, fanGoodsQuantity, fanGoodsShippingDate) VALUES ('','c1','5000','감심','키링','/x.jpg',1,'GOTTEN','','','','',3,'')")
        val fdb = Room.databaseBuilder(context, FanGoodsDatabase::class.java, "f9").addMigrations(*fanMigrations).build()
        val f = fdb.fanGoodsDao().getAllFlow().first().single()
        assertEquals(listOf("GOTTEN", 3, 0), listOf(f.fanGoodsStatus, f.fanGoodsQuantity, f.fanGoodsExtraQuantity))
        fdb.close()

        val cls = com.example.wowagoodsproject.db.betray.BetrayDatabase::class.java
        schemaDb("b5", cls, 5,
            "INSERT INTO tb_betray_genre (genreId, genreNm, genreOrder, genreImgPath, genreIconPath) VALUES (1,'원신',1,'','')",
            "INSERT INTO tb_betray_goods (goodsId, genreId, goodsKind, goodsRegDate, goodsSeries, goodsPrice, goodsChara, goodsCategory, goodsImgPath, goodsStatus, goodsMemo, goodsPurchaseDate, goodsPurchaseStore, goodsReceiveDate, goodsQuantity, goodsShippingDate) VALUES (5,1,'OFFICIAL','','s','','X','배지','','GOTTEN','','','','',2,'')")
        val bdb = Room.databaseBuilder(context, cls, "b5").addMigrations(com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_5_6, com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_6_7, com.example.wowagoodsproject.db.betray.BetrayDatabase.MIGRATION_7_8, BetrayDatabase.MIGRATION_8_9).build()
        val b = bdb.betrayDao().goodsById(5)!!
        assertEquals(listOf("GOTTEN", 2, 0), listOf(b.goodsStatus, b.goodsQuantity, b.goodsExtraQuantity))
        bdb.close()
    }
}
