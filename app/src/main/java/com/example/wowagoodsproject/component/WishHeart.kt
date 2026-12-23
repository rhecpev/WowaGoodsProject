package com.example.wowagoodsproject.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.ui.theme.AppStyles

/**
 * 목록(굿즈 칸·리스트 줄)에 하트를 보일지. 위시는 상태와 따로 켜는 표시라,
 * 켜져 있으면 어떤 상태든 채운 하트로 보이고(눌러 끄기), 꺼져 있으면 미보유 굿즈에만 빈 하트를 둔다
 * (보유·구매예정·수집제외 목록이 빈 하트로 어수선하지 않게. 그런 굿즈도 상세에서 켤 수 있다).
 */
fun showListWishHeart(status: GottenStatus, wish: Boolean): Boolean = wish || status == GottenStatus.NOT_GOTTEN

/**
 * 위시 하트. 누르면 위시 켜기/끄기. 켜져 있으면 위시 색으로 채운 하트, 꺼져 있으면 빈 하트.
 * 굿즈 칸(사진 구석)·리스트 줄·굿즈 상세·세트 창이 같이 쓴다. 누르면 [com.example.wowagoodsproject.db.toggleGoodsWish].
 */
@Composable
fun WishHeart(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, size: Dp = 22.dp, readOnly: Boolean = false, enabled: Boolean = true, itemKey: Any? = null) {
    // 누르자마자 바뀌어 보이게 먼저 반영하고, DB 값이 돌아오면([on] 이 바뀌면) 그 값으로 맞춘다.
    // (목록은 DB 가 바뀐 뒤 굿즈 수천 개를 다시 읽고 정렬해서야 새 값이 와, 기다리면 한 박자 늦게 보였다)
    // 목록 칸은 다른 굿즈가 이어 쓰므로 [itemKey] 가 바뀌어도 새로 시작한다(위시 필터에서 하트를 끄면 당겨진 굿즈가 꺼져 보였다).
    var shown by androidx.compose.runtime.remember(on, itemKey) { androidx.compose.runtime.mutableStateOf(on) }
    @Suppress("NAME_SHADOWING") val on = shown
    // 보유 굿즈는 위시를 켤 수 없다([enabled] false): 반투명하게 두고 누르지 못한다(켜져 있으면 끌 수는 있다)
    val locked = !enabled && !on
    Box(
        modifier = modifier
            .alpha(if (locked) 0.35f else 1f)
            .clip(CircleShape)
            .then(if (readOnly || locked) Modifier else Modifier.clickable(role = Role.Checkbox, onClick = { shown = !shown; onToggle() }))
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (on) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = tr(if (on) R.string.wish_off else R.string.wish_on),
            tint = if (on) AppStyles.colorWish else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size)
        )
    }
}

/**
 * 수집제외 버튼(동그라미에 사선). 굿즈 상세·세트 창에서 위시 하트 옆에 둔다.
 * 켜져 있으면 빨간색, 꺼져 있으면 옅은 색. 미보유가 아니면([enabled] false) 누를 수 없고 반투명하게 보인다.
 * 누르자마자 바뀌어 보이게 먼저 반영하고, DB 값이 돌아오면([on] 이 바뀌면) 그 값으로 맞춘다.
 */
@Composable
fun ExcludeToggle(on: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    var shown by androidx.compose.runtime.remember(on) { androidx.compose.runtime.mutableStateOf(on) }
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = { shown = !shown; onToggle() })
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = tr(if (shown) R.string.detail_collect_again else R.string.detail_exclude),
            tint = if (shown) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(size)
        )
    }
}
