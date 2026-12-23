/*
 * Epic Client for Android
 * Copyright (C) 2026 Epic Studios
 * Part of an unofficial modified version of Zalith Launcher 2 (Copyright (C) 2025-2026 MovTery and contributors).
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. It comes WITHOUT ANY WARRANTY.
 * See <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */


package com.epicstudios.epicclient

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpicClientTest {
    @Test
    fun `the in-game mod ranges match like they do on PC`() {
        assertTrue(EpicMods.inRange(">=1.16 <1.17", "1.16.5"))
        assertFalse(EpicMods.inRange(">=1.16 <1.17", "1.17"))
        assertTrue(EpicMods.inRange("1.21.11", "1.21.11"))
        assertFalse(EpicMods.inRange("1.21.11", "1.21.1"))
        assertTrue(EpicMods.inRange(">=26.1 <26.2", "26.1.2"))
        assertFalse(EpicMods.inRange(">=26.1", "26.4-snapshot-1"))
    }

    @Test
    fun `an update is only offered when the release has an apk`() {
        val exe = EpicUpdates.Asset("Epic-Client-Setup-1.4.2.exe", "https://example.com/a.exe", 1)
        val apk = EpicUpdates.Asset("Epic-Client-1.4.2.apk", "https://example.com/a.apk", 2)
        val release = EpicUpdates.Release("v1.4.2", "2026-12-24T00:00:00Z", null, listOf(exe))
        assertEquals(0, EpicUpdates.toRemoteData(release).code)
        val data = EpicUpdates.toRemoteData(release.copy(assets = listOf(exe, apk)))
        assertEquals(1004002, data.code)
        assertEquals(listOf("Epic-Client-1.4.2.apk"), data.files.map { it.fileName })
    }
}
