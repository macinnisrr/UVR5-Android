package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.AddCustomModelDialog
import com.example.ui.components.ModelCatalogSheet
import com.example.ui.screens.EnginesScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MixerScreen
import com.example.ui.screens.ProcessingScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioTextMuted

object UvrRoutes {
    const val STUDIO = "studio"
    const val PROCESSING = "processing"
    const val MIXER = "mixer"
    const val LIBRARY = "library"
    const val ENGINES = "engines"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopDestinations = listOf(
    NavDestination(UvrRoutes.STUDIO, "Studio", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    NavDestination(UvrRoutes.PROCESSING, "Process", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavDestination(UvrRoutes.MIXER, "Mixer", Icons.Rounded.Tune, Icons.Outlined.Tune),
    NavDestination(UvrRoutes.LIBRARY, "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    NavDestination(UvrRoutes.ENGINES, "Engines", Icons.Rounded.Memory, Icons.Outlined.Memory)
)

@Composable
fun UvrAppScaffold(viewModel: UvrViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val allModels by viewModel.allModels.collectAsStateWithLifecycle()
    val allJobs by viewModel.allJobs.collectAsStateWithLifecycle()
    val filteredJobs by viewModel.filteredJobs.collectAsStateWithLifecycle()
    val mixerState by viewModel.mixerState.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: UvrRoutes.STUDIO

    var showModelCatalogSheet by remember { mutableStateOf(false) }
    var showAddCustomModelDialog by remember { mutableStateOf(false) }

    // Zero-permission SAF Audio Pickers
    val pickSingleAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.onAudioPicked(uri)
    }

    val pickMultipleAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addBatchFiles(uris)
    }

    // Zero-permission SAF Model Checkpoint Metadata Picker (.onnx / .pth / .ckpt / .yaml)
    val importModelFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCustomModelFromUri(uri)
    }

    // Zero-permission SAF WAV Export launcher
    val exportWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        viewModel.completeExport(uri)
    }

