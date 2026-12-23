package com.example.wowagoodsproject.component

import kotlinx.coroutines.launch
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.sqrt

/*
 * 눌러서 여는 창(굿즈 상세 · 필터 · 캐릭터/시리즈/카테고리 고르기)의 틀.
 * - 세로 화면: 아래에서 올라오는 시트
 * - 가로 화면, 8인치 미만 기기(휴대폰·작은 태블릿) — 1번 모드: 오른쪽 절반을 덮는 패널. 왼쪽은 회색으로 가리고, 누르거나 뒤로 가기로 닫는다.
 * - 가로 화면, 8인치 이상 태블릿 — 2번 모드: 창을 열면 앱 틀(MainScreen)이 본문 위에 겹치는 오른쪽 절반 칸([SidePaneHost])에 연다.
 *   본문은 폭과 배치가 바뀌지 않는다. 덮이지 않은 왼쪽은 가리지 않아 계속 누를 수 있고, 다른 굿즈를 누르면 오른쪽 칸 내용만 바뀐다.
 *   전체 화면 창 위에서 연 것은 그 창에 가려지므로 1번 모드처럼 덮는 패널로 띄운다.
 */

/** 가로 화면이면 눌러서 여는 창을 오른쪽에 띄운다 */
@Composable
fun isSidePanel(): Boolean {
    val c = LocalConfiguration.current
    return c.screenWidthDp > c.screenHeightDp
}

/** 2번 모드(오른쪽 고정 칸)를 쓰는 기기 크기: 화면 대각선 8인치 이상 */
const val LARGE_TABLET_INCHES = 8f

/** 이 기기 화면의 대각선 길이(인치). 화면 실제 픽셀과 기기 dpi 로 잰다. */
fun screenDiagonalInches(context: android.content.Context): Float {
    val metrics = context.resources.displayMetrics
    val (w, h) = if (android.os.Build.VERSION.SDK_INT >= 30) {
        val wm = context.getSystemService(android.view.WindowManager::class.java)
        val b = wm?.maximumWindowMetrics?.bounds
        if (b != null) b.width() to b.height() else metrics.widthPixels to metrics.heightPixels
    } else {
        @Suppress("DEPRECATION")
        val real = android.util.DisplayMetrics().also {
            context.getSystemService(android.view.WindowManager::class.java)?.defaultDisplay?.getRealMetrics(it)
        }
        if (real.widthPixels > 0) real.widthPixels to real.heightPixels else metrics.widthPixels to metrics.heightPixels
    }
    // 일부 기기는 xdpi/ydpi 를 엉터리로 알려 준다. 기기 밀도(densityDpi)와 너무 다르면 밀도를 쓴다.
    fun dpi(v: Float) = if (v > 0 && v / metrics.densityDpi in 0.67f..1.5f) v else metrics.densityDpi.toFloat()
    val wi = w / dpi(metrics.xdpi)
    val hi = h / dpi(metrics.ydpi)
    return sqrt(wi * wi + hi * hi)
}

/** 가로 화면이고 8인치 이상 태블릿이면 2번 모드(오른쪽 고정 칸) */
@Composable
fun useFixedSidePane(): Boolean {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val large = remember(context, config.screenWidthDp, config.screenHeightDp, config.densityDpi) {
        // 반올림 오차로 8인치 기기가 7.9x 로 재지는 것을 감안한다
        screenDiagonalInches(context) >= LARGE_TABLET_INCHES - 0.05f
    }
    return isSidePanel() && large
}

/** 2번 모드 오른쪽 칸이 밀려 나오거나 들어가는 시간(ms) */
const val SIDE_PANE_ANIM_MS = 260

/** 오른쪽 칸에 올라간 창 하나 */
class SidePaneEntry internal constructor(
    internal val id: Long,
    internal val onDismiss: State<() -> Unit>,
    internal val closeButton: State<Boolean>,
    internal val color: State<Color>,
    internal val content: State<@Composable ColumnScope.() -> Unit>
)

