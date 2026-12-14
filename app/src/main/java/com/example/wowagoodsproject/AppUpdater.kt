package com.example.wowagoodsproject

import com.example.wowagoodsproject.i18n.tr

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.example.wowagoodsproject.ui.theme.AppStyles
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.requestAppUpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 앱 자체 업데이트(깃허브 릴리즈).
 *  1. 최신 릴리즈와 거기 붙은 APK 를 확인한다([fetchLatest]).
 *  2. APK 를 앱 캐시에 받는다. 같은 버전을 이미 다 받아 두었으면 다시 받지 않는다(깃허브 다운로드 수가 두 번 세지지 않게).
 *  3. 안드로이드 설치 화면을 띄운다. 마지막 '설치'는 안드로이드가 늘 사람에게 묻는다(자동 설치는 안 된다).
 *     처음 한 번은 이 앱의 '출처를 알 수 없는 앱 설치' 허용이 필요하다.
 * 릴리즈에 APK 가 없으면 예전처럼 릴리즈 페이지를 연다.
 * 업데이트 APK 는 기기에 깔린 앱과 같은 키로 서명돼 있어야 덮어 설치된다.
 *
 * 플레이 빌드([selfUpdate] = false, com.wuwagoods.app)는 플레이에도, 깃허브 릴리즈에도(플레이가 서명한 범용 APK) 같은 파일로 나간다.
 * 스스로 받아 설치하지 않는다(플레이 정책). 어디서 깔았느냐에 따라 업데이트 길을 고른다([Route]).
 *  1. 플레이 스토어로 깔았으면: 깃허브는 보지 않고 플레이 인앱 업데이트로 플레이에 새 버전이 있는지 확인한다([checkPlay]).
 *     있으면 같은 '새 버전' 창을 띄우고, '업데이트'를 누르면 플레이의 업데이트 화면이 앱 위에 떠 받아 설치한다
 *     (자동 업데이트를 꺼 둔 사용자도 알게 된다). 버전 이름은 플레이가 알려 주지 않아 보이지 않는다.
 *  2. 깃허브 APK 로 깔았고 기기에 플레이 스토어가 있고 앱이 스토어에 공개돼 있으면: 새 버전을 알리고 스토어 페이지로 보낸다
 *     (서명이 같아 플레이가 그대로 덮어 업데이트한다).
 *  3. 그 밖에는: 새 버전을 알리고 깃허브 릴리즈 페이지를 연다. 받아서 설치하는 것은 사용자가 한다.
 *
 * 옛 깃허브판(github 빌드, com.example.wowagoodsproject)은 마지막 버전이다. 새 버전이 나오면 업데이트 대신
 * '새 앱으로 옮기기'([State.Migrate])를 띄운다: 새 앱 받기(스토어가 되면 스토어, 아니면 릴리즈 APK 를 받아 설치) →
 * 데이터 옮기기(백업 zip 을 만들어 새 앱의 불러오기 확인 창으로 바로 넘긴다).
 */
object AppUpdater {

    /** 앞으로 쓰는 앱(플레이·깃허브 공통). 옛 깃허브판이 옮겨 갈 곳. */
    const val NEW_PACKAGE = "com.wuwagoods.app"
    private const val PLAY_STORE_PACKAGE = "com.android.vending"
    /** 옛 깃허브판이 새 앱에 백업 zip 을 넘길 때 쓰는 동작(새 앱 MainActivity 가 받는다) */
    const val ACTION_IMPORT_BACKUP = "com.wuwagoods.action.IMPORT_BACKUP"
    private const val RELEASE_API = "https://api.github.com/repos/rhecpev/WowaGoodsProject/releases/latest"
    const val RELEASE_PAGE = "https://github.com/rhecpev/WowaGoodsProject/releases/latest"
    internal const val CHANNEL_ID = "app_update"
    // 굿즈 알림(0~7,000,000 대)·소식 알림과 겹치지 않는 번호. PendingIntent 요청 코드로도 쓴다.
    private const val NOTIFICATION_ID = Int.MAX_VALUE - 1
    private const val PREF_NOTIFIED = "app_update_notified_version"
    /** 설치 허용을 기다리는 버전. 허용을 바꾸면 안드로이드가 앱 프로세스를 다시 띄워 메모리 상태가 사라지므로 적어 둔다. */
    private const val PREF_PENDING_INSTALL = "app_update_pending_install"

    /** 최신 릴리즈. [apkUrl] 이 null 이면 릴리즈에 APK 가 붙어 있지 않다. */
    data class Release(val tag: String, val notes: String, val apkUrl: String?, val apkName: String, val apkSize: Long) {
        val isNewer: Boolean get() = isNewerVersion(tag, BuildConfig.VERSION_NAME)
        /** 화면에 보일 버전: 태그에 v 가 붙었든 안 붙었든 'v3.0.1' 로 맞춘다 */
        val display: String get() = "v" + versionOf(tag)
    }

    /** 새 버전을 어디로 받는지 */
    enum class Route {
        /** 앱이 받아 설치 화면까지 띄운다(옛 깃허브판) */
        INSTALL,
        /** 플레이 스토어 페이지를 연다 */
        PLAY,
        /** 깃허브 릴리즈 페이지를 연다 */
        PAGE
    }

