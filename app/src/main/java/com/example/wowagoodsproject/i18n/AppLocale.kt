package com.example.wowagoodsproject.i18n

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import com.example.wowagoodsproject.App
import java.util.Locale

/**
 * 앱 언어. [tag] 는 SharedPreferences("app_language") 에 저장하는 값이라 한 번 정하면 바꾸지 않는다.
 * '시스템(기기 언어 따르기)' 항목은 두지 않는다. 처음에는 기기 언어로 넷 중 하나를 고르고(넷 밖이면 영어),
 * 그 뒤로는 고른 언어 하나만 쓴다.
 */
/** [flag] 는 언어 고르기 창에 띄우는 국기 이모지 */
enum class AppLanguage(val tag: String, val nativeName: String, val flag: String) {
    KOREAN("ko", "한국어", "🇰🇷"),
    ENGLISH("en", "English", "🇺🇸"),
    JAPANESE("ja", "日本語", "🇯🇵"),
    CHINESE("zh-CN", "简体中文", "🇨🇳");

    companion object {
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }

        /** 기기 언어(앱이 입힌 언어가 아니라 시스템 설정)에 맞는 것. 넷 밖이면 영어. */
        fun device(): AppLanguage {
            val config = android.content.res.Resources.getSystem().configuration
            val l = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) config.locales[0] else @Suppress("DEPRECATION") config.locale
            return when (l?.language) {
                "ko" -> KOREAN
                "ja" -> JAPANESE
                "zh" -> CHINESE
                else -> ENGLISH
            }
        }
    }
}

/**
 * 화면 문구는 strings.xml(values=영어, values-ko/ja/zh-rCN), 공식 굿즈 데이터는 [DataTr] 로 번역한다.
 * DB·백업에 들어가는 값은 언어와 상관없이 늘 한글이다. 여기서는 '지금 어떤 언어로 보여 줄지' 만 정한다.
 *
 * 모든 Android 버전에서 고른 언어를 저장해 두고 액티비티를 만들 때마다 그 언어 하나로 감싼다([wrap]).
 * 시스템 앱별 언어(LocaleManager)에 맡기면 고른 언어 뒤에 기기 언어들이 붙어, 영어(전용 폴더 없이 values/ 기본)를
 * 고르면 기기의 다른 언어 문구가 잡히는 기기가 있었다(레노버 태블릿). 그래서 앱이 직접 한 언어만 입힌다.
 * 언어를 정하는 곳은 앱 안 한 곳뿐이다(기기 설정 → 앱 → 언어 항목은 두지 않는다).
 * 액티비티 밖(알림·워커·뷰모델)의 문구는 [tr] 로 읽는다.
 */
object AppLocale {
    private const val PREFS = "wowa_prefs"
    private const val KEY = "app_language"

    /** [tr] 이 읽는 언어가 적용된 컨텍스트. 언어를 바꾸면 다시 만든다. */
    @Volatile
    private var localized: Context? = null

    /**
     * 지금 로케일. [tr]·데이터 번역이 글자 하나 그릴 때마다 부르므로 설정(SharedPreferences)을 매번 읽지 않게 둔다.
     * 언어를 바꿀 때([set])와 액티비티를 새로 만들 때([invalidate], 기기 언어가 바뀌었을 수 있음) 비운다.
     */
    @Volatile
    private var cachedLocale: Locale? = null

    /** 고른 언어. 아직 고른 적이 없으면 기기 언어에 맞는 것. */
    fun selected(context: Context): AppLanguage = AppLanguage.fromTag(
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
    ) ?: AppLanguage.device()

    /** 언어를 직접 고른 적이 있는지. 처음 설치해 아직 안 골랐으면 첫 화면에서 고르게 한다. */
    fun hasChosen(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) != null

