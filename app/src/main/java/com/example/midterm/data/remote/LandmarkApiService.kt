package com.example.midterm.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

interface LandmarkApiService {

    @GET("api.php")
    suspend fun getLandmarks(
        @Query("action") action: String = "get_landmarks",
        @Query("key") key: String = AppConfig.API_KEY
    ): Response<List<LandmarkDto>>

    @POST("api.php")
    suspend fun visitLandmark(
        @Query("action") action: String = "visit_landmark",
        @Query("key") key: String = AppConfig.API_KEY,
        @Body body: VisitRequestBody
    ): Response<VisitResponseDto>

    @GET("api.php")
    suspend fun getJobStatus(
        @Query("action") action: String = "get_job_status",
        @Query("key") key: String = AppConfig.API_KEY,
        @Query("job_id") jobId: Long
    ): Response<JobStatusResponseDto>

    @Multipart
    @POST("api.php")
    suspend fun createLandmarkMultipart(
        @Query("action") action: String = "create_landmark",
        @Query("key") key: String = AppConfig.API_KEY,
        @Part title: MultipartBody.Part,
        @Part lat: MultipartBody.Part,
        @Part lon: MultipartBody.Part,
        @Part image: MultipartBody.Part? = null
    ): Response<GenericApiResponseDto>

    @FormUrlEncoded
    @POST("api.php")
    suspend fun deleteLandmark(
        @Query("action") action: String = "delete_landmark",
        @Query("key") key: String = AppConfig.API_KEY,
        @Field("id") id: Long
    ): Response<GenericApiResponseDto>

    @FormUrlEncoded
    @POST("api.php")
    suspend fun restoreLandmark(
        @Query("action") action: String = "restore_landmark",
        @Query("key") key: String = AppConfig.API_KEY,
        @Field("id") id: Long
    ): Response<GenericApiResponseDto>
}
