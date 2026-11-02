package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.config.SunConfig
import com.uaybalam.gaia.core.garden.ShadowMath
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.SunMode
import com.uaybalam.gaia.core.plan.SunSettings
import com.uaybalam.gaia.core.sun.SolarPosition
import com.uaybalam.gaia.core.sun.SunAngles
import com.uaybalam.gaia.core.sun.SunClock
import com.uaybalam.gaia.core.sun.SunDirection
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.log.GaiaLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The sun at the shown instant (FR-27): [angles] with a location, [planDir] with a location and north too, and [date] and
 * [minuteOfDay] for the Sun panel's controls. [shadows] is FR-28's whole condition.
 */
data class SunState(
    val angles: SunAngles? = null,
    val planDir: Vec3? = null,
    val date: LocalDate? = null,
    val minuteOfDay: Int = 0,
    val shadows: Boolean = false,
) {
    /** Whether the garden's light follows the sun; otherwise it uses the fixed direction (FR-28). */
    val lightsFromSun: Boolean get() = planDir != null && (angles?.elevationDeg ?: 0.0) > 0.0
}

/**
 * Works out the sun whenever the plan's sun settings, location or north change, and every minute in NOW mode while the garden's
 * frames run (FR-27). App-scoped, so DBG commands and the Plot pane reach it. The zone is a function so DBG `sun_tz` can
 * override the device's (D-42). Main thread.
 */
class SunSession(
    private val plans: PlanSession,
    private val clock: Clock,
    scope: CoroutineScope,
    private val zone: () -> ZoneId,
) : FrameDriver.Ticker {
    private data class Input(val sun: SunSettings, val location: GeoPoint?, val north: Double?)

    private val _state = MutableStateFlow(SunState())
    val state: StateFlow<SunState> = _state.asStateFlow()

    private var lastRefreshMs = NOT_SET

    init {
        scope.launch {
            plans.state
                .map { Input(it.plan.sun, it.plan.plot.location, it.plan.plot.northBearingDeg) }
                .distinctUntilChanged()
                .collect { refresh() }
        }
    }

    /** The zone's offset now, for the Plot pane's D-42 note. */
    fun zoneOffsetSeconds(): Int = zone().rules.getOffset(Instant.ofEpochMilli(clock.epochMs())).totalSeconds

    /** NOW mode's minute (FR-27). Allocates nothing unless the minute is up. */
    override fun tick(nowMs: Long) {
        if (plans.state.value.plan.sun.mode != SunMode.NOW) return
        if (lastRefreshMs != NOT_SET && nowMs - lastRefreshMs < SunConfig.NOW_REFRESH_S * MS_PER_S) return
        lastRefreshMs = nowMs
        if (plans.state.value.plan.plot.location != null) refresh()
    }

    /** Works the sun out now, and logs it if there's one to log (`sun_updated`). */
    fun refresh() {
        val plan = plans.state.value.plan
        val sun = plan.sun
        val now = clock.epochMs()
        val where = zone()
        val minute = SunClock.minuteOfDay(sun, now, where)
        val date = SunClock.chosenDate(sun, now, where)
        val location = plan.plot.location
        if (location == null) {
            _state.value = SunState(date = date, minuteOfDay = minute)
            return
        }
        val angles = SolarPosition.at(location.lat, location.lon, SunClock.instantMs(sun, now, where))
        val dir = plan.plot.northBearingDeg?.let { SunDirection.inPlan(angles, it) }
        GaiaLog.evt(
            "sun_updated",
            "mode" to sun.mode,
            "az" to North.text(angles.azimuthDeg),
            "el" to North.text(angles.elevationDeg),
            "minute" to minute,
        )
        _state.value =
            SunState(
                angles = angles,
                planDir = dir,
                date = date,
                minuteOfDay = minute,
                shadows = sun.shadows && dir != null && ShadowMath.shows(angles.elevationDeg),
            )
    }

    private companion object {
        const val NOT_SET = Long.MIN_VALUE
        const val MS_PER_S = 1000L
    }
}
