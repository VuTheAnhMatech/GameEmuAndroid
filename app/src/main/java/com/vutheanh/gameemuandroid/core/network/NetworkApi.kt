package com.vutheanh.gameemuandroid.core.network

import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.POST

interface TokenRefreshApi {
    @POST("auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): TokenPairResponse
}

@JsonClass(generateAdapter = true)
data class RefreshRequest(val refreshToken: String)

@JsonClass(generateAdapter = true)
data class TokenPairResponse(
    val accessToken: String,
    val refreshToken: String?
) {
    /** Servers that do not rotate refresh tokens omit it; keep the current one in that case. */
    fun toTokenPair(currentRefreshToken: String) =
        TokenPair(accessToken, refreshToken ?: currentRefreshToken)
}
