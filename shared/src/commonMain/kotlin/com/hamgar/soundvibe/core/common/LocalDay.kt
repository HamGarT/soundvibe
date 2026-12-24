package com.hamgar.soundvibe.core.common

private const val MILLIS_PER_DAY = 86_400_000L

fun localDayIndex(): Long = (currentTimeMillis() + currentUtcOffsetMillis()) / MILLIS_PER_DAY
