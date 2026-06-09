package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.RectF
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.PathParser
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SvgDraft
import com.example.model.*
import com.example.parser.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.SvgViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val viewModel: SvgViewModel = viewModel()
                SvgStudioApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SvgStudioApp(viewModel: SvgViewModel) {
    val context = LocalContext.current
    val sceneState by viewModel.sceneState.collectAsStateWithLifecycle()
    val xmlCode by viewModel.xmlCode.collectAsStateWithLifecycle()
    val selectedNode by viewModel.selectedNode.collectAsStateWithLifecycle()
    val xmlParseError by viewModel.xmlParseError.collectAsStateWithLifecycle()
    val savedDrafts by viewModel.savedDrafts.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Visual Editor, 1 = XML Code

    // Dialog sheets states
    var showDraftsDialog by remember { mutableStateOf(false) }
    var showPresetDialog by remember { mutableStateOf(false) }
    var showSaveDraftDialog by remember { mutableStateOf(false) }
    var showNewCanvasDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    var draftTitleToSave by remember { mutableStateOf("") }
    var canvasWidthInput by remember { mutableStateOf("600") }
    var canvasHeightInput by remember { mutableStateOf("600") }

    // Android Storage File Picker for custom local SVGs
    val svgFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val content = String(stream.readBytes(), Charsets.UTF_8)
                    if (content.isNotBlank()) {
                        val success = viewModel.applyXmlCode(content)
                        if (success) {
                            Toast.makeText(context, "SVG Imported Successfully!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not load SVG. Malformed XML elements.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Load failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageOfVectorShape(),
                            contentDescription = "Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Column {
                            Text(
                                "SVG Studio",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                modifier = Modifier.testTag("app_title")
                            )
                            Text(
                                "Vector Workspace",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showHelpDialog = true },
                        modifier = Modifier.testTag("help_icon_button")
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "Help Guide")
                    }
                    IconButton(
                        onClick = { svgFilePickerLauncher.launch("image/svg+xml") },
                        modifier = Modifier.testTag("open_file_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Import Local File")
                    }
                    IconButton(
                        onClick = { showDraftsDialog = true },
                        modifier = Modifier.testTag("drafts_button")
                    ) {
                        Icon(Icons.Default.List, contentDescription = "My Saved Drafts")
                    }
                    IconButton(
                        onClick = { showPresetDialog = true },
                        modifier = Modifier.testTag("presets_button")
                    ) {
                        Icon(Icons.Default.Face, contentDescription = "Preset Templates")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // Mode Tab Selector
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Create, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Visual Editor")
                        }
                    },
                    modifier = Modifier.testTag("visual_tab")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SVG XML Code")
                        }
                    },
                    modifier = Modifier.testTag("code_tab")
                )
            }

            // Quick Toolbar for general file control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left aligned actions
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showNewCanvasDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("new_canvas_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Canvas", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            draftTitleToSave = ""
                            showSaveDraftDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("save_draft_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Draft", fontSize = 12.sp)
                    }
                }

                // Right aligned action (Clipboard XML export)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("SVG Output", xmlCode)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "SVG Code copied to Clipboard!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("copy_svg_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Copy SVG XML", modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = {
                            // Reset Canvas layout zoom configuration
                            viewModel.resetZoom()
                            Toast.makeText(context, "Viewport Reset Done", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Screen Zoom", modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Body content depends on selected tab
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(animationSpec = spring()) togetherWith fadeOut(animationSpec = spring())
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "TabTransition"
            ) { targetTab ->
                if (targetTab == 0) {
                    VisualWorkspace(
                        viewModel = viewModel,
                        scene = sceneState,
                        selectedNode = selectedNode
                    )
                } else {
                    CodeTextWorkspace(
                        viewModel = viewModel,
                        initialCode = xmlCode,
                        errorMsg = xmlParseError
                    )
                }
            }
        }
    }

    // Modal Sheet / Dialog implementations below

    // 1. Help Guide Overlay dialog
    if (showHelpDialog) {
        Dialog(onDismissRequest = { showHelpDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Interactive Studio Guide", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text("🎨 Tap & Select:", fontWeight = FontWeight.SemiBold)
                    Text("Tap any vector element on the canvas viewport to highlight it and open its individual properties menu.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("🖐️ Tactile Drag:", fontWeight = FontWeight.SemiBold)
                    Text("Hold and drag the selected shape to offset coordinates. Or drag any background grids to pan the editor canvas viewport.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("⚡ Realtime Precision sliders:", fontWeight = FontWeight.SemiBold)
                    Text("Select a model target, then translate position offsets, border thickness, custom shapes fills effortlessly.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("💻 Realtime XML Editor:", fontWeight = FontWeight.SemiBold)
                    Text("Switch instantly between the Visual UI and XML source code for manual styling overrides.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { showHelpDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Got it!")
                    }
                }
            }
        }
    }

    // 2. Saved Drafts load list
    if (showDraftsDialog) {
        Dialog(onDismissRequest = { showDraftsDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("My Saved Drafts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Local Room cached models", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(12.dp))

                    if (savedDrafts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                                Spacer(Modifier.height(8.dp))
                                Text("No drafts saved yet", color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(savedDrafts) { draft ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.loadPreset(draft.svgXml)
                                            showDraftsDialog = false
                                            Toast
                                                .makeText(
                                                    context,
                                                    "Loaded draft: ${draft.title}",
                                                    Toast.LENGTH_SHORT
                                                )
                                                .show()
                                        },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(draft.title, fontWeight = FontWeight.Bold)
                                            val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(draft.lastModified))
                                            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                        }
                                        IconButton(onClick = { viewModel.deleteDraftFromDb(draft.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showDraftsDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }

    // 3. Preset Templates Chooser dialog
    if (showPresetDialog) {
        Dialog(onDismissRequest = { showPresetDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Select a Preset Theme", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))

                    val presets = listOf(
                        Triple("Sunset Mountains", "Mountain scenery backdrop sun & lake ripples", SvgParser.SUNSET_MOUNTAINS),
                        Triple("CyberBot Face", "Glowing interactive neon mechanical droid layout", SvgParser.CYBER_ROBOT_FACE),
                        Triple("Neon Symmetry Grid", "Abstract overlap orbs and lasers with transparency", SvgParser.NEON_GEOMETRIC_GRID),
                        Triple("Flowchart Diagram", "Connective schematic process flowchart nodes", SvgParser.FLOWCHART_DIAGRAM)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { (title, subtitle, xml) ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.loadPreset(xml)
                                        showPresetDialog = false
                                        Toast
                                            .makeText(context, "$title loaded!", Toast.LENGTH_SHORT)
                                            .show()
                                    },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { showPresetDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }

    // 4. Save Draft Dialog Form
    if (showSaveDraftDialog) {
        Dialog(onDismissRequest = { showSaveDraftDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Save Draft", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftTitleToSave,
                        onValueChange = { draftTitleToSave = it },
                        label = { Text("Draft Title") },
                        placeholder = { Text("e.g., My Glowing Star") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("draft_title_field")
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showSaveDraftDialog = false }) {
                            Text("Cancel")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.saveDraftToDb(draftTitleToSave) {
                                    showSaveDraftDialog = false
                                }
                                Toast.makeText(context, "Draft Saved Successfully!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("confirm_save_draft")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }

    // 5. New Blank Canvas specifications dialog
    if (showNewCanvasDialog) {
        Dialog(onDismissRequest = { showNewCanvasDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Create New Canvas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = canvasWidthInput,
                            onValueChange = { canvasWidthInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Width px") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = canvasHeightInput,
                            onValueChange = { canvasHeightInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Height px") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showNewCanvasDialog = false }) {
                            Text("Cancel")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val w = canvasWidthInput.toIntOrNull() ?: 600
                                val h = canvasHeightInput.toIntOrNull() ?: 600
                                viewModel.createNewCanvas(w, h)
                                showNewCanvasDialog = false
                                Toast.makeText(context, "New Canvas Created ($w x $h)", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text("Create")
                        }
                    }
                }
            }
        }
    }
}

// Visual layout with dynamic Side-by-Side split based on screen width class
@Composable
fun VisualWorkspace(
    viewModel: SvgViewModel,
    scene: SvgScene,
    selectedNode: SvgNode?
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 720.dp

        if (isTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left 60%: Interactive canvas editor area
                Column(
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight()
                ) {
                    EditingShapeActionBar(viewModel = viewModel)
                    Box(modifier = Modifier.weight(1f)) {
                        InteractiveCanvasViewer(
                            viewModel = viewModel,
                            scene = scene,
                            selectedNode = selectedNode
                        )
                    }
                }
                
                // Vertical divider line
                Spacer(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                // Right 40%: Element Property Panel
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    VisualPropertiesPanel(
                        viewModel = viewModel,
                        selectedNode = selectedNode,
                        sceneWidth = scene.viewBoxWidth,
                        sceneHeight = scene.viewBoxHeight
                    )
                }
            }
        } else {
            // Standard compact smartphone split: Canvas viewport top, Slider panel bottom
            Column(modifier = Modifier.fillMaxSize()) {
                EditingShapeActionBar(viewModel = viewModel)
                Box(modifier = Modifier.weight(1.2f)) {
                    InteractiveCanvasViewer(
                        viewModel = viewModel,
                        scene = scene,
                        selectedNode = selectedNode
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(0.8f)
                        .fillMaxWidth()
                        .shadow(4.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                        )
                ) {
                    VisualPropertiesPanel(
                        viewModel = viewModel,
                        selectedNode = selectedNode,
                        sceneWidth = scene.viewBoxWidth,
                        sceneHeight = scene.viewBoxHeight
                    )
                }
            }
        }
    }
}

// Bottom sheet parameters controller panel
@Composable
fun VisualPropertiesPanel(
    viewModel: SvgViewModel,
    selectedNode: SvgNode?,
    sceneWidth: Float,
    sceneHeight: Float
) {
    if (selectedNode == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Select a shape to adjust properties",
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    "Or tap shape-buttons above to add content",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Element identifier row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        selectedNode.type.uppercase(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "ID: ${selectedNode.id}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { viewModel.duplicateSelectedNode() },
                        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Duplicate node")
                    }
                    IconButton(
                        onClick = { viewModel.deleteSelectedNode() },
                        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete node")
                    }
                    IconButton(onClick = { viewModel.selectNode(null) }) {
                        Icon(Icons.Default.Close, contentDescription = "Deselect")
                    }
                }
            }
            Divider(modifier = Modifier.padding(vertical = 12.dp))
        }

        // Layer Ordering options
        item {
            Text("Layer Depth", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedIconButton(
                    onClick = { viewModel.moveSelectedNodeDepth(SvgViewModel.DepthDirection.SEND_TO_BACK) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Send Back")
                }
                OutlinedIconButton(
                    onClick = { viewModel.moveSelectedNodeDepth(SvgViewModel.DepthDirection.MOVE_DOWN) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Backwards")
                }
                OutlinedIconButton(
                    onClick = { viewModel.moveSelectedNodeDepth(SvgViewModel.DepthDirection.MOVE_UP) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Forwards")
                }
                OutlinedIconButton(
                    onClick = { viewModel.moveSelectedNodeDepth(SvgViewModel.DepthDirection.BRING_TO_FRONT) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Bring Front")
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // 1. Text node special editor input
        if (selectedNode is SvgText) {
            item {
                Text("Text Value", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = selectedNode.textValue,
                    onValueChange = { newVal ->
                        viewModel.updateSelectedNodeProperty {
                            if (it is SvgText) it.textValue = newVal
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        // 2. Positions & Dimension Sliders depending on node type
        item {
            InteractivePropertiesMetricsEditor(
                selectedNode = selectedNode,
                sceneWidth = sceneWidth,
                sceneHeight = sceneHeight,
                onUpdate = { viewModel.updateSelectedNodeProperty(it) }
            )
            Spacer(Modifier.height(16.dp))
        }

        // 3. Colors Panel & Outline settings (fills, strokes)
        item {
            InteractiveFillColorsPalette(
                selectedNode = selectedNode,
                title = "Fill Color",
                isFillAttr = true,
                onColorSelected = { colStr ->
                    viewModel.updateSelectedNodeProperty { node ->
                        node.fill = colStr
                    }
                }
            )
            Spacer(Modifier.height(16.dp))
        }

        item {
            InteractiveFillColorsPalette(
                selectedNode = selectedNode,
                title = "Stroke Outline Color",
                isFillAttr = false,
                onColorSelected = { colStr ->
                    viewModel.updateSelectedNodeProperty { node ->
                        node.stroke = colStr
                    }
                }
            )
            Spacer(Modifier.height(16.dp))
        }

        // Stroke width slider
        item {
            val strokeWidth = selectedNode.strokeWidth ?: 1f
            Text(
                "Stroke Outline Width: ${String.format("%.1f", strokeWidth)} px",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Slider(
                value = strokeWidth,
                onValueChange = { valWidth ->
                    viewModel.updateSelectedNodeProperty { node ->
                        node.strokeWidth = if (valWidth <= 0f) null else valWidth
                    }
                },
                valueRange = 0f..20f,
                steps = 40,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                )
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

// Vector shape dimensions controller parameters depending on elements
@Composable
fun InteractivePropertiesMetricsEditor(
    selectedNode: SvgNode,
    sceneWidth: Float,
    sceneHeight: Float,
    onUpdate: ((SvgNode) -> Unit) -> Unit
) {
    Column {
        Text("Coordinates & Size Metrics", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        when (selectedNode) {
            is SvgRect -> {
                MetricRowSlider(label = "Position X", value = selectedNode.x, range = 0f..sceneWidth) { valX ->
                    onUpdate { if (it is SvgRect) it.x = valX }
                }
                MetricRowSlider(label = "Position Y", value = selectedNode.y, range = 0f..sceneHeight) { valY ->
                    onUpdate { if (it is SvgRect) it.y = valY }
                }
                MetricRowSlider(label = "Width px", value = selectedNode.width, range = 10f..(sceneWidth * 1.5f)) { valW ->
                    onUpdate { if (it is SvgRect) it.width = valW }
                }
                MetricRowSlider(label = "Height px", value = selectedNode.height, range = 10f..(sceneHeight * 1.5f)) { valH ->
                    onUpdate { if (it is SvgRect) it.height = valH }
                }
                MetricRowSlider(label = "Corner rx", value = selectedNode.rx, range = 0f..100f) { valRx ->
                    onUpdate { if (it is SvgRect) {
                        it.rx = valRx
                        it.ry = valRx
                    }}
                }
            }
            is SvgCircle -> {
                MetricRowSlider(label = "Center X cx", value = selectedNode.cx, range = 0f..sceneWidth) { valCx ->
                    onUpdate { if (it is SvgCircle) it.cx = valCx }
                }
                MetricRowSlider(label = "Center Y cy", value = selectedNode.cy, range = 0f..sceneHeight) { valCy ->
                    onUpdate { if (it is SvgCircle) it.cy = valCy }
                }
                MetricRowSlider(label = "Radius", value = selectedNode.r, range = 2f..(sceneWidth / 2f)) { valR ->
                    onUpdate { if (it is SvgCircle) it.r = valR }
                }
            }
            is SvgLine -> {
                MetricRowSlider(label = "Start Point X1", value = selectedNode.x1, range = 0f..sceneWidth) { valX1 ->
                    onUpdate { if (it is SvgLine) it.x1 = valX1 }
                }
                MetricRowSlider(label = "Start Point Y1", value = selectedNode.y1, range = 0f..sceneHeight) { valY1 ->
                    onUpdate { if (it is SvgLine) it.y1 = valY1 }
                }
                MetricRowSlider(label = "End Point X2", value = selectedNode.x2, range = 0f..sceneWidth) { valX2 ->
                    onUpdate { if (it is SvgLine) it.x2 = valX2 }
                }
                MetricRowSlider(label = "End Point Y2", value = selectedNode.y2, range = 0f..sceneHeight) { valY2 ->
                    onUpdate { if (it is SvgLine) it.y2 = valY2 }
                }
            }
            is SvgText -> {
                MetricRowSlider(label = "Point X", value = selectedNode.x, range = 0f..sceneWidth) { valX ->
                    onUpdate { if (it is SvgText) it.x = valX }
                }
                MetricRowSlider(label = "Point Y (Baseline)", value = selectedNode.y, range = 0f..sceneHeight) { valY ->
                    onUpdate { if (it is SvgText) it.y = valY }
                }
                MetricRowSlider(label = "Font size", value = selectedNode.fontSize, range = 8f..120f) { valSize ->
                    onUpdate { if (it is SvgText) it.fontSize = valSize }
                }
            }
            is SvgPath -> {
                Text("Complex Path coordinates can be nudged left/right, and dragged freely across canvas background boundaries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onUpdate { it.updatePositionAndSize(-15f, 0f, 0f, 0f) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("⬅️ Nudge L") }
                    Button(
                        onClick = { onUpdate { it.updatePositionAndSize(15f, 0f, 0f, 0f) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Nudge R ➡️") }
                }
            }
        }
    }
}

@Composable
fun MetricRowSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            Text("${value.toInt()} px", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.secondary
            )
        )
    }
}

// Color Grid circular options with alpha override selector
@Composable
fun InteractiveFillColorsPalette(
    selectedNode: SvgNode,
    title: String,
    isFillAttr: Boolean,
    onColorSelected: (String?) -> Unit
) {
    val currentColorStr = if (isFillAttr) selectedNode.fill else selectedNode.stroke

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Text(
                currentColorStr ?: "none (transparent)",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))

        // Preset palette circles
        val colorPresets = listOf(
            "none" to null,
            "#FFFFFF" to Color.White,
            "#9CA3AF" to Color.Gray,
            "#121214" to Color.Black,
            "#E53935" to Color.Red,
            "#FF9800" to Color(0xFFFF9800),
            "#FFEB3B" to Color.Yellow,
            "#4CAF50" to Color(0xFF4CAF50),
            "#00D2C4" to Color(0xFF00D2C4),
            "#2196F3" to Color(0xFF2196F3),
            "#9C27B0" to Color(0xFF9C27B0),
            "#FF007F" to Color(0xFFFF007F)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(colorPresets) { (hexStr, presetColor) ->
                val isSelected = (currentColorStr == hexStr) || (currentColorStr == null && hexStr == "none")
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(presetColor ?: Color.DarkGray.copy(alpha = 0.2f))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .clickable { onColorSelected(hexStr) },
                    contentAlignment = Alignment.Center
                ) {
                    if (hexStr == "none") {
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(2.dp)
                                .background(Color.Red)
                        )
                    }
                }
            }
        }

        // Custom manual Hex value text editor field
        var manualHexText by remember(currentColorStr) { mutableStateOf(currentColorStr ?: "") }
        OutlinedTextField(
            value = manualHexText,
            onValueChange = { newVal ->
                manualHexText = newVal
                if (newVal.startsWith("#") && (newVal.length == 4 || newVal.length == 7 || newVal.length == 9) || newVal == "none") {
                    onColorSelected(newVal)
                }
            },
            placeholder = { Text("Custom HEX (#RRGGBB) or none") },
            label = { Text("Color Code") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            trailingIcon = {
                if (manualHexText.isNotBlank()) {
                    IconButton(onClick = { onColorSelected(manualHexText) }) {
                        Icon(Icons.Default.Check, contentDescription = "Apply custom color")
                    }
                }
            }
        )
    }
}

// Visual add shape Action bar in editor using compile-proof funny emojis
@Composable
fun EditingShapeActionBar(viewModel: SvgViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShapePaletteButton(emoji = "⬛", label = "Rect", testTag = "add_rect") {
                viewModel.addNode("Rectangle")
            }
            ShapePaletteButton(emoji = "🔴", label = "Circle", testTag = "add_circle") {
                viewModel.addNode("Circle")
            }
            ShapePaletteButton(emoji = "📏", label = "Line", testTag = "add_line") {
                viewModel.addNode("Line")
            }
            ShapePaletteButton(emoji = "🌟", label = "Star/Path", testTag = "add_path") {
                viewModel.addNode("Path")
            }
            ShapePaletteButton(emoji = "🔤", label = "Text", testTag = "add_text") {
                viewModel.addNode("Text")
            }
        }
    }
}

@Composable
fun ShapePaletteButton(
    emoji: String,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(6.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = 18.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

// Large Interactive canvas renderer with gesture callbacks
@Composable
fun InteractiveCanvasViewer(
    viewModel: SvgViewModel,
    scene: SvgScene,
    selectedNode: SvgNode?
) {
    val zoom by viewModel.zoomScale.collectAsStateWithLifecycle()
    val pan by viewModel.panOffset.collectAsStateWithLifecycle()

    var isDraggingElement by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.outlineVariant)
            .border(
                width = 2.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(28.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("interactive_canvas")
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val canvasX = (offset.x - pan.first) / zoom
                        val canvasY = (offset.y - pan.second) / zoom
                        viewModel.selectNodeAt(canvasX, canvasY)
                    }
                }
                .pointerInput(zoom, pan, selectedNode) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val canvasX = (offset.x - pan.first) / zoom
                            val canvasY = (offset.y - pan.second) / zoom
                            val currentSelected = selectedNode
                            isDraggingElement = currentSelected != null && currentSelected.hitTest(canvasX, canvasY)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (isDraggingElement) {
                                val dx = dragAmount.x / zoom
                                val dy = dragAmount.y / zoom
                                viewModel.dragSelectedNode(dx, dy)
                            } else {
                                viewModel.updatePan(dragAmount.x, dragAmount.y)
                            }
                        }
                    )
                }
        ) {
            clipRect {
                withTransform({
                    translate(pan.first, pan.second)
                    scale(zoom, zoom, pivot = Offset.Zero)
                }) {
                    // Draw Vector Paper backdrop bounds
                    drawRect(
                        color = Color.White,
                        topLeft = Offset.Zero,
                        size = Size(scene.viewBoxWidth, scene.viewBoxHeight)
                    )

                    // Draw grid line guides within bounds
                    val gridGap = 20f
                    for (x in 0..(scene.viewBoxWidth / gridGap).toInt()) {
                        val cx = x * gridGap
                        drawLine(
                            color = Color.LightGray.copy(alpha = 0.35f),
                            start = Offset(cx, 0f),
                            end = Offset(cx, scene.viewBoxHeight),
                            strokeWidth = 0.5f
                        )
                    }
                    for (y in 0..(scene.viewBoxHeight / gridGap).toInt()) {
                        val cy = y * gridGap
                        drawLine(
                            color = Color.LightGray.copy(alpha = 0.35f),
                            start = Offset(0f, cy),
                            end = Offset(scene.viewBoxWidth, cy),
                            strokeWidth = 0.5f
                        )
                    }

                    // Render child nodes
                    for (node in scene.nodes) {
                        drawNode(node)
                        if (node.id == selectedNode?.id) {
                            drawSelectionHighlighter(node)
                        }
                    }

                    // Outer paper boundary stroke shadow
                    drawRect(
                        color = Color(0xFF00FFCD).copy(alpha = 0.4f),
                        topLeft = Offset.Zero,
                        size = Size(scene.viewBoxWidth, scene.viewBoxHeight),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }

        // Floating Quick Viewer Panel controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f), RoundedCornerShape(24.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconButton(
                onClick = { viewModel.updateZoom(1.2f) },
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            ) { Icon(Icons.Default.Add, contentDescription = "Zoom In") }

            // Styled "-" Zoom out text representing core-safe zoom subtraction
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { viewModel.updateZoom(0.8f) },
                contentAlignment = Alignment.Center
            ) {
                Text("-", color = MaterialTheme.colorScheme.primary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }

            IconButton(
                onClick = { viewModel.resetZoom() },
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            ) { Icon(Icons.Default.Refresh, contentDescription = "Reset Zoom") }
        }

        // ViewBox Dimension tag on top styled strictly with the design theme specs
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), RoundedCornerShape(50))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                "viewport: ${scene.viewBoxWidth.toInt()} x ${scene.viewBoxHeight.toInt()}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// Main code text editor console workspace
@Composable
fun CodeTextWorkspace(
    viewModel: SvgViewModel,
    initialCode: String,
    errorMsg: String?
) {
    var rawTextEdits by remember(initialCode) { mutableStateOf(initialCode) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Direct XML Code Editor",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(
                onClick = {
                    rawTextEdits = SvgParser.makeXml(viewModel.sceneState.value)
                }
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sync Active")
            }
        }

        // Code editor viewport block
        OutlinedTextField(
            value = rawTextEdits,
            onValueChange = { rawTextEdits = it },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("xml_raw_field"),
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Error message feedback panel
        if (errorMsg != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        errorMsg,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                val status = viewModel.applyXmlCode(rawTextEdits)
                if (status) {
                    Toast.makeText(context, "SVG code parsed and applied successfully!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Direct XML Parsing Failed. Check error feedback log.", Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("apply_xml_btn")
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Compile & Apply Changes", fontWeight = FontWeight.SemiBold)
        }
    }
}

// Child rendering helper using compose shapes canvas
fun DrawScope.drawNode(node: SvgNode) {
    val fillPaintColor = parseSvgColor(node.fill)
    val strokePaintColor = parseSvgColor(node.stroke)
    val sWidth = node.strokeWidth ?: 1f

    when (node) {
        is SvgRect -> {
            if (fillPaintColor != null) {
                drawRoundRect(
                    color = fillPaintColor,
                    topLeft = Offset(node.x, node.y),
                    size = Size(node.width, node.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(node.rx, node.ry)
                )
            }
            if (strokePaintColor != null && sWidth > 0f) {
                drawRoundRect(
                    color = strokePaintColor,
                    topLeft = Offset(node.x, node.y),
                    size = Size(node.width, node.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(node.rx, node.ry),
                    style = Stroke(width = sWidth)
                )
            }
        }
        is SvgCircle -> {
            if (fillPaintColor != null) {
                drawCircle(
                    color = fillPaintColor,
                    center = Offset(node.cx, node.cy),
                    radius = node.r
                )
            }
            if (strokePaintColor != null && sWidth > 0f) {
                drawCircle(
                    color = strokePaintColor,
                    center = Offset(node.cx, node.cy),
                    radius = node.r,
                    style = Stroke(width = sWidth)
                )
            }
        }
        is SvgLine -> {
            drawLine(
                color = strokePaintColor ?: Color.White,
                start = Offset(node.x1, node.y1),
                end = Offset(node.x2, node.y2),
                strokeWidth = sWidth
            )
        }
        is SvgPath -> {
            try {
                val androidPath = PathParser.createPathFromPathData(node.pathData)
                val composePath = androidPath.asComposePath()
                if (fillPaintColor != null) {
                    drawPath(path = composePath, color = fillPaintColor)
                }
                if (strokePaintColor != null && sWidth > 0f) {
                    drawPath(
                        path = composePath,
                        color = strokePaintColor,
                        style = Stroke(width = sWidth)
                    )
                }
            } catch (e: Exception) {
                // Ignore parsing mishaps
            }
        }
        is SvgText -> {
            drawContext.canvas.nativeCanvas.drawText(
                node.textValue,
                node.x,
                node.y,
                android.graphics.Paint().apply {
                    color = (fillPaintColor ?: Color.Black).toArgb()
                    textSize = node.fontSize
                    isAntiAlias = true
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                }
            )
        }
    }
}

// Bounding Highlighter outline
fun DrawScope.drawSelectionHighlighter(node: SvgNode) {
    val highlightColor = Color(0xFF00FFCD)
    val effect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)

    when (node) {
        is SvgRect -> {
            drawRoundRect(
                color = highlightColor,
                topLeft = Offset(node.x - 4f, node.y - 4f),
                size = Size(node.width + 8f, node.height + 8f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(node.rx + 4f, node.ry + 4f),
                style = Stroke(width = 2.5f, pathEffect = effect)
            )
        }
        is SvgCircle -> {
            drawCircle(
                color = highlightColor,
                center = Offset(node.cx, node.cy),
                radius = node.r + 4f,
                style = Stroke(width = 2.5f, pathEffect = effect)
            )
        }
        is SvgLine -> {
            drawLine(
                color = highlightColor,
                start = Offset(node.x1, node.y1),
                end = Offset(node.x2, node.y2),
                strokeWidth = 2.5f,
                pathEffect = effect
            )
            drawCircle(color = highlightColor, center = Offset(node.x1, node.y1), radius = 6f)
            drawCircle(color = highlightColor, center = Offset(node.x2, node.y2), radius = 6f)
        }
        is SvgPath -> {
            try {
                val androidPath = PathParser.createPathFromPathData(node.pathData)
                val rectF = RectF()
                androidPath.computeBounds(rectF, true)
                drawRect(
                    color = highlightColor,
                    topLeft = Offset(rectF.left - 4f, rectF.top - 4f),
                    size = Size(rectF.width() + 8f, rectF.height() + 8f),
                    style = Stroke(width = 2.5f, pathEffect = effect)
                )
            } catch (e: Exception) {
                // Ignore
            }
        }
        is SvgText -> {
            val approxWidth = node.textValue.length * node.fontSize * 0.55f
            val approxHeight = node.fontSize
            drawRect(
                color = highlightColor,
                topLeft = Offset(node.x - 4f, node.y - approxHeight - 2f),
                size = Size(approxWidth + 8f, approxHeight + 8f),
                style = Stroke(width = 2.5f, pathEffect = effect)
            )
        }
    }
}

// Return guaranteed compile-safe core ImageVector
@Composable
fun imageOfVectorShape(): androidx.compose.ui.graphics.vector.ImageVector {
    return Icons.Default.Create
}
