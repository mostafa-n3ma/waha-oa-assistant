@file:OptIn(
    kotlinx.cinterop.BetaInteropApi::class,
    kotlinx.cinterop.ExperimentalForeignApi::class,
)

package com.mostafanema.wahaoa.dutiesplanner.shared.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIImage
import platform.UIKit.UIModalPresentationPageSheet

@Composable
actual fun rememberPlanImageShareController(): PlanImageShareController {
    val presentingController = LocalUIViewController.current
    return remember(presentingController) {
        object : PlanImageShareController {
            override val actionLabel: String = "Share image"

            override suspend fun share(image: ImageBitmap, fileName: String) {
                val png = Image.makeFromBitmap(image.asSkiaBitmap())
                    .encodeToData(EncodedImageFormat.PNG)
                    ?.bytes
                    ?: error("The plan image could not be encoded")
                val data = png.toNSData()
                val uiImage = UIImage.imageWithData(data) ?: error("The plan image could not be prepared")
                val shareController = UIActivityViewController(
                    activityItems = listOf(uiImage),
                    applicationActivities = null,
                )
                shareController.modalPresentationStyle = UIModalPresentationPageSheet
                presentingController.presentViewController(shareController, animated = true, completion = null)
            }
        }
    }
}

private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
    NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
}
