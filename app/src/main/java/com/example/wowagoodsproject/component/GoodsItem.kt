package com.example.wowagoodsproject.component

import androidx.compose.ui.unit.dp
import java.net.URI

interface GoodsItem {
    val imgPath: String
    val series: String
    val chara: String
    val category: String
    val price: String
    val isGotten: Boolean
    val status: GoodsStatus
    val memo: String

    /** 구매예정 굿즈에 적어 두는 구매일. "yyyy-MM-dd", 안 정했으면 빈 문자열. */
    val purchaseDate: String

    /** 구매예정 굿즈를 살 곳. 안 정했으면 빈 문자열. */
    val purchaseStore: String

    /** 구매예정 굿즈를 받을 예정일. "yyyy-MM-dd", 안 정했으면 빈 문자열. */
    val receiveDate: String

    /** 보유/구매예정 수량. 기본 1개. */
    val quantity: Int

    /** 구매예정 굿즈의 배송 시작일. "yyyy-MM-dd", 배송 전이면 빈 문자열. 추가 구매 중인 보유 굿즈도 쓴다. */
    val shippingDate: String

    /**
     * 추가 구매(3.6): 이미 보유한 굿즈를 더 사기로 한 수량. 0 이면 추가 구매 없음.
     * 0 보다 크면 그 굿즈는 보유인 채로 구매예정 목록·달력·알림에도 나오고, 구매 정보 칸(구입처·구매일·수령일·배송)은 추가분 것이다.
     * 받으면 보유 수량에 더해지고 0 으로 돌아간다.
     */
    val extraQuantity: Int get() = 0

    /**
     * 고른 언어로 미리 넣어 둔 표시·검색용 값(공식 굿즈만, DB 11). 데이터 업데이트·언어 변경 때
     * 데이터 저장소의 굿즈 번역(i18n/goods_<언어>.json)에서 채운다. 비어 있으면(한국어, 아직 못 받음) 원래 값을 보여 준다.
     * 원래 칸(category·memo·price)은 한글 이름표로 남아 세트 판정·필터·변경 감지·백업에 쓰인다.
     */
    val categoryTr: String get() = ""
    val memoTr: String get() = ""
    val priceTr: String get() = ""
    /** 고른 언어로 미리 만들어 둔 검색용 글([com.example.wowagoodsproject.i18n.SearchText]). 비어 있으면 검색할 때 만든다. */
    val searchText: String get() = ""

    /**
     * 위시(찜) 표시(3.6). 상태와 따로 켜고 끄는 하트라 보유·구매예정 굿즈에도 남아 있을 수 있다.
     * 위시 모아 보기·위시 필터는 이 값만 본다.
     */
    val isWish: Boolean get() = false

    /**
     * 수집제외 표시(3.6). 미보유 굿즈에만 켤 수 있고, 상태가 미보유에서 바뀌면 풀린다([withStatus] 들).
     * 켜져 있으면 수집률의 분모·분자에서 빠지고 목록에서 흐리게 보인다. 위시와 함께 켜지지 않는다.
     */
    val isExcluded: Boolean get() = false
}

/** 보유 중이면서 추가로 살 예정인 굿즈 */
val GoodsItem.hasExtraPurchase: Boolean get() = status == GoodsStatus.GOTTEN && extraQuantity > 0

/** 구매예정 목록·달력·알림에 나올 굿즈: 구매예정이거나 추가 구매 중인 보유 굿즈 */
val GoodsItem.isPendingPurchase: Boolean get() = status == GoodsStatus.PENDING || hasExtraPurchase

/** 구매예정 굿즈에 적어 두는 구매 정보 묶음. 빈 문자열은 '미정'이다. */
data class PurchaseInfo(
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    val receiveDate: String = ""
)

val GoodsItem.purchaseInfo
    get() = PurchaseInfo(purchaseStore = purchaseStore, purchaseDate = purchaseDate, receiveDate = receiveDate)

/** 굿즈 한 개에 적을 수 있는 가장 큰 수량(보유·구매예정·추가 구매) */
const val MAX_GOODS_QUANTITY = 99

const val CATEGORY_SET = "세트"
const val CATEGORY_COMPONENT = "구성품"

/**
 * 굿즈 상태: 미보유 · 구매예정 · 보유.
 * 위시·수집제외는 상태가 아니라 따로 둔 표시다([GoodsItem.isWish]·[GoodsItem.isExcluded]).
 */
enum class GoodsStatus { GOTTEN, NOT_GOTTEN, PENDING }

/** 3.6 개발 중 잠깐 수집제외를 상태 값으로 적던 때의 문자열. DB 이전·백업 불러오기에서 '미보유 + 수집제외 표시'로 바꿔 읽는다. */
const val LEGACY_EXCLUDED_STATUS = "EXCLUDED"

/**
 * 3.6 개발 중 잠깐 위시를 상태 값으로 적던 때의 문자열. DB 이전·백업 불러오기에서 '미보유 + 위시 표시'로 바꿔 읽고,
 * 예전 '변경된 굿즈' 기록을 보여 줄 때만 쓴다.
 */
const val LEGACY_WISH_STATUS = "WISH"

/**
 * '변경된 굿즈' 기록에 남길 상태 문자열. 위시만 켜 둔 미보유 굿즈는 [LEGACY_WISH_STATUS] 로 적어
 * 기록 화면에 '위시'로 보이고, 되살릴 때 위시 표시를 다시 켠다.
 */
