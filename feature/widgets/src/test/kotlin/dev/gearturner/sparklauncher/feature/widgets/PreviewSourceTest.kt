package dev.gearturner.sparklauncher.feature.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewSourceTest {

    @Test
    fun aLayoutWithNoImageIsDrawnFromTheLayout() {
        assertEquals(PreviewSource.Layout, previewSource(previewLayout = LAYOUT, previewImage = 0))
    }

    @Test
    fun aLayoutWinsOverAnImage() {
        assertEquals(PreviewSource.Layout, previewSource(previewLayout = LAYOUT, previewImage = IMAGE))
    }

    @Test
    fun anImageIsUsedWhenThereIsNoLayout() {
        assertEquals(PreviewSource.Image, previewSource(previewLayout = 0, previewImage = IMAGE))
    }

    @Test
    fun theIconStandsInWhenAWidgetShipsNeither() {
        assertEquals(PreviewSource.Icon, previewSource(previewLayout = 0, previewImage = 0))
    }

    private companion object {
        const val LAYOUT = 0x7f0e004f
        const val IMAGE = 0x7f080105
    }
}
