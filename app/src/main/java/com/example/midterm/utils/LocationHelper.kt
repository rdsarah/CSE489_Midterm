package com.example.midterm.utils

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed class LocationFetchResult {
    data class Success(val location: Location) : LocationFetchResult()
    object PermissionDenied : LocationFetchResult()
    object ServicesDisabled : LocationFetchResult()
    data class Failure(val message: String) : LocationFetchResult()
}

class LocationHelper(private val context: Context) {

    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    private val locationManager by lazy {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    fun hasLocationPermission(): Boolean {
        val finePermission = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarsePermission = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return finePermission || coarsePermission
    }

    fun isLocationServiceEnabled(): Boolean {
        val gpsEnabled = try { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) } catch (e: Exception) { false }
        val networkEnabled = try { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) } catch (e: Exception) { false }
        return gpsEnabled || networkEnabled
    }

    @SuppressLint("MissingPermission")
    suspend fun getLocationDetailed(): LocationFetchResult {
        if (!hasLocationPermission()) {
            return LocationFetchResult.PermissionDenied
        }

        if (!isLocationServiceEnabled()) {
            return LocationFetchResult.ServicesDisabled
        }

        val location = getCurrentLocation()
        return if (location != null) {
            LocationFetchResult.Success(location)
        } else {
            LocationFetchResult.Failure("Timed out waiting for GPS fix. Ensure you are outdoors or near a window, or enter coordinates manually.")
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Location? {
        if (!hasLocationPermission() || !isLocationServiceEnabled()) {
            return null
        }

        return withTimeoutOrNull(8000) {
            try {
                // 1. Try fused location provider lastLocation
                val lastLocation = fusedLocationClient.lastLocation.awaitTask()
                if (lastLocation != null) {
                    Log.d("LocationHelper", "Obtained Fused lastLocation: ${lastLocation.latitude}, ${lastLocation.longitude}")
                    return@withTimeoutOrNull lastLocation
                }

                // 2. Try Fused getCurrentLocation
                val cancellationTokenSource = CancellationTokenSource()
                val currentLocation = fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cancellationTokenSource.token
                ).awaitTask()

                if (currentLocation != null) {
                    Log.d("LocationHelper", "Obtained Fused currentLocation: ${currentLocation.latitude}, ${currentLocation.longitude}")
                    return@withTimeoutOrNull currentLocation
                }

                // 3. Fallback to System LocationManager directly
                val systemLocation = getSystemLocationManagerLocation()
                if (systemLocation != null) {
                    Log.d("LocationHelper", "Obtained System LocationManager location: ${systemLocation.latitude}, ${systemLocation.longitude}")
                    return@withTimeoutOrNull systemLocation
                }

                // 4. Fallback to active update
                requestSingleFusedUpdate()
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getSystemLocationManagerLocation(): Location? {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        for (provider in providers) {
            try {
                if (locationManager.isProviderEnabled(provider)) {
                    val loc = locationManager.getLastKnownLocation(provider)
                    if (loc != null) return loc
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFusedUpdate(): Location? = suspendCancellableCoroutine { continuation ->
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 1000
        ).setMaxUpdates(1).build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                fusedLocationClient.removeLocationUpdates(this)
                if (continuation.isActive) {
                    continuation.resume(result.lastLocation)
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                callback,
                Looper.getMainLooper()
            ).addOnFailureListener {
                if (continuation.isActive) continuation.resume(null)
            }
        } catch (e: Exception) {
            if (continuation.isActive) continuation.resume(null)
        }
    }
}

private suspend fun <T> Task<T>.awaitTask(): T? = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) continuation.resume(result)
    }
    addOnFailureListener {
        if (continuation.isActive) continuation.resume(null)
    }
    addOnCanceledListener {
        if (continuation.isActive) continuation.resume(null)
    }
}
