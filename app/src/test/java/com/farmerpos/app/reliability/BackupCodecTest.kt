package com.farmerpos.app.reliability

import org.junit.Assert.*
import org.junit.Test
import java.io.*

class BackupCodecTest {
    private val sample: Map<String, List<List<Any?>>> = mapOf(
        "categories" to listOf(listOf("cat", "Caffè", 0L)),
        "menu_items" to listOf(listOf("item", "cat", "Caffè", 150L, 1L)),
        "orders" to listOf(listOf("id", 1L, "OPEN", null, null, "a".repeat(64))),
        "order_items" to listOf(listOf("id", 0L, "item", "Caffè", 150L, 2L))
    )
    private fun encode(rows: Map<String, List<List<Any?>>> = sample): ByteArray = ByteArrayOutputStream().also { out ->
        BackupCodec.write(out, { rows[it.name].orEmpty().size }, { t, emit -> rows[t.name].orEmpty().forEach(emit) })
    }.toByteArray()
    private fun decode(bytes: ByteArray): Map<String, List<List<Any?>>> {
        val result = linkedMapOf<String, MutableList<List<Any?>>>()
        BackupCodec.read(ByteArrayInputStream(bytes)) { t, row -> result.getOrPut(t.name) { mutableListOf() }.add(row) }
        return result
    }
    private fun rejects(bytes: ByteArray) {
        try { decode(bytes); fail("Invalid backup accepted") } catch (_: IllegalArgumentException) { }
        catch (_: IOException) { } catch (_: IllegalStateException) { }
    }
    @Test fun roundTripPreservesAllTablesAndNullFields() { assertEquals(sample, decode(encode())) }
    @Test fun rejectsCorruptedChecksum() { rejects(encode().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }) }
    @Test fun rejectsTruncatedBackup() { val b = encode(); rejects(b.copyOf(b.size - 8)) }
    @Test fun rejectsTrailingBytes() { rejects(encode() + byteArrayOf(42)) }
    @Test fun rejectsUnsupportedSchema() { rejects(encode().apply { this[11] = 3 }) }
    @Test fun rejectsExcessiveRowCount() { rejects(encode().apply { this[12] = 0x7f }) }
    @Test(expected = IllegalArgumentException::class) fun rejectsInvalidLifecycle() {
        encode(sample + ("orders" to listOf(listOf("id", 1L, "CLOSED", null, null, null))))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsLineOverflow() {
        encode(sample + ("order_items" to listOf(listOf("id", 0L, "item", "Caffè", Long.MAX_VALUE, 2L))))
    }
    @Test(expected = IllegalArgumentException::class) fun enforcesStreamLimit() {
        copyBounded(ByteArrayInputStream(ByteArray(20)), ByteArrayOutputStream(), 19)
    }
}
