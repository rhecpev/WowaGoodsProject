package com.example.wowagoodsproject.screen.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.charaLabel
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.series.SeriesEntity
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.ui.theme.AppStyles

/**
 * 홈: 맨 위 오른쪽에 검색 · 구매예정 · 소식 단추, 아래로 묶음들(마이페이지 '홈 화면 순서'에서 순서를 바꾼다).
 * 기본 순서는 최신 시리즈 → 선호 캐릭터. 보유 굿즈 게이지는 마이페이지 굿즈 탭 맨 위로 옮겼다.
 * - 선호 캐릭터 공식 수집현황: 캐릭터마다 한 줄(사진 · 막대 · 보유/구매예정/미보유 · 보유/전체 · %), 셋까지 보이고 아래 화살표로 펼친다.
 *   선호 캐릭터가 없으면 묶음째 숨긴다. 화살표는 캐릭터별 화면으로(하단 탭에는 없다).
 * - 최신 시리즈: 좌우로 넘기는 카드 줄. 화살표는 공식 탭으로.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(),
    unreadNews: Int = 0,
    onOpenSearch: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenCharas: () -> Unit,
    onOpenChara: (CharaEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onSeeAllSeries: () -> Unit,
    /** 순서 바꾸기를 마쳤을 때(저장·취소): 마이페이지 설정으로 돌아간다 */
    onReorderDone: () -> Unit = {}
) {
    val favorites by viewModel.favorites.collectAsState()
    val recentSeries by viewModel.recentSeries.collectAsState()
    val savedOrder by HomeSectionOrder.order.collectAsState()
    // 마이페이지 '홈 화면 순서'를 누르면 이 화면이 순서 바꾸기 모드로 열린다: 묶음을 끌어서 바꾸고 저장·취소
    val editing by HomeSectionOrder.editing.collectAsState()
    var editOrder by remember(editing) { mutableStateOf(savedOrder) }
    var dragging by remember { mutableStateOf(false) }
    val order = if (editing) editOrder else savedOrder
    val context = androidx.compose.ui.platform.LocalContext.current
    // 다른 탭으로 나가면 순서 바꾸기는 저장하지 않고 끝낸다
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { HomeSectionOrder.editing.value = false } }
    val loaded by viewModel.loaded.collectAsState()
    val colorOrder by viewModel.colorOrder.collectAsState()
    val allCharas by viewModel.charas.collectAsState()
    // 막대 색: 마이페이지 수집 현황과 같은 캐릭터 색
    val charaColors by com.example.wowagoodsproject.component.rememberCharaColors(colorOrder, allCharas)
    // 선호 캐릭터가 셋보다 많으면 '…'을 눌러 아래로 펼친다
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    if (editing) com.example.wowagoodsproject.component.ReorderBar(
        onReset = if (editOrder != HomeSectionOrder.DEFAULT) ({ editOrder = HomeSectionOrder.DEFAULT }) else null,
        onCancel = { HomeSectionOrder.editing.value = false; onReorderDone() },
        onSave = {
            HomeSectionOrder.set(context, editOrder)
            HomeSectionOrder.editing.value = false
            onReorderDone()
        }
    )
        // 머리 줄(검색·구매예정·소식)은 스크롤해도 위에 붙어 있고, 아래 내용과 선으로 나눈다
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Default.Search, contentDescription = tr(R.string.nav_search))
            }
            IconButton(onClick = onOpenPending) {
                Icon(Icons.Default.Inventory2, contentDescription = tr(R.string.common_pending_goods))
            }
            IconButton(onClick = onOpenNews) {
                BadgedBox(badge = { if (unreadNews > 0) Badge() }) {
                    Icon(Icons.Default.Notifications, contentDescription = tr(R.string.common_news))
                }
            }
        }
        HorizontalDivider(color = AppStyles.headerDivider)
    Column(
        modifier = Modifier
            .fillMaxSize()
            // 묶음을 끄는 동안은 화면이 스크롤되지 않게
            .verticalScroll(rememberScrollState(), enabled = !dragging)
            .padding(bottom = AppStyles.paddingLarge)
    ) {

        // 묶음을 순서대로, 사이에 구분선. 선호 캐릭터가 없어도 묶음은 남기고 정하는 길(화살표)을 안내한다.
        com.example.wowagoodsproject.component.ReorderableColumn(
            items = order,
            key = { it.id },
            editing = editing,
            onMove = { from, to -> editOrder = HomeSectionOrder.move(editOrder, from, to - from) },
            label = { it.label },
            spacing = if (editing) 12.dp else 0.dp,
            onDraggingChange = { dragging = it },
            modifier = if (editing) Modifier.padding(horizontal = 8.dp) else Modifier
        ) { section ->
          // 순서 바꾸기 중에는 오른쪽 위 손잡이가 화살표를 가리지 않게 비켜 둔다
          Column(modifier = if (editing) Modifier.padding(end = 40.dp, bottom = 12.dp) else Modifier) {
            val i = order.indexOf(section)
            if (i > 0 && !editing) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = AppStyles.paddingLarge, start = 16.dp, end = 16.dp),
                    thickness = 2.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
            when (section) {
                HomeSectionOrder.Section.FAVORITES -> {
                    SectionHeader(title = section.label, actionLabel = tr(R.string.home_go_charas), onAction = onOpenCharas)
                    if (favorites.isEmpty() && loaded) {
                        Text(
                            text = tr(R.string.home_fav_empty),
                            style = AppStyles.textCardSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenCharas)
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                    (if (expanded) favorites else favorites.take(3)).forEachIndexed { i, it ->
                        HomeCharaRow(it, rank = i + 1, color = charaColors[it.chara.charaNm], onClick = { onOpenChara(it.chara) })
                    }
                    if (favorites.size > 3) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = tr(if (expanded) R.string.home_fav_less else R.string.home_fav_more),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HomeSectionOrder.Section.RECENT_SERIES -> {
                    SectionHeader(title = section.label, actionLabel = tr(R.string.home_go_official), onAction = onSeeAllSeries)
                    // 세로 두 줄, 가로로 넘긴다. 위→아래, 왼쪽→오른쪽 순서(최신이 왼쪽 위).
                    // 카드 폭은 세로 폰에서 두 칸 남짓 보이게(오른쪽에 다음 카드가 걸쳐 보여 넘길 수 있음을 알린다).
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val cardWidth = ((maxWidth - 16.dp - 12.dp * 2) / 2.3f).coerceIn(SERIES_CARD_MIN_WIDTH, 200.dp)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentSeries.chunked(2), key = { col -> col.first().series.seriesNm }) { col ->
                                Column(modifier = Modifier.width(cardWidth), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    col.forEach { s -> HomeSeriesCard(s, onClick = { onOpenSeries(s.series) }, modifier = Modifier.fillMaxWidth()) }
                                    // 홀수 개면 마지막 칸 아래를 비워 둔다(높이를 맞춘다)
                                    if (col.size == 1) Spacer(modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
          }
        }
    }
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 4.dp, top = AppStyles.paddingLarge, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onAction) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = actionLabel,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** 최신 시리즈 카드 최소 폭: 이 폭으로 한 줄 칸 수를 정한다 */
private val SERIES_CARD_MIN_WIDTH = 130.dp

private fun HomeChara.fraction(): Float = if (total > 0) gotten.toFloat() / total else 0f
private fun HomeChara.complete(): Boolean = total > 0 && gotten == total
/** 보유 + 구매예정 비율(막대의 옅은 부분 끝) */
private fun HomeChara.fractionWithPending(): Float = if (total > 0) ((gotten + pending).toFloat() / total).coerceAtMost(1f) else 0f

@Composable
private fun CharaAvatar(item: HomeChara, size: androidx.compose.ui.unit.Dp) {
    Image(
        painter = rememberAsyncImagePainter(model = item.chara.charaUrl.ifEmpty { null }),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

/** 막대(2dp 바탕선 위 채운 막대, 마이페이지 수집 현황과 같은 선 스타일) */
@Composable
private fun CollectBar(item: HomeChara, color: Color?, thick: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier.height(thick + 2.dp), contentAlignment = Alignment.CenterStart) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        val barColor = if (item.complete()) AppStyles.colorGotten else color ?: MaterialTheme.colorScheme.primary
        // 구매예정: 보유 막대 뒤로 같은 색을 옅게(마이페이지 수집 현황과 같다)
        if (item.pending > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.fractionWithPending())
                    .height(thick)
                    .background(barColor.copy(alpha = com.example.wowagoodsproject.component.PENDING_BAR_ALPHA))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(item.fraction())
                .height(thick)
                .background(barColor)
        )
    }
}

/** 보유/전체 위, % 아래 */
@Composable
private fun CountPercent(item: HomeChara) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 56.dp)) {
        Text(
            text = com.example.wowagoodsproject.component.collectCountText(item.gotten, item.pending, item.total),
            style = AppStyles.textCardSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            // 버림: 다 모았을 때만 100%
            text = "${(item.fraction() * 100).toInt()}%",
            style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.Bold),
            color = if (item.complete()) AppStyles.colorGotten else MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

/** 선호 캐릭터 한 줄([rank] 는 선호 순위, 1부터): 사진 | 막대, 그 아래 보유 · 구매예정 · 미보유 수 | 보유/전체 · % */
@Composable
private fun HomeCharaRow(item: HomeChara, rank: Int, color: Color?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1·2·3등은 사진 오른쪽 위에 작은 금·은·동 왕관(사진 위에서도 보이게 동그란 바탕)
        Box {
            CharaAvatar(item, 52.dp)
            if (com.example.wowagoodsproject.component.rankCrownColor(rank) != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(18.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.wowagoodsproject.component.RankCrown(rank, Modifier.size(13.dp))
                }
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectBar(item, color, 8.dp, Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(4.dp))
            Row {
                StatusCount(tr(R.string.common_status_gotten), item.gotten, AppStyles.colorGotten, Alignment.Start, Modifier.weight(1f))
                StatusCount(tr(R.string.common_status_pending), item.pending, AppStyles.colorPending, Alignment.CenterHorizontally, Modifier.weight(1f))
                StatusCount(tr(R.string.common_status_none), item.notGotten, AppStyles.colorNotGotten, Alignment.End, Modifier.weight(1f))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        CountPercent(item)
    }
}

@Composable
private fun StatusCount(label: String, n: Int, color: Color, align: Alignment.Horizontal, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = align) {
        Text(label, style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = "$n",
            style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1
        )
    }
}

/** 최신 시리즈 카드: 사진, 이름, 날짜 · 보유/전체 */
@Composable
private fun HomeSeriesCard(item: HomeSeries, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = rememberAsyncImagePainter(model = item.series.seriesUrl.ifEmpty { null }),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
            // 선호 캐릭터 굿즈가 있는 시리즈
            if (item.hasFavorite) {
                // 선호 캐릭터 표시와 같은 하트(캐릭터 칩의 하트), 사진 위에서도 보이게 동그란 바탕 위에
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(24.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Favorite,
                        contentDescription = tr(R.string.home_series_has_favorite),
                        tint = com.example.wowagoodsproject.ui.theme.AppStyles.colorFavorite,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = DataTr.series(item.series.seriesNm),
            style = AppStyles.textCardSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2
        )
        Text(
            text = listOf(item.series.seriesDate, if (item.total > 0) "${item.gotten}/${item.total}" else "")
                .filter { it.isNotBlank() }.joinToString(" · "),
            style = AppStyles.textCardSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
