package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.tr

/**
 * 굿즈 상세에 보이는 묶음(굿즈 정보 · 세트 굿즈 · 구매 정보)의 순서. 마이페이지 '굿즈 상세 순서'에서 바꾼다.
 * 기본은 굿즈 정보 → 세트 굿즈 → 구매 정보. 묶음이 없는 굿즈(세트가 아님·구매예정이 아님)는 그 칸만 건너뛴다.
 */
object DetailSectionOrder : SectionOrderPref<DetailSectionOrder.Section>(
    "detail_section_order",
    listOf(Section.GOODS, Section.SET, Section.PURCHASE)
) {
    enum class Section(override val id: String) : OrderedSection {
        GOODS("goods"), SET("set"), PURCHASE("purchase");

        override val label: String
            get() = when (this) {
                GOODS -> tr(R.string.detail_goods_info)
                SET -> tr(R.string.detail_set_goods)
                PURCHASE -> tr(R.string.detail_purchase_info)
            }
    }
}
