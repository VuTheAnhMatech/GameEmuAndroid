package com.vutheanh.gameemuandroid.core.network

import com.squareup.moshi.JsonClass
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

internal interface TokenRefreshApi {
    @PublicEndpoint
    @POST("auth/refresh")
    fun refresh(@Body request: RefreshRequest): Call<TokenPairResponse>
}

@JsonClass(generateAdapter = true)
internal data class RefreshRequest(val refreshToken: String)

@JsonClass(generateAdapter = true)
internal data class TokenPairResponse(
    val accessToken: String,
    val refreshToken: String? = null
) {
    /** Servers that do not rotate refresh tokens omit it; keep the current one in that case. */
    fun toTokenPair(currentRefreshToken: String) =
        TokenPair(accessToken, refreshToken?.takeIf { it.isNotBlank() } ?: currentRefreshToken)
}
