package com.mkmehmood.everydaykeys.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileReader
import java.io.Reader
import java.io.StringReader
import java.security.MessageDigest
import java.util.UUID

/** Small clips live in Room. Anything above INLINE_MAX chars is written to a file and only referenced. */
class ClipRepo(ctx: Context) {
    private val dao = AppDb.get(ctx).clips()
    private val dir = File(ctx.filesDir, "clips").apply { mkdirs() }

    companion object { const val INLINE_MAX = 20_000 }

    fun observe(q: String) = dao.observe(escapeLike(q.trim()))

    private fun escapeLike(q: String): String =
        q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    suspend fun add(text: String, pinned: Boolean = false): Clip? = withContext(Dispatchers.IO) {
        if (text.isEmpty()) return@withContext null
        val preview = text.take(200)
        val now = System.currentTimeMillis()
        if (text.length <= INLINE_MAX) {
            val existing = dao.findInline(text)
            if (existing != null) {
                val updated = existing.copy(createdAt = now, pinned = existing.pinned || pinned)
                dao.update(updated)
                updated
            } else {
                val clip = Clip(preview = preview, length = text.length, inlineText = text, pinned = pinned, createdAt = now)
                val id = dao.insert(clip)
                clip.copy(id = id)
            }
        } else {
            val hash = sha256(text)
            val existing = dao.findByHash(hash)
            if (existing != null) {
                val updated = existing.copy(createdAt = now, pinned = existing.pinned || pinned)
                dao.update(updated)
                return@withContext updated
            }
            val f = File(dir, UUID.randomUUID().toString() + ".txt")
            f.writeText(text)
            val clip = Clip(preview = preview, length = text.length, filePath = f.absolutePath, pinned = pinned, createdAt = now, hash = hash)
            val id = dao.insert(clip)
            clip.copy(id = id)
        }
    }

    private fun sha256(text: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        var i = 0
        while (i < text.length) {
            val e = minOf(i + 65_536, text.length)
            md.update(text.substring(i, e).toByteArray())
            i = e
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun text(c: Clip): String = withContext(Dispatchers.IO) {
        c.inlineText ?: c.filePath?.let { File(it) }?.takeIf { it.exists() }?.readText() ?: c.preview
    }

    suspend fun setPinned(c: Clip, pinned: Boolean) = withContext(Dispatchers.IO) { dao.update(c.copy(pinned = pinned)) }

    suspend fun delete(c: Clip) = withContext(Dispatchers.IO) {
        c.filePath?.let { File(it).delete() }
        dao.delete(c)
    }

    suspend fun clearUnpinned() = withContext(Dispatchers.IO) {
        dao.unpinned().forEach { c -> c.filePath?.let { File(it).delete() } }
        dao.clearUnpinned()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dir.listFiles()?.forEach { it.delete() }
        dao.clear()
    }

    suspend fun purgeOlderThanDays(days: Int) = withContext(Dispatchers.IO) {
        val limit = System.currentTimeMillis() - days * 86_400_000L
        dao.older(limit).forEach { c ->
            c.filePath?.let { File(it).delete() }
            dao.delete(c)
        }
    }

    fun usageBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L
}

fun Clip.open(): Reader {
    if (inlineText != null) return StringReader(inlineText)
    val f = filePath?.let { File(it) }
    return if (f != null && f.exists()) FileReader(f) else StringReader(preview)
}
