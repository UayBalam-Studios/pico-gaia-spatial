package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.ImportConfig
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.ids.IdGen
import com.uaybalam.gaia.core.plan.PlanCodec
import com.uaybalam.gaia.core.plan.PlanImport
import com.uaybalam.gaia.core.plan.PlanRead
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.files.DocumentPicker
import com.uaybalam.gaia.data.files.PickResult
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Plans pane → Import plan (FR-36): the picker, `PlanCodec` off Main, then [PlanImport]'s new plan, which [PlanLibrary] opens.
 * Types the catalog doesn't know are dropped and counted (`plan_imported id items dropped`). A file that isn't a plan this app
 * reads says "Couldn't read this file." Main thread.
 */
class PlanImports(
    private val picker: () -> DocumentPicker?,
    private val library: PlanLibrary,
    private val catalogs: CatalogSource,
    private val ids: IdGen,
    private val clock: Clock,
    private val importedName: (String) -> String,
    private val scope: CoroutineScope,
) {
    private val _failed = MutableStateFlow(false)
    private var busy = false

    /** True until the window has said the last import failed. */
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    fun available(): Boolean = picker() != null

    fun start() {
        val source = picker() ?: return
        val catalog = (catalogs.state.value as? CatalogState.Ready)?.catalog ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                when (val picked = source.pick(ImportConfig.PLAN_MIME_TYPES)) {
                    is PickResult.Picked -> {
                        val read = withContext(Dispatchers.Default) { PlanCodec.decode(picked.file.bytes.decodeToString()) }
                        if (read is PlanRead.Ok) {
                            val imported = PlanImport.of(read.plan, catalog, ids, clock.epochMs(), importedName)
                            if (library.import(imported.plan)) {
                                GaiaLog.evt("plan_imported", "id" to imported.plan.id, "items" to imported.plan.items.size, "dropped" to imported.dropped)
                            }
                        } else {
                            fail()
                        }
                    }
                    PickResult.Cancelled -> Unit
                    is PickResult.Failed -> fail()
                }
            } finally {
                busy = false
            }
        }
    }

    fun onFailureShown() {
        _failed.value = false
    }

    private fun fail() {
        GaiaLog.evt("intent_ignored", "reason" to "plan_unreadable")
        _failed.value = true
    }
}
