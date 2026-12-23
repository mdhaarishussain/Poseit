package com.poseit.app.ui.create

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poseit.app.R
import com.poseit.app.appContainer
import com.poseit.app.pose.Joint
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.EmptyState
import com.poseit.app.ui.components.MainButton
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.SectionTitle
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/** Choose a photo of someone, see who was found in it, name it: a pose of your own to copy in front of the camera. */
@Composable
fun CreateFromPhotoScreen(onBack: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    val viewModel: CreateFromPhotoViewModel = viewModel { CreateFromPhotoViewModel(context.applicationContext, context.appContainer.poseRepository, createSavedStateHandle()) }
    val state = viewModel.state
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val saved by rememberUpdatedState(onSaved)
    var asking by rememberSaveable { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> if (uri != null) viewModel.onPhotoPicked(uri) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CreateEvent.Saved -> saved(event.id)
                is CreateEvent.Message -> scope.launch { snackbar.showSnackbar(event.text) }
            }
        }
    }

    fun back() {
        when {
            state.saving -> Unit // leaving now would cancel the save and delete its files
            state.step == CreateStep.OPENING || state.step == CreateStep.FINDING -> viewModel.reset()
            state.step == CreateStep.REVIEW -> asking = true
            else -> onBack()
        }
    }
    BackHandler(enabled = state.step != CreateStep.CHOOSE && state.step != CreateStep.PROBLEM, onBack = ::back)

    CreateContent(
        state = state,
        onBack = ::back,
        onChoosePhoto = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
        onCancel = viewModel::reset,
        onRetry = viewModel::retry,
        onTogglePerson = viewModel::togglePerson,
        onSave = viewModel::save,
        snackbar = snackbar,
    ) {
        PoseForm(
            name = viewModel.name,
            suggestedName = viewModel.suggestedName,
            onName = { viewModel.name = it },
            category = viewModel.category,
            onCategory = { viewModel.category = it },
            tags = viewModel.tags,
            onTags = { viewModel.tags = it },
        )
    }

    if (asking && state.step == CreateStep.REVIEW) {
        LeaveDialog("The pose from this photo isn't saved yet.", onLeave = { asking = false; onBack() }, onStay = { asking = false })
    }
}

/** The screen without its view model. [form] is the [PoseForm] of the review. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateContent(
    state: CreateUiState,
    onBack: () -> Unit,
    onChoosePhoto: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onTogglePerson: (Int) -> Unit,
    onSave: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    form: @Composable () -> Unit,
) {
    val choosing = state.step == CreateStep.CHOOSE
    Scaffold(
        topBar = { TopAppBar(title = { if (!choosing) Text("Pose from a photo") }, navigationIcon = { BackButton(onBack) }) },
        bottomBar = {
            Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)).padding(Dimens.screen)) {
                when (state.step) {
                    CreateStep.CHOOSE -> MainButton("Choose a photo", onChoosePhoto, icon = PoseitIcons.AddPhotoAlternate)
                    CreateStep.OPENING, CreateStep.FINDING ->
                        OutlinedButton(onCancel, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text("Cancel", style = MaterialTheme.typography.titleMedium)
                        }
                    CreateStep.PROBLEM ->
                        if (state.problem == CreateProblem.NO_TRACKING) {
                            MainButton("Try again", onRetry)
                        } else {
                            MainButton("Choose another photo", onChoosePhoto, icon = PoseitIcons.AddPhotoAlternate)
                        }
                    CreateStep.REVIEW -> MainButton(if (state.saving) "Saving" else "Save pose", onSave, enabled = !state.saving)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        AnimatedContent(
            choosing,
            Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { choose ->
            if (choose) Choose() else ChosenPhoto(state, onChoosePhoto, onTogglePerson, form)
        }
    }
}

// ---- choose --------------------------------------------------------------------------------------------------------

@Composable
private fun Choose() = BoxWithConstraints(Modifier.fillMaxSize()) {
    val height = maxHeight
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        // The tilted corner of the picture at the back reaches a little above it.
        Example((height * 0.58f).coerceIn(200.dp, 332.dp), Modifier.padding(top = 12.dp, bottom = 24.dp))
        Text(
            "Copy a pose from a photo",
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading),
            textAlign = TextAlign.Center,
        )
        Text(
            "Best with the whole body in view, and one to four people. The photo stays on your phone.",
            Modifier.padding(bottom = 16.dp),
            style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** What this screen does, without words: a photo, and the same photo with the person found in it. */
