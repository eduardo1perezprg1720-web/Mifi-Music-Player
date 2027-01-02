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
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.session.MediaController
import androidx.media3.common.Player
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
    val themeMode by ThemeManager.mode.collectAsState()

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
    val entranceOffsetY = remember { Animatable(1200f) }
    val entranceAlpha = remember { Animatable(0f) }
    val swipeOffsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }
    val dismissHeightPx = with(LocalDensity.current) { 1000.dp.toPx() }

    LaunchedEffect(Unit) {
        launch {
            entranceOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch {
            entranceAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320),
            )
        }
    }

    fun closeWithAnimation() {
        scope.launch {
            val alphaJob = launch {
                entranceAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 220),
                )
            }
            offsetY.animateTo(
                targetValue = dismissHeightPx,
                animationSpec = tween(durationMillis = 280),
            )
            alphaJob.join()
            onClose()
        }
    }

    Dialog(
        onDismissRequest = { closeWithAnimation() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(entranceAlpha.value)
                    .offset {
                        IntOffset(
                            0,
                            (entranceOffsetY.value + offsetY.value).roundToInt(),
                        )
                    }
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
                                        closeWithAnimation()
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
                if (themeMode == ThemeMode.TIDAL) {
                    TidalNowPlayingLayout(
                        ui = ui,
                        controller = controller,
                        isFavorite = isFavorite,
                        dominantColor = dominantColor,
                        playbackOrigin = playbackOrigin,
                        showLyrics = showLyrics,
                        isLoadingLyrics = isLoadingLyrics,
                        lyricsResult = lyricsResult,
                        onToggleLyrics = { showLyrics = !showLyrics },
                        onToggleFavorite = { currentId?.let { FavoritesManager.toggle(it) } },
                        onShareTrack = { currentSong?.let(::shareSong) },
                        onOpenEqualizer = { showEqualizer = true },
                        onShowQueue = { showQueue = true },
                    ) { showTrackDetails = true }
                } else {
                    // Fondo atmosférico vivo derivado del color de la carátula
                    val adaptiveBgColor = rememberAlbumArtBackground(dominantColor)
                    val bgBrush = Brush.verticalGradient(
                        colors = listOf(
                            adaptiveBgColor,
                            adaptiveBgColor,
                            adaptiveBgColor.copy(alpha = 0.85f),
                        ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(bgBrush),
                    )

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
                                        art = ui.art,
                                        title = metadata?.title?.toString(),
                                        artist = metadata?.artist?.toString(),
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
                                    showVolumeButton = false,
                                    onClose = onClose,
                                )

                                Column {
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
                                            showVolumeButton = true,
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
                                            Box(
                                                modifier = Modifier.weight(2f),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color.Black.copy(alpha = 0.35f),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                                                ) {
                                                    Text(
                                                        text = audioSource,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        color = Color.White.copy(alpha = 0.90f),
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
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

                                    Spacer(Modifier.height(24.dp))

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
                                showVolumeButton = false,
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
                                            art = ui.art,
                                            title = metadata?.title?.toString(),
                                            artist = metadata?.artist?.toString(),
                                        ) { timeMs -> controller.seekTo(timeMs) }
                                    }
                                }
                            }

                            Spacer(Modifier.height(24.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = metadata?.title?.toString().orEmpty(),
                                    modifier = Modifier.weight(1f).basicMarquee(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                NowPlayingTrackActionsRow(
                                    isFavorite = isFavorite,
                                    dominantColor = Color.White,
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
                            Spacer(Modifier.height(16.dp))
                            Text(
                                metadata?.artist?.toString().orEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.70f),
                                maxLines = 1,
                            )

                            Spacer(Modifier.height(24.dp))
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
                                dominantColor = Color.White,
                            )

                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatTime(if (isSeeking) seekValue.toLong() else ui.positionMs),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.70f),
                                )
                                if (audioSource.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier.weight(2f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Black.copy(alpha = 0.35f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                                        ) {
                                            Text(
                                                text = audioSource,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = Color.White.copy(alpha = 0.90f),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(2f))
                                }
                                Text(
                                    text = formatTime(ui.durationMs),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.70f),
                                    textAlign = TextAlign.End,
                                )
                            }

                            Spacer(Modifier.weight(0.15f))
                            NowPlayingPlaybackControls(
                                isLandscape = false,
                                isPlaying = ui.isPlaying,
                                isShuffleActive = ui.shuffle,
                                repeatMode = ui.repeatMode,
                                dominantColor = Color.White,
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
                            Spacer(Modifier.height(10.dp))
                            val outputDeviceLabel by PlaybackInfo.outputDevice.collectAsState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    PlayerIcons.VolumeUp,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Reproduciendo en $outputDeviceLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
              }
            }
        }
    }
}

