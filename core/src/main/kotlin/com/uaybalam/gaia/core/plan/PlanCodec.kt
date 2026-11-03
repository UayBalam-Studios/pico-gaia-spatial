package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.units.UnitSystem
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What reading a plan file gave (DATA-03, DATA-06). */
sealed interface PlanRead {
    data class Ok(val plan: Plan) : PlanRead

    /** A newer format than this app reads: the file is left alone. */
    data class TooNew(val version: Int) : PlanRead

    /** The corrupt signal: truncated, or something in it is invalid. [reason] names the field. */
    data class Corrupt(val reason: String) : PlanRead
}

/**
 * The plan file `gaia.plan` version 1 (DATA-03), in its field order. Unknown fields are ignored and a higher version is
 * refused. `map`'s azimuth and elevation (Phase 6) are optional: a file without them reads 52 and 33.
 */
object PlanCodec {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    fun encode(plan: Plan): String = json.encodeToString(PlanDto.serializer(), PlanDto.of(plan))

    /** The plan as a JSON tree, for files that carry one inside them (snapshots, DATA-04). */
    fun encodeElement(plan: Plan): JsonElement = json.encodeToJsonElement(PlanDto.serializer(), PlanDto.of(plan))

    fun decode(text: String): PlanRead =
        try {
            decodeElement(json.parseToJsonElement(text))
        } catch (e: IllegalArgumentException) {
            PlanRead.Corrupt(e.message ?: "invalid")
        }

    fun decodeElement(element: JsonElement): PlanRead =
        try {
            val root = element.jsonObject
            require(root["schema"]?.jsonPrimitive?.content == SCHEMA) { "schema: expected $SCHEMA" }
            val version = requireNotNull(root["version"]?.jsonPrimitive?.int) { "version: missing" }
            if (version > VERSION) PlanRead.TooNew(version) else PlanRead.Ok(json.decodeFromJsonElement(PlanDto.serializer(), root).toPlan())
        } catch (e: IllegalArgumentException) {
            PlanRead.Corrupt(e.message ?: "invalid")
        } catch (e: DateTimeException) {
            PlanRead.Corrupt(e.message ?: "invalid date")
        }

    private inline fun <reified T : Enum<T>> enumOf(field: String, name: String?): T =
        requireNotNull(enumValues<T>().firstOrNull { it.name == name }) { "$field: invalid \"$name\"" }

    private fun timeOf(field: String, text: String?): Long = Instant.parse(requireNotNull(text) { "$field: missing" }).toEpochMilli()

    private fun textOf(ms: Long): String = Instant.ofEpochMilli(ms).toString()

    private fun pointOf(field: String, pair: List<Double>): Vec2 {
        require(pair.size == 2) { "$field: expected [x, z]" }
        return Vec2(pair[0], pair[1])
    }

    private fun pairOf(point: Vec2): List<Double> = listOf(point.x, point.z)

    @Serializable
    private class PlanDto(
        val schema: String = SCHEMA,
        val version: Int = VERSION,
        val id: String? = null,
        val name: String? = null,
        val createdAt: String? = null,
        val updatedAt: String? = null,
        val units: String? = null,
        val region: String? = null,
        val plot: PlotDto = PlotDto(),
        val site: SiteDto = SiteDto(),
        val items: List<ItemDto> = emptyList(),
        val pins: List<PinDto> = emptyList(),
        val measurements: List<MeasureDto> = emptyList(),
        val sun: SunDto = SunDto(),
        val map: MapDto = MapDto(),
    ) {
        fun toPlan(): Plan {
            val planId = id.orEmpty()
            require(ID.matches(planId)) { "id: invalid \"$planId\"" }
            val planName = PlanNaming.cleaned(name.orEmpty())
            require(planName != null) { "name: expected 1–40 characters" }
            return Plan(
                id = planId,
                name = planName,
                createdAtMs = timeOf("createdAt", createdAt),
                updatedAtMs = timeOf("updatedAt", updatedAt),
                units = enumOf("units", units),
                region = enumOf("region", region),
                plot = plot.toPlot(),
                site = site.toSite(),
                items = items.map { it.toItem() },
                pins = pins.map { it.toPin() },
                measurements = measurements.map { Measurement(pointOf("measurements.a", it.a), pointOf("measurements.b", it.b)) },
                sun = sun.toSun(),
                map = MapView(map.zoomLevel, map.centerX, map.centerZ, map.northUp, map.azimuthDeg, map.elevationDeg),
            )
        }

        companion object {
            fun of(plan: Plan) =
                PlanDto(
                    id = plan.id,
                    name = plan.name,
                    createdAt = textOf(plan.createdAtMs),
                    updatedAt = textOf(plan.updatedAtMs),
                    units = plan.units.name,
                    region = plan.region.name,
                    plot = PlotDto.of(plan.plot),
                    site = SiteDto.of(plan.site),
                    items = plan.items.map { ItemDto(it.uid, it.typeId, it.x, it.z, it.yawDeg, it.dy) },
                    pins = plan.pins.map { PinDto(it.uid, it.kind.name, it.label, it.x, it.z) },
                    measurements = plan.measurements.map { MeasureDto(pairOf(it.a), pairOf(it.b)) },
                    sun = SunDto(plan.sun.mode.name, plan.sun.date?.toString(), plan.sun.minuteOfDay, plan.sun.shadows),
                    map = MapDto(plan.map.zoomLevel, plan.map.centerX, plan.map.centerZ, plan.map.northUp, plan.map.azimuthDeg, plan.map.elevationDeg),
                )
        }
    }

