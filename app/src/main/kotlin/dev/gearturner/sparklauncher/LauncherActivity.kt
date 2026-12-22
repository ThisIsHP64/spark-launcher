package dev.gearturner.sparklauncher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import dev.gearturner.sparklauncher.core.apps.NotificationDots
import dev.gearturner.sparklauncher.core.ui.LocalNotificationCounts
import dev.gearturner.sparklauncher.core.ui.LocalNotificationDots

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.os.UserManager
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gearturner.sparklauncher.core.data.ScreenClassSource
import dev.gearturner.sparklauncher.core.data.SettingsRepository
import dev.gearturner.sparklauncher.feature.onboarding.OnboardingScreen
import dev.gearturner.sparklauncher.feature.settings.SettingsActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.util.Consumer
import dagger.hilt.android.AndroidEntryPoint
import dev.gearturner.sparklauncher.core.icons.IconRepository
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.ScreenClass
import dev.gearturner.sparklauncher.core.design.SparkTheme
import dev.gearturner.sparklauncher.core.ui.HomeIconRegistry
import dev.gearturner.sparklauncher.core.ui.LocalHomeIconRegistry
import dev.gearturner.sparklauncher.core.ui.LocalIconRepository
import dev.gearturner.sparklauncher.core.ui.LocalLabelLines
import dev.gearturner.sparklauncher.core.ui.LocalGestureActions
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.ui.ProvideIconStyle
import dev.gearturner.sparklauncher.feature.widgets.LocalWidgetBinder
import dev.gearturner.sparklauncher.feature.widgets.LocalWidgetViews
import dev.gearturner.sparklauncher.feature.widgets.WidgetHostManager
import dev.gearturner.sparklauncher.feature.widgets.WidgetViews
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

@AndroidEntryPoint
class LauncherActivity : ComponentActivity() {

    @Inject
    lateinit var iconRepository: IconRepository

    @Inject
    lateinit var userManager: UserManager

    @Inject
    lateinit var widgetHost: WidgetHostManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var appsRepository: AppsRepository

    @Inject
    lateinit var notificationDots: NotificationDots

    @Inject
    lateinit var screens: ScreenClassSource

    private lateinit var widgetBinder: WidgetBindFlow
    private lateinit var systemActions: SystemActions
    private lateinit var widgetViews: WidgetViews

    // owned by the activity so the swipe home handshake can be answered before compose recomposes
    private val iconRegistry = HomeIconRegistry()
    private var floatingIcon: FloatingIconSurface? = null

    // only the latest press matters; older ones are dropped rather than queued up
    private val homePresses = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val homePressEvents = homePresses.asSharedFlow()