    LaunchedEffect(uiState.pendingExport) {
        val pending = uiState.pendingExport ?: return@LaunchedEffect
        exportWavLauncher.launch(pending.suggestedName)
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                UiEvent.NavigateToProcessing -> navigateTopLevel(UvrRoutes.PROCESSING)
                UiEvent.NavigateToMixer -> navigateTopLevel(UvrRoutes.MIXER)
                is UiEvent.LaunchShareIntent -> {
                    val chooser = Intent.createChooser(event.intent, "Share Audio Stem")
                    context.startActivity(chooser)
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = StudioSurface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = StudioTextMuted,
                                    unselectedTextColor = StudioTextMuted
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = StudioSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = StudioTextMuted,
                                    unselectedTextColor = StudioTextMuted
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = UvrRoutes.STUDIO,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(UvrRoutes.STUDIO) {
                        StudioScreen(
                            uiState = uiState,
                            allModels = allModels,
                            favoriteModelIds = preferences.favoriteModelIds,
                            onPickAudio = { pickSingleAudioLauncher.launch(arrayOf("audio/*")) },
                            onAddBatchFiles = { pickMultipleAudioLauncher.launch(arrayOf("audio/*")) },
                            onRemoveQueuedFile = viewModel::removeFromQueue,
                            onSynthesizeTestMix = viewModel::synthesizeTestMix,
                            onSelectModel = viewModel::selectModel,
                            onOpenModelCatalog = { showModelCatalogSheet = true },
                            onUpdateFftSize = viewModel::updateFftSize,
                            onUpdateOverlap = viewModel::updateOverlap,
                            onUpdateAggressiveness = viewModel::updateAggressiveness,
                            onUpdatePostFilter = viewModel::updatePostFilter,
                            onUpdateInvertPrimary = viewModel::updateInvertPrimary,
                            onUpdateNormalizePeak = viewModel::updateNormalizePeak,
                            onUpdateOutputFormat = viewModel::updateOutputFormat,
                            onStartSeparation = { viewModel.startSeparation(navigateToProcessing = true) },
                            onOpenProcessingScreen = { navigateTopLevel(UvrRoutes.PROCESSING) }
                        )
                    }

                    composable(UvrRoutes.PROCESSING) {
                        ProcessingScreen(
                            uiState = uiState,
                            allModels = allModels,
                            favoriteModelIds = preferences.favoriteModelIds,
                            onBack = { navigateTopLevel(UvrRoutes.STUDIO) },
                            onSelectModel = viewModel::selectModel,
                            onOpenModelCatalog = { showModelCatalogSheet = true },
                            onPickAudio = { pickSingleAudioLauncher.launch(arrayOf("audio/*")) },
                            onSynthesizeTestMix = viewModel::synthesizeTestMix,
                            onStartSeparation = { viewModel.startSeparation(navigateToProcessing = false) },
                            onCancelSeparation = viewModel::cancelSeparation,
                            onOpenMixer = viewModel::openCompletedJobInMixer,
                            onExportStem = viewModel::prepareExport,
                            onShareStem = viewModel::shareStem
                        )
                    }

                    composable(UvrRoutes.MIXER) {
                        MixerScreen(
                            mixerState = mixerState,
                            onGoToStudio = { navigateTopLevel(UvrRoutes.STUDIO) },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeekTo = viewModel::seekTo,
                            onSkipBy = viewModel::skipBy,
                            onToggleLoop = viewModel::toggleLoop,
                            onSetCompareOriginal = viewModel::setCompareOriginal,
                            onSetTrackGain = viewModel::setTrackGain,
                            onToggleMute = viewModel::toggleMute,
                            onToggleSolo = viewModel::toggleSolo,
                            onResetMix = viewModel::resetMix,
                            onExportStem = viewModel::prepareExport,
                            onShareStem = viewModel::shareStem
                        )
                    }

                    composable(UvrRoutes.LIBRARY) {
                        LibraryScreen(
                            allJobsCount = allJobs.size,
                            jobs = filteredJobs,
                            selectedFilter = uiState.libraryFilter,
                            searchQuery = uiState.libraryQuery,
                            onSelectFilter = viewModel::setLibraryFilter,
                            onSearchQueryChange = viewModel::setLibraryQuery,
                            onOpenJob = { job -> viewModel.openJobInMixer(job, navigate = true) },
                            onDeleteJob = viewModel::deleteJob,
                            onGoToStudio = { navigateTopLevel(UvrRoutes.STUDIO) }
                        )
                    }

                    composable(UvrRoutes.ENGINES) {
                        EnginesScreen(
                            allModels = allModels,
                            selectedModel = uiState.params.model,
                            favoriteModelIds = preferences.favoriteModelIds,
                            preferences = preferences,
                            cacheSizeBytes = uiState.cacheSizeBytes,
                            onSelectModel = viewModel::selectModel,
                            onToggleFavorite = viewModel::toggleFavoriteModel,
                            onDeleteCustomModel = viewModel::deleteCustomModel,
                            onOpenAddCustomDialog = { showAddCustomModelDialog = true },
                            onImportModelFile = { importModelFileLauncher.launch(arrayOf("*/*")) },
                            onSetAutoOpenMixer = viewModel::setAutoOpenMixer,
                            onSetDefaultNormalize = viewModel::setDefaultNormalize,
                            onSetDefaultFftSize = viewModel::setDefaultFftSize,
                            onSetDefaultOutputFormat = viewModel::setDefaultOutputFormat,
                            onClearCache = viewModel::clearAllCache
                        )
                    }
                }
            }
        }
    }

    if (showModelCatalogSheet) {
        ModelCatalogSheet(
            allModels = allModels,
            selectedModel = uiState.params.model,
            favoriteModelIds = preferences.favoriteModelIds,
            onSelectModel = viewModel::selectModel,
            onToggleFavorite = viewModel::toggleFavoriteModel,
            onDeleteCustomModel = viewModel::deleteCustomModel,
            onImportModelFile = { importModelFileLauncher.launch(arrayOf("*/*")) },
            onOpenAddCustomDialog = { showAddCustomModelDialog = true },
            onDismiss = { showModelCatalogSheet = false }
        )
    }

    if (showAddCustomModelDialog) {
        AddCustomModelDialog(
            onDismiss = { showAddCustomModelDialog = false },
            onCreate = { name, arch, algo, fft, overlap, aggr, desc ->
                viewModel.addCustomModel(
                    displayName = name,
                    architecture = arch,
                    algorithm = algo,
                    fftSize = fft,
                    overlapPercent = overlap,
                    aggressiveness = aggr,
                    description = desc
                )
            }
        )
    }
}
