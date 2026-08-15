package com.mostafanema.wahaoa.dutiesplanner.shared.ui.preview

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
actual fun rememberPlanImageShareController(): PlanImageShareController {
    val context = LocalContext.current
    return remember(context) { AndroidPlanImageShareController(context) }
}

private class AndroidPlanImageShareController(
    private val context: Context,
) : PlanImageShareController {
    override val actionLabel: String = "Share image"

    override suspend fun share(image: ImageBitmap, fileName: String) {
        val png = withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { output ->
                check(image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "The plan image could not be encoded"
                }
                output.toByteArray()
            }
        }
        val uri = MemoryPlanImageProvider.publish(context, png)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share daily duties plan"))
    }
}

class MemoryPlanImageProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/png"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val bytes = currentPng ?: throw IllegalStateException("No plan image is available")
        val (readSide, writeSide) = ParcelFileDescriptor.createPipe()
        Thread {
            ParcelFileDescriptor.AutoCloseOutputStream(writeSide).use { it.write(bytes) }
        }.start()
        return readSide
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        @Volatile
        private var currentPng: ByteArray? = null

        fun publish(context: Context, png: ByteArray): Uri {
            currentPng = png
            return Uri.parse("content://${context.packageName}.plan-images/Daily_Duties_Plan.png")
        }
    }
}
