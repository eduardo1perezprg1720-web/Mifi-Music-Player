package com.example.mifi

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.launch
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.media3.common.Player
import com.example.mifi.ui.theme.MiFiTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen() {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val version = remember { if (isInspection) "2.5.0" else appVersion(context) }
    var updateDialogInfo by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(Unit) {
        if (!isInspection) {
            FavoritesManager.init(context)
            PlaylistManager.init(context)
            ArtistImageManager.init(context)
            PlaylistImageManager.init(context)
            ListeningHistoryManager.init(context)

            UpdateChecker.checkForUpdate(context, version) { newVersion, url ->
                updateDialogInfo = newVersion to url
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

    var showPlayer by remember { mutableStateOf(value = false) }
    var showSettings by remember { mutableStateOf(value = false) }
    var showCreatePlaylist by remember { mutableStateOf(value = false) }
    var selectedTab by remember { mutableStateOf(LibraryTab.CANCIONES) }
    var isDetailActive by remember { mutableStateOf(value = false) }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { name ->
                PlaylistManager.create(name)
                showCreatePlaylist = false
            },
        )
    }

    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(value = false) }
    val searchFocus = remember { FocusRequester() }
    var sortOption by remember { mutableStateOf(SongSortOption.TITLE_ASC) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = searchOpen) {
        query = ""
        searchOpen = false
    }

    LaunchedEffect(searchOpen) {
        if (searchOpen) searchFocus.requestFocus()
    }

    val scope = rememberCoroutineScope()
    var activeArtistForImage by remember { mutableStateOf<String?>(null) }
    var activePlaylistForCover by remember { mutableStateOf<String?>(null) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val artist = activeArtistForImage
        val playlist = activePlaylistForCover
        if ((uri != null) && (artist != null)) {
            scope.launch {
                ArtistImageManager.setCustomImage(context, artist, uri)
            }
        } else if ((uri != null) && (playlist != null)) {
            scope.launch {
                PlaylistImageManager.setCustomImage(context, playlist, uri)
            }
        }
    }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var currentPlayingId by remember { mutableStateOf<Long?>(null) }

    val themeMode by ThemeManager.mode.collectAsState()
    val isDarkTheme = isSystemInDarkTheme()
    val uiState = controller?.let { rememberPlayerUiState(it) }

    LaunchedEffect(uiState?.art, isDarkTheme, themeMode) {
        if (themeMode == ThemeMode.ALBUM_ART) {
            AlbumArtThemeManager.updateFromArt(uiState?.art, isDarkTheme)
        }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasPermission by remember {
        mutableStateOf(
            isInspection || (ContextCompat.checkSelfPermission(context, audioPermission) ==
                PackageManager.PERMISSION_GRANTED)
        )
    }

    DisposableEffect(controller) {
        val c = controller
        if (c == null) {
            currentPlayingId = null
            onDispose {}
        } else {
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    currentPlayingId = player.currentMediaItem?.mediaId?.toLongOrNull()
                }
            }
            currentPlayingId = c.currentMediaItem?.mediaId?.toLongOrNull()
            c.addListener(listener)
            onDispose { c.removeListener(listener) }
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch { songs = MusicRepository(context).loadSongs() }
        }
    }

    fun deleteSong(song: Song) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, listOf(song.uri))
            deleteLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } else {
            try {
                context.contentResolver.delete(song.uri, null, null)
                scope.launch { songs = MusicRepository(context).loadSongs() }
            } catch (e: RecoverableSecurityException) {
                deleteLauncher.launch(
                    IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build()
                )
            }
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    DisposableEffect(context) {
        if (isInspection) {
            onDispose {}
        } else {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            future.addListener(
                { controller = runCatching { future.get() }.getOrNull() },
                ContextCompat.getMainExecutor(context)
            )
            onDispose {
                MediaController.releaseFuture(future)
                controller = null
            }
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && !isInspection) {
            songs = MusicRepository(context).loadSongs()
            if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) &&
                (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED)
            ) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val playSongs: (List<Song>, Int) -> Unit = { list, index ->
        controller?.let { c ->
            c.setMediaItems(list.map { it.toMediaItem() }, index, 0L)
            c.prepare()
            c.play()
        }
    }
    val addNext: (Song) -> Unit = { song ->
        controller?.let { c ->
            if (c.mediaItemCount == 0) {
                c.setMediaItem(song.toMediaItem())
                c.prepare()
                c.play()
            } else {
                val index = if (c.currentMediaItemIndex == C.INDEX_UNSET) 0
                else c.currentMediaItemIndex + 1
                c.addMediaItem(index.coerceAtMost(c.mediaItemCount), song.toMediaItem())
            }
        }
    }
    val addToEnd: (Song) -> Unit = { song ->
        controller?.let { c ->
            if (c.mediaItemCount == 0) {
                c.setMediaItem(song.toMediaItem())
                c.prepare()
                c.play()
            } else {
                c.addMediaItem(song.toMediaItem())
            }
        }
    }

    if (showPlayer) {
        controller?.let { NowPlayingScreen(it, onClose = { showPlayer = false }) }
    }
    if (showSettings) {
        SettingsScreen(onClose = { showSettings = false })
    }

    val backdropState = rememberLiquidGlassBackdropState()

    BackgroundSurface {
        CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = {
                    if (!isDetailActive) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                scrolledContainerColor = Color.Transparent
                            ),
                            title = {
                                if (searchOpen) {
                                    OutlinedTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocus),
                                        placeholder = { Text("Buscar canción, álbum...") },
                                        leadingIcon = { Icon(PlayerIcons.Search, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(28.dp)
                                    )
                                } else {
                                    Column {
                                        Image(
                                            painter = painterResource(R.drawable.logo_mifi),
                                            contentDescription = "MiFi",
                                            modifier = Modifier.height(28.dp)
                                        )
                                        Text(
                                            "v$version · ${songs.size} canciones",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            },
                            actions = {
                                if (searchOpen) {
                                    IconButton(onClick = { query = ""; searchOpen = false }) {
                                        Icon(PlayerIcons.Close, contentDescription = "Cerrar búsqueda")
                                    }
                                } else {
                                    if (selectedTab == LibraryTab.CANCIONES) {
                                        Box {
                                            IconButton(onClick = { sortMenuExpanded = true }) {
                                                Icon(PlayerIcons.Sort, contentDescription = "Ordenar")
                                            }
                                            DropdownMenu(
                                                expanded = sortMenuExpanded,
                                                onDismissRequest = { sortMenuExpanded = false },
                                                containerColor = liquidGlassMenuContainerColor(),
                                                shape = RoundedCornerShape(16.dp),
                                                border = liquidGlassBorder()
                                            ) {
                                                SongSortOption.entries.forEach { option ->
                                                    DropdownMenuItem(
                                                        text = { Text(option.label) },
                                                        trailingIcon = { if (option == sortOption) Text("✓") },
                                                        onClick = {
                                                            sortOption = option
                                                            sortMenuExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                IconButton(onClick = { showSettings = true }) {
                                    Icon(PlayerIcons.Settings, contentDescription = "Ajustes")
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    NowPlayingBar(
                        controller = controller,
                        onOpen = { showPlayer = true },
                        selectedTab = selectedTab,
                        onTabSelected = { selectedTab = it },
                        onCreatePlaylist = {
                            PlaylistManager.init(context)
                            showCreatePlaylist = true
                        },
                    ) { searchOpen = !searchOpen }
                }
            ) { padding ->
                CompositionLocalProvider(
                    LocalBottomBarContentPadding provides padding.calculateBottomPadding()
                ) {
                    LiquidGlassBackdropContainer(
                        state = backdropState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = padding.calculateTopPadding())
                    ) {
                        if (!hasPermission) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = padding.calculateBottomPadding()),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Necesito acceso a tu música")
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { audioLauncher.launch(audioPermission) }) {
                                    Text("Conceder permiso")
                                }
                            }
                        } else {
                            LibraryContent(
                                modifier = Modifier.fillMaxSize(),
                                songs = songs,
                                selectedTab = selectedTab,
                                currentPlayingId = currentPlayingId,
                                query = query,
                                sortOption = sortOption,
                                onPlaySongs = playSongs,
                                onAddNext = addNext,
                                onAddToEnd = addToEnd,
                                onDelete = { song -> deleteSong(song) },
                                onPickArtistImage = { artistName ->
                                    activeArtistForImage = artistName
                                    imagePickerLauncher.launch("image/*")
                                },
                                onPickPlaylistCover = { playlistName ->
                                    activePlaylistForCover = playlistName
                                    imagePickerLauncher.launch("image/*")
                                },
                                onDetailActiveChanged = { isDetailActive = it }
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun appVersion(context: Context): String = runCatching {
    val pm = context.packageManager
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, 0)
    }
    info.versionName ?: "?"
}.getOrDefault("?")

@Preview(showBackground = true)
@Composable
fun LibraryScreenPreview() {
    MiFiTheme {
        LibraryScreen()
    }
}