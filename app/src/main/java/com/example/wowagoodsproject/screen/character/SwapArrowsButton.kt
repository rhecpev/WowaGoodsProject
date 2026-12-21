package com.example.wowagoodsproject.screen.character

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** ⇄ 모양 버튼(위는 왼쪽, 아래는 오른쪽 화살표). 다른 아이콘처럼 강조색 한 가지로 채운다(테두리 = 안쪽). */
@Composable
internal fun SwapArrowsButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    fill: Color = MaterialTheme.colorScheme.primary,
    stroke: Color = fill
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        SwapArrowsIcon(size = size, fill = fill, stroke = stroke)
    }
}

/** 선호 캐릭터 설정의 ⇄ 그림(누르는 동작 없음). 마이페이지 설정 줄에서도 같은 그림을 쓴다. */
@Composable
internal fun SwapArrowsIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    fill: Color = MaterialTheme.colorScheme.primary,
    stroke: Color = fill
) {
    Canvas(modifier = modifier.size(size)) {
        val u = this.size.width / 24f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        // 화살표 하나 = 몸통 + 머리(꺾인 선). 굵은 선(테두리 색) 위에 가는 선(채움 색)을 겹쳐 속이 빈 화살표로 그린다.
        val arrows = listOf(
            Path().apply {
                moveTo(p(20f, 7f).x, p(20f, 7f).y); lineTo(p(4f, 7f).x, p(4f, 7f).y)
                moveTo(p(8.5f, 2.5f).x, p(8.5f, 2.5f).y); lineTo(p(4f, 7f).x, p(4f, 7f).y); lineTo(p(8.5f, 11.5f).x, p(8.5f, 11.5f).y)
            },
            Path().apply {
                moveTo(p(4f, 17f).x, p(4f, 17f).y); lineTo(p(20f, 17f).x, p(20f, 17f).y)
                moveTo(p(15.5f, 12.5f).x, p(15.5f, 12.5f).y); lineTo(p(20f, 17f).x, p(20f, 17f).y); lineTo(p(15.5f, 21.5f).x, p(15.5f, 21.5f).y)
            }
        )
        val outer = Stroke(width = (if (fill == stroke) 2.4f else 3.6f) * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inner = Stroke(width = 1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        arrows.forEach { drawPath(it, stroke, style = outer) }
        arrows.forEach { drawPath(it, fill, style = inner) }
    }
}
