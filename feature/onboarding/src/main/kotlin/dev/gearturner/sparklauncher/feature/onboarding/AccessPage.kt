package dev.gearturner.sparklauncher.feature.onboarding

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.gearturner.sparklauncher.core.design.SparkSymbols
import dev.gearturner.sparklauncher.core.design.ToggleRow
import dev.gearturner.sparklauncher.core.design.rememberGroupShapes

/** the two ways out of an access page, both ending in a recheck when spark is back in front */
internal class AccessRequests(val ask: (Access) -> Unit, val openAppInfo: (Access) -> Unit)

@Composable
internal fun rememberAccessRequests(viewModel: OnboardingViewModel): AccessRequests {
    val context = LocalContext.current
    val prompt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshAccess() }
    // everything here is granted outside spark, so it is only known after coming back
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshAccess()
        onPauseOrDispose { }
    }
    return remember(viewModel, context, prompt) {
        AccessRequests(
            ask = { access ->
                viewModel.leaveFor(access)
                val page = viewModel.settingsPage(access)
                if (page == null) {
                    prompt.launch(Manifest.permission.READ_CONTACTS)
                } else if (!context.open(page)) {
                    viewModel.pageMissing(access)
                }
            },
            openAppInfo = { access ->
                viewModel.leaveFor(access)
                if (!context.open(viewModel.appInfo())) viewModel.pageMissing(access)
            },
        )
    }
}

private fun Context.open(page: Intent): Boolean = try {
    startActivity(page)
    true
} catch (e: ActivityNotFoundException) {
    Log.w("AccessPage", "no system screen for ${page.action}", e)
    false
}

/** what one kind of access is for and what spark can see with it, and only then the button that asks */
@Composable
internal fun AccessPage(
    access: Access,
    state: AccessState,
    counts: Boolean,
    onAsk: () -> Unit,
    onTurnOn: () -> Unit,
    onAppInfo: () -> Unit,
    onCounts: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val burst = remember { Animatable(0f) }
    var wasOn by remember { mutableStateOf(state.on) }
    LaunchedEffect(state.on) {
        // only a change made from this page is worth celebrating, not access from long ago
        if (state.on && !wasOn) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            burst.animateTo(1f, tween(BURST_MS, easing = LinearOutSlowInEasing))
            burst.snapTo(0f)
        }
        wasOn = state.on
    }
    OnboardingPage(
        title = stringResource(access.title),
        body = stringResource(access.body),
        footer = {
            // offered before access is granted too, since the picture above already shows what it does
            if (access == Access.NOTIFICATIONS) {
                ToggleRow(
                    title = stringResource(R.string.onboarding_dots_counts),
                    summary = stringResource(R.string.onboarding_dots_counts_summary),
                    checked = counts,
                    shapes = rememberGroupShapes(index = 0, count = 1),
                    onChange = onCounts,
                )
            }
            AccessStatus(access, state, onAsk = if (state.granted) onTurnOn else onAsk, onAppInfo = onAppInfo)
        },
    ) {
        // the words below say all of this, so a screen reader skips the picture
        Box(contentAlignment = Alignment.Center, modifier = Modifier.clearAndSetSemantics { }) {
            when (access) {
                Access.NOTIFICATIONS -> DotsArt(counts)
                Access.CONTACTS -> ContactsArt()
                Access.ACCESSIBILITY -> ServiceArt()
            }
            // spills past the picture without taking room from the words below
            SparkBurst(
                { burst.value },
                Modifier
                    .matchParentSize()
                    .wrapContentSize(unbounded = true)
                    .size(BurstSize),
            )
        }
    }
}

@Composable
private fun AccessStatus(access: Access, state: AccessState, onAsk: () -> Unit, onAppInfo: () -> Unit) {
    Crossfade(state.on, animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(), label = "access") { on ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            if (on) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                ) {
                    Icon(SparkSymbols.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(access.done),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                FilledTonalButton(onClick = onAsk) {
                    Text(stringResource(if (state.granted) R.string.onboarding_access_turn_on else access.ask))
                }
            }
        }
    }
    val hint = state.hint?.let { access.hintText(it) } ?: return
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (state.hint == AccessHint.REFUSED) {
            TextButton(onClick = onAppInfo) { Text(stringResource(R.string.onboarding_access_app_info)) }
        }
    }
}

/** null when coming back without access needs no explaining */
private fun Access.hintText(hint: AccessHint): Int? = when {
    hint == AccessHint.NO_PAGE -> R.string.onboarding_access_no_page
    this == Access.CONTACTS -> R.string.onboarding_contacts_refused
    // android 13 began blocking these two for apps installed from a file until the user allows them in app info
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> R.string.onboarding_access_restricted
    else -> null
}

private val Access.title: Int
    @StringRes get() = when (this) {
        Access.NOTIFICATIONS -> R.string.onboarding_dots_title
        Access.CONTACTS -> R.string.onboarding_contacts_title
        Access.ACCESSIBILITY -> R.string.onboarding_service_title
    }

private val Access.body: Int
    @StringRes get() = when (this) {
        Access.NOTIFICATIONS -> R.string.onboarding_dots_body
        Access.CONTACTS -> R.string.onboarding_contacts_body
        Access.ACCESSIBILITY -> R.string.onboarding_service_body
    }

private val Access.ask: Int
    @StringRes get() = when (this) {
        Access.NOTIFICATIONS -> R.string.onboarding_dots_ask
        Access.CONTACTS -> R.string.onboarding_contacts_ask
        Access.ACCESSIBILITY -> R.string.onboarding_service_ask
    }

private val Access.done: Int
    @StringRes get() = when (this) {
        Access.NOTIFICATIONS -> R.string.onboarding_dots_on
        Access.CONTACTS -> R.string.onboarding_contacts_on
        Access.ACCESSIBILITY -> R.string.onboarding_service_on
    }

private const val BURST_MS = 800
private val BurstSize = 360.dp
