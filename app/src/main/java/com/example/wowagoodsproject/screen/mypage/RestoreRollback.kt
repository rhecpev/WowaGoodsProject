package com.example.wowagoodsproject.screen.mypage

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.example.wowagoodsproject.App
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 불러오기를 '전부 되거나 전혀 안 되거나'로 만든다. DB 가 여러 파일이라 트랜잭션 하나로 묶을 수 없어서,
 * 바꾸기 직전에 DB 파일을 복사해 두고([begin]) 끝까지 되면 버린다([finish]).
 * - 도중에 실패하거나 취소되면 [rollback] 이 복사본의 내용으로 되돌린다.
 * - 도중에 앱이 꺼지면 다음에 켤 때 DB 를 열기 전에 [recoverAtStart] 가 파일째 되돌린다.
 */
internal object RestoreRollback {
    private const val DIR = "restore_rollback"
    private const val WAL = "-wal"

    private fun dir(context: Context) = File(context.noBackupFilesDir, DIR)

    private fun databases(): List<RoomDatabase> = listOf(
        App.database, App.fanDatabase, App.changedGoodsDatabase, App.charaDatabase, App.newsDatabase, App.betrayDatabase
    )

    suspend fun begin() {
        val context = App.appContext
        val dir = dir(context)
        val tmp = File(dir.path + "_tmp")
        dir.deleteRecursively()
        tmp.deleteRecursively()
        if (!tmp.mkdirs()) throw IOException("mkdir $tmp")
        try {
            databases().forEach { db ->
                val name = db.openHelper.databaseName ?: return@forEach
                val file = context.getDatabasePath(name)
                // 쓰기를 막은 채 본 파일과 WAL 을 함께 복사해야 둘이 어긋나지 않는다
                db.withTransaction {
                    copySynced(file, File(tmp, name))
                    File(file.path + WAL).takeIf { it.exists() }?.let { copySynced(it, File(tmp, name + WAL)) }
                }
            }
            // 이름이 바뀐 뒤에야 복사가 끝난 것으로 본다
            if (!tmp.renameTo(dir)) throw IOException("rename $tmp")
        } catch (e: Throwable) {
            tmp.deleteRecursively()
            throw e
        }
    }

    fun finish() {
        val dir = dir(App.appContext)
        // 지우는 도중 꺼져도 되돌리지 않게, 이름부터 바꾼다
        val done = File(dir.path + "_done")
        done.deleteRecursively()
        if (dir.exists() && !dir.renameTo(done)) throw IOException("rename $dir")
        done.deleteRecursively()
    }

    /** 복사본이 있으면 그 내용으로 되돌린다. 못 되돌리면 복사본을 남겨 다음에 켤 때 되돌린다. */
    suspend fun rollback() {
        val dir = dir(App.appContext)
        if (!dir.exists()) return
        databases().forEach { db ->
            val saved = File(dir, db.openHelper.databaseName ?: return@forEach)
            if (!saved.exists()) return@forEach
            SQLiteDatabase.openDatabase(saved.path, null, SQLiteDatabase.OPEN_READWRITE).use { from ->
                db.withTransaction { copyRows(from, db) }
            }
        }
        finish()
    }

    private fun copyRows(from: SQLiteDatabase, db: RoomDatabase) {
        val to = db.openHelper.writableDatabase
        val tables = from.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite%' AND name NOT IN ('android_metadata', 'room_master_table')", null
        ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        // 표 순서와 상관없이 넣을 수 있게 외래 키는 끝날 때 한 번에 확인한다
        to.execSQL("PRAGMA defer_foreign_keys = ON")
        tables.forEach { to.execSQL("DELETE FROM `$it`") }
        tables.forEach { table ->
            from.rawQuery("SELECT * FROM `$table`", null).use { c ->
                val columns = c.columnNames.joinToString { "`$it`" }
                val marks = c.columnNames.joinToString { "?" }
                val insert = "INSERT INTO `$table` ($columns) VALUES ($marks)"
                while (c.moveToNext()) to.execSQL(insert, Array(c.columnCount) { i -> c.value(i) })
            }
        }
    }

    private fun Cursor.value(i: Int): Any? = when (getType(i)) {
        Cursor.FIELD_TYPE_NULL -> null
        Cursor.FIELD_TYPE_INTEGER -> getLong(i)
        Cursor.FIELD_TYPE_FLOAT -> getDouble(i)
        Cursor.FIELD_TYPE_BLOB -> getBlob(i)
        else -> getString(i)
    }

    /** 앱을 켤 때 DB 를 열기 전에 부른다. 파일을 옮기는 일이라 도중에 또 꺼져도 다음에 이어서 한다. */
    fun recoverAtStart(context: Context) {
        val dir = dir(context)
        if (!dir.exists()) return
        val names = dir.list().orEmpty().map { it.removeSuffix("-shm").removeSuffix("-journal").removeSuffix(WAL) }.distinct()
        names.forEach { name ->
            val target = context.getDatabasePath(name)
            val saved = File(dir, name)
            // 본 파일이 없으면 지난번에 본 파일까지 옮기고 꺼진 것이라 WAL 만 마저 옮긴다
            if (saved.exists()) {
                SIDE_FILES.forEach { File(target.path + it).delete() }
                move(saved, target)
            }
            File(dir, name + WAL).takeIf { it.exists() }?.let { move(it, File(target.path + WAL)) }
        }
        dir.deleteRecursively()
    }

    private val SIDE_FILES = listOf(WAL, "-shm", "-journal")

    private fun move(from: File, to: File) {
        if (!from.renameTo(to)) throw IOException("rename $from")
    }

    private fun copySynced(from: File, to: File) {
        from.inputStream().use { input ->
            FileOutputStream(to).use { out ->
                input.copyTo(out)
                out.fd.sync()
            }
        }
    }
}
