package com.example.wowagoodsproject.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RectangleShape
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.AppLocale
import com.example.wowagoodsproject.i18n.tr

/**
 * 사용 가이드 사이트(wuwa-notices 저장소를 Vercel 로 배포). 앱에서 고른 언어의 가이드를 연다(/ko/ /en/ /ja/ /zh/).
 * 사이트에는 버전별 변경점 페이지도 있다(변경점 원문은 scripts/export_changelog.py 로 내보낸다).
 */
object UserGuide {
    const val BASE_URL = "https://wuwa-notices.vercel.app"

    private const val PREFS = "wowa_prefs"
    private const val KEY_PROMPTED = "guide_prompt_shown"

    /** 지금 앱 언어의 가이드 주소 */
    fun url(): String = "$BASE_URL/${AppLocale.dataLanguage()}/"

    /** 브라우저로 가이드를 연다. 열 앱이 없으면 토스트로 알린다. */
    fun open(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, tr(R.string.guide_cannot_open), Toast.LENGTH_SHORT).show()
        }
    }

    /** 첫 설치 안내 창을 아직 띄운 적이 없는지 */
    fun shouldPrompt(context: Context): Boolean =
        !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PROMPTED, false)

    fun markPrompted(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PROMPTED, true).apply()
    }
}

/** 처음 설치한 뒤 한 번 띄우는 사용 가이드 안내 창. 변경점 팝업과 같은 모양(각진 AlertDialog). */
@Composable
fun GuidePromptDialog(onOpen: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        shape = RectangleShape,
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.guide_prompt_title)) },
        text = { Text(tr(R.string.guide_prompt_body)) },
        confirmButton = { TextButton(onClick = onOpen) { Text(tr(R.string.guide_prompt_open)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(R.string.appupd_later)) } }
    )
}
