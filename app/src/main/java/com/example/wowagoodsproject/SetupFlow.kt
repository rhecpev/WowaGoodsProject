package com.example.wowagoodsproject

import com.example.wowagoodsproject.component.ButtonLabel
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.wowagoodsproject.component.AppAlertDialog
import com.example.wowagoodsproject.component.ButtonShape
import com.example.wowagoodsproject.component.pageBackground
import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.screen.character.FavoriteCharaScreen
import com.example.wowagoodsproject.screen.home.HomeScreen
import com.example.wowagoodsproject.screen.home.HomeSectionOrder
import com.example.wowagoodsproject.screen.mypage.DetailOrderDialog
import com.example.wowagoodsproject.screen.mypage.OrderSample
import com.example.wowagoodsproject.screen.mypage.loadOrderSample

/**
 * 처음 설치했을 때 한 번 받는 설정: 언어([LanguagePickScreen]) → 선호 캐릭터 → 홈 화면 순서 → 굿즈 상세 순서.
 * 언어를 고르면 데이터를 받은 뒤 나머지를 이어서 받는다. 어디까지 했는지 저장해 두어, 중간에 앱을 꺼도 그 단계부터 다시 연다.
 */
object SetupFlow {
    enum class Step { FAVORITES, HOME_ORDER, DETAIL_ORDER }

    /** 언어까지 넣은 전체 단계 수 */
    const val TOTAL = 4

    private const val PREFS = "wowa_prefs"
    private const val KEY = "setup_step"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 남은 단계. 다 했거나 이미 쓰던 사용자면 null */
    fun pending(context: Context): Step? =
        prefs(context).getString(KEY, null)?.let { saved -> Step.entries.find { it.name == saved } }

    fun save(context: Context, step: Step?) {
        prefs(context).edit().apply { if (step == null) remove(KEY) else putString(KEY, step.name) }.apply()
    }

    /** 언어를 고르기 전에 부른다. 언어를 고르면 액티비티가 새로 만들어지므로 먼저 적어 둔다. */
    fun begin(context: Context) = save(context, Step.FAVORITES)
}

/** 첫 설정 중이면 true. 순서 바꾸기 화면의 '취소 · 저장'이 '이전 · 다음'으로 보인다. */
val LocalInSetup = staticCompositionLocalOf { false }

/** 언어 다음의 설정 단계들. 화면은 마이페이지 설정에서 여는 것과 같다. */
@Composable
internal fun SetupScreen(step: SetupFlow.Step, onStep: (SetupFlow.Step) -> Unit, onDone: () -> Unit) {
    CompositionLocalProvider(
        LocalInSetup provides true,
        LocalContentColor provides MaterialTheme.colorScheme.onBackground
    ) {
        Column(modifier = Modifier.fillMaxSize().pageBackground().safeDrawingPadding()) {
            SetupProgress(step.ordinal + 2)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (step) {
                    SetupFlow.Step.FAVORITES -> Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) { FavoriteCharaScreen(viewModel(), onBack = null) }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Button(
                            onClick = { onStep(SetupFlow.Step.HOME_ORDER) },
                            shape = ButtonShape,
                            modifier = Modifier.align(Alignment.End).padding(horizontal = 16.dp, vertical = 8.dp)
                        ) { ButtonLabel(tr(R.string.common_next)) }
                    }
                    SetupFlow.Step.HOME_ORDER -> {
                        // 홈을 그리기 전에 순서 바꾸기 모드로 켠다(끄는 것은 홈이 사라질 때 스스로 한다)
                        remember { HomeSectionOrder.editing.value = true }
                        HomeScreen(
                            myPageViewModel = viewModel(),
                            onOpenPending = {}, onOpenNews = {}, onOpenCharas = {}, onOpenChara = {},
                            onOpenSeries = {}, onSeeAllSeries = {},
                            onReorderDone = { onStep(SetupFlow.Step.DETAIL_ORDER) },
                            onReorderCancel = { onStep(SetupFlow.Step.FAVORITES) }
                        )
                    }
                    SetupFlow.Step.DETAIL_ORDER -> {
                        val previous = { onStep(SetupFlow.Step.HOME_ORDER) }
                        BackHandler(onBack = previous)
                        var sample by remember { mutableStateOf<OrderSample?>(null) }
                        LaunchedEffect(Unit) {
                            sample = loadOrderSample()
                            // 보여 줄 굿즈가 없으면 이 단계는 건너뛴다
                            if (sample == null) onDone()
                        }
                        sample?.let { DetailOrderDialog(it, onDismiss = previous, onSaved = onDone) }
                    }
                }
            }
        }
    }
}

/** 몇 번째 단계인지 */
@Composable
internal fun SetupProgress(number: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(
            text = tr(R.string.setup_step, number, SetupFlow.TOTAL),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { number / SetupFlow.TOTAL.toFloat() },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 설정을 다 마치고 홈으로 온 뒤 띄우는 안내 */
@Composable
internal fun SetupDoneDialog(onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.setup_done_title)) },
        text = { Text(tr(R.string.setup_done_body)) },
        confirmButton = { TextButton(onClick = onDismiss) { ButtonLabel(tr(R.string.common_ok)) } }
    )
}
