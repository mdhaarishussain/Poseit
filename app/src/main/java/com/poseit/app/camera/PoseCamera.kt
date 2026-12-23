package com.poseit.app.camera

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.util.Rational
import android.util.Size
import android.view.Surface
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

enum class Lens { BACK, FRONT }
enum class FlashMode { OFF, AUTO, ON }

/** Aspect ratio of the preview / saved photo (portrait). */
enum class SceneAspect(val ratio: Float, val label: String) {
    RATIO_3_4(3f / 4f, "3:4"),
    RATIO_9_16(9f / 16f, "9:16"),
    RATIO_1_1(1f, "1:1"),
}

/** Takes one photo, saves it and gives its address; see [PoseCamera.takePhoto]. */
fun interface Photographer {
    suspend fun takePhoto(mirror: Boolean, onStarted: () -> Unit): Uri
}

/** The photo was taken but couldn't be written: mostly the phone's storage is full. */
class PhotoNotSavedException(cause: Throwable) : Exception("The photo couldn't be saved", cause)

/** Thrown by [PoseCamera] when the camera can't be started or a photo can't be taken. */
class PoseCameraException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * CameraX wrapper: Preview + ImageCapture + ImageAnalysis bound together in a UseCaseGroup with the
 * PreviewView's ViewPort, so the analysed frames, the visible preview and the saved photo all show the same
 * area (= SCENE space).
 *
 * Analysis frames are delivered to [onFrame] on a background executor as upright (rotated), NON-mirrored
 * ARGB bitmaps already cropped to the viewport, together with a timestamp in ms. The callback must not keep
 * the bitmap after returning unless it copies it.
 *
 * Phones differ, so every step has somewhere to fall back to: smaller streams when a combination isn't supported, then
 * a camera without analysis ([analysing] is false); a second start when the preview stays black; a second, quicker shot
 * when a photo doesn't arrive. What still fails ends in [error] with words for the user, and the next [bind] starts afresh.
 *
 * A photo that has begun is finished and saved also when the screen goes away meanwhile ([CameraLifecycle], [unbind]).
 *
 * Threading: [bind], [unbind] and [focusAt] belong on the main thread (calls from other threads are re-posted
 * to it); the setters and [takePhoto] may be called from any thread.
 */
class PoseCamera(private val context: Context) {

    private val appContext: Context = context.applicationContext ?: context
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val photoSaver = PhotoSaver(appContext)

    /**
     * One background thread for frame analysis (frames are processed strictly in order). The thread times out
     * when idle, so an instance that is simply dropped doesn't leak it.
     */
    private val analysisExecutor = ThreadPoolExecutor(
        1, 1, 5L, TimeUnit.SECONDS, LinkedBlockingQueue(),
    ) { runnable -> Thread(runnable, "PoseCamera-analysis") }.apply { allowCoreThreadTimeOut(true) }

    private val _lens = MutableStateFlow(Lens.BACK)
    val lens: StateFlow<Lens> = _lens.asStateFlow()

    private val _maxZoom = MutableStateFlow(1f)

    /** Max zoom ratio supported by the current camera (1 when unknown). */
    val maxZoom: StateFlow<Float> = _maxZoom.asStateFlow()

    private val _hasFlash = MutableStateFlow(false)
    val hasFlash: StateFlow<Boolean> = _hasFlash.asStateFlow()

    private val _exposureRange = MutableStateFlow(0..0)

