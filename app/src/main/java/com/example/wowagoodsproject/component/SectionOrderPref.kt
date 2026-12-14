package com.example.wowagoodsproject.component

import android.content.Context
import com.example.wowagoodsproject.App
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 순서를 바꿀 수 있는 화면 묶음 하나(굿즈 상세의 묶음, 홈의 묶음 등) */
interface OrderedSection {
    /** 설정에 저장하는 값 */
    val id: String
    /** 마이페이지 순서 창에 보이는 이름 */
    val label: String
}

/**
 * 묶음 순서 설정. 마이페이지에서 고르면 실제 화면이 순서 바꾸기 모드로 열리고 묶음을 끌어서 바꾼다. 저장값은 "a,b,c".
 * 모르는 값은 버리고 빠진 묶음은 기본 순서대로 뒤에 붙인다(새 버전에서 묶음이 늘어도 그대로 보인다).
 */
open class SectionOrderPref<S : OrderedSection>(private val key: String, val DEFAULT: List<S>) {
    private val _order = MutableStateFlow(DEFAULT)
    val order: StateFlow<List<S>> get() { ensureLoaded(); return _order.asStateFlow() }
    private var loaded = false

    /** 실제 화면에서 순서를 바꾸는 중인지(마이페이지에서 켜고, 그 화면의 저장·취소가 끈다) */
    val editing = MutableStateFlow(false)

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val saved = runCatching {
            App.appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null)
        }.getOrNull()
        _order.value = parse(saved)
    }

    internal fun parse(saved: String?): List<S> {
        if (saved.isNullOrBlank()) return DEFAULT
        val read = saved.split(',').mapNotNull { id -> DEFAULT.find { it.id == id.trim() } }.distinct()
        return read + DEFAULT.filter { it !in read }
    }

    fun set(context: Context, order: List<S>) {
        loaded = true
        val fixed = parse(order.joinToString(",") { it.id })
        _order.value = fixed
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key, fixed.joinToString(",") { it.id }).apply()
    }

    /** [index] 칸을 [delta](−1 위, +1 아래)만큼 옮긴 순서. 끝을 넘으면 그대로. */
    fun move(order: List<S>, index: Int, delta: Int): List<S> {
        val to = index + delta
        if (index !in order.indices || to !in order.indices) return order
        return order.toMutableList().apply { add(to, removeAt(index)) }
    }

    private companion object {
        const val PREFS = "wowa_prefs"
    }
}
