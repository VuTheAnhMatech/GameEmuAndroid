package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.repository.StartupRepository
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PrepareAppUseCaseTest {
    @Test fun startupRetriesFailedWriteAndOnlyMarksFirstOpenOnce() = runTest {
        var first = true
        var writes = 0
        var fetches = 0
        val prepare = PrepareAppUseCase(object : StartupRepository {
            override suspend fun awaitConfig() { fetches++ }
            override suspend fun isFirstOpen() = first
            override suspend fun markOpened() {
                if (++writes == 1) throw IOException()
                first = false
            }
        })
        repeat(3) { prepare() }
        assertEquals(3, fetches)
        assertEquals(2, writes)
    }
}
