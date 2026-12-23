package com.poseit.app.ui.camera

import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long an untouched photo stays before it is kept. */
internal const val REVIEW_MILLIS = 4000

/**
 * The photo just taken, and what to do with it. It is saved already: "Keep" goes on, "Retake" deletes it.
 *
 * @param handsFree nobody may be near the phone: after [REVIEW_MILLIS] without a touch it keeps the photo by itself
 */
@Composable
internal fun PhotoReviewPanel(photo: Uri, ratio: Float, handsFree: Boolean, onKeep: () -> Unit, onRetake: () -> Unit, onShare: () -> Unit) {
    var waiting by remember(photo) { mutableStateOf(handsFree) }
    val time = remember(photo) { Animatable(1f) }
    val keep by rememberUpdatedState(onKeep)
    LaunchedEffect(photo, waiting) {
        if (!waiting) return@LaunchedEffect
        // The delay decides, not the animation, which ends at once where animations are switched off.
        launch { time.animateTo(0f, tween(REVIEW_MILLIS, easing = LinearEasing)) }
        delay(REVIEW_MILLIS.toLong())
        keep()
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    waiting = false
                }
            }
            .safeDrawingPadding()
            .padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.heightIn(min = TopRowHeight + 8.dp).padding(horizontal = Dimens.screen), contentAlignment = Alignment.Center) {
            Text(
                "Keep this one?",
                Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        Box(Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            AsyncImage(
                photo,
                "The photo you just took",
                Modifier.aspectRatio(ratio).clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentScale = ContentScale.Crop,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onShare, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) { Sym(PoseitIcons.Share, "Share") }
            FilledTonalButton(onRetake, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                Text("Retake", style = MaterialTheme.typography.titleMedium)
            }
            Button(onKeep, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.2f).heightIn(min = 56.dp)) {
                if (waiting) {
                    CircularProgressIndicator(
                        progress = { time.value },
                        modifier = Modifier.size(24.dp).clearAndSetSemantics {},
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 3.dp,
                        trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.24f),
                        gapSize = 0.dp,
                    )
                } else {
                    Sym(PoseitIcons.Check, null)
                }
                Text("Keep", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
