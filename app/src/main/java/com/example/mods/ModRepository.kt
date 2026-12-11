package com.example.mods

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicLong

/**
 * Process-wide repository managing built-in mods (`assets/builtin_mods/`) and user-imported
 * external mods (`filesDir/mods/`), runtime status, error logs, and mod-provided material presets.
 */
class ModRepository {
    private val logIdGen = AtomicLong(1L)

    private val _installedMods = MutableStateFlow<List<InstalledMod>>(emptyList())
    val installedMods: StateFlow<List<InstalledMod>> = _installedMods.asStateFlow()

    private val _modLogs = MutableStateFlow<List<ModLogEntry>>(emptyList())
    val modLogs: StateFlow<List<ModLogEntry>> = _modLogs.asStateFlow()

    private val _materialPresets = MutableStateFlow<List<ModMaterialPreset>>(emptyList())
    val materialPresets: StateFlow<List<ModMaterialPreset>> = _materialPresets.asStateFlow()

    @Volatile
    private var initialized = false

    suspend fun refreshInstalledMods(context: Context): List<InstalledMod> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val prefs = ModPreferencesStore(appContext)
        val enabledMap = prefs.getEnabledMap()

        val previousById = _installedMods.value.associateBy { it.id }
        val discovered = mutableListOf<InstalledMod>()

        // 1. Built-in mods in app/src/main/assets/builtin_mods/<mod_id>/manifest.json
        val builtinDirs = runCatching {
            appContext.assets.list(BUILTIN_MODS_ASSET_DIR)?.sorted().orEmpty()
        }.getOrDefault(emptyList())

        for (dirName in builtinDirs) {
            val manifestPath = "$BUILTIN_MODS_ASSET_DIR/$dirName/manifest.json"
            val manifestText = runCatching {
                appContext.assets.open(manifestPath).use { it.readBytes().toString(StandardCharsets.UTF_8) }
            }.getOrNull() ?: continue

            val parsed = ModManifestParser.parse(manifestText)
            parsed.onSuccess { manifest ->
                val enabled = enabledMap[manifest.id] ?: true
                val prev = previousById[manifest.id]
                discovered += InstalledMod(
                    manifest = manifest,
                    source = ModSource.BUILTIN,
                    enabled = enabled,
                    entryUrl = "$BUILTIN_MOD_URL_PREFIX/$dirName/${manifest.entry}",
                    runtimeLoaded = prev?.runtimeLoaded ?: false,
                    lastError = prev?.lastError
                )
            }.onFailure { err ->
                appendLog(dirName, "ERROR", "Built-in manifest invalid: ${err.message}")
            }
        }

