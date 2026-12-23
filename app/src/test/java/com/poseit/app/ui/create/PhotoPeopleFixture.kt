package com.poseit.app.ui.create

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.poseit.app.pose.Joint
import com.poseit.app.pose.detect.LandmarkMapping
import com.poseit.app.pose.detect.RawLandmark

/**
 * Real photos (the app's own, assets/pose_photos) with what the body-tracking model finds in them, recorded once
 * because its native code doesn't run in unit tests: joints in photo_people/landmarks.txt, one mask per person as PNG.
 */
internal object PhotoPeopleFixture {
    /** One woman walking towards the camera, whole body. */
    const val WALKING = "walk_toward_camera"

    /** A couple from behind, their feet cut off. */
    const val COUPLE = "couple_walk_hands"

    fun photo(context: Context, id: String): Bitmap =
        context.assets.open("pose_photos/$id.webp").use { BitmapFactory.decodeStream(it) }.copy(Bitmap.Config.ARGB_8888, false)

    /** Everyone in the photo, from left to right. */
    fun people(id: String): List<PhotoPerson> = resource("landmarks.txt").bufferedReader().readLines()
        .filter { it.startsWith("$id ") }
        .mapIndexed { i, line ->
            val coverage = coverage(BitmapFactory.decodeStream(resource("${id}_$i.png")))
            val landmarks = line.split(' ').drop(1).map { it.split(',').map(String::toFloat) }.map { (x, y, seen) -> RawLandmark(x, y, seen, seen) }
            PhotoPerson(LandmarkMapping.toScene(landmarks, coverage.width, coverage.height, coverage.width.toFloat() / coverage.height), coverage)
        }
        .sortedBy { it.skeleton[Joint.NOSE]!!.x }

    private fun resource(name: String) = checkNotNull(javaClass.getResourceAsStream("/photo_people/$name")) { name }

    private fun coverage(mask: Bitmap): Coverage {
        val pixels = IntArray(mask.width * mask.height)
        mask.getPixels(pixels, 0, mask.width, 0, 0, mask.width, mask.height)
        return Coverage(mask.width, mask.height, ByteArray(pixels.size) { (pixels[it] and 0xFF).toByte() })
    }
}
