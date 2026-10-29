package com.lagradost.cloudstream4

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import com.lagradost.cloudstream4.desktop.ui.App
import com.lagradost.cloudstream4.desktop.ui.AppModel
import com.lagradost.cloudstream4.generated.resources.Res
import com.lagradost.cloudstream4.generated.resources.app_name
import com.lagradost.cloudstream4.generated.resources.default_icon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

fun main(args: Array<String>) {
    if ("--selftest" in args) kotlin.system.exitProcess(com.lagradost.cloudstream4.desktop.SelfTest.run())
    com.lagradost.cloudstream4.desktop.LogBuffer.install()
    if (System.getenv("CLOUDSTREAM_NO_WARMUP") == null) com.lagradost.cloudstream4.desktop.ui.UiWarmup.start()
    application { CloudStreamWindow() }
}

@androidx.compose.runtime.Composable
private fun androidx.compose.ui.window.ApplicationScope.CloudStreamWindow() {
    val windowState = rememberWindowState(size = DpSize(1280.dp, 800.dp))
    Window(
        onCloseRequest = ::exitApplication,
        title = stringResource(Res.string.app_name),
        icon = painterResource(Res.drawable.default_icon),
        state = windowState,
    ) {
        val scope = rememberCoroutineScope()
        val model = androidx.compose.runtime.remember { AppModel(scope) }
        androidx.compose.runtime.LaunchedEffect(model.fullscreen) { windowState.placement = if (model.fullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating }
        App(model)
        if (com.lagradost.cloudstream4.desktop.ui.PerfHarness.enabled) com.lagradost.cloudstream4.desktop.ui.PerfHarness.Run(model, window)
    }
}
