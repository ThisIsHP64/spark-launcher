package dev.gearturner.sparklauncher.feature.onboarding

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.design.SparkGlyph
import dev.gearturner.sparklauncher.core.design.SparkSymbols

@Composable
internal fun WelcomePage() {
    OnboardingPage(stringResource(R.string.onboarding_welcome_title), stringResource(R.string.onboarding_welcome_body)) {
        SparkHero { SparkGlyph(88.dp) }
    }
}

@Composable
internal fun DonePage() {
    OnboardingPage(stringResource(R.string.onboarding_done_title), stringResource(R.string.onboarding_done_body)) {
        SparkHero {
            Icon(
                SparkSymbols.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(96.dp),
            )
        }
    }
}
