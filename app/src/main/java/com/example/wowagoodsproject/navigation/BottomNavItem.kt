package com.example.wowagoodsproject.navigation

import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.tr

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    /** 머티리얼 아이콘 대신 쓸 그림(있으면 이것을 쓴다) */
    val iconRes: Int? = null,
) {
    /** 탭 이름(지금 언어) */
    val label: String get() = tr(labelRes)

    object Home : BottomNavItem("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home)
    object Series : BottomNavItem("series", R.string.nav_official, Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark)
    object Character : BottomNavItem("character", R.string.nav_chara, Icons.Filled.Groups, Icons.Outlined.Groups, iconRes = CHARA_ICON_RES)
    object FanArt : BottomNavItem("fanart", R.string.nav_unofficial, Icons.Filled.Palette, Icons.Outlined.Palette)
    // 굿즈 검색(Search)·캐릭터별(Character)은 3.6부터 하단 탭이 아니다(홈의 돋보기·선호 캐릭터 화살표로 간다). 경로만 남는다.
    object Search : BottomNavItem("search", R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search)
    object MyPage : BottomNavItem("mypage", R.string.nav_mypage, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
}
