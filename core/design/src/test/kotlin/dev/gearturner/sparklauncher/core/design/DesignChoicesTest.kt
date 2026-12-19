package dev.gearturner.sparklauncher.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

class DesignChoicesTest {

    @Test
    fun theDefaultsAreTheLanguageAsItStands() {
        val defaults = DesignChoices()
        assertEquals(RowColors.Lifted, defaults.rowColors)
        assertEquals(RowHeight.Roomy, defaults.rowHeight)
        assertEquals(GroupCorners.Small, defaults.groupCorners)
        assertEquals(ControlAlignment.Centered, defaults.controlAlignment)
        assertEquals(SwitchThumb.CheckAndCross, defaults.switchThumb)
        assertEquals(SelectedRow.FilledFlat, defaults.selectedRow)
        assertEquals(PressShape.Fixed, defaults.pressShape)
        assertEquals(DialogList.Segmented, defaults.dialogList)
        assertEquals(BackButton.FilledCircle, defaults.backButton)
        assertEquals(SectionIcons.ThemeCircle, defaults.sectionIcons)
        assertEquals(LogoFill.Theme, defaults.logoFill)
        assertEquals(FooterInset.WithHeaders, defaults.footerInset)
        assertEquals(MenuColors.Lifted, defaults.menuColors)
        assertEquals(MenuActions.Rows, defaults.menuActions)
        assertEquals(MenuRowHeight.Standard, defaults.menuRowHeight)
        assertEquals(MenuDestructive.ErrorColor, defaults.menuDestructive)
        assertEquals(MenuRowGap.Gap, defaults.menuRowGap)
    }
}
