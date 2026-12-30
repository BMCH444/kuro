package tachiyomi.domain.source.model

import java.security.MessageDigest

private const val NOVEL_PREFIX = 0x4E6F76L
private const val PLUGIN_BITS = 40

/**
 * The source id of a novel plugin. Its first 24 bits are the same for every novel, so an entry is known to be one
 * even after its plugin is removed.
 */
fun novelSourceId(pluginId: String): Long {
    val hash = MessageDigest.getInstance("MD5")
        .digest(pluginId.toByteArray())
        .take(PLUGIN_BITS / 8)
        .fold(0L) { acc, byte -> (acc shl 8) or (byte.toLong() and 0xFF) }
    return (NOVEL_PREFIX shl PLUGIN_BITS) or hash
}

fun isNovelSource(sourceId: Long): Boolean = sourceId ushr PLUGIN_BITS == NOVEL_PREFIX
