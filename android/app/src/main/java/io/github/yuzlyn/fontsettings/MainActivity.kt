package io.github.yuzlyn.fontsettings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import ui.feice.mochi.theme.*
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiRoundedRectangle

private val settingsShapes = MochiShapes(
    extraSmall = MochiRoundedRectangle(4.dp), small = MochiRoundedRectangle(8.dp),
    medium = MochiRoundedRectangle(16.dp), large = MochiRoundedRectangle(20.dp),
    extraLarge = MochiRoundedRectangle(32.dp)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MochiTheme(colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
                textStyles = AppTypography, shapes = settingsShapes) {
                FontApp()
            }
        }
    }
}
