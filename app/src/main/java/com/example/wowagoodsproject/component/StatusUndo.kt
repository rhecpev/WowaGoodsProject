package com.example.wowagoodsproject.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.i18n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/*
 * 상태를 바꾼 직후 '되돌리기' 스낵바(3.6).
 *
 * 상태를 바꾸는 쓰기(GoodsWrites·FanGoodsWrites·BetrayWrites 의 setStatus·applyStatus·bulkSetStatus)는
 * [undoableStatusChange] 안에서 돈다. 그 안에서 굿즈를 고치는 modify 가 고치기 전 값을 [UndoCapture] 에 적어 두고,
 * 끝나면 [StatusUndo] 가 스낵바를 띄운다. 되돌리기를 누르면 적어 둔 값(상태·수량·구매 정보·배송일, 세트 자신 포함)을 그대로 다시 쓴다.
 * 화면·ViewModel 마다 따로 손대지 않아도 상태를 바꾸는 모든 곳(상세·세트 창·다중 선택)에서 같이 동작한다.
 */

/** 한 번의 상태 변경에서 고치기 전 값을 모아 두는 그릇(코루틴 문맥에 실려 modify 까지 전해진다). */
class UndoCapture(
    internal var status: GoodsStatus,
    internal var count: Int
) : AbstractCoroutineContextElement(UndoCapture) {
    companion object Key : CoroutineContext.Key<UndoCapture>

    internal val official = mutableListOf<Pair<GoodsEntity, GoodsEntity>>()
    internal val fan = mutableListOf<Pair<FanGoodsEntity, FanGoodsEntity>>()
    internal val betray = mutableListOf<Pair<BetrayGoodsEntity, BetrayGoodsEntity>>()
    /**
     * 상태가 실제로 바뀐 굿즈가 있는지(구매 정보만 고친 저장은 스낵바를 띄우지 않는다).
     * 구매예정 목록에서 추가 구매분을 '보유로' 받은 것(상태는 보유 그대로, 수량만 늘어남)도 바뀐 것으로 본다.
     */
    internal var statusChanged = false

    internal val isEmpty get() = official.isEmpty() && fan.isEmpty() && betray.isEmpty()
}

/** modify 가 부른다: 상태 변경 중이면 되돌릴 변경을 순서대로 적어 둔다. */
internal suspend fun recordBeforeChange(before: GoodsEntity, after: GoodsEntity) {
    val cap = coroutineContext[UndoCapture] ?: return
    cap.official.add(before to after)
    if (before.status != after.status || before.quantity != after.quantity || before.extraQuantity != after.extraQuantity)
        cap.statusChanged = true
}

internal suspend fun recordBeforeChange(before: FanGoodsEntity, after: FanGoodsEntity) {
    val cap = coroutineContext[UndoCapture] ?: return
    cap.fan.add(before to after)
    if (before.status != after.status || before.quantity != after.quantity || before.extraQuantity != after.extraQuantity)
        cap.statusChanged = true
}

internal suspend fun recordBeforeChange(before: BetrayGoodsEntity, after: BetrayGoodsEntity) {
    val cap = coroutineContext[UndoCapture] ?: return
    cap.betray.add(before to after)
    if (before.status != after.status || before.quantity != after.quantity || before.extraQuantity != after.extraQuantity)
        cap.statusChanged = true
}

/**
 * [block] 안의 상태 변경을 하나의 '되돌리기' 묶음으로 다룬다. 이미 묶음 안이면 그 묶음에 더한다
 * (공식·2차창작을 함께 바꾸는 검색 화면 다중 선택처럼 바깥에서 한 번 더 감싸도 스낵바는 하나).
 * @param count 사용자가 고른 굿즈 수(스낵바 문구용)
 */
suspend fun <T> undoableStatusChange(status: GoodsStatus, count: Int, block: suspend () -> T): T {
    if (coroutineContext[UndoCapture] != null) return block()
    val cap = UndoCapture(status, count)
    val result = withContext(cap) { block() }
    if (!cap.isEmpty && cap.statusChanged) StatusUndo.post(cap)
    return result
}

/** 스낵바에 띄울 되돌리기 한 건 */
class UndoEvent internal constructor(val id: Long, val message: String, internal val capture: UndoCapture)

