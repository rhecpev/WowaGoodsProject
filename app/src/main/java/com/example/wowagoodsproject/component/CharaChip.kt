package com.example.wowagoodsproject.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.ui.theme.AppStyles

/**
 * 캐릭터 한 칸: 동그란 사진 + 이름 (+ 보유/전체). 시리즈 카드와 굿즈 상세에서 쓴다.
 * 선호 캐릭터는 칸 전체를 칠하지 않고 사진에 강조색 테두리와 하트 배지를 달고 이름을 강조색으로 쓴다.
 * [horizontal] 이 true 면 사진 오른쪽에 글자를, false 면 사진 아래에 글자를 둔다.
 * [selected] 면 진한 바탕 위에서도 읽히게 이름을 본문색 굵은 글씨로 쓴다.
 */
@Composable
fun CharaChip(name: String, image: String, favorite: Boolean, count: Pair<Int, Int>?, horizontal: Boolean, avatarSize: androidx.compose.ui.unit.Dp = 48.dp, selected: Boolean = false, avatarModifier: Modifier = Modifier) {
    val avatar: @Composable () -> Unit = {
        CharaAvatar(image, favorite, avatarSize, avatarModifier)
    }
    val texts: @Composable (Alignment.Horizontal) -> Unit = { align ->
        Column(horizontalAlignment = align) {
            // 시리즈 카드의 세로 칸은 폭이 정해져 있어 긴 이름만 글자를 줄인다
            if (count != null && !horizontal) CharaCellName(charaLabel(name), strong = favorite || selected, accent = favorite && !selected)
            else Text(
                text = charaLabel(name),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = AppStyles.textCardSubtitle,
                fontWeight = if (favorite || selected) FontWeight.Bold else FontWeight.Normal,
                color = if (favorite && !selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (count != null) Text(
                text = "${count.first}/${count.second}",
                style = AppStyles.textCardSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (horizontal) {
        Row(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            avatar()
            Spacer(modifier = Modifier.width(8.dp))
            texts(Alignment.Start)
        }
    } else {
        Column(
            modifier = Modifier
                .then(if (count != null) Modifier.width(CHARA_CELL_WIDTH) else Modifier.widthIn(min = 56.dp))
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            avatar()
            Spacer(modifier = Modifier.height(4.dp))
            texts(Alignment.CenterHorizontally)
        }
    }
}

/** 시리즈 카드 세로 칸의 폭. 이름 길이와 상관없이 같아서 사진 위치가 카드마다 어긋나지 않는다. */
internal val CHARA_CELL_WIDTH = 64.dp

/** [CHARA_CELL_WIDTH] 칸의 이름 한 줄. 넘치면 글자를 줄이고, 줄 높이는 그대로 둬 아래 숫자 줄을 옆 칸과 맞춘다. */
@Composable
internal fun CharaCellName(label: String, strong: Boolean, accent: Boolean) {
    val lineHeight = with(LocalDensity.current) { 20.sp.toDp() }
    Box(modifier = Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.Center) {
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(9.sp, AppStyles.textCardSubtitle.fontSize, 0.5.sp),
            style = AppStyles.textCardSubtitle,
            fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal,
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** 동그란 캐릭터 사진. 선호 캐릭터는 강조색 테두리와 하트 배지를 단다. */
@Composable
fun CharaAvatar(image: String, favorite: Boolean, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Image(
            painter = rememberAsyncImagePainter(model = image.ifEmpty { null }),
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(
                    if (favorite) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    else Modifier
                ),
            contentScale = ContentScale.Crop
        )
        if (favorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.375f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = tr(R.string.common_favorite_chara),
                    tint = AppStyles.colorFavorite,
                    modifier = Modifier.size(size * 0.23f)
                )
            }
        }
    }
}

/**
 * 굿즈 상세의 캐릭터 줄: 시리즈 카드처럼 사진 + 이름 칸을 옆으로 늘어놓는다(넘치면 옆으로 밀어 본다).
 * 순서는 굿즈 칸과 같다(선호 우선순위 → 이름순). 사진·선호는 명조 캐릭터, 배신 장르는 그 장르 캐릭터.
 * LazyRow 가 아닌 Row 로 그린다: 세트 구성품 줄처럼 높이를 내용에 맞추는(IntrinsicSize) 곳에서는 LazyRow 를 잴 수 없어 앱이 멈춘다.
 * @param horizontal true 면 사진 오른쪽에 이름, false 면 사진 아래에 이름
 */
@Composable
fun GoodsCharaChips(
    chara: String,
    modifier: Modifier = Modifier,
    avatarSize: androidx.compose.ui.unit.Dp = 48.dp,
    horizontal: Boolean = true,
    /** true 면 옆으로 밀지 않고 한 줄에 들어가는 만큼만 그리고, 남은 수를 끝에 '+N' 으로 보인다(구성품 목록처럼 좁은 줄) */
    fitWithCount: Boolean = false
) {
    val info = LocalCharaIcons.current ?: WuwaCharaIcons.map
    val translate = LocalTranslateChara.current
    val names = androidx.compose.runtime.remember(chara, info, translate) {
        sortCharasForCard(com.example.wowagoodsproject.db.betray.charaNames(chara), info) { if (translate) DataTr.chara(it) else it }
    }
    if (names.isEmpty()) return
    if (fitWithCount) {
        FittedCharaChips(names, info, modifier, avatarSize, horizontal)
        return
    }
    val scroll = androidx.compose.foundation.rememberScrollState()
    Row(
        modifier = modifier.fillMaxWidth().horizontalEdgeFade(scroll).horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(AppStyles.paddingMedium)
    ) {
        names.forEach { name ->
            val c = info[name]
            CharaChip(name, c?.image.orEmpty(), (c?.favoriteOrder ?: 0) > 0, count = null, horizontal = horizontal, avatarSize = avatarSize)
        }
    }
}

/**
 * 한 줄에 들어가는 만큼만 캐릭터 칸을 그리고, 못 그린 수를 끝에 '+N' 동그라미로 보인다.
 * SubcomposeLayout 은 높이를 내용에 맞추는(IntrinsicSize) 줄 안에서 잴 수 없으므로 보통 Layout 으로 그린다:
 * '+1'…'+n' 동그라미를 모두 만들어 두고 실제로 남은 수에 맞는 하나만 놓는다.
 */
@Composable
private fun FittedCharaChips(
    names: List<String>,
    info: Map<String, CharaIconInfo>,
    modifier: Modifier,
    avatarSize: androidx.compose.ui.unit.Dp,
    horizontal: Boolean
) {
    val n = names.size
    val gap = AppStyles.paddingMedium
    androidx.compose.ui.layout.Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            names.forEach { name ->
                val c = info[name]
                CharaChip(name, c?.image.orEmpty(), (c?.favoriteOrder ?: 0) > 0, count = null, horizontal = horizontal, avatarSize = avatarSize)
            }
            for (hidden in 1..n) {
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+$hidden",
                        style = AppStyles.textCardSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        },
        measurePolicy = object : androidx.compose.ui.layout.MeasurePolicy {
            // 구성품 줄이 높이를 내용에 맞추므로(IntrinsicSize) 높이는 가장 큰 칸 높이로 알려 준다
            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int
            ) = measurables.maxOfOrNull { it.maxIntrinsicHeight(androidx.compose.ui.unit.Constraints.Infinity) } ?: 0
            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int
            ) = minIntrinsicHeight(measurables, width)
            override fun androidx.compose.ui.layout.MeasureScope.measure(
                measurables: List<androidx.compose.ui.layout.Measurable>, constraints: androidx.compose.ui.unit.Constraints
            ): androidx.compose.ui.layout.MeasureResult {
        val loose = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity)
        val chips = measurables.take(n).map { it.measure(loose) }
        val badges = measurables.drop(n).map { it.measure(loose) }
        val gapPx = gap.roundToPx()
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        fun rowWidth(count: Int) = chips.take(count).sumOf { it.width } + gapPx * (count - 1).coerceAtLeast(0)
        // 다 들어가면 다 그린다. 아니면 '+남은 수' 동그라미 자리를 남기고 들어가는 만큼만.
        var shown = n
        if (rowWidth(n) > maxW) {
            shown = 0
            for (m in n - 1 downTo 1) {
                if (rowWidth(m) + gapPx + badges[n - m - 1].width <= maxW) { shown = m; break }
            }
        }
        val badge = if (shown < n) badges[n - shown - 1] else null
        val placed = chips.take(shown) + listOfNotNull(badge)
        val height = placed.maxOfOrNull { it.height } ?: 0
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placed.sumOf { it.width } + gapPx * (placed.size - 1).coerceAtLeast(0)
        return layout(width, height) {
            var x = 0
            placed.forEach { p ->
                p.placeRelative(x, (height - p.height) / 2)
                x += p.width + gapPx
            }
        }
            }
        }
    )
}
