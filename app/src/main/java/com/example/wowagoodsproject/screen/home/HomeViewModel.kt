package com.example.wowagoodsproject.screen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wowagoodsproject.App
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.component.isCollected
import com.example.wowagoodsproject.component.favoriteColorOrder
import com.example.wowagoodsproject.db.character.CharaEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import com.example.wowagoodsproject.db.series.SeriesEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/** 홈의 선호 캐릭터 한 줄: 공식 낱개 굿즈를 수집 상태별로 센다. */
data class HomeChara(
    val chara: CharaEntity,
    val gotten: Int,
    val pending: Int,
    /** 미보유(위시 포함) */
    val notGotten: Int,
    val excluded: Int = 0,
    /** 켜면 수집제외 굿즈도 수집률 분모에 넣는다(홈 '수집제외 항목 포함' 토글) */
    val countExcluded: Boolean = false
) {
    /** 수집률의 분모. 기본은 마이페이지·캐릭터별 탭의 수집 현황과 같은 기준(수집제외 뺌) */
    val total: Int get() = gotten + pending + notGotten + if (countExcluded) excluded else 0
}

/** 홈의 시리즈 카드 한 장 */
data class HomeSeries(
    val series: SeriesEntity,
    val gotten: Int,
    val total: Int,
    /** 선호 캐릭터 굿즈가 들어 있는 시리즈(사진 오른쪽 위 별표) */
    val hasFavorite: Boolean = false
)

/** 선호 캐릭터 공식 수집률(캐릭터별 화면 맨 위 카드) + 최신 시리즈(홈). 홈의 보유 굿즈 게이지는 마이페이지 뷰모델을 쓴다 */
class HomeViewModel : ViewModel() {

    private val _favorites = MutableStateFlow<List<HomeChara>>(emptyList())
    val favorites: StateFlow<List<HomeChara>> = _favorites

    private val _recentSeries = MutableStateFlow<List<HomeSeries>>(emptyList())
    val recentSeries: StateFlow<List<HomeSeries>> = _recentSeries

    /** 막대 색을 정하는 캐릭터 순서(마이페이지 수집 현황과 같은 색) */
    private val _colorOrder = MutableStateFlow<List<String>>(emptyList())
    val colorOrder: StateFlow<List<String>> = _colorOrder

    /** 모든 캐릭터(색을 뽑을 사진 주소) */
    private val _charas = MutableStateFlow<List<CharaEntity>>(emptyList())
    val charas: StateFlow<List<CharaEntity>> = _charas

    /** 모든 캐릭터의 공식 수집 현황(캐릭터별 목록 줄). 이름 → 현황 */
    private val _allCharas = MutableStateFlow<Map<String, HomeChara>>(emptyMap())
    val allCharas: StateFlow<Map<String, HomeChara>> = _allCharas

    /** 첫 값을 받기 전에는 '선호 캐릭터 없음' 안내를 띄우지 않는다 */
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded

    init {
        viewModelScope.launch {
            // 굿즈를 세는 일은 굿즈·캐릭터가 바뀔 때만 한다. 시리즈(읽음 표시 등)가 바뀌면 이미 센 값을 그대로 쓴다.
            val counted = combine(
                App.charaDatabase.charaDao().getAllFlow(),
                App.database.goodsDao().getAllFlow(),
                App.fanDatabase.fanGoodsDao().getAllFlow()
            ) { charas, goods, fan ->
                val counts = countByChara(goods)
                val favorites = favoritesOf(charas, counts)
                Counted(
                    charas = charas,
                    favorites = favorites,
                    // 마이페이지 수집 현황과 같은 기준(공식 + 2차창작 보유 굿즈)으로 색 순서를 정한다
                    order = favoriteColorOrder(
                        goods.filter { it.isGotten } + fan.filter { it.isGotten },
                        favorites.map { it.chara.charaNm }
                    ),
                    all = charas.associate { c -> c.charaNm to homeChara(c, counts) },
                    series = countBySeries(goods, favorites)
                )
            }
            combine(
                counted,
                App.seriesDatabase.seriesDao().getAllFlow(),
                HomeSeriesSort.byAdded
            ) { c, series, byAdded -> c to recentOf(series, c.series, byAdded) }
                .flowOn(Dispatchers.Default)
                .collectLatest { (c, recent) ->
                    _allCharas.value = c.all
                    _favorites.value = c.favorites
                    _recentSeries.value = recent
                    _colorOrder.value = c.order
                    _charas.value = c.charas
                    _loaded.value = true
                }
        }
    }

