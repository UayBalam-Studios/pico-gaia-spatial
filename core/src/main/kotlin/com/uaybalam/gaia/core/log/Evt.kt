package com.uaybalam.gaia.core.log

/** An event a pure reducer hands to `:app` to log (TECH-02). */
class Evt(val name: String, vararg kv: Pair<String, Any?>) {
    val fields: List<Pair<String, Any?>> = kv.toList()

    operator fun get(key: String): Any? = fields.firstOrNull { it.first == key }?.second

    override fun toString(): String = EvtFormat.format(name, *fields.toTypedArray())
}
