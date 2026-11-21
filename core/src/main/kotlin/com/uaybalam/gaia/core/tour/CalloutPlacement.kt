package com.uaybalam.gaia.core.tour

/** A rectangle in the overlay's own units (dp or px), y down. */
data class Rect2(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    val width: Double get() = right - left

    val height: Double get() = bottom - top

    val centerX: Double get() = (left + right) / 2

    val centerY: Double get() = (top + bottom) / 2

    /** Grown by [by] on every side. */
    fun inflate(by: Double): Rect2 = Rect2(left - by, top - by, right + by, bottom + by)
}

/** Which side of its target a callout sits on; CENTER is the middle of the overlay. */
enum class CalloutSide { BELOW, ABOVE, RIGHT, LEFT, CENTER }

/** Where a callout's top-left corner goes, and the side it took. */
data class CalloutPlace(val x: Double, val y: Double, val side: CalloutSide)

/**
 * Places a step's card beside its target without covering it: the first of the target's preferred sides with room for the card,
 * else any side with room, else the middle. Along the other axis it centers on the target, kept [margin] inside the overlay. Pure.
 */
object CalloutPlacement {
    fun place(
        width: Double,
        height: Double,
        overlayWidth: Double,
        overlayHeight: Double,
        target: Rect2?,
        prefer: List<CalloutSide>,
        gap: Double,
        margin: Double,
    ): CalloutPlace {
        val middle = CalloutPlace((overlayWidth - width) / 2, (overlayHeight - height) / 2, CalloutSide.CENTER)
        if (target == null) return middle
        val order = prefer + SIDES.filterNot { it in prefer }
        val side = order.firstOrNull { room(it, target, overlayWidth, overlayHeight, gap, margin) >= extent(it, width, height) } ?: return middle
        val x =
            when (side) {
                CalloutSide.RIGHT -> target.right + gap
                CalloutSide.LEFT -> target.left - gap - width
                else -> clamp(target.centerX - width / 2, margin, overlayWidth - margin - width)
            }
        val y =
            when (side) {
                CalloutSide.BELOW -> target.bottom + gap
                CalloutSide.ABOVE -> target.top - gap - height
                else -> clamp(target.centerY - height / 2, margin, overlayHeight - margin - height)
            }
        return CalloutPlace(x, y, side)
    }

    /** The sides each target's card tries first: below the header's and top bar's buttons, beside the columns. */
    fun preferred(target: TourTarget): List<CalloutSide> =
        when (target) {
            TourTarget.FOOTER -> listOf(CalloutSide.ABOVE)
            TourTarget.MAIN_AREA -> listOf(CalloutSide.RIGHT)
            TourTarget.INSPECTOR, TourTarget.DOCK_MAP -> listOf(CalloutSide.LEFT)
            TourTarget.DOCK_CONTENT -> listOf(CalloutSide.RIGHT, CalloutSide.LEFT)
            TourTarget.RAIL_ADD,
            TourTarget.RAIL_SELECT,
            TourTarget.RAIL_MEASURE,
            TourTarget.RAIL_BOUNDARY,
            TourTarget.RAIL_PINS,
            TourTarget.RAIL_SUN,
            TourTarget.RAIL_SITE,
            -> listOf(CalloutSide.RIGHT)
            else -> listOf(CalloutSide.BELOW, CalloutSide.ABOVE)
        }

    private val SIDES = listOf(CalloutSide.BELOW, CalloutSide.ABOVE, CalloutSide.RIGHT, CalloutSide.LEFT)

    private fun room(side: CalloutSide, t: Rect2, w: Double, h: Double, gap: Double, margin: Double): Double =
        when (side) {
            CalloutSide.BELOW -> h - margin - t.bottom - gap
            CalloutSide.ABOVE -> t.top - gap - margin
            CalloutSide.RIGHT -> w - margin - t.right - gap
            CalloutSide.LEFT -> t.left - gap - margin
            CalloutSide.CENTER -> 0.0
        }

    private fun extent(side: CalloutSide, width: Double, height: Double): Double =
        if (side == CalloutSide.BELOW || side == CalloutSide.ABOVE) height else width

    /** Kept inside [lo, hi]; when the card is larger than the room, at [lo]. */
    private fun clamp(v: Double, lo: Double, hi: Double): Double = if (hi < lo) lo else v.coerceIn(lo, hi)
}
