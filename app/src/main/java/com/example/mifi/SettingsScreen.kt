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