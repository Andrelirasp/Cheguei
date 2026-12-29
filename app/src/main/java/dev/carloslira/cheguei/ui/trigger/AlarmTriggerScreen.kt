package dev.carloslira.cheguei.ui.trigger

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.carloslira.cheguei.R
import dev.carloslira.cheguei.domain.model.TriggerMode

@Composable
fun AlarmTriggerScreen(
    label: String,
    triggerMode: TriggerMode,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = true) {
        // Locked: require full SlideToDismiss gesture per D-03.
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val infiniteTransition = rememberInfiniteTransition(label = "triggerRadarPulse")
    val pulseOne by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "triggerPulseOne",
    )
    val pulseTwo by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, delayMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "triggerPulseTwo",
    )

    val modeLabel = when (triggerMode) {
        TriggerMode.ENTER -> stringResource(R.string.trigger_mode_enter)
        TriggerMode.EXIT -> stringResource(R.string.trigger_mode_exit)
    }
    val subtitle = when (triggerMode) {
        TriggerMode.ENTER -> stringResource(R.string.trigger_arrived_subtitle)
        TriggerMode.EXIT -> stringResource(R.string.trigger_exited_subtitle)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(140.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(140.dp)) {
                    val maxRadius = size.minDimension / 2f
                    drawCircle(
                        color = primaryColor.copy(alpha = (1f - pulseOne) * 0.45f),
                        radius = maxRadius * (0.35f + 0.65f * pulseOne),
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = (1f - pulseTwo) * 0.45f),
                        radius = maxRadius * (0.35f + 0.65f * pulseTwo),
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = maxRadius * 0.28f,
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = label,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        SlideToDismiss(
            label = stringResource(R.string.trigger_slide_to_dismiss),
            onDismissed = onDismissed,
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
}
