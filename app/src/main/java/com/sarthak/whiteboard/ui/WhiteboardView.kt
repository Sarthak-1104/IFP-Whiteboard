package com.sarthak.whiteboard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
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
import com.sarthak.whiteboard.models.ResizeHandle
import com.sarthak.whiteboards.models.Point
import com.sarthak.whiteboards.models.ShapeModel
import com.sarthak.whiteboards.models.ShapeType
import com.sarthak.whiteboards.models.StrokeModel
import com.sarthak.whiteboards.models.TextModel
import com.sarthak.whiteboards.models.ToolMode
import com.sarthak.whiteboards.viewmodels.WhiteboardViewModel
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

class WhiteboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    lateinit var viewModel: WhiteboardViewModel
    private var previewShapeStart: Point? = null
    private var previewShapeEnd: Point? = null
    private var eraserCursorPoint: Point? = null
    private val HANDLE_SIZE = 20f
    private val DELETE_BUTTON_SIZE = 28f
    private var isDeletePressed = false

    private var lastTouch: Point? = null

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
        paint.reset()

        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = stroke.width

        if (stroke.color == "ERASER") {
            paint.color = Color.TRANSPARENT
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        } else {
            paint.color = Color.parseColor(stroke.color)
            paint.xfermode = null
        }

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
            strokeWidth = viewModel.currentShapeStrokeWidth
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
                    ToolMode.ERASE -> {
                        eraserCursorPoint = point
                        viewModel.startEraser(point)
                    }
                    ToolMode.SHAPE -> {
                        previewShapeStart = point
                        previewShapeEnd = point
                        viewModel.startShape(point)
                    }
                    ToolMode.TEXT -> {
                        showTextDialog(point)
                    }
                    ToolMode.NONE -> {
                        val items = viewModel.uiState.value.drawItems

                        viewModel.selectedItemIndex?.let { selectedIndex ->
                            val selectedItem = items.getOrNull(selectedIndex)
                            if (selectedItem is DrawItem.Text &&
                                isDeleteButtonHit(selectedItem.text, point)
                            ) {
                                viewModel.deleteItem(selectedIndex)
                                invalidate()
                                return true
                            }
                        }
                        val index = items.indexOfLast { item ->
                            when (item) {
                                is DrawItem.Shape -> {
                                    val handle = getResizeHandle(item.shape, point)
                                    if (handle != null) {
                                        viewModel.activeResizeHandle = handle
                                        true
                                    } else {
                                        item.shape.contains(point)
                                    }
                                }

                                is DrawItem.Text -> item.text.contains(point)

                                else -> false
                            }
                        }

                        viewModel.selectedItemIndex = if (index >= 0) index else null
                        lastTouch = point
                        invalidate()
                        return true
                    }
                }
            }

            MotionEvent.ACTION_MOVE -> {
                when (viewModel.toolMode) {
                    ToolMode.DRAW -> viewModel.continueStroke(point)
                    ToolMode.ERASE -> {
                        eraserCursorPoint = point
                        viewModel.updateEraser(point)
                    }
                    ToolMode.SHAPE -> {
                        previewShapeEnd = point
                        invalidate()
                    }
                    ToolMode.NONE -> {
                        val index = viewModel.selectedItemIndex ?: return true
                        val prev = lastTouch ?: run {
                            lastTouch = point
                            return true
                        }

                        val dx = point.x - prev.x
                        val dy = point.y - prev.y

                        if (viewModel.activeResizeHandle != null) {
                            viewModel.resizeShape(index, dx, dy)
                        } else {
                            viewModel.moveItem(index, dx, dy)
                        }

                        lastTouch = point
                        invalidate()
                        return true
                    }
                    else -> {}
                }
            }

            MotionEvent.ACTION_UP -> {
                when (viewModel.toolMode) {
                    ToolMode.DRAW -> viewModel.endStroke()
                    ToolMode.ERASE -> {
                        eraserCursorPoint = null
                        viewModel.endEraser()
                    }
                    ToolMode.SHAPE -> {
                        previewShapeStart?.let { start ->
                            viewModel.endShape(point)
                        }
                        previewShapeStart = null
                        previewShapeEnd = null
                        invalidate()
                    }
                    ToolMode.NONE -> {
                        viewModel.activeResizeHandle = null
                        lastTouch = null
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
        viewModel.selectedItemIndex?.let { index ->
            val item = viewModel.uiState.value.drawItems[index]
            drawSelectionOutline(canvas, item)

            if (viewModel.toolMode == ToolMode.NONE) {
                when (item) {
                    is DrawItem.Shape -> drawResizeHandles(canvas, item.shape)
                    is DrawItem.Text -> drawTextDeleteButton(canvas, item.text)
                    else -> {}
                }
            }
        }
        drawEraserCursor(canvas)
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

    private fun ShapeModel.contains(point: Point): Boolean {
        val left = min(topLeft.x, bottomRight.x)
        val right = max(topLeft.x, bottomRight.x)
        val top = min(topLeft.y, bottomRight.y)
        val bottom = max(topLeft.y, bottomRight.y)

        return point.x in left..right && point.y in top..bottom
    }

    private fun TextModel.contains(point: Point): Boolean {
        val width = text.length * size * 0.6f
        val height = size

        return point.x in position.x..(position.x + width) &&
                point.y in (position.y - height)..position.y
    }

    private fun drawSelectionOutline(canvas: Canvas, item: DrawItem) {
        paint.apply {
            color = Color.BLUE
            strokeWidth = 2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
        }

        when (item) {
            is DrawItem.Shape -> {
                canvas.drawRect(
                    item.shape.topLeft.x,
                    item.shape.topLeft.y,
                    item.shape.bottomRight.x,
                    item.shape.bottomRight.y,
                    paint
                )
            }

            is DrawItem.Text -> {
                val w = item.text.text.length * item.text.size * 0.6f
                val h = item.text.size
                canvas.drawRect(
                    item.text.position.x,
                    item.text.position.y - h,
                    item.text.position.x + w,
                    item.text.position.y,
                    paint
                )
            }

            else -> {}
        }

        paint.pathEffect = null
    }

    private fun drawResizeHandles(canvas: Canvas, shape: ShapeModel) {
        paint.apply {
            color = Color.BLUE
            style = Paint.Style.FILL
            pathEffect = null
        }

        val points = listOf(
            shape.topLeft,
            Point(shape.bottomRight.x, shape.topLeft.y),
            Point(shape.topLeft.x, shape.bottomRight.y),
            shape.bottomRight
        )

        points.forEach {
            canvas.drawRect(
                it.x - HANDLE_SIZE / 2,
                it.y - HANDLE_SIZE / 2,
                it.x + HANDLE_SIZE / 2,
                it.y + HANDLE_SIZE / 2,
                paint
            )
        }
    }

    private fun getResizeHandle(shape: ShapeModel, point: Point): ResizeHandle? {
        fun hit(p: Point) =
            abs(point.x - p.x) <= HANDLE_SIZE &&
                    abs(point.y - p.y) <= HANDLE_SIZE

        return when {
            hit(shape.topLeft) -> ResizeHandle.TOP_LEFT
            hit(Point(shape.bottomRight.x, shape.topLeft.y)) -> ResizeHandle.TOP_RIGHT
            hit(Point(shape.topLeft.x, shape.bottomRight.y)) -> ResizeHandle.BOTTOM_LEFT
            hit(shape.bottomRight) -> ResizeHandle.BOTTOM_RIGHT
            else -> null
        }
    }

    private fun drawEraserCursor(canvas: Canvas) {
        val point = eraserCursorPoint ?: return
        if (viewModel.toolMode != ToolMode.ERASE) return

        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.color = Color.BLACK
        paint.strokeWidth = resources.displayMetrics.density // 1dp
        paint.pathEffect = null
        paint.xfermode = null

        val radius = viewModel.currentEraserStrokeWidth / 2f
        canvas.drawCircle(point.x, point.y, radius, paint)
    }

    private fun drawTextDeleteButton(canvas: Canvas, text: TextModel) {
        val width = text.text.length * text.size * 0.6f
        val height = text.size

        val cx = text.position.x + width
        val cy = text.position.y - height

        paint.apply {
            reset()
            isAntiAlias = true
            style = Paint.Style.FILL
            color = Color.RED
        }

        canvas.drawCircle(cx, cy, DELETE_BUTTON_SIZE / 2, paint)

        paint.apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = 3f
        }

        val r = DELETE_BUTTON_SIZE / 4
        canvas.drawLine(cx - r, cy - r, cx + r, cy + r, paint)
        canvas.drawLine(cx - r, cy + r, cx + r, cy - r, paint)
    }

    private fun isDeleteButtonHit(text: TextModel, point: Point): Boolean {
        val width = text.text.length * text.size * 0.6f
        val height = text.size

        val cx = text.position.x + width
        val cy = text.position.y - height

        val dx = point.x - cx
        val dy = point.y - cy

        return dx * dx + dy * dy <= (DELETE_BUTTON_SIZE / 2).pow(2)
    }

}
