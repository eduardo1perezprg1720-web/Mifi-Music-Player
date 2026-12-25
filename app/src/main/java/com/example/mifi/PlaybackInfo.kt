package com.example.mifi

import kotlinx.coroutines.flow.MutableStateFlow

object PlaybackInfo {
    val origin = MutableStateFlow("Música")
    val source = MutableStateFlow("")
    val output = MutableStateFlow("")
    val gain = MutableStateFlow("")
    val outputDevice = MutableStateFlow("")
    val bitPerfect = MutableStateFlow(value = false)
    val deviceSampleRates = MutableStateFlow("")
}

fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