    sealed interface State {
        data object Idle : State
        data object Checking : State
        /** 새 버전이 있다(받을지 묻는다) */
        data class Available(val release: Release, val route: Route = Route.INSTALL, val playInfo: AppUpdateInfo? = null) : State
        /**
         * 옛 깃허브판: 새 앱으로 옮겨 달라고 안내한다. [playListed] 면 새 앱을 플레이 스토어에서 받고,
         * 아니면 [release] 의 APK 를 받아 설치한다.
         */
        data class Migrate(val release: Release, val playListed: Boolean) : State
        /** 옛 깃허브판: 새 앱에 넘길 백업 zip 을 만드는 중 */
        data class Exporting(val fraction: Float) : State
        data class Downloading(val release: Release, val fraction: Float) : State
        /** 받았는데 '출처를 알 수 없는 앱 설치' 허용이 필요하다 */
        data class NeedPermission(val release: Release, val file: File) : State
        /** 다 받았는데 앱이 뒤에 있어 설치 화면을 띄우지 못했다(안드로이드 10+ 는 백그라운드에서 화면을 못 띄운다) */
        data class ReadyToInstall(val release: Release, val file: File) : State
        /** [file] 은 이미 받아 둔 APK(있으면 '다시 시도'가 다시 받지 않고 설치한다) */
        data class Failed(val release: Release?, val message: String, val file: File? = null) : State
    }

    /** 이 빌드가 깃허브 릴리즈로 스스로 업데이트하는지(옛 깃허브판 true, play 빌드 false). */
    val selfUpdate: Boolean get() = BuildConfig.SELF_UPDATE

