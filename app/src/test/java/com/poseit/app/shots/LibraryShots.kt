package com.poseit.app.shots

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTag
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.components.MainNavBar
import com.poseit.app.ui.components.MainTab
import com.poseit.app.ui.library.FilterChoices
import com.poseit.app.ui.library.LibraryContent
import com.poseit.app.ui.library.LibraryFilter
import com.poseit.app.ui.library.LibraryFiltering
import com.poseit.app.ui.library.LibraryScreen
import com.poseit.app.ui.library.LibraryUiState
import com.poseit.app.ui.library.PeopleFilter
import com.poseit.app.ui.library.SavedContent
import com.poseit.app.ui.library.SavedPart
import com.poseit.app.ui.library.SavedScreen
import com.poseit.app.ui.library.SavedUiState
import com.poseit.app.ui.theme.PoseitTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

/** Poses and Saved. */
class LibraryShots : Shots() {
    private val favorites = setOf("sit_crossed_legs", "walk_hat_hold", "group_jump", "fun_twirl", "lean_door_frame")
    private val mine = listOf(
        BuiltInPoses.byId("stand_look_away")!!.copy(id = "mine1", name = "Beach idea", source = PoseSource.DRAWN),
        BuiltInPoses.byId("couple_side_hug")!!.copy(id = "mine2", name = "Us at the wedding", source = PoseSource.DRAWN),
        BuiltInPoses.byId("group_v_formation")!!.copy(id = "mine3", name = "Band photo", source = PoseSource.DRAWN),
    )

    private fun state(filter: LibraryFilter = LibraryFilter(), recent: List<String> = emptyList()): LibraryUiState {
        val all = BuiltInPoses.all
        val (places, moods) = LibraryFiltering.placesAndMoods(all)
        return LibraryUiState(
            loading = false,
            filter = filter,
            poses = LibraryFiltering.results(all, filter),
            favorites = favorites,
            today = LibraryFiltering.forToday(all, 20_446, firstTime = recent.isEmpty()),
            recent = recent.map { BuiltInPoses.byId(it)!! },
            categories = LibraryFiltering.categories(all),
            places = places,
            moods = moods,
        )
    }

    @Composable
    private fun Library(state: LibraryUiState) = LibraryContent(
        state, state.filter.query, {}, {}, {}, {}, {}, {}, {}, bottomBar = { MainNavBar(MainTab.POSES) {} },
    )

    @Composable
    private fun Saved(state: SavedUiState, part: SavedPart = SavedPart.FAVORITES) = SavedContent(
        state, {}, {}, {}, {}, {}, {}, startWith = part, bottomBar = { MainNavBar(MainTab.SAVED) {} },
    )

