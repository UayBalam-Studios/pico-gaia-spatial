package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.log.Evt

/** A reducer's answer (FR-03). [newUid] is the item a placement or duplicate created, and [newPinUid] the pin an `AddPin` did. */
class PlanResult(
    val plan: Plan,
    val events: List<Evt> = emptyList(),
    val rejection: Rejection? = null,
    val newUid: String? = null,
    val newPinUid: String? = null,
)
