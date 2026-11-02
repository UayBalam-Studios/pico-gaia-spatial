package com.uaybalam.gaia.debug

import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.plan.NorthSource
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.SunMode
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.AppContainer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/**
 * The Phase 5 rows of §5.7's debug commands, plus `models miss <id>`, which acts as if that type's model had failed to load, and
 * `detect_ground on|off`, the Site panel's switch. Each goes through what its button or field would call. Main thread.
 */
class DebugSunCommands(private val app: AppContainer, private val settings: DebugSettings, private val fakeGround: FakeGroundSource) {
    private val garden get() = app.gardenSession

    fun handle(cmd: String, arg: String?) {
        when (cmd) {
            "location" -> location(arg)
            "north" -> north(arg)
            "face_north" -> garden.faceNorth()
            "sun_mode" -> garden.setSunMode(if (arg == "chosen") SunMode.CHOSEN else SunMode.NOW)
            "sun_time" -> sunTime(arg)
            "sun_date" -> sunDate(arg)
            "sun_shadows" -> garden.setSunShadows(arg == "on")
            "sun_tz" -> sunTz(arg)
            "light_mode" -> LightMode.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let(garden::setLightMode)
            "models" -> models(arg)
            "ground_mode" -> groundMode(arg)
            "detect_ground" -> app.groundSession.setDetect(arg == "on")
            "fake_floor" -> numbers(arg, FLOOR_PARTS)?.let { (x, z, w, d, y) -> fakeGround.add(x, z, w, d, y) }
            else -> GaiaLog.evt("debug_unknown", "cmd" to cmd)
        }
    }

    private fun location(arg: String?) {
        if (arg == "clear") {
            app.sessionCoordinator.apply(PlanAction.SetLocation(null))
            return
        }
        val (lat, lon) = numbers(arg, 2) ?: return
        app.sessionCoordinator.apply(PlanAction.SetLocation(GeoPoint(lat, lon)))
    }

    private fun north(arg: String?) {
        if (arg == "clear") {
            app.sessionCoordinator.apply(PlanAction.SetNorth(null, NorthSource.NONE))
            return
        }
        arg?.toDoubleOrNull()?.let { app.sessionCoordinator.apply(PlanAction.SetNorth(it, NorthSource.TYPED)) }
    }

    private fun sunTime(arg: String?) {
        val time = arg?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return
        garden.setSunMinute(time.hour * MINUTES_PER_HOUR + time.minute)
    }

    private fun sunDate(arg: String?) {
        try {
            arg?.let { garden.setSunDate(LocalDate.parse(it)) }
        } catch (_: DateTimeParseException) {
            GaiaLog.evt("debug_unknown", "cmd" to "sun_date")
        }
    }

    private fun sunTz(arg: String?) {
        settings.sunTz = arg?.takeIf { it != "off" && runCatching { ZoneId.of(it) }.isSuccess }
        app.sunSession.refresh()
    }

    private fun models(arg: String?) {
        val parts = arg?.trim()?.split(' ') ?: return
        when (parts[0]) {
            "ph" -> garden.setForcePh(true)
            "real" -> {
                garden.setForcePh(false)
                garden.setModelMissing(null)
            }
            "miss" -> parts.getOrNull(1)?.let(garden::setModelMissing)
        }
    }

    private fun groundMode(arg: String?) {
        settings.groundMode = arg
        app.groundSession.onSourceChanged()
    }

    private fun numbers(arg: String?, count: Int): List<Double>? {
        val values = arg?.trim()?.split(WHITESPACE)?.mapNotNull(String::toDoubleOrNull) ?: return null
        return values.takeIf { it.size == count }
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val FLOOR_PARTS = 5
        const val MINUTES_PER_HOUR = 60
    }
}
