package ir.farsibazi.core

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** manifest.tsv: id, relative path, size, sha256, revision, priority (lower first). */
data class AudioEntry(
    val id: String, val path: String, val size: Long, val sha256: String,
    val revision: Int, val priority: Int,
) {
    val extension: String get() = path.substringAfterLast('.', "ogg")
}

fun parseManifest(text: String): List<AudioEntry> = text.lineSequence()
    .filter { it.isNotBlank() && !it.startsWith("#") }
    .map { line ->
        val c = line.split('\t')
        require(c.size == 6) { "Bad manifest line" }
        require(c[0].matches(Regex("[A-Za-z0-9_]+"))) { "Bad id" }
        require(!c[1].contains("..") && !c[1].startsWith("/") && !c[1].contains("://")) { "Bad path" }
        AudioEntry(c[0], c[1], c[2].toLong(), c[3], c[4].toInt(), c[5].toInt())
    }.toList()

data class DownloadProgress(val done: Int, val total: Int, val doneBytes: Long, val totalBytes: Long) {
    val percent: Int get() = if (total == 0) 0 else done * 100 / total
}

enum class DownloadResult { COMPLETE, RETRY, STOPPED }

/**
 * Permanent store of the downloaded audio. A file counts as installed only after its size and
 * SHA-256 matched and it was recorded in installed.tsv.
 */
class AudioStore(val dir: File) {
    /** Only one sync at a time, even if a replaced worker is still finishing. */
    private val syncLock = Any()
    private val index = File(dir, "installed.tsv")
    private val manifestFile = File(dir, "manifest.tsv")

    fun manifest(): List<AudioEntry> =
        if (manifestFile.exists()) runCatching { parseManifest(manifestFile.readText()) }.getOrDefault(emptyList())
        else emptyList()

    fun saveManifest(text: String) = writeAtomically(manifestFile, text)

    private fun installed(): MutableMap<String, String> =
        if (!index.exists()) mutableMapOf()
        else index.readLines().mapNotNull { l ->
            val c = l.split('\t'); if (c.size == 2) c[0] to c[1] else null
        }.toMap().toMutableMap()

    fun file(entry: AudioEntry) = File(dir, "${entry.id}.${entry.extension}")

    /** Playable file for an id, or null if it has not been downloaded. */
    fun find(id: String): File? =
        listOf("ogg", "wav", "mp3").map { File(dir, "$id.$it") }.firstOrNull { it.isFile && it.length() > 0 }

    private fun isInstalled(e: AudioEntry, map: Map<String, String>) =
        map[e.id] == "${e.sha256}:${e.revision}" && file(e).length() == e.size

    fun progress(entries: List<AudioEntry> = manifest()): DownloadProgress {
        val map = installed()
        val done = entries.filter { isInstalled(it, map) }
        return DownloadProgress(done.size, entries.size, done.sumOf { it.size }, entries.sumOf { it.size })
    }

    /** Deletes a file that turned out to be unreadable, so that it is fetched again. */
    fun invalidate(id: String) { find(id)?.delete() }

    fun deleteAll() { dir.listFiles()?.forEach { it.delete() } }

    private fun writeIndex(map: Map<String, String>) =
        writeAtomically(index, map.entries.joinToString("") { "${it.key}\t${it.value}\n" })

    private fun writeAtomically(target: File, text: String) {
        dir.mkdirs()
        val tmp = File(dir, target.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) { target.delete(); check(tmp.renameTo(target)) }
    }

    /**
     * Fetches the manifest and every missing or outdated file, in priority order.
     * [baseUrl] must end with '/'. Safe to call again after any interruption.
     */
    fun sync(
        baseUrl: String,
        isStopped: () -> Boolean = { false },
        onProgress: (DownloadProgress) -> Unit = {},
    ): DownloadResult = synchronized(syncLock) { syncLocked(baseUrl, isStopped, onProgress) }

    private fun syncLocked(
        baseUrl: String,
        isStopped: () -> Boolean,
        onProgress: (DownloadProgress) -> Unit,
    ): DownloadResult {
        dir.mkdirs()
        val entries = try {
            val text = String(fetch(baseUrl + "manifest.tsv"), Charsets.UTF_8)
            parseManifest(text).also { require(it.isNotEmpty()); saveManifest(text) }
        } catch (e: Exception) {
            manifest().ifEmpty { return DownloadResult.RETRY }
        }
        val map = installed()
        var done = 0
        var doneBytes = 0L
        val missing = mutableListOf<AudioEntry>()
        for (e in entries.sortedBy { it.priority }) {
            if (isInstalled(e, map)) { done++; doneBytes += e.size } else missing += e
        }
        val totalBytes = entries.sumOf { it.size }
        onProgress(DownloadProgress(done, entries.size, doneBytes, totalBytes))
        var failures = 0
        var consecutive = 0
        for (e in missing) {
            if (isStopped()) return DownloadResult.STOPPED
            val part = File(dir, "${e.id}.part")
            try {
                val bytes = fetch(baseUrl + e.path)
                if (bytes.size.toLong() != e.size || Sounds.sha256(bytes) != e.sha256)
                    throw IOException("Checksum mismatch for ${e.id}")
                part.writeBytes(bytes)
                val target = file(e)
                target.delete()
                if (!part.renameTo(target)) throw IOException("Cannot store ${e.id}")
                map[e.id] = "${e.sha256}:${e.revision}"
                writeIndex(map)
                done++; doneBytes += e.size; consecutive = 0
                onProgress(DownloadProgress(done, entries.size, doneBytes, totalBytes))
            } catch (ex: IOException) {
                part.delete()
                failures++
                // Many failures in a row means the connection is gone; wait for the next run.
                if (++consecutive >= 5) return DownloadResult.RETRY
            }
        }
        return if (failures == 0) DownloadResult.COMPLETE else DownloadResult.RETRY
    }

    private fun fetch(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }
}
