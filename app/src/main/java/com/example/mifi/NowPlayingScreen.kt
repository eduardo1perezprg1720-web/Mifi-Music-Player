package com.example.mifi

import android.content.ClipData
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.session.MediaController
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun WaveformSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    dominantColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    sliderContentDescription: String? = null,
) {
    val maxValue = valueRange.endInclusive.coerceAtLeast(1f)
    val sliderSemantics = sliderContentDescription?.let { description ->
        Modifier.semantics { contentDescription = description }
    } ?: Modifier
    val currentValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val sliderState = remember(valueRange) {
        SliderState(value = currentValue, trackRange = valueRange)
    }
    SideEffect {
        if ((!sliderState.isDragging) && (sliderState.value != currentValue)) {
            sliderState.value = currentValue
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
        ) {
            val width = size.width
            val height = size.height
            val progressFraction = (sliderState.value / maxValue).coerceIn(0f, 1f)
            val activeWidth = width * progressFraction
            val centerY = height * 0.5f

            // 1. Pista inactiva (barra gris redondeada)
            drawLine(
                color = Color.Gray.copy(alpha = 0.35f),
                start = Offset(0f, centerY),
                end = Offset(width, centerY),
                strokeWidth = 6.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )

            // 2. Pista activa en color de acento
            if (activeWidth > 0f) {
                drawLine(
                    color = dominantColor,
                    start = Offset(0f, centerY),
                    end = Offset(activeWidth, centerY),
                    strokeWidth = 6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }

            // 3. Indicador del valor actual con halo y anillo blanco
            val thumbRadius = 9.dp.toPx()

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        dominantColor.copy(alpha = 0.65f),
                        dominantColor.copy(alpha = 0.25f),
                        Color.Transparent,
                    ),
                    center = Offset(activeWidth, centerY),
                    radius = thumbRadius * 2.8f,
                ),
                radius = thumbRadius * 2.8f,
                center = Offset(activeWidth, centerY),
            )

            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(activeWidth, centerY),
            )

            drawCircle(
                color = dominantColor,
                radius = thumbRadius * 0.7f,
                center = Offset(activeWidth, centerY),
            )
        }

        Slider(
            state = sliderState,
            onValueChange = { newValue ->
                sliderState.value = newValue
                onValueChange(newValue)
            },
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().then(sliderSemantics),
        )
    }
}

