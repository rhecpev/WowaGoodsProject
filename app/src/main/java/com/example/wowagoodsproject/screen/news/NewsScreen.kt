package com.example.wowagoodsproject.screen.news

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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import android.widget.Toast
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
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
    var showClearDialog by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    // 화면에 들어오면 읽음 처리한다.
    LaunchedEffect(Unit) { viewModel.markAllRead() }

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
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
        AlertDialog(
            // 앱 전체 기준: 팝업도 둥근 모서리 없이 각지게.
            shape = RectangleShape,
            onDismissRequest = { showClearDialog = false },
            title = { Text(tr(R.string.news_clear_all)) },
            text = { Text(tr(R.string.news_clear_q, news.size)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAll()
                    showClearDialog = false
                }) { Text(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(tr(R.string.common_cancel)) }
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
                    TextButton(onClick = { showClearDialog = true }) { Text(tr(R.string.common_delete_all)) }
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
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tr(R.string.news_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
                    Text(
                        text = tr(R.string.news_empty_msg),
                        style = AppStyles.textCardSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (filteredNews.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tr(R.string.news_no_match),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                // 항목마다 아래 구분선이 있어 항목 사이 간격은 두지 않는다.
                contentPadding = PaddingValues(vertical = AppStyles.paddingSmall)
            ) {
                items(filteredNews, key = { it.newsId }) { item ->
                    NewsCard(
                        news = item,
                        timeText = dateFormat.format(Date(item.newsTime)),
                        canRestore = item.newsChangedId in restorableIds,
                        onGoClick = { onNavigateToGoods(item) },
                        onRestore = { viewModel.restoreStatus(item) },
                        onDelete = { viewModel.delete(item) }
                    )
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
    onGoClick: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val isChanged = news.type == NewsType.CHANGED_GOODS
    val accent = if (isChanged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val encodedPath = encodeGoodsImagePath(news.newsImgUrl)

    // 카드 배경(surface)은 밝은 테마에서 바탕과 거의 같아 항목 경계가 사라졌다.
    // 박스 대신 왼쪽에 소식 종류 색(신규=강조색, 변경=빨강)의 세로선을 긋고 항목 아래를 얇은 선으로 나눈다.
    // 두 색 모두 모든 테마에서 바탕 대비 3:1 이상이라 항목 시작이 분명하다.
    Column(modifier = Modifier.padding(horizontal = AppStyles.paddingMedium)) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = AppStyles.paddingSmall)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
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
                        imageVector = Icons.Default.Close,
                        contentDescription = tr(R.string.news_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppStyles.paddingSmall))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 72.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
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

                TextButton(onClick = onGoClick) { Text(tr(R.string.changed_go)) }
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
                        shape = RectangleShape,
                        modifier = Modifier.align(Alignment.End)
                    ) { Text(tr(R.string.changed_restore), fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
