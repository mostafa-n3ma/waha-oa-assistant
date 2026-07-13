package com.mostafanema.wahaoa.domain.model

class CaptchaImage(
    bytes: ByteArray,
    val contentType: String = "image/png",
) {
    val bytes: ByteArray = bytes.copyOf()
}
