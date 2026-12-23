package com.example.wowagoodsproject.component

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.navigation.usesFloatingNav
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 굿즈 목록의 보기 방식(리스트/그리드)과 그리드 한 줄 개수. 모든 굿즈 목록 화면이 한 값을 함께 쓴다.
 * 시리즈 카드 목록의 한 줄 개수([SeriesColumns])는 따로다.
 */
private object ListMode {
    private const val KEY_GRID = "grid_mode_shared"
    private const val KEY_COLUMNS = "grid_columns_shared"
    private val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)

    // 화면마다 따로 저장하던 때(3.7 까지)의 값은 공식 굿즈 목록 것을 이어받는다. 고른 적이 없으면 태블릿은 그리드, 휴대폰은 리스트
    val isGridMode = MutableStateFlow(prefs.getBoolean(KEY_GRID, prefs.getBoolean("grid_mode_series", usesFloatingNav(App.appContext.resources.configuration))))
    val gridColumns = MutableStateFlow(prefs.getInt(KEY_COLUMNS, prefs.getInt("grid_columns_series", 0)))

    fun setGridMode(grid: Boolean) {
        isGridMode.value = grid
        prefs.edit().putBoolean(KEY_GRID, grid).apply()
    }

    fun setColumns(columns: Int) {
        gridColumns.value = columns
        prefs.edit().putInt(KEY_COLUMNS, columns).apply()
    }
}

/** 굿즈 목록 화면이 쓰는 보기 방식. 어느 화면에서 바꿔도 다른 화면에 바로 반영된다. */
class ListModeViewModel : ViewModel() {

    val isGridMode: StateFlow<Boolean> = ListMode.isGridMode

    /** 사용자가 정한 한 줄 개수. 아직 안 정했으면 0 이고, 그때는 화면 너비에 맞춰 자동으로 놓는다. */
    val gridColumns: StateFlow<Int> = ListMode.gridColumns

    fun toggleGridMode() = ListMode.setGridMode(!isGridMode.value)

    fun setGridColumns(columns: Int) {
        val value = columns.coerceIn(GRID_COLUMNS_MIN, GRID_COLUMNS_MAX)
        if (value != gridColumns.value) ListMode.setColumns(value)
    }
}