    private fun scrollDown(times: Int = 1) = repeat(times) {
        compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasContentDescription("Filters")))
            .performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.2f, durationMillis = 400) }
        compose.waitForIdle()
    }

    @Test fun first() = shot("library_first", before = { systemBars() }) { Library(state()) }
    @Test fun firstDark() = shot("library_first", dark = true, before = { systemBars() }) { Library(state()) }

    private val used = listOf("group_arms_around", "stand_hand_on_hip", "couple_dip", "selfie_peace", "lean_foot_on_wall", "sit_high_perch")

    @Test fun returning() = shot("library_returning", before = { systemBars() }) { Library(state(recent = used)) }

    @Test fun scrolled() = shot("library_scrolled", before = { systemBars(); scrollDown(2) }) { Library(state()) }
    @Test fun scrolledDark() = shot("library_scrolled", dark = true, before = { systemBars(); scrollDown(3) }) { Library(state()) }

    /** Tapping a category brings its poses up, with the chips right above them. */
    @Test fun category() = shot("library_category", before = { systemBars(); compose.onNodeWithText("Sitting").performClick() }) {
        var filter by remember { mutableStateOf(LibraryFilter()) }
        LibraryContent(state(filter), "", {}, { filter = it }, {}, {}, {}, {}, {}, bottomBar = { MainNavBar(MainTab.POSES) {} })
    }

    @Test fun searchResults() = shot("library_search", before = { systemBars() }) { Library(state(LibraryFilter(query = "wall"))) }
    @Test fun noResults() = shot("library_no_results", before = { systemBars() }) { Library(state(LibraryFilter(query = "volcano"))) }
    @Test fun filtered() = shot("library_filtered", before = { systemBars() }) {
        Library(state(LibraryFilter(people = PeopleFilter.TWO, place = PoseTag.CITY)))
    }

    @Test fun filterSheet() = shot("library_filters") {
        Column { FilterChoices(state(LibraryFilter(people = PeopleFilter.ME, place = PoseTag.CAFE)), {}, {}) }
    }
    @Test @Config(qualifiers = SMALL) fun filterSheetSmall() = shot("library_filters_small", dark = true) {
        LargeText { Column { FilterChoices(state(), {}, {}) } }
    }

    @Test @Config(qualifiers = SMALL) fun small() = shot("library_small", before = { systemBars() }) { Library(state()) }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun large() = shot("library_wide_phone", before = { systemBars() }) { Library(state()) }
    @Test fun largeText() = shot("library_large", before = { systemBars(); scrollDown() }) { LargeText { Library(state()) } }

    @Test fun favorites() = shot("saved_favorites", before = { systemBars() }) { Saved(savedState()) }
    @Test fun favoritesDark() = shot("saved_favorites", dark = true, before = { systemBars() }) { Saved(savedState()) }
    @Test fun noFavorites() = shot("saved_no_favorites", before = { systemBars() }) { Saved(SavedUiState(loading = false)) }
    @Test fun ownPoses() = shot("saved_mine", before = { systemBars() }) { Saved(savedState(), SavedPart.MINE) }
    @Test fun noOwnPoses() = shot("saved_no_mine", before = { systemBars() }) { Saved(SavedUiState(loading = false), SavedPart.MINE) }
    @Test @Config(qualifiers = SMALL) fun noOwnPosesLarge() = shot("saved_no_mine_large", dark = true, before = { systemBars() }) {
        LargeText { Saved(SavedUiState(loading = false), SavedPart.MINE) }
    }

    private fun savedState() = SavedUiState(loading = false, favorites = BuiltInPoses.all.filter { it.id in favorites }, mine = mine)

    /** The real screens: a heart on Poses puts the pose into Saved; taking it off there can be undone. */
    @Test
    fun heartSavesAndUndoes() {
        var saved by mutableStateOf(false)
        compose.setContent {
            PoseitTheme { if (saved) SavedScreen({}, {}, {}, {}, {}) else LibraryScreen({}, {}, {}) }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Hand on hip").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithContentDescription("Save pose").onFirst().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Remove from saved").fetchSemanticsNodes().isNotEmpty() }
        saved = true
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Remove from saved").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithContentDescription("Remove from saved").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("No favourites yet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Remove from saved").fetchSemanticsNodes().size == 1 }
        // Leave nothing behind for the other tests.
        compose.onNodeWithContentDescription("Remove from saved").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("No favourites yet").fetchSemanticsNodes().isNotEmpty() }
    }

    /** The real screen with its view model: search as you type, open a pose, close the search. */
    @Test
    fun searchAsYouType() {
        val opened = mutableListOf<String>()
        compose.setContent { PoseitTheme { LibraryScreen(onOpenPose = { opened += it }, {}, {}) } }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("All").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Search poses").performClick()
        compose.onNode(hasSetTextAction()).assertIsFocused().performTextInput("coffee")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Coffee run").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Coffee run").performClick()
        assertEquals(listOf("walk_coffee_run"), opened)
        compose.onNodeWithContentDescription("Close search").performClick()
        // The list again (its first heading depends on whether another test has used a pose).
        compose.waitUntil(5_000) { compose.onAllNodesWithText("All").fetchSemanticsNodes().isNotEmpty() }
    }
}
