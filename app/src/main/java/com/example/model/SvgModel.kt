package com.example.model

import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.PathParser
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// Color parser and formatting functions
fun parseSvgColor(colorStr: String?): Color? {
    if (colorStr == null) return null
    val c = colorStr.trim().lowercase()
    if (c == "none" || c == "transparent") return null
    
    return try {
        if (c.startsWith("#")) {
            val hex = c.substring(1)
            when (hex.length) {
                3 -> { // #RGB
                    val r = hex[0].toString().repeat(2).toInt(16)
                    val g = hex[1].toString().repeat(2).toInt(16)
                    val b = hex[2].toString().repeat(2).toInt(16)
                    Color(r,  g, b, 255)
                }
                4 -> { // #RGBA
                    val r = hex[0].toString().repeat(2).toInt(16)
                    val g = hex[1].toString().repeat(2).toInt(16)
                    val b = hex[2].toString().repeat(2).toInt(16)
                    val a = hex[3].toString().repeat(2).toInt(16)
                    Color(r, g, b, a)
                }
                6 -> { // #RRGGBB
                    val r = hex.substring(0, 2).toInt(16)
                    val g = hex.substring(2, 4).toInt(16)
                    val b = hex.substring(4, 6).toInt(16)
                    Color(r, g, b, 255)
                }
                8 -> { // #RRGGBBAA
                    val r = hex.substring(0, 2).toInt(16)
                    val g = hex.substring(2, 4).toInt(16)
                    val b = hex.substring(4, 6).toInt(16)
                    val a = hex.substring(6, 8).toInt(16)
                    Color(r, g, b, a)
                }
                else -> Color.Black
            }
        } else {
            when (c) {
                "red" -> Color.Red
                "green" -> Color(0xFF4CAF50)
                "blue" -> Color(0xFF2196F3)
                "black" -> Color.Black
                "white" -> Color.White
                "yellow" -> Color.Yellow
                "cyan" -> Color.Cyan
                "magenta" -> Color.Magenta
                "gray", "grey" -> Color.Gray
                "darkgray", "darkgrey" -> Color.DarkGray
                "lightgray", "lightgrey" -> Color(0xFFD3D3D3)
                "orange" -> Color(0xFFFF9800)
                "purple" -> Color(0xFF9C27B0)
                "pink" -> Color(0xFFE91E63)
                "indigo" -> Color(0xFF3F51B5)
                "teal" -> Color(0xFF009688)
                "lime" -> Color(0xFFCDDC39)
                "brown" -> Color(0xFF795548)
                else -> Color.Black
            }
        }
    } catch (e: Exception) {
        Color.Black
    }
}

fun colorToSvgHex(color: Color?): String {
    if (color == null) return "none"
    val a = (color.alpha * 255).toInt()
    val r = (color.red * 255).toInt()
    val g = (color.green * 255).toInt()
    val b = (color.blue * 255).toInt()
    return if (a == 255) {
        String.format("#%02X%02X%02X", r, g, b)
    } else {
        // SVG hexadecimal with alpha is formatted as hex-8 RRGGBBAA
        String.format("#%02X%02X%02X%02X", r, g, b, a)
    }
}

// Distance helper from a point to a line segment
private fun pointToLineDistance(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val l2 = (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1)
    if (l2 == 0f) return sqrt(((px - x1) * (px - x1) + (py - y1) * (py - y1)))
    
    var t = ((px - x1) * (x2 - x1) + (py - y1) * (y2 - y1)) / l2
    t = max(0f, min(1f, t))
    
    val projX = x1 + t * (x2 - x1)
    val projY = y1 + t * (y2 - y1)
    
    return sqrt(((px - projX) * (px - projX) + (py - projY) * (py - projY)))
}

sealed class SvgNode {
    abstract val id: String
    abstract var fill: String?
    abstract var stroke: String?
    abstract var strokeWidth: Float?
    abstract val type: String

    abstract fun toXml(): String
    abstract fun hitTest(px: Float, py: Float): Boolean
    abstract fun updatePositionAndSize(dx: Float, dy: Float, dw: Float, dh: Float)
    abstract fun duplicate(newId: String): SvgNode

    protected fun fillXml(): String = fill?.let { " fill=\"$it\"" } ?: ""
    protected fun strokeXml(): String = stroke?.let { " stroke=\"$it\"" } ?: ""
    protected fun strokeWidthXml(): String = strokeWidth?.let { " stroke-width=\"$it\"" } ?: ""
}

