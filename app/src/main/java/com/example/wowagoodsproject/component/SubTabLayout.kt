package com.example.wowagoodsproject.component

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 화면 안의 세부 탭 + 그 아래(옆) 내용.
 * 세로 화면에서는 탭을 위에 가로로 늘어놓고, [vertical] 이면(가로 화면) 왼쪽에 세로로 쌓아
 * 낮은 화면에서 내용이 쓸 높이를 탭이 차지하지 않게 한다.
 */
@Composable
fun SubTabLayout(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    vertical: Boolean,
    modifier: Modifier = Modifier,
    tabTextStyle: TextStyle = MaterialTheme.typography.titleSmall,
    /** 탭마다 알림 빨간 점을 붙일지(비우면 없음) */
    alerts: List<Boolean> = emptyList(),
    fitHorizontally: Boolean = false,
    content: @Composable () -> Unit
) {
    if (vertical) {
        Row(modifier = modifier) {
            Column(
                modifier = Modifier
                    .width(VERTICAL_TAB_WIDTH)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .bottomOverlapPadding()
            ) {
                SubTabStrip(tabs, selectedIndex, onSelect, vertical = true, tabTextStyle = tabTextStyle, alerts = alerts)
            }
            VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    } else {
        Column(modifier = modifier) {
            SubTabStrip(
                tabs, selectedIndex, onSelect, vertical = false,
                tabTextStyle = tabTextStyle, alerts = alerts, fitHorizontally = fitHorizontally
            )
            content()
        }
    }
}

/**
 * 세부 탭 줄만 그린다. [vertical] 이면 칸을 위아래로 쌓는다(스크롤은 감싸는 쪽이 맡는다).
 * [enabled] 가 false 면 눌러도 바뀌지 않는다.
 */
@Composable
fun SubTabStrip(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    vertical: Boolean,
    enabled: Boolean = true,
    tabTextStyle: TextStyle = MaterialTheme.typography.titleSmall,
    alerts: List<Boolean> = emptyList(),
    /** 가로 스크롤 없이 전체 탭을 표시하고 긴 이름은 두 줄까지 허용하고 그래도 넘치면 글자를 줄인다. */
    fitHorizontally: Boolean = false
) {
    if (vertical) {
        Column(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, label ->
                VerticalTab(
                    label = label,
                    selected = selectedIndex == index,
                    enabled = enabled,
                    textStyle = tabTextStyle,
                    alert = alerts.getOrElse(index) { false },
                    onClick = { onSelect(index) }
                )
            }
        }
    } else if (fitHorizontally) {
        SecondaryTabRow(
            selectedTabIndex = selectedIndex,
            // 탭 줄은 화면 바탕(그라데이션)이 그대로 비치게 두고, 고른 탭만 강조색 글자로 알린다
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { index, label ->
                Tab(
                    selected = selectedIndex == index,
                    onClick = { onSelect(index) },
                    enabled = enabled,
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = subTabUnselectedColor(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    AlertLabel(alerts.getOrElse(index) { false }) {
                        ButtonLabel(
                            text = label,
                            style = tabTextStyle,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    } else {
        // 칸을 똑같이 나눠 글자가 다 들어가면 고정 탭, 하나라도 잘리면(영어 "Version" 등) 옆으로 미는 탭
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val fits = remember(tabs, tabTextStyle, maxWidth) {
                val per = with(density) { (maxWidth / tabs.size.coerceAtLeast(1) - TAB_TEXT_PADDING * 2).toPx() }
                tabs.all { measurer.measure(it, tabTextStyle, maxLines = 1).size.width <= per }
            }
            val tabItems: @Composable () -> Unit = {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        enabled = enabled,
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = subTabUnselectedColor(),
                        text = { AlertLabel(alerts.getOrElse(index) { false }) { ButtonLabel(label, style = tabTextStyle) } }
                    )
                }
            }
            // 탭 줄 바탕은 투명(화면 바탕과 같게)
            if (fits) SecondaryTabRow(
                selectedTabIndex = selectedIndex,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary
            ) { tabItems() }
            else SecondaryScrollableTabRow(
                selectedTabIndex = selectedIndex,
                edgePadding = 0.dp,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary
            ) { tabItems() }
        }
    }
}

/** 고르지 않은 세부 탭 글자색: 본문 글자를 흐리게(고른 탭만 또렷하게 보이도록) */
@Composable
private fun subTabUnselectedColor(): Color =
    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

/**
 * 탭·필터 같은 조작부([panel])와 목록([content])을 담는 틀.
 * 세로 화면은 조작부를 목록 위에 두고, [sidePanel] 이면(가로 화면) 왼쪽 세로 줄로 옮긴다.
 * 조작부 안의 것들은 같은 방향 값을 받아 스스로 가로/세로 모양을 바꿔 그려야 한다.
 * [tabs] 를 넘기면 세부 탭 줄도 함께 둔다: 세로 화면은 조작부 위에, 가로 화면은 조작부 오른쪽의 별도 세로 줄에.
 * 가로 화면에서는 보유 상태 필터 같은 조작부가 항상 맨 왼쪽에 온다.
 * 탭이 아닌 넓은 것을 넣을 때는 [tabsWidth] 로 그 줄의 폭을 정한다. 조작부 줄의 폭은 [panelWidth].
 */
@Composable
fun SidePanelLayout(
    sidePanel: Boolean,
    panel: @Composable () -> Unit,
    tabs: (@Composable () -> Unit)? = null,
    tabsWidth: Dp = VERTICAL_TAB_WIDTH,
    panelWidth: Dp = SIDE_PANEL_WIDTH,
    content: @Composable () -> Unit
) {
    if (sidePanel) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .bottomOverlapPadding()
            ) { panel() }
            VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            if (tabs != null) {
                Column(
                    modifier = Modifier
                        .width(tabsWidth)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                    .bottomOverlapPadding()
                ) { tabs() }
                VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            tabs?.invoke()
            panel()
            content()
        }
    }
}

private val SIDE_PANEL_WIDTH = 124.dp

/** 태블릿 검색의 왼쪽 칸(캐릭터·카테고리·상태·위시) 폭 */
val SEARCH_PANEL_WIDTH = 180.dp

private val VERTICAL_TAB_WIDTH = 88.dp

/** 세로로 쌓는 탭 한 칸. 고른 칸은 강조색 글자 + 오른쪽 가장자리의 표시 줄로 알린다. */
@Composable
private fun VerticalTab(
    label: String,
    selected: Boolean,
    textStyle: TextStyle,
    onClick: () -> Unit,
    enabled: Boolean = true,
    alert: Boolean = false
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            // 스크롤 열 안이라 높이 상한이 없다 → 내용 높이로 정해 줘야 고른 칸의 오른쪽 선(fillMaxHeight)이 그려진다
            .height(IntrinsicSize.Min)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        ButtonLabel(
            text = label,
            style = textStyle,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else subTabUnselectedColor(),
            // 폭이 88dp 라 영어 "Official (285)" 같은 이름은 두 줄까지
            maxLines = 2,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
        if (alert) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 8.dp)
                    .size(7.dp)
                    .background(MaterialTheme.colorScheme.error, androidx.compose.foundation.shape.CircleShape)
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/** Material 탭이 글자 양옆에 두는 여백 */
private val TAB_TEXT_PADDING = 16.dp

/** 글자 오른쪽 위에 알림 빨간 점(마이페이지 줄의 빨간 점과 같은 뜻) */
@Composable
private fun AlertLabel(alert: Boolean, label: @Composable () -> Unit) {
    Box {
        label()
        if (alert) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-2).dp)
                    .size(7.dp)
                    .background(MaterialTheme.colorScheme.error, androidx.compose.foundation.shape.CircleShape)
            )
        }
    }
}
