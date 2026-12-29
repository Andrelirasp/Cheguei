package dev.carloslira.cheguei.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ChegueiDarkColorScheme = darkColorScheme(
    primary = CalmCyanPrimary,
    onPrimary = CalmCyanOnPrimary,
    primaryContainer = CalmCyanContainer,
    onPrimaryContainer = CalmCyanOnContainer,
    secondary = MutedSlateSecondary,
    onSecondary = MutedSlateOnSecondary,
    secondaryContainer = MutedSlateContainer,
    onSecondaryContainer = MutedSlateOnContainer,
    tertiary = DiscreetAmber,
    background = NightBackground,
    onBackground = NightTextPrimary,
    surface = NightSurface,
    onSurface = NightTextPrimary,
    surfaceVariant = NightSurfaceElevated,
    onSurfaceVariant = NightTextSecondary,
    surfaceContainerLowest = NightBackground,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurfaceElevated,
    surfaceContainerHigh = NightSurfaceHighest,
    outline = NightOutline,
    error = CalmError,
    onError = CalmOnError,
)

@Composable
fun ChegueiTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ChegueiDarkColorScheme,
        typography = ChegueiTypography,
        content = content,
    )
}
