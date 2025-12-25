package com.sarthak.whiteboards.models

import com.sarthak.whiteboard.models.DrawItem
import kotlinx.serialization.Serializable

@Serializable
data class WhiteboardState(
    val drawItems: List<DrawItem> = emptyList()
)