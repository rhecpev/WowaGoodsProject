package com.example.wowagoodsproject

import kotlinx.coroutines.flow.first

import com.example.wowagoodsproject.i18n.tr

import com.example.wowagoodsproject.i18n.DataTr

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.wowagoodsproject.component.CATEGORY_SET
import com.example.wowagoodsproject.component.GoodsItem
import com.example.wowagoodsproject.component.GoodsStatus
import com.example.wowagoodsproject.db.betray.BetrayGoodsEntity
import com.example.wowagoodsproject.db.fan.FanGoodsEntity
import com.example.wowagoodsproject.db.official.GoodsEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

/**
 * 구매예정 굿즈 알림.
 * - 수령예정일이 지났는데 아직 구매예정인 굿즈: 지난 지 1, 4, 7, 10…일째(3일마다) 알린다.
 * - 배송을 시작한 지 일주일이 지났는데 아직 구매예정인 굿즈: 7, 10, 13…일째(3일마다) 알린다.
 * 매일 오전 5시에 [PendingGoodsWorker] 가 확인한다([DailySchedule]). 알림의 "이 굿즈 알림 받지 않기" 를 누르면
 * 그 굿즈의 그 알림만 더 이상 오지 않는다(날짜를 바꾸면 다시 온다).
 */
object PendingGoodsNotifier {

    internal const val CHANNEL_ID = "receive_overdue"
    private const val PREFS = "receive_overdue"

    /** "알림키|회차" 목록. 회차는 지금까지 알린 가장 늦은 3일 묶음 번호. */
    private const val KEY_NOTIFIED_SLOTS = "notified_slots"

    /** 예전(한 번만 알리던) 기록. 쓰지 않으므로 지운다. */
    private const val LEGACY_KEY_NOTIFIED = "notified_keys"

    /** 사용자가 알림에서 끈 알림키 목록 */
    private const val KEY_MUTED = "muted_keys"

    /** 배송 시작 후 이 날수가 지나도 구매예정이면 알린다. */
    private const val SHIPPING_ALERT_DAYS = 7

    /** 처음 알린 뒤 이 날수마다 다시 알린다. */
    private const val REPEAT_DAYS = 3

    private const val DAY_MILLIS = 24L * 60 * 60 * 1000

    internal const val ACTION_MUTE = "com.example.wowagoodsproject.action.MUTE_PENDING_ALERT"
    internal const val EXTRA_ALERT_KEY = "alert_key"
    internal const val EXTRA_NOTIFICATION_ID = "notification_id"

    private enum class Kind(val keyPrefix: String, val idOffset: Int) {
        RECEIVE("r", 0),
        SHIPPING("s", 2_000_000)
    }

    /** 공식/2차창작/배신 굿즈 id 가 겹쳐도 알림이 서로 덮지 않도록 이만큼 띄운다. */
    private const val FAN_ID_OFFSET = 1_000_000
    private const val BETRAY_ID_OFFSET = 4_000_000
    /** 번호를 받기 전의 공식 굿즈(임시 음수 번호)는 다른 종류와 겹치지 않게 이 칸을 쓴다. */
    private const val UNNUMBERED_ID_OFFSET = 8_000_000

    /**
     * @param slot 몇 번째 알림 차례인지. 같은 알림키에서 이 값이 커졌을 때만 다시 알린다.
     */
    private class Alert(val kind: Kind, val goods: GoodsItem, val slot: Int, val genreName: String = "") {
        val target = goods.target()

        private val type: String
        private val id: Int
        private val typeOffset: Int
        init {
            when (target) {
                is OpenTarget.BetrayGoods -> { type = "b"; id = target.id; typeOffset = BETRAY_ID_OFFSET }
                is OpenTarget.Goods -> { type = if (target.isFan) "f" else "o"; id = target.id; typeOffset = if (target.isFan) FAN_ID_OFFSET else 0 }
                else -> { type = "o"; id = 0; typeOffset = 0 }
            }
        }

        /** 알림 번호에 쓰는 굿즈 번호. 공식 굿즈의 임시 음수 번호는 따로 둔 칸으로 옮긴다. */
        private val idPart: Int = if (type == "o" && id < 0) UNNUMBERED_ID_OFFSET - id else typeOffset + id

