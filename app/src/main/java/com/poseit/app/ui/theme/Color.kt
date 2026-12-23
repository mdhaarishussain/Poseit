package com.poseit.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * The Material 3 colour roles of Poseit, generated from one seed: coral. Screens use MaterialTheme.colorScheme and
 * nothing else; the only colours outside it are the two "you match" greens in [PoseitExtraColors].
 */

internal val PoseitLightColors = lightColorScheme(
    // Dark enough for text on every surface up to the containers (4.5:1).
    primary = Color(0xFFC92D08),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD2),
    onPrimaryContainer = Color(0xFF630F00),
    inversePrimary = Color(0xFFFFB4A3),
    secondary = Color(0xFF765847),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDFCE),
    onSecondaryContainer = Color(0xFF372013),
    tertiary = Color(0xFF00696C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF96F2F5),
    onTertiaryContainer = Color(0xFF002B2C),
    background = Color(0xFFFFF8F5),
    onBackground = Color(0xFF201A15),
    surface = Color(0xFFFFF8F5),
    onSurface = Color(0xFF201A15),
    surfaceVariant = Color(0xFFF4DECF),
    onSurfaceVariant = Color(0xFF5C4D42),
    inverseSurface = Color(0xFF362F29),
    inverseOnSurface = Color(0xFFFBEEE5),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF690005),
    outline = Color(0xFF857467),
    outlineVariant = Color(0xFFDDC8B9),
    surfaceBright = Color(0xFFFFF8F5),
    surfaceDim = Color(0xFFE4D8CF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFEF1E8),
    surfaceContainer = Color(0xFFF9ECE2),
    surfaceContainerHigh = Color(0xFFF3E6DD),
    surfaceContainerHighest = Color(0xFFEDE0D7),
    surfaceTint = Color(0xFFC92D08),
    scrim = Color(0xFF000000),
)

internal val PoseitDarkColors = darkColorScheme(
    primary = Color(0xFFFF8165),
    onPrimary = Color(0xFF450700),
    primaryContainer = Color(0xFF941B00),
    onPrimaryContainer = Color(0xFFFFE2DC),
    inversePrimary = Color(0xFFC92D08),
    secondary = Color(0xFFE5BFA9),
    onSecondary = Color(0xFF432B1C),
    secondaryContainer = Color(0xFF573C2D),
    onSecondaryContainer = Color(0xFFFFE3D4),
    tertiary = Color(0xFF79D5D8),
    onTertiary = Color(0xFF003738),
    tertiaryContainer = Color(0xFF004F52),
    onTertiaryContainer = Color(0xFF96F2F5),
    background = Color(0xFF18120D),
    onBackground = Color(0xFFF3E6DD),
    surface = Color(0xFF18120D),
    onSurface = Color(0xFFF3E6DD),
    surfaceVariant = Color(0xFF524439),
    onSurfaceVariant = Color(0xFFD7C3B4),
    inverseSurface = Color(0xFFEDE0D7),
    inverseOnSurface = Color(0xFF362F29),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA08D80),
    outlineVariant = Color(0xFF524439),
    surfaceBright = Color(0xFF3F3832),
    surfaceDim = Color(0xFF18120D),
    surfaceContainerLowest = Color(0xFF120D08),
    surfaceContainerLow = Color(0xFF201A15),
    surfaceContainer = Color(0xFF251E19),
    surfaceContainerHigh = Color(0xFF2F2923),
    surfaceContainerHighest = Color(0xFF3B332D),
    surfaceTint = Color(0xFFFF8165),
    scrim = Color(0xFF000000),
)

/** Colours Material has no role for. Read them from `PoseitTheme.extra`. */
@Immutable
data class PoseitExtraColors(
    /** The pose matches: the score ring, a corrected limb, "got it". Safe for text on surface. */
    val success: Color,
    val onSuccess: Color,
)

internal val LightExtras = PoseitExtraColors(success = Color(0xFF006829), onSuccess = Color.White)
internal val DarkExtras = PoseitExtraColors(success = Color(0xFF78DC87), onSuccess = Color(0xFF00390F))