@Composable
private fun TidalNowPlayingLayout(
    ui: PlayerUiState,
    isFavorite: Boolean,
    dominantColor: Color,
    playbackOrigin: String,
    showLyrics: Boolean,
    isLoadingLyrics: Boolean,
    lyricsResult: LyricsResult?,
    isShuffle: Boolean,
    repeatMode: Int,
    mediaItemCount: Int,
    onToggleLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onShowQueue: () -> Unit,
    onShowTrackDetails: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeatMode: () -> Unit,
    onSeekToPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekToNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    val metadata = ui.mediaItem?.mediaMetadata
    val outputDeviceLabel by PlaybackInfo.outputDevice.collectAsState()
    val audioSource by PlaybackInfo.source.collectAsState()
    val audioOutput by PlaybackInfo.output.collectAsState()

    var isSeeking by remember { mutableStateOf(value = false) }
    var seekValue by remember { mutableFloatStateOf(0f) }

    val tidalTopTint = remember(dominantColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(dominantColor.toArgb(), hsv)
        hsv[1] = (hsv[1] * 0.85f).coerceIn(0.40f, 0.85f)
        hsv[2] = (hsv[2] * 0.42f).coerceIn(0.20f, 0.40f)
        Color(android.graphics.Color.HSVToColor(hsv))
    }

    val tidalBgBrush = Brush.verticalGradient(
        colors = listOf(
            tidalTopTint,
            Color(0xFF0C0C12),
            Color(0xFF000000),
        ),
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(tidalBgBrush),
    ) {
        val isLandscape = maxWidth > maxHeight

        if (isLandscape) {
            TidalTabletLayout(
                ui = ui,
                isFavorite = isFavorite,
                playbackOrigin = playbackOrigin,
                showLyrics = showLyrics,
                isLoadingLyrics = isLoadingLyrics,
                lyricsResult = lyricsResult,
                isShuffle = isShuffle,
                repeatMode = repeatMode,
                mediaItemCount = mediaItemCount,
                audioSource = audioSource,
                audioOutput = audioOutput,
                outputDeviceLabel = outputDeviceLabel,
                onToggleLyrics = onToggleLyrics,
                onToggleFavorite = onToggleFavorite,
                onShareTrack = onShareTrack,
                onOpenEqualizer = onOpenEqualizer,
                onShowQueue = onShowQueue,
                onShowTrackDetails = onShowTrackDetails,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeatMode = onToggleRepeatMode,
                onSeekToPrevious = onSeekToPrevious,
                onPlayPause = onPlayPause,
                onSeekToNext = onSeekToNext,
                onSeekTo = onSeekTo,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PLAYING FROM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.50f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )
                    Text(
                        text = playbackOrigin.ifBlank { "Música" },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(maxWidth, maxHeight) * 1f
                Box(
                    modifier = Modifier
                        .size(side)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(Unit) {
                            detectTapGestures { onToggleLyrics() }
                        },
                ) {
                    if (!showLyrics) {
                        Crossfade(
                            targetState = ui.art,
                            animationSpec = tween(durationMillis = 400),
                            label = "TidalArtCrossfade",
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
                    } else {
                        LyricsView(
                            lyricsResult = lyricsResult,
                            isLoading = isLoadingLyrics,
                            positionMs = ui.positionMs,
                            art = ui.art,
                            title = metadata?.title?.toString(),
                            artist = metadata?.artist?.toString(),
                            onSeekTo = onSeekTo,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = metadata?.title?.toString().orEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = metadata?.artist?.toString().orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.70f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Icon(
                        imageVector = if (isFavorite) PlayerIcons.Favorite else PlayerIcons.FavoriteBorder,
                        contentDescription = "Favorito",
                        tint = if (isFavorite) Color.White else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(onClick = onToggleFavorite),
                    )
                    Icon(
                        imageVector = PlayerIcons.Share,
                        contentDescription = "Compartir",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(onClick = onShareTrack),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val maxValue = ui.durationMs.coerceAtLeast(1L).toFloat()
            val currentPos = if (isSeeking) seekValue else ui.positionMs.toFloat()
            val progressFraction = (currentPos / maxValue).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
            ) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatTime(if (isSeeking) seekValue.toLong() else ui.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.60f),
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF261D12),
                        border = BorderStroke(1.dp, Color(0xFF5E4522)),
                    ) {
                        Text(
                            text = audioOutput.ifBlank { audioSource.ifBlank { "Hi-Res Lossless" } },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color(0xFFFFB800),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }

                    Text(
                        text = formatTime(ui.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.60f),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = PlayerIcons.Shuffle,
                    contentDescription = "Aleatorio",
                    tint = if (isShuffle) Color(0xFF00FFFF) else Color.White.copy(alpha = 0.60f),
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClick = onToggleShuffle),
                )

                Icon(
                    imageVector = PlayerIcons.SkipPrevious,
                    contentDescription = "Anterior",
                    tint = Color.White,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(onClick = onSeekToPrevious),
                )

                Icon(
                    imageVector = if (ui.isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                    contentDescription = if (ui.isPlaying) "Pausar" else "Reproducir",
                    tint = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onPlayPause),
                )

                Icon(
                    imageVector = PlayerIcons.SkipNext,
                    contentDescription = "Siguiente",
                    tint = Color.White,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(onClick = onSeekToNext),
                )

                Icon(
                    imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) PlayerIcons.RepeatOne else PlayerIcons.Repeat,
                    contentDescription = "Repetir",
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) Color(0xFF00FFFF) else Color.White.copy(alpha = 0.60f),
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClick = onToggleRepeatMode),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.clickable(onClick = onShowQueue),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = mediaItemCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            PlayerIcons.Queue,
                            contentDescription = "Cola",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Icon(
                    PlayerIcons.MusicNote,
                    contentDescription = "Letra",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onToggleLyrics),
                )

                Icon(
                    PlayerIcons.Equalizer,
                    contentDescription = "Ecualizador",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onOpenEqualizer),
                )

                Icon(
                    PlayerIcons.Info,
                    contentDescription = "Info",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onShowTrackDetails),
                )
            }

            Text(
                text = "Reproduciendo en $outputDeviceLabel",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color.White.copy(alpha = 0.50f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                textAlign = TextAlign.Center,
            )
            }
        }
    }
}

