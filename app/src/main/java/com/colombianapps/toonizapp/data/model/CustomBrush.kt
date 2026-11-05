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
    
    // Configuración base de dimensiones y estampados
    val defaultWidth: Float = 12f,
    val hardness: Float = 0.8f,
    val spacingRatio: Float = 0.20f,
    
    // Dinámica de presión
    val pressureSizeInfluence: Float = 0.7f,
    val pressureOpacityInfluence: Float = 0.6f,
    
    // Dispersión y micropartículas
    val scatterJitter: Float = 0.2f,
    val particleCount: Int = 4,
    val particleRadiusRatio: Float = 0.15f,
    val opacityJitter: Float = 0.3f,
    
    // Efectos de difuminado / suave
    val blurRadius: Float = 0f
)

object BuiltInBrushes {
    val HB_PENCIL = CustomBrush(
        id = "builtin_hb_pencil",
        name = "Lápiz Grafito HB",
        author = "ToonizApp",
        category = BrushCategory.PENCIL,
        isBuiltIn = true,
        defaultWidth = 10f,
        hardness = 0.85f,
        spacingRatio = 0.25f,
        pressureSizeInfluence = 0.6f,
        pressureOpacityInfluence = 0.7f,
        scatterJitter = 0.35f,
        particleCount = 5,
        particleRadiusRatio = 0.12f,
        opacityJitter = 0.4f,
        blurRadius = 0f
    )

    val CHARCOAL = CustomBrush(
        id = "builtin_charcoal",
        name = "Carboncillo Suave",
        author = "ToonizApp",
        category = BrushCategory.CHARCOAL,
        isBuiltIn = true,
        defaultWidth = 24f,
        hardness = 0.4f,
        spacingRatio = 0.18f,
        pressureSizeInfluence = 0.8f,
        pressureOpacityInfluence = 0.8f,
        scatterJitter = 0.65f,
        particleCount = 12,
        particleRadiusRatio = 0.22f,
        opacityJitter = 0.6f,
        blurRadius = 0f
    )

    val INK_PEN = CustomBrush(
        id = "builtin_ink_pen",
        name = "Pluma de Tinta China",
        author = "ToonizApp",
        category = BrushCategory.INK,
        isBuiltIn = true,
        defaultWidth = 8f,
        hardness = 1.0f,
        spacingRatio = 0.10f,
        pressureSizeInfluence = 0.95f,
        pressureOpacityInfluence = 0.2f,
        scatterJitter = 0.0f,
        particleCount = 1,
        particleRadiusRatio = 1.0f,
        opacityJitter = 0.0f,
        blurRadius = 0f
    )

    val MARKER = CustomBrush(
        id = "builtin_marker",
        name = "Marcador Biselado",
        author = "ToonizApp",
        category = BrushCategory.MARKER,
        isBuiltIn = true,
        defaultWidth = 28f,
        hardness = 0.95f,
        spacingRatio = 0.08f,
        pressureSizeInfluence = 0.2f,
        pressureOpacityInfluence = 0.85f,
        scatterJitter = 0.0f,
        particleCount = 1,
        particleRadiusRatio = 1.0f,
        opacityJitter = 0.0f,
        blurRadius = 0f
    )

    val AIRBRUSH = CustomBrush(
        id = "builtin_airbrush",
        name = "Aerógrafo Suave",
        author = "ToonizApp",
        category = BrushCategory.AIRBRUSH,
        isBuiltIn = true,
        defaultWidth = 45f,
        hardness = 0.1f,
        spacingRatio = 0.12f,
        pressureSizeInfluence = 0.5f,
        pressureOpacityInfluence = 0.85f,
        scatterJitter = 0.4f,
        particleCount = 8,
        particleRadiusRatio = 0.3f,
        opacityJitter = 0.3f,
        blurRadius = 12f
    )

    val HARD_ERASER = CustomBrush(
        id = "builtin_hard_eraser",
        name = "Borrador Duro",
        author = "ToonizApp",
        category = BrushCategory.ERASER,
        isBuiltIn = true,
        isEraser = true,
        defaultWidth = 20f,
        hardness = 1.0f,
        spacingRatio = 0.1f,
        pressureSizeInfluence = 0.7f,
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
        defaultWidth = 35f,
        hardness = 0.2f,
        spacingRatio = 0.1f,
        pressureSizeInfluence = 0.6f,
        pressureOpacityInfluence = 0.7f,
        scatterJitter = 0.0f,
        particleCount = 1,
        blurRadius = 8f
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
