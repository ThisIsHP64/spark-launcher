package dev.gearturner.sparklauncher.feature.drawer

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerRhythmTest {

    @Test
    fun theFirstPieceMakesUpTheGapUnderTheBarOrTabs() {
        // the bar and tabs end flush, so a row group keeping 1dp above itself needs 15dp more
        assertEquals(15.dp, drawerGapBefore(above = null, below = 1.dp))
    }

    @Test
    fun appsUnderRowsCountBothPiecesOwnRoom() {
        // a row's 1dp below and an icon cell's 12dp above leave 3dp to add
        assertEquals(3.dp, drawerGapBefore(above = 1.dp, below = 12.dp))
    }

    @Test
    fun roomierNeighboursThanTheGapAddNothing() {
        assertEquals(0.dp, drawerGapBefore(above = 12.dp, below = 12.dp))
    }
}
