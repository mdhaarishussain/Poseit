package com.poseit.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.poseit.app.data.PosePhoto
import com.poseit.app.data.PosePhotos
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

/**
 * The whole credit of one sample photo: author, the work's title where its licence asks for it, source page, licence
 * and what was changed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoCreditSheet(photo: PosePhoto, photos: PosePhotos, onReadLicence: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // The rows stand out from it as they do from a page.
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        PhotoCreditContent(photo, photos, onReadLicence, Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding())
    }
}

/** The inside of [PhotoCreditSheet]. */
@Composable
internal fun PhotoCreditContent(photo: PosePhoto, photos: PosePhotos, onReadLicence: () -> Unit, modifier: Modifier = Modifier) {
    val browser = LocalUriHandler.current
    var noBrowser by remember { mutableStateOf(false) }
    Column(modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Dimens.screen)) {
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
        if (noBrowser) {
            Text(NO_BROWSER, Modifier.padding(horizontal = Dimens.screen), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}
