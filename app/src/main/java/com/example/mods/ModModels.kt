package com.example.mods

import kotlinx.serialization.json.JsonObject

enum class ModSource {
    BUILTIN,
    EXTERNAL
}

enum class ModUiControlType(val wireName: String) {
    SECTION("section"),
    BUTTON("button"),
    SLIDER("slider"),
    TOGGLE("toggle"),
    COLOR("color"),
    DROPDOWN("dropdown");

    companion object {
        fun fromWire(value: String?): ModUiControlType? =
            entries.firstOrNull { it.wireName.equals(value?.trim(), ignoreCase = true) }
    }
}

data class ModUiOption(
    val value: String,
    val label: String
)

data class ModUiControl(
    val id: String,
    val type: ModUiControlType,
    val label: String,
    val action: String = id,
    val min: Float = 0f,
    val max: Float = 1f,
    val step: Float = 0.05f,
    val defaultFloat: Float = 0f,
    val defaultBool: Boolean = false,
    val defaultString: String = "",
    val options: List<ModUiOption> = emptyList(),
    val description: String = ""
)

data class ModMcpToolSchema(
    val modId: String,
    val name: String,
    val description: String,
    val inputSchema: JsonObject
)

data class ModManifest(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val entry: String,
    val permissions: List<String> = emptyList(),
    val uiPanel: List<ModUiControl> = emptyList(),
    val mcpTools: List<ModMcpToolSchema> = emptyList()
)

data class InstalledMod(
    val manifest: ModManifest,
    val source: ModSource,
    val enabled: Boolean,
    val entryUrl: String,
    val runtimeLoaded: Boolean = false,
    val lastError: String? = null
) {
    val id: String get() = manifest.id
}

data class ModLogEntry(
    val id: Long,
    val timestampMs: Long,
    val modId: String,
    val level: String, // "INFO", "WARN", "ERROR"
    val message: String
)

data class ModMaterialPreset(
    val id: String,
    val modId: String,
    val name: String,
    val category: String = "Mod",
    val previewHex: String = "#8FA3B8",
    val animated: Boolean = false
)

data class SimulationState(
    val running: Boolean = true,
    val elapsedSec: Float = 0f,
    val speed: Float = 1f,
    val activeSimulations: Int = 0
)

data class PerformanceMetrics(
    val fps: Int = 60,
    val vertices: Int = 0,
    val edges: Int = 0,
    val faces: Int = 0,
    val drawCalls: Int = 0,
    val activeMods: Int = 0,
    val geometries: Int = 0,
    val textures: Int = 0
)
