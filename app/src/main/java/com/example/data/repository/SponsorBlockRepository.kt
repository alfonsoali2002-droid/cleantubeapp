package com.example.data.repository

import android.content.Context
import com.example.data.local.SponsorCacheEntity
import com.example.data.local.YourTubeDao
import com.example.data.model.SponsorCategory
import com.example.data.model.SponsorSegment
import com.example.data.network.SponsorBlockApiService
import com.example.data.network.SponsorSegmentDto
import com.example.data.network.SubmitSponsorSegmentRequest
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.UUID

class SponsorBlockRepository(
    context: Context,
    private val dao: YourTubeDao,
    private val api: SponsorBlockApiService,
    moshi: Moshi
) {
    private val prefs = context.applicationContext
        .getSharedPreferences("yourtube_sponsorblock_id", Context.MODE_PRIVATE)

    private val listType = Types.newParameterizedType(List::class.java, SponsorSegmentDto::class.java)
    private val adapter = moshi.adapter<List<SponsorSegmentDto>>(listType)

    private val anonymousUserId: String by lazy {
        prefs.getString("sb_user_id", null) ?: UUID.randomUUID().toString().replace("-", "").also {
            prefs.edit().putString("sb_user_id", it).apply()
        }
    }

    suspend fun getSegmentsForVideo(
        videoId: String,
        categories: Set<SponsorCategory>
    ): List<SponsorSegment> {
        if (videoId.isBlank() || categories.isEmpty()) return emptyList()

        val now = System.currentTimeMillis()
        val cached = dao.getSponsorCache(videoId)
        if (cached != null && now - cached.fetchedAtMs < CACHE_TTL_MS) {
            val dtos = runCatching { adapter.fromJson(cached.segmentsJson) }.getOrNull().orEmpty()
            return dtos.toDomain(categories)
        }

        val categoryArrayJson = SponsorCategory.entries.joinToString(
            prefix = "[",
            postfix = "]",
            separator = ","
        ) { "\"${it.apiKey}\"" }

        val response = runCatching {
            api.getSkipSegments(videoId = videoId, categoriesJson = categoryArrayJson)
        }.getOrNull()

        if (response != null && response.isSuccessful) {
            val dtos = response.body().orEmpty()
            runCatching {
                dao.upsertSponsorCache(
                    SponsorCacheEntity(
                        videoId = videoId,
                        segmentsJson = adapter.toJson(dtos),
                        fetchedAtMs = now
                    )
                )
            }
            return dtos.toDomain(categories)
        }

        if (response?.code() == 404) {
            runCatching {
                dao.upsertSponsorCache(
                    SponsorCacheEntity(
                        videoId = videoId,
                        segmentsJson = "[]",
                        fetchedAtMs = now
                    )
                )
            }
            return emptyList()
        }

        return cached?.let {
            runCatching { adapter.fromJson(it.segmentsJson) }.getOrNull()?.toDomain(categories)
        }.orEmpty()
    }

    suspend fun submitCommunitySegment(
        videoId: String,
        startSec: Float,
        endSec: Float,
        category: SponsorCategory
    ): Result<List<SponsorSegment>> {
        if (endSec <= startSec + 0.5f) {
            return Result.failure(IllegalArgumentException("Segment must be at least 0.5 seconds long."))
        }
        return runCatching {
            val response = api.submitSegment(
                SubmitSponsorSegmentRequest(
                    videoId = videoId,
                    startTime = startSec,
                    endTime = endSec,
                    category = category.apiKey,
                    userId = anonymousUserId
                )
            )
            if (!response.isSuccessful) {
                throw IllegalStateException("SponsorBlock rejected submission (${response.code()}).")
            }
            dao.upsertSponsorCache(
                SponsorCacheEntity(
                    videoId = videoId,
                    segmentsJson = "[]",
                    fetchedAtMs = 0L
                )
            )
            response.body().orEmpty().toDomain(SponsorCategory.entries.toSet())
        }
    }

    suspend fun voteOnSegment(uuid: String, upvote: Boolean): Boolean {
        return runCatching {
            val response = api.voteOnSegment(
                uuid = uuid,
                userId = anonymousUserId,
                voteType = if (upvote) 1 else 0
            )
            response.isSuccessful
        }.getOrDefault(false)
    }

    private fun List<SponsorSegmentDto>.toDomain(allowed: Set<SponsorCategory>): List<SponsorSegment> {
        return mapNotNull { dto ->
            val cat = SponsorCategory.fromApiKey(dto.category) ?: return@mapNotNull null
            if (cat !in allowed || dto.segment.size < 2) return@mapNotNull null
            val start = dto.segment[0]
            val end = dto.segment[1]
            if (end <= start) return@mapNotNull null
            SponsorSegment(
                uuid = dto.uuid,
                category = cat,
                startSec = start,
                endSec = end,
                actionType = dto.actionType,
                votes = dto.votes
            )
        }.sortedBy { it.startSec }
    }

    companion object {
        private const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L // 6 hours
    }
}
