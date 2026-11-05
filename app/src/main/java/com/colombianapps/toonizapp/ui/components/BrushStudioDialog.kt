package com.colombianapps.toonizapp.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.colombianapps.toonizapp.data.model.BrushCategory
import com.colombianapps.toonizapp.data.model.CustomBrush
import com.colombianapps.toonizapp.ui.viewmodel.DrawingManager
import uniffi.rust_core.ToolType

private val BgDark = Color(0xFF071215)
private val PanelBg = Color(0xFF0D1E22)
private val CardBg = Color(0xFF0A181C)
private val BorderCyan = Color(0xFF163B43)
private val ActiveCyan = Color(0xFF00CCCB)
private val TextMuted = Color(0xFF8FA8B0)

@Composable
fun BrushStudioDialog(
    initialBrush: CustomBrush,
    onDismiss: () -> Unit,
    onSave: (CustomBrush) -> Unit,
    onExport: (CustomBrush) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialBrush.name) }
    var author by remember { mutableStateOf(initialBrush.author) }
    var category by remember { mutableStateOf(initialBrush.category) }
    var isEraser by remember { mutableStateOf(initialBrush.isEraser) }

    var defaultWidth by remember { mutableFloatStateOf(initialBrush.defaultWidth) }
    var hardness by remember { mutableFloatStateOf(initialBrush.hardness) }
    var spacingRatio by remember { mutableFloatStateOf(initialBrush.spacingRatio) }
    var pressureSizeInfluence by remember { mutableFloatStateOf(initialBrush.pressureSizeInfluence) }
    var pressureOpacityInfluence by remember { mutableFloatStateOf(initialBrush.pressureOpacityInfluence) }
    var scatterJitter by remember { mutableFloatStateOf(initialBrush.scatterJitter) }
    var particleCount by remember { mutableIntStateOf(initialBrush.particleCount) }
    var opacityJitter by remember { mutableFloatStateOf(initialBrush.opacityJitter) }
    var blurRadius by remember { mutableFloatStateOf(initialBrush.blurRadius) }

    val currentBrushState = CustomBrush(
        id = initialBrush.id,
        name = name.ifBlank { "Pincel Personalizado" },
        author = author.ifBlank { "Usuario" },
        category = category,
        isBuiltIn = initialBrush.isBuiltIn,
        isEraser = isEraser,
        defaultWidth = defaultWidth,
        hardness = hardness,
        spacingRatio = spacingRatio,
        pressureSizeInfluence = pressureSizeInfluence,
        pressureOpacityInfluence = pressureOpacityInfluence,
        scatterJitter = scatterJitter,
        particleCount = particleCount,
        opacityJitter = opacityJitter,
        blurRadius = blurRadius
    )

    var previewBoxWidth by remember { mutableIntStateOf(0) }
    var previewBoxHeight by remember { mutableIntStateOf(0) }

    val previewDrawingManager = remember { DrawingManager() }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var drawTrigger by remember { mutableIntStateOf(0) }

    // Dynamically size DrawingManager and bitmap when layout box size is measured
    LaunchedEffect(previewBoxWidth, previewBoxHeight) {
        if (previewBoxWidth > 0 && previewBoxHeight > 0) {
            previewDrawingManager.setSize(previewBoxWidth, previewBoxHeight)
            val bmp = Bitmap.createBitmap(previewBoxWidth, previewBoxHeight, Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.WHITE)
            }
            previewDrawingManager.setBitmap(1L, 1, bmp)
            previewBitmap = bmp
            drawTrigger++
        }
    }

    fun clearPreview() {
        val bmp = previewBitmap
        if (bmp != null) {
            val canvas = Canvas(bmp)
            canvas.drawColor(android.graphics.Color.WHITE)
            previewDrawingManager.setBitmap(1L, 1, bmp)
            drawTrigger++
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(8.dp)),
            color = PanelBg,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderCyan)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialBrush.isBuiltIn) "🎨 Ajustes de Pincel (Predefinido)" else "🖌️ Estudio de Pinceles",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                HorizontalDivider(color = BorderCyan, modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // LEFT COLUMN: Live Test Canvas Box
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Prueba de Trazo en Tiempo Real:", fontSize = 13.sp, color = TextMuted, fontWeight = FontWeight.SemiBold)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .onSizeChanged { size ->
                                    if (size.width > 0 && size.height > 0 && (size.width != previewBoxWidth || size.height != previewBoxHeight)) {
                                        previewBoxWidth = size.width
                                        previewBoxHeight = size.height
                                    }
                                }
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                                .border(1.5.dp, ActiveCyan, RoundedCornerShape(6.dp))
                                .pointerInput(currentBrushState) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            previewDrawingManager.startPath(offset.x, offset.y, 0.5f)
                                            drawTrigger++
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val toolType = if (currentBrushState.isEraser) {
                                                if (currentBrushState.blurRadius > 0f) ToolType.SOFT_ERASER else ToolType.HARD_ERASER
                                            } else ToolType.PENCIL

                                            previewDrawingManager.addPathPoint(
                                                layerId = 1L,
                                                frameIndex = 1,
                                                x = change.position.x,
                                                y = change.position.y,
                                                pressure = change.pressure.coerceAtLeast(0.3f),
                                                color = android.graphics.Color.BLACK,
                                                baseWidth = currentBrushState.defaultWidth,
                                                toolType = toolType,
                                                hardness = currentBrushState.hardness,
                                                brush = currentBrushState
                                            )
                                            drawTrigger++
                                        }
                                    )
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val triggerVal = drawTrigger
                                val liveBmp = if (triggerVal >= 0) (previewDrawingManager.findBitmap(1L, 1) ?: previewBitmap) else previewBitmap
                                if (liveBmp != null && !liveBmp.isRecycled) {
                                    drawIntoCanvas { canvas ->
                                        canvas.nativeCanvas.drawBitmap(liveBmp, 0f, 0f, null)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { clearPreview() },
                                colors = ButtonDefaults.buttonColors(containerColor = CardBg, contentColor = Color.White),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Limpiar Lienzo", fontSize = 11.sp)
                            }

                            Button(
                                onClick = { onExport(currentBrushState) },
                                colors = ButtonDefaults.buttonColors(containerColor = BorderCyan, contentColor = ActiveCyan),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Exportar", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Exportar (.toonizbrush)", fontSize = 11.sp)
                            }
                        }
                    }

                    // RIGHT COLUMN: Parameters Sliders & Inputs
                    Column(
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Brush Name
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nombre del Pincel", color = TextMuted, fontSize = 11.sp) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ActiveCyan,
                                unfocusedBorderColor = BorderCyan
                            )
                        )

                        // Category Selector
                        Text("Categoría:", fontSize = 11.sp, color = TextMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BrushCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = (category == cat),
                                    onClick = {
                                        category = cat
                                        isEraser = (cat == BrushCategory.ERASER)
                                    },
                                    label = { Text("${cat.icon} ${cat.displayName}", fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ActiveCyan,
                                        selectedLabelColor = BgDark,
                                        containerColor = CardBg,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        HorizontalDivider(color = BorderCyan)

                        // Sliders
                        SliderSetting("Ancho Base: ${defaultWidth.toInt()} px", defaultWidth, 1f..120f) { defaultWidth = it }
                        SliderSetting("Dureza: ${(hardness * 100).toInt()}%", hardness, 0.05f..1.0f) { hardness = it }
                        SliderSetting("Espaciado de Sellos: ${(spacingRatio * 100).toInt()}%", spacingRatio, 0.05f..0.8f) { spacingRatio = it }
                        SliderSetting("Efecto de Presión en Grosor: ${(pressureSizeInfluence * 100).toInt()}%", pressureSizeInfluence, 0f..1f) { pressureSizeInfluence = it }
                        SliderSetting("Efecto de Presión en Opacidad: ${(pressureOpacityInfluence * 100).toInt()}%", pressureOpacityInfluence, 0f..1f) { pressureOpacityInfluence = it }
                        SliderSetting("Dispersión (Scatter Jitter): ${(scatterJitter * 100).toInt()}%", scatterJitter, 0f..1f) { scatterJitter = it }
                        SliderSetting("Partículas por Paso: $particleCount", particleCount.toFloat(), 1f..20f) { particleCount = it.toInt() }
                        SliderSetting("Variación Aleatoria de Opacidad: ${(opacityJitter * 100).toInt()}%", opacityJitter, 0f..1f) { opacityJitter = it }
                        SliderSetting("Radio de Desenfoque (Blur): ${blurRadius.toInt()} px", blurRadius, 0f..30f) { blurRadius = it }
                    }
                }

                HorizontalDivider(color = BorderCyan, modifier = Modifier.padding(vertical = 8.dp))

                // Footer Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!initialBrush.isBuiltIn && onDelete != null) {
                        IconButton(
                            onClick = { onDelete(initialBrush.id) },
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color(0xFFE57373))
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar Pincel")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = CardBg, contentColor = Color.White),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text("Cancelar", fontSize = 12.sp)
                        }

                        Button(
                            onClick = { onSave(currentBrushState) },
                            colors = ButtonDefaults.buttonColors(containerColor = ActiveCyan, contentColor = BgDark),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text("Guardar Pincel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderSetting(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Text(label, fontSize = 11.sp, color = TextMuted)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = ActiveCyan,
                inactiveTrackColor = CardBg
            )
        )
    }
}
