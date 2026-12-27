package com.example.mifi

internal data class RestoredPlaybackQueue(
    val mediaIds: List<Long>,
    val currentIndex: Int,
    val positionMs: Long,
)

internal fun parsePlaybackQueueIds(value: String?): List<Long>? {
    if (value.isNullOrBlank()) return null

    val ids = value.split(",").map { it.toLongOrNull() ?: return null }
    return ids.takeIf { it.isNotEmpty() && it.all { id -> id > 0L } }
}

internal fun resolvePlaybackQueue(
    savedMediaIds: List<Long>,
    savedCurrentIndex: Int,
    savedPositionMs: Long,
    availableMediaIds: Set<Long>,
): RestoredPlaybackQueue? {
    if (savedMediaIds.isEmpty()) return null

    val safeCurrentIndex = savedCurrentIndex.coerceIn(savedMediaIds.indices)
    val availableItems = savedMediaIds.mapIndexedNotNull { index, id ->
        if (id in availableMediaIds) index to id else null
    }
    if (availableItems.isEmpty()) return null

    val exactCurrentIndex = availableItems.indexOfFirst { [itemIndex] -> itemIndex == safeCurrentIndex }
    val restoredIndex = when {
        exactCurrentIndex >= 0 -> exactCurrentIndex
        else -> availableItems.indexOfFirst { [itemIndex] -> itemIndex > safeCurrentIndex }
            .takeIf { it >= 0 }
            ?: availableItems.lastIndex
    }

    return RestoredPlaybackQueue(
        mediaIds = availableItems.map { [_, id] -> id },
        currentIndex = restoredIndex,
        positionMs = if (exactCurrentIndex >= 0) savedPositionMs.coerceAtLeast(0L) else 0L,
    )
}
