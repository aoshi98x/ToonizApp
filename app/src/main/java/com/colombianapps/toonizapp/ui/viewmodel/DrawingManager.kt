package com.colombianapps.toonizapp.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import uniffi.rust_core.ToolType
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class DrawingManager {
    private val bitmaps = mutableMapOf<Long, Bitmap>()
    private var canvasWidth = 1920
    private var canvasHeight = 1080

    private var overlayBitmap: Bitmap? = null
    private var overlayCanvas: Canvas? = null

    private var lastX = 0f
    private var lastY = 0f
    private var lastMidX = 0f
    private var lastMidY = 0f
    private var lastPressure = 0.5f
    private var lastColor = 0
    private var lastBaseWidth = 10f
    private var lastToolType = ToolType.PENCIL
    private var lastHardness = 0.8f
    private var lastBrush: com.colombianapps.toonizapp.data.model.CustomBrush? = null
    private var hasMoved = false

    private data class StrokePoint(val x: Float, val y: Float, val pressure: Float)
    private val strokePoints = mutableListOf<StrokePoint>()
    private val segmentPath = Path()
    private val random = java.util.Random()

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val clearXfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private val eraserPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        xfermode = clearXfermode
    }

    private var cachedBlurRadius = -1f
    private var cachedBlurFilter: BlurMaskFilter? = null

    private fun makeKey(layerId: Long, frameIndex: Int): Long {
        return (layerId shl 32) or (frameIndex.toLong() and 0xFFFFFFFFL)
    }

    fun setSize(width: Int, height: Int) {
        if (width > 0 && height > 0 && (width != canvasWidth || height != canvasHeight)) {
            canvasWidth = width
            canvasHeight = height
            recreateOverlayBuffer(width, height)
        }
    }

    private fun recreateOverlayBuffer(w: Int, h: Int) {
        overlayBitmap?.recycle()
        val oBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        overlayBitmap = oBmp
        overlayCanvas = Canvas(oBmp)
    }

    private fun ensureOverlayCanvas(): Canvas {
        if (overlayBitmap == null || overlayBitmap?.isRecycled == true) {
            recreateOverlayBuffer(canvasWidth, canvasHeight)
        }
        return overlayCanvas!!
    }

    fun getBitmap(layerId: Long, frameIndex: Int): Bitmap {
        val key = makeKey(layerId, frameIndex)
        return bitmaps.getOrPut(key) {
            Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.TRANSPARENT)
            }
        }
    }

    fun findBitmap(layerId: Long, frameIndex: Int): Bitmap? {
        val key = makeKey(layerId, frameIndex)
        val bmp = bitmaps[key] ?: return null
        return if (!bmp.isRecycled) bmp else null
    }

    fun getOverlayBitmap(): Bitmap? {
        val bmp = overlayBitmap ?: return null
        return if (!bmp.isRecycled) bmp else null
    }

    fun getMaxFrame(layerId: Long): Int {
        var maxF = 1
        for (key in bitmaps.keys) {
            val lId = key shr 32
            if (lId == layerId) {
                val f = (key and 0xFFFFFFFFL).toInt()
                if (f > maxF) maxF = f
            }
        }
        return maxF
    }

    fun hasBitmap(layerId: Long, frameIndex: Int): Boolean {
        val key = makeKey(layerId, frameIndex)
        val bmp = bitmaps[key] ?: return false
        return !bmp.isRecycled
    }

    /**
     * Calcula únicamente el afinamiento de entrada (taperStart) en tiempo real.
     * No aplica taperEnd durante el arrastre para evitar que el trazo se estrangule al mínimo
     * cuando el recorrido supera cierto número de puntos.
     */
    private fun getLiveTaperMultiplier(pointIndex: Int, brush: com.colombianapps.toonizapp.data.model.CustomBrush?): Float {
        if (brush == null || !brush.taperStart) return 1.0f
        val fadeInSteps = 6
        return if (pointIndex < fadeInSteps) {
            val r = pointIndex.toFloat() / fadeInSteps
            0.25f + 0.75f * r
        } else {
            1.0f
        }
    }

    fun startPath(
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        color: Int = 0,
        baseWidth: Float = 10f,
        toolType: ToolType = ToolType.PENCIL,
        hardness: Float = 0.8f,
        brush: com.colombianapps.toonizapp.data.model.CustomBrush? = null
    ) {
        lastX = x
        lastY = y
        lastMidX = x
        lastMidY = y
        lastPressure = pressure
        lastColor = color
        lastBaseWidth = baseWidth
        lastToolType = toolType
        lastHardness = hardness
        lastBrush = brush
        hasMoved = false

        strokePoints.clear()
        strokePoints.add(StrokePoint(x, y, pressure))

        val oCanvas = ensureOverlayCanvas()
        oCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
    }

    fun addPathPoint(
        layerId: Long,
        frameIndex: Int,
        x: Float,
        y: Float,
        pressure: Float,
        color: Int,
        baseWidth: Float,
        toolType: ToolType,
        hardness: Float,
        brush: com.colombianapps.toonizapp.data.model.CustomBrush? = null
    ) {
        lastPressure = pressure
        lastColor = color
        lastBaseWidth = baseWidth
        lastToolType = toolType
        lastHardness = hardness
        lastBrush = brush
        hasMoved = true

        strokePoints.add(StrokePoint(x, y, pressure))

        val activeBrush = brush ?: when (toolType) {
            ToolType.HARD_ERASER -> com.colombianapps.toonizapp.data.model.BuiltInBrushes.HARD_ERASER
            ToolType.SOFT_ERASER -> com.colombianapps.toonizapp.data.model.BuiltInBrushes.SOFT_ERASER
            else -> com.colombianapps.toonizapp.data.model.BuiltInBrushes.HB_PENCIL
        }

        val midX = (lastX + x) / 2f
        val midY = (lastY + y) / 2f

        val taper = getLiveTaperMultiplier(strokePoints.size - 1, activeBrush)
        val normPressure = pressure.coerceIn(0.05f, 1.0f)
        val sizeFactor = (1f - activeBrush.pressureSizeInfluence) + (normPressure * activeBrush.pressureSizeInfluence)
        val effectiveWidth = (baseWidth * taper * sizeFactor).coerceAtLeast(0.5f)

        val alphaFactor = (1f - activeBrush.pressureOpacityInfluence) + (normPressure * activeBrush.pressureOpacityInfluence)
        val baseAlpha = (255f * hardness.coerceIn(0.05f, 1f) * alphaFactor).toInt().coerceIn(10, 255)

        // 1. BORRADORES
        if (activeBrush.isEraser) {
            val targetBmp = getBitmap(layerId, frameIndex)
            val layerCanvas = Canvas(targetBmp)

            eraserPaint.strokeWidth = effectiveWidth
            if (activeBrush.blurRadius > 0f || hardness < 0.95f) {
                val blurR = (effectiveWidth * (1.0f - hardness) * 1.5f + activeBrush.blurRadius).coerceAtLeast(2f)
                if (blurR != cachedBlurRadius) {
                    cachedBlurRadius = blurR
                    cachedBlurFilter = BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL)
                }
                eraserPaint.maskFilter = cachedBlurFilter
            } else {
                eraserPaint.maskFilter = null
            }

            segmentPath.reset()
            segmentPath.moveTo(lastMidX, lastMidY)
            segmentPath.quadTo(lastX, lastY, midX, midY)
            layerCanvas.drawPath(segmentPath, eraserPaint)
        }
        // 2. PINCELES CON PARTÍCULAS / DISPERSIÓN SOBRE CURVA DE BÉZIER SUAVIZADA
        else if (activeBrush.scatterJitter > 0.05f || activeBrush.particleCount > 1) {
            val oCanvas = ensureOverlayCanvas()
            val count = activeBrush.particleCount.coerceAtLeast(2)

            // Longitud aproximada de la curva cuadrática (lastMid -> last -> mid)
            val chord1 = hypot(lastX - lastMidX, lastY - lastMidY)
            val chord2 = hypot(midX - lastX, midY - lastY)
            val curveLen = (chord1 + chord2).coerceAtLeast(1f)

            val stepSize = (effectiveWidth * activeBrush.spacingRatio.coerceIn(0.05f, 0.5f)).coerceAtLeast(0.8f)
            val steps = (curveLen / stepSize).toInt().coerceIn(2, 60)

            // Radio de dispersión con mínimo perceptible para evitar que grosores pequeños colapsen en línea recta
            val scatterRadius = if (activeBrush.scatterJitter > 0f) {
                (activeBrush.scatterJitter * effectiveWidth * 0.85f).coerceAtLeast(activeBrush.scatterJitter * 2.5f)
            } else 0f

            for (step in 0..steps) {
                val t = step.toFloat() / steps
                val invT = 1f - t

                // Evaluación cuadrática de Bézier: B(t) = (1-t)^2 * P0 + 2(1-t)t * P1 + t^2 * P2
                val bx = invT * invT * lastMidX + 2f * invT * t * lastX + t * t * midX
                val by = invT * invT * lastMidY + 2f * invT * t * lastY + t * t * midY

                for (p in 0 until count) {
                    val opacityFactor = if (activeBrush.opacityJitter > 0f) {
                        1f - (random.nextFloat() * activeBrush.opacityJitter)
                    } else 1f

                    particlePaint.color = color
                    particlePaint.alpha = (baseAlpha * 0.65f * opacityFactor).toInt().coerceIn(5, 255)

                    val angle = random.nextFloat() * 2f * Math.PI.toFloat()
                    val offsetDist = random.nextFloat() * scatterRadius
                    val px = bx + cos(angle).toFloat() * offsetDist
                    val py = by + sin(angle).toFloat() * offsetDist

                    val pRadius = (effectiveWidth * activeBrush.particleRadiusRatio.coerceIn(0.08f, 0.5f) * (0.6f + random.nextFloat() * 0.8f)).coerceAtLeast(0.55f)
                    oCanvas.drawCircle(px, py, pRadius, particlePaint)
                }
            }
        }
        // 3. LÁPIZ, TINTA Y MARCADOR CONTINUO
        else {
            val oCanvas = ensureOverlayCanvas()

            strokePaint.color = color
            strokePaint.alpha = baseAlpha
            strokePaint.strokeWidth = effectiveWidth

            if (activeBrush.blurRadius > 0f) {
                if (activeBrush.blurRadius != cachedBlurRadius) {
                    cachedBlurRadius = activeBrush.blurRadius
                    cachedBlurFilter = BlurMaskFilter(activeBrush.blurRadius, BlurMaskFilter.Blur.NORMAL)
                }
                strokePaint.maskFilter = cachedBlurFilter
            } else {
                strokePaint.maskFilter = null
            }

            segmentPath.reset()
            segmentPath.moveTo(lastMidX, lastMidY)
            segmentPath.quadTo(lastX, lastY, midX, midY)
            oCanvas.drawPath(segmentPath, strokePaint)
        }

        lastMidX = midX
        lastMidY = midY
        lastX = x
        lastY = y
    }

    fun endPath(layerId: Long, frameIndex: Int) {
        val activeBrush = lastBrush ?: when (lastToolType) {
            ToolType.HARD_ERASER -> com.colombianapps.toonizapp.data.model.BuiltInBrushes.HARD_ERASER
            ToolType.SOFT_ERASER -> com.colombianapps.toonizapp.data.model.BuiltInBrushes.SOFT_ERASER
            else -> com.colombianapps.toonizapp.data.model.BuiltInBrushes.HB_PENCIL
        }

        val targetBmp = getBitmap(layerId, frameIndex)
        val layerCanvas = Canvas(targetBmp)

        if (!activeBrush.isEraser) {
            if (!hasMoved) {
                val normPressure = lastPressure.coerceIn(0.05f, 1.0f)
                val sizeFactor = (1f - activeBrush.pressureSizeInfluence) + (normPressure * activeBrush.pressureSizeInfluence)
                val effectiveWidth = (lastBaseWidth * sizeFactor).coerceAtLeast(0.5f)
                val alphaFactor = (1f - activeBrush.pressureOpacityInfluence) + (normPressure * activeBrush.pressureOpacityInfluence)
                val baseAlpha = (255f * lastHardness.coerceIn(0.05f, 1f) * alphaFactor).toInt().coerceIn(10, 255)

                strokePaint.color = lastColor
                strokePaint.alpha = baseAlpha
                strokePaint.strokeWidth = effectiveWidth
                strokePaint.style = Paint.Style.FILL
                layerCanvas.drawCircle(lastX, lastY, (effectiveWidth / 2f).coerceAtLeast(1f), strokePaint)
                strokePaint.style = Paint.Style.STROKE
            } else {
                // Conectar el último segmento hasta la coordenada exacta donde se levantó el lápiz
                if (activeBrush.scatterJitter <= 0.05f && activeBrush.particleCount <= 1) {
                    val oCanvas = ensureOverlayCanvas()
                    segmentPath.reset()
                    segmentPath.moveTo(lastMidX, lastMidY)
                    segmentPath.lineTo(lastX, lastY)
                    oCanvas.drawPath(segmentPath, strokePaint)
                }

                val oBmp = overlayBitmap
                if (oBmp != null && !oBmp.isRecycled) {
                    val commitPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    layerCanvas.drawBitmap(oBmp, 0f, 0f, commitPaint)
                }
            }
        }

        overlayCanvas?.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
    }

    fun clear(layerId: Long, frameIndex: Int) {
        val key = makeKey(layerId, frameIndex)
        val bmp = bitmaps.remove(key)
        bmp?.recycle()
    }

    fun setBitmap(layerId: Long, frameIndex: Int, sourceBmp: Bitmap?) {
        val targetBmp = getBitmap(layerId, frameIndex)
        val canvas = Canvas(targetBmp)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (sourceBmp != null) {
            canvas.drawBitmap(sourceBmp, 0f, 0f, null)
        }
    }

    fun copyBitmap(layerId: Long, frameIndex: Int): Bitmap? {
        val key = makeKey(layerId, frameIndex)
        val bmp = bitmaps[key] ?: return null
        return bmp.copy(Bitmap.Config.ARGB_8888, true)
    }

    fun shiftExposureBitmaps(layerId: Long, startFrame: Int, delta: Int, currentExposure: Int) {
        if (delta == 0) return

        if (delta > 0) {
            val boundary = startFrame + currentExposure
            val targetKeys = bitmaps.keys.filter { key ->
                val lId = key shr 32
                val fIndex = (key and 0xFFFFFFFFL).toInt()
                lId == layerId && fIndex >= boundary
            }.sortedByDescending { (it and 0xFFFFFFFFL).toInt() }

            for (oldKey in targetKeys) {
                val fIndex = (oldKey and 0xFFFFFFFFL).toInt()
                val newFIndex = fIndex + delta
                val newKey = makeKey(layerId, newFIndex)

                val bmp = bitmaps.remove(oldKey)
                if (bmp != null) bitmaps[newKey] = bmp
            }
        } else {
            val shrinkAmount = -delta
            val startBoundary = startFrame
            val targetKeys = bitmaps.keys.filter { key ->
                val lId = key shr 32
                val fIndex = (key and 0xFFFFFFFFL).toInt()
                lId == layerId && fIndex >= startBoundary
            }.sortedBy { (it and 0xFFFFFFFFL).toInt() }

            for (oldKey in targetKeys) {
                val fIndex = (oldKey and 0xFFFFFFFFL).toInt()
                val newFIndex = (fIndex - shrinkAmount).coerceAtLeast(1)
                val newKey = makeKey(layerId, newFIndex)

                val bmp = bitmaps.remove(oldKey)
                if (bmp != null) bitmaps[newKey] = bmp
            }
        }
    }

    fun clearAll() {
        bitmaps.values.forEach { it.recycle() }
        bitmaps.clear()
        overlayBitmap?.recycle()
        overlayBitmap = null
    }

    fun saveBitmaps(context: Context, projectId: String) {
        val projectDir = File(context.filesDir, "project_drawings_$projectId")
        if (!projectDir.exists()) projectDir.mkdirs()

        val snapshotList = synchronized(bitmaps) {
            bitmaps.entries.mapNotNull { (key, bmp) ->
                if (!bmp.isRecycled) {
                    try {
                        Pair(key, bmp.copy(Bitmap.Config.ARGB_8888, false))
                    } catch (_: Exception) {
                        null
                    }
                } else null
            }
        }

        for ((key, copyBmp) in snapshotList) {
            val layerId = key shr 32
            val frameIndex = (key and 0xFFFFFFFFL).toInt()
            val file = File(projectDir, "${layerId}_$frameIndex.png")

            try {
                FileOutputStream(file).use { out ->
                    copyBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                copyBmp.recycle()
            }
        }
    }

    fun loadBitmapsWithLayerMapping(context: Context, projectId: String, layerIdMap: Map<Long, Long>): Set<Pair<Long, Int>> {
        clearAll()
        val loadedCells = mutableSetOf<Pair<Long, Int>>()
        val projectDir = File(context.filesDir, "project_drawings_$projectId")
        if (!projectDir.exists()) return loadedCells

        val files = projectDir.listFiles() ?: return loadedCells
        for (file in files) {
            if (file.name.endsWith(".png")) {
                val parts = file.name.removeSuffix(".png").split("_")
                if (parts.size == 2) {
                    val savedLayerId = parts[0].toLongOrNull() ?: continue
                    val frameIndex = parts[1].toIntOrNull() ?: continue
                    val remappedLayerId = layerIdMap[savedLayerId] ?: savedLayerId
                    try {
                        val bmp = BitmapFactory.decodeFile(file.absolutePath)
                        if (bmp != null) {
                            val mutableBmp = bmp.copy(Bitmap.Config.ARGB_8888, true)
                            bmp.recycle()
                            val key = makeKey(remappedLayerId, frameIndex)
                            bitmaps[key] = mutableBmp
                            loadedCells.add(Pair(remappedLayerId, frameIndex))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
        return loadedCells
    }

    fun loadBitmaps(context: Context, projectId: String): Set<Pair<Long, Int>> {
        return loadBitmapsWithLayerMapping(context, projectId, emptyMap())
    }

    fun deleteProjectDrawings(context: Context, projectId: String) {
        val projectDir = File(context.filesDir, "project_drawings_$projectId")
        if (projectDir.exists()) {
            projectDir.deleteRecursively()
        }
    }
}