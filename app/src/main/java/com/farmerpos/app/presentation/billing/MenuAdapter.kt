package com.farmerpos.app.presentation.billing

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import androidx.recyclerview.widget.RecyclerView
import com.farmerpos.app.R
import com.farmerpos.app.domain.model.MenuItem

internal class MenuAdapter(private val onClick: (MenuItem) -> Unit) :
    RecyclerView.Adapter<MenuAdapter.Holder>() {
    private var items: List<MenuItem> = emptyList()
    private var interactive = false

    fun submit(items: List<MenuItem>, interactive: Boolean) {
        this.items = items
        this.interactive = interactive
        notifyDataSetChanged()
    }

    class Holder(val button: Button) : RecyclerView.ViewHolder(button)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context)
            .inflate(R.layout.billing_menu_item, parent, false) as Button)

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        holder.button.text = holder.button.context.getString(
            R.string.billing_menu_tile, item.name, MoneyFormatter.format(item.price)
        )
        holder.button.isEnabled = interactive
        holder.button.setOnClickListener {
            val index = holder.bindingAdapterPosition
            if (interactive && index != RecyclerView.NO_POSITION) onClick(items[index])
        }
    }
}
