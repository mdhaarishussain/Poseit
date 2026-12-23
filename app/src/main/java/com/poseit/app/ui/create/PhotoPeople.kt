package com.poseit.app.ui.create

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.poseit.app.detect.GuideRenderer
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.detect.LandmarkMapping
import com.poseit.app.pose.detect.RawLandmark
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Which pixels of a picture show someone: one value per pixel, row by row, 0 (not them) to 255 (them). */
internal class Coverage(val width: Int, val height: Int, private val values: ByteArray) {
    init {
        require(width > 0 && height > 0 && values.size >= width * height) { "Bad coverage: $width x $height, ${values.size} values" }
    }

    operator fun get(index: Int): Int = values[index].toInt() and 0xFF

    /** Whether the point ([x], [y]), 0..1 across and down the picture, is on this person. */
    fun contains(x: Float, y: Float): Boolean {
        if (x !in 0f..1f || y !in 0f..1f) return false
        val column = (x * width).toInt().coerceAtMost(width - 1)
        val row = (y * height).toInt().coerceAtMost(height - 1)
        return get(row * width + column) >= HALF
    }

    companion object {
        const val HALF = 128
    }
}

/**
 * Someone in a photo.
 * @param skeleton their joints, 0..1 across and down the photo
 * @param coverage the pixels they fill; null when only the joints are known
 */
internal class PhotoPerson(val skeleton: Skeleton, val coverage: Coverage?)

/**
 * Finds the people in a photo and cuts them out. The same model gives the joints and, person by person, the pixels they
 * cover, so one person of a group can be left out, and a busy background doesn't end up in the outline.
 * Everything here is blocking and slow (a second or two on a small phone): call it off the main thread.
 */
internal object PhotoPeople {

    private const val TAG = "PhotoPeople"
    private const val MODEL = "models/pose_landmarker_full.task"
    private const val MIN_CONFIDENCE = 0.5f

    /** Longest side of the picture the model gets, and of the cut-outs. It looks at 256 px of each person anyway. */
    private const val MAX_SIDE = 1024

    /** Everyone in [photo], at most [maxPeople], or null when body tracking doesn't work on this phone. */
    fun find(context: Context, photo: Bitmap, maxPeople: Int): List<PhotoPerson>? = try {
        landmarker(context, maxPeople).use { landmarker ->
            val input = scaledDown(photo)
            try {
                val result = landmarker.detect(BitmapImageBuilder(input).build())
                val masks = result.segmentationMasks().orElse(null).orEmpty()
                result.landmarks().take(maxPeople).mapIndexed { i, landmarks ->
                    val raw = landmarks.map { RawLandmark(it.x(), it.y(), it.visibility().orElse(1f), it.presence().orElse(1f)) }
                    PhotoPerson(
                        skeleton = LandmarkMapping.toScene(raw, input.width, input.height, input.width.toFloat() / input.height),
                        coverage = masks.getOrNull(i)?.let(::coverage),
                    )
                }
            } finally {
                if (input !== photo) input.recycle()
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Could not look for people in the photo", e)
        null
    } catch (e: LinkageError) {
        Log.e(TAG, "Body tracking isn't supported on this phone", e)
        null
    } catch (e: OutOfMemoryError) {
        Log.e(TAG, "Not enough memory to look for people in the photo", e)
        null
    }

    private fun landmarker(context: Context, maxPeople: Int): PoseLandmarker {
        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE)
            .setNumPoses(maxPeople)
            .setMinPoseDetectionConfidence(MIN_CONFIDENCE)
            .setMinPosePresenceConfidence(MIN_CONFIDENCE)
            .setOutputSegmentationMasks(true)
            .build()
        return PoseLandmarker.createFromOptions(context.applicationContext, options)
    }

    /** Reads a mask of 32-bit floats (0..1). Null when it isn't one; the joints are still good then. */
    private fun coverage(mask: MPImage): Coverage? = try {
        val floats = ByteBufferExtractor.extract(mask).order(ByteOrder.nativeOrder()).asFloatBuffer()
        floats.rewind()
        val size = mask.width * mask.height
        check(floats.remaining() >= size) { "Mask has ${floats.remaining()} values, expected $size" }
        Coverage(mask.width, mask.height, ByteArray(size) { (floats.get(it).coerceIn(0f, 1f) * 255f).toInt().toByte() })
    } catch (e: RuntimeException) {
        Log.w(TAG, "Could not read the cut-out of a person", e)
        null
    }

    private fun scaledDown(photo: Bitmap): Bitmap {
        val scale = MAX_SIDE.toFloat() / max(photo.width, photo.height)
        if (scale >= 1f) return photo
        return Bitmap.createScaledBitmap(photo, (photo.width * scale).roundToInt().coerceAtLeast(1), (photo.height * scale).roundToInt().coerceAtLeast(1), true)
    }

    /**
     * [people] cut out of [photo] with a white edge, on a transparent background, in the photo's own frame: laid over a
     * darkened photo it shows at a glance who was found. Null when their pixels aren't known.
     */
    fun cutout(photo: Bitmap, people: List<PhotoPerson>): Bitmap? {
        val covers = people.map { it.coverage ?: return null }
        val first = covers.firstOrNull() ?: return null
        val width = first.width
        val height = first.height
        // The model is sure about most pixels; sharpen the soft rim that is left into a clean edge.
        val white = IntArray(width * height) { i ->
            val alpha = ((strongest(covers, i) - 90) * 255 / 76).coerceIn(0, 255)
            Color.argb(alpha, 255, 255, 255)
        }
        val shape = Bitmap.createBitmap(white, width, height, Bitmap.Config.ARGB_8888)
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val edge = max(2f, max(width, height) * EDGE)
        for (step in 0 until EDGE_STEPS) {
            val angle = 2 * PI * step / EDGE_STEPS
            canvas.drawBitmap(shape, (edge * cos(angle)).toFloat(), (edge * sin(angle)).toFloat(), paint)
        }
        val layer = canvas.saveLayer(null, null)
        canvas.drawBitmap(photo, null, Rect(0, 0, width, height), paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        canvas.drawBitmap(shape, 0f, 0f, paint)
        canvas.restoreToCount(layer)
        shape.recycle()
        return result
    }

    /** The outline the camera shows as the guide for [people], in the photo's own frame; null when it can't be drawn. */
    fun outline(people: List<PhotoPerson>): Bitmap? {
        val covers = people.map { it.coverage ?: return null }
        val first = covers.firstOrNull() ?: return null
        val mask = BooleanArray(first.width * first.height) { i -> strongest(covers, i) >= Coverage.HALF }
        val pixels = GuideRenderer.render(mask, first.width, first.height) ?: return null
        return Bitmap.createBitmap(pixels, first.width, first.height, Bitmap.Config.ARGB_8888)
    }

    private fun strongest(covers: List<Coverage>, index: Int): Int {
        var most = 0
        for (cover in covers) most = max(most, cover[index])
        return most
    }

    /** Width of the white edge as a fraction of the longest side. */
    private const val EDGE = 0.006f
    private const val EDGE_STEPS = 16
}
