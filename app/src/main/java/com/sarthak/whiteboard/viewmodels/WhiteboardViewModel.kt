package com.sarthak.whiteboards.viewmodels

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sarthak.whiteboard.models.DrawItem
import com.sarthak.whiteboard.models.ResizeHandle
import com.sarthak.whiteboards.models.Point
import com.sarthak.whiteboards.models.ShapeModel
import com.sarthak.whiteboards.models.ShapeType
import com.sarthak.whiteboards.models.StrokeModel
import com.sarthak.whiteboards.models.TextModel
import com.sarthak.whiteboards.models.ToolMode
import com.sarthak.whiteboards.models.WhiteboardFile
import com.sarthak.whiteboards.models.WhiteboardState
import com.sarthak.whiteboards.services.WhiteBoardSavingServices
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min

@HiltViewModel
class WhiteboardViewModel @Inject constructor(private val storageServices: WhiteBoardSavingServices): ViewModel() {

    private val _uiState = MutableStateFlow(WhiteboardState())
    val uiState: StateFlow<WhiteboardState> = _uiState

    var toolMode: ToolMode = ToolMode.NONE
    var currentColor: String = "#000000"
    var currentStrokeWidth: Float = 6f
    var currentEraserStrokeWidth: Float = 6f
    var currentTextSize: Float = 6 * 10f
    var currentShapeStrokeWidth: Float = 6f
    var selectedShapeType: ShapeType = ShapeType.LINE


    private var currentStrokePoints = mutableListOf<Point>()
    private var currentEraserPoints = mutableListOf<Point>()
    private var shapeStartPoint: Point? = null

    private val undoStack = mutableListOf<WhiteboardState>()
    private val redoStack = mutableListOf<WhiteboardState>()

    private val _savedFiles = MutableStateFlow<List<WhiteboardFile>>(emptyList())
    val savedFiles: StateFlow<List<WhiteboardFile>> = _savedFiles

    var scale: Float = 1f
    var offset: Offset = Offset.Zero

    var selectedItemIndex: Int? = null
    var activeResizeHandle: ResizeHandle? = null


    fun startEraser(point: Point) {
        currentEraserPoints = mutableListOf(point)

        val stroke = StrokeModel(
            points = listOf(point),
            color = "ERASER",
            width = currentEraserStrokeWidth
        )

        _uiState.update {
            it.copy(
                drawItems = it.drawItems + DrawItem.Stroke(stroke)
            )
        }
    }

    fun updateEraser(point: Point) {
        currentEraserPoints.add(point)

        _uiState.update { state ->
            val updatedStroke = StrokeModel(
                points = currentEraserPoints.toList(),
                color = "ERASER",
                width = currentEraserStrokeWidth
            )

            state.copy(
                drawItems = state.drawItems.dropLast(1) + DrawItem.Stroke(updatedStroke)
            )
        }
    }

    fun endEraser() {
        currentEraserPoints.clear()
        saveCurrentStateToUndoStack()
    }

    fun startStroke(point: Point) {
        currentStrokePoints = mutableListOf(point)

        val stroke = StrokeModel(
            points = listOf(point),
            color = currentColor,
            width = currentStrokeWidth
        )

        _uiState.update {
            it.copy(
                drawItems = it.drawItems + DrawItem.Stroke(stroke)
            )
        }
    }

    fun continueStroke(point: Point) {
        currentStrokePoints.add(point)

        _uiState.update { state ->
            val updatedStroke = StrokeModel(
                points = currentStrokePoints.toList(),
                color = currentColor,
                width = currentStrokeWidth
            )

            state.copy(
                drawItems = state.drawItems.dropLast(1) + DrawItem.Stroke(updatedStroke)
            )
        }
    }

    fun endStroke() {
        currentStrokePoints.clear()
        saveCurrentStateToUndoStack()
    }

    fun startShape(point: Point) {
        shapeStartPoint = point
    }

    fun endShape(end: Point) {
        val start = shapeStartPoint ?: return

        val shape = ShapeModel(
            type = selectedShapeType,
            topLeft = start,
            bottomRight = end,
            color = currentColor,
            width = currentShapeStrokeWidth
        )

        _uiState.update {
            it.copy(
                drawItems = it.drawItems + DrawItem.Shape(shape)
            )
        }

        shapeStartPoint = null
        saveCurrentStateToUndoStack()
    }

