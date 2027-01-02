package com.example.mifi

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Stable
internal class SystemMediaVolumeState(private val audioManager: AudioManager) {
    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val isEnabled: Boolean
        get() = !audioManager.isVolumeFixed

    var currentVolume by mutableIntStateOf(readCurrentVolume())
        private set

    val fraction: Float
        get() = currentVolume.toFloat() / maxVolume

    fun refresh() {
        currentVolume = readCurrentVolume()
    }

    fun setFraction(fraction: Float) {
        if (!isEnabled) return
        val requestedVolume = (fraction.coerceIn(0f, 1f) * maxVolume).roundToInt()
        if (requestedVolume != currentVolume) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, requestedVolume, 0)
            currentVolume = requestedVolume
        }
    }

    private fun readCurrentVolume(): Int =
        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
}

@Composable
internal fun SystemVolumeControl(
    dominantColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val volumeState = remember(audioManager) { SystemMediaVolumeState(audioManager) }
    var sliderFraction by remember(volumeState) { mutableFloatStateOf(volumeState.fraction) }
    var isChangingVolume by remember(volumeState) { mutableStateOf(value = false) }

    DisposableEffect(context, volumeState) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                volumeState.refresh()
                if (!isChangingVolume) sliderFraction = volumeState.fraction
            }
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        volumeState.refresh()
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    SystemVolumeSlider(
        value = sliderFraction,
        enabled = volumeState.isEnabled,
        dominantColor = dominantColor,
        onValueChange = { fraction ->
            isChangingVolume = true
            sliderFraction = fraction
            volumeState.setFraction(fraction)
        },
        onValueChangeFinished = {
            isChangingVolume = false
            volumeState.refresh()
            sliderFraction = volumeState.fraction
        },
        modifier = modifier,
    )
}

@Composable
internal fun SystemVolumeSlider(
    value: Float,
    enabled: Boolean,
    dominantColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textColor = if (enabled) {
        dominantColor
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = PlayerIcons.VolumeUp,
                contentDescription = "Volumen",
                tint = textColor,
                modifier = Modifier.size(20.dp),
            )
            WaveformSlider(
                value = value.coerceIn(0f, 1f),
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = 0f..1f,
                dominantColor = textColor,
                modifier = Modifier.weight(1f),
                enabled = enabled,
                sliderContentDescription = "Volumen del dispositivo",
            )
            Text(
                text = "${(value.coerceIn(0f, 1f) * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.width(44.dp),
            )
        }
    }
}
