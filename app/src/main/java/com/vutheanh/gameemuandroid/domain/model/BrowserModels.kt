package com.vutheanh.gameemuandroid.domain.model

internal data class BrowserVisit(val url: String, val title: String, val time: Long)

internal data class GameDownload(val url: String, val filename: String, val size: Long = -1)

internal enum class DownloadPhase { Queued, Downloading, Importing, Complete, Cancelled, Failed }
