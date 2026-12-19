package dev.gearturner.sparklauncher.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * one decision in spark's design language where the references disagree. each option names the
 * reference it comes from (material 3 expressive, aosp settingslib, or pixel settings), so the
 * alternatives stay on record next to the pick.
 */
interface DesignOption {
    val title: String
    val source: String
}

/** the page behind a group and the rows inside it */
enum class RowColors(override val title: String, override val source: String) : DesignOption {
    Lifted("Surface container page, surface bright rows", "SettingsLib"),
    Material("Surface page, surface container rows", "M3 Expressive"),
}

/** the shortest a row may be */
enum class RowHeight(override val title: String, override val source: String) : DesignOption {
    Roomy("72dp", "SettingsLib"),
    Compact("56dp", "M3 Expressive"),
}

/** how round a group is at its outer edges; rows always meet at 4dp */
enum class GroupCorners(override val title: String, override val source: String) : DesignOption {
    Medium("20dp", "SettingsLib"),
    Small("16dp", "M3 Expressive"),
    Large("28dp", "SettingsLib selected"),
}

/** where a row's icon and control sit once its text wraps */
enum class ControlAlignment(override val title: String, override val source: String) : DesignOption {
    Centered("Always centered", "SettingsLib"),
    TopWhenTall("Top aligned from 88dp", "M3 Expressive"),
}

/** what the switch thumb shows */
enum class SwitchThumb(override val title: String, override val source: String) : DesignOption {
    CheckAndCross("Check when on, cross when off", "SettingsLib"),
    CheckOnly("Check when on", "M3 Expressive option"),
    Plain("No icon", "M3 Expressive default"),
}

/** how a chosen radio row looks */
enum class SelectedRow(override val title: String, override val source: String) : DesignOption {
    RadioOnly("Radio button only", "SettingsLib"),
    Filled("Filled and rounded row", "M3 Expressive"),
    FilledFlat("Filled row, keeps its shape", "M3 Expressive fill, SettingsLib corners"),
}

/** what a row does with its shape while pressed */
enum class PressShape(override val title: String, override val source: String) : DesignOption {
    Fixed("Keeps its shape", "SettingsLib"),
    Morph("Rounds fully", "M3 Expressive"),
}

/** how a pick one dialog lists its options */
enum class DialogList(override val title: String, override val source: String) : DesignOption {
    Plain("Plain radio list", "SettingsLib"),
    Segmented("Segmented tiles", "M3 Expressive"),
}

/** the way back from a page */
enum class BackButton(override val title: String, override val source: String) : DesignOption {
    FilledCircle("Filled circle", "SettingsLib"),
    Plain("Plain icon", "M3 Expressive"),
}

/** the icons that lead the top level of settings */
enum class SectionIcons(override val title: String, override val source: String) : DesignOption {
    ThemeCircle("Theme color circles", "Pixel Settings"),
    SparkCircle("Spark orange circles", "Pixel Settings, Spark logo"),
    PixelHues("A hue per section", "Pixel Settings"),
    PlainIcons("Plain icons", "M3 Expressive"),
}

/** how spark's logo is filled in settings */
enum class LogoFill(override val title: String, override val source: String) : DesignOption {
    Theme("Theme primary", "Spark"),
    Fire("Fire gradient", "Spark launcher icon"),
}

/** where footer notes start */
enum class FooterInset(override val title: String, override val source: String) : DesignOption {
    WithHeaders("24dp, with the section headers", "Pixel Settings"),
    Edge("16dp", "SettingsLib"),
}

/** the fill behind a long press menu's groups */
enum class MenuColors(override val title: String, override val source: String) : DesignOption {
    Standard("Standard menu colors", "M3 Expressive"),
    Vibrant("Vibrant menu colors", "M3 Expressive"),
    Lifted("Settings row color", "SettingsLib"),
}

/** how a long press menu shows its everyday actions, such as app info and widgets */
enum class MenuActions(override val title: String, override val source: String) : DesignOption {
    Rows("One row each", "M3 Expressive"),
    IconRow("One row of icon buttons", "Pixel Launcher"),
}

/** the shortest a long press menu row may be */
enum class MenuRowHeight(override val title: String, override val source: String) : DesignOption {
    Standard("48dp", "M3 Expressive"),
    Tall("56dp", "Spark"),
}

/** whether a long press menu's rows sit apart, as settings rows do, or share one container per group */
enum class MenuRowGap(override val title: String, override val source: String) : DesignOption {
    Gap("Rows as tiles with a 2dp gap", "SettingsLib"),
    Joined("One container per group", "M3 Expressive"),
}

/** how a long press menu marks actions that remove something */
enum class MenuDestructive(override val title: String, override val source: String) : DesignOption {
    ErrorColor("Error colored text and icon", "M3 Expressive"),
    Plain("Plain, set apart by its own group", "Pixel Launcher"),
}

/**
 * every contested decision at once. the defaults are the language as it stands, picked on the phone;
 * the other options stay so a decision can be revisited without rebuilding it.
 */
@Immutable
data class DesignChoices(
    val rowColors: RowColors = RowColors.Lifted,
    val rowHeight: RowHeight = RowHeight.Roomy,
    val groupCorners: GroupCorners = GroupCorners.Small,
    val controlAlignment: ControlAlignment = ControlAlignment.Centered,
    val switchThumb: SwitchThumb = SwitchThumb.CheckAndCross,
    val selectedRow: SelectedRow = SelectedRow.FilledFlat,
    val pressShape: PressShape = PressShape.Fixed,
    val dialogList: DialogList = DialogList.Segmented,
    val backButton: BackButton = BackButton.FilledCircle,
    val sectionIcons: SectionIcons = SectionIcons.ThemeCircle,
    val logoFill: LogoFill = LogoFill.Theme,
    val footerInset: FooterInset = FooterInset.WithHeaders,
    val menuColors: MenuColors = MenuColors.Lifted,
    val menuActions: MenuActions = MenuActions.Rows,
    val menuRowHeight: MenuRowHeight = MenuRowHeight.Standard,
    val menuDestructive: MenuDestructive = MenuDestructive.ErrorColor,
    val menuRowGap: MenuRowGap = MenuRowGap.Gap,
)

/**
 * where a component is drawn. settings follows the design choices; the launcher's own surfaces
 * follow material 3 expressive, apart from the few values spark overrides everywhere.
 */
enum class SparkSurface { Settings, Launcher }

/** the design choices in effect; nothing overrides the defaults today, but a preview can provide its own */
val LocalDesignChoices = staticCompositionLocalOf { DesignChoices() }