    /** 플레이 스토어로 설치했는지. 그러면 플레이가 업데이트를 맡으니 앱은 새 버전을 확인하지 않는다. */
    fun installedFromPlay(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) pm.getInstallSourceInfo(context.packageName).installingPackageName
        else @Suppress("DEPRECATION") pm.getInstallerPackageName(context.packageName)
        installer == PLAY_STORE_PACKAGE
    }.getOrDefault(false)

    /** 깃허브 릴리즈로 새 버전을 확인하는지. 플레이로 깐 플레이 빌드만 확인하지 않는다. */
    val checksRelease: Boolean by lazy { selfUpdate || !installedFromPlay(App.appContext) }

    /** 플레이로 깐 앱: 플레이에 올라온 새 버전(없으면 null). 마이페이지 '현재 버전' 줄이 본다. */
    private val _playUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val playUpdate: StateFlow<AppUpdateInfo?> = _playUpdate

    /**
     * 플레이에 이 앱의 새 버전이 있는지 플레이 스토어에 묻는다(플레이로 깐 앱만 답을 받는다).
     * 플레이 업데이트 화면이 도중에 멈춘 것(DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS)도 새 버전으로 본다.
     * 확인하지 못하면(플레이 스토어 없음·인터넷 등) null.
     */
    suspend fun checkPlay(context: Context): AppUpdateInfo? {
        val info = try {
            AppUpdateManagerFactory.create(context.applicationContext).requestAppUpdateInfo()
        } catch (e: CancellationException) {
            throw e // 멈추는 중이면 '새 버전 없음'으로 이어 가지 않는다
        } catch (e: Exception) {
            null
        }
        val available = info?.takeIf {
            it.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ||
                it.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
        }
        _playUpdate.value = available
        return available
    }

    /** 플레이 새 버전 안내 창 상태. 버전 이름은 플레이가 주지 않아 비워 둔다(창이 버전 줄을 감춘다). */
    private fun playState(info: AppUpdateInfo): State =
        State.Available(Release(tag = "", notes = "", apkUrl = null, apkName = "", apkSize = -1L), Route.PLAY, playInfo = info)

    /** 앱을 켤 때: 플레이에 새 버전이 있으면 안내 창을 띄운다(하루 한 번, '나중에'를 눌렀으면 일주일 뒤). */
    suspend fun offerPlay(context: Context) {
        if (checksRelease) return
        val info = checkPlay(context) ?: return
        val key = "play:${info.availableVersionCode()}"
        if (key == offeredTag || !canOffer(context, key)) return
        if (_state.value is State.Idle) {
            offeredTag = key
            promptKey = key
            snoozeOffer(context, key, 1)
            _state.value = playState(info)
        }
    }

    /**
     * 플레이 업데이트 화면을 앱 위에 띄운다(전체 화면: 받기 → 설치 → 앱 다시 시작). 플레이가 이 방식을 허락하지 않거나
     * 띄우지 못하면 플레이 스토어의 앱 페이지를 연다.
     */
    fun startPlayUpdate(activityContext: Context, info: AppUpdateInfo) {
        val activity = activityContext.findActivity()
        val appContext = activityContext.applicationContext
        val started = activity != null && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) && runCatching {
            AppUpdateManagerFactory.create(activity.applicationContext)
                .startUpdateFlow(info, activity, AppUpdateOptions.defaultOptions(AppUpdateType.IMMEDIATE))
                // 띄운 뒤에 실패해도(이미 쓴 info, 플레이 내부 오류) 스토어 페이지로 넘긴다. 사용자가 닫은 것은 실패가 아니다.
                .addOnFailureListener { openStorePage(appContext) }
            true
        }.getOrDefault(false)
        if (!started) openStorePage(activityContext)
    }

    private fun Context.findActivity(): android.app.Activity? {
        var c: Context? = this
        while (c is android.content.ContextWrapper) {
            if (c is android.app.Activity) return c
            c = c.baseContext
        }
        return null
    }

    /** 기기에 플레이 스토어가 있고 켜져 있는지 */
    fun playStoreUsable(context: Context): Boolean = runCatching {
        context.packageManager.getApplicationInfo(PLAY_STORE_PACKAGE, 0).enabled
    }.getOrDefault(false)

    /** 새 앱이 이 기기에 깔려 있는지(옛 깃허브판이 '데이터 옮기기'를 보일지 정한다) */
    fun newAppInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(NEW_PACKAGE, 0); true
    }.getOrDefault(false)

    /**
     * 앱이 플레이 스토어에 공개돼 있는지. 비공개 테스트 중에는 스토어 웹 페이지가 404 라 테스터가 아니면 못 받는다.
     * 확인하지 못하면(인터넷 등) false 로 보고 깃허브로 보낸다.
     */
    suspend fun listedOnPlay(packageName: String = NEW_PACKAGE): Boolean {
        // 앱을 켜 둔 동안은 한 번 확인한 값을 쓴다. 구글 접속이 느린 곳에서 시작 창이 매번 늦어지지 않게 시간도 짧게 둔다.
        listedCache[packageName]?.let { return it }
        val listed = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL("https://play.google.com/store/apps/details?id=$packageName&hl=en").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4_000; readTimeout = 4_000; instanceFollowRedirects = true
                }
                try { conn.responseCode == 200 } finally { conn.disconnect() }
            }.getOrDefault(false)
        }
        listedCache[packageName] = listed
        return listed
    }
    private val listedCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** 새 버전을 어디로 받을지(플레이 빌드를 깃허브 APK 로 깐 경우) */
    private suspend fun routeFor(context: Context): Route = when {
        selfUpdate -> Route.INSTALL
        playStoreUsable(context) && listedOnPlay(context.packageName) -> Route.PLAY
        else -> Route.PAGE
    }

    /** 새 버전 [r] 을 알리는 창 상태. 옛 깃허브판은 업데이트 대신 새 앱으로 옮기기를 안내한다. */
    private suspend fun stateFor(context: Context, r: Release): State =
        if (selfUpdate) State.Migrate(r, playListed = playStoreUsable(context) && listedOnPlay(NEW_PACKAGE))
        else State.Available(r, routeFor(context))

    /** 화면에 돌아올 때마다 바뀐다. 옮기기 창이 새 앱 설치 여부를 다시 보게 한다. */
    private val _resumeTick = MutableStateFlow(0)
    val resumeTick: StateFlow<Int> = _resumeTick
    fun onResume() {
        awaitingReturn = false
        _resumeTick.value++
    }
    /** 데이터를 새 앱으로 넘기고 아직 이 앱으로 돌아오지 않았는지 */
    @Volatile private var awaitingReturn = false

    /** 플레이 스토어의 앱 페이지([id], 기본은 이 앱)를 연다. 플레이 스토어 앱을 못 열면 웹 페이지로 연다. */
    fun openStorePage(context: Context, id: String = context.packageName) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))
            .setPackage("com.android.vending")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(market)
        } catch (e: Exception) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    /** 앱 화면이 앞에 있는지. MainActivity 의 onResume/onPause 가 적는다. */
    @Volatile var inForeground: Boolean = false

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state
    // 한 작업이 예외로 끝나도 scope 전체가 취소되어 다음 확인이 멈추지 않게 SupervisorJob 을 둔다.
    private val scope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    /** 깃허브에서 최신 릴리즈를 읽는다(하루 한 번 제한 없음). */
    suspend fun fetchLatest(): Release = withContext(Dispatchers.IO) {
        val conn = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        val json = try {
            val code = conn.responseCode
            if (code == 403 || code == 429) throw IllegalStateException(tr(R.string.appupd_check_blocked))
            if (code !in 200..299) throw IllegalStateException(tr(R.string.appupd_server_code, code))
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
        val tag = json.getString("tag_name")
        val assets = json.optJSONArray("assets")
        var apk: JSONObject? = null
        if (assets != null) for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name").endsWith(".apk", ignoreCase = true)) { apk = a; break }
        }
        App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE).edit()
            .putString("cached_latest_version", tag).apply()
        Release(
            tag = tag,
            notes = json.optString("body", ""),
            apkUrl = apk?.optString("browser_download_url")?.takeIf { it.isNotEmpty() },
            apkName = apk?.optString("name").orEmpty(),
            apkSize = apk?.optLong("size", -1L) ?: -1L
        )
    }

    /**
     * 지금 확인한다(마이페이지 '현재 버전', 알림). 최신이면 [toastIfLatest] 일 때 토스트로 알리고,
     * 새 버전이면 받을지 묻는 창을 띄운다. [onChecked] 는 확인한 최신 버전 이름.
     */
    fun checkNow(activityContext: Context, toastIfLatest: Boolean = true, onChecked: (String) -> Unit = {}) {
        // 앱 수명 scope 에서 쓰므로 액티비티를 붙잡지 않게 앱 context 로 토스트를 띄운다.
        val context = activityContext.applicationContext
        // 플레이로 깐 플레이 빌드는 깃허브 대신 플레이에 묻는다. 새 버전이면 안내 창, 아니면(확인 못 함 포함) 스토어 페이지.
        if (!checksRelease) {
            if (_state.value !is State.Idle && _state.value !is State.Failed) return
            _state.value = State.Checking
            scope.launch {
                val info = checkPlay(context)
                if (info != null) {
                    promptKey = "play:${info.availableVersionCode()}"
                    _state.value = playState(info)
                }
                else {
                    _state.value = State.Idle
                    openStorePage(context)
                }
            }
            return
        }
        // 이미 창이 떠 있으면(받을지 묻는 중·설치 허용 안내 등) 다시 확인해 덮어쓰지 않는다. 실패 창에서는 다시 확인해도 된다.
        if (_state.value !is State.Idle && _state.value !is State.Failed) return
        _state.value = State.Checking
        scope.launch {
            try {
                // 앱 시작 확인과 같은 결과를 나눠 쓰게 UpdateManager 를 거친다(GitHub API 를 두 번 부르지 않게).
                val r = UpdateManager.refreshAppUpdate()
                offeredTag = r.tag
                onChecked(r.tag)
                if (r.isNewer) {
                    promptKey = r.tag
                    _state.value = stateFor(context, r)
                }
                else {
                    _state.value = State.Idle
                    if (toastIfLatest) Toast.makeText(context, tr(R.string.appupd_latest_toast, BuildConfig.VERSION_NAME), Toast.LENGTH_SHORT).show()
                }
            } catch (e: CancellationException) {
                // 화면을 떠나 확인이 취소된 것은 실패가 아니다. 알리지 않고 멈춘다.
                _state.value = State.Idle
                throw e
            } catch (e: Exception) {
                _state.value = State.Idle
                Toast.makeText(context, tr(R.string.appupd_check_failed, e.message ?: tr(R.string.appupd_check_internet)), Toast.LENGTH_LONG).show()
            }
        }
    }

    /** 앱을 켤 때 이미 찾은 새 버전으로 받을지 묻는 창을 띄운다. */
    /** 이번 실행에서 이미 안내한 버전. 화면이 다시 만들어져도 이번 실행에서는 다시 묻지 않는다. */
    private var offeredTag: String? = null

    /**
     * 앱을 켤 때 새 버전 창은 하루에 한 번만 띄운다(창 밖을 눌러 닫아도 다음 날 다시). '나중에'를 누르면 일주일 뒤에 다시 띄운다.
     * 버전마다 '다음에 띄워도 되는 날'을 적어 두고, 새 버전이 나오면 그 기록과 상관없이 바로 띄운다.
     * 옛 깃허브판의 '새 앱으로 옮기기'는 옮겨야 하므로 매번 띄운다.
     */
    private const val PREF_OFFER_KEY = "app_update_offer_key"
    private const val PREF_OFFER_NEXT_DAY = "app_update_offer_next_day"
    /** '나중에'를 누르면 이만큼 뒤에 다시 띄운다 */
    internal const val LATER_DAYS = 7

    /** 지금 떠 있는(또는 마지막으로 띄운) 안내 창의 버전. '나중에'가 이 버전을 미룬다. */
    private var promptKey: String? = null

    /** 이 기기 시간대 기준 오늘(1970-01-01 부터 센 날 수). */
    internal fun today(now: Long = System.currentTimeMillis()): Long =
        (now + java.util.TimeZone.getDefault().getOffset(now)) / 86_400_000L

    /** [key] 버전 창을 [today] 에 띄워도 되는지. 적어 둔 버전과 다르면(새 버전) 바로 띄운다. */
    internal fun offerAllowed(savedKey: String?, nextDay: Long, key: String, today: Long): Boolean =
        savedKey != key || today >= nextDay

    private fun canOffer(context: Context, key: String): Boolean {
        val prefs = context.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
        return offerAllowed(prefs.getString(PREF_OFFER_KEY, null), prefs.getLong(PREF_OFFER_NEXT_DAY, 0L), key, today())
    }

    /** [key] 버전 창을 [days] 일 뒤까지 띄우지 않는다. */
    private fun snoozeOffer(context: Context, key: String, days: Int) {
        context.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE).edit()
            .putString(PREF_OFFER_KEY, key).putLong(PREF_OFFER_NEXT_DAY, today() + days).apply()
    }

    /** 안내 창의 '나중에': 그 버전은 일주일 뒤에 다시 띄운다. */
    fun later() {
        promptKey?.let { snoozeOffer(App.appContext, it, LATER_DAYS) }
        dismiss()
    }

    suspend fun offer(release: Release) {
        if (!checksRelease) return
        if (release.tag == offeredTag) return
        if (!selfUpdate && !canOffer(App.appContext, release.tag)) return
        if (_state.value is State.Idle && release.isNewer) {
            offeredTag = release.tag
            val next = stateFor(App.appContext, release)
            // 스토어 공개 여부를 확인하는 사이 다른 창이 떴으면 덮어쓰지 않는다.
            // '오늘 안내함' 기록은 창을 실제로 띄웠을 때만 남긴다(못 띄웠으면 다음에 앱을 켤 때 다시 안내).
            if (_state.value is State.Idle) {
                promptKey = release.tag
                _state.value = next
                if (!selfUpdate) snoozeOffer(App.appContext, release.tag, 1)
            }
        }
    }

    /** 테스트에서 창을 그려 보려고 상태를 바로 넣는다 */
    @androidx.annotation.VisibleForTesting
    internal fun setState(s: State) { _state.value = s }

    fun dismiss() {
        job?.cancel()
        setPendingInstall(App.appContext, null)
        _state.value = State.Idle
    }

    /** 받을 곳(버전마다 이름이 다르다) */
    internal fun apkFile(context: Context, release: Release): File =
        File(File(context.cacheDir, "update"), "wowa_${versionOf(release.tag)}.apk")

    /** 태그에서 버전 숫자만(앞의 v·V 와 공백을 뺀다). 파일 이름과 정리 규칙이 같은 값을 쓴다. */
    internal fun versionOf(tag: String): String = tag.trim().removePrefix("v").removePrefix("V")

    /** 받기 → 설치 화면. APK 가 없는 릴리즈면 릴리즈 페이지를 연다. */
    fun downloadAndInstall(context: Context, release: Release) {
        val url = release.apkUrl
        if (url == null) {
            openReleasePage(context)
            _state.value = State.Idle
            return
        }
        val appContext = context.applicationContext
        job?.cancel()
        job = scope.launch {
            try {
                val file = apkFile(appContext, release)
                // 같은 버전을 이미 다 받아 두었으면 다시 받지 않는다.
                if (!(file.isFile && (release.apkSize <= 0 || file.length() == release.apkSize))) {
                    _state.value = State.Downloading(release, 0f)
                    download(url, file, release.apkSize) { f -> _state.value = State.Downloading(release, f) }
                }
                install(appContext, release, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = State.Failed(release, e.message ?: tr(R.string.appupd_download_failed))
            }
        }
    }

    /** 받아 둔 [file] 로 설치 화면을 연다(실패 창의 '다시 시도') */
    fun installDownloaded(context: Context, release: Release, file: File) {
        _state.value = State.ReadyToInstall(release, file)
        retryInstall(context)
    }

    /** 허용하고 돌아온 뒤 다시 설치 */
    fun retryInstall(context: Context) {
        val (release, file) = when (val s = _state.value) {
            is State.NeedPermission -> s.release to s.file
            is State.ReadyToInstall -> s.release to s.file
            else -> return
        }
        try {
            install(context.applicationContext, release, file)
        } catch (e: Exception) {
            _state.value = State.Failed(release, e.message ?: tr(R.string.appupd_install_open_failed), file)
        }
    }

    /**
     * 설치 허용을 바꾸고 돌아오면 앱이 새로 시작되어 '설치' 창이 사라진다. 받아 둔 APK 가 그대로 있으면 창을 다시 띄운다.
     * 앱을 켤 때 [cleanup] 뒤에 부른다.
     */
    fun resumePendingInstall(context: Context) {
        if (_state.value !is State.Idle) return
        val prefs = context.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
        val tag = prefs.getString(PREF_PENDING_INSTALL, null) ?: return
        val release = Release(tag, "", apkUrl = null, apkName = "", apkSize = -1L)
        val file = apkFile(context, release)
        if (!release.isNewer || !file.isFile) {
            prefs.edit().remove(PREF_PENDING_INSTALL).apply()
            return
        }
        val r = release.copy(apkName = file.name, apkSize = file.length())
        _state.value = if (canInstall(context)) State.ReadyToInstall(r, file) else State.NeedPermission(r, file)
    }

    private fun setPendingInstall(context: Context, tag: String?) {
        val e = context.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE).edit()
        (if (tag == null) e.remove(PREF_PENDING_INSTALL) else e.putString(PREF_PENDING_INSTALL, tag)).apply()
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openReleasePage(context: Context) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASE_PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    private fun install(context: Context, release: Release, file: File) {
        if (!canInstall(context)) {
            setPendingInstall(context, release.tag)
            _state.value = State.NeedPermission(release, file)
            return
        }
        if (!inForeground) {
            // 뒤에서 띄우면 안드로이드가 조용히 막는다. 돌아왔을 때 '설치' 창을 보여 준다(앱이 꺼져도 다시 묻게 적어 둔다).
            setPendingInstall(context, release.tag)
            _state.value = State.ReadyToInstall(release, file)
            return
        }
        setPendingInstall(context, null)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        // 옛 깃허브판이 받는 것은 새 앱이다. 설치하고 돌아오면 바로 '데이터 옮기기'를 누를 수 있게 옮기기 창을 다시 둔다.
        _state.value = if (selfUpdate) State.Migrate(release, playListed = false) else State.Idle
    }

    /**
     * 옛 깃허브판 → 새 앱: 전체 백업 zip 을 앱 캐시에 만들어 새 앱의 불러오기 확인 창으로 바로 넘긴다.
     * 새 앱이 무엇이 바뀌는지 보여 주고, 사용자가 고른 것만 불러온다(평소 불러오기와 같다).
     */
    fun transferData(activityContext: Context) {
        val context = activityContext.applicationContext
        if (_state.value is State.Exporting) return
        // 새 앱으로 넘긴 뒤 이 앱으로 돌아오기 전까지는 다시 보내지 않는다(새 앱이 아직 앞 파일을 읽고 있다).
        if (awaitingReturn) return
        // 새 앱이 깔려 있어도 옮기기를 받는 기능이 없는 예전 버전(플레이 3.2 등)이면 보내지 않고 업데이트부터 안내한다.
        // 받는 쪽 필터가 content 주소를 요구하니 가짜 content 주소로 찾는다(주소 없이 type 만 주면 맞지 않는다).
        val probe = Intent(ACTION_IMPORT_BACKUP).setPackage(NEW_PACKAGE)
            .setDataAndType(Uri.parse("content://${context.packageName}.provider/probe.zip"), "application/zip")
        if (context.packageManager.resolveActivity(probe, 0) == null) {
            Toast.makeText(context, tr(R.string.migrate_new_app_outdated), Toast.LENGTH_LONG).show()
            return
        }
        val back = _state.value
        _state.value = State.Exporting(0f)
        job?.cancel()
        job = scope.launch {
            try {
                val dir = File(context.cacheDir, "migrate").apply { mkdirs() }
                // 지난번에 만든 파일은 새 앱이 이미 다 읽었다.
                dir.listFiles()?.forEach { it.delete() }
                val zip = File(dir, "wuwa_transfer_${System.currentTimeMillis()}.zip")
                com.example.wowagoodsproject.screen.mypage.BackupZip.write(zip, { f -> _state.value = State.Exporting(f) })
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", zip)
                val intent = Intent(ACTION_IMPORT_BACKUP)
                    .setPackage(NEW_PACKAGE)
                    .setDataAndType(uri, "application/zip")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                awaitingReturn = true
                _state.value = State.Idle
                Toast.makeText(context, tr(R.string.migrate_sent), Toast.LENGTH_LONG).show()
            } catch (e: CancellationException) {
                _state.value = back
                throw e
            } catch (e: Exception) {
                _state.value = back
                Toast.makeText(context, tr(R.string.migrate_failed, e.message.orEmpty()), Toast.LENGTH_LONG).show()
            }
        }
    }

    /** [url] 을 [target] 에 받는다. 다 받은 뒤에야 이름을 바꿔, 반쯤 받은 파일을 완성본으로 착각하지 않게 한다. */
    private suspend fun download(url: String, target: File, expected: Long, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        // 받을 때마다 다른 임시 이름을 쓴다. 취소한 앞 작업이 아직 끝나지 않았을 때 다시 받으면,
        // 앞 작업의 finally 가 새 작업의 임시 파일을 지우지 않게 한다.
        val part = File(target.parentFile, target.name + "." + java.util.UUID.randomUUID().toString().take(8) + ".part")
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000; readTimeout = 30_000; instanceFollowRedirects = true
            }
            try {
                val code = conn.responseCode
                if (code == 403 || code == 429) throw IllegalStateException(tr(R.string.appupd_download_blocked))
                if (code !in 200..299) throw IllegalStateException(tr(R.string.appupd_download_failed_code, code))
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: expected
                conn.inputStream.use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (isActive) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) withContext(Dispatchers.Main) { onProgress((done.toFloat() / total).coerceIn(0f, 1f)) }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            if (!isActive) throw CancellationException()
            if (expected > 0 && part.length() != expected) throw IllegalStateException(tr(R.string.appupd_size_mismatch))
            target.delete()
            if (!part.renameTo(target)) throw IllegalStateException(tr(R.string.appupd_save_failed))
        } finally {
            part.delete()
        }
    }

    /** 다른 버전(이미 설치했거나 지난 것)의 받은 APK 를 지운다. 앱을 켤 때 부른다. */
    fun cleanup(context: Context) {
        // 받는 중에 액티비티만 다시 만들어진 경우(다크 모드·언어 변경 등) 쓰고 있는 .part 를 지우면 안 된다.
        if (_state.value is State.Downloading) return
        val dir = File(context.cacheDir, "update")
        // 옛 깃허브판이 받는 것은 새 앱(다른 패키지)이라 설치해도 '지난 버전'이 되지 않는다. 새 앱이 깔렸으면 다 지운다.
        val newAppDone = selfUpdate && newAppInstalled(context)
        dir.listFiles()?.forEach { f ->
            if (newAppDone && !f.name.endsWith(".part")) { f.delete(); return@forEach }
            val version = f.name.removePrefix("wowa_").removeSuffix(".apk").removeSuffix(".part")
            if (f.name.endsWith(".part") || !isNewerVersion(version, BuildConfig.VERSION_NAME)) f.delete()
        }
    }

    /** 하루 한 번(오전 5시 업데이트) 새 버전이면 알린다. 같은 버전은 한 번만. */
    // 알림 권한은 위에서 PendingGoodsNotifier.hasPermission 으로 확인하고, notify 는 runCatching 으로 감싼다.
    @SuppressLint("MissingPermission")
    suspend fun notifyIfNew(context: Context) {
        val prefs = context.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)
        // 플레이로 깐 앱은 플레이에 묻는다. 버전 이름을 모르니 버전 코드로 한 번만 알린다.
        // 알림을 누르면 앱이 다시 확인해 플레이 업데이트 창을 띄운다(MainActivity → checkNow).
        if (!checksRelease) {
            val info = checkPlay(context) ?: return
            val key = "play:${info.availableVersionCode()}"
            if (prefs.getString(PREF_NOTIFIED, null) == key) return
            if (!PendingGoodsNotifier.hasPermission(context)) return
            postNotification(context, prefs, key, tr(R.string.appupd_notif_title_play), tr(R.string.appupd_notif_text_play, BuildConfig.VERSION_NAME))
            return
        }
        val r = try {
            fetchLatest()
        } catch (e: CancellationException) {
            throw e // 작업이 멈추는 중이면 그대로 알린다(성공으로 넘기지 않게)
        } catch (e: Exception) {
            return
        }
        if (!r.isNewer) return
        if (prefs.getString(PREF_NOTIFIED, null) == r.tag) return
        if (!PendingGoodsNotifier.hasPermission(context)) return
        // 옛 깃허브판은 새 앱으로 옮기기 안내, 깃허브 APK 로 깐 플레이판은 스토어·다운로드 페이지로 보낸다.
        val text = when {
            selfUpdate -> tr(R.string.appupd_notif_text_migrate, BuildConfig.VERSION_NAME)
            else -> tr(R.string.appupd_notif_text_page, BuildConfig.VERSION_NAME)
        }
        postNotification(context, prefs, r.tag, tr(R.string.appupd_notif_title, r.display), text)
    }

    /** 새 버전 알림을 띄우고, 띄웠으면 [key] 를 알린 버전으로 적는다(같은 버전은 한 번만). */
    private fun postNotification(context: Context, prefs: android.content.SharedPreferences, key: String, title: String, text: String) {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID, OpenTarget.intentFor(context, OpenTarget.AppUpdate),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // 띄우지 못했으면 다음 날 다시 알리도록 기록하지 않는다.
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
            .onSuccess { prefs.edit().putString(PREF_NOTIFIED, key).apply() }
    }

    /** 새 버전 알림 채널을 지금 언어 이름으로 등록한다(이미 있으면 이름·설명만 바뀐다). */
    internal fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr(R.string.appupd_channel), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = tr(R.string.appupd_channel_desc) }
        )
    }
}

