package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.config.SaveConfig
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.ids.IdGen
import com.uaybalam.gaia.core.plan.OrphanAnchor
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanIndex
import com.uaybalam.gaia.core.plan.PlanIndexEntry
import com.uaybalam.gaia.core.plan.PlanNaming
import com.uaybalam.gaia.core.plan.Site
import com.uaybalam.gaia.data.plans.FilePlanStore
import com.uaybalam.gaia.data.plans.PlanFile
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The words plans are named with, from strings.xml (FR-35). */
class PlanNames(val first: () -> String, val numbered: (Int) -> String, val copied: (String) -> String)

/**
 * The saved plans (FR-34, FR-35): which plan is open at launch, and New, Rename, Duplicate, Delete and Open. A change that swaps
 * the open plan closes the Stage first (`stage_closed reason=plan`) and saves the old plan before it acts. One action runs at a
 * time. Main thread; the disk work runs on Dispatchers.IO.
 */
class PlanLibrary(
    private val store: FilePlanStore,
    private val plans: PlanSession,
    private val coordinator: SessionCoordinator,
    private val settings: SettingsSession,
    private val ids: IdGen,
    private val clock: Clock,
    private val names: PlanNames,
    private val scope: CoroutineScope,
    private val closeGarden: suspend () -> Unit,
    private val removeAnchors: suspend (List<OrphanAnchor>) -> List<OrphanAnchor>,
) {
    private val actions = Mutex()
    private val files = Mutex()
    private val _index = MutableStateFlow(PlanIndex())

    /** The plan list the Plans pane shows. */
    val index: StateFlow<PlanIndex> = _index.asStateFlow()

    /** Set right after construction: it needs this library to write through. */
    lateinit var saver: AutoSaver

    /** Opens the plan FR-34 says to, or creates the default one. Runs once, off the launch path. */
    suspend fun restore() {
        settings.load()
        val started = clock.elapsedMs()
        val startup = withContext(Dispatchers.IO) { store.startup(clock.epochMs()) }
        startup.corrupt.forEach { GaiaLog.evt("plan_corrupt", "file" to it) }
        _index.value = startup.index
        val plan = startup.plan
        if (plan != null) {
            show(plan)
            GaiaLog.evt("plan_loaded", "id" to plan.id, "items" to plan.items.size, "ms" to clock.elapsedMs() - started)
        } else {
            val created = newPlan(names.first())
            adopt(created)
            GaiaLog.evt("plan_created", "id" to created.id)
        }
        saver.start()
    }

    /** Writes [plan] and its index entry, for [AutoSaver]. Returns the plan file's size. */
    suspend fun persist(plan: Plan): Int {
        val next = _index.value.withEntry(plan)
        _index.value = next
        return write(plan, next)
    }

    /** New plan: "Plan N" (FR-35). */
    fun create() =
        change {
            val name = PlanNaming.newPlan(_index.value.plans.map { it.name }, names.numbered)
            val plan = newPlan(name)
            adopt(plan)
            GaiaLog.evt("plan_created", "id" to plan.id)
        }

    /** Duplicate: "<name> copy", new ids, and markers without anchors, so the copy re-aligns by pinching (FR-35). */
    fun duplicate() =
        change {
            val source = plans.state.value.plan
            val now = clock.epochMs()
            val copy =
                source.copy(
                    id = ids.planId(),
                    name = PlanNaming.copy(source.name, names.copied),
                    createdAtMs = now,
                    updatedAtMs = now,
                    items = source.items.map { it.copy(uid = ids.itemUid()) },
                    pins = source.pins.map { it.copy(uid = ids.pinUid()) },
                    site = Site(source.site.markers.map { it.copy(anchorId = null) }),
                )
            adopt(copy)
            GaiaLog.evt("plan_duplicated", "src" to source.id, "id" to copy.id)
        }

    /** A plan made elsewhere (DBG `fixture_plan`) becomes a new plan under a new id, and the open one; [logOpened] also says so. */
    fun addPlan(plan: Plan, logOpened: Boolean = false) =
        change {
            val now = clock.epochMs()
            val added = plan.copy(id = ids.planId(), createdAtMs = now, updatedAtMs = now)
            adopt(added)
            GaiaLog.evt("plan_created", "id" to added.id)
            if (logOpened) GaiaLog.evt("plan_opened", "id" to added.id)
        }

    /**
     * An imported plan (FR-36), opened as it is under the id `PlanImport` gave it; returns once it's the open plan. False when
     * there's no room for another plan.
     */
    suspend fun import(plan: Plan): Boolean =
        actions.withLock {
            if (_index.value.plans.size >= SaveConfig.MAX_PLANS) {
                GaiaLog.evt("intent_ignored", "reason" to "max_plans")
                return@withLock false
            }
            closeGarden()
            saver.flush()
            adopt(plan)
            GaiaLog.evt("plan_created", "id" to plan.id)
            GaiaLog.evt("plan_opened", "id" to plan.id)
            true
        }

    /** Rename: 1–40 characters after trimming, on the open plan. An invalid name changes nothing. */
    fun rename(name: String) {
        val plan = plans.state.value.plan
        val cleaned = PlanNaming.cleaned(name) ?: return
        if (cleaned == plan.name) return
        if (coordinator.apply(PlanAction.Rename(cleaned)).rejection == null) GaiaLog.evt("plan_renamed", "id" to plan.id)
    }

    fun open(id: String) =
        change(needsRoom = false) {
            if (id == plans.state.value.plan.id) return@change
            val started = clock.elapsedMs()
            when (val read = readOffMain(id)) {
                is PlanFile.Ok -> {
                    _index.value = _index.value.copy(currentId = id).withEntry(read.plan)
                    show(read.plan)
                    GaiaLog.evt("plan_opened", "id" to id)
                    GaiaLog.evt("plan_loaded", "id" to id, "items" to read.plan.items.size, "ms" to clock.elapsedMs() - started)
                    writeIndex()
                }
                is PlanFile.Corrupt -> {
                    GaiaLog.evt("plan_corrupt", "file" to read.file)
                    forget(id)
                }
                PlanFile.Missing -> forget(id)
                is PlanFile.TooNew -> GaiaLog.evt("intent_ignored", "reason" to "plan_too_new")
            }
        }

    /** Delete: with it goes its anchors, and deleting the only plan creates a new default one (FR-35). */
    fun delete(id: String) =
        change(needsRoom = false) {
            val current = plans.state.value.plan
            val markers =
                if (id == current.id) {
                    current.site.markers
                } else {
                    (readOffMain(id) as? PlanFile.Ok)?.plan?.site?.markers.orEmpty()
                }
            val anchors = markers.mapNotNull { marker -> marker.anchorId?.let { OrphanAnchor(marker.id, it) } }
            _index.value = _index.value.copy(plans = _index.value.plans.filterNot { it.id == id })
            onFiles { store.deletePlan(id) }
            GaiaLog.evt("plan_deleted", "id" to id)
            if (id == current.id) openNext()
            val failed = removeAnchors(anchors)
            _index.value = _index.value.copy(orphanAnchors = _index.value.orphanAnchors + failed)
            writeIndex()
        }

    /** Remembers anchors that couldn't be removed, for the next visit. */
    suspend fun addOrphans(orphans: List<OrphanAnchor>) {
        _index.value = _index.value.copy(orphanAnchors = _index.value.orphanAnchors + orphans)
        writeIndex()
    }

    /** Anchor calls need Full Space, so a garden visit tries the deleted plans' anchors again. */
    fun retryOrphans() {
        scope.launch {
            actions.withLock {
                val orphans = _index.value.orphanAnchors
                if (orphans.isEmpty()) return@withLock
                val failed = removeAnchors(orphans)
                if (failed == orphans) return@withLock
                _index.value = _index.value.copy(orphanAnchors = failed)
                writeIndex()
            }
        }
    }

    private fun change(needsRoom: Boolean = true, action: suspend () -> Unit) {
        scope.launch {
            actions.withLock {
                if (needsRoom && _index.value.plans.size >= SaveConfig.MAX_PLANS) {
                    GaiaLog.evt("intent_ignored", "reason" to "max_plans")
                    return@withLock
                }
                closeGarden()
                saver.flush()
                action()
            }
        }
    }

    private suspend fun openNext() {
        val startup = onFiles { store.startup(clock.epochMs()) }
        startup.corrupt.forEach { GaiaLog.evt("plan_corrupt", "file" to it) }
        _index.value = startup.index.copy(orphanAnchors = _index.value.orphanAnchors)
        val next = startup.plan
        if (next != null) {
            show(next)
            GaiaLog.evt("plan_opened", "id" to next.id)
        } else {
            val created = newPlan(names.first())
            adopt(created)
            GaiaLog.evt("plan_created", "id" to created.id)
        }
    }

    /** Puts [plan] in the session and remembers that it matches what's on disk, unless Settings changed its units or region. */
    private fun show(plan: Plan) {
        coordinator.replacePlan(plan)
        val shown = plans.state.value.plan
        if (shown == plan) saver.markSaved(shown)
    }

    /** A plan that isn't on disk yet: it opens now, and its file and index entry are written at once. */
    private suspend fun adopt(plan: Plan) {
        val next = _index.value.copy(currentId = plan.id).withEntry(plan)
        _index.value = next
        coordinator.replacePlan(plan)
        val shown = plans.state.value.plan
        saver.markSaved(shown)
        write(shown, next)
    }

    private fun newPlan(name: String): Plan {
        val now = clock.epochMs()
        val current = settings.state.value
        return Plan(id = ids.planId(), name = name, createdAtMs = now, updatedAtMs = now, units = current.units, region = current.region)
    }

    private suspend fun forget(id: String) {
        _index.value = _index.value.copy(plans = _index.value.plans.filterNot { it.id == id })
        writeIndex()
    }

    private suspend fun readOffMain(id: String): PlanFile = onFiles { store.readPlan(id, clock.epochMs()) }

    private suspend fun writeIndex() {
        val index = _index.value
        onFiles { store.writeIndex(index) }
    }

    private suspend fun write(plan: Plan, index: PlanIndex): Int =
        onFiles {
            val bytes = store.writePlan(plan)
            store.writeIndex(index)
            bytes
        }

    /** One file operation at a time, and a started write always finishes. */
    private suspend fun <T> onFiles(block: () -> T): T =
        files.withLock { withContext(NonCancellable + Dispatchers.IO) { block() } }

    private fun PlanIndex.withEntry(plan: Plan): PlanIndex {
        val entry = PlanIndexEntry.of(plan)
        val replaced = plans.any { it.id == plan.id }
        return copy(
            currentId = currentId ?: plan.id,
            plans = if (replaced) plans.map { if (it.id == plan.id) entry else it } else plans + entry,
        )
    }
}
