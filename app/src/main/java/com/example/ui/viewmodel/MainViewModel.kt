package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PDLockScreenApplication
import com.example.data.model.DepthProcessingState
import com.example.data.model.IntegrationStatusSnapshot
import com.example.data.model.LockScreenConfig
import com.example.data.model.SegmentationMode
import com.example.data.model.SystemStatusSnapshot
import com.example.data.model.UnlockMethod
import com.example.data.model.WallpaperItem
import com.example.system.LockScreenCompanionService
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

data class PendingCropRequest(
    val sourceUri: Uri?,
    val bitmap: Bitmap,
    val initialLabel: String,
    val replaceWallpaperId: String? = null,
)

data class MainUiState(
    val config: LockScreenConfig = LockScreenConfig(),
    val wallpapers: List<WallpaperItem> = emptyList(),
    val activeWallpaper: WallpaperItem? = null,
    val baseBitmap: Bitmap? = null,
    val foregroundBitmap: Bitmap? = null,
    val depthState: DepthProcessingState = DepthProcessingState.Idle,
    val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
    val integrationStatus: IntegrationStatusSnapshot = IntegrationStatusSnapshot(),
    val cacheSizeBytes: Long = 0L,
    val showLivePreview: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PDLockScreenApplication).container
    val preferencesRepository = container.preferencesRepository
    val wallpaperRepository = container.wallpaperRepository
    val depthEngine = container.depthSegmentationEngine
    val credentialVault = container.authCredentialVault
    val systemStatusMonitor = container.systemStatusMonitor

    private val _baseBitmap = MutableStateFlow<Bitmap?>(null)
    private val _foregroundBitmap = MutableStateFlow<Bitmap?>(null)
    private val _depthState = MutableStateFlow<DepthProcessingState>(DepthProcessingState.Idle)
    private val _cacheSizeBytes = MutableStateFlow(0L)
    private val _showLivePreview = MutableStateFlow(false)
    private val _integrationStatus = MutableStateFlow(
        LockScreenCompanionService.inspectIntegrationStatus(application, userEnabled = false)
    )
    private val _pendingCrop = MutableStateFlow<PendingCropRequest?>(null)
    val pendingCrop: StateFlow<PendingCropRequest?> = _pendingCrop.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var processingJob: Job? = null
    private var lastProcessedSignature: String? = null

    val configFlow: StateFlow<LockScreenConfig> = preferencesRepository.configFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LockScreenConfig())

    val wallpapersFlow: StateFlow<List<WallpaperItem>> = wallpaperRepository.allWallpapersFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            wallpaperRepository.curatedWallpapers,
        )

    val uiState: StateFlow<MainUiState> = combine(
        combine(configFlow, wallpapersFlow, systemStatusMonitor.status) { cfg, wps, sys ->
            Triple(cfg, wps, sys)
        },
        combine(
            _baseBitmap,
            _foregroundBitmap,
            _depthState,
            _cacheSizeBytes,
            _showLivePreview,
        ) { bg, fg, ds, cache, preview ->
            arrayOf<Any?>(bg, fg, ds, cache, preview)
        },
        combine(_integrationStatus, LockScreenCompanionService.isRunning) { snap, running ->
            snap.copy(isServiceActuallyRunning = running)
        }
    ) { (cfg, wps, sys), extras, integration ->
        val activeWp = wps.find { it.id == cfg.selectedWallpaperId } ?: wps.firstOrNull()
        MainUiState(
            config = cfg,
            wallpapers = wps,
            activeWallpaper = activeWp,
            baseBitmap = extras[0] as Bitmap?,
            foregroundBitmap = extras[1] as Bitmap?,
            depthState = extras[2] as DepthProcessingState,
            systemStatus = sys,
            integrationStatus = integration.copy(userEnabled = cfg.activeCompanionEnabled),
            cacheSizeBytes = extras[3] as Long,
            showLivePreview = extras[4] as Boolean,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        MainUiState(
            wallpapers = wallpaperRepository.curatedWallpapers,
            activeWallpaper = wallpaperRepository.curatedWallpapers.firstOrNull(),
        ),
    )

    init {
        refreshCacheSize()
        viewModelScope.launch {
            combine(configFlow, wallpapersFlow) { cfg, wps ->
                val active = wps.find { it.id == cfg.selectedWallpaperId } ?: wps.firstOrNull()
                Pair(cfg, active)
            }.collect { (cfg, active) ->
                refreshIntegrationStatus(getApplication(), cfg.activeCompanionEnabled)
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

    fun updateConfig(transform: (LockScreenConfig) -> LockScreenConfig) {
        viewModelScope.launch {
            preferencesRepository.updateConfig(transform)
        }
    }

    fun refreshIntegrationStatus(context: Context, userEnabled: Boolean = configFlow.value.activeCompanionEnabled) {
        _integrationStatus.value = LockScreenCompanionService.inspectIntegrationStatus(context, userEnabled)
    }

    fun selectWallpaper(item: WallpaperItem) {
        viewModelScope.launch {
            val recommended = runCatching { SegmentationMode.valueOf(item.recommendedMode) }
                .getOrDefault(SegmentationMode.AUTO)
            preferencesRepository.updateConfig { cfg ->
                cfg.copy(
                    selectedWallpaperId = item.id,
                    segmentationMode = recommended,
                    clockOffsetY = item.defaultClockYOffset,
                    subjectScale = item.defaultSubjectScale,
                    subjectOffsetX = 0f,
                    subjectOffsetY = 0f,
                    clockSizeSp = item.defaultClockSizeSp,
                )
            }
            _toastEvents.tryEmit("Applied ${item.title}")
        }
    }

    fun startGalleryCropImport(uri: Uri) {
        viewModelScope.launch {
            wallpaperRepository.takePersistableReadPermission(uri)
            val preview = wallpaperRepository.loadPreviewBitmapFromUri(uri, maxDimPx = 1440)
            if (preview == null) {
                _toastEvents.tryEmit("Could not open selected image. Try another photo format.")
                return@launch
            }
            _pendingCrop.value = PendingCropRequest(
                sourceUri = uri,
                bitmap = preview,
                initialLabel = "My Photo",
                replaceWallpaperId = null,
            )
        }
    }

    fun startReCropActiveWallpaper() {
        val active = uiState.value.activeWallpaper ?: return
        viewModelScope.launch {
            val bm = depthEngine.loadWallpaperBitmap(active, maxSizePx = 1440)
            if (bm == null) {
                _toastEvents.tryEmit("Unable to load wallpaper for cropping.")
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
                // Force fresh segmentation on newly cropped image
                depthEngine.clearCacheForWallpaper(saved.id)
                lastProcessedSignature = null
                preferencesRepository.updateConfig { cfg ->
                    cfg.copy(
                        selectedWallpaperId = saved.id,
                        segmentationMode = SegmentationMode.AUTO,
                        depthEffectEnabled = true,
                        subjectOffsetX = 0f,
                        subjectOffsetY = 0f,
                        subjectScale = 1.0f,
                    )
                }
                _toastEvents.tryEmit("Photo saved — extracting depth subject")
            } else {
                _toastEvents.tryEmit("Could not save cropped wallpaper.")
            }
        }
    }

    fun deleteUserWallpaper(item: WallpaperItem) {
        if (item.isBundled) return
        viewModelScope.launch {
            wallpaperRepository.deleteUserWallpaper(item.id)
            depthEngine.clearCacheForWallpaper(item.id)
            if (configFlow.value.selectedWallpaperId == item.id) {
                val fallback = wallpaperRepository.curatedWallpapers.first()
                selectWallpaper(fallback)
            }
            refreshCacheSize()
            _toastEvents.tryEmit("Removed custom wallpaper")
        }
    }

    fun reprocessCurrentWallpaper() {
        val state = uiState.value
        val active = state.activeWallpaper ?: return
        lastProcessedSignature = null
        processActiveWallpaper(active, state.config, force = true)
        _toastEvents.tryEmit("Reprocessing depth layer…")
    }

    fun saveManualMask(editedCutout: Bitmap) {
        val active = uiState.value.activeWallpaper ?: return
        viewModelScope.launch {
            val path = depthEngine.saveManualCutout(active.id, editedCutout)
            if (path != null) {
                _foregroundBitmap.value = editedCutout.copy(Bitmap.Config.ARGB_8888, false)
                val curState = _depthState.value
                val autoDark = (curState as? DepthProcessingState.Ready)?.autoClockDark
                    ?: (curState as? DepthProcessingState.Fallback)?.autoClockDark
                    ?: false
                _depthState.value = DepthProcessingState.Ready(
                    wallpaperId = active.id,
                    foregroundMaskPath = path,
                    engineUsed = "Manual Refined",
                    coveragePercent = 0,
                    autoClockDark = autoDark,
                    hasManualEdits = true,
                    fromCache = false,
                )
                refreshCacheSize()
                _toastEvents.tryEmit("Manual mask saved")
            } else {
                _toastEvents.tryEmit("Failed to save manual mask.")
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

    fun setLivePreviewVisible(visible: Boolean) {
        _showLivePreview.value = visible
    }

    fun toggleCompanionService(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateConfig { it.copy(activeCompanionEnabled = enabled) }
            try {
                if (enabled) {
                    LockScreenCompanionService.start(context)
                    _toastEvents.tryEmit("Active lock screen integration started")
                } else {
                    LockScreenCompanionService.stop(context)
                    _toastEvents.tryEmit("Active lock screen integration stopped")
                }
            } catch (_: Exception) {
                _toastEvents.tryEmit("Unable to start companion service on this Android build.")
            }
            refreshIntegrationStatus(context, enabled)
        }
    }

    fun saveCredential(method: UnlockMethod, chars: CharArray): Boolean {
        val ok = credentialVault.saveCredential(method, chars)
        if (ok) {
            updateConfig { it.copy(unlockMethod = method) }
            _toastEvents.tryEmit("${method.label} saved securely on device")
        } else {
            _toastEvents.tryEmit("Could not save credential.")
        }
        return ok
    }

    fun clearAllAuthCredentials() {
        credentialVault.clearAll()
        updateConfig { it.copy(unlockMethod = UnlockMethod.SWIPE_ONLY) }
        _toastEvents.tryEmit("Cleared local app-level lock credentials")
    }

    fun clearDepthCache() {
        viewModelScope.launch {
            val freed = depthEngine.clearCache()
            refreshCacheSize()
            lastProcessedSignature = null
            val kb = (freed / 1024L).coerceAtLeast(0L)
            _toastEvents.tryEmit("Cleared depth cache ($kb KB freed)")
            uiState.value.activeWallpaper?.let { wp ->
                processActiveWallpaper(wp, uiState.value.config, force = false)
            }
        }
    }

    fun resetCustomizations() {
        viewModelScope.launch {
            preferencesRepository.resetCustomizationsKeepWallpaperAndAuth()
            lastProcessedSignature = null
            _toastEvents.tryEmit("Reset visual settings to defaults")
        }
    }

    fun emitMessage(message: String) {
        _toastEvents.tryEmit(message)
    }

    private fun processActiveWallpaper(
        item: WallpaperItem,
        cfg: LockScreenConfig,
        force: Boolean,
    ) {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            _depthState.value = DepthProcessingState.Processing(
                if (cfg.depthEffectEnabled) "Extracting subject…" else "Loading wallpaper…"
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
}
