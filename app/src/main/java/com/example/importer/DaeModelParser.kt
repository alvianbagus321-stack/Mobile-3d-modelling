package com.example.importer

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Lightweight native Kotlin COLLADA (.dae) geometry parser with strict XXE protection.
 */
object DaeModelParser {

    data class ParseResult(
        val nodes: List<ImportedNode>,
        val sourceIsZUp: Boolean
    )

    fun parse(
        bundle: VirtualAssetBundle,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback? = null
    ): ParseResult {
        onProgress?.invoke(0.20f, "Membaca XML COLLADA (.dae)...")
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            isExpandEntityReferences = false
        }

        val doc = try {
            factory.newDocumentBuilder().parse(ByteArrayInputStream(bundle.primaryBytes))
        } catch (t: Throwable) {
            issues.add(ImportIssue(ImportSeverity.ERROR, "DAE_XML_ERROR", "Gagal membaca XML COLLADA: ${t.message}"))
            return ParseResult(emptyList(), false)
        }

        val upAxisText = doc.getElementsByTagName("up_axis").item(0)?.textContent?.trim()?.uppercase()
        val isZUp = upAxisText == "Z_UP"

        val geometries = doc.getElementsByTagName("geometry")
        val nodes = ArrayList<ImportedNode>()

        for (gIdx in 0 until geometries.length) {
            val geoEl = geometries.item(gIdx) as? Element ?: continue
            val geoName = geoEl.getAttribute("name").ifBlank { geoEl.getAttribute("id").ifBlank { "DaeMesh_$gIdx" } }
            val meshEl = geoEl.getElementsByTagName("mesh").item(0) as? Element ?: continue

            val sources = HashMap<String, FloatArray>()
            val sourceNodes = meshEl.getElementsByTagName("source")
            for (sIdx in 0 until sourceNodes.length) {
                val srcEl = sourceNodes.item(sIdx) as? Element ?: continue
                val id = srcEl.getAttribute("id")
                val floatArrEl = srcEl.getElementsByTagName("float_array").item(0) as? Element ?: continue
                val floats = parseFloatList(floatArrEl.textContent)
                if (id.isNotEmpty() && floats.isNotEmpty()) sources[id] = floats
            }

            // Map <vertices id="..."> -> position source id
            val vertexAlias = HashMap<String, String>()
            val vertsNodes = meshEl.getElementsByTagName("vertices")
            for (vIdx in 0 until vertsNodes.length) {
                val vEl = vertsNodes.item(vIdx) as? Element ?: continue
                val vId = vEl.getAttribute("id")
                val inputs = vEl.getElementsByTagName("input")
                for (i in 0 until inputs.length) {
                    val inp = inputs.item(i) as? Element ?: continue
                    if (inp.getAttribute("semantic") == "POSITION") {
                        vertexAlias[vId] = inp.getAttribute("source").trimStart('#')
                    }
                }
            }

            val triTags = listOf("triangles", "polylist", "polygons")
            var subIdx = 0
            for (tag in triTags) {
                val primList = meshEl.getElementsByTagName(tag)
                for (pIdx in 0 until primList.length) {
                    val primEl = primList.item(pIdx) as? Element ?: continue
                    val parsed = parsePrimitiveElement(primEl, tag, geoName, subIdx, sources, vertexAlias)
                    if (parsed != null) {
                        nodes.add(ImportedNode(nodeId = "dae_node_${gIdx}_${subIdx++}", name = parsed.name, mesh = parsed))
                    }
                }
            }
        }

        return ParseResult(nodes = nodes, sourceIsZUp = isZUp)
    }

    private fun parsePrimitiveElement(
        primEl: Element,
        tag: String,
        geoName: String,
        subIdx: Int,
        sources: Map<String, FloatArray>,
        vertexAlias: Map<String, String>
    ): ImportedMeshData? {
        val inputs = primEl.getElementsByTagName("input")
        var posOffset = -1
        var posSourceId = ""
        var maxOffset = 0

        for (i in 0 until inputs.length) {
            val inp = inputs.item(i) as? Element ?: continue
            val sem = inp.getAttribute("semantic")
            val off = inp.getAttribute("offset").toIntOrNull() ?: 0
            if (off > maxOffset) maxOffset = off
            if (sem == "VERTEX" || sem == "POSITION") {
                posOffset = off
                val ref = inp.getAttribute("source").trimStart('#')
                posSourceId = vertexAlias[ref] ?: ref
            }
        }
        val positions = sources[posSourceId] ?: return null
        if (posOffset < 0 || positions.size < 9) return null
        val stride = maxOffset + 1

        val pEl = primEl.getElementsByTagName("p").item(0) as? Element ?: return null
        val pVals = parseIntList(pEl.textContent)
        if (pVals.isEmpty()) return null

        val indices = ArrayList<Int>()
        if (tag == "triangles") {
            val vertCount = pVals.size / stride
            for (i in 0 until vertCount) {
                indices.add(pVals[i * stride + posOffset])
            }
        } else {
            val vcountEl = primEl.getElementsByTagName("vcount").item(0) as? Element
            val vcounts = if (vcountEl != null) parseIntList(vcountEl.textContent) else emptyList()
            var cursor = 0
            for (vc in vcounts) {
                if (vc < 3 || (cursor + vc) * stride > pVals.size) {
                    cursor += vc
                    continue
                }
                val poly = IntArray(vc) { k -> pVals[(cursor + k) * stride + posOffset] }
                val tris = EarClipTriangulator.triangulate(poly, positions)
                for (t in tris) indices.add(t)
                cursor += vc
            }
        }

        if (indices.size < 3) return null
        return ImportedMeshData(
            name = if (subIdx == 0) geoName else "${geoName}_$subIdx",
            positions = positions,
            indices = indices.toIntArray(),
            material = ImportedMaterial(name = "${geoName}_Material")
        )
    }

    private fun parseFloatList(text: String): FloatArray {
        val toks = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return FloatArray(toks.size) { toks[it].toFloatOrNull() ?: 0f }
    }

    private fun parseIntList(text: String): List<Int> {
        return text.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
    }
}
