package com.mostafanema.wahaoa

class JVMPlatform: Platform {
    override val name: String = System.getProperty("os.name") ?: "Desktop"
}

actual fun getPlatform(): Platform = JVMPlatform()
