package com.poseit.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** The three places of the app. The camera is not one of them: it opens over them from the big button. */
enum class MainTab(val label: String, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int) {
    POSES("Poses", PoseitIcons.AccessibilityNew, PoseitIcons.AccessibilityNewFill),
    SAVED("Saved", PoseitIcons.Favorite, PoseitIcons.FavoriteFill),
    PHOTOS("Photos", PoseitIcons.PhotoLibrary, PoseitIcons.PhotoLibraryFill),
}

@Composable
fun MainNavBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    ShortNavigationBar {
        for (tab in MainTab.entries) {
            ShortNavigationBarItem(
                selected = tab == current,
                onClick = { if (tab != current) onSelect(tab) },
                icon = { Sym(if (tab == current) tab.selectedIcon else tab.icon, null) },
                label = { Text(tab.label) },
            )
        }
    }
}