/** 2번 모드에서 왼쪽 화면(목록 자리)을 덮는 가운데 칸 하나(세트 구성품 목록) */
class MiddlePaneEntry internal constructor(
    internal val id: Long,
    internal val onDismiss: State<() -> Unit>,
    internal val content: State<@Composable () -> Unit>
)

/** 2번 모드의 오른쪽 칸. 맨 나중에 연 창이 맨 위 */
@Stable
class SidePaneState internal constructor(
    internal val rootView: android.view.View,
    /** 세로 화면에서도 아래 시트 대신 이 칸에 연다(태블릿 홈의 왼쪽 칸) */
    internal val dockInPortrait: Boolean = false
) {
    internal val entries: SnapshotStateList<SidePaneEntry> = mutableStateListOf()
    /** 왼쪽 화면을 덮는 가운데 칸들. 맨 나중 것이 맨 위 */
    internal val middle: SnapshotStateList<MiddlePaneEntry> = mutableStateListOf()
    private var nextId = 0L
    val isOpen: Boolean get() = entries.isNotEmpty()

    /** 이번에 닫힐 때 애니메이션 없이 바로 없앨지(탭 이동). 평소 닫힘은 옆으로 밀려 나간다 */
    var closeInstantly by mutableStateOf(false)
        private set

    /** 열린 창을 모두 애니메이션 없이 바로 닫는다(탭을 옮기는 것과 동시에) */
    fun closeAllNow() {
        if (!isOpen) return
        closeInstantly = true
        middle.toList().asReversed().forEach { it.onDismiss.value() }
        entries.toList().asReversed().forEach { it.onDismiss.value() }
    }
    internal fun pushMiddle(onDismiss: State<() -> Unit>, content: State<@Composable () -> Unit>): MiddlePaneEntry =
        MiddlePaneEntry(nextId++, onDismiss, content).also { middle.add(it) }
    internal fun removeMiddle(entry: MiddlePaneEntry) { middle.remove(entry) }
    internal fun push(
        onDismiss: State<() -> Unit>, closeButton: State<Boolean>, color: State<Color>, content: State<@Composable ColumnScope.() -> Unit>
    ): SidePaneEntry {
        // 새로 열 때는 다시 애니메이션으로 닫히게 돌려 둔다
        if (entries.isEmpty()) closeInstantly = false
        return SidePaneEntry(nextId++, onDismiss, closeButton, color, content).also { entries.add(it) }
    }
    internal fun remove(entry: SidePaneEntry) { entries.remove(entry) }
}

/** 2번 모드일 때만 앱 틀이 넣어 준다(1번 모드·세로는 null) */
val LocalSidePane = staticCompositionLocalOf<SidePaneState?> { null }

/** 지금 오른쪽 칸 안에 그려지는 중인지(칸 안에서는 고르기 창을 다시 좌우로 나누지 않는다) */
val LocalInSidePane = staticCompositionLocalOf { false }

@Composable
fun rememberSidePaneState(dockInPortrait: Boolean = false): SidePaneState {
    val view = LocalView.current
    return remember(view, dockInPortrait) { SidePaneState(view.rootView, dockInPortrait) }
}

/**
 * 2번 모드의 오른쪽 칸. 열린 창을 겹쳐 그린다(아래 창 상태가 사라지지 않게).
 * 뒤로 가기는 맨 위 창을 닫는다.
 */