fun recordStatusOf(status: String, isWish: Boolean): String =
    if (isWish && goodsStatusOf(status) == GoodsStatus.NOT_GOTTEN) LEGACY_WISH_STATUS else status

/** 수집 대상인지(수집제외가 아니면). 수집률은 이것만 센다. */
val GoodsItem.isCollected: Boolean get() = !isExcluded

/** 목록·배지에 보일 상태: 수집제외면 [GottenStatus.EXCLUDED](흐리게), 아니면 상태 그대로 */
fun GoodsItem.displayStatus(): GottenStatus = if (isExcluded) GottenStatus.EXCLUDED else status.asGottenStatus()

/** DB·백업에 적힌 상태 문자열을 읽는다. 모르는 값이면 앱이 꺼지지 않게 미보유로 본다. */
fun goodsStatusOf(name: String?): GoodsStatus =
    GoodsStatus.entries.firstOrNull { it.name == name } ?: GoodsStatus.NOT_GOTTEN
/** 화면에 보일 상태(배지·색). PARTIAL(세트 일부 보유)·EXCLUDED(수집제외 표시)는 보이기 위한 값이다. */
enum class GottenStatus { GOTTEN, NOT_GOTTEN, PARTIAL, PENDING, EXCLUDED }

/** 한글 등 비 ASCII 문자가 섞인 이미지 URL을 Coil이 읽을 수 있게 인코딩한다. */
fun encodeGoodsImagePath(imgPath: String): String {
    if (!imgPath.startsWith("http")) return imgPath
    return try {
        URI(null, imgPath.removePrefix("https://"), null).toASCIIString()
            .let { "https://" + it.removePrefix("https:/") }
    } catch (e: Exception) {
        imgPath
    }
}


/**
 * 굿즈 카드 사진(그리드 칸 · 리스트 줄 공통). 두 보기가 같은 크기([LocalGoodsCardImagePx])로 사진을 읽어
 * 메모리 캐시를 같이 쓴다. 크기를 칸에 맞춰 따로 읽으면 보기를 바꾸는 순간 보이는 사진을 모두 다시 해독해 버벅인다.
 * 크기는 목록이 그리드 한 줄 개수로 정해 준다([ProvideGoodsCardImageSize]). 크기 단계가 바뀌어 새로 읽는 동안에는
 * 전에 읽어 둔 사진(메모리)을 그대로 보여 준다(빈 칸으로 깜빡이지 않게).
 */
@androidx.compose.runtime.Composable
fun rememberGoodsCardPainter(encodedPath: String): androidx.compose.ui.graphics.painter.Painter {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sizePx = LocalGoodsCardImagePx.current
    // 이 사진을 마지막으로 읽은 메모리 열쇠(다시 그릴 필요는 없어 상태가 아닌 그릇에 둔다)
    val lastKey = androidx.compose.runtime.remember(encodedPath) { arrayOfNulls<coil.memory.MemoryCache.Key>(1) }
    val request = androidx.compose.runtime.remember(encodedPath, sizePx) {
        if (encodedPath.isEmpty()) null
        else coil.request.ImageRequest.Builder(context)
            .data(encodedPath)
            .size(sizePx)
            .placeholderMemoryCacheKey(lastKey[0])
            .build()
    }
    return coil.compose.rememberAsyncImagePainter(
        model = request,
        onSuccess = { lastKey[0] = it.result.memoryCacheKey }
    )
}

/** 굿즈 카드 사진을 읽는 최소 크기(긴 변 px). 휴대폰 그리드 두 칸 너비 정도 */
const val GOODS_CARD_IMAGE_PX = 480

/** 카드 사진 크기 단계(px). 한 줄 개수를 조금 바꿔도 같은 단계면 다시 읽지 않는다. */
private val GOODS_CARD_IMAGE_STEPS = intArrayOf(GOODS_CARD_IMAGE_PX, 720, 1080, 1440)

/** 지금 목록의 카드 사진 크기(px). 목록 밖(확인 화면 등)은 [GOODS_CARD_IMAGE_PX] */
val LocalGoodsCardImagePx = androidx.compose.runtime.staticCompositionLocalOf { GOODS_CARD_IMAGE_PX }

/** 화면 너비 ÷ 그리드 한 줄 개수를 단계로 올린 크기. 리스트 보기도 같은 값을 써서 캐시를 같이 쓴다. */
internal fun goodsCardImagePx(screenWidthPx: Int, gridColumns: Int): Int {
    val need = screenWidthPx / gridColumns.coerceAtLeast(1)
    return GOODS_CARD_IMAGE_STEPS.firstOrNull { it >= need } ?: GOODS_CARD_IMAGE_STEPS.last()
}

/** 굿즈 목록(그리드·리스트)을 감싸 카드 사진 크기를 그리드 한 줄 개수에 맞춘다 */
@androidx.compose.runtime.Composable
fun ProvideGoodsCardImageSize(gridColumns: Int, content: @androidx.compose.runtime.Composable () -> Unit) {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val px = with(density) { configuration.screenWidthDp.dp.roundToPx() }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalGoodsCardImagePx provides goodsCardImagePx(px, gridColumns),
        content = content
    )
}
