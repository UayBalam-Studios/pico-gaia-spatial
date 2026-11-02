package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.light.ShadowProjectionType
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.core.config.SunConfig
import com.uaybalam.gaia.core.garden.AlignTransform
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.sun.SunDirection
import com.uaybalam.gaia.domain.SunState
import com.uaybalam.gaia.log.GaiaLog

/**
 * The garden's one light (FR-28, D-26). It shines along its entity's local −Z (knowledge base 6.1): from the sun for the shown
 * instant with a location and north and the sun above the horizon, and in the fixed direction otherwise. Main thread.
 */
class SunLightAssembler(private val light: Entity) {
    private var lastToSun: Vec3? = null
    private var component: DirectionalLightComponent? = null

    fun attach(parent: Entity, mode: LightMode) {
        val made =
            DirectionalLightComponent(MaterialSet.color(SunConfig.COLOR), SunConfig.LUX, mode == LightMode.LIT_SHADOWS).apply {
                shadowProjectionType = ShadowProjectionType.Auto()
            }
        light.components.set(made)
        component = made
        parent.addChild(light)
    }

    fun update(sun: SunState, transform: AlignTransform?, mode: LightMode) {
        light.enabled = mode != LightMode.UNLIT_BAKED
        component?.castsShadowEnabled = mode == LightMode.LIT_SHADOWS
        val planDir = sun.planDir
        val fromSun = sun.lightsFromSun && planDir != null && transform != null
        val toSun = if (fromSun) SunDirection.inStage(planDir!!, transform!!.psiDeg) else SunConfig.FIXED_DIR
        if (toSun == lastToSun) return
        lastToSun = toSun
        light.transform.setQuaternion(Quat.lookRotation(toSun * -1.0).toSdk())
        GaiaLog.evt("light_dir", "source" to if (fromSun) "sun" else "fixed")
    }
}
