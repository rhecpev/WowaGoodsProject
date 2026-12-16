package com.example.wowagoodsproject.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 탭 아이콘 크기: 그림 아이콘과 머티리얼 아이콘이 같은 크기로 보이게 한 값으로 모두 맞춘다. */
private val TAB_ICON_SIZE = 24.dp

/**
 * 하단 탭 아이콘. 명조·배신 굿즈 하단 탭이 같이 쓴다.
 * [iconRes] 가 있으면 그 그림(선만 있는 그림이라 선택/미선택 색이 그대로 입혀진다), 없으면 머티리얼 아이콘.
 */
@Composable
fun TabIcon(selected: Boolean, selectedIcon: ImageVector, unselectedIcon: ImageVector, @DrawableRes iconRes: Int? = null) {
    val size = Modifier.size(TAB_ICON_SIZE)
    if (iconRes != null) {
        Icon(painterResource(iconRes), contentDescription = null, modifier = size)
    } else {
        Icon(if (selected) selectedIcon else unselectedIcon, contentDescription = null, modifier = size)
    }
}

/**
 * 하단 탭·레일 글자. 탭 이름 길이가 제각각이어도 두 줄로 넘어가지 않게 한 줄로 고정한다
 * (줄이 늘어나면 그 탭만 아이콘이 위로 밀려 탭끼리 간격이 달라 보인다).
 */
@Composable
fun TabLabel(text: String) {
    Text(
        text,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelMedium
    )
}

/** 하단 내비게이션 모양: 위 두 모서리만 둥글게 깎는다(아래는 화면 끝이라 각지게 둔다) */
private val BOTTOM_NAV_SHAPE = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

/** 위로 번지는 그림자의 높이와, 메뉴에 닿는 곳의 짙기 */
private val BOTTOM_NAV_SHADOW_HEIGHT = 14.dp
private const val BOTTOM_NAV_SHADOW_ALPHA = 0.06f

/**
 * 하단 내비게이션에 줄 모양새: 위쪽으로 넓고 옅은 그림자를 깔고, 위 두 모서리를 둥글게 깎는다.
 * 바탕색이 본문과 같으므로 이 그림자가 둘을 가르는 유일한 표시다.
 * 넓게 퍼지는 옅은 그라데이션 + 가장자리를 잡아주는 약한 시스템 그림자로 은은하게 띄운다.
 * 그림자가 가려지지 않게 자르기(clip)는 그림자 다음에 건다.
 */
fun Modifier.bottomNavLook(): Modifier =
    this
        .drawBehind {
            val h = BOTTOM_NAV_SHADOW_HEIGHT.toPx()
            val r = 20.dp.toPx()
            // 메뉴 모양을 조금씩 키운 둥근 사각형을 옅게 겹쳐 그려, 모서리까지 둥글게 번지는 그림자를 만든다.
            // 안쪽일수록 많이 겹쳐 짙어지고, 메뉴 안쪽은 메뉴 바탕에 가려진다.
            val layers = 16
            val layerAlpha = BOTTOM_NAV_SHADOW_ALPHA * 2f / layers
            for (i in 1..layers) {
                val e = h * i / layers
                drawRoundRect(
                    color = Color.Black.copy(alpha = layerAlpha * (1f - (i - 1f) / layers)),
                    topLeft = Offset(-e, -e),
                    size = Size(size.width + e * 2, r * 2 + e),
                    cornerRadius = CornerRadius(r + e)
                )
            }
        }
        .shadow(
            elevation = 2.dp,
            shape = BOTTOM_NAV_SHAPE,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.5f),
            spotColor = Color.Black.copy(alpha = 0.3f)
        )
        .clip(BOTTOM_NAV_SHAPE)

/** 명조 캐릭터별 탭 · 캐릭터 입력 칸 아이콘(캐릭터 옆얼굴 선 그림) */
val CHARA_ICON_RES: Int = com.example.wowagoodsproject.R.drawable.ic_chara_role
