package com.poseit.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTemplate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The user's photo as a see-through guide: only while the pose is what the photo shows, not once its figures were changed. */
val PoseTemplate.guidePhoto: String? get() = referenceImage.takeIf { source == PoseSource.FROM_PHOTO }

/**
 * The sample picture of a pose: a person doing it. Every built-in pose has one, rendered from the pose itself
 * (tools/pose-renders; CC0 people, clothes and props), so it shows exactly what the camera checks. A pose made from the
 * user's own photo shows that photo. A drawn pose has no picture and falls back to the drawn figure.
 *
 * Pictures have the template's own frame and aspect ratio, so a joint at (x, y) in the template is at (x, y) in the
 * picture and in its cut-out.
 */
object PoseSamples {
    private const val TAG = "PoseSamples"
    private const val DIR = "pose_samples"

    /** What Coil loads for [pose], or null when it has no picture (draw the figure instead). */
    fun picture(pose: PoseTemplate): Any? = when {
        pose.source == PoseSource.BUILT_IN -> "file:///android_asset/$DIR/${pose.id}.webp"
        pose.referenceImage != null -> File(pose.referenceImage!!)
        else -> null
    }

    /**
     * The person or people (and what they lean or sit on) of a built-in [pose] on a transparent background, in the
     * pose's own frame; null when there is none or it can't be read. Decoded off the main thread, at least
     * [minWidth] px wide where the file allows.
     */
    suspend fun cutout(context: Context, pose: PoseTemplate, minWidth: Int = 720): Bitmap? {
        if (pose.source != PoseSource.BUILT_IN) return null
        val path = "$DIR/cut/${pose.id}.webp"
        return withContext(Dispatchers.IO) {
            try {
                val assets = context.applicationContext.assets
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= minWidth) sample *= 2
                assets.open(path).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No cut-out for ${pose.id}", e)
                null
            }
        }
    }
}
