package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.navigation.TopBarAction
import com.example.wowagoodsproject.ui.theme.AppStyles
import java.io.File

/*
 * 직접 등록하는 굿즈(명조 2차창작·배신 굿즈)의 시리즈 목록. 명조 공식 시리즈 목록과 같은 모양:
 * 폭을 다 쓰는 카드(위 사진, 아래 이름·날짜, 구분선, 등장 캐릭터 칩), 시리즈 제목 검색, 캐릭터로 시리즈 찾기.
 */

/** 시리즈 카드 안의 캐릭터 한 칸 */
data class SeriesCharaInfo(
    val name: String,
    /** 사진 주소나 경로. 없으면 빈 문자열 */
    val avatar: String,
    val favorite: Boolean,
    /** 선호 우선순위(작을수록 앞). 선호가 아니면 0 */
    val favoriteOrder: Int,
    val gotten: Int,
    val total: Int
)

/** 시리즈 카드 한 장 */
data class SeriesCard(
    val name: String,
    /** 카드 사진: 등록한 배경 사진, 없으면 그 시리즈 굿즈 사진. 없으면 빈 문자열 */
    val cover: String,
    val total: Int,
    val gotten: Int,
    val pending: Int,
    /** 사용자가 등록한 시리즈인지(이름·사진을 고칠 수 있다) */
    val registered: Boolean,
    /** 가장 최근 등록한 굿즈 날짜(정렬·표시용) */
    val latest: String,
    /** 등장 캐릭터(선호 먼저, 굿즈 많은 순) */
    val charas: List<SeriesCharaInfo> = emptyList()
)

/** 사진 경로나 주소를 Coil 에 넘길 값으로 */
/**
 * 시리즈 카드 이름. 이 카드들은 2차창작·배신 굿즈 시리즈라 사용자가 직접 적은 이름을 그대로 보여 주고,
 * 앱이 붙이는 "미분류" 만 번역한다.
 */
internal fun seriesCardLabel(name: String): String =
    if (name == com.example.wowagoodsproject.screen.fan.UNCATEGORIZED) DataTr.series(name) else name

internal fun seriesImageModel(path: String): Any? = when {
    path.isEmpty() -> null
    path.startsWith("http") -> path
    else -> File(path)
}

/**
 * 굿즈 목록을 시리즈 카드로 묶는다. [registered] 는 등록한 시리즈(이름 → 배경 사진). 등록만 하고 굿즈가 없는 시리즈도 카드가 된다.
 * [charaInfo] 는 캐릭터 이름 → (사진, 선호 우선순위 또는 null).
 * 최근 등록 순, 등록만 한 시리즈는 이름순으로 뒤에. 미분류는 언제나 맨 아래.
 */
