package com.example.mifi

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AlphabetIndexBar(
    songs: List<Song>,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val alphabet = remember { ('A'..'Z') + '#' }
    val scope = rememberCoroutineScope()
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var touchY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .width(36.dp)
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .pointerInput(songs) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        touchY = offset.y
                        val totalHeight = size.height.toFloat().coerceAtLeast(1f)
                        val index = ((offset.y / totalHeight) * alphabet.size).toInt().coerceIn(0, alphabet.size - 1)
                        val letter = alphabet[index]
                        activeLetter = letter
                        val targetIndex = songs.indexOfFirst { (_, title) ->
                            val firstChar = title.trim().uppercase().firstOrNull() ?: '#'
                            if (letter == '#') !firstChar.isLetter() else firstChar == letter
                        }
                        if (targetIndex != -1) {
                            scope.launch { listState.scrollToItem(targetIndex) }
                        }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        touchY = change.position.y
                        val totalHeight = size.height.toFloat().coerceAtLeast(1f)
                        val index = ((change.position.y / totalHeight) * alphabet.size).toInt().coerceIn(0, alphabet.size - 1)
                        val letter = alphabet[index]
                        activeLetter = letter
                        val targetIndex = songs.indexOfFirst { (_, title) ->
                            val firstChar = title.trim().uppercase().firstOrNull() ?: '#'
                            if (letter == '#') !firstChar.isLetter() else firstChar == letter
                        }
                        if (targetIndex != -1) {
                            scope.launch { listState.scrollToItem(targetIndex) }
                        }
                    },
                    onDragEnd = { activeLetter = null },
                    onDragCancel = { activeLetter = null },
                )
            },
        contentAlignment = Alignment.CenterEnd,
    ) {
        val containerHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Column(
            modifier = Modifier.fillMaxHeight().padding(end = 4.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            alphabet.forEach { char ->
                Text(
                    text = char.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeLetter == char) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    fontWeight = if (activeLetter == char) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }

        activeLetter?.let { letter ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (-46).dp.roundToPx(),
                            y = (touchY - (containerHeight / 2f)).roundToInt(),
                        )
                    }
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
