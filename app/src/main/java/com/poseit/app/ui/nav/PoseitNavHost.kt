package com.poseit.app.ui.nav

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.poseit.app.ui.camera.CameraScreen
import com.poseit.app.ui.components.MainNavBar
import com.poseit.app.ui.components.MainTab
import com.poseit.app.ui.create.CreateFromPhotoScreen
import com.poseit.app.ui.detail.PoseDetailScreen
import com.poseit.app.ui.editor.PoseEditorScreen
import com.poseit.app.ui.gallery.GalleryScreen
import com.poseit.app.ui.library.LibraryScreen
import com.poseit.app.ui.library.SavedScreen
import com.poseit.app.ui.onboarding.OnboardingScreen
import com.poseit.app.ui.settings.CreditsScreen
import com.poseit.app.ui.settings.SettingsScreen

/** Key of a one-off confirmation ("Pose saved", "Pose deleted") handed to the screen below or above. */
private const val MESSAGE = "message"

object Routes {
    const val ONBOARDING = "onboarding"

    // The three tabs.
    const val LIBRARY = "library"
    const val SAVED = "saved"
    const val PHOTOS = "photos"

    const val DETAIL = "pose/{poseId}"
    const val CAMERA = "camera?poseId={poseId}&mirrored={mirrored}"

    /** The photos opened from the camera: the same screen as the Photos tab, with a back arrow. */
    const val GALLERY = "gallery"
    const val CREATE = "create"
    const val EDITOR = "editor?poseId={poseId}"
    const val SETTINGS = "settings"
    const val CREDITS = "settings/credits"

    fun detail(id: String) = "pose/${Uri.encode(id)}"
    fun camera(id: String?, mirrored: Boolean = false) = when {
        id == null -> "camera"
        mirrored -> "camera?poseId=${Uri.encode(id)}&mirrored=true"
        else -> "camera?poseId=${Uri.encode(id)}"
    }
    fun editor(id: String?) = if (id == null) "editor" else "editor?poseId=${Uri.encode(id)}"

    val tabs = mapOf(MainTab.POSES to LIBRARY, MainTab.SAVED to SAVED, MainTab.PHOTOS to PHOTOS)
}

/**
 * Runs [block] only while [entry] is the top of the back stack. During a screen change the screen that is leaving (or
 * being covered) stays composed and keeps receiving taps; without this guard a quick second tap on a back arrow pops
 * the start destination (blank screen) and a second tap on a card pushes the screen twice. Unlike a RESUMED-lifecycle
 * check it never drops an event-driven callback (a save finishing while the app is in the background).
 */
private inline fun NavHostController.ifCurrent(entry: NavBackStackEntry, block: NavHostController.() -> Unit) {
    if (currentBackStackEntry?.id == entry.id) block()
}

private fun NavHostController.isOpen(route: String) = runCatching { getBackStackEntry(route) }.isSuccess

