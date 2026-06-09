package com.example.viewmodel

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SvgDatabase
import com.example.data.SvgDraft
import com.example.data.SvgRepository
import com.example.model.*
import com.example.parser.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SvgViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SvgRepository

    init {
        val database = SvgDatabase.getDatabase(application)
        repository = SvgRepository(database.svgDraftDao())
    }

    // List of saved drafts from Room DB
    val savedDrafts: StateFlow<List<SvgDraft>> = repository.allDrafts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Current Active SVG Scene
    private val _sceneState = MutableStateFlow<SvgScene>(
        SvgParser.parseSvg(SvgParser.SUNSET_MOUNTAINS)
    )
    val sceneState: StateFlow<SvgScene> = _sceneState.asStateFlow()

    // Current Active XML representation
    private val _xmlCode = MutableStateFlow<String>(SvgParser.SUNSET_MOUNTAINS)
    val xmlCode: StateFlow<String> = _xmlCode.asStateFlow()

    // Active selected SVG node for properties editing
    private val _selectedNode = MutableStateFlow<SvgNode?>(null)
    val selectedNode: StateFlow<SvgNode?> = _selectedNode.asStateFlow()

    // Error messages when loading / editing custom XML code
    private val _xmlParseError = MutableStateFlow<String?>(null)
    val xmlParseError: StateFlow<String?> = _xmlParseError.asStateFlow()

    // Zoom and pan properties of the visual editor viewport
    private val _zoomScale = MutableStateFlow(1f)
    val zoomScale: StateFlow<Float> = _zoomScale.asStateFlow()

    private val _panOffset = MutableStateFlow(Pair(0f, 0f))
    val panOffset: StateFlow<Pair<Float, Float>> = _panOffset.asStateFlow()

    fun resetZoom() {
        _zoomScale.value = 1f
        _panOffset.value = Pair(0f, 0f)
    }

    fun updateZoom(factor: Float) {
        _zoomScale.value = (_zoomScale.value * factor).coerceIn(0.2f, 8f)
    }

    fun updatePan(dx: Float, dy: Float) {
        val current = _panOffset.value
        _panOffset.value = Pair(current.first + dx, current.second + dy)
    }

    // Selects a node from hit testing
    fun selectNodeAt(x: Float, y: Float) {
        val currentScene = _sceneState.value
        // Search backwards (from front layout elements to back layout elements)
        val hit = currentScene.nodes.reversed().find { it.hitTest(x, y) }
        _selectedNode.value = hit
    }

    fun selectNode(node: SvgNode?) {
        _selectedNode.value = node
    }

    // Load an SVG preset
    fun loadPreset(xml: String) {
        _xmlParseError.value = null
        try {
            val scene = SvgParser.parseSvg(xml)
            _sceneState.value = scene
            _xmlCode.value = xml
            _selectedNode.value = null
            resetZoom()
        } catch (e: Exception) {
            _xmlParseError.value = "Failed to parse preset: ${e.localizedMessage}"
        }
    }

    // Apply direct code changes
    fun applyXmlCode(xml: String): Boolean {
        _xmlParseError.value = null
        return try {
            val scene = SvgParser.parseSvg(xml)
            _sceneState.value = scene
            _xmlCode.value = xml
            // Re-select previously selected node if it still exists
            val currentSelected = _selectedNode.value
            if (currentSelected != null) {
                _selectedNode.value = scene.nodes.find { it.id == currentSelected.id }
            }
            true
        } catch (e: Exception) {
            _xmlParseError.value = "Syntax Error: ${e.localizedMessage}"
            false
        }
    }

    // Synchronize current scene nodes back to XML state
    private fun syncToXml() {
        val currentScene = _sceneState.value
        _xmlCode.value = SvgParser.makeXml(currentScene)
    }

    // Delete selected node
    fun deleteSelectedNode() {
        val nodeToDelete = _selectedNode.value ?: return
        val currentScene = _sceneState.value
        val updatedNodes = currentScene.nodes.filter { it.id != nodeToDelete.id }
        _sceneState.value = currentScene.copy(nodes = updatedNodes)
        _selectedNode.value = null
        syncToXml()
    }

    // Duplicate selected node
    fun duplicateSelectedNode() {
        val nodeToDup = _selectedNode.value ?: return
        val currentScene = _sceneState.value
        val newId = "${nodeToDup.id.substringBeforeLast("_")}_dup_${System.currentTimeMillis() % 1000}"
        val dupNode = nodeToDup.duplicate(newId)
        
        val updatedNodes = currentScene.nodes.toMutableList()
        val index = updatedNodes.indexOfFirst { it.id == nodeToDup.id }
        if (index != -1) {
            // insert duplicate right in front of original
            updatedNodes.add(index + 1, dupNode)
        } else {
            updatedNodes.add(dupNode)
        }
        _sceneState.value = currentScene.copy(nodes = updatedNodes)
        _selectedNode.value = dupNode
        syncToXml()
    }

    // Add a new node to the viewport center
    fun addNode(shapeType: String) {
        val currentScene = _sceneState.value
        val centerX = currentScene.viewBoxWidth / 2f
        val centerY = currentScene.viewBoxHeight / 2f
        val idToken = System.currentTimeMillis() % 1000

        val newNode: SvgNode = when (shapeType) {
            "Rectangle" -> SvgRect(
                id = "rect_$idToken",
                x = centerX - 50f,
                y = centerY - 50f,
                width = 100f,
                height = 100f,
                fill = "#00D2C4",
                stroke = "#ffffff",
                strokeWidth = 2f,
                rx = 10f,
                ry = 10f
            )
            "Circle" -> SvgCircle(
                id = "circle_$idToken",
                cx = centerX,
                cy = centerY,
                r = 50f,
                fill = "#FF5722",
                stroke = "#ffffff",
                strokeWidth = 2f
            )
            "Line" -> SvgLine(
                id = "line_$idToken",
                x1 = centerX - 80f,
                y1 = centerY - 80f,
                x2 = centerX + 80f,
                y2 = centerY + 80f,
                fill = null,
                stroke = "#FFEB3B",
                strokeWidth = 4f
            )
            "Text" -> SvgText(
                id = "text_$idToken",
                x = centerX - 60f,
                y = centerY,
                textValue = "New Text",
                fontSize = 24f,
                fill = "#ffffff",
                stroke = null,
                strokeWidth = null
            )
            "Path" -> SvgPath(
                id = "path_$idToken",
                // Draws a simple glowing star polygon path
                pathData = "M ${centerX} ${centerY - 60} L ${centerX + 18} ${centerY - 18} L ${centerX + 60} ${centerY - 18} L ${centerX + 26} ${centerY + 8} L ${centerX + 40} ${centerY + 50} L ${centerX} ${centerY + 24} L ${centerX - 40} ${centerY + 50} L ${centerX - 26} ${centerY + 8} L ${centerX - 60} ${centerY - 18} L ${centerX - 18} ${centerY - 18} Z",
                fill = "#FF007F",
                stroke = "#FFFFFF",
                strokeWidth = 2f
            )
            else -> return
        }

        val updatedNodes = currentScene.nodes + newNode
        _sceneState.value = currentScene.copy(nodes = updatedNodes)
        _selectedNode.value = newNode
        syncToXml()
    }

    // Direct translation drag of selected element
    fun dragSelectedNode(dx: Float, dy: Float) {
        val selected = _selectedNode.value ?: return
        selected.updatePositionAndSize(dx, dy, 0f, 0f)
        
        // Trigger state refresh
        val currentScene = _sceneState.value
        _sceneState.value = currentScene.copy(nodes = currentScene.nodes.toList())
        syncToXml()
    }

    // Modify selected node properties
    fun updateSelectedNodeProperty(update: (SvgNode) -> Unit) {
        val selected = _selectedNode.value ?: return
        update(selected)
        
        // Trigger scene states refresh
        val currentScene = _sceneState.value
        _sceneState.value = currentScene.copy(nodes = currentScene.nodes.toList())
        syncToXml()
    }

    // Order elements layers
    enum class DepthDirection {
        BRING_TO_FRONT,
        SEND_TO_BACK,
        MOVE_UP,
        MOVE_DOWN
    }

    fun moveSelectedNodeDepth(direction: DepthDirection) {
        val selected = _selectedNode.value ?: return
        val currentScene = _sceneState.value
        val list = currentScene.nodes.toMutableList()
        val index = list.indexOfFirst { it.id == selected.id }
        if (index == -1) return

        when (direction) {
            DepthDirection.BRING_TO_FRONT -> {
                if (index < list.size - 1) {
                    val item = list.removeAt(index)
                    list.add(item)
                }
            }
            DepthDirection.SEND_TO_BACK -> {
                if (index > 0) {
                    val item = list.removeAt(index)
                    list.add(0, item)
                }
            }
            DepthDirection.MOVE_UP -> {
                if (index < list.size - 1) {
                    val item = list.removeAt(index)
                    list.add(index + 1, item)
                }
            }
            DepthDirection.MOVE_DOWN -> {
                if (index > 0) {
                    val item = list.removeAt(index)
                    list.add(index - 1, item)
                }
            }
        }

        _sceneState.value = currentScene.copy(nodes = list)
        syncToXml()
    }

    // Create a generic blank SVG coordinate system
    fun createNewCanvas(width: Int, height: Int) {
        val blankSvg = """<?xml version="1.0" encoding="UTF-8"?>
<svg viewBox="0 0 $width $height" xmlns="http://www.w3.org/2000/svg">
  <rect id="canvas_bg" x="0" y="0" width="$width" height="$height" fill="#121214" />
</svg>"""
        _sceneState.value = SvgParser.parseSvg(blankSvg)
        _xmlCode.value = blankSvg
        _selectedNode.value = null
        resetZoom()
    }

    // Draft persistence handlers
    fun saveDraftToDb(title: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val xml = _xmlCode.value
            val draft = SvgDraft(
                title = title.ifBlank { "Untitled Vector" },
                svgXml = xml,
                lastModified = System.currentTimeMillis()
            )
            repository.insertDraft(draft)
            onComplete()
        }
    }

    fun deleteDraftFromDb(id: Int) {
        viewModelScope.launch {
            repository.deleteById(id)
        }
    }
}