    private val homeIntentListener = Consumer<Intent> { intent ->
        answerGestureContract(intent)
        // home intents also arrive when returning from another app; only presses made while
        // already looking at home should close the drawer or scroll, matching aosp's check
        val broughtToFront = intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0
        val alreadyOnHome = hasWindowFocus() && !broughtToFront
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME) && alreadyOnHome) {
            homePresses.tryEmit(Unit)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // the default auto style turns navigation bar contrast enforcement back on, overriding the
        // theme, which makes the system draw a translucent scrim behind the home bar; a dark
        // transparent style keeps the wallpaper visible to the edge and leaves enforcement off
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        screens.report(resources.configuration)
        applyOrientationPolicy(resources.configuration)
        addOnNewIntentListener(homeIntentListener)
        answerGestureContract(intent)
        widgetBinder = WidgetBindFlow(this, widgetHost)
        widgetViews = WidgetViews(this, widgetHost)
        systemActions = SystemActions(this, appsRepository, ::openSettings)
        lifecycleScope.launch { widgetHost.releaseOrphans() }
        lifecycleScope.launch { widgetHost.releasedIds.collect { ids -> ids.forEach(widgetViews::release) } }
        setContent {
            // waiting for stored settings avoids drawing every icon twice, once in the wrong style
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val loaded = settings ?: return@setContent
            val dots by notificationDots.dots.collectAsStateWithLifecycle()
            val counts by notificationDots.counts.collectAsStateWithLifecycle()
            SparkTheme(loaded) {
                CompositionLocalProvider(
                    // the launcher window has no surface of its own, so text and icons outside one
                    // would otherwise fall back to black; anything over the wallpaper sets its own color
                    LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                    LocalIconRepository provides iconRepository,
                    LocalHomeIconRegistry provides iconRegistry,
                    LocalWidgetBinder provides widgetBinder,
                    LocalWidgetViews provides widgetViews,
                    LocalLabelLines provides loaded.labelLines,
                    LocalGestureActions provides systemActions,
                    LocalNotificationDots provides if (loaded.notificationDots) dots else emptySet(),
                    LocalNotificationCounts provides counts.takeIf { loaded.notificationDots && loaded.notificationCounts },
                ) {
                    ProvideIconStyle(loaded) {
                        // home is not composed until the introduction ends, so its starter layout lands
                        // in the layout chosen there; it then appears behind the fading introduction
                        val introducing = !loaded.onboardingDone
                        if (!introducing) LauncherRoot(homePresses = homePressEvents, onOpenSettings = ::openSettings)
                        AnimatedVisibility(
                            visible = introducing,
                            enter = EnterTransition.None,
                            exit = fadeOut(MaterialTheme.motionScheme.slowEffectsSpec()),
                        ) {
                            OnboardingScreen(onFinished = {})
                        }
                    }
                }
            }
        }
    }

    /**
     * replies with where the closing app's icon sits so the system animates the window into it.
     * when the icon is not on the visible page or dock nothing is sent and the system uses its
     * default animation, which is the right outcome for an app with no visible icon.
     */
    private fun answerGestureContract(intent: Intent?) {
        val contract = GestureNavContract.consume(intent) ?: return
        val key = AppKey(
            packageName = contract.component.packageName,
            className = contract.component.className,
            userSerial = userManager.getSerialNumberForUser(contract.user),
        )
        val target = iconRegistry.findOnScreen(key) ?: return
        val bitmap = target.anchor.icon?.asAndroidBitmap()
        floatingIcon?.dismiss()
        if (bitmap == null) {
            // without a rendered icon the window still lands in the right place, just without the crossfade
            contract.sendEndPosition(target.bounds, iconSurface = null, onFinished = null)
            return
        }
        target.anchor.coveredByFloatingIcon = true
        floatingIcon = FloatingIconSurface(
            activity = this,
            bounds = target.bounds,
            icon = bitmap,
            knockout = target.anchor.knockout,
            onReady = { surface, onFinished -> contract.sendEndPosition(target.bounds, surface, onFinished) },
            onDismissed = { target.anchor.coveredByFloatingIcon = false },
        ).also { it.show() }
    }

    // folding or unfolding does not recreate the activity because the manifest handles size changes itself
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // reported from here too, since the application's own callback can arrive after this window redraws
        screens.report(newConfig)
        applyOrientationPolicy(newConfig)
    }

    /**
     * locks phone sized screens to portrait, where the home layout looks cramped sideways, and lets
     * tablet sized screens rotate freely. the smallest width stays the same through a rotation but
     * changes when a foldable opens or closes, so a closed foldable acts like a phone and an open one
     * acts like a tablet without any hinge detection.
     */
    private fun applyOrientationPolicy(config: Configuration) {
        val wanted = if (ScreenClass.of(config.smallestScreenWidthDp) == ScreenClass.COMPACT) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            // unspecified defers to the system, so the user's rotation lock is still respected
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        // requesting the same value again can still trigger a needless relayout pass in the window manager
        if (requestedOrientation != wanted) requestedOrientation = wanted
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    override fun onStart() {
        super.onStart()
        widgetHost.startListening()
    }

    override fun onStop() {
        widgetHost.stopListening()
        super.onStop()
    }

    // appwidgethost can only start a widget's setup screen with a request code, so results land here
    @Deprecated("routes widget bind and setup results, which have no activity result api equivalent")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!widgetBinder.onActivityResult(requestCode, resultCode)) {
            @Suppress("DEPRECATION")
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onPause() {
        // a new interaction replaces any stand in icon left from an interrupted animation
        floatingIcon?.dismiss()
        floatingIcon = null
        super.onPause()
    }

    override fun onDestroy() {
        floatingIcon?.dismiss()
        widgetViews.clear()
        removeOnNewIntentListener(homeIntentListener)
        super.onDestroy()
    }
}
