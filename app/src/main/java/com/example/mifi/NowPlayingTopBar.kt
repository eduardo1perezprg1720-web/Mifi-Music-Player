package com.example.mifi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.example.mifi.ui.theme.MiFiTheme

@Composable
internal fun NowPlayingTopBar(
    dominantColor: Color,
    playbackOrigin: String = "Música",
    artist: String = "",
    showVolumeButton: Boolean = true,
    onClose: () -> Unit,
) {
    var showVolume by remember { mutableStateOf(value = false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.45f))
                    .clickable(onClick = onClose)
                    .semantics { contentDescription = "Cerrar reproductor" },
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REPRODUCIENDO DESDE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                )
                Text(
                    text = if (artist.isNotBlank()) "${playbackOrigin.ifBlank { "Música" }} · $artist" else playbackOrigin.ifBlank { "Música" },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.95f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showVolumeButton) {
                Box {
                    TopActionButton(
                        icon = PlayerIcons.VolumeUp,
                        contentDescription = "Ajustar volumen",
                        buttonSize = 35.dp,
                        iconSize = 18.dp,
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
            }
        }
    }
}

@Composable
internal fun NowPlayingTrackActionsRow(
    isFavorite: Boolean,
    dominantColor: Color,
    trackActionsEnabled: Boolean,
    albumActionEnabled: Boolean,
    artistActionEnabled: Boolean,
    showVolumeButton: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onToggleFavorite: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onEditTrack: () -> Unit,
    onDeleteTrack: () -> Unit,
    onShowTrackDetails: () -> Unit,
    onShowAlbum: () -> Unit,
    onShowArtist: () -> Unit,
    onSetAs: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    var showMore by remember { mutableStateOf(value = false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TopActionButton(
            icon = if (isFavorite) PlayerIcons.Favorite else PlayerIcons.FavoriteBorder,
            contentDescription = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
            tint = if (isFavorite) MaterialTheme.colorScheme.primary else tint,
            buttonSize = 35.dp,
            iconSize = 18.dp,
            enabled = trackActionsEnabled,
            onClick = onToggleFavorite,
        )
        if (showVolumeButton) {
            var showVolume by remember { mutableStateOf(value = false) }
            Box {
                TopActionButton(
                    icon = PlayerIcons.VolumeUp,
                    contentDescription = "Ajustar volumen",
                    tint = tint,
                    buttonSize = 35.dp,
                    iconSize = 18.dp,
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
        }
        TopActionButton(
            icon = PlayerIcons.Share,
            contentDescription = "Compartir",
            tint = tint,
            buttonSize = 35.dp,
            iconSize = 18.dp,
            enabled = trackActionsEnabled,
            onClick = onShareTrack,
        )
        Box {
            TopActionButton(
                icon = PlayerIcons.MoreVert,
                contentDescription = "Más opciones",
                tint = tint,
                buttonSize = 35.dp,
                iconSize = 18.dp,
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
                    text = { Text("Ecualizador") },
                    leadingIcon = { Icon(PlayerIcons.Equalizer, contentDescription = null) },
                    onClick = { showMore = false; onOpenEqualizer() },
                )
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
                    text = { Text("Añadir a playlist") },
                    leadingIcon = { Icon(PlayerIcons.Add, contentDescription = null) },
                    enabled = trackActionsEnabled,
                    onClick = { showMore = false; onAddToPlaylist() },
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

@Composable
private fun TopActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    buttonSize: Dp = 35.dp,
    iconSize: Dp = 18.dp,
    tint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Preview(name = "Now Playing Track Actions (Dark)", showBackground = true)
@Composable
fun NowPlayingTrackActionsRowPreview() {
    MiFiTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
        ) {
            NowPlayingTrackActionsRow(
                isFavorite = true,
                dominantColor = Color(0xFF6200EE),
                trackActionsEnabled = true,
                albumActionEnabled = true,
                artistActionEnabled = true,
                onToggleFavorite = {},
                onShareTrack = {},
                onOpenEqualizer = {},
                onOpenSleepTimer = {},
                onEditTrack = {},
                onDeleteTrack = {},
                onShowTrackDetails = {},
                onShowAlbum = {},
                onShowArtist = {},
                onSetAs = {},
                onOpenSettings = {},
            ) {}
        }
    }
}

@Preview(name = "Now Playing Track Actions (Light)", showBackground = true)
@Composable
fun NowPlayingTrackActionsRowLightPreview() {
    MiFiTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
        ) {
            NowPlayingTrackActionsRow(
                isFavorite = false,
                dominantColor = Color(0xFF6200EE),
                trackActionsEnabled = true,
                albumActionEnabled = false,
                artistActionEnabled = true,
                onToggleFavorite = {},
                onShareTrack = {},
                onOpenEqualizer = {},
                onOpenSleepTimer = {},
                onEditTrack = {},
                onDeleteTrack = {},
                onShowTrackDetails = {},
                onShowAlbum = {},
                onShowArtist = {},
                onSetAs = {},
                onOpenSettings = {},
            ) {}
        }
    }
}
