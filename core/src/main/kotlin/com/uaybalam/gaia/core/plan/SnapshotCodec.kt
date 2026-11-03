package com.uaybalam.gaia.core.plan

import java.time.DateTimeException
import java.time.Instant
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A saved copy of a plan's content (FR-35): the boundary, items, pins and measurements, not the site. */
data class Snapshot(val id: String, val name: String, val createdAtMs: Long, val content: PlanContent) {
    val itemCount: Int get() = content.items.size
}

/**
 * `snapshots/<snapId>.json` (DATA-04): the snapshot's id, name and time around the plan file of its content. Unknown fields
 * are ignored. Restoring takes only the content, so the live plan keeps its site.
 */
object SnapshotCodec {
    private val json = Json { ignoreUnknownKeys = true }

    /** [owner] gives the plan file's other fields; only its content is read back. */
    fun encode(snapshot: Snapshot, owner: Plan): String {
        val root =
            buildJsonObject {
                put("schema", JsonPrimitive(SCHEMA))
                put("version", JsonPrimitive(VERSION))
                put("id", JsonPrimitive(snapshot.id))
                put("name", JsonPrimitive(snapshot.name))
                put("createdAt", JsonPrimitive(Instant.ofEpochMilli(snapshot.createdAtMs).toString()))
                put("plan", PlanCodec.encodeElement(owner.withContent(snapshot.content)))
            }
        return json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), root)
    }

    /** Null when the file isn't a snapshot this app can read. */
    fun decode(text: String): Snapshot? {
        return try {
            val root = json.parseToJsonElement(text).jsonObject
            if (root["schema"]?.jsonPrimitive?.content != SCHEMA) return null
            if ((root["version"]?.jsonPrimitive?.int ?: return null) > VERSION) return null
            val id = root["id"]?.jsonPrimitive?.content ?: return null
            val name = root["name"]?.jsonPrimitive?.content ?: return null
            val createdAt = Instant.parse(root["createdAt"]?.jsonPrimitive?.content ?: return null).toEpochMilli()
            when (val read = PlanCodec.decodeElement(root["plan"] ?: return null)) {
                is PlanRead.Ok -> Snapshot(id, name, createdAt, read.plan.content)
                else -> null
            }
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        } catch (e: DateTimeException) {
            null
        }
    }

    private const val SCHEMA = "gaia.snapshot"
    private const val VERSION = 1
}
