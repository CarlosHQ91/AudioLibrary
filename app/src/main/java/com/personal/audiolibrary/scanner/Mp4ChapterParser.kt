package com.personal.audiolibrary.scanner

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

data class EmbeddedChapter(
    val title: String,
    val startMs: Long,
    val durationMs: Long
)

/**
 * Lightweight parser for Nero-style `chpl` chapter boxes inside M4B/M4A/MP4 files.
 */
object Mp4ChapterParser {

    private val CONTAINER_BOXES = setOf("moov", "udta", "meta", "ilst")

    fun parseChapters(channel: FileChannel, totalDurationMs: Long): List<EmbeddedChapter> {
        val raw = findChplChapters(channel, 0L, channel.size())
        if (raw.isEmpty()) return emptyList()

        return raw.mapIndexed { index, (startMs, title) ->
            val nextStart = raw.getOrNull(index + 1)?.first ?: totalDurationMs
            val duration = (nextStart - startMs).coerceAtLeast(0L)
            EmbeddedChapter(
                title = title.ifBlank { "Capítulo ${index + 1}" },
                startMs = startMs,
                durationMs = duration
            )
        }
    }

    private fun findChplChapters(
        channel: FileChannel,
        start: Long,
        end: Long
    ): List<Pair<Long, String>> {
        var pos = start
        val header = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)

        while (pos + 8 <= end) {
            header.clear()
            if (channel.read(header, pos) < 8) break
            header.flip()

            var size = header.int.toLong() and 0xFFFFFFFFL
            val typeBytes = ByteArray(4)
            header.get(typeBytes)
            val type = String(typeBytes, Charsets.ISO_8859_1)

            var headerSize = 8L
            if (size == 1L) {
                val ext = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
                if (channel.read(ext, pos + 8) < 8) break
                ext.flip()
                size = ext.long
                headerSize = 16L
            } else if (size == 0L) {
                size = end - pos
            }

            if (size < headerSize || pos + size > end) break

            val payloadStart = pos + headerSize
            val payloadEnd = pos + size

            if (type == "chpl") {
                return readChplBox(channel, payloadStart, payloadEnd)
            }

            if (type in CONTAINER_BOXES) {
                // `meta` box has a 4-byte version/flags header before child boxes
                val childStart = if (type == "meta") payloadStart + 4L else payloadStart
                if (childStart < payloadEnd) {
                    val found = findChplChapters(channel, childStart, payloadEnd)
                    if (found.isNotEmpty()) return found
                }
            }

            pos += size
        }
        return emptyList()
    }

    private fun readChplBox(
        channel: FileChannel,
        start: Long,
        end: Long
    ): List<Pair<Long, String>> {
        val length = (end - start).toInt()
        if (length <= 9 || length > 2 * 1024 * 1024) return emptyList()

        val buf = ByteBuffer.allocate(length).order(ByteOrder.BIG_ENDIAN)
        channel.read(buf, start)
        buf.flip()

        // version (1) + flags (3) + reserved (4) + count (1)
        val version = buf.get().toInt() and 0xFF
        buf.position(buf.position() + 3) // flags
        if (version >= 1) {
            buf.position(buf.position() + 4) // reserved
        }
        val count = buf.get().toInt() and 0xFF

        val result = ArrayList<Pair<Long, String>>(count)
        repeat(count) {
            if (buf.remaining() < 9) return@repeat
            // Timestamp in 100-nanosecond units
            val timestamp100Ns = buf.long
            val startMs = timestamp100Ns / 10_000L
            val titleLen = buf.get().toInt() and 0xFF
            if (buf.remaining() < titleLen) return@repeat
            val titleBytes = ByteArray(titleLen)
            buf.get(titleBytes)
            val title = String(titleBytes, Charsets.UTF_8).trim()
            result.add(startMs to title)
        }
        return result.sortedBy { it.first }
    }
}
