package com.vasyl.survivalai.feature.maps

import android.database.sqlite.SQLiteDatabase
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.GZIPInputStream

internal data class OfflineTile(
    val bytes: ByteArray,
    val mediaType: String,
    val contentEncoding: String? = null,
)

internal interface OfflineTileReader : AutoCloseable {
    fun tile(z: Int, x: Int, y: Int): OfflineTile?
}

internal class MbtilesTileReader(
    private val archive: File,
) : OfflineTileReader {
    private val database: SQLiteDatabase = SQLiteDatabase.openDatabase(
        archive.absolutePath,
        null,
        SQLiteDatabase.OPEN_READONLY,
    )
    private val metadata: Map<String, String> by lazy { readMetadata() }
    private val format: String by lazy { metadata["format"].orEmpty().lowercase(Locale.US) }

    override fun tile(z: Int, x: Int, y: Int): OfflineTile? {
        if (z < 0 || x < 0 || y < 0) return null
        val tmsY = ((1 shl z) - 1 - y).takeIf { it >= 0 } ?: return null
        val bytes = queryTile(z, x, tmsY) ?: queryTile(z, x, y) ?: return null
        return OfflineTile(
            bytes = bytes,
            mediaType = tileMediaType(format, bytes),
            contentEncoding = tileContentEncoding(format, bytes),
        )
    }

    override fun close() {
        database.close()
    }

    private fun readMetadata(): Map<String, String> {
        if (!database.hasTable("metadata")) return emptyMap()
        return buildMap {
            database.rawQuery("SELECT name, value FROM metadata", emptyArray()).use { cursor ->
                while (cursor.moveToNext()) {
                    put(cursor.getString(0), cursor.getString(1))
                }
            }
        }
    }

    private fun queryTile(z: Int, x: Int, y: Int): ByteArray? {
        if (!database.hasTable("tiles")) return null
        database.rawQuery(
            "SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1",
            arrayOf(z.toString(), x.toString(), y.toString()),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getBlob(0)
            }
        }
        return null
    }
}

