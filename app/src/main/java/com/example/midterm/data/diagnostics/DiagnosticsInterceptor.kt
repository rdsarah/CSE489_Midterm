package com.example.midterm.data.diagnostics

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class DiagnosticsInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val urlString = request.url.toString()
        val method = request.method
        val startTime = System.currentTimeMillis()

        val isOsmTile = urlString.contains("tile.openstreetmap.org") || urlString.contains("osmdroid")
        val userAgent = request.header("User-Agent")

        val requestName = when {
            isOsmTile -> "OSM MAP TILE Request"
            urlString.contains("action=get_landmarks") -> "GET Landmarks"
            urlString.contains("action=visit_landmark") -> "Visit Landmark (POST)"
            urlString.contains("action=get_job_status") -> "GET Job Status"
            urlString.contains("action=create_landmark") -> "Create Landmark (Multipart)"
            urlString.contains("action=delete_landmark") -> "Delete Landmark (POST)"
            urlString.contains("action=restore_landmark") -> "Restore Landmark (POST)"
            else -> "Faculty API Request"
        }

        try {
            val response = chain.proceed(request)
            val durationMs = System.currentTimeMillis() - startTime
            val statusCode = response.code
            val statusMessage = response.message
            val isSuccess = response.isSuccessful

            // Safely peek response body without consuming response stream
            val bodyString = try {
                val peekBody = response.peekBody(1024 * 500) // peek up to 500KB
                peekBody.string()
            } catch (e: Exception) {
                "[Response body unreadable: ${e.message}]"
            }

            ApiDiagnosticsManager.logApiRequest(
                requestName = requestName,
                method = method,
                url = urlString,
                statusCode = statusCode,
                statusMessage = statusMessage,
                isSuccess = isSuccess,
                durationMs = durationMs,
                responseBody = bodyString,
                isOsmTile = isOsmTile,
                userAgent = userAgent
            )

            return response
        } catch (e: IOException) {
            val durationMs = System.currentTimeMillis() - startTime
            ApiDiagnosticsManager.logApiRequest(
                requestName = requestName,
                method = method,
                url = urlString,
                statusCode = null,
                statusMessage = "No HTTP Response",
                isSuccess = false,
                durationMs = durationMs,
                responseBody = null,
                exceptionClass = e.javaClass.simpleName,
                exceptionMessage = e.message ?: "Network error / Connection failed",
                isOsmTile = isOsmTile,
                userAgent = userAgent
            )
            throw e
        }
    }
}
