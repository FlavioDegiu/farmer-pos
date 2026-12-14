package com.farmerpos.app.presentation.billing

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.OrderRecord
import com.farmerpos.app.domain.model.OrderStatus
import java.text.DateFormat
import java.util.Date

internal object OrderManagementDialogs {
    fun tables(activity: Activity, records: List<OrderRecord>, current: Int, defaults: List<Int>,
               select: (Int) -> Unit, configure: () -> Unit) {
        val open = records.associateBy { it.order.tableNumber }
        val numbers = TableConfiguration.visible(defaults, open.keys)
        val labels = numbers.map { number ->
            val record = open[number]
            val state = if (record == null) "Libero" else "Aperto · " + MoneyFormatter.format(BillCalculator.calculateTotal(record.order))
            "Tavolo $number · $state" + (if (number !in defaults) " (fuori lista)" else "") +
                (if (number == current) " (selezionato)" else "")
        }
        AlertDialog.Builder(activity).setTitle("Tavoli")
            .setItems(labels.toTypedArray()) { _, index -> select(numbers[index]) }
            .setNeutralButton("Altro numero") { _, _ -> tableNumber(activity, select) }
            .setPositiveButton("Configura") { _, _ -> configure() }
            .setNegativeButton(android.R.string.cancel, null).show()
    }
    private fun tableNumber(activity: Activity, select: (Int) -> Unit) {
        val input = EditText(activity).apply {
            hint = "Numero tavolo (intero positivo)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val dialog = AlertDialog.Builder(activity).setTitle("Seleziona tavolo").setView(input)
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Apri", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val number = input.text.toString().toIntOrNull()
                if (number == null || number <= 0) input.error = "Inserisci un intero positivo valido"
                else { dialog.dismiss(); select(number) }
            }
        }
        dialog.show()
    }
    fun configureTables(activity: Activity, defaults: List<Int>, save: (List<Int>) -> Unit) {
        val form = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            val padding = (20 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
        }
        form.addView(android.widget.TextView(activity).apply {
            text = "Inserisci i numeri nell'ordine desiderato, separati da virgole, spazi o a capo. I tavoli aperti fuori lista rimangono visibili fino alla conclusione del conto."
        })
        val input = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            maxLines = 6
            setText(defaults.joinToString(", "))
        }
        form.addView(input)
        val dialog = AlertDialog.Builder(activity).setTitle("Configurazione tavoli")
            .setView(android.widget.ScrollView(activity).apply { addView(form) })
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Salva", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val numbers = try { TableConfiguration.parse(input.text.toString()) }
                catch (_: IllegalArgumentException) {
                    input.error = "Da 1 a 200 numeri interi positivi, senza duplicati"
                    return@setOnClickListener
                }
                dialog.dismiss()
                save(numbers)
            }
        }
        dialog.show()
    }
    fun archive(activity: Activity, records: List<OrderRecord>, offset: Int, pageSize: Int, loadPage: (Int) -> Unit) {
        val labels = records.map { r ->
            "Tavolo ${r.order.tableNumber} · ${status(r.status)} · ${MoneyFormatter.format(BillCalculator.calculateTotal(r.order))}\n${date(r.endedAt)}"
        }
        val builder = AlertDialog.Builder(activity).setTitle("Archivio · pagina ${offset / pageSize + 1}")
            .setNegativeButton("Chiudi", null)
        if (records.isEmpty()) builder.setMessage("Nessun conto in questa pagina")
        else builder.setItems(labels.toTypedArray()) { _, i -> detail(activity, records[i]) { loadPage(offset) } }
        if (offset > 0) builder.setNeutralButton("Precedente") { _, _ -> loadPage(offset - pageSize) }
        if (records.size == pageSize) builder.setPositiveButton("Successiva") { _, _ -> loadPage(offset + pageSize) }
        builder.show()
    }
    private fun detail(activity: Activity, record: OrderRecord, back: () -> Unit) {
        val order = record.order
        val text = buildString {
            append("Stato: ${status(record.status)}\n")
            append("Apertura: ${date(record.createdAt)}\nConclusione: ${date(record.endedAt)}\n")
            append("ID: ${order.id}\n\n")
            order.items.forEach { item ->
                append("${item.nameSnapshot}\n")
                if (item.note.isNotBlank()) append("- ${item.note}\n")
                append("${item.quantity} × ${MoneyFormatter.format(item.unitPrice)} = ${MoneyFormatter.format(item.lineTotal)}\n\n")
            }
            if (order.discount.cents > 0) {
                append("Subtotale: ${MoneyFormatter.format(BillCalculator.calculateSubtotal(order))}\n")
                append("Sconto: -${MoneyFormatter.format(order.discount)}\n")
            }
            append("Totale: ${MoneyFormatter.format(BillCalculator.calculateTotal(order))}")
        }
        AlertDialog.Builder(activity).setTitle("Tavolo ${order.tableNumber}")
            .setMessage(text).setPositiveButton("Torna all'archivio") { _, _ -> back() }
            .setNegativeButton("Chiudi", null).show()
    }
    private fun status(status: OrderStatus): String = when (status) {
        OrderStatus.OPEN -> "Aperto"
        OrderStatus.CLOSED -> "Chiuso"
        OrderStatus.CANCELLED -> "Annullato"
    }
    private fun date(value: Long?): String = value?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "Non disponibile"
}
