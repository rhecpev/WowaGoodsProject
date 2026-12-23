package com.example.wowagoodsproject.db.series

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tb_series")
data class SeriesEntity(
    @PrimaryKey(autoGenerate = true)
    val seriesId: Int = 0,
    val seriesNm: String = "",
    val seriesUrl: String = "",
    val seriesCountry: String = "",
    val seriesCharas: String = "",
    /** 발매일 */
    val seriesDate: String = "",
    /** 데이터에 추가된 날(yyyy-MM-dd). 홈 새소식의 '추가순' */
    val seriesAdded: String = "",
    /** 홈 새소식에서 읽었는지. 업데이트로 새로 들어온 시리즈만 안 읽음으로 넣는다 */
    val seriesIsRead: Boolean = true
)