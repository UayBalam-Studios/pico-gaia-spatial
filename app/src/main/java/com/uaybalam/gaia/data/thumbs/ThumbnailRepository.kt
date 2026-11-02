package com.uaybalam.gaia.data.thumbs

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The catalog's thumbnails by type id (D-40), decoded once at app start, off the main thread, and kept. */
class ThumbnailRepository(context: Context, scope: CoroutineScope) {
    private val assets = context.applicationContext.assets
    private val _state = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val state: StateFlow<Map<String, ImageBitmap>> = _state.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { _state.value = load() }
    }

    private fun load(): Map<String, ImageBitmap> =
        try {
            assets.list(DIR).orEmpty().filter { it.endsWith(SUFFIX) }.associate { name ->
                name.removeSuffix(SUFFIX) to assets.open("$DIR/$name").use(BitmapFactory::decodeStream).asImageBitmap()
            }
        } catch (_: IOException) {
            emptyMap()
        }

    private companion object {
        const val DIR = "thumbs"
        const val SUFFIX = ".png"
    }
}
