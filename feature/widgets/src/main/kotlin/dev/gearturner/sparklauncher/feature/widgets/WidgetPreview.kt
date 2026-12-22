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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * shows what a widget looks like, scaled to fit [box]. android 12 widgets can ship a live layout
 * as their preview, which is drawn through a throwaway host view; older ones ship an image.
 */
@Composable
fun WidgetPreview(provider: WidgetProvider, fullWidth: Dp, fullHeight: Dp, box: Dp) {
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
            val image = rememberPreviewImage(provider)
            if (image != null) {
                Image(bitmap = image, contentDescription = null, modifier = Modifier.size(fullWidth * scale, fullHeight * scale))
            } else {
                Box(
                    modifier = Modifier
                        .size(fullWidth * scale, fullHeight * scale)
                        .background(LauncherTokens.PlaceholderColor, shape),
                )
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

@Composable
fun rememberPreviewImage(provider: WidgetProvider): ImageBitmap? {
    val context = LocalContext.current
    // from the composition's configuration, so a display size change reloads previews at the new density
    val density = LocalConfiguration.current.densityDpi
    return produceState<ImageBitmap?>(null, provider.key, density) {
        value = withContext(Dispatchers.IO) {
            try {
                (provider.info.loadPreviewImage(context, density) ?: provider.info.loadIcon(context, density))
                    ?.toBitmap()
                    ?.asImageBitmap()
            } catch (e: RuntimeException) {
                null
            }
        }
    }.value
}

private const val NO_WIDGET_ID = -1
