package com.poseit.app.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/**
 * The full credit of a photo: who made it, where it is from, its licence (the page and the full text) and what was
 * changed. Its licences ask for it (docs/POSE_PHOTOS.md).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoCreditSheet(photo: PosePhoto, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) { PhotoCredit(photo) }
    }
}

@Composable
internal fun PhotoCredit(photo: PosePhoto) {
    var readingLicence by rememberSaveable(photo.poseId) { mutableStateOf(false) }
    if (readingLicence) LicencePage(photo, onBack = { readingLicence = false }) else Credit(photo, onReadLicence = { readingLicence = true })
}

@Composable
private fun Credit(photo: PosePhoto, onReadLicence: () -> Unit) {
    val browser = LocalUriHandler.current
    var noBrowser by remember { mutableStateOf(false) }
    fun open(url: String) {
        // Throws when no app on the phone opens web pages.
        noBrowser = runCatching { browser.openUri(url) }.isFailure
    }
    Text("About this photo", Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    Text(
        photo.attribution,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val title = photo.titleForDisplay
    if (photo.titleRequired && title != null) CreditRow("Original title", title)
    CreditRow("Photographer", photo.authorForDisplay)
    CreditRow("From", photo.source, opensPage = true) { open(photo.pageUrl) }
    CreditRow("Licence", photo.licence, opensPage = true) { open(photo.licenceUrl) }
    CreditRow("Licence text", "Read it here", onClick = onReadLicence)
    CreditRow("What was changed", photo.changesSentence)
    if (noBrowser) {
        Text(
            "No app on this phone opens web pages.",
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun CreditRow(label: String, value: String, opensPage: Boolean = false, onClick: (() -> Unit)? = null) {
    ListItem(
        headlineContent = { Text(value) },
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        overlineContent = { Text(label) },
        trailingContent = when {
            opensPage -> ({ Sym(PoseitIcons.OpenInNew, "Opens in your browser") })
            onClick != null -> ({ Sym(PoseitIcons.ChevronRight, null) })
            else -> null
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun LicencePage(photo: PosePhoto, onBack: () -> Unit) {
    val photos = LocalContext.current.appContainer.posePhotos
    val text by produceState("", photo.licenceTextPath) {
        value = runCatching { photos.licenceText(photo.licenceTextPath) }.getOrDefault("The text could not be read. It is also at ${photo.licenceUrl}")
    }
    Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        BackButton(onBack)
        Text(photo.licence, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    }
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
}
