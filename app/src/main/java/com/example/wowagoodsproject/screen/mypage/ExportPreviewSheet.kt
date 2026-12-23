package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.component.softCard
import com.example.wowagoodsproject.component.SectionHeader
import com.example.wowagoodsproject.component.CardRadius

import com.example.wowagoodsproject.component.ButtonShape

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R
import com.example.wowagoodsproject.i18n.DataTr

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wowagoodsproject.ui.theme.AppStyles

/**
 * 추출 전 확인 시트. 백업에 들어갈 보유·구매예정 굿즈, 2차창작, 선호 캐릭터를 캐릭터별로 보여 주고,
 * 맞으면 추출한다. 되살릴 것이 없거나 굿즈 데이터를 받지 않은 것 같으면 위에 경고를 띄운다.
 *
 * @param preview null 이면 아직 세는 중
 */
@Composable
fun ExportPreviewSheet(
    preview: ExportPreview?,
    onExport: () -> Unit,
    onDismiss: () -> Unit,
    /** 배신 굿즈 장르. 하나라도 있으면 '전체 추출 / 장르 선택'을 고를 수 있다. */
    genres: List<MyPageViewModel.ExportGenre> = emptyList(),
    /** 바꾼 범위로 다시 세는 중. [preview] 는 아직 앞 범위의 내용이다 */
    counting: Boolean = false,
    selection: ExportSelection = ExportSelection.ALL,
    onSelectionChange: (ExportSelection) -> Unit = {}
) {
    WizardScreen(title = tr(R.string.export_confirm_title), onDismiss = onDismiss) {
        if (preview == null) {
            WizardWideHeader()
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@WizardScreen
        }

        // [preview] 를 센 범위. 다시 세는 동안 새 범위와 앞 숫자가 섞여 보이지 않게 한다
        var shown by remember { mutableStateOf(selection) }
        if (!counting && shown != selection) shown = selection
        val hasFavorites = preview.favorites.isNotEmpty()
        val hasGoods = preview.reviewGoods.isNotEmpty()
        val betray = preview.betrayReview
        // 단계: 담기는 내용 → (명조) 선호 캐릭터 → 명조 굿즈 → (배신 굿즈) 담기는 장르마다 굿즈 확인
        val kinds: List<ExportStep> = remember(hasFavorites, hasGoods, betray) {
            buildList {
                add(ExportStep.Summary)
                if (hasFavorites) add(ExportStep.Favorites)
                if (hasGoods) add(ExportStep.Goods)
                betray.forEach { add(ExportStep.Genre(it)) }
            }
        }
        val steps = kinds.map {
            when (it) {
                ExportStep.Summary -> tr(R.string.export_summary_step)
                ExportStep.Favorites -> STEP_FAVORITES
                ExportStep.Goods -> STEP_GOODS
                is ExportStep.Genre -> tr(R.string.import_genre_goods, it.review.genreName)
            }
        }
        var step by remember { mutableIntStateOf(0) }
        if (step > steps.lastIndex) step = steps.lastIndex
        // 확인 표시는 내용을 다시 세면 처음부터 다시 받는다(범위를 바꾸면 확인하지 않은 굿즈가 섞인다)
        var favoritesOk by remember(preview) { mutableStateOf(false) }
        val allCharas = remember(preview.reviewGoods) { reviewCharas(preview.reviewGoods) }
        var checked by remember(preview) { mutableStateOf(emptySet<String>()) }
        // 배신 굿즈는 장르마다 캐릭터 확인을 따로 둔다(장르 번호 → 확인한 캐릭터).
        var betrayChecked by remember(preview) { mutableStateOf(emptyMap<Int, Set<String>>()) }
        val nothingPicked = !selection.includeWuwa && selection.genreIds?.isEmpty() == true
        val warn = preview.isEmpty || (shown.includeWuwa && preview.goodsDataMissing)
        WizardFrame(
            steps = steps,
            step = step,
            onStep = { if (!counting || it < step) step = it },
            // 선호 캐릭터는 '맞아요', 굿즈는 모든 캐릭터를 확인해야 다음/추출을 누를 수 있다.
            nextEnabled = when (val k = kinds[step]) {
                ExportStep.Summary -> !nothingPicked
                ExportStep.Favorites -> favoritesOk
                ExportStep.Goods -> checked.containsAll(allCharas)
                is ExportStep.Genre -> betrayChecked[k.review.genreId].orEmpty().containsAll(reviewCharas(k.review.goods))
            },
            finishLabel = if (warn) tr(R.string.export_anyway) else tr(R.string.export_go),
            finishColors = if (warn) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors(),
            onFinish = { if (!counting) onExport() }
        ) {
            when (val k = kinds[step]) {
                ExportStep.Favorites -> {
                    StepTitle(tr(R.string.common_wuwa), tr(R.string.common_favorite_chara), betray = false)
                    FavoritesReviewStep(
                        favorites = preview.favorites.map { it to preview.avatars[it].orEmpty() },
                        note = null,
                        confirmText = tr(R.string.import_fav_ok),
                        checked = favoritesOk,
                        onCheck = { favoritesOk = it }
                    )
                }
                ExportStep.Goods -> {
                    StepTitle(tr(R.string.common_wuwa), tr(R.string.common_goods), betray = false)
                    GoodsReviewStep(
                        goods = preview.reviewGoods,
                        avatars = preview.avatars,
                        checked = checked,
                        onCheck = { name, on -> checked = if (on) checked + name else checked - name },
                        onCheckAll = { checked = allCharas }
                    )
                }
                is ExportStep.Genre -> {
                    val id = k.review.genreId
                    val mine = betrayChecked[id].orEmpty()
                    StepTitle(tr(R.string.common_betray_goods), tr(R.string.import_genre_goods, k.review.genreName), betray = true)
                    // 장르마다 다른 단계라 캐릭터 선택·검색이 섞이지 않게 장르 번호로 묶는다.
                    key(id) {
                        GoodsReviewStep(
                            goods = k.review.goods,
                            avatars = k.review.avatars,
                            checked = mine,
                            onCheck = { name, on -> betrayChecked = betrayChecked + (id to (if (on) mine + name else mine - name)) },
                            onCheckAll = { betrayChecked = betrayChecked + (id to reviewCharas(k.review.goods)) }
                        )
                    }
                }
                ExportStep.Summary -> SummaryStep(preview, shown, genres, selection, onSelectionChange)
            }
        }
    }
}

