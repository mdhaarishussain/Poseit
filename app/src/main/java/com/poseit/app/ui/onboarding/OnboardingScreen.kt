package com.poseit.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.poseit.app.appContainer
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.components.MainButton
import com.poseit.app.ui.components.PoseImage

/** The first screen of a new user, also reachable from Settings: what the app does, in three pictures. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val vm: OnboardingViewModel = viewModel(factory = viewModelFactory { initializer { OnboardingViewModel(context.appContainer.settingsRepository) } })
    val done by vm.done.collectAsStateWithLifecycle()
    LaunchedEffect(done) { if (done) onDone() }
    OnboardingContent(onStart = vm::finish)
}

@Composable
internal fun OnboardingContent(onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Pictures(Modifier.weight(1f).fillMaxWidth())
        Text(
            "Copy a pose.\nGet the shot.",
            Modifier.padding(start = 8.dp, top = 24.dp).semantics { heading() },
            style = MaterialTheme.typography.displaySmall,
        )
        Text(
            "Pick a picture, stand in front of the camera, and Poseit talks you into the pose and takes the photo.",
            Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 24.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MainButton("Choose a pose", onStart)
    }
}

/**
 * One tall picture and two smaller ones, each in its own shape, in the height the text leaves. Where that isn't enough
 * for two above each other (a short phone, large text), three tall ones side by side, so nobody loses their head.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Pictures(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val tall = maxHeight >= 340.dp
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Picture("walk_jacket_shoulder", Arch, Modifier.weight(1f).fillMaxHeight())
            if (tall) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Picture("selfie_peace", MaterialShapes.Cookie9Sided.toShape(), Modifier.fillMaxWidth().aspectRatio(1f), BiasAlignment(0f, -0.7f))
                    Picture("fun_tuck_jump", MaterialTheme.shapes.extraLarge, Modifier.weight(1f).fillMaxWidth())
                }
            } else {
                Picture("selfie_peace", CircleShape, Modifier.weight(1f).fillMaxHeight(), BiasAlignment(0.4f, 0f))
                Picture("fun_tuck_jump", MaterialTheme.shapes.extraLarge, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

private val Arch = RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomStartPercent = 18, bottomEndPercent = 18)

@Composable
private fun Picture(poseId: String, shape: Shape, modifier: Modifier, alignment: Alignment = Alignment.Center) {
    val pose = remember(poseId) { BuiltInPoses.byId(poseId) } ?: return
    PoseImage(pose, modifier, shape, alignment = alignment)
}
