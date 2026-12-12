package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface SponsorBlockApiService {

    @GET("api/skipSegments")
    suspend fun getSkipSegments(
        @Query("videoID") videoId: String,
        @Query("categories") categoriesJson: String
    ): Response<List<SponsorSegmentDto>>

    @POST("api/skipSegments")
    suspend fun submitSegment(
        @Body request: SubmitSponsorSegmentRequest
    ): Response<List<SponsorSegmentDto>>

    @POST("api/voteOnSponsorTime")
    suspend fun voteOnSegment(
        @Query("UUID") uuid: String,
        @Query("userID") userId: String,
        @Query("type") voteType: Int
    ): Response<Unit>
}

@JsonClass(generateAdapter = true)
data class SponsorSegmentDto(
    @Json(name = "UUID") val uuid: String = "",
    val category: String = "",
    val segment: List<Float> = emptyList(),
    val actionType: String = "skip",
    val votes: Int = 0
)

@JsonClass(generateAdapter = true)
data class SubmitSponsorSegmentRequest(
    @Json(name = "videoID") val videoId: String,
    val startTime: Float,
    val endTime: Float,
    val category: String,
    @Json(name = "userID") val userId: String,
    val actionType: String = "skip"
)
