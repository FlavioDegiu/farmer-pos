package com.farmerpos.app.presentation.billing

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.net.Uri
import android.content.ActivityNotFoundException
import com.farmerpos.app.reliability.OperationMetrics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.farmerpos.app.MainActivity
import com.farmerpos.app.R
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.domain.model.OrderStatus
import com.farmerpos.app.printing.service.PrintAttemptStore
import com.farmerpos.app.printing.service.PrintOutcome
import com.farmerpos.app.printing.service.PrintTransmissionException
import com.farmerpos.app.printing.service.ReceiptPrintService
import com.farmerpos.app.printing.settings.PrinterPreferences

class BillingActivity : Activity() {
    private var snapshot: BillingSnapshot? = null
    private var selectedCategory: String? = null
    private var selectedTable = 0 // 0 means select the first configured table on cold start.
    private var busy = false
    private var needsReload = true
    private var pendingMaintenance: Pair<Int, Uri>? = null
    private lateinit var maintenanceButton: Button
    private lateinit var freeButton: Button
    private lateinit var discountButton: Button
    private lateinit var discountSummary: TextView

    private lateinit var tableTitle: TextView
    private lateinit var tablesButton: Button
    private lateinit var archiveButton: Button
    private lateinit var catalogButton: Button
    private lateinit var closeButton: Button
    private lateinit var cancelButton: Button
    private lateinit var categoryBar: LinearLayout
    private lateinit var status: TextView
    private lateinit var total: TextView
    private lateinit var menuEmpty: TextView
    private lateinit var orderEmpty: TextView
    private lateinit var seedButton: Button
    private lateinit var retryButton: Button
    private lateinit var diagnosticsButton: Button
    private lateinit var printerSettingsButton: Button
    private lateinit var printButton: Button
    private lateinit var menuAdapter: MenuAdapter
    private lateinit var orderAdapter: OrderAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_billing)
        selectedCategory = savedInstanceState?.getString("selected_category")
        selectedTable = savedInstanceState?.getInt("selected_table", 0) ?: 0
        freeButton = findViewById(R.id.billing_free_item)
        discountButton = findViewById(R.id.billing_discount)
        discountSummary = findViewById(R.id.billing_discount_summary)
        freeButton.setOnClickListener { showFreeItem() }
        discountButton.setOnClickListener { showDiscount() }
        maintenanceButton = findViewById(R.id.billing_maintenance)
        maintenanceButton.setOnClickListener { showMaintenance() }
        tableTitle = findViewById(R.id.billing_table_title)
        tablesButton = findViewById(R.id.billing_tables)
        archiveButton = findViewById(R.id.billing_archive)
        catalogButton = findViewById(R.id.billing_catalog)
        closeButton = findViewById(R.id.billing_close)
        cancelButton = findViewById(R.id.billing_cancel)
        tablesButton.setOnClickListener { showTables() }
        archiveButton.setOnClickListener { showArchive(0) }
        catalogButton.setOnClickListener { showCatalog() }
        closeButton.setOnClickListener { confirmFinish(OrderStatus.CLOSED) }
        cancelButton.setOnClickListener { confirmFinish(OrderStatus.CANCELLED) }
        categoryBar = findViewById(R.id.billing_categories)
        status = findViewById(R.id.billing_status)
        total = findViewById(R.id.billing_total)
        menuEmpty = findViewById(R.id.billing_menu_empty)
        orderEmpty = findViewById(R.id.billing_order_empty)
        seedButton = findViewById(R.id.billing_seed)
        retryButton = findViewById(R.id.billing_retry)
        diagnosticsButton = findViewById(R.id.billing_diagnostics)
        printerSettingsButton = findViewById(R.id.billing_printer_settings)
        printButton = findViewById(R.id.billing_print)
        printerSettingsButton.setOnClickListener { showPrinterSettings() }
        printButton.setOnClickListener { requestPrint() }

        menuAdapter = MenuAdapter { item ->
            change { session, order -> session.add(order, item) }
        }
        orderAdapter = OrderAdapter(
            onIncrement = { index -> change { session, order -> session.increment(order, index) } },
            onDecrement = { index ->
                val current = snapshot?.order
                if (current != null) {
                    val item = current.items.getOrNull(index)
                    if (item != null && validateCandidate(if (item.quantity == 1) current.withoutItem(index) else current.withQuantity(index, item.quantity - 1))) {
                        change { session, order -> session.decrement(order, index) }
                    }
                }
            },
            onEdit = { index -> showEditItem(index) }
        )
        findViewById<RecyclerView>(R.id.billing_menu).apply {
            layoutManager = GridLayoutManager(this@BillingActivity, 3)
            adapter = menuAdapter
            itemAnimator = null
        }
        findViewById<RecyclerView>(R.id.billing_order).apply {
            layoutManager = LinearLayoutManager(this@BillingActivity)
            adapter = orderAdapter
            itemAnimator = null
        }

        diagnosticsButton.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }
        retryButton.setOnClickListener { load() }
        seedButton.setOnClickListener {
            submit(R.string.billing_loading) { services ->
                services.seedDemo()
                services.session.load(selectedTable)
            }
        }
        load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("selected_category", selectedCategory)
        outState.putInt("selected_table", selectedTable)
        super.onSaveInstanceState(outState)
    }

    private fun load() {
        val table = selectedTable
        submit(R.string.billing_loading) { services ->
            services.session.load(if (table > 0) table else services.tables.load().first())
        }
    }

    private fun change(action: (BillingSession, Order) -> Order) {
        if (busy || needsReload) return
        val current = snapshot ?: return
        submit(R.string.billing_saving) { services ->
            current.copy(order = action(services.session, current.order), persisted = true)
        }
    }

    private fun submit(message: Int, operation: (BillingRuntime.Services) -> BillingSnapshot) {
        if (busy) return
        busy = true
        status.setText(message)
        render()
        val appContext = applicationContext
        val started = SystemClock.elapsedRealtime()
        val operationName = resources.getResourceEntryName(message)
        BillingRuntime.executor.execute {
            val result = try {
                Result.success(operation(BillingRuntime.get(appContext)))
            } catch (error: Exception) {
                Log.w("FarmerPOS", "operation=$operationName error=${error.javaClass.simpleName}")
                Result.failure<BillingSnapshot>(error)
            }
            recordTiming(operationName, started, result.isSuccess)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                busy = false
                result.fold(
                    onSuccess = { updated ->
                        snapshot = updated
                        selectedTable = updated.order.tableNumber
                        needsReload = false
                        if (selectedCategory != null && updated.categories.none { it.id == selectedCategory }) {
                            selectedCategory = null
                        }
                        status.setText(R.string.billing_ready)
                    },
                    onFailure = {
                        // The last confirmed state remains visible; require reload before edits.
                        needsReload = true
                        status.setText(R.string.billing_error)
                    }
                )
                render()
                drainMaintenance()
            }
        }
    }

    private fun validateCandidate(candidate: Order): Boolean = try {
        BillCalculator.calculateTotal(candidate); true
    } catch (_: IllegalArgumentException) {
        AlertDialog.Builder(this).setMessage("Lo sconto supera il nuovo subtotale. Riduci o azzera lo sconto prima di modificare il conto.")
            .setPositiveButton(android.R.string.ok, null).show(); false
    } catch (_: ArithmeticException) {
        AlertDialog.Builder(this).setMessage("Importo troppo elevato.").setPositiveButton(android.R.string.ok, null).show(); false
    }

    private fun showEditItem(index: Int) {
        if (busy || needsReload) return
        val order = snapshot?.order ?: return
        val item = order.items.getOrNull(index) ?: return
        OrderCustomizationDialogs.edit(this, item) { price, note, count ->
            if (!validateCandidate(order.withEditedItem(index, price, note, count))) false
            else { change { session, current -> session.editItem(current, index, price, note, count) }; true }
        }
    }
    private fun showFreeItem() {
        if (busy || needsReload) return
        val order = snapshot?.order ?: return
        OrderCustomizationDialogs.free(this) { name, price, note ->
            if (!validateCandidate(order.withFreeItem(name, price, note))) false
            else { change { session, current -> session.freeItem(current, name, price, note) }; true }
        }
    }
    private fun showDiscount() {
        if (busy || needsReload) return
        val order = snapshot?.order ?: return
        if (order.items.isEmpty()) return
        OrderCustomizationDialogs.discount(this, order.discount, BillCalculator.calculateSubtotal(order)) { value ->
            change { session, current -> session.discount(current, value) }; true
        }
    }
    private fun showRestaurantName() {
        printerTask(R.string.printer_config_loading, { it.restaurantName() }) { current ->
            status.setText(if (needsReload) R.string.billing_error else R.string.billing_ready)
            OrderCustomizationDialogs.restaurant(this, current) { name ->
                printerTask(R.string.printer_config_saving, { it.saveRestaurantName(name) }) { status.setText(R.string.printer_config_saved) }
            }
        }
    }

    private fun showTables() {
        managementQuery({ it.tables.load() to it.orders.openOrders() }) { (defaults, records) ->
            OrderManagementDialogs.tables(this, records, selectedTable, defaults,
                select = { number ->
                    selectedTable = number
                    load()
                }, configure = {
                    OrderManagementDialogs.configureTables(this, defaults) { numbers ->
                        val current = selectedTable
                        submit(R.string.billing_saving) { services ->
                            val open = services.orders.openOrders().map { it.order.tableNumber }
                            val target = TableConfiguration.afterConfiguration(current, numbers, open)
                            val updated = services.session.load(target)
                            services.tables.save(numbers)
                            updated
                        }
                    }
                })
        }
    }

    private fun showArchive(offset: Int) {
        val pageSize = 30
        managementQuery({ it.orders.archive(pageSize, offset) }) { records ->
            OrderManagementDialogs.archive(this, records, offset, pageSize) { showArchive(it) }
        }
    }

    private fun showCatalog() {
        val current = snapshot ?: return
        if (busy || needsReload) return
        val table = selectedTable
        CatalogEditor.show(this, current, saveCategory = { category ->
            submit(R.string.billing_saving) { services ->
                services.catalog.saveCategory(category)
                services.session.load(table)
            }
        }, saveItem = { item ->
            submit(R.string.billing_saving) { services ->
                services.catalog.saveMenuItem(item)
                services.session.load(table)
            }
        }, deleteCategory = { category ->
            submit(R.string.billing_saving) { services ->
                services.catalogAdministration.deleteCategory(category.id)
                services.session.load(table)
            }
        }, deleteItem = { item ->
            submit(R.string.billing_saving) { services ->
                services.catalogAdministration.deleteItem(item.id)
                services.session.load(table)
            }
        })
    }

    private fun confirmFinish(target: OrderStatus) {
        if (busy || needsReload) return
        val current = snapshot ?: return
        if (!current.persisted || (target == OrderStatus.CLOSED && current.order.items.isEmpty())) return
        val close = target == OrderStatus.CLOSED
        AlertDialog.Builder(this)
            .setTitle(if (close) R.string.billing_close_confirm else R.string.billing_cancel_confirm)
            .setMessage(if (close) R.string.billing_close_message else R.string.billing_cancel_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                submit(R.string.billing_saving) { services ->
                    val defaults = services.tables.load()
                    val finished = services.session.finish(current.order, target)
                    if (finished.order.tableNumber in defaults) finished
                    else services.session.load(defaults.first())
                }
            }.show()
    }

    private fun <T> managementQuery(operation: (BillingRuntime.Services) -> T, onSuccess: (T) -> Unit) {
        if (busy || needsReload) return
        busy = true
        status.setText(R.string.billing_loading)
        render()
        val appContext = applicationContext
        val started = SystemClock.elapsedRealtime()
        val operationName = "management_query"
        BillingRuntime.executor.execute {
            val result = try { Result.success(operation(BillingRuntime.get(appContext))) }
            catch (error: Exception) {
                Log.w("FarmerPOS", "operation=$operationName error=${error.javaClass.simpleName}")
                Result.failure<T>(error)
            }
            recordTiming(operationName, started, result.isSuccess)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                busy = false
                render()
                result.fold(onSuccess = {
                    status.setText(R.string.billing_ready)
                    onSuccess(it)
                }, onFailure = { status.setText(R.string.billing_management_error) })
            }
        }
    }

    private fun showPrinterSettings() {
        printerTask(R.string.printer_config_loading, { it.load() to it.restaurantName() }) { (current, name) ->
            status.setText(if (needsReload) R.string.billing_error else R.string.billing_ready)
            PrinterSettingsDialog.show(this, current, name) { settings ->
                printerTask(R.string.printer_config_saving, { it.save(settings) }) {
                    status.setText(R.string.printer_config_saved)
                }
            }
        }
    }

    private fun requestPrint(allowRepeat: Boolean = false) {
        if (busy || needsReload) return
        val order = snapshot?.order ?: return
        if (order.items.isEmpty()) return
        printerTask(R.string.printer_sending_receipt, { preferences ->
            val settings = preferences.load()
            if (settings == null) PrintOutcome.NOT_CONFIGURED
            else {
                val repository = BillingRuntime.get(applicationContext).orders
                val attempts = object : PrintAttemptStore {
                    override fun lastSignature(): String? =
                        repository.lastPrintSignature(order.id) ?: preferences.lastSignature()
                    override fun record(signature: String) = repository.recordPrintSignature(order.id, signature)
                }
                ReceiptPrintService(attempts).print(order, settings, allowRepeat)
            }
        }) { outcome ->
            when (outcome) {
                PrintOutcome.SENT -> status.setText(R.string.printer_receipt_sent)
                PrintOutcome.NOT_CONFIGURED -> status.setText(R.string.printer_not_configured)
                PrintOutcome.CONFIRM_REPEAT -> {
                    status.setText(R.string.printer_repeat_pending)
                    AlertDialog.Builder(this)
                        .setTitle(R.string.printer_repeat_title)
                        .setMessage(R.string.printer_repeat_message)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.printer_repeat_action) { _, _ -> requestPrint(true) }
                        .show()
                }
            }
        }
    }

    // Print/configuration errors must not invalidate the already committed bill.
    private fun <T> printerTask(message: Int, operation: (PrinterPreferences) -> T,
                                onSuccess: (T) -> Unit) {
        if (busy) return
        busy = true
        status.setText(message)
        render()
        val appContext = applicationContext
        val started = SystemClock.elapsedRealtime()
        val operationName = resources.getResourceEntryName(message)
        BillingRuntime.executor.execute {
            val result = try {
                Result.success(operation(PrinterPreferences(appContext)))
            } catch (error: Exception) {
                Log.w("FarmerPOS", "operation=$operationName error=${error.javaClass.simpleName}")
                Result.failure<T>(error)
            }
            recordTiming(operationName, started, result.isSuccess)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                busy = false
                render()
                result.fold(onSuccess = onSuccess, onFailure = { error ->
                    status.setText(if (error is PrintTransmissionException)
                        R.string.printer_receipt_uncertain else R.string.printer_operation_failed)
                })
            }
        }
    }


    private fun recordTiming(name: String, start: Long, ok: Boolean) {
        val elapsed = SystemClock.elapsedRealtime() - start
        OperationMetrics.record(name, elapsed, ok)
        Log.i("FarmerPOS", "operation=$name elapsed_ms=$elapsed ok=$ok")
    }

    private fun showMaintenance() {
        if (busy) return
        val labels = intArrayOf(R.string.maintenance_backup, R.string.maintenance_restore,
            R.string.maintenance_safety, R.string.maintenance_csv, R.string.maintenance_metrics)
            .map { getString(it) }.plus("Nome del ristorante").toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.maintenance_title).setItems(labels) { _, index ->
            when (index) {
                0 -> pickDocument(BACKUP)
                1 -> pickDocument(RESTORE)
                2 -> pickDocument(SAFETY)
                3 -> pickDocument(CSV)
                5 -> showRestaurantName()
                4 -> AlertDialog.Builder(this).setTitle(R.string.maintenance_metrics)
                    .setMessage(getString(R.string.maintenance_metric_note) + "\n\n" + OperationMetrics.report())
                    .setPositiveButton(android.R.string.ok, null).show()
            }
        }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun pickDocument(request: Int) {
        val importing = request == RESTORE
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val intent = Intent(if (importing) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = if (importing) "*/*" else if (request == CSV) "text/csv" else "application/octet-stream"
            if (!importing) putExtra(Intent.EXTRA_TITLE, when (request) {
                CSV -> "farmerpos-orders-$stamp.csv"
                SAFETY -> "farmerpos-pre-restore-$stamp.fpos"
                else -> "farmerpos-$stamp.fpos"
            })
        }
        try { startActivityForResult(intent, request) }
        catch (_: ActivityNotFoundException) { status.setText(R.string.maintenance_picker_failed) }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode !in BACKUP..CSV || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        pendingMaintenance = requestCode to uri
        drainMaintenance()
    }

    private fun drainMaintenance() {
        if (busy || isFinishing || isDestroyed) return
        val (request, uri) = pendingMaintenance ?: return
        pendingMaintenance = null
        if (request == RESTORE) {
            AlertDialog.Builder(this).setTitle(R.string.maintenance_confirm)
                .setMessage(R.string.maintenance_confirm_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok) { _, _ -> runMaintenance(request, uri) }.show()
        } else runMaintenance(request, uri)
    }

    private fun runMaintenance(request: Int, uri: Uri) {
        if (busy) return
        busy = true
        status.setText(R.string.maintenance_working)
        render()
        val context = applicationContext
        val table = selectedTable
        val start = SystemClock.elapsedRealtime()
        val operation = when (request) { BACKUP -> "backup"; RESTORE -> "restore"; SAFETY -> "safety_export"; else -> "csv_export" }
        BillingRuntime.executor.execute {
            val result = try {
                val services = BillingRuntime.get(context)
                val maintenance = services.maintenance
                val updated = if (request == RESTORE) {
                    requireNotNull(context.contentResolver.openInputStream(uri)).use { maintenance.restore(it) }
                    services.session.load(if (table > 0) table else services.tables.load().first())
                } else {
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { stream ->
                        when (request) {
                            BACKUP -> maintenance.exportBackup(stream)
                            SAFETY -> maintenance.exportSafety(stream)
                            CSV -> maintenance.exportCsv(stream)
                        }
                    }
                    null
                }
                Result.success(updated)
            } catch (error: Exception) {
                Log.w("FarmerPOS", "operation=$operation error=${error.javaClass.simpleName}")
                Result.failure<BillingSnapshot?>(error)
            }
            recordTiming(operation, start, result.isSuccess)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                busy = false
                result.fold(onSuccess = { updated ->
                    if (updated != null) { snapshot = updated; selectedTable = updated.order.tableNumber; selectedCategory = null; needsReload = false }
                    status.setText(R.string.maintenance_success)
                }, onFailure = {
                    if (request == RESTORE) needsReload = true
                    status.setText(if (request == RESTORE) R.string.maintenance_restore_failed else R.string.maintenance_failed)
                })
                render()
            }
        }
    }

    companion object {
        private const val BACKUP = 801
        private const val RESTORE = 802
        private const val SAFETY = 803
        private const val CSV = 804
    }

    private fun render() {
        val current = snapshot
        val interactive = !busy && !needsReload && current != null
        val visibleItems = current?.menuItems.orEmpty().filter {
            it.isAvailable && (selectedCategory == null || it.categoryId == selectedCategory)
        }
        freeButton.isEnabled = interactive
        discountButton.isEnabled = interactive && current?.order?.items?.isNotEmpty() == true
        discountSummary.visibility = if (current != null && current.order.discount.cents > 0) View.VISIBLE else View.GONE
        discountSummary.text = current?.let { "Subtotale: ${MoneyFormatter.format(BillCalculator.calculateSubtotal(it.order))}\nSconto: -${MoneyFormatter.format(it.order.discount)}" }.orEmpty()
        menuAdapter.submit(visibleItems, interactive)
        orderAdapter.submit(current?.order?.items.orEmpty(), interactive)
        total.text = current?.let { MoneyFormatter.format(BillCalculator.calculateTotal(it.order)) }
            ?: getString(R.string.billing_unknown_total)
        menuEmpty.visibility = if (current != null && visibleItems.isEmpty()) View.VISIBLE else View.GONE
        orderEmpty.visibility = if (current != null && current.order.items.isEmpty()) View.VISIBLE else View.GONE
        seedButton.visibility = if (current != null && current.categories.isEmpty() && current.menuItems.isEmpty()) View.VISIBLE else View.GONE
        seedButton.isEnabled = interactive
        retryButton.visibility = if (needsReload && !busy) View.VISIBLE else View.GONE
        maintenanceButton.isEnabled = !busy
        diagnosticsButton.isEnabled = !busy
        printerSettingsButton.isEnabled = !busy
        printButton.isEnabled = interactive && current?.order?.items?.isNotEmpty() == true
        tableTitle.text = if (current == null && selectedTable == 0) getString(R.string.billing_loading)
            else getString(R.string.billing_table_dynamic, current?.order?.tableNumber ?: selectedTable)
        tablesButton.isEnabled = interactive
        archiveButton.isEnabled = interactive
        catalogButton.isEnabled = interactive
        closeButton.isEnabled = interactive && current?.persisted == true && current.order.items.isNotEmpty()
        cancelButton.isEnabled = interactive && current?.persisted == true
        renderCategories(current, interactive)
    }

    private fun renderCategories(current: BillingSnapshot?, interactive: Boolean) {
        categoryBar.removeAllViews()
        if (current == null) return
        val categories = listOf(null to getString(R.string.billing_all)) +
            current.categories.map { it.id to it.name }
        for ((id, name) in categories) {
            val button = Button(this).apply {
                text = name
                setAllCaps(false)
                isEnabled = interactive
                minHeight = (48 * resources.displayMetrics.density).toInt()
                setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    resources.getColor(if (id == selectedCategory) R.color.billing_primary else R.color.billing_soft)
                ))
                setTextColor(resources.getColor(if (id == selectedCategory) android.R.color.white else R.color.billing_ink))
                setOnClickListener {
                    selectedCategory = id
                    render()
                }
            }
            categoryBar.addView(button)
        }
    }
}
