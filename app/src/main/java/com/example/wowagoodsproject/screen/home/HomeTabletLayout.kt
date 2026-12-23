package com.example.wowagoodsproject.screen.home

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.ceil
import kotlin.math.roundToInt

/** 태블릿 홈의 묶음(칸) */
enum class HomeTile(val id: String) {
    FAVORITES("favorites"), WISH("wish"), NEWS("news");

    val label: String
        get() = when (this) {
            FAVORITES -> tr(R.string.home_fav_share)
            WISH -> tr(R.string.common_wish_goods)
            NEWS -> tr(R.string.home_new_series)
        }
}

/** 칸의 자리와 크기. 가로는 [GRID_COLUMNS] 등분, 세로는 [ROW_STEP] 단위의 촘촘한 눈금 */
data class PlacedTile(val tile: HomeTile, val x: Int, val y: Int, val w: Int, val h: Int) {
    val right get() = x + w
    val bottom get() = y + h
    val fullWidth get() = w == GRID_COLUMNS
    /** 칸 사이 간격을 뺀 실제 높이 */
    val height: Dp get() = ROW_STEP * h - GRID_GAP

    internal fun sharesColumns(o: PlacedTile) = x < o.right && o.x < right
    internal fun sharesRows(o: PlacedTile) = y < o.bottom && o.y < bottom
    internal fun overlaps(o: PlacedTile) = sharesColumns(o) && sharesRows(o)
}

internal const val GRID_COLUMNS = 12
private val ROW_STEP = 40.dp
private val GRID_GAP = 16.dp
private val MIN_WIDTH = 240.dp
private const val MIN_ROWS = 6
private const val MAX_ROWS = 30
private val TileShape = RoundedCornerShape(20.dp)

/** 크기를 바꾸려고 끄는 변 */
internal enum class TileEdge { LEFT, TOP, RIGHT, BOTTOM }

/** 태블릿 홈의 배치. 휴대폰의 묶음 순서([HomeSectionOrder])와 따로 저장한다. */
object HomeTabletLayout {
    private const val KEY = "home_tablet_grid"
    /** 크기를 1×1 · 2×1 · 1×2 에서 고르던 때의 저장값 */
    private const val OLD_KEY = "home_tablet_layout"
    private val prefs = App.appContext.getSharedPreferences("wowa_prefs", Context.MODE_PRIVATE)

    /** 위에 선호 캐릭터 | 위시, 아래에 새소식 */
    val DEFAULT = listOf(
        PlacedTile(HomeTile.FAVORITES, 0, 0, 6, 10),
        PlacedTile(HomeTile.WISH, 6, 0, 6, 10),
        PlacedTile(HomeTile.NEWS, 0, 10, 12, 14)
    )

    val tiles = MutableStateFlow(load())

    private fun load(): List<PlacedTile> {
        prefs.getString(KEY, null)?.let { return complete(parse(it)) }
        prefs.getString(OLD_KEY, null)?.let { return complete(fromOld(it)) }
        return DEFAULT
    }

    private fun parse(saved: String): List<PlacedTile> = saved.split(',').mapNotNull { part ->
        val p = part.split(':')
        val tile = HomeTile.entries.find { it.id == p[0] } ?: return@mapNotNull null
        val n = p.drop(1).mapNotNull { it.toIntOrNull() }
        if (n.size != 4) return@mapNotNull null
        val w = n[2].coerceIn(3, GRID_COLUMNS)
        PlacedTile(tile, n[0].coerceIn(0, GRID_COLUMNS - w), n[1].coerceAtLeast(0), w, n[3].coerceIn(MIN_ROWS, MAX_ROWS))
    }

    /** 두 열에 순서대로 놓던 예전 값을 지금 눈금으로 옮긴다 */
    private fun fromOld(saved: String): List<PlacedTile> {
        val used = HashSet<Pair<Int, Int>>()
        var row = 0
        var col = 0
        return saved.split(',').mapNotNull { part ->
            val tile = HomeTile.entries.find { it.id == part.substringBefore(':') } ?: return@mapNotNull null
            val (cols, rows) = when (part.substringAfter(':')) { "2x1" -> 2 to 1; "1x2" -> 1 to 2; else -> 1 to 1 }
            fun cells() = (0 until rows).flatMap { r -> (0 until cols).map { c -> (row + r) to (col + c) } }
            while (col + cols > 2 || cells().any { it in used }) {
                col++
                if (col >= 2) { col = 0; row++ }
            }
            used += cells()
            PlacedTile(tile, col * 6, row * 14, cols * 6, if (tile == HomeTile.NEWS && cols == 2) 14 else rows * 10)
        }
    }

