package com.uaybalam.gaia.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import com.pico.spatial.ui.design.ButtonColors
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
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

    /** A round IconButton on white 8%, or white 22% when it's on. */
    @Composable
    fun roundIcon(selected: Boolean = false): ButtonColors =
        IconButtonDefaults.iconButtonColors(
            containerColor = if (selected) VisualConfig.selectedButton else VisualConfig.secondaryButton,
            contentColor = PicoTheme.colorScheme.labelPrimary,
        )
}
