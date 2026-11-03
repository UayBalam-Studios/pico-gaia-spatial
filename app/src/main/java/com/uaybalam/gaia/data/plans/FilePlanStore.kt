package com.uaybalam.gaia.data.plans

import com.uaybalam.gaia.core.plan.IndexCodec
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanCodec
import com.uaybalam.gaia.core.plan.PlanIndex
import com.uaybalam.gaia.core.plan.PlanIndexEntry
import com.uaybalam.gaia.core.plan.PlanRead
import com.uaybalam.gaia.core.plan.Snapshot
import com.uaybalam.gaia.core.plan.SnapshotCodec
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** What reading one plan's file found. */
sealed interface PlanFile {
    data object Missing : PlanFile

    data class Ok(val plan: Plan) : PlanFile

    /** A newer format: left alone and not opened. */
    data class TooNew(val version: Int) : PlanFile

    /** It didn't parse, and was renamed. [file] is its path under the files directory, for `plan_corrupt file`. */
    data class Corrupt(val file: String) : PlanFile
}

/** What launch found (FR-34): the plan to open, or null when there's none, and every corrupt file it renamed. */
class PlanStartup(val plan: Plan?, val index: PlanIndex, val corrupt: List<String>)

/**
 * Plans on disk (DATA-04, DATA-06): `plans/index.json`, `plans/<id>/plan.json`, `thumb.png` and `snapshots/<snapId>.json`. Each
 * write goes to a `.tmp` file, is synced, then atomically replaces the file; a corrupt file is renamed `.corrupt-<epochMs>` and
 * skipped. Blocking, so it runs on Dispatchers.IO. It uses no Android APIs, so JVM tests cover it.
 */
class FilePlanStore(private val root: () -> File) {
    private val plansDir: File get() = File(root(), PLANS_DIR)
    private val indexFile: File get() = File(plansDir, INDEX_FILE)

    private fun planFile(id: String) = File(File(plansDir, id), PLAN_FILE)

    private fun snapshotsDir(planId: String) = File(File(plansDir, planId), SNAPSHOTS_DIR)

    /** Writes [plan] and returns its size in bytes. */
    fun writePlan(plan: Plan): Int {
        val bytes = PlanCodec.encode(plan).toByteArray(Charsets.UTF_8)
        writeAtomically(planFile(plan.id), bytes)
        return bytes.size
    }

    fun writeIndex(index: PlanIndex) = writeAtomically(indexFile, IndexCodec.encode(index).toByteArray(Charsets.UTF_8))

    fun readPlan(id: String, nowEpochMs: Long): PlanFile {
        val file = planFile(id)
        if (!file.exists()) return PlanFile.Missing
        val text =
            try {
                file.readText(Charsets.UTF_8)
            } catch (e: IOException) {
                return quarantine(file, nowEpochMs)
            }
        return when (val read = PlanCodec.decode(text)) {
            is PlanRead.Ok -> if (read.plan.id == id) PlanFile.Ok(read.plan) else quarantine(file, nowEpochMs)
            is PlanRead.TooNew -> PlanFile.TooNew(read.version)
            is PlanRead.Corrupt -> quarantine(file, nowEpochMs)
        }
    }

    fun deletePlan(id: String) {
        File(plansDir, id).deleteRecursively()
    }

    /** The plan's 256 px thumbnail (DATA-04). */
    fun writeThumb(planId: String, png: ByteArray) = writeAtomically(File(File(plansDir, planId), THUMB_FILE), png)

    /** The thumbnail's bytes, or null when the plan has none yet. */
    fun readThumb(planId: String): ByteArray? {
        val file = File(File(plansDir, planId), THUMB_FILE)
        return try {
            if (file.isFile) file.readBytes() else null
        } catch (e: IOException) {
            null
        }
    }

    /** Writes [snapshot] of [owner] and returns its size in bytes (FR-35). */
    fun writeSnapshot(owner: Plan, snapshot: Snapshot): Int {
        val bytes = SnapshotCodec.encode(snapshot, owner).toByteArray(Charsets.UTF_8)
        writeAtomically(File(snapshotsDir(owner.id), snapshot.id + JSON), bytes)
        return bytes.size
    }

