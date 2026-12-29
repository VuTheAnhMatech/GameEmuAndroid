package com.vutheanh.gameemuandroid.domain.repository

import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.model.GameDownload
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import kotlinx.coroutines.flow.Flow

internal interface BrowserRepository {
    val history: Flow<List<BrowserVisit>>
    suspend fun record(visit: BrowserVisit)
    suspend fun remove(url: String?)
    suspend fun download(
        request: GameDownload,
        cookie: String?,
        progress: (Long, Long) -> Unit,
        importing: () -> Unit
    ): ImportReport
}
