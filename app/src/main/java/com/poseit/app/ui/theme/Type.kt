package com.poseit.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.poseit.app.R

/** Google Sans Flex (OFL 1.1): the text cut for reading sizes, the display cut, a little rounder, for headings. */
private val TextFamily = FontFamily(
    Font(R.font.google_sans_flex_text_regular, FontWeight.Normal),
    Font(R.font.google_sans_flex_text_medium, FontWeight.Medium),
    Font(R.font.google_sans_flex_text_semibold, FontWeight.SemiBold),
)
private val DisplayFamily = FontFamily(
    Font(R.font.google_sans_flex_display_semibold, FontWeight.SemiBold),
    Font(R.font.google_sans_flex_display_bold, FontWeight.Bold),
)

/** Material 3's type scale and sizes, in Google Sans Flex; headings are heavier than the defaults. */
internal val PoseitTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold),
        displayMedium = displayMedium.copy(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold),
        displaySmall = displaySmall.copy(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold),
        headlineLarge = headlineLarge.copy(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = DisplayFamily, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = TextFamily, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = TextFamily, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontFamily = TextFamily),
        bodyMedium = bodyMedium.copy(fontFamily = TextFamily),
        bodySmall = bodySmall.copy(fontFamily = TextFamily),
        labelLarge = labelLarge.copy(fontFamily = TextFamily, fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontFamily = TextFamily, fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = TextFamily, fontWeight = FontWeight.Medium),
    )
}
