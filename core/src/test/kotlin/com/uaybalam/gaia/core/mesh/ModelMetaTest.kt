package com.uaybalam.gaia.core.mesh

import com.uaybalam.gaia.core.TestFixtures
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shipped models agree with the shipped catalog and with themselves, whatever a content pass changed (DATA-02). */
class ModelMetaTest {
    private val assets = File(System.getProperty("assetsDir"))
    private val meta = GmeshCodec.parseMeta(File(assets, "models/meta.json").readText())!!
    private val catalog = TestFixtures.liveCatalog

    @Test
    fun `every catalog item has a model`() {
        assertEquals(catalog.items.map { it.id }.toSet(), meta.keys)
    }

    @Test
    fun `every height is under 4 m and close to the catalog's`() {
        for (item in catalog.items) {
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

    @Test
    fun `every imported model's textures decode as square powers of two up to 2048 px`() {
        for ((id, entry) in meta) {
            for (name in listOfNotNull(entry.texture, entry.alphaTexture)) {
                val image = ImageIO.read(File(assets, "models/$name"))
                assertNotNull("$id: $name doesn't decode", image)
                assertEquals("$id: $name", image.width, image.height)
                assertTrue("$id: $name is ${image.width} px", image.width in 1..MAX_TEXTURE_PX && image.width and (image.width - 1) == 0)
                if (name == entry.alphaTexture) assertTrue("$id: $name has no alpha", image.colorModel.hasAlpha())
            }
        }
    }

    @Test
    fun `every catalog item has a 256 px thumbnail that decodes`() {
        for (item in catalog.items) {
            val image = ImageIO.read(File(assets, "thumbs/${item.id}.png"))
            assertNotNull("${item.id}: no thumbnail", image)
            assertEquals(item.id, THUMB_PX, image.width)
            assertEquals(item.id, THUMB_PX, image.height)
        }
    }

    @Test
    fun `the models and thumbnails hold nothing stale`() {
        val ids = catalog.items.map { it.id }
        val models = setOf("meta.json", "palette.png", "palette_baked.png") + ids.map { "$it.gmesh" } +
            meta.values.flatMap { listOfNotNull(it.texture, it.alphaTexture) }
        assertEquals(models, File(assets, "models").list()!!.toSet())
        assertEquals(ids.map { "$it.png" }.toSet(), File(assets, "thumbs").list()!!.toSet())
    }

    private companion object {
        const val EPS = 1e-5
        const val MAX_TEXTURE_PX = 2048
        const val THUMB_PX = 256
    }
}