    private class Counted(
        val charas: List<CharaEntity>,
        val favorites: List<HomeChara>,
        val order: List<String>,
        val all: Map<String, HomeChara>,
        val series: Map<String, SeriesCount>
    )

    /** 새소식 카드를 눌렀을 때 */
    fun markSeriesRead(series: SeriesEntity) {
        if (series.seriesIsRead) return
        viewModelScope.launch { App.seriesDatabase.seriesDao().markRead(series.seriesId) }
    }

    companion object {
        /** 홈에서 가로로 넘겨 보는 최신 시리즈 수(세로 두 줄). 안 읽은 것은 이 수를 넘어도 보인다 */
        const val RECENT_SERIES_COUNT = 16

        /** 캐릭터 → [보유, 보유예정, 미보유, 수집제외] (세트 제외 공식 굿즈) */
        fun countByChara(goods: List<GoodsEntity>): Map<String, IntArray> {
            val byChara = HashMap<String, IntArray>()
            goods.filter { it.category != CATEGORY_SET }.forEach { g ->
                val slot = when {
                    g.isExcluded -> 3
                    g.status == GoodsStatus.GOTTEN -> 0
                    g.status == GoodsStatus.PENDING -> 1
                    else -> 2
                }
                g.chara.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { name ->
                    byChara.getOrPut(name) { IntArray(4) }[slot]++
                }
            }
            return byChara
        }

        /** 선호 캐릭터 줄과 최신 시리즈를 한 번에 만든다(테스트용) */
        fun build(
            charas: List<CharaEntity>,
            goods: List<GoodsEntity>,
            series: List<SeriesEntity>,
            byChara: Map<String, IntArray> = countByChara(goods),
            /** 최신 시리즈를 추가된 날 순으로. 같은 날이면 발매일 순 */
            sortByAdded: Boolean = false
        ): Pair<List<HomeChara>, List<HomeSeries>> {
            val favorites = favoritesOf(charas, byChara)
            return favorites to recentOf(series, countBySeries(goods, favorites), sortByAdded)
        }

        private fun homeChara(c: CharaEntity, byChara: Map<String, IntArray>): HomeChara {
            val a = byChara[c.charaNm] ?: IntArray(4)
            return HomeChara(c, gotten = a[0], pending = a[1], notGotten = a[2], excluded = a[3])
        }

        private fun favoritesOf(charas: List<CharaEntity>, byChara: Map<String, IntArray>): List<HomeChara> =
            charas.filter { it.charaIsFavorite }
                .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })
                .map { homeChara(it, byChara) }

        /** 시리즈 하나의 수집 현황(세트·수집제외 뺌)과 선호 캐릭터 굿즈가 있는지 */
        private class SeriesCount(var gotten: Int = 0, var total: Int = 0, var hasFavorite: Boolean = false)

        private fun countBySeries(goods: List<GoodsEntity>, favorites: List<HomeChara>): Map<String, SeriesCount> {
            val favNames = favorites.map { it.chara.charaNm }.toSet()
            val bySeries = HashMap<String, SeriesCount>()
            goods.forEach { g ->
                val count = bySeries.getOrPut(g.goodsSeries) { SeriesCount() }
                if (g.category != CATEGORY_SET && g.isCollected) {
                    count.total++
                    if (g.status == GoodsStatus.GOTTEN) count.gotten++
                }
                if (!count.hasFavorite && favNames.isNotEmpty() && g.chara.split(",").any { it.trim() in favNames }) count.hasFavorite = true
            }
            return bySeries
        }

        private fun recentOf(series: List<SeriesEntity>, counts: Map<String, SeriesCount>, sortByAdded: Boolean): List<HomeSeries> {
            // 날짜순은 공식 탭 목록과 같은 순서
            val byDate = compareByDescending<SeriesEntity> { it.seriesDate }
            val order = if (sortByAdded) compareByDescending<SeriesEntity> { it.seriesAdded }.then(byDate) else byDate
            // 최신 것만 보이되, 안 읽은 새소식은 개수를 넘어도 빠짐없이 넣는다(빨간 점만 남고 못 찾는 일이 없게)
            return series.sortedWith(order).filterIndexed { i, s -> i < RECENT_SERIES_COUNT || !s.seriesIsRead }.map { s ->
                val count = counts[s.seriesNm]
                HomeSeries(s, gotten = count?.gotten ?: 0, total = count?.total ?: 0, hasFavorite = count?.hasFavorite == true)
            }
        }
    }
}
