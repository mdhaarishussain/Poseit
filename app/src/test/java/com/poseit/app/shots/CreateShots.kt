package com.poseit.app.shots

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseTag
import com.poseit.app.ui.create.CreateContent
import com.poseit.app.ui.create.CreateProblem
import com.poseit.app.ui.create.CreateStep
import com.poseit.app.ui.create.CreateUiState
import com.poseit.app.ui.create.LeaveDialog
import com.poseit.app.ui.create.PhotoPeople
import com.poseit.app.ui.create.PhotoPeopleFixture
import com.poseit.app.ui.create.PhotoPerson
import com.poseit.app.ui.create.PoseForm
import org.junit.Test
import org.robolectric.annotation.Config

/** Every step of making a pose from a photo. */
class CreateShots : Shots() {

    @Test fun choose() = shot("create_choose") { Screen(CreateUiState()) }
    @Test fun chooseDark() = shot("create_choose", dark = true) { Screen(CreateUiState()) }
    @Test @Config(qualifiers = SMALL) fun chooseSmall() = shot("create_choose_small") { Screen(CreateUiState()) }
    @Test @Config(fontScale = 1.3f) fun chooseLargeText() = shot("create_choose_large_text") { Screen(CreateUiState()) }

    @Test fun finding() {
        // The loading sign never comes to rest.
        compose.mainClock.autoAdvance = false
        val state = CreateUiState(step = CreateStep.FINDING, photo = PhotoPeopleFixture.photo(app, PhotoPeopleFixture.WALKING))
        shot("create_finding", before = { compose.mainClock.advanceTimeBy(700) }) { Screen(state) }
    }

    @Test fun review() = review(PhotoPeopleFixture.WALKING).let { state -> shot("create_review") { Screen(state) } }
    @Test fun reviewDark() = review(PhotoPeopleFixture.WALKING).let { state -> shot("create_review", dark = true) { Screen(state) } }
    @Test @Config(qualifiers = SMALL) fun reviewSmall() = review(PhotoPeopleFixture.WALKING).let { state -> shot("create_review_small") { Screen(state) } }
    @Test @Config(fontScale = 1.3f) fun reviewLargeText() = review(PhotoPeopleFixture.COUPLE).let { state -> shot("create_review_large_text") { Screen(state) } }

    @Test fun reviewCouple() = review(PhotoPeopleFixture.COUPLE).let { state -> shot("create_review_couple") { Screen(state) } }
    @Test fun reviewOneLeftOut() = review(PhotoPeopleFixture.COUPLE, setOf(1)).let { state -> shot("create_review_one_left_out") { Screen(state) } }

    @Test fun reviewWithoutCutout() {
        val state = review(PhotoPeopleFixture.WALKING)
        shot("create_review_no_cutout") { Screen(state.copy(cutout = null, people = state.people.map { PhotoPerson(it.skeleton, null) })) }
    }

    @Test fun details() = review(PhotoPeopleFixture.WALKING).let { state ->
        shot("create_details", before = { compose.onNodeWithText("Add details").performClick(); compose.mainClock.advanceTimeBy(1500) }) { Screen(state) }
    }

    @Test fun keyboard() = typing("create_keyboard")
    @Test @Config(qualifiers = SMALL) fun keyboardSmall() = typing("create_keyboard_small")

    private fun typing(name: String) = review(PhotoPeopleFixture.WALKING).let { state ->
        shot(name, before = { compose.onNode(hasSetTextAction()).performClick(); showInsets(keyboard = 270); compose.mainClock.advanceTimeBy(1000) }) { Screen(state) }
    }

    @Test fun nobody() = PhotoPeopleFixture.photo(app, PhotoPeopleFixture.WALKING).let { photo ->
        shot("create_nobody") { Screen(CreateUiState(step = CreateStep.PROBLEM, problem = CreateProblem.NOBODY, photo = photo)) }
    }

    @Test fun unreadable() = shot("create_unreadable") { Screen(CreateUiState(step = CreateStep.PROBLEM, problem = CreateProblem.UNREADABLE)) }

    @Test fun leaving() = review(PhotoPeopleFixture.WALKING).let { state ->
        shot("create_review_behind_dialog") {
            Screen(state)
            LeaveDialog("The pose from this photo isn't saved yet.", {}, {})
        }
    }

    private fun review(id: String, selected: Set<Int>? = null): CreateUiState {
        val photo = PhotoPeopleFixture.photo(app, id)
        val people = PhotoPeopleFixture.people(id)
        val chosen = selected ?: people.indices.toSet()
        return CreateUiState(CreateStep.REVIEW, photo = photo, people = people, selected = chosen, cutout = PhotoPeople.cutout(photo, chosen.map { people[it] }))
    }

    @Composable
    private fun Screen(state: CreateUiState) {
        var name by remember { mutableStateOf("My pose 3") }
        var category by remember { mutableStateOf(PoseCategory.CUSTOM) }
        var tags by remember { mutableStateOf(setOf(PoseTag.CASUAL)) }
        CreateContent(state, {}, {}, {}, {}, {}, {}) {
            PoseForm(name, "My pose 3", { name = it }, category, { category = it }, tags, { tags = it })
        }
    }
}

/** Tells the screen about a status bar, a navigation bar and a keyboard (heights in dp), which the test window lacks. */
internal fun Shots.showInsets(status: Int = 24, navigation: Int = 24, keyboard: Int = 0) = compose.runOnUiThread {
    val px = compose.activity.resources.displayMetrics.density
    val insets = WindowInsetsCompat.Builder()
        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (status * px).toInt(), 0, 0))
        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (navigation * px).toInt()))
        .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (keyboard * px).toInt()))
        .setVisible(WindowInsetsCompat.Type.ime(), keyboard > 0)
        .build()
    ViewCompat.dispatchApplyWindowInsets(compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0), insets)
}

/** A picture of the whole screen with the sheets, menus and dialogs over it. */
internal fun captureScreen(name: String) = captureScreenRoboImage("build/screenshots/$name.png")
