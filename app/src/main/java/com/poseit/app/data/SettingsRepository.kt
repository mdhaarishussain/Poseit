package com.poseit.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.poseit.app.pose.match.MatchThresholds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.abs

/** What the camera draws over the preview to line up with. The sample picture in the corner is always there. */
enum class GuideStyle(val label: String) { OUTLINE("Outline"), PICTURE("See-through picture"), OFF("Off") }

/** How closely you have to match before the photo is taken. [threshold] is a match score, 0..1. */
enum class Strictness(val label: String, val threshold: Float) {
    EASY("Easy", MatchThresholds.EASY),
    NORMAL("Normal", MatchThresholds.NORMAL),
    STRICT("Strict", MatchThresholds.STRICT),
}

enum class GridType(val label: String) { NONE("Off"), THIRDS("Rule of thirds"), GOLDEN("Golden ratio"), CENTER("Centre cross") }

data class AppSettings(
    val voiceGuidance: Boolean = true,
    val autoCapture: Boolean = true,
    val strictness: Strictness = Strictness.NORMAL,
    val countdownSeconds: Int = 3,
    val guide: GuideStyle = GuideStyle.OUTLINE,
    /** true = MediaPipe "full" model (more accurate), false = "lite" (faster). */
    val accurateModel: Boolean = false,
    /** Save front-camera photos mirrored (like the preview) instead of true orientation. */
    val mirrorFrontPhotos: Boolean = false,
    val grid: GridType = GridType.THIRDS,
    val showLevel: Boolean = true,
    val haptics: Boolean = true,
    val shutterSound: Boolean = true,
    val onboardingDone: Boolean = false,
    /** Camera quick setting: a raised hand starts the self-timer. */
    val handRaise: Boolean = true,
    /** Camera quick setting "Hints are for": the name of a com.poseit.app.ui.camera.AudienceMode. */
    val audience: String = "AUTO",
    /** The short "how it works" card of the camera was read. */
    val cameraTipSeen: Boolean = false,
)

/** Countdown lengths offered by both Settings and the camera's quick settings, so each shows the other's choice. */
val COUNTDOWN_CHOICES = listOf(0, 2, 3, 5, 10)

/** The offered countdown closest to [seconds] (an exact match when it is one of [COUNTDOWN_CHOICES]). */
fun countdownChoiceFor(seconds: Int): Int = COUNTDOWN_CHOICES.minBy { abs(it - seconds) }

private val Context.settingsStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val voice = booleanPreferencesKey("voice")
        val auto = booleanPreferencesKey("auto_capture")
        // "threshold", "overlay_style", "overlay_opacity" and "live_skeleton" belonged to 1.2 and older: not read any more.
        val strictness = stringPreferencesKey("strictness")
        val guide = stringPreferencesKey("guide")
        val countdown = intPreferencesKey("countdown")
        val accurate = booleanPreferencesKey("accurate_model")
        val mirror = booleanPreferencesKey("mirror_front")
        val grid = stringPreferencesKey("grid")
        val level = booleanPreferencesKey("level")
        val haptics = booleanPreferencesKey("haptics")
        val sound = booleanPreferencesKey("shutter_sound")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val handRaise = booleanPreferencesKey("hand_raise")
        val audience = stringPreferencesKey("audience")
        val cameraTip = booleanPreferencesKey("camera_tip_seen")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsStore.edit { prefs ->
            val s = transform(prefs.toSettings())
            prefs[Keys.voice] = s.voiceGuidance
            prefs[Keys.auto] = s.autoCapture
            prefs[Keys.strictness] = s.strictness.name
            prefs[Keys.countdown] = s.countdownSeconds.coerceIn(0, 10)
            prefs[Keys.guide] = s.guide.name
            prefs[Keys.accurate] = s.accurateModel
            prefs[Keys.mirror] = s.mirrorFrontPhotos
            prefs[Keys.grid] = s.grid.name
            prefs[Keys.level] = s.showLevel
            prefs[Keys.haptics] = s.haptics
            prefs[Keys.sound] = s.shutterSound
            prefs[Keys.onboarding] = s.onboardingDone
            prefs[Keys.handRaise] = s.handRaise
            prefs[Keys.audience] = s.audience
            prefs[Keys.cameraTip] = s.cameraTipSeen
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            voiceGuidance = this[Keys.voice] ?: d.voiceGuidance,
            autoCapture = this[Keys.auto] ?: d.autoCapture,
            strictness = this[Keys.strictness]?.let { n -> Strictness.entries.firstOrNull { it.name == n } } ?: d.strictness,
            countdownSeconds = this[Keys.countdown] ?: d.countdownSeconds,
            guide = this[Keys.guide]?.let { n -> GuideStyle.entries.firstOrNull { it.name == n } } ?: d.guide,
            accurateModel = this[Keys.accurate] ?: d.accurateModel,
            mirrorFrontPhotos = this[Keys.mirror] ?: d.mirrorFrontPhotos,
            grid = this[Keys.grid]?.let { runCatching { GridType.valueOf(it) }.getOrNull() } ?: d.grid,
            showLevel = this[Keys.level] ?: d.showLevel,
            haptics = this[Keys.haptics] ?: d.haptics,
            shutterSound = this[Keys.sound] ?: d.shutterSound,
            onboardingDone = this[Keys.onboarding] ?: d.onboardingDone,
            handRaise = this[Keys.handRaise] ?: d.handRaise,
            audience = this[Keys.audience] ?: d.audience,
            cameraTipSeen = this[Keys.cameraTip] ?: d.cameraTipSeen,
        )
    }
}
