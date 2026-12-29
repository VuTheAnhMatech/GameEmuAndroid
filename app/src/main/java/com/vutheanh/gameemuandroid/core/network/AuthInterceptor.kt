package com.vutheanh.gameemuandroid.core.network

import java.io.IOException
import java.security.GeneralSecurityException
import okhttp3.Authenticator
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

private fun HttpUrl.sameOrigin(other: HttpUrl) =
    scheme == other.scheme && host == other.host && port == other.port

private fun Request.authorized(session: Session) = newBuilder()
    .tag(Session::class.java, session)
    .header("Authorization", "Bearer ${session.tokens.accessToken}")
    .build()

internal class AuthInterceptor(
    private val origin: HttpUrl,
    private val sessions: SessionManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.isPublicEndpoint()) {
            return chain.proceed(request.newBuilder().removeHeader("Authorization").build())
        }
        if (!request.url.sameOrigin(origin)) return chain.proceed(request)
        val session = sessions.snapshot()
        return chain.proceed(if (session == null) request else request.authorized(session))
    }
}

internal class AuthAuthenticator(
    private val origin: HttpUrl,
    private val coordinator: AuthRefreshCoordinator
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        if (!request.url.sameOrigin(origin) || request.isPublicEndpoint()) return null
        if (response.priorResponse != null || request.body?.isOneShot() == true) return null
        val stale = request.tag(Session::class.java) ?: return null
        val updated = try {
            coordinator.refresh(stale)
        } catch (_: IOException) {
            null
        } catch (_: com.squareup.moshi.JsonDataException) {
            null
        } catch (_: GeneralSecurityException) {
            null
        }
        return updated?.let(request::authorized)
    }
}
