package com.example.wowagoodsproject

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.io.File

/** 내보낸 스키마 파일(schemas/)대로 그 버전의 DB 파일을 만든다. 스키마는 Room 이 열 때 다시 확인한다. */
object MigrationSchema {
    fun create(context: Context, name: String, dbClass: Class<*>, version: Int, vararg inserts: String) {
        val json = JSONObject(File("schemas/${dbClass.name}/$version.json").readText()).getJSONObject("database")
        val entities = json.getJSONArray("entities")
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        file.delete()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                // 인덱스도 그 버전 그대로 만든다(배신 굿즈 굿즈 표의 genreId 인덱스 등).
                entity.optJSONArray("indices")?.let { idx ->
                    for (j in 0 until idx.length()) {
                        db.execSQL(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                    }
                }
            }
            val setup = json.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            inserts.forEach { db.execSQL(it) }
            db.version = version
        }
    }
}