/** 앱 업데이트 창들(새 버전 안내 · 받는 중 · 설치 허용 · 실패). 앱 맨 위에 하나만 둔다. */
@Composable
fun AppUpdateDialogs() {
    val context = LocalContext.current
    val state by AppUpdater.state.collectAsState()
    when (val s = state) {
        is AppUpdater.State.Available -> if (s.route != AppUpdater.Route.INSTALL) {
            // 플레이 빌드를 깃허브 APK 로 깐 경우: 앱이 받지 않고 스토어나 릴리즈 페이지로 보낸다.
            val toPlay = s.route == AppUpdater.Route.PLAY
            AlertDialog(
                shape = AppStyles.noticeDialogShape,
                onDismissRequest = { AppUpdater.dismiss() },
                title = { Text(tr(R.string.appupd_available)) },
                text = {
                    Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        // 플레이가 알려 준 새 버전은 버전 이름을 모른다(줄을 감춘다).
                        if (s.playInfo == null) {
                            Text("v${BuildConfig.VERSION_NAME} → ${s.release.display}")
                            Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                        }
                        Text(
                            when {
                                s.playInfo != null -> tr(R.string.appupd_play_inapp)
                                toPlay -> tr(R.string.appupd_via_play)
                                else -> tr(R.string.appupd_use_release_page)
                            },
                            style = AppStyles.textCardSmall
                        )
                        if (s.release.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                            Text(s.release.notes.trim(), style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val info = s.playInfo
                        when {
                            info != null -> AppUpdater.startPlayUpdate(context, info)
                            toPlay -> AppUpdater.openStorePage(context)
                            else -> AppUpdater.openReleasePage(context)
                        }
                        AppUpdater.dismiss()
                    }) {
                        Text(tr(R.string.appupd_go_update))
                    }
                },
                dismissButton = { TextButton(onClick = { AppUpdater.later() }) { Text(tr(R.string.appupd_later)) } }
            )
        } else AlertDialog(
            shape = AppStyles.noticeDialogShape,
            onDismissRequest = { AppUpdater.dismiss() },
            title = { Text(tr(R.string.appupd_available)) },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    Text("v${BuildConfig.VERSION_NAME} → ${s.release.display}")
                    Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                    Text(
                        if (s.release.apkUrl != null) tr(R.string.appupd_will_install) else tr(R.string.appupd_use_release_page),
                        style = AppStyles.textCardSmall
                    )
                    if (s.release.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                        Text(s.release.notes.trim(), style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { AppUpdater.downloadAndInstall(context, s.release) }) {
                    Text(if (s.release.apkUrl != null) tr(R.string.common_update) else tr(R.string.appupd_release_page))
                }
            },
            dismissButton = { TextButton(onClick = { AppUpdater.later() }) { Text(tr(R.string.appupd_later)) } }
        )
        is AppUpdater.State.Migrate -> {
            // 새 앱을 깔고 돌아오면(화면 복귀) 다시 확인해 '데이터 옮기기'로 바꾼다.
            val tick by AppUpdater.resumeTick.collectAsState()
            val installed = androidx.compose.runtime.remember(tick, s) { AppUpdater.newAppInstalled(context) }
            AlertDialog(
                shape = AppStyles.noticeDialogShape,
                onDismissRequest = { AppUpdater.dismiss() },
                title = { Text(tr(R.string.migrate_title)) },
                text = {
                    Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        Text(tr(R.string.migrate_text))
                        Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                        Text(
                            if (installed) tr(R.string.migrate_installed) else tr(R.string.migrate_not_installed),
                            style = AppStyles.textCardSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        when {
                            installed -> AppUpdater.transferData(context)
                            s.playListed -> AppUpdater.openStorePage(context, AppUpdater.NEW_PACKAGE)
                            else -> AppUpdater.downloadAndInstall(context, s.release)
                        }
                    }) { Text(if (installed) tr(R.string.migrate_transfer) else tr(R.string.migrate_get_app)) }
                },
                dismissButton = { TextButton(onClick = { AppUpdater.dismiss() }) { Text(tr(R.string.appupd_later)) } }
            )
        }
        is AppUpdater.State.Exporting -> AlertDialog(
            shape = AppStyles.noticeDialogShape,
            onDismissRequest = {},
            title = { Text(tr(R.string.migrate_exporting)) },
            text = {
                Column {
                    LinearProgressIndicator(progress = { s.fraction }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                    Text("${(s.fraction * 100).toInt()}%", style = AppStyles.textCardSmall)
                }
            },
            confirmButton = {}
        )
        is AppUpdater.State.Downloading -> AlertDialog(
            shape = AppStyles.noticeDialogShape,
            onDismissRequest = {},
            title = { Text(tr(R.string.appupd_downloading, s.release.display)) },
            text = {
                Column {
                    LinearProgressIndicator(progress = { s.fraction }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                    Text("${(s.fraction * 100).toInt()}%", style = AppStyles.textCardSmall)
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { AppUpdater.dismiss() }) { Text(tr(R.string.common_cancel)) } }
        )
        is AppUpdater.State.NeedPermission -> AlertDialog(
            shape = AppStyles.noticeDialogShape,
            onDismissRequest = { AppUpdater.dismiss() },
            title = { Text(tr(R.string.appupd_need_permission)) },
            text = { Text(tr(R.string.appupd_permission_text)) },
            confirmButton = { TextButton(onClick = { AppUpdater.retryInstall(context) }) { Text(tr(R.string.appupd_install)) } },
            dismissButton = { TextButton(onClick = { AppUpdater.openInstallPermissionSettings(context) }) { Text(tr(R.string.appupd_open_settings)) } }
        )
        is AppUpdater.State.ReadyToInstall -> AlertDialog(
            shape = AppStyles.noticeDialogShape,
            onDismissRequest = { AppUpdater.dismiss() },
            title = { Text(tr(R.string.appupd_downloaded, s.release.display)) },
            text = { Text(tr(R.string.appupd_tap_install)) },
            confirmButton = { TextButton(onClick = { AppUpdater.retryInstall(context) }) { Text(tr(R.string.appupd_install)) } },
            dismissButton = { TextButton(onClick = { AppUpdater.dismiss() }) { Text(tr(R.string.appupd_later)) } }
        )
        is AppUpdater.State.Failed -> AlertDialog(
            shape = AppStyles.noticeDialogShape,
            onDismissRequest = { AppUpdater.dismiss() },
            title = { Text(tr(R.string.appupd_failed)) },
            text = { Text(tr(R.string.appupd_failed_text, s.message)) },
            confirmButton = {
                TextButton(onClick = {
                    val r = s.release
                    val f = s.file
                    when {
                        r != null && f != null && f.isFile -> AppUpdater.installDownloaded(context, r, f)
                        r != null -> AppUpdater.downloadAndInstall(context, r)
                        else -> AppUpdater.dismiss()
                    }
                }) { Text(tr(R.string.appupd_retry)) }
            },
            dismissButton = { TextButton(onClick = { AppUpdater.openReleasePage(context); AppUpdater.dismiss() }) { Text(tr(R.string.appupd_release_page)) } }
        )
        else -> Unit
    }
}
