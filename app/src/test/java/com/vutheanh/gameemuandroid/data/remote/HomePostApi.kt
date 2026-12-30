package com.vutheanh.gameemuandroid.data.remote

import com.vutheanh.gameemuandroid.core.network.PublicEndpoint
import com.squareup.moshi.JsonClass
import retrofit2.http.GET

internal interface HomePostApi {
    @PublicEndpoint
    @GET("posts")
    suspend fun fetchPosts(): List<HomePostDto>
}

@JsonClass(generateAdapter = true)
internal data class HomePostDto(
    val id: Int,
    val title: String,
    val body: String
)
