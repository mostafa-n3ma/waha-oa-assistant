package com.mostafanema.wahaoa.dutiesplanner.shared.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> MobileSelectionSheet(
    expanded: Boolean,
    options: List<T>,
    optionText: (T) -> String,
    onDismissRequest: () -> Unit,
    onSelected: ((T) -> Unit)? = null,
    optionEnabled: (T) -> Boolean = { true },
    disabledSuffix: String? = null,
    selectedOptions: List<T> = emptyList(),
    onSelectionChanged: ((List<T>) -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    clearLabel: String = "Clear selection",
    onAddNew: (() -> Unit)? = null,
    addNewLabel: String = "Add new",
) {
    if (!expanded) return
    var query by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val filtered = options.filter { optionText(it).contains(query.trim(), ignoreCase = true) }
    fun hideKeyboard() {
        focus.clearFocus()
        keyboard?.hide()
    }
    fun dismiss() {
        hideKeyboard()
        onDismissRequest()
    }
    LaunchedEffect(query) { listState.scrollToItem(0) }
    ModalBottomSheet(
        onDismissRequest = ::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f).imePadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Select ${if (onSelectionChanged != null) "items" else "an item"}", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = ::dismiss) { Text("Done") }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = ::hideKeyboard) {
                        Icon(Icons.Default.KeyboardHide, contentDescription = "Hide keyboard")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { hideKeyboard() }),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (filtered.isEmpty()) item {
                    Text("No matching results", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(filtered) { option ->
                    val enabled = optionEnabled(option)
                    DropdownMenuItem(
                        text = { Text(optionText(option) + if (!enabled && disabledSuffix != null) " · $disabledSuffix" else "") },
                        enabled = enabled,
                        leadingIcon = if (onSelectionChanged != null) ({ Checkbox(checked = option in selectedOptions, onCheckedChange = null) }) else null,
                        onClick = {
                            if (onSelectionChanged != null) {
                                onSelectionChanged(if (option in selectedOptions) selectedOptions - option else selectedOptions + option)
                            } else {
                                onSelected?.invoke(option)
                                dismiss()
                            }
                        },
                    )
                }
                if (onClear != null || (onSelectionChanged != null && selectedOptions.isNotEmpty())) item {
                    HorizontalDivider()
                    TextButton(onClick = {
                        if (onSelectionChanged != null) onSelectionChanged(emptyList())
                        else { onClear?.invoke(); dismiss() }
                    }) { Text(if (onSelectionChanged != null) "Clear selections" else clearLabel) }
                }
                if (onAddNew != null) item {
                    TextButton(onClick = { dismiss(); onAddNew() }) { Text(addNewLabel) }
                }
            }
        }
    }
}
