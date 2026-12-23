package com.poseit.app.ui.camera

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.poseit.app.appContainer
import com.poseit.app.camera.DeviceTilt
import com.poseit.app.camera.FlashMode
import com.poseit.app.camera.Lens
import com.poseit.app.camera.LevelSensor
import com.poseit.app.camera.PhoneStance
import com.poseit.app.camera.PhotoNotSavedException
import com.poseit.app.camera.Photographer
import com.poseit.app.camera.PoseCamera
import com.poseit.app.camera.SceneAspect
import com.poseit.app.data.AppSettings
import com.poseit.app.data.PhotoRepository
import com.poseit.app.data.PoseRepository
import com.poseit.app.data.SettingsRepository
import com.poseit.app.detect.DetectionResult
import com.poseit.app.detect.GuideImages
import com.poseit.app.detect.PoseDetector
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.coach.AnswerPace
import com.poseit.app.pose.coach.CaptureCoach
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.pose.coach.CoachSettings
import com.poseit.app.pose.detect.LandmarkSmoother
import com.poseit.app.pose.match.CoachHint
import com.poseit.app.pose.match.GuideContext
import com.poseit.app.pose.match.HintKind
import com.poseit.app.pose.match.LightingAnalyzer
import com.poseit.app.pose.match.LightingIssue
import com.poseit.app.pose.match.LumaGrid
import com.poseit.app.pose.match.MatchConfig
import com.poseit.app.pose.match.MatchResult
import com.poseit.app.pose.match.PoseMatcher
import com.poseit.app.pose.scene.GuideFit
import com.poseit.app.pose.scene.GuideFollower
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.pose.scene.SceneMapping
import com.poseit.app.voice.VoiceCoach
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * State holder of the live pose-guide camera.
 *
 * Owns the pose detector (recreated when the model or the number of people changes), the landmark smoother,
 * the matcher pipeline, the guide that follows the person, the capture coach (auto-capture, self-timer,
 * photoshoot), the voice coach and the level sensor. Detection results are processed on a single-threaded pipeline dispatcher; everything the
 * screen draws per frame is published through dedicated high-frequency flows ([live], [transform],
 * [capture], [tilt]) so the screen can read them inside draw lambdas without recomposing.
 *
 * The screen binds [camera] to its PreviewView and forwards frames to [onFrame].
 */
