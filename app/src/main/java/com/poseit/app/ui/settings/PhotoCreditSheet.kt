package com.poseit.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.poseit.app.appContainer
import com.poseit.app.data.PosePhoto
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

/**
 * The full credit of a sample photo, wherever the photo shows. Its licences ask for all of it (docs/POSE_PHOTOS.md): the
 * author, the work's title where the licence says so, the page it is from, the licence with its text and its page, and what
 * was changed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoCreditSheet(photo: PosePhoto, onDismiss: () -> Unit) {
    var reading by rememberSaveable(photo.poseId) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // The rows stand out from it as they do from a page.
        containerColor = MaterialTheme.colorScheme.surface,
        // From the licence back goes to the credit first.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !reading),
    ) {
        BackHandler(reading) { reading = false }
        if (reading) PhotoLicence(photo, onBack = { reading = false }) else PhotoCredit(photo, onReadLicence = { reading = true })
    }
}

@Composable
internal fun PhotoCredit(photo: PosePhoto, onReadLicence: () -> Unit) {
    val photos = LocalContext.current.appContainer.posePhotos
    val browser = LocalUriHandler.current
    var noBrowser by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Dimens.screen)) {
        Row(
            Modifier.padding(horizontal = Dimens.screen),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoThumb(photo, photos, Modifier.height(if (photo.isLandscape) 96.dp else 144.dp).aspectRatio(photo.aspect), MaterialTheme.shapes.large)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(photo.poseName, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                Text(photo.attribution, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val title = photo.titleForDisplay.takeIf { photo.titleRequired }
        val rows = buildList<ListRow> {
            if (title != null) add { shapes -> InfoRow("Original title", shapes, text = title) }
            add { shapes -> InfoRow("Author", shapes, text = photo.authorForDisplay) }
            add { shapes ->
                ActionRow("Source", shapes, { noBrowser = !browser.tryOpen(photo.pageUrl) }, text = photo.source, trailing = { Sym(PoseitIcons.OpenInNew, "Opens in your browser") })
            }
            add { shapes -> ActionRow("Licence", shapes, onReadLicence, text = photo.licence, trailing = { Sym(PoseitIcons.ChevronRight, null) }) }
            add { shapes -> InfoRow("Changes", shapes, text = photo.changesSentence) }
        }
        RowGroup(title = null, rows = rows)
        if (noBrowser) NoBrowser()
    }
}

/** The licence's text in place of the credit, with the way to its page. */
@Composable
internal fun PhotoLicence(photo: PosePhoto, onBack: () -> Unit) {
    val photos = LocalContext.current.appContainer.posePhotos
    val licence = remember(photo) { Licence.of(photo) }
    var noBrowser by remember { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBack)
            Text(licence.name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            WebPageButton(licence.url, onNoBrowser = { noBrowser = true })
        }
        if (noBrowser) NoBrowser()
        LicenceBody(
            licence,
            photos,
            Modifier.fillMaxWidth(),
            PaddingValues(start = Dimens.screen, end = Dimens.screen, top = 8.dp, bottom = Dimens.section),
        )
    }
}

@Composable
private fun NoBrowser() =
    Text(NO_BROWSER, Modifier.padding(horizontal = Dimens.screen), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
