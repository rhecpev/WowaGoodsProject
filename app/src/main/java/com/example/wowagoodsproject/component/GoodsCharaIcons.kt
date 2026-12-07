package com.example.wowagoodsproject.component

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.example.wowagoodsproject.db.betray.charaNames
import com.example.wowagoodsproject.i18n.DataTr

/** 굿즈 칸 캐릭터 이름 줄에 쓰는 캐릭터 정보: 사진과 선호 순서(선호가 아니면 0) */
data class CharaIconInfo(val image: String, val favoriteOrder: Int)

/** 명조 캐릭터 사진·선호 순서. MainScreen 이 캐릭터 DB 를 따라 채운다. */
object WuwaCharaIcons {
    var map by mutableStateOf<Map<String, CharaIconInfo>>(emptyMap())
}

/** 다른 장르(배신) 화면은 그 장르 캐릭터로 바꿔 끼운다. null 이면 명조 캐릭터([WuwaCharaIcons]). */
val LocalCharaIcons = staticCompositionLocalOf<Map<String, CharaIconInfo>?> { null }

/**
 * 캐릭터 이름을 번역표로 바꿀지. 명조(공식·비공식)는 true, 배신 장르는 false(사용자가 적은 이름 그대로).
 * 배신 굿즈는 종류만 번역표와 글자가 같을 때 번역하고, 시리즈·캐릭터·메모는 적은 그대로 보여 준다.
 */
val LocalTranslateChara = staticCompositionLocalOf { true }

/** 화면에 보일 캐릭터 이름([LocalTranslateChara] 를 따른다) */
@Composable
fun charaLabel(name: String): String = if (LocalTranslateChara.current) DataTr.chara(name) else name

/** 굿즈 칸의 캐릭터 순서: 선호 캐릭터가 먼저(선호 순서대로), 나머지는 이름순 */
internal fun sortCharasForCard(names: List<String>, info: Map<String, CharaIconInfo>, display: (String) -> String): List<String> =
    names.sortedWith(
        compareBy<String> { info[it]?.favoriteOrder?.takeIf { o -> o > 0 } ?: Int.MAX_VALUE }
            .thenBy { display(it) }
    )

/** 캐릭터 이름 줄: [sortCharasForCard] 순서로 늘어놓고 선호 캐릭터는 굵게 */
internal fun cardCharaText(names: List<String>, info: Map<String, CharaIconInfo>, translate: Boolean = true): AnnotatedString = buildAnnotatedString {
    val label: (String) -> String = { if (translate) DataTr.chara(it) else it }
    names.forEachIndexed { i, name ->
        if (i > 0) append(DataTr.CHARA_SEPARATOR)
        if ((info[name]?.favoriteOrder ?: 0) > 0) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(label(name)) }
        else append(label(name))
    }
}

/** 이 굿즈 칸의 캐릭터 이름 줄 */
@Composable
fun rememberCardCharaText(chara: String): AnnotatedString {
    val info = LocalCharaIcons.current ?: WuwaCharaIcons.map
    val translate = LocalTranslateChara.current
    return remember(chara, info, translate) {
        val label: (String) -> String = { if (translate) DataTr.chara(it) else it }
        val names = sortCharasForCard(charaNames(chara), info, label)
        if (names.isEmpty()) AnnotatedString(label(chara)) else cardCharaText(names, info, translate)
    }
}

/** 굿즈 칸 각 줄 앞에 붙는 아이콘의 종류 */
enum class CardField { SERIES, CHARA, CATEGORY, PRICE, MEMO, QUANTITY, ITEMS, STORE, PURCHASE_DATE, RECEIVE_DATE, SHIPPING }

/**
 * 굿즈 칸 줄 앞 아이콘. 굿즈 등록 칸과 같은 그림(시리즈·카테고리)을 쓰고, 캐릭터는 명조면 캐릭터 탭 그림,
 * 배신 장르면 사람 여럿 아이콘. 가격은 돈 아이콘.
 */
@Composable
fun CardFieldIcon(field: CardField, size: androidx.compose.ui.unit.Dp) {
    val tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    val modifier = androidx.compose.ui.Modifier.size(size)
    if (field == CardField.CHARA && LocalCharaIcons.current == null) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(com.example.wowagoodsproject.navigation.CHARA_ICON_RES),
            contentDescription = null, tint = tint, modifier = modifier
        )
        return
    }
    val icon = when (field) {
        CardField.SERIES -> androidx.compose.material.icons.Icons.Default.Collections
        CardField.CHARA -> androidx.compose.material.icons.Icons.Outlined.Groups
        CardField.CATEGORY -> androidx.compose.material.icons.Icons.Default.Category
        CardField.PRICE -> androidx.compose.material.icons.Icons.Outlined.Payments
        CardField.MEMO -> androidx.compose.material.icons.Icons.Default.EditNote
        CardField.QUANTITY -> androidx.compose.material.icons.Icons.Default.Numbers
        CardField.ITEMS -> androidx.compose.material.icons.Icons.Default.Inventory2
        // 구매 정보: 구매 정보 입력 창과 같은 그림
        CardField.STORE -> androidx.compose.material.icons.Icons.Default.Storefront
        CardField.PURCHASE_DATE -> androidx.compose.material.icons.Icons.Default.CalendarMonth
        CardField.RECEIVE_DATE -> androidx.compose.material.icons.Icons.Default.MoveToInbox
        CardField.SHIPPING -> androidx.compose.material.icons.Icons.Default.LocalShipping
    }
    androidx.compose.material3.Icon(icon, contentDescription = null, tint = tint, modifier = modifier)
}

/** 아이콘 + 글자 한 줄 */
@Composable
fun CardFieldRow(
    field: CardField,
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Row(modifier = modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        CardFieldIcon(field, iconSize)
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.width(4.dp))
        content()
    }
}
