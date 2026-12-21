package com.example.wowagoodsproject.screen.character

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.SearchField
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.ui.theme.AppStyles
import kotlin.math.roundToInt

private val ROW_HEIGHT = 52.dp
private val GHOST_WIDTH = 160.dp

/**
 * 선호 캐릭터 설정: 왼쪽은 다른 캐릭터, 오른쪽은 선호 캐릭터(순서대로).
 * 검색하면 맞는 캐릭터의 칸을 진하게 하고 이름의 맞는 글자를 강조한다. 왼쪽은 맞는 캐릭터를 위로 올리고, 오른쪽은 순서를 그대로 둔다.
 * 손잡이를 좌우로 끌면 선호가 바뀌고, 선호 안에서 위아래로 끌면 순서가 바뀐다. 놓으면 바로 저장한다.
 */
@Composable
fun FavoriteCharaScreen(viewModel: CharacterViewModel, onBack: (() -> Unit)?) {
    val charaList by viewModel.charaList.collectAsState()
    val byName = remember(charaList) { charaList.associateBy { it.charaNm } }
    val savedFavorites = remember(charaList) { charaList.favoritesInOrder().map { it.charaNm } }
    val currentSaved by rememberUpdatedState(savedFavorites)

    var query by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(savedFavorites) }
    var dragName by remember { mutableStateOf<String?>(null) }
    var pointer by remember { mutableStateOf<Offset?>(null) }
    // 끄는 동안에는 저장된 값으로 덮지 않는다
    LaunchedEffect(savedFavorites) { if (dragName == null) favorites = savedFavorites }

    val matched = remember(charaList, query) {
        if (query.isBlank()) emptySet()
        else charaList.map { it.charaNm }.filter { DataTr.matches(it, DataTr.chara(it), query) }.toSet()
    }
    val shownFavorites = favorites.filter { it in byName }
    val shownOthers = charaList.map { it.charaNm }.filter { it !in favorites }
        .sortedWith(compareBy<String> { it !in matched }.thenBy { it })

    val leftScroll = rememberScrollState()
    val rightScroll = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val rowPx = with(LocalDensity.current) { ROW_HEIGHT.toPx() }
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var listTop by remember { mutableFloatStateOf(0f) }
    var listHeight by remember { mutableIntStateOf(0) }

    // 검색하면 맞는 캐릭터가 바로 보이게 한다: 왼쪽은 맨 위로, 오른쪽은 처음 맞는 줄로(순서는 그대로)
    LaunchedEffect(matched) {
        if (matched.isEmpty()) return@LaunchedEffect
        leftScroll.scrollTo(0)
        val at = shownFavorites.indexOfFirst { it in matched }
        if (at >= 0) rightScroll.animateScrollTo((at * rowPx).roundToInt())
    }

    // 손가락 위치에 맞춰 끄는 캐릭터를 선호 목록의 그 자리에 넣거나 뺀다
    val place by rememberUpdatedState {
        val name = dragName
        val p = pointer
        if (name != null && p != null) {
            val rest = favorites.filter { it != name }
            favorites = if (p.x <= rootSize.width / 2f) rest else {
                val shownRest = rest.filter { it in byName }
                val at = ((p.y - (listTop - rootPos.y) + rightScroll.value) / rowPx).toInt().coerceAtLeast(0)
                val index = when {
                    at < shownRest.size -> rest.indexOf(shownRest[at])
                    shownRest.isEmpty() -> rest.size
                    else -> rest.indexOf(shownRest.last()) + 1
                }
                rest.take(index) + name + rest.drop(index)
            }
        }
    }

    // 선호 목록 위아래 끝에 대고 있으면 목록을 밀어 준다
    LaunchedEffect(dragName) {
        if (dragName == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val p = pointer ?: continue
            if (p.x <= rootSize.width / 2f) continue
            val y = p.y - (listTop - rootPos.y)
            val step = when {
                y < rowPx * 0.6f -> -rowPx / 8
                y > listHeight - rowPx * 0.6f -> rowPx / 8
                else -> 0f
            }
            if (step != 0f && rightScroll.scrollBy(step) != 0f) place()
        }
    }

    fun move(name: String, toFavorite: Boolean) {
        val rest = favorites.filter { it != name }
        favorites = if (toFavorite) rest + name else rest
        viewModel.setFavorites(favorites)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(title = tr(R.string.fav_chara_setting), onBack = onBack)
        SearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = tr(R.string.filter_chara_search),
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        // 결과가 없다는 말은 안내 문구 자리에 겹쳐 보인다(줄 수가 달라 목록이 밀리지 않게 안내 문구는 자리만 남긴다)
        val noResult = query.isNotBlank() && matched.isEmpty()
        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                text = tr(R.string.fav_chara_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (noResult) Modifier.alpha(0f).clearAndSetSemantics { } else Modifier
            )
            if (noResult) Text(
                text = tr(R.string.search_no_results_query, query.trim()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { rootPos = it.positionInRoot(); rootSize = it.size }
                // 끄는 줄은 다른 구역으로 옮겨지며 다시 만들어지므로, 끌기는 두 구역을 감싼 여기서 받는다.
                // 손잡이가 먼저 눌림을 받아 dragName 을 정한다.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (dragName == null) return@awaitEachGesture
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        var dropped = false
                        try {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) { dropped = true; break }
                                change.consume()
                                pointer = change.position
                                place()
                            }
                        } finally {
                            dragName = null
                            pointer = null
                            if (!dropped) favorites = currentSaved
                            else if (favorites != currentSaved) viewModel.setFavorites(favorites)
                        }
                    }
                }
        ) {
            val grab: (String) -> Unit = { if (dragName == null) dragName = it }
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CharaPane(
                    title = tr(R.string.chara_other),
                    count = charaList.count { it.charaNm !in favorites },
                    names = shownOthers,
                    byName = byName,
                    matched = matched,
                    query = query,
                    ranks = null,
                    dragName = dragName,
                    target = dragName != null && dragName !in favorites,
                    empty = tr(R.string.chara_empty),
                    scroll = leftScroll,
                    onGrab = grab,
                    onMove = { move(it, true) },
                    modifier = Modifier.weight(1f)
                )
                CharaPane(
                    title = tr(R.string.chara_fav_yes),
                    count = favorites.count { it in byName },
                    names = shownFavorites,
                    byName = byName,
                    matched = matched,
                    query = query,
                    ranks = favorites,
                    dragName = dragName,
                    target = dragName != null && dragName in favorites,
                    empty = tr(R.string.fav_chara_empty),
                    scroll = rightScroll,
                    onGrab = grab,
                    onMove = { move(it, false) },
                    modifier = Modifier.weight(1f),
                    listModifier = Modifier
                        .onGloballyPositioned { listTop = it.positionInRoot().y }
                        .onSizeChanged { listHeight = it.height }
                )
            }
            // 손가락을 따라다니는 줄
            val held = dragName?.let { byName[it] }
            if (held != null && pointer != null) {
                Row(
                    modifier = Modifier
                        .offset {
                            val p = pointer ?: Offset.Zero
                            val maxX = (rootSize.width - GHOST_WIDTH.toPx()).coerceAtLeast(0f)
                            IntOffset(
                                (p.x - GHOST_WIDTH.toPx() * 0.8f).coerceIn(0f, maxX).roundToInt(),
                                (p.y - rowPx / 2).roundToInt()
                            )
                        }
                        .width(GHOST_WIDTH)
                        .height(ROW_HEIGHT)
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) { CharaFace(held, rank = null, bold = true) }
            }
        }
    }
}

