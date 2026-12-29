package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.repository.StartupRepository
import java.io.IOException

internal class PrepareAppUseCase(private val repository: StartupRepository) {
    suspend operator fun invoke() {
        repository.awaitConfig()
        try {
            if (repository.isFirstOpen()) repository.markOpened()
        } catch (_: IOException) {
            // A storage failure should not block startup. Retry on the next launch.
        }
    }
}
