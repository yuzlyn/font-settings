package io.github.yuzlyn.fontsettings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.*
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.theme.MochiTheme

// Adapted from DocBox Android's SettingsComponents, HomeChrome and Appear.
@Composable
internal fun ToolbarAction(icon: String, description: Int, onClick: () -> Unit) {
    val colors = MochiTheme.colorScheme
    MochiIconButton(
        onClick = onClick, modifier = Modifier.size(48.dp * .88f),
        style = MochiButtonStyle.Tonal,
        colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
            container = colors.onSurface.copy(alpha = .08f), content = colors.onSurfaceVariant),
        behavior = MochiButtonDefaults.behavior(pressScale = 1f / .88f, maxGrow = 4.dp)
    ) {
        MochiIonicon(name = icon, contentDescription = stringResource(description), size = 24.dp * .88f)
    }
}

@Composable
internal fun Setting(icon: String, title: String, subtitle: String? = null, enabled: Boolean = true,
                     trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    MochiListRow(title = title, subtitle = subtitle, leadingStyle = MochiListLeadingStyle.Symbol,
        leading = { MochiIonicon(name = icon, modifier = Modifier.size(20.dp)) },
        trailing = trailing, chevron = trailing == null, enabled = enabled,
        onClick = onClick.takeIf { enabled })
}

@Composable
internal fun Toggle(icon: String, title: String, subtitle: String, checked: Boolean,
                    enabled: Boolean, change: (Boolean) -> Unit) {
    Setting(icon, title, subtitle, enabled, trailing = {
        MochiSwitch(checked = checked, onCheckedChange = change, enabled = enabled)
    }) { change(!checked) }
}

@Composable
internal fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MochiTheme.textStyles.labelLarge, color = MochiTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp))
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

internal val LocalPageVisible = compositionLocalOf { true }

@Composable
internal fun Appear(index: Int, content: @Composable () -> Unit) {
    val visible = LocalPageVisible.current
    val progress = remember { Animatable(0f) }
    val motion = MochiTheme.motionScheme.fastSpatial
    LaunchedEffect(visible) {
        if (!visible) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) progress.snapTo(1f) else {
            delay((index.coerceIn(0, 6) * 32L * scale).toLong())
            progress.animateTo(1f, animationSpec = motion)
        }
    }
    Box(Modifier.fillMaxWidth().graphicsLayer {
        val p = progress.value.coerceIn(0f, 1f)
        alpha = p
        translationY = (1f - p) * 24.dp.toPx()
        scaleX = .94f + .06f * p
        scaleY = scaleX
    }) { content() }
}
