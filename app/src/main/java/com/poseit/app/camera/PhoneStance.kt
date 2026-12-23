package com.poseit.app.camera

import com.poseit.app.pose.angleDiff
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Which way up the phone is. The screen stays in portrait however it is held, so a phone lying on its side has to be
 * noticed here: its photos need turning, and people who stand sideways in the picture can't be followed.
 */
internal class PhoneStance {

    /** Quarter turns clockwise from upright, 0 to 3. */
    @Volatile
    var quarterTurns: Int = 0
        private set

    @Volatile
    private var since = 0L

    fun update(tilt: DeviceTilt, nowMillis: Long) {
        // Held flat, over somebody lying on the floor, the roll means nothing: it stays as it was.
        if (abs(tilt.pitchDegrees) > FLAT_DEG || abs(angleDiff(tilt.rollDegrees, quarterTurns * 90f)) < TURN_DEG) return
        quarterTurns = Math.floorMod((tilt.rollDegrees / 90f).roundToInt(), 4)
        since = nowMillis
    }

    /** Not upright, and not just for a moment. */
    fun isOnItsSide(nowMillis: Long): Boolean = quarterTurns != 0 && nowMillis - since >= SETTLED_MS

    fun reset() {
        quarterTurns = 0
    }

    private companion object {
        const val FLAT_DEG = 60f

        /** From upright to its side at 60 degrees, and back at 30. */
        const val TURN_DEG = 60f
        const val SETTLED_MS = 1_000L
    }
}

/** The Surface.ROTATION_* of a phone turned by [quarterTurns] clockwise from where the display has rotation [display]. */
internal fun turnedRotation(display: Int, quarterTurns: Int): Int = Math.floorMod(display - quarterTurns, 4)
