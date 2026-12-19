package dev.gearturner.sparklauncher.feature.settings

import androidx.core.net.toUri
import dev.gearturner.sparklauncher.core.design.SparkSymbols
import dev.gearturner.sparklauncher.core.design.LogoFill
import dev.gearturner.sparklauncher.core.design.SparkTokens
import dev.gearturner.sparklauncher.core.design.SparkGroup
import dev.gearturner.sparklauncher.core.design.link
import dev.gearturner.sparklauncher.core.design.info
import dev.gearturner.sparklauncher.core.design.SparkSectionHeader
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.util.Log
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** a license spark or one of its libraries is shipped under, with its full text bundled in the app */
internal enum class LicenseKind(@StringRes val title: Int, @RawRes val text: Int) {
    GPL3(R.string.settings_license_gpl3, R.raw.license_gpl3),
    APACHE2(R.string.settings_license_apache2, R.raw.license_apache2),
    MIT_MATERIALKOLOR(R.string.settings_license_mit, R.raw.license_mit_materialkolor),
}

/** a library compiled into the app, credited on the open source licenses page */
internal data class OpenSourceLibrary(val name: String, val owner: String, val license: LicenseKind)

/** everything shipped in the apk; test only libraries are left out because they are not distributed */
internal val OpenSourceLibraries: List<OpenSourceLibrary> = listOf(
    OpenSourceLibrary("AndroidX Activity, Core, Lifecycle, and DataStore", "The Android Open Source Project", LicenseKind.APACHE2),
    OpenSourceLibrary("AndroidX Room", "The Android Open Source Project", LicenseKind.APACHE2),
    OpenSourceLibrary("Dagger and Hilt", "The Dagger Authors", LicenseKind.APACHE2),
    OpenSourceLibrary("Jetpack Compose and Material 3", "The Android Open Source Project", LicenseKind.APACHE2),
    OpenSourceLibrary("Kotlin standard library", "JetBrains", LicenseKind.APACHE2),
    OpenSourceLibrary("kotlinx.coroutines", "JetBrains", LicenseKind.APACHE2),
    OpenSourceLibrary("kotlinx.serialization", "JetBrains", LicenseKind.APACHE2),
    OpenSourceLibrary("Material icons", "Google", LicenseKind.APACHE2),
    OpenSourceLibrary("MaterialKolor", "Jordon de Hoog", LicenseKind.MIT_MATERIALKOLOR),
)

/**
 * license files wrap their lines at a fixed width, which reads badly on a phone. this keeps their
 * paragraphs but lets each one flow to the screen width.
 */
internal fun licenseParagraphs(text: String): List<String> =
    text.replace("\r\n", "\n")
        .split(Regex("\n\\s*\n"))
        .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.replace(Regex(" {2,}"), " ").trim() }
        .filter { it.isNotEmpty() }

