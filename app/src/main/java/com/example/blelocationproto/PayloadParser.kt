package com.example.blelocationproto

import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

object PayloadParser {
    // Fixed sizes
    private const val ID_SIZE = 6
    private const val INT_SIZE = 4
    private const val LONG_SIZE = 8
    private const val TOTAL_SIZE = ID_SIZE + INT_SIZE + INT_SIZE + LONG_SIZE // 22

    // Encode LocationData -> compact binary byte array (22 bytes)
    fun encodeBinary(loc: LocationData): ByteArray {
        val buf = ByteBuffer.allocate(TOTAL_SIZE)
        buf.order(ByteOrder.BIG_ENDIAN)
        // id: 6 ASCII bytes (pad with spaces)
        val idBytes = loc.id.toByteArray(Charsets.US_ASCII)
        val idBuff = ByteArray(ID_SIZE) { ' '.code.toByte() } // pad with spaces
        val copyLen = minOf(idBytes.size, ID_SIZE)
        System.arraycopy(idBytes, 0, idBuff, 0, copyLen)
        buf.put(idBuff)
        // lat, lon are already integers scaled by 1e5
        buf.putInt(loc.lat)
        buf.putInt(loc.lon)
        buf.putLong(loc.timestamp)
        return buf.array()
    }

    // Parse binary payload -> LocationData? returns null if invalid length
    fun parseBinary(bytes: ByteArray): LocationData? {
        try {
            if (bytes.size < TOTAL_SIZE) {
                Log.w("PayloadParser", "parseBinary: bytes too short ${bytes.size} < $TOTAL_SIZE")
                return null
            }
            val buf = ByteBuffer.wrap(bytes)
            buf.order(ByteOrder.BIG_ENDIAN)
            val idBytes = ByteArray(ID_SIZE)
            buf.get(idBytes)
            val id = String(idBytes, Charsets.US_ASCII).trim()
            val lat = buf.int // scaled by 1e5
            val lon = buf.int
            val ts = buf.long
            return LocationData(id, lat, lon, 0f, ts)
        } catch (e: Exception) {
            Log.e("PayloadParser", "parseBinary error ${e.localizedMessage}")
            return null
        }
    }

    // Small helper for debug: prints bytes as hex string
    fun toHex(bytes: ByteArray): String {
        return bytes.joinToString(separator = "") { "%02X".format(it) }
    }

    // Helper to pretty print decoded lat/lon
    fun latFromInt(latInt: Int): Double = latInt / 1e5
    fun lonFromInt(lonInt: Int): Double = lonInt / 1e5
}
