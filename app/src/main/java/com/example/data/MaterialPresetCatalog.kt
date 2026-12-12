package com.example.data

data class BuiltInMaterialPreset(
    val id: String,
    val name: String,
    val category: String,
    val type: String, // "physical" | "procedural_pbr" | "shader"
    val description: String,
    val previewHex: String,
    val accentHex: String = previewHex,
    val animated: Boolean = false
)

data class MaterialCategoryTab(
    val id: String,
    val label: String
)

data class EnvironmentPresetOption(
    val id: String,
    val label: String,
    val swatchHex: String
)

object MaterialPresetCatalog {

    val CATEGORIES: List<MaterialCategoryTab> = listOf(
        MaterialCategoryTab("all", "All"),
        MaterialCategoryTab("glass", "Glass"),
        MaterialCategoryTab("metal", "Metal"),
        MaterialCategoryTab("wood", "Wood"),
        MaterialCategoryTab("stone", "Stone"),
        MaterialCategoryTab("fabric", "Fabric"),
        MaterialCategoryTab("scifi", "Sci-Fi")
    )

    val ENVIRONMENT_PRESETS: List<EnvironmentPresetOption> = listOf(
        EnvironmentPresetOption("studio_softbox", "Studio", "#CBD5E1"),
        EnvironmentPresetOption("bright_day", "Day", "#7DD3FC"),
        EnvironmentPresetOption("dark_rim", "Dark Rim", "#475569"),
        EnvironmentPresetOption("neon_cyber", "Neon", "#22D3EE")
    )

