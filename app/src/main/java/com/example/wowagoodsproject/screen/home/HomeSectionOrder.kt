package com.example.wowagoodsproject.screen.home

import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.OrderedSection
import com.example.wowagoodsproject.component.SectionOrderPref
import com.example.wowagoodsproject.i18n.tr

/**
 * 홈에 보이는 묶음의 순서. 마이페이지 '홈 화면 순서'에서 바꾼다.
 * 기본은 선호 캐릭터 수집 현황 → 최신 시리즈. (보유 굿즈는 마이페이지 굿즈 탭으로 옮겼다.
 * 예전 저장값의 "collection" 은 모르는 값이라 버려지고, 빠진 묶음은 기본 순서대로 뒤에 붙는다.)
 */
object HomeSectionOrder : SectionOrderPref<HomeSectionOrder.Section>(
    "home_section_order",
    listOf(Section.FAVORITES, Section.RECENT_SERIES)
) {
    enum class Section(override val id: String) : OrderedSection {
        /** 선호 캐릭터 수집 현황(보유 굿즈 캐릭터 비율 게이지) */
        FAVORITES("favorites"),
        RECENT_SERIES("recent_series");

        override val label: String
            get() = when (this) {
                FAVORITES -> tr(R.string.home_favorites)
                // 홈에서는 '새소식'(최신 시리즈를 알리는 묶음)
                RECENT_SERIES -> tr(R.string.home_new_series)
            }
    }
}
