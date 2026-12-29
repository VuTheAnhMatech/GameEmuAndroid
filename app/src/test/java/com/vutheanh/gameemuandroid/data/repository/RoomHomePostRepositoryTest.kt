package com.vutheanh.gameemuandroid.data.repository

import com.vutheanh.gameemuandroid.core.network.NetworkError
import com.vutheanh.gameemuandroid.data.local.HomePostDao
import com.vutheanh.gameemuandroid.data.local.HomePostEntity
import com.vutheanh.gameemuandroid.data.remote.HomePostApi
import com.vutheanh.gameemuandroid.data.remote.HomePostDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RoomHomePostRepositoryTest {
    private class FakeDao(var rows: List<HomePostEntity> = emptyList()) : HomePostDao() {
        override suspend fun getAll() = rows.sortedBy(HomePostEntity::position)
        override suspend fun getById(id: Int) = rows.firstOrNull { it.id == id }
        override suspend fun insertAll(posts: List<HomePostEntity>) {
            rows = rows + posts.filter { post -> rows.none { it.id == post.id } }
        }
        override suspend fun clear() {
            rows = emptyList()
        }
    }

    private fun api(result: () -> List<HomePostDto>) = object : HomePostApi {
        override suspend fun fetchPosts() = result()
    }

    @Test fun cachesRemotePostsInServerOrder() = runBlocking {
        val dao = FakeDao()
        val result = RoomHomePostRepository(api { listOf(HomePostDto(9, "A", ""), HomePostDto(1, "B", "")) }, dao)
            .fetchPosts()

        assertFalse(result.isFromCache)
        assertEquals(listOf(9, 1), dao.getAll().map(HomePostEntity::id))
    }

    @Test fun fallsBackToCacheWhenOffline() = runBlocking {
        val dao = FakeDao(listOf(HomePostEntity(9, "A", "", position = 0), HomePostEntity(1, "B", "", position = 1)))
        val result = RoomHomePostRepository(api { throw IOException("offline") }, dao).fetchPosts()

        assertTrue(result.isFromCache)
        assertEquals(listOf(9, 1), result.posts.map { it.id })
    }

    @Test(expected = NetworkError.NoInternet::class)
    fun surfacesTypedErrorWhenOfflineWithoutCache(): Unit = runBlocking {
        RoomHomePostRepository(api { throw IOException("offline") }, FakeDao()).fetchPosts()
    }
}