internal class PmtilesTileReader(
    private val archive: File,
) : OfflineTileReader {
    private val input = RandomAccessFile(archive, "r")
    private val header = readHeader()
    private val rootEntries by lazy {
        readDirectory(
            offset = header.rootDirectoryOffset,
            length = header.rootDirectoryLength,
        )
    }

    override fun tile(z: Int, x: Int, y: Int): OfflineTile? {
        if (z < 0 || x < 0 || y < 0) return null
        val tileId = zxyToTileId(z, x, y)
        val entry = findTileEntry(rootEntries, tileId)
            ?.resolveLeafEntry(tileId)
            ?: return null
        val tileOffset = header.tileDataOffset + entry.offset
        if (tileOffset < 0L || entry.length <= 0L || tileOffset + entry.length > archive.length()) {
            return null
        }
        input.seek(tileOffset)
        val bytes = ByteArray(entry.length.toInt())
        input.readFully(bytes)
        return OfflineTile(
            bytes = bytes.decompressTilePayload(header.tileCompression),
            mediaType = pmtilesTileMediaType(header.tileType, bytes),
            contentEncoding = null,
        )
    }

    override fun close() {
        input.close()
    }

    private fun PmtilesDirectoryEntry.resolveLeafEntry(tileId: Long): PmtilesDirectoryEntry? {
        if (runLength > 0L) return this
        val leafOffset = header.leafDirectoryOffset + offset
        val leafEntries = readDirectory(leafOffset, length)
        return findTileEntry(leafEntries, tileId)
    }

    private fun readHeader(): PmtilesHeader {
        val bytes = ByteArray(PMTILES_HEADER_BYTES)
        input.seek(0)
        input.readFully(bytes)
        val magic = bytes.copyOfRange(0, PMTILES_MAGIC.size).toString(Charsets.UTF_8)
        val version = bytes[PMTILES_MAGIC.size].toInt() and 0xFF
        require(magic == PMTILES_MAGIC_STRING && version == PMTILES_VERSION_3) {
            "PMTiles archive must use version 3."
        }
        return PmtilesHeader(
            rootDirectoryOffset = bytes.readLittleEndianLong(8),
            rootDirectoryLength = bytes.readLittleEndianLong(16),
            leafDirectoryOffset = bytes.readLittleEndianLong(40),
            tileDataOffset = bytes.readLittleEndianLong(56),
            internalCompression = bytes[97].toInt() and 0xFF,
            tileCompression = bytes[98].toInt() and 0xFF,
            tileType = bytes[99].toInt() and 0xFF,
        )
    }

    private fun readDirectory(offset: Long, length: Long): List<PmtilesDirectoryEntry> {
        if (offset < 0L || length <= 0L || length > MAX_DIRECTORY_BYTES || offset + length > archive.length()) {
            return emptyList()
        }
        input.seek(offset)
        val encoded = ByteArray(length.toInt())
        input.readFully(encoded)
        val decoded = encoded.decompressDirectoryPayload(header.internalCompression)
        val cursor = VarintCursor(decoded)
        val count = cursor.readVarint().toInt().takeIf { it > 0 && it <= MAX_DIRECTORY_ENTRIES } ?: return emptyList()
        val entries = MutableList(count) { PmtilesDirectoryEntry() }
        var lastTileId = 0L
        for (index in 0 until count) {
            lastTileId += cursor.readVarint()
            entries[index] = entries[index].copy(tileId = lastTileId)
        }
        for (index in 0 until count) {
            entries[index] = entries[index].copy(runLength = cursor.readVarint())
        }
        for (index in 0 until count) {
            entries[index] = entries[index].copy(length = cursor.readVarint())
        }
        var nextOffset = 0L
        for (index in 0 until count) {
            val encodedOffset = cursor.readVarint()
            val offsetValue = if (encodedOffset == 0L && index > 0) {
                nextOffset
            } else {
                encodedOffset - 1L
            }
            entries[index] = entries[index].copy(offset = offsetValue)
            nextOffset = offsetValue + entries[index].length
        }
        return entries
    }
}

internal fun createOfflineTileReader(
    archivePath: String,
    tileSourceType: MapTileSourceType,
): OfflineTileReader = when (tileSourceType) {
    MapTileSourceType.MBTILES -> MbtilesTileReader(File(archivePath))
    MapTileSourceType.PMTILES -> PmtilesTileReader(File(archivePath))
    else -> error("Unsupported offline archive tile source: $tileSourceType")
}

private fun findTileEntry(
    entries: List<PmtilesDirectoryEntry>,
    tileId: Long,
): PmtilesDirectoryEntry? = entries
    .filter { entry ->
        if (entry.runLength == 0L) {
            tileId >= entry.tileId
        } else {
            tileId >= entry.tileId && tileId < entry.tileId + entry.runLength
        }
    }
    .maxByOrNull(PmtilesDirectoryEntry::tileId)

private fun zxyToTileId(z: Int, x: Int, y: Int): Long {
    require(z in 0..MAX_PM_ZOOM)
    val n = 1 shl z
    require(x in 0 until n && y in 0 until n)
    val base = ((1L shl (2 * z)) - 1L) / 3L
    return base + hilbertDistance(n, x, y)
}

private fun hilbertDistance(n: Int, xValue: Int, yValue: Int): Long {
    var x = xValue
    var y = yValue
    var distance = 0L
    var scale = n / 2
    while (scale > 0) {
        val rx = if ((x and scale) > 0) 1 else 0
        val ry = if ((y and scale) > 0) 1 else 0
        distance += scale.toLong() * scale.toLong() * ((3 * rx) xor ry).toLong()
        if (ry == 0) {
            if (rx == 1) {
                x = n - 1 - x
                y = n - 1 - y
            }
            val swapped = x
            x = y
            y = swapped
        }
        scale /= 2
    }
    return distance
}

private fun SQLiteDatabase.hasTable(tableName: String): Boolean = rawQuery(
    "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
    arrayOf(tableName),
).use { cursor ->
    cursor.moveToFirst()
}