    /** 빠진 칸은 맨 아래에 붙인다 */
    private fun complete(read: List<PlacedTile>): List<PlacedTile> {
        val known = read.distinctBy { it.tile }
        val end = known.maxOfOrNull { it.bottom } ?: 0
        return compact(known + DEFAULT.filter { d -> known.none { it.tile == d.tile } }.map { it.copy(y = it.y + end) })
    }

    fun set(value: List<PlacedTile>) {
        tiles.value = value
        prefs.edit().putString(KEY, value.joinToString(",") { "${it.tile.id}:${it.x}:${it.y}:${it.w}:${it.h}" }).apply()
    }

    /** 겹친 칸은 아래로 밀고, 위가 비면 끌어올린다. [first] 는 자리가 같을 때 먼저 놓는 칸. 순서는 [tiles] 그대로 돌려준다. */
    internal fun compact(tiles: List<PlacedTile>, first: HomeTile? = null): List<PlacedTile> {
        val done = ArrayList<PlacedTile>()
        tiles.sortedWith(compareBy({ it.y }, { if (it.tile == first) 0 else 1 }, { it.x })).forEach { t ->
            var p = t
            while (done.any { it.overlaps(p) }) p = p.copy(y = p.y + 1)
            while (p.y > 0 && done.none { it.overlaps(p.copy(y = p.y - 1)) }) p = p.copy(y = p.y - 1)
            done += p
        }
        return tiles.map { t -> done.first { it.tile == t.tile } }
    }

    /** [base] 에서 [tile] 을 ([x], [y]) 로 끌었을 때. 다른 칸의 한가운데로 들어가면 그 칸과 자리를 바꾼다. */
    internal fun moved(base: List<PlacedTile>, tile: HomeTile, x: Int, y: Int): List<PlacedTile> {
        val from = base.first { it.tile == tile }
        val to = from.copy(x = x.coerceIn(0, GRID_COLUMNS - from.w), y = y.coerceAtLeast(0))
        val cx = to.x + to.w / 2f
        val cy = to.y + to.h / 2f
        val over = base.firstOrNull { it.tile != tile && cx >= it.x && cx < it.right && cy >= it.y && cy < it.bottom }
            ?: return compact(base.map { if (it.tile == tile) to else it }, tile)
        val (a, o) = if (!from.sharesColumns(over)) {
            // 옆 칸과 바꾸기: 폭이 달라도 두 칸이 차지하던 자리 안에서 좌우만 바뀐다
            val left = from.x < over.x
            from.copy(x = if (left) over.right - from.w else over.x, y = over.y) to
                over.copy(x = if (left) from.x else from.right - over.w, y = from.y)
        } else if (from.y < over.y) to.copy(y = from.y + over.h) to over.copy(y = from.y)
        else to.copy(y = over.y) to over.copy(y = over.y + from.h)
        fun PlacedTile.inside() = copy(x = x.coerceIn(0, GRID_COLUMNS - w))
        return compact(base.map { if (it.tile == tile) a.inside() else if (it.tile == over.tile) o.inside() else it }, tile)
    }

    /**
     * [base] 에서 [tile] 의 [edge] 를 끌었을 때. 옆 칸은 [minW] 까지, 위 칸은 [MIN_ROWS] 까지 줄여 자리를 낸다.
     * 옆 칸을 더 못 줄이면 아래로 밀린다.
     */
    internal fun resized(base: List<PlacedTile>, tile: HomeTile, dx: Int, dy: Int, edge: TileEdge, minW: Int): List<PlacedTile> {
        val from = base.first { it.tile == tile }
        val to = when (edge) {
            TileEdge.LEFT -> {
                val x = (from.x + dx).coerceIn(0, (from.right - minW).coerceAtLeast(0))
                from.copy(x = x, w = from.right - x)
            }
            TileEdge.RIGHT -> from.copy(w = (from.w + dx).coerceIn(minOf(minW, GRID_COLUMNS - from.x), GRID_COLUMNS - from.x))
            TileEdge.BOTTOM -> from.copy(h = (from.h + dy).coerceIn(MIN_ROWS, MAX_ROWS))
            TileEdge.TOP -> {
                val limit = base.filter { it.tile != tile && it.sharesColumns(from) && it.bottom <= from.y }
                    .maxOfOrNull { minOf(it.y + MIN_ROWS, from.y) }.let { maxOf(it ?: 0, from.bottom - MAX_ROWS) }
                val y = (from.y + dy).coerceIn(limit, maxOf(limit, from.bottom - MIN_ROWS))
                from.copy(y = y, h = from.bottom - y)
            }
        }
        return compact(base.map { o ->
            when {
                o.tile == tile -> to
                !o.overlaps(to) -> o
                edge == TileEdge.TOP -> if (to.y - o.y >= MIN_ROWS) o.copy(h = to.y - o.y) else o
                // 원래 옆에 있던 칸을 침범했을 때만
                o.sharesColumns(from) || !o.sharesRows(from) -> o
                o.x >= from.right && o.right - to.right >= minW -> o.copy(x = to.right, w = o.right - to.right)
                o.right <= from.x && to.x - o.x >= minW -> o.copy(w = to.x - o.x)
                else -> o.copy(y = to.bottom)
            }
        }, tile)
    }

