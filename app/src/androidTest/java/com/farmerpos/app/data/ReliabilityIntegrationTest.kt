package com.farmerpos.app.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.repository.SqliteCatalogRepository
import com.farmerpos.app.data.repository.SqliteOrderRepository
import com.farmerpos.app.domain.model.*
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.reliability.DatabaseMaintenance
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.*
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ReliabilityIntegrationTest {
    private lateinit var context: Context
    private lateinit var name: String
    private lateinit var safety: File
    private lateinit var db: FarmerPosDatabase
    private lateinit var maintenance: DatabaseMaintenance
    private lateinit var orders: SqliteOrderRepository
    private lateinit var catalog: SqliteCatalogRepository
    private val item = MenuItem("item", "cat", "Caffè", Money(150))

    @Before fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        name = "phase8-${UUID.randomUUID()}.db"
        safety = File(context.cacheDir, "$name.fpos")
        db = FarmerPosDatabase(context, name)
        maintenance = DatabaseMaintenance(context, db, safety)
        orders = SqliteOrderRepository(db); catalog = SqliteCatalogRepository(db)
        catalog.saveCategory(Category("cat", "Bevande")); catalog.saveMenuItem(item)
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(name); safety.delete() }
    private fun backup(): ByteArray = ByteArrayOutputStream().also { maintenance.exportBackup(it) }.toByteArray()
    private fun restore(bytes: ByteArray) = maintenance.restore(ByteArrayInputStream(bytes))
    private fun order(id: String, table: Int) = Order(id, table).withItem(item, 2)

    @Test fun restoresOpenClosedCancelledCatalogAndSignature() {
        orders.save(order("closed", 1)); orders.finish("closed", OrderStatus.CLOSED)
        orders.save(order("cancelled", 1)); orders.finish("cancelled", OrderStatus.CANCELLED)
        orders.save(order("open", 1)); orders.recordPrintSignature("open", "a".repeat(64))
        val saved = backup()
        catalog.saveMenuItem(item.copy(price = Money(200)))
        orders.save(order("extra", 2))
        restore(saved)
        assertEquals(item, catalog.getMenuItems().single())
        assertEquals("open", orders.findOpen(1)?.order?.id)
        assertNull(orders.findOpen(2))
        assertEquals(setOf(OrderStatus.CLOSED, OrderStatus.CANCELLED), orders.archive(30, 0).map { it.status }.toSet())
        assertEquals("a".repeat(64), orders.lastPrintSignature("open"))
        assertEquals(Money(300), BillCalculator.calculateTotal(requireNotNull(orders.findById("closed"))))
        val previous = ByteArrayOutputStream().also { maintenance.exportSafety(it) }.toByteArray()
        restore(previous)
        assertNotNull(orders.findOpen(2))
        assertEquals(Money(200), catalog.getMenuItems().single().price)
    }
    @Test fun corruptedBackupDoesNotChangeLiveDataOrSafety() {
        val data = backup().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
        orders.save(order("live", 1))
        try { restore(data); fail("Corrupt backup accepted") } catch (_: IllegalArgumentException) { }
        assertNotNull(orders.findOpen(1)); assertFalse(safety.exists())
    }
    @Test fun failedRestoreRollsBackAllTables() {
        orders.save(order("reject", 1))
        val incoming = backup()
        orders.finish("reject", OrderStatus.CANCELLED)
        // Delete through SQL only in this isolated test fixture.
        db.writableDatabase.delete("orders", "id = ?", arrayOf("reject"))
        orders.save(order("live", 2)); catalog.saveMenuItem(item.copy(price = Money(200)))
        db.writableDatabase.execSQL("CREATE TRIGGER reject_restore BEFORE INSERT ON orders WHEN NEW.id='reject' BEGIN SELECT RAISE(ABORT, 'Injected'); END")
        try { restore(incoming); fail("Expected injected failure") } catch (_: android.database.sqlite.SQLiteConstraintException) { }
        assertEquals("live", orders.findOpen(2)?.order?.id)
        assertNull(orders.findOpen(1)); assertEquals(Money(200), catalog.getMenuItems().single().price)
        assertTrue(safety.isFile)
    }
    @Test fun exportsCsvIncludingCancelledAndEmptyOrders() {
        orders.save(order("one", 1)); orders.finish("one", OrderStatus.CANCELLED)
        orders.save(Order("empty", 2))
        val text = ByteArrayOutputStream().also { maintenance.exportCsv(it) }.toString("UTF-8")
        assertTrue(text.contains("CANCELLED")); assertTrue(text.contains("Caffè"))
        assertTrue(text.contains("3,00")); assertTrue(text.contains("empty"))
    }
    @Test fun stressArchiveAndMeasureRealSaveTimes() {
        val start = SystemClock.elapsedRealtime()
        val handle = db.writableDatabase
        handle.beginTransaction()
        try {
            repeat(300) { i ->
                val record = order("history-$i", 1).withItem(item.copy(price = Money(200)))
                    .withItem(item.copy(price = Money(250))).withItem(item.copy(price = Money(300)))
                    .withItem(item.copy(price = Money(350)))
                orders.save(record); orders.finish(record.id, OrderStatus.CLOSED)
            }
            handle.setTransactionSuccessful()
        } finally { handle.endTransaction() }
        Log.i("FarmerPOSBench", "seed_300_ms=${SystemClock.elapsedRealtime() - start}")
        val ids = mutableSetOf<String>()
        val archiveStart = SystemClock.elapsedRealtime()
        repeat(10) { page ->
            val records = orders.archive(30, page * 30)
            assertEquals(30, records.size)
            records.forEach { assertEquals(5, it.order.items.size); assertTrue(ids.add(it.order.id)) }
        }
        assertEquals(300, ids.size)
        Log.i("FarmerPOSBench", "archive_300_ms=${SystemClock.elapsedRealtime() - archiveStart}")
        var live = order("live", 1); orders.save(live)
        val samples = (1..30).map { i ->
            live = live.withQuantity(0, i)
            val t = SystemClock.elapsedRealtime(); orders.save(live); SystemClock.elapsedRealtime() - t
        }.sorted()
        Log.i("FarmerPOSBench", "save_n=30 save_p95_ms=${samples[28]} save_max_ms=${samples.last()}")
        assertEquals(30, orders.findOpen(1)?.order?.items?.single()?.quantity)
        val data = backup(); restore(data)
        assertEquals(30, orders.findOpen(1)?.order?.items?.single()?.quantity)
        assertEquals(30, orders.archive(30, 270).size)
    }
    @Test fun customizedRowsAndDiscountSurviveArchiveAndBackup() {
        val original = Order("custom", 21).withItem(item, 2)
            .withEditedItem(0, Money(100), "No zucchero")
            .withFreeItem("Fuori menu", Money(700), "Senza sale")
            .withDiscount(Money(150))
        orders.save(original)
        assertEquals(original.items, requireNotNull(orders.findById(original.id)).items)
        assertEquals(Money(800), BillCalculator.calculateTotal(requireNotNull(orders.findById(original.id))))
        orders.finish(original.id, OrderStatus.CLOSED)
        val data = backup()
        catalog.saveMenuItem(item.copy(price = Money(200)))
        restore(data)
        val restored = orders.archive(30, 0).single().order
        assertEquals(original.items, restored.items)
        assertEquals(original.discount, restored.discount)
        assertEquals(Money(800), BillCalculator.calculateTotal(restored))
        val csv = ByteArrayOutputStream().also { maintenance.exportCsv(it) }.toString("UTF-8")
        assertTrue(csv.contains("No zucchero")); assertTrue(csv.contains("Fuori menu"))
        assertTrue(csv.contains("order_discount_eur_once"))
        val rows = csv.lineSequence().filter { it.contains("\"custom\"") }.toList()
        assertEquals(3, rows.size)
        assertTrue(rows.first().endsWith(";\"1,50\""))
        assertTrue(rows.drop(1).all { it.endsWith(";\"\"") })
    }
    @Test fun rejectedDiscountLeavesPreviouslySavedOrderIntact() {
        val original = order("discount", 1).withDiscount(Money(100))
        orders.save(original)
        try { orders.save(original.withDiscount(Money(301))); fail("Invalid discount accepted") }
        catch (_: IllegalArgumentException) { }
        val restored = requireNotNull(orders.findById(original.id))
        assertEquals(original.discount, restored.discount)
        assertEquals(original.items, restored.items)
    }
}
