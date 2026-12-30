package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.HomePost
import com.vutheanh.gameemuandroid.domain.repository.HomePostRepository

internal class GetHomePostUseCase(
    private val repository: HomePostRepository
) {
    suspend operator fun invoke(id: Int): HomePost? = repository.getPost(id)
}
