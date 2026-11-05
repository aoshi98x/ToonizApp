package com.colombianapps.toonizapp.data.repository

import android.content.Context
import com.colombianapps.toonizapp.data.model.BuiltInBrushes
import com.colombianapps.toonizapp.data.model.BrushCategory
import com.colombianapps.toonizapp.data.model.CustomBrush
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class BrushRepository(private val context: Context) {

    private val customBrushesDir: File
        get() {
            val dir = File(context.filesDir, "custom_brushes")
            if (!dir.exists()) {
                dir.mkdirs()
            }
            return dir
        }

    fun getAllBrushes(): List<CustomBrush> {
        val list = mutableListOf<CustomBrush>()
        list.addAll(BuiltInBrushes.ALL_PRESETS)
        list.addAll(loadUserBrushes())
        return list
    }

    fun loadUserBrushes(): List<CustomBrush> {
        val userBrushes = mutableListOf<CustomBrush>()
        val files = customBrushesDir.listFiles() ?: return userBrushes

        for (file in files) {
            if (file.isFile && (file.name.endsWith(".toonizbrush") || file.name.endsWith(".json"))) {
                try {
                    val jsonStr = file.readText(Charsets.UTF_8)
                    val brush = fromJson(jsonStr)
                    if (brush != null) {
                        userBrushes.add(brush)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        return userBrushes
    }

    fun saveBrush(brush: CustomBrush): Boolean {
        return try {
            val file = File(customBrushesDir, "${brush.id}.toonizbrush")
            val jsonStr = toJson(brush)
            FileOutputStream(file).use { out ->
                out.write(jsonStr.toByteArray(Charsets.UTF_8))
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun deleteBrush(brushId: String): Boolean {
        val file = File(customBrushesDir, "$brushId.toonizbrush")
        if (file.exists()) {
            return file.delete()
        }
        val altFile = File(customBrushesDir, "$brushId.json")
        if (altFile.exists()) {
            return altFile.delete()
        }
        return false
    }

    fun toJson(brush: CustomBrush): String {
        val json = JSONObject()
        json.put("id", brush.id)
        json.put("name", brush.name)
        json.put("author", brush.author)
        json.put("category", brush.category.name)
        json.put("isBuiltIn", false) // User exported/saved brushes are non-builtin
        json.put("isEraser", brush.isEraser)
        json.put("defaultWidth", brush.defaultWidth.toDouble())
        json.put("hardness", brush.hardness.toDouble())
        json.put("spacingRatio", brush.spacingRatio.toDouble())
        json.put("pressureSizeInfluence", brush.pressureSizeInfluence.toDouble())
        json.put("pressureOpacityInfluence", brush.pressureOpacityInfluence.toDouble())
        json.put("scatterJitter", brush.scatterJitter.toDouble())
        json.put("particleCount", brush.particleCount)
        json.put("particleRadiusRatio", brush.particleRadiusRatio.toDouble())
        json.put("opacityJitter", brush.opacityJitter.toDouble())
        json.put("blurRadius", brush.blurRadius.toDouble())
        return json.toString(2)
    }

    fun fromJson(jsonStr: String): CustomBrush? {
        return try {
            val json = JSONObject(jsonStr)
            val id = json.optString("id", UUID.randomUUID().toString())
            val name = json.optString("name", "Pincel Personalizado")
            val author = json.optString("author", "Usuario")
            val catStr = json.optString("category", BrushCategory.PENCIL.name)
            val category = try {
                BrushCategory.valueOf(catStr)
            } catch (_: Exception) {
                BrushCategory.PENCIL
            }
            val isEraser = json.optBoolean("isEraser", false)

            CustomBrush(
                id = id,
                name = name,
                author = author,
                category = category,
                isBuiltIn = false,
                isEraser = isEraser,
                defaultWidth = json.optDouble("defaultWidth", 12.0).toFloat(),
                hardness = json.optDouble("hardness", 0.8).toFloat(),
                spacingRatio = json.optDouble("spacingRatio", 0.2).toFloat(),
                pressureSizeInfluence = json.optDouble("pressureSizeInfluence", 0.7).toFloat(),
                pressureOpacityInfluence = json.optDouble("pressureOpacityInfluence", 0.6).toFloat(),
                scatterJitter = json.optDouble("scatterJitter", 0.2).toFloat(),
                particleCount = json.optInt("particleCount", 4),
                particleRadiusRatio = json.optDouble("particleRadiusRatio", 0.15).toFloat(),
                opacityJitter = json.optDouble("opacityJitter", 0.3).toFloat(),
                blurRadius = json.optDouble("blurRadius", 0.0).toFloat()
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
