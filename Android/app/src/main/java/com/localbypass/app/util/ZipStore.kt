package com.localbypass.app.util

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/**
 * ZIP без сжатия (метод 0) с одним файлом внутри: та же логика, что в ПК-версии (core/zip.js).
 * Архив открывается обычными архиваторами и приложением на ПК.
 */
object ZipStore {
    private fun le(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
    private fun ByteBuffer.s(v: Int): ByteBuffer = putShort(v.toShort())

    /** Собирает ZIP с одним файлом name. */
    fun build(name: String, data: ByteArray): ByteArray {
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val crc = CRC32().apply { update(data) }.value.toInt()
        val out = ByteArrayOutputStream()

        val local = le(30)
        local.putInt(0x04034b50).s(20).s(0x0800).s(0).s(0).s(0x21)
        local.putInt(crc).putInt(data.size).putInt(data.size).s(nameBytes.size).s(0)
        out.write(local.array())
        out.write(nameBytes)
        out.write(data)

        val cdOffset = out.size()
        val cen = le(46)
        cen.putInt(0x02014b50).s(20).s(20).s(0x0800).s(0).s(0).s(0x21)
        cen.putInt(crc).putInt(data.size).putInt(data.size).s(nameBytes.size).s(0).s(0).s(0).s(0).putInt(0).putInt(0)
        out.write(cen.array())
        out.write(nameBytes)
        val cdSize = out.size() - cdOffset

        val eocd = le(22)
        eocd.putInt(0x06054b50).s(0).s(0).s(1).s(1).putInt(cdSize).putInt(cdOffset).s(0)
        out.write(eocd.array())
        return out.toByteArray()
    }

    /** Содержимое файла name из архива (только без сжатия). null, если файла нет. */
    fun read(bytes: ByteArray, name: String): ByteArray? {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var eocd = -1
        var i = bytes.size - 22
        while (i >= maxOf(0, bytes.size - 65557)) {
            if (buf.getInt(i) == 0x06054b50) { eocd = i; break }
            i--
        }
        if (eocd < 0) throw IllegalArgumentException("Это не ZIP-архив")
        val count = buf.getShort(eocd + 10).toInt() and 0xFFFF
        var p = buf.getInt(eocd + 16)
        repeat(count) {
            if (buf.getInt(p) != 0x02014b50) throw IllegalArgumentException("Повреждённый ZIP-архив")
            val method = buf.getShort(p + 10).toInt() and 0xFFFF
            val size = buf.getInt(p + 24)
            val nameLen = buf.getShort(p + 28).toInt() and 0xFFFF
            val extraLen = buf.getShort(p + 30).toInt() and 0xFFFF
            val commentLen = buf.getShort(p + 32).toInt() and 0xFFFF
            val localOffset = buf.getInt(p + 42)
            val entryName = String(bytes, p + 46, nameLen, Charsets.UTF_8)
            if (entryName == name) {
                if (method != 0) throw IllegalArgumentException("Сжатые архивы не поддерживаются")
                val ln = buf.getShort(localOffset + 26).toInt() and 0xFFFF
                val extraLocal = buf.getShort(localOffset + 28).toInt() and 0xFFFF
                val start = localOffset + 30 + ln + extraLocal
                return bytes.copyOfRange(start, start + size)
            }
            p += 46 + nameLen + extraLen + commentLen
        }
        return null
    }
}
