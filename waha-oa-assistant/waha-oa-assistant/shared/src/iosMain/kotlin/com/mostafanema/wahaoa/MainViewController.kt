package com.mostafanema.wahaoa

import androidx.compose.ui.window.ComposeUIViewController
import com.mostafanema.wahaoa.data.di.initKoinIos
import platform.UIKit.UIViewController

private var isKoinInitialized = false
internal var iosRootViewController: UIViewController? = null

fun MainViewController(): UIViewController {
    if (!isKoinInitialized) {
        initKoinIos()
        isKoinInitialized = true
    }
    return ComposeUIViewController { App() }.also { iosRootViewController = it }
}
