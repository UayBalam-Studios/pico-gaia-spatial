package com.uaybalam.gaia.core.geo

import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Points projected around [origin], in meters: east = +X, north = −Z (FR-37). */
class Projected(val origin: GeoPoint, val points: List<Vec2>)

/**
 * FR-37's WGS84 local tangent projection, pure: the origin is the mean of the latitudes and longitudes, and the meridional and
 * prime-vertical radii of curvature at its latitude scale degrees into meters.
 */
object GeoProjection {
    fun project(points: List<GeoPoint>): Projected {
        val origin = GeoPoint(points.sumOf { it.lat } / points.size, points.sumOf { it.lon } / points.size)
        return Projected(origin, points.map { toPlan(origin, it) })
    }

    fun toPlan(origin: GeoPoint, p: GeoPoint): Vec2 {
        val (m, n) = radii(origin.lat)
        val x = Math.toRadians(p.lon - origin.lon) * n * cos(Math.toRadians(origin.lat))
        val z = -Math.toRadians(p.lat - origin.lat) * m
        return Vec2(x, z)
    }

    /** The inverse of [toPlan]. */
    fun toGeo(origin: GeoPoint, p: Vec2): GeoPoint {
        val (m, n) = radii(origin.lat)
        val lat = origin.lat + Math.toDegrees(-p.z / m)
        val lon = origin.lon + Math.toDegrees(p.x / (n * cos(Math.toRadians(origin.lat))))
        return GeoPoint(lat, lon)
    }

    /** M and N at latitude [latDeg]. */
    private fun radii(latDeg: Double): Pair<Double, Double> {
        val s = sin(Math.toRadians(latDeg))
        val w = 1 - E2 * s * s
        return A * (1 - E2) / (w * sqrt(w)) to A / sqrt(w)
    }

    private const val A = 6378137.0
    private const val F = 1 / 298.257223563
    private const val E2 = F * (2 - F)
}
