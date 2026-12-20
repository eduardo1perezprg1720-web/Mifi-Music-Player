package com.example.mifi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun NowPlayingTopBar(
    dominantColor: Color,
    onClose: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    trackActionsEnabled: Boolean = true,
    albumActionEnabled: Boolean = true,
    artistActionEnabled: Boolean = true,
    onEditTrack: () -> Unit = {},
    onDeleteTrack: () -> Unit = {},
    onShareTrack: () -> Unit = {},
    onShowTrackDetails: () -> Unit = {},
    onShowAlbum: () -> Unit = {},
    onShowArtist: () -> Unit = {},
    onSetAs: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    var showVolume by remember { mutableStateOf(value = false) }
    var showMore by remember { mutableStateOf(value = false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TopActionButton(
            icon = PlayerIcons.ChevronDown,
            contentDescription = "Cerrar reproductor",
            onClick = onClose,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box {
                TopActionButton(
                    icon = PlayerIcons.VolumeUp,
                    contentDescription = "Ajustar volumen",
                ) {
                    showVolume = true
                }
                DropdownMenu(
                    expanded = showVolume,
                    onDismissRequest = { showVolume = false },
                    containerColor = liquidGlassMenuContainerColor(),
                    shape = RoundedCornerShape(16.dp),
                    border = liquidGlassBorder(),
                ) {
                    SystemVolumeControl(
                        dominantColor = dominantColor,
                        modifier = Modifier
                            .width(280.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            TopActionButton(
                icon = PlayerIcons.Equalizer,
                contentDescription = "Ecualizador",
                onClick = onOpenEqualizer,
            )
            Box {
                TopActionButton(
                    icon = PlayerIcons.MoreVert,
                    contentDescription = "Más opciones",
                ) {
                    showMore = true
                }
                DropdownMenu(
                    expanded = showMore,
                    onDismissRequest = { showMore = false },
                    containerColor = liquidGlassMenuContainerColor(),
                    shape = RoundedCornerShape(16.dp),
                    border = liquidGlassBorder(),
                ) {
                    DropdownMenuItem(
                        text = { Text("Editar información") },
                        leadingIcon = { Icon(PlayerIcons.Edit, contentDescription = null) },
                        enabled = trackActionsEnabled,
                        onClick = { showMore = false; onEditTrack() },
                    )
                    DropdownMenuItem(
                        text = {
                            Text("Eliminar de mi teléfono", color = MaterialTheme.colorScheme.error)
                        },
                        leadingIcon = { Icon(PlayerIcons.Delete, contentDescription = null) },
                        enabled = trackActionsEnabled,
                        onClick = { showMore = false; onDeleteTrack() },
                    )
                    DropdownMenuItem(
                        text = { Text("Compartir") },
                        leadingIcon = { Icon(PlayerIcons.Share, contentDescription = null) },
                        enabled = trackActionsEnabled,
                        onClick = { showMore = false; onShareTrack() },
                    )
                    DropdownMenuItem(
                        text = { Text("Detalles de la pista") },
                        leadingIcon = { Icon(PlayerIcons.Info, contentDescription = null) },
                        enabled = trackActionsEnabled,
                        onClick = { showMore = false; onShowTrackDetails() },
                    )
                    DropdownMenuItem(
                        text = { Text("Álbum") },
                        leadingIcon = { Icon(PlayerIcons.Album, contentDescription = null) },
                        enabled = trackActionsEnabled && albumActionEnabled,
                        onClick = { showMore = false; onShowAlbum() },
                    )
                    DropdownMenuItem(
                        text = { Text("Artista") },
                        leadingIcon = { Icon(PlayerIcons.Artist, contentDescription = null) },
                        enabled = trackActionsEnabled && artistActionEnabled,
                        onClick = { showMore = false; onShowArtist() },
                    )
                    DropdownMenuItem(
                        text = { Text("Definir como") },
                        leadingIcon = { Icon(PlayerIcons.Ringtone, contentDescription = null) },
                        enabled = trackActionsEnabled,
                        onClick = { showMore = false; onSetAs() },
                    )
                    DropdownMenuItem(
                        text = { Text("Ajustes") },
                        leadingIcon = { Icon(PlayerIcons.Settings, contentDescription = null) },
                        onClick = { showMore = false; onOpenSettings() },
                    )
                    DropdownMenuItem(
                        text = { Text("Temporizador") },
                        leadingIcon = { Icon(PlayerIcons.Timer, contentDescription = null) },
                        onClick = { showMore = false; onOpenSleepTimer() },
                    )
                }
            }
        }
    }
}

@Composable
private fun TopActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        elevation = 6.dp,
        onClick = onClick,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}