    /** Supported exposure-compensation index range (0..0 when unsupported). */
    val exposureRange: StateFlow<IntRange> = _exposureRange.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)

    /** Why the camera can't start or stopped working (user-readable); null while it works. */
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _analysing = MutableStateFlow(true)

    /** False when this phone can't deliver analysis frames beside the preview and the photo: no pose detection. */
    val analysing: StateFlow<Boolean> = _analysing.asStateFlow()

    // ------------------------------------------------------------------ main-thread state

    /** Started right away so the (slow) first CameraX initialisation overlaps with the screen's layout. */
    private var providerFuture: ListenableFuture<ProcessCameraProvider>? = requestProvider()

    /** Incremented by every bind/unbind; a deferred bind only runs while its generation is still current. */
    private var bindGeneration = 0
    private var preview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var observedInfo: CameraInfo? = null
    private var current: BindRequest? = null
    private var photoSetup: PhotoSetup? = null

    /** An error of the camera itself that may pass by itself (another app is just letting go of the camera). */
    private var passingError: Runnable? = null

    @Volatile private var camera: Camera? = null
    @Volatile private var imageCapture: ImageCapture? = null
    @Volatile private var analyzerToken = NO_ANALYZER
    @Volatile private var targetRotation = Surface.ROTATION_0
    @Volatile private var minZoom = 1f

    @Volatile private var flashMode = FlashMode.OFF

    /** What the user has set. The camera forgets both whenever it closes, so they are applied each time it opens. */
    @Volatile private var wantedZoom: Float? = null
    @Volatile private var wantedExposure: Int? = null

    /** Quarter turns clockwise the phone is held from upright: the photo is turned to match, the preview isn't. */
    @Volatile var quarterTurns = 0

    /** The lifecycle of the screen that is bound, and whether that screen has left while a photo was being taken. */
    private var cameraLifecycle: CameraLifecycle? = null
    private var takingPhoto = false
    private var releaseAfterPhoto = false

    // ------------------------------------------------------------------ analysis-thread state

    private val converter = FrameConverter()
    private val timestamps = MonotonicTimestamps()

    private val zoomObserver = Observer<ZoomState> { state -> onZoomState(state) }
    private val cameraStateObserver = Observer<CameraState> { state -> onCameraState(state) }

    /**
     * (Re)binds all use cases. Safe to call again to switch lens or aspect.
     *
     * Binds synchronously when CameraX is initialised and the view is laid out, and throws a
     * [PoseCameraException] if that fails. Otherwise the bind completes as soon as both are ready, and a failure
     * is reported through [error]. Falls back to the other lens if the requested one doesn't exist ([lens]
     * reports the lens actually in use).
     *
     * @param onFrame receives (uprightBitmap, timestampMs); called on a background thread
     */
    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lens: Lens,
        aspect: SceneAspect,
        onFrame: (Bitmap, Long) -> Unit,
    ) {
        if (!isMainThread()) {
            mainHandler.post { runCatching { bind(lifecycleOwner, previewView, lens, aspect, onFrame) } }
            return
        }
        // A retry starts clean: the screen shows the preview again instead of the problem.
        _error.value = null
        releaseAfterPhoto = false
        if (lens != _lens.value) {
            wantedZoom = null
            wantedExposure = null
        }
        val lifecycle = cameraLifecycle?.takeIf { it.screen === lifecycleOwner } ?: CameraLifecycle(lifecycleOwner).also { cameraLifecycle = it }
        val request = BindRequest(++bindGeneration, lifecycle, previewView, lens, aspect, onFrame)
        attemptBind(request, rethrow = true)
    }

    fun setFlash(mode: FlashMode) {
        flashMode = mode
        imageCapture?.let(::applyFlash)
    }

    /** @param ratio 1..maxZoom */
    fun setZoom(ratio: Float) {
        if (ratio.isNaN()) return
        wantedZoom = ratio
        val cam = camera ?: return
        val max = _maxZoom.value.coerceAtLeast(1f)
        val min = minZoom.coerceIn(0.1f, 1f)
        try {
            cam.cameraControl.setZoomRatio(ratio.coerceIn(min, max))
        } catch (e: Exception) {
            Log.w(TAG, "setZoom failed", e)
        }
    }

    /** Exposure compensation index within [exposureRange]. */
    fun setExposure(index: Int) {
        wantedExposure = index
        val cam = camera ?: return
        val range = _exposureRange.value
        if (range.first == range.last) return // unsupported
        try {
            cam.cameraControl.setExposureCompensationIndex(index.coerceIn(range))
        } catch (e: Exception) {
            Log.w(TAG, "setExposure failed", e)
        }
    }

    private fun applyWanted() {
        wantedZoom?.let(::setZoom)
        wantedExposure?.let(::setExposure)
    }

    /** Tap-to-focus at view coordinates. */
    fun focusAt(previewView: PreviewView, x: Float, y: Float) {
        if (!isMainThread()) {
            mainHandler.post { focusAt(previewView, x, y) }
            return
        }
        val cam = camera ?: return
        try {
            val point = previewView.meteringPointFactory.createPoint(x, y)
            val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                .setAutoCancelDuration(FOCUS_AUTO_CANCEL_SECONDS, TimeUnit.SECONDS)
                .build()
            // The future fails harmlessly (e.g. fixed-focus lens or camera closing); nothing to handle.
            cam.cameraControl.startFocusAndMetering(action)
        } catch (e: Exception) {
            Log.w(TAG, "Tap to focus failed", e)
        }
    }

    /**
     * Takes a FULL-RESOLUTION photo with ImageCapture (never a preview frame) and saves it to MediaStore under
     * Pictures/Poseit (JPEG). The overlay is never part of the photo.
     *
     * A camera that hangs (stuck focus or flash, a lost picture) gets one more try that waits for neither ([quickCapture]).
     * If that fails too, the camera is started again, so that the next photo works. However late a picture arrives, only
     * one is saved ([firstPhoto]).
     * @param mirror save horizontally mirrored (used for front camera when the user prefers mirrored selfies)
     * @param onStarted called on the main thread when an exposure actually starts (after CameraX's focus / exposure
     *   convergence), the moment for shutter feedback; a second time if the photo has to be taken again
     * @return the content Uri of the saved image
     * @throws PhotoNotSavedException if it couldn't be written
     * @throws Exception if there is no photo for another reason
     */
    suspend fun takePhoto(mirror: Boolean, onStarted: () -> Unit = {}): Uri = withContext(NonCancellable + Dispatchers.Main.immediate) {
        val capture = imageCapture ?: throw PoseCameraException("The camera isn't ready yet")
        val lifecycle = cameraLifecycle
        takingPhoto = true
        lifecycle?.held = true
        val picture = try {
            takePicture(capture, mirror, onStarted)
        } finally {
            takingPhoto = false
            if (releaseAfterPhoto) {
                releaseAfterPhoto = false
                releaseUseCases()
            }
            lifecycle?.held = false
        }
        try {
            withContext(Dispatchers.IO) { photoSaver.save(picture) }
        } catch (e: Exception) {
            throw PhotoNotSavedException(e)
        }
    }

    /** The picture in a file of its own, not yet in the gallery. */
    private suspend fun takePicture(capture: ImageCapture, mirror: Boolean, onStarted: () -> Unit): File {
        val flash = capture.flashMode != ImageCapture.FLASH_MODE_OFF
        val picture = try {
            firstPhoto(
                photoSaver.folder,
                Shot(if (flash) FLASH_PHOTO_MS else PHOTO_MS) { file -> expose(capture, file, mirror, onStarted) },
                Shot(PHOTO_MS) { file -> quickCapture(capture)?.let { expose(it, file, mirror, onStarted) } ?: false },
            )
        } catch (e: ImageCaptureException) {
            throw if (e.imageCaptureError == ImageCapture.ERROR_FILE_IO) PhotoNotSavedException(e) else e
        } catch (e: IOException) {
            throw PhotoNotSavedException(e)
        } finally {
            imageCapture?.let(::applyFlash)
        }
        if (picture == null) {
            Log.e(TAG, "Still no photo, starting the camera again")
            restart()
            throw PoseCameraException("The camera took too long")
        }
        return picture
    }

    /**
     * One exposure into [file]: false when nothing came of it.
     * @throws ImageCaptureException when trying again wouldn't help
     */
    private suspend fun expose(capture: ImageCapture, file: File, mirror: Boolean, onStarted: () -> Unit): Boolean {
        capture.targetRotation = turnedRotation(targetRotation, quarterTurns)
        val options = ImageCapture.OutputFileOptions.Builder(file)
            .setMetadata(ImageCapture.Metadata().apply { isReversedHorizontal = mirror })
            .build()
        return suspendCancellableCoroutine { cont ->
            capture.takePicture(
                options,
                mainExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    private var started = false

                    private fun notifyStarted() {
                        if (started || !cont.isActive) return
                        started = true
                        try {
                            onStarted()
                        } catch (e: Exception) {
                            Log.w(TAG, "Shutter feedback failed", e)
                        }
                    }

                    override fun onCaptureStarted() = notifyStarted()

                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        // Fallback in case onCaptureStarted wasn't delivered.
                        notifyStarted()
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        if (!cont.isActive) return // given up meanwhile
                        Log.e(TAG, "Photo capture failed (${exception.imageCaptureError})", exception)
                        when (exception.imageCaptureError) {
                            ImageCapture.ERROR_CAPTURE_FAILED, ImageCapture.ERROR_UNKNOWN -> cont.resume(false)
                            // No space left, or the camera was taken away.
                            else -> cont.resumeWithException(exception)
                        }
                    }
                },
            )
        }
    }

    /**
     * Replaces [stuck], and with it whatever it is still waiting for, by a capture that waits for nothing: no flash, no
     * focusing. The preview goes on. Null when the camera isn't bound any more or doesn't take it.
     */
    private fun quickCapture(stuck: ImageCapture): ImageCapture? {
        val request = current ?: return null
        val setup = photoSetup ?: return null
        val provider = currentProviderOrNull() ?: return null
        if (imageCapture !== stuck) return null
        Log.w(TAG, "No photo yet, trying once more")
        return try {
            camera?.cameraControl?.run {
                cancelFocusAndMetering()
                if (_hasFlash.value) enableTorch(false) // what some phones use as flash
            }
            val quick = setup.newCapture(true)
            provider.unbind(stuck)
            val group = UseCaseGroup.Builder().setViewPort(setup.viewPort).addUseCase(quick).build()
            provider.bindToLifecycle(request.lifecycleOwner, setup.lens.selector, group)
            quick.also { imageCapture = it }
        } catch (e: Exception) {
            Log.w(TAG, "The camera doesn't take another capture", e)
            null
        }
    }

    /** Lets go of the camera, after the photo that is being taken. */
    fun unbind() {
        if (!isMainThread()) {
            mainHandler.post { unbind() }
            return
        }
        bindGeneration++
        current = null
        mainHandler.removeCallbacks(previewWatch)
        if (takingPhoto) releaseAfterPhoto = true else releaseUseCases()
    }

    /** Binds the same request once more, e.g. after the camera hung. */
    private fun restart() {
        val request = current ?: return
        attemptBind(request.again(++bindGeneration), rethrow = false)
    }

    // ------------------------------------------------------------------ binding

    private class BindRequest(
        val generation: Int,
        val lifecycleOwner: LifecycleOwner,
        val previewView: PreviewView,
        val lens: Lens,
        val aspect: SceneAspect,
        val onFrame: (Bitmap, Long) -> Unit,
        /** The camera has already been started a second time for this request. */
        val restarted: Boolean = false,
    ) {
        /** Set once bound, so that two reasons to try again don't bind twice. */
        var bound = false

        fun again(generation: Int) = BindRequest(generation, lifecycleOwner, previewView, lens, aspect, onFrame, restarted = true)
    }

    private fun attemptBind(request: BindRequest, rethrow: Boolean) {
        if (request.generation != bindGeneration || request.bound) return // superseded or unbound meanwhile
        try {
            if (request.lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED) return
            val provider = readyProvider()
            if (provider == null) {
                providerFuture?.addListener({ attemptBind(request, rethrow = false) }, mainExecutor)
                mainHandler.postDelayed({ if (request.generation == bindGeneration && !request.bound && _error.value == null) _error.value = NO_PICTURE }, INIT_PATIENCE_MS)
                return
            }
            val viewPort = viewPortFor(request.previewView, request.aspect)
            if (viewPort == null) {
                // Not laid out or attached yet: look again in a moment, as long as somebody wants this binding.
                mainHandler.postDelayed({ attemptBind(request, rethrow = false) }, LAYOUT_RETRY_MS)
                return
            }
            performBind(provider, request, viewPort)
            request.bound = true
            current = request
            watchPreview()
        } catch (e: Exception) {
            val failure = e as? PoseCameraException ?: PoseCameraException("Couldn't start the camera", e)
            Log.e(TAG, failure.message, e)
            releaseUseCases()
            current = null
            _error.value = failure.message
            if (rethrow) throw failure
        }
    }

    private fun performBind(provider: ProcessCameraProvider, request: BindRequest, viewPort: ViewPort) {
        val lens = resolveLens(provider, request.lens)
            ?: throw PoseCameraException("No camera is available on this device")
        releaseUseCases(provider)

        val rotation = request.previewView.display?.rotation ?: Surface.ROTATION_0
        analyzerToken = request.generation
        val useCases = StreamPlan.entries.firstNotNullOfOrNull { plan -> tryPlan(plan, provider, request, viewPort, lens, rotation) }
            ?: throw PoseCameraException("This phone's camera can't be used")
        val boundCamera = useCases.camera
        camera = boundCamera
        preview = useCases.preview
        imageCapture = useCases.capture
        photoSetup = PhotoSetup(lens, viewPort) { quick -> photoCapture(useCases.plan, request.aspect, rotation, quick) }
        imageAnalysis = useCases.analysis
        targetRotation = rotation
        _lens.value = lens
        _analysing.value = useCases.analysis != null
        _error.value = null

        val info = boundCamera.cameraInfo
        _hasFlash.value = info.hasFlashUnit()
        val exposure = info.exposureState
        if (exposure.isExposureCompensationSupported) {
            val range = exposure.exposureCompensationRange
            _exposureRange.value = range.lower..range.upper
        } else {
            _exposureRange.value = 0..0
        }
        info.zoomState.value?.let(::onZoomState)
        info.zoomState.observe(request.lifecycleOwner, zoomObserver)
        info.cameraState.observe(request.lifecycleOwner, cameraStateObserver)
        observedInfo = info

        applyFlash(useCases.capture)
        applyWanted()
    }

    /** What is asked of the camera, the best first. */
    private enum class StreamPlan(val analysis: Size?, val fullPhoto: Boolean) {
        BEST(Size(640, 480), fullPhoto = true),

        /** Older cameras can't stream frames beside their largest photo. */
        SMALLER_PHOTO(Size(640, 480), fullPhoto = false),
        SMALLER_FRAMES(Size(320, 240), fullPhoto = false),

        /** No pose detection, but the camera works. */
        PHOTO_ONLY(null, fullPhoto = true),
        SMALL_PHOTO_ONLY(null, fullPhoto = false),
    }

    private class UseCases(val plan: StreamPlan, val camera: Camera, val preview: Preview, val capture: ImageCapture, val analysis: ImageAnalysis?)

    /** How the bound camera takes photos, to make its [ImageCapture] once more. */
    private class PhotoSetup(val lens: Lens, val viewPort: ViewPort, val newCapture: (quick: Boolean) -> ImageCapture)

    /** Binds [plan], or returns null when this camera doesn't support it. */
    private fun tryPlan(
        plan: StreamPlan,
        provider: ProcessCameraProvider,
        request: BindRequest,
        viewPort: ViewPort,
        lens: Lens,
        rotation: Int,
    ): UseCases? {
        val wide = request.aspect == SceneAspect.RATIO_9_16
        val ratio = if (wide) AspectRatio.RATIO_16_9 else AspectRatio.RATIO_4_3
        val preview = Preview.Builder()
            .setResolutionSelector(resolutionSelector(ratio, null))
            .setTargetRotation(rotation)
            .build()
        // Quality waits for focus and exposure, which a photo taken by the clock needs. Phones that hang there run into the
        // time limit of takePhoto and get the quicker mode from then on.
        val capture = photoCapture(plan, request.aspect, rotation, quick = request.restarted)
        val analysis = plan.analysis?.let { size ->
            ImageAnalysis.Builder()
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(
                    resolutionSelector(
                        ratio,
                        ResolutionStrategy(
                            if (wide) Size(size.width, size.width * 9 / 16) else size,
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    ),
                )
                .setTargetRotation(rotation)
                .build()
        }
        val group = UseCaseGroup.Builder().setViewPort(viewPort).addUseCase(preview).addUseCase(capture)
        analysis?.let(group::addUseCase)
        return try {
            val camera = provider.bindToLifecycle(request.lifecycleOwner, lens.selector, group.build())
            // Only now, so that a plan that fails never touches the view or the analysis thread.
            preview.setSurfaceProvider(request.previewView.surfaceProvider)
            analysis?.setAnalyzer(analysisExecutor, FrameAnalyzer(request.generation, request.onFrame))
            if (plan != StreamPlan.BEST) Log.w(TAG, "Camera bound with $plan")
            UseCases(plan, camera, preview, capture, analysis)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "$plan isn't supported by the $lens camera", e)
            runCatching { provider.unbind(*listOfNotNull<UseCase>(preview, capture, analysis).toTypedArray()) }
            null
        }
    }

    private fun photoCapture(plan: StreamPlan, aspect: SceneAspect, rotation: Int, quick: Boolean): ImageCapture {
        val wide = aspect == SceneAspect.RATIO_9_16
        val size = if (plan.fullPhoto) {
            ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY
        } else {
            ResolutionStrategy(if (wide) Size(1920, 1080) else Size(1920, 1440), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
        }
        return ImageCapture.Builder()
            .setCaptureMode(if (quick) ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY else ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(JPEG_QUALITY)
            .setResolutionSelector(resolutionSelector(if (wide) AspectRatio.RATIO_16_9 else AspectRatio.RATIO_4_3, size))
            .setTargetRotation(rotation)
            .build()
    }

    // ------------------------------------------------------------------ is there a picture

    private var blackChecks = 0

    /** Notices a camera that is bound and says nothing, but never shows a picture. */
    private val previewWatch: Runnable = object : Runnable {
        override fun run() {
            val request = current ?: return
            val inFront = request.lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            val streaming = request.previewView.previewStreamState.value == PreviewView.StreamState.STREAMING
            when {
                !inFront -> blackChecks = 0
                streaming -> {
                    blackChecks = 0
                    if (_error.value == NO_PICTURE) _error.value = null
                }
                ++blackChecks == BLACK_CHECKS && _error.value == null ->
                    if (request.restarted) {
                        _error.value = NO_PICTURE
                    } else {
                        Log.w(TAG, "The preview stays black, starting the camera again")
                        restart()
                        return // the new binding watches itself
                    }
            }
            mainHandler.postDelayed(this, WATCH_MS)
        }
    }

    private fun watchPreview() {
        blackChecks = 0
        mainHandler.removeCallbacks(previewWatch)
        mainHandler.postDelayed(previewWatch, WATCH_MS)
    }

    // ------------------------------------------------------------------ letting go

    /** Unbinds only this instance's use cases (another screen's camera may be bound to the same provider). */
    private fun releaseUseCases(provider: ProcessCameraProvider? = currentProviderOrNull()) {
        observedInfo?.let { info ->
            info.zoomState.removeObserver(zoomObserver)
            info.cameraState.removeObserver(cameraStateObserver)
        }
        observedInfo = null
        passingError?.let(mainHandler::removeCallbacks)
        passingError = null
        analyzerToken = NO_ANALYZER
        imageAnalysis?.clearAnalyzer()
        val useCases = listOfNotNull<UseCase>(preview, imageCapture, imageAnalysis)
        if (provider != null && useCases.isNotEmpty()) {
            try {
                provider.unbind(*useCases.toTypedArray())
            } catch (e: Exception) {
                Log.w(TAG, "Unbinding use cases failed", e)
            }
        }
        camera = null
        preview = null
        imageCapture = null
        photoSetup = null
        imageAnalysis = null
    }

    /**
     * The ViewPort of [previewView] (null until it is attached and laid out). If the view's shape doesn't match
     * the requested [aspect] (e.g. it is still being resized), a ViewPort with the requested aspect is used
     * instead so the photo and the analysed frames always have the aspect the matcher assumes.
     */
    private fun viewPortFor(previewView: PreviewView, aspect: SceneAspect): ViewPort? {
        val fromView = previewView.viewPort ?: return null
        val viewRatio = fromView.aspectRatio.toFloat()
        if (abs(viewRatio - aspect.ratio) <= aspect.ratio * VIEWPORT_ASPECT_TOLERANCE) return fromView
        return ViewPort.Builder(aspect.rational, fromView.rotation)
            .setScaleType(fromView.scaleType)
            .setLayoutDirection(fromView.layoutDirection)
            .build()
    }

    private fun resolutionSelector(ratio: Int, strategy: ResolutionStrategy?): ResolutionSelector =
        ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy(ratio, AspectRatioStrategy.FALLBACK_RULE_AUTO))
            .apply { if (strategy != null) setResolutionStrategy(strategy) }
            .build()

    private fun resolveLens(provider: ProcessCameraProvider, wanted: Lens): Lens? {
        fun available(lens: Lens) = try {
            provider.hasCamera(lens.selector)
        } catch (e: Exception) {
            false
        }
        val other = if (wanted == Lens.BACK) Lens.FRONT else Lens.BACK
        return when {
            available(wanted) -> wanted
            available(other) -> other.also { Log.w(TAG, "No $wanted camera, using $other") }
            else -> null
        }
    }

    private fun applyFlash(capture: ImageCapture) {
        val mode = if (_hasFlash.value) {
            when (flashMode) {
                FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
                FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            }
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
        try {
            capture.flashMode = mode
        } catch (e: Exception) {
            Log.w(TAG, "setFlash failed", e)
        }
    }

    private fun onZoomState(state: ZoomState) {
        minZoom = state.minZoomRatio
        _maxZoom.value = state.maxZoomRatio.coerceAtLeast(1f)
    }

    private fun onCameraState(state: CameraState) {
        passingError?.let(mainHandler::removeCallbacks)
        passingError = null
        val error = state.error
        if (error == null && state.type == CameraState.Type.OPEN) applyWanted()
        when {
            error == null -> if (state.type == CameraState.Type.OPEN && _error.value != NO_PICTURE) _error.value = null
            error.type == CameraState.ErrorType.CRITICAL -> _error.value = describeCameraError(error.code)
            // CameraX keeps trying by itself. Coming back from another camera app this takes a moment every time.
            else -> passingError = Runnable { _error.value = describeCameraError(error.code) }
                .also { mainHandler.postDelayed(it, PASSING_ERROR_MS) }
        }
    }

    private fun describeCameraError(code: Int): String = when (code) {
        CameraState.ERROR_CAMERA_IN_USE, CameraState.ERROR_MAX_CAMERAS_IN_USE ->
            "The camera is being used by another app"
        CameraState.ERROR_CAMERA_DISABLED -> "The camera is disabled on this device"
        CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> "Turn off Do Not Disturb to use the camera"
        CameraState.ERROR_STREAM_CONFIG -> "This camera configuration isn't supported"
        else -> "The camera stopped. Close other camera apps and try again."
    }

    // ------------------------------------------------------------------ provider

    private fun requestProvider(): ListenableFuture<ProcessCameraProvider>? = try {
        ProcessCameraProvider.getInstance(appContext)
    } catch (e: Exception) {
        Log.e(TAG, "CameraX initialisation failed", e)
        null
    }

    /**
     * The provider if CameraX is initialised, null while initialising; throws if initialisation failed. A failed
     * initialisation is forgotten, so the next [bind] call retries it (never in a loop on its own).
     */
    private fun readyProvider(): ProcessCameraProvider? {
        val future = providerFuture
            ?: requestProvider()?.also { providerFuture = it }
            ?: throw PoseCameraException("The camera service is unavailable")
        if (!future.isDone) return null
        return try {
            future.get()
        } catch (e: Exception) {
            providerFuture = null
            throw PoseCameraException("Couldn't start the camera. Close other camera apps and try again.", e.cause ?: e)
        }
    }

    private fun currentProviderOrNull(): ProcessCameraProvider? {
        val future = providerFuture ?: return null
        return if (future.isDone) runCatching { future.get() }.getOrNull() else null
    }

    // ------------------------------------------------------------------ analysis

    private inner class FrameAnalyzer(
        private val token: Int,
        private val onFrame: (Bitmap, Long) -> Unit,
    ) : ImageAnalysis.Analyzer {
        override fun analyze(image: ImageProxy) {
            try {
                if (token != analyzerToken) return // unbound or rebound meanwhile
                val timestampMs = timestamps.next(image.imageInfo.timestamp / 1_000_000L)
                val frame = converter.convert(image) ?: return
                onFrame(frame, timestampMs)
            } catch (e: Exception) {
                Log.w(TAG, "Frame analysis failed", e)
            } catch (e: OutOfMemoryError) {
                converter.release()
                Log.w(TAG, "Out of memory while converting a frame", e)
            } finally {
                image.close()
            }
        }
    }

    private fun isMainThread() = Looper.myLooper() == Looper.getMainLooper()

    private val Lens.selector: CameraSelector
        get() = when (this) {
            Lens.BACK -> CameraSelector.DEFAULT_BACK_CAMERA
            Lens.FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
        }

    private val SceneAspect.rational: Rational
        get() = when (this) {
            SceneAspect.RATIO_3_4 -> Rational(3, 4)
            SceneAspect.RATIO_9_16 -> Rational(9, 16)
            SceneAspect.RATIO_1_1 -> Rational(1, 1)
        }

    private companion object {
        const val TAG = "PoseCamera"
        const val NO_ANALYZER = -1
        const val FOCUS_AUTO_CANCEL_SECONDS = 3L
        const val JPEG_QUALITY = 95

        /** A slow phone needs two or three seconds for a photo, and with the flash CameraX waits up to five for the light. */
        const val PHOTO_MS = 6_000L
        const val FLASH_PHOTO_MS = 10_000L
        const val LAYOUT_RETRY_MS = 50L
        const val INIT_PATIENCE_MS = 10_000L

        /** A preview that is black for three checks in a row while the screen is in front isn't coming. */
        const val WATCH_MS = 2_000L
        const val BLACK_CHECKS = 3
        const val NO_PICTURE = "The camera doesn't start. Close other camera apps and try again."
        const val PASSING_ERROR_MS = 1_500L

        /** Relative difference between the view's and the requested aspect that still counts as "the same". */
        const val VIEWPORT_ASPECT_TOLERANCE = 0.03f
    }
}