class CameraViewModel(
    private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val poseRepository: PoseRepository,
    private val photoRepository: PhotoRepository,
    private val initialPoseId: String?,
    /** Show [initialPoseId] mirrored (the detail screen's Mirror toggle was on). */
    private val initialMirrored: Boolean = false,
    /** Takes a photo and saves it, in place of [camera] in tests. */
    private val photographer: Photographer? = null,
    /** Pose, lens and shape, for the day Android stops the app behind another one. */
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    /** CameraX wrapper. Bound and unbound by the screen, which owns the PreviewView and the lifecycle. */
    val camera: PoseCamera = PoseCamera(appContext)
    private val voice = VoiceCoach(appContext)
    private val levelSensor = LevelSensor(appContext)
    private val smoother = LandmarkSmoother()
    private val coach = CaptureCoach()
    private val hintStabilizer = HintStabilizer()
    private val handRaise = HandRaiseDetector()
    private val follower = GuideFollower()
    private val guideImages = GuideImages(appContext)
    private val stance = PhoneStance()
    private val pace = AnswerPace()
    private val wrongPerson = WrongPersonWatch()
    private val accessibility = appContext.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager

    /** Serial dispatcher that owns the detection -> matching -> coaching pipeline (coach, smoother, stabilisers). */
    internal val pipeline = Dispatchers.Default.limitedParallelism(1)

    /** viewModelScope that logs instead of crashing when something unexpected throws. */
    private val scope = CoroutineScope(
        viewModelScope.coroutineContext + CoroutineExceptionHandler { _, e -> Log.e(TAG, "Unexpected camera error", e) },
    )

    // ------------------------------------------------------------------ public state

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .catch { e ->
            Log.e(TAG, "Could not read settings", e)
            emit(AppSettings())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** Custom poses first, then the built-in library. */
    val poses: StateFlow<List<PoseTemplate>> = poseRepository.allPoses
        .catch { e ->
            Log.e(TAG, "Could not read poses", e)
            emit(safely { poseRepository.builtIn } ?: emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, safely { poseRepository.builtIn } ?: emptyList())

    val favorites: StateFlow<Set<String>> = poseRepository.favorites
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _ui = MutableStateFlow(
        CameraUiState(lens = kept(KEPT_LENS, Lens.BACK), aspect = kept(KEPT_ASPECT, SceneAspect.RATIO_3_4)),
    )
    val ui: StateFlow<CameraUiState> = _ui.asStateFlow()

    private val _transform = MutableStateFlow(OverlayTransform.IDENTITY)
    /** Where the guide is. It follows the person ([CameraUiState.autoFit]) or stays where the user put it. High frequency: read it in draw lambdas. */
    val transform: StateFlow<OverlayTransform> = _transform.asStateFlow()

    private val _live = MutableStateFlow(LiveFrame.EMPTY)
    /** Latest analysed frame (people + match). High frequency: read it in draw lambdas. */
    val live: StateFlow<LiveFrame> = _live.asStateFlow()

    private val _capture = MutableStateFlow<CaptureState>(CaptureState.Idle)
    /** Capture-coach state, updated ~30 times per second. High frequency: read it in draw lambdas. */
    val capture: StateFlow<CaptureState> = _capture.asStateFlow()

    private val _session = MutableStateFlow<SessionInfo?>(null)
    /** The running manual timer / photoshoot, or null. */
    val session: StateFlow<SessionInfo?> = _session.asStateFlow()

    /** Seconds to display during a countdown, or null. */
    val countdown: StateFlow<Int?> = _capture
        .map { (it as? CaptureState.Countdown)?.secondsLeft?.takeIf { s -> s > 0 } }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * How close the pose is to a photo, for the ring round the shutter: 100 = good enough, which it stays while the pose
     * is being held. Null while nobody is matched against a pose.
     */
    val scorePercent: StateFlow<Int?> = combine(_live, settings, _capture) { frame, s, state ->
        when {
            frame.match.peopleDetected == 0 || frame.match.figures.isEmpty() -> null
            state is CaptureState.Holding || state is CaptureState.Countdown && !state.manual -> 100
            else -> percentOf(frame.match.score, s.strictness.threshold)
        }
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _coaching = MutableStateFlow(CoachingState())
    val coaching: StateFlow<CoachingState> = _coaching.asStateFlow()

    private val _tilt = MutableStateFlow<DeviceTilt?>(null)
    /** Device tilt for the level indicator; null when hidden or unavailable. High frequency. */
    val tilt: StateFlow<DeviceTilt?> = _tilt.asStateFlow()

    val hasFlash: StateFlow<Boolean> = cameraState(false) { camera.hasFlash }
    val maxZoom: StateFlow<Float> = cameraState(1f) { camera.maxZoom }
    val exposureRange: StateFlow<IntRange> = cameraState(0..0) { camera.exposureRange }

    private val _events = Channel<CameraEvent>(Channel.BUFFERED)
    val events: Flow<CameraEvent> = _events.receiveAsFlow()

    /** True while the screen is resumed; frames are ignored and the coach is reset otherwise. */
    private val active = MutableStateFlow(false)

    // ------------------------------------------------------------------ internal state

    private val detectorLock = Any()
    @Volatile private var detector: PoseDetector? = null
    private var detectorJob: Job? = null
    private var cleared = false

    @Volatile private var captureInFlight = false
    @Volatile private var paused = false
    @Volatile private var userChosePose = false
    @Volatile private var sceneLockRequested = false
    @Volatile private var latestScore = 0f
    @Volatile private var lastDetectionAt = Long.MIN_VALUE
    @Volatile private var lastFrameAt = Long.MIN_VALUE

    /** Raised to replace the detector although model and number of people stay the same. */
    private val detectorRestarts = MutableStateFlow(0)
    @Volatile private var sceneCache: SceneCache? = null
    /** Photos saved by this screen; main thread. */
    private var photosSaved = 0

    /**
     * Android 9 and below without storage permission: photos can't be saved, so the automatic paths (auto-capture,
     * hand raise) stay off instead of opening the permission dialog every few seconds. Refreshed on every resume
     * (the permission dialog pauses and resumes the screen, so a grant or denial is always picked up).
     */
    @Volatile private var storageMissing = false

    /** Camera-thread only. */
    private var lastLumaFrameTs = Long.MIN_VALUE

    // Pipeline-confined.
    private var lastCueKey: Pair<Int, Int>? = null
    /** [lastDetectionAt] of the answer the coach has already been told. */
    private var coachedAt = Long.MIN_VALUE
    private var lastSpokenAt = Long.MIN_VALUE
    private var sessionShot = 1
    private var sessionTotal = 1
    private var lastLightingIssue: LightingIssue? = null

    /** Where the guide belongs for the people of the last frame; null while nobody is seen. */
    private var guideTarget: OverlayTransform? = null
    private var shownJoints: ShownJoints? = null
    private var watchdogRestarted = false

    private var imageJob: Job? = null

    init {
        scope.launch { resolveInitialPose() }
        scope.launch { loadLastPhoto() }
        keepChoices()
        observeDetectorConfig()
        observeActive()
        observeLevel()
        observeVoiceSetting()
        observeQuickSettings()
        observeCameraError()
        observeAnalysis()
    }

    // ------------------------------------------------------------------ screen lifecycle

    /** Called by the screen: true while RESUMED. Detection, coaching and the level pause otherwise. */
    fun setActive(value: Boolean) {
        if (value) storageMissing = safely { appContext.needsLegacyStoragePermission() } ?: false
        if (active.value == value) return
        active.value = value
        if (value) {
            // The last photo may have been deleted in the gallery / viewer meanwhile.
            scope.launch { loadLastPhoto() }
            // Whatever kept body tracking from working may be over (memory, another app using the processor).
            if (_ui.value.detectorError != null) restartDetector()
        } else {
            sceneLockRequested = false
            safely { voice.stop() }
        }
    }

    /**
     * True while something covers the picture, such as the first tip or the enlarged sample: no hints, no voice and no
     * automatic photo behind it. The guide goes on following, and so does a timer that is already running.
     */
    fun setPaused(paused: Boolean) {
        if (this.paused == paused) return
        this.paused = paused
        if (paused) safely { voice.stop() }
    }

    /**
     * Frame callback for [PoseCamera.bind]; runs on the camera's background thread. Never keeps [bitmap].
     * @param aspect the aspect of the binding that produced the frame (NOT the current UI aspect: after an aspect
     *   switch the old binding keeps delivering frames cropped to the old viewport until the camera is rebound)
     */
    fun onFrame(bitmap: Bitmap, timestampMs: Long, aspect: SceneAspect) {
        if (!active.value) return
        lastFrameAt = SystemClock.uptimeMillis()
        try {
            // Under the lock so a detector is never fed while (or after) it is being closed.
            synchronized(detectorLock) { detector?.detectLive(bitmap, timestampMs, aspect.ratio) }
            if (sceneLockRequested && aspect == _ui.value.aspect) {
                sceneLockRequested = false
                bitmap.copy(Bitmap.Config.ARGB_8888, false)?.let { copy ->
                    _ui.update { it.copy(sceneLock = copy.asImageBitmap()) }
                }
            }
            val due = lastLumaFrameTs == Long.MIN_VALUE ||
                timestampMs - lastLumaFrameTs >= LUMA_INTERVAL_MS ||
                timestampMs < lastLumaFrameTs
            if (due) {
                lastLumaFrameTs = timestampMs
                FrameAnalysis.buildLumaGrid(bitmap)?.let { grid -> scope.launch(pipeline) { analyzeLighting(grid) } }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Frame handling failed", e)
        }
    }

    /** Re-applies flash / zoom / exposure after (re)binding the camera. */
    fun onCameraBound() {
        val st = _ui.value
        safely { camera.setFlash(st.flash) }
        if (st.zoom > 1f) safely { camera.setZoom(st.zoom.coerceAtMost(maxZoom.value.coerceAtLeast(1f))) }
        if (st.exposureIndex != 0) safely { camera.setExposure(st.exposureIndex) }
    }

    /**
     * A synchronous bind failure. The reason itself is shown by the camera-error notice (PoseCamera reports it
     * through [PoseCamera.error] for every failure, deferred ones included); here we only fall back to the back lens.
     */
    fun onCameraError(error: Throwable) {
        Log.e(TAG, "Camera bind failed", error)
        val st = _ui.value
        if (st.lens == Lens.FRONT) {
            _ui.update { it.copy(lens = Lens.BACK) }
            _events.trySend(CameraEvent.Message("The front camera isn't available"))
        }
    }

    // ------------------------------------------------------------------ pose selection

    fun selectPose(pose: PoseTemplate?) {
        userChosePose = true
        if (pose === _ui.value.pose && _ui.value.poseLoaded) return
        applyPose(pose, markUsed = true)
        _ui.update { it.copy(poseLoaded = true) }
    }

    /**
     * Returns the template figures in SCENE space for the given overlay state, cached per
     * (pose, transform, mirror, aspect). Safe to call from any thread (used by the pipeline and the overlay).
     */
    fun templateScene(pose: PoseTemplate, transform: OverlayTransform, mirrored: Boolean, aspect: SceneAspect): List<Skeleton> {
        sceneCache?.let { c ->
            if (c.pose === pose && c.transform == transform && c.mirrored == mirrored && c.aspect == aspect) return c.figures
        }
        val figures = safely { SceneMapping.templateToScene(pose, aspect.ratio, transform, mirrored) } ?: emptyList()
        sceneCache = SceneCache(pose, transform, mirrored, aspect, figures)
        return figures
    }

    // ------------------------------------------------------------------ camera controls

    /**
     * Not while a photo is being taken: the camera would be bound anew and the photo lost.
     * Also drops the background-match snapshot: it was taken through the other lens and wouldn't line up.
     */
    fun flipLens() {
        if (_ui.value.capturing) return
        sceneLockRequested = false
        _ui.update {
            it.copy(lens = if (it.lens == Lens.BACK) Lens.FRONT else Lens.BACK, zoom = 1f, exposureIndex = 0, sceneLock = null)
        }
        clearLive()
    }

    /** Like [flipLens]. The background-match snapshot would be stretched over another aspect. */
    fun setAspect(aspect: SceneAspect) {
        if (_ui.value.aspect == aspect || _ui.value.capturing) return
        sceneLockRequested = false
        _ui.update { it.copy(aspect = aspect, sceneLock = null) }
        clearLive()
    }

    fun cycleFlash() {
        val next = FlashMode.entries[(_ui.value.flash.ordinal + 1) % FlashMode.entries.size]
        _ui.update { it.copy(flash = next) }
        safely { camera.setFlash(next) }
    }

    fun setZoom(ratio: Float) {
        if (!ratio.isFinite()) return
        val r = ratio.coerceIn(1f, maxZoom.value.coerceAtLeast(1f))
        if (abs(r - _ui.value.zoom) < 0.005f) return
        _ui.update { it.copy(zoom = r) }
        safely { camera.setZoom(r) }
    }

    /**
     * Pinch step. Applied without [setZoom]'s small-change threshold: a slow pinch delivers many tiny factors that
     * must add up instead of each being discarded.
     */
    fun zoomBy(factor: Float) {
        if (!factor.isFinite() || factor <= 0f) return
        val current = _ui.value.zoom
        val target = (current * factor).coerceIn(1f, maxZoom.value.coerceAtLeast(1f))
        if (target == current) return
        _ui.update { it.copy(zoom = target) }
        safely { camera.setZoom(target) }
    }

    fun setExposure(index: Int) {
        val range = exposureRange.value
        if (range.isEmpty()) return
        val i = index.coerceIn(range.first, range.last)
        if (i == _ui.value.exposureIndex) return
        _ui.update { it.copy(exposureIndex = i) }
        safely { camera.setExposure(i) }
    }

    fun setTimer(option: TimerOption) = _ui.update { it.copy(timer = option) }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        scope.launch { safely { settingsRepository.update(transform) } }
    }

    /** Shown at once and saved, so the choice survives leaving the camera (mirrored back by [observeQuickSettings]). */
    fun setAudienceMode(mode: AudienceMode) {
        _ui.update { it.copy(audienceMode = mode) }
        updateSettings { it.copy(audience = mode.name) }
    }

    fun setHandRaiseEnabled(enabled: Boolean) {
        _ui.update { it.copy(handRaiseEnabled = enabled) }
        updateSettings { it.copy(handRaise = enabled) }
    }

    // ------------------------------------------------------------------ overlay controls

    /** Applies a drag / pinch / twist of the guide, which then stays where the user put it ([setAutoFit] undoes that). */
    fun updateTransform(change: (OverlayTransform) -> OverlayTransform) {
        _ui.update { if (it.autoFit) it.copy(autoFit = false) else it }
        _transform.update(change)
    }

    /** True: the guide follows the person again ("Fit to me"). It glides there from where it is. */
    fun setAutoFit(on: Boolean) {
        _ui.update { it.copy(autoFit = on) }
    }

    // ------------------------------------------------------------------ after the shot

    /**
     * Keeps the photo and goes back to the preview. This also happens by itself while the person still stands there in the
     * pose, so the next automatic photo waits until they have moved.
     */
    fun closeReview() {
        _ui.update { it.copy(review = null) }
        scope.launch(pipeline) {
            hintStabilizer.reset()
            handRaise.reset()
        }
    }

    /** "Retake": deletes the photo just taken and goes back to the preview, ready for the same pose again. */
    fun deleteReviewed() {
        val uri = _ui.value.review?.uri ?: return
        closeReview()
        scope.launch(pipeline) { if (!captureInFlight) safely { coach.reset() } }
        scope.launch {
            // Also when the screen is left right after the tap.
            val gone = withContext(NonCancellable) { safely { photoRepository.delete(uri) } } == true
            if (!gone) _events.trySend(CameraEvent.Message("That photo couldn't be deleted. It's still in Photos."))
            loadLastPhoto()
        }
    }

    fun togglePoseMirror() = _ui.update { it.copy(poseMirrored = !it.poseMirrored) }

    /** Background match: snapshot the next analysis frame, or clear the snapshot. */
    fun toggleSceneLock() {
        if (_ui.value.sceneLock != null) {
            sceneLockRequested = false
            _ui.update { it.copy(sceneLock = null) }
        } else {
            sceneLockRequested = true
            _events.trySend(CameraEvent.Message("Background locked. Line up the live picture with the faded one."))
        }
    }

    // ------------------------------------------------------------------ capture

    /** Shutter button / volume key: stops a running session, else starts the timer or takes a photo now. */
    fun onShutterPressed() {
        scope.launch(pipeline) {
            if (captureInFlight) {
                // "Stop" in the middle of a photo: this one is still saved, and it is the last.
                if (safely { coach.isSessionActive } == true) {
                    safely { coach.cancel() }
                    _session.value = null
                }
                return@launch
            }
            if (_ui.value.review != null) return@launch
            val now = SystemClock.uptimeMillis()
            if (safely { coach.isSessionActive } == true) {
                safely { coach.cancel() }
                safely { voice.stop() }
                tick(now)
                return@launch
            }
            val state = safely { coach.state }
            if (state is CaptureState.Countdown || state is CaptureState.Holding) safely { coach.cancel() }
            when (val timer = _ui.value.timer) {
                TimerOption.Off -> {
                    _capture.value = CaptureState.Capture
                    beginCapture(viaCoach = false)
                }
                else -> {
                    startTimer(timer, now)
                    tick(now)
                }
            }
        }
    }

    // ------------------------------------------------------------------ cleanup

    override fun onCleared() {
        sceneLockRequested = false
        val old = synchronized(detectorLock) {
            cleared = true
            detectorJob?.cancel()
            detectorJob = null
            detector.also { detector = null }
        }
        // Closing waits for the frame in work; the main thread shouldn't.
        if (old != null) thread(name = "detector-close") { safely { old.close() } }
        safely { voice.close() }
        super.onCleared()
    }

    // ================================================================== implementation

    private suspend fun resolveInitialPose() {
        val kept: String? = savedState[KEPT_POSE]
        if (kept == NO_POSE) {
            if (!userChosePose) _ui.update { it.copy(poseLoaded = true) }
            return
        }
        val wanted = kept ?: initialPoseId
        val requested = wanted?.let { findPose(it, waitMillis = 1500L) }
        val pose = requested
            ?: recentPose()
            ?: safely { poseRepository.builtIn.firstOrNull() }
        if (userChosePose) return // the user picked something while we were still looking
        if (wanted != null && requested == null) {
            _events.trySend(CameraEvent.Message("That pose isn't available. Showing another one."))
        }
        applyPose(pose, markUsed = pose != null)
        val mirrored = requested != null && (savedState[KEPT_MIRRORED] ?: initialMirrored)
        _ui.update { it.copy(poseLoaded = true, poseMirrored = it.poseMirrored || mirrored) }
    }

    private inline fun <reified T : Enum<T>> kept(key: String, default: T): T =
        savedState.get<String>(key)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    private fun keepChoices() {
        scope.launch {
            _ui.filter { it.poseLoaded }.collect {
                savedState[KEPT_POSE] = it.pose?.id ?: NO_POSE
                savedState[KEPT_MIRRORED] = it.poseMirrored
                savedState[KEPT_LENS] = it.lens.name
                savedState[KEPT_ASPECT] = it.aspect.name
            }
        }
    }

    /** Built-ins resolve at once; custom poses are loaded from disk asynchronously, so wait a little for them. */
    private suspend fun findPose(id: String, waitMillis: Long): PoseTemplate? =
        safely { poseRepository.pose(id) }
            ?: safely { withTimeoutOrNull(waitMillis) { poseRepository.poseFlow(id).filterNotNull().first() } }

    private suspend fun recentPose(): PoseTemplate? {
        val ids = safely { withTimeoutOrNull(1500L) { poseRepository.recent.first() } }.orEmpty()
        val first = ids.firstOrNull() ?: return null
        return findPose(first, waitMillis = 800L) ?: ids.drop(1).firstNotNullOfOrNull { safely { poseRepository.pose(it) } }
    }

    /** Newest saved photo for the gallery thumbnail, or null (shows the gallery icon) when there is none. */
    private suspend fun loadLastPhoto() {
        val savedBefore = photosSaved
        val latest = (safely { photoRepository.list() } ?: return).firstOrNull()?.uri
        // A photo taken while the query ran is newer than anything it found.
        _ui.update { if (photosSaved != savedBefore || it.lastPhoto == latest) it else it.copy(lastPhoto = latest) }
    }

    private fun applyPose(pose: PoseTemplate?, markUsed: Boolean) {
        val raisesHand = pose?.let { safely { HandRaiseDetector.templateRaisesHand(it) } } ?: false
        _ui.update {
            it.copy(
                pose = pose,
                poseMirrored = false,
                guideOutline = pose?.let(guideImages::cached)?.outline,
                guidePicture = pose?.let(guideImages::cached)?.picture,
                templateRaisesHand = raisesHand,
            )
        }
        // A guide that follows the person stays with them; one the user placed belonged to the last pose.
        if (!_ui.value.autoFit) {
            _transform.value = OverlayTransform.IDENTITY
            setAutoFit(true)
        }
        latestScore = 0f
        _live.update { it.copy(match = MatchResult.EMPTY) }
        _coaching.update { it.copy(hint = null) }
        scope.launch(pipeline) {
            safely { coach.onPoseChanged() }
            hintStabilizer.reset()
            handRaise.reset()
            guideTarget = null
            if (safely { coach.isSessionActive } == true) return@launch // the timer goes on
            lastCueKey = null
            if (!captureInFlight) _capture.value = CaptureState.Idle
            _session.value = null
        }
        loadPoseImages(pose)
        if (pose != null && markUsed) scope.launch { safely { poseRepository.markUsed(pose.id) } }
    }

    private fun loadPoseImages(pose: PoseTemplate?) {
        imageJob?.cancel()
        imageJob = null
        if (pose == null) return
        imageJob = scope.launch {
            val image = guideImages.load(pose)
            _ui.update { st -> if (st.pose !== pose) st else st.copy(guidePicture = image.picture, guideOutline = image.outline) }
        }
    }

    private fun clearLive() {
        latestScore = 0f
        _live.value = LiveFrame.EMPTY
        scope.launch(pipeline) {
            safely { smoother.reset() }
            guideTarget = null
        }
    }

    // ------------------------------------------------------------------ detector lifecycle

    private fun observeDetectorConfig() {
        scope.launch {
            combine(
                settingsRepository.settings.map { it.accurateModel }.catch { emit(false) },
                _ui.filter { it.poseLoaded }.map { (it.pose?.personCount ?: 1).coerceIn(1, MAX_POSES) },
                detectorRestarts,
            ) { accurate, maxPoses, restarts -> Triple(accurate, maxPoses, restarts) }
                .distinctUntilChanged()
                .collectLatest { (accurate, maxPoses, _) -> recreateDetector(accurate, maxPoses) }
        }
    }

    /** Creating the landmarker takes 100-500 ms: done off the main thread, old instance closed first. */
    private suspend fun recreateDetector(accurate: Boolean, maxPoses: Int) = withContext(Dispatchers.Default) {
        releaseDetector()
        _ui.update { it.copy(detectorReady = false) }
        val created = createDetector(accurate, maxPoses)
        if (created == null) {
            _ui.update { it.copy(detectorError = NO_TRACKING) }
            return@withContext
        }
        if (!isActive || !installDetector(created)) safely { created.close() }
    }

    /**
     * The wanted detector, else the small model, which needs half the memory; each gets a second chance after a moment,
     * since the first one may fail only because the app has just started.
     */
    private suspend fun createDetector(accurate: Boolean, maxPoses: Int): PoseDetector? {
        for (model in listOf(accurate, false).distinct()) {
            for (attempt in 1..2) {
                try {
                    return PoseDetector(appContext, model, maxPoses)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.e(TAG, "Pose detector (accurate=$model, people=$maxPoses) could not be created, attempt $attempt", e)
                    delay(DETECTOR_RETRY_MS)
                }
            }
        }
        return null
    }

    private fun restartDetector() = detectorRestarts.update { it + 1 }

    private fun installDetector(created: PoseDetector): Boolean {
        synchronized(detectorLock) {
            if (cleared) return false
            detector = created
            detectorJob = scope.launch(pipeline) {
                launch {
                    try {
                        created.results.collect { onDetection(it) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Log.e(TAG, "Detection stream failed", e)
                    }
                }
                launch {
                    try {
                        created.errors.collect { onDetectorError(it) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Log.e(TAG, "Detector error stream failed", e)
                    }
                }
            }
        }
        _ui.update { it.copy(detectorReady = true, detectorError = if (camera.analysing.value) null else NO_TRACKING) }
        scope.launch(pipeline) { safely { smoother.reset() } }
        return true
    }

    /** Closing waits for the frame in work, and for ever if the detector hangs: never under the lock the frames need. */
    private fun releaseDetector() {
        val old = synchronized(detectorLock) {
            detectorJob?.cancel()
            detectorJob = null
            detector.also { detector = null }
        } ?: return
        scope.launch(Dispatchers.IO) { safely { old.close() } }
    }

    /** Frames go in and nothing comes out: start the detector again once, then say so and leave the camera usable. */
    private fun watchDetector(now: Long) {
        val d = detector ?: return
        val framesFlow = lastFrameAt != Long.MIN_VALUE && now - lastFrameAt < FRAMES_FLOW_MS
        val silent = d.silentFor(now)
        if (!framesFlow || silent < (if (d.hasAnswered) SILENT_MS else SILENT_AT_START_MS)) {
            if (d.hasAnswered && silent == 0L && _ui.value.detectorError == NO_TRACKING) _ui.update { it.copy(detectorError = null) }
            return
        }
        if (!watchdogRestarted) {
            watchdogRestarted = true
            Log.e(TAG, "No pose result for $silent ms, starting the detector again")
            restartDetector()
        } else if (_ui.value.detectorError == null) {
            Log.e(TAG, "Still no pose result after a restart")
            _ui.update { it.copy(detectorError = NO_TRACKING) }
        }
    }

    /** This phone's camera can't deliver frames to look at beside the preview ([PoseCamera.analysing]). */
    private fun observeAnalysis() {
        scope.launch {
            camera.analysing.collect { on ->
                _ui.update { if (!on) it.copy(detectorError = NO_TRACKING) else if (it.detectorReady) it.copy(detectorError = null) else it }
            }
        }
    }

    private fun onDetectorError(message: String) = Log.w(TAG, "Detector error: $message")

    // ------------------------------------------------------------------ pipeline

    /** One answer of the detector, on the pipeline thread. */
    internal fun onDetection(result: DetectionResult) {
        if (!active.value) return
        try {
            val now = SystemClock.uptimeMillis()
            val st = _ui.value
            // A frame from the previous binding (or in flight across an aspect switch) is in another scene space.
            if (abs(result.sceneAspect - st.aspect.ratio) > 1e-3f) return
            val s = settings.value
            val people = safely { smoother.smooth(result.people, result.frameTimestampMs) } ?: result.people
            val pose = st.pose?.takeIf { st.hasPose }
            if (st.pose?.personCount == 1 && _capture.value == CaptureState.Idle && wrongPerson.shouldLookAgain(people.firstOrNull(), st.aspect.ratio, now)) {
                detector?.lookAgain()
            }
            guideTarget = if (pose != null) safely { GuideFit.fit(pose, st.poseMirrored, people, st.aspect.ratio) } else null
            val match = if (pose != null) matchPose(pose, people, st, s) else MatchResult.EMPTY
            latestScore = match.score
            lastDetectionAt = now
            pace.onAnswer(now)
            _live.value = LiveFrame(people, people.map { it.visibleOnly() }, match, st.aspect)
            if (st.review != null || paused) {
                handRaise.reset()
                return
            }
            updateHint(if (pose != null) hintsFor(match, st, s, now) else emptyList(), now, s)
            checkHandRaise(people, st, now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e(TAG, "Frame processing failed", e)
        }
    }

    /** The hints of the matcher, unless something else comes first or its words would promise what doesn't come. */
    private fun hintsFor(match: MatchResult, st: CameraUiState, s: AppSettings, now: Long): List<CoachHint> {
        val kind = match.hints.firstOrNull()?.kind
        return when {
            stance.isOnItsSide(now) -> listOf(PHONE_ON_ITS_SIDE)
            // Right for whoever is alone with the phone on a shelf, and clear enough to someone holding it.
            kind == HintKind.NO_PERSON && st.audienceMode != AudienceMode.PHOTOGRAPHER -> listOf(NOBODY_THERE)
            // "Hold still" would promise a photo; right after one, people have to move to get the next.
            kind == HintKind.PERFECT && s.autoCapture && coach.waitsForMove -> listOf(if (coach.lastPhotoFailed) PHOTO_FAILED else PHOTO_SAVED)
            else -> match.hints
        }
    }

    private fun matchPose(pose: PoseTemplate, people: List<Skeleton>, st: CameraUiState, s: AppSettings): MatchResult {
        // With a guide that follows, the pose is compared where the person is, not where the guide has got to by now.
        val transform = guideTarget?.takeIf { st.autoFit } ?: _transform.value
        val scene = templateScene(pose, transform, st.poseMirrored, st.aspect)
        if (scene.isEmpty()) return MatchResult.EMPTY
        // The lens actually bound: PoseCamera falls back to the other lens when the requested one doesn't exist.
        val lens = camera.lens.value
        return safely {
            PoseMatcher.match(
                templateFigures = scene,
                detected = people,
                sceneAspect = st.aspect.ratio,
                audience = st.audienceMode.resolve(lens),
                config = MatchConfig(perfectScore = s.strictness.threshold),
                mirroredView = lens == Lens.FRONT,
                guide = if (st.autoFit) GuideContext(transform.scale, shownJoints(pose, st.poseMirrored)) else null,
            )
        } ?: MatchResult.EMPTY
    }

    private fun shownJoints(pose: PoseTemplate, mirrored: Boolean): List<Set<Joint>> {
        shownJoints?.let { if (it.pose === pose && it.mirrored == mirrored) return it.joints }
        return SceneMapping.jointsInFrame(pose, mirrored).also { shownJoints = ShownJoints(pose, mirrored, it) }
    }

    /** Moves the guide one step toward the person. Not while they hold the pose: a line that moves makes them move. */
    private fun moveGuide(now: Long, st: CameraUiState, seen: Boolean) {
        if (!st.autoFit) return
        val state = _capture.value
        val frozen = captureInFlight || st.review != null || state is CaptureState.Holding ||
            state is CaptureState.Countdown && (!state.manual || state.secondsLeft <= 1)
        val before = _transform.value
        if (follower.current != before) follower.reset(before)
        val next = follower.update(guideTarget?.takeIf { seen }, now, frozen)
        // Not if the user has just grabbed it.
        if (next != before) _transform.compareAndSet(before, next)
    }

    private fun updateHint(hints: List<CoachHint>, now: Long, s: AppSettings) {
        val shown = hintStabilizer.update(hints, now)
        val current = _coaching.value.hint
        if (current?.text != shown?.text || current?.kind != shown?.kind || current?.figureIndex != shown?.figureIndex) {
            _coaching.update { it.copy(hint = shown) }
        }
        speakHint(shown, now, s)
    }

    /** Speaks the displayed hint; VoiceCoach itself rate-limits repeats. Silent during holds and countdowns. */
    private fun speakHint(hint: CoachHint?, now: Long, s: AppSettings) {
        if (hint == null || !s.voiceGuidance || captureInFlight) return
        if (_capture.value != CaptureState.Idle) return
        // "Hold still" is said when the hold starts (cueHold): here it would promise a photo that doesn't come.
        if (hint.kind == HintKind.PERFECT) return
        if (lastSpokenAt != Long.MIN_VALUE && now - lastSpokenAt < SPEAK_POLL_MS) return
        lastSpokenAt = now
        speak(hint.speech)
    }

    /** A screen reader reads what is on screen aloud already: only the countdown is spoken over it. */
    private fun speak(text: String, urgent: Boolean = false) {
        if (safely { accessibility?.isTouchExplorationEnabled } != true) safely { voice.say(text, urgent = urgent) }
    }

    private fun checkHandRaise(people: List<Skeleton>, st: CameraUiState, now: Long) {
        if (!st.handRaiseActive) {
            handRaise.reset()
            return
        }
        // Whoever is in the pose, or lifts an arm because the hint says so, doesn't ask for the timer.
        val posing = latestScore >= settings.value.strictness.threshold || _coaching.value.hint?.raisesArm == true
        val idle = !captureInFlight && !storageMissing && st.review == null && !posing &&
            (safely { coach.state } ?: CaptureState.Idle) == CaptureState.Idle &&
            safely { coach.isSessionActive } != true
        if (handRaise.update(people, st.aspect.ratio, now, allowTrigger = idle)) {
            startTimer(st.timer, now)
            if (settings.value.haptics) safely { voice.haptic() }
            tick(now)
        }
    }

    private fun startTimer(option: TimerOption, now: Long) {
        safely {
            when (option) {
                TimerOption.Off -> coach.startTimer(TimerOption.HAND_RAISE_DEFAULT_SECONDS, now)
                is TimerOption.Delay -> coach.startTimer(option.seconds, now)
                is TimerOption.Photoshoot -> coach.startTimer(
                    TimerOption.PHOTOSHOOT_START_DELAY_SECONDS,
                    now,
                    shots = option.shots,
                    intervalSeconds = option.intervalSeconds,
                )
            }
        }
    }

    private fun observeActive() {
        scope.launch(pipeline) {
            active.collectLatest { isActive ->
                if (isActive) {
                    while (currentCoroutineContext().isActive) {
                        tick(SystemClock.uptimeMillis())
                        delay(TICK_MS)
                    }
                } else {
                    resetPipeline()
                }
            }
        }
    }

    /** One step of the guide and of the capture state machine (pipeline thread). */
    private fun tick(now: Long) {
        val st = _ui.value
        val s = settings.value
        val age = if (lastDetectionAt == Long.MIN_VALUE) Long.MAX_VALUE else now - lastDetectionAt
        watchDetector(now)
        val seen = age <= pace.staleAfterMillis
        moveGuide(now, st, seen)
        if (captureInFlight) return
        if (st.review != null || paused) {
            hintStabilizer.reset()
            if (_coaching.value.hint != null) _coaching.update { it.copy(hint = null) }
        }
        if (st.review != null) {
            if (seen) safely { coach.watch(latestScore) }
            _capture.value = CaptureState.Idle
            return
        }
        if (age > pace.staleAfterMillis + FORGET_AFTER_MS && _live.value !== LiveFrame.EMPTY) forgetPeople(now, s)
        val desired = CoachSettings(
            autoCapture = s.autoCapture && st.hasPose && !storageMissing && !paused && !stance.isOnItsSide(now),
            threshold = s.strictness.threshold,
            countdownSeconds = s.countdownSeconds,
        )
        if (coach.settings != desired) coach.settings = desired
        val score = latestScore.takeIf { seen && st.hasPose }
        val before = _capture.value
        val state = safely { coach.update(score, now, newAnswer = coachedAt != lastDetectionAt) } ?: return
        coachedAt = lastDetectionAt
        _capture.value = state
        updateSession(state)
        if (state == CaptureState.Capture) {
            beginCapture(viaCoach = true)
            return
        }
        if (state is CaptureState.Holding && before !is CaptureState.Holding && s.voiceGuidance) speak(HOLD_SPEECH, urgent = true)
        cueCountdown(state, s)
    }

    /** No answer from the detector for a while: what is on screen about the person is no longer true. */
    private fun forgetPeople(now: Long, s: AppSettings) {
        latestScore = 0f
        guideTarget = null
        _live.value = LiveFrame.EMPTY
        hintStabilizer.reset()
        updateHint(emptyList(), now, s)
    }

    private fun updateSession(state: CaptureState) {
        val running = safely { coach.isSessionActive } == true
        if (state is CaptureState.Countdown && state.manual) {
            sessionShot = state.shot
            sessionTotal = state.totalShots
        }
        _session.value = if (running) SessionInfo(sessionShot, sessionTotal) else null
        if (!running) {
            sessionShot = 1
            sessionTotal = 1
        }
    }

    /** Spoken "3, 2, 1" for the first shot (VoiceCoach drops repeats, so later photoshoot shots beep). */
    private fun cueCountdown(state: CaptureState, s: AppSettings) {
        if (state !is CaptureState.Countdown || state.secondsLeft <= 0) {
            lastCueKey = null
            return
        }
        val key = state.shot to state.secondsLeft
        if (key == lastCueKey) return
        lastCueKey = key
        when {
            // The first number waits until "Hold still" has been said.
            s.voiceGuidance && state.secondsLeft <= 5 && state.shot <= 1 ->
                safely { voice.say(state.secondsLeft.toString(), urgent = true, interrupt = state.manual || state.progress > 0.2f) }
            s.voiceGuidance || s.shutterSound -> safely { voice.tick() }
        }
    }

    private fun resetPipeline() {
        safely { coach.reset() }
        hintStabilizer.reset()
        handRaise.reset()
        safely { smoother.reset() }
        lastCueKey = null
        latestScore = 0f
        lastDetectionAt = Long.MIN_VALUE
        pace.pause()
        stance.reset()
        lastLightingIssue = null
        guideTarget = null
        watchdogRestarted = false
        if (!captureInFlight) _capture.value = CaptureState.Idle
        _session.value = null
        _live.value = LiveFrame.EMPTY
        _coaching.value = CoachingState()
    }

    /** Called on the pipeline thread; the photo itself is taken on the main thread. */
    private fun beginCapture(viaCoach: Boolean) {
        captureInFlight = true
        _ui.update { it.copy(capturing = true) }
        lastCueKey = null
        // A photoshoot goes on by itself; any other photo is shown to be kept or taken again.
        val single = !viaCoach || safely { coach.isSessionActive } != true || sessionTotal == 1
        val percent = scorePercent.value
        // Not cancelled when the user leaves the screen: the photo they have just taken is still saved.
        scope.launch {
            withContext(NonCancellable) {
                var askedForStorage = false
                var taken = false
                try {
                    if (appContext.needsLegacyStoragePermission()) {
                        askedForStorage = true
                        storageMissing = true
                        _events.trySend(CameraEvent.RequestStoragePermission)
                    } else {
                        taken = takePhotoNow(single, percent)
                    }
                } finally {
                    withContext(pipeline) {
                        // Without the permission: end the timer / photoshoot instead of re-arming it into another prompt.
                        if (askedForStorage) safely { coach.cancel() } else safely { coach.onCaptured(SystemClock.uptimeMillis(), taken) }
                        captureInFlight = false
                        _capture.value = safely { coach.state } ?: CaptureState.Idle
                        _ui.update { it.copy(capturing = false) }
                    }
                }
            }
        }
    }

    /** @return true when there is a new photo */
    private suspend fun takePhotoNow(review: Boolean, percent: Int?): Boolean {
        val s = settings.value
        try {
            // The lens actually bound (PoseCamera may have fallen back to the other one), not the requested one.
            val mirror = camera.lens.value == Lens.FRONT && s.mirrorFrontPhotos
            camera.quarterTurns = stance.quarterTurns
            // Click, buzz and flash when the exposure starts, not before focus/exposure converge: in hands-free
            // modes the click tells the person that they may move.
            val uri = (photographer ?: Photographer(camera::takePhoto)).takePhoto(mirror) {
                _events.trySend(CameraEvent.Flash)
                if (s.shutterSound) safely { voice.shutter() }
                if (s.haptics) safely { voice.haptic() }
            }
            photosSaved++
            _ui.update { it.copy(lastPhoto = uri, review = if (review) PhotoReview(uri, percent) else null) }
            _events.trySend(CameraEvent.PhotoSaved(uri))
            if (review && s.voiceGuidance) speak(DONE_SPEECH, urgent = true)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e(TAG, "Capture failed", e)
            val message = if (e is PhotoNotSavedException) STORAGE_FULL else NO_PHOTO
            _events.trySend(CameraEvent.Message(message))
            // The click has already promised a photo to somebody who can't read the message from where they stand.
            if (s.voiceGuidance) speak(message, urgent = true) else if (s.shutterSound) safely { voice.failure() }
            return false
        }
    }

    // ------------------------------------------------------------------ lighting, level, voice

    /** Pipeline thread. A lighting issue must be seen twice in a row before it is shown or cleared. */
    private fun analyzeLighting(grid: LumaGrid) {
        if (!active.value) return
        val st = _ui.value
        val frame = _live.value
        val face = frame.people.firstOrNull()
            ?.takeIf { frame.aspect == st.aspect }
            ?.let { FrameAnalysis.faceBox(it, st.aspect.ratio) }
        val result = safely { LightingAnalyzer.analyze(grid, face, st.audienceMode.resolve(camera.lens.value)) } ?: return
        val issue = result.issue
        if (issue == lastLightingIssue) {
            val hint = result.hint.takeIf { issue != LightingIssue.OK }
            if (_coaching.value.lighting?.text != hint?.text) _coaching.update { it.copy(lighting = hint) }
        }
        lastLightingIssue = issue
    }

    /** The sensor also tells whether the phone is upright, so it runs with the level hidden too. */
    private fun observeLevel() {
        scope.launch {
            active.collectLatest { on ->
                _tilt.value = null
                if (!on) return@collectLatest
                try {
                    levelSensor.tilt.collect { tilt ->
                        stance.update(tilt, SystemClock.uptimeMillis())
                        _tilt.value = tilt.takeIf { settings.value.showLevel }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.w(TAG, "Level sensor unavailable", e)
                }
            }
        }
    }

    /** Mirrors [PoseCamera.error] (deferred bind failures, camera in use / disabled...) into the UI state. */
    private fun observeCameraError() {
        val errors = safely { camera.error } ?: return
        scope.launch { errors.collect { msg -> _ui.update { if (it.cameraError == msg) it else it.copy(cameraError = msg) } } }
    }

    /** The saved hand-raise and audience choices of the quick settings sheet. */
    private fun observeQuickSettings() {
        scope.launch {
            settings.map { it.handRaise to it.audience }.distinctUntilChanged().collect { (handRaise, audience) ->
                val mode = AudienceMode.entries.firstOrNull { it.name == audience } ?: AudienceMode.AUTO
                _ui.update { if (it.handRaiseEnabled == handRaise && it.audienceMode == mode) it else it.copy(handRaiseEnabled = handRaise, audienceMode = mode) }
            }
        }
    }

    private fun observeVoiceSetting() {
        scope.launch {
            settings.map { it.voiceGuidance }.distinctUntilChanged().collect { enabled ->
                safely { voice.enabled = enabled }
                if (!enabled) safely { voice.stop() }
            }
        }
    }

    private fun <T> cameraState(default: T, source: () -> StateFlow<T>): StateFlow<T> =
        safely { source() } ?: MutableStateFlow(default).asStateFlow()

    private fun Skeleton.visibleOnly(): Skeleton {
        val visible = points.filterKeys { isVisible(it, LIVE_MIN_VISIBILITY) }
        return if (visible.size == points.size) this else copy(points = visible)
    }

    private class SceneCache(
        val pose: PoseTemplate,
        val transform: OverlayTransform,
        val mirrored: Boolean,
        val aspect: SceneAspect,
        val figures: List<Skeleton>,
    )

    private class ShownJoints(val pose: PoseTemplate, val mirrored: Boolean, val joints: List<Set<Joint>>)

    companion object {
        private const val TAG = "CameraViewModel"
        private const val KEPT_POSE = "pose"
        private const val KEPT_MIRRORED = "mirrored"
        private const val KEPT_LENS = "lens"
        private const val KEPT_ASPECT = "aspect"

        /** In place of a pose's id: the plain camera. */
        private const val NO_POSE = ""
        private const val MAX_POSES = 4
        private const val TICK_MS = 33L

        /** An answer that is out of date for this long is taken off the screen. */
        private const val FORGET_AFTER_MS = 900L
        private const val DETECTOR_RETRY_MS = 600L

        /** Frames newer than this are "flowing"; the detector may be silent this long, and longer for its first frame. */
        private const val FRAMES_FLOW_MS = 1000L
        private const val SILENT_MS = 3000L
        private const val SILENT_AT_START_MS = 6000L
        private const val LUMA_INTERVAL_MS = 1000L
        private const val SPEAK_POLL_MS = 500L
        private const val LIVE_MIN_VISIBILITY = 0.5f
        private const val HOLD_SPEECH = "Hold still"

        private val NOBODY_THERE = CoachHint("Step into the picture", HintKind.NO_PERSON, 1f)
        private val PHONE_ON_ITS_SIDE = CoachHint("Stand the phone upright", HintKind.FRAMING, 1f)

        /** Not [HintKind.PERFECT], which stands for "Hold still" and a green guide. */
        private val PHOTO_SAVED = CoachHint("Photo saved. Move for another", HintKind.POSE, 0f)
        private val PHOTO_FAILED = CoachHint("No photo. Move, then try again", HintKind.POSE, 0f)
        private const val NO_PHOTO = "That photo didn't work. Try again."
        private const val STORAGE_FULL = "Photo not saved. Your phone's storage may be full."
        private const val DONE_SPEECH = "Got it"
        private const val NO_TRACKING = "Poseit can't follow your pose right now. You can still take photos."

        /** [score] as a share of [threshold] in percent; 100 only when the threshold is reached. */
        internal fun percentOf(score: Float, threshold: Float): Int =
            if (threshold <= 0f) 100 else (score / threshold * 100f).toInt().coerceIn(0, 100)

        fun factory(context: Context, initialPoseId: String?, initialMirrored: Boolean = false): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = context.appContainer
                CameraViewModel(
                    appContext = context.applicationContext,
                    settingsRepository = container.settingsRepository,
                    poseRepository = container.poseRepository,
                    photoRepository = container.photoRepository,
                    initialPoseId = initialPoseId,
                    initialMirrored = initialMirrored,
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }
}
