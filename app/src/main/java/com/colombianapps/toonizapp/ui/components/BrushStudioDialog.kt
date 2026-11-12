package com.colombianapps.toonizapp.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.colombianapps.toonizapp.data.model.BrushCategory
import com.colombianapps.toonizapp.data.model.CustomBrush
import com.colombianapps.toonizapp.ui.viewmodel.DrawingManager
import uniffi.rust_core.ToolType
import java.util.UUID

private val BgDark = Color(0xFF071215)
private val PanelBg = Color(0xFF0D1E22)
private val CardBg = Color(0xFF0A181C)
private val BorderCyan = Color(0xFF163B43)
private val ActiveCyan = Color(0xFF00CCCB)
private val TextMuted = Color(0xFF8FA8B0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrushStudioDialog(
    initialBrush: CustomBrush,
    onDismiss: () -> Unit,
    onSave: (CustomBrush) -> Unit,
    onSaveAsNew: ((CustomBrush) -> Unit)? = null,
    onExport: (CustomBrush) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    // Vinculamos todos los estados con `initialBrush` como key para que siempre cargue los valores actuales del pincel
    var name by remember(initialBrush) { mutableStateOf(initialBrush.name) }
    var author by remember(initialBrush) { mutableStateOf(initialBrush.author) }
    var category by remember(initialBrush) { mutableStateOf(initialBrush.category) }
    var isEraser by remember(initialBrush) { mutableStateOf(initialBrush.isEraser) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    var defaultWidth by remember(initialBrush) { mutableFloatStateOf(initialBrush.defaultWidth) }
    var hardness by remember(initialBrush) { mutableFloatStateOf(initialBrush.hardness) }
    var spacingRatio by remember(initialBrush) { mutableFloatStateOf(initialBrush.spacingRatio) }
    var pressureSizeInfluence by remember(initialBrush) { mutableFloatStateOf(initialBrush.pressureSizeInfluence) }
    var pressureOpacityInfluence by remember(initialBrush) { mutableFloatStateOf(initialBrush.pressureOpacityInfluence) }
    var scatterJitter by remember(initialBrush) { mutableFloatStateOf(initialBrush.scatterJitter) }
    var particleCount by remember(initialBrush) { mutableIntStateOf(initialBrush.particleCount) }
    var opacityJitter by remember(initialBrush) { mutableFloatStateOf(initialBrush.opacityJitter) }
    var blurRadius by remember(initialBrush) { mutableFloatStateOf(initialBrush.blurRadius) }

    // Estados para Tapering (Afinamiento de puntas)
    var taperStart by remember(initialBrush) { mutableStateOf(initialBrush.taperStart) }
    var taperEnd by remember(initialBrush) { mutableStateOf(initialBrush.taperEnd) }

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
        particleRadiusRatio = initialBrush.particleRadiusRatio,
        opacityJitter = opacityJitter,
        blurRadius = blurRadius,
        taperStart = taperStart,
        taperEnd = taperEnd
    )

    var previewBoxWidth by remember { mutableIntStateOf(0) }
    var previewBoxHeight by remember { mutableIntStateOf(0) }

    val previewDrawingManager = remember { DrawingManager() }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var drawTrigger by remember { mutableIntStateOf(0) }

    // Sincronizar tamaño exacto en píxeles del contenedor blanco con el Bitmap de prueba
    LaunchedEffect(previewBoxWidth, previewBoxHeight) {
        if (previewBoxWidth > 0 && previewBoxHeight > 0) {
            previewDrawingManager.setSize(previewBoxWidth, previewBoxHeight)
            if (previewBitmap?.width != previewBoxWidth || previewBitmap?.height != previewBoxHeight) {
                previewBitmap?.recycle()
                val bmp = Bitmap.createBitmap(previewBoxWidth, previewBoxHeight, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(android.graphics.Color.WHITE)
                }
                previewDrawingManager.setBitmap(1L, 1, bmp)
                previewBitmap = bmp
                drawTrigger++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewDrawingManager.clearAll()
            previewBitmap?.recycle()
            previewBitmap = null
        }
    }

    fun clearPreview() {
        val bmp = previewBitmap
        if (bmp != null && !bmp.isRecycled) {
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
            border = BorderStroke(1.dp, BorderCyan)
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
                    // COLUMNA IZQUIERDA: Lienzo de prueba en tiempo real
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Prueba de Trazo en Tiempo Real:",
                            fontSize = 13.sp,
                            color = TextMuted,
                            fontWeight = FontWeight.SemiBold
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                                .border(1.5.dp, ActiveCyan, RoundedCornerShape(6.dp))
                                .onGloballyPositioned { coordinates ->
                                    val w = coordinates.size.width
                                    val h = coordinates.size.height
                                    if (w > 0 && h > 0 && (w != previewBoxWidth || h != previewBoxHeight)) {
                                        previewBoxWidth = w
                                        previewBoxHeight = h
                                    }
                                }
                                .pointerInput(currentBrushState, previewBoxWidth, previewBoxHeight) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            val clampedX = offset.x.coerceIn(0f, previewBoxWidth.toFloat())
                                            val clampedY = offset.y.coerceIn(0f, previewBoxHeight.toFloat())
                                            val toolType = if (currentBrushState.isEraser) {
                                                if (currentBrushState.blurRadius > 0f) ToolType.SOFT_ERASER else ToolType.HARD_ERASER
                                            } else ToolType.PENCIL

                                            previewDrawingManager.startPath(
                                                layerId = 1L,
                                                frameIndex = 1,
                                                x = clampedX,
                                                y = clampedY,
                                                pressure = 0.6f,
                                                color = android.graphics.Color.BLACK,
                                                baseWidth = currentBrushState.defaultWidth,
                                                toolType = toolType,
                                                hardness = currentBrushState.hardness,
                                                brush = currentBrushState
                                            )
                                            drawTrigger++
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val clampedX = change.position.x.coerceIn(0f, previewBoxWidth.toFloat())
                                            val clampedY = change.position.y.coerceIn(0f, previewBoxHeight.toFloat())
                                            val toolType = if (currentBrushState.isEraser) {
                                                if (currentBrushState.blurRadius > 0f) ToolType.SOFT_ERASER else ToolType.HARD_ERASER
                                            } else ToolType.PENCIL

                                            previewDrawingManager.addPathPoint(
                                                layerId = 1L,
                                                frameIndex = 1,
                                                x = clampedX,
                                                y = clampedY,
                                                pressure = change.pressure.coerceIn(0.2f, 1.0f),
                                                color = android.graphics.Color.BLACK,
                                                baseWidth = currentBrushState.defaultWidth,
                                                toolType = toolType,
                                                hardness = currentBrushState.hardness,
                                                brush = currentBrushState
                                            )
                                            drawTrigger++
                                        },
                                        onDragEnd = {
                                            previewDrawingManager.endPath(1L, 1)
                                            drawTrigger++
                                        },
                                        onDragCancel = {
                                            previewDrawingManager.endPath(1L, 1)
                                            drawTrigger++
                                        }
                                    )
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val triggerVal = drawTrigger
                                val canvasW = size.width.toInt()
                                val canvasH = size.height.toInt()
                                if (triggerVal >= 0 && canvasW > 0 && canvasH > 0) {
                                    val destRect = Rect(0, 0, canvasW, canvasH)
                                    val liveBmp = previewDrawingManager.findBitmap(1L, 1) ?: previewBitmap
                                    if (liveBmp != null && !liveBmp.isRecycled) {
                                        drawIntoCanvas { canvas ->
                                            canvas.nativeCanvas.drawBitmap(liveBmp, null, destRect, null)
                                        }
                                    }

                                    val overlayBmp = previewDrawingManager.getOverlayBitmap()
                                    if (overlayBmp != null && !overlayBmp.isRecycled) {
                                        drawIntoCanvas { canvas ->
                                            canvas.nativeCanvas.drawBitmap(overlayBmp, null, destRect, null)
                                        }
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

                    // COLUMNA DERECHA: Parámetros y Sliders
                    Column(
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Fila compacta: Nombre + Dropdown Categoría
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Nombre del Pincel", color = TextMuted, fontSize = 11.sp) },
                                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
                                singleLine = true,
                                modifier = Modifier.weight(1.3f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ActiveCyan,
                                    unfocusedBorderColor = BorderCyan
                                )
                            )

                            ExposedDropdownMenuBox(
                                expanded = categoryDropdownExpanded,
                                onExpandedChange = { categoryDropdownExpanded = !categoryDropdownExpanded },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = "${category.icon} ${category.displayName}",
                                    onValueChange = {},
                                    readOnly = true,
                                    singleLine = true,
                                    label = { Text("Categoría", color = TextMuted, fontSize = 11.sp) },
                                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded)
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ActiveCyan,
                                        unfocusedBorderColor = BorderCyan,
                                        focusedContainerColor = CardBg,
                                        unfocusedContainerColor = CardBg
                                    ),
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                )

                                ExposedDropdownMenu(
                                    expanded = categoryDropdownExpanded,
                                    onDismissRequest = { categoryDropdownExpanded = false },
                                    modifier = Modifier.background(PanelBg)
                                ) {
                                    BrushCategory.entries.forEach { cat ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${cat.icon} ${cat.displayName}",
                                                    fontSize = 12.sp,
                                                    color = if (cat == category) ActiveCyan else Color.White,
                                                    fontWeight = if (cat == category) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                category = cat
                                                isEraser = (cat == BrushCategory.ERASER)
                                                categoryDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Fila compacta de Checkboxes para Tapering (Puntas de inicio y fin)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardBg, RoundedCornerShape(4.dp))
                                .border(1.dp, BorderCyan, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrushCheckboxItem(
                                label = "Punta Inicial (Taper Start)",
                                checked = taperStart,
                                onCheckedChange = { taperStart = it },
                                modifier = Modifier.weight(1f)
                            )

                            BrushCheckboxItem(
                                label = "Punta Final (Taper End)",
                                checked = taperEnd,
                                onCheckedChange = { taperEnd = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider(color = BorderCyan)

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

                        // Guardar como copia nueva con nuevo UUID
                        OutlinedButton(
                            onClick = {
                                val duplicatedBrush = currentBrushState.copy(
                                    id = UUID.randomUUID().toString(),
                                    name = if (currentBrushState.name == initialBrush.name) "${currentBrushState.name} (Copia)" else currentBrushState.name,
                                    isBuiltIn = false
                                )
                                if (onSaveAsNew != null) {
                                    onSaveAsNew(duplicatedBrush)
                                } else {
                                    onSave(duplicatedBrush)
                                }
                            },
                            border = BorderStroke(1.dp, ActiveCyan),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ActiveCyan),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar como nuevo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        // Sobrescribir el pincel actual (mantiene el mismo ID)
                        Button(
                            onClick = { onSave(currentBrushState) },
                            colors = ButtonDefaults.buttonColors(containerColor = ActiveCyan, contentColor = BgDark),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrushCheckboxItem(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = ActiveCyan,
                uncheckedColor = TextMuted,
                checkmarkColor = BgDark
            ),
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (checked) Color.White else TextMuted,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
        )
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