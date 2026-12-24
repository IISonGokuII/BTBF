package com.btbf.app

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.btbf.app.databinding.ItemFavoriteBinding

class FavoritesAdapter(
    private val onOpen: (Favorite) -> Unit,
    private val onLongPress: (Favorite) -> Unit
) : RecyclerView.Adapter<FavoritesAdapter.Holder>() {

    class Holder(val binding: ItemFavoriteBinding) : RecyclerView.ViewHolder(binding.root)

    var items: List<Favorite> = emptyList()
        @android.annotation.SuppressLint("NotifyDataSetChanged")
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemFavoriteBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        holder.binding.title.text = item.title
        holder.binding.host.text = Uri.parse(item.url).host
        holder.binding.root.setOnClickListener { onOpen(item) }
        holder.binding.root.setOnLongClickListener { onLongPress(item); true }
    }
}
