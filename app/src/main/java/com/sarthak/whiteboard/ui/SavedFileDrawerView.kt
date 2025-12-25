package com.sarthak.whiteboard.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.sarthak.whiteboard.R
import com.sarthak.whiteboards.models.WhiteboardFile

class SavedFileDrawerView(
    context: Context,
    private val onFileClick: (String) -> Unit,
    private val onDismiss: () -> Unit
) : FrameLayout(context) {

    private val adapter = SavedFilesAdapter {
        onFileClick(it)
        onDismiss()
    }

    private val recyclerView: RecyclerView
    private val emptyView: TextView

    init {
        LayoutInflater.from(context).inflate(R.layout.view_saved_file_drawer, this, true)
        recyclerView = findViewById(R.id.recyclerView)
        emptyView = findViewById(R.id.emptyView)

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(context)

        findViewById<View>(R.id.btnClose).setOnClickListener {
            onDismiss()
        }
    }

    fun submitList(files: List<WhiteboardFile>) {
        adapter.submitList(files)
        emptyView.visibility = if (files.isEmpty()) View.VISIBLE else View.GONE
    }
}
