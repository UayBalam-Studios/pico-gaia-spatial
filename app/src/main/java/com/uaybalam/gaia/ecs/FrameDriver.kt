package com.uaybalam.gaia.ecs

import android.os.SystemClock
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.ui.foundation.dsl.registerSystem
import com.pico.spatial.ui.foundation.dsl.unregisterSystem
import com.uaybalam.gaia.domain.GardenSession

/**
 * The one per-frame driver (TECH-08). [tick] runs from [FrameSystem] on the Stage host and from a Choreographer callback
 * on the headless host, so poses, glides and notices run the same way on both. The runtime keeps one System instance per
 * scene, so [tick] works from absolute time and acts once per frame. No allocations on a normal frame. Main thread.
 */
class FrameDriver(private val session: GardenSession, private val observer: Observer?) {
    /** Per-frame work added while its owner is alive. */
    fun interface Ticker {
        fun tick(nowMs: Long)
    }

    /** Measures each tick (debug `perf_frame`). */
    fun interface Observer {
        fun onTick(durationNanos: Long, nowMs: Long)
    }

    private val tickers = arrayOfNulls<Ticker>(MAX_TICKERS)
    private var tickerCount = 0
    private var lastTickMs = Long.MIN_VALUE

    fun add(ticker: Ticker) {
        check(tickerCount < MAX_TICKERS) { "Too many tickers" }
        tickers[tickerCount++] = ticker
    }

    fun remove(ticker: Ticker) {
        val index = tickers.indexOf(ticker)
        if (index < 0) return
        for (i in index until tickerCount - 1) tickers[i] = tickers[i + 1]
        tickers[--tickerCount] = null
    }

    fun tick(frameTimeNanos: Long) {
        val nowMs = frameTimeNanos / NANOS_PER_MS
        if (lastTickMs != Long.MIN_VALUE && nowMs - lastTickMs < MIN_TICK_MS) return
        lastTickMs = nowMs
        val started = if (observer == null) 0L else java.lang.System.nanoTime()
        session.onFrame(nowMs)
        for (i in 0 until tickerCount) tickers[i]?.tick(nowMs)
        observer?.onTick(java.lang.System.nanoTime() - started, nowMs)
    }

    /** Starts the System for the Stage host. */
    fun startSystem() {
        active = this
        registerSystem<FrameSystem>()
    }

    /** Stops the System when the Stage closes. */
    fun stopSystem() {
        unregisterSystem<FrameSystem>()
        if (active === this) active = null
    }

    companion object {
        /** The driver [FrameSystem] ticks. The runtime creates Systems with no arguments, so it can't be injected. */
        var active: FrameDriver? = null
            private set

        const val NANOS_PER_MS = 1_000_000L
        private const val MIN_TICK_MS = 4L
        private const val MAX_TICKERS = 16
    }
}

/** The ECS System that ticks [FrameDriver] while the Stage is open (`registerSystem`, knowledge base 6.1). */
class FrameSystem : System() {
    override fun update(context: SceneUpdateContext) {
        FrameDriver.active?.tick(SystemClock.uptimeMillis() * FrameDriver.NANOS_PER_MS)
    }
}
