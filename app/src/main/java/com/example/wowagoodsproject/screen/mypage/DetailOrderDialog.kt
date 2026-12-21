package com.example.wowagoodsproject.screen.mypage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.GoodsDetailDialog
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.purchaseInfo
import com.example.wowagoodsproject.db.official.GoodsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 순서 바꾸기에 띄울 굿즈와 그 세트(구성품 수·보유 수) */
internal class OrderSample(val goods: GoodsEntity, val set: GoodsEntity?, val total: Int, val gotten: Int)

/** 순서 바꾸기에 띄울 굿즈를 고른다. 굿즈가 하나도 없으면 null */
internal suspend fun loadOrderSample(): OrderSample? = withContext(Dispatchers.IO) {
    val all = runCatching { App.database.goodsDao().getAll() }.getOrDefault(emptyList())
    // 굿즈마다 전체를 훑으면(findSetGoods) 굿즈가 많을 때 몇 초 걸려 늦게 열린다: 세트를 (시리즈, 메모)로 한 번 묶어 찾는다.
    val (sets, singles) = all.partition { it.category == CATEGORY_SET }
    val setByKey = sets.associateBy { it.series to it.memo }
    fun setOf(g: GoodsEntity) = if (g.memo.isEmpty()) null else setByKey[g.series to g.memo]
    val pick = singles.firstOrNull { it.status == GoodsStatus.PENDING && it.imgPath.isNotBlank() && setOf(it) != null }
        ?: singles.firstOrNull { it.imgPath.isNotBlank() && setOf(it) != null }
        ?: singles.firstOrNull { setOf(it) != null }
    val g = pick ?: singles.firstOrNull { it.status == GoodsStatus.PENDING } ?: singles.firstOrNull()
    g?.let {
        val set = setOf(it) ?: sets.firstOrNull()
        val parts = set?.let { st -> singles.filter { c -> c.memo == st.memo && c.series == st.series } }.orEmpty()
        OrderSample(it, set, parts.size, parts.count { c -> c.isGotten })
    }
}

/**
 * 마이페이지 '굿즈 상세 순서': 받아 둔 굿즈 하나의 실제 굿즈 상세를 순서 바꾸기 모드로 띄운다.
 * 세 묶음이 다 보이도록 세트 구성품을 먼저 고르고(구매예정이면 더 좋다), 구매 정보 묶음은 구매예정처럼 보여 준다.
 * 상태·수량 등 다른 단추는 눌러도 저장하지 않는다.
 */
@Composable
internal fun DetailOrderDialog(preloaded: OrderSample?, onDismiss: () -> Unit, onSaved: () -> Unit = onDismiss) {
    val sample by produceState(initialValue = preloaded) {
        if (value == null) value = loadOrderSample()
    }
    val s = sample ?: return
    val g = s.goods
    GoodsDetailDialog(
        reorderSections = true,
        onReorderSaved = onSaved,
        imgPath = g.imgPath,
        series = g.series,
        chara = g.chara,
        category = g.category,
        price = g.price,
        isGotten = false,
        // 구매 정보 묶음까지 보이게 구매예정으로 보여 준다(저장하지 않는다)
        goodsStatus = GoodsStatus.PENDING,
        // 순서 보기용: 하트 자리도 실제 상세와 같게 보인다(누르면 아무것도 안 함)
        onToggleWish = {},
        onToggleExcluded = {},
        onSetStatus = {},
        memo = g.memo,
        categoryTr = g.categoryTr,
        memoTr = g.memoTr,
        priceTr = g.priceTr,
        setGoods = s.set,
        setComponentTotal = s.total,
        setComponentGotten = s.gotten,
        onDismiss = onDismiss,
        onToggleGotten = {},
        onSetPending = {},
        onDelete = {},
        showDelete = false,
        purchaseInfo = g.purchaseInfo,
        onSavePendingInfo = {},
        quantity = g.quantity
    )
}
