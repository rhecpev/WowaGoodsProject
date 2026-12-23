package com.example.wowagoodsproject.component

import com.example.wowagoodsproject.i18n.tr
import com.example.wowagoodsproject.R

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    /** 키보드의 검색 단추를 눌렀을 때(키보드는 닫는다) */
    onSearch: () -> Unit = {},
    /** 폭이 좁을 때: 지우기 단추를 빼서 글자 자리를 남긴다 */
    compact: Boolean = false,
    placeholderMaxLines: Int = Int.MAX_VALUE,
    /** 검색창을 눌렀을 때. 이미 포커스가 있어도 부른다 */
    onPress: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val interactions = remember { MutableInteractionSource() }
    val currentOnPress by rememberUpdatedState(onPress)
    LaunchedEffect(interactions) {
        interactions.interactions.collect { if (it is PressInteraction.Release) currentOnPress() }
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, maxLines = placeholderMaxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty() && !compact) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = tr(R.string.search_clear))
                }
            }
        } else null,
        singleLine = true,
        interactionSource = interactions,
        shape = ItemShape,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = appFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); onSearch() })
    )
}
