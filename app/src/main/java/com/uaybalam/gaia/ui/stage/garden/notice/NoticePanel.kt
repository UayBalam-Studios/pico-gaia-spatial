package com.uaybalam.gaia.ui.stage.garden.notice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.domain.NoticeKey
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The notice plate (UI-22): bold white text on a dark plate. PicoTheme's `labelPrimary` follows the system glass, which is light
 * on PICO OS 6, so it came out dark on this fixed plate. NoticePlacer positions and hides its entity.
 */
@Composable
fun NoticePanel(viewModel: GardenViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val key = state.notice ?: return
    Row(
        modifier =
            modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(UiConfig.NOTICE_CORNER))
                .background(VisualConfig.noticeFill)
                .padding(UiConfig.NOTICE_PADDING),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = noticeString(key, state.breakMinutes),
            color = VisualConfig.noticeText,
            style = GaiaType.body,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** A notice's words (UI-22). */
@Composable
fun noticeString(key: NoticeKey, breakMinutes: Int?): String =
    if (key == NoticeKey.BREAK) {
        stringResource(R.string.break_reminder, breakMinutes ?: SafetyConfig.BREAK_DEFAULT_MIN)
    } else {
        stringResource(noticeText(key))
    }

/** The text of each notice (UI-22). The break reminder's has a number, so [noticeString] fills it in. */
private fun noticeText(key: NoticeKey): Int =
    when (key) {
        NoticeKey.BREAK -> R.string.break_reminder
        NoticeKey.TOO_FAR -> R.string.notice_too_far
        NoticeKey.WALK_CLOSER -> R.string.notice_walk_closer
        NoticeKey.AIM_CLOSER -> R.string.notice_aim_closer
        NoticeKey.TRACKING -> R.string.notice_tracking
        NoticeKey.LIMIT -> R.string.notice_limit
        NoticeKey.MARKERS_CLOSE -> R.string.notice_markers_close
        NoticeKey.MARKERS_FAR -> R.string.notice_markers_far
        NoticeKey.MARKERS_SHORT -> R.string.notice_markers_short
        NoticeKey.MARKERS_OFF -> R.string.notice_markers_off
        NoticeKey.CORNERS_OFF -> R.string.notice_corners_off
        NoticeKey.MARKERS_RETRY -> R.string.notice_markers_retry
        NoticeKey.CORNERS_RETRY -> R.string.notice_corners_retry
        NoticeKey.PLAN_HIDDEN -> R.string.notice_plan_hidden
        NoticeKey.TAP_TO_MOVE -> R.string.notice_tap_to_move
        NoticeKey.MAX_ITEMS -> R.string.notice_max_items
        NoticeKey.HEAD_TRACKING -> R.string.notice_head_tracking
        NoticeKey.CONTROLLER -> R.string.notice_controller
        NoticeKey.DOCK_UNPINNED -> R.string.notice_dock_unpinned
        NoticeKey.PINS_MAX -> R.string.pin_max
        NoticeKey.MEASURES_MAX -> R.string.measure_max
        NoticeKey.BOUNDARY_CROSS -> R.string.err_cross
        NoticeKey.BOUNDARY_SMALL -> R.string.err_small
        NoticeKey.BOUNDARY_LARGE -> R.string.err_large
        NoticeKey.BOUNDARY_FEW -> R.string.err_few
        NoticeKey.BOUNDARY_MANY -> R.string.err_many
    }
