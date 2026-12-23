package com.poseit.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.poseit.app.appContainer
import com.poseit.app.data.PosePhoto
import com.poseit.app.data.PosePhotos
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

/** Who made the pictures, fonts and code Poseit uses, with their licences. */
@Composable
fun CreditsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val photos = remember(context) { context.appContainer.posePhotos }
    // The credits, a photo's sheet over them, or a licence's text in their place; back goes the same way.
    var photoId by rememberSaveable { mutableStateOf<String?>(null) }
    var licenceAsset by rememberSaveable { mutableStateOf<String?>(null) }
    val photo = photoId?.let(photos::photoFor)
    val licence = licenceAsset?.let { asset ->
        (Credits.licences + photos.all.map(Licence::of)).firstOrNull { it.asset == asset }
    }
    val list = rememberLazyListState()

    BackHandler(enabled = licence != null) { licenceAsset = null }
    AnimatedContent(licence, transitionSpec = { fadeIn().togetherWith(fadeOut()) }, label = "licence") { shown ->
        if (shown != null) {
            LicencePage(shown, photos, onBack = { licenceAsset = null })
        } else {
            CreditsList(photos, list, onBack, onPhoto = { photoId = it.poseId }, onLicence = { licenceAsset = it.asset })
        }
    }
    if (photo != null && licence == null) {
        PhotoCreditSheet(
            photo = photo,
            photos = photos,
            onReadLicence = { licenceAsset = photo.licenceTextPath },
            onDismiss = { photoId = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CreditsList(
    photos: PosePhotos,
    state: LazyListState,
    onBack: () -> Unit,
    onPhoto: (PosePhoto) -> Unit,
    onLicence: (Licence) -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bySource = photos.all.groupBy { it.source }
    val stills = bySource[PosePhoto.SOURCE_MIXKIT].orEmpty()
    val commons = bySource[PosePhoto.SOURCE_COMMONS].orEmpty()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { LargeFlexibleTopAppBar(title = { Text("Credits") }, navigationIcon = { BackButton(onBack) }, scrollBehavior = scroll) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + Dimens.section),
            verticalArrangement = Arrangement.spacedBy(Dimens.section),
        ) {
            item(key = "samples") { SamplePictures(onLicence) }
            if (stills.isNotEmpty()) item(key = "mixkit") { MixkitStills(stills, onPhoto, onLicence, photos) }
            if (commons.isNotEmpty()) {
                item(key = "commons") {
                    RowGroup(
                        "Photos from Wikimedia Commons",
                        commons.map { photo ->
                            { shapes ->
                                ActionRow(
                                    photo.poseName,
                                    shapes,
                                    onClick = { onPhoto(photo) },
                                    text = photo.attribution.removePrefix("Photo: "),
                                    leading = { PhotoThumb(photo, photos, Modifier.width(56.dp).aspectRatio(3f / 4f), MaterialTheme.shapes.medium) },
                                    trailing = { Opens() },
                                )
                            }
                        },
                    )
                }
            }
            item(key = "type") { CreditGroup("Type and icons", Credits.typeAndIcons, onLicence) }
            item(key = "software") { CreditGroup("Software", Credits.software, onLicence) }
        }
    }
}

@Composable
private fun CreditGroup(title: String, credits: List<Credit>, onLicence: (Licence) -> Unit) = RowGroup(
    title,
    credits.map { credit ->
        { shapes ->
            ActionRow(credit.name, shapes, onClick = { onLicence(credit.licence) }, text = "${credit.by}\n${credit.licence.name}", trailing = { Opens() })
        }
    },
)

@Composable
private fun Opens() = Sym(PoseitIcons.ChevronRight, null)

private val samples = listOf("fun_victory", "stand_hand_on_hip", "couple_side_hug", "walk_hat_hold").mapNotNull(BuiltInPoses::byId)

/** The pictures every pose has. */
@Composable
private fun SamplePictures(onLicence: (Licence) -> Unit) = Column {
    RowGroup(
        "Pictures of the poses",
        listOf(
            { shapes ->
                ActionRow(
                    "Made for Poseit",
                    shapes,
                    onClick = { onLicence(Licence.Cc0) },
                    text = "3D pictures of every pose. The people and what they wear are built from free assets of the MakeHuman " +
                        "project.\n${Licence.Cc0.name}",
                    trailing = { Opens() },
                )
            },
        ),
    )
    Row(
        Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (pose in samples) PoseImage(pose, Modifier.weight(1f).aspectRatio(3f / 4f), shape = MaterialTheme.shapes.medium)
    }
}

/** The stills share one author line and one licence, so they are a sheet of small pictures; each opens its credit. */
@Composable
private fun MixkitStills(stills: List<PosePhoto>, onPhoto: (PosePhoto) -> Unit, onLicence: (Licence) -> Unit, photos: PosePhotos) = Column {
    val licence = remember(stills) { Licence.of(stills.first()) }
    RowGroup(
        "Photos from Mixkit",
        listOf(
            { shapes ->
                ActionRow(
                    licence.name,
                    shapes,
                    onClick = { onLicence(licence) },
                    text = "${stills.size} stills from Mixkit's stock videos. Tap a photo to see where it is from.",
                    trailing = { Opens() },
                )
            },
        ),
    )
    Column(
        Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (row in stills.chunked(STILLS_IN_A_ROW)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (photo in row) {
                    PhotoThumb(
                        photo,
                        photos,
                        Modifier
                            .weight(1f)
                            .aspectRatio(3f / 4f)
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClickLabel = "Show the credit") { onPhoto(photo) }
                            .semantics { contentDescription = photo.contentDescription },
                        MaterialTheme.shapes.small,
                    )
                }
                repeat(STILLS_IN_A_ROW - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

private const val STILLS_IN_A_ROW = 5

/** A sample photo at the size [modifier] gives it, decoded no larger than that. */
@Composable
internal fun PhotoThumb(photo: PosePhoto, photos: PosePhotos, modifier: Modifier, shape: Shape) {
    BoxWithConstraints(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        key(photo.poseId) {
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val bitmap by produceState(photos.cachedBitmap(photo, width, height), width, height) {
                value = photos.bitmap(photo, width, height)
            }
            bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}
