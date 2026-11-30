package com.sigmadrive.dualcam.render

/**
 * MediaRecorder's surface input uses absolute CLOCK_MONOTONIC timestamps.
 * Android subtracts the recorder start time before muxing the video samples.
 */
internal class RecorderPresentationClock(
    private val monotonicNanos: () -> Long = System::nanoTime,
) {
    private var lastNanos = -1L

    fun reset() {
        lastNanos = -1L
    }

    fun next(): Long {
        val now = monotonicNanos()
        val next = if (lastNanos < 0L) now else maxOf(now, lastNanos + 1_000L)
        lastNanos = next
        return next
    }
}
