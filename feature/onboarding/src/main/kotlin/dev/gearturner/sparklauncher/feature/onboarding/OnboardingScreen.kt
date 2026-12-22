package dev.gearturner.sparklauncher.feature.onboarding

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gearturner.sparklauncher.core.design.LocalSparkDarkTheme
import dev.gearturner.sparklauncher.core.design.SparkSymbols
import dev.gearturner.sparklauncher.core.design.SparkTokens

/**
 * the introduction, shown in place of home on a new install and again from the about page.
 * [replayKey] is null on the first run; each replay passes a new one so it starts from the first page.
 * [onFinished] runs when the user completes, skips, or backs out of it.
 */
@Composable
fun OnboardingScreen(onFinished: () -> Unit, modifier: Modifier = Modifier, replayKey: String? = null) {
    val viewModel: OnboardingViewModel = hiltViewModel(key = replayKey)
    val step by viewModel.step.collectAsStateWithLifecycle()
    val steps by viewModel.steps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val replay = replayKey != null
    val finish = { viewModel.finish(onFinished) }
    // on the first run this is the home screen, so there is nowhere further back to go
    BackHandler { if (!viewModel.back() && replay) onFinished() }
    val granted by viewModel.granted.collectAsStateWithLifecycle()
    val refused by viewModel.refused.collectAsStateWithLifecycle()
    val noPage by viewModel.noPage.collectAsStateWithLifecycle()
    val requests = rememberAccessRequests(viewModel)
    SystemBarIcons()
    Surface(color = SparkTokens.PageColor, modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TopRow(step = step, steps = steps, onBack = { viewModel.back() }, onSkip = finish)
            StepPager(step, Modifier.weight(1f)) { shown ->
                val loaded = settings ?: return@StepPager
                when (shown) {
                    OnboardingStep.WELCOME -> WelcomePage()
                    OnboardingStep.LAYOUT -> LayoutPage(loaded.homeMode, viewModel::chooseHomeMode)
                    OnboardingStep.DONE -> DonePage()
                    else -> {
                        shown.lesson(loaded)?.let { LessonPage(it) }
                        shown.access?.let { access ->
                            AccessPage(
                                access = access,
                                state = accessState(access, loaded, granted, refused, noPage),
                                counts = loaded.notificationCounts,
                                onAsk = { requests.ask(access) },
                                onTurnOn = { viewModel.turnOn(access) },
                                onAppInfo = { requests.openAppInfo(access) },
                                onCounts = viewModel::showCounts,
                            )
                        }
                    }
                }
            }
            Button(
                onClick = { if (step == OnboardingStep.DONE) finish() else viewModel.next() },
                modifier = Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .heightIn(min = 56.dp),
            ) {
                val label = when (step) {
                    OnboardingStep.WELCOME -> R.string.onboarding_welcome_start
                    OnboardingStep.DONE -> if (replay) R.string.onboarding_done_close else R.string.onboarding_done_finish
                    else -> R.string.onboarding_next
                }
                Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** back, progress, and skip; the ends hide what makes no sense there but keep its room, so nothing jumps */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopRow(step: OnboardingStep, steps: List<OnboardingStep>, onBack: () -> Unit, onSkip: () -> Unit) {
    val done = steps.position(step)
    val progress by animateFloatAsState(done / steps.lastIndex.toFloat(), MaterialTheme.motionScheme.slowEffectsSpec(), label = "progress")
    val position = stringResource(R.string.onboarding_progress, done + 1, steps.size)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            if (steps.before(step) != null) {
                IconButton(onClick = onBack) {
                    Icon(SparkSymbols.ArrowBack, contentDescription = stringResource(R.string.onboarding_back))
                }
            }
        }
        LinearWavyProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp)
                .clearAndSetSemantics { contentDescription = position },
        )
        Box(modifier = Modifier.widthIn(min = 72.dp), contentAlignment = Alignment.CenterEnd) {
            if (step != OnboardingStep.DONE) {
                TextButton(onClick = onSkip) { Text(stringResource(R.string.onboarding_skip)) }
            }
        }
    }
}

/** slides between pages the way settings does, later pages coming from the end */
@Composable
private fun StepPager(step: OnboardingStep, modifier: Modifier, page: @Composable (OnboardingStep) -> Unit) {
    val motion = MaterialTheme.motionScheme
    val mirror = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    AnimatedContent(
        targetState = step,
        modifier = modifier,
        transitionSpec = {
            val direction = mirror * if (targetState > initialState) 1 else -1
            val enter = slideInHorizontally(motion.defaultSpatialSpec()) { direction * it / 4 } + fadeIn(motion.defaultEffectsSpec())
            val exit = slideOutHorizontally(motion.defaultSpatialSpec()) { -direction * it / 4 } + fadeOut(motion.fastEffectsSpec())
            (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.Center,
        label = "onboarding step",
    ) { page(it) }
}

/** one page: art over a title and a short text, then [footer]. it scrolls when large text or a short screen needs it */
@Composable
internal fun OnboardingPage(
    title: String,
    body: String,
    footer: @Composable ColumnScope.() -> Unit = {},
    art: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            art()
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .semantics { heading() },
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            footer()
        }
    }
}

/** the page fills the window behind the bars, so their icons follow its theme until it goes */
@Composable
private fun SystemBarIcons() {
    val view = LocalView.current
    val dark = LocalSparkDarkTheme.current
    DisposableEffect(view, dark) {
        val window = (view.context as? Activity)?.window ?: return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        val statusBefore = controller.isAppearanceLightStatusBars
        val navigationBefore = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        onDispose {
            controller.isAppearanceLightStatusBars = statusBefore
            controller.isAppearanceLightNavigationBars = navigationBefore
        }
    }
}

/** lines stretched across a tablet are hard to read, so wide screens center the page at this width */
private val ContentMaxWidth = 480.dp
