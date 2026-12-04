package com.example.midterm.data.diagnostics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

data class PipelineCounts(
    val rawJsonCount: Int = 0,
    val parsedDtoCount: Int = 0,
    val roomEntityCount: Int = 0,
    val roomQueryCount: Int = 0,
    val uiDisplayCount: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis()
)

data class VisitPipelineInfo(
    val landmarkId: Long,
    val landmarkTitle: String,
    val jobId: Long?,
    val pollStatus: String,
    val parsedDistance: Double?,
    val savedInRoom: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class ApiLogEntry(
    val id: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val requestName: String,
    val method: String,
    val rawUrl: String,
    val maskedUrl: String,
    val statusCode: Int? = null,
    val statusMessage: String? = null,
    val isSuccess: Boolean = false,
    val durationMs: Long = 0,
    val responseBody: String? = null,
    val exceptionClass: String? = null,
    val exceptionMessage: String? = null,
    val isOsmTile: Boolean = false,
    val userAgent: String? = null,
    val pipelineCounts: PipelineCounts? = null,
    val visitPipelineInfo: VisitPipelineInfo? = null
)

object ApiDiagnosticsManager {

    private val idGenerator = AtomicLong(1)
    private val _logs = MutableStateFlow<List<ApiLogEntry>>(emptyList())
    val logs: StateFlow<List<ApiLogEntry>> = _logs.asStateFlow()

    private val _latestPipelineCounts = MutableStateFlow<PipelineCounts?>(null)
    val latestPipelineCounts: StateFlow<PipelineCounts?> = _latestPipelineCounts.asStateFlow()

    fun logApiRequest(
        requestName: String,
        method: String,
        url: String,
        statusCode: Int? = null,
        statusMessage: String? = null,
        isSuccess: Boolean = false,
        durationMs: Long = 0,
        responseBody: String? = null,
        exceptionClass: String? = null,
        exceptionMessage: String? = null,
        isOsmTile: Boolean = false,
        userAgent: String? = null,
        visitPipelineInfo: VisitPipelineInfo? = null
    ) {
        val entry = ApiLogEntry(
            id = idGenerator.getAndIncrement(),
            requestName = requestName,
            method = method,
            rawUrl = url,
            maskedUrl = maskApiKeyInUrl(url),
            statusCode = statusCode,
            statusMessage = statusMessage,
            isSuccess = isSuccess,
            durationMs = durationMs,
            responseBody = truncateResponseBody(responseBody),
            exceptionClass = exceptionClass,
            exceptionMessage = exceptionMessage,
            isOsmTile = isOsmTile,
            userAgent = userAgent,
            visitPipelineInfo = visitPipelineInfo
        )

        val currentList = _logs.value.toMutableList()
        currentList.add(0, entry) // Most recent first
        // Keep last 100 entries
        if (currentList.size > 100) {
            _logs.value = currentList.take(100)
        } else {
            _logs.value = currentList
        }
    }

    fun updatePipelineCounts(
        rawJsonCount: Int,
        parsedDtoCount: Int,
        roomEntityCount: Int,
        roomQueryCount: Int,
        uiDisplayCount: Int
    ) {
        val counts = PipelineCounts(
            rawJsonCount = rawJsonCount,
            parsedDtoCount = parsedDtoCount,
            roomEntityCount = roomEntityCount,
            roomQueryCount = roomQueryCount,
            uiDisplayCount = uiDisplayCount
        )
        _latestPipelineCounts.value = counts
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun maskApiKeyInUrl(url: String): String {
        return url.replace(Regex("key=([^&]+)"), "key=233***03")
    }

    private fun truncateResponseBody(body: String?): String? {
        if (body == null) return null
        return if (body.length > 3000) {
            body.substring(0, 3000) + "\n... [Truncated: ${body.length} total bytes]"
        } else {
            body
        }
    }
}
