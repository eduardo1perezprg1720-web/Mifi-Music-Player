package com.example.mifi

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

private sealed class SettingsDestination {
    object Main : SettingsDestination()
    object Theme : SettingsDestination()
    object Equalizer : SettingsDestination()
}

@Composable
fun SettingsScreen(onClose: () -> Unit) {
    var destination by remember { mutableStateOf<SettingsDestination>(SettingsDestination.Main) }
    val context = LocalContext.current
    val version = remember { appVersion(context) }
    val outputDevice by PlaybackInfo.outputDevice.collectAsState()

    var showSleepTimer by remember { mutableStateOf(value = false) }
    if (showSleepTimer) {
        SleepTimerDialog(player = null) { showSleepTimer = false }
    }

    var showCrossfade by remember { mutableStateOf(value = false) }
    if (showCrossfade) {
        CrossfadeDialog { showCrossfade = false }
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateDialogInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showUpToDateDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun checkForUpdatesManually() {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        scope.launch {
            var foundNewVersion = false
            UpdateChecker.checkForUpdate(context, version) { newVer, url ->
                foundNewVersion = true
                updateDialogInfo = newVer to url
            }
            isCheckingUpdate = false
            if (!foundNewVersion) {
                showUpToDateDialog = true
            }
        }
    }

    if (updateDialogInfo != null) {
        val (newVer, url) = updateDialogInfo!!
        AlertDialog(
            onDismissRequest = { updateDialogInfo = null },
            title = { Text("¡Nueva versión disponible! (v$newVer)") },
            text = { Text("Hay una nueva actualización de MiFi publicada en GitHub. ¿Deseas descargarla ahora?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        UpdateChecker.downloadAndInstall(context, url)
                        updateDialogInfo = null
                    },
                ) {
                    Text("Descargar")
                }
            },
            dismissButton = {
                TextButton(onClick = { updateDialogInfo = null }) {
                    Text("Más tarde")
                }
            },
        )
    }

    if (showUpToDateDialog) {
        AlertDialog(
            onDismissRequest = { showUpToDateDialog = false },
            title = { Text("MiFi está actualizado") },
            text = { Text("Ya tienes instalada la versión más reciente (v$version).") },
            confirmButton = {
                TextButton(onClick = { showUpToDateDialog = false }) {
                    Text("Aceptar")
                }
            }
        )
    }

    BackHandler(enabled = destination == SettingsDestination.Main) {
        onClose()
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            BackgroundSurface {
                when (destination) {
                    SettingsDestination.Main -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onClose) {
                                    Icon(PlayerIcons.Back, contentDescription = "Volver")
                                }
                                Text(
                                    "Ajustes",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider()

                            // Opciones principales de Ajustes
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 8.dp)
                            ) {
                                ListItem(
                                    modifier = Modifier.clickable { destination = SettingsDestination.Theme },
                                    leadingContent = {
                                        Icon(
                                            PlayerIcons.Theme,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("Tema") },
                                    supportingContent = { Text("Personaliza la apariencia visual de la aplicación") }
                                )
                                HorizontalDivider()

                                ListItem(
                                    modifier = Modifier.clickable { destination = SettingsDestination.Equalizer },
                                    leadingContent = {
                                        Icon(
                                            PlayerIcons.Equalizer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("Ecualizador") },
                                    supportingContent = { Text("Ajusta el sonido y los efectos de audio") }
                                )
                                HorizontalDivider()

                                ListItem(
                                    modifier = Modifier.clickable { showSleepTimer = true },
                                    leadingContent = {
                                        Icon(
                                            PlayerIcons.Timer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("Temporizador de apagado") },
                                    supportingContent = {
                                        val isTimerActive by SleepTimerManager.isActive.collectAsState()
                                        val remainingMs by SleepTimerManager.remainingMs.collectAsState()
                                        val stopAtEnd by SleepTimerManager.stopAtEndOfSong.collectAsState()
                                        val text = when {
                                            stopAtEnd -> "Al finalizar canción actual"
                                            isTimerActive -> "Quedan ${formatTime(remainingMs)}"
                                            else -> "Desactivado"
                                        }
                                        Text(text)
                                    }
                                )
                                HorizontalDivider()

                                ListItem(
                                    modifier = Modifier.clickable { showCrossfade = true },
                                    leadingContent = {
                                        Icon(
                                            PlayerIcons.Shuffle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("Transición de audio (Crossfade)") },
                                    supportingContent = {
                                        val durationSec by CrossfadeManager.durationSec.collectAsState()
                                        Text(if (durationSec == 0) "Desactivado" else "$durationSec segundos")
                                    }
                                )
                                HorizontalDivider()

                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            PlayerIcons.Queue,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("Dispositivo de salida") },
                                    supportingContent = { Text(outputDevice) }
                                )
                                HorizontalDivider()

                                ListItem(
                                    modifier = Modifier.clickable(enabled = !isCheckingUpdate) {
                                        checkForUpdatesManually()
                                    },
                                    leadingContent = {
                                        Icon(
                                            PlayerIcons.Settings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("Buscar actualizaciones") },
                                    supportingContent = {
                                        Text(if (isCheckingUpdate) "Comprobando..." else "Comprueba si hay una nueva versión disponible")
                                    },
                                    trailingContent = {
                                        if (isCheckingUpdate) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp
                                            )
                                        }
                                    }
                                )
                                HorizontalDivider()

                                Spacer(Modifier.weight(1f))

                                Text(
                                    "MiFi v$version",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    SettingsDestination.Theme -> {
                        ThemeScreen(onBack = { destination = SettingsDestination.Main })
                    }
                    SettingsDestination.Equalizer -> {
                        EqualizerScreen(onBack = { destination = SettingsDestination.Main })
                    }
                }
            }
        }
    }
}

@Composable
fun CrossfadeDialog(onDismiss: () -> Unit) {
    val durationSec by CrossfadeManager.durationSec.collectAsState()
    val options = listOf(0, 3, 5, 8, 10, 12)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transición entre canciones (Crossfade)") },
        text = {
            Column {
                Text("Selecciona la duración de la transición:")
                Spacer(Modifier.height(12.dp))
                options.forEach { sec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                CrossfadeManager.setDuration(sec)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = sec == durationSec,
                            onClick = {
                                CrossfadeManager.setDuration(sec)
                                onDismiss()
                            }
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(if (sec == 0) "Desactivado (Sin fundido)" else "$sec segundos")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
fun ThemeScreen(onBack: () -> Unit) {
    val current by ThemeManager.mode.collectAsState()
    val options = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ThemeMode.entries
        } else {
            ThemeMode.entries.filter { it != ThemeMode.DYNAMIC }
        }
    }

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(PlayerIcons.Back, contentDescription = "Volver")
            }
            Text(
                "Tema y Apariencia",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider()

        // Lista de opciones de Tema
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp)
        ) {
            options.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { ThemeManager.setMode(option) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = option == current,
                        onClick = { ThemeManager.setMode(option) }
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}
