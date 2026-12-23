package com.poseit.app.detect

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.exifinterface.media.ExifInterface
import com.poseit.app.data.PoseSamples
import com.poseit.app.data.guidePhoto
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTemplate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** What the camera can lay over the preview for a pose, in the pose's own frame; null what it doesn't have. */
class GuideImage(val outline: ImageBitmap?, val picture: ImageBitmap?)

/**
 * Loads the guide of a pose off the main thread: for a built-in pose the cut-out sample picture and an outline made
 * from it, for a pose made from a photo the photo and the outline saved with it.
 *
 * The last few are kept, so swiping back and forth between poses is instant. A bitmap that leaves the cache is not
 * recycled, since the screen may still draw it; the garbage collector takes it.
 */
class GuideImages(context: Context) {

    private val appContext: Context = context.applicationContext ?: context

    private val cache = object : LinkedHashMap<String, GuideImage>(CACHED, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, GuideImage>?): Boolean = size > CACHED
    }

    /** The guide of [pose] if it is already loaded. */
    fun cached(pose: PoseTemplate): GuideImage? = synchronized(cache) { cache[pose.key] }

    suspend fun load(pose: PoseTemplate): GuideImage {
        cached(pose)?.let { return it }
        val image = if (pose.source == PoseSource.BUILT_IN) builtIn(pose) else own(pose)
        // A picture that failed to load may work the next time.
        if (image.outline != null || image.picture != null) synchronized(cache) { cache[pose.key] = image }
        return image
    }

    private val PoseTemplate.key: String get() = "$id|$referenceImage|$outlineImage"

    private suspend fun builtIn(pose: PoseTemplate): GuideImage {
        val cutout = PoseSamples.cutout(appContext, pose, minWidth = WIDTH) ?: return GuideImage(null, null)
        return withContext(Dispatchers.Default) {
            guarded("Could not draw the guide of ${pose.id}") {
                val picture = cutout.scaledTo(WIDTH)
                GuideImage(outline = outlineOf(picture, pose)?.asImageBitmap(), picture = picture.asImageBitmap())
            } ?: GuideImage(null, cutout.asImageBitmap())
        }
    }

    private suspend fun own(pose: PoseTemplate): GuideImage = withContext(Dispatchers.IO) {
        GuideImage(outline = decode(pose.outlineImage), picture = decode(pose.guidePhoto))
    }

    /** About 540 px across: sharp enough for a line over a moving picture, and cheap to scale with every frame. */
    private fun Bitmap.scaledTo(width: Int): Bitmap {
        val shortSide = minOf(this.width, height)
        if (shortSide <= width) return this
        val factor = width.toFloat() / shortSide
        return Bitmap.createScaledBitmap(this, (this.width * factor).roundToInt(), (height * factor).roundToInt(), true)
    }

    private fun outlineOf(cutout: Bitmap, pose: PoseTemplate): Bitmap? {
        val w = cutout.width
        val h = cutout.height
        val pixels = IntArray(w * h)
        cutout.getPixels(pixels, 0, w, 0, 0, w, h)
        val mask = BooleanArray(pixels.size) { pixels[it] ushr 24 > SOLID_ALPHA }
        // The picture has the pose's own frame, so its joints say where the faces are.
        val faces = pose.figures.flatMap { f ->
            val radius = FACE_RADIUS * f.estimatedUnit(pose.frameAspect) * h
            listOfNotNull(f[Joint.NOSE], f[Joint.LEFT_EYE], f[Joint.RIGHT_EYE]).map { InnerLines.Blank(it.x * w, it.y * h, radius) }
        }
        val line = GuideRenderer.render(mask, w, h, GuideRenderer.CAMERA, InnerLines.find(pixels, mask, w, h, faces)) ?: return null
        return Bitmap.createBitmap(line, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Decodes a saved guide image, downsampled and upright. Null if missing or broken. */
    private fun decode(path: String?): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.isFile || !file.canRead()) {
            Log.w(TAG, "Guide image missing: ${file.name}")
            return null
        }
        return guarded("Could not decode the guide image ${file.name}") {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_OWN_PX) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.let { upright(path, it).asImageBitmap() }
        }
    }

    private fun upright(path: String, bitmap: Bitmap): Bitmap {
        val exif = guarded("No EXIF data") { ExifInterface(path) } ?: return bitmap
        if (exif.rotationDegrees == 0 && !exif.isFlipped) return bitmap
        val matrix = Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private inline fun <T> guarded(problem: String, block: () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, problem, e)
        null
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, problem, e)
        null
    }

    private companion object {
        const val TAG = "GuideImages"
        const val CACHED = 5
        const val WIDTH = 540
        const val MAX_OWN_PX = 1280
        const val SOLID_ALPHA = 127

        /** In torso lengths, around the nose and the eyes: eyebrows and mouth too. */
        const val FACE_RADIUS = 0.17f
    }
}
