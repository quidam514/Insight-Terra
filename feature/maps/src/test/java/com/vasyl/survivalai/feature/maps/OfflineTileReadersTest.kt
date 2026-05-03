package com.vasyl.survivalai.feature.maps

import android.database.sqlite.SQLiteDatabase
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfflineTileReadersTest {

    @Test
    fun `mbtiles reader returns tms stored tile for xyz request`() {
        val archive = File.createTempFile("reader", ".mbtiles").apply { delete() }
        val expected = byteArrayOf(1, 2, 3, 4)
        createMbtiles(
            file = archive,
            z = 1,
            x = 0,
            tmsY = 1,
            bytes = expected,
        )

        MbtilesTileReader(archive).use { reader ->
            val tile = reader.tile(1, 0, 0)

            assertNotNull(tile)
            assertArrayEquals(expected, tile!!.bytes)
            assertEquals("application/x-protobuf", tile.mediaType)
        }
        archive.delete()
    }

    @Test
    fun `pmtiles reader returns root directory tile`() {
        val expected = byteArrayOf(9, 8, 7)
        val archive = File.createTempFile("reader", ".pmtiles").apply {
            writeBytes(minimalPmtilesWithTile(expected))
        }

        PmtilesTileReader(archive).use { reader ->
            val tile = reader.tile(0, 0, 0)

            assertNotNull(tile)
            assertArrayEquals(expected, tile!!.bytes)
            assertEquals("application/x-protobuf", tile.mediaType)
            assertNull(reader.tile(1, 0, 0))
        }
        archive.delete()
    }

    private fun createMbtiles(
        file: File,
        z: Int,
        x: Int,
        tmsY: Int,
        bytes: ByteArray,
    ) {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")
            db.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            db.execSQL("INSERT INTO metadata (name, value) VALUES ('format', 'pbf')")
            db.execSQL(
                "INSERT INTO tiles (zoom_level, tile_column, tile_row, tile_data) VALUES (?, ?, ?, ?)",
                arrayOf(z, x, tmsY, bytes),
            )
        }
    }

    private fun minimalPmtilesWithTile(tileBytes: ByteArray): ByteArray {
        val directory = encodeDirectory(
            tileId = 0,
            runLength = 1,
            length = tileBytes.size,
            offset = 0,
        )
        val header = ByteArray(127)
        "PMTiles".toByteArray(Charsets.UTF_8).copyInto(header, 0)
        header[7] = 3
        header.writeLittleEndianLong(8, 127L)
        header.writeLittleEndianLong(16, directory.size.toLong())
        header.writeLittleEndianLong(56, 127L + directory.size.toLong())
        header.writeLittleEndianLong(64, tileBytes.size.toLong())
        header[97] = 1
        header[98] = 1
        header[99] = 1
        return header + directory + tileBytes
    }

    private fun encodeDirectory(
        tileId: Long,
        runLength: Long,
        length: Int,
        offset: Long,
    ): ByteArray = buildList {
        addAll(encodeVarint(1L))
        addAll(encodeVarint(tileId))
        addAll(encodeVarint(runLength))
        addAll(encodeVarint(length.toLong()))
        addAll(encodeVarint(offset + 1))
    }.toByteArray()

    private fun encodeVarint(value: Long): List<Byte> {
        var remaining = value
        val bytes = mutableListOf<Byte>()
        while (remaining >= 0x80) {
            bytes += (((remaining and 0x7F) or 0x80).toByte())
            remaining = remaining ushr 7
        }
        bytes += remaining.toByte()
        return bytes
    }

    private fun ByteArray.writeLittleEndianLong(offset: Int, value: Long) {
        ByteBuffer.wrap(this, offset, Long.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putLong(value)
    }
}

@RunWith(RobolectricTestRunner::class)
class OfflineArchiveTileProviderTest {

    @Test
    fun `provider serves registered reserved host tile`() {
        val archive = File.createTempFile("provider", ".mbtiles").apply { delete() }
        val expected = byteArrayOf(4, 5, 6)
        SQLiteDatabase.openOrCreateDatabase(archive, null).use { db ->
            db.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")
            db.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            db.execSQL("INSERT INTO metadata (name, value) VALUES ('format', 'pbf')")
            db.execSQL(
                "INSERT INTO tiles (zoom_level, tile_column, tile_row, tile_data) VALUES (0, 0, 0, ?)",
                arrayOf(expected),
            )
        }
        OfflineArchiveTileProvider.register(
            MapPackRuntime(
                packId = "provider-pack",
                displayName = "Provider pack",
                version = "1",
                storagePath = archive.absolutePath,
                archivePath = archive.absolutePath,
                archiveTileTemplate = "https://insight-offline.local/tiles/provider-pack/{z}/{x}/{y}",
                stylePath = null,
                tileSourceType = MapTileSourceType.MBTILES,
                bounds = null,
                center = null,
                minZoom = null,
                maxZoom = null,
                isInstalled = true,
                isActive = true,
                isRenderable = true,
                validationErrors = emptyList(),
            ),
        )

        val response = OfflineArchiveTileProvider.client
            .newCall(okhttp3.Request.Builder().url("https://insight-offline.local/tiles/provider-pack/0/0/0").build())
            .execute()

        assertEquals(200, response.code)
        assertArrayEquals(expected, response.body!!.bytes())
        response.close()
        OfflineArchiveTileProvider.clear()
        archive.delete()
    }
}
