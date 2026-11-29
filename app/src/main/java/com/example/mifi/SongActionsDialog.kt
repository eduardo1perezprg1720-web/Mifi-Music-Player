package com.example.mifi

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SongActionsDialog(
    song: Song,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToEnd: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        title = { Text(song.title, maxLines = 1) },
        text = {
            Column {
                TextButton(
                    onClick = { onToggleFavorite(); onDismiss() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) { Text(if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos") }
                TextButton(
                    onClick = { onPlayNext(); onDismiss() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) { Text("Reproducir a continuación") }
                TextButton(
                    onClick = { onAddToEnd(); onDismiss() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) { Text("Añadir al final de la cola") }
                TextButton(
                    onClick = { onDelete(); onDismiss() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar de mi teléfono") }
            }
        }
    )
}