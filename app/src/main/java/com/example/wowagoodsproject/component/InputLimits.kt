package com.example.wowagoodsproject.component

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

/**
 * 사용자가 적는 칸의 최대 글자 수(입력 칸). 백업 불러오기는 자르지 않는다([clipImported]).
 * 공식 데이터와 그 번역(가장 긴 영어 기준: 시리즈 39자, 카테고리 19자, 메모 32자, 캐릭터 이름 18자, 가격 28자)보다 넉넉하게 잡았다.
 */
object InputLimits {
    const val SERIES = 50
    const val CATEGORY = 30
    /** 캐릭터 한 명의 이름(굿즈의 캐릭터 칸 전체는 여러 명이라 제한하지 않는다) */
    const val CHARA = 30
    const val MEMO = 200
    const val PRICE = 40
    const val STORE = 50
    /** 배신 장르 이름 */
    const val GENRE = 50
}

/** 칸이 [max] 자에 닿았을 때 칸 아래에 띄울 안내("50자 제한입니다"). 아직 덜 찼으면 null */
@androidx.compose.runtime.Composable
fun limitNotice(value: String, max: Int): String? =
    if (max != Int.MAX_VALUE && value.length >= max) com.example.wowagoodsproject.i18n.tr(com.example.wowagoodsproject.R.string.input_max_length, max) else null

/** 검색 칸 등 안내 자리가 없는 칸 바로 아래에 붙이는 글자 수 안내 */
@androidx.compose.runtime.Composable
fun LimitNotice(value: String, max: Int) {
    val text = limitNotice(value, max) ?: return
    androidx.compose.material3.Text(
        text,
        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
        modifier = androidx.compose.ui.Modifier.padding(start = 4.dp, top = 6.dp)
    )
}

/** [max] 자까지만 남긴다. 이모지처럼 두 칸짜리 글자가 반으로 잘리지 않게 한다. */
fun clipText(text: String, max: Int): String {
    if (text.length <= max) return text
    val end = if (max > 0 && Character.isHighSurrogate(text[max - 1])) max - 1 else max
    return text.substring(0, end)
}

/**
 * 입력 칸에서 새로 친 글을 [max] 자로 막는다. 이미 더 길게 저장돼 있던 값(제한이 생기기 전 데이터)은
 * 고친다고 잘라내지 않고, 그 길이보다 늘어나지만 않게 한다.
 */
fun limitTyped(new: String, old: String, max: Int): String = clipText(new, maxOf(max, old.length))

/** [limitTyped] 의 커서 위치까지 다루는 칸 판 */
fun TextFieldValue.limitTyped(old: String, max: Int): TextFieldValue {
    val clipped = limitTyped(text, old, max)
    if (clipped.length == text.length) return this
    return TextFieldValue(clipped, TextRange(minOf(selection.end, clipped.length)))
}

/**
 * 백업에서 읽은 값. 입력 칸 제한보다 길어도 사용자 데이터라 그대로 두고(예전에 길게 적은 메모 등),
 * 한 칸이 지나치게 길어 DB 한 줄을 못 읽게 되는 것만 막는다(망가진·조작된 파일).
 */
fun clipImported(text: String): String = clipText(text, IMPORT_MAX_LENGTH)

/** 백업 한 칸의 최대 글자 수. 입력 칸 제한(최대 200자)보다 훨씬 넉넉하다. */
const val IMPORT_MAX_LENGTH = 5000