internal fun LazyListScope.aboutPage(onOpenLicense: (LicenseKind) -> Unit, onOpenLibraries: () -> Unit, notify: (String) -> Unit) {
    item { BrandHeader(showDetails = true) }
    item { SparkSectionHeader(stringResource(R.string.settings_about_updates)) }
    item {
        val context = LocalContext.current
        val noBrowser = stringResource(R.string.settings_about_no_browser)
        SparkGroup {
            link(
                stringResource(R.string.settings_about_check_updates),
                stringResource(R.string.settings_about_check_updates_summary),
                SparkSymbols.SystemUpdate,
            ) { openReleasesPage(context) { notify(noBrowser) } }
        }
    }
    item { SparkSectionHeader(stringResource(R.string.settings_about_credits)) }
    item {
        SparkGroup {
            info(stringResource(R.string.settings_about_author), stringResource(R.string.settings_about_author_role), SparkSymbols.Person)
        }
    }
    item { SparkSectionHeader(stringResource(R.string.settings_about_legal)) }
    item {
        SparkGroup {
            info(stringResource(R.string.settings_about_privacy), stringResource(R.string.settings_about_privacy_summary), SparkSymbols.Shield)
            link(stringResource(R.string.settings_about_license), stringResource(R.string.settings_license_gpl3), SparkSymbols.Description) {
                onOpenLicense(LicenseKind.GPL3)
            }
            link(stringResource(R.string.settings_about_libraries), stringResource(R.string.settings_about_libraries_summary), SparkSymbols.Code) {
                onOpenLibraries()
            }
        }
    }
    item {
        Text(
            stringResource(R.string.settings_about_copyright),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }
}

internal fun LazyListScope.librariesPage(onOpenLicense: (LicenseKind) -> Unit) {
    item {
        SparkGroup {
            OpenSourceLibraries.forEach { library ->
                link(title = library.name, summary = "${library.owner} · ${stringResource(library.license.title)}", key = library.name) {
                    onOpenLicense(library.license)
                }
            }
        }
    }
}

internal fun LazyListScope.licenseTextPage(paragraphs: List<String>) {
    items(paragraphs.size) { index ->
        Text(
            paragraphs[index],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )
    }
}

/** the full text of a license, read off the main thread because the gpl alone is about 35 kilobytes */
@Composable
internal fun rememberLicenseParagraphs(kind: LicenseKind): List<String> {
    val resources = LocalResources.current
    val paragraphs by produceState(emptyList(), kind, resources) {
        value = withContext(Dispatchers.IO) { readLicense(resources, kind) }
    }
    return paragraphs
}

private fun readLicense(resources: Resources, kind: LicenseKind): List<String> = try {
    licenseParagraphs(resources.openRawResource(kind.text).bufferedReader().use { it.readText() })
} catch (e: IOException) {
    Log.w("AboutSettings", "could not read ${kind.name}", e)
    emptyList()
} catch (e: Resources.NotFoundException) {
    Log.w("AboutSettings", "missing ${kind.name}", e)
    emptyList()
}

/**
 * spark's glyph on its own, the app tile cut into an s with a spark hole at the end of each slit, in
 * the theme's primary color or the launcher icon's fire gradient, per the design choices in effect.
 * the slits and holes stay clear so the page shows through them, as the gradient does on the icon.
 */
@Composable
internal fun SparkGlyph(size: Dp, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val gradient = SparkTokens.Choices.logoFill == LogoFill.Fire
    val outline = remember { PathParser().parsePathString(GLYPH_PATH).toPath() }
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / GLYPH_SPAN
        // the brush is read in icon units too, since it is drawn inside the same transform as the path
        val fill = if (gradient) {
            // the launcher icon's fire, corner to corner across the tile
            Brush.linearGradient(
                0f to Color(0xFFFFC233),
                0.5f to Color(0xFFFF6B1A),
                1f to Color(0xFFD3300C),
                start = Offset(GLYPH_LEFT, GLYPH_TOP),
                end = Offset(GLYPH_LEFT + GLYPH_SPAN, GLYPH_TOP + GLYPH_SPAN),
            )
        } else {
            SolidColor(primary)
        }
        withTransform({
            scale(unit, unit, pivot = Offset.Zero)
            translate(-GLYPH_LEFT, -GLYPH_TOP)
        }) {
            drawPath(outline, fill)
        }
    }
}

/**
 * the tile's outline on the 108 unit adaptive icon canvas, copied from ic_launcher_foreground.xml and
 * art/spark-launcher-icon.svg so all three draw one shape; the slits are traced into the outline, so
 * no edge has to meet another
 */
private const val GLYPH_PATH =
    "M40,30 H68 A10,10 0 0 1 78,40 V41 H52.6 A5.5,5.5 0 1 0 52.6,48 H78 V68 A10,10 0 0 1 68,78 " +
        "H40 A10,10 0 0 1 30,68 V67 H55.4 A5.5,5.5 0 1 0 55.4,60 H30 V40 A10,10 0 0 1 40,30 Z"

// the tile's square on that canvas, which the glyph is cropped to
private const val GLYPH_LEFT = 30f
private const val GLYPH_TOP = 30f
private const val GLYPH_SPAN = 48f

/** spark's icon and name; the about page ([showDetails]) centers them above the version and tagline, the main page stacks a left aligned logo over a large title */
@Composable
internal fun BrandHeader(showDetails: Boolean) {
    val context = LocalContext.current
    val version = remember(context) { appVersion(context) }
    if (!showDetails) {
        // the main page leads with a left aligned logo and a large title under it
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            SparkGlyph(ROW_ICON)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineLarge)
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SparkGlyph(HEADER_ICON)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.settings_about_app_name), style = MaterialTheme.typography.headlineSmall)
        if (showDetails && version != null) {
            Text(
                stringResource(R.string.settings_about_version, version),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showDetails) {
            Text(
                stringResource(R.string.settings_about_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** the app has no internet access of its own, so updates are checked by handing the page to the browser */
private fun openReleasesPage(context: Context, onNoBrowser: () -> Unit) {
    val intent = Intent(Intent.ACTION_VIEW, RELEASES_URL.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w("AboutSettings", "no browser to open the releases page", e)
        onNoBrowser()
    }
}

private const val RELEASES_URL = "https://github.com/ThisIsHP64/spark-launcher/releases"

private fun appVersion(context: Context): String? = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
} catch (e: PackageManager.NameNotFoundException) {
    null
}

private val HEADER_ICON = 72.dp
private val ROW_ICON = 56.dp
