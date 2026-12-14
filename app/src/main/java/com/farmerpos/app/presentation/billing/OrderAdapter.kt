package com.farmerpos.app.presentation.billing

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.farmerpos.app.R
import com.farmerpos.app.domain.model.OrderItem

internal class OrderAdapter(
    private val onIncrement: (Int) -> Unit,
    private val onDecrement: (Int) -> Unit,
    private val onEdit: (Int) -> Unit
) : RecyclerView.Adapter<OrderAdapter.Holder>() {
    private var items: List<OrderItem> = emptyList()
    private var interactive = false

    fun submit(items: List<OrderItem>, interactive: Boolean) {
        this.items = items
        this.interactive = interactive
        notifyDataSetChanged()
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.billing_row_name)
        val subtotal: TextView = view.findViewById(R.id.billing_row_subtotal)
        val unit: TextView = view.findViewById(R.id.billing_row_unit)
        val quantity: TextView = view.findViewById(R.id.billing_row_quantity)
        val note: TextView = view.findViewById(R.id.billing_row_note)
        val edit: ImageButton = view.findViewById(R.id.billing_row_edit)
        val plus: Button = view.findViewById(R.id.billing_row_plus)
        val minus: Button = view.findViewById(R.id.billing_row_minus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context)
            .inflate(R.layout.billing_order_item, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context
        holder.name.text = item.nameSnapshot
        holder.note.text = if (item.note.isBlank()) "" else "- ${item.note}"
        holder.note.visibility = if (item.note.isBlank()) View.GONE else View.VISIBLE
        holder.edit.isEnabled = interactive
        holder.edit.alpha = if (interactive) 1f else 0.4f
        holder.edit.setOnClickListener {
            val index = holder.bindingAdapterPosition
            if (interactive && index != RecyclerView.NO_POSITION) onEdit(index)
        }
        holder.subtotal.text = MoneyFormatter.format(item.lineTotal)
        holder.unit.text = context.getString(R.string.billing_unit_price, MoneyFormatter.format(item.unitPrice)) +
            (if (item.customized) " · personalizzato" else "")
        holder.quantity.text = item.quantity.toString()
        holder.plus.isEnabled = interactive
        holder.minus.isEnabled = interactive
        holder.plus.contentDescription = context.getString(R.string.billing_increment, item.nameSnapshot)
        holder.minus.contentDescription = context.getString(R.string.billing_decrement, item.nameSnapshot)
        holder.plus.setOnClickListener {
            val index = holder.bindingAdapterPosition
            if (interactive && index != RecyclerView.NO_POSITION) onIncrement(index)
        }
        holder.minus.setOnClickListener {
            val index = holder.bindingAdapterPosition
            if (interactive && index != RecyclerView.NO_POSITION) onDecrement(index)
        }
    }
}
