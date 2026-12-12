package com.example.engine

import android.content.Context
import com.example.mcp.ExportFileManager
import com.example.mods.ModRepository
import com.example.scripting.ScriptRepository
import com.example.service.ProjectFileService

/**
 * Process-wide singleton registry linking the active UI StudioViewModel and the
 * Android Foreground Service (McpServerService) to the single SceneCommandBus,
 * ProjectFileService, ExportFileManager, ModRepository, and ScriptRepository instances.
 */
object StudioRuntimeRegistry {
    val commandBus: SceneCommandBus = SceneCommandBus()
    val projectFileService: ProjectFileService = ProjectFileService(commandBus)
    val modRepository: ModRepository = ModRepository()
    val scriptRepository: ScriptRepository = ScriptRepository()

    @Volatile
    private var exportFileManagerInstance: ExportFileManager? = null

    fun getExportFileManager(context: Context): ExportFileManager {
        return exportFileManagerInstance ?: synchronized(this) {
            exportFileManagerInstance ?: ExportFileManager(
                rootDir = ExportFileManager.defaultDir(context.applicationContext)
            ).also { exportFileManagerInstance = it }
        }
    }
}

