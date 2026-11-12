package com.colombianapps.toonizapp.data.model

import java.util.UUID

enum class BrushCategory(val displayName: String, val icon: String) {
    PENCIL("Lápices", "✏️"),
    INK("Tinta", "✒️"),
    CHARCOAL("Carboncillo", "🎨"),
    MARKER("Marcadores", "🖍️"),
    AIRBRUSH("Aerógrafos", "💨"),
    ERASER("Borradores", "🧽")
}

data class CustomBrush(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val author: String = "ToonizApp",
    val category: BrushCategory = BrushCategory.PENCIL,
    val isBuiltIn: Boolean = false,
    val isEraser: Boolean = false,

    val defaultWidth: Float = 12f,
    val hardness: Float = 0.8f,
    val spacingRatio: Float = 0.20f,

    val pressureSizeInfluence: Float = 0.7f,
    val pressureOpacityInfluence: Float = 0.6f,

    val scatterJitter: Float = 0.2f,
    val particleCount: Int = 4,
    val particleRadiusRatio: Float = 0.15f,
    val opacityJitter: Float = 0.3f,

    val blurRadius: Float = 0f,
    val taperStart: Boolean = true,
    val taperEnd: Boolean = true
)

object BuiltInBrushes {

    // IGUAL AL RECUADRO VERDE: Trazo continuo fino y limpio
    val HB_PENCIL = CustomBrush(
        id = "builtin_hb_pencil",
        name = "Lápiz Grafito HB",
        author = "ToonizApp",
        category = BrushCategory.PENCIL,
        isBuiltIn = true,
        defaultWidth = 8f,
        hardness = 0.5f,
        spacingRatio = 0.11f,
        pressureSizeInfluence = 1.0f,
        pressureOpacityInfluence = 0.80f,
        scatterJitter = 0.25f,
        particleCount = 3,
        blurRadius = 0f,
        taperStart = true,
        taperEnd = true
    )

    // IGUAL AL RECUADRO MARRÓN: Textura de micro-granos rugosa
    val CHARCOAL = CustomBrush(
        id = "builtin_charcoal",
        name = "Carboncillo Suave",
        author = "ToonizApp",
        category = BrushCategory.CHARCOAL,
        isBuiltIn = true,
        defaultWidth = 24f,
        hardness = 0.90f,
        spacingRatio = 0.10f,
        pressureSizeInfluence = 0.80f,
        pressureOpacityInfluence = 0.50f,
        scatterJitter = 0.55f, // Dispersión de partículas estilo dither
        particleCount = 6,
        particleRadiusRatio = 0.12f,
        opacityJitter = 0.40f,
        blurRadius = 0f, // CERO desenfoque borroso
        taperStart = true,
        taperEnd = true
    )

    // IGUAL AL RECUADRO MAGENTA: Tinta pura fluida con variación de grosor por presión
    val INK_PEN = CustomBrush(
        id = "builtin_ink_pen",
        name = "Pluma de Tinta China",
        author = "ToonizApp",
        category = BrushCategory.INK,
        isBuiltIn = true,
        defaultWidth = 10f,
        hardness = 1.0f,
        spacingRatio = 0.05f,
        pressureSizeInfluence = 0.95f,
        pressureOpacityInfluence = 0.0f,
        scatterJitter = 0.0f,
        particleCount = 1,
        blurRadius = 0f,
        taperStart = true,
        taperEnd = true
    )

    val MARKER = CustomBrush(
        id = "builtin_marker",
        name = "Marcador Biselado",
        author = "ToonizApp",
        category = BrushCategory.MARKER,
        isBuiltIn = true,
        defaultWidth = 28f,
        hardness = 1.0f,
        spacingRatio = 0.05f,
        pressureSizeInfluence = 0.20f,
        pressureOpacityInfluence = 0.25f,
        scatterJitter = 0.0f,
        particleCount = 1,
        blurRadius = 0f,
        taperStart = false,
        taperEnd = false
    )

    val AIRBRUSH = CustomBrush(
        id = "builtin_airbrush",
        name = "Aerógrafo Suave",
        author = "ToonizApp",
        category = BrushCategory.AIRBRUSH,
        isBuiltIn = true,
        defaultWidth = 45f,
        hardness = 0.10f,
        spacingRatio = 0.05f,
        pressureSizeInfluence = 0.40f,
        pressureOpacityInfluence = 0.85f,
        scatterJitter = 0.0f,
        particleCount = 1,
        blurRadius = 12f,
        taperStart = false,
        taperEnd = false
    )

    val HARD_ERASER = CustomBrush(
        id = "builtin_hard_eraser",
        name = "Borrador Duro",
        author = "ToonizApp",
        category = BrushCategory.ERASER,
        isBuiltIn = true,
        isEraser = true,
        defaultWidth = 24f,
        hardness = 1.0f,
        spacingRatio = 0.05f,
        pressureSizeInfluence = 0.70f,
        pressureOpacityInfluence = 0.0f,
        scatterJitter = 0.0f,
        particleCount = 1,
        blurRadius = 0f
    )

    val SOFT_ERASER = CustomBrush(
        id = "builtin_soft_eraser",
        name = "Borrador Suave",
        author = "ToonizApp",
        category = BrushCategory.ERASER,
        isBuiltIn = true,
        isEraser = true,
        defaultWidth = 40f,
        hardness = 0.20f,
        spacingRatio = 0.05f,
        pressureSizeInfluence = 0.60f,
        pressureOpacityInfluence = 0.70f,
        scatterJitter = 0.0f,
        particleCount = 1,
        blurRadius = 10f
    )

    val ALL_PRESETS = listOf(
        HB_PENCIL,
        CHARCOAL,
        INK_PEN,
        MARKER,
        AIRBRUSH,
        HARD_ERASER,
        SOFT_ERASER
    )
}