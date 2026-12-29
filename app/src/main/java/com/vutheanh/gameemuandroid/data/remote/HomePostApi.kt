package com.vutheanh.gameemuandroid.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.GET

interface HomePostApi {
    @GET("posts")
    suspend fun fetchPosts(): List<HomePostDto>
}

@JsonClass(generateAdapter = true)
data class HomePostDto(
    val id: Int,
    val title: String,
    val body: String
)
