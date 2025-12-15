package com.project.byyourside.gamification

import android.content.Context
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R


class IconsAdapter(
    private val context: Context,
    private val images: List<Int>,
    private val onItemClick: (Int) -> Unit
) : RecyclerView.Adapter<IconsAdapter.IconViewHolder>() {

    class IconViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val imageView: ImageView = view as ImageView
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): IconViewHolder {
        val view = android.view.LayoutInflater.from(context)
            .inflate(R.layout.item_icon, parent, false)
        return IconViewHolder(view)
    }

    override fun onBindViewHolder(holder: IconViewHolder, position: Int) {
        holder.imageView.setImageResource(images[position])

        holder.itemView.setOnClickListener {
            onItemClick(position)
        }
    }

    override fun getItemCount() = images.size
}