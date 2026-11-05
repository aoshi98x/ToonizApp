package com.colombianapps.toonizapp.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.colombianapps.toonizapp.data.model.BrushCategory
import com.colombianapps.toonizapp.data.model.CustomBrush
import com.colombianapps.toonizapp.util.BrushPreviewGenerator

private val BgDark = Color(0xFF071215)
private val PanelBg = Color(0xFF0D1E22)
private val CardBg = Color(0xFF0A181C)
private val BorderCyan = Color(0xFF163B43)
private val ActiveCyan = Color(0xFF00CCCB)
private val TextMuted = Color(0xFF8FA8B0)

@Composable
fun BrushLibraryDialog(
    onDismiss: () -> Unit,
    availableBrushes: List<CustomBrush>,
    activeBrush: CustomBrush,
    onSelectBrush: (CustomBrush) -> Unit,
    onOpenStudio: (CustomBrush?) -> Unit,
    onImportBrush: () -> Unit
) {
    var selectedCategoryFilter by remember { mutableStateOf<BrushCategory?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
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
                        text = "🎨 Librería de Pinceles y Herramientas",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                HorizontalDivider(color = BorderCyan, modifier = Modifier.padding(vertical = 8.dp))

                // Category Filter Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = (selectedCategoryFilter == null),
                        onClick = { selectedCategoryFilter = null },
                        label = { Text("Todos (${availableBrushes.size})", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ActiveCyan,
                            selectedLabelColor = BgDark,
                            containerColor = CardBg,
                            labelColor = Color.White
                        )
                    )
                    BrushCategory.entries.forEach { cat ->
                        val count = availableBrushes.count { it.category == cat }
                        if (count > 0) {
                            FilterChip(
                                selected = (selectedCategoryFilter == cat),
                                onClick = { selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat },
                                label = { Text("${cat.icon} ${cat.displayName} ($count)", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ActiveCyan,
                                    selectedLabelColor = BgDark,
                                    containerColor = CardBg,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Filtered Brushes List with S-Stroke Previews
                val filteredBrushes = if (selectedCategoryFilter == null) {
                    availableBrushes
                } else {
                    availableBrushes.filter { it.category == selectedCategoryFilter }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredBrushes, key = { it.id }) { brush ->
                        val isSelected = (brush.id == activeBrush.id)

                        // Render 'S' stroke preview bitmap
                        val previewBmp = remember(brush.id, brush.defaultWidth, brush.hardness, brush.blurRadius, brush.scatterJitter) {
                            BrushPreviewGenerator.generateSStrokePreview(brush, width = 220, height = 70)
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) ActiveCyan.copy(alpha = 0.15f) else CardBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) ActiveCyan else BorderCyan),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectBrush(brush)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Left: Info
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(brush.category.icon, fontSize = 16.sp)
                                        Text(
                                            text = brush.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) ActiveCyan else Color.White
                                        )
                                    }
                                    Text(
                                        text = if (brush.isBuiltIn) "Pincel Predefinido" else "Creado por ${brush.author}",
                                        fontSize = 10.sp,
                                        color = TextMuted
                                    )
                                    Text(
                                        text = "Grosor: ${brush.defaultWidth.toInt()}px  ·  Dureza: ${(brush.hardness * 100).toInt()}%",
                                        fontSize = 10.sp,
                                        color = TextMuted
                                    )
                                }

                                // Middle: Visual 'S' Stroke Preview Box
                                Box(
                                    modifier = Modifier
                                        .width(150.dp)
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White)
                                        .border(1.dp, BorderCyan, RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = previewBmp.asImageBitmap(),
                                        contentDescription = "Muestra de trazo en S",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                // Right: Actions
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isSelected) {
                                        Surface(
                                            shape = RoundedCornerShape(3.dp),
                                            color = ActiveCyan
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = BgDark, modifier = Modifier.size(12.dp))
                                                Text("Activo", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BgDark)
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                onSelectBrush(brush)
                                                onDismiss()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = BorderCyan, contentColor = Color.White),
                                            shape = RoundedCornerShape(4.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text("Usar", fontSize = 11.sp)
                                        }
                                    }

                                    if (!brush.isEraser) {
                                        IconButton(
                                            onClick = {
                                                onOpenStudio(brush)
                                                onDismiss()
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderCyan, modifier = Modifier.padding(vertical = 8.dp))

                // Bottom Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onOpenStudio(null)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ActiveCyan, contentColor = BgDark),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("➕ Crear Nuevo Pincel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                onImportBrush()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CardBg, contentColor = Color.White),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("📂 Importar (.toonizbrush)", fontSize = 12.sp)
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = CardBg, contentColor = Color.White),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text("Cerrar", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
