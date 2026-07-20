package com.mostafanema.wahaoa.presentation.incomingpdf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class IncomingDraftType {
    ANNUAL_LEAVE,
    OVERTIME,
    URGENT_WORK,
}

@Composable
fun IncomingPdfChooser(
    document: IncomingPdf,
    onDraftTypeSelected: (IncomingDraftType) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create a draft") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = document.fileName,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Which OA application should use this PDF?")
                Button(
                    onClick = { onDraftTypeSelected(IncomingDraftType.ANNUAL_LEAVE) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.EventAvailable, contentDescription = null)
                    Text("Annual leave")
                }
                OutlinedButton(
                    onClick = { onDraftTypeSelected(IncomingDraftType.OVERTIME) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.AccessTime, contentDescription = null)
                    Text("Overtime")
                }
                OutlinedButton(
                    onClick = { onDraftTypeSelected(IncomingDraftType.URGENT_WORK) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null)
                    Text("Urgent work")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun IncomingPdfErrorDialog(
    message: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PDF import failed") },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        },
    )
}
