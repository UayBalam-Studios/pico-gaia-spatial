package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.config.SaveConfig

/** Plan names (FR-35). The words come from strings.xml, so they're passed in. Pure. */
object PlanNaming {
    /** A valid name: trimmed, 1–40 characters. Null otherwise. */
    fun cleaned(name: String): String? = name.trim().takeIf { it.length in 1..SaveConfig.MAX_NAME_CHARS }

    /** "Plan N" with the smallest unused N ≥ 2. [numbered] is `plan_base_name`. */
    fun newPlan(existing: Collection<String>, numbered: (Int) -> String): String {
        var n = FIRST_NUMBER
        while (numbered(n) in existing) n++
        return numbered(n)
    }

    /** "<name> copy", shortening the name when the result wouldn't fit. [copied] is `plan_copy_name`. */
    fun copy(source: String, copied: (String) -> String): String {
        val overflow = copied(source).length - SaveConfig.MAX_NAME_CHARS
        return if (overflow <= 0) copied(source) else copied(source.dropLast(overflow).trimEnd())
    }

    private const val FIRST_NUMBER = 2
}
