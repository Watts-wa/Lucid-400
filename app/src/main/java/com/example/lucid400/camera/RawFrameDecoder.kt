package com.example.lucid400.camera

import android.media.Image
import java.nio.ByteBuffer

data class DecodedRawFrame(
    val width: Int,
    val height: Int,
    val samples: ShortArray,
    val encodingNote: String,
)

/**
 * Converts the RAW plane of a Camera2 still into an unpacked array of unsigned 16-bit samples.
 *
 * Handles the documented 16-bit RAW_SENSOR container, MIPI packed RAW10 and RAW12, and the
 * (non-standard but seen on some OEM HALs) case where RAW_SENSOR actually delivers packed RAW10.
 */
object RawFrameDecoder {

    fun decode(image: Image, expected: RawFormat): DecodedRawFrame {
        val w = image.width
        val h = image.height
        require(w > 0 && h > 0) { "RAW 图像尺寸无效：${w}×$h" }
        val plane = image.planes.firstOrNull() ?: error("RAW 图像没有像素平面")
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val samples = ShortArray(w * h)

        var encodingNote: String = expected.label
        when (expected) {
            RawFormat.RAW_SENSOR -> {
                val packed10Row = packed10RowBytes(w)
                val packed12Row = packed12RowBytes(w)
                when {
                    rowStride >= w * 2 && buffer.limit() >= h * rowStride - (rowStride - w * 2) -> {
                        decode16(buffer, rowStride, samples, w, h)
                        encodingNote = "RAW_SENSOR 16-bit container"
                    }
                    rowStride >= packed10Row && buffer.limit() >= h * rowStride - (rowStride - packed10Row) -> {
                        // OnePlus / some ColorOS HALs return packed RAW10 in a stream reported as RAW_SENSOR.
                        decodePacked10(buffer, rowStride, samples, w, h)
                        encodingNote = "RAW_SENSOR reported, packed RAW10 payload (HAL quirk handled)"
                    }
                    rowStride >= packed12Row && buffer.limit() >= h * rowStride - (rowStride - packed12Row) -> {
                        decodePacked12(buffer, rowStride, samples, w, h)
                        encodingNote = "RAW_SENSOR reported, packed RAW12 payload (HAL quirk handled)"
                    }
                    else -> error("RAW_SENSOR 缓冲区布局不受支持：rowStride=$rowStride, limit=${buffer.limit()}, ${w}×$h")
                }
            }
            RawFormat.RAW10 -> {
                decodePacked10(buffer, rowStride, samples, w, h)
                encodingNote = "MIPI RAW10 packed (5 bytes / 4 pixels)"
            }
            RawFormat.RAW12 -> {
                decodePacked12(buffer, rowStride, samples, w, h)
                encodingNote = "MIPI RAW12 packed (3 bytes / 2 pixels)"
            }
        }
        return DecodedRawFrame(w, h, samples, encodingNote)
    }

    private fun decode16(buffer: ByteBuffer, rowStride: Int, out: ShortArray, w: Int, h: Int) {
        val limit = buffer.limit()
        for (row in 0 until h) {
            val rowStart = row * rowStride
            val outRow = row * w
            for (col in 0 until w) {
                val i = rowStart + col * 2
                if (i + 1 >= limit) error("RAW_SENSOR 数据在 row=$row col=$col 处截断")
                val lo = buffer.get(i).toInt() and 0xFF
                val hi = buffer.get(i + 1).toInt() and 0xFF
                out[outRow + col] = (lo or (hi shl 8)).toShort()
            }
        }
    }

    private fun decodePacked10(buffer: ByteBuffer, rowStride: Int, out: ShortArray, w: Int, h: Int) {
        val limit = buffer.limit()
        val bytesNeeded = packed10RowBytes(w)
        require(rowStride >= bytesNeeded) { "RAW10 rowStride $rowStride 小于所需 $bytesNeeded" }
        for (row in 0 until h) {
            val rowStart = row * rowStride
            val outRow = row * w
            var col = 0
            var pos = rowStart
            while (col + 4 <= w) {
                if (pos + 4 >= limit) error("RAW10 数据在 row=$row col=$col 处截断")
                val b0 = buffer.get(pos).toInt() and 0xFF
                val b1 = buffer.get(pos + 1).toInt() and 0xFF
                val b2 = buffer.get(pos + 2).toInt() and 0xFF
                val b3 = buffer.get(pos + 3).toInt() and 0xFF
                val b4 = buffer.get(pos + 4).toInt() and 0xFF
                out[outRow + col] = (((b0 shl 2) or ((b4 ushr 6) and 3)) and 0x3FF).toShort()
                out[outRow + col + 1] = (((b1 shl 2) or ((b4 ushr 4) and 3)) and 0x3FF).toShort()
                out[outRow + col + 2] = (((b2 shl 2) or ((b4 ushr 2) and 3)) and 0x3FF).toShort()
                out[outRow + col + 3] = (((b3 shl 2) or (b4 and 3)) and 0x3FF).toShort()
                col += 4
                pos += 5
            }
            if (col < w) {
                // Width is normally a multiple of 4; handle a partial group defensively.
                if (pos + 4 < limit) {
                    val b0 = buffer.get(pos).toInt() and 0xFF
                    val b1 = buffer.get(pos + 1).toInt() and 0xFF
                    val b2 = buffer.get(pos + 2).toInt() and 0xFF
                    val b3 = buffer.get(pos + 3).toInt() and 0xFF
                    val b4 = buffer.get(pos + 4).toInt() and 0xFF
                    val pixels = intArrayOf(
                        ((b0 shl 2) or ((b4 ushr 6) and 3)) and 0x3FF,
                        ((b1 shl 2) or ((b4 ushr 4) and 3)) and 0x3FF,
                        ((b2 shl 2) or ((b4 ushr 2) and 3)) and 0x3FF,
                        ((b3 shl 2) or (b4 and 3)) and 0x3FF,
                    )
                    var i = 0
                    while (col < w) {
                        out[outRow + col] = pixels[i++].toShort()
                        col++
                    }
                } else error("RAW10 尾部数据不足 row=$row")
            }
        }
    }

    private fun decodePacked12(buffer: ByteBuffer, rowStride: Int, out: ShortArray, w: Int, h: Int) {
        val limit = buffer.limit()
        val bytesNeeded = packed12RowBytes(w)
        require(rowStride >= bytesNeeded) { "RAW12 rowStride $rowStride 小于所需 $bytesNeeded" }
        for (row in 0 until h) {
            val rowStart = row * rowStride
            val outRow = row * w
            var col = 0
            var pos = rowStart
            while (col + 2 <= w) {
                if (pos + 2 >= limit) error("RAW12 数据在 row=$row col=$col 处截断")
                val b0 = buffer.get(pos).toInt() and 0xFF
                val b1 = buffer.get(pos + 1).toInt() and 0xFF
                val b2 = buffer.get(pos + 2).toInt() and 0xFF
                out[outRow + col] = (((b0 shl 4) or ((b2 ushr 4) and 0xF)) and 0xFFF).toShort()
                out[outRow + col + 1] = (((b1 shl 4) or (b2 and 0xF)) and 0xFFF).toShort()
                col += 2
                pos += 3
            }
            if (col < w) {
                if (pos + 1 < limit) {
                    out[outRow + col] = ((buffer.get(pos).toInt() and 0xFF) shl 4).toShort()
                } else error("RAW12 尾部数据不足 row=$row")
            }
        }
    }

    private fun packed10RowBytes(w: Int): Int = (w + 3) / 4 * 5
    private fun packed12RowBytes(w: Int): Int = (w + 1) / 2 * 3
}
