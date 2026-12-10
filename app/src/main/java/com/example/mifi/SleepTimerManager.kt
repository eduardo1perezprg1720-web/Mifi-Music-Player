package com.example.mifi

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

object SleepTimerManager {
    val remainingMs = MutableStateFlow(0L)
    val isActive = MutableStateFlow(value = false)
    val stopAtEndOfSong = MutableStateFlow(value = false)

    private var timerJob: Job? = null
    private var currentListener: Player.Listener? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    fun startTimer(minutes: Int, player: Player?) {
        stopTimer(player)
        if (minutes <= 0) return

        stopAtEndOfSong.value = false
        val duration = minutes * 60_000L
        remainingMs.value = duration
        isActive.value = true

        timerJob = scope.launch {
            val startTime = System.currentTimeMillis()
            while ((isActive.value) && (remainingMs.value > 0L)) {
                val elapsed = System.currentTimeMillis() - startTime
                val left = (duration - elapsed).coerceAtLeast(0L)
                remainingMs.value = left
                if (left <= 0L) {
                    player?.pause()
                    stopTimer(player)
                    break
                }
                delay(1.seconds)
            }
        }
    }

    fun startAtEndOfSong(player: Player?) {
        stopTimer(player)
        stopAtEndOfSong.value = true
        isActive.value = true

        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if ((stopAtEndOfSong.value) && (isActive.value)) {
                    player?.pause()
                    stopTimer(player)
                }
            }
        }
        currentListener = listener
        player?.addListener(listener)
    }

    fun stopTimer(player: Player? = null) {
        timerJob?.cancel()
        timerJob = null
        currentListener?.let { player?.removeListener(it) }
        currentListener = null
        remainingMs.value = 0L
        isActive.value = false
        stopAtEndOfSong.value = false
    }
}
