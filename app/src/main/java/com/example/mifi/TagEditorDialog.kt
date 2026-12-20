package com.example.mifi

import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun TagEditorDialog(
    song: Song,
    onDismiss: () -> Unit,
    onSongUpdated: () -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(song.title) }
    var artist by remember { mutableStateOf(song.artist) }
    var album by remember { mutableStateOf(song.album) }
    var pendingValues by remember { mutableStateOf<ContentValues?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }

    fun persistTags(values: ContentValues) {
        try {
            val updatedRows = context.contentResolver.update(song.uri, values, null, null)
            if (updatedRows > 0) {
                onSongUpdated()
                onDismiss()
            } else {
                saveError = "No se pudo actualizar la información de la canción."
            }
        } catch (e: SecurityException) {
            saveError = e.localizedMessage ?: "No se pudo guardar la información de la canción."
        }
    }

    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingValues?.let(::persistTags)
        } else {
            saveError = "No se autorizó la edición de la canción."
        }
        pendingValues = null
    }

    fun saveTags() {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.TITLE, title.trim())
            put(MediaStore.Audio.Media.ARTIST, artist.trim())
            put(MediaStore.Audio.Media.ALBUM, album.trim())
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingValues = values
            val pendingIntent = MediaStore.createWriteRequest(context.contentResolver, listOf(song.uri))
            writeLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } else {
            try {
                val updatedRows = context.contentResolver.update(song.uri, values, null, null)
                if (updatedRows > 0) {
                    onSongUpdated()
                    onDismiss()
                } else {
                    saveError = "No se pudo actualizar la información de la canción."
                }
            } catch (e: RecoverableSecurityException) {
                pendingValues = values
                writeLauncher.launch(
                    IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build(),
                )
            } catch (e: SecurityException) {
                saveError = e.localizedMessage ?: "No se pudo guardar la información de la canción."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar etiquetas de la canción") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artista") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Álbum") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                saveError?.let { error ->
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { saveTags() }, enabled = title.isNotBlank()) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
