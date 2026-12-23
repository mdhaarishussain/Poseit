package com.poseit.app.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.poseit.app.data.PosePhoto
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.library.isWide
import com.poseit.app.ui.settings.PhotoCreditSheet
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/**
 * The pose's picture and, where there is one, a photo of someone real doing it, to swipe to. The photo always has its
 * credit under it (docs/POSE_PHOTOS.md).
 *
 * @param pager which of the two shows
 * @param mirrored shows the picture the other way round, never the photo
 * @param room how tall the pictures may be, everything included
 */
@Composable
internal fun PosePictures(pose: PoseTemplate, photo: PosePhoto?, pager: PagerState, mirrored: Boolean, room: Dp, modifier: Modifier = Modifier) {
    val width = LocalConfiguration.current.screenWidthDp.dp
    val full = width / pose.frameAspect
    val space = if (photo == null) room else room - CAPTION
    // Edge to edge, a sliver cropped at most. On a short phone whole in the middle of a panel, with space beside it for the
    // back and menu buttons, and a wide picture as a card: nobody loses head or feet.
    val edgeToEdge = !pose.isWide && space >= full * 0.92f
    val height = when {
        edgeToEdge -> minOf(full, space)
        pose.isWide -> (width - Dimens.screen * 2) / pose.frameAspect
        else -> minOf(space, (width - BUTTON_SPACE * 2) / pose.frameAspect).coerceAtLeast(MIN_HEIGHT)
    }
    val frame = when {
        edgeToEdge -> Modifier.fillMaxSize()
        pose.isWide -> Modifier.height(height).aspectRatio(pose.frameAspect).clip(MaterialTheme.shapes.extraLarge)
        else -> Modifier.height(height).aspectRatio(pose.frameAspect)
    }
    val panel = if (pose.isWide) Modifier else Modifier.clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
    Column(modifier) {
        HorizontalPager(pager, Modifier.fillMaxWidth().height(height).then(panel), key = { it }) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (page == 0) {
                    val flip by animateFloatAsState(if (mirrored) -1f else 1f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "flip")
                    PoseImage(pose, frame.graphicsLayer { scaleX = flip })
                } else if (photo != null) {
                    AsyncImage("file:///android_asset/${photo.assetPath}", photo.contentDescription, frame, contentScale = ContentScale.Crop)
                }
            }
        }
        if (photo != null) Caption(pager, photo, mirrored)
    }
}

private val CAPTION = 52.dp
private val MIN_HEIGHT = 240.dp

/** The width of a button in the top bar with the edge beside it. */
private val BUTTON_SPACE = 56.dp

/** Under the pictures: the way to the photo, or whose photo it is; and which of the two shows. */
@Composable
private fun Caption(pager: PagerState, photo: PosePhoto, mirrored: Boolean) {
    val scope = rememberCoroutineScope()
    var showCredit by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = CAPTION).padding(end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (pager.targetPage == 0) {
            TextButton({ scope.launch { pager.animateScrollToPage(1) } }, shapes = ButtonDefaults.shapes()) { Text("See a real photo") }
        } else {
            TextButton(
                { showCredit = true },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f, fill = false),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                Column(Modifier.weight(1f, fill = false)) {
                    Text(photo.attribution, style = MaterialTheme.typography.bodySmall)
                    if (mirrored) Text("The photo shows the original side.", style = MaterialTheme.typography.bodySmall)
                }
                Sym(PoseitIcons.Info, "About this photo", Modifier.padding(start = 8.dp).size(18.dp))
            }
        }
        Dots(pager)
    }
    if (showCredit) PhotoCreditSheet(photo, onDismiss = { showCredit = false })
}

@Composable
private fun Dots(pager: PagerState) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(pager.pageCount) { page ->
            val here = pager.targetPage == page
            Box(
                Modifier
                    .size(height = 8.dp, width = if (here) 20.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}