data class SvgRect(
    override val id: String,
    var x: Float,
    var y: Float,
    var width: Float,
    var height: Float,
    override var fill: String?,
    override var stroke: String?,
    override var strokeWidth: Float?,
    var rx: Float = 0f,
    var ry: Float = 0f
) : SvgNode() {
    override val type = "Rectangle"

    override fun toXml(): String {
        val rxStr = if (rx > 0f) " rx=\"$rx\"" else ""
        val ryStr = if (ry > 0f) " ry=\"$ry\"" else ""
        return "  <rect id=\"$id\" x=\"$x\" y=\"$y\" width=\"$width\" height=\"$height\"${fillXml()}${strokeXml()}${strokeWidthXml()}$rxStr$ryStr />"
    }

    override fun hitTest(px: Float, py: Float): Boolean {
        return px >= x && px <= x + width && py >= y && py <= y + height
    }

    override fun updatePositionAndSize(dx: Float, dy: Float, dw: Float, dh: Float) {
        x += dx
        y += dy
        width = max(5f, width + dw)
        height = max(5f, height + dh)
    }

    override fun duplicate(newId: String): SvgNode {
        return copy(id = newId, x = x + 20f, y = y + 20f)
    }
}

data class SvgCircle(
    override val id: String,
    var cx: Float,
    var cy: Float,
    var r: Float,
    override var fill: String?,
    override var stroke: String?,
    override var strokeWidth: Float?
) : SvgNode() {
    override val type = "Circle"

    override fun toXml(): String {
        return "  <circle id=\"$id\" cx=\"$cx\" cy=\"$cy\" r=\"$r\"${fillXml()}${strokeXml()}${strokeWidthXml()} />"
    }

    override fun hitTest(px: Float, py: Float): Boolean {
        val dist = sqrt(((px - cx) * (px - cx) + (py - cy) * (py - cy)))
        return dist <= r
    }

    override fun updatePositionAndSize(dx: Float, dy: Float, dw: Float, dh: Float) {
        cx += dx
        cy += dy
        r = max(2f, r + (dw + dh) / 2f)
    }

    override fun duplicate(newId: String): SvgNode {
        return copy(id = newId, cx = cx + 20f, cy = cy + 20f)
    }
}

data class SvgLine(
    override val id: String,
    var x1: Float,
    var y1: Float,
    var x2: Float,
    var y2: Float,
    override var fill: String?,
    override var stroke: String?,
    override var strokeWidth: Float?
) : SvgNode() {
    override val type = "Line"

    override fun toXml(): String {
        return "  <line id=\"$id\" x1=\"$x1\" y1=\"$y1\" x2=\"$x2\" y2=\"$y2\"${strokeXml()}${strokeWidthXml()} />"
    }

    override fun hitTest(px: Float, py: Float): Boolean {
        val width = strokeWidth ?: 2f
        val distance = pointToLineDistance(px, py, x1, y1, x2, y2)
        return distance <= max(width, 16f) // generous hitbox for thinner lines
    }

    override fun updatePositionAndSize(dx: Float, dy: Float, dw: Float, dh: Float) {
        x1 += dx
        y1 += dy
        x2 += dx + dw
        y2 += dy + dh
    }

    override fun duplicate(newId: String): SvgNode {
        return copy(id = newId, x1 = x1 + 20f, y1 = y1 + 20f, x2 = x2 + 20f, y2 = y2 + 20f)
    }
}

