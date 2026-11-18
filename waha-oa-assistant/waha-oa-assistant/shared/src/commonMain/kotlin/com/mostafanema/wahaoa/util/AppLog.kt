package com.mostafanema.wahaoa.util

object AppLog {
    var swapLogSink: ((String) -> Unit)? = null
    fun debug(tag: String, message: String) {
        val line = "[WahaOA][$tag] $message"
        println(line)
        if (tag == "Swap") runCatching { swapLogSink?.invoke(line) }
    }

    fun error(tag: String, message: String, error: Throwable? = null) {
        println("[WahaOA][$tag][ERROR] $message${error?.message?.let { ": $it" }.orEmpty()}")
    }
}
