package com.uaybalam.gaia.core.sun

import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import kotlin.math.cos
import kotlin.math.sin

/** The unit direction toward the sun (FR-27). */
object SunDirection {
    /** In the plan frame: α = az − north, dP = (cos el · sin α, sin el, −cos el · cos α). */
    fun inPlan(sun: SunAngles, northBearingDeg: Double): Vec3 {
        val alpha = Math.toRadians(sun.azimuthDeg - northBearingDeg)
        val elevation = Math.toRadians(sun.elevationDeg)
        return Vec3(cos(elevation) * sin(alpha), sin(elevation), -cos(elevation) * cos(alpha))
    }

    /** In the Stage, whose xz part turns by R(ψ). */
    fun inStage(plan: Vec3, psiDeg: Double): Vec3 {
        val turned = AlignMath.rotate(psiDeg, Vec2(plan.x, plan.z))
        return Vec3(turned.x, plan.y, turned.z)
    }
}
