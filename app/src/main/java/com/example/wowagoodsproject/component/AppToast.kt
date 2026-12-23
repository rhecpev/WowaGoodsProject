package com.example.wowagoodsproject.component

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import android.widget.Toast
import com.example.wowagoodsproject.navigation.FLOATING_NAV_SPACE
import com.example.wowagoodsproject.navigation.usesFloatingNav

/**
 * 앱 공용 토스트. 태블릿에서는 떠 있는 하단 메뉴와 겹치지 않게 그 위에 띄운다.
 * 안드로이드 11부터 글자 토스트는 위치 지정이 무시되어, 이때만 직접 만든 뷰를 쓴다.
 * 직접 만든 뷰는 앱이 뒤에 있으면 시스템이 막으므로 그때는 기본 토스트로 띄운다.
 */
object AppToast {
    fun makeText(context: Context, text: CharSequence, duration: Int): Toast {
        if (!usesFloatingNav(context.resources.configuration) || !isForeground()) return Toast.makeText(context, text, duration)
        val density = context.resources.displayMetrics.density
        fun px(dp: Float) = (dp * density).toInt()
        val label = TextView(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            maxWidth = px(480f)
            setPadding(px(20f), px(12f), px(20f), px(12f))
            background = GradientDrawable().apply {
                setColor(0xFF3A3A3C.toInt())
                cornerRadius = px(24f).toFloat()
            }
        }
        return Toast(context).apply {
            this.duration = duration
            @Suppress("DEPRECATION")
            view = label
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, px(FLOATING_NAV_SPACE.value))
        }
    }

    private fun isForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }
}
