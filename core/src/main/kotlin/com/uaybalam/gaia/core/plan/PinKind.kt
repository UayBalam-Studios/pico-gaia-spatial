package com.uaybalam.gaia.core.plan

/** What a pin marks (FR-23). [defaultLabel] is what a new pin is called until it's renamed. */
enum class PinKind(val defaultLabel: String) {
    WATER("Water spigot"),
    POWER("Power outlet"),
    TREE("Tree"),
    UTILITY("Utility line"),
    GATE("Gate"),
    OTHER("Pin"),
}
