package dev.gearturner.sparklauncher.feature.widgets

import android.annotation.SuppressLint
import androidx.compose.ui.platform.LocalConfiguration
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * shows what a widget looks like, scaled to fit [box]. android 12 widgets can ship a live layout
 * as their preview, which is drawn through a throwaway host view; older ones ship an image, and
 * the rest show their app's icon on a plate. a caller that already loaded [picture] passes it in,
 * so a second copy of the preview never starts out blank.
 */
@Composable
fun WidgetPreview(
    provider: WidgetProvider,
    fullWidth: Dp,
    fullHeight: Dp,
    box: Dp,
    picture: PreviewPicture? = rememberPreviewPicture(provider),
) {
    val scale = min(box / fullWidth, box / fullHeight).coerceAtMost(1f)
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = Modifier
            .size(fullWidth * scale, fullHeight * scale)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val layoutId = provider.info.previewLayout
        if (layoutId != 0) {
            AndroidView(
                factory = { context ->
                    InertHostView(context).apply {
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                        setAppWidget(NO_WIDGET_ID, provider.info)
                        try {
                            updateAppWidget(RemoteViews(provider.info.provider.packageName, layoutId))
                        } catch (e: RuntimeException) {
                            // a broken preview layout falls back to the host view's own error state
                        }
                    }
                },
                modifier = Modifier
                    .requiredSize(fullWidth, fullHeight)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
            )
        } else {
            if (picture != null && !picture.isIcon) {
                Image(bitmap = picture.image, contentDescription = null, modifier = Modifier.size(fullWidth * scale, fullHeight * scale))
            } else {
                Box(
                    modifier = Modifier
                        .size(fullWidth * scale, fullHeight * scale)
                        .background(LauncherTokens.PlaceholderColor, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    picture?.let { Image(bitmap = it.image, contentDescription = null, modifier = Modifier.size(PreviewIconSize)) }
                }
            }
        }
    }
}

/**
 * a preview is only a picture, so its buttons must never fire. intercepting stops every child from
 * seeing a touch, and not handling it lets the card's own tap and drag gestures still receive it.
 */
// the view never handles a tap itself, so there is no click for accessibility services to perform
@SuppressLint("ClickableViewAccessibility")
internal class InertHostView(context: Context) : FlushWidgetHostView(context) {
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

    override fun onTouchEvent(event: MotionEvent): Boolean = false

    // a preview layout may fix its own size, such as google clock's 380dp analog dial, and would be
    // cropped by a smaller frame. the framework centers the content, so scaling about its middle fits it
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val content = getChildAt(0) ?: return
        val fit = previewFitScale(content.width, content.height, right - left, bottom - top)
        content.scaleX = fit
        content.scaleY = fit
    }
}

/** how much to shrink content so all of it shows inside a frame. content that already fits is never enlarged */
internal fun previewFitScale(contentWidth: Int, contentHeight: Int, frameWidth: Int, frameHeight: Int): Float {
    if (contentWidth <= 0 || contentHeight <= 0 || frameWidth <= 0 || frameHeight <= 0) return 1f
    return min(frameWidth.toFloat() / contentWidth, frameHeight.toFloat() / contentHeight).coerceAtMost(1f)
}

/** where a widget's preview comes from, in the order spark prefers them */
internal enum class PreviewSource { Layout, Image, Icon }

internal fun previewSource(previewLayout: Int, previewImage: Int): PreviewSource = when {
    previewLayout != 0 -> PreviewSource.Layout
    previewImage != 0 -> PreviewSource.Image
    else -> PreviewSource.Icon
}

/** a loaded preview bitmap. an app icon is told apart because it must not be stretched to the widget's size */
@Immutable
class PreviewPicture(val image: ImageBitmap, val isIcon: Boolean)

/** the bitmap for a widget with no preview layout, or null while it loads and for widgets that have a layout */
@Composable
fun rememberPreviewPicture(provider: WidgetProvider): PreviewPicture? {
    val context = LocalContext.current
    // from the composition's configuration, so a display size change reloads previews at the new density
    val density = LocalConfiguration.current.densityDpi
    return produceState<PreviewPicture?>(null, provider.key, density) {
        val info = provider.info
        val source = previewSource(info.previewLayout, info.previewImage)
        if (source == PreviewSource.Layout) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                // an image that is declared but missing still falls back to the icon
                val image = if (source == PreviewSource.Image) info.loadPreviewImage(context, density) else null
                (image ?: info.loadIcon(context, density))
                    ?.toBitmap()
                    ?.asImageBitmap()
                    ?.let { PreviewPicture(it, isIcon = image == null) }
            } catch (e: RuntimeException) {
                null
            }
        }
    }.value
}

private val PreviewIconSize = 48.dp

private const val NO_WIDGET_ID = -1
