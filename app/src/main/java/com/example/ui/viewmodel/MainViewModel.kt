package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PDDepthApplication
import com.example.data.model.CitySuggestion
import com.example.data.model.DepthConfig
import com.example.data.model.DepthProcessingState
import com.example.data.model.DepthProject
import com.example.data.model.SegmentationMode
import com.example.data.model.TargetDeviceMetrics
import com.example.data.model.WallpaperApplyResult
import com.example.data.model.WallpaperCapabilities
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperTarget
import com.example.data.model.WeatherSnapshot
import com.example.wallpaper.DepthCompositionEngine
import com.example.wallpaper.WallpaperExporter
import com.example.wallpaper.WallpaperHelper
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
import kotlinx.coroutines.launch
import java.util.UUID

data class PendingCropRequest(
    val sourceUri: Uri?,
    val bitmap: Bitmap,
    val initialLabel: String,
    val replaceWallpaperId: String? = null,
)

data class MainUiState(
    val config: DepthConfig = DepthConfig(),
    val wallpapers: List<WallpaperItem> = emptyList(),
    val projects: List<DepthProject> = emptyList(),
    val activeWallpaper: WallpaperItem? = null,
    val baseBitmap: Bitmap? = null,
    val foregroundBitmap: Bitmap? = null,
    val depthState: DepthProcessingState = DepthProcessingState.Idle,
    val weather: WeatherSnapshot? = null,
    val weatherLoading: Boolean = false,
    val cityResults: List<CitySuggestion> = emptyList(),
    val wallpaperCapabilities: WallpaperCapabilities = WallpaperCapabilities(true, true, true),
    val cacheSizeBytes: Long = 0L,
    val showLivePreview: Boolean = false,
    val isExporting: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val targetMetrics: TargetDeviceMetrics = TargetDeviceMetrics(1080, 2340, 9f / 19.5f, "9:19.5"),
    val clockOverlapPercent: Int = 0,
    val hasValidForegroundMask: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PDDepthApplication).container
    val preferencesRepository = container.preferencesRepository
    val wallpaperRepository = container.wallpaperRepository
    val depthEngine = container.depthSegmentationEngine
    val weatherRepository = container.weatherRepository

    private val _baseBitmap = MutableStateFlow<Bitmap?>(null)
    private val _foregroundBitmap = MutableStateFlow<Bitmap?>(null)
    private val _depthState = MutableStateFlow<DepthProcessingState>(DepthProcessingState.Idle)
    private val _cacheSizeBytes = MutableStateFlow(0L)
    private val _showLivePreview = MutableStateFlow(false)
    private val _isExporting = MutableStateFlow(false)
    private val _weatherLoading = MutableStateFlow(false)
    private val _cityResults = MutableStateFlow<List<CitySuggestion>>(emptyList())
    private val _overlapState = MutableStateFlow(Pair(0, false))
    private val _pendingCrop = MutableStateFlow<PendingCropRequest?>(null)
    val pendingCrop: StateFlow<PendingCropRequest?> = _pendingCrop.asStateFlow()

    private val _shareUriEvents = MutableSharedFlow<Uri>(extraBufferCapacity = 2)
    val shareUriEvents: SharedFlow<Uri> = _shareUriEvents.asSharedFlow()

    private val _chooserFallbackEvents = MutableSharedFlow<Uri>(extraBufferCapacity = 2)
    val chooserFallbackEvents: SharedFlow<Uri> = _chooserFallbackEvents.asSharedFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    // Lightweight config undo/redo history
    private val undoStack = ArrayDeque<DepthConfig>()
    private val redoStack = ArrayDeque<DepthConfig>()
    private val _historyFlags = MutableStateFlow(Pair(false, false))

    private var processingJob: Job? = null
    private var lastProcessedSignature: String? = null
    private var pendingCameraUri: Uri? = null

    val configFlow: StateFlow<DepthConfig> = preferencesRepository.configFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DepthConfig())

    val wallpapersFlow: StateFlow<List<WallpaperItem>> = wallpaperRepository.allWallpapersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), wallpaperRepository.curatedWallpapers)

    val projectsFlow: StateFlow<List<DepthProject>> = preferencesRepository.projectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weatherCacheFlow: StateFlow<WeatherSnapshot?> = preferencesRepository.weatherCacheFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val uiState: StateFlow<MainUiState> = combine(
        combine(configFlow, wallpapersFlow, projectsFlow, weatherCacheFlow) { cfg, wps, projs, weather ->
            ConfigBundle(cfg, wps, projs, weather)
        },
        combine(_baseBitmap, _foregroundBitmap, _depthState, _cacheSizeBytes, _showLivePreview) { bg, fg, ds, cache, prev ->
            MediaBundle(bg, fg, ds, cache, prev)
        },
        combine(_isExporting, _weatherLoading, _cityResults, _historyFlags, _overlapState) { exp, wl, cities, hist, overlap ->
            ActionBundle(exp, wl, cities, hist.first, hist.second, overlap.first, overlap.second)
        },
    ) { cfgB, mediaB, actB ->
        val activeWp = cfgB.wallpapers.find { it.id == cfgB.config.selectedWallpaperId }
            ?: cfgB.wallpapers.firstOrNull()
        val metrics = DepthCompositionEngine.resolveTargetMetrics(
            context = getApplication(),
            preset = cfgB.config.targetAspectRatio,
            maxExportHeightPx = cfgB.config.exportQuality.maxHeightPx,
        )
        MainUiState(
            config = cfgB.config,
            wallpapers = cfgB.wallpapers,
            projects = cfgB.projects,
            activeWallpaper = activeWp,
            baseBitmap = mediaB.base,
            foregroundBitmap = mediaB.fg,
            depthState = mediaB.depth,
            weather = cfgB.weather,
            weatherLoading = actB.weatherLoading,
            cityResults = actB.cityResults,
            wallpaperCapabilities = WallpaperHelper.inspectCapabilities(getApplication()),
            cacheSizeBytes = mediaB.cacheBytes,
            showLivePreview = mediaB.showPreview,
            isExporting = actB.exporting,
            canUndo = actB.canUndo,
            canRedo = actB.canRedo,
            targetMetrics = metrics,
            clockOverlapPercent = actB.overlapPercent,
            hasValidForegroundMask = actB.hasValidMask,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        MainUiState(
            wallpapers = wallpaperRepository.curatedWallpapers,
            activeWallpaper = wallpaperRepository.curatedWallpapers.firstOrNull(),
            wallpaperCapabilities = WallpaperHelper.inspectCapabilities(application),
            targetMetrics = DepthCompositionEngine.resolveTargetMetrics(
                context = application,
                preset = DepthConfig().targetAspectRatio,
                maxExportHeightPx = DepthConfig().exportQuality.maxHeightPx,
            ),
        ),
    )

    init {
        refreshCacheSize()
        viewModelScope.launch {
            combine(configFlow, wallpapersFlow) { cfg, wps ->
                val active = wps.find { it.id == cfg.selectedWallpaperId } ?: wps.firstOrNull()
                Pair(cfg, active)
            }.collect { (cfg, active) ->
                if (active != null) {
                    val sig = "${active.id}|${cfg.depthEffectEnabled}|${cfg.segmentationMode.name}|" +
                        "${(cfg.maskThreshold * 100).toInt()}|${(cfg.edgeFeatherPx * 10).toInt()}|" +
                        "${cfg.edgeDecontamination}|${cfg.maxProcessingSizePx}"
                    if (sig != lastProcessedSignature) {
                        lastProcessedSignature = sig
                        processActiveWallpaper(active, cfg, force = false)
                    }
                }
            }
        }
    }

    fun updateConfig(recordUndo: Boolean = true, transform: (DepthConfig) -> DepthConfig) {
        viewModelScope.launch {
            if (recordUndo) {
                val cur = configFlow.value
                val next = transform(cur)
                if (next != cur) {
                    undoStack.addLast(cur)
                    while (undoStack.size > 20) undoStack.removeFirst()
                    redoStack.clear()
                    _historyFlags.value = Pair(undoStack.isNotEmpty(), redoStack.isNotEmpty())
                }
            }
            preferencesRepository.updateConfig(transform)
        }
    }

    fun undoConfig() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(configFlow.value)
        _historyFlags.value = Pair(undoStack.isNotEmpty(), redoStack.isNotEmpty())
        viewModelScope.launch {
            preferencesRepository.updateConfig { prev }
        }
    }

    fun redoConfig() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(configFlow.value)
        _historyFlags.value = Pair(undoStack.isNotEmpty(), redoStack.isNotEmpty())
        viewModelScope.launch {
            preferencesRepository.updateConfig { next }
        }
    }

    fun selectWallpaper(item: WallpaperItem) {
        val recommended = runCatching { SegmentationMode.valueOf(item.recommendedMode) }
            .getOrDefault(SegmentationMode.AUTO)
        updateConfig { cfg ->
            cfg.copy(
                selectedWallpaperId = item.id,
                segmentationMode = recommended,
                bgScale = 1.0f,
                bgOffsetX = 0f,
                bgOffsetY = 0f,
                bgRotationDeg = 0f,
                clockOffsetY = item.defaultClockYOffset,
                clockOffsetX = 0f,
                subjectScale = item.defaultSubjectScale,
                subjectOffsetX = 0f,
                subjectOffsetY = 0f,
                subjectRotationDeg = 0f,
                clockSizeSp = item.defaultClockSizeSp,
            )
        }
        emitMessage("Selected ${item.title}")
    }

    fun updateOverlapMetrics(overlapPercent: Int, hasValidMask: Boolean) {
        val next = Pair(overlapPercent.coerceIn(0, 100), hasValidMask)
        if (_overlapState.value != next) {
            _overlapState.value = next
        }
    }

    fun toggleFavoriteWallpaper(wallpaperId: String) {
        updateConfig(recordUndo = false) { cfg ->
            val next = if (wallpaperId in cfg.favoriteWallpaperIds) {
                cfg.favoriteWallpaperIds - wallpaperId
            } else {
                cfg.favoriteWallpaperIds + wallpaperId
            }
            cfg.copy(favoriteWallpaperIds = next)
        }
    }

    fun createCameraCaptureUri(): Uri {
        return wallpaperRepository.createTempCameraCaptureUri().also { pendingCameraUri = it }
    }

    fun handleCameraCaptureResult(success: Boolean) {
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            startGalleryCropImport(uri, initialLabel = "Camera Photo")
        }
    }

    fun startGalleryCropImport(uri: Uri, initialLabel: String = "My Photo") {
        viewModelScope.launch {
            wallpaperRepository.takePersistableReadPermission(uri)
            val preview = wallpaperRepository.loadPreviewBitmapFromUri(uri, maxDimPx = 1440)
            if (preview == null) {
                emitMessage("Could not open selected image. Try another photo format.")
                return@launch
            }
            _pendingCrop.value = PendingCropRequest(
                sourceUri = uri,
                bitmap = preview,
                initialLabel = initialLabel,
                replaceWallpaperId = null,
            )
        }
    }

    fun startReCropActiveWallpaper() {
        val active = uiState.value.activeWallpaper ?: return
        viewModelScope.launch {
            val bm = depthEngine.loadWallpaperBitmap(active, maxSizePx = 1440)
            if (bm == null) {
                emitMessage("Unable to load wallpaper for cropping.")
                return@launch
            }
            _pendingCrop.value = PendingCropRequest(
                sourceUri = active.sourceUriString?.let { Uri.parse(it) },
                bitmap = bm,
                initialLabel = if (active.isBundled) "${active.title} Crop" else active.title,
                replaceWallpaperId = if (active.isBundled) null else active.id,
            )
        }
    }

    fun cancelPendingCrop() {
        _pendingCrop.value = null
    }

    fun confirmCropAndApply(croppedBitmap: Bitmap, label: String) {
        val req = _pendingCrop.value ?: return
        _pendingCrop.value = null
        viewModelScope.launch {
            val saved = wallpaperRepository.saveCroppedUserWallpaper(
                sourceUri = req.sourceUri,
                croppedBitmap = croppedBitmap,
                label = label,
                replaceWallpaperId = req.replaceWallpaperId,
            )
            if (saved != null) {
                depthEngine.clearCacheForWallpaper(saved.id)
                lastProcessedSignature = null
                updateConfig { cfg ->
                    cfg.copy(
                        selectedWallpaperId = saved.id,
                        segmentationMode = SegmentationMode.AUTO,
                        depthEffectEnabled = true,
                        bgScale = 1.0f,
                        bgOffsetX = 0f,
                        bgOffsetY = 0f,
                        bgRotationDeg = 0f,
                        subjectOffsetX = 0f,
                        subjectOffsetY = 0f,
                        subjectScale = 1.0f,
                        subjectRotationDeg = 0f,
                    )
                }
                emitMessage("Photo imported — extracting subject depth")
            } else {
                emitMessage("Could not save cropped photo.")
            }
        }
    }

    fun deleteUserWallpaper(item: WallpaperItem) {
        if (item.isBundled) return
        viewModelScope.launch {
            wallpaperRepository.deleteUserWallpaper(item.id)
            depthEngine.clearCacheForWallpaper(item.id)
            if (configFlow.value.selectedWallpaperId == item.id) {
                selectWallpaper(wallpaperRepository.curatedWallpapers.first())
            }
            refreshCacheSize()
            emitMessage("Removed ${item.title}")
        }
    }

    fun saveCurrentAsProject(name: String) {
        val state = uiState.value
        val bg = state.baseBitmap ?: run {
            emitMessage("Load a wallpaper first before saving a project.")
            return
        }
        viewModelScope.launch {
            val id = "proj_${UUID.randomUUID().toString().take(8)}"
            val thumbMetrics = DepthCompositionEngine.resolveTargetMetrics(
                context = getApplication(),
                preset = state.config.targetAspectRatio,
                maxExportHeightPx = 1080,
            )
            val thumbH = 1080
            val thumbW = (thumbH * thumbMetrics.aspectRatio).toInt().coerceIn(540, 900)
            val rendered = WallpaperExporter.renderCompositeWallpaper(
                context = getApplication(),
                config = state.config,
                backgroundBitmap = bg,
                foregroundBitmap = state.foregroundBitmap,
                autoClockDark = currentAutoDark(),
                weather = state.weather,
                targetWidthPx = thumbW,
                targetHeightPx = thumbH,
                includeClockOverlay = true,
            )
            val thumbPath = wallpaperRepository.saveProjectThumbnail(id, rendered)
            rendered.recycle()

            val project = DepthProject(
                id = id,
                name = name.trim().ifBlank { state.activeWallpaper?.title ?: "Depth Creation" },
                wallpaperId = state.config.selectedWallpaperId,
                createdAtEpochMs = System.currentTimeMillis(),
                thumbnailPath = thumbPath,
                config = state.config,
            )
            preferencesRepository.saveProjects(listOf(project) + projectsFlow.value)
            emitMessage("Saved \"${project.name}\" to My Wallpapers")
        }
    }

    fun openProject(project: DepthProject) {
        updateConfig { project.config }
        emitMessage("Opened ${project.name}")
    }

    fun duplicateProject(project: DepthProject) {
        viewModelScope.launch {
            val copyId = "proj_${UUID.randomUUID().toString().take(8)}"
            val dup = project.copy(
                id = copyId,
                name = "${project.name} Copy",
                createdAtEpochMs = System.currentTimeMillis(),
            )
            preferencesRepository.saveProjects(listOf(dup) + projectsFlow.value)
            emitMessage("Duplicated ${project.name}")
        }
    }

    fun deleteProject(project: DepthProject) {
        viewModelScope.launch {
            wallpaperRepository.deleteProjectThumbnail(project.thumbnailPath)
            preferencesRepository.saveProjects(projectsFlow.value.filterNot { it.id == project.id })
            emitMessage("Deleted ${project.name}")
        }
    }

    fun exportAndSaveToGallery(context: Context, includeClockOverlay: Boolean = true) {
        val state = uiState.value
        val bg = state.baseBitmap ?: return
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val dims = computeExportDimensions(context, state.config)
                val full = WallpaperExporter.renderCompositeWallpaper(
                    context = context,
                    config = state.config,
                    backgroundBitmap = bg,
                    foregroundBitmap = state.foregroundBitmap,
                    autoClockDark = currentAutoDark(),
                    weather = state.weather,
                    targetWidthPx = dims.first,
                    targetHeightPx = dims.second,
                    includeClockOverlay = includeClockOverlay,
                )
                val savedUri = WallpaperExporter.saveToGallery(
                    context = context,
                    bitmap = full,
                    displayName = state.activeWallpaper?.title ?: "pd_depth",
                    jpegQuality = state.config.exportQuality.jpegQuality,
                )
                full.recycle()
                if (savedUri != null) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        emitMessage("Saved to Pictures/PD Depth Effect")
                    } else {
                        _shareUriEvents.tryEmit(savedUri)
                        emitMessage("Prepared wallpaper for saving")
                    }
                } else {
                    emitMessage("Could not export wallpaper image.")
                }
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun shareCurrentWallpaper(context: Context, includeClockOverlay: Boolean = true) {
        val state = uiState.value
        val bg = state.baseBitmap ?: return
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val dims = computeExportDimensions(context, state.config)
                val full = WallpaperExporter.renderCompositeWallpaper(
                    context = context,
                    config = state.config,
                    backgroundBitmap = bg,
                    foregroundBitmap = state.foregroundBitmap,
                    autoClockDark = currentAutoDark(),
                    weather = state.weather,
                    targetWidthPx = dims.first,
                    targetHeightPx = dims.second,
                    includeClockOverlay = includeClockOverlay,
                )
                val uri = WallpaperExporter.writeTempShareFile(
                    context = context,
                    bitmap = full,
                    fileName = "pd_depth_${System.currentTimeMillis()}.jpg",
                    jpegQuality = state.config.exportQuality.jpegQuality,
                )
                full.recycle()
                if (uri != null) {
                    _shareUriEvents.tryEmit(uri)
                } else {
                    emitMessage("Failed to prepare share file.")
                }
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun applyAsWallpaper(context: Context, target: WallpaperTarget, includeClockOverlay: Boolean = true) {
        val state = uiState.value
        val bg = state.baseBitmap ?: return
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val dims = computeExportDimensions(context, state.config)
                val full = WallpaperExporter.renderCompositeWallpaper(
                    context = context,
                    config = state.config,
                    backgroundBitmap = bg,
                    foregroundBitmap = state.foregroundBitmap,
                    autoClockDark = currentAutoDark(),
                    weather = state.weather,
                    targetWidthPx = dims.first,
                    targetHeightPx = dims.second,
                    includeClockOverlay = includeClockOverlay,
                )
                when (val result = WallpaperHelper.applyWallpaper(context, full, target)) {
                    is WallpaperApplyResult.Success -> emitMessage(result.message)
                    is WallpaperApplyResult.FallbackChooserNeeded -> {
                        val shareUri = WallpaperExporter.writeTempShareFile(
                            context = context,
                            bitmap = full,
                            fileName = "pd_depth_apply_${System.currentTimeMillis()}.jpg",
                            jpegQuality = state.config.exportQuality.jpegQuality,
                        )
                        if (shareUri != null) {
                            _chooserFallbackEvents.tryEmit(shareUri)
                        }
                        emitMessage(result.reason)
                    }
                    is WallpaperApplyResult.Failure -> emitMessage(result.reason)
                }
                full.recycle()
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun reprocessCurrentWallpaper() {
        val state = uiState.value
        val active = state.activeWallpaper ?: return
        lastProcessedSignature = null
        processActiveWallpaper(active, state.config, force = true)
        emitMessage("Reprocessing depth segmentation…")
    }

    fun saveManualMask(editedCutout: Bitmap) {
        val active = uiState.value.activeWallpaper ?: return
        viewModelScope.launch {
            val path = depthEngine.saveManualCutout(active.id, editedCutout)
            if (path != null) {
                _foregroundBitmap.value = editedCutout.copy(Bitmap.Config.ARGB_8888, false)
                _depthState.value = DepthProcessingState.Ready(
                    wallpaperId = active.id,
                    foregroundMaskPath = path,
                    engineUsed = "Manual Refined",
                    coveragePercent = 0,
                    autoClockDark = currentAutoDark(),
                    hasManualEdits = true,
                    fromCache = false,
                )
                refreshCacheSize()
                emitMessage("Saved refined subject mask")
            } else {
                emitMessage("Failed to save manual mask.")
            }
        }
    }

    fun resetManualMask() {
        val active = uiState.value.activeWallpaper ?: return
        viewModelScope.launch {
            depthEngine.clearManualCutout(active.id)
            reprocessCurrentWallpaper()
        }
    }

    fun searchWeatherCities(query: String) {
        viewModelScope.launch {
            _weatherLoading.value = true
            val res = weatherRepository.searchCities(query)
            _weatherLoading.value = false
            res.onSuccess { list ->
                _cityResults.value = list
                if (list.isEmpty() && query.trim().length >= 2) {
                    emitMessage("No matching cities found.")
                }
            }.onFailure { err ->
                _cityResults.value = emptyList()
                emitMessage(err.message ?: "Unable to search cities.")
            }
        }
    }

    fun selectWeatherCity(city: CitySuggestion) {
        _cityResults.value = emptyList()
        updateConfig(recordUndo = false) { cfg ->
            cfg.copy(
                showWeatherWidget = true,
                weatherCityLabel = city.name,
                weatherLat = city.latitude,
                weatherLon = city.longitude,
            )
        }
        refreshWeather(city.name, city.latitude, city.longitude)
    }

    fun refreshWeather(
        cityName: String = configFlow.value.weatherCityLabel,
        lat: Double = configFlow.value.weatherLat,
        lon: Double = configFlow.value.weatherLon,
    ) {
        if (cityName.isBlank()) {
            emitMessage("Select a city first to load real weather.")
            return
        }
        viewModelScope.launch {
            _weatherLoading.value = true
            val snap = weatherRepository.fetchCurrentWeather(cityName, lat, lon)
            _weatherLoading.value = false
            if (!snap.isError) {
                preferencesRepository.saveWeatherSnapshot(snap)
                emitMessage("Weather updated for $cityName")
            } else {
                emitMessage(snap.errorMessage ?: "Weather unavailable right now.")
            }
        }
    }

    fun setLivePreviewVisible(visible: Boolean) {
        _showLivePreview.value = visible
    }

    fun clearDepthCache() {
        viewModelScope.launch {
            val freed = depthEngine.clearCache()
            refreshCacheSize()
            lastProcessedSignature = null
            emitMessage("Cleared depth cache (${(freed / 1024L).coerceAtLeast(0L)} KB freed)")
            uiState.value.activeWallpaper?.let { wp ->
                processActiveWallpaper(wp, uiState.value.config, force = false)
            }
        }
    }

    fun resetVisualSettings() {
        viewModelScope.launch {
            preferencesRepository.resetVisualSettingsKeepLibrary()
            undoStack.clear()
            redoStack.clear()
            _historyFlags.value = Pair(false, false)
            lastProcessedSignature = null
            emitMessage("Reset editor settings (kept your library)")
        }
    }

    fun emitMessage(message: String) {
        _toastEvents.tryEmit(message)
    }

    private fun currentAutoDark(): Boolean {
        return when (val s = _depthState.value) {
            is DepthProcessingState.Ready -> s.autoClockDark
            is DepthProcessingState.Fallback -> s.autoClockDark
            else -> false
        }
    }

    private fun computeExportDimensions(context: Context, config: DepthConfig): Pair<Int, Int> {
        val metrics = DepthCompositionEngine.resolveTargetMetrics(
            context = context,
            preset = config.targetAspectRatio,
            maxExportHeightPx = config.exportQuality.maxHeightPx,
        )
        return Pair(metrics.widthPx, metrics.heightPx)
    }

    private fun processActiveWallpaper(item: WallpaperItem, cfg: DepthConfig, force: Boolean) {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            _depthState.value = DepthProcessingState.Processing(
                stageLabel = if (cfg.depthEffectEnabled) "Loading image…" else "Preparing wallpaper…",
                progress = 0.1f,
            )
            val base = depthEngine.loadWallpaperBitmap(item, cfg.maxProcessingSizePx)
            _baseBitmap.value = base

            val result = depthEngine.processWallpaper(
                item = item,
                depthEnabled = cfg.depthEffectEnabled,
                mode = cfg.segmentationMode,
                threshold = cfg.maskThreshold,
                featherPx = cfg.edgeFeatherPx,
                maxSizePx = cfg.maxProcessingSizePx,
                edgeDecontamination = cfg.edgeDecontamination,
                forceReprocess = force,
                onProgress = { stage, progress ->
                    _depthState.value = DepthProcessingState.Processing(stage, progress)
                },
            )
            _depthState.value = result
            _foregroundBitmap.value = if (result is DepthProcessingState.Ready) {
                depthEngine.loadForegroundBitmap(result.foregroundMaskPath)
            } else {
                null
            }
            refreshCacheSize()
        }
    }

    private fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = depthEngine.getCacheSizeBytes()
        }
    }

    private data class ConfigBundle(
        val config: DepthConfig,
        val wallpapers: List<WallpaperItem>,
        val projects: List<DepthProject>,
        val weather: WeatherSnapshot?,
    )

    private data class MediaBundle(
        val base: Bitmap?,
        val fg: Bitmap?,
        val depth: DepthProcessingState,
        val cacheBytes: Long,
        val showPreview: Boolean,
    )

    private data class ActionBundle(
        val exporting: Boolean,
        val weatherLoading: Boolean,
        val cityResults: List<CitySuggestion>,
        val canUndo: Boolean,
        val canRedo: Boolean,
        val overlapPercent: Int,
        val hasValidMask: Boolean,
    )
}
