package com.example.wowagoodsproject.component

/**
 * 굿즈 상세의 '추가 구매'(3.6) 구역에 넘기는 값과 동작.
 * 보유 굿즈에만 쓴다. [quantity] 가 0 이면 '추가 구매' 단추만, 0 보다 크면 추가분 구매 정보·수량·받음/취소를 보여 준다.
 */
class ExtraPurchase(
    val quantity: Int,
    val info: PurchaseInfo,
    val shippingDate: String,
    val onSave: (PurchaseInfo) -> Unit,
    val onQuantity: (Int) -> Unit,
    val onReceive: () -> Unit,
    val onCancel: () -> Unit,
    val onToggleShipping: () -> Unit
)
