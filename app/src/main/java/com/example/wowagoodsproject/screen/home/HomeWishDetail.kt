package com.example.wowagoodsproject.screen.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsDetailViewModel
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.LeftPanelShape
import com.example.wowagoodsproject.component.LocalSystemBottom
import com.example.wowagoodsproject.component.LocalSidePane
import com.example.wowagoodsproject.component.SIDE_PANE_ANIM_MS
import com.example.wowagoodsproject.component.SetGoodsDetailDialog
import com.example.wowagoodsproject.component.SidePaneHost
import com.example.wowagoodsproject.component.getSetComponents
import com.example.wowagoodsproject.component.rememberSidePaneState
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.navigation.useFloatingNav
import com.example.wowagoodsproject.screen.mypage.MyPageViewModel

/**
 * 홈 위시 카드에서 누른 굿즈의 상세(와 세트 창). 홈을 떠나지 않고 바로 띄운다.
 * 태블릿은 누른 굿즈 반대쪽 절반([onRight])에 띄우고 뒤를 가리지 않아, 위시 카드를 스크롤하며 다른 굿즈를 이어서 누를 수 있다.
 */
@Composable
internal fun HomeWishDetail(
    detailViewModel: GoodsDetailViewModel,
    myPageViewModel: MyPageViewModel,
    onOpenSeries: (String) -> Unit,
    onOpenFanSeries: (String) -> Unit,
    onOpenGoodsInSeries: (GoodsEntity) -> Unit,
    /** 왼쪽에 열리면 -1, 오른쪽이면 1, 닫히면 0 */
    onPaneChange: (Int) -> Unit,
    onRight: Boolean = false
) {
    val leftPane = rememberSidePaneState(dockInPortrait = true)
    val tablet = useFloatingNav()
    val leftPaneOpen = tablet && leftPane.isOpen
    val side = if (onRight) 1 else -1
    DisposableEffect(leftPaneOpen, side) {
        onPaneChange(if (leftPaneOpen) side else 0)
        onDispose { onPaneChange(0) }
    }
    if (tablet) Box(modifier = Modifier.fillMaxSize(), contentAlignment = if (onRight) Alignment.CenterEnd else Alignment.CenterStart) { AnimatedVisibility(
        visible = leftPane.isOpen,
        enter = slideInHorizontally(tween(SIDE_PANE_ANIM_MS)) { it * side } + fadeIn(tween(SIDE_PANE_ANIM_MS)),
        exit = slideOutHorizontally(tween(SIDE_PANE_ANIM_MS)) { it * side } + fadeOut(tween(SIDE_PANE_ANIM_MS)),
        modifier = Modifier.fillMaxHeight().fillMaxWidth(0.5f)
    ) {
        // 떠 있는 메뉴는 반대쪽 절반으로 비켜나므로 시스템 줄만 비운다
        SidePaneHost(leftPane, Modifier.fillMaxSize(), bottomInset = LocalSystemBottom.current, shape = if (onRight) com.example.wowagoodsproject.component.RightPanelShape else LeftPanelShape)
    } }

    val selected by detailViewModel.selectedGoods.collectAsState()
    val current = selected ?: return
    // 상세에서 위시를 꺼도 값이 이어지게 위시 목록이 아니라 전체 굿즈에서 다시 찾는다
    val official by remember { App.database.goodsDao().getAllFlow() }.collectAsState(emptyList())
    val fan by remember { App.fanDatabase.fanGoodsDao().getAllFlow() }.collectAsState(emptyList())
    val goods = when (current) {
        is GoodsEntity -> official.find { it.goodsUid == current.goodsUid } ?: current
        is FanGoodsEntity -> fan.find { it.fanGoodsId == current.fanGoodsId } ?: current
        else -> current
    }
    var openSet by remember { mutableStateOf<GoodsEntity?>(null) }
    var setComponent by remember { mutableStateOf<GoodsEntity?>(null) }
    fun closeSet() { openSet = null; setComponent = null }

    CompositionLocalProvider(LocalSidePane provides if (tablet) leftPane else null) {
        GoodsDetailDialog(
            goods = goods,
            setScope = official,
            onSetClick = { component, set -> setComponent = component; openSet = set },
            onDismiss = { detailViewModel.dismissDialog() },
            onSeriesClick = { series ->
                detailViewModel.dismissDialog()
                if (goods is FanGoodsEntity) onOpenFanSeries(series) else onOpenSeries(series)
            }
        )
    }
    // 세트 창은 구성품 목록까지 넓게 써야 해서 왼쪽 칸이 아니라 원래 창으로 띄운다
    CompositionLocalProvider(LocalSidePane provides null) {
        openSet?.let { set ->
            SetGoodsDetailDialog(
                setGoods = set,
                components = getSetComponents(set, official),
                initialComponent = setComponent,
                onDismiss = { closeSet() },
                onToggleGotten = { myPageViewModel.toggleOfficialGotten(it) },
                onSetPending = { myPageViewModel.setOfficialPending(it) },
                onBulkSetStatus = { myPageViewModel.bulkSetOfficialStatus(set, it); closeSet() },
                onSavePendingInfo = { component, info -> myPageViewModel.saveOfficialPendingInfo(component, info) },
                onBulkSavePending = { info -> myPageViewModel.bulkSetOfficialStatus(set, GoodsStatus.PENDING, info); closeSet() },
                onQuantityChange = { component, q -> myPageViewModel.setOfficialQuantity(component, q) },
                onOpenDetail = { closeSet(); detailViewModel.selectGoods(it) },
                onSeriesClick = { closeSet(); detailViewModel.dismissDialog(); onOpenGoodsInSeries(it) }
            )
        }
    }
}
