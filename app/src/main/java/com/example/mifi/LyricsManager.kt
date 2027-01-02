package com.example.mifi

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class LyricsResult(
    val isSynced: Boolean,
    val lines: List<LyricLine>,
)

object LyricsManager {

    suspend fun loadLyrics(
        context: Context,
        mediaItem: MediaItem?,
    ): LyricsResult? = withContext(Dispatchers.IO) {
        if (mediaItem == null) return@withContext null

        val extras = mediaItem.mediaMetadata.extras
        val dataPath = extras?.getString("dataPath")
        val title = mediaItem.mediaMetadata.title?.toString() ?: ""

        // 1. Intentar archivo de texto / .lrc externo en la carpeta del audio
        if (!dataPath.isNullOrEmpty()) {
            val audioFile = File(dataPath)
            val parentFolder = audioFile.parentFile

            val candidates = mutableListOf<File>()
            val lrcSameName = File(audioFile.parent, "${audioFile.nameWithoutExtension}.lrc")
            candidates.add(lrcSameName)

            val txtSameName = File(audioFile.parent, "${audioFile.nameWithoutExtension}.txt")
            candidates.add(txtSameName)

            if ((parentFolder != null) && (parentFolder.exists())) {
                parentFolder.listFiles()?.forEach { f ->
                    if ((f.extension.equals("lrc", ignoreCase = true) || f.extension.equals("txt", ignoreCase = true)) &&
                        !candidates.contains(f)
                    ) {
                        if (f.nameWithoutExtension.contains(title, ignoreCase = true) ||
                            title.contains(f.nameWithoutExtension, ignoreCase = true)
                        ) {
                            candidates.add(f)
                        }
                    }
                }
            }

            for (file in candidates) {
                if (file.exists() && file.canRead()) {
                    try {
                        val text = file.readText(Charsets.UTF_8)
                        val parsed = parseLrc(text)
                        if (parsed.lines.isNotEmpty()) {
                            return@withContext parsed
                        }
                    } catch (_: Exception) {
                        // Continue with other candidate files.
                    }
                }
            }
        }

        // 2. Extracción mediante MediaMetadataRetriever (clave 1000 usada por el sistema AOSP)
        val retriever = MediaMetadataRetriever()
        try {
            if (!dataPath.isNullOrEmpty() && File(dataPath).exists()) {
                retriever.setDataSource(dataPath)
            } else {
                val songId = mediaItem.mediaId.toLongOrNull()
                if (songId != null) {
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId,
                    )
                    retriever.setDataSource(context, uri)
                } else {
                    val uri = mediaItem.localConfiguration?.uri
                    uri?.let { retriever.setDataSource(context, it) }
                }
            }

            val rawLyrics = retriever.extractMetadata(1000) // KEY_LYRICS en AOSP
            if (!rawLyrics.isNullOrBlank()) {
                val cleaned = cleanEmbeddedLyrics(rawLyrics)
                val parsed = parseLrc(cleaned)
                if (parsed.lines.isNotEmpty()) {
                    return@withContext parsed
                }
            }
        } catch (_: Exception) {
            // Continuar con el lector directo si retriever falla
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Ignore retriever cleanup failures.
            }
        }

        // 3. Lector directo de metadatos incrustados (ID3v2 USLT, Vorbis LYRICS, MP4 ©lyr)
        if (!dataPath.isNullOrEmpty()) {
            val audioFile = File(dataPath)
            val embeddedText = extractEmbeddedLyricsFromFile(audioFile)
            if (!embeddedText.isNullOrBlank()) {
                val cleaned = cleanEmbeddedLyrics(embeddedText)
                val parsed = parseLrc(cleaned)
                if (parsed.lines.isNotEmpty()) {
                    return@withContext parsed
                }
            }
        }

        null
    }

    private fun extractEmbeddedLyricsFromFile(file: File): String? {
        if (!file.exists() || !file.canRead()) return null
        val bytes = try {
            file.inputStream().use { stream ->
                val maxRead = minOf(file.length().toInt(), 512 * 1024)
                val buf = ByteArray(maxRead)
                var read = 0
                while (read < buf.size) {
                    val r = stream.read(buf, read, buf.size - read)
                    if (r <= 0) break
                    read += r
                }
                if (read < buf.size) buf.copyOf(read) else buf
            }
        } catch (_: Exception) {
            return null
        }

        val id3Lyrics = extractId3Uslt(bytes)
        if (!id3Lyrics.isNullOrBlank()) return id3Lyrics

        val vorbisLyrics = extractVorbisLyrics(bytes)
        if (!vorbisLyrics.isNullOrBlank()) return vorbisLyrics

        val mp4Lyrics = extractMp4Lyrics(bytes)
        if (!mp4Lyrics.isNullOrBlank()) return mp4Lyrics

        return null
    }

    private fun extractId3Uslt(bytes: ByteArray): String? {
        val usltMarker = "USLT".toByteArray(Charsets.US_ASCII)
        val idx = indexOfBytes(bytes, usltMarker)
        if ((idx != -1) && ((idx + 10) < bytes.size)) {
            val size = ((bytes[idx + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[idx + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[idx + 6].toInt() and 0xFF) shl 8) or
                    (bytes[idx + 7].toInt() and 0xFF)
            val frameDataStart = idx + 10
            val frameDataEnd = minOf(bytes.size, frameDataStart + size)
            if (frameDataStart < frameDataEnd) {
                val frameBytes = bytes.copyOfRange(frameDataStart, frameDataEnd)
                return parseUsltFrameBytes(frameBytes)
            }
        }
        return null
    }

    private fun parseUsltFrameBytes(bytes: ByteArray): String? {
        if (bytes.size < 4) return null
        val encoding = bytes[0].toInt() and 0xFF
        var pos = 4
        val charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        if ((encoding == 1) || (encoding == 2)) {
            while (((pos + 1) < bytes.size) && !((bytes[pos] == 0.toByte()) && (bytes[pos + 1] == 0.toByte()))) {
                pos += 2
            }
            pos += 2
        } else {
            while ((pos < bytes.size) && (bytes[pos] != 0.toByte())) {
                pos++
            }
            pos++
        }
        if (pos < bytes.size) {
            return String(bytes, pos, bytes.size - pos, charset).trim()
        }
        return null
    }

    private fun extractVorbisLyrics(bytes: ByteArray): String? {
        val keys = listOf("SYNCEDLYRICS=", "UNSYNCEDLYRICS=", "LYRICS=")
        val nl = '\n'.code.toByte()
        val cr = '\r'.code.toByte()
        val tab = '\t'.code.toByte()

        for (key in keys) {
            val keyBytes = key.toByteArray(Charsets.US_ASCII)
            var pos = 0
            while (pos < (bytes.size - keyBytes.size)) {
                val idx = indexOfBytes(bytes, keyBytes, pos)
                if (idx == -1) break
                val start = idx + keyBytes.size
                var end = start
                while ((end < bytes.size) && ((bytes[end] >= 0x20.toByte()) || (bytes[end] == nl) || (bytes[end] == cr) || (bytes[end] == tab))) {
                    end++
                }
                if (end > start) {
                    val lyricsStr = String(bytes, start, end - start, Charsets.UTF_8).trim()
                    if (lyricsStr.isNotEmpty()) return lyricsStr
                }
                pos = idx + 1
            }
        }
        return null
    }

    private fun extractMp4Lyrics(bytes: ByteArray): String? {
        val lyrMarker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        val idx = indexOfBytes(bytes, lyrMarker)
        if ((idx != -1) && ((idx + 8) < bytes.size)) {
            val dataMarker = "data".toByteArray(Charsets.US_ASCII)
            val dataIdx = indexOfBytes(bytes, dataMarker, idx)
            if ((dataIdx != -1) && ((dataIdx + 16) < bytes.size)) {
                val start = dataIdx + 12
                var end = start
                while ((end < bytes.size) && (bytes[end] != 0.toByte())) {
                    end++
                }
                if (end > start) {
                    return String(bytes, start, end - start, Charsets.UTF_8).trim()
                }
            }
        }
        return null
    }

    private fun indexOfBytes(source: ByteArray, target: ByteArray, startOffset: Int = 0): Int {
        if (target.isEmpty() || (startOffset < 0) || (startOffset >= source.size)) return -1
        val max = source.size - target.size
        for (i in startOffset..max) {
            var match = true
            for (j in target.indices) {
                if (source[i + j] != target[j]) {
                    match = false
                    break
                }
            }
            if (match) return i
        }
        return -1
    }

    private fun cleanEmbeddedLyrics(raw: String): String {
        var text = raw.trim()
        if ((text.length > 4) && text.substring(0, 3).all { it.isLetter() } &&
            ((text[3] == '\n') || (text[3] == '\r') || (text[3] == '\u0000') || (text[3] == ' '))
        ) {
            text = text.substring(4).trim()
        }
        return text
    }

    fun parseLrc(content: String): LyricsResult {
        val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{2,3}))?]""")
        val inlineTimestampRegex = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{2,3}))?>""")
        val prefixRegex = Regex("""^[a-zA-Z0-9]+:\s*""")

        val lines = mutableListOf<LyricLine>()
        var isSynced = false
        var globalOffsetMs = 0L

        content.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("[offset:", ignoreCase = true)) {
                val offsetStr = trimmed.substringAfter(":").removeSuffix("]").trim()
                globalOffsetMs = offsetStr.toLongOrNull() ?: 0L
                return@forEach
            }
            if (trimmed.startsWith("[ar:", ignoreCase = true) ||
                trimmed.startsWith("[ti:", ignoreCase = true) ||
                trimmed.startsWith("[al:", ignoreCase = true) ||
                trimmed.startsWith("[by:", ignoreCase = true) ||
                trimmed.startsWith("[re:", ignoreCase = true) ||
                trimmed.startsWith("[ve:", ignoreCase = true)
            ) {
                return@forEach
            }

            val squareMatches = timestampRegex.findAll(trimmed).toList()
            if (squareMatches.isNotEmpty()) {
                isSynced = true
                var cleanText = trimmed.replace(timestampRegex, "")
                cleanText = inlineTimestampRegex.replace(cleanText, "")
                cleanText = prefixRegex.replace(cleanText, "").trim()

                for (match in squareMatches) {
                    val min = match.groupValues[1].toLongOrNull() ?: 0L
                    val sec = match.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = match.groupValues[3]
                    val frac = when (fracStr.length) {
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10
                        3 -> fracStr.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    val timeMs = (min * 60_000L) + (sec * 1_000L) + frac + globalOffsetMs
                    lines.add(LyricLine(timeMs.coerceAtLeast(0L), cleanText))
                }
            } else {
                val inlineMatches = inlineTimestampRegex.findAll(trimmed).toList()
                if (inlineMatches.isNotEmpty()) {
                    isSynced = true
                    val firstMatch = inlineMatches.first()
                    val min = firstMatch.groupValues[1].toLongOrNull() ?: 0L
                    val sec = firstMatch.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = firstMatch.groupValues[3]
                    val frac = when (fracStr.length) {
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10
                        3 -> fracStr.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    val timeMs = (min * 60_000L) + (sec * 1_000L) + frac + globalOffsetMs

                    var cleanText = inlineTimestampRegex.replace(trimmed, "")
                    cleanText = prefixRegex.replace(cleanText, "").trim()

                    lines.add(LyricLine(timeMs.coerceAtLeast(0L), cleanText))
                } else if (trimmed.isNotEmpty() && !trimmed.startsWith("[")) {
                    lines.add(LyricLine(0L, trimmed))
                }
            }
        }

        val sorted = if (isSynced) lines.sortedBy(LyricLine::timeMs) else lines
        return LyricsResult(isSynced = isSynced, lines = sorted)
    }
}
