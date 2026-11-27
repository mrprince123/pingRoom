package com.example.pingroom.util

import android.util.Base64

/** Converts inline image data URLs to a Coil-supported byte array model. */
fun mediaImageModel(value: String): Any {
    if (!value.startsWith("data:", ignoreCase = true)) return value

    val comma = value.indexOf(',')
    if (comma < 0 || !value.substring(0, comma).contains(";base64", ignoreCase = true)) {
        return value
    }

    return try {
        Base64.decode(value.substring(comma + 1), Base64.DEFAULT)
    } catch (_: IllegalArgumentException) {
        value
    }
}
