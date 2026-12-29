package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.UvrApplication
import com.example.audio.AudioCodecIO
import com.example.audio.AudioMetadata
import com.example.audio.DspAlgorithmKind
import com.example.audio.JobState
import com.example.audio.MixerState
import com.example.audio.MixerTrackState
import com.example.audio.ModelArchitecture
import com.example.audio.OutputFormat
import com.example.audio.PipelineStage
import com.example.audio.ProcessingProgress
import com.example.audio.QueuedFile
import com.example.audio.SeparationModel
import com.example.audio.SeparationParams
import com.example.audio.StageStatus
import com.example.audio.StemRole
import com.example.audio.UvrModelCatalog
import com.example.audio.formatFileSize
import com.example.data.JobWithStems
import com.example.data.SettingsRepository
import com.example.data.StudioPreferences
import com.example.data.UvrRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
    data object NavigateToProcessing : UiEvent
    data object NavigateToMixer : UiEvent
    data class LaunchShareIntent(val intent: Intent) : UiEvent
}

data class PendingExport(
    val sourcePath: String,
    val suggestedName: String
)

data class StudioUiState(
    val selectedAudio: AudioMetadata? = null,
    val isLoadingAudio: Boolean = false,
    val params: SeparationParams = SeparationParams(),
    val batchQueue: List<QueuedFile> = emptyList(),
    val progress: ProcessingProgress = ProcessingProgress(),
    val completedJob: JobWithStems? = null,
    val libraryFilter: String = "All",
    val libraryQuery: String = "",
    val cacheSizeBytes: Long = 0L,
    val pendingExport: PendingExport? = null
)

