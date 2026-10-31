package com.uaybalam.gaia.core.plan

/** Why a reducer refused an action (FR-03). The plan stays as it was. */
enum class Rejection {
    MAX_ITEMS,
    OUT_OF_RANGE,
    UNKNOWN_TYPE,
    NOT_FOUND,
    DY_RANGE,
    NO_BOUNDARY,
    BOUNDARY_SELF_INTERSECTS,
    BOUNDARY_TOO_SMALL,
    BOUNDARY_TOO_LARGE,
    BOUNDARY_TOO_FEW,
    BOUNDARY_TOO_MANY,
    MAX_MEASUREMENTS,
    MAX_PINS,
    MARKERS_TOO_CLOSE,
    MARKERS_TOO_FAR,
    NAME_INVALID,
    LABEL_INVALID,
}
