package com.seamless.player.data

import org.junit.Assert.*
import org.junit.Test

class GridSnapshotsTest {
    private val scans = GridSnapshots<Int>()
    private val library = setOf("Hidden/")
    private val shorts = library + "Locked/"

    @Test fun distinctVisibilityRulesNeverShareVideos() {
        scans.save(library, listOf(1, 2))
        assertNull(scans.read(shorts))
        scans.save(shorts, listOf(1))
        assertEquals(listOf(1, 2), scans.read(library))
        assertEquals(listOf(1), scans.read(shorts))
    }

    @Test fun emptyRefreshReplacesOldItemsAndPermissionLossClearsEveryScan() {
        scans.save(library, listOf(1))
        scans.save(shorts, listOf(2))
        scans.save(library, emptyList())
        assertEquals(emptyList<Int>(), scans.read(library))
        scans.clear()
        assertNull(scans.read(library))
        assertNull(scans.read(shorts))
    }

    @Test fun retainsOnlyTheTwoMostRecentlyUpdatedScopes() {
        scans.save(emptySet(), listOf(1, 2, 3))
        scans.save(library, listOf(1, 2))
        scans.save(shorts, listOf(1))
        assertNull(scans.read(emptySet()))
        assertNotNull(scans.read(library))
        assertNotNull(scans.read(shorts))
    }
}
