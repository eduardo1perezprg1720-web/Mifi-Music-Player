package com.example.mifi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(onBack: () -> Unit) {
    val (available, enabled, minMb, maxMb, bands) = EqualizerManager.state.collectAsState().value
    val rgEnabled by ReplayGainManager.enabled.collectAsState()

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(PlayerIcons.Back, contentDescription = "Volver")
            }
            Text(
                "Ecualizador",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { EqualizerManager.reset() },
                enabled = available,
            ) {
                Text("Restablecer")
            }
        }
        HorizontalDivider()

        // Controles de Sonido y EQ
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            SwitchRow("ReplayGain", rgEnabled, enabled = true) { ReplayGainManager.setEnabled(it) }
            Spacer(Modifier.height(4.dp))
            Text(
                "Iguala el volumen entre canciones. Solo actúa en archivos que contienen etiquetas ReplayGain.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            SwitchRow("Ecualizador de audio", enabled, available) {
                EqualizerManager.setEnabled(it)
            }
            Spacer(Modifier.height(8.dp))

            if (!available) {
                Text(
                    "El ecualizador no está disponible en este dispositivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Spacer(Modifier.height(8.dp))
                bands.forEach { (index, freqHz, levelMb) ->
                    val sliderState = remember(index, minMb, maxMb) {
                        SliderState(
                            value = levelMb.toFloat(),
                            trackRange = minMb.toFloat()..maxMb.toFloat(),
                        )
                    }
                    SideEffect {
                        sliderState.value = levelMb.toFloat()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(freqLabel(freqHz), style = MaterialTheme.typography.labelMedium)
                        Text(
                            "%+.1f dB".format(levelMb / 100f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        state = sliderState,
                        onValueChange = {
                            sliderState.value = it
                            EqualizerManager.setBandLevel(index, it.roundToInt())
                        },
                        enabled = enabled,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

private fun freqLabel(hz: Int): String =
    if (hz >= 1000) "%.1f kHz".format(hz / 1000f) else "$hz Hz"
