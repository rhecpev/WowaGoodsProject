package com.example.wowagoodsproject.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 홈·공식 탭의 바탕: 위쪽만 강조색을 옅게 깐 세로 그라데이션.
 * 머리 줄([PageHeader])과 본문을 같은 바탕으로 이어 구분선 없이 한 덩어리로 보이게 한다.
 */
@Composable
fun Modifier.pageBackground(): Modifier {
    val bg = MaterialTheme.colorScheme.pageBase
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f).compositeOver(bg)
    return background(Brush.verticalGradient(0f to tint, 0.5f to bg, 1f to bg))
}

/** 상단 머리 줄과 하단 메뉴가 함께 쓰는 좌우 바깥 여백 */
val BAR_SIDE_MARGIN = 16.dp

/** 페이지·하단 메뉴 바탕의 명도 배율(색상·채도는 유지) */
private const val PAGE_BASE_VALUE = 0.97f

/** 페이지 바탕과 하단 메뉴가 함께 쓰는 바탕색: 테마 배경의 명도만 낮춘 색 */
val ColorScheme.pageBase: Color get() = background.dimmed(PAGE_BASE_VALUE)

/** 색상(H)·채도(S)는 그대로 두고 명도(V)만 [factor] 배로 낮춘다 */
private fun Color.dimmed(factor: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    return Color.hsv(hsv[0], hsv[1], (hsv[2] * factor).coerceIn(0f, 1f), alpha)
}

/** 아래 구분선 없는 큰 제목 머리 줄. 바탕을 칠하지 않아 [pageBackground] 와 이어진다. 오른쪽 단추는 강조색. */
@Composable
fun PageHeader(
    title: String,
    leadingIcon: ImageVector? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = (BAR_SIDE_MARGIN + 20.dp) / 2, end = BAR_SIDE_MARGIN + 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        PageTitle(title, Modifier.weight(1f))
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

/** 홈·공식·마이페이지 공통 카드 바탕: 옅은 반투명 면 + 가는 테두리 + 둥근 모서리 */
@Composable
fun Modifier.softCard(radius: androidx.compose.ui.unit.Dp = CardRadius.group, selected: Boolean = false): Modifier {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(radius)
    val colors = MaterialTheme.colorScheme
    return this
        .clip(shape)
        .background(if (selected) colors.secondaryContainer else colors.surface.copy(alpha = 0.82f))
        .border(if (selected) androidx.compose.foundation.BorderStroke(1.dp, colors.primary) else cardBorder(), shape)
}

/** 홈·공식·마이페이지 카드 모서리: 묶음 카드는 20dp, 목록 한 칸 카드는 16dp */
object CardRadius {
    val group = 20.dp
    val item = 16.dp
}

/** [softCard] 를 바탕으로 한 세로 카드 */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    radius: androidx.compose.ui.unit.Dp = CardRadius.group,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    androidx.compose.foundation.layout.Column(modifier = modifier.fillMaxWidth().softCard(radius), content = content)
}

/** 카드 안 줄 사이 얇은 실선(마이페이지 설정 묶음과 같다). [inset] 은 왼쪽 들여쓰기 */
@Composable
fun CardDivider(inset: androidx.compose.ui.unit.Dp = 0.dp) {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(start = inset),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

/**
 * 게으른 목록에서 여러 항목을 한 장의 [softCard] 처럼 잇는다.
 * [top] 이면 위 모서리를, [bottom] 이면 아래 모서리를 둥글게 닫고, 그 사이는 좌우 테두리만 이어 그린다.
 */
@Composable
fun Modifier.softCardPart(top: Boolean, bottom: Boolean, radius: androidx.compose.ui.unit.Dp = CardRadius.item): Modifier {
    val fill = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
    val line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = if (top) radius else 0.dp, topEnd = if (top) radius else 0.dp,
        bottomStart = if (bottom) radius else 0.dp, bottomEnd = if (bottom) radius else 0.dp
    )
    return this
        .drawBehind {
            val r = radius.toPx()
            val sw = 1.dp.toPx()
            // 닫지 않는 쪽은 둥근 모서리와 가로 테두리를 영역 밖으로 밀어 잘라 낸다
            val extTop = if (top) 0f else r + sw
            val extBottom = if (bottom) 0f else r + sw
            val h = size.height + extTop + extBottom
            clipRect {
                drawRoundRect(
                    color = fill,
                    topLeft = androidx.compose.ui.geometry.Offset(0f, -extTop),
                    size = androidx.compose.ui.geometry.Size(size.width, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r)
                )
                drawRoundRect(
                    color = line,
                    topLeft = androidx.compose.ui.geometry.Offset(sw / 2, -extTop + sw / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - sw, h - sw),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r - sw / 2),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(sw)
                )
            }
        }
        .clip(shape)
}

@Composable
fun SectionMarker(color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary) {
    Spacer(
        Modifier.size(width = 4.dp, height = 18.dp)
            .background(color, androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
    )
}

/**
 * 묶음 머리말: 강조색 세로 막대 + 굵은 제목(+ 개수) ...... 오른쪽 동작.
 * 홈 묶음 머리말과 같은 모양으로 다른 화면의 구역 제목에도 쓴다.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    /** 개수 바로 옆에 붙는 것(캐릭터 탭 선호 순서 바꾸기 버튼 등) */
    afterCount: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionMarker()
        Spacer(modifier = Modifier.width(8.dp))
        // 제목 + 개수가 남은 폭을 다 차지해 오른쪽 동작은 늘 끝에 붙는다
        // (전에는 제목과 빈칸이 남은 폭을 반씩 나눠 가져 화살표가 가운데쯤 떠 있었다)
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (count != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
            afterCount()
        }
        trailing()
    }
}

/** 카드·묶음 머리말 오른쪽의 '글 >' 링크(강조색) */
@Composable
fun SeeAllLink(text: String?, onClick: () -> Unit, contentDescription: String = text.orEmpty()) {
    Row(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 글자가 없으면 화살표만(홈)
        if (text != null) Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
        Icon(
            androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (text != null) 18.dp else 22.dp)
        )
    }
}

/** 화면과 팝업의 공통 모서리 */
val ButtonShape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
val ItemShape = androidx.compose.foundation.shape.RoundedCornerShape(CardRadius.item)
val DialogShape = androidx.compose.foundation.shape.RoundedCornerShape(CardRadius.group)
val SheetShape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = CardRadius.group, topEnd = CardRadius.group)
/** 화면 오른쪽에 뜨는 창: 바깥쪽(오른쪽) 모서리만 둥글게. 다른 화면과 맞닿는 안쪽은 직각 */
val RightPanelShape = androidx.compose.foundation.shape.RoundedCornerShape(topEnd = CardRadius.group, bottomEnd = CardRadius.group)

/** 화면 왼쪽에 뜨는 창(세트 구성품 목록·태블릿 홈의 위시 상세): 바깥쪽(왼쪽) 모서리만 둥글게 */
val LeftPanelShape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = CardRadius.group, bottomStart = CardRadius.group)

@Composable
fun cardBorder() = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier, style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1, overflow = TextOverflow.Ellipsis
    )
}