private fun tileMediaType(format: String, bytes: ByteArray): String = when {
    format.equals("png", ignoreCase = true) || bytes.startsWith(PNG_SIGNATURE) -> "image/png"
    format.equals("jpg", ignoreCase = true) ||
        format.equals("jpeg", ignoreCase = true) ||
        bytes.startsWith(JPEG_SIGNATURE) -> "image/jpeg"
    format.equals("webp", ignoreCase = true) -> "image/webp"
    else -> "application/x-protobuf"
}

private fun tileContentEncoding(format: String, bytes: ByteArray): String? =
    if (format.equals("pbf", ignoreCase = true) && bytes.startsWith(GZIP_SIGNATURE)) "gzip" else null

private fun pmtilesTileMediaType(tileType: Int, bytes: ByteArray): String = when (tileType) {
    PMTILES_TILE_TYPE_PNG -> "image/png"
    PMTILES_TILE_TYPE_JPEG -> "image/jpeg"
    PMTILES_TILE_TYPE_WEBP -> "image/webp"
    PMTILES_TILE_TYPE_AVIF -> "image/avif"
    else -> tileMediaType("pbf", bytes)
}

private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
    size >= prefix.size && prefix.indices.all { index -> this[index] == prefix[index] }

private fun ByteArray.decompressDirectoryPayload(compression: Int): ByteArray = when (compression) {
    PMTILES_COMPRESSION_NONE -> this
    PMTILES_COMPRESSION_GZIP -> GZIPInputStream(ByteArrayInputStream(this)).use { it.readBytes() }
    else -> this
}

private fun ByteArray.decompressTilePayload(compression: Int): ByteArray = when (compression) {
    PMTILES_COMPRESSION_GZIP -> GZIPInputStream(ByteArrayInputStream(this)).use { it.readBytes() }
    else -> this
}

private fun ByteArray.readLittleEndianLong(offset: Int): Long =
    ByteBuffer.wrap(this, offset, Long.SIZE_BYTES)
        .order(ByteOrder.LITTLE_ENDIAN)
        .long

private class VarintCursor(private val bytes: ByteArray) {
    private var position = 0

    fun readVarint(): Long {
        var shift = 0
        var result = 0L
        while (position < bytes.size) {
            val value = bytes[position++].toInt() and 0xFF
            result = result or ((value and 0x7F).toLong() shl shift)
            if ((value and 0x80) == 0) return result
            shift += 7
            require(shift <= 63) { "Varint is too large." }
        }
        error("Unexpected end of varint.")
    }
}

private data class PmtilesHeader(
    val rootDirectoryOffset: Long,
    val rootDirectoryLength: Long,
    val leafDirectoryOffset: Long,
    val tileDataOffset: Long,
    val internalCompression: Int,
    val tileCompression: Int,
    val tileType: Int,
)

private data class PmtilesDirectoryEntry(
    val tileId: Long = 0L,
    val offset: Long = 0L,
    val length: Long = 0L,
    val runLength: Long = 0L,
)

private const val PMTILES_MAGIC_STRING = "PMTiles"
private val PMTILES_MAGIC = PMTILES_MAGIC_STRING.toByteArray(Charsets.UTF_8)
private const val PMTILES_VERSION_3 = 3
private const val PMTILES_HEADER_BYTES = 127
private const val PMTILES_COMPRESSION_NONE = 1
private const val PMTILES_COMPRESSION_GZIP = 2
private const val PMTILES_TILE_TYPE_PNG = 2
private const val PMTILES_TILE_TYPE_JPEG = 3
private const val PMTILES_TILE_TYPE_WEBP = 4
private const val PMTILES_TILE_TYPE_AVIF = 5
private const val MAX_PM_ZOOM = 26
private const val MAX_DIRECTORY_BYTES = 16_384L
private const val MAX_DIRECTORY_ENTRIES = 100_000
private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
private val JPEG_SIGNATURE = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
private val GZIP_SIGNATURE = byteArrayOf(0x1F, 0x8B.toByte())
