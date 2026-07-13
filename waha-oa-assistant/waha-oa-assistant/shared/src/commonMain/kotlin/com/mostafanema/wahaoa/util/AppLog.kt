package com.mostafanema.wahaoa.util

object AppLog {
    fun debug(tag: String, message: String) {
        println("[WahaOA][$tag] $message")
    }

    fun error(tag: String, message: String, error: Throwable? = null) {
        println("[WahaOA][$tag][ERROR] $message${error?.message?.let { ": $it" }.orEmpty()}")
    }
}
