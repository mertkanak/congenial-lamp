package app.myproxy.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MyProxyColors {
    val bg = Color(0xFF0E1116)
    val panel = Color(0xFF151A21)
    val panelRaised = Color(0xFF1C232C)
    val line = Color(0xFF2A333E)
    val text = Color(0xFFE8EDF2)
    val muted = Color(0xFF93A0AD)
    val accent = Color(0xFF5EE0C5)
    val accentDim = Color(0xFF16352F)
    val get = Color(0xFF5EE0C5)
    val post = Color(0xFF7CB7FF)
    val put = Color(0xFFE2C077)
    val delete = Color(0xFFFF8B82)
    val warn = Color(0xFFE2C077)
    val danger = Color(0xFFFF8B82)
    val ok = Color(0xFF7DDEA0)
}

private val Scheme = darkColorScheme(
    primary = MyProxyColors.accent,
    onPrimary = Color(0xFF06201C),
    background = MyProxyColors.bg,
    onBackground = MyProxyColors.text,
    surface = MyProxyColors.panel,
    onSurface = MyProxyColors.text,
    surfaceVariant = MyProxyColors.panelRaised,
    onSurfaceVariant = MyProxyColors.muted,
    outline = MyProxyColors.line,
    error = MyProxyColors.danger,
)

private val Type = Typography(
    bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = MyProxyColors.text),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = MyProxyColors.text),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = MyProxyColors.muted),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
    titleSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
)

val Mono = FontFamily.Monospace

@Composable
fun MyProxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type) {
        CompositionLocalProvider(LocalContentColor provides Scheme.onBackground, content = content)
    }
}

fun methodColor(method: String): Color = when (method.uppercase()) {
    "GET" -> MyProxyColors.get
    "POST" -> MyProxyColors.post
    "PUT", "PATCH" -> MyProxyColors.put
    "DELETE" -> MyProxyColors.delete
    else -> MyProxyColors.muted
}
