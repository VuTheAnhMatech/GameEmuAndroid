package com.vutheanh.gameemuandroid.domain.repository

import com.vutheanh.gameemuandroid.domain.model.HomePost
import com.vutheanh.gameemuandroid.domain.model.HomePosts

internal interface HomePostRepository {
    suspend fun fetchPosts(): HomePosts

    /** Returns a post from local storage, or null when it is not cached. */
    suspend fun getPost(id: Int): HomePost?
}
