package com.example.wowagoodsproject

import com.example.wowagoodsproject.screen.mypage.isEntryLine
import org.junit.Assert.assertEquals
import org.junit.Test

class PatchEntryLineTest {
    @Test fun countsOnlyTopLevelEntries() {
        val mark = 1.toChar()
        val lines = listOf(
            "[굿즈 추가] 예전 문장",
            "${mark}logName${2.toChar()}CHARA_ADDED",
            "  ${mark}change${2.toChar()}PRICE",
            "    예전 들여 쓴 설명",
            "",
            "   "
        )
        assertEquals(2, lines.count { isEntryLine(it) })
    }
}
