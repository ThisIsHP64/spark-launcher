package dev.gearturner.sparklauncher.core.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource

/**
 * spark's icon set: material symbols, rounded, at weight 400, grade 0, and 24dp, from google's
 * material-design-icons repository. a name ending in filled is the fill 1 cut, used where a glyph sits
 * on a colored circle; the rest are fill 0. the back arrow and chevron mirror in right to left layouts.
 */
object SparkSymbols {
    val Add: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_add)

    val AddHome: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_add_home)

    val Apps: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_apps_filled)

    val ArrowBack: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_arrow_back)

    val AspectRatio: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_aspect_ratio)

    val AutoAwesome: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_auto_awesome_filled)

    val Calculate: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_calculate)

    val Check: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_check)

    val ChevronRight: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_chevron_right)

    val Close: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_close)

    val Code: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_code)

    val Delete: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_delete)

    val Description: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_description)

    val Edit: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_edit)

    val Gesture: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_gesture_filled)

    val GridView: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_grid_view_filled)

    val Image: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_image)

    val Info: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_info)

    val InfoFilled: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_info_filled)

    val Lock: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_lock)

    val LockOpen: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_lock_open)

    val NotificationsActive: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_notifications_active)

    val Palette: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_palette_filled)

    val Person: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_person)

    val PushPin: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_push_pin)

    val Remove: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_remove)

    val Search: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_search)

    val Settings: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_settings)

    val Shield: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_shield)

    val SwipeVertical: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_swipe_vertical)

    val SystemUpdate: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_system_update)

    val TouchApp: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_touch_app)

    val Tune: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_tune)

    val VisibilityOff: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_visibility_off)

    val VisibilityOffFilled: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_visibility_off_filled)

    val Wallpaper: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_wallpaper)

    val Widgets: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_widgets)

    val Work: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.symbol_work)
}
