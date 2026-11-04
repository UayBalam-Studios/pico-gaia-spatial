package com.uaybalam.gaia.data.models

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.GmeshCodec
import com.uaybalam.gaia.core.mesh.MeshData
import com.uaybalam.gaia.core.mesh.ModelMeta
import com.uaybalam.gaia.log.GaiaLog
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A catalog type's generated model (FR-29): what `meta.json` says about it. Its mesh loads when a type first shows it. */
class ItemModel(val id: String, val meta: ModelMeta) {
    /** A model imported with its own atlases rather than the palette. */
    val textured: Boolean get() = meta.texture != null || meta.alphaTexture != null
}

/** A model's mesh, one per material slot: opaque, Gaia's glass, and an imported model's see-through part (FR-29). */
class ModelParts(val opaque: MeshData?, val glass: MeshData?, val transparent: MeshData?)

/**
 * Everything the models tool made (DATA-02). Without its palettes it holds no models, so every item is a `PH_` box. Meshes and
 * atlases are read when a type first needs them, not kept: with imported models they can be large.
 */
class ModelLibrary(
    val models: Map<String, ItemModel>,
    val palette: Bitmap?,
    val paletteBaked: Bitmap?,
    private val assets: AssetManager,
) {
    /** [id]'s mesh split per material slot, or null if its file is gone or doesn't read. Blocking: call it on IO. */
    fun parts(id: String): ModelParts? {
        val bytes = read(assets, "$DIR/$id.gmesh") ?: return null
        val mesh = GmeshCodec.parse(bytes)?.mesh ?: return null
        return ModelParts(mesh.part(GmeshCodec.SLOT_OPAQUE), mesh.part(GmeshCodec.SLOT_GLASS), mesh.part(GmeshCodec.SLOT_TRANSPARENT))
    }

    /**
     * An imported model's atlas [name], decoded at 1/[sample] of its size and at most [VisualConfig.MODEL_TEXTURE_MAX_PX], or null
     * if it doesn't decode. Blocking: call it on IO.
     */
    fun texture(name: String, sample: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (!decode(assets, name, bounds) || bounds.outWidth <= 0) return null
        var inSample = sample.coerceAtLeast(1)
        while (bounds.outWidth / inSample > VisualConfig.MODEL_TEXTURE_MAX_PX) inSample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = inSample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            assets.open("$DIR/$name").use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: IOException) {
            null
        }
    }

    companion object {
        const val DIR = "models"

        internal fun read(assets: AssetManager, path: String): ByteArray? =
            try {
                assets.open(path).use { it.readBytes() }
            } catch (_: IOException) {
                null
            }

        /** Decodes [name]'s header, or all of it, into [options]; false if the file can't be opened. */
        internal fun decode(assets: AssetManager, name: String, options: BitmapFactory.Options): Boolean =
            try {
                assets.open("$DIR/$name").use { BitmapFactory.decodeStream(it, null, options) }
                true
            } catch (_: IOException) {
                false
            }
    }
}

/** Where the models come from (FR-29): null until they've loaded. */
interface ModelSource {
    val state: StateFlow<ModelLibrary?>
}

/**
 * Reads `assets/models` once at app start, off the main thread (FR-29): the palettes and `meta.json`, after checking each
 * model's files are there. A model whose `.gmesh` or atlas is missing, or whose atlas header doesn't decode, is left out, so its
 * items show the `PH_` box and its box's shadow.
 */
class AssetModelRepository(context: Context, scope: CoroutineScope, private val clock: Clock) : ModelSource {
    private val assets = context.applicationContext.assets
    private val _state = MutableStateFlow<ModelLibrary?>(null)
    override val state: StateFlow<ModelLibrary?> = _state.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { load() }
    }

    private fun load() {
        val started = clock.elapsedMs()
        val palette = bitmap(PALETTE)
        val baked = bitmap(PALETTE_BAKED)
        val meta = ModelLibrary.read(assets, META)?.let { GmeshCodec.parseMeta(it.decodeToString()) }.orEmpty()
        val files =
            try {
                assets.list(ModelLibrary.DIR).orEmpty().toSet()
            } catch (_: IOException) {
                emptySet()
            }
        val models = HashMap<String, ItemModel>(meta.size)
        if (palette != null && baked != null) {
            for ((id, entry) in meta) {
                if ("$id.gmesh" !in files) continue
                val atlases = listOfNotNull(entry.texture, entry.alphaTexture)
                if (atlases.all { it in files && readsBounds(it) }) models[id] = ItemModel(id, entry)
            }
        }
        GaiaLog.evt(
            "models_loaded",
            "count" to models.size,
            "tris" to models.values.sumOf { it.meta.triangles },
            "textured" to models.values.count { it.textured },
            "ms" to clock.elapsedMs() - started,
        )
        _state.value = ModelLibrary(models, palette, baked, assets)
    }

    private fun readsBounds(name: String): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        return ModelLibrary.decode(assets, name, bounds) && bounds.outWidth > 0 && bounds.outHeight > 0
    }

    private fun bitmap(path: String): Bitmap? =
        try {
            assets.open(path).use(BitmapFactory::decodeStream)
        } catch (_: IOException) {
            null
        }

    private companion object {
        const val META = "${ModelLibrary.DIR}/meta.json"
        const val PALETTE = "${ModelLibrary.DIR}/palette.png"
        const val PALETTE_BAKED = "${ModelLibrary.DIR}/palette_baked.png"
    }
}
