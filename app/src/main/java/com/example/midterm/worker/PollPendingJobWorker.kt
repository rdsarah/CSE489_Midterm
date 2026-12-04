package com.example.midterm.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.midterm.data.local.AppDatabase
import com.example.midterm.data.local.LandmarkEntity
import com.example.midterm.data.remote.RetrofitClient
import java.util.concurrent.TimeUnit

class PollPendingJobWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val database = AppDatabase.getDatabase(applicationContext)
        val pendingJobDao = database.pendingJobDao()
        val visitDao = database.visitDao()
        val landmarkDao = database.landmarkDao()

        val pendingJobs = pendingJobDao.getPendingJobs()
        if (pendingJobs.isEmpty()) {
            return Result.success()
        }

        var stillPending = false

        for (job in pendingJobs) {
            try {
                val response = RetrofitClient.apiService.getJobStatus(jobId = job.jobId)
                if (response.isSuccessful && response.body() != null) {
                    val statusDto = response.body()!!
                    val status = statusDto.getNormalizedStatus()
                    val distance = statusDto.getDistanceDouble()

                    Log.d("PollPendingWorker", "Worker polled Job #${job.jobId} -> status=$status, response=$statusDto, parsedDist=$distance")

                    when (status) {
                        "done", "completed" -> {
                            // Update visit entity
                            val visit = visitDao.getVisitByJobId(job.jobId)
                            if (visit != null) {
                                visitDao.update(
                                    visit.copy(
                                        status = "Done",
                                        distance = distance
                                    )
                                )
                            }

                            // Update landmark visit count / avg distance locally
                            val landmark = landmarkDao.getLandmarkById(job.landmarkId)
                            if (landmark != null) {
                                val newVisitCount = landmark.visitCount + 1
                                val newAvgDistance = if (distance != null && distance > 0.0) {
                                    if (landmark.avgDistance > 0) {
                                        (landmark.avgDistance + distance) / 2.0
                                    } else distance
                                } else landmark.avgDistance

                                landmarkDao.update(
                                    landmark.copy(
                                        visitCount = newVisitCount,
                                        avgDistance = newAvgDistance
                                    )
                                )
                            }

                            // Delete completed pending job
                            pendingJobDao.delete(job)

                            // Refresh landmarks from API
                            refreshLandmarksFromApi(landmarkDao)
                        }
                        "failed", "error" -> {
                            val visit = visitDao.getVisitByJobId(job.jobId)
                            if (visit != null) {
                                visitDao.update(visit.copy(status = "Failed"))
                            }
                            pendingJobDao.delete(job)
                        }
                        else -> { // pending
                            stillPending = true
                            pendingJobDao.update(
                                job.copy(retryCount = job.retryCount + 1)
                            )
                        }
                    }
                } else {
                    stillPending = true
                }
            } catch (e: Exception) {
                e.printStackTrace()
                stillPending = true
            }
        }

        return if (stillPending) Result.retry() else Result.success()
    }

    private suspend fun refreshLandmarksFromApi(landmarkDao: com.example.midterm.data.local.LandmarkDao) {
        try {
            val response = RetrofitClient.apiService.getLandmarks()
            if (response.isSuccessful && response.body() != null) {
                val dtoList = response.body()!!
                val entities = dtoList.mapIndexed { index, dto ->
                    val parsedId = dto.getIdLong() ?: (index + 1000L)
                    LandmarkEntity(
                        id = parsedId,
                        title = dto.title ?: "Untitled",
                        lat = dto.getLatDouble(),
                        lon = dto.getLonDouble(),
                        image = dto.getImageFullUrl(),
                        score = dto.getScoreDouble(),
                        visitCount = dto.getVisitCountInt(),
                        avgDistance = dto.getAvgDistanceDouble(),
                        isDeleted = dto.getIsDeletedBoolean()
                    )
                }
                landmarkDao.insertAll(entities)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    companion object {
        fun scheduleJobPolling(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val pollRequest = OneTimeWorkRequestBuilder<PollPendingJobWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    15,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context).enqueue(pollRequest)
        }
    }
}
