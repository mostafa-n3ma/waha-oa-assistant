package com.mostafanema.wahaoa.signedforms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.presentation.applications.ApplicationsViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TodoSubmitRoute(
    activeUsername: String?,
    onBack: () -> Unit,
    onSubmit: (OaApplication) -> Unit,
    submitStatus: String?,
    viewModel: ApplicationsViewModel = koinViewModel(),
) {
    val cached by viewModel.applications.collectAsStateWithLifecycle()
    val todo = cached
        .filter { it.bucket == ApplicationBucket.TODO }
        .sortedByDescending { it.applicationDate }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("HR applications to submit", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${todo.size} cached TODO applications • signed in as ${activeUsername ?: "unknown"}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        submitStatus?.let {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator()
                    Text(it)
                }
            }
        }

        if (todo.isEmpty()) {
            Text("No cached HR TODO applications. Refresh the dashboard to sync OA.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(todo, key = { "todo-${it.sourceAccountUsername}-${it.runId}" }) { application ->
                    val owned = !application.sourceAccountUsername.isNullOrBlank() &&
                        application.sourceAccountUsername.equals(activeUsername, ignoreCase = true)
                    TodoSubmitItem(
                        application = application,
                        owned = owned,
                        enabled = owned && submitStatus == null,
                        onSubmit = { onSubmit(application) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoSubmitItem(
    application: OaApplication,
    owned: Boolean,
    enabled: Boolean,
    onSubmit: () -> Unit,
) {
    val dates = application.activityPeriods.let { periods ->
        val start = periods.minOfOrNull { it.start }
        val end = periods.maxOfOrNull { it.endInclusive }
        when {
            start == null -> application.applicationDate?.toString() ?: "Date unavailable"
            end == null || end == start -> start.toString()
            else -> "$start - $end"
        }
    }
    val type = when (application.type) {
        ApplicationType.LEAVE -> "Annual leave"
        ApplicationType.OVERTIME -> "Overtime"
        ApplicationType.URGENT_WORK -> "Urgent work"
        ApplicationType.SWAP -> "Workday / rest day swap"
        ApplicationType.OTHER -> application.workName.ifBlank { "OA application" }
    }
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    application.employeeName ?: application.workName.ifBlank { "Application ${application.runId}" },
                    fontWeight = FontWeight.SemiBold,
                )
                Text("$type • $dates • ID ${application.runId}")
                Text(
                    "Account: ${application.sourceAccountUsername ?: "current account"}",
                    color = if (owned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                if (!owned) {
                    Text(
                        "Sign in with this account to enable Submit.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Button(onClick = onSubmit, enabled = enabled) { Text("Submit") }
        }
    }
}
