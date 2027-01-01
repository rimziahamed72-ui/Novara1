package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ai.AspectRatioOption
import com.example.engine.CursorMode
import com.example.engine.CursorVisualState
import com.example.ui.components.DeckCard
import com.example.ui.components.LiveCursorOverlay
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.IonIndigo
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class DrawTool(val label: String) {
    PENCIL("Pencil"),
    BRUSH("Brush"),
    ERASER("Eraser"),
    LINE("Line"),
    RECT("Rect"),
    CIRCLE("Circle"),
    TEXT("Text")
}

private sealed class DrawElement {
    data class FreePath(val points: List<Offset>, val color: Color, val strokeWidth: Float) : DrawElement()
    data class LineShape(val start: Offset, val end: Offset, val color: Color, val strokeWidth: Float) : DrawElement()
    data class RectShape(val start: Offset, val end: Offset, val color: Color, val strokeWidth: Float) : DrawElement()
    data class CircleShape(val center: Offset, val radius: Float, val color: Color, val strokeWidth: Float) : DrawElement()
    data class TextLabel(val pos: Offset, val text: String, val color: Color) : DrawElement()
}

@Composable
fun DrawingScreen(
    pendingDemoShape: String?,
    generatedBitmap: Bitmap?,
    isGeneratingImage: Boolean,
    imageGenError: String?,
    onConsumeDemoShape: () -> Unit,
    onSaveDrawing: (Bitmap) -> Unit,
    onGenerateImage: (String, AspectRatioOption) -> Unit,
    onClearGeneratedImage: () -> Unit
) {
    val elements = remember { mutableStateListOf<DrawElement>() }
    val redoStack = remember { mutableStateListOf<DrawElement>() }

    var selectedTool by remember { mutableStateOf(DrawTool.PENCIL) }
    var selectedColor by remember { mutableStateOf(ElectricCyan) }
    var strokeWidth by remember { mutableFloatStateOf(7f) }
    var canvasSize by remember { mutableStateOf(IntSize(720, 720)) }

    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }

    var showTextDialog by remember { mutableStateOf(false) }
    var textTargetPos by remember { mutableStateOf(Offset.Zero) }
    var textInput by remember { mutableStateOf("") }

    var showAiGenDialog by remember { mutableStateOf(false) }
    var imagePrompt by remember { mutableStateOf("") }
    var selectedRatio by remember { mutableStateOf(AspectRatioOption.SQUARE_1_1) }

    var showShapePicker by remember { mutableStateOf(false) }
    var demoCursor by remember { mutableStateOf<CursorVisualState?>(null) }
    var triggerDemoShape by remember { mutableStateOf<String?>(null) }

    val canvasBg = Color(0xFF0A101D)

    val palette = remember {
        listOf(
            ElectricCyan,
            IonIndigo,
            EmeraldSignal,
            AmberPulse,
            CrimsonAlert,
            Color.White,
            Color(0xFF38BDF8),
            Color(0xFFA855F7)
        )
    }

    LaunchedEffect(pendingDemoShape) {
        if (!pendingDemoShape.isNullOrBlank()) {
            triggerDemoShape = pendingDemoShape
            onConsumeDemoShape()
        }
    }

    // Animated cursor demonstration mode
    LaunchedEffect(triggerDemoShape, canvasSize) {
        val shape = triggerDemoShape ?: return@LaunchedEffect
        val w = canvasSize.width.toFloat().coerceAtLeast(300f)
        val h = canvasSize.height.toFloat().coerceAtLeast(300f)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = minOf(w, h) * 0.28f

        when (shape.uppercase()) {
            "RECTANGLE", "SQUARE" -> {
                val pts = listOf(
                    Offset(cx - r, cy - r * 0.7f),
                    Offset(cx + r, cy - r * 0.7f),
                    Offset(cx + r, cy + r * 0.7f),
                    Offset(cx - r, cy + r * 0.7f),
                    Offset(cx - r, cy - r * 0.7f)
                )
                for (p in pts) {
                    demoCursor = CursorVisualState(p.x / w, p.y / h, CursorMode.DRAWING, "Rectangle")
                    delay(180)
                }
                elements.add(DrawElement.RectShape(pts[0], pts[2], selectedColor, strokeWidth))
            }
            "FLOWCHART" -> {
                val topBox = Offset(cx, cy - r * 0.85f)
                val botBox = Offset(cx, cy + r * 0.65f)
                demoCursor = CursorVisualState(0.5f, 0.26f, CursorMode.DRAWING, "Input Node")
                delay(280)
                elements.add(DrawElement.RectShape(Offset(topBox.x - r * 0.7f, topBox.y - 45f), Offset(topBox.x + r * 0.7f, topBox.y + 45f), ElectricCyan, 5f))
                elements.add(DrawElement.TextLabel(Offset(topBox.x - 42f, topBox.y + 8f), "START", Color.White))
                delay(260)
                demoCursor = CursorVisualState(0.5f, 0.5f, CursorMode.DRAWING, "Link")
                elements.add(DrawElement.LineShape(Offset(cx, topBox.y + 45f), Offset(cx, botBox.y - 45f), IonIndigo, 5f))
                delay(260)
                demoCursor = CursorVisualState(0.5f, 0.7f, CursorMode.DRAWING, "Action Node")
                elements.add(DrawElement.RectShape(Offset(botBox.x - r * 0.7f, botBox.y - 45f), Offset(botBox.x + r * 0.7f, botBox.y + 45f), EmeraldSignal, 5f))
                elements.add(DrawElement.TextLabel(Offset(botBox.x - 52f, botBox.y + 8f), "EXECUTE", Color.White))
                delay(260)
            }
            "STAR" -> {
                val pts = mutableListOf<Offset>()
                for (i in 0..10) {
                    val angle = -PI / 2.0 + i * PI / 5.0
                    val rad = if (i % 2 == 0) r else r * 0.44f
                    val px = cx + (cos(angle) * rad).toFloat()
                    val py = cy + (sin(angle) * rad).toFloat()
                    pts.add(Offset(px, py))
                    demoCursor = CursorVisualState(px / w, py / h, CursorMode.DRAWING, "Star")
                    delay(85)
                }
                elements.add(DrawElement.FreePath(pts, AmberPulse, strokeWidth))
            }
            else -> {
                val pts = mutableListOf<Offset>()
                val steps = 28
                for (i in 0..steps) {
                    val angle = 2.0 * PI * i / steps
                    val px = cx + (cos(angle) * r).toFloat()
                    val py = cy + (sin(angle) * r).toFloat()
                    pts.add(Offset(px, py))
                    demoCursor = CursorVisualState(px / w, py / h, CursorMode.DRAWING, "Circle")
                    if (i % 3 == 0) delay(55)
                }
                elements.add(DrawElement.CircleShape(Offset(cx, cy), r, selectedColor, strokeWidth))
            }
        }
        redoStack.clear()
        delay(350)
        demoCursor = null
        triggerDemoShape = null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Drawing Studio", style = MaterialTheme.typography.headlineMedium)
                    Text("Offline vector canvas & AI image generator", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(
                        onClick = {
                            if (elements.isNotEmpty()) {
                                val last = elements.removeAt(elements.lastIndex)
                                redoStack.add(last)
                            }
                        },
                        enabled = elements.isNotEmpty(),
                        modifier = Modifier.testTag("draw_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                elements.add(redoStack.removeAt(redoStack.lastIndex))
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("draw_redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(
                        onClick = {
                            elements.clear()
                            redoStack.clear()
                            onClearGeneratedImage()
                        },
                        modifier = Modifier.testTag("draw_clear_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = CrimsonAlert)
                    }
                }
            }
        }

        // Canvas Surface
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(canvasBg)
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(22.dp))
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(selectedTool, selectedColor, strokeWidth) {
                        if (selectedTool == DrawTool.TEXT) {
                            detectTapGestures { offset ->
                                textTargetPos = offset
                                textInput = ""
                                showTextDialog = true
                            }
                        } else {
                            detectDragGestures(
                                onDragStart = { start ->
                                    redoStack.clear()
                                    if (selectedTool in listOf(DrawTool.PENCIL, DrawTool.BRUSH, DrawTool.ERASER)) {
                                        activePoints = listOf(start)
                                    } else {
                                        dragStart = start
                                        dragEnd = start
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (selectedTool in listOf(DrawTool.PENCIL, DrawTool.BRUSH, DrawTool.ERASER)) {
                                        activePoints = activePoints + change.position
                                    } else {
                                        dragEnd = change.position
                                    }
                                },
                                onDragEnd = {
                                    when (selectedTool) {
                                        DrawTool.PENCIL -> {
                                            if (activePoints.size >= 2) elements.add(DrawElement.FreePath(activePoints, selectedColor, strokeWidth))
                                            activePoints = emptyList()
                                        }
                                        DrawTool.BRUSH -> {
                                            if (activePoints.size >= 2) elements.add(DrawElement.FreePath(activePoints, selectedColor.copy(alpha = 0.72f), strokeWidth * 2.4f))
                                            activePoints = emptyList()
                                        }
                                        DrawTool.ERASER -> {
                                            if (activePoints.size >= 2) elements.add(DrawElement.FreePath(activePoints, canvasBg, strokeWidth * 3.2f))
                                            activePoints = emptyList()
                                        }
                                        DrawTool.LINE -> {
                                            val s = dragStart; val e = dragEnd
                                            if (s != null && e != null) elements.add(DrawElement.LineShape(s, e, selectedColor, strokeWidth))
                                        }
                                        DrawTool.RECT -> {
                                            val s = dragStart; val e = dragEnd
                                            if (s != null && e != null) elements.add(DrawElement.RectShape(s, e, selectedColor, strokeWidth))
                                        }
                                        DrawTool.CIRCLE -> {
                                            val s = dragStart; val e = dragEnd
                                            if (s != null && e != null) {
                                                val radius = (e - s).getDistance()
                                                elements.add(DrawElement.CircleShape(s, radius, selectedColor, strokeWidth))
                                            }
                                        }
                                        DrawTool.TEXT -> Unit
                                    }
                                    dragStart = null
                                    dragEnd = null
                                }
                            )
                        }
                    }
            ) {
                if (generatedBitmap != null) {
                    Image(
                        bitmap = generatedBitmap.asImageBitmap(),
                        contentDescription = "AI generated background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Render committed elements
                    elements.forEach { el ->
                        when (el) {
                            is DrawElement.FreePath -> {
                                val p = Path().apply {
                                    moveTo(el.points.first().x, el.points.first().y)
                                    el.points.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(p, el.color, style = Stroke(el.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                            is DrawElement.LineShape -> drawLine(el.color, el.start, el.end, strokeWidth = el.strokeWidth, cap = StrokeCap.Round)
                            is DrawElement.RectShape -> {
                                val tl = Offset(minOf(el.start.x, el.end.x), minOf(el.start.y, el.end.y))
                                val sz = Size(kotlin.math.abs(el.end.x - el.start.x), kotlin.math.abs(el.end.y - el.start.y))
                                drawRect(el.color, topLeft = tl, size = sz, style = Stroke(el.strokeWidth))
                            }
                            is DrawElement.CircleShape -> drawCircle(el.color, radius = el.radius, center = el.center, style = Stroke(el.strokeWidth))
                            is DrawElement.TextLabel -> {
                                // Rendered via overlay Text below or native canvas on export
                            }
                        }
                    }

                    // Active drag previews
                    if (activePoints.size >= 2) {
                        val p = Path().apply {
                            moveTo(activePoints.first().x, activePoints.first().y)
                            activePoints.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        val col = if (selectedTool == DrawTool.ERASER) canvasBg else selectedColor
                        val sw = when (selectedTool) {
                            DrawTool.BRUSH -> strokeWidth * 2.4f
                            DrawTool.ERASER -> strokeWidth * 3.2f
                            else -> strokeWidth
                        }
                        drawPath(p, col, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    val s = dragStart
                    val e = dragEnd
                    if (s != null && e != null) {
                        when (selectedTool) {
                            DrawTool.LINE -> drawLine(selectedColor, s, e, strokeWidth = strokeWidth)
                            DrawTool.RECT -> drawRect(
                                selectedColor,
                                topLeft = Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                                size = Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)),
                                style = Stroke(strokeWidth)
                            )
                            DrawTool.CIRCLE -> drawCircle(selectedColor, radius = (e - s).getDistance(), center = s, style = Stroke(strokeWidth))
                            else -> Unit
                        }
                    }
                }

                // Render text annotations cleanly using IntOffset
                elements.filterIsInstance<DrawElement.TextLabel>().forEach { lbl ->
                    Text(
                        text = lbl.text,
                        color = lbl.color,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.offset {
                            androidx.compose.ui.unit.IntOffset(
                                lbl.pos.x.toInt().coerceAtLeast(4),
                                lbl.pos.y.toInt().coerceAtLeast(4)
                            )
                        }
                    )
                }

                // Animated demo cursor overlay
                demoCursor?.let { LiveCursorOverlay(cursor = it) }

                if (isGeneratingImage) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xAA080B12)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(color = ElectricCyan)
                            Text("Generating image with Gemini (30-60s)...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (imageGenError != null) {
            item {
                Text(
                    text = "Image generation error: $imageGenError",
                    style = MaterialTheme.typography.bodySmall,
                    color = CrimsonAlert
                )
            }
        }

        // Tool Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DrawTool.entries) { tool ->
                    val icon = when (tool) {
                        DrawTool.PENCIL -> Icons.Rounded.Edit
                        DrawTool.BRUSH -> Icons.Rounded.Brush
                        DrawTool.ERASER -> Icons.Rounded.AutoFixOff
                        DrawTool.LINE -> Icons.Rounded.HorizontalRule
                        DrawTool.RECT -> Icons.Rounded.CheckBoxOutlineBlank
                        DrawTool.CIRCLE -> Icons.Rounded.Circle
                        DrawTool.TEXT -> Icons.Rounded.TextFields
                    }
                    FilterChip(
                        selected = selectedTool == tool,
                        onClick = { selectedTool = tool },
                        label = { Text(tool.label) },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("draw_tool_${tool.name.lowercase()}")
                    )
                }
            }
        }

        // Color Palette & Stroke Width
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        palette.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selectedColor == color) 3.dp else 1.dp,
                                        color = if (selectedColor == color) Color.White else ObsidianOutline,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColor = color }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Stroke ${strokeWidth.toInt()}px", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.width(12.dp))
                        Slider(
                            value = strokeWidth,
                            onValueChange = { strokeWidth = it },
                            valueRange = 2f..28f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // AI Draw Shape & Actions Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showShapePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("draw_ai_demo_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = IonIndigo, contentColor = ObsidianBase)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Draw Shape")
                }
                Button(
                    onClick = { showAiGenDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("draw_generate_ai_image"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBase)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Image")
                }
                Button(
                    onClick = {
                        val bmp = exportElementsToBitmap(canvasSize.width.coerceAtLeast(512), canvasSize.height.coerceAtLeast(512), canvasBg, generatedBitmap, elements)
                        onSaveDrawing(bmp)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSignal, contentColor = ObsidianBase),
                    modifier = Modifier.testTag("draw_save_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save drawing", modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (showShapePicker) {
        AlertDialog(
            onDismissRequest = { showShapePicker = false },
            title = { Text("Draw Guided Shape") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a shape for Novara's cursor to draw on the canvas:", style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("CIRCLE" to "Circle", "RECTANGLE" to "Rectangle", "STAR" to "Star", "FLOWCHART" to "Flowchart")) { (key, label) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    triggerDemoShape = key
                                    showShapePicker = false
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShapePicker = false }) { Text("Close") }
            }
        )
    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Text Label") },
            text = {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = { Text("Label text") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            elements.add(DrawElement.TextLabel(textTargetPos, textInput.trim(), selectedColor))
                            redoStack.clear()
                        }
                        showTextDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAiGenDialog) {
        AlertDialog(
            onDismissRequest = { showAiGenDialog = false },
            title = { Text("Generate AI Canvas Image") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = imagePrompt,
                        onValueChange = { imagePrompt = it },
                        placeholder = { Text("Minimalist circuit board blueprint...") },
                        maxLines = 3
                    )
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AspectRatioOption.entries) { ratio ->
                            FilterChip(
                                selected = selectedRatio == ratio,
                                onClick = { selectedRatio = ratio },
                                label = { Text(ratio.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (imagePrompt.isNotBlank()) {
                            onGenerateImage(imagePrompt.trim(), selectedRatio)
                        }
                        showAiGenDialog = false
                    }
                ) { Text("Generate") }
            },
            dismissButton = {
                TextButton(onClick = { showAiGenDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun exportElementsToBitmap(
    width: Int,
    height: Int,
    bgColor: Color,
    backgroundBitmap: Bitmap?,
    elements: List<DrawElement>
): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(bgColor.toArgb())
    backgroundBitmap?.let {
        val scaled = Bitmap.createScaledBitmap(it, width, height, true)
        canvas.drawBitmap(scaled, 0f, 0f, null)
        if (scaled !== it) scaled.recycle()
    }
    elements.forEach { el ->
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        when (el) {
            is DrawElement.FreePath -> {
                if (el.points.size >= 2) {
                    paint.color = el.color.toArgb()
                    paint.strokeWidth = el.strokeWidth
                    val p = AndroidPath().apply {
                        moveTo(el.points.first().x, el.points.first().y)
                        el.points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    canvas.drawPath(p, paint)
                }
            }
            is DrawElement.LineShape -> {
                paint.color = el.color.toArgb()
                paint.strokeWidth = el.strokeWidth
                canvas.drawLine(el.start.x, el.start.y, el.end.x, el.end.y, paint)
            }
            is DrawElement.RectShape -> {
                paint.color = el.color.toArgb()
                paint.strokeWidth = el.strokeWidth
                canvas.drawRect(
                    minOf(el.start.x, el.end.x),
                    minOf(el.start.y, el.end.y),
                    maxOf(el.start.x, el.end.x),
                    maxOf(el.start.y, el.end.y),
                    paint
                )
            }
            is DrawElement.CircleShape -> {
                paint.color = el.color.toArgb()
                paint.strokeWidth = el.strokeWidth
                canvas.drawCircle(el.center.x, el.center.y, el.radius, paint)
            }
            is DrawElement.TextLabel -> {
                paint.style = AndroidPaint.Style.FILL
                paint.color = el.color.toArgb()
                paint.textSize = 34f
                canvas.drawText(el.text, el.pos.x, el.pos.y, paint)
            }
        }
    }
    return bmp
}
