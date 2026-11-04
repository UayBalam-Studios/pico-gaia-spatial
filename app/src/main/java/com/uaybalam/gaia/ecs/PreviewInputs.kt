package com.uaybalam.gaia.ecs

import com.uaybalam.gaia.config.FadeMode
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.garden.LodState
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.preview.PreviewGround
import com.uaybalam.gaia.core.preview.PreviewSceneBuilder
import com.uaybalam.gaia.core.preview.PreviewSceneInput
import com.uaybalam.gaia.core.rules.RulesResult
import com.uaybalam.gaia.data.models.ModelLibrary

/**
 * What [PreviewAssembler] shows of [plan], for PlannerWindow's 3D preview and the Garden volume alike: the scene on its
 * [ground], and the items with their models while the triangle budget lasts, the dragged one where the drag has it.
 */
fun previewInput(
    plan: Plan,
    catalog: Catalog,
    rules: RulesResult,
    editor: EditorState,
    library: ModelLibrary?,
    missing: Set<String>,
    lightMode: LightMode,
    candidate: List<Vec2>?,
    ground: PreviewGround = PreviewGround.Lawn,
    maxLawnRadiusM: Double = Double.POSITIVE_INFINITY,
    lawnRadiusFactor: Double = PreviewConfig.LAWN_RADIUS_FACTOR,
): PreviewInput {
    val scene =
        PreviewSceneInput(
            plan = plan,
            catalog = catalog,
            rules = rules,
            selectedUid = editor.selectedUid,
            candidate = candidate,
            trianglesOf = { id -> if (id in missing) null else library?.models?.get(id)?.meta?.triangles },
            solidLawn = PlatformConfig.FADE_MODE == FadeMode.OUTLINES,
            maxLawnRadiusM = maxLawnRadiusM,
            lawnRadiusFactor = lawnRadiusFactor,
            ground = ground,
        )
    val split = PreviewSceneBuilder.itemsOf(scene).associateBy { item -> item.uid }
    val drag = editor.mode as? EditorMode.Dragging
    return PreviewInput(
        scene = scene,
        items =
            ItemsInput(
                items = plan.items,
                catalog = catalog,
                dragUid = drag?.uid,
                dragAt = drag?.let { d -> Vec2(d.startX + d.dx, d.startZ + d.dz) },
                faded = emptySet(),
                rules = rules,
                autoDy = plan.items.associate { item -> item.uid to ((split[item.uid]?.baseY ?: 0.0) - rules.baseM(item)) },
                lod = split.mapValues { (_, item) -> if (item.model) LodState.NEAR else LodState.PH },
                library = library,
                forcePh = false,
                missing = missing,
                lightMode = lightMode,
            ),
        lightMode = lightMode,
    )
}
