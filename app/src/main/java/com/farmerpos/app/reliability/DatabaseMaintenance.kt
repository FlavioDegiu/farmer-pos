package com.farmerpos.app.reliability

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.system.Os
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.local.inTransaction
import java.io.*

// Only use on BillingRuntime.executor. No raw database-file replacement.
class DatabaseMaintenance(context: Context, private val database: FarmerPosDatabase,
                                   private val safety: File = File(context.applicationContext.filesDir, "pre-restore.fpos")) {
    private val context = context.applicationContext

    fun exportBackup(output: OutputStream) {
        // Stage in private storage: no document-provider I/O while holding a DB transaction.
        withTemp { file ->
            writeBackup(file)
            file.inputStream().buffered().use { copyBounded(it, output, BackupCodec.MAX_BYTES) }
        }
    }

    fun exportSafety(output: OutputStream) {
        check(safety.isFile) { "No pre-restore backup exists" }
        safety.inputStream().buffered().use { copyBounded(it, output, BackupCodec.MAX_BYTES) }
    }

    fun restore(input: InputStream) {
        withTemp { staged ->
            staged.outputStream().buffered().use { copyBounded(input, it, BackupCodec.MAX_BYTES) }
            // Validate format and checksum before creating safety copy or touching live rows.
            staged.inputStream().buffered().use { BackupCodec.read(it) { _, _ -> } }
            withTemp(requireNotNull(safety.parentFile)) { temporary ->
                writeBackup(temporary)
                // Same filesystem, atomic replacement of the previous safety copy.
                Os.rename(temporary.absolutePath, safety.absolutePath)
            }
            database.writableDatabase.inTransaction {
                // Dependency order matters for foreign keys.
                BackupCodec.tables.asReversed().forEach { delete(it.name, null, null) }
                staged.inputStream().buffered().use { stream ->
                    BackupCodec.read(stream) { table, row ->
                        val values = ContentValues()
                        table.columns.forEachIndexed { index, column ->
                            when (val value = row[index]) {
                                null -> values.putNull(column)
                                is Long -> values.put(column, value)
                                is String -> values.put(column, value)
                                else -> error("Invalid value type")
                            }
                        }
                        insertOrThrow(table.name, null, values)
                    }
                }
                validateDatabase(this)
            }
        }
    }

    private fun writeBackup(file: File) {
        FileOutputStream(file).use { raw ->
            val buffered = BufferedOutputStream(raw)
            database.writableDatabase.inTransaction {
                validateDatabase(this)
                BackupCodec.write(BoundedOutput(buffered, BackupCodec.MAX_BYTES), count = { table ->
                    val count = DatabaseUtils.queryNumEntries(this, table.name)
                    require(count in 0L..BackupCodec.MAX_ROWS.toLong())
                    count.toInt()
                }, rows = { table, emit ->
                    rawQuery("SELECT ${table.columns.joinToString(",")} FROM ${table.name}", null).use { cursor ->
                        while (cursor.moveToNext()) {
                            emit(table.fields.mapIndexed { i, field ->
                                if (cursor.isNull(i)) {
                                    check(field == Field.NULL_TEXT || field == Field.NULL_INTEGER)
                                    null
                                } else if (field == Field.TEXT || field == Field.NULL_TEXT) {
                                    check(cursor.getType(i) == Cursor.FIELD_TYPE_STRING)
                                    cursor.getString(i)
                                } else {
                                    check(cursor.getType(i) == Cursor.FIELD_TYPE_INTEGER)
                                    cursor.getLong(i)
                                }
                            })
                        }
                    }
                })
            }
            buffered.flush()
            raw.fd.sync()
        }
    }

    private fun validateDatabase(db: SQLiteDatabase) {
        db.rawQuery("PRAGMA foreign_key_check", null).use { check(!it.moveToFirst()) { "Invalid foreign keys" } }
        db.rawQuery("PRAGMA integrity_check", null).use {
            check(it.moveToFirst() && it.getString(0) == "ok" && !it.moveToNext()) { "Database integrity check failed" }
        }
        // Validate full order totals (not merely each line) without retaining all orders in RAM.
        db.rawQuery("SELECT o.id, i.position, i.unit_price_cents, i.quantity, o.discount_cents FROM orders o LEFT JOIN order_items i ON o.id=i.order_id ORDER BY o.id, i.position", null).use { c ->
            var id: String? = null; var total = 0L; var position = 0L; var discount = 0L
            while (c.moveToNext()) {
                if (id != c.getString(0)) {
                    check(discount in 0L..total) { "Invalid discount" }
                    id = c.getString(0); total = 0; position = 0; discount = c.getLong(4)
                }
                if (c.isNull(1)) continue
                check(c.getLong(1) == position++) { "Invalid line position" }
                val price = c.getLong(2); val quantity = c.getLong(3)
                check(quantity in 1L..Int.MAX_VALUE.toLong() && price >= 0 && price <= Long.MAX_VALUE / quantity)
                val line = price * quantity
                check(line <= Long.MAX_VALUE - total) { "Order total overflow" }
                total += line
            }
            check(discount in 0L..total) { "Invalid discount" }
        }
        db.rawQuery("SELECT 1 FROM orders o WHERE o.status = 'CLOSED' AND NOT EXISTS (SELECT 1 FROM order_items i WHERE i.order_id=o.id) LIMIT 1", null).use {
            check(!it.moveToFirst()) { "Closed order is empty" }
        }
    }

    fun exportCsv(output: OutputStream) {
        withTemp { file ->
            file.outputStream().buffered().use { stream ->
                val writer = OutputStreamWriter(BoundedOutput(stream, BackupCodec.MAX_BYTES), Charsets.UTF_8)
                writer.write("\uFEFF")
                writer.write(CsvRows.row(listOf("order_id", "table", "status", "created_at_epoch_ms", "ended_at_epoch_ms", "item", "quantity", "unit_price_eur", "line_total_eur", "note", "customized", "order_discount_eur_once")))
                database.writableDatabase.inTransaction {
                    rawQuery("""SELECT o.id, o.table_number, o.status, o.created_at, o.ended_at,
                        i.name_snapshot, i.quantity, i.unit_price_cents, i.note, i.customized, o.discount_cents
                        FROM orders o LEFT JOIN order_items i ON o.id=i.order_id
                        ORDER BY o.id, i.position""", null).use { c ->
                        var previousId: String? = null
                        while (c.moveToNext()) {
                            val first = previousId != c.getString(0)
                            previousId = c.getString(0)
                            val price = if (c.isNull(7)) null else c.getLong(7)
                            val quantity = if (c.isNull(6)) null else c.getLong(6)
                            val total = if (price == null || quantity == null) "" else {
                                check(quantity > 0 && price >= 0 && price <= Long.MAX_VALUE / quantity)
                                CsvRows.amount(price * quantity)
                            }
                            writer.write(CsvRows.row((0..6).map { if (c.isNull(it)) "" else c.getString(it) } +
                                listOf(price?.let { CsvRows.amount(it) } ?: "", total,
                                    if (c.isNull(8)) "" else c.getString(8),
                                    if (c.isNull(9)) "" else c.getString(9),
                                    if (first) CsvRows.amount(c.getLong(10)) else "")))
                        }
                    }
                }
                writer.flush()
            }
            file.inputStream().buffered().use { copyBounded(it, output, BackupCodec.MAX_BYTES) }
        }
    }

    private fun <T> withTemp(dir: File = context.cacheDir, block: (File) -> T): T {
        val file = File.createTempFile("farmerpos-", ".tmp", dir)
        try { return block(file) } finally { file.delete() }
    }
}
