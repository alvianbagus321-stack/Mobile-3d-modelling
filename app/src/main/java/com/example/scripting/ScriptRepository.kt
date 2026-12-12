package com.example.scripting

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

data class SavedScriptEntry(
    val id: String,
    val name: String,
    val code: String,
    val autoRunOnLoad: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Local phone storage for user & MCP-authored JavaScript scripts (`context.filesDir/scripts/<id>.js`).
 * Uses strict filename sanitization and canonical path boundary enforcement.
 */
class ScriptRepository {
    private val _savedScripts = MutableStateFlow<List<SavedScriptEntry>>(emptyList())
    val savedScripts: StateFlow<List<SavedScriptEntry>> = _savedScripts.asStateFlow()

    @Volatile
    private var scriptsDirOverride: File? = null

    fun setDirectoryForTesting(dir: File) {
        scriptsDirOverride = dir
        if (!dir.exists()) dir.mkdirs()
        refreshFromDir(dir)
    }

    private fun resolveScriptsDir(context: Context?): File {
        val dir = scriptsDirOverride
            ?: File(requireNotNull(context) { "Context required for ScriptRepository" }.filesDir, "scripts")
        if (!dir.exists()) dir.mkdirs()
        return dir.canonicalFile
    }

    fun refresh(context: Context?): List<SavedScriptEntry> {
        val dir = resolveScriptsDir(context)
        return refreshFromDir(dir)
    }

    private fun refreshFromDir(dir: File): List<SavedScriptEntry> {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".js") }?.sortedByDescending { it.lastModified() }
            .orEmpty()
        val loaded = files.mapNotNull { jsFile ->
            runCatching {
                val id = jsFile.name.removeSuffix(".js")
                val code = jsFile.readText(StandardCharsets.UTF_8)
                val metaFile = File(dir, "$id.meta.json")
                var displayName = id
                var autoRun = false
                var updatedAt = jsFile.lastModified()
                if (metaFile.isFile) {
                    val meta = JSONObject(metaFile.readText(StandardCharsets.UTF_8))
                    displayName = meta.optString("name", id).ifBlank { id }
                    autoRun = meta.optBoolean("autoRunOnLoad", false)
                    updatedAt = meta.optLong("updatedAtMs", updatedAt)
                }
                SavedScriptEntry(
                    id = id,
                    name = displayName,
                    code = code,
                    autoRunOnLoad = autoRun,
                    updatedAtMs = updatedAt
                )
            }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }
        _savedScripts.value = loaded
        return loaded
    }

    fun listScripts(context: Context?): List<SavedScriptEntry> = refresh(context)

    fun getScript(context: Context?, rawId: String): SavedScriptEntry? {
        val safeId = sanitizeScriptId(rawId) ?: return null
        val dir = resolveScriptsDir(context)
        val jsFile = safeChildFile(dir, "$safeId.js") ?: return null
        if (!jsFile.isFile) return null
        val code = jsFile.readText(StandardCharsets.UTF_8)
        val metaFile = safeChildFile(dir, "$safeId.meta.json")
        var displayName = safeId
        var autoRun = false
        var updatedAt = jsFile.lastModified()
        if (metaFile != null && metaFile.isFile) {
            runCatching {
                val meta = JSONObject(metaFile.readText(StandardCharsets.UTF_8))
                displayName = meta.optString("name", safeId).ifBlank { safeId }
                autoRun = meta.optBoolean("autoRunOnLoad", false)
                updatedAt = meta.optLong("updatedAtMs", updatedAt)
            }
        }
        return SavedScriptEntry(
            id = safeId,
            name = displayName,
            code = code,
            autoRunOnLoad = autoRun,
            updatedAtMs = updatedAt
        )
    }

    fun saveScript(
        context: Context?,
        rawId: String?,
        name: String,
        code: String,
        autoRunOnLoad: Boolean = false
    ): SavedScriptEntry {
        val trimmedName = name.trim().ifBlank { "Untitled Script" }
        val baseId = rawId?.trim()?.takeIf { it.isNotBlank() } ?: trimmedName
        val safeId = sanitizeScriptId(baseId)
            ?: throw IllegalArgumentException("Invalid script ID '$baseId'")
        val dir = resolveScriptsDir(context)
        val jsFile = safeChildFile(dir, "$safeId.js")
            ?: throw SecurityException("Refusing to write script outside scripts directory")
        val metaFile = safeChildFile(dir, "$safeId.meta.json")
            ?: throw SecurityException("Refusing to write script metadata outside scripts directory")

        val now = System.currentTimeMillis()
        jsFile.writeText(code, StandardCharsets.UTF_8)
        val metaJson = JSONObject()
            .put("id", safeId)
            .put("name", trimmedName)
            .put("autoRunOnLoad", autoRunOnLoad)
            .put("updatedAtMs", now)
        metaFile.writeText(metaJson.toString(2), StandardCharsets.UTF_8)

        refreshFromDir(dir)
        return SavedScriptEntry(
            id = safeId,
            name = trimmedName,
            code = code,
            autoRunOnLoad = autoRunOnLoad,
            updatedAtMs = now
        )
    }

    fun deleteScript(context: Context?, rawId: String): Boolean {
        val safeId = sanitizeScriptId(rawId) ?: return false
        val dir = resolveScriptsDir(context)
        val jsFile = safeChildFile(dir, "$safeId.js") ?: return false
        val metaFile = safeChildFile(dir, "$safeId.meta.json")
        val deleted = if (jsFile.isFile) jsFile.delete() else false
        if (metaFile != null && metaFile.isFile) {
            metaFile.delete()
        }
        refreshFromDir(dir)
        return deleted
    }

    private fun safeChildFile(canonicalDir: File, fileName: String): File? {
        if (fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) return null
        val candidate = File(canonicalDir, fileName).canonicalFile
        return if (candidate.path.startsWith(canonicalDir.path + File.separator)) candidate else null
    }

    companion object {
        fun sanitizeScriptId(raw: String): String? {
            val cleaned = raw.trim()
                .lowercase()
                .removeSuffix(".js")
                .replace(Regex("[^a-z0-9_-]+"), "_")
                .trim('_')
                .take(48)
            return cleaned.ifBlank { null }
        }
    }
}
