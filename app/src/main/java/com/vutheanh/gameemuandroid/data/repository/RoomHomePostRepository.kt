package com.vutheanh.gameemuandroid.data.repository

import com.vutheanh.gameemuandroid.core.network.NetworkError
import com.vutheanh.gameemuandroid.data.local.HomePostDao
import com.vutheanh.gameemuandroid.data.local.HomePostEntity
import com.vutheanh.gameemuandroid.data.remote.HomePostApi
import com.vutheanh.gameemuandroid.domain.model.HomePost
import com.vutheanh.gameemuandroid.domain.model.HomePosts
import com.vutheanh.gameemuandroid.domain.repository.HomePostRepository
import kotlinx.coroutines.CancellationException

internal class RoomHomePostRepository(
    private val api: HomePostApi,
    private val dao: HomePostDao
) : HomePostRepository {
    override suspend fun fetchPosts(): HomePosts {
        return try {
            val remote = api.fetchPosts().map { HomePost(it.id, it.title, it.body) }
            dao.replaceAll(remote.mapIndexed { index, post -> HomePostEntity.fromDomain(post, index) })
            HomePosts(remote, isFromCache = false)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (error !is java.io.IOException && (error !is retrofit2.HttpException || error.code() < 500)) {
                throw NetworkError.from(error)
            }
            val cached = dao.getAll().map(HomePostEntity::toDomain)
            if (cached.isNotEmpty()) HomePosts(cached, isFromCache = true) else throw NetworkError.from(error)
        }
    }

    override suspend fun getPost(id: Int): HomePost? = dao.getById(id)?.toDomain()
}
