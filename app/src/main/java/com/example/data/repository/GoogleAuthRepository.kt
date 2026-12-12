package com.example.data.repository

import com.example.data.local.GoogleAccountEntity
import com.example.data.local.YourTubeDao
import com.example.data.model.GoogleAccountSummary
import com.example.data.network.DeviceCodeResponse
import com.example.data.network.GoogleAuthApiService
import com.example.data.network.GoogleUserInfoApiService
import com.example.data.network.YourTubeConfig
import com.example.data.security.SecureTokenStorage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface DeviceAuthPollResult {
    data class Success(val account: GoogleAccountSummary) : DeviceAuthPollResult
    data class Error(val message: String) : DeviceAuthPollResult
    data object Expired : DeviceAuthPollResult
}

class GoogleAuthRepository(
    private val dao: YourTubeDao,
    private val authApi: GoogleAuthApiService,
    private val userInfoApi: GoogleUserInfoApiService,
    private val tokenStorage: SecureTokenStorage
) {

    val accounts: Flow<List<GoogleAccountSummary>> = dao.observeAccounts().map { list ->
        list.map { it.toSummary() }
    }

    val activeAccount: Flow<GoogleAccountSummary?> = accounts.map { list ->
        list.firstOrNull { it.isActive }
    }

    suspend fun startDeviceAuthorization(): Result<DeviceCodeResponse> {
        val clientId = YourTubeConfig.googleOAuthClientId
        if (clientId.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "GOOGLE_OAUTH_CLIENT_ID is not configured in Secrets. Add a Google TV/Limited-Input OAuth Client ID to enable sign-in."
                )
            )
        }
        return runCatching {
            authApi.requestDeviceCode(
                clientId = clientId,
                scope = OAUTH_SCOPES
            )
        }
    }

    suspend fun pollForDeviceToken(deviceInfo: DeviceCodeResponse): DeviceAuthPollResult {
        val clientId = YourTubeConfig.googleOAuthClientId
        val clientSecret = YourTubeConfig.googleOAuthClientSecret.ifEmpty { null }
        var intervalSec = deviceInfo.interval.coerceAtLeast(5)
        val deadlineMs = System.currentTimeMillis() + (deviceInfo.expiresIn * 1000L)

        while (System.currentTimeMillis() < deadlineMs) {
            delay(intervalSec * 1000L)

            val response = runCatching {
                authApi.pollDeviceToken(
                    clientId = clientId,
                    clientSecret = clientSecret,
                    deviceCode = deviceInfo.deviceCode
                )
            }.getOrElse {
                continue
            }

            val body = response.body()
            if (response.isSuccessful && body != null && !body.accessToken.isNullOrBlank()) {
                val accessToken = body.accessToken
                val refreshToken = body.refreshToken.orEmpty()
                val expiresAtMs = System.currentTimeMillis() + (body.expiresIn * 1000L)

                val profile = runCatching {
                    userInfoApi.getUserInfo("Bearer $accessToken")
                }.getOrNull()

                val accountId = profile?.sub?.ifBlank { null }
                    ?: "google_${System.currentTimeMillis()}"
                val entity = GoogleAccountEntity(
                    accountId = accountId,
                    email = profile?.email?.ifBlank { null } ?: "Google TV User",
                    displayName = profile?.name?.ifBlank { null } ?: "YouTube TV Account",
                    avatarUrl = profile?.picture.orEmpty(),
                    encryptedAccessToken = tokenStorage.encrypt(accessToken),
                    encryptedRefreshToken = tokenStorage.encrypt(refreshToken),
                    expiresAtMs = expiresAtMs,
                    isActive = true,
                    isPremiumDeclared = false
                )

                dao.deactivateAllAccounts()
                dao.upsertAccount(entity)
                return DeviceAuthPollResult.Success(entity.toSummary())
            }

            val errorText = body?.error ?: response.errorBody()?.string().orEmpty()
            when {
                errorText.contains("authorization_pending") -> Unit
                errorText.contains("slow_down") -> intervalSec += 5
                errorText.contains("access_denied") -> {
                    return DeviceAuthPollResult.Error("Authorization was cancelled on your device.")
                }
                errorText.contains("expired_token") -> {
                    return DeviceAuthPollResult.Expired
                }
                else -> {
                    return DeviceAuthPollResult.Error(
                        body?.errorDescription ?: "Sign-in failed (${response.code()})."
                    )
                }
            }
        }
        return DeviceAuthPollResult.Expired
    }

    suspend fun getValidBearerToken(): String? {
        val active = dao.getActiveAccount() ?: return null
        val currentToken = tokenStorage.decrypt(active.encryptedAccessToken)
        if (currentToken.isNotBlank() && active.expiresAtMs > System.currentTimeMillis() + 60_000L) {
            return "Bearer $currentToken"
        }
        return refreshAccountToken(active)?.let { "Bearer $it" }
    }

    suspend fun refreshActiveToken(): Result<GoogleAccountSummary> {
        val active = dao.getActiveAccount()
            ?: return Result.failure(IllegalStateException("No active Google account."))
        val renewed = refreshAccountToken(active)
            ?: return Result.failure(IllegalStateException("Unable to refresh token. Please sign in again."))
        val updated = dao.getAccountById(active.accountId) ?: active
        return Result.success(updated.toSummary().copy(tokenExpiresAtMs = updated.expiresAtMs))
            .also {
                if (renewed.isEmpty()) return Result.failure(IllegalStateException("Empty renewed token."))
            }
    }

    private suspend fun refreshAccountToken(account: GoogleAccountEntity): String? {
        val clientId = YourTubeConfig.googleOAuthClientId
        val refreshToken = tokenStorage.decrypt(account.encryptedRefreshToken)
        if (clientId.isEmpty() || refreshToken.isEmpty()) return null

        val response = runCatching {
            authApi.refreshAccessToken(
                clientId = clientId,
                clientSecret = YourTubeConfig.googleOAuthClientSecret.ifEmpty { null },
                refreshToken = refreshToken
            )
        }.getOrNull() ?: return null

        val body = response.body() ?: return null
        val newAccess = body.accessToken ?: return null
        val newExpiresAt = System.currentTimeMillis() + (body.expiresIn * 1000L)

        dao.upsertAccount(
            account.copy(
                encryptedAccessToken = tokenStorage.encrypt(newAccess),
                encryptedRefreshToken = body.refreshToken
                    ?.takeIf { it.isNotBlank() }
                    ?.let { tokenStorage.encrypt(it) }
                    ?: account.encryptedRefreshToken,
                expiresAtMs = newExpiresAt
            )
        )
        return newAccess
    }

    suspend fun switchAccount(accountId: String) {
        dao.setActiveAccount(accountId)
    }

    suspend fun signOut(accountId: String) {
        val account = dao.getAccountById(accountId)
        if (account != null) {
            val tokenToRevoke = tokenStorage.decrypt(account.encryptedRefreshToken)
                .ifBlank { tokenStorage.decrypt(account.encryptedAccessToken) }
            if (tokenToRevoke.isNotBlank()) {
                runCatching { authApi.revokeToken(tokenToRevoke) }
            }
            dao.deleteAccount(accountId)
            val remaining = dao.getActiveAccount()
            if (remaining == null) {
                // If active account was removed, keep user in Guest mode intentionally
                dao.deactivateAllAccounts()
            }
        }
    }

    suspend fun switchToGuestMode() {
        dao.deactivateAllAccounts()
    }

    private fun GoogleAccountEntity.toSummary() = GoogleAccountSummary(
        accountId = accountId,
        email = email,
        displayName = displayName,
        avatarUrl = avatarUrl,
        isActive = isActive,
        isPremiumDeclared = isPremiumDeclared,
        tokenExpiresAtMs = expiresAtMs
    )

    companion object {
        private const val OAUTH_SCOPES =
            "openid email profile https://www.googleapis.com/auth/youtube.readonly"
    }
}