private sealed interface ExportStep {
    data object Summary : ExportStep
    data object Favorites : ExportStep
    data object Goods : ExportStep
    data class Genre(val review: ExportPreview.BetrayReview) : ExportStep
}

/** 첫 단계: 경고 · 담기는 내용 · 배신 굿즈 범위 */
@Composable
private fun ColumnScope.SummaryStep(
    preview: ExportPreview,
    /** [preview] 를 센 범위 */
    shown: ExportSelection,
    genres: List<MyPageViewModel.ExportGenre>,
    selection: ExportSelection,
    onSelectionChange: (ExportSelection) -> Unit
) {
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (shown.includeWuwa && preview.goodsDataMissing) {
                item {
                    Warning(
                        tr(R.string.export_few_goods, preview.officialTotal)
                                
                    )
                }
            }
            if (preview.isEmpty) {
                item {
                    Warning(tr(R.string.export_empty_warning))
                }
            }
            if (!shown.includeWuwa) item {
                SummaryRow(tr(R.string.common_wuwa), tr(R.string.export_not_included), "")
            }
            if (shown.includeWuwa) item {
                SummaryRow(
                    tr(R.string.export_official_goods),
                    tr(R.string.import_owned_pending, preview.officialGotten, preview.officialPending),
                    "${tr(R.string.common_status_wish)} ${preview.officialWish} · ${tr(R.string.common_status_excluded)} ${preview.officialExcluded}"
                )
            }
            if (shown.includeWuwa) item {
                SummaryRow(
                    tr(R.string.common_unofficial),
                    tr(R.string.common_count, preview.fanTotal),
                    buildString {
                        append(tr(R.string.import_owned_pending, preview.fanGotten, preview.fanPending))
                        append(" · ${tr(R.string.common_status_wish)} ${preview.fanWish} · ${tr(R.string.common_status_excluded)} ${preview.fanExcluded}")
                        if (preview.photoCount > 0) append(" " + tr(R.string.export_photos_size, preview.photoCount, StorageCleaner.formatBytes(preview.photoBytes)))
                    }
                )
            }
            if (shown.includeWuwa) item {
                SummaryRow(
                    tr(R.string.common_favorite_chara),
                    tr(R.string.common_n_people, preview.favorites.size),
                    preview.favorites.joinToString(com.example.wowagoodsproject.i18n.DataTr.CHARA_SEPARATOR) { DataTr.chara(it) }.ifEmpty { tr(R.string.common_none) }
                )
            }
            if (genres.isNotEmpty()) {
                item {
                    SummaryRow(
                        tr(R.string.common_betray_goods),
                        tr(R.string.common_count, preview.betrayGoods),
                        if (preview.betrayGenres == 0) tr(R.string.export_not_included)
                        else "${tr(R.string.export_genres_owned, preview.betrayGenres, preview.betrayGotten)} · ${tr(R.string.common_status_wish)} ${preview.betrayWish} · ${tr(R.string.common_status_excluded)} ${preview.betrayExcluded}"
                    )
                }
                item(key = "genres") {
                    GenreSelection(genres = genres, selection = selection, onSelectionChange = onSelectionChange)
                }
            } else if (preview.betrayGenres > 0) {
                item {
                    SummaryRow(
                        tr(R.string.common_betray_goods),
                        tr(R.string.common_count, preview.betrayGoods),
                        "${tr(R.string.export_genres_owned, preview.betrayGenres, preview.betrayGotten)} · ${tr(R.string.common_status_wish)} ${preview.betrayWish} · ${tr(R.string.common_status_excluded)} ${preview.betrayExcluded}"
                    )
                }
            }
        }
}

