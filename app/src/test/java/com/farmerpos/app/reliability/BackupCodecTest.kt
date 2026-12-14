package com.farmerpos.app.reliability

import org.junit.Assert.*
import org.junit.Test
import java.io.*

class BackupCodecTest {
    private val sample: Map<String, List<List<Any?>>> = mapOf(
        "categories" to listOf(listOf("cat", "Caffè", 0L)),
        "menu_items" to listOf(listOf("item", "cat", "Caffè", 150L, 1L)),
        "orders" to listOf(listOf("id", 1L, "OPEN", null, null, "a".repeat(64), 100L)),
        "order_items" to listOf(listOf("id", 0L, "item", "Caffè", 150L, 2L, "No zucchero", 1L))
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
    @Test fun rejectsUnsupportedSchema() { rejects(encode().apply { this[11] = 4 }) }
    @Test fun rejectsExcessiveRowCount() { rejects(encode().apply { this[12] = 0x7f }) }
    @Test(expected = IllegalArgumentException::class) fun rejectsInvalidLifecycle() {
        encode(sample + ("orders" to listOf(listOf("id", 1L, "CLOSED", null, null, null, 0L))))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsLineOverflow() {
        encode(sample + ("order_items" to listOf(listOf("id", 0L, "item", "Caffè", Long.MAX_VALUE, 2L, "", 0L))))
    }
    @Test(expected = IllegalArgumentException::class) fun enforcesStreamLimit() {
        copyBounded(ByteArrayInputStream(ByteArray(20)), ByteArrayOutputStream(), 19)
    }
    @Test fun readsLegacyV1BackupWithSafeDefaults() {
        // Independent legacy writer, deliberately not using BackupCodec.write.
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { d ->
            fun text(v: String) { val b = v.toByteArray(Charsets.UTF_8); d.writeInt(b.size); d.write(b) }
            d.writeInt(0x46504F53); d.writeInt(1); d.writeInt(2)
            d.writeInt(0); d.writeInt(0)
            d.writeInt(1); text("id"); d.writeLong(1); text("OPEN")
            d.writeByte(0); d.writeByte(0); d.writeByte(0)
            d.writeInt(1); text("id"); d.writeLong(0); text("old"); text("Carbonara"); d.writeLong(1200); d.writeLong(2)
        }
        val payload = bytes.toByteArray()
        val decoded = decode(payload + java.security.MessageDigest.getInstance("SHA-256").digest(payload))
        assertEquals(0L, decoded.getValue("orders").single()[6])
        assertEquals("", decoded.getValue("order_items").single()[6])
        assertEquals(0L, decoded.getValue("order_items").single()[7])
    }
}