@Composable
fun NowPlayingScreen(
    controller: MediaController,
    librarySongs: List<Song>,
    onDeleteSong: (Song) -> Unit,
    onSongUpdated: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlaySongs: (List<Song>, Int, String) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onClose: () -> Unit,
) {
    val ui = rememberPlayerUiState(controller)
    var isSeeking by remember { mutableStateOf(value = false) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    val favorites by FavoritesManager.ids.collectAsState()

    val backgroundImage = ui.art
    val dominantColor = rememberDominantColor(ui.art)

    val metadata = ui.mediaItem?.mediaMetadata
    val currentId = ui.mediaItem?.mediaId?.toLongOrNull()
    val isFavorite = (currentId != null) && (currentId in favorites)
    val currentSong = remember(librarySongs, currentId) {
        librarySongs.firstOrNull { [id] -> id == currentId }
    }
    val albumInfo = remember(librarySongs, currentSong?.id) {
        currentSong?.let { [songId] ->
            librarySongs.toAlbums().firstOrNull { [_, _, albumSongs] ->
                albumSongs.any { [id] -> id == songId }
            }
        }
    }
    val artistInfo = remember(librarySongs, currentSong?.id) {
        currentSong?.let { [songId] ->
            librarySongs.toArtists().firstOrNull { [_, artistSongs] ->
                artistSongs.any { [id] -> id == songId }
            }
        }
    }

    val audioSource by PlaybackInfo.source.collectAsState()
    val playbackOrigin by PlaybackInfo.origin.collectAsState()

    val context = LocalContext.current

    val cyclePlaybackMode = {
        val [isShuffleEnabled, repeatMode] = nextPlaybackMode(
            PlaybackModeState(
                isShuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
            ),
        )
        controller.shuffleModeEnabled = isShuffleEnabled
        controller.repeatMode = repeatMode
    }

    var pendingSetAs by remember { mutableStateOf<Pair<Uri, Int>?>(null) }
    var setAsError by remember { mutableStateOf<String?>(null) }

    fun applySetAs(uri: Uri, type: Int) {
        try {
            RingtoneManager.setActualDefaultRingtoneUri(context, type, uri)
            Toast.makeText(context, "Se actualizó el sonido predeterminado.", Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            setAsError = e.localizedMessage ?: "No se pudo definir el sonido predeterminado."
        }
    }

    val writeSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val request = pendingSetAs
        pendingSetAs = null
        if (request != null) {
            if (Settings.System.canWrite(context)) {
                applySetAs(request.first, request.second)
            } else {
                setAsError = "Se necesita permiso de escritura en Ajustes del sistema."
            }
        }
    }

    fun setSongAs(song: Song, type: Int) {
        if (Settings.System.canWrite(context)) {
            applySetAs(song.uri, type)
        } else {
            pendingSetAs = song.uri to type
            writeSettingsLauncher.launch(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
        }
    }

    fun shareSong(song: Song) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = song.mimeType?.takeIf { it.contains('/') } ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, song.uri)
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            clipData = ClipData.newRawUri(song.title, song.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartir canción"))
    }

    var showLyrics by remember { mutableStateOf(value = false) }
    var lyricsResult by remember { mutableStateOf<LyricsResult?>(null) }
    var isLoadingLyrics by remember { mutableStateOf(value = false) }

    LaunchedEffect(ui.mediaItem?.mediaId) {
        isLoadingLyrics = true
        lyricsResult = LyricsManager.loadLyrics(context, ui.mediaItem)
        isLoadingLyrics = false
    }

    var showQueue by remember { mutableStateOf(value = false) }
    if (showQueue) {
        QueueScreen(controller, ui, dominantColor = dominantColor) { showQueue = false }
    }

    var showAddToPlaylist by remember { mutableStateOf(value = false) }
    if ((showAddToPlaylist) && (currentId != null)) {
        AddToPlaylistDialog(songId = currentId) { showAddToPlaylist = false }
    }

    var showTagEditor by remember { mutableStateOf(value = false) }
    if ((showTagEditor) && (currentSong != null)) {
        TagEditorDialog(
            song = currentSong,
            onDismiss = { showTagEditor = false },
            onSongUpdated = onSongUpdated,
        )
    }

    var showDeleteConfirmation by remember { mutableStateOf(value = false) }
    if ((showDeleteConfirmation) && (currentSong != null)) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Eliminar canción") },
            text = { Text("¿Eliminar “${currentSong.title}” de tu teléfono?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteSong(currentSong)
                    },
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancelar") }
            },
        )
    }

    var showTrackDetails by remember { mutableStateOf(value = false) }
    if ((showTrackDetails) && (currentSong != null)) {
        TrackDetailsDialog(song = currentSong) { showTrackDetails = false }
    }

    var showSetAs by remember { mutableStateOf(value = false) }
    if (showSetAs) {
        SetAsDialog(onDismiss = { showSetAs = false }) { type ->
            currentSong?.let { setSongAs(it, type) }
        }
    }

    setAsError?.let { error ->
        AlertDialog(
            onDismissRequest = { setAsError = null },
            title = { Text("No se pudo definir el sonido") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = { setAsError = null }) { Text("Aceptar") }
            },
        )
    }

    var showAlbumDetails by remember { mutableStateOf(value = false) }
    if ((showAlbumDetails) && (albumInfo != null)) {
        MediaGroupDetailsDialog(
            title = albumInfo.name,
            subtitle = albumInfo.artist,
            representativeSongId = albumInfo.representativeSongId,
            artistNameForAvatar = null,
            songs = albumInfo.songs,
            favorites = favorites,
            currentPlayingId = currentId,
            onDismiss = { showAlbumDetails = false },
            onPlaySongs = onPlaySongs,
            onAddNext = onAddNext,
            onAddToEnd = onAddToEnd,
            onDelete = onDeleteSong,
        )
    }

    var showArtistDetails by remember { mutableStateOf(value = false) }
    if ((showArtistDetails) && (artistInfo != null)) {
        MediaGroupDetailsDialog(
            title = artistInfo.name,
            subtitle = "${artistInfo.songs.size} canciones",
            representativeSongId = artistInfo.representativeSongId,
            artistNameForAvatar = artistInfo.name,
            songs = artistInfo.songs,
            favorites = favorites,
            currentPlayingId = currentId,
            onDismiss = { showArtistDetails = false },
            onPlaySongs = onPlaySongs,
            onAddNext = onAddNext,
            onAddToEnd = onAddToEnd,
            onDelete = onDeleteSong,
        )
    }

    var showEqualizer by remember { mutableStateOf(value = false) }
    if (showEqualizer) {
        Dialog(
            onDismissRequest = { showEqualizer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.85f),
                shape = RoundedCornerShape(24.dp),
            ) {
                EqualizerScreen { showEqualizer = false }
            }
        }
    }

    var showSleepTimer by remember { mutableStateOf(value = false) }
    if (showSleepTimer) {
        SleepTimerDialog(player = controller) { showSleepTimer = false }
    }

    val offsetY = remember { Animatable(0f) }
    val swipeOffsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    offsetY.snapTo((offsetY.value + dragAmount).coerceAtLeast(0f))
                                }
                            },
                            onDragEnd = {
                                scope.launch {
                                    if (offsetY.value > dismissThresholdPx) {
                                        onClose()
                                    } else {
                                        offsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessLow,
                                            ),
                                        )
                                    }
                                }
                            },
                        )
                    },
            ) {
                // Fondo difuminado
                Crossfade(
                    targetState = backgroundImage,
                    animationSpec = tween(durationMillis = 400),
                    label = "BgCrossfade",
                ) { art ->
                    if (art != null) {
                        Image(
                            bitmap = art,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .let {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) it.blur(60.dp) else it
                                },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    MaterialTheme.colorScheme.background.copy(
                                        alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.55f else 0.82f,
                                    ),
                                ),
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val isLandscape = maxWidth > maxHeight

                    if (isLandscape) {
                        // ==========================================
                        // DISEÑO HORIZONTAL (Dos columnas: Móvil o Tablet)
                        // ==========================================
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Columna Izquierda: Carátula / Letras
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(0.80f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .pointerInput(Unit) {
                                        detectTapGestures { showLyrics = !showLyrics }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!showLyrics) {
                                    Crossfade(
                                        targetState = ui.art,
                                        animationSpec = tween(durationMillis = 400),
                                        label = "TabletArtCrossfade",
                                    ) { art ->
                                        art?.let {
                                            Image(
                                                bitmap = it,
                                                contentDescription = "Carátula",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(16.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Black.copy(alpha = 0.55f),
                                    ) {
                                        Text(
                                            "Toca para ver letra",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                } else {
                                    LyricsView(
                                        lyricsResult = lyricsResult,
                                        isLoading = isLoadingLyrics,
                                        positionMs = ui.positionMs,
                                        dominantColor = dominantColor,
                                    ) { timeMs -> controller.seekTo(timeMs) }
                                }
                            }

                            // Columna Derecha: Controles, Metadatos y Sliders
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(0.85f),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.Start,
                            ) {
                                NowPlayingTopBar(
                                    dominantColor = dominantColor,
                                    playbackOrigin = playbackOrigin,
                                    artist = metadata?.artist?.toString().orEmpty(),
                                    onClose = onClose,
                                )

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = metadata?.title?.toString().orEmpty(),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.headlineSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        NowPlayingTrackActionsRow(
                                            isFavorite = isFavorite,
                                            dominantColor = dominantColor,
                                            trackActionsEnabled = currentSong != null,
                                            albumActionEnabled = albumInfo != null,
                                            artistActionEnabled = artistInfo != null,
                                            onToggleFavorite = {
                                                currentId?.let { FavoritesManager.toggle(it) }
                                            },
                                            onShareTrack = { currentSong?.let(::shareSong) },
                                            onOpenEqualizer = { showEqualizer = true },
                                            onOpenSleepTimer = { showSleepTimer = true },
                                            onEditTrack = { showTagEditor = true },
                                            onDeleteTrack = { showDeleteConfirmation = true },
                                            onShowTrackDetails = { showTrackDetails = true },
                                            onShowAlbum = { showAlbumDetails = true },
                                            onShowArtist = { showArtistDetails = true },
                                            onSetAs = { showSetAs = true },
                                            onOpenSettings = onOpenSettings,
                                        ) {
                                            showAddToPlaylist = true
                                        }
                                    }
                                    Text(
                                        metadata?.artist?.toString().orEmpty(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }

                                Column {
                                    val maxValue = ui.durationMs.coerceAtLeast(1L).toFloat()
                                    WaveformSlider(
                                        value = if (isSeeking) seekValue else ui.positionMs.toFloat(),
                                        onValueChange = {
                                            isSeeking = true
                                            seekValue = it
                                        },
                                        onValueChangeFinished = {
                                            controller.seekTo(seekValue.toLong())
                                            ui.positionMs = seekValue.toLong()
                                            isSeeking = false
                                        },
                                        valueRange = 0f..maxValue,
                                        dominantColor = dominantColor,
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = formatTime(if (isSeeking) seekValue.toLong() else ui.positionMs),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        if (audioSource.isNotEmpty()) {
                                            Surface(
                                                modifier = Modifier.weight(2f),
                                                shape = RoundedCornerShape(12.dp),
                                                color = dominantColor.copy(alpha = 0.2f),
                                                border = BorderStroke(1.dp, dominantColor.copy(alpha = 0.5f)),
                                            ) {
                                                Text(
                                                    text = audioSource,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = dominantColor,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        } else {
                                            Spacer(Modifier.weight(2f))
                                        }
                                        Text(
                                            text = formatTime(ui.durationMs),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.labelMedium,
                                            textAlign = TextAlign.End,
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))

                                    NowPlayingPlaybackControls(
                                        isLandscape = true,
                                        isPlaying = ui.isPlaying,
                                        isShuffleActive = ui.shuffle,
                                        repeatMode = ui.repeatMode,
                                        dominantColor = dominantColor,
                                        onCyclePlaybackMode = cyclePlaybackMode,
                                        onPrevious = { controller.seekToPrevious() },
                                        onPlayPause = { if (ui.isPlaying) controller.pause() else controller.play() },
                                        onNext = { controller.seekToNext() },
                                        onToggleLyrics = { showLyrics = !showLyrics },
                                        isLyricsVisible = showLyrics,
                                    )

                                    NowPlayingUtilityActions(
                                        trackActionsEnabled = currentSong != null,
                                        onShowQueue = { showQueue = true },
                                        onAddToPlaylist = { showAddToPlaylist = true },
                                    ) {
                                        showTrackDetails = true
                                    }
                                }
                            }
                        }
                    } else {
                        // ==========================================
                        // DISEÑO ESTÁNDAR PARA MÓVILES (Vertical)
                        // ==========================================
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NowPlayingTopBar(
                                dominantColor = dominantColor,
                                playbackOrigin = playbackOrigin,
                                artist = metadata?.artist?.toString().orEmpty(),
                                onClose = onClose,
                            )

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val side = minOf(maxWidth, maxHeight) * 0.85f
                                Box(
                                    modifier = Modifier
                                        .size(side)
                                        .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .pointerInput(Unit) {
                                            detectTapGestures { showLyrics = !showLyrics }
                                        }
                                        .pointerInput(Unit) {
                                            detectHorizontalDragGestures(
                                                onHorizontalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    scope.launch {
                                                        swipeOffsetX.snapTo(
                                                            (swipeOffsetX.value + dragAmount).coerceIn(-350f, 350f),
                                                        )
                                                    }
                                                },
                                                onDragEnd = {
                                                    scope.launch {
                                                        val currentOffset = swipeOffsetX.value
                                                        if (currentOffset < -100f) {
                                                            controller.seekToNext()
                                                        } else if (currentOffset > 100f) {
                                                            controller.seekToPrevious()
                                                        }
                                                        swipeOffsetX.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                stiffness = Spring.StiffnessLow,
                                                            ),
                                                        )
                                                    }
                                                },
                                                onDragCancel = {
                                                    scope.launch {
                                                        swipeOffsetX.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                stiffness = Spring.StiffnessLow,
                                                            ),
                                                        )
                                                    }
                                                },
                                            )
                                        },
                                ) {
                                    if (!showLyrics) {
                                        Crossfade(
                                            targetState = ui.art,
                                            animationSpec = tween(durationMillis = 400),
                                            label = "MainArtCrossfade",
                                        ) { art ->
                                            art?.let {
                                                Image(
                                                    bitmap = it,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(12.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.Black.copy(alpha = 0.55f),
                                        ) {
                                            Text(
                                                "Letra",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    } else {
                                        LyricsView(
                                            lyricsResult = lyricsResult,
                                            isLoading = isLoadingLyrics,
                                            positionMs = ui.positionMs,
                                            dominantColor = dominantColor,
                                        ) { timeMs -> controller.seekTo(timeMs) }
                                    }
                                }
                            }

                            Spacer(Modifier.height(3.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = metadata?.title?.toString().orEmpty(),
                                    modifier = Modifier.weight(1f).basicMarquee(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    maxLines = 1,
                                )
                                NowPlayingTrackActionsRow(
                                    isFavorite = isFavorite,
                                    dominantColor = dominantColor,
                                    trackActionsEnabled = currentSong != null,
                                    albumActionEnabled = albumInfo != null,
                                    artistActionEnabled = artistInfo != null,
                                    onToggleFavorite = {
                                        currentId?.let { FavoritesManager.toggle(it) }
                                    },
                                    onShareTrack = { currentSong?.let(::shareSong) },
                                    onOpenEqualizer = { showEqualizer = true },
                                    onOpenSleepTimer = { showSleepTimer = true },
                                    onEditTrack = { showTagEditor = true },
                                    onDeleteTrack = { showDeleteConfirmation = true },
                                    onShowTrackDetails = { showTrackDetails = true },
                                    onShowAlbum = { showAlbumDetails = true },
                                    onShowArtist = { showArtistDetails = true },
                                    onSetAs = { showSetAs = true },
                                    onOpenSettings = onOpenSettings,
                                ) {
                                    showAddToPlaylist = true
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                metadata?.artist?.toString().orEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )

                            Spacer(Modifier.height(14.dp))
                            val maxValue = ui.durationMs.coerceAtLeast(1L).toFloat()
                            WaveformSlider(
                                value = if (isSeeking) seekValue else ui.positionMs.toFloat(),
                                onValueChange = {
                                    isSeeking = true
                                    seekValue = it
                                },
                                onValueChangeFinished = {
                                    controller.seekTo(seekValue.toLong())
                                    ui.positionMs = seekValue.toLong()
                                    isSeeking = false
                                },
                                valueRange = 0f..maxValue,
                                dominantColor = dominantColor,
                            )

                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatTime(if (isSeeking) seekValue.toLong() else ui.positionMs),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                if (audioSource.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier.weight(2f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = dominantColor.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, dominantColor.copy(alpha = 0.5f)),
                                    ) {
                                        Text(
                                            text = audioSource,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = dominantColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(2f))
                                }
                                Text(
                                    text = formatTime(ui.durationMs),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.End,
                                )
                            }

                            Spacer(Modifier.weight(0.15f))
                            NowPlayingPlaybackControls(
                                isLandscape = false,
                                isPlaying = ui.isPlaying,
                                isShuffleActive = ui.shuffle,
                                repeatMode = ui.repeatMode,
                                dominantColor = dominantColor,
                                onCyclePlaybackMode = cyclePlaybackMode,
                                onPrevious = { controller.seekToPrevious() },
                                onPlayPause = { if (ui.isPlaying) controller.pause() else controller.play() },
                                onNext = { controller.seekToNext() },
                                onToggleLyrics = { showLyrics = !showLyrics },
                                isLyricsVisible = showLyrics,
                            )

                            Spacer(Modifier.height(18.dp))
                            NowPlayingUtilityActions(
                                trackActionsEnabled = currentSong != null,
                                onShowQueue = { showQueue = true },
                                onAddToPlaylist = { showAddToPlaylist = true },
                            ) {
                                showTrackDetails = true
                            }
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsView(
    lyricsResult: LyricsResult?,
    isLoading: Boolean,
    positionMs: Long,
    dominantColor: Color,
    onSeekTo: (Long) -> Unit,
) {
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant

    val activeColor = remember(dominantColor, surfaceColor) {
        val domLuminance = dominantColor.luminance()
        val bgLuminance = surfaceColor.luminance()
        if (kotlin.math.abs(domLuminance - bgLuminance) < 0.25f) {
            if (bgLuminance < 0.5f) Color(0xFFFFD700) else Color(0xFF8A6D1A)
        } else {
            dominantColor
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceColor)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(color = activeColor)
            }
            (lyricsResult == null) || (lyricsResult.lines.isEmpty()) -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        "Sin letra sincronizada",
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Coloca un archivo .lrc o asegúrate de que la canción tenga la letra incrustada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            !lyricsResult.isSynced -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 24.dp),
                ) {
                    items(lyricsResult.lines) { [_, text] ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            else -> {
                val lines = lyricsResult.lines
                val activeIndex = remember(lines, positionMs) {
                    lines.indexOfLast { [timeMs, _] -> timeMs <= positionMs }.coerceAtLeast(0)
                }
                val listState = rememberLazyListState()

                LaunchedEffect(activeIndex) {
                    if (lines.isNotEmpty()) {
                        listState.animateScrollToItem(
                            index = (activeIndex - 2).coerceAtLeast(0),
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 60.dp),
                ) {
                    itemsIndexed(
                        lines,
                        key = { index, [timeMs, _] -> index to timeMs },
                    ) { index, (timeMs, text) ->
                        val isActive = index == activeIndex

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isActive) activeColor.copy(alpha = 0.18f) else Color.Transparent,
                                )
                                .clickable { onSeekTo(timeMs) }
                                .padding(vertical = 8.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = text,
                                style = if (isActive) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                color = if (isActive) activeColor else onSurfaceMuted,
                                textAlign = TextAlign.Center,
                            )
                        }

                    }
                }
            }
        }
    }
}

@Preview(name = "Now Playing Proposal Preview", showBackground = true, widthDp = 400, heightDp = 800)
@Composable
fun NowPlayingScreenProposalPreview() {
    com.example.mifi.ui.theme.MiFiTheme(darkTheme = true) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E1E1E))
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top Bar
                NowPlayingTopBar(
                    dominantColor = Color(0xFFD4AF37),
                    playbackOrigin = "Música",
                    artist = "El Tri",
                    onClose = {},
                )

                // Album Art
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val side = minOf(maxWidth, maxHeight) * 0.85f
                    Box(
                        modifier = Modifier
                            .size(side)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF333333)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(PlayerIcons.Album, contentDescription = null, modifier = Modifier.size(90.dp), tint = Color(0xFFD4AF37))
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            Text(
                                "Letra",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(3.dp))

                // Title & Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "A.D.O. - Live",
                        modifier = Modifier.weight(1f).basicMarquee(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    NowPlayingTrackActionsRow(
                        isFavorite = true,
                        dominantColor = Color(0xFFD4AF37),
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

                Spacer(Modifier.height(6.dp))

                // Artist
                Text(
                    "El Tri",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.Gray,
                    maxLines = 1,
                )

                Spacer(Modifier.height(14.dp))

                // Slider
                LinearProgressIndicator(
                    progress = { 0.35f },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                    color = Color(0xFFD4AF37),
                    trackColor = Color.DarkGray,
                )

                Spacer(Modifier.height(6.dp))

                // Time & Audio Source
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("1:15", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                    Surface(
                        modifier = Modifier.weight(2f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFD4AF37).copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "FLAC Hi-Res · 96.0 kHz",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD4AF37),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                    Text("3:51", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Color.Gray, textAlign = TextAlign.End)
                }

                Spacer(Modifier.weight(0.15f))

                // Playback Controls
                NowPlayingPlaybackControls(
                    isLandscape = false,
                    isPlaying = false,
                    isShuffleActive = true,
                    repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF,
                    dominantColor = Color(0xFFD4AF37),
                    onCyclePlaybackMode = {},
                    onPrevious = {},
                    onPlayPause = {},
                    onNext = {},
                    onToggleLyrics = {},
                    isLyricsVisible = false,
                )

                Spacer(Modifier.weight(0.1f))

                // Utility Actions
                NowPlayingUtilityActions(
                    trackActionsEnabled = true,
                    onShowQueue = {},
                    onAddToPlaylist = {},
                    onShowTrackDetails = {},
                )

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Preview(name = "Lyrics View Preview", showBackground = true, widthDp = 380, heightDp = 500)
@Composable
fun LyricsViewPreview() {
    com.example.mifi.ui.theme.MiFiTheme(darkTheme = true) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.padding(16.dp)) {
                LyricsView(
                    lyricsResult = LyricsResult(
                        isSynced = true,
                        lines = listOf(
                            LyricLine(0L, "Intro music playing..."),
                            LyricLine(5000L, "First line of the song lyrics"),
                            LyricLine(10000L, "Active highlighted current lyric line"),
                            LyricLine(15000L, "Following lyric line in the song"),
                            LyricLine(20000L, "Ending chorus line"),
                        ),
                    ),
                    isLoading = false,
                    positionMs = 12000L,
                    dominantColor = Color(0xFFD4AF37),
                    onSeekTo = {},
                )
            }
        }
    }
}

@Preview(name = "Modelo Realista Pantalla Reproducción (Tuning)", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun NowPlayingRealisticLayoutPreview() {
    com.example.mifi.ui.theme.MiFiTheme(darkTheme = true) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NowPlayingTopBar(
                    dominantColor = Color(0xFFD4AF37),
                    playbackOrigin = "Álbum · El Tri Unplugged",
                    artist = "El Tri",
                    onClose = {},
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val side = minOf(maxWidth, maxHeight) * 0.85f
                    Box(
                        modifier = Modifier
                            .size(side)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            PlayerIcons.Album,
                            contentDescription = null,
                            modifier = Modifier.size(90.dp),
                            tint = Color(0xFFD4AF37),
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            Text(
                                "Letra",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "A.D.O. - Live (Versión Extendida)",
                        modifier = Modifier.weight(1f).basicMarquee(),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                    )
                    NowPlayingTrackActionsRow(
                        isFavorite = true,
                        dominantColor = Color(0xFFD4AF37),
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

                Spacer(Modifier.height(6.dp))

                Text(
                    "El Tri",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )

                Spacer(Modifier.height(14.dp))

                var previewSliderValue by remember { mutableFloatStateOf(75000f) }
                WaveformSlider(
                    value = previewSliderValue,
                    onValueChange = { previewSliderValue = it },
                    onValueChangeFinished = {},
                    valueRange = 0f..210000f,
                    dominantColor = Color(0xFFD4AF37),
                    sliderContentDescription = "Waveform Progress Slider",
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "1:15",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Surface(
                        modifier = Modifier.weight(2f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFD4AF37).copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "FLAC Hi-Res · 96.0 kHz",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD4AF37),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "3:50",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.End,
                    )
                }

                Spacer(Modifier.weight(0.15f))

                NowPlayingPlaybackControls(
                    isLandscape = false,
                    isPlaying = true,
                    isShuffleActive = true,
                    repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF,
                    dominantColor = Color(0xFFD4AF37),
                    onCyclePlaybackMode = {},
                    onPrevious = {},
                    onPlayPause = {},
                    onNext = {},
                    onToggleLyrics = {},
                    isLyricsVisible = false,
                )

                Spacer(Modifier.height(18.dp))

                NowPlayingUtilityActions(
                    trackActionsEnabled = true,
                    onShowQueue = {},
                    onAddToPlaylist = {},
                    onShowTrackDetails = {},
                )

                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

