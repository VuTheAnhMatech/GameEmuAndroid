package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.model.GameDownload
import com.vutheanh.gameemuandroid.domain.repository.BrowserRepository
import java.net.URI
import java.net.URLEncoder

internal class BrowseGames(private val repository: BrowserRepository) {
    val history = repository.history

    suspend fun visit(url: String, title: String?) {
        val host = webHost(url) ?: return
        if (url.length > 4096) return
        // Avoid persisting fragments and signed links in ordinary preferences.
        val address = URI(url)
        if (address.rawFragment != null || address.rawQuery?.let(sensitiveQuery::containsMatchIn) == true) return
        val label = title?.trim()?.take(140)?.takeIf { it.isNotEmpty() } ?: host
        repository.record(BrowserVisit(url, label, System.currentTimeMillis()))
    }

    suspend fun remove(url: String?) = repository.remove(url)
    suspend fun download(
        request: GameDownload,
        cookie: String?,
        progress: (Long, Long) -> Unit,
        importing: () -> Unit
    ) = repository.download(request, cookie, progress, importing)
}

private val sensitiveQuery = Regex("(?i)(token|password|secret|signature|session|auth|key|code|sig)=")
private val schemePrefix = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

internal fun webHost(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.rawUserInfo != null ||
        uri.port !in -1..65535 || uri.port == 0) return null
    return uri.host?.lowercase()?.takeIf { it.isNotBlank() }
}

internal fun browserDestination(text: String): String? {
    val input = text.trim()
    if (input.isBlank() || input.length > 4096 || input.any(Char::isISOControl)) return null
    val address = when {
        input.startsWith("https://", true) -> "https://" + input.substring(8)
        input.startsWith("http://", true) -> "https://" + input.substring(7)
        input.matches(Regex("[^/\\s:]+[.][^/\\s:]+:[0-9]+(/.*)?")) -> "https://$input"
        schemePrefix.containsMatchIn(input) || input.startsWith("//") -> return null
        !input.any(Char::isWhitespace) && '.' in input.substringBefore('/') -> "https://$input"
        else -> return "https://www.google.com/search?q=" + URLEncoder.encode(input, "UTF-8")
    }
    return address.replace(" ", "%20").takeIf { webHost(it) != null }
}