    @Serializable
    private class PlotDto(
        val shape: String = PlotShape.NONE.name,
        val vertices: List<List<Double>> = emptyList(),
        val source: String = PlotSource.NONE.name,
        val importInfo: ImportInfoDto? = null,
        val northBearingDeg: Double? = null,
        val northSource: String = NorthSource.NONE.name,
        val location: LocationDto? = null,
    ) {
        fun toPlot(): Plot =
            Plot(
                vertices = vertices.map { pointOf("plot.vertices", it) },
                shape = enumOf("plot.shape", shape),
                source = enumOf("plot.source", source),
                importInfo = importInfo?.let { ImportInfo(it.format, it.fileName, it.points) },
                northBearingDeg = northBearingDeg,
                northSource = enumOf("plot.northSource", northSource),
                location = location?.let { GeoPoint(it.lat, it.lon) },
            )

        companion object {
            fun of(plot: Plot) =
                PlotDto(
                    shape = plot.shape.name,
                    vertices = plot.vertices.map(::pairOf),
                    source = plot.source.name,
                    importInfo = plot.importInfo?.let { ImportInfoDto(it.format, it.fileName, it.points) },
                    northBearingDeg = plot.northBearingDeg,
                    northSource = plot.northSource.name,
                    location = plot.location?.let { LocationDto(it.lat, it.lon) },
                )
        }
    }

    @Serializable
    private class ImportInfoDto(val format: String, val fileName: String, val points: Int)

    @Serializable
    private class LocationDto(val lat: Double, val lon: Double)

    @Serializable
    private class SiteDto(val markers: List<MarkerDto> = emptyList(), val lastAlignedAt: String? = null) {
        fun toSite(): Site {
            val list = markers.map { it.toMarker() }
            require(list.isEmpty() || list.map { it.id } == MarkerId.entries) { "site.markers: expected none, or A and B" }
            return Site(list, lastAlignedAt?.let { timeOf("site.lastAlignedAt", it) })
        }

        companion object {
            fun of(site: Site) =
                SiteDto(
                    markers = site.markers.map { MarkerDto(it.id.name, it.x, it.z, it.label, it.anchorId) },
                    lastAlignedAt = site.lastAlignedAtMs?.let(::textOf),
                )
        }
    }

    @Serializable
    private class MarkerDto(val id: String, val x: Double, val z: Double, val label: String, val anchorId: String? = null) {
        fun toMarker() = SiteMarker(enumOf("site.markers.id", id), x, z, label, anchorId)
    }

    @Serializable
    private class ItemDto(val uid: String, val type: String, val x: Double, val z: Double, val yawDeg: Double, val dy: Double = 0.0) {
        fun toItem() = PlacedItem(uid, type, x, z, yawDeg, dy)
    }

    @Serializable
    private class PinDto(val uid: String, val kind: String, val label: String, val x: Double, val z: Double) {
        fun toPin() = Pin(uid, enumOf("pins.kind", kind), label, x, z)
    }

    @Serializable
    private class MeasureDto(val a: List<Double>, val b: List<Double>)

    @Serializable
    private class SunDto(
        val mode: String = SunMode.NOW.name,
        val date: String? = null,
        val minuteOfDay: Int = SunSettings().minuteOfDay,
        val shadows: Boolean = false,
    ) {
        fun toSun() = SunSettings(enumOf("sun.mode", mode), date?.let(LocalDate::parse), minuteOfDay, shadows)
    }

    @Serializable
    private class MapDto(
        val zoomLevel: Int = 0,
        val centerX: Double = 0.0,
        val centerZ: Double = 0.0,
        val northUp: Boolean = false,
        val azimuthDeg: Double = PreviewConfig.DEFAULT_AZIM_DEG,
        val elevationDeg: Double = PreviewConfig.DEFAULT_ELEV_DEG,
    )

    private const val SCHEMA = "gaia.plan"
    private const val VERSION = 1

    /** A plan's id names its folder (DATA-04), so it can't hold a path. */
    private val ID = Regex("^[A-Za-z0-9_-]{1,64}$")
}
