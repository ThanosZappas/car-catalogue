package gr.car_catalogue.domain.links

/**
 * "Find used" links to car.gr. All URL knowledge lives here (M7).
 *
 * car.gr search pages are https://www.car.gr/used-cars/<brand>/<model>.html, with the model in lower
 * case, hyphens kept and spaces as underscores (".../toyota/c-hr.html", ".../toyota/yaris_cross.html").
 * Brands without reliable per-model pages link to the brand page (".../mercedes.html").
 * Seen on car.gr search pages, 2026-12-01; see DECISIONS.md.
 */
object CarGr {
    const val BASE = "https://www.car.gr/used-cars/"

    /** car.gr slug: lower case, spaces to underscores, other punctuation dropped (hyphen kept). */
    fun slug(name: String): String =
        name.trim().lowercase()
            .replace(Regex("\\s+"), "_")
            .replace(Regex("[^a-z0-9_\\-]"), "")

    /**
     * @param brandSlug brand as car.gr spells it
     * @param modelName model name, or its car.gr spelling when the catalogue has one
     * @param modelPages false when the brand has no per-model pages on car.gr
     */
    fun searchUrl(brandSlug: String, modelName: String?, modelPages: Boolean): String {
        val brand = slug(brandSlug)
        val model = modelName?.let(::slug).orEmpty()
        return if (modelPages && model.isNotEmpty()) "$BASE$brand/$model.html" else "$BASE$brand.html"
    }
}
