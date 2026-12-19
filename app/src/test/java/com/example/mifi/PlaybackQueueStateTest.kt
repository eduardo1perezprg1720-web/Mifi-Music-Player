package com.example.mifi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackQueueStateTest {
    @Test
    fun parsePlaybackQueueIdsRejectsMalformedOrNonpositiveIds() {
        assertNull(parsePlaybackQueueIds(null))
        assertNull(parsePlaybackQueueIds("1,invalid,3"))
        assertNull(parsePlaybackQueueIds("1,0,3"))
    }

    @Test
    fun resolvePlaybackQueueKeepsCurrentSongAndPosition() {
        val restored = resolvePlaybackQueue(
            savedMediaIds = listOf(10L, 20L, 30L),
            savedCurrentIndex = 1,
            savedPositionMs = 12_500L,
            availableMediaIds = setOf(10L, 20L, 30L),
        )

        assertEquals(listOf(10L, 20L, 30L), restored?.mediaIds)
        assertEquals(1, restored?.currentIndex)
        assertEquals(12_500L, restored?.positionMs)
    }

    @Test
    fun resolvePlaybackQueueSelectsNextAvailableSongWhenCurrentWasRemoved() {
        val restored = resolvePlaybackQueue(
            savedMediaIds = listOf(10L, 20L, 30L),
            savedCurrentIndex = 1,
            savedPositionMs = 12_500L,
            availableMediaIds = setOf(10L, 30L),
        )

        assertEquals(listOf(10L, 30L), restored?.mediaIds)
        assertEquals(1, restored?.currentIndex)
        assertEquals(0L, restored?.positionMs)
    }
}
