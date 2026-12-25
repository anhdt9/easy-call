package com.easycall

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.easycall.data.Letters
import com.easycall.data.Settings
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
        val density = densityFor(settings.letters.collectAsState().value)
        val glyphs = pictures.glyphs(density)
        CompositionLocalProvider(LocalDensity provides density, LocalGlyphs provides glyphs, LocalPictures provides pictures) { content() }
    }

    /** Asked from a context with that size, because Android lets headings grow less than small letters. */
    @Composable
    private fun densityFor(letters: Letters): Density {
        val phone = LocalConfiguration.current
        return remember(phone, letters) {
            val wanted = Configuration(phone).apply { fontScale = Settings.fontScale(letters, phone.fontScale) }
            Density(createConfigurationContext(wanted))
        }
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
