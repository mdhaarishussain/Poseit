package com.poseit.app.ui.camera

import android.content.Context
import android.net.Uri
import android.view.accessibility.AccessibilityManager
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.delay

/** How long an untouched photo stays before it is kept. */
internal const val REVIEW_SECONDS = 4

/**
 * The photo just taken beside the picture it copies, and what to do with it. It is saved already: "Keep" goes on,
 * "Retake" deletes it.
 *
 * @param pose the pose that was copied, or null
 * @param poseMirrored shows its picture the way round the photo is
 * @param handsFree nobody may be near the phone: after [REVIEW_SECONDS] without a touch it keeps the photo by itself.
 *   Not with a screen reader: whoever listens and swipes doesn't touch the screen in a way that shows here.
 */
@Composable
internal fun PhotoReviewPanel(
    photo: Uri,
    ratio: Float,
    pose: PoseTemplate?,
    poseMirrored: Boolean,
    handsFree: Boolean,
    onKeep: () -> Unit,
    onRetake: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    var waiting by remember(photo) { mutableStateOf(handsFree && !context.readsScreenAloud()) }
    var secondsLeft by remember(photo) { mutableIntStateOf(REVIEW_SECONDS) }
    val keep by rememberUpdatedState(onKeep)
    LaunchedEffect(photo, waiting) {
        while (waiting && secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        if (waiting) keep()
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
            // The photo is where the preview was: the picture stops, nothing jumps.
            .padding(top = TopRowHeight, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
            AsyncImage(
                photo,
                "The photo you just took",
                Modifier.aspectRatio(ratio).clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentScale = ContentScale.Crop,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pose != null) PoseImage(pose, Modifier.height(80.dp).aspectRatio(3f / 4f), shape = MaterialTheme.shapes.medium, mirrored = poseMirrored)
            Text(
                if (waiting) "Keeping in ${secondsLeft.coerceAtLeast(1)}" else "Keep this one?",
                Modifier.weight(1f).semantics { heading(); liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = if (pose == null) TextAlign.Center else TextAlign.Start,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.screen),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onShare, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) { Sym(PoseitIcons.Share, "Share") }
            FilledTonalButton(onRetake, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                Text("Retake", style = MaterialTheme.typography.titleMedium)
            }
            Button(onKeep, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.2f).heightIn(min = 56.dp)) {
                Sym(PoseitIcons.Check, null)
                Text("Keep", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** A screen reader that says what a finger touches, such as TalkBack, is on. */
private fun Context.readsScreenAloud(): Boolean =
    getSystemService(AccessibilityManager::class.java)?.let { it.isEnabled && it.isTouchExplorationEnabled } == true