        // 2. External user-imported mods in context.filesDir/mods/<mod_id>/manifest.json
        val externalRoot = getExternalModsRoot(appContext)
        val externalDirs = externalRoot.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }.orEmpty()
        val builtinIds = discovered.map { it.id }.toSet()

        for (dir in externalDirs) {
            val manifestFile = File(dir, "manifest.json")
            if (!manifestFile.exists() || !manifestFile.isFile) continue
            val manifestText = runCatching { manifestFile.readText(StandardCharsets.UTF_8) }.getOrNull() ?: continue
            val parsed = ModManifestParser.parse(manifestText)
            parsed.onSuccess { manifest ->
                if (manifest.id in builtinIds) return@onSuccess
                val enabled = enabledMap[manifest.id] ?: true
                val prev = previousById[manifest.id]
                discovered += InstalledMod(
                    manifest = manifest,
                    source = ModSource.EXTERNAL,
                    enabled = enabled,
                    entryUrl = "$USER_MOD_URL_PREFIX/${dir.name}/${manifest.entry}",
                    runtimeLoaded = prev?.runtimeLoaded ?: false,
                    lastError = prev?.lastError
                )
            }.onFailure { err ->
                appendLog(dir.name, "ERROR", "External mod manifest invalid: ${err.message}")
            }
        }

        _installedMods.value = discovered
        initialized = true
        discovered
    }

    suspend fun ensureInitialized(context: Context): List<InstalledMod> {
        return if (initialized && _installedMods.value.isNotEmpty()) {
            _installedMods.value
        } else {
            refreshInstalledMods(context)
        }
    }

    suspend fun setModEnabled(context: Context, modId: String, enabled: Boolean): InstalledMod? {
        val prefs = ModPreferencesStore(context.applicationContext)
        prefs.setModEnabled(modId, enabled)
        var updatedMod: InstalledMod? = null
        _installedMods.update { list ->
            list.map { mod ->
                if (mod.id == modId) {
                    val next = mod.copy(
                        enabled = enabled,
                        runtimeLoaded = if (!enabled) false else mod.runtimeLoaded,
                        lastError = if (enabled) null else mod.lastError
                    )
                    updatedMod = next
                    next
                } else {
                    mod
                }
            }
        }
        if (!enabled) {
            _materialPresets.update { presets -> presets.filterNot { it.modId == modId } }
        }
        return updatedMod
    }

    suspend fun importModFromUri(context: Context, uri: Uri): Result<InstalledMod> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureInitialized(appContext)
        val builtinIds = _installedMods.value
            .filter { it.source == ModSource.BUILTIN }
            .map { it.id }
            .toSet()

        val stagingRoot = File(appContext.cacheDir, "mod_import_staging")
        val modsRoot = getExternalModsRoot(appContext)

        val extractResult = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                ModZipValidator.extractAndValidate(
                    zipInputStream = stream,
                    stagingParentDir = stagingRoot,
                    modsRootDir = modsRoot,
                    reservedBuiltinIds = builtinIds
                ).getOrThrow()
            } ?: error("Cannot open selected mod package")
        }

        extractResult.fold(
            onSuccess = { imported ->
                val prefs = ModPreferencesStore(appContext)
                prefs.setModEnabled(imported.manifest.id, true)
                refreshInstalledMods(appContext)
                appendLog(
                    modId = imported.manifest.id,
                    level = "INFO",
                    message = "Imported external mod '${imported.manifest.name}' v${imported.manifest.version}"
                )
                val installed = _installedMods.value.firstOrNull { it.id == imported.manifest.id }
                    ?: return@fold Result.failure(IllegalStateException("Imported mod not found after refresh"))
                Result.success(installed)
            },
            onFailure = { err ->
                val msg = err.message ?: "Failed to import mod archive"
                appendLog("importer", "ERROR", msg)
                Result.failure(err)
            }
        )
    }

    suspend fun deleteExternalMod(context: Context, modId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val target = _installedMods.value.firstOrNull { it.id == modId }
            ?: return@withContext Result.failure(IllegalArgumentException("Mod '$modId' not found"))
        if (target.source != ModSource.EXTERNAL) {
            return@withContext Result.failure(IllegalArgumentException("Built-in mods cannot be deleted; disable them instead."))
        }

        val modsRoot = getExternalModsRoot(appContext).canonicalFile
        val modDir = File(modsRoot, modId).canonicalFile
        if (!modDir.path.startsWith(modsRoot.path + File.separator)) {
            return@withContext Result.failure(SecurityException("Refusing to delete outside mods directory"))
        }

        modDir.deleteRecursively()
        ModPreferencesStore(appContext).removeModState(modId)
        _materialPresets.update { list -> list.filterNot { it.modId == modId } }
        refreshInstalledMods(appContext)
        appendLog(modId, "INFO", "Deleted external mod '$modId'")
        Result.success(Unit)
    }

    fun markRuntimeState(modId: String, loaded: Boolean, error: String? = null) {
        _installedMods.update { list ->
            list.map { mod ->
                if (mod.id == modId) {
                    mod.copy(runtimeLoaded = loaded, lastError = error)
                } else {
                    mod
                }
            }
        }
    }

    fun updateMaterialPresets(presets: List<ModMaterialPreset>) {
        _materialPresets.value = presets
    }

    fun appendLog(modId: String, level: String, message: String) {
        val entry = ModLogEntry(
            id = logIdGen.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            modId = modId,
            level = level.uppercase(),
            message = message
        )
        _modLogs.update { list ->
            val updated = list + entry
            if (updated.size > MAX_LOG_ENTRIES) updated.takeLast(MAX_LOG_ENTRIES) else updated
        }
    }

    fun clearLogs() {
        _modLogs.value = emptyList()
    }

    fun getActiveMcpTools(): List<ModMcpToolSchema> {
        return _installedMods.value
            .filter { it.enabled }
            .flatMap { it.manifest.mcpTools }
    }

    fun findToolOwnerMod(toolName: String): InstalledMod? {
        return _installedMods.value.firstOrNull { mod ->
            mod.enabled && mod.manifest.mcpTools.any { it.name == toolName }
        }
    }

    companion object {
        const val BUILTIN_MODS_ASSET_DIR = "builtin_mods"
        const val EXTERNAL_MODS_DIR_NAME = "mods"
        const val BUILTIN_MOD_URL_PREFIX = "https://appassets.androidplatform.net/assets/builtin_mods"
        const val USER_MOD_URL_PREFIX = "https://appassets.androidplatform.net/user_mods"
        private const val MAX_LOG_ENTRIES = 120

        fun getExternalModsRoot(context: Context): File {
            val dir = File(context.filesDir, EXTERNAL_MODS_DIR_NAME)
            if (!dir.exists()) dir.mkdirs()
            return dir
        }
    }
}
