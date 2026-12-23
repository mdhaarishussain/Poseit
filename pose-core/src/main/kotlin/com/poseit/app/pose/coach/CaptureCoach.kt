package com.poseit.app.pose.coach

import com.poseit.app.pose.match.MatchThresholds

/**
 * Settings for hands-free capture.
 * @param autoCapture take the photo automatically when the pose matches
 * @param threshold match score (0..1) that counts as "matched" and starts the hold
 * @param holdMillis how long the pose has to be held before the countdown starts, seen in at least two answers of the detector
 * @param countdownSeconds countdown length (0 = capture immediately after the hold)
 * @param cooldownMillis pause after a capture before auto-capture can trigger again
 * @param holdMargin once the hold has started, the score may be this much below the threshold: nobody stands perfectly
 *   still, and landmarks tremble
 * @param holdGraceMillis a deeper dip during the hold is forgiven when it is shorter than this
 * @param abortMargin an AUTO countdown is cancelled only when the score stays below threshold - abortMargin for
 *   [abortGraceMillis]: the pose has clearly been given up (the manual self-timer is never cancelled)
 */
data class CoachSettings(
    val autoCapture: Boolean = true,
    val threshold: Float = MatchThresholds.NORMAL,
    val holdMillis: Long = 700L,
    val countdownSeconds: Int = 3,
    val cooldownMillis: Long = 2500L,
    val holdMargin: Float = 0.08f,
    val holdGraceMillis: Long = 250L,
    val abortMargin: Float = 0.2f,
    val abortGraceMillis: Long = 500L,
)

sealed interface CaptureState {
    /** Waiting for a match. */
    data object Idle : CaptureState

    /** The pose matches and is being held; [progress] 0..1 until the countdown starts. */
    data class Holding(val progress: Float) : CaptureState

    /**
     * Counting down. [secondsLeft] is what to display (3, 2, 1). [manual] = started by the self-timer / photoshoot
     * button. [shot] is the 1-based number of the photo being counted down to, [totalShots] the session size
     * (1 for a plain timer or auto-capture, 0 = unlimited photoshoot until [CaptureCoach.cancel]).
     */
    data class Countdown(
        val secondsLeft: Int,
        val progress: Float,
        val manual: Boolean,
        val shot: Int = 1,
        val totalShots: Int = 1,
    ) : CaptureState

    /** Emitted for exactly one update: the app must take the photo now and then call [CaptureCoach.onCaptured]. */
    data object Capture : CaptureState

    /** Recently captured; auto-capture paused. */
    data class Cooldown(val progress: Float) : CaptureState
}

/**
 * Pure, clock-driven state machine for auto-capture and the self-timer. Call [update] for every analysed frame
 * (or on a ~30 Hz ticker) with the latest match score.
 *
 * Timelines:
 * - AUTO: Idle -> Holding (from the first score >= threshold; small or short dips don't end it) -> Countdown
 *   -> Capture (exactly once) -> Cooldown(0f) until [onCaptured] -> Cooldown(progress) for cooldownMillis -> Idle. The auto
 *   countdown is aborted (back to Idle) only when the pose is clearly given up; with countdownSeconds = 0 the hold
 *   goes straight to Capture. After a photo, and after one that failed, the person has to leave the pose once before the
 *   next automatic one.
 * - MANUAL ([startTimer]): Countdown(manual) -> Capture -> [onCaptured] -> next interval Countdown (shot + 1) while
 *   shots remain (0 = unlimited) -> Cooldown when the session is over. The score is ignored and never aborts it. A photo that
 *   failed is taken again; two failures in a row end the session.
 *
 * Not thread-safe: drive it from one thread.
 */
class CaptureCoach(settings: CoachSettings = CoachSettings()) {

    var settings: CoachSettings = settings

    private enum class Phase { IDLE, HOLDING, COUNTDOWN, AWAITING_CAPTURE, COOLDOWN }

    private var phase = Phase.IDLE
    private var current: CaptureState = CaptureState.Idle

    private var holdStartMs = 0L
    private var countdownStartMs = 0L
    private var countdownMs = 0L
    private var countdownManual = false
    private var cooldownStartMs = 0L

    /** Since when the score has been too low for the hold or the countdown, or [NEVER]. */
    private var lowSinceMs = NEVER

    /** Answers of the detector that agreed with the hold, and that disagreed since [lowSinceMs]. */
    private var goodAnswers = 0
    private var lowAnswers = 0

