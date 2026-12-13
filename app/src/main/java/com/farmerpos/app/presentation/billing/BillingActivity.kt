package com.farmerpos.app.presentation.billing

import android.app.Activity
import android.content.Intent
import android.os.Bundle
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

class BillingActivity : Activity() {
    private var snapshot: BillingSnapshot? = null
    private var selectedCategory: String? = null
    private var busy = false
    private var needsReload = true

    private lateinit var categoryBar: LinearLayout
    private lateinit var status: TextView
    private lateinit var total: TextView
    private lateinit var menuEmpty: TextView
    private lateinit var orderEmpty: TextView
    private lateinit var seedButton: Button
    private lateinit var retryButton: Button
    private lateinit var diagnosticsButton: Button
    private lateinit var menuAdapter: MenuAdapter
    private lateinit var orderAdapter: OrderAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_billing)
        selectedCategory = savedInstanceState?.getString("selected_category")
        categoryBar = findViewById(R.id.billing_categories)
        status = findViewById(R.id.billing_status)
        total = findViewById(R.id.billing_total)
        menuEmpty = findViewById(R.id.billing_menu_empty)
        orderEmpty = findViewById(R.id.billing_order_empty)
        seedButton = findViewById(R.id.billing_seed)
        retryButton = findViewById(R.id.billing_retry)
        diagnosticsButton = findViewById(R.id.billing_diagnostics)

        menuAdapter = MenuAdapter { item ->
            change { session, order -> session.add(order, item) }
        }
        orderAdapter = OrderAdapter(
            onIncrement = { index -> change { session, order -> session.increment(order, index) } },
            onDecrement = { index -> change { session, order -> session.decrement(order, index) } }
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
                services.session.load()
            }
        }
        load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("selected_category", selectedCategory)
        super.onSaveInstanceState(outState)
    }

    private fun load() {
        submit(R.string.billing_loading) { it.session.load() }
    }

    private fun change(action: (BillingSession, Order) -> Order) {
        if (busy || needsReload) return
        val current = snapshot ?: return
        submit(R.string.billing_saving) { services ->
            current.copy(order = action(services.session, current.order))
        }
    }

    private fun submit(message: Int, operation: (BillingRuntime.Services) -> BillingSnapshot) {
        if (busy) return
        busy = true
        status.setText(message)
        render()
        val appContext = applicationContext
        BillingRuntime.executor.execute {
            val result = try {
                Result.success(operation(BillingRuntime.get(appContext)))
            } catch (error: Exception) {
                Log.e("FarmerPOS", "Billing operation failed", error)
                Result.failure<BillingSnapshot>(error)
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                busy = false
                result.fold(
                    onSuccess = { updated ->
                        snapshot = updated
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
            }
        }
    }

    private fun render() {
        val current = snapshot
        val interactive = !busy && !needsReload && current != null
        val visibleItems = current?.menuItems.orEmpty().filter {
            it.isAvailable && (selectedCategory == null || it.categoryId == selectedCategory)
        }
        menuAdapter.submit(visibleItems, interactive)
        orderAdapter.submit(current?.order?.items.orEmpty(), interactive)
        total.text = current?.let { MoneyFormatter.format(BillCalculator.calculateTotal(it.order)) }
            ?: getString(R.string.billing_unknown_total)
        menuEmpty.visibility = if (current != null && visibleItems.isEmpty()) View.VISIBLE else View.GONE
        orderEmpty.visibility = if (current != null && current.order.items.isEmpty()) View.VISIBLE else View.GONE
        seedButton.visibility = if (current != null && current.categories.isEmpty() && current.menuItems.isEmpty()) View.VISIBLE else View.GONE
        seedButton.isEnabled = interactive
        retryButton.visibility = if (needsReload && !busy) View.VISIBLE else View.GONE
        diagnosticsButton.isEnabled = !busy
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
