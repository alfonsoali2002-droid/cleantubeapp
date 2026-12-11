package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

data class SponsorSegment(
    val startSeconds: Double,
    val endSeconds: Double,
    val category: String
)

class SponsorBlockClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchSkipSegments(videoId: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        val url =
            "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId" +
                "&categories=%5B%22sponsor%22%2C%22selfpromo%22%2C%22intro%22%2C%22outro%22%5D"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string() ?: return@use emptyList()
                val array = JSONArray(body)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val segmentArr = obj.optJSONArray("segment") ?: continue
                        if (segmentArr.length() >= 2) {
                            add(
                                SponsorSegment(
                                    startSeconds = segmentArr.optDouble(0, 0.0),
                                    endSeconds = segmentArr.optDouble(1, 0.0),
                                    category = obj.optString("category", "sponsor")
                                )
                            )
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