class UvrViewModel(
    application: Application,
    private val repository: UvrRepository,
    private val settingsRepository: SettingsRepository,
    private val separatorEngine: com.example.audio.StemSeparatorEngine,
    private val stemPlayer: com.example.audio.MultiStemPlayer
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<StudioPreferences> = settingsRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StudioPreferences()
    )

    val customModels: StateFlow<List<SeparationModel>> = repository.customModels.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allModels: StateFlow<List<SeparationModel>> = repository.customModels
        .combine(preferences) { custom, _ -> custom + UvrModelCatalog.builtInModels }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UvrModelCatalog.builtInModels
        )

    val allJobs: StateFlow<List<JobWithStems>> = repository.jobsWithStems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredJobs: StateFlow<List<JobWithStems>> = combine(allJobs, _uiState) { jobs, state ->
        jobs.filter { item ->
            val matchesFilter = when (state.libraryFilter) {
                "All" -> true
                else -> item.job.categoryTag == state.libraryFilter
            }
            val q = state.libraryQuery.trim()
            val matchesQuery = q.isEmpty() ||
                item.job.trackName.contains(q, ignoreCase = true) ||
                item.job.modelDisplayName.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val mixerState: StateFlow<MixerState> = stemPlayer.state

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var activeSeparationJob: Job? = null
    private var defaultsLoaded = false

    init {
        refreshCacheSize()
        viewModelScope.launch {
            settingsRepository.preferences.collect { prefs ->
                if (!defaultsLoaded) {
                    defaultsLoaded = true
                    _uiState.update { cur ->
                        cur.copy(
                            params = cur.params.copy(
                                fftSize = prefs.defaultFftSize,
                                normalizePeak = prefs.defaultNormalize,
                                outputFormat = prefs.defaultOutputFormat
                            )
                        )
                    }
                }
            }
        }
    }

    fun onAudioPicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAudio = true) }
            try {
                // Persist read permission safely if possible (fails harmlessly on non-persistable URIs)
                try {
                    getApplication<Application>().contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {}

                val meta = AudioCodecIO.queryMetadata(getApplication(), uri)
                _uiState.update { it.copy(selectedAudio = meta, isLoadingAudio = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingAudio = false) }
                _events.emit(UiEvent.ShowMessage("Couldn't read audio file: ${e.localizedMessage ?: "unknown error"}"))
            }
        }
    }

    fun addBatchFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val currentModel = _uiState.value.params.model
            val added = mutableListOf<QueuedFile>()
            for (uri in uris) {
                try {
                    val meta = AudioCodecIO.queryMetadata(getApplication(), uri)
                    added.add(QueuedFile(UUID.randomUUID().toString(), meta, currentModel))
                } catch (_: Exception) {}
            }
            if (added.isNotEmpty()) {
                _uiState.update { cur ->
                    val newSelected = cur.selectedAudio ?: added.first().metadata
                    val remaining = if (cur.selectedAudio == null) added.drop(1) else added
                    cur.copy(
                        selectedAudio = newSelected,
                        batchQueue = cur.batchQueue + remaining
                    )
                }
                _events.emit(UiEvent.ShowMessage("Added ${added.size} file(s) to studio queue"))
            }
        }
    }

    fun removeFromQueue(id: String) {
        _uiState.update { cur -> cur.copy(batchQueue = cur.batchQueue.filterNot { it.id == id }) }
    }

    fun synthesizeTestMix() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAudio = true) }
            try {
                val meta = AudioCodecIO.synthesizeTestMix(getApplication())
                _uiState.update { it.copy(selectedAudio = meta, isLoadingAudio = false) }
                refreshCacheSize()
                _events.emit(UiEvent.ShowMessage("Synthesized 8s stereo reference mix (120 BPM)"))
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingAudio = false) }
                _events.emit(UiEvent.ShowMessage("Failed to synthesize test mix"))
            }
        }
    }

    fun selectModel(model: SeparationModel) {
        _uiState.update { cur ->
            cur.copy(
                params = cur.params.copy(
                    model = model,
                    fftSize = model.defaultFftSize,
                    overlapPercent = model.defaultOverlapPercent,
                    aggressiveness = model.defaultAggressiveness
                )
            )
        }
    }

    fun updateFftSize(fftSize: Int) {
        _uiState.update { it.copy(params = it.params.copy(fftSize = fftSize)) }
    }

    fun updateOverlap(overlapPercent: Int) {
        _uiState.update { it.copy(params = it.params.copy(overlapPercent = overlapPercent)) }
    }

    fun updateAggressiveness(value: Float) {
        _uiState.update { it.copy(params = it.params.copy(aggressiveness = value.coerceIn(0.15f, 1.0f))) }
    }

    fun updatePostFilter(enabled: Boolean) {
        _uiState.update { it.copy(params = it.params.copy(postFilterEnabled = enabled)) }
    }

    fun updateInvertPrimary(enabled: Boolean) {
        _uiState.update { it.copy(params = it.params.copy(invertPrimaryStem = enabled)) }
    }

    fun updateNormalizePeak(enabled: Boolean) {
        _uiState.update { it.copy(params = it.params.copy(normalizePeak = enabled)) }
    }

    fun updateOutputFormat(format: OutputFormat) {
        _uiState.update { it.copy(params = it.params.copy(outputFormat = format)) }
    }

    fun startSeparation(navigateToProcessing: Boolean = true) {
        if (activeSeparationJob?.isActive == true) {
            if (navigateToProcessing) _events.tryEmit(UiEvent.NavigateToProcessing)
            return
        }
        val audio = _uiState.value.selectedAudio
        if (audio == null) {
            _events.tryEmit(UiEvent.ShowMessage("Select an audio file or load the Test Mix first"))
            return
        }

        val currentParams = _uiState.value.params
        if (navigateToProcessing) {
            _events.tryEmit(UiEvent.NavigateToProcessing)
        }

        activeSeparationJob = viewModelScope.launch {
            runSeparationFor(audio, currentParams)
        }
    }

    private suspend fun runSeparationFor(audio: AudioMetadata, params: SeparationParams) {
        val folderName = "job_${System.currentTimeMillis()}"
        _uiState.update {
            it.copy(
                completedJob = null,
                progress = ProcessingProgress(
                    state = JobState.RUNNING,
                    activeTrackName = audio.displayName,
                    activeModel = params.model,
                    overallProgress = 0.01f,
                    currentStageLabel = "Initializing ${params.model.displayName}…",
                    sampleRate = audio.sampleRate,
                    fftSize = params.fftSize
                )
            )
        }

        try {
            val result = separatorEngine.separate(
                context = getApplication(),
                metadata = audio,
                params = params,
                jobFolderName = folderName,
                onProgress = { snapshot ->
                    _uiState.update { cur -> cur.copy(progress = snapshot) }
                }
            )
            val savedId = repository.saveCompletedJob(audio, params, result)
            val loaded = repository.getJobWithStems(savedId)
            _uiState.update { cur ->
                cur.copy(
                    completedJob = loaded,
                    progress = cur.progress.copy(
                        state = JobState.COMPLETED,
                        overallProgress = 1f,
                        completedJobId = savedId
                    )
                )
            }
            refreshCacheSize()

            // Process next queued item automatically if user queued multiple tracks
            val nextQueued = _uiState.value.batchQueue.firstOrNull()
            if (nextQueued != null) {
                _uiState.update { cur ->
                    cur.copy(
                        selectedAudio = nextQueued.metadata,
                        batchQueue = cur.batchQueue.drop(1)
                    )
                }
                _events.emit(UiEvent.ShowMessage("Saved \"${audio.displayName}\" — starting next queued track"))
                runSeparationFor(nextQueued.metadata, params.copy(model = nextQueued.model))
            } else {
                if (preferences.value.autoOpenMixer && loaded != null) {
                    openJobInMixer(loaded, navigate = true)
                }
            }
        } catch (e: CancellationException) {
            // Clean up any partial directory on cancel
            val partialDir = File(getApplication<Application>().filesDir, "stems/$folderName")
            if (partialDir.exists()) partialDir.deleteRecursively()
            _uiState.update { cur ->
                cur.copy(
                    progress = cur.progress.copy(
                        state = JobState.CANCELLED,
                        currentStageLabel = "Cancelled by user",
                        liveSpectrum = List(32) { 0f }
                    )
                )
            }
            throw e
        } catch (e: Exception) {
            val partialDir = File(getApplication<Application>().filesDir, "stems/$folderName")
            if (partialDir.exists()) partialDir.deleteRecursively()
            _uiState.update { cur ->
                val failedStages = cur.progress.stageStatuses.mapValues { (_, st) ->
                    if (st == StageStatus.ACTIVE) StageStatus.FAILED else st
                }
                cur.copy(
                    progress = cur.progress.copy(
                        state = JobState.FAILED,
                        stageStatuses = failedStages,
                        currentStageLabel = "Processing failed",
                        liveSpectrum = List(32) { 0f },
                        errorMessage = e.localizedMessage ?: "Unsupported audio stream or codec error"
                    )
                )
            }
        }
    }

    fun cancelSeparation() {
        activeSeparationJob?.cancel()
        activeSeparationJob = null
    }

    fun resetProcessingState() {
        if (_uiState.value.progress.state != JobState.RUNNING) {
            _uiState.update {
                it.copy(
                    completedJob = null,
                    progress = ProcessingProgress()
                )
            }
        }
    }

    fun openJobInMixer(jobWithStems: JobWithStems, navigate: Boolean = true) {
        viewModelScope.launch {
            val tracks = jobWithStems.stems.map { entity ->
                MixerTrackState(
                    stemId = entity.id,
                    role = StemRole.fromKey(entity.roleKey),
                    filePath = entity.filePath,
                    peakDb = entity.peakDb,
                    rmsDb = entity.rmsDb,
                    sizeBytes = entity.sizeBytes,
                    waveformPeaks = entity.parsedWaveform()
                )
            }
            stemPlayer.loadSession(
                jobId = jobWithStems.job.id,
                title = jobWithStems.job.trackName,
                modelName = jobWithStems.job.modelDisplayName,
                sampleRate = jobWithStems.job.sampleRate,
                originalPath = jobWithStems.job.originalFilePath,
                tracks = tracks
            )
            if (navigate) _events.emit(UiEvent.NavigateToMixer)
        }
    }

    fun openCompletedJobInMixer() {
        val job = _uiState.value.completedJob ?: return
        openJobInMixer(job, navigate = true)
    }

    // Mixer controls
    fun togglePlayPause() = stemPlayer.togglePlayPause()
    fun seekTo(ms: Long) = stemPlayer.seekTo(ms)
    fun skipBy(deltaMs: Long) = stemPlayer.skipBy(deltaMs)
    fun toggleLoop() = stemPlayer.toggleLoop()
    fun setCompareOriginal(original: Boolean) = stemPlayer.setCompareOriginal(original)
    fun setTrackGain(stemId: Long, gain: Float) = stemPlayer.setTrackGain(stemId, gain)
    fun toggleMute(stemId: Long) = stemPlayer.toggleMute(stemId)
    fun toggleSolo(stemId: Long) = stemPlayer.toggleSolo(stemId)
    fun resetMix() = stemPlayer.resetMix()

    // Library controls
    fun setLibraryFilter(filter: String) {
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun setLibraryQuery(query: String) {
        _uiState.update { it.copy(libraryQuery = query) }
    }

    fun deleteJob(item: JobWithStems) {
        viewModelScope.launch {
            stemPlayer.clearIfMatches(item.job.id)
            repository.deleteJob(item)
            if (_uiState.value.completedJob?.job?.id == item.job.id) {
                _uiState.update { it.copy(completedJob = null) }
            }
            refreshCacheSize()
            _events.emit(UiEvent.ShowMessage("Deleted \"${item.job.trackName}\""))
        }
    }

    // Export & Share
    fun prepareExport(sourcePath: String, trackTitle: String, roleLabel: String) {
        val cleanTrack = trackTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
        val cleanRole = roleLabel.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val fileName = "${cleanTrack}_${cleanRole}.wav"
        _uiState.update { it.copy(pendingExport = PendingExport(sourcePath, fileName)) }
    }

    fun completeExport(destinationUri: Uri?) {
        val pending = _uiState.value.pendingExport ?: return
        _uiState.update { it.copy(pendingExport = null) }
        if (destinationUri == null) return
        viewModelScope.launch {
            val res = repository.exportStemToUri(pending.sourcePath, destinationUri)
            res.onSuccess { bytes ->
                _events.emit(UiEvent.ShowMessage("Saved ${pending.suggestedName} (${formatFileSize(bytes)})"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("Export failed: ${err.localizedMessage ?: "error"}"))
            }
        }
    }

    fun shareStem(filePath: String, title: String) {
        val intent = repository.buildShareIntent(filePath, title)
        if (intent != null) {
            _events.tryEmit(UiEvent.LaunchShareIntent(intent))
        } else {
            _events.tryEmit(UiEvent.ShowMessage("Stem file not found on device"))
        }
    }

    // Model catalog & favorites
    fun toggleFavoriteModel(modelId: String) {
        viewModelScope.launch { settingsRepository.toggleFavoriteModel(modelId) }
    }

    fun addCustomModel(
        displayName: String,
        architecture: ModelArchitecture,
        algorithm: DspAlgorithmKind,
        fftSize: Int,
        overlapPercent: Int,
        aggressiveness: Float,
        description: String,
        sourceFileName: String? = null
    ) {
        viewModelScope.launch {
            if (displayName.isBlank()) {
                _events.emit(UiEvent.ShowMessage("Please enter a model name"))
                return@launch
            }
            val created = repository.addCustomModel(
                displayName = displayName,
                architecture = architecture,
                algorithm = algorithm,
                fftSize = fftSize,
                overlapPercent = overlapPercent,
                aggressiveness = aggressiveness,
                description = description,
                sourceFileName = sourceFileName
            )
            selectModel(created)
            _events.emit(UiEvent.ShowMessage("Registered custom model: ${created.displayName}"))
        }
    }

    fun importCustomModelFromUri(uri: Uri) {
        viewModelScope.launch {
            val fileName = repository.readDocumentDisplayName(uri)
            val baseName = fileName.substringBeforeLast('.').ifBlank { fileName }
            val lower = baseName.lowercase()
            val (arch, algo, fft) = when {
                lower.contains("6s") || lower.contains("6stem") -> Triple(ModelArchitecture.DEMUCS, DspAlgorithmKind.SIX_STEM_SPLIT, 4096)
                lower.contains("demucs") || lower.contains("hdemucs") -> Triple(ModelArchitecture.DEMUCS, DspAlgorithmKind.FOUR_STEM_SPLIT, 2048)
                lower.contains("dereverb") || lower.contains("reverb") || lower.contains("echo") -> Triple(ModelArchitecture.VR_ARCH, DspAlgorithmKind.DEREVERB_DECAY, 2048)
                lower.contains("denoise") || lower.contains("noise") -> Triple(ModelArchitecture.VR_ARCH, DspAlgorithmKind.DENOISE_FLOOR, 2048)
                lower.contains("crowd") -> Triple(ModelArchitecture.MDX_NET, DspAlgorithmKind.CROWD_DIFFUSE, 2048)
                lower.contains("kara") -> Triple(ModelArchitecture.MDX_NET, DspAlgorithmKind.KARAOKE_CUT, 2048)
                lower.contains("roformer") || lower.contains("mdx23c") -> Triple(ModelArchitecture.ROFORMER, DspAlgorithmKind.VOCAL_MS_SHARP, 4096)
                lower.contains("drum") -> Triple(ModelArchitecture.MDX_NET, DspAlgorithmKind.SINGLE_DRUMS_FOCUS, 2048)
                lower.contains("bass") -> Triple(ModelArchitecture.MDX_NET, DspAlgorithmKind.SINGLE_BASS_FOCUS, 4096)
                lower.contains("wind") -> Triple(ModelArchitecture.VR_ARCH, DspAlgorithmKind.WIND_LEAD_BAND, 2048)
                else -> Triple(ModelArchitecture.MDX_NET, DspAlgorithmKind.VOCAL_MS_BALANCED, 2048)
            }
            val created = repository.addCustomModel(
                displayName = baseName,
                architecture = arch,
                algorithm = algo,
                fftSize = fft,
                overlapPercent = 75,
                aggressiveness = 0.76f,
                description = "Imported UVR5 checkpoint metadata ($fileName). Runs tuned offline STFT DSP profile.",
                sourceFileName = fileName
            )
            selectModel(created)
            _events.emit(UiEvent.ShowMessage("Imported profile \"$baseName\" (${arch.label})"))
        }
    }

    fun deleteCustomModel(modelId: String) {
        viewModelScope.launch {
            repository.deleteCustomModel(modelId)
            if (_uiState.value.params.model.id == modelId) {
                selectModel(UvrModelCatalog.DEFAULT)
            }
            _events.emit(UiEvent.ShowMessage("Removed custom model"))
        }
    }

    // Settings
    fun setAutoOpenMixer(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoOpenMixer(enabled) }
    }

    fun setDefaultNormalize(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDefaultNormalize(enabled)
            updateNormalizePeak(enabled)
        }
    }

    fun setDefaultFftSize(fftSize: Int) {
        viewModelScope.launch {
            settingsRepository.setDefaultFftSize(fftSize)
            updateFftSize(fftSize)
        }
    }

    fun setDefaultOutputFormat(format: OutputFormat) {
        viewModelScope.launch {
            settingsRepository.setDefaultOutputFormat(format)
            updateOutputFormat(format)
        }
    }

    fun clearAllCache() {
        viewModelScope.launch {
            stemPlayer.stopAndReleaseTrack()
            val freed = repository.clearAllStemsAndCache()
            _uiState.update {
                it.copy(
                    completedJob = null,
                    progress = if (it.progress.state == JobState.RUNNING) it.progress else ProcessingProgress(),
                    cacheSizeBytes = 0L
                )
            }
            _events.emit(UiEvent.ShowMessage("Cleared ${formatFileSize(freed)} of cached stems"))
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val size = repository.calculateCacheSizeBytes()
            _uiState.update { it.copy(cacheSizeBytes = size) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeSeparationJob?.cancel()
        stemPlayer.stopAndReleaseTrack()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as UvrApplication)
                UvrViewModel(
                    application = app,
                    repository = app.container.repository,
                    settingsRepository = app.container.settingsRepository,
                    separatorEngine = app.container.separatorEngine,
                    stemPlayer = app.container.stemPlayer
                )
            }
        }
    }
}
