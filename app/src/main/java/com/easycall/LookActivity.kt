package com.easycall

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.easycall.data.Theme
import com.easycall.ui.Colors
import com.easycall.ui.LocalGlyphs
import com.easycall.ui.LocalPictures
import com.easycall.ui.Look
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** A page in the look that the user has chosen. */
abstract class LookActivity : ComponentActivity() {
    private var painted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        applyTheme()
        lifecycleScope.launch { settings.theme.drop(1).collect { applyTheme() } }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyTheme() // The phone itself may have turned dark or light.
    }

    protected fun show(content: @Composable () -> Unit) = setContent {
        val glyphs = pictures.glyphs(LocalDensity.current)
        CompositionLocalProvider(LocalGlyphs provides glyphs, LocalPictures provides pictures) { content() }
    }

    /** Puts the plain background in the place of the launch picture. */
    protected fun paintWindow() {
        painted = true
        window.setBackgroundDrawable(ColorDrawable(Colors.Background.toArgb()))
    }

    private fun applyTheme() {
        val dark = when (settings.theme.value) {
            Theme.Light -> false
            Theme.Dark -> true
            Theme.LikePhone -> resources.configuration.isNightModeActive
        }
        Look.current = if (dark) Look.Dark else Look.Light
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        if (painted) paintWindow()
    }
}
