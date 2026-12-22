package dev.gearturner.sparklauncher.feature.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.gearturner.sparklauncher.core.icons.IconRepository
import dev.gearturner.sparklauncher.core.design.SparkTheme
import dev.gearturner.sparklauncher.core.design.SparkTokens
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.ui.LocalIconRepository
import dev.gearturner.sparklauncher.core.ui.ProvideIconStyle
import dev.gearturner.sparklauncher.feature.onboarding.OnboardingScreen
import javax.inject.Inject

@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {

    @Inject lateinit var iconRepository: IconRepository

    private val viewModel: SettingsViewModel by viewModels()

    override fun onStop() {
        // leaving for anything but a rotation relocks, so coming back to the hidden apps page asks again
        if (!isChangingConfigurations) viewModel.lockHidden()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val previewSeed by viewModel.previewSeed.collectAsStateWithLifecycle()
            val loaded = settings ?: return@setContent
            // settings are themed by themselves, so every change previews right here, including a
            // hue still being dragged that has not been saved yet
            SparkTheme(previewSeed?.let { loaded.copy(seedColor = it) } ?: loaded) {
                CompositionLocalProvider(LocalIconRepository provides iconRepository) {
                    ProvideIconStyle(loaded) {
                        SettingsOrIntroduction(loaded, viewModel)
                    }
                }
            }
        }
    }
}

/** settings, or the introduction in its place while it is replayed; settings returns to the page it was on */
@Composable
private fun SettingsOrIntroduction(settings: LauncherSettings, viewModel: SettingsViewModel) {
    var replaying by rememberSaveable { mutableStateOf(false) }
    // counted so each replay gets fresh state and starts from its first page
    var replays by rememberSaveable { mutableIntStateOf(0) }
    val pages = rememberSaveableStateHolder()
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = replaying,
        modifier = Modifier.background(SparkTokens.PageColor),
        transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
        label = "introduction",
    ) { introduction ->
        if (introduction) {
            OnboardingScreen(onFinished = { replaying = false }, replayKey = "replay $replays")
        } else {
            pages.SaveableStateProvider("settings") {
                SettingsScreen(
                    settings = settings,
                    viewModel = viewModel,
                    onReplayIntroduction = {
                        replays++
                        replaying = true
                    },
                )
            }
        }
    }
}
