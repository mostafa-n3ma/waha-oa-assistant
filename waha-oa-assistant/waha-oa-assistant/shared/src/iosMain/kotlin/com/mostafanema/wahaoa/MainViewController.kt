package com.mostafanema.wahaoa

import androidx.compose.ui.window.ComposeUIViewController
import com.mostafanema.wahaoa.data.di.initKoinIos
import platform.UIKit.UIViewController

private var isKoinInitialized = false

fun MainViewController(): UIViewController {
    if (!isKoinInitialized) {
        initKoinIos()
        isKoinInitialized = true
    }
    return ComposeUIViewController { App() }
}
