package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * A boundary's standing pieces (SP-05), each layer in one mesh: the poles of its corner flags and "+" posts, the flags with their
 * letters, and the "+" plates. Colliders are separate entities, so these only draw. Pure.
 */
object BoundaryMeshBuilder {
    /** The middle of each edge, where its "+" post stands. */
    fun postSpots(vertices: List<Vec2>): List<Vec2> = vertices.indices.map { (vertices[it] + vertices.edgeEnd(it)) * HALF }

    fun poles(corners: List<Vec2>, posts: List<Vec2>): MeshData =
        BoxMeshBuilder.merged(
            corners.map { pole(it, OverlayConfig.FLAG_POLE_W_M, OverlayConfig.FLAG_POLE_H_M) } +
                posts.map { pole(it, OverlayConfig.POST_POLE_W_M, OverlayConfig.POST_POLE_H_M) },
        )

    /** A flag at the top of each pole, turned to face the middle of the ring, where the user usually is. Each shows [cellOf] its corner. */
    fun flags(corners: List<Vec2>, cellOf: (Int) -> AtlasCell): MeshData {
        val middle = middleOf(corners)
        val y = OverlayConfig.FLAG_POLE_H_M - OverlayConfig.FLAG_H_M / 2
        return BoxMeshBuilder.merged(
            corners.mapIndexed { i, corner ->
                val yaw = flagYaw(corner, middle)
                val radians = Math.toRadians(yaw)
                val offset = OverlayConfig.FLAG_W_M / 2
                OrientedBox(
                    OverlayConfig.FLAG_W_M,
                    OverlayConfig.FLAG_H_M,
                    OverlayConfig.FLAG_THICK_M,
                    corner.x + offset * cos(radians),
                    y,
                    corner.z + offset * sin(radians),
                    yaw,
                    cellOf(i),
                )
            },
        )
    }

    /** A "+" at the top of each post, in three bars, so it reads as one from any side. */
    fun plusPlates(posts: List<Vec2>): MeshData {
        val long = OverlayConfig.POST_PLATE_M
        val thin = OverlayConfig.POST_PLUS_BAR_M
        val y = OverlayConfig.POST_POLE_H_M + long / 2
        return BoxMeshBuilder.merged(
            posts.flatMap { p ->
                listOf(
                    OrientedBox(long, thin, thin, p.x, y, p.z),
                    OrientedBox(thin, long, thin, p.x, y, p.z),
                    OrientedBox(thin, thin, long, p.x, y, p.z),
                )
            },
        )
    }

    private fun pole(at: Vec2, width: Double, height: Double) = OrientedBox(width, height, width, at.x, height / 2, at.z)

    /** A plate's local +Z (its front) points at the middle; D-07's yaw has local +Z at (−sin yaw, cos yaw). */
    private fun flagYaw(corner: Vec2, middle: Vec2): Double {
        val toMiddle = middle - corner
        if (toMiddle.length() == 0.0) return 0.0
        return Math.toDegrees(atan2(-toMiddle.x, toMiddle.z))
    }

    private fun middleOf(corners: List<Vec2>): Vec2 =
        when {
            corners.size >= MIN_RING && Polygon(corners).signedArea() != 0.0 -> Polygon(corners).centroid()
            corners.isEmpty() -> Vec2.ZERO
            else -> corners.fold(Vec2.ZERO, Vec2::plus) * (1.0 / corners.size)
        }

    private const val HALF = 0.5
    private const val MIN_RING = 3
}
