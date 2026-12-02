package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.ForensicReport
import com.example.data.CaptureRecord
import com.example.data.CaptureRepository
import com.example.data.VeriLensDatabase
import com.example.sensors.TelemetryManager
import com.example.sensors.TelemetryState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VeriLensTab {
    CAPTURE,
    VERIFY,
    VAULT
}

sealed interface VerifyUiState {
    data object Idle : VerifyUiState
    data object Scanning : VerifyUiState
    data class Result(
        val bitmap: Bitmap,
        val report: ForensicReport,
        val sourceLabel: String
    ) : VerifyUiState
    data class Error(val message: String) : VerifyUiState
}

data class CaptureUiState(
    val isSealing: Boolean = false,
    val sealedRecord: CaptureRecord? = null,
    val flashEnabled: Boolean = false,
    val showGrid: Boolean = true,
    val errorMessage: String? = null
)

class VeriLensViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VeriLensDatabase.getInstance(application)
    private val repository = CaptureRepository(application, database.captureDao())
    val telemetryManager = TelemetryManager(application)

    val telemetryState: StateFlow<TelemetryState> = telemetryManager.state
    val vaultRecords: StateFlow<List<CaptureRecord>> = repository.allRecords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _selectedTab = MutableStateFlow(VeriLensTab.CAPTURE)
    val selectedTab: StateFlow<VeriLensTab> = _selectedTab.asStateFlow()

    private val _captureUiState = MutableStateFlow(CaptureUiState())
    val captureUiState: StateFlow<CaptureUiState> = _captureUiState.asStateFlow()

    private val _verifyUiState = MutableStateFlow<VerifyUiState>(VerifyUiState.Idle)
    val verifyUiState: StateFlow<VerifyUiState> = _verifyUiState.asStateFlow()

    private val _showXRayOverlay = MutableStateFlow(true)
    val showXRayOverlay: StateFlow<Boolean> = _showXRayOverlay.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _shareIntents = MutableSharedFlow<Intent>()
    val shareIntents: SharedFlow<Intent> = _shareIntents.asSharedFlow()

    fun selectTab(tab: VeriLensTab) {
        _selectedTab.value = tab
    }

    fun toggleFlash() {
        _captureUiState.update { it.copy(flashEnabled = !it.flashEnabled) }
    }

    fun toggleGrid() {
        _captureUiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun dismissSealedSheet() {
        _captureUiState.update { it.copy(sealedRecord = null) }
    }

    fun clearCaptureError() {
        _captureUiState.update { it.copy(errorMessage = null) }
    }

    fun onLiveFrameCaptured(rawBitmap: Bitmap) {
        if (_captureUiState.value.isSealing) return
        viewModelScope.launch {
            _captureUiState.update { it.copy(isSealing = true, errorMessage = null) }
            try {
                val snapshotTelemetry = telemetryState.value
                val record = repository.sealAndPersistCapture(rawBitmap, snapshotTelemetry)
                _captureUiState.update {
                    it.copy(isSealing = false, sealedRecord = record)
                }
            } catch (e: Exception) {
                _captureUiState.update {
                    it.copy(
                        isSealing = false,
                        errorMessage = e.message ?: "Failed to seal capture"
                    )
                }
            }
        }
    }

    fun onCaptureFailed(message: String) {
        _captureUiState.update { it.copy(isSealing = false, errorMessage = message) }
    }

    fun saveWhatsAppSafe(record: CaptureRecord) {
        viewModelScope.launch {
            try {
                val fileName = repository.saveWhatsAppSafeToGallery(record)
                _snackbarEvents.emit("Saved to Pictures/VeriLens/$fileName")
            } catch (e: Exception) {
                _snackbarEvents.emit(e.message ?: "Unable to export WhatsApp-safe JPEG")
            }
        }
    }

    fun shareProofCertificate(record: CaptureRecord) {
        viewModelScope.launch {
            try {
                val intent = repository.buildShareProofCertificateIntent(record)
                _shareIntents.emit(intent)
            } catch (e: Exception) {
                _snackbarEvents.emit(e.message ?: "Unable to prepare proof certificate")
            }
        }
    }

    fun verifyPickedUri(uri: Uri) {
        viewModelScope.launch {
            _verifyUiState.value = VerifyUiState.Scanning
            try {
                val (bitmap, report) = repository.analyzeExternalUri(uri)
                _showXRayOverlay.value = true
                _verifyUiState.value = VerifyUiState.Result(
                    bitmap = bitmap,
                    report = report,
                    sourceLabel = uri.lastPathSegment ?: "Selected Media"
                )
            } catch (e: Exception) {
                _verifyUiState.value = VerifyUiState.Error(
                    e.message ?: "Failed to decode or inspect image"
                )
            }
        }
    }

    fun inspectVaultRecord(record: CaptureRecord) {
        _selectedTab.value = VeriLensTab.VERIFY
        viewModelScope.launch {
            _verifyUiState.value = VerifyUiState.Scanning
            try {
                val (bitmap, report) = repository.analyzeVaultRecord(record)
                _showXRayOverlay.value = true
                _verifyUiState.value = VerifyUiState.Result(
                    bitmap = bitmap,
                    report = report,
                    sourceLabel = "${record.verificationId}.jpg (Vault)"
                )
            } catch (e: Exception) {
                _verifyUiState.value = VerifyUiState.Error(
                    e.message ?: "Failed to load vaulted image"
                )
            }
        }
    }

    fun setXRayOverlayVisible(visible: Boolean) {
        _showXRayOverlay.value = visible
    }

    fun resetVerify() {
        _verifyUiState.value = VerifyUiState.Idle
    }

    fun deleteVaultRecord(record: CaptureRecord) {
        viewModelScope.launch {
            repository.deleteRecord(record)
            _snackbarEvents.emit("Removed ${record.verificationId} from Evidence Vault")
        }
    }

    override fun onCleared() {
        super.onCleared()
        telemetryManager.stop()
    }
}
