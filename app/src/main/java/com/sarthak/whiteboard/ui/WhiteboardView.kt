package com.sarthak.whiteboard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import com.sarthak.whiteboard.models.DrawItem
import com.sarthak.whiteboards.models.Point
import com.sarthak.whiteboards.models.ShapeModel
import com.sarthak.whiteboards.models.ShapeType
import com.sarthak.whiteboards.models.StrokeModel
import com.sarthak.whiteboards.models.TextModel
import com.sarthak.whiteboards.models.ToolMode
import com.sarthak.whiteboards.viewmodels.WhiteboardViewModel
import kotlin.math.cos
import kotlin.math.sin

class WhiteboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    lateinit var viewModel: WhiteboardViewModel
    private var previewShapeStart: Point? = null
    private var previewShapeEnd: Point? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawContent(canvas, applyTransform = true)
    }

    private fun drawStroke(canvas: Canvas, stroke: StrokeModel) {
        paint.strokeWidth = stroke.width
        paint.color =
            if (stroke.color == "ERASER") Color.WHITE
            else Color.parseColor(stroke.color)

        paint.xfermode =
            if (stroke.color == "ERASER")
                PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            else null

        val path = Path()
        stroke.points.firstOrNull()?.let {
            path.moveTo(it.x, it.y)
            stroke.points.drop(1).forEach { p ->
                path.lineTo(p.x, p.y)
            }
            canvas.drawPath(path, paint)
        }
        paint.xfermode = null
    }

    private fun drawShape(canvas: Canvas, shape: ShapeModel) {
        paint.color = Color.parseColor(shape.color)
        paint.strokeWidth = shape.width
        paint.style = Paint.Style.STROKE

        val left = shape.topLeft.x
        val top = shape.topLeft.y
        val right = shape.bottomRight.x
        val bottom = shape.bottomRight.y

        when (shape.type) {
            ShapeType.RECTANGLE ->
                canvas.drawRect(left, top, right, bottom, paint)

            ShapeType.CIRCLE ->
                canvas.drawOval(left, top, right, bottom, paint)

            ShapeType.LINE ->
                canvas.drawLine(left, top, right, bottom, paint)

            ShapeType.POLYGON ->
                drawPentagon(canvas, left, top, right, bottom)
        }
    }

    private fun drawPreviewShape(canvas: Canvas) {
        val start = previewShapeStart ?: return
        val end = previewShapeEnd ?: return

        paint.apply {
            color = Color.parseColor("#BDBDBD")
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }

        when (viewModel.selectedShapeType) {
            ShapeType.RECTANGLE ->
                canvas.drawRect(start.x, start.y, end.x, end.y, paint)

            ShapeType.CIRCLE ->
                canvas.drawOval(start.x, start.y, end.x, end.y, paint)

            ShapeType.LINE ->
                canvas.drawLine(start.x, start.y, end.x, end.y, paint)

            ShapeType.POLYGON ->
                drawPentagon(canvas, start.x, start.y, end.x, end.y)
        }

        paint.pathEffect = null
    }

    private fun drawPentagon(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val cx = (l + r) / 2
        val cy = (t + b) / 2
        val rx = (r - l) / 2 * 0.85f
        val ry = (b - t) / 2 * 0.85f

        val path = android.graphics.Path()
        for (i in 0..4) {
            val angle = Math.toRadians((i * 72 - 90).toDouble())
            val x = (cx + cos(angle) * rx).toFloat()
            val y = (cy + sin(angle) * ry).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawText(canvas: Canvas, text: TextModel) {
        textPaint.color = Color.parseColor(text.color)
        textPaint.textSize = text.size
        canvas.drawText(
            text.text,
            text.position.x,
            text.position.y,
            textPaint
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val point = Point(event.x, event.y)

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                when (viewModel.toolMode) {
                    ToolMode.DRAW -> viewModel.startStroke(point)
                    ToolMode.ERASE -> viewModel.startEraser(point)
                    ToolMode.SHAPE -> {
                        previewShapeStart = point
                        previewShapeEnd = point
                        viewModel.startShape(point)
                    }
                    ToolMode.TEXT -> {
                        showTextDialog(point)
                    }
                    else -> {}
                }
            }

            MotionEvent.ACTION_MOVE -> {
                when (viewModel.toolMode) {
                    ToolMode.DRAW -> viewModel.continueStroke(point)
                    ToolMode.ERASE -> viewModel.updateEraser(point)
                    ToolMode.SHAPE -> {
                        previewShapeEnd = point
                        invalidate()
                    }
                    else -> {}
                }
            }

            MotionEvent.ACTION_UP -> {
                when (viewModel.toolMode) {
                    ToolMode.DRAW -> viewModel.endStroke()
                    ToolMode.ERASE -> viewModel.endEraser()
                    ToolMode.SHAPE -> {
                        previewShapeStart?.let { start ->
                            viewModel.endShape(point)
                        }
                        previewShapeStart = null
                        previewShapeEnd = null
                        invalidate()
                    }
                    else -> {}
                }
            }
        }

        invalidate()
        return true
    }

    private fun drawContent(
        canvas: Canvas,
        applyTransform: Boolean
    ) {
        canvas.save()

        if (applyTransform) {
            canvas.translate(viewModel.offset.x, viewModel.offset.y)
            canvas.scale(viewModel.scale, viewModel.scale)
        }

        viewModel.uiState.value.drawItems.forEach { item ->
            when (item) {
                is DrawItem.Stroke -> drawStroke(canvas, item.stroke)
                is DrawItem.Shape -> drawShape(canvas, item.shape)
                is DrawItem.Text  -> drawText(canvas, item.text)
            }
        }
        drawPreviewShape(canvas)

        canvas.restore()
    }

    fun exportBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        drawContent(canvas, applyTransform = false)

        return bitmap
    }

    private fun showTextDialog(position: Point) {
        val input = EditText(context)

        AlertDialog.Builder(context)
            .setTitle("Add Text")
            .setView(input)
            .setPositiveButton("Add") { _, _ ->
                viewModel.addText(input.text.toString(), position)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

}
