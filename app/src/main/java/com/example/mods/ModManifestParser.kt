package com.example.mods

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Strict validator and parser for mod `manifest.json` files.
 */
object ModManifestParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = false }
    private val MOD_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]{1,47}$")
    private val TOOL_NAME_REGEX = Regex("^[a-zA-Z0-9_-]{2,64}$")
    private val ALLOWED_PERMISSIONS = setOf("scene", "materials", "simulation", "ui", "mcp")

    fun parse(rawJson: String): Result<ModManifest> = runCatching {
        val root = json.parseToJsonElement(rawJson) as? JsonObject
            ?: error("manifest.json must be a JSON object")

        val id = root.requiredString("id")
        require(MOD_ID_REGEX.matches(id)) {
            "Invalid mod id '$id'. Use 2-48 lowercase letters, digits, '-' or '_'."
        }

        val name = root.requiredString("name")
        val version = root.optString("version") ?: "1.0.0"
        val author = root.optString("author") ?: "Community"
        val description = root.optString("description") ?: ""
        val entry = (root.optString("entry") ?: "main.js").trim()

        validateEntryPath(entry)

        val permissions = (root["permissions"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.lowercase() }
            ?.filter { it in ALLOWED_PERMISSIONS }
            ?.distinct()
            ?: emptyList()

        val uiControls = parseUiPanel(root["uiPanel"] as? JsonArray)
        val mcpTools = parseMcpTools(id, root["mcpTools"] as? JsonArray)

        ModManifest(
            id = id,
            name = name,
            version = version,
            author = author,
            description = description,
            entry = entry,
            permissions = permissions,
            uiPanel = uiControls,
            mcpTools = mcpTools
        )
    }

    fun validateEntryPath(entry: String) {
        require(entry.isNotBlank()) { "Manifest 'entry' must not be empty" }
        require(!entry.startsWith("/") && !entry.startsWith("\\")) {
            "Manifest 'entry' must be a relative path inside the mod folder"
        }
        require(!entry.contains("..") && !entry.contains("\\")) {
            "Manifest 'entry' contains illegal path traversal sequence"
        }
        require(entry.endsWith(".js", ignoreCase = true) || entry.endsWith(".mjs", ignoreCase = true)) {
            "Manifest 'entry' must point to a .js or .mjs ES module"
        }
    }

    private fun parseUiPanel(array: JsonArray?): List<ModUiControl> {
        if (array == null) return emptyList()
        return array.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val type = ModUiControlType.fromWire(obj.optString("type")) ?: return@mapIndexedNotNull null
            val id = obj.optString("id")?.takeIf { it.isNotBlank() } ?: "ctrl_$idx"
            val label = obj.optString("label") ?: id
            val action = obj.optString("action") ?: id
            val min = obj.optFloat("min") ?: 0f
            val max = obj.optFloat("max") ?: 1f
            val step = (obj.optFloat("step") ?: 0.05f).coerceAtLeast(0.001f)
            val defaultElem: JsonElement? = obj["default"]
            val defaultFloat = (defaultElem as? JsonPrimitive)?.floatOrNull ?: min
            val defaultBool = (defaultElem as? JsonPrimitive)?.booleanOrNull ?: false
            val defaultString = (defaultElem as? JsonPrimitive)?.content ?: ""
            val description = obj.optString("description") ?: ""

            val options = (obj["options"] as? JsonArray)?.mapNotNull { optElem ->
                when (optElem) {
                    is JsonPrimitive -> {
                        val v = optElem.content
                        ModUiOption(v, v)
                    }
                    is JsonObject -> {
                        val v = optElem.optString("value") ?: return@mapNotNull null
                        val l = optElem.optString("label") ?: v
                        ModUiOption(v, l)
                    }
                    else -> null
                }
            } ?: emptyList()

            ModUiControl(
                id = id,
                type = type,
                label = label,
                action = action,
                min = min,
                max = if (max > min) max else min + 1f,
                step = step,
                defaultFloat = defaultFloat,
                defaultBool = defaultBool,
                defaultString = defaultString,
                options = options,
                description = description
            )
        }
    }

    private fun parseMcpTools(modId: String, array: JsonArray?): List<ModMcpToolSchema> {
        if (array == null) return emptyList()
        return array.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = obj.optString("name")?.trim() ?: return@mapNotNull null
            require(TOOL_NAME_REGEX.matches(name)) {
                "Invalid MCP tool name '$name' in mod '$modId'"
            }
            val description = obj.optString("description") ?: "Tool provided by mod '$modId'"
            val inputSchema = (obj["inputSchema"] as? JsonObject) ?: buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {}
            }
            ModMcpToolSchema(
                modId = modId,
                name = name,
                description = description,
                inputSchema = inputSchema
            )
        }
    }

    private fun JsonObject.requiredString(key: String): String {
        val v = optString(key)?.trim()
        require(!v.isNullOrBlank()) { "Manifest missing required string field '$key'" }
        return v
    }

    private fun JsonObject.optString(key: String): String? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return if (prim.isString) prim.content else prim.content
    }

    private fun JsonObject.optFloat(key: String): Float? =
        (this[key] as? JsonPrimitive)?.floatOrNull
}
