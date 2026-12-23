package com.example.wowagoodsproject.component

import android.content.Context
import com.example.wowagoodsproject.App
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 시리즈 목록 한 줄에 놓는 카드 수(1~10). 마이페이지 '화면 순서'에서 고른다. 고른 적이 없으면 휴대폰은 1, 태블릿은 2~3. */
object SeriesColumns {
    const val MIN = 1
    const val MAX = 10
    private const val PREFS = "wowa_prefs"
    private const val KEY = "series_columns"

    private val _count = MutableStateFlow(MIN)
    private var loaded = false
    val count: StateFlow<Int>
        get() {
            if (!loaded) {
                loaded = true
                _count.value = runCatching {
                    App.appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, defaultCount())
                }.getOrDefault(MIN).coerceIn(MIN, MAX)
            }
            return _count.asStateFlow()
        }

    private fun defaultCount(): Int {
        val c = App.appContext.resources.configuration
        return when {
            !com.example.wowagoodsproject.navigation.usesFloatingNav(c) -> MIN
            c.smallestScreenWidthDp >= 720 -> 3
            else -> 2
        }
    }

    /** 공식 탭에서 개수를 바꾸는 중인지(하단 메뉴 대신 막대·저장·취소 줄이 온다) */
    val editing = MutableStateFlow(false)
    /** 바꾸는 중 미리 보이는 개수. 저장해야 [count] 에 남는다 */
    val draft = MutableStateFlow(MIN)

    fun startEdit() {
        draft.value = count.value
        editing.value = true
    }

    fun set(context: Context, value: Int) {
        loaded = true
        val v = value.coerceIn(MIN, MAX)
        _count.value = v
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, v).apply()
    }
}
