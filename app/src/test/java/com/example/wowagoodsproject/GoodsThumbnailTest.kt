package com.example.wowagoodsproject

import coil.size.Dimension
import coil.size.Size
import com.example.wowagoodsproject.component.THUMB_MAX_SIDE
import com.example.wowagoodsproject.component.encodeGoodsImagePath
import com.example.wowagoodsproject.component.fitsThumbnail
import com.example.wowagoodsproject.component.goodsThumbnailUrl
import com.example.wowagoodsproject.component.thumbTooSmall
import coil.size.Scale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoodsThumbnailTest {

    private val base = "https://raw.githubusercontent.com/rhecpev/wuwa-goods-data/refs/heads/main/"

    @Test
    fun `굿즈 사진은 thumb 폴더의 webp 로 바뀐다`() {
        assertEquals(
            base + "thumb/1.0버전_중국_2024-07-04/goods/금희_인형_59위안_단품.webp",
            goodsThumbnailUrl(base + "picture/1.0버전_중국_2024-07-04/goods/금희_인형_59위안_단품.png")
        )
        assertEquals(
            base + "thumb/1.0버전_중국_2024-07-04/mainTheme.webp",
            goodsThumbnailUrl(base + "picture/1.0버전_중국_2024-07-04/mainTheme.webp")
        )
    }

    @Test
    fun `인코딩한 주소도 그대로 바뀐다`() {
        val encoded = encodeGoodsImagePath(base + "picture/1.0버전_중국_2024-07-04/goods/금희,치샤_캔뱃지_150NT.png")
        assertEquals(
            encodeGoodsImagePath(base + "thumb/1.0버전_중국_2024-07-04/goods/금희,치샤_캔뱃지_150NT.webp"),
            goodsThumbnailUrl(encoded)
        )
    }

    @Test
    fun `저장소 사진이 아니면 바꾸지 않는다`() {
        assertNull(goodsThumbnailUrl(base + "character/금희.png"))
        assertNull(goodsThumbnailUrl("https://example.com/picture/a.png"))
        assertNull(goodsThumbnailUrl("/data/user/0/app/files/fan_1.webp"))
        assertNull(goodsThumbnailUrl(base + "picture/폴더.이름/확장자없음"))
    }

    @Test
    fun `작게 그릴 때만 썸네일을 쓴다`() {
        assertTrue(fitsThumbnail(Size(480, 480)))
        assertTrue(fitsThumbnail(Size(THUMB_MAX_SIDE, THUMB_MAX_SIDE)))
        assertTrue(fitsThumbnail(Size(Dimension(600), Dimension.Undefined)))
        assertFalse(fitsThumbnail(Size(1080, 1080)))
        assertFalse(fitsThumbnail(Size(600, 1200)))
        assertFalse(fitsThumbnail(Size.ORIGINAL))
    }

    @Test
    fun `썸네일을 크게 늘여야 하면 원본을 쓴다`() {
        // 세로로 긴 사진(360x720 썸네일)을 700x700 칸에 꽉 채우면 가로를 2배 가까이 늘여야 한다
        assertTrue(thumbTooSmall(360, 720, Size(700, 700), Scale.FILL))
        // 같은 칸에 맞추기(Fit)면 세로가 칸에 닿으므로 썸네일로 충분하다
        assertFalse(thumbTooSmall(360, 720, Size(700, 700), Scale.FIT))
        // 폰 그리드 칸(300x300)이면 꽉 채워도 충분하다
        assertFalse(thumbTooSmall(360, 720, Size(300, 300), Scale.FILL))
        // 조금(1.25배 이하) 늘리는 것은 그대로 쓴다
        assertFalse(thumbTooSmall(600, 600, Size(720, 720), Scale.FILL))
        // 한쪽 크기만 정해진 칸
        assertTrue(thumbTooSmall(200, 400, Size(Dimension.Pixels(500), Dimension.Undefined), Scale.FIT))
        assertFalse(thumbTooSmall(450, 900, Size(Dimension.Pixels(500), Dimension.Undefined), Scale.FIT))
    }

    @Test
    fun `자정까지 남은 시간`() {
        val now = java.util.Calendar.getInstance().apply { set(2026, 11, 3, 23, 59, 0); set(java.util.Calendar.MILLISECOND, 0) }
        assertEquals(62_000L, com.example.wowagoodsproject.screen.mypage.millisUntilNextDay(now))
        // 해가 바뀌는 날
        now.set(2026, 11, 31, 12, 0, 0)
        assertEquals(12 * 3_600_000L + 2_000L, com.example.wowagoodsproject.screen.mypage.millisUntilNextDay(now))
    }
}
