package com.uaybalam.gaia.data.models

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

/** A catalog type's generated model (FR-29): one mesh per material, and what `meta.json` says about it. */
class ItemModel(val opaque: MeshData?, val glass: MeshData?, val meta: ModelMeta)

/** Everything the models tool made (DATA-02). Without its palettes it holds no models, so every item is a `PH_` box. */
class ModelLibrary(val models: Map<String, ItemModel>, val palette: Bitmap?, val paletteBaked: Bitmap?)

/** Where the models come from (FR-29): null until they've loaded. */
interface ModelSource {
    val state: StateFlow<ModelLibrary?>
}

/** Loads `assets/models` once at app start, off the main thread (FR-29). */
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
        val meta = bytes(META)?.let { GmeshCodec.parseMeta(it.decodeToString()) }.orEmpty()
        val models = HashMap<String, ItemModel>(meta.size)
        if (palette != null && baked != null) {
            for ((id, entry) in meta) {
                val parsed = bytes("$DIR/$id.gmesh")?.let(GmeshCodec::parse) ?: continue
                models[id] = ItemModel(parsed.mesh.part(GmeshCodec.SLOT_OPAQUE), parsed.mesh.part(GmeshCodec.SLOT_GLASS), entry)
            }
        }
        GaiaLog.evt("models_loaded", "count" to models.size, "tris" to models.values.sumOf { it.meta.triangles }, "ms" to clock.elapsedMs() - started)
        _state.value = ModelLibrary(models, palette, baked)
    }

    private fun bytes(path: String): ByteArray? =
        try {
            assets.open(path).use { it.readBytes() }
        } catch (_: IOException) {
            null
        }

    private fun bitmap(path: String): Bitmap? =
        try {
            assets.open(path).use(BitmapFactory::decodeStream)
        } catch (_: IOException) {
            null
        }

    private companion object {
        const val DIR = "models"
        const val META = "$DIR/meta.json"
        const val PALETTE = "$DIR/palette.png"
        const val PALETTE_BAKED = "$DIR/palette_baked.png"
    }
}
