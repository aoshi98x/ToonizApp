package com.colombianapps.toonizapp.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.colombianapps.toonizapp.data.model.CustomBrush
import com.colombianapps.toonizapp.ui.viewmodel.DrawingManager
import uniffi.rust_core.ToolType

object BrushPreviewGenerator {

    fun generateSStrokePreview(brush: CustomBrush, width: Int = 200, height: Int = 70): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val drawingManager = DrawingManager().apply {
            setSize(width, height)
        }

        val toolType = if (brush.isEraser) {
            if (brush.blurRadius > 0f) ToolType.SOFT_ERASER else ToolType.HARD_ERASER
        } else ToolType.PENCIL

        val strokeColor = if (brush.isEraser) Color.DKGRAY else Color.BLACK

        val steps = 80
        for (i in 0..steps) {
            val t = i / steps.toFloat()

            // Cubic Bezier S-curve formula
            val p0x = width * 0.12f; val p0y = height * 0.25f
            val p1x = width * 0.95f; val p1y = height * 0.10f
            val p2x = width * 0.05f; val p2y = height * 0.90f
            val p3x = width * 0.88f; val p3y = height * 0.75f

            val u = 1f - t
            val tt = t * t
            val uu = u * u
            val uuu = uu * u
            val ttt = tt * t

            val x = uuu * p0x + 3 * uu * t * p1x + 3 * u * tt * p2x + ttt * p3x
            val y = uuu * p0y + 3 * uu * t * p1y + 3 * u * tt * p2y + ttt * p3y

            val pressure = (0.35f + 0.65f * kotlin.math.sin(t * Math.PI).toFloat()).coerceIn(0.2f, 1.0f)
            val baseW = brush.defaultWidth.coerceIn(4f, 22f)

            if (i == 0) {
                drawingManager.startPath(1L, 1, x, y, pressure, strokeColor, baseW, toolType, brush.hardness, brush)
            } else {
                drawingManager.addPathPoint(
                    layerId = 1L,
                    frameIndex = 1,
                    x = x,
                    y = y,
                    pressure = pressure,
                    color = strokeColor,
                    baseWidth = baseW,
                    toolType = toolType,
                    hardness = brush.hardness,
                    brush = brush
                )
            }
        }

        drawingManager.endPath(1L, 1)

        val renderedBmp = drawingManager.findBitmap(1L, 1)
        if (renderedBmp != null && !renderedBmp.isRecycled) {
            canvas.drawBitmap(renderedBmp, 0f, 0f, null)
        }
        return bitmap
    }
}
