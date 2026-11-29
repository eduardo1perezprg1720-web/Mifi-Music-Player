package com.example.mifi

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun rememberDominantColor(art: ImageBitmap?): Color {
    var dominantColor by remember(art) { mutableStateOf(Color(0xFFD4AF37)) }

    LaunchedEffect(art) {
        if (art != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val androidBitmap = art.asAndroidBitmap()
                    val palette = Palette.from(androidBitmap).generate()
                    val vibrant = palette.getVibrantColor(0.toInt())
                    val dominantInt = if (vibrant != 0) vibrant else palette.getDominantColor(0xFFD4AF37.toInt())
                    dominantColor = Color(dominantInt)
                }
            }
        }
    }
    return dominantColor
}

@Composable
fun WaveformSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    dominantColor: Color,
    modifier: Modifier = Modifier
) {
    val maxValue = valueRange.endInclusive.coerceAtLeast(1f)
    val currentValue = value.coerceIn(0f, maxValue)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
        ) {
            val width = size.width
            val height = size.height
            val progressFraction = (currentValue / maxValue).coerceIn(0f, 1f)
            val activeWidth = width * progressFraction
            val centerY = height * 0.5f

            // 1. Pista inactiva (barra gris redondeada)
            drawLine(
                color = Color.Gray.copy(alpha = 0.35f),
                start = Offset(0f, centerY),
                end = Offset(width, centerY),
                strokeWidth = 6.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )

            // 2. Pista activa con el color dominante de la carátula
            if (activeWidth > 0f) {
                drawLine(
                    color = dominantColor,
                    start = Offset(0f, centerY),
                    end = Offset(activeWidth, centerY),
                    strokeWidth = 6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }

            // 3. Indicador de reproducción (Thumb con halo radiante y anillo blanco)
            val thumbRadius = 9.dp.toPx()

            // Halo luminoso de color dominante
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        dominantColor.copy(alpha = 0.65f),
                        dominantColor.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = Offset(activeWidth, centerY),
                    radius = thumbRadius * 2.8f
                ),
                radius = thumbRadius * 2.8f,
                center = Offset(activeWidth, centerY)
            )

            // Anillo exterior blanco brillante
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(activeWidth, centerY)
            )

            // Centro con el color dominante de la carátula
            drawCircle(
                color = dominantColor,
                radius = thumbRadius * 0.7f,
                center = Offset(activeWidth, centerY)
            )
        }

        Slider(
            value = currentValue,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun NowPlayingScreen(controller: MediaController, onClose: () -> Unit) {
    val ui = rememberPlayerUiState(controller)
    var isSeeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    val favorites by FavoritesManager.ids.collectAsState()

    val backgroundImage = ui.art
    val dominantColor = rememberDominantColor(ui.art)

    val metadata = ui.mediaItem?.mediaMetadata
    val currentId = ui.mediaItem?.mediaId?.toLongOrNull()
    val isFavorite = currentId != null && currentId in favorites

    val audioSource by PlaybackInfo.source.collectAsState()
    val outputDevice by PlaybackInfo.outputDevice.collectAsState()

    val context = LocalContext.current
    var showLyrics by remember { mutableStateOf(false) }
    var lyricsResult by remember { mutableStateOf<LyricsResult?>(null) }
    var isLoadingLyrics by remember { mutableStateOf(false) }

    LaunchedEffect(ui.mediaItem?.mediaId) {
        isLoadingLyrics = true
        lyricsResult = LyricsManager.loadLyrics(context, ui.mediaItem)
        isLoadingLyrics = false
    }

    var showQueue by remember { mutableStateOf(false) }
    if (showQueue) {
        QueueScreen(controller, ui, dominantColor = dominantColor, onDismiss = { showQueue = false })
    }

    // Deslizar hacia abajo para cerrar
    val offsetY = remember { Animatable(0f) }
    val swipeOffsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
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
                                                stiffness = Spring.StiffnessLow
                                            )
                                        )
                                    }
                                }
                            }
                        )
                    }
            ) {
                // Fondo: carátula ampliada y difuminada con transición suave Crossfade
                Crossfade(
                    targetState = backgroundImage,
                    animationSpec = tween(durationMillis = 400),
                    label = "BgCrossfade"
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
                                }
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    MaterialTheme.colorScheme.background.copy(
                                        alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.55f else 0.82f
                                    )
                                )
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Apple-style top grabber handle pill centered
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.5f))
                        )
                    }

                    // Cabecera
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Reproduciendo",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }

                    // Carátula grande con deslice y toque para alternar letras
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val side = minOf(maxWidth, maxHeight)
                        Box(
                            modifier = Modifier
                                .size(side)
                                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { showLyrics = !showLyrics }
                                    )
                                }
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            scope.launch {
                                                swipeOffsetX.snapTo(
                                                    (swipeOffsetX.value + dragAmount).coerceIn(-350f, 350f)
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
                                                        stiffness = Spring.StiffnessLow
                                                    )
                                                )
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch {
                                                swipeOffsetX.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessLow
                                                    )
                                                )
                                            }
                                        }
                                    )
                                }
                        ) {
                            if (!showLyrics) {
                                Crossfade(
                                    targetState = ui.art,
                                    animationSpec = tween(durationMillis = 400),
                                    label = "MainArtCrossfade"
                                ) { art ->
                                    if (art != null) {
                                        Image(
                                            bitmap = art,
                                            contentDescription = "Carátula",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                // Indicador sutil de toque para ver letra
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        "Letra",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            } else {
                                LyricsView(
                                    lyricsResult = lyricsResult,
                                    isLoading = isLoadingLyrics,
                                    positionMs = ui.positionMs,
                                    dominantColor = dominantColor,
                                    onSeekTo = { timeMs -> controller.seekTo(timeMs) }
                                )
                            }
                        }
                    }

                    // Botón de favorito centrado encima del título
                    IconButton(
                        onClick = { currentId?.let { FavoritesManager.toggle(it) } },
                        enabled = currentId != null,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) PlayerIcons.Favorite else PlayerIcons.FavoriteBorder,
                            contentDescription = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                            tint = if (isFavorite) dominantColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))

                    // Título, artista y álbum
                    Text(
                        metadata?.title?.toString().orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        metadata?.artist?.toString().orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        metadata?.albumTitle?.toString().orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )

                    // Badge de Calidad de Audio y Dispositivo
                    if (audioSource.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = dominantColor.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, dominantColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "$audioSource · $outputDevice",
                                style = MaterialTheme.typography.labelSmall,
                                color = dominantColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Progreso limpio con indicador de halo y color adaptativo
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
                        dominantColor = dominantColor
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            formatTime(if (isSeeking) seekValue.toLong() else ui.positionMs),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(formatTime(ui.durationMs), style = MaterialTheme.typography.labelMedium)
                    }

                    // Controles con botones circulares estilizados
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { controller.seekToPrevious() },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    PlayerIcons.SkipPrevious,
                                    contentDescription = "Anterior",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = { if (ui.isPlaying) controller.pause() else controller.play() },
                            shape = CircleShape,
                            color = dominantColor.copy(alpha = 0.90f),
                            modifier = Modifier.size(76.dp),
                            shadowElevation = 8.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (ui.isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                                    contentDescription = if (ui.isPlaying) "Pausa" else "Reproducir",
                                    tint = if (dominantColor.luminance() > 0.5f) Color.Black else Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = { controller.seekToNext() },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    PlayerIcons.SkipNext,
                                    contentDescription = "Siguiente",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    // Aleatorio, repetir y cola en la fila inferior con estilo circular consistente
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val inactive = MaterialTheme.colorScheme.onSurfaceVariant

                        // Shuffle
                        Surface(
                            onClick = { controller.shuffleModeEnabled = !ui.shuffle },
                            shape = CircleShape,
                            color = if (ui.shuffle) dominantColor.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    PlayerIcons.Shuffle,
                                    contentDescription = "Aleatorio",
                                    tint = if (ui.shuffle) dominantColor else inactive,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Repeat
                        Surface(
                            onClick = {
                                controller.repeatMode = when (ui.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            },
                            shape = CircleShape,
                            color = if (ui.repeatMode != Player.REPEAT_MODE_OFF) dominantColor.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (ui.repeatMode == Player.REPEAT_MODE_ONE) PlayerIcons.RepeatOne else PlayerIcons.Repeat,
                                    contentDescription = "Repetir",
                                    tint = if (ui.repeatMode == Player.REPEAT_MODE_OFF) inactive else dominantColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Queue
                        Surface(
                            onClick = { showQueue = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    PlayerIcons.Queue,
                                    contentDescription = "Cola de reproducción",
                                    tint = inactive,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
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
    onSeekTo: (Long) -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant

    // Garantizar alto contraste entre la línea activa y el fondo del tema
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
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(color = activeColor)
            }
            lyricsResult == null || lyricsResult.lines.isEmpty() -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        "Sin letra disponible",
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Coloca un archivo .lrc en la misma carpeta o asegúrate de que la canción tenga la letra incrustada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
            !lyricsResult.isSynced -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 24.dp)
                ) {
                    items(lyricsResult.lines) { line ->
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = onSurface,
                            textAlign = TextAlign.Center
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
                        listState.animateScrollToItem(
                            index = (activeIndex - 2).coerceAtLeast(0)
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 60.dp)
                ) {
                    itemsIndexed(lines, key = { i, line -> "${line.timeMs}_$i" }) { index, line ->
                        val isActive = index == activeIndex
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isActive) activeColor.copy(alpha = 0.18f) else Color.Transparent
                                )
                                .clickable { onSeekTo(line.timeMs) }
                                .padding(vertical = 8.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = line.text,
                                style = if (isActive) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                color = if (isActive) activeColor else onSurfaceMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