    /** The plan's snapshots, newest first. A file that doesn't read is renamed like a corrupt plan and left out. */
    fun readSnapshots(planId: String, nowEpochMs: Long): List<Snapshot> {
        val files = snapshotsDir(planId).listFiles { file -> file.isFile && file.name.endsWith(JSON) }.orEmpty()
        val read =
            files.mapNotNull { file ->
                val text =
                    try {
                        file.readText(Charsets.UTF_8)
                    } catch (e: IOException) {
                        null
                    }
                text?.let(SnapshotCodec::decode) ?: run {
                    quarantine(file, nowEpochMs)
                    null
                }
            }
        return read.sortedByDescending { it.createdAtMs }
    }

    fun deleteSnapshot(planId: String, snapId: String) {
        File(snapshotsDir(planId), snapId + JSON).delete()
    }

    /**
     * FR-34's order: the index's `currentId`; if it's missing or corrupt, the most recently updated valid plan; otherwise
     * nothing, and the caller creates the default. A plan folder the index doesn't list (a crash between the two writes, or a
     * lost index) joins the list here, so no plan goes missing.
     */
    fun startup(nowEpochMs: Long): PlanStartup {
        val corrupt = ArrayList<String>()
        val index = readIndex(nowEpochMs, corrupt)
        val plans = index.plans.toMutableList()
        val listed = plans.mapTo(HashSet()) { it.id }
        for (id in planFolders() - listed) {
            when (val read = readPlan(id, nowEpochMs)) {
                is PlanFile.Ok -> plans += PlanIndexEntry.of(read.plan)
                is PlanFile.Corrupt -> corrupt += read.file
                PlanFile.Missing, is PlanFile.TooNew -> Unit
            }
        }
        val order = plans.sortedWith(compareBy<PlanIndexEntry> { it.id != index.currentId }.thenByDescending { it.updatedAtMs })
        for (entry in order) {
            when (val read = readPlan(entry.id, nowEpochMs)) {
                is PlanFile.Ok -> {
                    val refreshed = plans.map { if (it.id == entry.id) PlanIndexEntry.of(read.plan) else it }
                    return PlanStartup(read.plan, PlanIndex(entry.id, refreshed, index.orphanAnchors), corrupt)
                }
                is PlanFile.Corrupt -> {
                    corrupt += read.file
                    plans.remove(entry)
                }
                PlanFile.Missing -> plans.remove(entry)
                is PlanFile.TooNew -> Unit
            }
        }
        return PlanStartup(null, PlanIndex(null, plans, index.orphanAnchors), corrupt)
    }

    private fun readIndex(nowEpochMs: Long, corrupt: MutableList<String>): PlanIndex {
        val file = indexFile
        if (!file.exists()) return PlanIndex()
        val read =
            try {
                IndexCodec.decode(file.readText(Charsets.UTF_8))
            } catch (e: IOException) {
                null
            }
        if (read != null) return read
        corrupt += (quarantine(file, nowEpochMs)).file
        return PlanIndex()
    }

    private fun planFolders(): List<String> = plansDir.listFiles { file -> file.isDirectory }?.map { it.name }.orEmpty()

    private fun quarantine(file: File, nowEpochMs: Long): PlanFile.Corrupt {
        file.renameTo(File(file.parentFile, file.name + CORRUPT_INFIX + nowEpochMs))
        return PlanFile.Corrupt(file.relativeTo(root()).path)
    }

    private fun writeAtomically(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + TMP_SUFFIX)
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        // On Linux, an atomic move is rename(2), which replaces the old file in one step.
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private companion object {
        const val PLANS_DIR = "plans"
        const val INDEX_FILE = "index.json"
        const val PLAN_FILE = "plan.json"
        const val SNAPSHOTS_DIR = "snapshots"
        const val THUMB_FILE = "thumb.png"
        const val JSON = ".json"
        const val TMP_SUFFIX = ".tmp"
        const val CORRUPT_INFIX = ".corrupt-"
    }
}
