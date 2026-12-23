package com.example.wowagoodsproject.screen.character

import com.example.wowagoodsproject.component.withBottomOverlap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.component.CharaChip
import com.example.wowagoodsproject.component.horizontalEdgeFade
import com.example.wowagoodsproject.db.character.CharaEntity

/** 선호 캐릭터를 정한 순서대로 */
internal fun List<CharaEntity>.favoritesInOrder(): List<CharaEntity> =
    filter { it.charaIsFavorite }.sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })

/** 세로로 세운 줄의 폭 */
internal val CHARA_STRIP_WIDTH = 92.dp

/**
 * 캐릭터 아이콘 줄: 선호 | 그 외. 고른 칸은 [lineColor] 선이 파일철 탭 모양으로 감싸 아래 목록과 이어져 보인다.
 * [vertical] 이면(가로 화면) 세로로 세우고 탭은 오른쪽 목록으로 이어진다.
 */
@Composable
internal fun CharaStrip(
    favorites: List<CharaEntity>,
    others: List<CharaEntity>,
    selectedName: String?,
    vertical: Boolean,
    state: LazyListState,
    lineColor: Color,
    onPick: (CharaEntity) -> Unit,
    modifier: Modifier = Modifier,
    /** 있으면 고른 캐릭터 사진을 접기 움직임에 잇는다(세로 화면) */
    header: CharaHeaderState? = null,
    /** 줄 양 끝에서 선을 화면 끝까지 늘일 길이 */
    lineOverflow: Dp = 0.dp
) {
    // 홈 등에서 고른 캐릭터가 줄 밖에 있으면 보이게 한다. 이미 맞춘 캐릭터면 사용자가 밀어 둔 자리를 그대로 둔다.
    var shownFor by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedName) {
        if (selectedName == null || shownFor == selectedName) return@LaunchedEffect
        val fav = favorites.indexOfFirst { it.charaNm == selectedName }
        val divider = if (favorites.isNotEmpty() && others.isNotEmpty()) 1 else 0
        val index = if (fav >= 0) fav else favorites.size + divider + others.indexOfFirst { it.charaNm == selectedName }
        val info = state.layoutInfo
        val visible = info.visibleItemsInfo.any {
            it.key == selectedName && it.offset >= 0 && it.offset + it.size <= info.viewportEndOffset
        }
        if (!visible) state.animateScrollToItem(index.coerceAtLeast(0))
        shownFor = selectedName
    }

    val content: LazyListScope.() -> Unit = {
        items(favorites, key = { it.charaNm }) { StripItem(it, it.charaNm == selectedName, vertical, header) { onPick(it) } }
        if (favorites.isNotEmpty() && others.isNotEmpty()) item(key = "__divider") {
            val color = MaterialTheme.colorScheme.outlineVariant
            if (vertical) Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(color))
            else Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp).width(1.dp).height(52.dp).background(color))
        }
        items(others, key = { it.charaNm }) { StripItem(it, it.charaNm == selectedName, vertical, header) { onPick(it) } }
    }
    // 끝 흐리기보다 바깥에 그려 선은 흐려지지 않게 한다
    val outline = Modifier.tabOutline(state, selectedName, lineColor, vertical, lineOverflow)
    if (vertical) LazyColumn(modifier = modifier.width(CHARA_STRIP_WIDTH).then(outline), state = state, contentPadding = PaddingValues(vertical = TAB_FLARE).withBottomOverlap(), content = content)
    else LazyRow(modifier = modifier.fillMaxWidth().then(outline).horizontalEdgeFade(state), state = state, contentPadding = PaddingValues(horizontal = TAB_FLARE), content = content)
}

@Composable
private fun StripItem(chara: CharaEntity, selected: Boolean, vertical: Boolean, header: CharaHeaderState?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .then(if (vertical) Modifier.fillMaxWidth() else Modifier.widthIn(min = 72.dp, max = 100.dp))
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        CharaChip(chara.charaNm, chara.charaUrl, chara.charaIsFavorite, count = null, horizontal = false, avatarSize = STRIP_AVATAR, selected = selected,
            avatarModifier = if (selected && header != null) header.stripAvatarModifier() else Modifier)
    }
}

private val TAB_RADIUS = 14.dp
/** 탭이 가로선과 만나는 곳에서 바깥으로 벌어지는 곡선의 크기 */
private val TAB_FLARE = 10.dp

internal val TAB_LINE = 1.5.dp

/**
 * 아이콘 줄과 목록 사이의 선. 고른 캐릭터([key]) 칸에서는 선이 파일철 탭 모양으로 칸을 감싸고 돌아간다(바탕은 칠하지 않는다).
 * 줄을 밀면 탭도 따라 움직이고, 칸이 줄 밖으로 나가면 곧은 선만 남는다.
 * [toRight] 면(세로로 세운 줄) 오른쪽 선, 아니면 아래쪽 선. [overflow] 는 줄 양 끝에서 선을 더 늘일 길이(줄의 바깥 여백).
 */
private fun Modifier.tabOutline(state: LazyListState, key: String?, color: Color, toRight: Boolean, overflow: Dp): Modifier = drawBehind {
    val stroke = TAB_LINE.toPx()
    val half = stroke / 2
    val r = TAB_RADIUS.toPx()
    val f = TAB_FLARE.toPx()
    val over = overflow.toPx()
    // 줄 방향(along)의 길이와, 줄에 수직인 방향(cross)의 선 자리
    val length = if (toRight) size.height else size.width
    val edge = (if (toRight) size.width else size.height) - half
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key }
    val path = Path()
    fun move(along: Float, cross: Float) = if (toRight) path.moveTo(cross, along) else path.moveTo(along, cross)
    fun line(along: Float, cross: Float) = if (toRight) path.lineTo(cross, along) else path.lineTo(along, cross)
    fun curve(a1: Float, c1: Float, a2: Float, c2: Float) =
        if (toRight) path.quadraticTo(c1, a1, c2, a2) else path.quadraticTo(a1, c1, a2, c2)

    move(-over, edge)
    if (item != null) {
        // 항목 자리는 앞쪽 안여백 다음부터 세므로 그만큼 더한다
        val a = (item.offset - info.viewportStartOffset).toFloat() + half
        val b = a + item.size - stroke
        line(a - f, edge)
        curve(a, edge, a, edge - f)
        line(a, half + r)
        curve(a, half, a + r, half)
        line(b - r, half)
        curve(b, half, b, half + r)
        line(b, edge - f)
        curve(b, edge, b + f, edge)
    }
    line(length + over, edge)
    // 칸이 줄 끝에 걸치면 탭도 줄(과 바깥 여백) 안에서만 보이게 자른다
    clipRect(
        left = if (toRight) 0f else -over,
        top = if (toRight) -over else 0f,
        right = if (toRight) size.width else size.width + over,
        bottom = if (toRight) size.height + over else size.height
    ) { drawPath(path, color, style = Stroke(stroke)) }
}
