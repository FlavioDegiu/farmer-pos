package com.farmerpos.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.repository.SqliteCatalogRepository
import com.farmerpos.app.data.repository.SqliteOrderRepository
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DatabaseIntegrationTest {

    private lateinit var context: Context

    private lateinit var databaseName: String

    private lateinit var database: FarmerPosDatabase

    private lateinit var catalog:
            SqliteCatalogRepository

    private lateinit var orders:
            SqliteOrderRepository

    private val category = Category(
        id = "cat-001",
        name = "Primi",
        displayOrder = 0
    )

    private val carbonara = MenuItem(
        id = "item-001",
        categoryId = "cat-001",
        name = "Carbonara",
        price = Money(1200)
    )

    @Before
    fun setUp() {

        context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        databaseName =
            "test-${UUID.randomUUID()}.db"

        openDatabase()
    }

    @After
    fun tearDown() {

        database.close()

        context.deleteDatabase(databaseName)
    }

    private fun openDatabase() {

        database = FarmerPosDatabase(
            context,
            databaseName
        )

        catalog = SqliteCatalogRepository(database)

        orders = SqliteOrderRepository(database)
    }

    @Test
    fun savesAndLoadsCatalog() {

        catalog.saveCategory(category)
        catalog.saveMenuItem(carbonara)

        assertEquals(
            listOf(category),
            catalog.getCategories()
        )

        assertEquals(
            listOf(carbonara),
            catalog.getMenuItems(category.id)
        )
    }

    @Test(expected = SQLiteConstraintException::class)
    fun rejectsMissingCategory() {

        catalog.saveMenuItem(carbonara)
    }

    @Test
    fun restoresOrderAfterReopeningDatabase() {

        val order = Order("order-001", 5)
            .withItem(carbonara, 3)

        orders.save(order)

        database.close()

        openDatabase()

        val restored = requireNotNull(
            orders.findById(order.id)
        )

        assertEquals(order.id, restored.id)

        assertEquals(
            order.tableNumber,
            restored.tableNumber
        )

        assertEquals(
            order.items,
            restored.items
        )

        assertEquals(
            Money(3600),
            BillCalculator.calculateTotal(restored)
        )
    }

    @Test
    fun preservesHistoricalPrices() {

        catalog.saveCategory(category)

        catalog.saveMenuItem(carbonara)

        val order = Order("order-001", 5)
            .withItem(carbonara, 2)

        orders.save(order)

        val updatedItem = carbonara.copy(
            name = "Carbonara speciale",
            price = Money(1500)
        )

        catalog.saveMenuItem(updatedItem)

        val restored = requireNotNull(
            orders.findById(order.id)
        )

        assertEquals(
            "Carbonara",
            restored.items[0].nameSnapshot
        )

        assertEquals(
            Money(1200),
            restored.items[0].unitPrice
        )

        assertEquals(
            Money(2400),
            BillCalculator.calculateTotal(restored)
        )

        assertEquals(
            updatedItem,
            catalog.getMenuItems(category.id).single()
        )
    }

    @Test
    fun replacesPreviousOrderItems() {

        val order = Order("order-001", 5)
            .withItem(carbonara, 2)
            .withItem(
                carbonara.copy(price = Money(1500))
            )

        orders.save(order)

        val updated = order
            .withoutItem(0)
            .withQuantity(0, 3)

        orders.save(updated)

        val restored = requireNotNull(
            orders.findById(order.id)
        )

        assertEquals(1, restored.items.size)

        assertEquals(3, restored.items[0].quantity)

        assertEquals(
            Money(4500),
            BillCalculator.calculateTotal(restored)
        )
    }

    @Test
    fun handlesEmptyAndMissingOrders() {

        orders.save(Order("order-001", 5))

        val restored = requireNotNull(
            orders.findById("order-001")
        )

        assertTrue(restored.items.isEmpty())

        assertNull(
            orders.findById("missing-order")
        )
    }

    @Test
    fun loadsMultipleOrders() {

        orders.save(
            Order("order-001", 5)
                .withItem(carbonara)
        )

        orders.save(
            Order("order-002", 8)
                .withItem(carbonara, 2)
        )

        val restored = orders.findAll()

        assertEquals(2, restored.size)

        assertEquals(
            listOf(5, 8),
            restored.map { it.tableNumber }
        )
    }

    @Test
    fun rollsBackFailedSave() {

        val original = Order("order-001", 5)
            .withItem(carbonara, 2)

        orders.save(original)

        // Inject a controlled database failure.
        database.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_test_quantity
            BEFORE INSERT ON order_items
            WHEN NEW.quantity = 99
            BEGIN
                SELECT RAISE(
                    ABORT,
                    'Injected test failure'
                );
            END
            """.trimIndent()
        )

        val updated = original.withQuantity(0, 99)

        try {

            orders.save(updated)

            fail("Expected database write failure")

        } catch (expected: SQLiteConstraintException) {

            // The failure is intentional.
        }

        val restored = requireNotNull(
            orders.findById(original.id)
        )

        assertEquals(
            original.items,
            restored.items
        )

        assertEquals(
            Money(2400),
            BillCalculator.calculateTotal(restored)
        )
    }
}
