package com.farmerpos.app.reliability

import java.io.*
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

// Logical schema v3, format v2. No SQL or executable content in the backup.
internal enum class Field { TEXT, INTEGER, NULL_TEXT, NULL_INTEGER }
internal data class BackupTable(val name: String, val columns: List<String>, val fields: List<Field>)
internal object BackupCodec {
    private const val MAGIC = 0x46504F53 // FPOS
    private const val FORMAT = 2
    private const val SCHEMA = 3
    private const val MAX_TEXT = 65536
    const val MAX_BYTES = 128L * 1024 * 1024
    const val MAX_ROWS = 500000
    private val T = Field.TEXT
    private val I = Field.INTEGER
    private val NT = Field.NULL_TEXT
    private val NI = Field.NULL_INTEGER
    val tables = listOf(
        BackupTable("categories", listOf("id", "name", "display_order"), listOf(T,T,I)),
        BackupTable("menu_items", listOf("id", "category_id", "name", "price_cents", "is_available"), listOf(T,T,T,I,I)),
        BackupTable("orders", listOf("id", "table_number", "status", "created_at", "ended_at", "last_print_signature", "discount_cents"), listOf(T,I,T,NI,NI,NT,I)),
        BackupTable("order_items", listOf("order_id", "position", "menu_item_id", "name_snapshot", "unit_price_cents", "quantity", "note", "customized"), listOf(T,I,T,T,I,I,T,I))
    )

    // Caller owns streams. Row producers and consumers run synchronously.
    fun write(output: OutputStream, count: (BackupTable) -> Int,
              rows: (BackupTable, (List<Any?>) -> Unit) -> Unit) {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashed = DigestOutputStream(output, digest)
        val data = DataOutputStream(hashed)
        data.writeInt(MAGIC); data.writeInt(FORMAT); data.writeInt(SCHEMA)
        for (table in tables) {
            val expected = count(table)
            require(expected in 0..MAX_ROWS) { "Backup row limit exceeded" }
            data.writeInt(expected)
            var written = 0
            rows(table) { row ->
                require(written < expected)
                validate(table, row)
                table.fields.forEachIndexed { index, field -> writeField(data, field, row[index]) }
                written++
            }
            check(written == expected) { "Backup row count changed" }
        }
        hashed.on(false)
        data.write(digest.digest())
        data.flush()
    }

    fun read(input: InputStream, consume: (BackupTable, List<Any?>) -> Unit) {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashed = DigestInputStream(input, digest)
        val data = DataInputStream(hashed)
        require(data.readInt() == MAGIC) { "Invalid backup magic" }
        val format = data.readInt(); val schema = data.readInt()
        val legacy = format == 1 && schema == 2
        require(legacy || (format == FORMAT && schema == SCHEMA)) { "Unsupported backup format or schema" }
        for (table in tables) {
            val count = data.readInt()
            require(count in 0..MAX_ROWS) { "Invalid backup row count" }
            repeat(count) {
                val row = when {
                    legacy && table.name == "orders" -> table.fields.dropLast(1).map { readField(data, it) } + 0L
                    legacy && table.name == "order_items" -> table.fields.dropLast(2).map { readField(data, it) } + listOf("", 0L)
                    else -> table.fields.map { readField(data, it) }
                }
                validate(table, row)
                consume(table, row)
            }
        }
        hashed.on(false)
        val expected = ByteArray(32)
        data.readFully(expected)
        require(MessageDigest.isEqual(expected, digest.digest())) { "Backup checksum mismatch" }
        require(data.read() == -1) { "Unexpected trailing data" }
    }

    private fun writeField(out: DataOutputStream, field: Field, value: Any?) {
        if (field == NT || field == NI) {
            out.writeByte(if (value == null) 0 else 1)
            if (value == null) return
        }
        if (field == T || field == NT) {
            val bytes = (value as String).toByteArray(Charsets.UTF_8)
            require(bytes.size <= MAX_TEXT)
            out.writeInt(bytes.size); out.write(bytes)
        } else out.writeLong(value as Long)
    }

    private fun readField(input: DataInputStream, field: Field): Any? {
        if (field == NT || field == NI) {
            when (input.readUnsignedByte()) { 0 -> return null; 1 -> Unit; else -> error("Invalid null marker") }
        }
        if (field == I || field == NI) return input.readLong()
        val length = input.readInt()
        require(length in 0..MAX_TEXT)
        val bytes = ByteArray(length); input.readFully(bytes)
        return Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
    }

    private fun validate(table: BackupTable, row: List<Any?>) {
        require(row.size == table.fields.size)
        fun text(i: Int) = (row[i] as String).also { require(it.isNotBlank()) }
        fun number(i: Int) = row[i] as Long
        fun int(i: Int, minimum: Long) { require(number(i) in minimum..Int.MAX_VALUE.toLong()) }
        when (table.name) {
            "categories" -> { text(0); text(1); int(2, 0) }
            "menu_items" -> { text(0); text(1); text(2); require(number(3) >= 0); require(number(4) in 0L..1L) }
            "orders" -> {
                text(0); int(1, 1)
                val status = text(2); require(status in listOf("OPEN", "CLOSED", "CANCELLED"))
                val created = row[3] as Long?; val ended = row[4] as Long?
                require(created == null || created >= 0)
                require(if (status == "OPEN") ended == null else ended != null && ended >= 0)
                val signature = row[5] as String?
                require(signature == null || Regex("[0-9a-f]{64}").matches(signature))
                require(number(6) >= 0)
            }
            "order_items" -> {
                text(0); int(1, 0); text(2); text(3); int(5, 1)
                require(number(4) >= 0 && number(4) <= Long.MAX_VALUE / number(5))
                val note = row[6] as String
                require(note.length <= 240 && note.none { it.isISOControl() })
                require(number(7) in 0L..1L && (note.isEmpty() || number(7) == 1L))
            }
            else -> error("Unknown table")
        }
    }
}
