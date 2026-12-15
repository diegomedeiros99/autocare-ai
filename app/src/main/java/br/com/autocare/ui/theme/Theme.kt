package br.com.autocare.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Tema claro e neutro (research.md R8). Dynamic color (Material You) e tema escuro ficam
 * desligados para manter vermelho só no alerta e amarelo só no aviso.
 */
private val Esquema = lightColorScheme(
    primary = TextoPrincipal,
    onPrimary = Color.White,
    primaryContainer = SuperficieVariante,
    onPrimaryContainer = TextoPrincipal,
    secondary = TextoSecundario,
    onSecondary = Color.White,
    secondaryContainer = SuperficieVariante,
    onSecondaryContainer = TextoPrincipal,
    tertiary = TextoSecundario,
    onTertiary = Color.White,
    background = Superficie,
    onBackground = TextoPrincipal,
    surface = Superficie,
    onSurface = TextoPrincipal,
    surfaceVariant = SuperficieVariante,
    onSurfaceVariant = TextoSecundario,
    surfaceContainerLowest = Cartao,
    surfaceContainerLow = Cartao,
    surfaceContainer = Cartao,
    outline = Borda,
    outlineVariant = Borda,
    error = Alerta,
    onError = Color.White,
    errorContainer = AlertaContainer,
    onErrorContainer = AlertaTexto,
)

@Composable
fun AutoCareTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Esquema,
        typography = Typography,
        content = content,
    )
}
