package dev.gearturner.sparklauncher.core.data

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gearturner.sparklauncher.core.model.ScreenClass
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * the size class of the screen spark is on right now. it follows the application's configuration,
 * which every activity and the janitor share, so a fold or unfold switches all of them together.
 */
@Singleton
class ScreenClassSource @Inject constructor(@ApplicationContext context: Context) {

    private val current = MutableStateFlow(ScreenClass.of(context.resources.configuration.smallestScreenWidthDp))

    val screenClass: StateFlow<ScreenClass> = current.asStateFlow()

    init {
        context.registerComponentCallbacks(
            object : ComponentCallbacks {
                override fun onConfigurationChanged(newConfig: Configuration) = report(newConfig)

                @Deprecated("required by the interface; low memory is not a size change")
                override fun onLowMemory() = Unit
            },
        )
    }

    /** the launcher window reports its own changes too, since it is the screen the layout is drawn on */
    fun report(config: Configuration) {
        current.value = ScreenClass.of(config.smallestScreenWidthDp)
    }
}
