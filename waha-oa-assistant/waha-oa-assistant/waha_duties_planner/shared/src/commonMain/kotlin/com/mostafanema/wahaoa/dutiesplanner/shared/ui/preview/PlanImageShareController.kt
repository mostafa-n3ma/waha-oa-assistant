package com.mostafanema.wahaoa.dutiesplanner.shared.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

interface PlanImageShareController {
    val actionLabel: String

    suspend fun share(image: ImageBitmap, fileName: String)
}

@Composable
expect fun rememberPlanImageShareController(): PlanImageShareController
