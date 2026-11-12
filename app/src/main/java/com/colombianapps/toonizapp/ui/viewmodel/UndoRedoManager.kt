package com.colombianapps.toonizapp.ui.viewmodel

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import uniffi.rust_core.Layer

sealed interface UndoAction {
    fun undo(viewModel: StudioViewModel)
    fun redo(viewModel: StudioViewModel)
    fun recycle() {}
}

class BitmapStrokeAction(
    val layerId: Long,
    val frameIndex: Int,
    val beforeBmp: Bitmap?,
    val afterBmp: Bitmap?
) : UndoAction {
    override fun undo(viewModel: StudioViewModel) {
        viewModel.drawingManager.setBitmap(layerId, frameIndex, beforeBmp)
    }

    override fun redo(viewModel: StudioViewModel) {
        viewModel.drawingManager.setBitmap(layerId, frameIndex, afterBmp)
    }

    override fun recycle() {
        beforeBmp?.recycle()
        afterBmp?.recycle()
    }
}

class ClearFrameAction(
    val layerId: Long,
    val frameIndex: Int,
    val beforeBmp: Bitmap?
) : UndoAction {
    override fun undo(viewModel: StudioViewModel) {
        viewModel.drawingManager.setBitmap(layerId, frameIndex, beforeBmp)
    }

    override fun redo(viewModel: StudioViewModel) {
        viewModel.drawingManager.clear(layerId, frameIndex)
    }

    override fun recycle() {
        beforeBmp?.recycle()
    }
}

class LayerStateAction(
    val beforeLayers: List<Layer>,
    val afterLayers: List<Layer>,
    val beforeActiveLayerId: Long,
    val afterActiveLayerId: Long
) : UndoAction {
    override fun undo(viewModel: StudioViewModel) {
        viewModel.restoreLayersState(beforeLayers, beforeActiveLayerId)
    }

    override fun redo(viewModel: StudioViewModel) {
        viewModel.restoreLayersState(afterLayers, afterActiveLayerId)
    }
}

class ExposureStateAction(
    val layerId: Long,
    val beforeBitmaps: Map<Int, Bitmap?>,
    val afterBitmaps: Map<Int, Bitmap?>
) : UndoAction {
    override fun undo(viewModel: StudioViewModel) {
        beforeBitmaps.forEach { (frame, bmp) ->
            if (bmp != null) {
                viewModel.drawingManager.setBitmap(layerId, frame, bmp)
            } else {
                viewModel.drawingManager.clear(layerId, frame)
            }
        }
    }

    override fun redo(viewModel: StudioViewModel) {
        afterBitmaps.forEach { (frame, bmp) ->
            if (bmp != null) {
                viewModel.drawingManager.setBitmap(layerId, frame, bmp)
            } else {
                viewModel.drawingManager.clear(layerId, frame)
            }
        }
    }

    override fun recycle() {
        beforeBitmaps.values.forEach { it?.recycle() }
        afterBitmaps.values.forEach { it?.recycle() }
    }
}

class UndoRedoManager(
    private val drawingManager: DrawingManager,
    private val getActiveLayerId: () -> Long,
    private val getCurrentFrame: () -> Int
) {
    private val undoStack = ArrayDeque<UndoAction>()
    private val redoStack = ArrayDeque<UndoAction>()

    var canUndo by mutableStateOf(false)
        private set

    var canRedo by mutableStateOf(false)
        private set

    private var pendingStrokeStartBmp: Bitmap? = null

    fun updateStates() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    fun recordStrokeStart() {
        val layerId = getActiveLayerId()
        val frame = getCurrentFrame()
        if (layerId == 0L) return
        pendingStrokeStartBmp?.recycle()
        pendingStrokeStartBmp = drawingManager.copyBitmap(layerId, frame)
    }

    fun recordStrokeEnd() {
        val layerId = getActiveLayerId()
        val frame = getCurrentFrame()
        if (layerId == 0L) return
        val afterBmp = drawingManager.copyBitmap(layerId, frame)
        val beforeBmp = pendingStrokeStartBmp
        pendingStrokeStartBmp = null

        pushAction(BitmapStrokeAction(layerId, frame, beforeBmp, afterBmp))
    }

    fun recordClearFrame(layerId: Long, frameIndex: Int) {
        val beforeBmp = drawingManager.copyBitmap(layerId, frameIndex)
        pushAction(ClearFrameAction(layerId, frameIndex, beforeBmp))
    }

    fun recordAction(action: UndoAction) {
        pushAction(action)
    }

    private fun pushAction(action: UndoAction) {
        if (undoStack.size >= 50) {
            undoStack.removeFirst().recycle()
        }
        undoStack.addLast(action)

        redoStack.forEach { it.recycle() }
        redoStack.clear()

        updateStates()
    }

    fun undo(viewModel: StudioViewModel) {
        if (undoStack.isEmpty()) return
        val action = undoStack.removeLast()
        action.undo(viewModel)
        redoStack.addLast(action)
        updateStates()
    }

    fun redo(viewModel: StudioViewModel) {
        if (redoStack.isEmpty()) return
        val action = redoStack.removeLast()
        action.redo(viewModel)
        undoStack.addLast(action)
        updateStates()
    }

    fun clear() {
        undoStack.forEach { it.recycle() }
        undoStack.clear()
        redoStack.forEach { it.recycle() }
        redoStack.clear()
        pendingStrokeStartBmp?.recycle()
        pendingStrokeStartBmp = null
        updateStates()
    }
}
