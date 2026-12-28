package com.seamless.player.data

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class TrashEntryTest {
    private val start = 1_800_000_000_000L
    private val entry = TrashEntry(File("sample"), "clip.mp4", "Movies/", "video/mp4", 200L, start)
    @Test fun recoverableUntilTheLastMillisecond() {
        assertFalse(entry.expired(start + 604799999L))
        assertFalse(entry.expired(start))
    }
    @Test fun expiresAfterSevenFullDays() {
        assertTrue(entry.expired(start + 604800000L))
        assertTrue(entry.expired(start + 999999999L))
    }
}
