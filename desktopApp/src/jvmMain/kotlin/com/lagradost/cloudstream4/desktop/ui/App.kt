package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import com.lagradost.cloudstream4.theme.CloudStreamTheme

@Composable
fun App(model: AppModel) {
    CloudStreamTheme(mode = themeOf(model.user.theme)) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(model.message) { model.message?.let { snackbar.showSnackbar(it); model.dismissMessage() } }
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                NavigationRail(Modifier.fillMaxHeight().width(112.dp), header = { Text("CloudStream", modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.titleSmall) }) {
                    Tab.entries.forEach { t ->
                        NavigationRailItem(model.tab == t && model.detailsCard == null, { model.closeDetails(); model.tab = t }, icon = {}, label = { Text(t.label) }, alwaysShowLabel = true)
                    }
                }
                Surface(Modifier.fillMaxSize()) {
                    if (model.detailsCard != null) DetailsScreen(model) else when (model.tab) {
                        Tab.Home -> HomeScreen(model)
                        Tab.Search -> SearchScreen(model)
                        Tab.Library -> LibraryScreen(model)
                        Tab.Extensions -> ExtensionsScreen(model)
                        Tab.Settings -> SettingsScreen(model)
                    }
                }
            }
        }
    }
}
