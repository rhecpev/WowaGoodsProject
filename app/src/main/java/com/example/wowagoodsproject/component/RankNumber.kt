package com.example.wowagoodsproject.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** 1·2·3등 왕관 색: 금·은·동. 웹(src/components/RankNumber.tsx)과 같은 색이다. */
private val CROWN_COLORS = listOf(Color(0xFFF2B705), Color(0xFFA9B3BE), Color(0xFFC0753A))

/** 순위에 맞는 왕관 색. 4등부터는 null */
fun rankCrownColor(rank: Int): Color? = CROWN_COLORS.getOrNull(rank - 1)

/** 왕관 모양(24×24). 꼭짓점 세 개에 작은 구슬, 아래에 띠 */
private val CrownIcon: ImageVector by lazy {
    ImageVector.Builder("Crown", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            // 몸통: 가운데·양옆 세 봉우리
            moveTo(3f, 8f)
            lineTo(7.5f, 12.5f)
            lineTo(12f, 5f)
            lineTo(16.5f, 12.5f)
            lineTo(21f, 8f)
            lineTo(19.5f, 18f)
            lineTo(4.5f, 18f)
            close()
            // 아래 띠
            moveTo(4.5f, 19.5f)
            lineTo(19.5f, 19.5f)
            lineTo(19.5f, 21.5f)
            lineTo(4.5f, 21.5f)
            close()
        }
        // 봉우리 끝 구슬
        listOf(3f to 7f, 12f to 3.6f, 21f to 7f).forEach { (x, y) ->
            path(fill = SolidColor(Color.Black)) {
                moveTo(x - 1.6f, y)
                arcTo(1.6f, 1.6f, 0f, true, true, x + 1.6f, y)
                arcTo(1.6f, 1.6f, 0f, true, true, x - 1.6f, y)
                close()
            }
        }
    }.build()
}

/**
 * 선호 캐릭터 순위 숫자. 1·2·3등은 숫자 위에 금·은·동 왕관을 얹는다.
 * 왕관은 숫자 자리 밖(위)에 그려서 줄 높이와 숫자 위치는 순위와 상관없이 같다.
 */
@Composable
fun RankNumber(rank: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier.widthIn(min = 22.dp), contentAlignment = Alignment.Center) {
        Text(
            text = "$rank",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        rankCrownColor(rank)?.let { color ->
            Icon(
                imageVector = CrownIcon,
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .offset(y = (-15).dp)
                    .size(14.dp)
            )
        }
    }
}

/** 1·2·3등 금·은·동 왕관 하나(홈 선호 캐릭터 사진 오른쪽 위). 4등부터는 아무것도 그리지 않는다. */
@Composable
fun RankCrown(rank: Int, modifier: Modifier = Modifier) {
    val color = rankCrownColor(rank) ?: return
    Icon(imageVector = CrownIcon, contentDescription = null, tint = color, modifier = modifier)
}
