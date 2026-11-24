package com.uaybalam.gaia.data.controller

import com.uaybalam.gaia.core.garden.ControllerMap
import com.uaybalam.gaia.core.garden.PadCommand

/** The controllers' buttons in the garden (the tester's mapping, 2026-11-21). `GardenSession` starts it with the Stage. */
interface PadSource {
    /** Starts reading the controllers; false when they can't be read (outside Full Space, or no controller). */
    fun start(): Boolean

    fun stop()

    /** This frame's commands from the latest controller snapshot, through [map]. Main thread; no allocation on a quiet frame. */
    fun commands(map: ControllerMap, nowMs: Long): List<PadCommand>

    /**
     * Whether the left trigger went down more recently than the right one and is held now (or was just let go). The left trigger is
     * a modifier, so a ray press it makes on the ground or an item isn't a selection; the right controller aims. Hands and a mouse
     * never ask. False when nothing is known.
     */
    fun leftTriggerLast(): Boolean
}
