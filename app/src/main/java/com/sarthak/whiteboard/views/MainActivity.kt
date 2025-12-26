package com.sarthak.whiteboard.views

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.View
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.sarthak.whiteboard.R
import com.sarthak.whiteboard.databinding.ActivityMainBinding
import com.sarthak.whiteboard.ui.SavedFileDrawerView
import com.sarthak.whiteboard.ui.WhiteboardToolbarView
import com.sarthak.whiteboard.ui.WhiteboardView
import com.sarthak.whiteboards.models.Point
import com.sarthak.whiteboards.viewmodels.WhiteboardViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: WhiteboardViewModel by viewModels()
    private var isDrawerVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val whiteboardView = WhiteboardView(this).apply {
            viewModel = this@MainActivity.viewModel
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        binding.whiteboardCanvasContainer.addView(whiteboardView)

        val toolbarView = WhiteboardToolbarView(this).apply {
            bind(viewModel)
            onOpenFiles = { openDrawer() }
            onShare = {
                val bitmap = whiteboardView.exportBitmap()
                viewModel.exportAndShareBitmap(this@MainActivity, bitmap)
            }
        }
        binding.whiteboardToolbar.addView(toolbarView)

        lifecycleScope.launch {
            viewModel.uiState.collect {
                whiteboardView.invalidate()
            }
        }
        lifecycleScope.launchWhenStarted {
            viewModel.savedFiles.collect {
                (binding.savedFileDrawerContainer.getChildAt(0)
                        as? SavedFileDrawerView)?.submitList(it)
            }
        }
    }

    private fun openDrawer() {
        if (isDrawerVisible) return
        isDrawerVisible = true

        viewModel.refreshSavedFiles()

        binding.touchBlocker.visibility = View.VISIBLE
        binding.savedFileDrawerContainer.visibility = View.VISIBLE

        val drawer = SavedFileDrawerView(
            context = this,
            onFileClick = {
                viewModel.loadFile(it)
                closeDrawer()
            },
            onDismiss = { closeDrawer() }
        ).apply {
            submitList(viewModel.savedFiles.value)
        }

        binding.savedFileDrawerContainer.removeAllViews()
        binding.savedFileDrawerContainer.addView(drawer)
        binding.savedFileDrawerContainer.translationX = binding.savedFileDrawerContainer.width.toFloat()
        binding.savedFileDrawerContainer.animate()
            .translationX(0f)
            .setDuration(300)
            .start()
    }

    private fun closeDrawer() {
        if (!isDrawerVisible) return
        isDrawerVisible = false

        binding.savedFileDrawerContainer.animate()
            .translationX(binding.savedFileDrawerContainer.width.toFloat())
            .setDuration(300)
            .withEndAction {
                binding.savedFileDrawerContainer.visibility = View.GONE
                binding.touchBlocker.visibility = View.GONE
                binding.savedFileDrawerContainer.removeAllViews()
            }
            .start()
    }

}
