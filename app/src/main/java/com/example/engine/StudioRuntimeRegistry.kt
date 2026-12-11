package com.example.engine

import com.example.mods.ModRepository
import com.example.service.ProjectFileService

/**
 * Process-wide singleton registry linking the active UI StudioViewModel and the
 * Android Foreground Service (McpServerService) to the single SceneCommandBus,
 * ProjectFileService, and ModRepository instances.
 */
object StudioRuntimeRegistry {
    val commandBus: SceneCommandBus = SceneCommandBus()
    val projectFileService: ProjectFileService = ProjectFileService(commandBus)
    val modRepository: ModRepository = ModRepository()
}
