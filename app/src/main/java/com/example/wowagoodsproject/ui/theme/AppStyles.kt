package com.example.wowagoodsproject.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AppStyles {
    /** 구매 정보·변경점처럼 안내하는 팝업만 모서리를 살짝 둥글게(나머지 팝업은 각지게) */
    val noticeDialogShape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)

    /**
     * 화면 맨 위 헤더(TopBar·홈 머리 줄) 아래 구분선 색. 본문 구분선(outlineVariant)보다 진하게.
     * outlineVariant 를 글자색 쪽으로 섞어 테마 색조는 그대로 두고, 배경 대비가 다크 ≈2.0 · 라이트 ≈1.8 이 되게 맞췄다
     * (밝은 바탕은 같은 대비라도 선이 더 또렷해 보여 조금 낮게).
     */
    val headerDivider: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() {
            val cs = androidx.compose.material3.MaterialTheme.colorScheme
            val dark = cs.background.luminance() < 0.5f
            return androidx.compose.ui.graphics.lerp(cs.outlineVariant, cs.onBackground, if (dark) 0.12f else 0.18f)
        }

    // 색상 - 보유/미보유만 고정색
    val colorGotten = Color(0xFF4CAF50)
    val colorNotGotten = Color(0xFFF44336)
    val colorPartialGotten = Color(0xFFFF9800)
    val colorPending = Color(0xFF2196F3) // 파란색
    val colorWish = Color(0xFFE91E63) // 분홍(위시)
    val colorExcluded = Color(0xFF9E9E9E) // 회색(수집 안 함)
    val colorFavorite = Color(0xFFE5484D) // 선호 캐릭터 하트

    // 텍스트 스타일
    val textCardTitle = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold
    )
    val textCardSubtitle = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal
    )
    val textCardSmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal
    )
    val textPrice = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium
    )
    val textGotten = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = colorGotten
    )
    val textNotGotten = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = colorNotGotten
    )
    val textPending = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = colorPending
    )

    // 사이즈
    val cardImageHeightList: Dp = 100.dp
    val cardImageWidth: Dp = 100.dp
    val paddingSmall: Dp = 4.dp
    val paddingMedium: Dp = 8.dp
    val paddingLarge: Dp = 16.dp
}