fun <T> seriesCards(
    goods: List<T>,
    seriesOf: (T) -> String,
    statusOf: (T) -> GoodsStatus,
    imageOf: (T) -> String,
    dateOf: (T) -> String,
    charaOf: (T) -> String = { "" },
    registered: Map<String, String>,
    /** 등록한 시리즈의 날짜. 있으면 카드 날짜·정렬에 굿즈 최근 등록일 대신 쓴다 */
    registeredDates: Map<String, String> = emptyMap(),
    charaInfo: (String) -> Pair<String, Int?> = { "" to null },
    noSeriesName: String,
    /** 대소문자만 다른 시리즈 이름을 한 카드로 묶는다(2차창작: 등록 시리즈도 대소문자를 가리지 않는다). 이름은 등록한 것을 먼저 쓴다 */
    ignoreCase: Boolean = false,
    /** 수집제외 표시. 켜진 굿즈는 수집률(보유 / 전체)에서 뺀다 */
    excludedOf: (T) -> Boolean = { false },
): List<SeriesCard> {
    val canonical = HashMap<String, String>()
    if (ignoreCase) {
        registered.keys.forEach { canonical.putIfAbsent(it.trim().lowercase(), it) }
        goods.forEach { g -> seriesOf(g).trim().takeIf { it.isNotEmpty() }?.let { canonical.putIfAbsent(it.lowercase(), it) } }
    }
    fun key(g: T): String {
        val raw = seriesOf(g).trim().ifEmpty { return noSeriesName }
        return if (ignoreCase) canonical[raw.lowercase()] ?: raw else raw
    }
    val byName = goods.groupBy { key(it) }
    val names = byName.keys + registered.keys.filter { it !in byName }
    return names.map { name ->
        val list = byName[name].orEmpty()
        val counts = linkedMapOf<String, IntArray>() // 이름 → [보유, 전체]
        // 수집제외는 수집률(보유 / 전체)의 분모에서도 뺀다.
        list.filter { !excludedOf(it) }.forEach { g ->
            charaOf(g).split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { c ->
                val a = counts.getOrPut(c) { IntArray(2) }
                if (statusOf(g) == GoodsStatus.GOTTEN) a[0]++
                a[1]++
            }
        }
        val charas = counts.map { (c, a) ->
            val (avatar, fav) = charaInfo(c)
            SeriesCharaInfo(c, avatar, fav != null, fav ?: 0, a[0], a[1])
        }.sortedWith(
            compareByDescending<SeriesCharaInfo> { it.favorite }
                .thenBy { if (it.favorite) it.favoriteOrder else 0 }
                .thenByDescending { it.total }
                .thenBy { it.name }
        )
        SeriesCard(
            name = name,
            cover = registered[name].orEmpty().ifEmpty { list.firstOrNull { imageOf(it).isNotEmpty() }?.let(imageOf).orEmpty() },
            total = list.count { !excludedOf(it) },
            gotten = list.count { statusOf(it) == GoodsStatus.GOTTEN },
            pending = list.count { statusOf(it) == GoodsStatus.PENDING },
            registered = name in registered,
            latest = registeredDates[name]?.takeIf { it.isNotBlank() } ?: list.maxOfOrNull(dateOf).orEmpty(),
            charas = charas
        )
    }.sortedWith(
        // 미분류는 정렬 기준과 상관없이 맨 아래
        compareBy<SeriesCard> { it.name == noSeriesName }
            .thenByDescending { it.latest }
            .thenBy { it.name }
    )
}

/**
 * 시리즈 목록 화면 본체(명조 공식 시리즈 목록과 같은 모양).
 * 오른쪽 위 검색(시리즈 제목) · 필터(캐릭터로 시리즈 찾기) + [actions].
 * @param charaChoices 캐릭터 필터 팝업에 보일 캐릭터
 * @param leading 맨 앞에 둘 카드(예: 2차창작 '전체 굿즈')
 */
@Composable
fun SeriesListPage(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    cards: List<SeriesCard>,
    charaChoices: List<CharaEntity>,
    isLandscape: Boolean,
    onOpen: (String) -> Unit,
    emptyTitle: String,
    emptyMessage: String? = null,
    leading: SeriesCard? = null,
    onOpenLeading: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var charaFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var showCharaFilter by remember { mutableStateOf(false) }
    var charaQuery by remember { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }

    if (showCharaFilter) {
        FilterDialogFrame(
            title = tr(R.string.series_find_by_chara),
            onDismiss = { showCharaFilter = false },
            onClear = if (charaFilter != null) ({ charaFilter = null; showCharaFilter = false }) else null
        ) {
            SearchField(query = charaQuery, onQueryChange = { charaQuery = it }, placeholder = tr(R.string.filter_chara_search))
            Spacer(modifier = Modifier.height(12.dp))
            CharaChoiceGrid(
                charas = charaChoices.filter { DataTr.matches(it.charaNm, DataTr.chara(it.charaNm), charaQuery) },
                selectedName = charaFilter,
                onSelect = { c ->
                    charaFilter = if (charaFilter == c.charaNm) null else c.charaNm
                    showCharaFilter = false
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    val shown = cards.filter { c ->
        DataTr.matches(c.name, seriesCardLabel(c.name), query) && (charaFilter == null || c.charas.any { it.name == charaFilter })
    }
    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = title,
            subtitle = subtitle,
            onBack = onBack,
            actions = {
                TopBarAction(
                    icon = Icons.Default.Search,
                    contentDescription = tr(R.string.series_title_search),
                    onClick = {
                        // 닫을 때는 검색어도 지워서 보이지 않는 조건이 남지 않게 한다.
                        if (showSearch) query = ""
                        showSearch = !showSearch
                    },
                    active = showSearch || query.isNotEmpty()
                )
                TopBarAction(
                    icon = Icons.Default.FilterList,
                    contentDescription = tr(R.string.series_chara_filter),
                    onClick = { showCharaFilter = true },
                    active = charaFilter != null
                )
                actions()
            }
        )
        if (showSearch) {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = tr(R.string.series_title_search),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(searchFocus)
            )
            LaunchedEffect(Unit) { if (query.isEmpty()) runCatching { searchFocus.requestFocus() } }
        }
        ActiveFilterChips(filters = listOfNotNull(charaFilter?.let { ActiveFilter(it) { charaFilter = null } }))
        val filtering = query.isNotBlank() || charaFilter != null
        val lead = leading?.takeIf { !filtering }
        if (shown.isEmpty() && lead == null) {
            if (filtering) {
                EmptyState(
                    icon = Icons.Default.SearchOff,
                    title = if (query.isNotBlank()) tr(R.string.series_no_results_query, query.trim()) else tr(R.string.series_no_results_chara, DataTr.chara(charaFilter.orEmpty()))
                )
            } else {
                EmptyState(icon = Icons.Outlined.CollectionsBookmark, title = emptyTitle, message = emptyMessage)
            }
            return@Column
        }
        // 공식 시리즈 목록과 같은 여백·간격 · 한 줄 개수
        val columns by SeriesColumns.count.collectAsState()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp).withBottomOverlap(),
            verticalArrangement = Arrangement.spacedBy(seriesGridGap(columns))
        ) {
            val all = listOfNotNull(lead) + shown
            if (columns > 1) items(all.withIndex().toList().chunked(columns), key = { r -> "row_" + r.first().index }) { row ->
                SeriesGridRow(row, columns) { (index, card) ->
                    SeriesGridCard(
                        card = card,
                        columns = columns,
                        onClick = { if (index == 0 && lead != null) onOpenLeading() else onOpen(card.name) }
                    )
                }
            } else itemsIndexed(all, key = { i, c -> if (i == 0 && lead != null) "__leading" else c.name }) { index, card ->
                SeriesListCard(card, isLandscape, onClick = { if (index == 0 && lead != null) onOpenLeading() else onOpen(card.name) })
            }
        }
    }
}

