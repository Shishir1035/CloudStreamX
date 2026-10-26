package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sun.jna.Native
import java.awt.Canvas
import java.awt.Color as AwtColor
import javax.swing.SwingUtilities

/** A native surface mpv renders into; reports its window id once it is on screen. */
private class VideoSurface(private val onReady: (Long) -> Unit) : Canvas() {
    init { background = AwtColor.BLACK }

    override fun addNotify() {
        super.addNotify()
        SwingUtilities.invokeLater { onReady(Native.getComponentID(this)) }
    }
}

/**
 * The in-app player: a slim title bar (Compose) above the video surface. mpv draws its own on-screen
 * controls (seek bar, volume, audio/subtitle menus) inside the surface.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PlayerScreen(model: AppModel, session: AppModel.PlayerSession) {
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(model::stopPlayer) { AppIcon(AppIcons.Back) }
            Text(session.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            TextIcon(if (model.fullscreen) "Exit fullscreen" else "Fullscreen") { model.fullscreen = !model.fullscreen }
        }
        val surface = remember(session) { VideoSurface { id -> model.attachPlayer(id) } }
        SwingPanel(factory = { surface }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun TextIcon(text: String, onClick: () -> Unit) = androidx.compose.material3.TextButton(onClick) { Text(text) }
