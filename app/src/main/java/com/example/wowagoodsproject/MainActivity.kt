package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.ButtonShape
import com.example.wowagoodsproject.component.pageBackground

import com.example.wowagoodsproject.i18n.tr

import com.example.wowagoodsproject.component.WhatsNewDialog
import com.example.wowagoodsproject.component.GuidePromptDialog
import com.example.wowagoodsproject.component.UserGuide
import com.example.wowagoodsproject.component.ReleaseNotes
import kotlinx.coroutines.flow.MutableStateFlow
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import android.Manifest
import android.os.Bundle
import android.widget.Toast
import com.example.wowagoodsproject.component.AppToast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wowagoodsproject.component.ProgressDialog
import com.example.wowagoodsproject.component.ProgressPanel
import com.example.wowagoodsproject.navigation.MainScreen
import com.example.wowagoodsproject.ui.theme.AppStyles
import com.example.wowagoodsproject.ui.theme.AppTheme
import com.example.wowagoodsproject.ui.theme.WowaGoodsProjectTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    // 앱 언어: 고른 언어 하나를 여기서 입힌다(모든 Android 버전).
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.example.wowagoodsproject.i18n.AppLocale.wrap(newBase))
    }

    // 구매예정/소식 알림을 띄우려면 Android 13 이상에서 알림 권한이 필요하다.
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** 알림을 눌러 들어왔을 때 열어야 할 화면(굿즈/소식). 화면이 열고 나면 null 로 비운다. */
    private val openTarget = MutableStateFlow<OpenTarget?>(null)

    override fun onResume() {
        super.onResume()
        AppUpdater.inForeground = true
        AppUpdater.onResume()
    }

    override fun onPause() {
        AppUpdater.inForeground = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        OpenTarget.takeFrom(intent)?.let { handleTarget(it) }
    }

    /** 새 버전 알림이면 바로 업데이트를 확인하고, 그 밖에는 화면(굿즈/소식)을 연다. */
    private fun handleTarget(target: OpenTarget) {
        if (target is OpenTarget.AppUpdate) AppUpdater.checkNow(this, toastIfLatest = true)
        else openTarget.value = target
    }

    override fun onSaveInstanceState(outState: Bundle) {
        (openTarget.value as? OpenTarget.ImportBackup)?.let { outState.putString("pending_backup_uri", it.uri.toString()) }
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getString("pending_backup_uri")?.let {
            openTarget.value = OpenTarget.ImportBackup(android.net.Uri.parse(it))
        }
        // 언어가 바뀌어 다시 만들어졌을 수 있으니 문구·데이터 번역 캐시를 비운다.
        com.example.wowagoodsproject.i18n.AppLocale.invalidate()
        // 굿즈 번역 칸을 지금 언어로 맞춘다(언어를 바꿨거나 아직 못 받았으면 받아 온다).
        com.example.wowagoodsproject.i18n.GoodsTr.start()
        // 업데이트하고 나면 받아 둔 APK 는 필요 없다.
        AppUpdater.cleanup(this)
        // 설치를 기다리던 APK 가 있으면 먼저 그 '설치' 창을 띄운다(새 버전 알림으로 켠 경우에도 다시 받지 않게).
        AppUpdater.resumePendingInstall(this)
        // 다시 만들어진 화면(프로세스 종료 뒤 복귀 등)의 인텐트는 이미 처리한 것이다
        if (savedInstanceState == null) OpenTarget.takeFrom(intent)?.let { handleTarget(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PendingGoodsNotifier.hasPermission(this)
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            // '시스템' 테마는 없앴다. 처음이거나 예전에 시스템을 골랐으면 지금 기기 설정으로 라이트·다크를 정해 저장한다.
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            var themeMode by remember {
                val resolved = AppTheme.resolveSaved(App.getThemeMode(), systemDark).id
                if (resolved != App.getThemeMode()) App.setThemeMode(resolved)
                mutableIntStateOf(resolved)
            }
            // '절전 모드일 때 다크 테마'를 켜 두면 절전 모드인 동안만 다크로 그린다(고른 테마는 그대로 저장).
            remember { com.example.wowagoodsproject.ui.theme.PowerSaveDark.load(context) }
            val darkOnPowerSave by com.example.wowagoodsproject.ui.theme.PowerSaveDark.enabled.collectAsState()
            val powerSave by com.example.wowagoodsproject.ui.theme.rememberPowerSaveMode()
            val appTheme = com.example.wowagoodsproject.ui.theme.PowerSaveDark.apply(
                AppTheme.fromId(themeMode), darkOnPowerSave, powerSave
            )

            WowaGoodsProjectTheme(theme = appTheme) {
                var isReady by remember { mutableStateOf(false) }
                // 새 버전 확인이 끝났는지. 끝나기 전에 '달라진 점' 을 띄우면 새 버전 안내와 겹친다.
                var appUpdateChecked by remember { mutableStateOf(false) }
                // 새 버전 안내·받기·설치 창은 AppUpdater 가 맡는다(마이페이지 '현재 버전'과 같은 창).
                val updateState by AppUpdater.state.collectAsState()
                val showUpdateDialog = updateState !is AppUpdater.State.Idle
                var showWhatsNew by remember { mutableStateOf(false) }
                // 처음 설치했을 때 한 번 띄우는 사용 가이드 안내
                var showGuidePrompt by remember { mutableStateOf(false) }
                val updateProgress by UpdateManager.progress.collectAsState()
                val isUpdating by UpdateManager.showProgress.collectAsState()
                val scope = rememberCoroutineScope()
                // 언어 바꾸기·첫 설치 번역 채우기 진행(굿즈 번역 칸을 다시 채우는 동안 화면을 막는다)
                val trSwitching by com.example.wowagoodsproject.i18n.GoodsTr.switching.collectAsState()
                val trFailed by com.example.wowagoodsproject.i18n.GoodsTr.switchFailed.collectAsState()
                LaunchedEffect(trFailed) {
                    if (trFailed) {
                        AppToast.makeText(context, tr(R.string.language_switch_failed), Toast.LENGTH_LONG).show()
                        com.example.wowagoodsproject.i18n.GoodsTr.switchFailed.value = false
                    }
                }
                // 처음 설치해 언어를 아직 고르지 않았으면 데이터를 받기 전에 먼저 고르게 한다
                var needLanguage by remember { mutableStateOf(false) }
                // 첫 설정에서 남은 단계(언어 다음부터)와, 다 마친 뒤의 안내
                var setupStep by remember { mutableStateOf<SetupFlow.Step?>(null) }
                var showSetupDone by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    scope.launch {
                        // 데이터 업데이트는 매일 오전 5시에 백그라운드에서 돈다(DailySchedule).
                        // 앱을 열 때는 받아 둔 데이터가 하나도 없을 때(첫 설치)만 받는다.
                        val isFirstInstall = App.database.goodsDao().count() == 0
                        if (isFirstInstall && !com.example.wowagoodsproject.i18n.AppLocale.hasChosen(context)) {
                            // 고르면 액티비티가 새로 만들어져 여기부터 다시 돈다
                            SetupFlow.begin(context)
                            needLanguage = true
                            return@launch
                        }
                        // 첫 설치면 '달라진 점' 을 보여 줄 필요가 없으니 본 것으로 둔다.
                        if (isFirstInstall) ReleaseNotes.markSeen(context)
                        else showWhatsNew = ReleaseNotes.shouldShow(context)
                        // 첫 설치면 사용 가이드를 안내한다(첫 데이터 받기에 실패해 다시 '첫 설치'가 돼도 한 번만).
                        showGuidePrompt = (isFirstInstall || SetupFlow.pending(context) != null) && UserGuide.shouldPrompt(context)
                        if (isFirstInstall) {
                            try {
                                UpdateManager.runFullUpdate()
                                // 고른 언어로 굿즈 번역 칸을 채운다(진행 창을 띄운 채로)
                                com.example.wowagoodsproject.i18n.GoodsTr.refill(clear = false)
                            } catch (e: Exception) {
                                android.util.Log.e("MainActivity", "첫 데이터 받기 실패: ${e.message}")
                                withContext(Dispatchers.Main) {
                                    AppToast.makeText(context, tr(R.string.common_first_data_failed), Toast.LENGTH_LONG).show()
                                }
                            }
                        }

                        // 데이터를 못 받았으면 고를 것이 없으니, 받은 뒤 다음에 켤 때 이어서 설정한다
                        setupStep = SetupFlow.pending(context)?.takeIf { App.database.goodsDao().count() > 0 }

                        // 새 버전 확인은 인터넷이 느리면 수십 초 걸릴 수 있어, 화면을 먼저 띄운 뒤에 한다.
                        isReady = true
                        // 새 버전 안내 창은 자동으로 띄우지 않는다(마이페이지 표시만). 옛 깃허브판의 '새 앱으로 옮기기'만 띄운다.
                        if (AppUpdater.selfUpdate) UpdateManager.checkAppUpdate()?.let { AppUpdater.offer(it) }
                        appUpdateChecked = true
                        if (!AppUpdater.checksRelease) AppUpdater.checkPlay(context)
                    }
                }

                AppUpdateDialogs()

                // 업데이트 후 처음 열 때 한 번만 변경점을 보여 준다. 새 버전 안내 팝업이 있으면 그걸 먼저 닫은 뒤에 띄운다.
                if (isReady && appUpdateChecked && showWhatsNew && setupStep == null && !showUpdateDialog) {
                    ReleaseNotes.forCurrentVersion()?.let { sections ->
                        WhatsNewDialog(
                            version = ReleaseNotes.currentVersion,
                            sections = sections,
                            onDismiss = {
                                ReleaseNotes.markSeen(context)
                                showWhatsNew = false
                            }
                        )
                    }
                }

                // 사용 가이드 안내: 첫 데이터 받기와 새 버전 안내가 끝난 뒤에 띄운다.
                if (isReady && appUpdateChecked && showGuidePrompt && setupStep == null && !showSetupDone && !showUpdateDialog && !isUpdating) {
                    val closeGuidePrompt = {
                        UserGuide.markPrompted(context)
                        showGuidePrompt = false
                    }
                    GuidePromptDialog(
                        onOpen = {
                            closeGuidePrompt()
                            UserGuide.open(context)
                        },
                        onDismiss = closeGuidePrompt
                    )
                }

                if (needLanguage) {
                    LanguagePickScreen { lang ->
                        (context as? android.app.Activity)?.let { com.example.wowagoodsproject.i18n.AppLocale.set(it, lang) }
                    }
                } else if (isReady && setupStep != null) {
                    setupStep?.let { step ->
                        SetupScreen(
                            step = step,
                            onStep = { SetupFlow.save(context, it); setupStep = it },
                            onDone = {
                                SetupFlow.save(context, null)
                                setupStep = null
                                showSetupDone = true
                            }
                        )
                    }
                } else if (isReady) {
                    if (showSetupDone) SetupDoneDialog(onDismiss = { showSetupDone = false })
                    val target by openTarget.collectAsState()
                    MainScreen(
                        onThemeChange = { mode ->
                            App.setThemeMode(mode)
                            themeMode = mode
                        },
                        openTarget = target,
                        onOpenTargetHandled = { openTarget.value = null }
                    )
                    // 수동 업데이트(UpdateWorker)가 도는 동안에는 화면을 막고 진행률을 띄운다. 오전 5시 업데이트는 띄우지 않는다.
                    if (isUpdating) {
                        ProgressDialog(
                            title = tr(R.string.common_data_updating),
                            fraction = updateProgress.fraction,
                            icon = Icons.Default.Sync,
                            label = updateProgress.label
                        )
                    }
                    trSwitching?.let {
                        ProgressDialog(
                            title = tr(R.string.language_switch_title),
                            fraction = it.fraction,
                            icon = Icons.Default.Translate,
                            label = it.label
                        )
                    }
                } else {
                    val sw = trSwitching
                    StartupScreen(
                        showProgress = sw != null || isUpdating || updateProgress.fraction > 0f,
                        fraction = sw?.fraction ?: updateProgress.fraction,
                        label = sw?.label ?: updateProgress.label,
                        title = tr(if (sw != null) R.string.language_switch_title else R.string.common_data_updating)
                    )
                }
            }
        }

    }
}

