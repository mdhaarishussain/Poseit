package com.poseit.app.ui.camera

import com.poseit.app.pose.match.CoachHint
import com.poseit.app.pose.match.HintKind

/**
 * Turns the hints of every camera frame into one correction at a time that people can follow.
 *
 * - A hint must be the most useful one for at least [minTopMillis] before it is shown.
 * - A shown hint stays for at least [minShowMillis], unless it or its replacement is urgent
 *   ([HintKind.PERFECT] or [HintKind.NO_PERSON]): reaching the pose or leaving the picture shows up promptly.
 * - After that it stays as long as it is still about as useful as the best one, so people finish one correction
 *   before they hear the next.
 * - Another instruction for the same limb waits [sameLimbMillis], so the words don't change while someone acts on them.
 * - A hint nobody can follow ("Step back" in a small room) makes room for the next one after [stuckMillis] and has a
 *   rest for [restMillis].
 * - Hints are identified by kind, text and figure, so an updated severity does not restart the timers.
 *
 * Not thread-safe: call from one thread (the camera pipeline).
 */
class HintStabilizer(
    private val minTopMillis: Long = 400L,
    private val minShowMillis: Long = 1500L,
    private val sameLimbMillis: Long = 4000L,
    private val stuckMillis: Long = 9000L,
    private val restMillis: Long = 5000L,
) {
    private var hasCandidate = false
    private var candidateKey: Key? = null
    private var candidateSince = 0L
    private var displayedSince = 0L
    private var resting: Key? = null
    private var restsUntil = 0L

    /** The hint currently shown, or null. */
    var displayed: CoachHint? = null
        private set

    /** Feeds all current hints, most useful first (empty = none), and returns the hint to display. */
    fun update(hints: List<CoachHint>, nowMillis: Long): CoachHint? = update(choose(hints, nowMillis), nowMillis)

    private fun choose(hints: List<CoachHint>, now: Long): CoachHint? {
        val best = hints.firstOrNull() ?: return null
        val shown = displayed
        if (best.kind.isUrgent || shown == null) return best
        // The same arm in other words ("Raise your hand", "Bend your elbow"): let people act on the first ones.
        if (now - displayedSince < sameLimbMillis && best.isAboutSameLimbAs(shown)) return shown
        if (hints.size == 1) return best
        val shownKey = shown.key()
        if (now - displayedSince >= stuckMillis && resting != shownKey) {
            resting = shownKey
            restsUntil = now + restMillis
        }
        val awake = if (now < restsUntil) hints.filter { it.key() != resting } else hints.also { resting = null }
        val top = awake.firstOrNull() ?: return best
        return awake.firstOrNull { it.key() == shownKey && it.severity >= top.severity - STAY_WITHIN } ?: top
    }

    /** Feeds the current top hint (null = no hint) and returns the hint to display. */
    fun update(top: CoachHint?, nowMillis: Long): CoachHint? {
        val key = top?.key()
        if (!hasCandidate || key != candidateKey) {
            hasCandidate = true
            candidateKey = key
            candidateSince = nowMillis
        }
        val shown = displayed
        if (key == shown?.key()) {
            // Same hint as on screen: keep its timers, refresh its contents (severity, speech).
            displayed = top
            return displayed
        }
        if (nowMillis - candidateSince < minTopMillis) return shown

        val canReplace = shown == null ||
            nowMillis - displayedSince >= minShowMillis ||
            shown.kind.isUrgent ||
            top?.kind?.isUrgent == true
        if (canReplace) {
            displayed = top
            displayedSince = nowMillis
        }
        return displayed
    }

    fun reset() {
        hasCandidate = false
        candidateKey = null
        candidateSince = 0L
        displayed = null
        displayedSince = 0L
        resting = null
        restsUntil = 0L
    }

    private data class Key(val kind: HintKind, val text: String, val figureIndex: Int?)

    private fun CoachHint.key() = Key(kind, text, figureIndex)

    private fun CoachHint.isAboutSameLimbAs(other: CoachHint) = part != null && part == other.part && figureIndex == other.figureIndex

    private val HintKind.isUrgent: Boolean get() = this == HintKind.PERFECT || this == HintKind.NO_PERSON

    private companion object {
        /** A shown hint is kept while its severity is at most this much below the best one's. */
        const val STAY_WITHIN = 0.25f
    }
}
