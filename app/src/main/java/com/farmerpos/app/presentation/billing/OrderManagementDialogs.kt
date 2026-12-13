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
    fun tables(activity: Activity, records: List<OrderRecord>, current: Int, select: (Int) -> Unit) {
        val open = records.associateBy { it.order.tableNumber }
        val numbers = ((1..12).toList() + open.keys + current).distinct().sorted()
        val labels = numbers.map { number ->
            val record = open[number]
            val state = if (record == null) "Libero" else "Aperto · " + MoneyFormatter.format(BillCalculator.calculateTotal(record.order))
            "Tavolo $number · $state" + if (number == current) " (selezionato)" else ""
        }
        AlertDialog.Builder(activity).setTitle("Tavoli")
            .setItems(labels.toTypedArray()) { _, index -> select(numbers[index]) }
            .setNeutralButton("Altro numero") { _, _ -> tableNumber(activity, select) }
            .setNegativeButton(android.R.string.cancel, null).show()
    }
    private fun tableNumber(activity: Activity, select: (Int) -> Unit) {
        val input = EditText(activity).apply {
            hint = "Numero tavolo (1–999)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val dialog = AlertDialog.Builder(activity).setTitle("Seleziona tavolo").setView(input)
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Apri", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val number = input.text.toString().toIntOrNull()
                if (number == null || number !in 1..999) input.error = "Inserisci un numero da 1 a 999"
                else { dialog.dismiss(); select(number) }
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
                append("${item.nameSnapshot}\n${item.quantity} × ${MoneyFormatter.format(item.unitPrice)} = ${MoneyFormatter.format(item.lineTotal)}\n\n")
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
