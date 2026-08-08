package com.hamgar.soundvibe.core.common

import kotlin.math.ln
import kotlin.math.pow

fun formatStorageSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    val exponent = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(1, units.size)
    val value = bytes / 1024.0.pow(exponent)
    return "${value.formatOneDecimal()} ${units[exponent - 1]}"
}

private fun Double.formatOneDecimal(): String {
    val rounded = (this * 10).toInt() / 10.0
    val whole = rounded.toInt()
    val fraction = ((rounded - whole) * 10).toInt().let { if (it < 0) -it else it }
    return "$whole.$fraction"
}
