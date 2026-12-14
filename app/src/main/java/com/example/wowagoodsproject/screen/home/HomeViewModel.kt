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

/** 홈의 선호 캐릭터 한 줄: 공식 굿즈(세트 묶음·수집 안 함 제외)를 상태별로 센다. */
data class HomeChara(
    val chara: CharaEntity,
    val gotten: Int,
    val pending: Int,
    /** 미보유(위시 포함) */
    val notGotten: Int
) {
    /** 수집률의 분모. 마이페이지·캐릭터별 탭의 수집 현황과 같은 기준 */
    val total: Int get() = gotten + pending + notGotten
}

/** 홈의 시리즈 카드 한 장 */
data class HomeSeries(
    val series: SeriesEntity,
    val gotten: Int,
    val total: Int,
    /** 선호 캐릭터 굿즈가 들어 있는 시리즈(사진 오른쪽 위 별표) */
    val hasFavorite: Boolean = false
)

/** 홈 화면: 선호 캐릭터 수집 현황 + 최신 시리즈(보유 굿즈 묶음은 마이페이지 뷰모델을 쓴다) */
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
                val built = build(charas, goods, series)
                // 마이페이지 수집 현황과 같은 기준(공식 + 2차창작 보유 굿즈)으로 색 순서를 정한다
                val order = favoriteColorOrder(
                    goods.filter { it.isGotten } + fan.filter { it.isGotten },
                    built.first.map { it.chara.charaNm }
                )
                Triple(built, order, charas)
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { (built, order, charas) ->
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

        fun build(
            charas: List<CharaEntity>,
            goods: List<GoodsEntity>,
            series: List<SeriesEntity>
        ): Pair<List<HomeChara>, List<HomeSeries>> {
            val counted = goods.filter { it.category != CATEGORY_SET && it.isCollected }
            // 캐릭터 → [보유, 구매예정, 미보유]
            val byChara = HashMap<String, IntArray>()
            counted.forEach { g ->
                val slot = when (g.status) {
                    GoodsStatus.GOTTEN -> 0
                    GoodsStatus.PENDING -> 1
                    else -> 2
                }
                g.chara.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { name ->
                    byChara.getOrPut(name) { IntArray(3) }[slot]++
                }
            }
            val favorites = charas.filter { it.charaIsFavorite }
                .sortedWith(compareBy<CharaEntity> { it.charaFavoriteOrder }.thenBy { it.charaNm })
                .map { c ->
                    val a = byChara[c.charaNm] ?: IntArray(3)
                    HomeChara(c, gotten = a[0], pending = a[1], notGotten = a[2])
                }
            val bySeries = counted.groupBy { it.goodsSeries }
            val favNames = favorites.map { it.chara.charaNm }.toSet()
            // 시리즈 표는 날짜 최신순으로 온다(공식 탭 목록과 같은 순서)
            val recent = series.sortedByDescending { it.seriesDate }.take(RECENT_SERIES_COUNT).map { s ->
                val list = bySeries[s.seriesNm].orEmpty()
                HomeSeries(
                    s,
                    gotten = list.count { it.status == GoodsStatus.GOTTEN },
                    total = list.size,
                    hasFavorite = favNames.isNotEmpty() && goods.any { g ->
                        g.goodsSeries == s.seriesNm && g.chara.split(",").any { it.trim() in favNames }
                    }
                )
            }
            return favorites to recent
        }
    }
}
