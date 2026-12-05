package com.cleankets.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleankets.app.core.CleanResult
import com.cleankets.app.core.CleanupController
import com.cleankets.app.data.AppCacheInfo
import com.cleankets.app.data.CacheScanner
import com.cleankets.app.data.InstalledAppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A finished batch is always followed by one fresh scan. Even an all-failed
 * batch changes what is on disk, so the visible list must be re-read instead of
 * leaving a cleaned app on screen.
 */
internal object CleanupRefresh {
    fun shouldRescan(results: List<CleanResult>): Boolean = results.isNotEmpty()
}

/** UI state only. Privileged work stays behind [CleanupController] and [CacheScanner]. */
class CleanketsViewModel(
    private val repository: InstalledAppRepository,
    private val scanner: CacheScanner,
) : ViewModel() {
    private val _cacheInfos = MutableStateFlow<List<AppCacheInfo>>(emptyList())
    val cacheInfos: StateFlow<List<AppCacheInfo>> = _cacheInfos.asStateFlow()

    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()

    private val _hasScanned = MutableStateFlow(false)
    val hasScanned: StateFlow<Boolean> = _hasScanned.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _usageAccess = MutableStateFlow(false)
    val usageAccess: StateFlow<Boolean> = _usageAccess.asStateFlow()

    private val _accessibility = MutableStateFlow(false)
    val accessibility: StateFlow<Boolean> = _accessibility.asStateFlow()

    private val _progress = MutableStateFlow<List<CleanResult>>(emptyList())
    val progress: StateFlow<List<CleanResult>> = _progress.asStateFlow()

    private val _finished = MutableStateFlow<List<CleanResult>?>(null)
    val finished: StateFlow<List<CleanResult>?> = _finished.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun refreshPermissions(context: Context) {
        _usageAccess.value = scanner.hasUsageAccess()
        _accessibility.value = CleanupController.isServiceEnabled(context)
    }

    /**
     * Scans are explicit. Reading storage stats is a privileged, readable-only
     * operation, so it must never happen implicitly on app start.
     */
    fun scan() {
        if (_isScanning.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isScanning.value = true
            _error.value = null
            val apps = repository.listUserApps()
            val infos = scanner.scan(apps)
            _cacheInfos.value = infos.sortedByDescending { it.cacheBytes.coerceAtLeast(0) }
            _selected.value = emptySet()
            _hasScanned.value = true
            _usageAccess.value = scanner.hasUsageAccess()
            _isScanning.value = false
        }
    }

    fun toggle(packageName: String) {
        _selected.value = if (packageName in _selected.value) {
            _selected.value - packageName
        } else {
            _selected.value + packageName
        }
    }

    fun selectAll() {
        _selected.value = _cacheInfos.value.map { it.app.packageName }.toSet()
    }

    fun clearSelection() {
        _selected.value = emptySet()
    }

    fun start(): Boolean {
        val targets = _cacheInfos.value
            .filter { it.app.packageName in _selected.value }
            .map { it.app }
        if (targets.isEmpty()) return false

        _error.value = null
        _progress.value = emptyList()
        _finished.value = null

        val started = CleanupController.start(
            targets = targets,
            onProgress = { result -> _progress.value += result },
            onFinished = { results ->
                _finished.value = results
                if (CleanupRefresh.shouldRescan(results)) scan()
            },
        )
        // A token, not UI text: string resolution belongs in Compose.
        if (!started) _error.value = "service_unavailable"
        return started
    }

    fun stop() {
        CleanupController.stop()
        // If the service is already gone, there will be no finish callback.
        recoverIfBatchInterrupted()
    }

    fun recoverIfBatchInterrupted() {
        val interrupted = BatchUiRecovery.interruptedResults(
            progress = _progress.value,
            finished = _finished.value,
            serviceConnected = CleanupController.isServiceConnected(),
        ) ?: return
        _finished.value = interrupted
        _error.value = "batch_interrupted"
        if (CleanupRefresh.shouldRescan(interrupted)) scan()
    }

    fun reset() {
        _finished.value = null
        _progress.value = emptyList()
        _error.value = null
    }
}
