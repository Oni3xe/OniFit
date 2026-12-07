package com.oni3xe.oniganic.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oni3xe.chromekit.HudWindow
import com.oni3xe.chromekit.theme.ChromekitTheme
import com.oni3xe.chromekit.theme.ChromekitThemeState
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun OniRoot(vm: OniViewModel) {
    val theme = rememberOniTheme()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val clock = produceState(System.currentTimeMillis()) {
        while (true) {
            delay(1000)
            value = System.currentTimeMillis()
        }
    }
    val nowFn = remember(clock) { { clock.value } }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.writeBackup(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.readBackup(uri)
    }
    val actions = remember(vm) {
        object : OniActions by vm {
            override fun exportBackup() = exporter.launch("onifit-backup-${LocalDate.now()}.json")
            override fun importBackup() = importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        }
    }
    // Haptic tick when the rest timer runs out (View haptics: no VIBRATE permission).
    val view = LocalView.current
    val rest = ui.rest
    LaunchedEffect(rest?.endsAt) {
        val r = rest ?: return@LaunchedEffect
        val wait = r.endsAt - System.currentTimeMillis()
        if (wait <= 0) return@LaunchedEffect
        delay(wait)
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
    // Dialogs and plain screens. The edit screens register their own HudBackGuard (composed later, so
    // it wins) and confirm unsaved edits; on the main screen the system back leaves the app.
    BackHandler(enabled = ui.dialog != null || ui.stack.size > 1) { vm.requestBack() }
    ChromekitTheme(theme) {
        OniBars()
        HudWindow(
            modifier = Modifier.safeDrawingPadding().padding(8.dp),
            backdrop = { ThemeBackdrop(theme) },
        ) {
            // The clock is passed as a reader so only the composables that show time recompose each second.
            OniContent(ui, data, nowFn, actions, theme)
        }
    }
}

/** Everything inside the HUD window; pure state in, actions out (screenshot tests render this). */
@Composable
fun OniContent(ui: OniUi, data: AppData, now: Long, a: OniActions, theme: ChromekitThemeState? = null) =
    OniContent(ui, data, { now }, a, theme)

/** As above with a live clock reader: [now] is only read where time is shown. */
@Composable
fun OniContent(ui: OniUi, data: AppData, now: () -> Long, a: OniActions, theme: ChromekitThemeState? = null) {
    CompositionLocalProvider(LocalMuscleNaming provides data.settings.naming) { OniContentInner(ui, data, now, a, theme) }
}

@Composable
private fun OniContentInner(ui: OniUi, data: AppData, now: () -> Long, a: OniActions, theme: ChromekitThemeState?) {
    Box(Modifier.fillMaxSize()) {
        when (val s = ui.screen) {
            Screen.Main -> MainWithClock(ui, data, now, a, theme)
            Screen.Builder -> BuilderScreen(ui, data, a)
            is Screen.Editor -> EditorScreen(s, ui, data, a)
            Screen.StartList -> StartListScreen(data, a)
            Screen.Session -> SessionScreen(ui, data, now, a)
            Screen.Library -> LibraryScreen(data, a)
            is Screen.LibraryEdit -> LibraryEditScreen(s, data, a)
        }
    }
    OniDialogs(ui, data, a)
}

/** Main tabs show recovery and stats against the current time; this scope recomposes on the tick. */
@Composable
private fun MainWithClock(ui: OniUi, data: AppData, now: () -> Long, a: OniActions, theme: ChromekitThemeState?) =
    MainScreen(ui, data, now(), a, theme)
