package com.colombianapps.toonizapp.ui.viewmodel

import com.colombianapps.toonizapp.data.model.CustomBrush
import uniffi.rust_core.AnimationEngine
import uniffi.rust_core.ToolType

interface DrawingToolStrategy {
    val toolType: ToolType
    fun startStroke(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        colorArgb: Int,
        strokeWidth: Float,
        hardness: Float,
        brush: CustomBrush? = null
    )
    fun addPoint(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        colorArgb: Int,
        strokeWidth: Float,
        hardness: Float,
        brush: CustomBrush? = null
    )
    fun endStroke(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int
    )
}

class PencilToolStrategy : DrawingToolStrategy {
    override val toolType: ToolType = ToolType.PENCIL

    override fun startStroke(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        colorArgb: Int,
        strokeWidth: Float,
        hardness: Float,
        brush: CustomBrush?
    ) {
        engine.startStroke(x, y, pressure, toolType, colorArgb.toUInt(), strokeWidth)
        drawingManager.startPath(layerId, frameIndex, x, y, pressure, colorArgb, strokeWidth, toolType, hardness, brush)
    }

    override fun addPoint(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        colorArgb: Int,
        strokeWidth: Float,
        hardness: Float,
        brush: CustomBrush?
    ) {
        engine.addPoint(x, y, pressure)
        drawingManager.addPathPoint(layerId, frameIndex, x, y, pressure, colorArgb, strokeWidth, toolType, hardness, brush)
    }

    override fun endStroke(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int
    ) {
        engine.endStroke()
        drawingManager.endPath(layerId, frameIndex)
    }
}

class EraserToolStrategy(override val toolType: ToolType) : DrawingToolStrategy {
    override fun startStroke(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        colorArgb: Int,
        strokeWidth: Float,
        hardness: Float,
        brush: CustomBrush?
    ) {
        val isSoft = (toolType == ToolType.SOFT_ERASER || (brush != null && brush.blurRadius > 0f))
        engine.eraseAt(x, y, strokeWidth * 2.5f, hardness, isSoft)
        drawingManager.startPath(layerId, frameIndex, x, y, pressure, 0, strokeWidth * 2.5f, toolType, hardness, brush)
    }

    override fun addPoint(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        colorArgb: Int,
        strokeWidth: Float,
        hardness: Float,
        brush: CustomBrush?
    ) {
        val isSoft = (toolType == ToolType.SOFT_ERASER || (brush != null && brush.blurRadius > 0f))
        engine.eraseAt(x, y, strokeWidth * 2.5f, hardness, isSoft)
        drawingManager.addPathPoint(layerId, frameIndex, x, y, pressure, 0, strokeWidth * 2.5f, toolType, hardness, brush)
    }

    override fun endStroke(
        engine: AnimationEngine,
        drawingManager: DrawingManager,
        layerId: Long,
        frameIndex: Int
    ) {
        drawingManager.endPath(layerId, frameIndex)
    }
}

class DrawingToolContext {
    private val strategies = mapOf<ToolType, DrawingToolStrategy>(
        ToolType.PENCIL to PencilToolStrategy(),
        ToolType.HARD_ERASER to EraserToolStrategy(ToolType.HARD_ERASER),
        ToolType.SOFT_ERASER to EraserToolStrategy(ToolType.SOFT_ERASER)
    )

    fun getStrategy(toolType: ToolType): DrawingToolStrategy {
        return strategies[toolType] ?: strategies[ToolType.PENCIL]!!
    }
}