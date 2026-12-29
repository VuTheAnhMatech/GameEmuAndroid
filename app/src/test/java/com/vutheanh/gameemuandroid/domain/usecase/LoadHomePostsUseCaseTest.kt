package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.HomePost
import com.vutheanh.gameemuandroid.domain.model.HomePosts
import com.vutheanh.gameemuandroid.domain.repository.HomePostRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LoadHomePostsUseCaseTest {
    @Test
    fun removesBlankTitlesAndDuplicateIdsPreservingOrder() = runBlocking {
        val useCase = LoadHomePostsUseCase(object : HomePostRepository {
            override suspend fun fetchPosts() = HomePosts(
                posts = listOf(
                    HomePost(2, "Second", "body"),
                    HomePost(1, "", "ignored"),
                    HomePost(2, "Duplicate", "ignored"),
                    HomePost(3, "Third", "body")
                ),
                isFromCache = true
            )

            override suspend fun getPost(id: Int): HomePost? = null
        })

        val result = useCase()
        assertEquals(listOf(2, 3), result.posts.map(HomePost::id))
        assertEquals(true, result.isFromCache)
    }
}
