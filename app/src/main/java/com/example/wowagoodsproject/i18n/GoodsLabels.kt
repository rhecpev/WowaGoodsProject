package com.example.wowagoodsproject.i18n

import com.example.wowagoodsproject.component.GoodsItem

/*
 * 굿즈 한 개의 화면 표시 값. 공식 굿즈는 번역 칸(고른 언어로 미리 넣어 둔 값)을 그대로 쓰고,
 * 번역 칸이 비었거나 다른 언어 것이면 이름 번역표로 보여 준다. 비공식·배신 굿즈는 번역 칸이 없다.
 */

fun GoodsItem.categoryLabel(official: Boolean = true): String = GoodsTr.pick(categoryTr) { DataTr.category(category, official) }

fun GoodsItem.memoLabel(official: Boolean = true): String = GoodsTr.pick(memoTr) { DataTr.memo(memo, official) }

fun GoodsItem.priceLabel(official: Boolean = true): String = GoodsTr.pick(priceTr) { DataTr.price(price, official) }
