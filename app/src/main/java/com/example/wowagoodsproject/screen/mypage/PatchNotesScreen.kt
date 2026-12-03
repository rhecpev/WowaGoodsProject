package com.example.wowagoodsproject.screen.mypage

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.RectangleShape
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
        AlertDialog(
            // 앱 전체 기준: 팝업도 둥근 모서리 없이 각지게.
            shape = RectangleShape,
            onDismissRequest = { showClearDialog = false },
            title = { Text(tr(R.string.patch_clear_title)) },
            text = { Text(tr(R.string.patch_clear_q, patchNotes.size)) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.clearAll(); showClearDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(tr(R.string.common_cancel)) }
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
                        shape = RectangleShape,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text(tr(R.string.common_delete_all), fontWeight = FontWeight.Bold) }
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items(patchNotes, key = { it.patchId }) { note ->
                    val isExpanded = expandedIds[note.patchId] ?: false
                    // 저장된 줄은 ChangeText 형식(또는 예전 문장)이라 지금 언어로 바꿔 보인다.
                    val lines = remember(note.patchContent) {
                        note.patchContent.split("\n").map(com.example.wowagoodsproject.i18n.ChangeText::render)
                    }
                    val entryCount = lines.count { it.startsWith("[") }
                    val arrowRotation by animateFloatAsState(
                        targetValue = if (isExpanded) 180f else 0f,
                        label = "arrow"
                    )

                    // 박스 없이 줄과 아래 얇은 선으로 나눈다.
                    run {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedIds[note.patchId] = !isExpanded }
                                    .padding(horizontal = 4.dp, vertical = 14.dp),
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
                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 4.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                    lines.forEach { line -> PatchLine(line) }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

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
