🖊️ Interactive Whiteboard (Android)
A high-performance, interactive digital whiteboard engine built for Android, designed specifically for Interactive Flat Panels (IFP) and tablets.
The project delivers a fluid, low-latency drawing experience with vector-based strokes, shapes, text annotations, undo/redo, and persistent JSON storage.
This whiteboard is optimized for precision input (stylus / touch) and supports post-editability, unlike flat image-based solutions.

✨ Features
🎨 Fluid Drawing Engine
Real-time rendering using Android Canvas with optimized Path processing
Smooth freehand strokes with adjustable width and color
Designed for high-resolution, large displays

🧽 Intelligent Erasing
Pixel-accurate erasing using PorterDuff.Mode.CLEAR
Natural “real eraser” behavior instead of object deletion
Live eraser cursor preview with stroke-accurate radius

📐 Geometric Shapes
Fully vector-based rendering
Supported shapes:
Rectangle
Circle / Oval
Line
Polygon (Pentagon)
Shapes are draggable and resizable after creation

✏️ Text Annotation
Tap-to-place text anywhere on the canvas
Adjustable font size and color
Selectable text with:
Drag support
One-tap delete (✕ button)

↩️ Infinite History
Robust Undo / Redo stack management
Works seamlessly across strokes, shapes, erasing, and text edits

🖼️ Media Export
Export whiteboard as high-resolution PNG
Direct integration with Android MediaStore
Suitable for sharing or archiving

💾 Persistent Storage
Save and load whiteboards as JSON files
Entire board state is preserved for cross-session editing
No loss of quality or editability

🧠 Architecture Overview
The project follows MVVM (Model–View–ViewModel) and Clean Architecture principles.
UI remains reactive and stateless
Business logic is isolated and testable
Drawing state is immutable and serializable

🧩 Key Components
WhiteboardViewModel
The brain of the whiteboard.

Responsibilities:
Maintains the board state via MutableStateFlow
Handles drawing operations
Manages Undo / Redo stacks
Coordinates persistence and exports
Controls selection, dragging, and resizing logic

WhiteboardState
The single source of truth for the entire board.

data class WhiteboardState(
    val drawItems: List<DrawItem>
)
All strokes, shapes, and text elements are stored in a unified, ordered list to preserve z-index and drawing order.

DrawItem (Sealed Model)
A polymorphic representation of everything drawn on the board:
Stroke
Shape
Text

Dependency Injection (Hilt)
Hilt manages lifecycle-safe injection
WhiteBoardSavingServices is injected into the ViewModel

WhiteBoardSavingServices
Handles:
Saving the current board state to disk
Loading previously saved boards
JSON serialization / deserialization

📄 File Format (Saved State)
Whiteboards are stored in a custom JSON-based vector format.

Example Saved State:

{
  "drawItems": [
    {
      "type": "com.sarthak.whiteboard.models.DrawItem.Stroke",
      "stroke": {
        "points": [
          { "x": 410.0, "y": 224.0 },
          { "x": 412.7, "y": 224.0 },
          { "x": 429.0, "y": 223.0 },
          { "x": 459.1, "y": 220.0 }
        ],
        "color": "#000000",
        "width": 18.0
      }
    },
    {
      "type": "com.sarthak.whiteboard.models.DrawItem.Shape",
      "shape": {
        "type": "CIRCLE",
        "topLeft": { "x": 974.0, "y": 308.0 },
        "bottomRight": { "x": 1361.0, "y": 611.0 },
        "color": "#FF0000",
        "width": 17.0
      }
    },
    {
      "type": "com.sarthak.whiteboard.models.DrawItem.Text",
      "text": {
        "text": "sarthak.",
        "position": { "x": 853.0, "y": 836.0 },
        "color": "#00FF00",
        "size": 170.0
      }
    }
  ]
}

🚀 Use Cases
Interactive Flat Panels (IFP)
Classroom teaching tools
Digital brainstorming
Collaborative whiteboarding
Stylus-based drawing applications
