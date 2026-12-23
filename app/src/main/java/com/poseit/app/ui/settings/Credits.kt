package com.poseit.app.ui.settings

import androidx.compose.runtime.Immutable
import com.poseit.app.data.PosePhoto

/** A licence whose full text ships in assets/licenses. [asset] is its path there, [url] its own page. */
@Immutable
internal data class Licence(val name: String, val asset: String, val url: String) {
    companion object {
        val Apache = Licence("Apache License 2.0", "licenses/Apache-2.0.txt", "https://www.apache.org/licenses/LICENSE-2.0")
        val Ofl = Licence("SIL Open Font License 1.1", "licenses/OFL-GoogleSansFlex.txt", "https://openfontlicense.org")
        val Bsd = Licence("BSD 3-Clause License", "licenses/BSD-3-Clause-Protobuf.txt", "https://opensource.org/license/bsd-3-clause")
        val Cc0 = Licence("CC0 1.0 Universal", "licenses/CC0-1.0.txt", "https://creativecommons.org/publicdomain/zero/1.0/")

        fun of(photo: PosePhoto) = Licence(photo.licence, photo.licenceTextPath, photo.licenceUrl)
    }
}

/** Something in the app that others made. */
@Immutable
internal data class Credit(val name: String, val by: String, val licence: Licence)

internal object Credits {
    val typeAndIcons = listOf(
        Credit("Google Sans Flex", "The typeface, by the Google Sans Flex Project Authors", Licence.Ofl),
        Credit("Material Symbols", "The icons, by Google", Licence.Apache),
    )
    val software = listOf(
        Credit("MediaPipe", "Finds people and their poses in the camera picture, with its Pose Landmarker models. By Google.", Licence.Apache),
        Credit("Protocol Buffers", "How MediaPipe hands over what it found. By Google.", Licence.Bsd),
        Credit("AndroidX", "Jetpack Compose, Material 3, CameraX, Navigation, DataStore and more. By the Android Open Source Project.", Licence.Apache),
        Credit("Kotlin", "The language, coroutines and serialization. By JetBrains and contributors.", Licence.Apache),
        Credit("Coil", "Loads pictures. By the Coil contributors.", Licence.Apache),
    )

    /** Every licence named here, for the test that its text ships. */
    val licences: List<Licence> = (typeAndIcons + software).map { it.licence }.distinct() + Licence.Cc0
}
