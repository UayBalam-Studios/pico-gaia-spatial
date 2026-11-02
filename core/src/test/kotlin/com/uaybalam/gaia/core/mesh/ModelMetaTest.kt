package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.TestFixtures
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelMetaTest {
    private val meta = GmeshCodec.parseMeta(File(System.getProperty("assetsDir"), "models/meta.json").readText())!!

    @Test
    fun `every catalog item has a model`() {
        assertEquals(TestFixtures.catalog.items.map { it.id }.toSet(), meta.keys)
    }

    @Test
    fun `every height is under 4 m and close to the catalog's`() {
        for (item in TestFixtures.catalog.items) {
            val height = meta.getValue(item.id).heightM
            assertTrue("${item.id}: $height m", height <= 4.0)
            assertTrue("${item.id}: $height against ${item.heightM}", abs(height - item.heightM) <= 0.10)
        }
    }

    @Test
    fun `every model stands on the ground, centered`() {
        for ((id, entry) in meta) {
            assertEquals(id, 0.0, entry.min.y, 1e-6)
            assertEquals(id, 0.0, entry.min.x + entry.max.x, 1e-5)
            assertEquals(id, 0.0, entry.min.z + entry.max.z, 1e-5)
        }
    }

    @Test
    fun `every hull point lies within the bounds`() {
        for ((id, entry) in meta) {
            for (p in entry.hull) {
                assertTrue("$id: $p", p.x in entry.min.x - EPS..entry.max.x + EPS)
                assertTrue("$id: $p", p.y in entry.min.y - EPS..entry.max.y + EPS)
                assertTrue("$id: $p", p.z in entry.min.z - EPS..entry.max.z + EPS)
            }
        }
    }

    private companion object {
        const val EPS = 1e-5
    }
}
