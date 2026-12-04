package com.example.midterm.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "landmarks")
data class LandmarkEntity(
    @PrimaryKey
    val id: Long,
    val title: String,
    val lat: Double,
    val lon: Double,
    val image: String,
    val score: Double,
    val visitCount: Int,
    val avgDistance: Double,
    val isDeleted: Boolean = false,
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "visits")
data class VisitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val jobId: Long? = null,
    val landmarkId: Long,
    val landmarkTitle: String,
    val userLat: Double,
    val userLon: Double,
    val distance: Double? = null,
    val status: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_visits")
data class PendingVisitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val landmarkId: Long,
    val userLat: Double,
    val userLon: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_jobs")
data class PendingJobEntity(
    @PrimaryKey
    val jobId: Long,
    val landmarkId: Long,
    val userLat: Double,
    val userLon: Double,
    val status: String,
    val distance: Double? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val retryCount: Int = 0
)
