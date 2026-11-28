package com.uaybalam.gaia.debug

import android.view.Choreographer
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.ecs.FrameDriver

/**
 * The debug garden host (D-33): the same session, no entities and no Stage. FrameDriver ticks from a Choreographer frame
 * callback on Main, so poses, glides, notices and timers keep running, and emulator checks that need steady frames can
 * run here. Main thread.
 */
class HeadlessGardenHost(private val frameDriver: () -> FrameDriver) : GardenHost {
    override val kind = "headless"

    private var running = false
    private val callback =
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!running) return
                frameDriver().tick(frameTimeNanos)
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

    override fun open(session: GardenSession, onFailed: (String) -> Unit) {
        session.onGardenShown()
        running = true
        Choreographer.getInstance().postFrameCallback(callback)
        session.onSceneReady(tris = 0, items = 0)
    }

    override fun close(session: GardenSession) {
        running = false
        session.onGardenGone()
    }

    override fun minimizeWindow(): Boolean = false

    override fun restoreWindow(): Boolean = false

    /** No windows to close on the headless host: it only logs, so a check sees the path ran. */
    override fun closeApp() {
        com.uaybalam.gaia.log.GaiaLog.evt("app_closed", "volume" to false, "planner" to false, "host" to kind)
    }
}