/** Switches tab; each keeps its scroll position. Back from Saved or Photos goes to Poses. */
private fun NavHostController.openTab(tab: MainTab) = navigate(Routes.tabs.getValue(tab)) {
    popUpTo(Routes.LIBRARY) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Shows a just-saved pose on its page (above the tab it was made from) with [message] as its confirmation. */
private fun NavHostController.openSaved(id: String, message: String) {
    val base = if (isOpen(Routes.SAVED)) Routes.SAVED else Routes.LIBRARY
    navigate(Routes.detail(id)) { popUpTo(base) }
    currentBackStackEntry?.savedStateHandle?.set(MESSAGE, message)
}

private val tabRoutes = Routes.tabs.values.toSet()
private const val SCREEN_MS = 280

// Between tabs nothing moves (the bar stays put, the content is just there). Going deeper slides in a little from the
// end and back out the same way. The camera and photos fade: a preview that slides stutters on slow phones.
private val fadesOnly = setOf(Routes.CAMERA, Routes.GALLERY, Routes.ONBOARDING)

private fun NavBackStackEntry.route() = destination.route

private fun enter(from: NavBackStackEntry, to: NavBackStackEntry, back: Boolean): EnterTransition = when {
    from.route() in tabRoutes && to.route() in tabRoutes -> EnterTransition.None
    from.route() in fadesOnly || to.route() in fadesOnly -> fadeIn(tween(SCREEN_MS))
    else -> fadeIn(tween(SCREEN_MS)) + slideInHorizontally(tween(SCREEN_MS)) { if (back) -it / 12 else it / 12 }
}

private fun exit(from: NavBackStackEntry, to: NavBackStackEntry, back: Boolean): ExitTransition = when {
    from.route() in tabRoutes && to.route() in tabRoutes -> ExitTransition.None
    from.route() in fadesOnly || to.route() in fadesOnly -> fadeOut(tween(SCREEN_MS))
    else -> fadeOut(tween(SCREEN_MS / 2)) + slideOutHorizontally(tween(SCREEN_MS)) { if (back) it / 12 else -it / 12 }
}

@Composable
fun PoseitNavHost(startOnboarding: Boolean) {
    val nav = rememberNavController()

    @Composable
    fun Bar(entry: NavBackStackEntry, tab: MainTab) = MainNavBar(tab) { nav.ifCurrent(entry) { openTab(it) } }

    NavHost(
        navController = nav,
        startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.LIBRARY,
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
        enterTransition = { enter(initialState, targetState, back = false) },
        exitTransition = { exit(initialState, targetState, back = false) },
        popEnterTransition = { enter(initialState, targetState, back = true) },
        popExitTransition = { exit(initialState, targetState, back = true) },
    ) {
        composable(Routes.ONBOARDING) { entry ->
            OnboardingScreen(onDone = {
                nav.ifCurrent(entry) {
                    // Replayed from Settings: go back there. First run (the intro is the start destination): Poses.
                    if (previousBackStackEntry != null) {
                        popBackStack()
                    } else {
                        navigate(Routes.LIBRARY) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    }
                }
            })
        }
        composable(Routes.LIBRARY) { entry ->
            val message by entry.savedStateHandle.getStateFlow<String?>(MESSAGE, null).collectAsState()
            LibraryScreen(
                onOpenPose = { id -> nav.ifCurrent(entry) { navigate(Routes.detail(id)) } },
                onOpenCamera = { id -> nav.ifCurrent(entry) { navigate(Routes.camera(id)) } },
                onOpenSettings = { nav.ifCurrent(entry) { navigate(Routes.SETTINGS) } },
                message = message,
                onMessageShown = { entry.savedStateHandle[MESSAGE] = null },
                bottomBar = { Bar(entry, MainTab.POSES) },
            )
        }
        composable(Routes.SAVED) { entry ->
            val message by entry.savedStateHandle.getStateFlow<String?>(MESSAGE, null).collectAsState()
            SavedScreen(
                onOpenPose = { id -> nav.ifCurrent(entry) { navigate(Routes.detail(id)) } },
                onOpenCamera = { id -> nav.ifCurrent(entry) { navigate(Routes.camera(id)) } },
                onCreateFromPhoto = { nav.ifCurrent(entry) { navigate(Routes.CREATE) } },
                onOpenEditor = { nav.ifCurrent(entry) { navigate(Routes.editor(null)) } },
                onBrowse = { nav.ifCurrent(entry) { openTab(MainTab.POSES) } },
                message = message,
                onMessageShown = { entry.savedStateHandle[MESSAGE] = null },
                bottomBar = { Bar(entry, MainTab.SAVED) },
            )
        }
        composable(Routes.PHOTOS) { entry ->
            GalleryScreen(
                onOpenCamera = { nav.ifCurrent(entry) { navigate(Routes.camera(null)) } },
                bottomBar = { Bar(entry, MainTab.PHOTOS) },
            )
        }
        composable(Routes.DETAIL, arguments = listOf(navArgument("poseId") { type = NavType.StringType })) { entry ->
            val message by entry.savedStateHandle.getStateFlow<String?>(MESSAGE, null).collectAsState()
            PoseDetailScreen(
                poseId = entry.arguments?.getString("poseId").orEmpty(),
                onBack = { nav.ifCurrent(entry) { popBackStack() } },
                onDeleted = {
                    nav.ifCurrent(entry) {
                        previousBackStackEntry?.savedStateHandle?.set(MESSAGE, "Pose deleted")
                        popBackStack()
                    }
                },
                onTryPose = { poseId, mirrored -> nav.ifCurrent(entry) { navigate(Routes.camera(poseId, mirrored)) } },
                onEdit = { poseId -> nav.ifCurrent(entry) { navigate(Routes.editor(poseId)) } },
                onOpenPose = { poseId -> nav.ifCurrent(entry) { navigate(Routes.detail(poseId)) } },
                message = message,
                onMessageShown = { entry.savedStateHandle[MESSAGE] = null },
            )
        }
        composable(
            Routes.CAMERA,
            arguments = listOf(
                navArgument("poseId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("mirrored") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            CameraScreen(
                initialPoseId = entry.arguments?.getString("poseId"),
                initialMirrored = entry.arguments?.getBoolean("mirrored") ?: false,
                onBack = { nav.ifCurrent(entry) { popBackStack() } },
                onOpenGallery = { nav.ifCurrent(entry) { navigate(Routes.GALLERY) } },
            )
        }
        composable(Routes.GALLERY) { entry ->
            GalleryScreen(
                onOpenCamera = { nav.ifCurrent(entry) { popBackStack() } },
                onBack = { nav.ifCurrent(entry) { popBackStack() } },
            )
        }
        composable(Routes.CREATE) { entry ->
            CreateFromPhotoScreen(
                onBack = { nav.ifCurrent(entry) { popBackStack() } },
                onSaved = { id -> nav.ifCurrent(entry) { openSaved(id, "Pose saved") } },
            )
        }
        composable(
            Routes.EDITOR,
            arguments = listOf(navArgument("poseId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { entry ->
            PoseEditorScreen(
                basePoseId = entry.arguments?.getString("poseId"),
                onBack = { nav.ifCurrent(entry) { popBackStack() } },
                onSaved = { id, message -> nav.ifCurrent(entry) { openSaved(id, message) } },
            )
        }
        composable(Routes.SETTINGS) { entry ->
            SettingsScreen(
                onBack = { nav.ifCurrent(entry) { popBackStack() } },
                onShowIntro = { nav.ifCurrent(entry) { navigate(Routes.ONBOARDING) } },
                onOpenCredits = { nav.ifCurrent(entry) { navigate(Routes.CREDITS) } },
            )
        }
        composable(Routes.CREDITS) { entry ->
            CreditsScreen(onBack = { nav.ifCurrent(entry) { popBackStack() } })
        }
    }
}
