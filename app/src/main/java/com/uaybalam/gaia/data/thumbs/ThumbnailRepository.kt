package com.uaybalam.gaia.data.thumbs

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.uaybalam.gaia.log.GaiaLog
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The catalog's thumbnails by type id (D-40), decoded once at app start, off the main thread, and kept. A file that doesn't
 * decode is skipped, so its type shows its swatch tile.
 */
class ThumbnailRepository(context: Context, scope: CoroutineScope) {
    private val assets = context.applicationContext.assets
    private val _state = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val state: StateFlow<Map<String, ImageBitmap>> = _state.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { _state.value = load() }
    }

    private fun load(): Map<String, ImageBitmap> {
        val names =
            try {
                assets.list(DIR).orEmpty().filter { it.endsWith(SUFFIX) }
            } catch (_: IOException) {
                emptyList()
            }
        val thumbs = HashMap<String, ImageBitmap>(names.size)
        for (name in names) {
            val bitmap =
                try {
                    assets.open("$DIR/$name").use(BitmapFactory::decodeStream)
                } catch (_: IOException) {
                    null
                }
            if (bitmap == null) GaiaLog.evt("thumbnail_failed", "name" to name) else thumbs[name.removeSuffix(SUFFIX)] = bitmap.asImageBitmap()
        }
        return thumbs
    }

    private companion object {
        const val DIR = "thumbs"
        const val SUFFIX = ".png"
    }
}