data class SvgPath(
    override val id: String,
    var pathData: String,
    override var fill: String?,
    override var stroke: String?,
    override var strokeWidth: Float?
) : SvgNode() {
    override val type = "Path"

    // Lazy bounded cache to avoid re-parsing on every hit test frame
    @Transient
    private var lastBounds: RectF? = null

    override fun toXml(): String {
        return "  <path id=\"$id\" d=\"$pathData\"${fillXml()}${strokeXml()}${strokeWidthXml()} />"
    }

    override fun hitTest(px: Float, py: Float): Boolean {
        val bounds = lastBounds ?: try {
            val androidPath = PathParser.createPathFromPathData(pathData)
            val rectF = RectF()
            androidPath.computeBounds(rectF, true)
            lastBounds = rectF
            rectF
        } catch (e: Exception) {
            null
        }

        if (bounds != null) {
            // Expand path selection bound for easier interaction if they are very thin lines
            val padding = max(10f, strokeWidth ?: 5f)
            return px >= bounds.left - padding && px <= bounds.right + padding &&
                   py >= bounds.top - padding && py <= bounds.bottom + padding
        }
        return false
    }

    override fun updatePositionAndSize(dx: Float, dy: Float, dw: Float, dh: Float) {
        // For paths, updating position implies scaling or translating coordinates.
        // Translating coordinates inside the string has some complexity.
        // An elegant solution: scale and offset are applied dynamically, OR we parse its translate points!
        // To make it easy and robust: parse path commands and offset all M/L/C commands,
        // or support direct coordinate shifts if needed. Let's build a quick offset updater!
        try {
            val offsetData = offsetPathData(pathData, dx, dy, dw, dh)
            if (offsetData.isNotBlank()) {
                pathData = offsetData
                lastBounds = null // clear bound cache
            }
        } catch (e: Exception) {
            // Fallback: don't crash, keep data intact
        }
    }

    override fun duplicate(newId: String): SvgNode {
        // Shift a bit for duplicates
        val offsetData = try { offsetPathData(pathData, 20f, 20f, 0f, 0f) } catch (e: Exception) { pathData }
        return copy(id = newId, pathData = offsetData)
    }

    // High performance shift of path coordinates
    private fun offsetPathData(data: String, dx: Float, dy: Float, dw: Float, dh: Float): String {
        // Match numbers in path data and offset them
        // Let's implement a simple coordinate shifter for path commands. We parse float tokens
        val regex = Regex("([0-9.-]+)")
        var count = 0
        val isTranslationOnly = dw == 0f && dh == 0f
        
        // Find M, L, C, etc. and shift points. M x y, L x y
        // For a safe translation, we can parse relative versus absolute, or we can just shift all X/Y.
        // Let's build a clean tokenizer that detects absolute coordinates and offsets them
        val tokens = data.split(Regex("(?=[A-Za-z])|\\s+|,")).filter { it.isNotBlank() }
        val newPath = StringBuilder()
        var currentCmd = ' '
        var paramIdx = 0
        
        for (token in tokens) {
            val firstChar = token[0]
            if (firstChar.isLetter()) {
                currentCmd = firstChar
                paramIdx = 0
                newPath.append(token).append(" ")
            } else {
                val value = token.toFloatOrNull()
                if (value != null) {
                    // Decide whether it's an X or Y parameter based on the command
                    val isX = isXParameter(currentCmd, paramIdx)
                    val newValue = if (isX) {
                        if (isTranslationOnly) value + dx else value + dx + (value * (dw / 100f))
                    } else {
                        if (isTranslationOnly) value + dy else value + dy + (value * (dh / 100f))
                    }
                    newPath.append(String.format("%.1f", newValue)).append(" ")
                    paramIdx++
                } else {
                    newPath.append(token).append(" ")
                }
            }
        }
        return newPath.toString().trim()
    }

    private fun isXParameter(cmd: Char, idx: Int): Boolean {
        val upper = cmd.uppercaseChar()
        return when (upper) {
            'H' -> true
            'V' -> false
            'M', 'L', 'T' -> idx % 2 == 0
            'S', 'Q' -> idx % 2 == 0 // rx, ry, x, y (S: x1, y1, x, y)
            'C' -> idx % 2 == 0 // x1, y1, x2, y2, x, y
            'A' -> idx == 5 || idx == 0 // rx, ry, rotation, large-arc, sweep, x, y -> x is 5th param? (0-indexed rx:0, ry:1, rot:2, large:3, sweep:4, x:5, y:6)
            else -> idx % 2 == 0
        }
    }
}

data class SvgText(
    override val id: String,
    var x: Float,
    var y: Float,
    var textValue: String,
    var fontSize: Float = 16f,
    override var fill: String?,
    override var stroke: String?,
    override var strokeWidth: Float?
) : SvgNode() {
    override val type = "Text"

    override fun toXml(): String {
        return "  <text id=\"$id\" x=\"$x\" y=\"$y\" font-size=\"$fontSize\"${fillXml()}${strokeXml()}${strokeWidthXml()}>$textValue</text>"
    }

    override fun hitTest(px: Float, py: Float): Boolean {
        // Text is drawn at starting baseline. Estimate size
        val approxWidth = textValue.length * fontSize * 0.55f
        val approxHeight = fontSize
        return px >= x && px <= x + approxWidth && py >= y - approxHeight && py <= y + (approxHeight * 0.2f)
    }

    override fun updatePositionAndSize(dx: Float, dy: Float, dw: Float, dh: Float) {
        x += dx
        y += dy
        fontSize = max(8f, fontSize + (dw + dh) / 2f)
    }

    override fun duplicate(newId: String): SvgNode {
        return copy(id = newId, x = x + 20f, y = y + 20f)
    }
}
