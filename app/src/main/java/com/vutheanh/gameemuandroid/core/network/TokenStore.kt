package com.vutheanh.gameemuandroid.core.network

internal class TokenPair(val accessToken: String, val refreshToken: String) {
    init {
        require(accessToken.isNotEmpty() && accessToken.all { it.code in 33..126 })
        require(refreshToken.isNotBlank())
    }
}

internal interface TokenStore {
    fun read(): TokenPair?
    fun write(tokens: TokenPair?)
}