    val PRESETS: List<BuiltInMaterialPreset> = listOf(
        // A. Glass, Ice & Transparent (6)
        BuiltInMaterialPreset("clear_glass", "Clear Glass", "glass", "physical", "Optically clear refractive glass (IOR 1.5)", "#DDF4FF", "#FFFFFF"),
        BuiltInMaterialPreset("frosted_glass", "Frosted Glass", "glass", "procedural_pbr", "Sandblasted translucent privacy glass", "#D8E3EC", "#F1F5F9"),
        BuiltInMaterialPreset("tinted_bottle_glass", "Bottle Glass", "glass", "physical", "Emerald tinted volumetric bottle glass", "#22A861", "#86EFAC"),
        BuiltInMaterialPreset("crystal_diamond", "Crystal Diamond", "glass", "physical", "High-IOR faceted crystal with iridescence", "#E0F7FF", "#C084FC"),
        BuiltInMaterialPreset("ice_block", "Ice Block", "glass", "procedural_pbr", "Refractive frozen ice with frost veins", "#93D8FA", "#E0F2FE"),
        BuiltInMaterialPreset("soap_bubble", "Soap Bubble", "glass", "physical", "Ultra-thin rainbow iridescent film", "#F0ABFC", "#67E8F9"),

        // B. Metals & Automotive (6)
        BuiltInMaterialPreset("chrome_mirror", "Chrome Mirror", "metal", "physical", "Mirror-finish plated chrome", "#E2E8F0", "#FFFFFF"),
        BuiltInMaterialPreset("brushed_steel", "Brushed Steel", "metal", "procedural_pbr", "Directional brushed stainless steel", "#9AA5B4", "#CBD5E1"),
        BuiltInMaterialPreset("polished_gold", "Polished Gold", "metal", "physical", "24K warm reflective gold finish", "#F5C445", "#FEF08A"),
        BuiltInMaterialPreset("copper_bronze", "Copper Bronze", "metal", "procedural_pbr", "Warm architectural copper & bronze", "#D0794B", "#FDBA74"),
        BuiltInMaterialPreset("rusted_iron", "Rusted Iron", "metal", "procedural_pbr", "Weathered oxidized iron with rust patches", "#9C4D2D", "#78716C"),
        BuiltInMaterialPreset("car_paint_metallic", "Car Paint", "metal", "physical", "Deep metallic automotive lacquer clearcoat", "#C81E32", "#FCA5A5"),

        // C. Wood & Organic (5)
        BuiltInMaterialPreset("oak_wood", "Oak Wood", "wood", "procedural_pbr", "Natural warm oak timber grain", "#C99762", "#E7C59A"),
        BuiltInMaterialPreset("dark_walnut", "Dark Walnut", "wood", "procedural_pbr", "Rich espresso walnut with satin varnish", "#5C3A24", "#926243"),
        BuiltInMaterialPreset("wood_planks", "Wood Planks", "wood", "procedural_pbr", "Tiled hardwood flooring planks with seams", "#A87548", "#D4A373"),
        BuiltInMaterialPreset("tree_bark", "Tree Bark", "wood", "procedural_pbr", "Deeply furrowed organic tree bark", "#5C4433", "#8B6B52"),
        BuiltInMaterialPreset("matte_foliage", "Matte Foliage", "wood", "procedural_pbr", "Botanical leaf texture with soft sheen", "#4A8F44", "#86EFAC"),

        // D. Stone, Concrete & Architecture (6)
        BuiltInMaterialPreset("smooth_concrete", "Smooth Concrete", "stone", "procedural_pbr", "Architectural poured concrete", "#9CA3AF", "#D1D5DB"),
        BuiltInMaterialPreset("red_brick", "Red Brick", "stone", "procedural_pbr", "Staggered clay brick with mortar joints", "#B64937", "#D6C7B2"),
        BuiltInMaterialPreset("polished_marble", "Polished Marble", "stone", "procedural_pbr", "Carrara white marble with mineral veins", "#EEF0F3", "#94A3B8"),
        BuiltInMaterialPreset("rough_rock", "Rough Rock", "stone", "procedural_pbr", "Craggy fractured cliff stone", "#78716C", "#A8A29E"),
        BuiltInMaterialPreset("ceramic_tiles", "Ceramic Tiles", "stone", "procedural_pbr", "Glazed architectural tiles with grout", "#E5E9F0", "#94A3B8"),
        BuiltInMaterialPreset("asphalt_road", "Asphalt Road", "stone", "procedural_pbr", "Coarse dark tarmac road pavement", "#374151", "#6B7280"),

        // E. Fabrics, Plastic & Everyday (5)
        BuiltInMaterialPreset("woven_fabric", "Woven Fabric", "fabric", "procedural_pbr", "Crisscross woven linen textile", "#5B7BA6", "#BFDBFE"),
        BuiltInMaterialPreset("velvet_cloth", "Velvet Cloth", "fabric", "procedural_pbr", "Plush luxury velvet with grazing sheen", "#831843", "#F9A8D4"),
        BuiltInMaterialPreset("leather", "Leather", "fabric", "procedural_pbr", "Pebbled saddle leather pore grain", "#6E3E24", "#A46949"),
        BuiltInMaterialPreset("matte_rubber", "Matte Rubber", "fabric", "procedural_pbr", "Soft-touch matte vulcanized elastomer", "#27292E", "#52525B"),
        BuiltInMaterialPreset("glossy_plastic", "Glossy Plastic", "fabric", "physical", "Injection-molded high-gloss polymer", "#3B82F6", "#93C5FD"),

        // F. Stylized, Sci-Fi & Animated Shaders (6)
        BuiltInMaterialPreset("carbon_fiber", "Carbon Fiber", "scifi", "procedural_pbr", "Diagonal 2x2 twill carbon with clearcoat", "#2A3038", "#64748B"),
        BuiltInMaterialPreset("anime_toon", "Anime Toon", "scifi", "shader", "Quantized 3-step cel shading + rim", "#60A5FA", "#BAE6FD"),
        BuiltInMaterialPreset("scifi_hologram", "Sci-Fi Hologram", "scifi", "shader", "Animated cyan scanline Fresnel hologram", "#22D3EE", "#67E8F9", animated = true),
        BuiltInMaterialPreset("animated_lava", "Animated Lava", "scifi", "shader", "Flowing incandescent volcanic magma", "#F97316", "#FDE047", animated = true),
        BuiltInMaterialPreset("neon_emissive", "Neon Emissive", "scifi", "physical", "Self-luminous glowing neon material", "#0EA5E9", "#7DD3FC"),
        BuiltInMaterialPreset("cyber_grid", "Cyber Grid", "scifi", "shader", "Animated glowing synthwave pulse grid", "#8B5CF6", "#38BDF8", animated = true)
    )

    fun filter(category: String = "all", query: String = ""): List<BuiltInMaterialPreset> {
        val cat = category.trim().lowercase()
        val q = query.trim().lowercase()
        return PRESETS.filter { preset ->
            val catMatch = cat.isBlank() || cat == "all" || preset.category == cat
            val qMatch = q.isBlank() ||
                preset.name.lowercase().contains(q) ||
                preset.id.lowercase().contains(q) ||
                preset.category.lowercase().contains(q) ||
                preset.description.lowercase().contains(q)
            catMatch && qMatch
        }
    }

    fun findById(id: String?): BuiltInMaterialPreset? {
        if (id.isNullOrBlank()) return null
        val clean = id.trim().lowercase()
        return PRESETS.firstOrNull { it.id == clean }
    }
}
