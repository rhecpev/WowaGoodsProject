package com.example.wowagoodsproject.i18n

import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.component.GoodsStatus

/**
 * 데이터 업데이트가 남기는 기록(변경된 굿즈 설명·소식 설명·업데이트 이력)의 한 줄.
 *
 * 예전에는 업데이트할 때의 언어로 문장을 만들어 저장해서, 나중에 언어를 바꿔도 기록은 그때 언어로 남았다.
 * 이제는 문장 대신 "무엇이 어떻게 바뀌었는지"(종류·항목·한글 원래 값)를 표시 글자([MARK]) 뒤에 저장하고,
 * 화면에 보일 때 [render] 로 지금 언어의 문장을 만든다. 표시 글자가 없는 줄은 예전 기록이라 그대로 보인다.
 */
object ChangeText {
    private const val MARK = '\u0001'
    private const val SEP = '\u0002'

    /** 바뀐 항목. 값은 한글 원래 값으로 저장하고 보일 때 번역한다. */
    enum class Field { SERIES, CHARA, CATEGORY, PRICE, MEMO, DATE, RAW }

    /** 업데이트 이력 줄의 종류 */
    enum class Log(val res: Int) {
        CHARA_ADDED(R.string.update_log_chara_added),
        CHARA_URL(R.string.update_log_chara_url),
        CHARA_DELETED(R.string.update_log_chara_deleted),
        SERIES_ADDED(R.string.update_log_series_added),
        SERIES_URL(R.string.update_log_series_url),
        SERIES_CHARAS(R.string.update_log_series_charas),
        SERIES_DELETED(R.string.update_log_series_deleted),
        GOODS_CHANGED(R.string.update_log_goods_changed),
        GOODS_ADDED(R.string.update_log_goods_added),
        GOODS_DELETED(R.string.update_log_goods_deleted)
    }

    private fun enc(kind: String, vararg args: String) = buildString {
        append(MARK).append(kind)
        args.forEach { append(SEP).append(it.replace(SEP, ' ').replace('\n', ' ')) }
    }

    /** "항목: 예전 → 새" */
    fun change(field: Field, old: String, new: String) = enc("change", field.name, old, new)

    /** "예전 → 새" (이력의 들여쓴 줄. 항목 이름 없이) */
    fun arrow(field: Field, old: String, new: String) = enc("arrow", field.name, old, new)

    /** (상태) 상태는 그대로 유지됩니다 */
    fun kept(status: String) = enc("kept", status)

    /** (상태) 굿즈가 원본 데이터에서 삭제되었습니다 */
    fun removed(status: String) = enc("removed", status)

    /** (상태) 상태가 초기화되었습니다 */
    fun reset(status: String) = enc("reset", status)

    /** 새 구성품이 생겨 세트가 보유에서 미보유로 바뀌었습니다 */
    val setOpened: String get() = enc("setOpened")

    /** 세트에서 아직 없는 구성품 한 줄(캐릭터 · 카테고리) */
    fun setMissing(chara: String, category: String) = enc("setMissing", chara, category)

    /** 굿즈 정보가 변경되었습니다 */
    val info: String get() = enc("info")

    /** 이력의 캐릭터·시리즈 줄. [name] 은 한글 이름 */
    fun logName(kind: Log, field: Field, name: String) = enc("logName", kind.name, field.name, name)

    /** 이력의 굿즈 줄(시리즈 - 캐릭터 - 카테고리 - 가격). 값은 한글 원래 값 */
    fun logGoods(kind: Log, series: String, chara: String, category: String, price: String) =
        enc("logGoods", kind.name, series, chara, category, price)

    /** 저장된 한 줄을 지금 언어로. 앞의 들여쓰기는 그대로 둔다. 예전(문장으로 저장된) 줄은 그대로. */
    fun render(line: String): String {
        val indent = line.takeWhile { it == ' ' }
        val body = line.substring(indent.length)
        if (!body.startsWith(MARK)) return line
        val parts = body.substring(1).split(SEP)
        val a = parts.drop(1)
        val text = runCatching {
            when (parts[0]) {
                "change" -> {
                    val f = Field.valueOf(a[0])
                    tr(R.string.update_change_line, label(f), value(f, a[1]), value(f, a[2]))
                }
                "arrow" -> {
                    val f = Field.valueOf(a[0])
                    "${value(f, a[1])} → ${value(f, a[2])}"
                }
                // img·imgLabel 은 이제 남기지 않지만, 이미 저장된 기록을 보여 주려고 둔다.
                "img" -> tr(R.string.update_image_changed)
                "imgLabel" -> tr(R.string.update_label_image_changed, status(a[0]))
                "kept" -> tr(R.string.update_label_status_kept, status(a[0]))
                "removed" -> tr(R.string.update_label_removed, status(a[0]))
                "reset" -> tr(R.string.update_label_status_reset, status(a[0]))
                "setOpened" -> tr(R.string.update_set_opened)
                "setMissing" -> listOf(DataTr.chara(a[0]), DataTr.category(a[1])).filter { it.isNotBlank() }.joinToString(" · ")
                "info" -> tr(R.string.update_goods_info_changed)
                "logName" -> tr(Log.valueOf(a[0]).res, value(Field.valueOf(a[1]), a[2]))
                "logGoods" -> tr(
                    Log.valueOf(a[0]).res,
                    "${DataTr.series(a[1])} - ${DataTr.chara(a[2])} - ${DataTr.category(a[3])} - ${DataTr.price(a[4])}"
                )
                else -> null
            }
        }.getOrNull()
        // 모르는 형식이면 표시 글자만 빼고 값들을 그대로 보인다.
        return indent + (text ?: a.joinToString(" "))
    }

    private fun label(f: Field) = when (f) {
        Field.SERIES -> tr(R.string.common_series)
        Field.CHARA -> tr(R.string.common_character)
        Field.CATEGORY -> tr(R.string.common_category)
        Field.PRICE -> tr(R.string.common_price)
        Field.MEMO -> tr(R.string.common_memo)
        Field.DATE -> tr(R.string.common_release_date)
        Field.RAW -> ""
    }

    private fun value(f: Field, v: String): String {
        if (v.isBlank()) return tr(R.string.common_none)
        return when (f) {
            Field.SERIES -> DataTr.series(v)
            Field.CHARA -> DataTr.chara(v)
            Field.CATEGORY -> DataTr.category(v)
            Field.PRICE -> DataTr.price(v)
            Field.MEMO -> DataTr.memo(v)
            Field.DATE, Field.RAW -> v
        }
    }

    private fun status(s: String) = when (s) {
        GoodsStatus.PENDING.name -> tr(R.string.update_status_pending)
        com.example.wowagoodsproject.component.LEGACY_WISH_STATUS -> tr(R.string.update_status_wish)
        else -> tr(R.string.update_status_gotten)
    }
}
