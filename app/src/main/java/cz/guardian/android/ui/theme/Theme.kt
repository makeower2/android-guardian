package cz.guardian.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object G {
    val graphite = Color(0xFF1B1E21)
    val surface = Color(0xFF25292D)
    val surfaceHigh = Color(0xFF2F3439)
    val green = Color(0xFF4CC38A)
    val orange = Color(0xFFFFA94D)
    val red = Color(0xFFFF6B6B)
    val blue = Color(0xFF6CB4FF)
    val grey = Color(0xFF9AA0A6)
    val text = Color(0xFFE8EAED)
    val textDim = Color(0xFFB0B5BA)
}

private val scheme = darkColorScheme(
    primary = G.green, onPrimary = G.graphite,
    secondary = G.blue, onSecondary = G.graphite,
    tertiary = G.orange,
    error = G.red,
    background = G.graphite, onBackground = G.text,
    surface = G.surface, onSurface = G.text,
    surfaceVariant = G.surfaceHigh, onSurfaceVariant = G.textDim,
    surfaceContainer = G.surface, surfaceContainerHigh = G.surfaceHigh,
    outline = Color(0xFF4A5056),
)

/** Vždy tmavé grafitové téma. Typografie respektuje systémovou velikost písma (sp). */
@Composable
fun GuardianTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