@Composable
private fun TidalTabletLayout(
    ui: PlayerUiState,
    isFavorite: Boolean,
    playbackOrigin: String,
    showLyrics: Boolean,
    isLoadingLyrics: Boolean,
    lyricsResult: LyricsResult?,
    isShuffle: Boolean,
    repeatMode: Int,
    mediaItemCount: Int,
    audioSource: String,
    audioOutput: String,
    outputDeviceLabel: String,
    onToggleLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onShowQueue: () -> Unit,
    onShowTrackDetails: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeatMode: () -> Unit,
    onSeekToPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekToNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    val metadata = ui.mediaItem?.mediaMetadata
    var isSeeking by remember { mutableStateOf(value = false) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    var showVolume by remember { mutableStateOf(value = false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PLAYING FROM",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.50f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                )
                Text(
                    text = playbackOrigin.ifBlank { "Música" },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.40f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                    modifier = Modifier.clickable { showVolume = true },
                ) {
                    Icon(
                        PlayerIcons.VolumeUp,
                        contentDescription = "Ajustar volumen",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(44.dp)
                            .padding(12.dp),
                    )
                }
                DropdownMenu(
                    expanded = showVolume,
                    onDismissRequest = { showVolume = false },
                    containerColor = liquidGlassMenuContainerColor(),
                    shape = RoundedCornerShape(16.dp),
                    border = liquidGlassBorder(),
                ) {
                    SystemVolumeControl(
                        dominantColor = Color.White,
                        modifier = Modifier
                            .width(280.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                val artSize = minOf(maxWidth, maxHeight)
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(Unit) {
                            detectTapGestures { onToggleLyrics() }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!showLyrics) {
                        Crossfade(
                            targetState = ui.art,
                            animationSpec = tween(durationMillis = 400),
                            label = "TidalTabletArtCrossfade",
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
                    } else {
                        LyricsView(
                            lyricsResult = lyricsResult,
                            isLoading = isLoadingLyrics,
                            positionMs = ui.positionMs,
                            art = ui.art,
                            title = metadata?.title?.toString(),
                            artist = metadata?.artist?.toString(),
                            onSeekTo = onSeekTo,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.Start,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = metadata?.title?.toString().orEmpty(),
                            modifier = Modifier.basicMarquee(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = metadata?.artist?.toString().orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.70f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            imageVector = if (isFavorite) PlayerIcons.Favorite else PlayerIcons.FavoriteBorder,
                            contentDescription = "Favorito",
                            tint = if (isFavorite) Color.White else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp).clickable(onClick = onToggleFavorite),
                        )
                        Icon(
                            imageVector = PlayerIcons.Share,
                            contentDescription = "Compartir",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp).clickable(onClick = onShareTrack),
                        )
                    }
                }

                val maxValue = ui.durationMs.coerceAtLeast(1L).toFloat()
                val currentPos = if (isSeeking) seekValue else ui.positionMs.toFloat()

                Column(modifier = Modifier.fillMaxWidth()) {
                    WaveformSlider(
                        value = currentPos,
                        onValueChange = { value ->
                            isSeeking = true
                            seekValue = value
                        },
                        onValueChangeFinished = {
                            onSeekTo(seekValue.toLong())
                            isSeeking = false
                        },
                        valueRange = 0f..maxValue,
                        dominantColor = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatTime(if (isSeeking) seekValue.toLong() else ui.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.60f),
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF261D12),
                            border = BorderStroke(1.dp, Color(0xFF5E4522)),
                        ) {
                            Text(
                                text = audioOutput.ifBlank { audioSource.ifBlank { "Hi-Res Lossless" } },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color(0xFFFFB800),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = formatTime(ui.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.60f),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = PlayerIcons.Shuffle,
                        contentDescription = "Aleatorio",
                        tint = if (isShuffle) Color(0xFF00FFFF) else Color.White.copy(alpha = 0.60f),
                        modifier = Modifier.size(24.dp).clickable(onClick = onToggleShuffle),
                    )
                    Icon(
                        imageVector = PlayerIcons.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp).clickable(onClick = onSeekToPrevious),
                    )
                    Icon(
                        imageVector = if (ui.isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                        contentDescription = if (ui.isPlaying) "Pausar" else "Reproducir",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp).clickable(onClick = onPlayPause),
                    )
                    Icon(
                        imageVector = PlayerIcons.SkipNext,
                        contentDescription = "Siguiente",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp).clickable(onClick = onSeekToNext),
                    )
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) PlayerIcons.RepeatOne else PlayerIcons.Repeat,
                        contentDescription = "Repetir",
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) Color(0xFF00FFFF) else Color.White.copy(alpha = 0.60f),
                        modifier = Modifier.size(24.dp).clickable(onClick = onToggleRepeatMode),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.clickable(onClick = onShowQueue),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = mediaItemCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(PlayerIcons.Queue, contentDescription = "Cola", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    Icon(PlayerIcons.MusicNote, contentDescription = "Letra", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp).clickable(onClick = onToggleLyrics))
                    Icon(PlayerIcons.Equalizer, contentDescription = "Ecualizador", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp).clickable(onClick = onOpenEqualizer))
                    Icon(PlayerIcons.Info, contentDescription = "Info", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp).clickable(onClick = onShowTrackDetails))
                }

                Text(
                    text = "Reproduciendo en $outputDeviceLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.50f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TidalNowPlayingLayout(
    ui: PlayerUiState,
    controller: MediaController,
    isFavorite: Boolean,
    dominantColor: Color,
    playbackOrigin: String,
    showLyrics: Boolean,
    isLoadingLyrics: Boolean,
    lyricsResult: LyricsResult?,
    onToggleLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onShowQueue: () -> Unit,
    onShowTrackDetails: () -> Unit,
) {
    TidalNowPlayingLayout(
        ui = ui,
        isFavorite = isFavorite,
        dominantColor = dominantColor,
        playbackOrigin = playbackOrigin,
        showLyrics = showLyrics,
        isLoadingLyrics = isLoadingLyrics,
        lyricsResult = lyricsResult,
        isShuffle = controller.shuffleModeEnabled,
        repeatMode = controller.repeatMode,
        mediaItemCount = controller.mediaItemCount,
        onToggleLyrics = onToggleLyrics,
        onToggleFavorite = onToggleFavorite,
        onShareTrack = onShareTrack,
        onOpenEqualizer = onOpenEqualizer,
        onShowQueue = onShowQueue,
        onShowTrackDetails = onShowTrackDetails,
        onToggleShuffle = { controller.shuffleModeEnabled = !controller.shuffleModeEnabled },
        onToggleRepeatMode = {
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        },
        onSeekToPrevious = { controller.seekToPrevious() },
        onPlayPause = { if (ui.isPlaying) controller.pause() else controller.play() },
        onSeekToNext = { controller.seekToNext() },
    ) { timeMs -> controller.seekTo(timeMs) }
}