    private var mustLeave = false
    private var failuresInARow = 0

    private var sessionActive = false
    private var sessionShots = 1
    private var sessionInterval = 3
    private var shotsTaken = 0

    val state: CaptureState get() = current

    /** A photo of this pose was just taken or tried: the next automatic one comes only after the person has moved. */
    val waitsForMove: Boolean get() = mustLeave

    /** The last photo didn't work. */
    val lastPhotoFailed: Boolean get() = failuresInARow > 0

    /**
     * Advances the state machine. Returns the new state.
     * @param score null while nothing is known about the person: that doesn't count as the pose, nor as having moved
     * @param newAnswer false when [score] is still the one of the last call. Slow phones answer about once a second: one
     *   answer is neither enough to hold a pose nor to lose it
     */
    fun update(score: Float?, nowMillis: Long, newAnswer: Boolean = true): CaptureState {
        if (phase != Phase.AWAITING_CAPTURE) watch(score)
        current = step(score?.takeIf { it.isFinite() }, nowMillis, newAnswer)
        return current
    }

    /** In place of [update] while the photo is being looked at: nothing is started, but it is noticed when people move. */
    fun watch(score: Float?) {
        if (score != null && score < settings.threshold - settings.holdMargin) mustLeave = false
    }

    /** True when the score has been below [limit], or unknown, for longer than [graceMillis]. */
    private fun lost(score: Float?, limit: Float, graceMillis: Long, now: Long, newAnswer: Boolean): Boolean {
        if (score != null && score >= limit) {
            lowSinceMs = NEVER
            if (newAnswer) goodAnswers++
            return false
        }
        if (lowSinceMs == NEVER) {
            lowSinceMs = now
            lowAnswers = 0
        }
        if (newAnswer) lowAnswers++
        return now - lowSinceMs >= graceMillis && (score == null || lowAnswers >= ENOUGH_ANSWERS)
    }

    private fun step(score: Float?, now: Long, newAnswer: Boolean): CaptureState {
        val cfg = settings
        return when (phase) {
            // Capture was handed out; wait for the app to confirm so one match can never shoot twice.
            Phase.AWAITING_CAPTURE -> CaptureState.Cooldown(0f)

            Phase.COUNTDOWN -> {
                if (!countdownManual && (!cfg.autoCapture || lost(score, cfg.threshold - cfg.abortMargin, cfg.abortGraceMillis, now, newAnswer))) {
                    goIdle()
                    return idleStep(score, now)
                }
                val elapsed = (now - countdownStartMs).coerceAtLeast(0L)
                if (elapsed >= countdownMs) {
                    beginCapture()
                } else {
                    countdownState(elapsed)
                }
            }

            Phase.COOLDOWN -> {
                val total = cfg.cooldownMillis
                val elapsed = (now - cooldownStartMs).coerceAtLeast(0L)
                if (total <= 0L || elapsed >= total) {
                    goIdle()
                    idleStep(score, now)
                } else {
                    CaptureState.Cooldown((elapsed.toFloat() / total).coerceIn(0f, 1f))
                }
            }

            Phase.HOLDING -> {
                if (!cfg.autoCapture || lost(score, cfg.threshold - cfg.holdMargin, cfg.holdGraceMillis, now, newAnswer)) {
                    goIdle()
                    CaptureState.Idle
                } else {
                    holdingStep(now)
                }
            }

            Phase.IDLE -> idleStep(score, now)
        }
    }

    private fun idleStep(score: Float?, now: Long): CaptureState {
        val cfg = settings
        if (!cfg.autoCapture || mustLeave || score == null || score < cfg.threshold) return CaptureState.Idle
        phase = Phase.HOLDING
        lowSinceMs = NEVER
        goodAnswers = 1
        holdStartMs = now
        return holdingStep(now)
    }

    private fun holdingStep(now: Long): CaptureState {
        val cfg = settings
        val elapsed = (now - holdStartMs).coerceAtLeast(0L)
        // Never start the countdown in the middle of a dip.
        if (cfg.holdMillis > 0L && (elapsed < cfg.holdMillis || goodAnswers < ENOUGH_ANSWERS || lowSinceMs != NEVER)) {
            return CaptureState.Holding((elapsed.toFloat() / cfg.holdMillis).coerceIn(0f, 1f))
        }
        // Held long enough: start the auto countdown (or shoot straight away).
        startCountdown(now, cfg.countdownSeconds, manual = false)
        return if (countdownMs <= 0L) beginCapture() else countdownState(0L)
    }

