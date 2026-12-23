package com.example.wowagoodsproject.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr

/** 캐릭터 고르기 단추([picker]) 바로 아래에 캐릭터 그리드를 띄운다. '전체'를 고르면 null 을 넘긴다. */
@Composable
fun CharaFilterDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    charas: List<CharaEntity>,
    selected: String?,
    onSelect: (String?) -> Unit,
    picker: @Composable () -> Unit
) {
    FilterDropdown(expanded, onDismiss, selected, onSelect, tr(R.string.filter_chara_search), picker) { search, pick, modifier ->
        val shown = charas.map { it to charaLabel(it.charaNm) }.filter { (c, name) -> DataTr.matches(c.charaNm, name, search) }
        CharaChoiceGrid(charas = shown.map { it.first }, selectedName = selected, onSelect = { pick(it.charaNm) }, modifier = modifier)
    }
}

/** 카테고리 고르기 단추([picker]) 바로 아래에 카테고리 그리드를 띄운다. */
@Composable
fun CategoryFilterDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    categories: List<String>,
    scopeGoods: () -> List<GoodsItem>,
    label: (String) -> String,
    selected: String?,
    onSelect: (String?) -> Unit,
    picker: @Composable () -> Unit
) {
    FilterDropdown(expanded, onDismiss, selected, onSelect, tr(R.string.filter_category_search), picker) { search, pick, modifier ->
        val scope = remember { scopeGoods() }
        CategoryChoiceGrid(
            categories = categories.filter { DataTr.matches(it, label(it), search) },
            scopeGoods = scope,
            label = label,
            selected = selected,
            onSelect = { pick(it) },
            modifier = modifier
        )
    }
}

/** 시리즈 고르기 단추([picker]) 바로 아래에 시리즈 그리드를 띄운다. 공식 굿즈의 시리즈만 번역한다. */
@Composable
fun SeriesFilterDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    series: List<String>,
    scopeGoods: () -> List<GoodsItem>,
    useSeriesDb: Boolean,
    selected: String?,
    onSelect: (String?) -> Unit,
    picker: @Composable () -> Unit
) {
    FilterDropdown(expanded, onDismiss, selected, onSelect, tr(R.string.filter_series_search), picker) { search, pick, modifier ->
        val scope = remember { scopeGoods() }
        val official = remember(scope) { scope.filterIsInstance<com.example.wowagoodsproject.db.official.GoodsEntity>().mapTo(HashSet()) { it.series.trim() } }
        val label: (String) -> String = { DataTr.series(it, it in official) }
        SeriesChoiceGrid(
            seriesNames = series.filter { DataTr.matches(it, label(it), search) },
            scopeGoods = scope,
            useSeriesDb = useSeriesDb,
            label = label,
            selected = selected,
            onSelect = { pick(it) },
            modifier = modifier
        )
    }
}

/**
 * [picker] 아래에 떠서 그 밑의 것들을 덮는 고르기 창. 폭은 화면의 절반, 높이는 화면 아래(키보드 위)까지이고 그 안에서 스크롤한다.
 * @param grid (검색어, 고르기, 크기) 를 받아 고를 것들을 그린다
 */
@Composable
private fun FilterDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    selected: String?,
    onSelect: (String?) -> Unit,
    searchHint: String,
    picker: @Composable () -> Unit,
    grid: @Composable (search: String, pick: (String) -> Unit, modifier: Modifier) -> Unit
) {
    val density = LocalDensity.current
    var anchorBottom by remember { mutableIntStateOf(0) }
    Box(modifier = Modifier.onGloballyPositioned {
        anchorBottom = it.positionInWindow().y.toInt() + it.size.height
    }) {
        picker()
        if (expanded) {
            val gap = with(density) { 4.dp.roundToPx() }
            val position = remember(gap) { BelowAnchor(gap) }
            val rootView = LocalView.current.rootView
            val bottomInset = WindowInsets.safeDrawing.getBottom(density)
            val maxHeight = with(density) { (rootView.height - bottomInset - anchorBottom - gap).toDp() } - 12.dp
            val width = with(density) { (rootView.width / 2).toDp() }
            Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
                Surface(
                    modifier = Modifier.width(width).heightIn(max = maxHeight.coerceAtLeast(MIN_HEIGHT)),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = cardBorder(),
                    shadowElevation = 8.dp
                ) {
                    var search by remember { mutableStateOf("") }
                    Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SearchField(
                                query = search,
                                onQueryChange = { search = it },
                                placeholder = searchHint,
                                modifier = Modifier.weight(1f),
                                placeholderMaxLines = 1
                            )
                            // 고른 것을 풀고 전체를 본다
                            TextButton(onClick = { onSelect(null); onDismiss() }, enabled = selected != null) {
                                ButtonLabel(tr(R.string.common_all), fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        grid(search, { onSelect(it); onDismiss() }, Modifier.weight(1f, fill = false).padding(bottom = 8.dp))
                    }
                }
            }
        }
    }
}

private val MIN_HEIGHT = 160.dp

private class BelowAnchor(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset(
            anchorBounds.left.coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0),
            anchorBounds.bottom + gap
        )
}