@Composable
private fun LyricsView(
    lyricsResult: LyricsResult?,
    isLoading: Boolean,
    positionMs: Long,
    art: ImageBitmap? = null,
    title: String? = null,
    artist: String? = null,
    onSeekTo: (Long) -> Unit,
) {
    val onSurface = Color.White
    val onSurfaceMuted = Color.White.copy(alpha = 0.38f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.30f))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val viewportHeight = maxHeight

        when {
            isLoading -> {
                CircularProgressIndicator(color = Color.White)
            }
            (lyricsResult == null) || (lyricsResult.lines.isEmpty()) -> {
                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        "Sin letra sincronizada",
                        style = MaterialTheme.typography.titleLarge,
                        color = onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Coloca un archivo .lrc o asegúrate de que la canción tenga la letra incrustada.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceMuted,
                        textAlign = TextAlign.Start,
                    )
                }
            }
            !lyricsResult.isSynced -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(vertical = 48.dp),
                ) {
                    items(lyricsResult.lines) { (timeMs, text) ->
                        Text(
                            text = if (timeMs >= 0) text else "",
                            style = MaterialTheme.typography.headlineSmall,
                            color = onSurfaceMuted,
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
            else -> {
                val lines = lyricsResult.lines
                val activeIndex = remember(lines, positionMs) {
                    lines.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
                }
                val listState = rememberLazyListState()

                LaunchedEffect(activeIndex) {
                    if (lines.isNotEmpty()) {
                        listState.animateScrollToItem(index = activeIndex)
                    }
                }

                val halfPadding = (viewportHeight / 2).coerceAtLeast(80.dp)

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                    contentPadding = PaddingValues(top = halfPadding, bottom = halfPadding),
                ) {
                    itemsIndexed(
                        lines,
                        key = { index, line -> index to line.timeMs },
                    ) { index, line ->
                        val isActive = index == activeIndex
                        val distance = kotlin.math.abs(index - activeIndex)

                        val alpha = when {
                            isActive -> 1f
                            distance == 1 -> 0.65f
                            distance == 2 -> 0.45f
                            else -> 0.25f
                        }

                        val blurRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            when {
                                isActive -> 0.dp
                                distance == 1 -> 0.5.dp
                                distance == 2 -> 1.5.dp
                                else -> 2.5.dp
                            }
                        } else {
                            0.dp
                        }

                        Text(
                            text = line.text,
                            style = if (isActive) {
                                MaterialTheme.typography.headlineMedium
                            } else {
                                MaterialTheme.typography.headlineSmall
                            },
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            color = Color.White.copy(alpha = alpha),
                            textAlign = TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { if ((blurRadius > 0.dp) && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)) it.blur(blurRadius) else it }
                                .clickable { onSeekTo(line.timeMs) }
                                .padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Top-Left Header: Mini Album Art & Track Title/Artist (Apple Music style)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 4.dp, start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.DarkGray),
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) {
                    Image(
                        bitmap = art,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        PlayerIcons.Album,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (!title.isNullOrBlank()) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 200.dp),
                    )
                    if (!artist.isNullOrBlank()) {
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 200.dp),
                        )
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
                ) {}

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

                Spacer(Modifier.height(24.dp))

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
                    repeatMode = Player.REPEAT_MODE_OFF,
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
                ) {}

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
                    title = "A.D.O. - Live",
                    artist = "El Tri",
                ) {}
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
                ) {}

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

                Spacer(Modifier.height(24.dp))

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
                    repeatMode = Player.REPEAT_MODE_OFF,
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
                ) {}

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Preview(name = "Tidal Now Playing Layout Preview", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun TidalNowPlayingLayoutPreview() {
    com.example.mifi.ui.theme.MiFiTheme(darkTheme = true) {
        Surface(modifier = Modifier.fillMaxSize()) {
            val sampleMediaItem = Song(
                1L,
                "A.D.O. - Live",
                "El Tri",
                "El Tri Unplugged",
                231000L,
                null,
                Uri.EMPTY,
            ).toMediaItem()

            val uiState = PlayerUiState().apply {
                mediaItem = sampleMediaItem
                isPlaying = true
                durationMs = 231000L
                positionMs = 85000L
            }

            TidalNowPlayingLayout(
                ui = uiState,
                isFavorite = true,
                dominantColor = Color(0xFFD4AF37),
                playbackOrigin = "Álbum · El Tri Unplugged",
                showLyrics = false,
                isLoadingLyrics = false,
                lyricsResult = null,
                isShuffle = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                mediaItemCount = 12,
                onToggleLyrics = {},
                onToggleFavorite = {},
                onShareTrack = {},
                onOpenEqualizer = {},
                onShowQueue = {},
                onShowTrackDetails = {},
                onToggleShuffle = {},
                onToggleRepeatMode = {},
                onSeekToPrevious = {},
                onPlayPause = {},
                onSeekToNext = {},
            ) {}
        }
    }
}

