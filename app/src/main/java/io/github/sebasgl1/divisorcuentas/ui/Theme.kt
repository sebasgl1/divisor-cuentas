package io.github.sebasgl1.divisorcuentas.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

val Green = Color(0xFF0F8A5F)
val GreenLight = Color(0xFF4FD1A0)
val Coral = Color(0xFFE5533A)
val CoralLight = Color(0xFFFF8A73)

private val Light = lightColorScheme(
    primary = Green, onPrimary = Color.White,
    secondaryContainer = Color(0xFFD6F2E6), onSecondaryContainer = Color(0xFF07402C),
    background = Color(0xFFF5F7F6), onBackground = Color(0xFF14201B),
    surface = Color.White, onSurface = Color(0xFF14201B),
    surfaceVariant = Color(0xFFE6ECE9), onSurfaceVariant = Color(0xFF55635D),
    error = Coral, outline = Color(0xFFCAD5D0),
)
private val Dark = darkColorScheme(
    primary = GreenLight, onPrimary = Color(0xFF06291D),
    secondaryContainer = Color(0xFF1B3D31), onSecondaryContainer = Color(0xFFCDEFE0),
    background = Color(0xFF0F1513), onBackground = Color(0xFFE4ECE8),
    surface = Color(0xFF18201D), onSurface = Color(0xFFE4ECE8),
    surfaceVariant = Color(0xFF24302B), onSurfaceVariant = Color(0xFF9DB0A8),
    error = CoralLight, outline = Color(0xFF34423C),
)

@Composable
fun DivisorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light) {
        // El Surface le da a todos los textos el color del tema (claro en modo oscuro).
        // Sin él, los textos sin color propio salen negros.
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }
}
