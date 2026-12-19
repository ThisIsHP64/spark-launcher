package dev.gearturner.sparklauncher.feature.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import dev.gearturner.sparklauncher.core.design.SparkBanner

/**
 * the banner shown when a setting needs something granted in system settings, with one action that
 * opens the right system page
 */
@Composable
internal fun AccessCard(
    icon: ImageVector,
    title: String,
    body: String,
    action: String,
    intent: () -> Intent,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    SparkBanner(
        icon = icon,
        title = title,
        body = body,
        action = action,
        onAction = {
            try {
                context.startActivity(intent())
            } catch (e: ActivityNotFoundException) {
                Log.w("AccessCard", "no system screen for $title", e)
            }
        },
        modifier = modifier,
    )
}
