package com.example.mifi

import android.app.Activity
import android.app.RecoverableSecurityException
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
import kotlinx.coroutines.launch
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.example.mifi.ui.theme.MiFiTheme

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
        val [newVer, url] = requireNotNull(updateDialogInfo)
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
        ) { name ->
            PlaylistManager.create(name)
            showCreatePlaylist = false
        }
    }

    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(value = false) }
    val searchFocus = remember { FocusRequester() }
    var sortOption by remember { mutableStateOf(SongSortOption.TITLE_ASC) }
    var sortMenuExpanded by remember { mutableStateOf(value = false) }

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
        ActivityResultContracts.GetContent(),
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
    val playbackState = rememberLibraryPlaybackState(isInspection)
    val songs = playbackState.songs
    val controller = playbackState.controller
    val currentPlayingId = playbackState.currentPlayingId
    val hasPermission = playbackState.hasAudioPermission
    val audioPermission = playbackState.audioPermission

    val themeMode by ThemeManager.mode.collectAsState()
    val isDarkTheme = isSystemInDarkTheme()
    val uiState = controller?.let { rememberPlayerUiState(it) }

    LaunchedEffect(uiState?.art, isDarkTheme, themeMode) {
        if (themeMode == ThemeMode.ALBUM_ART) {
            AlbumArtThemeManager.updateFromArt(uiState?.art, isDarkTheme)
        }
    }

    var pendingDeleteSongId by remember { mutableStateOf<Long?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val deletedSongId = pendingDeleteSongId
        pendingDeleteSongId = null
        if (result.resultCode == Activity.RESULT_OK) {
            deletedSongId?.let { songId ->
                val player = playbackState.controller
                if ((player != null) && (player.mediaItemCount > 0)) {
                    for (index in (player.mediaItemCount - 1) downTo 0) {
                        if (player.getMediaItemAt(index).mediaId == songId.toString()) {
                            player.removeMediaItem(index)
                        }
                    }
                }
            }
            scope.launch { playbackState.reloadSongs() }
        }
    }

    fun deleteSong(song: Song) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingDeleteSongId = song.id
            val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, listOf(song.uri))
            deleteLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } else {
            try {
                val deletedRows = context.contentResolver.delete(song.uri, null, null)
                if (deletedRows > 0) {
                    val player = playbackState.controller
                    if ((player != null) && (player.mediaItemCount > 0)) {
                        for (index in (player.mediaItemCount - 1) downTo 0) {
                            if (player.getMediaItemAt(index).mediaId == song.id.toString()) {
                                player.removeMediaItem(index)
                            }
                        }
                    }
                    scope.launch { playbackState.reloadSongs() }
                }
            } catch (e: RecoverableSecurityException) {
                pendingDeleteSongId = song.id
                deleteLauncher.launch(
                    IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build(),
                )
            }
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> playbackState.hasAudioPermission = granted }

    if (showPlayer) {
        controller?.let {
            NowPlayingScreen(
                controller = it,
                librarySongs = songs,
                onDeleteSong = ::deleteSong,
                onSongUpdated = {
                    scope.launch {
                        playbackState.reloadSongs()
                        playbackState.refreshCurrentMediaItem()
                    }
                },
                onOpenSettings = { showSettings = true },
                onPlaySongs = playbackState::playSongs,
                onAddNext = playbackState::addNext,
                onAddToEnd = playbackState::addToEnd,
            ) {
                showPlayer = false
            }
        }
    }
    if (showSettings) {
        SettingsScreen { showSettings = false }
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
                                onPlaySongs = playbackState::playSongs,
                                onAddNext = playbackState::addNext,
                                onAddToEnd = playbackState::addToEnd,
                                onDelete = { song -> deleteSong(song) },
                                onPickArtistImage = { artistName ->
                                    activeArtistForImage = artistName
                                    imagePickerLauncher.launch("image/*")
                                },
                                onPickPlaylistCover = { playlistName ->
                                    activePlaylistForCover = playlistName
                                    imagePickerLauncher.launch("image/*")
                                },
                                onDetailActiveChanged = { isDetailActive = it },
                                onTabSelected = { selectedTab = it },
                                onCreatePlaylist = {
                                    PlaylistManager.init(context)
                                    showCreatePlaylist = true
                                },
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