@Composable
fun SidePaneHost(
    state: SidePaneState,
    modifier: Modifier = Modifier,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    shape: androidx.compose.ui.graphics.Shape = RightPanelShape
) {
    // 열린 창이 없으면 앱 틀이 칸 자체를 치운다.
    // 밀려 나가는 동안에도 내용이 비지 않게 마지막으로 보인 창들을 그대로 그린다.
    val live = state.entries.toList()
    val frozen = remember { arrayOf(emptyList<SidePaneEntry>()) }
    if (live.isNotEmpty()) frozen[0] = live
    val shown = frozen[0]
    if (shown.isEmpty()) return
    val top = live.lastOrNull()
    // 뒤로 가기는 나중에 등록한 처리기가 먼저 받는다. 칸이 열리며 본문이 다시 그려지면 그 화면의 뒤로 가기
    // 처리기(시리즈 닫기 등)가 새로 등록돼 이 칸보다 앞서 받는 일이 있었다(상세는 열린 채 시리즈 목록으로 나감).
    // 칸이 열리고 왼쪽이 다시 그려진 뒤(두 프레임 뒤) 이 처리기를 다시 등록해 늘 맨 앞에 둔다.
    var backKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(top?.id) {
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        backKey++
    }
    key(backKey) {
        BackHandler(enabled = top != null) { top?.onDismiss?.value?.invoke() }
    }
    Box(modifier = modifier) {
        CompositionLocalProvider(LocalInSidePane provides true) {
            shown.forEach { entry ->
                key(entry.id) {
                    Surface(shape = shape, border = cardBorder(), color = entry.color.value, modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize().padding(top = if (entry.closeButton.value) 0.dp else 12.dp, bottom = bottomInset)) {
                            if (entry.closeButton.value) PaneCloseRow(entry.onDismiss.value)
                            entry.content.value(this)
                        }
                    }
                }
            }
        }
        // 닫혀서 밀려 나가는 동안 남겨 둔 그림은 닫힌 굿즈의 버튼을 들고 있다. 누르지 못하게 위에서 터치를 받아 버린다.
        if (live.isEmpty()) {
            Box(
                modifier = Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            )
        }
    }
}

/**
 * 2번 모드(메뉴 | 목록 | 오른쪽 칸)에서 목록 자리를 덮는 가운데 칸을 연다(메뉴 | [content] | 오른쪽 칸).
 * 2번 모드가 아니면 아무것도 하지 않고 false 를 돌려준다(부르는 쪽이 원래 창을 띄운다).
 * 뒤로 가기는 받지 않는다: 함께 여는 오른쪽 칸 창이 닫기를 맡는다.
 */
@Composable
fun MiddlePane(onDismiss: () -> Unit, content: @Composable () -> Unit): Boolean {
    val host = LocalSidePane.current
    val sameWindow = host != null && LocalView.current.rootView === host.rootView
    if (!isSidePanel() || host == null || !sameWindow || LocalInSidePane.current) return false
    val dismiss = rememberUpdatedState(onDismiss)
    val body = rememberUpdatedState(content)
    DisposableEffect(host) {
        val entry = host.pushMiddle(dismiss, body)
        onDispose { host.removeMiddle(entry) }
    }
    return true
}

/** 앱 틀이 왼쪽 화면 위에 겹쳐 그리는 가운데 칸 */
@Composable
fun MiddlePaneHost(state: SidePaneState, modifier: Modifier = Modifier, bottomInset: androidx.compose.ui.unit.Dp = 0.dp) {
    val top = state.middle.lastOrNull() ?: return
    key(top.id) {
        Surface(shape = LeftPanelShape, border = cardBorder(), color = MaterialTheme.colorScheme.background, modifier = modifier) {
            CompositionLocalProvider(LocalInSidePane provides true) {
                // 맨 아래 일괄 변경 버튼이 떠 있는 메뉴에 가리지 않게 안쪽만 비운다(바탕은 화면 끝까지)
                Box(modifier = Modifier.padding(bottom = bottomInset)) { top.content.value() }
            }
        }
    }
}

