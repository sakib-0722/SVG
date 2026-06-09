package com.example.parser

import com.example.model.*

object SvgParser {

    private fun extractAttribute(tagStr: String, attrName: String): String? {
        val regex = Regex("""$attrName\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        val match = regex.find(tagStr)
        return match?.groupValues?.get(1)
    }

    fun parseSvg(xml: String): SvgScene {
        val nodes = mutableListOf<SvgNode>()
        var viewBoxWidth = 600f
        var viewBoxHeight = 600f

        try {
            // 1. Extract viewBox size from <svg ...>
            val svgTagRegex = Regex("""<svg([^>]*)>""", RegexOption.IGNORE_CASE)
            val svgTagMatch = svgTagRegex.find(xml)
            if (svgTagMatch != null) {
                val attributes = svgTagMatch.groupValues[1]
                val viewBox = extractAttribute(attributes, "viewBox")
                if (viewBox != null) {
                    val parts = viewBox.trim().split(Regex("""\s+|,+""")).filter { it.isNotBlank() }
                    if (parts.size >= 4) {
                        viewBoxWidth = parts[2].toFloatOrNull() ?: 600f
                        viewBoxHeight = parts[3].toFloatOrNull() ?: 600f
                    }
                } else {
                    // Fallback to width/height properties
                    val w = extractAttribute(attributes, "width")?.replace("px", "")?.toFloatOrNull()
                    val h = extractAttribute(attributes, "height")?.replace("px", "")?.toFloatOrNull()
                    if (w != null) viewBoxWidth = w
                    if (h != null) viewBoxHeight = h
                }
            }

            // 2. Extract standard shapes
            // Let's locate all XML tags using a regex: <tag ... /> or <tag ...>...</tag>
            val xmlTagRegex = Regex("""<([a-zA-Z0-9]+)([^>]*)(?:/>|>(.*?)</\1>)""", RegexOption.DOT_MATCHES_ALL)
            var idCounter = 1

            xmlTagRegex.findAll(xml).forEach { matchResult ->
                val tagName = matchResult.groupValues[1].lowercase()
                val attributesStr = matchResult.groupValues[2]
                val innerText = matchResult.groupValues[3].trim()

                val id = extractAttribute(attributesStr, "id") ?: "${tagName}_${idCounter++}"
                val fill = extractAttribute(attributesStr, "fill")
                val stroke = extractAttribute(attributesStr, "stroke")
                val strokeWidth = extractAttribute(attributesStr, "stroke-width")?.toFloatOrNull()

                when (tagName) {
                    "rect" -> {
                        val x = extractAttribute(attributesStr, "x")?.toFloatOrNull() ?: 0f
                        val y = extractAttribute(attributesStr, "y")?.toFloatOrNull() ?: 0f
                        val width = extractAttribute(attributesStr, "width")?.toFloatOrNull() ?: 100f
                        val height = extractAttribute(attributesStr, "height")?.toFloatOrNull() ?: 100f
                        val rx = extractAttribute(attributesStr, "rx")?.toFloatOrNull() ?: 0f
                        val ry = extractAttribute(attributesStr, "ry")?.toFloatOrNull() ?: 0f
                        nodes.add(SvgRect(id, x, y, width, height, fill, stroke, strokeWidth, rx, ry))
                    }
                    "circle" -> {
                        val cx = extractAttribute(attributesStr, "cx")?.toFloatOrNull() ?: 0f
                        val cy = extractAttribute(attributesStr, "cy")?.toFloatOrNull() ?: 0f
                        val r = extractAttribute(attributesStr, "r")?.toFloatOrNull() ?: 50f
                        nodes.add(SvgCircle(id, cx, cy, r, fill, stroke, strokeWidth))
                    }
                    "line" -> {
                        val x1 = extractAttribute(attributesStr, "x1")?.toFloatOrNull() ?: 0f
                        val y1 = extractAttribute(attributesStr, "y1")?.toFloatOrNull() ?: 0f
                        val x2 = extractAttribute(attributesStr, "x2")?.toFloatOrNull() ?: 100f
                        val y2 = extractAttribute(attributesStr, "y2")?.toFloatOrNull() ?: 100f
                        nodes.add(SvgLine(id, x1, y1, x2, y2, fill, stroke, strokeWidth))
                    }
                    "path" -> {
                        val d = extractAttribute(attributesStr, "d") ?: ""
                        if (d.isNotBlank()) {
                            nodes.add(SvgPath(id, d, fill, stroke, strokeWidth))
                        }
                    }
                    "text" -> {
                        val x = extractAttribute(attributesStr, "x")?.toFloatOrNull() ?: 0f
                        val y = extractAttribute(attributesStr, "y")?.toFloatOrNull() ?: 0f
                        val fontSize = extractAttribute(attributesStr, "font-size")?.toFloatOrNull() ?: 16f
                        val content = if (innerText.isNotEmpty()) innerText else extractAttribute(attributesStr, "value") ?: "Text"
                        nodes.add(SvgText(id, x, y, content, fontSize, fill, stroke, strokeWidth))
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return SvgScene(viewBoxWidth, viewBoxHeight, nodes)
    }

    fun makeXml(scene: SvgScene): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n")
        sb.append("<svg viewBox=\"0 0 ${scene.viewBoxWidth.toInt()} ${scene.viewBoxHeight.toInt()}\" xmlns=\"http://www.w3.org/2000/svg\">\n")
        
        for (node in scene.nodes) {
            sb.append(node.toXml()).append("\n")
        }
        
        sb.append("</svg>")
        return sb.toString()
    }

    // Modern highly aesthetic presets
    val SUNSET_MOUNTAINS = """<?xml version="1.0" encoding="UTF-8"?>
<svg viewBox="0 0 800 600" xmlns="http://www.w3.org/2000/svg">
  <rect id="sky" x="0" y="0" width="800" height="600" fill="#2d124d" />
  <circle id="sunset_sun" cx="400" cy="360" r="140" fill="#FF5722" />
  <path id="back_mountain" d="M 120 450 L 350 200 L 520 380 L 680 180 L 800 320 L 800 450 L 120 450 Z" fill="#4d1a59" />
  <path id="front_mountain" d="M 0 520 L 180 320 L 420 540 L 580 340 L 800 560 L 800 600 L 0 600 Z" fill="#1b0c30" />
  <rect id="lake_ground" x="0" y="450" width="800" height="150" fill="#0d041c" />
  <line id="lake_ripple_1" x1="280" y1="480" x2="520" y2="480" stroke="#FF9800" stroke-width="3" />
  <line id="lake_ripple_2" x1="320" y1="510" x2="480" y2="510" stroke="#FF5722" stroke-width="2" />
  <line id="lake_ripple_3" x1="380" y1="540" x2="420" y2="540" stroke="#E91E63" stroke-width="1.5" />
  <text id="ambient_title" x="330" y="80" font-size="28" fill="#FFC107">COSMIC SUNSET</text>
  <circle id="star_1" cx="150" cy="120" r="3" fill="#ffffff" />
  <circle id="star_2" cx="680" cy="100" r="4" fill="#ffffff" />
  <circle id="star_3" cx="540" cy="160" r="2.5" fill="#ffffff" />
</svg>"""

    val CYBER_ROBOT_FACE = """<?xml version="1.0" encoding="UTF-8"?>
<svg viewBox="0 0 600 600" xmlns="http://www.w3.org/2000/svg">
  <rect id="bg" x="0" y="0" width="600" height="600" fill="#0B192C" />
  <rect id="chest" x="180" y="450" width="240" height="150" fill="#1E3E62" rx="30" stroke="#00D2C4" stroke-width="4" />
  <rect id="neck" x="260" y="380" width="80" height="80" fill="#152B44" stroke="#00D2C4" stroke-width="3" />
  <rect id="head_base" x="140" y="140" width="320" height="260" fill="#1E3E62" rx="40" stroke="#00D2C4" stroke-width="6" />
  <rect id="visor" x="170" y="200" width="260" height="100" fill="#000000" rx="20" stroke="#00D2C4" stroke-width="3" />
  <circle id="eye_left" cx="240" cy="250" r="25" fill="#00F9FF" />
  <circle id="eye_right" cx="360" cy="250" r="25" fill="#00F9FF" />
  <rect id="cheek_glow_left" x="180" y="320" width="40" height="15" fill="#FF007F" rx="5" />
  <rect id="cheek_glow_right" x="380" y="320" width="40" height="15" fill="#FF007F" rx="5" />
  <line id="mouth_grid" x1="250" y1="340" x2="350" y2="340" stroke="#00F9FF" stroke-width="5" />
  <line id="antenna_left" x1="220" y1="140" x2="160" y2="60" stroke="#00D2C4" stroke-width="6" />
  <circle id="antenna_bulb_left" cx="160" cy="60" r="15" fill="#FF007F" />
  <line id="antenna_right" x1="380" y1="140" x2="440" y2="60" stroke="#00D2C4" stroke-width="6" />
  <circle id="antenna_bulb_right" cx="440" cy="60" r="15" fill="#FF007F" />
  <text id="model_label" x="250" y="520" font-size="20" fill="#ffffff">ROBO-V2</text>
</svg>"""

    val NEON_GEOMETRIC_GRID = """<?xml version="1.0" encoding="UTF-8"?>
<svg viewBox="0 0 600 600" xmlns="http://www.w3.org/2000/svg">
  <rect id="dark_grid_bg" x="0" y="0" width="600" height="600" fill="#121214" />
  <line id="grid_h1" x1="0" y1="150" x2="600" y2="150" stroke="#1F2937" stroke-width="2" />
  <line id="grid_h2" x1="0" y1="300" x2="600" y2="300" stroke="#1F2937" stroke-width="2" />
  <line id="grid_h3" x1="0" y1="450" x2="600" y2="450" stroke="#1F2937" stroke-width="2" />
  <line id="grid_v1" x1="150" y1="0" x2="150" y2="600" stroke="#1F2937" stroke-width="2" />
  <line id="grid_v2" x1="300" y1="0" x2="300" y2="600" stroke="#1F2937" stroke-width="2" />
  <line id="grid_v3" x1="450" y1="0" x2="450" y2="600" stroke="#1F2937" stroke-width="2" />
  <circle id="cyan_orb" cx="240" cy="240" r="160" fill="#2000FFFF" stroke="#00FFFF" stroke-width="4" />
  <rect id="magenta_card" x="280" y="240" width="220" height="220" fill="#20FF00FF" stroke="#FF00FF" stroke-width="4" rx="20" />
  <circle id="yellow_accent" cx="450" cy="150" r="60" fill="#40FFEB3B" stroke="#FFEB3B" stroke-width="3" />
  <line id="diagonal_laser" x1="50" y1="550" x2="550" y2="50" stroke="#FF007F" stroke-width="5" />
  <text id="art_title" x="60" y="100" font-size="32" fill="#00FFCD">NEON SYNTAX</text>
  <text id="sub_title" x="60" y="130" font-size="14" fill="#9CA3AF">GEOMETRIC COMPOSITION</text>
</svg>"""

    val FLOWCHART_DIAGRAM = """<?xml version="1.0" encoding="UTF-8"?>
<svg viewBox="0 0 600 600" xmlns="http://www.w3.org/2000/svg">
  <rect id="page" x="0" y="0" width="600" height="600" fill="#fcfcfc" />
  <rect id="card_start" x="200" y="50" width="200" height="70" fill="#E3F2FD" rx="25" stroke="#1E88E5" stroke-width="3" />
  <text id="label_start" x="270" y="92" font-size="18" fill="#0D47A1">START</text>
  <line id="arrow_1" x1="300" y1="120" x2="300" y2="180" stroke="#1E88E5" stroke-width="3" />
  <rect id="card_process" x="180" y="180" width="240" height="90" fill="#E8F5E9" rx="10" stroke="#43A047" stroke-width="3" />
  <text id="label_process_title" x="220" y="220" font-size="16" fill="#1B5E20">Process Input</text>
  <text id="label_process_sub" x="210" y="245" font-size="12" fill="#388E3C">Synthesize SVG Nodes</text>
  <line id="arrow_2" x1="300" y1="270" x2="300" y2="340" stroke="#1E88E5" stroke-width="3" />
  <rect id="card_decision" x="170" y="340" width="260" height="100" fill="#FFFDE7" rx="5" stroke="#FBC02D" stroke-width="3" />
  <text id="label_decision" x="210" y="395" font-size="18" fill="#F57F17">Valid vector scene?</text>
  <line id="arrow_3" x1="300" y1="440" x2="300" y2="500" stroke="#1E88E5" stroke-width="3" />
  <rect id="card_end" x="200" y="500" width="200" height="70" fill="#FFEBEE" rx="25" stroke="#E53935" stroke-width="3" />
  <text id="label_end" x="280" y="542" font-size="18" fill="#B71C1C">DONE</text>
</svg>"""
}

data class SvgScene(
    val viewBoxWidth: Float,
    val viewBoxHeight: Float,
    val nodes: List<SvgNode>
)