object StatusUndo {
    /** 화면을 닫아도 되돌리기가 끝까지 되게 ViewModel 이 아닌 앱 범위에서 돈다 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var nextId = 0L

    private val _current = MutableStateFlow<UndoEvent?>(null)
    /** 지금 띄울 되돌리기. 시간이 지나거나 되돌리면 null */
    val current: StateFlow<UndoEvent?> = _current

    /** 스낵바가 떠 있는 시간(ms) */
    const val SHOW_MS = 4000L

    internal fun post(cap: UndoCapture) {
        val event = UndoEvent(nextId++, statusChangedMessage(cap.count, cap.status), cap)
        _current.value = event
    }

    /** [event] 가 아직 지금 것이면 내린다(시간이 다 됨) */
    fun expire(event: UndoEvent) {
        if (_current.value?.id == event.id) _current.value = null
    }

    /** 고치기 전 값을 그대로 다시 쓴다 */
    fun undo(event: UndoEvent) {
        scope.launch { undoNow(event) }
    }

    /** [undo] 의 본체. 스낵바를 내리고 DB 에 고치기 전 값을 다시 쓴다. */
    suspend fun undoNow(event: UndoEvent) {
        if (!_current.compareAndSet(event, null)) return
        val cap = event.capture
        run {
            if (cap.official.isNotEmpty()) App.database.withTransaction {
                val dao = App.database.goodsDao()
                cap.official.asReversed().forEach { (before, after) -> dao.restoreStatus(before, after) }
            }
            if (cap.fan.isNotEmpty()) App.fanDatabase.withTransaction {
                val dao = App.fanDatabase.fanGoodsDao()
                cap.fan.asReversed().forEach { (before, after) -> dao.restoreStatus(before, after) }
            }
            if (cap.betray.isNotEmpty()) App.betrayDatabase.withTransaction {
                val dao = App.betrayDatabase.betrayDao()
                cap.betray.asReversed().forEach { (before, after) -> dao.restoreStatus(before, after) }
            }
        }
    }

    // ----- 스낵바를 띄울 자리 -----
    // 굿즈 상세는 앱 화면과 다른 창(아래 시트·덮는 패널)에 뜨므로, 창마다 자리를 두고 맨 나중에 연 창의 자리에만 띄운다.
    private val hosts = mutableStateListOf<Long>()
    private var nextHost = 0L

    internal fun register(): Long = (nextHost++).also { hosts.add(it) }
    internal fun unregister(id: Long) { hosts.remove(id) }
    internal fun isTop(id: Long) = hosts.lastOrNull() == id
}

/** 상태를 바꾼 뒤 스낵바 문구. 1개면 "보유로 바꿨습니다", 여러 개면 "3개를 보유로 바꿨습니다". */
fun statusChangedMessage(count: Int, status: GoodsStatus): String =
    if (count > 1) bulkStatusMessage(count, status) else when (status) {
        GoodsStatus.GOTTEN -> tr(R.string.undo_done_gotten)
        GoodsStatus.NOT_GOTTEN -> tr(R.string.undo_done_not_gotten)
        GoodsStatus.PENDING -> tr(R.string.undo_done_pending)
    }

/**
 * 되돌리기 스낵바 자리. 앱 화면 맨 아래와 굿즈 상세 창 안에 하나씩 둔다.
 * 여러 자리가 함께 있으면 맨 나중에 생긴 자리(맨 위 창)에만 보인다.
 */
@Composable
fun UndoSnackbarHost(modifier: Modifier = Modifier) {
    val hostId = remember { StatusUndo.register() }
    DisposableEffect(hostId) { onDispose { StatusUndo.unregister(hostId) } }
    val event by StatusUndo.current.collectAsState()
    val shown = event ?: return
    if (!StatusUndo.isTop(hostId)) return
    LaunchedEffect(shown.id) {
        delay(StatusUndo.SHOW_MS)
        StatusUndo.expire(shown)
    }
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Snackbar(
            // 앱 전체 기준: 둥근 박스 없이 각지게
            shape = RectangleShape,
            action = {
                TextButton(onClick = { StatusUndo.undo(shown) }) {
                    Text(tr(R.string.undo_action), color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
        ) { Text(shown.message) }
    }
}
