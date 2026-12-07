package com.example.wowagoodsproject.ui.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * '절전 모드일 때 다크 테마' 설정.
 * 켜 두면 기기가 절전 모드인 동안 밝은 테마를 골랐어도 다크 테마로 그린다. 고른 테마(theme_mode)는 바꾸지 않는다.
 */
object PowerSaveDark {
    private const val PREFS = "wowa_prefs"
    private const val KEY = "dark_on_power_save"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private var loaded = false

    /** 저장값을 처음 한 번 읽는다(App.onCreate 이후에 부른다). */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        _enabled.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(context: Context, on: Boolean) {
        loaded = true
        _enabled.value = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
    }

    /** 설정이 켜져 있고 절전 모드면 밝은 테마 대신 다크 테마. 이미 어두운 테마면 그대로 둔다. */
    fun apply(theme: AppTheme, enabled: Boolean, powerSave: Boolean): AppTheme =
        if (enabled && powerSave && !theme.isDark) AppTheme.DARK else theme
}

/** 기기 절전 모드 여부. 켜고 끌 때마다 바뀐다. */
@Composable
fun rememberPowerSaveMode(): State<Boolean> {
    val context = LocalContext.current.applicationContext
    val pm = remember(context) { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    val state = remember(context) { mutableStateOf(pm.isPowerSaveMode) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                state.value = pm.isPowerSaveMode
            }
        }
        ContextCompat.registerReceiver(
            context, receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        // 화면을 다시 그리는 사이에 바뀌었을 수 있으니 등록하자마자 한 번 맞춘다.
        state.value = pm.isPowerSaveMode
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}