/** 앱 시작 시 데이터 동기화/버전 확인이 끝날 때까지 보여주는 화면 */
@Composable
private fun StartupScreen(
    showProgress: Boolean,
    fraction: Float,
    label: String,
    title: String = tr(R.string.common_data_updating)
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pageBackground()
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(horizontal = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(40.dp))
            if (showProgress) {
                ProgressPanel(
                    title = title,
                    fraction = fraction,
                    label = label,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // 동기화할 게 없을 때(오늘 이미 받음)는 버전 확인만 하므로 진행률 없이 돌린다.
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tr(R.string.common_preparing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 첫 설치 때 한 번: 앱·굿즈 정보를 볼 언어를 고른다. 네 언어를 그 언어 이름으로 버튼에 띄운다.
 * 고르면 저장하고 액티비티를 다시 만들어 그 언어로 데이터를 받는다. 나중에 마이페이지 '언어'에서 바꿀 수 있다.
 */
@Composable
internal fun LanguagePickScreen(onPick: (com.example.wowagoodsproject.i18n.AppLanguage) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pageBackground()
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(horizontal = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(24.dp))
            SetupProgress(1)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = tr(R.string.language_pick_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = tr(R.string.language_pick_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            com.example.wowagoodsproject.i18n.AppLanguage.entries.forEach { lang ->
                androidx.compose.material3.OutlinedButton(
                    onClick = { onPick(lang) },
                    shape = ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Text(lang.flag, fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(lang.nativeName, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}
