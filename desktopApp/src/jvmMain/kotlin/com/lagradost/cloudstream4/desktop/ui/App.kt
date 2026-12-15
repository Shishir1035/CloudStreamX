package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.theme.CloudStreamTheme

@Composable
fun App(model: AppModel) {
    val p = model.prefs
    val posters = PosterOptions(p[Settings.PosterScale], p[Settings.ShowTitle], p[Settings.ShowRating], p[Settings.ShowQuality], p[Settings.ShowDub], p[Settings.ShowSub])
    CloudStreamTheme(mode = themeOf(p[Settings.Theme])) { androidx.compose.runtime.CompositionLocalProvider(LocalPosterOptions provides posters) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(model.message) { model.message?.let { snackbar.showSnackbar(it); model.dismissMessage() } }
        SetupWizard(model)
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) { padding ->
            val playing = model.player
            if (playing != null) { PlayerScreen(model, playing); return@Scaffold }
            Row(Modifier.fillMaxSize().padding(padding)) {
                NavigationRail(Modifier.fillMaxHeight().width(88.dp), containerColor = MaterialTheme.colorScheme.surface) {
                    Spacer(Modifier.height(8.dp))
                    Tab.entries.forEach { t ->
                        val selected = model.tab == t && model.detailsCard == null
                        NavigationRailItem(selected, { model.closeDetails(); model.tab = t; if (t == Tab.Settings) model.settingsPage = null },
                            icon = { AppIcon(t.icon(selected)) }, label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }, alwaysShowLabel = true)
                    }
                }
                Surface(Modifier.fillMaxSize()) {
                    if (model.detailsCard != null) DetailsScreen(model) else when (model.tab) {
                        Tab.Home -> HomeScreen(model)
                        Tab.Search -> SearchScreen(model)
                        Tab.Library -> LibraryScreen(model)
                        Tab.Favorites -> FavoritesScreen(model)
                        Tab.Downloads -> DownloadsScreen(model)
                        Tab.Settings -> SettingsScreen(model)
                    }
                }
            }
        }
    } }
}

private fun Tab.icon(selected: Boolean) = when (this) {
    Tab.Home -> if (selected) AppIcons.HomeFilled else AppIcons.Home
    Tab.Search -> AppIcons.Search
    Tab.Library -> if (selected) AppIcons.LibraryFilled else AppIcons.Library
    Tab.Favorites -> if (selected) AppIcons.Favorite else AppIcons.FavoriteOutline
    Tab.Downloads -> AppIcons.Download
    Tab.Settings -> AppIcons.Settings
}