/** 시리즈 카드의 제목·날짜와 캐릭터 줄을 안쪽으로 들이는 폭 */
val SERIES_CARD_INDENT = 8.dp

/**
 * 공식·비공식 시리즈 카드의 머리 줄. 세로 화면은 이름 아래에 날짜, 오른쪽에 들어가는 화살표.
 * [wide] 가로 화면은 카드 높이가 정해져 있어 이름과 날짜를 한 줄에 둔다.
 */
@Composable
fun SeriesCardHeader(
    title: String,
    info: String,
    hasDate: Boolean,
    wide: Boolean,
    /** 그리드에서 같은 줄 카드 높이가 맞게 이름은 늘 두 줄 자리, 날짜 줄은 한 줄만 쓴다 */
    inGrid: Boolean = false
) {
    val infoText: @Composable () -> Unit = {
        Text(
            info, style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (inGrid) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis
        )
    }
    Row(modifier = Modifier.fillMaxWidth().padding(start = SERIES_CARD_INDENT), verticalAlignment = Alignment.CenterVertically) {
        if (wide) {
            Text(title, style = AppStyles.textCardTitle.copy(fontSize = 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            infoText()
        } else {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = if (inGrid) AppStyles.textCardTitle.copy(fontSize = 18.sp, lineHeight = 24.sp) else AppStyles.textCardTitle.copy(fontSize = 20.sp, lineHeight = 26.sp),
                    minLines = if (inGrid) 2 else 1,
                    maxLines = if (inGrid) 2 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasDate) {
                        Icon(
                            Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    infoText()
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 공식 시리즈 카드와 같은 모양의 카드. 가로 화면은 사진을 왼쪽 절반에. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesListCard(
    card: SeriesCard,
    isLandscape: Boolean,
    onClick: () -> Unit,
    /** 이름 아래 글. null 이면 날짜와 보유 수 */
    info: String? = null,
    /** 한 줄에 여러 장 놓을 때: 사진은 폭에 맞춘 비율로, 글 자리는 고정해 카드 높이를 맞춘다 */
    inGrid: Boolean = false
) {
    @Suppress("NAME_SHADOWING")
    val info = info ?: buildString {
        if (card.latest.isNotEmpty()) append(card.latest).append(" · ")
        append(tr(R.string.series_owned_n, card.gotten, card.total))
    }
    val image: @Composable (Modifier, ContentScale) -> Unit = { m, scale ->
        Box(modifier = m.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            val mdl = seriesImageModel(card.cover)
            if (mdl != null) {
                Image(painter = rememberAsyncImagePainter(mdl), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = scale)
            } else {
                Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val body: @Composable (Boolean) -> Unit = { horizontalChips ->
        SeriesCardHeader(seriesCardLabel(card.name), info, hasDate = card.latest.isNotEmpty(), wide = horizontalChips, inGrid = inGrid)
        Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(AppStyles.paddingSmall))
        if (card.charas.isEmpty()) {
            Box(contentAlignment = Alignment.CenterStart) {
                // 그리드에서는 캐릭터가 있는 카드와 높이가 같게 보이지 않는 칸으로 자리를 잡는다
                if (inGrid) Box(modifier = Modifier.alpha(0f)) { SeriesCharaChip(SeriesCharaInfo("", "", false, 0, 0, 0), horizontal = false) }
                Text(tr(R.string.series_no_charas), style = AppStyles.textCardSmall, modifier = Modifier.padding(start = SERIES_CARD_INDENT))
            }
        } else if (horizontalChips) {
            val row = androidx.compose.foundation.lazy.rememberLazyListState()
            LazyRow(state = row, modifier = Modifier.fillMaxWidth().horizontalEdgeFade(row), contentPadding = PaddingValues(start = SERIES_CARD_INDENT), horizontalArrangement = Arrangement.spacedBy(AppStyles.paddingMedium)) {
                items((card.charas.size + 1) / 2) { i ->
                    Column(verticalArrangement = Arrangement.spacedBy(AppStyles.paddingSmall)) {
                        card.charas.getOrNull(i * 2)?.let { SeriesCharaChip(it, horizontal = true) }
                        card.charas.getOrNull(i * 2 + 1)?.let { SeriesCharaChip(it, horizontal = true) }
                    }
                }
            }
        } else {
            val row = androidx.compose.foundation.lazy.rememberLazyListState()
            LazyRow(state = row, modifier = Modifier.fillMaxWidth().horizontalEdgeFade(row), contentPadding = PaddingValues(start = SERIES_CARD_INDENT), horizontalArrangement = Arrangement.spacedBy(AppStyles.paddingMedium)) {
                items(card.charas, key = { it.name }) { SeriesCharaChip(it, horizontal = false) }
            }
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        // 공식 시리즈 카드와 같은 둥근 카드: 옅은 반투명 면 + 가는 테두리
        shape = RoundedCornerShape(CardRadius.item),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        if (isLandscape) {
            Row(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                image(Modifier.fillMaxWidth(0.5f).fillMaxHeight(), ContentScale.Fit)
                Column(modifier = Modifier.weight(1f).padding(AppStyles.paddingMedium)) { body(true) }
            }
        } else {
            Column {
                image(Modifier.fillMaxWidth().then(if (inGrid) Modifier.aspectRatio(1.8f) else Modifier.height(200.dp)), ContentScale.Crop)
                Column(modifier = Modifier.padding(AppStyles.paddingMedium)) { body(false) }
            }
        }
    }
}

/** 시리즈 카드 안의 캐릭터 한 칸: 동그란 사진 + 이름 + (보유/전체). 공식 시리즈 카드와 같은 모양. */
@Composable
private fun SeriesCharaChip(chara: SeriesCharaInfo, horizontal: Boolean) {
    val favorite = chara.favorite
    val avatar: @Composable () -> Unit = {
        Box {
            Image(
                painter = rememberAsyncImagePainter(model = seriesImageModel(chara.avatar)),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .then(if (favorite) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                contentScale = ContentScale.Crop
            )
            if (favorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = tr(R.string.common_favorite_chara), tint = AppStyles.colorFavorite, modifier = Modifier.size(11.dp))
                }
            }
        }
    }
    val texts: @Composable (Alignment.Horizontal) -> Unit = { align ->
        Column(horizontalAlignment = align) {
            if (!horizontal) CharaCellName(DataTr.chara(chara.name), strong = favorite, accent = favorite)
            else Text(
                text = DataTr.chara(chara.name),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = AppStyles.textCardSubtitle,
                fontWeight = if (favorite) FontWeight.Bold else FontWeight.Normal,
                color = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text("${chara.gotten}/${chara.total}", style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (horizontal) {
        Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            avatar(); Spacer(modifier = Modifier.width(8.dp)); texts(Alignment.Start)
        }
    } else {
        Column(modifier = Modifier.width(CHARA_CELL_WIDTH).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            avatar(); Spacer(modifier = Modifier.height(4.dp)); texts(Alignment.CenterHorizontally)
        }
    }
}
