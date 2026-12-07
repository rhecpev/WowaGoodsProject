package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.InputLimits
import com.example.wowagoodsproject.component.clipImported
import com.example.wowagoodsproject.component.IMPORT_MAX_LENGTH
import com.example.wowagoodsproject.component.clipText
import com.example.wowagoodsproject.component.limitTyped
import org.junit.Assert.assertEquals
import org.junit.Test

class InputLimitsTest {
    @Test fun 제한보다_길면_자른다() {
        assertEquals("가".repeat(50), clipText("가".repeat(60), InputLimits.SERIES))
        assertEquals("짧음", clipText("짧음", InputLimits.SERIES))
    }

    @Test fun 이모지가_반으로_잘리지_않는다() {
        val s = "a".repeat(29) + "😀"
        assertEquals("a".repeat(29), clipText(s, 30))
    }

    @Test fun 새로_칠_때는_막고_예전의_긴_값은_고쳐도_잘라내지_않는다() {
        assertEquals("1".repeat(200), limitTyped("1".repeat(201), "1".repeat(200), InputLimits.MEMO))
        val old = "x".repeat(250)
        assertEquals(old.dropLast(1), limitTyped(old.dropLast(1), old, InputLimits.MEMO))
        assertEquals(old, limitTyped(old + "y", old, InputLimits.MEMO))
    }

    @Test fun 백업은_입력_제한보다_길어도_그대로_두고_지나치게_긴_것만_자른다() {
        val memo = "메".repeat(300)
        assertEquals(memo, clipImported(memo))
        assertEquals(IMPORT_MAX_LENGTH, clipImported("x".repeat(IMPORT_MAX_LENGTH + 10)).length)
    }
}