    private fun startCountdown(now: Long, seconds: Int, manual: Boolean) {
        phase = Phase.COUNTDOWN
        lowSinceMs = NEVER
        countdownStartMs = now
        countdownMs = seconds.coerceAtLeast(0) * 1000L
        countdownManual = manual
    }

    private fun countdownState(elapsed: Long): CaptureState {
        val remaining = (countdownMs - elapsed).coerceAtLeast(0L)
        val secondsLeft = ((remaining + 999L) / 1000L).toInt()
        val progress = if (countdownMs > 0L) (elapsed.toFloat() / countdownMs).coerceIn(0f, 1f) else 1f
        return CaptureState.Countdown(
            secondsLeft = secondsLeft,
            progress = progress,
            manual = countdownManual,
            shot = if (countdownManual) shotsTaken + 1 else 1,
            totalShots = if (countdownManual) sessionShots else 1,
        )
    }

    private fun beginCapture(): CaptureState {
        phase = Phase.AWAITING_CAPTURE
        return CaptureState.Capture
    }

    private fun goIdle() {
        phase = Phase.IDLE
    }

    /**
     * Starts a manual self-timer regardless of the score. With [shots] > 1 (or 0 = unlimited) it becomes a
     * hands-free PHOTOSHOOT (interval shooting, like a self-timer camera): the first photo after [seconds], then one
     * every [intervalSeconds] until [shots] photos were taken or [cancel] is called. Auto-capture is suspended while
     * a manual session runs.
     *
     * Starting a timer replaces whatever was going on (including an auto countdown). A negative [shots] counts as 1;
     * negative durations count as 0 (the photo is taken on the next [update]).
     */
    fun startTimer(seconds: Int, nowMillis: Long, shots: Int = 1, intervalSeconds: Int = 3) {
        sessionActive = true
        sessionShots = if (shots < 0) 1 else shots
        sessionInterval = intervalSeconds.coerceAtLeast(0)
        shotsTaken = 0
        failuresInARow = 0
        startCountdown(nowMillis, seconds, manual = true)
        current = countdownState(0L)
    }

    /** True while a manual timer / photoshoot session is running. */
    val isSessionActive: Boolean get() = sessionActive

    /** Stops a running timer / photoshoot (and an auto countdown); returns to Idle. */
    fun cancel() {
        sessionActive = false
        shotsTaken = 0
        goIdle()
        current = CaptureState.Idle
    }

    /**
     * Must be called after the app has taken (or failed to take) the photo following a [CaptureState.Capture].
     *
     * Starts the cooldown, or, in a manual photoshoot with shots remaining, the next interval countdown. A call while
     * no capture is pending (e.g. after a manual shutter press) just pauses auto-capture with a cooldown; it is
     * ignored while a timer session is counting down.
     *
     * @param taken false when there is no photo after all. A photoshoot tries again, once; anybody else gets another try when
     *   they move, not over and over while they stand there and the phone's storage is full
     */
    fun onCaptured(nowMillis: Long, taken: Boolean = true) {
        val pending = phase == Phase.AWAITING_CAPTURE
        if (!pending && sessionActive) return
        if (taken) failuresInARow = 0 else failuresInARow++
        if (pending && sessionActive) {
            if (taken) shotsTaken++
            val again = taken || sessionShots != 1 && failuresInARow < MAX_FAILURES
            if (again && (sessionShots == 0 || shotsTaken < sessionShots)) {
                startCountdown(nowMillis, sessionInterval, manual = true)
                current = countdownState(0L)
                return
            }
            sessionActive = false
        }
        phase = Phase.COOLDOWN
        mustLeave = true
        cooldownStartMs = nowMillis
        current = CaptureState.Cooldown(0f)
    }

    /** Another pose was picked: ready for its photo. A timer or photoshoot goes on, it asks for no pose. */
    fun onPoseChanged() {
        if (sessionActive) mustLeave = false else reset()
    }

    /** Back to Idle and ready for the next photo (e.g. screen paused, the last photo is to be taken again). */
    fun reset() {
        sessionActive = false
        sessionShots = 1
        shotsTaken = 0
        failuresInARow = 0
        mustLeave = false
        goIdle()
        current = CaptureState.Idle
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE
        const val ENOUGH_ANSWERS = 2
        const val MAX_FAILURES = 2
    }
}
