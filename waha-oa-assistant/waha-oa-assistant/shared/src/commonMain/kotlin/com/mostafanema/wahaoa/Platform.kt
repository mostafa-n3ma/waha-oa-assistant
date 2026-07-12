package com.mostafanema.wahaoa

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform