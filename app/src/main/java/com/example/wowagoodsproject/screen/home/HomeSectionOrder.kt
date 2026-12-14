package com.example.wowagoodsproject.screen.home

import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.OrderedSection
import com.example.wowagoodsproject.component.SectionOrderPref
import com.example.wowagoodsproject.i18n.tr

/**
 * 홈에 보이는 묶음의 순서. 마이페이지 '홈 화면 순서'에서 바꾼다.
 * 기본은 최신 시리즈 → 선호 캐릭터. (보유 굿즈는 마이페이지 굿즈 탭으로 옮겼다.
 * 예전 저장값의 "collection" 은 모르는 값이라 버려지고, 선호 캐릭터는 기본 순서대로 뒤에 붙는다.)
 */
object HomeSectionOrder : SectionOrderPref<HomeSectionOrder.Section>(
    "home_section_order",
    listOf(Section.RECENT_SERIES, Section.FAVORITES)
) {
    enum class Section(override val id: String) : OrderedSection {
        RECENT_SERIES("recent_series"),
        /** 선호 캐릭터 수집 현황 */
        FAVORITES("favorites");

        override val label: String
            get() = when (this) {
                FAVORITES -> tr(R.string.home_favorites)
                RECENT_SERIES -> tr(R.string.home_recent_series)
            }
    }
}
