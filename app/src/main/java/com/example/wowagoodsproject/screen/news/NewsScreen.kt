package com.example.wowagoodsproject.screen.news

import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.component.AppAlertDialog
import com.example.wowagoodsproject.component.ButtonShape

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import com.example.wowagoodsproject.navigation.TopBarAction
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.component.GoodsFilterDialog
import com.example.wowagoodsproject.component.ActiveFilterChips
import com.example.wowagoodsproject.component.ActiveFilter
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.wowagoodsproject.component.CardRadius
import com.example.wowagoodsproject.component.rememberListPaging
import com.example.wowagoodsproject.component.softCard
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import android.widget.Toast
import com.example.wowagoodsproject.component.AppToast
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.component.encodeGoodsImagePath
import com.example.wowagoodsproject.db.news.NewsEntity
import com.example.wowagoodsproject.db.news.NewsType
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.ui.theme.AppStyles
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 소식의 캐릭터 칸은 "A, B" 처럼 여러 명이 들어올 수 있다. */
private fun NewsEntity.charaNames(): List<String> =
    newsChara.split(",").map { it.trim() }.filter { it.isNotEmpty() }

@Composable
fun NewsScreen(
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    onNavigateBack: () -> Unit = {},
    onNavigateToGoods: (NewsEntity) -> Unit = {},
    viewModel: NewsViewModel = viewModel(),
    listState: LazyListState = rememberLazyListState()
) {
    val news by viewModel.news.collectAsState()
    val restorableIds by viewModel.restorableIds.collectAsState()
    val message by viewModel.message.collectAsState()
    val allCharaList by viewModel.allCharaList.collectAsState()
    val charaFilter by viewModel.charaFilter.collectAsState()
    val categoryFilter by viewModel.categoryFilter.collectAsState()
    var showFilterDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current

    // 필터 선택지는 지금 소식 목록에 실제로 있는 캐릭터/카테고리로만 만든다.
    val newsCharaNames = news.flatMap { it.charaNames() }.distinct()
    val filterCharaList = newsCharaNames.map { name ->
        allCharaList.find { it.charaNm == name } ?: CharaEntity(charaNm = name)
    }
    val filterCategoryList = news.map { it.newsCategory }.filter { it.isNotBlank() }.distinct().sorted()

    // 소식이 지워져 고른 값이 목록에서 사라지면 필터도 푼다.
    LaunchedEffect(newsCharaNames, filterCategoryList) {
        if (charaFilter != null && charaFilter !in newsCharaNames) viewModel.setCharaFilter(null)
        if (categoryFilter != null && categoryFilter !in filterCategoryList) viewModel.setCategoryFilter(null)
    }

    val filteredNews = news.filter { item ->
        (charaFilter == null || charaFilter in item.charaNames()) &&
                (categoryFilter == null || item.newsCategory == categoryFilter)
    }
    val paging = rememberListPaging(listState)
    var showClearDialog by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    // 화면에 들어오면 읽음 처리한다.
    LaunchedEffect(Unit) { viewModel.markAllRead() }

    LaunchedEffect(message) {
        message?.let {
            AppToast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    if (showFilterDialog) {
        GoodsFilterDialog(
            widthSizeClass = widthSizeClass,
            charaList = filterCharaList,
            categoryList = filterCategoryList,
            selectedCharaFilter = charaFilter,
            selectedCategoryFilter = categoryFilter,
            onCharaSelect = { viewModel.setCharaFilter(it) },
            onCategorySelect = { viewModel.setCategoryFilter(it) },
            onClearFilter = { viewModel.clearFilter() },
            onDismiss = { showFilterDialog = false }
        )
    }

    if (showClearDialog) {
        AppAlertDialog(

            onDismissRequest = { showClearDialog = false },
            title = { Text(tr(R.string.news_clear_all)) },
            text = { Text(tr(R.string.news_clear_q, news.size)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAll()
                    showClearDialog = false
                }) { ButtonLabel(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { ButtonLabel(tr(R.string.common_cancel)) }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = tr(R.string.common_news),
            onBack = onNavigateBack,
            actions = {
                if (news.isNotEmpty()) {
                    TopBarAction(
                        icon = Icons.Default.FilterList,
                        contentDescription = tr(R.string.common_filter),
                        onClick = { showFilterDialog = true },
                        active = charaFilter != null || categoryFilter != null
                    )
                    TextButton(onClick = { showClearDialog = true }) { ButtonLabel(tr(R.string.common_delete_all)) }
                }
            }
        )
        ActiveFilterChips(
            filters = listOfNotNull(
                charaFilter?.let { ActiveFilter(it) { viewModel.setCharaFilter(null) } },
                categoryFilter?.let { ActiveFilter(it) { viewModel.setCategoryFilter(null) } }
            ),
            onClearAll = { viewModel.clearFilter() }
        )

        if (news.isEmpty()) {
            com.example.wowagoodsproject.component.EmptyState(
                icon = Icons.Default.Notifications,
                title = tr(R.string.news_empty),
                message = tr(R.string.news_empty_msg)
            )
        } else if (filteredNews.isEmpty()) {
            com.example.wowagoodsproject.component.EmptyState(
                icon = Icons.Default.FilterList,
                title = tr(R.string.news_no_match)
            )
        } else {
            // 카드 크기는 화면 높이에 맞춰 정한다: 한 화면에 약 2.5장이 보일 만큼 키운다
            // (카드 높이는 사진 칸이 정하므로 사진 높이를 계산해 넣어 준다)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val cardHeight = (maxHeight - 16.dp) / 2.5f - 12.dp
                // 사진 칸 밖의 줄(종류·날짜 머리 줄·위아래 여백)이 대략 76dp 차지한다
                val thumbHeight = (cardHeight - 76.dp).coerceIn(72.dp, 200.dp)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    // 홈·공식 목록과 같은 둥근 카드를 간격을 두고 쌓는다
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredNews.take(paging.shown), key = { it.newsId }) { item ->
                        NewsCard(
                            news = item,
                            timeText = dateFormat.format(Date(item.newsTime)),
                            canRestore = item.newsChangedId in restorableIds,
                            thumbHeight = thumbHeight,
                            onGoClick = { onNavigateToGoods(item) },
                            onRestore = { viewModel.restoreStatus(item) },
                            onDelete = { viewModel.delete(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsCard(
    news: NewsEntity,
    timeText: String,
    canRestore: Boolean,
    /** 사진 칸 높이(칸 폭은 이 값에 맞춰 같은 비율로 정한다) */
    thumbHeight: Dp,
    onGoClick: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val isChanged = news.type == NewsType.CHANGED_GOODS
    val accent = if (isChanged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val encodedPath = encodeGoodsImagePath(news.newsImgUrl)

    // 홈·공식과 같은 둥근 카드(테두리로 경계가 분명하다). 왼쪽 세로선은 소식 종류 색(신규=강조색, 변경=빨강).
    Column(modifier = Modifier.softCard(CardRadius.item)) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Column(modifier = Modifier.padding(start = AppStyles.paddingMedium, top = 4.dp, bottom = 4.dp)) {

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isChanged) tr(R.string.news_needs_check) else tr(R.string.notif_new_goods),
                    style = AppStyles.textCardSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(modifier = Modifier.width(AppStyles.paddingSmall))
                Text(
                    text = timeText,
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = tr(R.string.news_delete),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppStyles.paddingSmall))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = thumbHeight * 0.89f, height = thumbHeight)
                        .clip(ButtonShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(
                            model = if (encodedPath.isNotEmpty()) encodedPath else null
                        ),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.width(AppStyles.paddingMedium))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DataTr.chara(news.newsChara),
                        style = AppStyles.textCardTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = DataTr.category(news.newsCategory),
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = DataTr.series(news.newsSeries),
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (news.newsPrice.isNotBlank()) {
                        Text(
                            text = DataTr.price(news.newsPrice),
                            style = AppStyles.textCardSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TextButton(onClick = onGoClick) { ButtonLabel(tr(R.string.changed_go)) }
            }

            // 변경 소식은 같은 카드 아랫줄에 무엇이 바뀌었는지 적는다.
            if (news.detailLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    news.detailLines.forEach { line ->
                        Text(
                            text = "· $line",
                            style = AppStyles.textCardSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (canRestore) {
                    Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                    TextButton(
                        onClick = onRestore,
                        shape = ButtonShape,
                        modifier = Modifier.align(Alignment.End)
                    ) { ButtonLabel(tr(R.string.changed_restore), fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
    }
}
