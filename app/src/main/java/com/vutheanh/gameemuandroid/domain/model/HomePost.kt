package com.vutheanh.gameemuandroid.domain.model

data class HomePost(
    val id: Int,
    val title: String,
    val body: String
)

/** [isFromCache] is true when the server was unreachable and [posts] came from local storage. */
data class HomePosts(
    val posts: List<HomePost>,
    val isFromCache: Boolean
)
