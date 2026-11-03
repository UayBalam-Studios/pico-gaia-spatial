package com.uaybalam.gaia.core

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogCodec
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.ids.FixedClock
import com.uaybalam.gaia.core.ids.SequentialIdGen
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanCodec
import com.uaybalam.gaia.core.plan.PlanRead
import com.uaybalam.gaia.core.plan.ReducerContext
import com.uaybalam.gaia.core.units.UnitSystem
import java.io.File

/** The real catalog asset, a default plan and the §6.8 fixtures, shared by the tests. */
object TestFixtures {
    val catalog: Catalog by lazy {
        val text = File(System.getProperty("assetsDir"), "catalog/catalog.json").readText()
        (CatalogCodec.parse(text) as CatalogState.Ready).catalog
    }

    fun plan(region: Region = Region.MX): Plan =
        Plan(id = "p_test", name = "My homestead", createdAtMs = 0L, updatedAtMs = 0L, units = UnitSystem.METRIC, region = region)

    fun context(clock: FixedClock = FixedClock(1000L)): ReducerContext = ReducerContext(catalog, SequentialIdGen(), clock)

    /** §6.8's mockup plan, drawn in every mockup (D-50). */
    val mockupPlan: Plan by lazy { (PlanCodec.decode(resource("/plan/mockup_homestead.json")) as PlanRead.Ok).plan }

    fun resource(path: String): String = javaClass.getResource(path)!!.readText()

    fun bytes(path: String): ByteArray = javaClass.getResource(path)!!.readBytes()
}
