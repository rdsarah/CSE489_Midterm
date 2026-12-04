package com.example.midterm.data.repository

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.midterm.data.local.AppDatabase
import com.example.midterm.data.local.LandmarkEntity
import com.example.midterm.data.local.PendingJobEntity
import com.example.midterm.data.local.PendingVisitEntity
import com.example.midterm.data.local.VisitEntity
import com.example.midterm.data.remote.AppConfig
import com.example.midterm.data.remote.RetrofitClient
import com.example.midterm.data.remote.VisitRequestBody
import com.example.midterm.utils.NetworkMonitor
import com.example.midterm.worker.PollPendingJobWorker
import com.example.midterm.worker.SyncPendingVisitsWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class LandmarkRepository(private val context: Context) {

    private val database = AppDatabase.getDatabase(context)
    private val landmarkDao = database.landmarkDao()
    private val visitDao = database.visitDao()
    private val pendingVisitDao = database.pendingVisitDao()
    private val pendingJobDao = database.pendingJobDao()
    private val networkMonitor = NetworkMonitor(context)

    val activeLandmarks: Flow<List<LandmarkEntity>> = landmarkDao.getActiveLandmarks()
    val allLandmarksIncludingDeleted: Flow<List<LandmarkEntity>> = landmarkDao.getAllLandmarksIncludingDeleted()
    val allVisits: Flow<List<VisitEntity>> = visitDao.getAllVisits()

    suspend fun refreshLandmarks(): Result<Unit> {
        if (!networkMonitor.isCurrentlyConnected()) {
            return Result.failure(Exception("No internet connection. Displaying cached data."))
        }
        return try {
            val response = RetrofitClient.apiService.getLandmarks()
            Log.d("PipelineCheck", "API response HTTP code: ${response.code()}")
            if (response.isSuccessful && response.body() != null) {
                val dtoList = response.body()!!
                Log.d("PipelineCheck", "1. API returned ${dtoList.size} raw landmark DTOs")

                val entities = dtoList.mapIndexed { index, dto ->
                    val parsedId = dto.getIdLong() ?: (index + 1000L)
                    LandmarkEntity(
                        id = parsedId,
                        title = dto.title ?: "Untitled Landmark #$parsedId",
                        lat = dto.getLatDouble(),
                        lon = dto.getLonDouble(),
                        image = dto.getImageFullUrl(),
                        score = dto.getScoreDouble(),
                        visitCount = dto.getVisitCountInt(),
                        avgDistance = dto.getAvgDistanceDouble(),
                        isDeleted = dto.getIsDeletedBoolean()
                    )
                }
                Log.d("PipelineCheck", "2. Parsed ${entities.size} Landmark entities for Room DB")

                // Database recovery: Clear any stale corrupted 0L primary key row
                try {
                    landmarkDao.softDelete(0L)
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                landmarkDao.insertAll(entities)
                Log.d("PipelineCheck", "3. Successfully inserted ${entities.size} entities into Room DB")

                Result.success(Unit)
            } else if (response.code() == 403) {
                Log.e("PipelineCheck", "HTTP 403 Forbidden received from API")
                Result.failure(Exception("Invalid or expired API key (403)."))
            } else {
                Result.failure(Exception("Server returned status: ${response.code()}"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun visitLandmark(
        landmarkId: Long,
        userLat: Double,
        userLon: Double
    ): Result<String> {
        val landmark = landmarkDao.getLandmarkById(landmarkId)
        val landmarkTitle = landmark?.title ?: "Landmark #$landmarkId"

        Log.d("VisitLandmark", "Submitting visit for Landmark #$landmarkId, userLat=$userLat, userLon=$userLon")

        if (!networkMonitor.isCurrentlyConnected()) {
            pendingVisitDao.insert(
                PendingVisitEntity(
                    landmarkId = landmarkId,
                    userLat = userLat,
                    userLon = userLon
                )
            )
            visitDao.insert(
                VisitEntity(
                    landmarkId = landmarkId,
                    landmarkTitle = landmarkTitle,
                    userLat = userLat,
                    userLon = userLon,
                    status = "Queued Offline"
                )
            )
            scheduleSyncWorker()
            return Result.success("Offline: Visit queued locally. Will synchronize automatically when connected.")
        }

        return try {
            val response = RetrofitClient.apiService.visitLandmark(
                body = VisitRequestBody(
                    landmarkId = landmarkId,
                    userLat = userLat,
                    userLon = userLon
                )
            )

            if (response.isSuccessful && response.body() != null) {
                val visitResponse = response.body()!!
                val jobId = visitResponse.getJobIdLong()

                Log.d("VisitLandmark", "API Response: status=${visitResponse.status}, jobId=$jobId")

                if (jobId != null) {
                    visitDao.insert(
                        VisitEntity(
                            jobId = jobId,
                            landmarkId = landmarkId,
                            landmarkTitle = landmarkTitle,
                            userLat = userLat,
                            userLon = userLon,
                            status = "Pending"
                        )
                    )

                    pendingJobDao.insert(
                        PendingJobEntity(
                            jobId = jobId,
                            landmarkId = landmarkId,
                            userLat = userLat,
                            userLon = userLon,
                            status = "pending"
                        )
                    )

                    // Schedule WorkManager polling
                    PollPendingJobWorker.scheduleJobPolling(context)

                    // Attempt immediate active polling loop for instant UI update
                    pollJobStatusUntilDone(jobId, landmarkId)

                    Result.success("Visit submitted! Job #$jobId is processing...")
                } else {
                    Result.failure(Exception(visitResponse.error ?: visitResponse.message ?: "Failed to retrieve job ID"))
                }
            } else {
                Result.failure(Exception("Server returned status ${response.code()}"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            pendingVisitDao.insert(
                PendingVisitEntity(
                    landmarkId = landmarkId,
                    userLat = userLat,
                    userLon = userLon
                )
            )
            visitDao.insert(
                VisitEntity(
                    landmarkId = landmarkId,
                    landmarkTitle = landmarkTitle,
                    userLat = userLat,
                    userLon = userLon,
                    status = "Queued Offline"
                )
            )
            scheduleSyncWorker()
            Result.success("Network error: Visit queued offline for background retry.")
        }
    }

    private suspend fun pollJobStatusUntilDone(jobId: Long, landmarkId: Long) {
        repeat(8) { attempt ->
            delay(3000)
            try {
                val response = RetrofitClient.apiService.getJobStatus(jobId = jobId)
                if (response.isSuccessful && response.body() != null) {
                    val statusDto = response.body()!!
                    val status = statusDto.getNormalizedStatus()
                    val distance = statusDto.getDistanceDouble()

                    Log.d("JobStatusDebug", "Poll attempt #${attempt + 1} for Job #$jobId -> status=$status, rawResponse=$statusDto, parsedDistance=$distance")

                    if (status == "done" || status == "completed") {
                        val visit = visitDao.getVisitByJobId(jobId)
                        if (visit != null) {
                            visitDao.update(visit.copy(status = "Done", distance = distance))
                        }

                        val landmark = landmarkDao.getLandmarkById(landmarkId)
                        if (landmark != null) {
                            val newVisitCount = landmark.visitCount + 1
                            val newAvgDistance = if (distance != null && distance > 0.0) {
                                if (landmark.avgDistance > 0) (landmark.avgDistance + distance) / 2.0 else distance
                            } else landmark.avgDistance
                            landmarkDao.update(landmark.copy(visitCount = newVisitCount, avgDistance = newAvgDistance))
                        }

                        val pendingJob = pendingJobDao.getPendingJobById(jobId)
                        if (pendingJob != null) {
                            pendingJobDao.delete(pendingJob)
                        }

                        refreshLandmarks()
                        return
                    } else if (status == "failed" || status == "error") {
                        val visit = visitDao.getVisitByJobId(jobId)
                        if (visit != null) {
                            visitDao.update(visit.copy(status = "Failed"))
                        }
                        val pendingJob = pendingJobDao.getPendingJobById(jobId)
                        if (pendingJob != null) {
                            pendingJobDao.delete(pendingJob)
                        }
                        return
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun createLandmark(
        title: String,
        lat: Double,
        lon: Double,
        imageFile: File? = null
    ): Result<String> {
        if (!networkMonitor.isCurrentlyConnected()) {
            return Result.failure(Exception("Internet connection required to create a new landmark."))
        }

        return try {
            val titlePart = MultipartBody.Part.createFormData("title", title)
            val latPart = MultipartBody.Part.createFormData("lat", lat.toString())
            val lonPart = MultipartBody.Part.createFormData("lon", lon.toString())

            val imagePart = if (imageFile != null && imageFile.exists()) {
                val fileRequestBody = imageFile.asRequestBody("image/jpeg".toMediaTypeOrNull())
                MultipartBody.Part.createFormData("image", imageFile.name, fileRequestBody)
            } else {
                null
            }

            val response = RetrofitClient.apiService.createLandmarkMultipart(
                title = titlePart,
                lat = latPart,
                lon = lonPart,
                image = imagePart
            )

            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                Log.d("CreateLandmark", "Creation HTTP ${response.code()} -> Response Body: $body")
                refreshLandmarks()
                Result.success("Landmark created successfully (ID: ${body.id ?: body.landmarkId ?: "created"})!")
            } else {
                val errBody = response.errorBody()?.string() ?: response.message()
                Log.e("CreateLandmark", "Creation failed HTTP ${response.code()} -> $errBody")
                Result.failure(Exception("Creation failed: HTTP ${response.code()} $errBody"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun deleteLandmark(landmarkId: Long): Result<String> {
        landmarkDao.softDelete(landmarkId)
        if (!networkMonitor.isCurrentlyConnected()) {
            return Result.success("Soft deleted locally (offline).")
        }

        return try {
            val response = RetrofitClient.apiService.deleteLandmark(id = landmarkId)
            if (response.isSuccessful) {
                refreshLandmarks()
                Result.success("Landmark soft deleted.")
            } else {
                Result.failure(Exception("Failed to delete on server (${response.code()}). Local state updated."))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.success("Soft deleted locally.")
        }
    }

    suspend fun restoreLandmark(landmarkId: Long): Result<String> {
        landmarkDao.restore(landmarkId)
        if (!networkMonitor.isCurrentlyConnected()) {
            return Result.success("Restored locally (offline).")
        }

        return try {
            val response = RetrofitClient.apiService.restoreLandmark(id = landmarkId)
            if (response.isSuccessful) {
                refreshLandmarks()
                Result.success("Landmark restored successfully.")
            } else {
                Result.failure(Exception("Failed to restore on server (${response.code()}). Local state updated."))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.success("Restored locally.")
        }
    }

    private fun scheduleSyncWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncRequest = OneTimeWorkRequestBuilder<SyncPendingVisitsWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueue(syncRequest)
    }
}
