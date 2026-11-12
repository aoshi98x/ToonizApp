package com.colombianapps.toonizapp.ui.screen

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.colombianapps.toonizapp.data.model.CustomBrush
import com.colombianapps.toonizapp.ui.components.AnimationCanvas
import com.colombianapps.toonizapp.ui.components.BrushLibraryDialog
import com.colombianapps.toonizapp.ui.components.BrushStudioDialog
import com.colombianapps.toonizapp.ui.components.RightSidebar
import com.colombianapps.toonizapp.ui.components.TimelineView
import com.colombianapps.toonizapp.ui.components.TopToolbar
import com.colombianapps.toonizapp.ui.viewmodel.StudioViewModel
import com.colombianapps.toonizapp.util.SafBrushManager
import kotlinx.coroutines.launch

private val ActiveCyan = Color(0xFF00CCCB)
private val BorderCyan = Color(0xFF163B43)
private val BgDark = Color(0xFF071215)
private val PanelBg = Color(0xFF0D1E22)

@Composable
fun AnimationStudioScreen(
    viewModel: StudioViewModel = viewModel(),
    onBackClick: () -> Unit,
    onExportClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var exportBrushTarget by remember { mutableStateOf<CustomBrush?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.importImageToNewLayer(context, uri)
        }
    }

    val importBrushLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = SafBrushManager.importBrushFromUri(context, uri, viewModel.brushRepository)
                res.onSuccess { brush ->
                    viewModel.refreshBrushes()
                    viewModel.selectBrush(brush)
                    Toast.makeText(context, "Pincel '${brush.name}' importado con éxito", Toast.LENGTH_SHORT).show()
                }.onFailure { e ->
                    Toast.makeText(context, e.message ?: "Error al importar pincel", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val exportBrushLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val brush = exportBrushTarget
        if (uri != null && brush != null) {
            scope.launch {
                val res = SafBrushManager.exportBrushToUri(context, uri, brush, viewModel.brushRepository)
                res.onSuccess {
                    Toast.makeText(context, "Pincel '${brush.name}' guardado como .toonizbrush", Toast.LENGTH_SHORT).show()
                }.onFailure { e ->
                    Toast.makeText(context, e.message ?: "Error al exportar pincel", Toast.LENGTH_SHORT).show()
                }
            }
        }
        exportBrushTarget = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Canvas
        AnimationCanvas(viewModel = viewModel)

        if (viewModel.isPlaying) {
            // Full Screen Playback Mode Banner
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .clickable { viewModel.stopPlayback() },
                shape = RoundedCornerShape(20.dp),
                color = PanelBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, ActiveCyan),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ActiveCyan))
                    Text(
                        "REPRODUCIENDO · ${viewModel.currentProject?.fps ?: 24} FPS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "Frame ${viewModel.currentFrame} / ${viewModel.getMaxFrameWithStrokes()}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ActiveCyan
                    )
                    Button(
                        onClick = { viewModel.stopPlayback() },
                        modifier = Modifier.height(28.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActiveCyan, contentColor = BgDark)
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pausar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Standard Editing View: Toolbars, Sidebar, and Timeline
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TopToolbar(
                    viewModel = viewModel,
                    onBackClick = onBackClick,
                    onExportClick = onExportClick,
                    onImportImageClick = { imagePickerLauncher.launch("image/*") }
                )
            }

            // Reset Transform Button
            if (viewModel.scale != 1f || viewModel.offsetX != 0f || viewModel.offsetY != 0f || viewModel.rotation != 0f) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 64.dp, end = 16.dp)
                        .clickable { viewModel.resetTransform() },
                    shape = RoundedCornerShape(3.dp),
                    color = ActiveCyan,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderCyan)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text("Reestablecer Vista", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BgDark)
                    }
                }
            }

            // Right Sidebar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
            ) {
                RightSidebar(
                    viewModel = viewModel,
                    onOpenBrushLibrary = { viewModel.openBrushLibrary() }
                )
            }

            // Bottom Timeline
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                TimelineView(viewModel = viewModel)
            }
        }

        // Brush Library Dialog
        if (viewModel.isBrushLibraryOpen) {
            BrushLibraryDialog(
                onDismiss = { viewModel.closeBrushLibrary() },
                availableBrushes = viewModel.availableBrushes,
                activeBrush = viewModel.activeBrush,
                onSelectBrush = { viewModel.selectBrush(it) },
                onOpenStudio = { viewModel.openBrushStudio(it) },
                onImportBrush = {
                    importBrushLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                }
            )
        }

        // Brush Creator & Studio Dialog
        if (viewModel.isBrushStudioOpen && viewModel.editingBrush != null) {
            BrushStudioDialog(
                initialBrush = viewModel.editingBrush!!,
                onDismiss = { viewModel.closeBrushStudio() },
                onSave = { updatedBrush ->
                    viewModel.saveCustomBrush(updatedBrush)
                    Toast.makeText(context, "Pincel '${updatedBrush.name}' actualizado", Toast.LENGTH_SHORT).show()
                },
                onSaveAsNew = { newBrush ->
                    viewModel.saveCustomBrush(newBrush)
                    Toast.makeText(context, "Nuevo pincel '${newBrush.name}' creado", Toast.LENGTH_SHORT).show()
                },
                onExport = { brush ->
                    exportBrushTarget = brush
                    val cleanName = brush.name.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
                    exportBrushLauncher.launch("$cleanName.toonizbrush")
                },
                onDelete = { brushId -> viewModel.deleteCustomBrush(brushId) }
            )
        }

        // Saving / Loading Progress Overlay
        if (viewModel.isSaving || viewModel.isLoading) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black.copy(alpha = 0.75f)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PanelBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ActiveCyan)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(
                                color = ActiveCyan,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = if (viewModel.isSaving) "Procesando el Proyecto..." else "Cargando Proyecto...",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Por favor espera un momento mientras se procesan los datos.",
                                fontSize = 12.sp,
                                color = Color(0xFF8FA8B0)
                            )
                        }
                    }
                }
            }
        }
    }
}
