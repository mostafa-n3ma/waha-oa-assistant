package com.mostafanema.wahaoa.dutiesplanner.shared.ui.components

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
fun <T> SearchableDropdownMenu(
    expanded: Boolean,
    options: List<T>,
    optionText: (T) -> String,
    onSelected: (T) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    optionEnabled: (T) -> Boolean = { true },
    disabledSuffix: String? = null,
    onClear: (() -> Unit)? = null,
    clearLabel: String = "Clear selection",
    onAddNew: (() -> Unit)? = null,
    addNewLabel: String = "Add new",
) {
    if (useMobileSelectionSheet) {
        MobileSelectionSheet(
            expanded, options, optionText, onDismissRequest,
            onSelected = onSelected, optionEnabled = optionEnabled, disabledSuffix = disabledSuffix,
            onClear = onClear, clearLabel = clearLabel, onAddNew = onAddNew, addNewLabel = addNewLabel,
        )
        return
    }
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val filteredOptions = remember(options, query) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) options else options.filter {
            optionText(it).contains(cleanQuery, ignoreCase = true)
        }
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            query = ""
            withFrameNanos { }
            focusRequester.requestFocus()
            withFrameNanos { }
            keyboardController?.show()
        }
    }

    fun dismiss() {
        keyboardController?.hide()
        onDismissRequest()
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = ::dismiss,
        modifier = modifier.widthIn(min = 280.dp, max = 440.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.focusRequester(focusRequester).widthIn(min = 260.dp, max = 420.dp),
            placeholder = { Text("Search") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
        )

        if (filteredOptions.isEmpty()) {
            DropdownMenuItem(
                text = { Text("No matching results", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                enabled = false,
                onClick = {},
            )
        } else {
            filteredOptions.forEach { option ->
                val enabled = optionEnabled(option)
                val label = if (!enabled && disabledSuffix != null) {
                    "${optionText(option)} · $disabledSuffix"
                } else {
                    optionText(option)
                }
                DropdownMenuItem(
                    text = { Text(label) },
                    enabled = enabled,
                    onClick = {
                        onSelected(option)
                        dismiss()
                    },
                )
            }
        }

        if (onClear != null || onAddNew != null) HorizontalDivider()
        if (onClear != null) {
            DropdownMenuItem(
                text = { Text(clearLabel) },
                leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
                onClick = {
                    onClear()
                    dismiss()
                },
            )
        }
        if (onAddNew != null) {
            DropdownMenuItem(
                text = { Text(addNewLabel) },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                    dismiss()
                    onAddNew()
                },
            )
        }
    }
}

@Composable
fun <T> SearchableMultiSelectDropdownMenu(
    expanded: Boolean,
    options: List<T>,
    optionText: (T) -> String,
    selectedOptions: List<T>,
    onSelectionChanged: (List<T>) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onAddNew: (() -> Unit)? = null,
    addNewLabel: String = "Add new",
) {
    if (useMobileSelectionSheet) {
        MobileSelectionSheet(
            expanded, options, optionText, onDismissRequest,
            selectedOptions = selectedOptions, onSelectionChanged = onSelectionChanged,
            onAddNew = onAddNew, addNewLabel = addNewLabel,
        )
        return
    }
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val filteredOptions = remember(options, query) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) options else options.filter {
            optionText(it).contains(cleanQuery, ignoreCase = true)
        }
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            query = ""
            withFrameNanos { }
            focusRequester.requestFocus()
            withFrameNanos { }
            keyboardController?.show()
        }
    }

    fun dismiss() {
        keyboardController?.hide()
        onDismissRequest()
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = ::dismiss,
        modifier = modifier.widthIn(min = 280.dp, max = 440.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.focusRequester(focusRequester).widthIn(min = 260.dp, max = 420.dp),
            placeholder = { Text("Search") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
        )

        if (filteredOptions.isEmpty()) {
            DropdownMenuItem(
                text = { Text("No matching results", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                enabled = false,
                onClick = {},
            )
        } else {
            filteredOptions.forEach { option ->
                val selected = option in selectedOptions
                DropdownMenuItem(
                    text = { Text(optionText(option)) },
                    leadingIcon = {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = null,
                        )
                    },
                    onClick = {
                        onSelectionChanged(
                            if (selected) selectedOptions - option else selectedOptions + option,
                        )
                    },
                )
            }
        }

        HorizontalDivider()
        if (selectedOptions.isNotEmpty()) {
            DropdownMenuItem(
                text = { Text("Clear selections") },
                leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
                onClick = { onSelectionChanged(emptyList()) },
            )
        }
        if (onAddNew != null) {
            DropdownMenuItem(
                text = { Text(addNewLabel) },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                    dismiss()
                    onAddNew()
                },
            )
        }
        TextButton(onClick = ::dismiss) {
            Text("Done")
        }
    }
}
