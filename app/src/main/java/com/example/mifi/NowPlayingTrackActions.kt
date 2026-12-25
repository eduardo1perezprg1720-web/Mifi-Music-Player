package com.example.mifi

import android.media.RingtoneManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun TrackDetailsDialog(
    song: Song,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detalles de la pista") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TrackDetailRow("Título", song.title)
                TrackDetailRow("Artista", song.artist)
                TrackDetailRow("Álbum", song.album)
                TrackDetailRow("Duración", formatTime(song.durationMs))
                TrackDetailRow("Formato", song.mimeType ?: "Desconocido")
                if (song.trackNumber > 0) TrackDetailRow("Pista", song.trackNumber.toString())
                TrackDetailRow("Ubicación", song.dataPath.ifBlank { song.uri.toString() })
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

@Composable
private fun TrackDetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun SetAsDialog(
    onDismiss: () -> Unit,
    onSetAs: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Definir como") },
        text = {
            Column {
                SetAsOption("Tono de llamada", RingtoneManager.TYPE_RINGTONE, onDismiss, onSetAs)
                SetAsOption("Notificación", RingtoneManager.TYPE_NOTIFICATION, onDismiss, onSetAs)
                SetAsOption("Alarma", RingtoneManager.TYPE_ALARM, onDismiss, onSetAs)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun SetAsOption(
    label: String,
    type: Int,
    onDismiss: () -> Unit,
    onSetAs: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onDismiss()
                onSetAs(type)
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun MediaGroupDetailsDialog(
    title: String,
    subtitle: String,
    representativeSongId: Long?,
    artistNameForAvatar: String?,
    songs: List<Song>,
    favorites: Set<Long>,
    currentPlayingId: Long?,
    onDismiss: () -> Unit,
    onPlaySongs: (List<Song>, Int, String) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {
            DetailScreen(
                modifier = Modifier.fillMaxSize(),
                title = title,
                subtitle = subtitle,
                representativeSongId = representativeSongId,
                artistNameForAvatar = artistNameForAvatar,
                songs = songs,
                favorites = favorites,
                currentPlayingId = currentPlayingId,
                onBack = onDismiss,
                onPlaySongs = onPlaySongs,
                onAddNext = onAddNext,
                onAddToEnd = onAddToEnd,
                onDelete = onDelete,
            )
        }
    }
}
