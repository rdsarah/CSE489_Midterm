package com.example.midterm.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.midterm.data.local.LandmarkEntity
import com.example.midterm.data.local.VisitEntity
import com.example.midterm.data.repository.LandmarkRepository
import com.example.midterm.utils.LocationFetchResult
import com.example.midterm.utils.LocationHelper
import com.example.midterm.utils.NetworkMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val repository = LandmarkRepository(application)
    val networkMonitor = NetworkMonitor(application)

    private val _userMessage = MutableSharedFlow<String>()
    val userMessage: SharedFlow<String> = _userMessage.asSharedFlow()

    val isOnline: Flow<Boolean> = networkMonitor.isOnlineFlow

    init {
        refreshAllData()
    }

    fun refreshAllData() {
        viewModelScope.launch {
            val result = repository.refreshLandmarks()
            result.onFailure {
                _userMessage.emit(it.message ?: "Failed to load landmarks")
            }
        }
    }

    fun sendMessage(message: String) {
        viewModelScope.launch {
            _userMessage.emit(message)
        }
    }
}

class LandmarksViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LandmarkRepository(application)

    private val _minScoreFilter = MutableStateFlow(0.0)
    val minScoreFilter: StateFlow<Double> = _minScoreFilter.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _userMessage = MutableSharedFlow<String>()
    val userMessage: SharedFlow<String> = _userMessage.asSharedFlow()

    val filteredLandmarks = combine(
        repository.activeLandmarks,
        _minScoreFilter
    ) { landmarks, minScore ->
        landmarks
            .filter { it.score >= minScore }
            .sortedByDescending { it.score }
    }

    fun setMinScoreFilter(score: Double) {
        _minScoreFilter.value = score
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val result = repository.refreshLandmarks()
            _isRefreshing.value = false
            result.onFailure {
                _userMessage.emit(it.message ?: "Failed to refresh data")
            }
        }
    }
}

class MapViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LandmarkRepository(application)
    private val locationHelper = LocationHelper(application)

    val landmarks: Flow<List<LandmarkEntity>> = repository.activeLandmarks

    private val _selectedLandmark = MutableStateFlow<LandmarkEntity?>(null)
    val selectedLandmark: StateFlow<LandmarkEntity?> = _selectedLandmark.asStateFlow()

    private val _userLat = MutableStateFlow<Double?>(null)
    val userLat: StateFlow<Double?> = _userLat.asStateFlow()

    private val _userLon = MutableStateFlow<Double?>(null)
    val userLon: StateFlow<Double?> = _userLon.asStateFlow()

    private val _isVisiting = MutableStateFlow(false)
    val isVisiting: StateFlow<Boolean> = _isVisiting.asStateFlow()

    private val _userMessage = MutableSharedFlow<String>()
    val userMessage: SharedFlow<String> = _userMessage.asSharedFlow()

    fun selectLandmark(landmark: LandmarkEntity?) {
        _selectedLandmark.value = landmark
    }

    fun fetchUserLocation() {
        viewModelScope.launch {
            val locResult = locationHelper.getLocationDetailed()
            when (locResult) {
                is LocationFetchResult.Success -> {
                    _userLat.value = locResult.location.latitude
                    _userLon.value = locResult.location.longitude
                }
                is LocationFetchResult.PermissionDenied -> {
                    _userMessage.emit("Location permission denied.")
                }
                is LocationFetchResult.ServicesDisabled -> {
                    _userMessage.emit("Location services (GPS) are turned off in device settings.")
                }
                is LocationFetchResult.Failure -> {
                    _userMessage.emit(locResult.message)
                }
            }
        }
    }

    fun visitSelectedLandmark(landmark: LandmarkEntity) {
        viewModelScope.launch {
            _isVisiting.value = true
            var lat = _userLat.value
            var lon = _userLon.value

            if (lat == null || lon == null) {
                val loc = locationHelper.getCurrentLocation()
                if (loc != null) {
                    lat = loc.latitude
                    lon = loc.longitude
                    _userLat.value = lat
                    _userLon.value = lon
                }
            }

            if (lat == null || lon == null) {
                _isVisiting.value = false
                _userMessage.emit("GPS location unavailable. Please enable Location Services on your device.")
                return@launch
            }

            val result = repository.visitLandmark(
                landmarkId = landmark.id,
                userLat = lat,
                userLon = lon
            )

            _isVisiting.value = false
            result.onSuccess { msg ->
                _userMessage.emit(msg)
            }.onFailure { err ->
                _userMessage.emit(err.message ?: "Visit failed")
            }
        }
    }
}

class ActivityViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LandmarkRepository(application)

    val visits: Flow<List<VisitEntity>> = repository.allVisits
}

class AddViewViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LandmarkRepository(application)
    private val locationHelper = LocationHelper(application)

    val allLandmarks: Flow<List<LandmarkEntity>> = repository.allLandmarksIncludingDeleted

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _latStr = MutableStateFlow("")
    val latStr: StateFlow<String> = _latStr.asStateFlow()

    private val _lonStr = MutableStateFlow("")
    val lonStr: StateFlow<String> = _lonStr.asStateFlow()

    private val _selectedImageUri = MutableStateFlow<Uri?>(null)
    val selectedImageUri: StateFlow<Uri?> = _selectedImageUri.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _locationStatus = MutableStateFlow<LocationFetchResult?>(null)
    val locationStatus: StateFlow<LocationFetchResult?> = _locationStatus.asStateFlow()

    private val _userMessage = MutableSharedFlow<String>()
    val userMessage: SharedFlow<String> = _userMessage.asSharedFlow()

    fun updateTitle(value: String) { _title.value = value }
    fun updateLat(value: String) { _latStr.value = value }
    fun updateLon(value: String) { _lonStr.value = value }
    fun setImageUri(uri: Uri?) { _selectedImageUri.value = uri }

    fun getCurrentGpsLocation() {
        viewModelScope.launch {
            val result = locationHelper.getLocationDetailed()
            _locationStatus.value = result
            when (result) {
                is LocationFetchResult.Success -> {
                    val loc = result.location
                    _latStr.value = String.format(java.util.Locale.US, "%.6f", loc.latitude)
                    _lonStr.value = String.format(java.util.Locale.US, "%.6f", loc.longitude)
                    _userMessage.emit("GPS retrieved: (${String.format(java.util.Locale.US, "%.4f", loc.latitude)}, ${String.format(java.util.Locale.US, "%.4f", loc.longitude)})")
                }
                is LocationFetchResult.PermissionDenied -> {
                    _userMessage.emit("Location permission denied. Please allow location access.")
                }
                is LocationFetchResult.ServicesDisabled -> {
                    _userMessage.emit("Location services (GPS) are disabled on your phone.")
                }
                is LocationFetchResult.Failure -> {
                    _userMessage.emit(result.message)
                }
            }
        }
    }

    fun submitNewLandmark(context: Context) {
        val titleText = _title.value.trim()
        val latVal = _latStr.value.toDoubleOrNull()
        val lonVal = _lonStr.value.toDoubleOrNull()
        val uri = _selectedImageUri.value

        if (titleText.isEmpty()) {
            viewModelScope.launch { _userMessage.emit("Please enter a title.") }
            return
        }
        if (latVal == null || latVal < -90.0 || latVal > 90.0) {
            viewModelScope.launch { _userMessage.emit("Please enter a valid Latitude (-90 to 90).") }
            return
        }
        if (lonVal == null || lonVal < -180.0 || lonVal > 180.0) {
            viewModelScope.launch { _userMessage.emit("Please enter a valid Longitude (-180 to 180).") }
            return
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            val file = if (uri != null) getFileFromUri(context, uri) else null
            val result = repository.createLandmark(
                title = titleText,
                lat = latVal,
                lon = lonVal,
                imageFile = file
            )
            _isSubmitting.value = false
            result.onSuccess { msg ->
                _userMessage.emit(msg)
                _title.value = ""
                _latStr.value = ""
                _lonStr.value = ""
                _selectedImageUri.value = null
            }.onFailure { err ->
                _userMessage.emit(err.message ?: "Failed to upload landmark.")
            }
        }
    }

    fun softDeleteLandmark(landmarkId: Long) {
        viewModelScope.launch {
            val result = repository.deleteLandmark(landmarkId)
            result.onSuccess { _userMessage.emit(it) }
                  .onFailure { _userMessage.emit(it.message ?: "Delete failed") }
        }
    }

    fun restoreLandmark(landmarkId: Long) {
        viewModelScope.launch {
            val result = repository.restoreLandmark(landmarkId)
            result.onSuccess { _userMessage.emit(it) }
                  .onFailure { _userMessage.emit(it.message ?: "Restore failed") }
        }
    }

    private fun getFileFromUri(context: Context, uri: Uri): File? {
        return try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            val file = File(context.cacheDir, "upload_image_${System.currentTimeMillis()}.jpg")
            val outputStream = FileOutputStream(file)
            inputStream?.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
