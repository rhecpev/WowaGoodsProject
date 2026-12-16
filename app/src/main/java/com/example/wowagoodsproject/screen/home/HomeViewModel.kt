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
            combine(
                App.charaDatabase.charaDao().getAllFlow(),
                App.database.goodsDao().getAllFlow(),
                App.seriesDatabase.seriesDao().getAllFlow(),
                App.fanDatabase.fanGoodsDao().getAllFlow()
            ) { charas, goods, series, fan ->
                val counts = countByChara(goods)
                val built = build(charas, goods, series, counts)
                // 마이페이지 수집 현황과 같은 기준(공식 + 2차창작 보유 굿즈)으로 색 순서를 정한다
                val order = favoriteColorOrder(
                    goods.filter { it.isGotten } + fan.filter { it.isGotten },
                    built.first.map { it.chara.charaNm }
                )
                val all = charas.associate { c ->
                    val a = counts[c.charaNm] ?: IntArray(4)
                    c.charaNm to HomeChara(c, gotten = a[0], pending = a[1], notGotten = a[2], excluded = a[3])
                }
                Triple(built, order, charas) to all
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { (t, all) ->
                    val (built, order, charas) = t
                    _allCharas.value = all
                    _favorites.value = built.first
                    _recentSeries.value = built.second
                    _colorOrder.value = order
                    _charas.value = charas
                    _loaded.value = true
                }
        }
    }

    companion object {
        /** 홈에서 가로로 넘겨 보는 최신 시리즈 수(세로 두 줄) */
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

        fun build(
            charas: List<CharaEntity>,
            goods: List<GoodsEntity>,
            series: List<SeriesEntity>,
            byChara: Map<String, IntArray> = countByChara(goods)
        ): Pair<List<HomeChara>, List<HomeSeries>> {
            val singles = goods.filter { it.category != CATEGORY_SET }
            val counted = singles.filter { it.isCollected }
            val favorites = charas.filter { it.charaIsFavorite }
                .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })
                .map { c ->
                    val a = byChara[c.charaNm] ?: IntArray(4)
                    HomeChara(c, gotten = a[0], pending = a[1], notGotten = a[2], excluded = a[3])
                }
            val bySeries = counted.groupBy { it.goodsSeries }
            val favNames = favorites.map { it.chara.charaNm }.toSet()
            // 선호 캐릭터 굿즈가 있는 시리즈를 한 번에 모은다(시리즈마다 굿즈 전체를 다시 훑지 않게)
            val favSeries = if (favNames.isEmpty()) emptySet() else goods.asSequence()
                .filter { g -> g.chara.split(",").any { it.trim() in favNames } }
                .map { it.goodsSeries }
                .toHashSet()
            // 시리즈 표는 날짜 최신순으로 온다(공식 탭 목록과 같은 순서)
            val recent = series.sortedByDescending { it.seriesDate }.take(RECENT_SERIES_COUNT).map { s ->
                val list = bySeries[s.seriesNm].orEmpty()
                HomeSeries(
                    s,
                    gotten = list.count { it.status == GoodsStatus.GOTTEN },
                    total = list.size,
                    hasFavorite = s.seriesNm in favSeries
                )
            }
            return favorites to recent
        }
    }
}
