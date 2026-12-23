package com.example.wowagoodsproject.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val BAR_HEIGHT = 64.dp
private val BAR_SIDE_PADDING = 12.dp
private val BAR_EDGE_GAP = 8.dp
private val ITEM_WIDTH = 72.dp
private val ITEM_GAP = 4.dp
private val BAR_TOP_GAP = 8.dp
private val BAR_BOTTOM_GAP = 16.dp

/** 떠 있는 하단 메뉴가 덮는 높이(위아래 틈 포함). 본문은 이 뒤로 지나가고, 스크롤 끝에만 이만큼 여백을 둔다. */
val FLOATING_NAV_SPACE = BAR_HEIGHT + BAR_TOP_GAP + BAR_BOTTOM_GAP

/** 왼쪽 메뉴 대신 떠 있는 하단 메뉴를 쓸 만큼 큰 화면인지. 높이가 낮은 휴대폰 가로는 왼쪽 메뉴를 그대로 쓴다. */
@Composable
fun useFloatingNav(): Boolean = usesFloatingNav(LocalConfiguration.current)

fun usesFloatingNav(c: android.content.res.Configuration): Boolean = c.screenWidthDp >= 600 && c.screenHeightDp >= 480

class FloatingNavEntry(
    val label: String,
    val selected: Boolean,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val iconRes: Int? = null,
    val badge: Boolean = false,
    val onClick: () -> Unit
)

/** 태블릿 하단에 떠 있는 알약 모양 메뉴. 고른 탭만 강조색이 되고 아이콘 아래에 이름이 나온다. */
@Composable
fun FloatingNavBar(entries: List<FloatingNavEntry>, modifier: Modifier = Modifier) {
    // 본문보다 튀지 않게 바탕은 화면과 같은 계열로 두고, 강조색은 고른 탭에만 쓴다. 본문과는 그림자와 얇은 테두리로 가른다
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        // 세로 태블릿의 반쪽처럼 좁은 자리에서는 칸을 줄여 메뉴가 잘리지 않게 한다
        val room = maxWidth - BAR_EDGE_GAP * 2 - BAR_SIDE_PADDING * 2 - ITEM_GAP * (entries.size - 1)
        val itemWidth = (room / entries.size).coerceIn(0.dp, ITEM_WIDTH)
        Row(
            modifier = Modifier
                .padding(top = BAR_TOP_GAP, bottom = BAR_BOTTOM_GAP)
                .shadow(6.dp, CircleShape)
                .background(colors.surfaceContainerHigh)
                .border(1.dp, colors.outlineVariant, CircleShape)
                .height(BAR_HEIGHT)
                .padding(horizontal = BAR_SIDE_PADDING)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ITEM_GAP),
            verticalAlignment = Alignment.CenterVertically
        ) {
            entries.forEach { e ->
                CompositionLocalProvider(LocalContentColor provides if (e.selected) colors.primary else colors.onSurfaceVariant) {
                    Column(
                        modifier = Modifier
                            .size(width = itemWidth, height = 52.dp)
                            .clip(CircleShape)
                            .selectable(selected = e.selected, role = Role.Tab, onClick = e.onClick)
                            .semantics { contentDescription = e.label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        BadgedBox(badge = { if (e.badge) Badge() }) {
                            TabIcon(e.selected, e.selectedIcon, e.unselectedIcon, e.iconRes)
                        }
                        // 이름이 펼쳐지며 아이콘을 위로 밀어 올린다. 화면 읽기는 칸의 설명이 맡는다
                        AnimatedVisibility(
                            visible = e.selected,
                            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                            exit = shrinkVertically(tween(150)) + fadeOut(tween(100))
                        ) {
                            Box(modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp).clearAndSetSemantics { }) { TabLabel(e.label) }
                        }
                    }
                }
            }
        }
    }
}
