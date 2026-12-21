package com.example.wowagoodsproject.screen.character

import androidx.compose.animation.core.animate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.wowagoodsproject.component.CharaAvatar
import com.example.wowagoodsproject.db.character.CharaEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 아이콘 줄의 사진 크기 */
internal val STRIP_AVATAR = 52.dp
/** 접혔을 때 수집률 막대 왼쪽에 놓이는 사진 크기 */
private val DOCKED_AVATAR = 40.dp
private val DOCKED_GAP = 12.dp

/**
 * 세로 화면의 캐릭터 아이콘 줄 접기. 목록을 내리면 줄이 위로 접히며 고른 캐릭터 사진이 수집률 막대 왼쪽으로 옮겨 가고,
 * 목록 맨 위에서 더 당기거나 그 사진을 누르면 다시 펼친다.
 */
@Stable
internal class CharaHeaderState(private val scope: CoroutineScope) {
    private var height by mutableIntStateOf(0)
    /** 접힌 높이(px). 0 이면 다 펼침 */
    private var offset by mutableFloatStateOf(0f)
    private val progress: Float get() = if (height == 0) 0f else (offset / height).coerceIn(0f, 1f)
    private val moving by derivedStateOf { progress > 0f }

    private var root: LayoutCoordinates? = null
    /** 다 펼쳤을 때를 기준으로 한 사진 자리(아이콘 줄 / 막대 왼쪽). 줄에서 밀려나 안 보이면 [start] 는 null */
    private var start by mutableStateOf<Offset?>(null)
    private var end by mutableStateOf(Offset.Zero)
    private var job: Job? = null

    fun expand() = animateTo(0f)

    private fun animateTo(target: Float) {
        job?.cancel()
        if (offset == target) return
        job = scope.launch { animate(offset, target) { v, _ -> offset = v } }
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput) job?.cancel()
            if (available.y >= 0f || offset >= height) return Offset.Zero
            val before = offset
            offset = (before - available.y).coerceAtMost(height.toFloat())
            return Offset(0f, before - offset)
        }

        // 맨 위에 닿은 뒤 손으로 더 당길 때만 펼친다(빠르게 밀어 올려 맨 위에 닿은 것으로는 펼치지 않는다).
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || available.y <= 0f || offset <= 0f) return Offset.Zero
            val before = offset
            offset = (before - available.y).coerceAtLeast(0f)
            return Offset(0f, before - offset)
        }

        // 반쯤 접힌 채로 손을 떼면 가까운(또는 밀던) 쪽으로 마저 움직인다.
        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (offset > 0f && offset < height) {
                val collapse = if (available.y != 0f) available.y < 0f else progress >= 0.5f
                animateTo(if (collapse) height.toFloat() else 0f)
            }
            return Velocity.Zero
        }
    }

    /** 움직이는 사진의 자리를 재는 기준이 되는 바깥 상자 */
    fun rootModifier() = Modifier.onGloballyPositioned { root = it }

    /** 접히는 부분(제목 + 아이콘 줄). 아래쪽이 목록 카드에 붙은 채 위로 밀려 들어간다. */
    fun headerModifier() = Modifier.clipToBounds().layout { measurable, constraints ->
        val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        if (height != p.height) height = p.height
        val o = offset.roundToInt().coerceIn(0, p.height)
        layout(p.width, p.height - o) { p.place(0, -o) }
    }

    /** 아이콘 줄에서 고른 캐릭터의 사진. 움직이는 동안은 [Flying] 이 대신 그리므로 감춘다. */
    @Composable
    fun stripAvatarModifier(): Modifier {
        DisposableEffect(Unit) { onDispose { start = null } }
        return Modifier
            .onGloballyPositioned { start = settledPosition(it) }
            .graphicsLayer { alpha = if (moving) 0f else 1f }
    }

    private fun settledPosition(c: LayoutCoordinates): Offset? {
        val r = root?.takeIf { it.isAttached } ?: return null
        return r.localPositionOf(c, Offset.Zero) + Offset(0f, offset.roundToInt().toFloat())
    }

    /** 수집률 막대 왼쪽의 사진 자리. 접히는 만큼 벌어지고, 누르면 아이콘 줄을 펼친다. */
    @Composable
    fun DockSlot(label: String) {
        val enabled = moving
        Box(
            Modifier
                .layout { measurable, _ ->
                    val w = ((DOCKED_AVATAR + DOCKED_GAP).toPx() * progress).roundToInt()
                    val h = DOCKED_AVATAR.roundToPx()
                    val p = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { p.place(0, 0) }
                }
                .onGloballyPositioned { c -> settledPosition(c)?.let { end = it } }
                .clickable(
                    remember { MutableInteractionSource() }, indication = null,
                    enabled = enabled, onClickLabel = label, role = Role.Button
                ) { expand() }
        )
    }

    /** 아이콘 줄과 막대 왼쪽 사이를 오가는 사진. 누름은 아래에 있는 [DockSlot] 이 받는다. */
    @Composable
    fun Flying(chara: CharaEntity) {
        CharaAvatar(
            image = chara.charaUrl,
            favorite = chara.charaIsFavorite,
            size = STRIP_AVATAR,
            modifier = Modifier.graphicsLayer {
                val p = progress
                val from = start
                val s = from ?: end
                val docked = DOCKED_AVATAR / STRIP_AVATAR
                val scale = if (from == null) docked else lerp(1f, docked, p)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = scale
                scaleY = scale
                translationX = lerp(s.x, end.x, p)
                translationY = lerp(s.y, end.y, p) - offset.roundToInt()
                // 고른 캐릭터가 줄에서 밀려나 안 보이면 제자리에서 서서히 나타난다
                alpha = if (from == null) p else if (p > 0f) 1f else 0f
            }
        )
    }
}

@Composable
internal fun rememberCharaHeaderState(): CharaHeaderState {
    val scope = rememberCoroutineScope()
    return remember { CharaHeaderState(scope) }
}
