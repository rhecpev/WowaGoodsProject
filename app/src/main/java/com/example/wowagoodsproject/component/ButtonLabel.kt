package com.example.wowagoodsproject.component

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

private val MIN_FONT = 9.sp

/**
 * 버튼·칩 안의 글자. 어떤 언어든 기본은 한 줄이고([maxLines] 로 늘린다), 자리가 모자라면 글자 크기를 줄인다.
 * 가장 작은 크기로도 안 들어갈 때만 말줄임한다. 버튼에는 Text 대신 이것을 쓴다.
 */
@Composable
fun ButtonLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    style: TextStyle = LocalTextStyle.current,
    /** 좁은 칸은 2. 띄어쓰기가 없는 이름은 낱말 가운데가 끊기지 않게 그래도 한 줄로 둔다 */
    maxLines: Int = 1
) {
    val lines = if (text.any { it.isWhitespace() }) maxLines else 1
    val max = when {
        fontSize.isSpecified -> fontSize
        style.fontSize.isSpecified -> style.fontSize
        else -> 14.sp
    }
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = max,
        fontWeight = fontWeight,
        textAlign = textAlign,
        style = style,
        maxLines = lines,
        softWrap = lines > 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = if (max.value > MIN_FONT.value) TextAutoSize.StepBased(MIN_FONT, max, 0.5.sp) else null
    )
}
