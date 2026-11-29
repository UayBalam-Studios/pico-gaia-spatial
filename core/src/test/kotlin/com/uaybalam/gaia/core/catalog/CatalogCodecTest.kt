package com.uaybalam.gaia.core.catalog

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.config.FenceConfig
import com.uaybalam.gaia.core.money.Region
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogCodecTest {
    /** PRD §6.3's catalog, frozen for the tests; the shipped one changes with each content pass. */
    private fun section63(): String = TestFixtures.resource("/catalog/catalog_6_3.json")

    private fun shipped(): String = File(System.getProperty("assetsDir"), "catalog/catalog.json").readText()

    private fun ready(text: String): Catalog = (CatalogCodec.parse(text) as CatalogState.Ready).catalog

    private fun failure(text: String): String = (CatalogCodec.parse(text) as CatalogState.Failed).reason

    @Test
    fun `section 6_3's catalog has 20 items in the catalog's order`() {
        val catalog = ready(section63())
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
        val bed = ready(section63())["bed"]!!
        assertEquals(Kind.CONTAINER, bed.kind)
        assertEquals(0.30, bed.surfaceY, 0.0)
        assertEquals(0.08, bed.insetM, 0.0)
        assertEquals("RG", bed.initials)
    }

    @Test
    fun `the barrel's first link has its British term`() {
        assertEquals("Water butts", ready(section63())["barrel"]!!.links[0].termEnGb)
    }

    @Test
    fun `the shipped catalog loads, plants first, with the fence panel that Fence this edge uses`() {
        val catalog = ready(shipped())
        val groups = catalog.items.map { it.group }
        assertEquals(groups.sortedBy { it.ordinal }, groups)
        assertEquals(Kind.FENCE, catalog[FenceConfig.TYPE_ID]?.kind)
    }

    @Test
    fun `every shipped item has a price in every region, so estimates leave nothing out`() {
        for (item in ready(shipped()).items) {
            for (region in Region.entries) assertTrue("${item.id} $region", item.price.inRegion(region) > 0)
        }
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

    /** The cases `tools/tests/test_catalog_io.py` runs against the editor's checks: both must give these verdicts. */
    @Test
    fun `the shared FR-01 cases give their verdicts`() {
        val root = Json.parseToJsonElement(TestFixtures.resource("/catalog/fr01_cases.json")).jsonObject
        val base = root.getValue("base").jsonObject
        val item = root.getValue("item").jsonObject
        for (case in root.getValue("cases").jsonArray.map { it.jsonObject }) {
            val name = case.getValue("name").jsonPrimitive.content
            val items = caseItems(item, case.getValue("items"))
            val file = JsonObject(patched(base, case["file"]?.jsonObject) + ("items" to JsonArray(items)))
            val state = CatalogCodec.parse(file.toString())
            if (case.getValue("expect").jsonPrimitive.content == "ok") {
                assertTrue("$name: $state", state is CatalogState.Ready)
            } else {
                assertTrue("$name: $state", state is CatalogState.Failed)
                val field = case["field"]?.jsonPrimitive?.content ?: continue
                val reason = (state as CatalogState.Failed).reason
                assertTrue("$name: $reason", reason.contains(field))
            }
        }
    }

    private fun caseItems(item: JsonObject, items: JsonElement): List<JsonObject> {
        if (items is JsonPrimitive) {
            val count = items.content.substringBefore(' ').toInt()
            return List(count) { i -> patched(item, JsonObject(mapOf("id" to JsonPrimitive("itm${'a' + i / 26}${'a' + i % 26}")))) }
        }
        return items.jsonArray.map { patched(item, it.jsonObject) }
    }

    private fun patched(base: JsonObject, patch: JsonObject?): JsonObject {
        val result = base.toMutableMap()
        for ((key, value) in patch.orEmpty()) {
            if (value is JsonObject && "\$delete" in value) result.remove(key) else result[key] = value
        }
        return JsonObject(result)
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
