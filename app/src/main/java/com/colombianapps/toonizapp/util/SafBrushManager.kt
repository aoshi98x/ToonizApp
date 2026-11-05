package com.colombianapps.toonizapp.util

import android.content.Context
import android.net.Uri
import com.colombianapps.toonizapp.data.model.CustomBrush
import com.colombianapps.toonizapp.data.repository.BrushRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SafBrushManager {

    suspend fun exportBrushToUri(
        context: Context,
        uri: Uri,
        brush: CustomBrush,
        repository: BrushRepository
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val jsonStr = repository.toJson(brush)
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(Exception("No se pudo abrir la ruta de destino para guardar el pincel"))

            outputStream.use { out ->
                out.write(jsonStr.toByteArray(Charsets.UTF_8))
            }

            Result.success(Unit)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun importBrushFromUri(
        context: Context,
        uri: Uri,
        repository: BrushRepository
    ): Result<CustomBrush> = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(Exception("No se pudo abrir el archivo de pincel seleccionado"))

            val jsonStr = inputStream.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            }

            val brush = repository.fromJson(jsonStr)
            if (brush != null) {
                repository.saveBrush(brush)
                Result.success(brush)
            } else {
                Result.failure(Exception("El archivo seleccionado no es un pincel .toonizbrush válido"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
}
