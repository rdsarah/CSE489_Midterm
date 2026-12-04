package com.example.midterm.data.remote

import android.util.Log
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val loggingInterceptor by lazy {
        HttpLoggingInterceptor { message ->
            Log.d("OkHttpNetworkLog", message)
        }.apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    private val apiKeyInterceptor by lazy {
        Interceptor { chain ->
            val originalRequest = chain.request()
            val originalUrl = originalRequest.url

            // Ensure key=23301403 is appended to every outgoing request URL if missing
            val newUrl = if (originalUrl.queryParameter("key") == null) {
                originalUrl.newBuilder()
                    .addQueryParameter("key", AppConfig.API_KEY)
                    .build()
            } else {
                originalUrl
            }

            val newRequest = originalRequest.newBuilder()
                .url(newUrl)
                .build()

            Log.d("NetworkRequest", "--> ${newRequest.method} ${newRequest.url}")
            val response = chain.proceed(newRequest)
            Log.d("NetworkResponse", "<-- ${response.code} ${newRequest.url}")
            if (response.code == 403) {
                Log.e("NetworkError403", "403 Forbidden received from URL: ${newRequest.url}")
            }
            response
        }
    }

    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(apiKeyInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val apiService: LandmarkApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AppConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LandmarkApiService::class.java)
    }
}
