package com.oni3xe.oniganic.ui

import android.app.Activity
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import com.oni3xe.chromekit.theme.BackgroundMode
import com.oni3xe.chromekit.theme.ChromekitThemeState
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.chromekit.theme.LauncherThemeContract
import com.oni3xe.chromekit.theme.chromekitGlassBackground
import com.oni3xe.oniganic.BuildConfig
import com.oni3xe.oniganic.chromekit.Tokens as AppTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WALLPAPER_MAX_BYTES = 8 * 1024 * 1024

/**
 * Glass backdrop, same wiring as Notes / OpSync: follow the launcher, resolve DEFAULT with a
 * shared wallpaper URI through [LauncherThemeContract.effectiveBackground], and open the image
 * with [ChromekitThemeState.openSharedWallpaper]. Glass blur uses [chromekitGlassBackground].
 */
@Composable
fun ThemeBackdrop(state: ChromekitThemeState) {
    val tokens = CybrTheme.tokens
    val following = state.followingLauncher
    val mode = LauncherThemeContract.effectiveBackground(state.background, state.wallpaperUri)
    val wallpaper = produceState<ImageBitmap?>(null, following, mode, state.wallpaperUri) {
        value = null
        if (following && mode == BackgroundMode.IMPORT) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    state.openSharedWallpaper()?.use { stream ->
                        val bytes = readCapped(stream, WALLPAPER_MAX_BYTES) ?: return@use null
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    // Local theme: the theme's own bundled default wallpaper (launcher rule: "tower" with glass, else "glow").
    val bundled = rememberWallpaper(if (following) null else Wallpapers.forTheme(state.active, state.glass))
    val fill = if (mode == BackgroundMode.NONE) Color(AppTokens.Color.BG) else tokens.colors.bg
    val layer = Modifier.fillMaxSize().chromekitGlassBackground(tokens)
    val image = wallpaper.value ?: bundled.value
    if (image != null) {
        Image(image, contentDescription = null, modifier = layer, contentScale = ContentScale.Crop)
    } else {
        Box(layer.background(fill))
    }
}

/** Light icons, transparent bars, no contrast scrim — never an opaque status or nav fill. */
@Composable
fun OniBars() {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
    }
}

@Composable
fun rememberOniTheme(): ChromekitThemeState =
    com.oni3xe.chromekit.theme.rememberChromekitThemeState(allowDebug = BuildConfig.DEBUG || BuildConfig.TRUST_BOX_SIGNED_LAUNCHER)