@Composable
private fun Example(height: Dp, modifier: Modifier = Modifier) {
    val pose = remember { BuiltInPoses.byId("fun_twirl") }
    val card = DpSize(height * 0.8f * 0.75f, height * 0.8f)
    val shape = MaterialTheme.shapes.extraLarge
    Box(modifier.size(card.width * 1.55f, height)) {
        if (pose != null) {
            // The other way round, so that the person shows beside the picture in front.
            PoseImage(pose, Modifier.align(Alignment.TopStart).size(card).graphicsLayer { rotationZ = -5f }, shape = shape, mirrored = true, label = null)
        }
        // The same picture with everything but the person dimmed, as PhotoStage shows it.
        Image(
            painterResource(R.drawable.create_example),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(card)
                .graphicsLayer { rotationZ = 4f }
                .border(4.dp, MaterialTheme.colorScheme.surface, shape)
                .padding(2.dp)
                .clip(shape),
        )
    }
}

// ---- the chosen photo ----------------------------------------------------------------------------------------------

private enum class Phase { BUSY, PROBLEM, REVIEW }

@Composable
private fun ChosenPhoto(state: CreateUiState, onChangePhoto: () -> Unit, onTogglePerson: (Int) -> Unit, form: @Composable () -> Unit) =
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // As large as leaves room for the name and "Add details", or for the name alone while the keyboard is open.
        val height = maxOf(minOf(maxHeight * 0.62f, maxHeight - 208.dp), minOf(maxHeight - 136.dp, 200.dp), 64.dp)
        val stage = fit(state.imageAspect, DpSize(maxWidth - Dimens.screen * 2, height))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            if (state.photo == null && state.step == CreateStep.PROBLEM) {
                val text = state.problem.text()
                EmptyState(PoseitIcons.BrokenImage, text.title, text.body)
            } else {
                PhotoStage(state, stage, onTogglePerson, Modifier.padding(bottom = 8.dp))
                val phase = when (state.step) {
                    CreateStep.REVIEW -> Phase.REVIEW
                    CreateStep.PROBLEM -> Phase.PROBLEM
                    else -> Phase.BUSY
                }
                AnimatedContent(phase, transitionSpec = { fadeIn() togetherWith fadeOut() }) {
                    when (it) {
                        Phase.BUSY -> Message(if (state.step == CreateStep.OPENING) "Opening the photo" else "Finding the pose", "This takes a few seconds.")
                        Phase.PROBLEM -> state.problem.text().run { Message(title, body) }
                        Phase.REVIEW -> Review(state, onChangePhoto, form)
                    }
                }
            }
        }
    }

/** The largest size of [aspect] (width / height) inside [bounds]. */
private fun fit(aspect: Float, bounds: DpSize): DpSize {
    val height = minOf(bounds.height, bounds.width / aspect)
    return DpSize(height * aspect, height)
}

@Composable
private fun Message(title: String, body: String) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun Review(state: CreateUiState, onChangePhoto: () -> Unit, form: @Composable () -> Unit) = Column(Modifier.fillMaxWidth()) {
    val count = state.people.size
    SectionTitle(
        if (count == 1) "Found the pose" else "Found $count people",
        action = "Change photo".takeUnless { state.saving },
        onAction = onChangePhoto,
    )
    val notes = listOfNotNull("Tap anyone you want to leave out.".takeIf { count > 1 }, missingPart(state))
    for (note in notes) {
        Text(
            note,
            Modifier.padding(horizontal = Dimens.screen).padding(bottom = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Box(Modifier.padding(top = 8.dp)) { form() }
}

/** Says so when the photo cuts someone off, since only what it shows can be copied. */
internal fun missingPart(state: CreateUiState): String? {
    val seen = state.selectedPeople.flatMapTo(mutableSetOf()) { it.skeleton.visibleJoints() }
    return when {
        Joint.LEFT_KNEE !in seen && Joint.RIGHT_KNEE !in seen -> "The legs aren't in the photo, so you'll copy the upper body."
        Joint.LEFT_ANKLE !in seen && Joint.RIGHT_ANKLE !in seen -> "The feet aren't in the photo, so you'll copy from the knees up."
        else -> null
    }
}

private class ProblemText(val title: String, val body: String)

private fun CreateProblem?.text() = when (this) {
    CreateProblem.NOBODY -> ProblemText("Nobody found in this photo", "Choose one where the person is easy to see and not too small.")
    CreateProblem.CUT_OFF -> ProblemText("Too little of the person to copy", "Choose a photo that shows at least the head, shoulders and arms.")
    CreateProblem.NO_TRACKING -> ProblemText("Can't look for a pose right now", "Close a few other apps, then try again.")
    CreateProblem.UNREADABLE, null -> ProblemText("This photo doesn't open", "It may be damaged or not on your phone any more.")
}
