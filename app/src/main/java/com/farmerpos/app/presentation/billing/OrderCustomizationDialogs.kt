package com.farmerpos.app.presentation.billing

import android.app.Activity
import android.app.AlertDialog
import android.text.InputFilter
import android.text.InputType
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.OrderItem

internal object OrderCustomizationDialogs {
    private fun form(activity: Activity) = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        val padding = (20 * resources.displayMetrics.density).toInt()
        setPadding(padding, padding, padding, padding)
    }
    private fun field(form: LinearLayout, label: String, value: String, max: Int, money: Boolean = false): EditText {
        form.addView(TextView(form.context).apply { text = label })
        return EditText(form.context).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            if (money) {
                // Android 5's default numeric listener may discard decimal commas.
                keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789,.")
                setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
            }
            filters = arrayOf(InputFilter.LengthFilter(max)); setText(value)
            form.addView(this)
        }
    }
    private fun moneyText(m: Money) = "${m.cents / 100},${(m.cents % 100).toString().padStart(2, '0')}"
    private fun parse(field: EditText): Money? = try {
        // Existing prices can exceed the catalog editor's six-digit limit.
        val text = field.text.toString().trim()
        require(Regex("[0-9]+([.,][0-9]{1,2})?").matches(text))
        val parts = text.replace(',', '.').split('.')
        val whole = parts[0].toLong()
        val fraction = parts.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0L
        require(whole <= (Long.MAX_VALUE - fraction) / 100)
        Money(whole * 100 + fraction)
    } catch (_: IllegalArgumentException) { field.error = "Importo non valido"; null }
    private fun text(field: EditText, allowEmpty: Boolean): String? {
        val value = field.text.toString().trim()
        if ((!allowEmpty && value.isBlank()) || value.any { it.isISOControl() }) {
            field.error = "Testo non valido"; return null
        }
        return value
    }
    private fun dialog(activity: Activity, title: String, content: LinearLayout, save: () -> Boolean) {
        val d = AlertDialog.Builder(activity).setTitle(title)
            .setView(ScrollView(activity).apply { addView(content) })
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Salva", null).create()
        d.show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { if (save()) d.dismiss() }
    }
    fun edit(activity: Activity, item: OrderItem, save: (Money, String, Int) -> Boolean) {
        val form = form(activity)
        val price = field(form, "Prezzo unitario (€), solo per questo conto", moneyText(item.unitPrice), 24, true)
        val note = field(form, "Nota facoltativa", item.note, 240)
        val all = CheckBox(activity).apply {
            text = "Applica a tutte le ${item.quantity} unità"; isChecked = false
            visibility = if (item.quantity > 1) android.view.View.VISIBLE else android.view.View.GONE
        }
        form.addView(all)
        dialog(activity, "Modifica ${item.nameSnapshot}", form) {
            val p = parse(price) ?: return@dialog false
            val n = text(note, true) ?: return@dialog false
            save(p, n, if (all.isChecked) item.quantity else 1)
        }
    }
    fun free(activity: Activity, save: (String, Money, String) -> Boolean) {
        val form = form(activity)
        val name = field(form, "Descrizione", "", 120)
        val price = field(form, "Prezzo unitario (€)", "", 24, true)
        val note = field(form, "Nota facoltativa", "", 240)
        dialog(activity, "Voce libera", form) {
            val n = text(name, false) ?: return@dialog false
            val p = parse(price) ?: return@dialog false
            val t = text(note, true) ?: return@dialog false
            save(n, p, t)
        }
    }
    fun discount(activity: Activity, current: Money, subtotal: Money, save: (Money) -> Boolean) {
        val form = form(activity)
        val amount = field(form, "Sconto in euro (0 per rimuoverlo)", moneyText(current), 24, true)
        form.addView(TextView(activity).apply { text = "Subtotale: ${MoneyFormatter.format(subtotal)}" })
        dialog(activity, "Sconto sul conto", form) {
            val value = parse(amount) ?: return@dialog false
            if (value.cents > subtotal.cents) { amount.error = "Lo sconto supera il subtotale"; false }
            else save(value)
        }
    }
    fun restaurant(activity: Activity, current: String, save: (String) -> Unit) {
        val form = form(activity)
        val name = field(form, "Nome stampato sul preconto", current, 120)
        dialog(activity, "Nome del ristorante", form) {
            val value = text(name, false) ?: return@dialog false
            save(value); true
        }
    }
}
