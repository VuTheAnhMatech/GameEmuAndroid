package com.vutheanh.gameemuandroid.utils

import com.vutheanh.gameemuandroid.domain.model.isSkinFile
import com.vutheanh.gameemuandroid.domain.model.GameDownload
import com.vutheanh.gameemuandroid.domain.usecase.webHost
import com.vutheanh.gameemuandroid.core.model.Console
import java.net.URI
import java.net.URLDecoder

private val encodedName = Regex("""(?i)(?:^|;)\s*filename\*\s*=\s*UTF-8''([^;]+)""")
private val plainName = Regex("""(?i)(?:^|;)\s*filename\s*=\s*(?:"([^"]+)"|([^;]+))""")

internal fun isGameFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "")
    return isSkinFile(name) || ext.equals("zip", true) || Console.forExtension(ext) != null
}

internal fun downloadRequest(url: String, disposition: String?, size: Long): GameDownload? {
    if (webHost(url) == null) return null
    val header = disposition.orEmpty()
    val encoded = encodedName.find(header)?.groupValues?.get(1)
    val label = encoded?.let {
        runCatching { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }.getOrNull()
    } ?: plainName.find(header)?.let { it.groups[1]?.value ?: it.groups[2]?.value }
    val pathName = URI(url).path.orEmpty().substringAfterLast('/')
    val candidate = label?.trim()?.takeIf(::isGameFile) ?: pathName
    val name = candidate.substringAfterLast('/').substringAfterLast('\\')
        .filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
        .trim().takeLast(180)
    if (!isGameFile(name) || name.substringBeforeLast('.').isBlank()) return null
    return GameDownload(url, name, size)
}
