package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.HomePosts
import com.vutheanh.gameemuandroid.domain.repository.HomePostRepository

internal class LoadHomePostsUseCase(
    private val repository: HomePostRepository
) {
    suspend operator fun invoke(): HomePosts {
        val result = repository.fetchPosts()
        val seenIds = mutableSetOf<Int>()
        return result.copy(
            posts = result.posts.filter { post ->
                post.title.isNotBlank() && seenIds.add(post.id)
            }
        )
    }
}
