package com.farmerpos.app.presentation.billing

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import java.util.UUID

internal object CatalogEditor {
    fun show(activity: Activity, snapshot: BillingSnapshot,
             saveCategory: (Category) -> Unit, saveItem: (MenuItem) -> Unit,
             deleteCategory: (Category) -> Unit, deleteItem: (MenuItem) -> Unit) {
        AlertDialog.Builder(activity).setTitle("Gestione listino")
            .setItems(arrayOf("Categorie", "Pietanze")) { _, i ->
                if (i == 0) categories(activity, snapshot, saveCategory, deleteCategory)
                else items(activity, snapshot, saveItem, deleteItem)
            }.setNegativeButton("Chiudi", null).show()
    }
    private fun categories(a: Activity, snapshot: BillingSnapshot, save: (Category) -> Unit, remove: (Category) -> Unit) {
        val categories = snapshot.categories
        val labels = listOf("+ Nuova categoria") + categories.map { "${it.displayOrder} · ${it.name}" }
        AlertDialog.Builder(a).setTitle("Categorie").setItems(labels.toTypedArray()) { _, i ->
            val category = categories.getOrNull(i - 1)
            val count = snapshot.menuItems.count { it.categoryId == category?.id }
            editCategory(a, category, count, save, remove)
        }.setNegativeButton(android.R.string.cancel, null).show()
    }
    private fun items(a: Activity, snapshot: BillingSnapshot, save: (MenuItem) -> Unit, remove: (MenuItem) -> Unit) {
        if (snapshot.categories.isEmpty()) {
            AlertDialog.Builder(a).setMessage("Crea almeno una categoria prima di aggiungere pietanze.")
                .setPositiveButton(android.R.string.ok, null).show(); return
        }
        val labels = listOf("+ Nuova pietanza") + snapshot.menuItems.map {
            "${it.name} · ${MoneyFormatter.format(it.price)}" + if (it.isAvailable) "" else " (non disponibile)"
        }
        AlertDialog.Builder(a).setTitle("Pietanze").setItems(labels.toTypedArray()) { _, i ->
            editItem(a, snapshot.categories, snapshot.menuItems.getOrNull(i - 1), save, remove)
        }.setNegativeButton(android.R.string.cancel, null).show()
    }
    private fun editCategory(a: Activity, original: Category?, count: Int, save: (Category) -> Unit, remove: (Category) -> Unit) {
        val form = form(a)
        val name = field(form, "Nome", original?.name.orEmpty(), InputType.TYPE_CLASS_TEXT)
        val order = field(form, "Ordine di visualizzazione", (original?.displayOrder ?: 0).toString(), InputType.TYPE_CLASS_NUMBER)
        val onDelete: (() -> Unit)? = original?.let { category ->
            { confirmDeletion(a, "Eliminare ${category.name}?",
                "Saranno eliminate definitivamente la categoria e le sue $count pietanze. I conti esistenti non cambieranno.") { remove(category) } }
        }
        editor(a, if (original == null) "Nuova categoria" else "Modifica categoria", form, onDelete) {
            val n = validName(name) ?: return@editor false
            val position = order.text.toString().toIntOrNull()
            if (position == null || position < 0) { order.error = "Numero non negativo richiesto"; return@editor false }
            save(Category(original?.id ?: UUID.randomUUID().toString(), n, position)); true
        }
    }
    private fun editItem(a: Activity, categories: List<Category>, original: MenuItem?, save: (MenuItem) -> Unit, remove: (MenuItem) -> Unit) {
        val form = form(a)
        val name = field(form, "Nome", original?.name.orEmpty(), InputType.TYPE_CLASS_TEXT)
        val price = field(form, "Prezzo (es. 12,50)", original?.price?.cents?.let { "${it / 100},${(it % 100).toString().padStart(2, '0')}" }.orEmpty(), InputType.TYPE_CLASS_TEXT)
        form.addView(TextView(a).apply { text = "Categoria" })
        val spinner = Spinner(a).apply {
            adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, categories.map { it.name })
            setSelection(categories.indexOfFirst { it.id == original?.categoryId }.coerceAtLeast(0))
        }
        form.addView(spinner)
        val available = CheckBox(a).apply { text = "Disponibile nel menu"; isChecked = original?.isAvailable ?: true }
        form.addView(available)
        val onDelete: (() -> Unit)? = original?.let { item ->
            { confirmDeletion(a, "Eliminare ${item.name}?",
                "La pietanza sarà rimossa definitivamente dal listino. I conti esistenti non cambieranno.") { remove(item) } }
        }
        editor(a, if (original == null) "Nuova pietanza" else "Modifica pietanza", form, onDelete) {
            val n = validName(name) ?: return@editor false
            val money = try { CatalogPriceParser.parse(price.text.toString()) }
                catch (_: IllegalArgumentException) { price.error = "Prezzo da 0 a 999999,99, massimo due decimali"; return@editor false }
            save(MenuItem(original?.id ?: UUID.randomUUID().toString(), categories[spinner.selectedItemPosition].id, n, money, available.isChecked)); true
        }
    }
    private fun validName(input: EditText): String? {
        val name = input.text.toString().trim()
        if (name.isBlank() || name.length > 120 || name.any { it.isISOControl() }) {
            input.error = "Nome richiesto, massimo 120 caratteri"; return null
        }
        return name
    }
    private fun form(a: Activity) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        val padding = (20 * resources.displayMetrics.density).toInt()
        setPadding(padding, padding, padding, padding)
    }
    private fun field(form: LinearLayout, label: String, value: String, type: Int): EditText {
        form.addView(TextView(form.context).apply { text = label })
        return EditText(form.context).apply { inputType = type; setSingleLine(true); setText(value); form.addView(this) }
    }
    private fun confirmDeletion(a: Activity, title: String, message: String, remove: () -> Unit) {
        AlertDialog.Builder(a).setTitle(title).setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("Elimina definitivamente") { _, _ -> remove() }.show()
    }
    private fun editor(a: Activity, title: String, form: View, onDelete: (() -> Unit)?, commit: () -> Boolean) {
        val scroll = ScrollView(a).apply { addView(form) }
        val builder = AlertDialog.Builder(a).setTitle(title).setView(scroll)
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Salva", null)
        if (onDelete != null) builder.setNeutralButton("Elimina") { _, _ -> onDelete() }
        val dialog = builder.create()
        dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (commit()) dialog.dismiss()
        } }
        dialog.show()
    }
}
