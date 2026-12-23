package com.poseit.app.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.components.EmptyState
import com.poseit.app.ui.components.MainNavBar
import com.poseit.app.ui.components.MainTab
import com.poseit.app.ui.components.PoseCard
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.SectionTitle
import org.junit.Test

/** The shared parts on one page. */
class FoundationShots : Shots() {
    @Test fun parts() = shot("foundation") { Parts() }
    @Test fun partsDark() = shot("foundation", dark = true) { Parts() }

    @Composable
    private fun Parts() = Scaffold(bottomBar = { MainNavBar(MainTab.POSES) {} }) { pad ->
        Column(Modifier.padding(pad).fillMaxHeight()) {
            SectionTitle("Easy to start with", action = "See all")
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PoseCard(BuiltInPoses.all[0], {}, Modifier.weight(1f), favorite = true, onFavorite = {})
                PoseCard(BuiltInPoses.all[1].copy(id = "mine", name = "My drawn pose", source = PoseSource.DRAWN), {}, Modifier.weight(1f), onFavorite = {})
            }
            EmptyState(PoseitIcons.Favorite, "Nothing saved yet", "Tap the heart on a pose to keep it here.") { Button({}) { Text("Browse poses") } }
        }
    }
}
