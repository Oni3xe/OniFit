package com.oni3xe.oniganic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.oni3xe.chromekit.theme.ChromekitThemeState
import com.oni3xe.oniganic.ui.OniRoot
import com.oni3xe.oniganic.ui.OniViewModel

class MainActivity : ComponentActivity() {
    private val vm: OniViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Before any Compose read. Debug builds may trust the box debug launcher cert; release stays fail-closed.
        ChromekitThemeState.get(applicationContext, allowDebug = BuildConfig.DEBUG || BuildConfig.TRUST_BOX_SIGNED_LAUNCHER)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent { OniRoot(vm) }
    }
}
