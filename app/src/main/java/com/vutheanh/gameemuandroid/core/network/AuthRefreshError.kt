package com.vutheanh.gameemuandroid.core.network

sealed class AuthRefreshError(message: String) : RuntimeException(message) {
    data object InvalidGrant : AuthRefreshError("The refresh credential was rejected")
    data object Revoked : AuthRefreshError("The refresh credential was revoked")
    data object Expired : AuthRefreshError("The refresh credential expired")
}
