package com.hamgar.soundvibe.feature.friends

private const val HUE_BUCKETS = 24

/** Finds the most common colorful hue, ignoring black, white, and transparent cover pixels. */
internal fun selectArtworkTint(pixels: IntArray, width: Int, height: Int): Int? {
    if (width <= 0 || height <= 0 || pixels.size / width < height) return null

    val weights = FloatArray(HUE_BUCKETS)
    val reds = FloatArray(HUE_BUCKETS)
    val greens = FloatArray(HUE_BUCKETS)
    val blues = FloatArray(HUE_BUCKETS)
    val xStep = maxOf(1, width / 64)
    val yStep = maxOf(1, height / 64)

    for (y in 0 until height step yStep) {
        for (x in 0 until width step xStep) {
            val pixel = pixels[y * width + x]
            if ((pixel ushr 24) < 128) continue
            val red = ((pixel ushr 16) and 0xFF) / 255f
            val green = ((pixel ushr 8) and 0xFF) / 255f
            val blue = (pixel and 0xFF) / 255f
            val high = maxOf(red, green, blue)
            val low = minOf(red, green, blue)
            val chroma = high - low
            val luminance = 0.299f * red + 0.587f * green + 0.114f * blue
            if (high == 0f || chroma / high < 0.18f || luminance !in 0.10f..0.92f) continue

            val hue = when (high) {
                red -> (green - blue) / chroma
                green -> (blue - red) / chroma + 2f
                else -> (red - green) / chroma + 4f
            }
            val bucket = (((hue + 6f) % 6f) * HUE_BUCKETS / 6f).toInt().coerceIn(0, HUE_BUCKETS - 1)
            val weight = chroma / high
            weights[bucket] += weight
            reds[bucket] += red * weight
            greens[bucket] += green * weight
            blues[bucket] += blue * weight
        }
    }

    var bestBucket = -1
    var bestWeight = 0f
    for (bucket in 0 until HUE_BUCKETS) {
        val neighborhood = (bucket - 1 + HUE_BUCKETS) % HUE_BUCKETS
        val next = (bucket + 1) % HUE_BUCKETS
        val weight = weights[neighborhood] + weights[bucket] + weights[next]
        if (weight > bestWeight) {
            bestBucket = bucket
            bestWeight = weight
        }
    }
    if (bestBucket < 0) return null

    val neighbors = intArrayOf(
        (bestBucket - 1 + HUE_BUCKETS) % HUE_BUCKETS,
        bestBucket,
        (bestBucket + 1) % HUE_BUCKETS,
    )
    val red = (neighbors.sumOf { reds[it].toDouble() } / bestWeight * 255).toInt().coerceIn(0, 255)
    val green = (neighbors.sumOf { greens[it].toDouble() } / bestWeight * 255).toInt().coerceIn(0, 255)
    val blue = (neighbors.sumOf { blues[it].toDouble() } / bestWeight * 255).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
}
