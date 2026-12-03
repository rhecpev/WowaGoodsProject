package com.example.wowagoodsproject.component

import android.graphics.drawable.BitmapDrawable
import coil.intercept.Interceptor
import coil.memory.MemoryCache
import coil.network.HttpException
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Dimension
import coil.size.Scale
import coil.size.Size
import java.util.concurrent.ConcurrentHashMap

/**
 * 굿즈 데이터 저장소의 사진을 작게 그릴 때는 목록용 썸네일(thumb/)로 받는다.
 *
 * 저장소에는 사진마다 긴 변 [THUMB_MAX_SIDE]px 이하 WebP 썸네일이 같은 경로에 있다(wuwa-goods-data/thumbs.py).
 *   …/main/picture/시리즈/goods/굿즈.png → …/main/thumb/시리즈/goods/굿즈.webp
 * 원본은 수 MB 짜리도 있어서, 카드·목록까지 원본을 받으면 처음 열 때 느리고 사진 캐시도 금방 찬다.
 *
 * - 그릴 크기(가로·세로 중 정해진 것)가 모두 [THUMB_MAX_SIDE] 이하일 때만 썸네일을 쓴다. 크게 보기 등은 원본 그대로.
 * - 썸네일을 못 받으면(아직 안 올라간 사진 등) 원본으로 다시 받는다. 저장소에 없던(404) 썸네일은 앱이 켜져 있는 동안
 *   기억해 두고 다음부터 바로 원본을 받는다(Coil 은 실패를 캐시하지 않아 그리지 않으면 매번 헛걸음을 한다).
 * - 썸네일이 칸보다 작아 크게 늘여 그려야 하면(세로로 긴 사진을 정사각형 칸에 꽉 채울 때 등) 원본을 받는다.
 * 앱 전체 이미지 로더에 끼워 두므로 사진을 그리는 곳마다 따로 고칠 필요가 없다.
 */
class GoodsThumbnailInterceptor : Interceptor {

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val url = (request.data as? String) ?: (request.data as? android.net.Uri)?.toString()
        val thumb = url
            ?.takeIf { request.parameters.value<Boolean>(PARAM_ORIGINAL) != true && fitsThumbnail(chain.size) }
            ?.let(::goodsThumbnailUrl)
            ?.takeIf { it !in missingThumbs }
            ?: return chain.proceed(request)

        val result = chain.proceed(request.newBuilder().data(thumb).build())
        if (result is ErrorResult) {
            // 저장소에 아직 없는 썸네일만 기억한다(인터넷이 끊긴 것 같은 일시적인 실패는 다음에 다시 시도).
            if ((result.throwable as? HttpException)?.response?.code == 404) missingThumbs += thumb
            return chain.proceed(request)
        }
        if (result is SuccessResult && thumbTooSmall(result, chain.size, request.scale)) return chain.proceed(request)
        return result
    }

    companion object {
        /** 저장소에 없던 썸네일 주소. 앱을 다시 켜면 비워져 다시 시도한다(그사이 올라왔을 수 있음). */
        private val missingThumbs: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }
}

/** 썸네일을 이만큼보다 더 늘여 그려야 하면 원본을 쓴다(조금 늘리는 것은 눈에 띄지 않는다). */
private const val MAX_UPSCALE = 1.25f

/**
 * 받은 썸네일이 그릴 칸보다 너무 작은지. 꽉 채우기(Crop·FILL)는 가로·세로 둘 다 칸을 덮어야 하고,
 * 맞추기(Fit·FIT)는 한쪽만 칸에 닿으면 된다. 크기를 모르는 쪽은 따지지 않는다.
 */
internal fun thumbTooSmall(result: SuccessResult, size: Size, scale: Scale): Boolean {
    val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return false
    return thumbTooSmall(bitmap.width, bitmap.height, size, scale)
}

internal fun thumbTooSmall(width: Int, height: Int, size: Size, scale: Scale): Boolean {
    if (width <= 0 || height <= 0) return false
    val targetW = (size.width as? Dimension.Pixels)?.px
    val targetH = (size.height as? Dimension.Pixels)?.px
    val shortW = targetW != null && width * MAX_UPSCALE < targetW
    val shortH = targetH != null && height * MAX_UPSCALE < targetH
    return when (scale) {
        Scale.FILL -> shortW || shortH
        Scale.FIT -> (targetW == null || shortW) && (targetH == null || shortH) && (targetW != null || targetH != null)
    }
}

/**
 * 원본을 받는 동안 먼저 보여 줄 사진의 메모리 열쇠. 목록이 썸네일로 받아 두었으면 그것, 아니면(칸이 커서 원본을 받았으면) 원본 주소.
 */
fun goodsPlaceholderKey(context: android.content.Context, url: String): MemoryCache.Key {
    val thumbKey = goodsThumbnailUrl(url)?.let { MemoryCache.Key(it) }
    val cache = coil.Coil.imageLoader(context).memoryCache
    return thumbKey?.takeIf { cache?.get(it) != null } ?: MemoryCache.Key(url)
}

/** 썸네일 긴 변(px). wuwa-goods-data/thumbs.py 의 MAX_SIDE 와 같아야 한다. */
const val THUMB_MAX_SIDE = 720

/** 이 값이 true 인 요청은 그릴 크기와 상관없이 원본을 받는다(확대 보기) */
private const val PARAM_ORIGINAL = "goods_original"

/**
 * 썸네일 없이 원본으로 받는 요청. 크기는 그대로 그릴 크기에 맞춰 줄여 읽는다(아주 큰 배너도 메모리에 통째로 올리지 않게).
 * [model] 이 이미 요청이거나 비어 있으면 그대로 돌려준다.
 */
fun originalImageRequest(context: android.content.Context, model: Any?): Any? {
    if (model == null || model is coil.request.ImageRequest) return model
    return coil.request.ImageRequest.Builder(context)
        .data(model)
        .setParameter(PARAM_ORIGINAL, true, memoryCacheKey = null)
        .apply {
            // 원본(수 MB)을 받는 동안 빈 화면 대신 목록에 떠 있던 사진을 먼저 보여 준다.
            (model as? String)?.takeIf { it.startsWith("http") }?.let { placeholderMemoryCacheKey(goodsPlaceholderKey(context, it)) }
        }
        .build()
}

private const val DATA_RAW_PREFIX = "https://raw.githubusercontent.com/rhecpev/wuwa-goods-data/refs/heads/main/"
private const val PICTURE_PREFIX = DATA_RAW_PREFIX + "picture/"
private const val THUMB_PREFIX = DATA_RAW_PREFIX + "thumb/"

/** 그릴 크기가 썸네일로 충분한지. 크기를 모르면(원본 크기 요청 등) 원본을 쓴다. */
internal fun fitsThumbnail(size: Size): Boolean {
    val sides = listOf(size.width, size.height).filterIsInstance<Dimension.Pixels>().map { it.px }
    return sides.isNotEmpty() && sides.all { it <= THUMB_MAX_SIDE }
}

/** 굿즈 데이터 저장소 사진 주소 → 썸네일 주소. 저장소 사진이 아니면 null */
internal fun goodsThumbnailUrl(url: String): String? {
    if (!url.startsWith(PICTURE_PREFIX)) return null
    val rest = url.substring(PICTURE_PREFIX.length).substringBefore('?').substringBefore('#')
    val slash = rest.lastIndexOf('/')
    val dot = rest.lastIndexOf('.')
    if (rest.isEmpty() || dot <= slash) return null
    return THUMB_PREFIX + rest.substring(0, dot) + ".webp"
}
