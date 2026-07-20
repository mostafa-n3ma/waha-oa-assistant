package com.mostafanema.wahaoa

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mostafanema.wahaoa.data.di.initKoinAndroid
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfInbox

private var isKoinInitialized = false

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (!isKoinInitialized) {
            initKoinAndroid(applicationContext)
            isKoinInitialized = true
        }
        receivePdf(intent)

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receivePdf(intent)
    }

    @Suppress("DEPRECATION")
    private fun receivePdf(intent: Intent?) {
        val sourceIntent = intent ?: return
        val uri = when (sourceIntent.action) {
            Intent.ACTION_SEND -> sourceIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            Intent.ACTION_VIEW -> sourceIntent.data
            else -> null
        } ?: return

        // Avoid importing the same file again after an activity recreation.
        setIntent(Intent())
        Thread {
            runCatching {
                val fileName = queryDisplayName(uri) ?: uri.lastPathSegment ?: "Shared document.pdf"
                val bytes = contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes()
                } ?: error("The shared PDF could not be opened.")
                IncomingPdfInbox.receive(fileName, bytes)
            }.onFailure { error ->
                IncomingPdfInbox.reject(error.message ?: "Importing the shared PDF failed.")
            }
        }.start()
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index) else null
        }
    }.getOrNull()
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
