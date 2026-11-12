package com.colombianapps.toonizapp.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.colombianapps.toonizapp.data.model.AnimationProject
import com.colombianapps.toonizapp.data.model.BuiltInBrushes
import com.colombianapps.toonizapp.data.model.CustomBrush
import com.colombianapps.toonizapp.data.repository.BrushRepository
import com.colombianapps.toonizapp.data.repository.ProjectRepository
import uniffi.rust_core.AnimationEngine
import uniffi.rust_core.Layer
import uniffi.rust_core.OnionStroke
import uniffi.rust_core.Stroke
import uniffi.rust_core.ToolType
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class SelectionType {
    RECTANGLE,
    POLYGON,
    FREEHAND
}

enum class CanvasTool {
    SELECTION,
    PENCIL,
    HARD_ERASER,
    SOFT_ERASER
}

enum class SelectionHandle {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    ROTATE
}

data class FrameCellSummary(
    val hasStrokes: Boolean,
    val exposure: Int
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    val projectRepository = ProjectRepository(application)
    val brushRepository = BrushRepository(application)
    val engine = AnimationEngine()
    val drawingManager = DrawingManager()

    val availableBrushes = mutableStateListOf<CustomBrush>().apply {
        addAll(brushRepository.getAllBrushes())
    }

    var activeBrush by mutableStateOf<CustomBrush>(BuiltInBrushes.HB_PENCIL)
        private set

    var isBrushStudioOpen by mutableStateOf(false)
    var isBrushLibraryOpen by mutableStateOf(false)
    var editingBrush by mutableStateOf<CustomBrush?>(null)

    val playbackManager = PlaybackManager(
        scope = viewModelScope,
        getCurrentFrame = { currentFrame },
        updateCurrentFrame = { updateCurrentFrame(it) },
        getFps = { currentProject?.fps ?: 24 },
        getMaxFrame = { getMaxFrameWithStrokes() },
        hasLayers = { layers.isNotEmpty() }
    )

    val selectionManager = SelectionManager(
        drawingManager = drawingManager,
        getActiveLayerId = { activeLayerId },
        getCurrentFrame = { currentFrame },
        onDeleteDrawingAtFrame = { layerId, frame -> deleteDrawingAtFrame(layerId, frame) },
        onInvalidateCellCache = { invalidateCellCache() },
        onSetUnsavedChanges = { hasUnsavedChanges = it },
        onIncrementDrawNonce = { drawNonce++ },
        getCellSummary = { l, f -> getCellSummary(l, f) }
    )

    val undoRedoManager = UndoRedoManager(
        drawingManager = drawingManager,
        getActiveLayerId = { activeLayerId },
        getCurrentFrame = { currentFrame }
    )

    val drawingToolContext = DrawingToolContext()

    var currentProject by mutableStateOf<AnimationProject?>(null)
        private set

    var hasUnsavedChanges by mutableStateOf(false)
        private set

    var isSaving by mutableStateOf(false)
        private set

    var isLoading by mutableStateOf(false)
        private set

    var activeTool by mutableStateOf(CanvasTool.PENCIL)
        private set

    var activeSelectionType by mutableStateOf(SelectionType.RECTANGLE)
        private set

    // Selection Transformation State
    val selectionPoints = mutableStateListOf<Offset>()
    var isSelectionActive by mutableStateOf(false)
    var selectionBounds by mutableStateOf<Rect?>(null)
    var selectionBitmap by mutableStateOf<Bitmap?>(null)

    // Selection Transform values
    var selectionScaleX by mutableStateOf(1f)
    var selectionScaleY by mutableStateOf(1f)
    var selectionRotation by mutableStateOf(0f)
    var selectionOffsetX by mutableStateOf(0f)
    var selectionOffsetY by mutableStateOf(0f)
    var initialRotationOffset = 0f
    var isSelectionFlippedHorizontally by mutableStateOf(false)
    var isSelectionFlippedVertically by mutableStateOf(false)
    var activeHandle by mutableStateOf(SelectionHandle.NONE)

    var selectedTool by mutableStateOf(ToolType.PENCIL)
        private set

    var currentColor by mutableStateOf(Color.Black)
        private set

    var currentColorArgb by mutableStateOf(android.graphics.Color.BLACK)
        private set

    var toolHue by mutableStateOf(0f)
        private set

    var toolSaturation by mutableStateOf(0f)
        private set

    var toolBrightness by mutableStateOf(0f)
        private set

    var strokeWidth by mutableStateOf(8f)
        private set

    var strokeHardness by mutableStateOf(0.5f)
        private set

    var isColorPickerOpen by mutableStateOf(false)

    var scale by mutableStateOf(1f)
        private set

    var offsetX by mutableStateOf(0f)
        private set

    var offsetY by mutableStateOf(0f)
        private set

    var rotation by mutableStateOf(0f)
        private set

    var isCanvasFlippedHorizontally by mutableStateOf(false)
        private set

    fun toggleCanvasFlipHorizontal() {
        isCanvasFlippedHorizontally = !isCanvasFlippedHorizontally
    }

    var currentFrame by mutableStateOf(1)
        private set

    var layers by mutableStateOf<List<Layer>>(emptyList())
        private set

    var activeLayerId by mutableStateOf(0L)
        private set

    var currentScreenPosition by mutableStateOf<Offset?>(null)
        private set

    var isPointerDown by mutableStateOf(false)
        private set

    val isPlaying: Boolean get() = playbackManager.isPlaying
    val canUndo: Boolean get() = undoRedoManager.canUndo
    val canRedo: Boolean get() = undoRedoManager.canRedo

    var drawNonce by mutableStateOf(0)
        private set

    var strokesVersion by mutableStateOf(0)
        private set

    var onionSkinPast by mutableStateOf(1)
        private set

    var onionSkinFuture by mutableStateOf(1)
        private set

    private val layerOpacityMap = mutableMapOf<Long, Float>()
    private val frameCellCache = mutableMapOf<Pair<ULong, UInt>, FrameCellSummary>()
    private var autoSaveJob: Job? = null

    fun setPointerState(down: Boolean, screenPos: Offset?) {
        isPointerDown = down
        currentScreenPosition = if (down) screenPos else null
    }

    fun restoreLayersState(newLayers: List<Layer>, activeId: Long) {
        layers = newLayers
        if (newLayers.any { it.id.toLong() == activeId }) {
            activeLayerId = activeId
            engine.setActiveLayer(activeId.toULong())
        } else if (newLayers.isNotEmpty()) {
            activeLayerId = newLayers.first().id.toLong()
            engine.setActiveLayer(activeLayerId.toULong())
        }
        drawNonce++
        invalidateCellCache()
    }

    fun startSelectionFromBounds(bounds: Rect) {
        if (activeLayerId == 0L) return
        val srcBmp = drawingManager.findBitmap(activeLayerId, currentFrame) ?: return
        val left = bounds.left.toInt().coerceIn(0, srcBmp.width - 1)
        val top = bounds.top.toInt().coerceIn(0, srcBmp.height - 1)
        val right = bounds.right.toInt().coerceIn(left + 1, srcBmp.width)
        val bottom = bounds.bottom.toInt().coerceIn(top + 1, srcBmp.height)
        val width = right - left
        val height = bottom - top
        if (width <= 0 || height <= 0) return

        val extracted = Bitmap.createBitmap(srcBmp, left, top, width, height)
        selectionBitmap = extracted
        selectionBounds = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
        isSelectionActive = true

        val canvas = android.graphics.Canvas(srcBmp)
        val clearPaint = android.graphics.Paint().apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        }
        canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), clearPaint)

        selectionScaleX = 1f
        selectionScaleY = 1f
        selectionRotation = 0f
        selectionOffsetX = 0f
        selectionOffsetY = 0f
        isSelectionFlippedHorizontally = false
        isSelectionFlippedVertically = false
        activeHandle = SelectionHandle.NONE

        drawNonce++
    }

    fun finalizeSelectionArea(bounds: Rect) {
        if (bounds.width > 2f && bounds.height > 2f) {
            startSelectionFromBounds(bounds)
        } else {
            clearSelectionBounds()
        }
    }

    fun getSelectionPivot(): Offset? {
        val bounds = selectionBounds ?: return null
        return Offset(bounds.center.x + selectionOffsetX, bounds.center.y + selectionOffsetY)
    }

    fun flipSelectionHorizontal() {
        isSelectionFlippedHorizontally = !isSelectionFlippedHorizontally
        drawNonce++
    }

    fun flipSelectionVertical() {
        isSelectionFlippedVertically = !isSelectionFlippedVertically
        drawNonce++
    }

    fun rotateSelection90() {
        selectionRotation = (selectionRotation + 90f) % 360f
        drawNonce++
    }

    fun startHandleDrag(sheetX: Float, sheetY: Float) {
        val bounds = selectionBounds ?: return
        val pivot = getSelectionPivot() ?: return

        val dx = sheetX - pivot.x
        val dy = sheetY - pivot.y
        val distToPivot = hypot(dx, dy)

        if (distToPivot < 15f) {
            activeHandle = SelectionHandle.MOVE
            return
        }

        val currentScaleX = selectionScaleX
        val currentScaleY = selectionScaleY
        val halfW = (bounds.width * currentScaleX) / 2f
        val halfH = (bounds.height * currentScaleY) / 2f

        val rad = Math.toRadians(-selectionRotation.toDouble())
        val cosRad = cos(rad).toFloat()
        val sinRad = sin(rad).toFloat()

        val unRotX = dx * cosRad - dy * sinRad
        val unRotY = dx * sinRad + dy * cosRad

        val stemY = -halfH - 35f
        if (hypot(unRotX, unRotY - stemY) < 25f) {
            activeHandle = SelectionHandle.ROTATE
            initialRotationOffset = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat() - selectionRotation
            return
        }

        val handleRadius = 25f
        val isTopLeft = hypot(unRotX - (-halfW), unRotY - (-halfH)) < handleRadius
        val isTopRight = hypot(unRotX - halfW, unRotY - (-halfH)) < handleRadius
        val isBottomLeft = hypot(unRotX - (-halfW), unRotY - halfH) < handleRadius
        val isBottomRight = hypot(unRotX - halfW, unRotY - halfH) < handleRadius

        when {
            isTopLeft -> activeHandle = SelectionHandle.TOP_LEFT
            isTopRight -> activeHandle = SelectionHandle.TOP_RIGHT
            isBottomLeft -> activeHandle = SelectionHandle.BOTTOM_LEFT
            isBottomRight -> activeHandle = SelectionHandle.BOTTOM_RIGHT
            unRotX in -halfW..halfW && unRotY in -halfH..halfH -> activeHandle = SelectionHandle.MOVE
            else -> activeHandle = SelectionHandle.NONE
        }
    }

    fun handleSelectionDrag(deltaX: Float, deltaY: Float, sheetX: Float, sheetY: Float) {
        val bounds = selectionBounds ?: return
        val pivot = getSelectionPivot() ?: return

        when (activeHandle) {
            SelectionHandle.MOVE -> {
                selectionOffsetX += deltaX
                selectionOffsetY += deltaY
            }
            SelectionHandle.ROTATE -> {
                val dx = sheetX - pivot.x
                val dy = sheetY - pivot.y
                val currentAngle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
                selectionRotation = (currentAngle - initialRotationOffset) % 360f
            }
            SelectionHandle.TOP_LEFT, SelectionHandle.TOP_RIGHT, SelectionHandle.BOTTOM_LEFT, SelectionHandle.BOTTOM_RIGHT -> {
                val origW = bounds.width.coerceAtLeast(1f)
                val origH = bounds.height.coerceAtLeast(1f)

                val rad = Math.toRadians(-selectionRotation.toDouble())
                val cosRad = cos(rad).toFloat()
                val sinRad = sin(rad).toFloat()

                val localDeltaX = deltaX * cosRad - deltaY * sinRad
                val localDeltaY = deltaX * sinRad + deltaY * cosRad

                val signX = if (activeHandle == SelectionHandle.TOP_RIGHT || activeHandle == SelectionHandle.BOTTOM_RIGHT) 1f else -1f
                val signY = if (activeHandle == SelectionHandle.BOTTOM_LEFT || activeHandle == SelectionHandle.BOTTOM_RIGHT) 1f else -1f

                val changeX = (localDeltaX * signX) / origW
                val changeY = (localDeltaY * signY) / origH

                val uniformChange = (changeX + changeY) / 2f

                val newScaleX = (selectionScaleX + uniformChange).coerceIn(0.1f, 10f)
                val newScaleY = (selectionScaleY + uniformChange).coerceIn(0.1f, 10f)

                selectionScaleX = newScaleX
                selectionScaleY = newScaleY
            }
            SelectionHandle.NONE -> {}
        }
        drawNonce++
    }

    fun transformSelectionByGesture(panX: Float, panY: Float, zoom: Float, rotationDeltaDegrees: Float) {
        if (!isSelectionActive || selectionBitmap == null) return
        selectionOffsetX += panX
        selectionOffsetY += panY
        selectionScaleX = (selectionScaleX * zoom).coerceIn(0.1f, 10f)
        selectionScaleY = (selectionScaleY * zoom).coerceIn(0.1f, 10f)
        selectionRotation = (selectionRotation + rotationDeltaDegrees) % 360f
        drawNonce++
    }

    fun applySelectionTransform() {
        val bounds = selectionBounds ?: return
        val selBmp = selectionBitmap ?: return

        val targetBmp = drawingManager.getBitmap(activeLayerId, currentFrame)
        val canvas = android.graphics.Canvas(targetBmp)

        val matrix = android.graphics.Matrix()
        matrix.postTranslate(-selBmp.width / 2f, -selBmp.height / 2f)

        val flipX = if (isSelectionFlippedHorizontally) -1f else 1f
        val flipY = if (isSelectionFlippedVertically) -1f else 1f
        matrix.postScale(selectionScaleX * flipX, selectionScaleY * flipY)
        matrix.postRotate(selectionRotation)

        val centerX = bounds.center.x + selectionOffsetX
        val centerY = bounds.center.y + selectionOffsetY
        matrix.postTranslate(centerX, centerY)

        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(selBmp, matrix, paint)

        hasUnsavedChanges = true
        clearSelectionBounds()
    }

    fun clearSelectionBounds() {
        selectionPoints.clear()
        selectionBounds = null
        selectionBitmap?.recycle()
        selectionBitmap = null
        isSelectionActive = false
        activeHandle = SelectionHandle.NONE
        drawNonce++
    }

    fun setLayerOpacity(layerId: Long, opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        layerOpacityMap[layerId] = clamped
        drawNonce++
    }

    fun getLayerOpacity(layerId: Long): Float {
        return layerOpacityMap[layerId] ?: 1f
    }

    fun invalidateCellCache() {
        frameCellCache.clear()
        strokesVersion++
    }

    fun refreshBrushes() {
        val list = brushRepository.getAllBrushes()
        availableBrushes.clear()
        availableBrushes.addAll(list)
    }

    fun openBrushLibrary() {
        isBrushLibraryOpen = true
    }

    fun closeBrushLibrary() {
        isBrushLibraryOpen = false
    }

    fun selectBrush(brush: CustomBrush) {
        activeBrush = brush
        strokeWidth = brush.defaultWidth
        strokeHardness = brush.hardness
        if (brush.isEraser) {
            val eraserTool = if (brush.blurRadius > 0f) CanvasTool.SOFT_ERASER else CanvasTool.HARD_ERASER
            activeTool = eraserTool
            selectedTool = if (brush.blurRadius > 0f) ToolType.SOFT_ERASER else ToolType.HARD_ERASER
        } else {
            activeTool = CanvasTool.PENCIL
            selectedTool = ToolType.PENCIL
        }
    }

    fun openBrushStudio(brush: CustomBrush? = null) {
        val target = brush ?: activeBrush
        if (target.isEraser) return
        editingBrush = if (target.isBuiltIn) {
            target.copy(
                id = java.util.UUID.randomUUID().toString(),
                name = "${target.name} (Copia)",
                isBuiltIn = false
            )
        } else {
            target
        }
        isBrushStudioOpen = true
    }

    fun closeBrushStudio() {
        isBrushStudioOpen = false
        editingBrush = null
    }

    fun saveCustomBrush(brush: CustomBrush) {
        brushRepository.saveBrush(brush)
        refreshBrushes()
        selectBrush(brush)
        closeBrushStudio()
    }

    fun deleteCustomBrush(brushId: String) {
        brushRepository.deleteBrush(brushId)
        refreshBrushes()
        if (activeBrush.id == brushId) {
            selectBrush(BuiltInBrushes.HB_PENCIL)
        }
        closeBrushStudio()
    }

    fun selectCanvasTool(tool: CanvasTool) {
        if (isSelectionActive && selectionBitmap != null && tool != CanvasTool.SELECTION) {
            applySelectionTransform()
        }
        activeTool = tool
        when (tool) {
            CanvasTool.PENCIL -> {
                if (activeBrush.isEraser) {
                    activeBrush = BuiltInBrushes.HB_PENCIL
                }
                selectTool(ToolType.PENCIL)
            }
            CanvasTool.HARD_ERASER -> {
                activeBrush = BuiltInBrushes.HARD_ERASER
                strokeWidth = BuiltInBrushes.HARD_ERASER.defaultWidth
                strokeHardness = BuiltInBrushes.HARD_ERASER.hardness
                selectTool(ToolType.HARD_ERASER)
            }
            CanvasTool.SOFT_ERASER -> {
                activeBrush = BuiltInBrushes.SOFT_ERASER
                strokeWidth = BuiltInBrushes.SOFT_ERASER.defaultWidth
                strokeHardness = BuiltInBrushes.SOFT_ERASER.hardness
                selectTool(ToolType.SOFT_ERASER)
            }
            CanvasTool.SELECTION -> {}
        }
    }

    fun selectSelectionType(type: SelectionType) {
        if (isSelectionActive && selectionBitmap != null) {
            applySelectionTransform()
        }
        activeSelectionType = type
        selectCanvasTool(CanvasTool.SELECTION)
        clearSelectionBounds()
    }

    fun selectTool(tool: ToolType) {
        selectedTool = tool
    }

    fun updateColor(color: Color) {
        currentColor = color
        currentColorArgb = color.toArgb()

        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(currentColorArgb, hsv)
        toolHue = hsv[0]
        toolSaturation = hsv[1]
        toolBrightness = hsv[2]
    }

    fun setHue(h: Float) {
        toolHue = h.coerceIn(0f, 360f)
        val hsv = floatArrayOf(toolHue, toolSaturation, toolBrightness)
        updateColor(Color.hsv(hsv[0], hsv[1], hsv[2]))
    }

    fun setSaturation(s: Float) {
        toolSaturation = s.coerceIn(0f, 1f)
        val hsv = floatArrayOf(toolHue, toolSaturation, toolBrightness)
        updateColor(Color.hsv(hsv[0], hsv[1], hsv[2]))
    }

    fun setBrightness(b: Float) {
        toolBrightness = b.coerceIn(0f, 1f)
        val hsv = floatArrayOf(toolHue, toolSaturation, toolBrightness)
        updateColor(Color.hsv(hsv[0], hsv[1], hsv[2]))
    }

    fun updateStrokeWidth(width: Float) {
        strokeWidth = width.coerceIn(1f, 500f)
    }

    fun updateStrokeHardness(hardness: Float) {
        strokeHardness = hardness.coerceIn(0f, 1f)
    }

    fun updateTransform(newScale: Float, newOffsetX: Float, newOffsetY: Float, newRotation: Float) {
        scale = newScale.coerceIn(0.1f, 10f)
        offsetX = newOffsetX
        offsetY = newOffsetY
        rotation = newRotation % 360f
    }

    fun resetTransform() {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
        rotation = 0f
        isCanvasFlippedHorizontally = false
    }

    fun updateCurrentFrame(frame: Int) {
        if (isSelectionActive && selectionBitmap != null) {
            applySelectionTransform()
        }

        val maxAllowed = (getMaxFrameWithStrokes() + 1).coerceAtLeast(1)
        val clamped = frame.coerceIn(1, maxAllowed)
        if (clamped != currentFrame) {
            currentFrame = clamped
            engine.setCurrentFrame(clamped.toUInt())
            strokesVersion++
            drawNonce++
        }
    }

    fun startAutoSaveLoop() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            while (true) {
                delay(180_000L) // 3 minutos
                if (hasUnsavedChanges && currentProject != null && !isSaving) {
                    saveProjectInternal(showIndicator = false)
                }
            }
        }
    }

    private suspend fun saveProjectInternal(showIndicator: Boolean) {
        val proj = currentProject ?: return
        if (showIndicator) isSaving = true

        try {
            val updatedProject = proj.copy(lastModified = System.currentTimeMillis())
            projectRepository.saveProject(updatedProject)
            drawingManager.saveBitmaps(getApplication(), proj.id)
            hasUnsavedChanges = false
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            if (showIndicator) isSaving = false
        }
    }

    fun saveProject(onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            saveProjectInternal(showIndicator = true)
            onComplete?.invoke()
        }
    }

    val isSelectionMode get() = selectionManager.isSelectionMode
    val selectedFrames get() = selectionManager.selectedFrames
    val hasClipboardData get() = selectionManager.hasClipboardData

    fun toggleFrameSelection(frame: Int) = selectionManager.toggleFrameSelection(frame)
    fun copySelectedFrames() = selectionManager.copySelectedFrames()
    fun pasteToSelectedFrames() = selectionManager.pasteToSelectedFrames()
    fun deleteSelectedFrames() = selectionManager.deleteSelectedFrames()
    fun clearSelection() = selectionManager.clearSelection()
    fun duplicateCurrentFrame() = selectionManager.duplicateCurrentFrame()

    val totalTimelineFrames: Int
        get() = (getMaxFrameWithStrokes() + 10).coerceAtLeast(24)

    fun loadProject(project: AnimationProject) {
        isLoading = true
        currentProject = project
        engine.clearCurrentFrame()
        drawingManager.clearAll()
        undoRedoManager.clear()

        viewModelScope.launch {
            try {
                var loadedLayers = engine.getLayers()

                if (loadedLayers.isEmpty()) {
                    engine.addLayer("Nivel 1")
                    loadedLayers = engine.getLayers()
                }

                layers = loadedLayers
                val firstId = loadedLayers.firstOrNull()?.id?.toLong() ?: 0L
                activeLayerId = firstId
                engine.setActiveLayer(firstId.toULong())

                drawingManager.loadBitmaps(getApplication(), project.id)

                currentFrame = 1
                engine.setCurrentFrame(1u)
                hasUnsavedChanges = false
                startAutoSaveLoop()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoading = false
                drawNonce++
                invalidateCellCache()
            }
        }
    }

    fun importImageToNewLayer(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch {
            isLoading = true
            try {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@launch
                val decodedBmp = android.graphics.BitmapFactory.decodeStream(inputStream) ?: return@launch
                inputStream.close()

                val proj = currentProject ?: return@launch
                val targetW = proj.canvasWidth
                val targetH = proj.canvasHeight

                val scaledBmp = android.graphics.Bitmap.createScaledBitmap(decodedBmp, targetW, targetH, true)
                decodedBmp.recycle()

                val beforeLayers = layers.toList()
                val beforeActiveId = activeLayerId

                val layerName = "Imagen ${layers.size + 1}"
                val newLayerId = engine.addLayer(layerName)

                drawingManager.setBitmap(newLayerId.toLong(), currentFrame, scaledBmp)
                scaledBmp.recycle()

                layers = engine.getLayers()
                setActiveLayer(newLayerId.toLong())

                undoRedoManager.recordAction(
                    LayerStateAction(beforeLayers, layers.toList(), beforeActiveId, newLayerId.toLong())
                )

                hasUnsavedChanges = true
                drawNonce++
                invalidateCellCache()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }
    }

    fun setActiveLayer(layerId: Long) {
        if (isSelectionActive && selectionBitmap != null) {
            applySelectionTransform()
        }
        activeLayerId = layerId
        engine.setActiveLayer(layerId.toULong())
        drawNonce++
        invalidateCellCache()
    }

    fun addLayer() {
        val beforeLayers = layers.toList()
        val beforeActiveId = activeLayerId

        val newName = "Nivel ${layers.size + 1}"
        val newId = engine.addLayer(newName)
        layers = engine.getLayers()
        setActiveLayer(newId.toLong())

        undoRedoManager.recordAction(
            LayerStateAction(beforeLayers, layers.toList(), beforeActiveId, newId.toLong())
        )

        hasUnsavedChanges = true
        invalidateCellCache()
    }

    private val layerVisibilityMap = mutableMapOf<Long, Boolean>()

    fun isLayerVisible(layerId: Long): Boolean {
        return layerVisibilityMap[layerId] ?: true
    }

    fun toggleLayerVisibility(layerId: Long) {
        val current = isLayerVisible(layerId)
        layerVisibilityMap[layerId] = !current
        strokesVersion++
        drawNonce++
    }

    fun moveLayerToIndex(layerId: Long, newIndex: Int) {
        val beforeLayers = layers.toList()
        val beforeActiveId = activeLayerId

        val mutableLayers = layers.toMutableList()
        val currentIndex = mutableLayers.indexOfFirst { it.id.toLong() == layerId }
        if (currentIndex < 0) return
        val item = mutableLayers.removeAt(currentIndex)
        val clampedIndex = newIndex.coerceIn(0, mutableLayers.size)
        mutableLayers.add(clampedIndex, item)
        layers = mutableLayers

        for (l in engine.getLayers()) {
            engine.deleteLayer(l.id)
        }
        for (l in mutableLayers) {
            engine.addLayer(l.name)
        }
        engine.setActiveLayer(activeLayerId.toULong())

        undoRedoManager.recordAction(
            LayerStateAction(beforeLayers, layers.toList(), beforeActiveId, activeLayerId)
        )

        hasUnsavedChanges = true
        strokesVersion++
        drawNonce++
        invalidateCellCache()
    }

    fun renameLayer(layerId: Long, newName: String) {
        val beforeLayers = layers.toList()
        val beforeActiveId = activeLayerId

        val cleanName = if (newName.isBlank()) "Nivel Sin Nombre" else newName
        layers = layers.map {
            if (it.id.toLong() == layerId) Layer(it.id, cleanName) else it
        }

        undoRedoManager.recordAction(
            LayerStateAction(beforeLayers, layers.toList(), beforeActiveId, activeLayerId)
        )

        hasUnsavedChanges = true
    }

    fun deleteLayer(layerId: Long) {
        val beforeLayers = layers.toList()
        val beforeActiveId = activeLayerId

        engine.deleteLayer(layerId.toULong())
        layers = engine.getLayers()
        activeLayerId = layers.firstOrNull()?.id?.toLong() ?: 0L
        engine.setActiveLayer(activeLayerId.toULong())

        undoRedoManager.recordAction(
            LayerStateAction(beforeLayers, layers.toList(), beforeActiveId, activeLayerId)
        )

        hasUnsavedChanges = true
        invalidateCellCache()
    }

    fun adjustExposure(delta: Int) {
        if (activeLayerId == 0L || delta == 0) return

        val summary = getCellSummary(activeLayerId.toULong(), currentFrame.toUInt())
        if (!summary.hasStrokes) {
            if (delta > 0) {
                createNewDrawingAtCurrentFrame()
            } else {
                return
            }
        }

        val startFrame = getDrawingStartFrame(activeLayerId, currentFrame)
        val currentExp = summary.exposure
        val newExp = (currentExp + delta).coerceAtLeast(1)
        if (newExp == currentExp) return

        drawingManager.shiftExposureBitmaps(activeLayerId, startFrame, delta, currentExp)
        engine.shiftExposure(activeLayerId.toULong(), startFrame.toUInt(), newExp)

        hasUnsavedChanges = true
        strokesVersion++
        drawNonce++
        invalidateCellCache()
    }

    fun getDrawingStartFrame(layerId: Long, frame: Int): Int {
        var start = frame
        while (start > 1) {
            val prevSummary = getCellSummary(layerId.toULong(), (start - 1).toUInt())
            if (!prevSummary.hasStrokes) break
            val prevStart = start - 1
            if (prevStart + prevSummary.exposure - 1 >= frame) {
                start = prevStart
            } else {
                break
            }
        }
        return start
    }

    fun getCellSummary(layerId: ULong, frameIndex: UInt): FrameCellSummary {
        val key = Pair(layerId, frameIndex)
        return frameCellCache.getOrPut(key) {
            val hasBmp = drawingManager.hasBitmap(layerId.toLong(), frameIndex.toInt())
            val strokes = engine.getStrokesForFrame(frameIndex)
            val hasStrokes = hasBmp || strokes.isNotEmpty()
            FrameCellSummary(hasStrokes, 1)
        }
    }

    fun getPastDrawingFrames(layerId: ULong, currentFrame: Int, pastCount: Int): List<Int> {
        val result = mutableListOf<Int>()
        var searchFrame = currentFrame - 1
        while (searchFrame >= 1 && result.size < pastCount) {
            val summary = getCellSummary(layerId, searchFrame.toUInt())
            if (summary.hasStrokes) {
                val startF = getDrawingStartFrame(layerId.toLong(), searchFrame)
                if (!result.contains(startF)) {
                    result.add(startF)
                }
                searchFrame = startF - 1
            } else {
                searchFrame--
            }
        }
        return result
    }

    fun getFutureDrawingFrames(layerId: ULong, currentFrame: Int, futureCount: Int): List<Int> {
        val result = mutableListOf<Int>()
        val maxF = getMaxFrameWithStrokes() + 10
        var searchFrame = currentFrame + 1
        while (searchFrame <= maxF && result.size < futureCount) {
            val summary = getCellSummary(layerId, searchFrame.toUInt())
            if (summary.hasStrokes) {
                val startF = getDrawingStartFrame(layerId.toLong(), searchFrame)
                if (!result.contains(startF)) {
                    result.add(startF)
                }
                val exp = summary.exposure
                searchFrame = startF + exp
            } else {
                searchFrame++
            }
        }
        return result
    }

    fun getMaxFrameWithStrokes(): Int {
        var maxF = 1
        for (layer in layers) {
            val layerMax = drawingManager.getMaxFrame(layer.id.toLong())
            if (layerMax > maxF) maxF = layerMax
        }
        return maxF
    }

    fun createNewDrawingAtCurrentFrame() {
        if (activeLayerId == 0L) return
        val summary = getCellSummary(activeLayerId.toULong(), currentFrame.toUInt())
        val actualStartFrame = getDrawingStartFrame(activeLayerId, currentFrame)

        if (summary.hasStrokes && actualStartFrame != currentFrame) {
            val exp = summary.exposure
            val remainingStart = currentFrame
            val remainingExp = (actualStartFrame + exp) - currentFrame

            val sourceBmp = drawingManager.findBitmap(activeLayerId, actualStartFrame)
            val copyOld = sourceBmp?.copy(Bitmap.Config.ARGB_8888, true)

            drawingManager.shiftExposureBitmaps(activeLayerId, actualStartFrame + exp, 0, 0)
            drawingManager.setBitmap(activeLayerId, remainingStart, copyOld)

            engine.shiftExposure(activeLayerId.toULong(), actualStartFrame.toUInt(), currentFrame - actualStartFrame)
            engine.shiftExposure(activeLayerId.toULong(), remainingStart.toUInt(), remainingExp)
        }

        drawingManager.getBitmap(activeLayerId, currentFrame)
        hasUnsavedChanges = true
        drawNonce++
        invalidateCellCache()
    }

    fun deleteDrawingAtFrame(layerId: Long, frameIndex: Int) {
        val summary = getCellSummary(layerId.toULong(), frameIndex.toUInt())
        val actualStartFrame = getDrawingStartFrame(layerId, frameIndex)
        val exp = summary.exposure

        if (actualStartFrame < frameIndex) {
            val newExp = frameIndex - actualStartFrame
            engine.shiftExposure(layerId.toULong(), actualStartFrame.toUInt(), newExp)
            val deltaShift = -(exp - newExp)
            drawingManager.shiftExposureBitmaps(layerId, actualStartFrame + exp, deltaShift, 0)
        } else {
            drawingManager.clear(layerId, actualStartFrame)
            drawingManager.shiftExposureBitmaps(layerId, actualStartFrame + exp, -exp, 0)
        }

        hasUnsavedChanges = true
        drawNonce++
        invalidateCellCache()
    }

    fun updateOnionSkinPast(count: Int) {
        onionSkinPast = count.coerceIn(0, 3)
        strokesVersion++
    }

    fun updateOnionSkinFuture(count: Int) {
        onionSkinFuture = count.coerceIn(0, 3)
        strokesVersion++
    }

    fun togglePlayback() {
        playbackManager.togglePlayback()
    }

    fun startPlayback() {
        playbackManager.startPlayback()
    }

    fun stopPlayback() {
        playbackManager.stopPlayback()
    }

    fun startStroke(worldX: Float, worldY: Float, pressure: Float) {
        if (isPlaying || activeLayerId == 0L) return
        undoRedoManager.recordStrokeStart()
        val strategy = drawingToolContext.getStrategy(selectedTool)
        strategy.startStroke(engine, drawingManager, activeLayerId, currentFrame, worldX, worldY, pressure, currentColorArgb, strokeWidth, strokeHardness, activeBrush)
        hasUnsavedChanges = true
        drawNonce++
    }

    fun addPoint(worldX: Float, worldY: Float, pressure: Float) {
        if (isPlaying || activeLayerId == 0L) return
        val strategy = drawingToolContext.getStrategy(selectedTool)
        strategy.addPoint(engine, drawingManager, activeLayerId, currentFrame, worldX, worldY, pressure, currentColorArgb, strokeWidth, strokeHardness, activeBrush)
        hasUnsavedChanges = true
        drawNonce++
    }

    fun endStroke() {
        if (isPlaying || activeLayerId == 0L) return
        val strategy = drawingToolContext.getStrategy(selectedTool)
        strategy.endStroke(engine, drawingManager, activeLayerId, currentFrame)
        undoRedoManager.recordStrokeEnd()
        hasUnsavedChanges = true
        drawNonce++
        invalidateCellCache()
    }

    fun undo() {
        if (!canUndo) return
        undoRedoManager.undo(this)
        hasUnsavedChanges = true
        drawNonce++
        invalidateCellCache()
    }

    fun redo() {
        if (!canRedo) return
        undoRedoManager.redo(this)
        hasUnsavedChanges = true
        drawNonce++
        invalidateCellCache()
    }

    fun clearCurrentFrame() {
        if (activeLayerId == 0L) return

        undoRedoManager.recordClearFrame(activeLayerId, currentFrame)
        engine.clearCurrentFrame()
        drawingManager.clear(activeLayerId, currentFrame)
        hasUnsavedChanges = true
        drawNonce++
        invalidateCellCache()
    }

    fun getStrokes(): List<Stroke> {
        if (activeLayerId == 0L && layers.isEmpty()) return emptyList()
        return engine.getStrokesForFrame(currentFrame.toUInt())
    }

    fun getOnionStrokes(frameIndex: Int): List<OnionStroke> {
        if (activeLayerId == 0L) return emptyList()
        return engine.getOnionStrokes(onionSkinPast.toUInt(), onionSkinFuture.toUInt())
    }
}
