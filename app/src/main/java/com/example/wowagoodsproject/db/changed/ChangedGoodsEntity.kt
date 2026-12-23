package com.example.wowagoodsproject.db.changed

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 보유 중이거나 구매 예정이던 굿즈가 데이터 업데이트로 바뀌었을 때의 기록. 마이페이지의 변경된 굿즈에 보여 준다.
 *
 * - 정보 변경([statusKept]): 굿즈 번호가 같아 가격·메모·이미지 등만 고쳤고, 상태는 그대로다.
 * - 대체·삭제: 굿즈가 원본에서 사라져 상태도 함께 사라졌다. 사라지기 직전의 정보를 남겨 두고,
 *   대체 항목이 있으면 그 굿즈에 상태를 되돌릴 수 있다.
 */
@Entity(tableName = "tb_changed_goods")
data class ChangedGoodsEntity(
    @PrimaryKey(autoGenerate = true)
    val changedId: Int = 0,
    val changedTime: Long = 0L,

    // 사라진 굿즈의 원래 정보
    val oldSeries: String = "",
    val oldChara: String = "",
    val oldCategory: String = "",
    val oldPrice: String = "",
    val oldMemo: String = "",
    val oldUrl: String = "",
    val oldStatus: String = "",

    // 대체된 굿즈의 키. 대체 항목을 못 찾았으면(완전 삭제) 모두 빈 값이다.
    val newSeries: String = "",
    val newChara: String = "",
    val newCategory: String = "",
    val newPrice: String = "",
    val newMemo: String = "",
    val newUrl: String = "",

    /** 무엇이 바뀌었는지. 여러 줄이면 개행으로 구분한다. */
    val changedDetail: String = "",

    /**
     * 사라지기 직전의 보유 수량. 보유였던 굿즈를 되돌릴 때 쓴다.
     * 구매예정(구매 정보·수량)은 [PurchaseHistErrorEntity] 에 따로 두었다(3.6, DB 5).
     */
    val oldQuantity: Int = 1,

    /** 사용자가 상태를 되돌렸는지 */
    val isRestored: Boolean = false,

    /** 같은 굿즈의 정보만 바뀌어 상태가 그대로 남았는지. 되돌릴 것이 없다. */
    val statusKept: Boolean = false,
    /** 바뀐 뒤 굿즈의 번호(goodsUid). 0 이면 내용(new* 칸)으로 찾는다. */
    val newUid: Int = 0,
    /** 변경된 굿즈 화면에서 다이얼로그를 열어 이 굿즈의 상태·수량 등을 고쳤는지(확인 표시) */
    val isChecked: Boolean = false,
    /** 사라진 굿즈의 번호(goodsUid, 3.6). 받은 기록을 연결한 굿즈로 옮길 때 쓴다. 0 이면 모른다(옛 기록). */
    val oldUid: Int = 0,
    /** 사라지기 직전에 위시였는지(3.9). 구매예정이면서 위시인 굿즈는 [oldStatus] 만으로 알 수 없다. */
    val oldIsWish: Boolean = false
) {
    /** 대체 항목이 있어야 그 굿즈로 상태를 되돌릴 수 있다. */
    val canRestore: Boolean get() = canConnect && newSeries.isNotEmpty()

    /** 사라진 굿즈의 상태·구매예정을 다른 굿즈(대체 항목이나 사용자가 고른 굿즈)에 옮길 수 있는지 */
    val canConnect: Boolean get() = !isRestored && !statusKept

    /** 원본에서 완전히 사라져 옮겨 갈 굿즈가 없는 기록 */
    val isDeleted: Boolean get() = newSeries.isEmpty()

    /** 설명 줄(지금 언어). 저장된 값은 ChangeText 형식이거나 예전 문장이다. */
    val detailLines: List<String> get() = changedDetail.split("\n").filter { it.isNotBlank() }
        .map(com.example.wowagoodsproject.i18n.ChangeText::render)
}

/**
 * hist_error: 원본에서 사라지거나 번호가 바뀐 굿즈에 걸려 있던 구매 한 건(3.6).
 * 굿즈 정보는 [ChangedGoodsEntity] 에서 조인해 읽고 여기는 구매 정보만 둔다.
 * 사용자가 변경된 굿즈 화면에서 다른 굿즈에 연결하면 그 굿즈의 구매예정(받은 것은 받은 기록)으로 옮기고 지운다.
 * 기록을 지우면 함께 지워진다.
 */
@Entity(
    tableName = "tb_purchase_hist_error",
    indices = [Index("changedId")],
    foreignKeys = [ForeignKey(
        entity = ChangedGoodsEntity::class,
        parentColumns = ["changedId"],
        childColumns = ["changedId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class PurchaseHistErrorEntity(
    @PrimaryKey(autoGenerate = true)
    val errorId: Int = 0,
    val changedId: Int = 0,
    val purchaseStore: String = "",
    val purchaseDate: String = "",
    val receiveDate: String = "",
    val shippingDate: String = "",
    val quantity: Int = 1,
    /** 이미 받은 구매(3.6 전 기록의 보유 굿즈 구매 정보). 연결하면 받은 기록으로 간다. */
    val isReceived: Boolean = false
)
