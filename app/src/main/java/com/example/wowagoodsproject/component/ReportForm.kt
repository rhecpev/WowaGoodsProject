package com.example.wowagoodsproject.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.example.wowagoodsproject.BuildConfig
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.AppLocale
import com.example.wowagoodsproject.i18n.tr

/**
 * 오류·굿즈 제보 구글 폼(개발자 계정 'WuwaGoods 제보').
 * 앱 버전과 기기 정보는 미리 채워서 연다. 응답자는 로그인하지 않아도 되고 이메일도 모으지 않는다.
 * 질문을 지우거나 새로 만들면 entry 번호가 바뀌니, 폼을 고치면 '양식 미리 작성'으로 번호를 다시 확인한다.
 */
object ReportForm {
    private const val FORM_URL =
        "https://docs.google.com/forms/d/1Dmv58_HOkLh6fhm0vMSfXIbSJWIQO05fYIZ5594cjTw/viewform"
    private const val ENTRY_VERSION = "entry.1624813208"
    private const val ENTRY_DEVICE = "entry.2059565818"
    private const val ENTRY_TYPE = "entry.1131509291"
    private const val ENTRY_CONTENT = "entry.185542877"
    /** 폼의 '유형' 선택지 글자와 똑같아야 미리 골라진다 */
    private const val TYPE_WRONG_GOODS = "굿즈 정보 수정 / Wrong goods info"

    /** 미리 채운 폼 주소. [extra] 는 더 채울 칸(entry 번호 → 값) */
    fun url(extra: Map<String, String> = emptyMap()): String = Uri.parse(FORM_URL).buildUpon()
        .appendQueryParameter("usp", "pp_url")
        .appendQueryParameter(ENTRY_VERSION, versionText())
        .appendQueryParameter(ENTRY_DEVICE, deviceText())
        .apply { extra.forEach { (k, v) -> appendQueryParameter(k, v) } }
        .build().toString()

    /**
     * 굿즈 상세의 '정보가 틀려요': 유형을 '굿즈 정보 수정'으로 고르고, 내용 칸 맨 위에 어떤 굿즈인지 채운다.
     * 값은 데이터 저장소와 같은 원래 글자(한국어 키)라 화면 언어와 상관없이 바로 찾을 수 있다.
     * 사진은 기기 경로가 드러나지 않게 파일 이름만 넣는다.
     */
    internal fun goodsText(series: String, chara: String, category: String, price: String, imgPath: String): String =
        buildString {
            appendLine("series: $series")
            if (chara.isNotEmpty()) appendLine("chara: $chara")
            if (category.isNotEmpty()) appendLine("category: $category")
            if (price.isNotEmpty()) appendLine("price: $price")
            val image = imgPath.substringAfterLast('/')
            if (image.isNotEmpty()) appendLine("image: $image")
            appendLine("----")
        }

    fun openForGoods(context: Context, series: String, chara: String, category: String, price: String, imgPath: String) =
        launch(context, url(mapOf(
            ENTRY_TYPE to TYPE_WRONG_GOODS,
            ENTRY_CONTENT to goodsText(series, chara, category, price, imgPath)
        )))

    /** 예: 3.4 (22, play, ko) */
    internal fun versionText(): String =
        "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.FLAVOR}, ${AppLocale.dataLanguage()})"

    /** 예: samsung SM-S918N / Android 14 (SDK 34) */
    internal fun deviceText(): String =
        "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"

    /** 브라우저로 폼을 연다. 열 앱이 없으면 토스트로 알린다. */
    fun open(context: Context) = launch(context, url())

    /** 사진을 붙여 보낼 제보 메일 주소(개인정보처리방침의 문의 주소와 같다) */
    const val EMAIL = "hadowo1202@gmail.com"

    /**
     * 메일 앱으로 제보 메일을 연다. 받는 사람·제목·본문(앱 버전, 기기)을 채워 두고, 사진은 메일 앱에서 붙인다.
     * 메일 앱이 없으면 토스트로 주소를 알려 준다.
     */
    fun email(context: Context) {
        val body = buildString {
            appendLine(tr(R.string.report_mail_body))
            appendLine()
            appendLine()
            appendLine("----")
            appendLine("app: ${versionText()}")
            appendLine("device: ${deviceText()}")
        }
        // 받는 사람은 주소에도 넣는다(EXTRA_EMAIL 을 읽지 않는 메일 앱이 있다)
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$EMAIL"))
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(EMAIL))
            .putExtra(Intent.EXTRA_SUBJECT, tr(R.string.report_mail_subject))
            .putExtra(Intent.EXTRA_TEXT, body)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            AppToast.makeText(context, tr(R.string.report_mail_no_app, EMAIL), Toast.LENGTH_LONG).show()
        }
    }

    private fun launch(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            AppToast.makeText(context, tr(R.string.guide_cannot_open), Toast.LENGTH_SHORT).show()
        }
    }
}