        /** 굿즈·알림 종류·날짜가 같으면 같은 알림이다. 날짜가 바뀌면 새 알림으로 본다. */
        private val purchaseId = when (goods) {
            is GoodsEntity -> goods.goodsPurchaseId
            is FanGoodsEntity -> goods.fanGoodsPurchaseId
            is BetrayGoodsEntity -> goods.goodsPurchaseId
            else -> 0
        }
        val legacyKey = "${kind.keyPrefix}:$type:$id:" +
                (if (kind == Kind.RECEIVE) goods.receiveDate else goods.shippingDate)
        val key = "$legacyKey:$purchaseId"

        val notificationId = if (purchaseId == 0) kind.idOffset + idPart
            else Int.MIN_VALUE or (purchaseId shl 3) or ("ofb".indexOf(type) shl 1) or kind.ordinal
    }

    private fun dateFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.KOREA)

    private fun dateString(daysAgo: Int = 0): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
        return dateFormat().format(cal.time)
    }

    /** [date] 부터 오늘까지 며칠이 지났는지. 형식이 잘못됐으면 null. */
    private fun daysSince(date: String): Long? {
        val then = runCatching { dateFormat().parse(date) }.getOrNull() ?: return null
        val today = dateFormat().parse(dateString()) ?: return null
        // 서머타임이 있는 지역에서도 하루 단위로 맞도록 반올림한다.
        return ((today.time - then.time).toDouble() / DAY_MILLIS).roundToLong()
    }

    /** 구매예정 굿즈(세트 굿즈 제외)와 추가 구매 중인 보유 굿즈. 배신 굿즈도 함께 본다. */
    private suspend fun pendingGoods(): List<GoodsItem> {
        val official = App.database.goodsDao().pendingOrdersFlow().first().filter { it.goodsCategory != CATEGORY_SET }
        val fan = App.fanDatabase.fanGoodsDao().pendingOrdersFlow().first()
        val betray = App.betrayDatabase.betrayDao().pendingOrdersFlow().first()
        return official + fan + betray
    }

    private suspend fun findAlerts(): List<Alert> {
        val genreNames = App.betrayDatabase.betrayDao().genres().associate { it.genreId to it.genreNm }
        return pendingGoods().flatMap { goods -> alertsFor(goods, (goods as? BetrayGoodsEntity)?.let { genreNames[it.genreId] }.orEmpty()) }
    }

    private fun alertsFor(goods: GoodsItem, genreName: String): List<Alert> =
        listOfNotNull(
            // 지난 지 1~3일째는 0회차, 4~6일째는 1회차 … 이므로 1, 4, 7, 10일째에 새 회차가 된다.
            goods.receiveDate.takeIf { it.isNotEmpty() }?.let(::daysSince)?.takeIf { it >= 1 }?.let { days ->
                Alert(Kind.RECEIVE, goods, slot = ((days - 1) / REPEAT_DAYS).toInt(), genreName = genreName)
            },
            // 배송 시작 7~9일째는 0회차, 10~12일째는 1회차 … 이므로 7, 10, 13일째에 새 회차가 된다.
            goods.shippingDate.takeIf { it.isNotEmpty() }?.let(::daysSince)?.takeIf { it >= SHIPPING_ALERT_DAYS }?.let { days ->
                Alert(Kind.SHIPPING, goods, slot = ((days - SHIPPING_ALERT_DAYS) / REPEAT_DAYS).toInt(), genreName = genreName)
            }
        )

    /** 배송 시작 후 [SHIPPING_ALERT_DAYS]일이 지났는지. 목록에서 강조 표시할 때 쓴다. */
    fun isShippingOverdue(shippingDate: String): Boolean =
        shippingDate.isNotEmpty() && (daysSince(shippingDate) ?: 0) >= SHIPPING_ALERT_DAYS

    /** 이번 회차를 아직 알리지 않았고 꺼 두지 않은 것만 알린다. 반환값은 새로 띄운 알림 수. */
    suspend fun checkAndNotify(context: Context): Int {
        val alerts = findAlerts().associateBy { it.key }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val slots = prefs.getStringSet(KEY_NOTIFIED_SLOTS, emptySet()).orEmpty()
            .mapNotNull { entry ->
                val (key, slot) = entry.split("|").takeIf { it.size == 2 } ?: return@mapNotNull null
                slot.toIntOrNull()?.let { key to it }
            }
            .toMap()
        val savedMuted = prefs.getStringSet(KEY_MUTED, emptySet()).orEmpty()
        // 예전 굿즈별 기록을 현재 주문별 키로 옮겨 다음 검사에서도 유지한다.
        val muted = alerts.values.filter { it.key in savedMuted || it.legacyKey in savedMuted }
            .mapTo(mutableSetOf()) { it.key }
        val activeSlots = alerts.values.mapNotNull { alert ->
            val slot = maxOf(slots[alert.key] ?: -1, slots[alert.legacyKey] ?: -1)
            if (slot >= 0) alert.key to slot else null
        }.toMap()

        // 권한이 없어 못 띄운 알림은 기록하지 않아 다음 확인 때 다시 시도한다.
        val sent = alerts.values.filter { alert ->
            alert.key !in muted && alert.slot > (activeSlots[alert.key] ?: -1) && notify(context, alert)
        }
        // 더 이상 해당하지 않는 기록은 지워, 날짜를 바꿨다가 다시 지나면 처음부터 알리게 한다.
        val newSlots = activeSlots + sent.associate { it.key to it.slot }
        prefs.edit()
            .putStringSet(KEY_NOTIFIED_SLOTS, newSlots.map { (key, slot) -> "$key|$slot" }.toSet())
            .putStringSet(KEY_MUTED, muted)
            .remove(LEGACY_KEY_NOTIFIED)
            .apply()
        return sent.size
    }

    /**
     * 공식 굿즈의 기본 키가 기기 번호(goodsId)에서 굿즈 번호(goodsUid)로 바뀔 때(DB 13 → 14) 부른다.
     * - 꺼 둔 알림은 새 번호의 알림키로 옮겨 계속 꺼 둔다.
     * - 이미 띄운 공식 굿즈 알림은 옛 번호로 굿즈를 열기 때문에 지우고, 알린 기록도 지워 다음 확인 때 새 번호로 다시 띄운다.
     * @param newIdOf 옛 goodsId → 새 goodsUid
     */
    internal fun remapOfficialIds(context: Context, newIdOf: Map<Int, Int>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun officialId(key: String): Int? = key.split(":").takeIf { it.size >= 3 && it[1] == "o" }?.get(2)?.toIntOrNull()
        val muted = prefs.getStringSet(KEY_MUTED, emptySet()).orEmpty().mapNotNull { key ->
            val old = officialId(key) ?: return@mapNotNull key
            val new = newIdOf[old] ?: return@mapNotNull null
            key.split(":").toMutableList().also { it[2] = "$new" }.joinToString(":")
        }.toSet()
        val slots = prefs.getStringSet(KEY_NOTIFIED_SLOTS, emptySet()).orEmpty()
        val (official, others) = slots.partition { officialId(it.substringBefore("|")) != null }
        prefs.edit().putStringSet(KEY_MUTED, muted).putStringSet(KEY_NOTIFIED_SLOTS, others.toSet()).apply()
        val manager = NotificationManagerCompat.from(context)
        official.forEach { entry ->
            val key = entry.substringBefore("|")
            val old = officialId(key) ?: return@forEach
            val kind = Kind.entries.firstOrNull { it.keyPrefix == key.substringBefore(":") } ?: return@forEach
            manager.cancel(kind.idOffset + old)
        }
    }

    /**
     * 백업을 불러오면 구매예정 줄이 새 번호를 받아, 주문별로 남긴 '알림 받지 않기'·알린 기록이 풀린다.
     * 주문 번호를 뺀 예전 형식 키를 함께 남겨 두면 다음 확인 때 새 번호로 옮겨진다([checkAndNotify]).
     */
    internal fun keepAcrossRestore(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun legacy(key: String): String? = key.split(":").takeIf { it.size == 5 }?.dropLast(1)?.joinToString(":")
        val muted = prefs.getStringSet(KEY_MUTED, emptySet()).orEmpty()
        val slots = prefs.getStringSet(KEY_NOTIFIED_SLOTS, emptySet()).orEmpty()
        prefs.edit()
            .putStringSet(KEY_MUTED, muted.mapTo(mutableSetOf()) { legacy(it) ?: it })
            .putStringSet(KEY_NOTIFIED_SLOTS, slots.mapTo(mutableSetOf()) { entry ->
                val key = entry.substringBefore("|")
                legacy(key)?.let { "$it|${entry.substringAfter("|")}" } ?: entry
            })
            .apply()
    }

    /** 알림의 "이 굿즈 알림 받지 않기" 를 눌렀을 때 */
    internal fun mute(context: Context, key: String, notificationId: Int) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val muted = prefs.getStringSet(KEY_MUTED, emptySet()).orEmpty()
        prefs.edit().putStringSet(KEY_MUTED, muted + key).apply()
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    internal fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            tr(R.string.notif_pending_channel),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = tr(R.string.notif_pending_channel_desc) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun notify(context: Context, alert: Alert): Boolean {
        if (!hasPermission(context)) return false
        ensureChannel(context)
        val goods = alert.goods

        // 누르면 앱을 열고 해당 굿즈 위치로 이동한다.
        val openGoods = PendingIntent.getActivity(
            context,
            alert.notificationId, // 알림마다 다른 굿즈를 열어야 하므로 요청 코드를 나눈다.
            OpenTarget.intentFor(context, alert.target),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val muteIntent = PendingIntent.getBroadcast(
            context,
            alert.notificationId,
            Intent(context, PendingAlertMuteReceiver::class.java)
                .setAction(ACTION_MUTE)
                .putExtra(EXTRA_ALERT_KEY, alert.key)
                .putExtra(EXTRA_NOTIFICATION_ID, alert.notificationId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val (title, detail) = when (alert.kind) {
            Kind.RECEIVE ->
                tr(R.string.notif_pending_overdue, goods.displayName()) to tr(R.string.notif_pending_receive, goods.receiveDate)
            Kind.SHIPPING ->
                tr(R.string.notif_pending_week, goods.displayName()) to tr(R.string.notif_pending_shipped, goods.shippingDate)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            // 배신 굿즈는 어느 장르인지 앞에 붙인다.
            .setContentText(listOf(alert.genreName, DataTr.series(goods.series, goods is GoodsEntity), detail).filter { it.isNotBlank() }.joinToString(" · "))
            .setContentIntent(openGoods)
            .addAction(0, tr(R.string.notif_pending_mute), muteIntent)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(alert.notificationId, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    /** 공식 굿즈만 종류·시리즈를 번역한다. 비공식·배신 굿즈는 직접 적은 글이라 캐릭터 이름만 번역한다. */
    private fun GoodsItem.displayName(): String {
        val official = this is GoodsEntity
        return listOf(DataTr.chara(chara), DataTr.category(category, official)).filter { it.isNotBlank() }.joinToString(" ")
            .ifEmpty { DataTr.series(series, official) }
    }

    private fun GoodsItem.target(): OpenTarget = when (this) {
        is BetrayGoodsEntity -> OpenTarget.BetrayGoods(goodsId)
        is FanGoodsEntity -> OpenTarget.Goods(isFan = true, id = fanGoodsId)
        is GoodsEntity -> OpenTarget.Goods(isFan = false, id = goodsUid)
        else -> OpenTarget.Goods(isFan = false, id = 0)
    }
}

class PendingGoodsWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        PendingGoodsNotifier.checkAndNotify(applicationContext)
        DailySchedule.markPendingChecked(applicationContext)
        Result.success()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("PendingGoodsWorker", "구매예정 확인 실패: ${e.message}")
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}

/** 알림의 "이 굿즈 알림 받지 않기" 버튼을 받는다. */
class PendingAlertMuteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PendingGoodsNotifier.ACTION_MUTE) return
        val key = intent.getStringExtra(PendingGoodsNotifier.EXTRA_ALERT_KEY) ?: return
        val notificationId = intent.getIntExtra(PendingGoodsNotifier.EXTRA_NOTIFICATION_ID, 0)
        PendingGoodsNotifier.mute(context, key, notificationId)
    }
}