/** 구역 하나: 제목 + 인원, 캐릭터 줄 목록. [ranks] 가 있으면 그 순서로 순위 번호를 단다. */
@Composable
private fun CharaPane(
    title: String,
    count: Int,
    names: List<String>,
    byName: Map<String, CharaEntity>,
    /** 검색에 맞는 캐릭터(칸을 진하게 칠한다) */
    matched: Set<String>,
    query: String,
    ranks: List<String>?,
    dragName: String?,
    target: Boolean,
    empty: String,
    scroll: ScrollState,
    onGrab: (String) -> Unit,
    onMove: (String) -> Unit,
    modifier: Modifier = Modifier,
    listModifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val colors = MaterialTheme.colorScheme
    val moveLabel = tr(if (ranks == null) R.string.chara_fav else R.string.chara_unfav)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .then(if (target) Modifier.border(2.dp, colors.primary, shape) else Modifier)
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (ranks != null) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "$count", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        HorizontalDivider(color = colors.outlineVariant)
        Box(modifier = listModifier.fillMaxWidth().weight(1f)) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll)) {
                names.forEach { name ->
                    val chara = byName[name] ?: return@forEach
                    key(name) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ROW_HEIGHT)
                                .alpha(if (dragName == name) 0.4f else 1f)
                                .then(if (name in matched) Modifier.background(colors.primary.copy(alpha = 0.18f)) else Modifier)
                                .semantics(mergeDescendants = true) {
                                    customActions = listOf(CustomAccessibilityAction(moveLabel) { onMove(name); true })
                                }
                                .padding(start = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CharaFace(chara, rank = ranks?.let { it.indexOf(name) + 1 }, modifier = Modifier.weight(1f), query = query)
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .fillMaxHeight()
                                    .pointerInput(name) {
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = false)
                                            onGrab(name)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = tr(R.string.fav_chara_drag, DataTr.chara(name)),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (names.isEmpty()) Text(
                text = empty,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 32.dp)
            )
        }
    }
}

/** 사진(왼쪽) + 이름(오른쪽). [rank] 가 있으면 사진에 순위 번호 */
@Composable
private fun CharaFace(chara: CharaEntity, rank: Int?, modifier: Modifier = Modifier, bold: Boolean = false, query: String = "") {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box {
            Image(
                painter = rememberAsyncImagePainter(model = chara.charaUrl.ifEmpty { null }),
                contentDescription = null,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            if (rank != null) Text(
                text = "$rank",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-5).dp, y = (-5).dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .widthIn(min = 18.dp)
                    .padding(horizontal = 3.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = highlighted(DataTr.chara(chara.charaNm), query),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** [text] 에서 검색어와 맞는 글자의 색만 바꾼다(대소문자·히라가나/가타카나는 가리지 않는다). 읽는 법으로 찾았으면 그 한자의 색을 바꾼다. */
@Composable
private fun highlighted(text: String, query: String): AnnotatedString = remember(text, query) {
    val mark = SpanStyle(color = AppStyles.colorFavorite)
    val q = DataTr.kanaFold(query.trim().lowercase())
    val t = DataTr.kanaFold(text.lowercase())
    buildAnnotatedString {
        append(text)
        // 소문자로 바꾸며 글자 수가 달라지는 글은 자리가 어긋나므로 칠하지 않는다
        if (q.isEmpty() || t.length != text.length) return@buildAnnotatedString
        var at = t.indexOf(q)
        if (at < 0) DataTr.readingRange(text, q)?.let { addStyle(mark, it.first, it.last + 1) }
        while (at >= 0) {
            addStyle(mark, at, at + q.length)
            at = t.indexOf(q, at + q.length)
        }
    }
}
