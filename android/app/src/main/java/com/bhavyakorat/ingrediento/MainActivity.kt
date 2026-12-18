package com.bhavyakorat.ingrediento

/*
 * MainActivity: the single screen "window" Android opens when you tap the app icon.
 * Every screen in the app is a Composable drawn inside it (Compose doesn't need
 * one Activity per screen).
 *
 * Order matters:
 *  1. installSplashScreen() BEFORE super.onCreate: shows the green splash with the bowl.
 *     It stays up until the saved theme choice is read (a few milliseconds), so the
 *     app never opens in the wrong colours. Then OpeningAnimation takes over: same green,
 *     same bowl, and the leaf opens into the app (ui/OpeningAnimation.kt).
 *  2. setContent { ... }: start drawing with Compose, in the chosen theme.
 *  3. Edge-to-edge: our background is drawn behind the status bar and navigation bar.
 *     The little icons in those bars (clock, battery) are switched dark/light to match
 *     OUR theme, not the phone's, so they stay readable when you pick Light on a dark phone.
 *
 * Why AppCompatActivity (not plain ComponentActivity)? AppCompat is what switches the
 * app's language from Settings (English / हिंदी / ગુજરાતી), also on Android 8 to 12.
 */

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.ui.IngredientoAppRoot
import com.bhavyakorat.ingrediento.ui.OpeningAnimation
import com.bhavyakorat.ingrediento.ui.settings.AppLanguage
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme

class MainActivity : AppCompatActivity() {
    @SuppressLint("SourceLockedOrientationActivity") // phones stay upright, see below
    override fun onCreate(savedInstanceState: Bundle?) {
        val themeMode = (application as IngredientoApp).container.themeMode
        // Keep the splash up only until the theme choice is known.
        val splash = installSplashScreen()
        splash.setKeepOnScreenCondition { themeMode.value == null }
        // No exit animation of Android's own: ours starts with exactly the same picture.
        splash.setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)
        // PHONES stay upright (portrait). Turned sideways, a phone is too short: the search box,
        // chips and bottom bar left only a thin strip for the tiles (found on Day 7).
        // Tablets (600 dp or wider on their short side) can still turn freely.
        // (Lint warns about locking: it's on purpose and only for phones, see @SuppressLint above.)
        if (resources.configuration.smallestScreenWidthDp < 600) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        // Dish and ingredient names follow the app's language too (see RecipeRepository).
        (application as IngredientoApp).container.setContentLanguage(
            AppLanguage.fromTag(resources.configuration.locales[0].language).tag,
        )
        enableEdgeToEdge()

        setContent {
            val mode by themeMode.collectAsStateWithLifecycle()
            val dark = mode?.isDark(isSystemInDarkTheme()) ?: isSystemInDarkTheme()

            // Plays once per app start. rememberSaveable: not again after turning the phone
            // or switching the language (Android rebuilds the screen then).
            var opening by rememberSaveable { mutableStateOf(true) }

            IngredientoTheme(darkTheme = dark) {
                // Runs again every time `dark` changes (e.g. you pick Dark in Settings).
                val background = MaterialTheme.colorScheme.background.toArgb()
                // While the green opening screen shows, the clock and battery must be light.
                val lightIcons = dark || opening
                DisposableEffect(dark, opening) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { lightIcons },
                        // Same see-through scrims Android uses by default: old phones (Android 8-9)
                        // can't draw dark nav buttons, so they get a light veil to stay readable.
                        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { lightIcons },
                    )
                    // The window behind Compose matches too (seen for a split second when the
                    // screen is rebuilt, e.g. after a language change): no flash of the other colour.
                    window.setBackgroundDrawable(background.toDrawable())
                    onDispose {}
                }
                IngredientoAppRoot()
                if (opening) OpeningAnimation(onFinished = { opening = false })
            }
        }
    }
}

private val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
