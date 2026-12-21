package app.myproxy.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val Scheme = darkColorScheme(
    primary = Color(0xFF7DD3C7),
    onPrimary = Color(0xFF06201C),
    background = Color(0xFF121417),
    onBackground = Color(0xFFE6E8EB),
    surface = Color(0xFF1B1F24),
    onSurface = Color(0xFFE6E8EB),
    surfaceVariant = Color(0xFF252B33),
    onSurfaceVariant = Color(0xFFD0D7DE),
    outline = Color(0xFF3A434E),
    error = Color(0xFFFF8A80),
)

@Composable
fun MyProxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme) {
        CompositionLocalProvider(LocalContentColor provides Scheme.onBackground, content = content)
    }
}
