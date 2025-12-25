package com.sarthak.whiteboard.models

import com.sarthak.whiteboards.models.ShapeModel
import com.sarthak.whiteboards.models.StrokeModel
import com.sarthak.whiteboards.models.TextModel
import kotlinx.serialization.Serializable

@Serializable
sealed class DrawItem {
    @Serializable
    data class Stroke(val stroke: StrokeModel) : DrawItem()
    @Serializable
    data class Shape(val shape: ShapeModel) : DrawItem()
    @Serializable
    data class Text(val text: TextModel) : DrawItem()
}