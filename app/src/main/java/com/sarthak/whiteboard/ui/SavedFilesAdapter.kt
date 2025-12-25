package com.sarthak.whiteboard.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.sarthak.whiteboard.R
import com.sarthak.whiteboards.models.WhiteboardFile

class SavedFilesAdapter(
    private val onClick: (String) -> Unit
) : ListAdapter<WhiteboardFile, SavedFilesAdapter.ViewHolder>(Diff) {

    object Diff : DiffUtil.ItemCallback<WhiteboardFile>() {
        override fun areItemsTheSame(a: WhiteboardFile, b: WhiteboardFile) =
            a.fileName == b.fileName

        override fun areContentsTheSame(a: WhiteboardFile, b: WhiteboardFile) =
            a == b
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(R.id.fileName)

        fun bind(item: WhiteboardFile) {
            name.text = item.fileName
            itemView.setOnClickListener {
                onClick(item.fileName)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_saved_file, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}
