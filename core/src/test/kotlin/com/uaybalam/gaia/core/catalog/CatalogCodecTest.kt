package com.uaybalam.gaia.core.catalog

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogCodecTest {
    private fun realAsset(): String =
        File(System.getProperty("assetsDir"), "catalog/catalog.json").readText()

    private fun ready(text: String): Catalog = (CatalogCodec.parse(text) as CatalogState.Ready).catalog

    private fun failure(text: String): String = (CatalogCodec.parse(text) as CatalogState.Failed).reason

    @Test
    fun `the real asset has 20 items in the catalog's order`() {
        val catalog = ready(realAsset())
        assertEquals(20, catalog.items.size)
        assertEquals(8, catalog.inGroup(Group.PLANTS).size)
        assertEquals(12, catalog.inGroup(Group.STRUCTURES).size)
        assertEquals(
            listOf(
                "tomato", "lettuce", "grape", "corn", "pumpkin", "herbspiral", "fruittree", "berry",
                "compost", "coop", "bed", "greenhouse", "shed", "barrel", "beehive", "fence", "tank", "solar", "path", "hutch",
            ),
            catalog.items.map { it.id },
        )
        assertEquals(20, catalog.items.map { it.id }.toSet().size)
    }

    @Test
    fun `the bed is a container with its soil height`() {
        val bed = ready(realAsset())["bed"]!!
        assertEquals(Kind.CONTAINER, bed.kind)
        assertEquals(0.30, bed.surfaceY, 0.0)
        assertEquals(0.08, bed.insetM, 0.0)
        assertEquals("RG", bed.initials)
    }

    @Test
    fun `the barrel's first link has its British term`() {
        assertEquals("Water butts", ready(realAsset())["barrel"]!!.links[0].termEnGb)
    }

    @Test
    fun `a duplicate id fails naming the field`() {
        val reason = failure(file(item("bed"), item("bed")))
        assertTrue(reason, reason.startsWith("id:"))
    }

    @Test
    fun `a height over 4 m fails naming the field`() {
        val reason = failure(file(item("bed", height = "4.5")))
        assertTrue(reason, reason.contains("heightM"))
    }

    @Test
    fun `a missing Spanish term fails naming the field`() {
        val reason = failure(file(item("bed", link = """{"label":"Beds"}""")))
        assertTrue(reason, reason.contains("termEs"))
    }

    @Test
    fun `a wrong schema fails naming the field`() {
        val reason = failure(file(item("bed"), schema = "x"))
        assertTrue(reason, reason.startsWith("schema"))
    }

    @Test
    fun `a container without its soil height fails`() {
        val text = file(item("bed", extra = """"kind":"CONTAINER","insetM":0.08"""))
        val reason = failure(text)
        assertTrue(reason, reason.contains("surfaceY"))
    }

    private fun file(vararg items: String, schema: String = "gaia.catalog") =
        """{"schema":"$schema","version":1,"items":[${items.joinToString(",")}]}"""

    private fun item(
        id: String,
        height: String = "0.42",
        link: String = """{"label":"Beds","termEs":"camas"}""",
        extra: String = """"kind":"STRUCTURE"""",
    ) = """{"id":"$id","group":"STRUCTURES",$extra,"name":"Bed","note":"n","desc":"d",""" +
        """"footprintW":1.9,"footprintD":1.1,"heightM":$height,"modelScale":1.0,"swatch":"#b98a58",""" +
        """"price":{"MXN":1100,"USD":60,"GBP":45},"links":[$link]}"""
}
