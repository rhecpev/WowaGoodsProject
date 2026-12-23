package com.example.wowagoodsproject.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.tr

/** 카드 사이 간격: 칸이 많을수록 좁게 */
fun seriesGridGap(columns: Int): Dp = when {
    columns <= 2 -> 12.dp
    columns <= 4 -> 8.dp
    else -> 4.dp
}

/** 카드 모서리: 칸이 많을수록 작게 */
private fun seriesGridRadius(columns: Int): Dp = when {
    columns <= 2 -> CardRadius.item
    columns <= 4 -> 12.dp
    else -> 6.dp
}

/**
 * 한 줄에 여러 개 놓는 작은 시리즈 카드: 사진 + (폭이 되면) 이름 · 날짜.
 * 칸이 좁아지면 날짜, 이름 순으로 빼고 사진만 남긴다.
 */
@Composable
fun SeriesCompactCard(
    title: String,
    info: String,
    image: Any?,
    columns: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val showTitle = maxWidth >= 72.dp
        val showInfo = maxWidth >= 120.dp
        val showIcon = maxWidth >= 48.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .softCard(seriesGridRadius(columns))
                .clickable(onClick = onClick)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (image == null) {
                    if (showIcon) Icon(
                        Icons.Outlined.CollectionsBookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (showTitle) 24.dp else 14.dp)
                    )
                } else Image(
                    painter = rememberAsyncImagePainter(model = image),
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            if (showTitle) {
                Column(modifier = Modifier.padding(start = if (showInfo) 8.dp + SERIES_CARD_INDENT else 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)) {
                    Text(
                        text = title,
                        style = if (showInfo) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        // 제목 길이와 상관없이 늘 두 줄 자리를 잡아 같은 줄 카드 높이를 맞춘다
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    // 날짜가 없어도 한 줄 자리는 남긴다(높이 맞춤)
                    if (showInfo) Text(
                        text = info.ifBlank { " " },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** 세로형 카드를 그릴 수 있는 가장 좁은 칸. 이보다 좁으면 사진 위주의 작은 카드로 바꾼다 */
private val FULL_CARD_MIN_WIDTH = 200.dp

/**
 * 한 줄에 여러 개 놓는 시리즈 카드 한 칸(공식·비공식 공통).
 * 태블릿은 칸이 넉넉하면 세로 화면과 같은 카드(위 사진, 아래 이름·날짜·등장 캐릭터), 휴대폰이나 좁은 칸은 [SeriesCompactCard].
 * @param info 세로형 카드의 이름 아래 글. null 이면 날짜와 보유 수
 */
@Composable
fun SeriesGridCard(card: SeriesCard, columns: Int, onClick: () -> Unit, info: String? = null, compactInfo: String = info ?: card.latest) {
    val tablet = com.example.wowagoodsproject.navigation.useFloatingNav()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (tablet && maxWidth >= FULL_CARD_MIN_WIDTH) SeriesListCard(card, isLandscape = false, onClick = onClick, info = info, inGrid = true)
        else SeriesCompactCard(title = seriesCardLabel(card.name), info = compactInfo, image = seriesImageModel(card.cover), columns = columns, onClick = onClick)
    }
}

/** [items] 를 [columns] 개씩 한 줄로 놓는다(마지막 줄 빈칸은 비워 둔다). */
@Composable
fun <T> SeriesGridRow(items: List<T>, columns: Int, card: @Composable (T) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(seriesGridGap(columns))) {
        items.forEach { Box(modifier = Modifier.weight(1f)) { card(it) } }
        repeat(columns - items.size) { Spacer(modifier = Modifier.weight(1f)) }
    }
}

/**
 * 공식 탭에서 시리즈 개수를 바꾸는 동안 하단 메뉴 자리에 두는 줄: 개수 · 막대(1~10) · 취소 · 저장.
 * 막대를 움직이면 위 목록이 바로 그 개수로 바뀌어 보이고, 저장해야 남는다.
 */
@Composable
fun SeriesColumnsBar(onDone: () -> Unit) {
    val context = LocalContext.current
    val value by SeriesColumns.draft.collectAsState()
    // 바꾸는 중 표시는 공식 화면이 치워질 때 끈다(먼저 끄면 옮겨 가기 전에 화면이 들썩인다)
    val finish = onDone
    androidx.activity.compose.BackHandler(onBack = finish)
    // 하단 메뉴와 같은 옅은 바탕 + 위 얇은 선(순서 바꾸기 줄과 같은 모양)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            tr(R.string.series_columns_n, value),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { SeriesColumns.draft.value = it.toInt().coerceIn(SeriesColumns.MIN, SeriesColumns.MAX) },
            valueRange = SeriesColumns.MIN.toFloat()..SeriesColumns.MAX.toFloat(),
            steps = SeriesColumns.MAX - SeriesColumns.MIN - 1
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = finish, colors = colors) { ButtonLabel(tr(R.string.common_cancel)) }
            Spacer(modifier = Modifier.width(4.dp))
            TextButton(onClick = { SeriesColumns.set(context, value); finish() }, colors = colors) {
                ButtonLabel(tr(R.string.common_save), fontWeight = FontWeight.Bold)
            }
        }
        }
    }
}

