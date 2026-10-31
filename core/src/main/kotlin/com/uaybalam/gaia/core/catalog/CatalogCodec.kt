package com.uaybalam.gaia.core.catalog

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Reads and validates `catalog.json` (DATA-01, FR-01). Any violation gives [CatalogState.Failed] with a reason naming the
 * field. Unknown fields are ignored.
 */
object CatalogCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): CatalogState =
        try {
            val file = json.decodeFromString<CatalogFile>(text)
            CatalogState.Ready(Catalog(validate(file)))
        } catch (e: SerializationException) {
            CatalogState.Failed("json: ${e.message}")
        } catch (e: IllegalArgumentException) {
            CatalogState.Failed(e.message ?: "invalid")
        }

    private fun validate(file: CatalogFile): List<CatalogItem> {
        require(file.schema == SCHEMA) { "schema: expected $SCHEMA, got ${file.schema}" }
        require(file.version == VERSION) { "version: expected $VERSION, got ${file.version}" }
        require(file.items.size in 1..MAX_ITEMS) { "items: expected 1–$MAX_ITEMS, got ${file.items.size}" }
        val items = file.items.mapIndexed(::validateItem)
        val duplicate = items.groupingBy { it.id }.eachCount().entries.firstOrNull { it.value > 1 }
        require(duplicate == null) { "id: duplicate ${duplicate?.key}" }
        return items
    }

    private fun validateItem(index: Int, item: ItemDto): CatalogItem {
        val id = item.id.orEmpty()
        val where = "items[$index]"
        require(ID.matches(id)) { "$where.id: invalid \"$id\"" }
        val group = enumOrNull<Group>(item.group)
        require(group != null) { "$where.group: invalid \"${item.group}\"" }
        val kind = enumOrNull<Kind>(item.kind)
        require(kind != null) { "$where.kind: invalid \"${item.kind}\"" }
        val w = item.footprintW ?: Double.NaN
        require(w in MIN_FOOTPRINT_M..MAX_FOOTPRINT_M) { "$where.footprintW: out of range: $w" }
        val d = item.footprintD ?: Double.NaN
        require(d in MIN_FOOTPRINT_M..MAX_FOOTPRINT_M) { "$where.footprintD: out of range: $d" }
        val height = item.heightM ?: Double.NaN
        require(height > 0.0 && height <= MAX_HEIGHT_M) { "$where.heightM: out of range: $height" }
        val scale = item.modelScale ?: Double.NaN
        require(scale > 0.0 && scale <= MAX_SCALE) { "$where.modelScale: out of range: $scale" }
        val swatch = item.swatch.orEmpty()
        require(SWATCH.matches(swatch)) { "$where.swatch: invalid \"$swatch\"" }
        val inset = item.insetM ?: if (kind == Kind.CONTAINER) Double.NaN else 0.0
        val surface = item.surfaceY ?: if (kind == Kind.CONTAINER) Double.NaN else 0.0
        if (kind == Kind.CONTAINER) {
            require(inset in 0.0..MAX_INSET_M) { "$where.insetM: out of range: $inset" }
            require(surface in 0.0..MAX_SURFACE_M) { "$where.surfaceY: out of range: $surface" }
        }
        require(!item.name.isNullOrBlank()) { "$where.name: missing" }
        return CatalogItem(
            id = id,
            group = group,
            kind = kind,
            name = item.name,
            note = item.note.orEmpty(),
            desc = item.desc.orEmpty(),
            footprintW = w,
            footprintD = d,
            heightM = height,
            modelScale = scale,
            insetM = inset,
            surfaceY = surface,
            swatch = swatch,
            price = validatePrice(where, item.price),
            links = validateLinks(where, item.links),
        )
    }

    private fun validatePrice(where: String, price: PriceDto?): Prices {
        val mxn = price?.MXN ?: -1
        val usd = price?.USD ?: -1
        val gbp = price?.GBP ?: -1
        require(mxn >= 0) { "$where.price.MXN: invalid" }
        require(usd >= 0) { "$where.price.USD: invalid" }
        require(gbp >= 0) { "$where.price.GBP: invalid" }
        return Prices(mxn, usd, gbp)
    }

    private fun validateLinks(where: String, links: List<LinkDto>?): List<CatalogLink> {
        val list = links.orEmpty()
        require(list.size in 1..MAX_LINKS) { "$where.links: expected 1–$MAX_LINKS, got ${list.size}" }
        return list.mapIndexed { i, link ->
            require(!link.label.isNullOrBlank()) { "$where.links[$i].label: missing" }
            require(!link.termEs.isNullOrBlank()) { "$where.links[$i].termEs: missing" }
            CatalogLink(link.label, link.termEs, link.termEnGb)
        }
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
        enumValues<T>().firstOrNull { it.name == name }

    @Serializable
    private class CatalogFile(val schema: String? = null, val version: Int? = null, val items: List<ItemDto> = emptyList())

    @Serializable
    private class ItemDto(
        val id: String? = null,
        val group: String? = null,
        val kind: String? = null,
        val name: String? = null,
        val note: String? = null,
        val desc: String? = null,
        val footprintW: Double? = null,
        val footprintD: Double? = null,
        val heightM: Double? = null,
        val modelScale: Double? = null,
        val insetM: Double? = null,
        val surfaceY: Double? = null,
        val swatch: String? = null,
        val price: PriceDto? = null,
        val links: List<LinkDto>? = null,
    )

    @Suppress("PropertyName")
    @Serializable
    private class PriceDto(val MXN: Int? = null, val USD: Int? = null, val GBP: Int? = null)

    @Serializable
    private class LinkDto(val label: String? = null, val termEs: String? = null, val termEnGb: String? = null)

    private const val SCHEMA = "gaia.catalog"
    private const val VERSION = 1
    private const val MAX_ITEMS = 64
    private const val MAX_LINKS = 2
    private const val MIN_FOOTPRINT_M = 0.10
    private const val MAX_FOOTPRINT_M = 10.0
    private const val MAX_HEIGHT_M = 4.0
    private const val MAX_SCALE = 2.0
    private const val MAX_INSET_M = 0.5
    private const val MAX_SURFACE_M = 1.0
    private val ID = Regex("^[a-z]{3,16}$")
    private val SWATCH = Regex("^#[0-9a-f]{6}$")
}
