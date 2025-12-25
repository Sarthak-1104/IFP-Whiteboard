package com.sarthak.whiteboard.ui

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import androidx.core.content.ContextCompat
import com.sarthak.whiteboard.R
import com.sarthak.whiteboard.databinding.ViewWhiteboardToolbarBinding
import com.sarthak.whiteboards.models.ShapeType
import com.sarthak.whiteboards.models.ToolMode
import com.sarthak.whiteboards.viewmodels.WhiteboardViewModel

class WhiteboardToolbarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val binding = ViewWhiteboardToolbarBinding.inflate(LayoutInflater.from(context), this, true)
    private var firstColorView: View? = null

    private lateinit var viewModel: WhiteboardViewModel
    var onOpenFiles: (() -> Unit)? = null
    var onShare: (() -> Unit)? = null

    fun bind(viewModel: WhiteboardViewModel) {
        this.viewModel = viewModel

        setupTools()
        setupStrokeSeekBar()
        setupColors()
        setupShapes()
        setupActions()

        updateVisibility()
        binding.btnFreeHand.performClick()
        binding.btnLine.performClick()
        firstColorView?.performClick()
    }

    private fun setupTools() = with(binding) {

        val toolButtons = listOf(
            btnFreeHand, btnBrush, btnEraser, btnShape, btnText
        )

        fun selectTool(tool: ToolMode, button: View) {
            viewModel.toolMode = tool
            selectSingle(button, toolButtons)
            updateVisibility()
            updateStrokeSeekBar()
        }

        btnFreeHand.setOnClickListener { selectTool(ToolMode.NONE, btnFreeHand) }
        btnBrush.setOnClickListener { selectTool(ToolMode.DRAW, btnBrush) }
        btnEraser.setOnClickListener { selectTool(ToolMode.ERASE, btnEraser) }
        btnShape.setOnClickListener { selectTool(ToolMode.SHAPE, btnShape) }
        btnText.setOnClickListener { selectTool(ToolMode.TEXT, btnText) }
    }

    private fun updateStrokeSeekBar() = with(binding.strokeSeek) {
        progress = when (viewModel.toolMode) {
            ToolMode.DRAW -> viewModel.currentStrokeWidth.toInt()
            ToolMode.ERASE -> viewModel.currentEraserStrokeWidth.toInt()
            ToolMode.TEXT -> (viewModel.currentTextSize / 10).toInt()
            ToolMode.SHAPE -> viewModel.currentShapeStrokeWidth.toInt()
            else -> 0
        }
    }

    private fun setupStrokeSeekBar() = with(binding.strokeSeek) {
        max = 30

        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                when (viewModel.toolMode) {
                    ToolMode.DRAW -> viewModel.currentStrokeWidth = p.toFloat()
                    ToolMode.ERASE -> viewModel.currentEraserStrokeWidth = p.toFloat()
                    ToolMode.TEXT -> viewModel.currentTextSize = (p * 10).toFloat()
                    ToolMode.SHAPE -> viewModel.currentShapeStrokeWidth = p.toFloat()
                    else -> {}
                }
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }

    private fun setupColors() {

        val colors = listOf(
            Color.BLACK,
            Color.RED,
            Color.BLUE,
            Color.GREEN,
            Color.YELLOW,
            Color.MAGENTA
        )

        binding.colorContainer.removeAllViews()
        val colorItems = mutableListOf<FrameLayout>()

        colors.forEach { color ->

            val colorItem = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(40.dp, 40.dp).apply {
                    bottomMargin = 6.dp
                }
                background = ContextCompat.getDrawable(
                    context,
                    R.drawable.toolbar_button_bg
                )
                isClickable = true
                isFocusable = true
            }

            val colorDot = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    30.dp,
                    30.dp,
                    Gravity.CENTER
                )

                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
            }

            colorItem.addView(colorDot)
            colorItem.setOnClickListener {

                viewModel.currentColor = String.format("#%06X", 0xFFFFFF and color)

                colorItems.forEach { item ->
                    item.isSelected = false
                    (item.getChildAt(0) as View).alpha = 1f
                }
                colorItem.isSelected = true
            }

            colorItems.add(colorItem)
            binding.colorContainer.addView(colorItem)
        }
    }

    private fun setupShapes() = with(binding) {

        val shapeButtons = listOf(btnLine, btnCircle, btnRect, btnPolygon)

        fun selectShape(type: ShapeType, button: View) {
            viewModel.selectedShapeType = type
            selectSingle(button, shapeButtons)
        }

        btnLine.setOnClickListener { selectShape(ShapeType.LINE, btnLine) }
        btnCircle.setOnClickListener { selectShape(ShapeType.CIRCLE, btnCircle) }
        btnRect.setOnClickListener { selectShape(ShapeType.RECTANGLE, btnRect) }
        btnPolygon.setOnClickListener { selectShape(ShapeType.POLYGON, btnPolygon) }
    }

    private fun setupActions() = with(binding) {
        btnUndo.setOnClickListener { viewModel.undo() }
        btnRedo.setOnClickListener { viewModel.redo() }
        btnClear.setOnClickListener { viewModel.clearBoard() }
        btnOpen.setOnClickListener { onOpenFiles?.invoke() }
        btnSave.setOnClickListener { viewModel.saveCurrentBoard() }
        btnShare.setOnClickListener { onShare?.invoke() }
    }

    private fun updateVisibility() = with(binding) {

        val showStroke = viewModel.toolMode != ToolMode.NONE

        strokeLabel.visibility = if (showStroke) View.VISIBLE else View.GONE
        strokeSeek.visibility = strokeLabel.visibility

        val showColors = viewModel.toolMode != ToolMode.NONE && viewModel.toolMode != ToolMode.ERASE

        colorsLabel.visibility = if (showColors) View.VISIBLE else View.GONE
        colorContainer.visibility = colorsLabel.visibility

        val showShapes = viewModel.toolMode == ToolMode.SHAPE

        shapesLabel.visibility = if (showShapes) View.VISIBLE else View.GONE
        btnLine.visibility = shapesLabel.visibility
        btnCircle.visibility = shapesLabel.visibility
        btnRect.visibility = shapesLabel.visibility
        btnPolygon.visibility = shapesLabel.visibility
    }

    private val Int.dp: Int
        get() = (this * Resources.getSystem().displayMetrics.density).toInt()

    private fun selectSingle(view: View, group: List<View>) {
        group.forEach { it.isSelected = false }
        view.isSelected = true
    }
}

