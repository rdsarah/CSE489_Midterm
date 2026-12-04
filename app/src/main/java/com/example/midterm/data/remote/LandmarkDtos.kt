package com.example.midterm.data.remote

import com.google.gson.annotations.SerializedName

data class LandmarkDto(
    @SerializedName("id")
    val id: Any? = null,
    
    @SerializedName("title")
    val title: String? = null,
    
    @SerializedName("lat")
    val lat: Any? = null,
    
    @SerializedName("lon")
    val lon: Any? = null,
    
    @SerializedName("image")
    val image: String? = null,

    @SerializedName("is_active")
    val isActive: Any? = null,
    
    @SerializedName("score")
    val score: Any? = null,
    
    @SerializedName("visit_count")
    val visitCount: Any? = null,
    
    @SerializedName("avg_distance")
    val avgDistance: Any? = null,

    @SerializedName("is_deleted")
    val isDeleted: Any? = null
) {
    fun getIdLong(): Long? {
        return when (id) {
            is Number -> id.toLong()
            is String -> id.toLongOrNull()
            else -> null
        }
    }

    fun getImageFullUrl(): String {
        val img = image?.trim() ?: ""
        if (img.isEmpty()) return ""
        if (img.startsWith("http://", ignoreCase = true) || img.startsWith("https://", ignoreCase = true)) {
            return img
        }
        return AppConfig.BASE_URL.removeSuffix("/") + "/" + img.removePrefix("/")
    }

    fun getLatDouble(): Double {
        return when (lat) {
            is Number -> lat.toDouble()
            is String -> lat.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    fun getLonDouble(): Double {
        return when (lon) {
            is Number -> lon.toDouble()
            is String -> lon.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    fun getScoreDouble(): Double {
        return when (score) {
            is Number -> score.toDouble()
            is String -> score.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    fun getVisitCountInt(): Int {
        return when (visitCount) {
            is Number -> visitCount.toInt()
            is String -> visitCount.toIntOrNull() ?: 0
            else -> 0
        }
    }

    fun getAvgDistanceDouble(): Double {
        return when (avgDistance) {
            is Number -> avgDistance.toDouble()
            is String -> avgDistance.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    fun getIsDeletedBoolean(): Boolean {
        if (isDeleted != null) {
            return when (isDeleted) {
                is Boolean -> isDeleted
                is Number -> isDeleted.toInt() != 0
                is String -> isDeleted == "1" || isDeleted.equals("true", ignoreCase = true)
                else -> false
            }
        }
        if (isActive != null) {
            return when (isActive) {
                is Boolean -> !isActive
                is Number -> isActive.toInt() == 0
                is String -> isActive == "0" || isActive.equals("false", ignoreCase = true)
                else -> false
            }
        }
        return false
    }
}

data class VisitRequestBody(
    @SerializedName("landmark_id")
    val landmarkId: Long,
    
    @SerializedName("user_lat")
    val userLat: Double,
    
    @SerializedName("user_lon")
    val userLon: Double
)

data class VisitResponseDto(
    @SerializedName("job_id")
    val jobId: Any? = null,
    
    @SerializedName("status")
    val status: String? = null,
    
    @SerializedName("error")
    val error: String? = null,

    @SerializedName("message")
    val message: String? = null
) {
    fun getJobIdLong(): Long? {
        return when (jobId) {
            is Number -> jobId.toLong()
            is String -> jobId.toLongOrNull()
            else -> null
        }
    }
}

data class JobStatusResponseDto(
    @SerializedName("job_id")
    val jobId: Any? = null,
    
    @SerializedName("status")
    val status: String? = null,

    @SerializedName("job_status")
    val jobStatus: String? = null,
    
    @SerializedName("distance")
    val distance: Any? = null,

    @SerializedName("calculated_distance")
    val calculatedDistance: Any? = null,

    @SerializedName("dist")
    val dist: Any? = null,

    @SerializedName("user_distance")
    val userDistance: Any? = null,

    @SerializedName("result")
    val result: Any? = null,

    @SerializedName("error")
    val error: String? = null,

    @SerializedName("message")
    val message: String? = null
) {
    fun getNormalizedStatus(): String {
        val s = status ?: jobStatus ?: "pending"
        return s.lowercase().trim()
    }

    fun getDistanceDouble(): Double? {
        val rawDist = distance ?: calculatedDistance ?: dist ?: userDistance
        if (rawDist != null) {
            return when (rawDist) {
                is Number -> rawDist.toDouble()
                is String -> rawDist.toDoubleOrNull()
                else -> null
            }
        }
        if (result is Map<*, *>) {
            val nestedDist = result["distance"] ?: result["calculated_distance"] ?: result["dist"]
            return when (nestedDist) {
                is Number -> nestedDist.toDouble()
                is String -> nestedDist.toString().toDoubleOrNull()
                else -> null
            }
        }
        return null
    }

    fun getJobIdLong(): Long? {
        return when (jobId) {
            is Number -> jobId.toLong()
            is String -> jobId.toLongOrNull()
            else -> null
        }
    }
}

data class GenericApiResponseDto(
    @SerializedName("status")
    val status: String? = null,

    @SerializedName("message")
    val message: String? = null,

    @SerializedName("error")
    val error: String? = null,

    @SerializedName("landmark_id")
    val landmarkId: Any? = null,

    @SerializedName("id")
    val id: Any? = null
)
