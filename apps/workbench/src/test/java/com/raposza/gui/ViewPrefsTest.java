// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.settings.UiSettings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

/**
 * Author Claude/bentzn
 * Generated 2026-12-18T11:30:00Z
 */
class ViewPrefsTest {

    @TempDir
    Path dirTmp;


    @Test
    void aFilterThatIsOffHidesNothingAndKeepsItsPatterns() {
        Path file = dirTmp.resolve(UiSettings.STR_FILE);
        ViewPrefs prefs = new ViewPrefs(new UiSettings(file));
        assertTrue(prefs.flagFilter(), "in force until it is switched off");

        prefs.setHidden(List.of("Splice*"));
        assertEquals(List.of("Splice*"), prefs.filter().lstText());

        prefs.setFilterOn(false);
        assertTrue(prefs.filter().isEmpty());

        ViewPrefs prefsNext = new ViewPrefs(new UiSettings(file));
        assertFalse(prefsNext.flagFilter());
        assertTrue(prefsNext.filter().isEmpty());
        assertEquals(List.of("Splice*"), prefsNext.filterKept().lstText());
        prefsNext.setFilterOn(true);
        assertEquals(List.of("Splice*"), prefsNext.filter().lstText());
    }
}
