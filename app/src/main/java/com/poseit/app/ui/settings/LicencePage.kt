package com.poseit.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poseit.app.data.PosePhotos
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.Loading
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/** The full text of a licence, as shipped with the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LicencePage(licence: Licence, photos: PosePhotos, onBack: () -> Unit) {
    // One item per paragraph: a licence is several screens of text, too much to lay out in one piece.
    val paragraphs by produceState<List<String>?>(null, licence) {
        value = runCatching { photos.licenceText(licence.asset) }.getOrDefault("")
            .split("\n\n").filter { it.isNotBlank() }
            // The files indent and centre with spaces, for a page 80 characters wide.
            .map { it.trim('\n').lines().joinToString("\n") { line -> line.trim() } }
    }
    val browser = LocalUriHandler.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(licence.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(
                        { if (!browser.tryOpen(licence.url)) scope.launch { snackbar.showSnackbar(NO_BROWSER) } },
                        shapes = IconButtonDefaults.shapes(),
                    ) { Sym(PoseitIcons.OpenInNew, "Open its web page") }
                },
                scrollBehavior = scroll,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val text = paragraphs
        when {
            text == null -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { Loading() }
            text.isEmpty() -> Text(
                "The text didn't load. It is also at ${licence.url}",
                Modifier.padding(padding).padding(Dimens.screen),
                style = MaterialTheme.typography.bodyLarge,
            )
            else -> SelectionContainer {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = Dimens.screen,
                        end = Dimens.screen,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + Dimens.section,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { items(text) { Text(it, style = MaterialTheme.typography.bodyMedium) } }
            }
        }
    }
}

internal const val NO_BROWSER = "This phone has no app for opening web pages"

/** Opens [url] in the browser; false when there is none. */
internal fun UriHandler.tryOpen(url: String): Boolean = try {
    openUri(url)
    true
} catch (_: IllegalArgumentException) {
    false
}
