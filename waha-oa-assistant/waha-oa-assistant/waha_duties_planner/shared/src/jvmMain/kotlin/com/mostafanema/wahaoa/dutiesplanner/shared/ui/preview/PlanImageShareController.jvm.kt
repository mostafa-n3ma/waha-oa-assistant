package com.mostafanema.wahaoa.dutiesplanner.shared.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable

@Composable
actual fun rememberPlanImageShareController(): PlanImageShareController = remember {
    object : PlanImageShareController {
        override val actionLabel: String = "Copy image"

        override suspend fun share(image: ImageBitmap, fileName: String) {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(ImageTransferable(image.toAwtImage()), null)
        }
    }
}

private class ImageTransferable(private val image: Image) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.imageFlavor

    override fun getTransferData(flavor: DataFlavor): Any {
        require(isDataFlavorSupported(flavor)) { "Unsupported clipboard format" }
        return image
    }
}
