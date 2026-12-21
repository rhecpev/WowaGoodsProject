package com.example.wowagoodsproject.screen.character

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.component.CharaChip
import com.example.wowagoodsproject.db.character.CharaEntity

/** 선호 캐릭터를 정한 순서대로 */
internal fun List<CharaEntity>.favoritesInOrder(): List<CharaEntity> =
    filter { it.charaIsFavorite }.sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })

/** 세로로 세운 줄의 폭 */
internal val CHARA_STRIP_WIDTH = 92.dp

/**
 * 캐릭터 아이콘 줄: 선호 | 그 외. 고른 칸은 [tabColor] 파일철 탭 모양으로 그려 이어지는 목록 카드와 붙어 보인다.
 * [vertical] 이면(가로 화면) 세로로 세우고 탭은 오른쪽 카드로 이어진다.
 */
@Composable
internal fun CharaStrip(
    favorites: List<CharaEntity>,
    others: List<CharaEntity>,
    selectedName: String?,
    vertical: Boolean,
    state: LazyListState,
    tabColor: Color,
    onPick: (CharaEntity) -> Unit,
    modifier: Modifier = Modifier,
    /** 있으면 고른 캐릭터 사진을 접기 움직임에 잇는다(세로 화면) */
    header: CharaHeaderState? = null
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
        items(favorites, key = { it.charaNm }) { StripItem(it, it.charaNm == selectedName, vertical, tabColor, header) { onPick(it) } }
        if (favorites.isNotEmpty() && others.isNotEmpty()) item(key = "__divider") {
            val color = MaterialTheme.colorScheme.outlineVariant
            if (vertical) Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(color))
            else Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp).width(1.dp).height(52.dp).background(color))
        }
        items(others, key = { it.charaNm }) { StripItem(it, it.charaNm == selectedName, vertical, tabColor, header) { onPick(it) } }
    }
    if (vertical) LazyColumn(modifier = modifier.width(CHARA_STRIP_WIDTH), state = state, contentPadding = PaddingValues(vertical = TAB_FLARE), content = content)
    else LazyRow(modifier = modifier.fillMaxWidth(), state = state, contentPadding = PaddingValues(horizontal = TAB_FLARE), content = content)
}

@Composable
private fun StripItem(chara: CharaEntity, selected: Boolean, vertical: Boolean, tabColor: Color, header: CharaHeaderState?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .then(if (vertical) Modifier.fillMaxWidth() else Modifier.widthIn(min = 72.dp, max = 100.dp))
            .then(if (selected) Modifier.folderTab(tabColor, vertical) else Modifier)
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
/** 탭이 카드와 만나는 곳에서 바깥으로 벌어지는 곡선의 크기 */
private val TAB_FLARE = 10.dp

/** 카드로 이어지는 파일철 탭 바탕. 이어지는 쪽(아래, [toRight] 면 오른쪽) 모서리는 바깥으로 벌어진다. */
private fun Modifier.folderTab(color: Color, toRight: Boolean): Modifier = drawBehind {
    val r = TAB_RADIUS.toPx()
    val f = TAB_FLARE.toPx()
    val w = size.width
    val h = size.height
    val path = Path().apply {
        if (toRight) {
            moveTo(w, -f); quadraticTo(w, 0f, w - f, 0f)
            lineTo(r, 0f); quadraticTo(0f, 0f, 0f, r)
            lineTo(0f, h - r); quadraticTo(0f, h, r, h)
            lineTo(w - f, h); quadraticTo(w, h, w, h + f)
        } else {
            moveTo(-f, h); quadraticTo(0f, h, 0f, h - f)
            lineTo(0f, r); quadraticTo(0f, 0f, r, 0f)
            lineTo(w - r, 0f); quadraticTo(w, 0f, w, r)
            lineTo(w, h - f); quadraticTo(w, h, w + f, h)
        }
        close()
    }
    drawPath(path, color)
}
