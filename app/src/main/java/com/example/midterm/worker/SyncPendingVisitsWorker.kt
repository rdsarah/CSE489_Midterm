package com.example.midterm.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.midterm.data.local.AppDatabase
import com.example.midterm.data.local.PendingJobEntity
import com.example.midterm.data.local.VisitEntity
import com.example.midterm.data.remote.RetrofitClient
import com.example.midterm.data.remote.VisitRequestBody

class SyncPendingVisitsWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val database = AppDatabase.getDatabase(applicationContext)
        val pendingVisitDao = database.pendingVisitDao()
        val pendingJobDao = database.pendingJobDao()
        val visitDao = database.visitDao()
        val landmarkDao = database.landmarkDao()

        val pendingVisits = pendingVisitDao.getAllPendingVisits()
        if (pendingVisits.isEmpty()) {
            return Result.success()
        }

        var hasFailure = false

        for (pendingVisit in pendingVisits) {
            try {
                val response = RetrofitClient.apiService.visitLandmark(
                    body = VisitRequestBody(
                        landmarkId = pendingVisit.landmarkId,
                        userLat = pendingVisit.userLat,
                        userLon = pendingVisit.userLon
                    )
                )

                if (response.isSuccessful && response.body() != null) {
                    val visitResponse = response.body()!!
                    val jobId = visitResponse.getJobIdLong()

                    if (jobId != null) {
                        val landmark = landmarkDao.getLandmarkById(pendingVisit.landmarkId)
                        val landmarkTitle = landmark?.title ?: "Landmark #${pendingVisit.landmarkId}"

                        // Create local visit record
                        visitDao.insert(
                            VisitEntity(
                                jobId = jobId,
                                landmarkId = pendingVisit.landmarkId,
                                landmarkTitle = landmarkTitle,
                                userLat = pendingVisit.userLat,
                                userLon = pendingVisit.userLon,
                                status = "Pending"
                            )
                        )

                        // Save pending job
                        pendingJobDao.insert(
                            PendingJobEntity(
                                jobId = jobId,
                                landmarkId = pendingVisit.landmarkId,
                                userLat = pendingVisit.userLat,
                                userLon = pendingVisit.userLon,
                                status = "pending"
                            )
                        )

                        // Remove synced pending visit
                        pendingVisitDao.delete(pendingVisit)

                        // Enqueue polling worker
                        enqueuePollWorker(applicationContext)
                    }
                } else {
                    hasFailure = true
                }
            } catch (e: Exception) {
                e.printStackTrace()
                hasFailure = true
            }
        }

        return if (hasFailure) Result.retry() else Result.success()
    }

    companion object {
        fun enqueuePollWorker(context: Context) {
            val pollRequest = OneTimeWorkRequestBuilder<PollPendingJobWorker>().build()
            WorkManager.getInstance(context).enqueue(pollRequest)
        }
    }
}
