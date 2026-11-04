package com.uaybalam.gaia.domain

import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.PreviewClip
import com.uaybalam.gaia.config.PreviewMode
import com.uaybalam.gaia.config.VolumeSide
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What PlannerWindow's main area shows (D-47, R-16): `PREVIEW_MODE`, `PREVIEW_DEPTH_M` and `PREVIEW_CLIP`, which debug builds can
 * override (DBG `preview_mode`, `preview_depth`, `preview_clip`) so every combination can be checked on the emulator; and whether
 * the garden is in its own volume instead, and where that volume opens (`VOLUME_SIDE`, DBG `volume_side`). Main thread.
 */
class IndoorDisplay {
    private val _mode = MutableStateFlow(PlatformConfig.PREVIEW_MODE)
    val mode: StateFlow<PreviewMode> = _mode.asStateFlow()

    private val _depthM = MutableStateFlow(PlatformConfig.PREVIEW_DEPTH_M)

    /** How deep the diorama may be, in meters; 0 = no limit (FR-43). */
    val depthM: StateFlow<Double> = _depthM.asStateFlow()

    private val _clip = MutableStateFlow(PlatformConfig.PREVIEW_CLIP)

    /** Whether the diorama shows through a portal the main area's size. */
    val clip: StateFlow<PreviewClip> = _clip.asStateFlow()

    private val _inVolume = MutableStateFlow(false)

    /**
     * Whether the garden shows in its own volume (the Settings switch): PlannerWindow is narrow then, with no main area, and the
     * 3D preview lives in the Garden volume.
     */
    val inVolume: StateFlow<Boolean> = _inVolume.asStateFlow()

    fun setInVolume(on: Boolean) {
        _inVolume.value = on
    }

    private val _volumeSide = MutableStateFlow(PlatformConfig.VOLUME_SIDE)

    /** Which side of PlannerWindow the Garden volume opens on, read as it opens (`VOLUME_SIDE`, DBG `volume_side`). */
    val volumeSide: StateFlow<VolumeSide> = _volumeSide.asStateFlow()

    /** Null goes back to the config. */
    fun overrideVolumeSide(side: VolumeSide?) {
        _volumeSide.value = side ?: PlatformConfig.VOLUME_SIDE
    }

    /** Null goes back to the config. */
    fun overrideClip(clip: PreviewClip?) {
        _clip.value = clip ?: PlatformConfig.PREVIEW_CLIP
    }

    /** Null goes back to the config. */
    fun overrideMode(mode: PreviewMode?) {
        _mode.value = mode ?: PlatformConfig.PREVIEW_MODE
    }

    /** Null goes back to the config. */
    fun overrideDepth(depthM: Double?) {
        _depthM.value = depthM ?: PlatformConfig.PREVIEW_DEPTH_M
    }
}
