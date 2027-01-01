package com.promenar.infinity.ui.common

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SettingsObjectLayoutTest {
    @Test fun onlyDesktopWithRoomForBothPanes() {
        assertFalse(splitSettingsObjects(1600f, false, false, 1f, false))
        assertFalse(splitSettingsObjects(932f, true, false, 1f, false))
        assertTrue(splitSettingsObjects(933f, true, false, 1f, false))
        assertFalse(splitSettingsObjects(948f, true, false, 1f, true))
        assertFalse(splitSettingsObjects(1000f, true, false, 1.3f, false))
    }

    @Test fun resizingKeepsTheExistingModeInsideTheBand() {
        assertTrue(splitSettingsObjects(909f, true, true, 1f, false))
        assertFalse(splitSettingsObjects(908f, true, true, 1f, false))
        assertFalse(splitSettingsObjects(909f, true, false, 1f, false))
        assertEquals(310f, settingsDirectoryWidth(940f, 1f))
        assertEquals(416f, settingsDirectoryWidth(2000f, 1f))
        assertEquals(466f, settingsDirectoryWidth(2000f, 1.5f))
    }
}
