package com.uaybalam.gaia.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import com.pico.spatial.ui.design.ButtonColors
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SwitchColors
import com.pico.spatial.ui.design.SwitchDefaults
import com.uaybalam.gaia.config.VisualConfig

/** Button colors and shape from the mockups (UI-23). */
object GaiaButtons {
    /** The mockups' pill; the SDK's default Button corners are square. */
    val pill: Shape = CircleShape

    @Composable
    fun primary(): ButtonColors =
        ButtonDefaults.buttonColors(
            containerColor = VisualConfig.primaryFill,
            contentColor = VisualConfig.onPrimaryFill,
        )

    @Composable
    fun secondary(): ButtonColors =
        ButtonDefaults.buttonColors(
            containerColor = PicoTheme.colorScheme.fillSecondary,
            contentColor = PicoTheme.colorScheme.labelPrimary,
        )

    /** The dock's full-width rows: white 10%. */
    @Composable
    fun row(): ButtonColors =
        ButtonDefaults.buttonColors(
            containerColor = VisualConfig.buyRowFill,
            contentColor = PicoTheme.colorScheme.labelPrimary,
        )

    /** The dock's Delete: its error tint (UI-23). */
    @Composable
    fun dangerIcon(): ButtonColors =
        IconButtonDefaults.iconButtonColors(containerColor = VisualConfig.deleteFill, contentColor = VisualConfig.deleteIcon)

    /**
     * The item picker's Remove (2026-11-27, headset feedback: the tinted Delete wasn't noticeable enough there): solid red with a
     * white icon, like Clear all items.
     */
    @Composable
    fun dangerIconSolid(): ButtonColors =
        IconButtonDefaults.iconButtonColors(containerColor = VisualConfig.dangerFill, contentColor = VisualConfig.onDangerFill)

    /** The nudge pad's arrows: white 10%. */
    @Composable
    fun nudgeIcon(): ButtonColors =
        IconButtonDefaults.iconButtonColors(
            containerColor = VisualConfig.nudgeFill,
            contentColor = PicoTheme.colorScheme.labelPrimary,
        )

    /** Clear all items and pins: solid red with white text, to stand out. */
    @Composable
    fun danger(): ButtonColors =
        ButtonDefaults.buttonColors(containerColor = VisualConfig.dangerFill, contentColor = VisualConfig.onDangerFill)

    /** The Plans pane's Delete: its error tint (UI-23). */
    @Composable
    fun dangerRow(): ButtonColors =
        ButtonDefaults.buttonColors(containerColor = VisualConfig.paneDangerFill, contentColor = VisualConfig.deleteIcon)

    /** A header button: white 8%, or white 26% while its pane is open (UI-02). */
    @Composable
    fun headerIcon(selected: Boolean): ButtonColors =
        IconButtonDefaults.iconButtonColors(
            containerColor = if (selected) VisualConfig.headerSelected else VisualConfig.secondaryButton,
            contentColor = PicoTheme.colorScheme.labelPrimary,
        )

    /** The main area's toolbar buttons (UI-11): white 10%, or the header's selected tint when on. */
    @Composable
    fun barIcon(selected: Boolean): ButtonColors =
        IconButtonDefaults.iconButtonColors(
            containerColor = if (selected) VisualConfig.headerSelected else VisualConfig.previewBarButton,
            contentColor = VisualConfig.white,
        )

    /** A button on the main area's dark plates (UI-11): white 10% with white text, like the toolbar's. */
    @Composable
    fun onPlate(): ButtonColors =
        ButtonDefaults.buttonColors(containerColor = VisualConfig.previewBarButton, contentColor = VisualConfig.white)

    /** Switches are green when on (UI-23). */
    @Composable
    fun switchColors(): SwitchColors = SwitchDefaults.switchColors(checkedTrackColor = VisualConfig.switchOn)

    /** A round IconButton on white 8%, or white 22% when it's on. */
    @Composable
    fun roundIcon(selected: Boolean = false): ButtonColors =
        IconButtonDefaults.iconButtonColors(
            containerColor = if (selected) VisualConfig.selectedButton else VisualConfig.secondaryButton,
            contentColor = PicoTheme.colorScheme.labelPrimary,
        )
}
