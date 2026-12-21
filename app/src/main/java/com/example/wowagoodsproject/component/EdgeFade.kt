package com.example.wowagoodsproject.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 옆으로 넘기는 줄의 끝을 서서히 흐리게 해 더 있음을 알린다(칸이 화면에 딱 맞아떨어져도 티가 나게).
 * 그쪽으로 더 넘길 것이 있을 때만 흐려지고, 끝까지 넘기면 사라진다.
 */
@Composable
fun Modifier.horizontalEdgeFade(state: ScrollableState, width: Dp = 32.dp): Modifier {
    val left by animateFloatAsState(if (state.canScrollBackward) 1f else 0f, tween(200), label = "fadeLeft")
    val right by animateFloatAsState(if (state.canScrollForward) 1f else 0f, tween(200), label = "fadeRight")
    return this
        .graphicsLayer {
            compositingStrategy = if (left > 0f || right > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            val w = width.toPx().coerceAtMost(size.width / 2)
            if (left > 0f) drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 1f - left), Color.Black), startX = 0f, endX = w),
                size = Size(w, size.height),
                blendMode = BlendMode.DstIn
            )
            if (right > 0f) drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - right)), startX = size.width - w, endX = size.width),
                topLeft = Offset(size.width - w, 0f),
                size = Size(w, size.height),
                blendMode = BlendMode.DstIn
            )
        }
}
