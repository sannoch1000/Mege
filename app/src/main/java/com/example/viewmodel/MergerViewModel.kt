package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppDatabase
import com.example.data.ProjectRepository
import com.example.data.SettingsRepository
import com.example.model.AppSettings
import com.example.model.AspectRatioMode
import com.example.model.BackgroundMusic
import com.example.model.EditorSnapshot
import com.example.model.ExportConfig
import com.example.model.ExportFps
import com.example.model.ExportQuality
import com.example.model.ExportResolution
import com.example.model.MergeState
import com.example.model.ProjectSummary
import com.example.model.StagedVideo
import com.example.model.VideoClip
import com.example.service.VideoMergerEngine
import com.example.util.VideoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MergerViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val projectRepository = ProjectRepository(
        context = appContext,
        projectDao = AppDatabase.getInstance(appContext).projectDao()
    )
    private val settingsRepository = SettingsRepository(appContext)

    val recentProjects: StateFlow<List<ProjectSummary>> = projectRepository.recentProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _activeProjectId = MutableStateFlow(UUID.randomUUID().toString())
    private val _projectTitle = MutableStateFlow("New Video Project")
    val projectTitle: StateFlow<String> = _projectTitle.asStateFlow()

    private val _editorState = MutableStateFlow(EditorSnapshot())
    val editorState: StateFlow<EditorSnapshot> = _editorState.asStateFlow()

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _stagedVideos = MutableStateFlow<List<StagedVideo>>(emptyList())
    val stagedVideos: StateFlow<List<StagedVideo>> = _stagedVideos.asStateFlow()

    private val _exportConfig = MutableStateFlow(ExportConfig())
    val exportConfig: StateFlow<ExportConfig> = _exportConfig.asStateFlow()

    private val _mergeState = MutableStateFlow<MergeState>(MergeState.Idle)
    val mergeState: StateFlow<MergeState> = _mergeState.asStateFlow()

    private val _isProcessingImport = MutableStateFlow(false)
    val isProcessingImport: StateFlow<Boolean> = _isProcessingImport.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var mergerEngine: VideoMergerEngine? = null
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            val defaults = settingsRepository.settingsFlow.first()
            _exportConfig.value = ExportConfig(
                resolution = defaults.defaultResolution,
                fps = defaults.defaultFps,
                quality = defaults.defaultQuality
            )
            _editorState.value = _editorState.value.copy(
                smoothTransitions = defaults.defaultTransitions
            )
        }
        refreshCacheSize()
    }

    // region Project Lifecycle

    fun startNewProject() {
        viewModelScope.launch {
            val defaults = appSettings.value
            val nextNum = recentProjects.value.size + 1
            _activeProjectId.value = UUID.randomUUID().toString()
            _projectTitle.value = "Project #$nextNum"
            undoStack.clear()
            redoStack.clear()
            syncUndoRedoFlags()
            _selectedClipId.value = null
            _stagedVideos.value = emptyList()
            _mergeState.value = MergeState.Idle
            _editorState.value = EditorSnapshot(
                smoothTransitions = defaults.defaultTransitions
            )
            _exportConfig.value = ExportConfig(
                resolution = defaults.defaultResolution,
                fps = defaults.defaultFps,
                quality = defaults.defaultQuality
            )
        }
    }

    fun openRecentProject(projectId: String, onLoaded: () -> Unit) {
        viewModelScope.launch {
            _isProcessingImport.value = true
            val loaded = projectRepository.loadProject(projectId) { uri ->
                VideoUtils.extractThumbnailOnly(appContext, uri)
            }
            _isProcessingImport.value = false
            if (loaded != null && loaded.snapshot.clips.isNotEmpty()) {
                _activeProjectId.value = loaded.id
                _projectTitle.value = loaded.title
                _editorState.value = loaded.snapshot
                _selectedClipId.value = loaded.snapshot.clips.firstOrNull()?.id
                undoStack.clear()
                redoStack.clear()
                syncUndoRedoFlags()
                _mergeState.value = MergeState.Idle
                onLoaded()
            } else {
                _snackbarMessage.value = "Could not open project. Original video files may have moved."
            }
        }
    }

    fun deleteRecentProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
            _snackbarMessage.value = "Project removed"
        }
    }

    fun updateProjectTitle(newTitle: String) {
        _projectTitle.value = newTitle
        persistActiveProject()
    }

    private fun persistActiveProject() {
        val current = _editorState.value
        if (current.clips.isEmpty()) return
        val id = _activeProjectId.value
        val title = _projectTitle.value
        viewModelScope.launch {
            projectRepository.saveProject(id, title, current)
        }
    }

    // endregion

    // region Select Videos Staging

    fun importToStaging(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isProcessingImport.value = true
            val existingUris = _stagedVideos.value.mapNotNull { it.clip.uri?.toString() }.toSet()
            val added = mutableListOf<StagedVideo>()
            for (uri in uris) {
                if (uri.toString() in existingUris) continue
                val clip = VideoUtils.extractVideoInfo(appContext, uri)
                if (clip != null) {
                    added.add(StagedVideo(clip = clip, isSelected = true))
                }
            }
            if (added.isNotEmpty()) {
                _stagedVideos.value = _stagedVideos.value + added
                _snackbarMessage.value = "Found ${added.size} video${if (added.size > 1) "s" else ""}"
            } else if (uris.isNotEmpty()) {
                _snackbarMessage.value = "No new readable videos were added."
            }
            _isProcessingImport.value = false
        }
    }

    fun loadDemoClipsToStaging() {
        viewModelScope.launch {
            _isProcessingImport.value = true
            try {
                val clips = loadBundledDemoClips()
                if (clips.isNotEmpty()) {
                    val existingNames = _stagedVideos.value.map { it.clip.displayName }.toSet()
                    val staged = clips
                        .filter { it.displayName !in existingNames }
                        .map { StagedVideo(clip = it, isSelected = true) }
                    if (staged.isNotEmpty()) {
                        _stagedVideos.value = _stagedVideos.value + staged
                    }
                    _snackbarMessage.value = "Loaded ${clips.size} demo clips"
                }
            } catch (e: Exception) {
                Log.e("MergerViewModel", "Failed loading demo clips", e)
                _snackbarMessage.value = "Failed to load demo clips"
            } finally {
                _isProcessingImport.value = false
            }
        }
    }

    fun loadDemoProjectDirectly(onReady: () -> Unit) {
        viewModelScope.launch {
            _isProcessingImport.value = true
            try {
                val defaults = appSettings.value
                val clips = loadBundledDemoClips()
                if (clips.isNotEmpty()) {
                    _activeProjectId.value = UUID.randomUUID().toString()
                    _projectTitle.value = "Demo Highlight Reel"
                    undoStack.clear()
                    redoStack.clear()
                    syncUndoRedoFlags()
                    _editorState.value = EditorSnapshot(
                        clips = clips,
                        smoothTransitions = defaults.defaultTransitions
                    )
                    _selectedClipId.value = clips.first().id
                    _mergeState.value = MergeState.Idle
                    persistActiveProject()
                    onReady()
                }
            } catch (e: Exception) {
                _snackbarMessage.value = "Failed to prepare demo project: ${e.message}"
            } finally {
                _isProcessingImport.value = false
            }
        }
    }

    private suspend fun loadBundledDemoClips(): List<VideoClip> {
        val uri1 = VideoUtils.copyRawResourceToCache(appContext, R.raw.sample_clip_intro, "demo_intro.mp4")
        val clip1 = VideoUtils.extractVideoInfo(appContext, uri1, "Intro_Wave.mp4")

        val uri2 = VideoUtils.copyRawResourceToCache(appContext, R.raw.sample_clip_middle, "demo_middle.mp4")
        val clip2 = VideoUtils.extractVideoInfo(appContext, uri2, "Color_Bars.mp4")

        val uri3 = VideoUtils.copyRawResourceToCache(appContext, R.raw.sample_clip_outro, "demo_outro.mp4")
        val clip3 = VideoUtils.extractVideoInfo(appContext, uri3, "Outro_Grid.mp4")

        return listOfNotNull(clip1, clip2, clip3).map { it.copy(isSample = true) }
    }

    fun toggleStagedSelection(clipId: String) {
        _stagedVideos.value = _stagedVideos.value.map { item ->
            if (item.clip.id == clipId) item.copy(isSelected = !item.isSelected) else item
        }
    }

    fun setAllStagedSelected(selected: Boolean) {
        _stagedVideos.value = _stagedVideos.value.map { it.copy(isSelected = selected) }
    }

    fun clearStaged() {
        _stagedVideos.value = emptyList()
    }

    fun commitStagedToEditor(): Boolean {
        val selectedClips = _stagedVideos.value
            .filter { it.isSelected }
            .map { it.clip.copy(id = UUID.randomUUID().toString()) }
        if (selectedClips.isEmpty()) return false

        applyEditorMutation { current ->
            current.copy(clips = current.clips + selectedClips)
        }
        if (_selectedClipId.value == null) {
            _selectedClipId.value = selectedClips.first().id
        }
        _stagedVideos.value = emptyList()
        return true
    }

    // endregion

    // region Editor Timeline, Trim, Audio & Undo/Redo

    private fun applyEditorMutation(transform: (EditorSnapshot) -> EditorSnapshot) {
        val current = _editorState.value
        val updated = transform(current)
        if (updated == current) return
        undoStack.addLast(current)
        if (undoStack.size > 30) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        _editorState.value = updated
        syncUndoRedoFlags()
        persistActiveProject()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        redoStack.addLast(_editorState.value)
        _editorState.value = previous
        if (_selectedClipId.value !in previous.clips.map { it.id }) {
            _selectedClipId.value = previous.clips.firstOrNull()?.id
        }
        syncUndoRedoFlags()
        persistActiveProject()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_editorState.value)
        _editorState.value = next
        if (_selectedClipId.value !in next.clips.map { it.id }) {
            _selectedClipId.value = next.clips.firstOrNull()?.id
        }
        syncUndoRedoFlags()
        persistActiveProject()
    }

    private fun syncUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun selectClip(clipId: String) {
        _selectedClipId.value = clipId
    }

    fun moveClip(fromIndex: Int, toIndex: Int) {
        val list = _editorState.value.clips
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        applyEditorMutation { current ->
            val mutable = current.clips.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            current.copy(clips = mutable)
        }
    }

    fun moveSelectedClipLeft() {
        val clips = _editorState.value.clips
        val idx = clips.indexOfFirst { it.id == _selectedClipId.value }
        if (idx > 0) moveClip(idx, idx - 1)
    }

    fun moveSelectedClipRight() {
        val clips = _editorState.value.clips
        val idx = clips.indexOfFirst { it.id == _selectedClipId.value }
        if (idx >= 0 && idx < clips.lastIndex) moveClip(idx, idx + 1)
    }

    fun trimClip(clipId: String, startMs: Long, endMs: Long) {
        applyEditorMutation { current ->
            val updatedClips = current.clips.map { clip ->
                if (clip.id == clipId) {
                    val safeStart = startMs.coerceIn(0L, (clip.durationMs - 200L).coerceAtLeast(0L))
                    val safeEnd = endMs.coerceIn(safeStart + 200L, clip.durationMs.coerceAtLeast(safeStart + 200L))
                    clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
                } else {
                    clip
                }
            }
            current.copy(clips = updatedClips)
        }
        _snackbarMessage.value = "Trim updated"
    }

    fun removeClip(clipId: String) {
        val clips = _editorState.value.clips
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return

        applyEditorMutation { current ->
            current.copy(clips = current.clips.filterNot { it.id == clipId })
        }

        val remaining = _editorState.value.clips
        _selectedClipId.value = when {
            remaining.isEmpty() -> null
            idx < remaining.size -> remaining[idx].id
            else -> remaining.last().id
        }
        _snackbarMessage.value = "Clip removed (tap Undo to restore)"
    }

    fun duplicateClip(clipId: String) {
        val clips = _editorState.value.clips
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return
        val copy = clips[idx].copy(
            id = UUID.randomUUID().toString(),
            displayName = "${clips[idx].displayName} (Copy)"
        )
        applyEditorMutation { current ->
            val mutable = current.clips.toMutableList()
            mutable.add(idx + 1, copy)
            current.copy(clips = mutable)
        }
        _selectedClipId.value = copy.id
    }

    fun setBackgroundMusicFromUri(uri: Uri) {
        viewModelScope.launch {
            val music = VideoUtils.extractAudioInfo(appContext, uri)
            if (music != null) {
                applyEditorMutation { it.copy(backgroundMusic = music) }
                _snackbarMessage.value = "Added music: ${music.displayName}"
            } else {
                _snackbarMessage.value = "Could not load selected audio track."
            }
        }
    }

    fun loadDemoBackgroundMusic() {
        viewModelScope.launch {
            try {
                val uri = VideoUtils.copyRawResourceToCache(appContext, R.raw.demo_bgm, "demo_ambient_bgm.m4a")
                val music = VideoUtils.extractAudioInfo(
                    context = appContext,
                    uri = uri,
                    fallbackName = "Ambient Synth Beat (Demo)",
                    isDemo = true
                )
                if (music != null) {
                    applyEditorMutation { it.copy(backgroundMusic = music) }
                    _snackbarMessage.value = "Added demo background music"
                }
            } catch (e: Exception) {
                _snackbarMessage.value = "Failed to load demo audio"
            }
        }
    }

    fun removeBackgroundMusic() {
        applyEditorMutation { it.copy(backgroundMusic = null) }
    }

    fun setVideoVolumeLive(volume: Float) {
        _editorState.value = _editorState.value.copy(videoVolume = volume.coerceIn(0f, 1f))
    }

    fun commitVolumeChange(previousSnapshot: EditorSnapshot) {
        if (previousSnapshot == _editorState.value) return
        undoStack.addLast(previousSnapshot)
        if (undoStack.size > 30) undoStack.removeFirst()
        redoStack.clear()
        syncUndoRedoFlags()
        persistActiveProject()
    }

    fun setMusicVolumeLive(volume: Float) {
        _editorState.value = _editorState.value.copy(musicVolume = volume.coerceIn(0f, 1f))
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        applyEditorMutation { it.copy(aspectRatio = mode) }
    }

    fun setSmoothTransitions(enabled: Boolean) {
        applyEditorMutation { it.copy(smoothTransitions = enabled) }
    }

    // endregion

    // region Export & Settings

    fun setExportResolution(resolution: ExportResolution) {
        _exportConfig.value = _exportConfig.value.copy(resolution = resolution)
    }

    fun setExportFps(fps: ExportFps) {
        _exportConfig.value = _exportConfig.value.copy(fps = fps)
    }

    fun setExportQuality(quality: ExportQuality) {
        _exportConfig.value = _exportConfig.value.copy(quality = quality)
    }

    fun startExport() {
        val state = _editorState.value
        val config = _exportConfig.value
        if (state.clips.isEmpty()) {
            _snackbarMessage.value = "Add at least one video clip first."
            return
        }

        viewModelScope.launch {
            val engine = VideoMergerEngine(appContext)
            mergerEngine = engine
            var elapsedSec = 0

            _mergeState.value = MergeState.Merging(0, "Initializing Video Merger...", 0)

            timerJob?.cancel()
            timerJob = launch {
                while (isActive) {
                    delay(1000)
                    elapsedSec++
                    val cur = _mergeState.value
                    if (cur is MergeState.Merging) {
                        _mergeState.value = cur.copy(elapsedSeconds = elapsedSec)
                    }
                }
            }

            val result = engine.mergeVideos(
                clips = state.clips,
                config = config,
                aspectRatio = state.aspectRatio,
                backgroundMusic = state.backgroundMusic,
                videoVolume = state.videoVolume,
                musicVolume = state.musicVolume,
                smoothTransitions = state.smoothTransitions,
                onProgress = { percent, phase ->
                    _mergeState.value = MergeState.Merging(percent, phase, elapsedSec)
                }
            )

            timerJob?.cancel()
            refreshCacheSize()

            when (result) {
                is VideoMergerEngine.MergeResult.Success -> {
                    val info = VideoUtils.extractVideoInfo(appContext, result.uri)
                    val dur = info?.durationMs?.takeIf { it > 0 } ?: state.totalDurationMs
                    val size = result.file.length()
                    val resText = info?.resolutionFormatted?.takeIf { it != "Auto" } ?: result.resolutionLabel

                    _mergeState.value = MergeState.Success(
                        outputUri = result.uri,
                        outputFile = result.file,
                        totalDurationMs = dur,
                        outputSizeBytes = size,
                        resolutionText = resText,
                        fpsText = "${config.fps.fps} FPS"
                    )
                }
                is VideoMergerEngine.MergeResult.Failure -> {
                    _mergeState.value = MergeState.Error(result.message)
                }
                VideoMergerEngine.MergeResult.Cancelled -> {
                    _mergeState.value = MergeState.Idle
                    _snackbarMessage.value = "Export cancelled"
                }
            }
        }
    }

    fun cancelExport() {
        timerJob?.cancel()
        mergerEngine?.cancelMerge()
        _mergeState.value = MergeState.Idle
        _snackbarMessage.value = "Export cancelled"
    }

    fun resetMergeState() {
        _mergeState.value = MergeState.Idle
    }

    fun saveToGallery(onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val state = _mergeState.value
        if (state !is MergeState.Success) return

        viewModelScope.launch {
            val savedUri = VideoUtils.saveVideoToGallery(
                context = appContext,
                sourceFile = state.outputFile,
                title = _projectTitle.value
            )
            withContext(Dispatchers.Main) {
                if (savedUri != null) {
                    onSuccess("Saved to Movies/VideoMerger in your Gallery!")
                } else {
                    onError("Could not save video to Gallery.")
                }
            }
        }
    }

    fun shareMergedVideo(context: Context) {
        val state = _mergeState.value
        if (state !is MergeState.Success) return
        VideoUtils.shareVideo(context, state.outputFile)
    }

    fun updateDefaultResolution(resolution: ExportResolution) {
        viewModelScope.launch { settingsRepository.updateDefaultResolution(resolution) }
    }

    fun updateDefaultFps(fps: ExportFps) {
        viewModelScope.launch { settingsRepository.updateDefaultFps(fps) }
    }

    fun updateDefaultQuality(quality: ExportQuality) {
        viewModelScope.launch { settingsRepository.updateDefaultQuality(quality) }
    }

    fun updateDefaultTransitions(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateDefaultTransitions(enabled) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = VideoUtils.getTempCacheSizeBytes(appContext)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            VideoUtils.clearTempCache(appContext)
            refreshCacheSize()
            _snackbarMessage.value = "Temporary cache cleared"
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    // endregion
}
