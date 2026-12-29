package com.vutheanh.gameemuandroid.core.network

interface TokenStore {
    val accessToken: String?
    val refreshToken: String?
    fun save(accessToken: String?, refreshToken: String?)
    fun clear()
}

data class TokenPair(val accessToken: String, val refreshToken: String?)