    /** 고른 언어로 바꾼다. 화면은 액티비티를 새로 만들어 다시 그린다. */
    fun set(activity: Activity, language: AppLanguage) {
        // commit: 바로 다시 만드는 액티비티가 새 값을 읽게 한다.
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language.tag).commit()
        localized = null
        cachedLocale = null
        refreshNotificationChannels(activity)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // 예전 버전이 시스템 앱별 언어에 넣어 둔 값이 남아 있으면 지운다(앱이 직접 입히는 언어와 섞이지 않게).
            val manager = activity.getSystemService(LocaleManager::class.java)
            if (manager != null && !manager.applicationLocales.isEmpty) {
                manager.applicationLocales = LocaleList.getEmptyLocaleList()
            }
        }
        // 시스템이 다시 만들어 주길 기다리지 않고 늘 직접 다시 만든다(레노버 태블릿에서는 다시 만들지 않아
        // 굿즈 정보만 바뀌고 메뉴·내비게이션 문구는 그대로였다).
        activity.recreate()
    }

    /**
     * 기기 설정의 알림 항목 이름을 새 언어로 바꾼다. 채널 이름은 등록할 때의 언어로 남아서, 그냥 두면 다음 알림이 올 때까지
     * 예전 언어로 보인다. 이미 만들어진 채널만 다시 등록한다(이름·설명만 바뀌고 사용자가 정한 켜기/끄기는 그대로).
     */
    private fun refreshNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(android.app.NotificationManager::class.java) ?: return
            val existing = manager.notificationChannels.mapTo(HashSet()) { it.id }
            if (com.example.wowagoodsproject.NewsNotifier.CHANNEL_ID in existing) com.example.wowagoodsproject.NewsNotifier.ensureChannel(context)
            if (com.example.wowagoodsproject.PendingGoodsNotifier.CHANNEL_ID in existing) com.example.wowagoodsproject.PendingGoodsNotifier.ensureChannel(context)
            if (com.example.wowagoodsproject.AppUpdater.CHANNEL_ID in existing) com.example.wowagoodsproject.AppUpdater.ensureChannel(context)
        }
    }

    /** 단위 테스트가 문구 언어를 정할 때 쓰는 시스템 속성(build.gradle 의 testOptions). 앱에서는 비어 있다. */
    private val testLang: String? = System.getProperty("wuwa.test.lang")

    /** 지금 보여 줄 로케일 */
    /** 단위 테스트가 한 테스트 안에서 언어를 바꿀 때 쓴다(앱에서는 늘 null). [testLang] 보다 앞선다. */
    @androidx.annotation.VisibleForTesting
    @Volatile
    internal var testOverride: String? = null

    fun locale(context: Context): Locale {
        testOverride?.let { return Locale.forLanguageTag(it) }
        testLang?.let { return Locale.forLanguageTag(it) }
        cachedLocale?.let { return it }
        return Locale.forLanguageTag(selected(context).tag).also { cachedLocale = it }
    }

    /** 액티비티의 attachBaseContext 에 끼워 고른 언어 하나를 입힌다. */
    fun wrap(base: Context): Context = withLocale(base, locale(base))

    private fun withLocale(base: Context, locale: Locale): Context {
        // 언어만 덮어쓴다. 기존 설정 전체를 복사해 넘기면 화면 방향·크기까지 그때 값으로 굳어,
        // 화면을 돌려도(이 앱은 돌릴 때 액티비티를 다시 만들지 않는다) 가로 배치가 그대로 남았다.
        val config = Configuration()
        config.setLocale(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    /** 고른 언어가 입혀진 앱 컨텍스트(알림·워커·토스트 문구용). */
    fun context(): Context {
        localized?.let { return it }
        val app = App.appContext
        return withLocale(app, locale(app)).also { localized = it }
    }

    /**
     * 액티비티가 새로 만들어질 때(언어가 바뀌었을 수 있음) 캐시를 비운다.
     * 데이터 번역표는 언어별로 읽어 두므로(언어가 다르면 알아서 다시 읽는다) 비우지 않고, 지금 언어 표를 뒤에서 미리 읽는다.
     */
    fun invalidate() {
        localized = null
        cachedLocale = null
        Thread({ DataTr.warmUp() }, "DataTr-warmUp").start()
    }

    /** 화면 문구·데이터 번역표에 쓰는 언어 코드: ko / en / ja / zh. 넷 밖의 언어는 영어. */
    fun dataLanguage(): String = when (runCatching { locale(App.appContext).language }.getOrDefault("ko")) {
        "ko" -> "ko"
        "ja" -> "ja"
        "zh" -> "zh"
        else -> "en"
    }
}

/**
 * 앱이 직접 읽는 화면 문구표(assets/i18n/strings_<lang>.json, gen_strings.py 가 strings.xml 과 함께 만든다).
 * 일부 롬(레노버 중국 내수판 ZUI)은 앱이 입힌 언어를 무시하고 기기 언어 문구를 꺼내 줘서,
 * 운영체제의 언어 고르기에 기대지 않고 고른 언어 문구를 여기서 찾는다. 표에 없으면 strings.xml 로 넘어간다.
 */
internal object UiStrings {
    private val tables = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
    private val names = java.util.concurrent.ConcurrentHashMap<Int, String>()

    private fun table(lang: String): Map<String, String> = tables.getOrPut(lang) {
        runCatching {
            val text = App.appContext.assets.open("i18n/strings_$lang.json").bufferedReader().use { it.readText() }
            val obj = com.google.gson.JsonParser.parseString(text).asJsonObject
            HashMap<String, String>(obj.size() * 2).apply { for ((k, v) in obj.entrySet()) put(k, v.asString) }
        }.getOrDefault(emptyMap())
    }

    fun get(@StringRes id: Int): String? {
        val name = names[id] ?: runCatching { App.appContext.resources.getResourceEntryName(id) }.getOrNull()?.also { names[id] = it }
        return name?.let { table(AppLocale.dataLanguage())[it] }
    }
}

/** 어디서나(컴포저블·뷰모델·알림) 쓰는 화면 문구. 언어를 바꾸면 액티비티가 다시 만들어지므로 그때 새 언어로 읽힌다. */
fun tr(@StringRes id: Int): String = UiStrings.get(id) ?: AppLocale.context().getString(id)

fun tr(@StringRes id: Int, vararg args: Any): String =
    UiStrings.get(id)?.let { String.format(AppLocale.locale(App.appContext), it, *args) }
        ?: AppLocale.context().getString(id, *args)
