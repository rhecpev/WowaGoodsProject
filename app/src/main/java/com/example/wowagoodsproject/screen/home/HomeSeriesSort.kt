package com.example.wowagoodsproject.screen.home

import android.content.Context
import com.example.wowagoodsproject.App
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 홈 새소식 정렬: 추가순(데이터에 들어온 날) · 날짜순(발매일). 앱을 다시 열어도 유지 */
object HomeSeriesSort {
    private const val KEY = "home_series_sort_added"
    private val prefs get() = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
    private val _byAdded by lazy { MutableStateFlow(prefs.getBoolean(KEY, true)) }

    /** true 면 추가순(기본) */
    val byAdded: StateFlow<Boolean> get() = _byAdded

    fun set(byAdded: Boolean) {
        _byAdded.value = byAdded
        prefs.edit().putBoolean(KEY, byAdded).apply()
    }
}