@Composable
private fun PaneCloseRow(onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, tint = MaterialTheme.colorScheme.primary, contentDescription = tr(R.string.common_close)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    containerColor: Color = MaterialTheme.colorScheme.background,
    /** 닫기(×)를 둘지: 오른쪽 패널은 맨 위 줄에, 아래 시트는 손잡이 줄 오른쪽 끝에. 내용에 제목·닫기가 따로 없는 창(굿즈 상세)이 켠다 */
    panelCloseButton: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    // 같은 창(앱 화면) 안에서 연 것만 칸에 붙인다.
    val host = LocalSidePane.current
    val sameWindow = host != null && LocalView.current.rootView === host.rootView
    if (!isSidePanel() && !(host?.dockInPortrait == true && sameWindow)) {
        val scope = rememberCoroutineScope()
        // 끌어서 닫는 몸짓이 잘 안 먹을 때를 위해 손잡이 줄 오른쪽 끝에 닫기(×)를 둔다(굿즈 상세처럼 닫기가 따로 없는 창).
        val handle: (@Composable () -> Unit)? = if (panelCloseButton) ({
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.align(Alignment.Center)) { dragHandle?.invoke() ?: Spacer(Modifier.height(16.dp)) }
                IconButton(
                    onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
                ) { Icon(Icons.Default.Close, tint = MaterialTheme.colorScheme.primary, contentDescription = tr(R.string.common_close)) }
            }
        }) else dragHandle
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            // 시트가 상태바 뒤까지 올라가지 않게 위쪽을 상태바 아래로 고정한다.
            // 기본값은 시트가 화면 맨 위까지 올라가고, 맨 위에 가까워질수록 안쪽 위 여백(상태바 높이)이 생긴다.
            // 긴 시트(화면을 꽉 채우는 상세)는 여백 → 시트 높이 → 펼친 위치 → 여백이 서로 바뀌며,
            // 사진을 누른 채 위로 끌면 손가락 아래 내용이 움직여 시트가 위아래로 계속 오갔다.
            // 바깥에서 띄우면 위 여백이 위치와 상관없이 늘 같아 이 고리가 생기지 않는다.
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
            contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
            dragHandle = handle,

            shape = SheetShape,
            containerColor = containerColor
        ) {
            // 시트는 앱 화면과 다른 창이라 앱 화면의 되돌리기 스낵바가 가려진다. 시트 아래쪽에 겹쳐 띄운다.
            Box {
                Column(content = content)
                UndoSnackbarHost(Modifier.align(Alignment.BottomCenter))
            }
        }
        return
    }
    if (host != null && sameWindow) {
        val dismiss = rememberUpdatedState(onDismiss)
        val close = rememberUpdatedState(panelCloseButton)
        val color = rememberUpdatedState(containerColor)
        val body = rememberUpdatedState(content)
        DisposableEffect(host) {
            val entry = host.push(dismiss, close, color, body)
            onDispose { host.remove(entry) }
        }
        return
    }
    OverlayPanel(onDismiss, containerColor, panelCloseButton, content)
}

/** 1번 모드: 화면 오른쪽 절반을 덮는 패널(왼쪽은 회색으로 가리고, 누르면 닫힘) */
@Composable
private fun OverlayPanel(
    onDismiss: () -> Unit,
    containerColor: Color,
    panelCloseButton: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val visible = remember { MutableTransitionState(false).apply { targetState = true } }
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                    .semantics { contentDescription = tr(R.string.common_close) }
            )
            AnimatedVisibility(
                visibleState = visible,
                enter = slideInHorizontally(tween(220)) { it } + fadeIn(tween(220)),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.5f)
            ) {
                Surface(shape = RightPanelShape, border = cardBorder(), color = containerColor, modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .imePadding()
                            .padding(top = if (panelCloseButton) 0.dp else 12.dp)
                    ) {
                        if (panelCloseButton) PaneCloseRow(onDismiss)
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            Column(content = content)
                            UndoSnackbarHost(Modifier.align(Alignment.BottomCenter))
                        }
                    }
                }
            }
        }
    }
}
