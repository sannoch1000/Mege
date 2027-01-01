package com.example.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SelectVideosScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.CardBackground
import com.example.ui.theme.MainBackground
import com.example.ui.theme.MainText
import com.example.ui.theme.SecondaryCyan
import com.example.viewmodel.MergerViewModel

object AppRoutes {
    const val ROUTE_HOME = "home"
    const val ROUTE_SELECT = "select"
    const val ROUTE_EDITOR = "editor"
    const val ROUTE_EXPORT = "export"
    const val ROUTE_SETTINGS = "settings"
}

@Composable
fun VideoMergerApp(
    viewModel: MergerViewModel = viewModel()
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val recentProjects by viewModel.recentProjects.collectAsStateWithLifecycle()
    val projectTitle by viewModel.projectTitle.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val selectedClipId by viewModel.selectedClipId.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val stagedVideos by viewModel.stagedVideos.collectAsStateWithLifecycle()
    val exportConfig by viewModel.exportConfig.collectAsStateWithLifecycle()
    val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val isProcessingImport by viewModel.isProcessingImport.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MainBackground,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = CardBackground,
                    contentColor = MainText,
                    actionColor = SecondaryCyan
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = AppRoutes.ROUTE_HOME,
                enterTransition = {
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Left,
                        animationSpec = tween(260)
                    ) + fadeIn(animationSpec = tween(220))
                },
                exitTransition = {
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Left,
                        animationSpec = tween(260)
                    ) + fadeOut(animationSpec = tween(180))
                },
                popEnterTransition = {
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(260)
                    ) + fadeIn(animationSpec = tween(220))
                },
                popExitTransition = {
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(260)
                    ) + fadeOut(animationSpec = tween(180))
                }
            ) {
                composable(AppRoutes.ROUTE_HOME) {
                    HomeScreen(
                        recentProjects = recentProjects,
                        isLoadingProject = isProcessingImport,
                        onCreateNewProject = {
                            viewModel.startNewProject()
                            navController.navigate(AppRoutes.ROUTE_SELECT)
                        },
                        onSelectVideos = {
                            viewModel.startNewProject()
                            navController.navigate(AppRoutes.ROUTE_SELECT)
                        },
                        onTryDemoProject = {
                            viewModel.loadDemoProjectDirectly {
                                navController.navigate(AppRoutes.ROUTE_EDITOR)
                            }
                        },
                        onOpenProject = { projectId ->
                            viewModel.openRecentProject(projectId) {
                                navController.navigate(AppRoutes.ROUTE_EDITOR)
                            }
                        },
                        onDeleteProject = { projectId ->
                            viewModel.deleteRecentProject(projectId)
                        },
                        onOpenSettings = {
                            viewModel.refreshCacheSize()
                            navController.navigate(AppRoutes.ROUTE_SETTINGS)
                        }
                    )
                }

                composable(AppRoutes.ROUTE_SELECT) {
                    SelectVideosScreen(
                        stagedVideos = stagedVideos,
                        isImporting = isProcessingImport,
                        onImportUris = { uris -> viewModel.importToStaging(uris) },
                        onLoadDemoClips = { viewModel.loadDemoClipsToStaging() },
                        onToggleSelect = { clipId -> viewModel.toggleStagedSelection(clipId) },
                        onSelectAll = { selected -> viewModel.setAllStagedSelected(selected) },
                        onAddSelectedToEditor = {
                            if (viewModel.commitStagedToEditor()) {
                                val editorInBackStack = navController.previousBackStackEntry?.destination?.route == AppRoutes.ROUTE_EDITOR
                                if (editorInBackStack) {
                                    navController.popBackStack()
                                } else {
                                    navController.navigate(AppRoutes.ROUTE_EDITOR) {
                                        popUpTo(AppRoutes.ROUTE_SELECT) { inclusive = true }
                                    }
                                }
                            }
                        },
                        onBack = {
                            viewModel.clearStaged()
                            navController.popBackStack()
                        }
                    )
                }

                composable(AppRoutes.ROUTE_EDITOR) {
                    VideoEditorScreen(
                        projectTitle = projectTitle,
                        editorState = editorState,
                        selectedClipId = selectedClipId,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        onUpdateTitle = { viewModel.updateProjectTitle(it) },
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                        onSelectClip = { viewModel.selectClip(it) },
                        onMoveClip = { from, to -> viewModel.moveClip(from, to) },
                        onMoveSelectedLeft = { viewModel.moveSelectedClipLeft() },
                        onMoveSelectedRight = { viewModel.moveSelectedClipRight() },
                        onTrimClip = { id, start, end -> viewModel.trimClip(id, start, end) },
                        onDuplicateClip = { viewModel.duplicateClip(it) },
                        onRemoveClip = { viewModel.removeClip(it) },
                        onAddMoreVideos = { navController.navigate(AppRoutes.ROUTE_SELECT) },
                        onPickMusicUri = { viewModel.setBackgroundMusicFromUri(it) },
                        onLoadDemoMusic = { viewModel.loadDemoBackgroundMusic() },
                        onRemoveMusic = { viewModel.removeBackgroundMusic() },
                        onVideoVolumeLive = { viewModel.setVideoVolumeLive(it) },
                        onMusicVolumeLive = { viewModel.setMusicVolumeLive(it) },
                        onCommitVolumeChange = { viewModel.commitVolumeChange(it) },
                        onSetAspectRatio = { viewModel.setAspectRatio(it) },
                        onSetSmoothTransitions = { viewModel.setSmoothTransitions(it) },
                        onProceedToExport = { navController.navigate(AppRoutes.ROUTE_EXPORT) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(AppRoutes.ROUTE_EXPORT) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    ExportScreen(
                        projectTitle = projectTitle,
                        editorState = editorState,
                        exportConfig = exportConfig,
                        mergeState = mergeState,
                        onSelectResolution = { viewModel.setExportResolution(it) },
                        onSelectFps = { viewModel.setExportFps(it) },
                        onSelectQuality = { viewModel.setExportQuality(it) },
                        onStartExport = { viewModel.startExport() },
                        onCancelExport = { viewModel.cancelExport() },
                        onResetMergeState = { viewModel.resetMergeState() },
                        onSaveToGallery = { onOk, onErr -> viewModel.saveToGallery(onOk, onErr) },
                        onShareVideo = { viewModel.shareMergedVideo(context) },
                        onBackToEditor = { navController.popBackStack() },
                        onBackToHome = {
                            navController.popBackStack(AppRoutes.ROUTE_HOME, inclusive = false)
                        }
                    )
                }

                composable(AppRoutes.ROUTE_SETTINGS) {
                    SettingsScreen(
                        settings = appSettings,
                        cacheSizeBytes = cacheSizeBytes,
                        onUpdateDefaultResolution = { viewModel.updateDefaultResolution(it) },
                        onUpdateDefaultFps = { viewModel.updateDefaultFps(it) },
                        onUpdateDefaultQuality = { viewModel.updateDefaultQuality(it) },
                        onUpdateDefaultTransitions = { viewModel.updateDefaultTransitions(it) },
                        onClearCache = { viewModel.clearCache() },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
