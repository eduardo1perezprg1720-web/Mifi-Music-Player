package com.example.mifi

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.mifi.ui.theme.MiFiTheme

@Composable
fun SleepTimerDialog(
    player: Player?,
    onDismiss: () -> Unit
) {
    val isActive by SleepTimerManager.isActive.collectAsState()
    val remainingMs by SleepTimerManager.remainingMs.collectAsState()
    val stopAtEndOfSong by SleepTimerManager.stopAtEndOfSong.collectAsState()

    val options = listOf(15, 30, 45, 60, 90)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Temporizador de apagado") },
        text = {
            Column {
                if (isActive) {
                    val text = if (stopAtEndOfSong) {
                        "Se detendrá al finalizar la canción actual"
                    } else {
                        "Tiempo restante: ${formatTime(remainingMs)}"
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            SleepTimerManager.stopTimer(player)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Desactivar temporizador")
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Text("Selecciona una duración:", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))

                options.forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                SleepTimerManager.startTimer(mins, player)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$mins minutos", style = MaterialTheme.typography.bodyLarge)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            SleepTimerManager.startAtEndOfSong(player)
                            onDismiss()
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Al finalizar la canción actual", style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun SleepTimerDialogPreview() {
    MiFiTheme {
        SleepTimerDialog(
            player = null,
            onDismiss = {}
        )
    }
}

