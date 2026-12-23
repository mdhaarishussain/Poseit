package com.poseit.app.ui.gallery

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.text.format.DateFormat
import androidx.compose.runtime.Immutable
import com.poseit.app.data.SavedPhoto
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** The photos taken on one calendar day. */
@Immutable
internal data class PhotoDay(val key: Long, val label: String, val photos: List<SavedPhoto>)

/** Groups [photos] (newest first) by local calendar day, keeping the order. */
internal fun groupByDay(photos: List<SavedPhoto>, now: Long = System.currentTimeMillis()): List<PhotoDay> {
    val cal = Calendar.getInstance()
    return photos.groupBy { startOfDay(cal, it.dateTakenMillis) }.map { (day, list) -> PhotoDay(day, dayLabel(day, now), list) }
}

/** "Today", "Yesterday", "Monday 21 December", or with the year when it is another one. */
internal fun dayLabel(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0L) return "No date"
    val cal = Calendar.getInstance()
    val day = startOfDay(cal, millis)
    val today = startOfDay(cal, now)
    // Not "today minus 24 hours": the day the clocks change is longer or shorter.
    val yesterday = cal.apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
    if (day == today) return "Today"
    if (day == yesterday) return "Yesterday"
    val sameYear = yearOf(cal, day) == yearOf(cal, today)
    val locale = Locale.getDefault()
    val pattern = DateFormat.getBestDateTimePattern(locale, if (sameYear) "EEEEdMMMM" else "dMMMMyyyy")
    return SimpleDateFormat(pattern, locale).format(Date(day))
}

/** "14:32" or "2:32 pm", as the phone is set. */
internal fun timeLabel(context: Context, millis: Long): String =
    if (millis <= 0L) "" else DateFormat.getTimeFormat(context).format(Date(millis))

/** What a screen reader says for a photo: "Photo, Yesterday, 14:32". [day] is its [dayLabel]. */
internal fun photoDescription(context: Context, photo: SavedPhoto, day: String = dayLabel(photo.dateTakenMillis)): String =
    listOf("Photo", day, timeLabel(context, photo.dateTakenMillis)).filter { it.isNotEmpty() }.joinToString(", ")

private fun yearOf(cal: Calendar, millis: Long): Int = cal.apply { timeInMillis = millis }.get(Calendar.YEAR)

private fun startOfDay(cal: Calendar, millis: Long): Long {
    if (millis <= 0L) return 0L
    cal.timeInMillis = millis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
