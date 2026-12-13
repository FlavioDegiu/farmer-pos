package com.farmerpos.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.repository.CatalogAdministration
import com.farmerpos.app.data.repository.SqliteCatalogRepository
import com.farmerpos.app.data.repository.SqliteOrderRepository
import com.farmerpos.app.domain.model.*
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.reliability.DatabaseMaintenance
import com.farmerpos.app.presentation.billing.TablePreferences
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CatalogAdministrationIntegrationTest {
    private lateinit var context: Context
    private lateinit var name: String
    private lateinit var db: FarmerPosDatabase
    private lateinit var catalog: SqliteCatalogRepository
    private lateinit var orders: SqliteOrderRepository
    private lateinit var admin: CatalogAdministration
    private val item = MenuItem("pasta", "primi", "Carbonara", Money(1200))
    private val other = MenuItem("water", "bevande", "Acqua", Money(250))

    @Before fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        name = "phase81-${UUID.randomUUID()}"
        db = FarmerPosDatabase(context, "$name.db")
        catalog = SqliteCatalogRepository(db)
        orders = SqliteOrderRepository(db)
        admin = CatalogAdministration(db)
        catalog.saveCategory(Category("primi", "Primi"))
        catalog.saveCategory(Category("bevande", "Bevande"))
        catalog.saveMenuItem(item)
        catalog.saveMenuItem(other)
    }
    @After fun cleanup() {
        db.close(); context.deleteDatabase("$name.db")
        context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
    }
    @Test fun deletesItemWithoutChangingOpenOrArchivedOrders() {
        val open = Order("open", 21).withItem(item, 2)
        val closed = Order("closed", 40).withItem(item)
        orders.save(open); orders.save(closed); orders.finish(closed.id, OrderStatus.CLOSED)
        admin.deleteItem(item.id)
        assertEquals(listOf(other), catalog.getMenuItems())
        assertEquals(open.items, orders.findOpen(21)?.order?.items)
        assertEquals(closed.items, orders.archive(30, 0).single().order.items)
        assertEquals(Money(2400), BillCalculator.calculateTotal(requireNotNull(orders.findById(open.id))))
    }
    @Test fun deletesCategoryAndAllItsItemsButNotOtherCategories() {
        val second = item.copy(id = "ravioli", name = "Ravioli", isAvailable = false)
        catalog.saveMenuItem(second)
        val order = Order("old", 5).withItem(item).withItem(second.copy(isAvailable = true))
        orders.save(order); orders.finish(order.id, OrderStatus.CANCELLED)
        admin.deleteCategory("primi")
        assertEquals(listOf("bevande"), catalog.getCategories().map { it.id })
        assertEquals(listOf(other), catalog.getMenuItems())
        assertEquals(order.items, orders.findById(order.id)?.items)
    }
    @Test fun rollsBackCategoryDeletionOnFailure() {
        db.writableDatabase.execSQL("""CREATE TRIGGER reject_category_delete BEFORE DELETE ON categories
            WHEN OLD.id = 'primi' BEGIN SELECT RAISE(ABORT, 'test failure'); END""")
        try { admin.deleteCategory("primi"); fail("Expected injected failure") }
        catch (_: SQLiteConstraintException) { }
        assertEquals(2, catalog.getCategories().size)
        assertEquals(item, catalog.getMenuItems("primi").single())
    }
    @Test fun tablePreferencesSurviveNewInstance() {
        val tables = TablePreferences(context, name)
        assertEquals((1..12).toList(), tables.load())
        tables.save(listOf(30, 4, 101))
        assertEquals(listOf(30, 4, 101), TablePreferences(context, name).load())
    }
    @Test fun backupRoundTripPreservesDeletedProductSnapshots() {
        val order = Order("old", 21).withItem(item, 2)
        orders.save(order); orders.finish(order.id, OrderStatus.CLOSED)
        admin.deleteCategory("primi")
        val safety = File.createTempFile("phase81-", ".fpos", context.cacheDir)
        try {
            val maintenance = DatabaseMaintenance(context, db, safety)
            val output = ByteArrayOutputStream()
            maintenance.exportBackup(output)
            catalog.saveCategory(Category("primi", "New category"))
            maintenance.restore(output.toByteArray().inputStream())
            assertEquals(listOf(other), catalog.getMenuItems())
            assertEquals(listOf("bevande"), catalog.getCategories().map { it.id })
            assertEquals(order.items, orders.findById(order.id)?.items)
        } finally { safety.delete() }
    }
}
