package com.vutheanh.gameemuandroid.core.network

/**
 * Marks a Retrofit method that must be sent without the Authorization header
 * and must never trigger a token refresh.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
internal annotation class PublicEndpoint

internal fun okhttp3.Request.isPublicEndpoint(): Boolean =
    tag(retrofit2.Invocation::class.java)?.method()?.isAnnotationPresent(PublicEndpoint::class.java) == true