@Composable
private fun SectionTitle(text: String) {
    SectionHeader(text, Modifier.padding(top = 16.dp, bottom = 6.dp))
}

@Composable
private fun SummaryRow(title: String, value: String, detail: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).softCard(CardRadius.item).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (detail.isNotEmpty()) Text(text = detail, style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Warning(text: String) {
    val color: Color = MaterialTheme.colorScheme.error
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, style = AppStyles.textCardSmall, color = color)
    }
}

/**
 * 배신 굿즈를 어디까지 담을지: 전체 추출(모든 장르, 불러오면 배신 굿즈 전체를 바꾼다) /
 * 장르 선택(고른 장르만, 불러오면 그 장르만 바꾸거나 더하고 다른 장르는 그대로).
 */
@Composable
private fun GenreSelection(
    genres: List<MyPageViewModel.ExportGenre>,
    selection: ExportSelection,
    onSelectionChange: (ExportSelection) -> Unit
) {
    val picked = selection.genreIds
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).softCard(CardRadius.item).padding(12.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = picked == null,
                onClick = { onSelectionChange(ExportSelection.ALL) },
                shape = SegmentedButtonDefaults.itemShape(0, 2, ButtonShape)
            ) { ButtonLabel(tr(R.string.export_all)) }
            SegmentedButton(
                selected = picked != null,
                // 처음 고를 때는 명조만 체크된 채로 시작한다.
                onClick = { if (picked == null) onSelectionChange(ExportSelection(includeWuwa = true, genreIds = emptySet())) },
                shape = SegmentedButtonDefaults.itemShape(1, 2, ButtonShape)
            ) { ButtonLabel(tr(R.string.export_pick_genres)) }
        }
        Text(
            text = if (picked == null) tr(R.string.export_all_desc)
            else tr(R.string.export_pick_desc),
            style = AppStyles.textCardSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (picked != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = selection.includeWuwa,
                        role = Role.Checkbox,
                        onValueChange = { on -> onSelectionChange(selection.copy(includeWuwa = on)) }
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = selection.includeWuwa, onCheckedChange = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr(R.string.common_wuwa), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(tr(R.string.export_wuwa_contents), style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            genres.forEach { g ->
                val checked = g.genreId in picked
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = checked,
                            role = Role.Checkbox,
                            onValueChange = { on -> onSelectionChange(selection.copy(genreIds = if (on) picked + g.genreId else picked - g.genreId)) }
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(g.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(tr(R.string.export_goods_n, g.goods), style = AppStyles.textCardSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (picked.isEmpty()) {
                Text(
                    if (selection.includeWuwa) tr(R.string.export_no_genre_hint)
                    else tr(R.string.export_check_one),
                    style = AppStyles.textCardSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
