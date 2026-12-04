package com.example.midterm.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LandmarkDao {
    @Query("SELECT * FROM landmarks WHERE isDeleted = 0 ORDER BY score DESC")
    fun getActiveLandmarks(): Flow<List<LandmarkEntity>>

    @Query("SELECT * FROM landmarks ORDER BY id ASC")
    fun getAllLandmarksIncludingDeleted(): Flow<List<LandmarkEntity>>

    @Query("SELECT * FROM landmarks WHERE id = :id")
    suspend fun getLandmarkById(id: Long): LandmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(landmarks: List<LandmarkEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(landmark: LandmarkEntity): Long

    @Update
    suspend fun update(landmark: LandmarkEntity): Int

    @Query("UPDATE landmarks SET isDeleted = 1 WHERE id = :id")
    suspend fun softDelete(id: Long): Int

    @Query("UPDATE landmarks SET isDeleted = 0 WHERE id = :id")
    suspend fun restore(id: Long): Int

    @Query("DELETE FROM landmarks")
    suspend fun clearAll(): Int
}

@Dao
interface VisitDao {
    @Query("SELECT * FROM visits ORDER BY timestamp DESC")
    fun getAllVisits(): Flow<List<VisitEntity>>

    @Query("SELECT * FROM visits WHERE id = :id")
    suspend fun getVisitById(id: Long): VisitEntity?

    @Query("SELECT * FROM visits WHERE jobId = :jobId")
    suspend fun getVisitByJobId(jobId: Long): VisitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(visit: VisitEntity): Long

    @Update
    suspend fun update(visit: VisitEntity): Int
}

@Dao
interface PendingVisitDao {
    @Query("SELECT * FROM pending_visits ORDER BY timestamp ASC")
    suspend fun getAllPendingVisits(): List<PendingVisitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(pendingVisit: PendingVisitEntity): Long

    @Delete
    suspend fun delete(pendingVisit: PendingVisitEntity): Int

    @Query("DELETE FROM pending_visits WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}

@Dao
interface PendingJobDao {
    @Query("SELECT * FROM pending_jobs WHERE status = 'pending' ORDER BY timestamp ASC")
    suspend fun getPendingJobs(): List<PendingJobEntity>

    @Query("SELECT * FROM pending_jobs WHERE jobId = :jobId")
    suspend fun getPendingJobById(jobId: Long): PendingJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(pendingJob: PendingJobEntity): Long

    @Update
    suspend fun update(pendingJob: PendingJobEntity): Int

    @Delete
    suspend fun delete(pendingJob: PendingJobEntity): Int
}
