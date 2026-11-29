package com.uaybalam.gaia.core

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogCodec
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.FenceConfig
import com.uaybalam.gaia.core.ids.FixedClock
import com.uaybalam.gaia.core.ids.SequentialIdGen
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanCodec
import com.uaybalam.gaia.core.plan.PlanRead
import com.uaybalam.gaia.core.plan.ReducerContext
import com.uaybalam.gaia.core.units.UnitSystem
import java.io.File

/** The catalogs, a default plan and the §6.8 fixtures, shared by the tests. */
object TestFixtures {
    /**
     * PRD §6.3's catalog, frozen as `catalog/catalog_6_3.json`: what the logic tests compute with, so their prices, sizes and
     * ids hold through every content pass the catalog editor makes.
     */
    val catalog: Catalog by lazy { (CatalogCodec.parse(resource("/catalog/catalog_6_3.json")) as CatalogState.Ready).catalog }

    /** §6.3's catalog, where the fence panel is `fence`, with that panel under the id Fence this edge uses (FR-19) too. */
    val fencingCatalog: Catalog by lazy { Catalog(catalog.items + catalog["fence"]!!.copy(id = FenceConfig.TYPE_ID)) }

    /** The catalog the app ships (`app/src/main/assets`), for the tests that check the shipped assets agree with each other. */
    val liveCatalog: Catalog by lazy {
        val text = File(System.getProperty("assetsDir"), "catalog/catalog.json").readText()
        (CatalogCodec.parse(text) as CatalogState.Ready).catalog
    }

    fun plan(region: Region = Region.MX): Plan =
        Plan(id = "p_test", name = "My homestead", createdAtMs = 0L, updatedAtMs = 0L, units = UnitSystem.METRIC, region = region)

    fun context(clock: FixedClock = FixedClock(1000L), catalog: Catalog = this.catalog): ReducerContext =
        ReducerContext(catalog, SequentialIdGen(), clock)

    /** §6.8's mockup plan, drawn in every mockup (D-50). */
    val mockupPlan: Plan by lazy { (PlanCodec.decode(resource("/plan/mockup_homestead.json")) as PlanRead.Ok).plan }

    fun resource(path: String): String = javaClass.getResource(path)!!.readText()

    fun bytes(path: String): ByteArray = javaClass.getResource(path)!!.readBytes()
}
