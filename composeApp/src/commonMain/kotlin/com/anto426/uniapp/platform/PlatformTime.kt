package com.anto426.uniapp.platform

import kotlin.time.Clock

fun currentEpochMillis(): Long = Clock.System.now().toEpochMilliseconds()
