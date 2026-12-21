package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.component.ButtonLabel
import com.example.wowagoodsproject.component.AppAlertDialog
import com.example.wowagoodsproject.component.ButtonShape

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.wowagoodsproject.component.EmptyState
import com.example.wowagoodsproject.component.softCardPart
import com.example.wowagoodsproject.navigation.TopBar
import com.example.wowagoodsproject.ui.theme.AppStyles
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PatchNotesScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: PatchNotesViewModel = viewModel()
) {
    val patchNotes by viewModel.patchNotes.collectAsState()
    val expandedIds = remember { mutableStateMapOf<Int, Boolean>() }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        AppAlertDialog(

            onDismissRequest = { showClearDialog = false },
            title = { Text(tr(R.string.patch_clear_title)) },
            text = { Text(tr(R.string.patch_clear_q, patchNotes.size)) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.clearAll(); showClearDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { ButtonLabel(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { ButtonLabel(tr(R.string.common_cancel)) }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = tr(R.string.mypage_history),
            onBack = onNavigateBack,
            actions = {
                // 이력이 쌓이면 용량을 차지하므로 한 번에 비울 수 있게 한다.
                if (patchNotes.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        shape = ButtonShape,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { ButtonLabel(tr(R.string.common_delete_all), fontWeight = FontWeight.Bold) }
                }
            }
        )

        if (patchNotes.isEmpty()) {
            EmptyState(
                icon = Icons.Default.History,
                title = tr(R.string.patch_empty),
                message = tr(R.string.patch_empty_msg)
            )
        } else {
            // 이력 하나에 줄이 수천 개(첫 데이터 받기 등)일 수 있어, 펼친 줄도 목록 항목으로 나눠 화면에 보이는 만큼만 그린다.
            // 처음엔 [PATCH_PAGE] 줄만 넣고, 마지막 줄이 화면에 들어오면 다음 [PATCH_PAGE] 줄을 붙인다.
            val rawLines = remember(patchNotes) { mutableMapOf<Int, List<String>>() }
            val shownCounts = remember { mutableStateMapOf<Int, Int>() }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                patchNotes.forEach { note ->
                    val id = note.patchId
                    val isExpanded = expandedIds[id] ?: false
                    val lines = rawLines.getOrPut(id) { note.patchContent.split("\n") }
                    item(key = "h$id") {
                        // 변경 개수는 저장된 줄에서 바로 센다(줄마다 번역하지 않게): 들여 쓰지 않은 항목 줄
                        val entryCount = remember(note.patchContent) { lines.count { isEntryLine(it) } }
                        val arrowRotation by animateFloatAsState(
                            targetValue = if (isExpanded) 180f else 0f,
                            label = "arrow"
                        )
                        // 이력 하나가 둥근 카드 한 장(펼친 줄들도 같은 카드 안에 잇는다)
                        Column(
                            modifier = Modifier
                                .padding(bottom = if (isExpanded) 0.dp else 12.dp)
                                .softCardPart(top = true, bottom = !isExpanded)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedIds[id] = !isExpanded
                                        shownCounts.remove(id)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dateFormat.format(Date(note.patchTime)),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = tr(R.string.patch_changes_n, entryCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) tr(R.string.common_collapse) else tr(R.string.common_expand),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.rotate(arrowRotation)
                                )
                            }
                            // 펼치면 제목과 줄 사이에 얇은 선
                            if (isExpanded) HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                    if (isExpanded) {
                        val visibleLines = lines.filter { it.isNotBlank() }.let { all ->
                            all to (shownCounts[id] ?: PATCH_PAGE).coerceAtMost(all.size)
                        }
                        val (all, shown) = visibleLines
                        items(shown, key = { "l$id-$it" }) { i ->
                            // 저장된 줄은 ChangeText 형식(또는 예전 문장)이라 지금 언어로 바꿔 보인다. 보이는 줄만 바꾼다.
                            val line = remember(all[i]) { com.example.wowagoodsproject.i18n.ChangeText.render(all[i]) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardPart(top = false, bottom = false)
                                    .padding(start = 16.dp, end = 16.dp, top = if (i == 0) 12.dp else 3.dp, bottom = 3.dp)
                            ) {
                                PatchLine(line)
                            }
                            if (i == shown - 1 && shown < all.size) {
                                LaunchedEffect(id, shown) { shownCounts[id] = shown + PATCH_PAGE }
                            }
                        }
                        item(key = "f$id") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .softCardPart(top = false, bottom = true)
                                    .padding(top = 11.dp, bottom = 8.dp)
                            ) {
                                if (shown < all.size) {
                                    Text(
                                        text = tr(R.string.patch_more_lines, all.size - shown),
                                        style = AppStyles.textCardSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 펼친 이력에서 한 번에 더 붙이는 줄 수 */
private const val PATCH_PAGE = 60

/** 변경 하나를 여는 줄(들여 쓰지 않은 줄). 들여 쓴 줄은 그 변경의 '전 → 후' 설명이다. */
internal fun isEntryLine(raw: String): Boolean =
    raw.isNotBlank() && !raw.startsWith(" ") && (raw.startsWith("[") || raw.firstOrNull()?.code == 1)

/** "[굿즈 추가] 내용" 이면 앞의 태그를 색 배지로, 들여 쓴 줄(변경 전 → 후)은 작은 글씨로 보여준다. */
@Composable
private fun PatchLine(line: String) {
    val tagEnd = line.indexOf(']')
    if (line.startsWith("[") && tagEnd > 0) {
        val tag = line.substring(1, tagEnd)
        val body = line.substring(tagEnd + 1).trim()
        val color = when {
            // 이력은 적을 때의 언어로 남으므로 네 언어의 '추가/삭제' 를 모두 본다.
            listOf("추가", "added", "追加", "新增").any { it in tag } -> AppStyles.colorGotten
            listOf("삭제", "removed", "削除", "删除").any { it in tag } -> AppStyles.colorNotGotten
            else -> MaterialTheme.colorScheme.primary
        }
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                modifier = Modifier.padding(vertical = 1.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    } else if (line.isNotBlank()) {
        Text(
            text = line.trim(),
            style = AppStyles.textCardSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
