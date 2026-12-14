package com.farmerpos.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.repository.SqliteOrderRepository
import com.farmerpos.app.data.repository.SqliteCatalogRepository
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class OrderLifecycleIntegrationTest {
    private lateinit var context: Context
    private lateinit var name: String
    private var helper: FarmerPosDatabase? = null
    private val item = MenuItem("item", "cat", "Carbonara", Money(1200))
    @Before fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        name = "phase7-${UUID.randomUUID()}.db"
    }
    @After fun cleanup() { helper?.close(); context.deleteDatabase(name) }
    private fun repository(): SqliteOrderRepository {
        helper = FarmerPosDatabase(context, name)
        return SqliteOrderRepository(requireNotNull(helper))
    }
    private fun order(id: String, table: Int) = Order(id, table).withItem(item, 2)
    @Test fun independentTablesRecoverAfterReopen() {
        val repo = repository()
        repo.save(order("one", 1)); repo.save(order("two", 2))
        helper?.close()
        val reopened = repository()
        assertEquals("one", reopened.findOpen(1)?.order?.id)
        assertEquals("two", reopened.findOpen(2)?.order?.id)
        assertEquals(2, reopened.openOrders().size)
    }
    @Test(expected = SQLiteConstraintException::class) fun prohibitsSecondOpenOrderOnSameTable() {
        val repo = repository(); repo.save(order("one", 1)); repo.save(order("two", 1))
    }
    @Test fun closesAndReusesTableWithoutChangingHistory() {
        val repo = repository(); val original = order("one", 1)
        repo.save(original); repo.finish(original.id, OrderStatus.CLOSED)
        assertNull(repo.findOpen(1))
        repo.save(order("two", 1))
        val archived = repo.archive(30, 0).single()
        assertEquals(OrderStatus.CLOSED, archived.status)
        assertNotNull(archived.createdAt); assertNotNull(archived.endedAt)
        assertEquals(original.items, archived.order.items)
        assertEquals("two", repo.findOpen(1)?.order?.id)
    }
    @Test fun cancellationPreservesHistoryAndRejectsChanges() {
        val repo = repository(); val original = order("one", 1)
        repo.save(original); repo.finish(original.id, OrderStatus.CANCELLED)
        try { repo.save(original.withQuantity(0, 3)); fail("Terminal order modified") }
        catch (_: IllegalStateException) { }
        try { repo.finish(original.id, OrderStatus.CLOSED); fail("Terminal order closed") }
        catch (_: IllegalStateException) { }
        assertEquals(OrderStatus.CANCELLED, repo.archive(30, 0).single().status)
        assertEquals(original.items, repo.findById(original.id)?.items)
    }
    @Test fun rejectsEmptyCloseButAllowsCancellation() {
        val repo = repository(); repo.save(Order("empty", 1))
        try { repo.finish("empty", OrderStatus.CLOSED); fail("Empty order closed") }
        catch (_: IllegalStateException) { }
        assertNotNull(repo.findOpen(1))
        repo.finish("empty", OrderStatus.CANCELLED)
        assertNull(repo.findOpen(1))
    }
    @Test fun archivePaginationDoesNotTruncateOrderItems() {
        val repo = repository()
        for (id in listOf("a", "b", "c")) {
            repo.save(order(id, 1).withItem(item.copy(price = Money(1500))))
            repo.finish(id, OrderStatus.CLOSED)
        }
        val first = repo.archive(2, 0); val second = repo.archive(2, 2)
        assertEquals(2, first.size); assertEquals(1, second.size)
        assertEquals(3, (first + second).map { it.order.id }.distinct().size)
        assertTrue((first + second).all { it.order.items.size == 2 })
    }
    @Test fun catalogChangesDoNotAlterArchivedOrder() {
        val repo = repository(); val catalog = SqliteCatalogRepository(requireNotNull(helper))
        catalog.saveCategory(Category("cat", "Primi")); catalog.saveMenuItem(item)
        repo.save(order("one", 1)); repo.finish("one", OrderStatus.CLOSED)
        catalog.saveMenuItem(item.copy(name = "Nuovo nome", price = Money(1500), isAvailable = false))
        val archived = repo.archive(30, 0).single().order
        assertEquals("Carbonara", archived.items.single().nameSnapshot)
        assertEquals(Money(2400), BillCalculator.calculateTotal(archived))
        assertFalse(catalog.getMenuItems().single().isAvailable)
    }
    @Test fun printAttemptsAreIndependentPerOrderAndSurviveReopen() {
        val repo = repository()
        repo.save(order("one", 1)); repo.save(order("two", 2))
        val firstSignature = "a".repeat(64); val secondSignature = "b".repeat(64)
        repo.recordPrintSignature("one", firstSignature)
        repo.recordPrintSignature("two", secondSignature)
        // Saving changes to an order must not clear its previous print marker.
        repo.save(order("one", 1).withQuantity(0, 3))
        helper?.close()
        val reopened = repository()
        assertEquals(firstSignature, reopened.lastPrintSignature("one"))
        assertEquals(secondSignature, reopened.lastPrintSignature("two"))
        reopened.finish("one", OrderStatus.CLOSED)
        try { reopened.recordPrintSignature("one", firstSignature); fail("Terminal order print recorded") }
        catch (_: IllegalStateException) { }
        reopened.save(order("three", 1))
        assertNull(reopened.lastPrintSignature("three"))
    }
    private fun createV1(duplicate: Boolean = false) {
        // Independent legacy fixture, matching the original four-table schema.
        val db = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        try {
            db.execSQL("CREATE TABLE categories (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, display_order INTEGER NOT NULL DEFAULT 0, CHECK(length(trim(name)) > 0), CHECK(display_order >= 0))")
            db.execSQL("CREATE TABLE menu_items (id TEXT NOT NULL PRIMARY KEY, category_id TEXT NOT NULL, name TEXT NOT NULL, price_cents INTEGER NOT NULL, is_available INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(category_id) REFERENCES categories(id) ON DELETE RESTRICT, CHECK(length(trim(name)) > 0), CHECK(price_cents >= 0), CHECK(is_available IN (0,1)))")
            db.execSQL("CREATE TABLE orders (id TEXT NOT NULL PRIMARY KEY, table_number INTEGER NOT NULL, CHECK(table_number > 0))")
            db.execSQL("CREATE TABLE order_items (order_id TEXT NOT NULL, position INTEGER NOT NULL, menu_item_id TEXT NOT NULL, name_snapshot TEXT NOT NULL, unit_price_cents INTEGER NOT NULL, quantity INTEGER NOT NULL, PRIMARY KEY(order_id, position), FOREIGN KEY(order_id) REFERENCES orders(id) ON DELETE CASCADE, CHECK(position >= 0), CHECK(length(trim(name_snapshot)) > 0), CHECK(unit_price_cents >= 0), CHECK(quantity > 0))")
            db.execSQL("CREATE INDEX idx_menu_items_category ON menu_items(category_id)")
            db.execSQL("CREATE INDEX idx_orders_table_number ON orders(table_number)")
            db.execSQL("INSERT INTO categories VALUES ('cat','Primi',0)")
            db.execSQL("INSERT INTO menu_items VALUES ('item','cat','Carbonara',1200,1)")
            db.execSQL("INSERT INTO orders VALUES ('phase5-draft-table-1',1)")
            db.execSQL("INSERT INTO order_items VALUES ('phase5-draft-table-1',0,'item','Carbonara',1200,2)")
            if (duplicate) db.execSQL("INSERT INTO orders VALUES ('duplicate',1)")
            db.version = 1
        } finally { db.close() }
    }
    @Test fun migrationPreservesLegacyDraftAndCatalog() {
        createV1()
        val repo = repository(); val restored = requireNotNull(repo.findOpen(1))
        assertEquals("phase5-draft-table-1", restored.order.id)
        assertEquals(Money(2400), BillCalculator.calculateTotal(restored.order))
        assertNull(restored.createdAt); assertNull(restored.endedAt)
        assertEquals(3, requireNotNull(helper).writableDatabase.version)
        assertEquals(item, SqliteCatalogRepository(requireNotNull(helper)).getMenuItems().single())
    }
    @Test fun duplicateLegacyTablesAbortMigrationWithoutDataLoss() {
        createV1(duplicate = true)
        try { repository().openOrders(); fail("Expected duplicate migration failure") }
        catch (_: SQLiteConstraintException) { }
        helper?.close(); helper = null
        val db = SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            assertEquals(1, db.version)
            db.rawQuery("SELECT count(*) FROM orders", null).use { it.moveToFirst(); assertEquals(2, it.getInt(0)) }
            db.rawQuery("PRAGMA table_info(orders)", null).use { c ->
                val columns = mutableListOf<String>()
                while (c.moveToNext()) columns.add(c.getString(1))
                assertFalse(columns.contains("status"))
            }
        } finally { db.close() }
    }
    @Test fun migrationFromV2PreservesExistingSignaturesAndAddsDefaults() {
        createV1()
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("ALTER TABLE orders ADD COLUMN status TEXT NOT NULL DEFAULT 'OPEN' CHECK(status IN ('OPEN','CLOSED','CANCELLED'))")
            db.execSQL("ALTER TABLE orders ADD COLUMN created_at INTEGER")
            db.execSQL("ALTER TABLE orders ADD COLUMN ended_at INTEGER")
            db.execSQL("ALTER TABLE orders ADD COLUMN last_print_signature TEXT")
            db.execSQL("CREATE UNIQUE INDEX idx_one_open_order ON orders(table_number) WHERE status = 'OPEN'")
            db.execSQL("CREATE INDEX idx_order_archive ON orders(status, ended_at)")
            db.execSQL("UPDATE orders SET last_print_signature = ?", arrayOf<Any>("a".repeat(64)))
            db.version = 2
        }
        val repo = repository(); val record = requireNotNull(repo.findOpen(1))
        assertEquals(Money.ZERO, record.order.discount)
        assertEquals("", record.order.items.single().note)
        assertFalse(record.order.items.single().customized)
        assertEquals("a".repeat(64), repo.lastPrintSignature(record.order.id))
        assertEquals(Money(2400), BillCalculator.calculateTotal(record.order))
        assertEquals(3, requireNotNull(helper).writableDatabase.version)
    }
}
