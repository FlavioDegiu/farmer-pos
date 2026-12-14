package com.farmerpos.app.presentation.billing

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.farmerpos.app.R
import com.farmerpos.app.printing.encoding.ReceiptTextProfile
import com.farmerpos.app.printing.settings.PrinterSettings

internal object PrinterSettingsDialog {
    fun show(activity: Activity, current: PrinterSettings?, restaurantName: String = current?.restaurantName ?: "FARMERPOS", onSave: (PrinterSettings) -> Unit) {
        val padding = (20 * activity.resources.displayMetrics.density).toInt()
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }
        fun label(resource: Int) {
            content.addView(TextView(activity).apply { setText(resource) })
        }
        content.addView(TextView(activity).apply { text = "Nome del ristorante" })
        val restaurant = EditText(activity).apply {
            setSingleLine(true)
            filters = arrayOf(android.text.InputFilter.LengthFilter(120))
            setText(restaurantName)
        }
        content.addView(restaurant)
        label(R.string.printer_config_host)
        val host = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            setText(current?.host.orEmpty())
            hint = "192.168.50.10"
        }
        content.addView(host)
        label(R.string.printer_config_port)
        val port = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            setText((current?.port ?: 9100).toString())
        }
        content.addView(port)
        label(R.string.printer_config_columns)
        val widths = listOf(32, 42, 48)
        val width = Spinner(activity).apply {
            adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, widths)
            setSelection(widths.indexOf(current?.columns ?: 48))
        }
        content.addView(width)
        label(R.string.printer_config_profile)
        val profiles = ReceiptTextProfile.values()
        val profile = Spinner(activity).apply {
            adapter = ArrayAdapter.createFromResource(activity, R.array.printer_profile_labels,
                android.R.layout.simple_spinner_dropdown_item)
            setSelection((current?.profile ?: ReceiptTextProfile.ASCII).ordinal)
        }
        content.addView(profile)
        label(R.string.printer_config_note)
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.printer_config_title)
            .setView(ScrollView(activity).apply { addView(content) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.printer_config_save, null)
            .create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val portValue = port.text.toString().toIntOrNull()
            if (portValue == null || portValue !in 1..65535) {
                port.error = activity.getString(R.string.printer_config_bad_port)
                return@setOnClickListener
            }
            val name = restaurant.text.toString().trim()
            if (name.isBlank() || name.any { it.isISOControl() }) {
                restaurant.error = "Inserisci un nome valido"
                return@setOnClickListener
            }
            val settings = try {
                PrinterSettings(host.text.toString().trim(), portValue,
                    widths[width.selectedItemPosition], profiles[profile.selectedItemPosition], name)
            } catch (_: IllegalArgumentException) {
                host.error = activity.getString(R.string.printer_config_bad_host)
                return@setOnClickListener
            }
            dialog.dismiss()
            onSave(settings)
        }
    }
}