    /** 위시가 왼쪽에 치우쳐 있는지. 누른 자리를 모를 때 굿즈 상세를 띄울 쪽을 정한다(왼쪽이면 오른쪽에) */
    internal fun wishOnLeft(tiles: List<PlacedTile>): Boolean =
        tiles.any { it.tile == HomeTile.WISH && it.x + it.right < GRID_COLUMNS }
}

/**
 * 자유 배치 격자. 칸은 정한 크기대로 놓이고, 선호 캐릭터를 펼쳐 칸보다 길어지면 그 아래 칸들이 밀려 내려간다.
 * [editing] 이면 칸을 끌어 옮기고, 테두리 네 변의 점을 끌어 크기를 바꾼다. [scroll] 은 감싼 화면의 스크롤(가장자리로 끌면 따라 움직인다).
 */
@Composable
internal fun HomeTileGrid(
    tiles: List<PlacedTile>,
    editing: Boolean,
    onChange: (List<PlacedTile>) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable (PlacedTile) -> Unit
) {
    val drag = remember { TileDragState() }
    drag.tiles = tiles
    drag.onChange = onChange
    drag.onDraggingChange = onDraggingChange
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    LaunchedEffect(drag.active) {
        if (drag.active == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val y = drag.pointerY() - scroll.value
            val speed = when {
                // 잡기만 했을 때는 움직이지 않게, 손가락을 끈 방향으로만 스크롤한다
                y < edge && drag.fingerY < -edge / 6 -> (y - edge) / edge
                y > scroll.viewportSize - edge && drag.fingerY > edge / 6 -> (y - scroll.viewportSize + edge) / edge
                else -> 0f
            }.coerceIn(-1f, 1f)
            if (speed != 0f) {
                val used = scroll.scrollBy(speed * edge / 6)
                if (used != 0f) drag.dragBy(Offset(0f, used))
            }
        }
    }
    val slotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    Layout(
        modifier = modifier.fillMaxWidth().drawBehind {
            // 놓으면 들어갈 자리
            val rect = drag.active?.takeIf { !drag.resizing }?.let { drag.rects[it] } ?: return@drawBehind
            drawRoundRect(slotColor, rect.topLeft, rect.size, CornerRadius(20.dp.toPx()))
        },
        content = {
            tiles.forEach { t ->
                key(t.tile) {
                    val active = editing && drag.active == t.tile
                    val lifted = active && !drag.resizing
                    Box(
                        propagateMinConstraints = true,
                        modifier = Modifier
                            .zIndex(if (active) 1f else 0f)
                            .graphicsLayer {
                                val o = if (lifted) drag.translation() else Offset.Zero
                                translationX = o.x
                                translationY = o.y
                            }
                            .then(if (lifted) Modifier.shadow(10.dp, TileShape, clip = false) else Modifier)
                    ) {
                        // 테두리의 점은 칸 밖으로 반쯤 나가므로 안의 내용만 자른다
                        Box(
                            propagateMinConstraints = true,
                            modifier = if (editing) Modifier.clip(TileShape).background(MaterialTheme.colorScheme.background) else Modifier
                        ) { content(t) }
                        if (editing) TileEditOverlay(t.tile, active, drag, Modifier.matchParentSize())
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val gap = GRID_GAP.roundToPx()
        val stepX = (constraints.maxWidth - gap) / GRID_COLUMNS.toFloat()
        val stepY = ROW_STEP.roundToPx()
        drag.stepX = stepX
        drag.stepY = stepY.toFloat()
        drag.minW = ceil((MIN_WIDTH.toPx() + gap) / stepX).toInt().coerceIn(3, GRID_COLUMNS)
        // 폭을 다 쓰는 새소식은 카드 줄이 화면 끝까지 이어지게 좌우 여백까지 쓴다
        fun bleeds(t: PlacedTile) = !editing && t.tile == HomeTile.NEWS && t.fullWidth
        val heights = IntArray(tiles.size) { tiles[it].h * stepY - gap }
        val placeables = arrayOfNulls<Placeable>(tiles.size)
        tiles.forEachIndexed { i, t ->
            val w = if (bleeds(t)) constraints.maxWidth else (stepX * t.right).roundToInt() - (stepX * t.x).roundToInt() - gap
            placeables[i] = measurables[i].measure(
                if (t.tile == HomeTile.FAVORITES) Constraints(minWidth = w, maxWidth = w, minHeight = heights[i])
                else Constraints.fixed(w, heights[i])
            )
        }
        val favorites = tiles.indexOfFirst { it.tile == HomeTile.FAVORITES }
        val extra = if (favorites < 0) 0 else ((placeables[favorites]?.height ?: 0) - heights[favorites]).coerceAtLeast(0)
        fun top(t: PlacedTile) = gap + t.y * stepY + if (extra > 0 && t.y >= tiles[favorites].bottom) extra else 0
        val bottom = tiles.indices.maxOfOrNull { top(tiles[it]) + (placeables[it]?.height ?: 0) } ?: 0
        // 바꾸는 중에는 아래로 더 끌어 늘릴 자리를 둔다
        layout(constraints.maxWidth, bottom + if (editing) 160.dp.roundToPx() else 0) {
            tiles.forEachIndexed { i, t ->
                val p = placeables[i] ?: return@forEachIndexed
                val x = if (bleeds(t)) 0 else gap + (stepX * t.x).roundToInt()
                val y = top(t)
                if (editing) {
                    val rect = Rect(x.toFloat(), y.toFloat(), (x + p.width).toFloat(), (y + p.height).toFloat())
                    if (drag.rects[t.tile] != rect) drag.rects[t.tile] = rect
                }
                p.place(x, y)
            }
        }
    }
}

/** 옮기거나 크기를 바꾸는 중인 칸. 늘 시작할 때의 배치에서 다시 계산해, 되돌리면 밀렸던 칸도 제자리로 온다. */
private class TileDragState {
    var active by mutableStateOf<HomeTile?>(null)
    var resizing by mutableStateOf(false)
    val rects = mutableStateMapOf<HomeTile, Rect>()
    var tiles: List<PlacedTile> = emptyList()
    var stepX = 1f
    var stepY = 1f
    var minW = 3
    var onChange: (List<PlacedTile>) -> Unit = {}
    var onDraggingChange: (Boolean) -> Unit = {}
    private var base: List<PlacedTile> = emptyList()
    private var moved by mutableStateOf(Offset.Zero)
    private var startTopLeft = Offset.Zero
    private var startPointerY = 0f
    private var edge = TileEdge.RIGHT
    /** 점이나 손잡이를 누르고 있는지 */
    var onHandle = false
    /** 자동 스크롤을 뺀, 손가락이 실제로 움직인 세로 거리 */
    var fingerY = 0f

    /** [grabY]: 칸 위끝에서 잡은 자리까지 */
    fun startMove(tile: HomeTile, grabY: Float) = start(tile, false) { it.top + grabY }

    fun startResize(tile: HomeTile, edge: TileEdge) {
        this.edge = edge
        start(tile, true) { if (edge == TileEdge.TOP) it.top else it.bottom }
    }

    /** 손가락으로 끈 만큼. 좌우 변은 세로 움직임을, 위아래 변은 가로 움직임을 무시한다 */
    fun fingerBy(amount: Offset) {
        val sideways = edge == TileEdge.LEFT || edge == TileEdge.RIGHT
        val used = when {
            !resizing -> amount
            sideways -> Offset(amount.x, 0f)
            else -> Offset(0f, amount.y)
        }
        fingerY += used.y
        dragBy(used)
    }

    private fun start(tile: HomeTile, resize: Boolean, pointer: (Rect) -> Float) {
        val rect = rects[tile] ?: return
        base = tiles
        startTopLeft = rect.topLeft
        startPointerY = pointer(rect)
        moved = Offset.Zero
        fingerY = 0f
        resizing = resize
        active = tile
        onDraggingChange(true)
    }

    fun dragBy(amount: Offset) {
        val tile = active ?: return
        moved += amount
        val dx = (moved.x / stepX).roundToInt()
        val dy = (moved.y / stepY).roundToInt()
        val from = base.first { it.tile == tile }
        val next = if (resizing) HomeTabletLayout.resized(base, tile, dx, dy, edge, minW)
        else HomeTabletLayout.moved(base, tile, from.x + dx, from.y + dy)
        if (next != tiles) onChange(next)
    }

    fun end() {
        if (active == null) return
        active = null
        onDraggingChange(false)
    }

    fun pointerY() = startPointerY + moved.y

    /** 자리가 바뀌어도 칸이 손가락을 따라오게 하는 이동량 */
    fun translation(): Offset {
        val rect = active?.let { rects[it] } ?: return Offset.Zero
        return startTopLeft + moved - rect.topLeft
    }
}

/** 배치를 바꾸는 동안 칸 위에 덮는 층: 안의 것을 누르지 못하게 막고, 위젯처럼 테두리와 네 변의 점(크기)을 둔다 */
@Composable
private fun TileEditOverlay(tile: HomeTile, active: Boolean, drag: TileDragState, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .border(if (active) 3.dp else 2.dp, colors.primary, TileShape)
            .pointerInput(tile) {
                // 점이나 손잡이를 누른 채 머물면 길게 누르기로도 잡히므로, 그때는 손잡이에 맡긴다
                var mine = false
                detectDragGesturesAfterLongPress(
                    onDragStart = { mine = !drag.onHandle; if (mine) drag.startMove(tile, it.y) },
                    onDrag = { change, amount -> if (mine) { change.consume(); drag.fingerBy(amount) } },
                    onDragEnd = { if (mine) drag.end() },
                    onDragCancel = { if (mine) drag.end() }
                )
            }
    ) {
        // 옮기기 손잡이
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(40.dp)
                .background(colors.surfaceContainerHighest, CircleShape)
                .dragWith(tile, drag) { drag.startMove(tile, it) }
        ) {
            Icon(Icons.Default.DragHandle, contentDescription = tile.label, tint = colors.primary)
        }
        TileEdge.entries.forEach { edge -> EdgeDot(tile, edge, drag) }
    }
}

/** 변 가운데의 점. 보이는 점은 작지만 잡히는 자리는 넓게 두고, 이웃 칸의 점과 겹치지 않게 칸 안쪽으로 치우친다. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.EdgeDot(tile: HomeTile, edge: TileEdge, drag: TileDragState) {
    val out = GRID_GAP / 2
    val (alignment, dx, dy) = when (edge) {
        TileEdge.LEFT -> Triple(Alignment.CenterStart, -out, 0.dp)
        TileEdge.TOP -> Triple(Alignment.TopCenter, 0.dp, -out)
        TileEdge.RIGHT -> Triple(Alignment.CenterEnd, out, 0.dp)
        TileEdge.BOTTOM -> Triple(Alignment.BottomCenter, 0.dp, out)
    }
    Box(
        contentAlignment = alignment,
        modifier = Modifier
            .align(alignment)
            .offset(dx, dy)
            .size(48.dp)
            .then(if (edge == TileEdge.LEFT || edge == TileEdge.RIGHT) Modifier.keepFromBackGesture() else Modifier)
            .dragWith(tile, drag) { drag.startResize(tile, edge) }
    ) {
        // 점의 중심이 테두리 위에 온다
        val inset = out - DOT_SIZE / 2
        Box(
            modifier = Modifier
                .offset(if (dx < 0.dp) inset else if (dx > 0.dp) -inset else 0.dp, if (dy < 0.dp) inset else if (dy > 0.dp) -inset else 0.dp)
                .size(DOT_SIZE)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
    }
}

private val DOT_SIZE = 14.dp

/** 화면 끝에 붙은 좌우 점을 끌 때 시스템 뒤로 가기 제스처가 먼저 채 가지 않게 한다. 점과 화면 끝 사이의 틈까지 포함한다 */
@Composable
private fun Modifier.keepFromBackGesture(): Modifier {
    val gap = with(LocalDensity.current) { GRID_GAP.toPx() }
    return systemGestureExclusion { Rect(-gap, 0f, it.size.width + gap, it.size.height.toFloat()) }
}

/** 누르자마자 끌리는 손잡이. [onStart] 에는 손잡이 안에서 잡은 세로 자리를 준다 */
private fun Modifier.dragWith(tile: HomeTile, drag: TileDragState, onStart: (Float) -> Unit): Modifier = pointerInput(tile) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        drag.onHandle = true
        try {
            do { val event = awaitPointerEvent(PointerEventPass.Final) } while (event.changes.any { it.pressed })
        } finally {
            drag.onHandle = false
        }
    }
}.pointerInput(tile) {
    detectDragGestures(
        onDragStart = { onStart(it.y) },
        onDrag = { change, amount -> change.consume(); drag.fingerBy(amount) },
        onDragEnd = { drag.end() },
        onDragCancel = { drag.end() }
    )
}
