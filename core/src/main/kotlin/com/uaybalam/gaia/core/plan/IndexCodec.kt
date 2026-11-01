package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Polygon
import java.time.DateTimeException
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One plan in the list (DATA-03). [firstType] is what the Plans pane's tile shows until Phase 6's thumbnails. */
data class PlanIndexEntry(
    val id: String,
    val name: String,
    val updatedAtMs: Long,
    val itemCount: Int,
    val areaM2: Double?,
    val firstType: String? = null,
) {
    companion object {
        fun of(plan: Plan) =
            PlanIndexEntry(
                id = plan.id,
                name = plan.name,
                updatedAtMs = plan.updatedAtMs,
                itemCount = plan.items.size,
                areaM2 = if (plan.plot.hasBoundary) Polygon(plan.plot.vertices).area() else null,
                firstType = plan.items.firstOrNull()?.typeId,
            )
    }
}

/** A deleted plan's anchor that couldn't be removed yet: anchor calls need Full Space, so it waits for the next visit. */
data class OrphanAnchor(val marker: MarkerId, val id: String)

/** `index.json` (DATA-04): the open plan, the list and the anchors still to remove. */
data class PlanIndex(
    val currentId: String? = null,
    val plans: List<PlanIndexEntry> = emptyList(),
    val orphanAnchors: List<OrphanAnchor> = emptyList(),
)

/**
 * The index file (DATA-03). `firstType` and `orphanAnchors` are additions to its fields; readers ignore unknown fields, so
 * an older reader is fine. A null from [decode] is the corrupt signal, and the store rebuilds the list from the plan files.
 */
object IndexCodec {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    fun encode(index: PlanIndex): String = json.encodeToString(IndexDto.serializer(), IndexDto.of(index))

    fun decode(text: String): PlanIndex? =
        try {
            val dto = json.decodeFromString(IndexDto.serializer(), text)
            if (dto.schema == SCHEMA && dto.version <= VERSION) dto.toIndex() else null
        } catch (e: IllegalArgumentException) {
            null
        } catch (e: DateTimeException) {
            null
        }

    @Serializable
    private class IndexDto(
        val schema: String = SCHEMA,
        val version: Int = VERSION,
        val currentId: String? = null,
        val plans: List<EntryDto> = emptyList(),
        val orphanAnchors: List<OrphanDto> = emptyList(),
    ) {
        fun toIndex() =
            PlanIndex(
                currentId = currentId,
                plans = plans.map { PlanIndexEntry(it.id, it.name, Instant.parse(it.updatedAt).toEpochMilli(), it.itemCount, it.areaM2, it.firstType) },
                orphanAnchors = orphanAnchors.map { OrphanAnchor(MarkerId.valueOf(it.marker), it.id) },
            )

        companion object {
            fun of(index: PlanIndex) =
                IndexDto(
                    currentId = index.currentId,
                    plans =
                        index.plans.map {
                            EntryDto(it.id, it.name, Instant.ofEpochMilli(it.updatedAtMs).toString(), it.itemCount, it.areaM2, it.firstType)
                        },
                    orphanAnchors = index.orphanAnchors.map { OrphanDto(it.marker.name, it.id) },
                )
        }
    }

    @Serializable
    private class EntryDto(
        val id: String,
        val name: String,
        val updatedAt: String,
        val itemCount: Int,
        val areaM2: Double? = null,
        val firstType: String? = null,
    )

    @Serializable
    private class OrphanDto(val marker: String, val id: String)

    private const val SCHEMA = "gaia.index"
    private const val VERSION = 1
}