    fun addText(text: String, position: Point) {
        val model = TextModel(
            text = text,
            position = position,
            color = currentColor,
            size = currentTextSize
        )

        _uiState.update {
            it.copy(
                drawItems = it.drawItems + DrawItem.Text(model)
            )
        }

        saveCurrentStateToUndoStack()
    }

    private fun saveCurrentStateToUndoStack() {
        redoStack.clear()
        undoStack.add(_uiState.value)
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            val last = undoStack.removeLast()
            redoStack.add(last)
            _uiState.value = undoStack.lastOrNull() ?: WhiteboardState()
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val redo = redoStack.removeLast()
            undoStack.add(redo)
            _uiState.value = redo
        }
    }

    fun clearBoard() {
        _uiState.value = WhiteboardState()
    }

    fun saveCurrentBoard() {
        viewModelScope.launch {
            val formatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val fileName = "whiteboard_${formatter.format(Date())}.json"
            storageServices.save(fileName, _uiState.value)
        }
    }

    fun refreshSavedFiles() {
        viewModelScope.launch {
            val files = storageServices.getAll()
            _savedFiles.value = files
        }
    }

    fun loadFile(fileName: String) {
        viewModelScope.launch {
            loadFromState(storageServices.load(fileName))
        }
    }

    private fun loadFromState(state: WhiteboardState) {
        _uiState.value = state
        undoStack.clear()
        redoStack.clear()
        undoStack.add(state)
    }

    fun exportAndShareBitmap(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            val filename = "Whiteboard_${System.currentTimeMillis()}.png"

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ) ?: return@launch

            resolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }

            val share = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(
                Intent.createChooser(share, "Share Whiteboard")
            )
        }
    }

    fun moveItem(index: Int, dx: Float, dy: Float) {
        _uiState.update { state ->
            val items = state.drawItems.toMutableList()

            items[index] = when (val item = items[index]) {
                is DrawItem.Shape -> item.copy(
                    shape = item.shape.copy(
                        topLeft = Point(item.shape.topLeft.x + dx, item.shape.topLeft.y + dy),
                        bottomRight = Point(item.shape.bottomRight.x + dx, item.shape.bottomRight.y + dy)
                    )
                )

                is DrawItem.Text -> item.copy(
                    text = item.text.copy(
                        position = Point(item.text.position.x + dx, item.text.position.y + dy)
                    )
                )

                else -> item
            }

            state.copy(drawItems = items)
        }
    }

    fun resizeShape(index: Int, dx: Float, dy: Float) {
        val handle = activeResizeHandle ?: return

        _uiState.update { state ->
            val items = state.drawItems.toMutableList()
            val item = items[index] as? DrawItem.Shape ?: return@update state

            val shape = item.shape
            val newShape = when (handle) {
                ResizeHandle.TOP_LEFT -> shape.copy(
                    topLeft = Point(shape.topLeft.x + dx, shape.topLeft.y + dy)
                )

                ResizeHandle.TOP_RIGHT -> shape.copy(
                    topLeft = Point(shape.topLeft.x, shape.topLeft.y + dy),
                    bottomRight = Point(shape.bottomRight.x + dx, shape.bottomRight.y)
                )

                ResizeHandle.BOTTOM_LEFT -> shape.copy(
                    topLeft = Point(shape.topLeft.x + dx, shape.topLeft.y),
                    bottomRight = Point(shape.bottomRight.x, shape.bottomRight.y + dy)
                )

                ResizeHandle.BOTTOM_RIGHT -> shape.copy(
                    bottomRight = Point(shape.bottomRight.x + dx, shape.bottomRight.y + dy)
                )
            }

            items[index] = item.copy(shape = newShape)
            state.copy(drawItems = items)
        }
    }

    fun deleteItem(index: Int) {
        _uiState.update { state ->
            val items = state.drawItems.toMutableList()
            if (index in items.indices) {
                items.removeAt(index)
            }
            state.copy(drawItems = items)
        }

        selectedItemIndex = null
        saveCurrentStateToUndoStack()
    }

}
