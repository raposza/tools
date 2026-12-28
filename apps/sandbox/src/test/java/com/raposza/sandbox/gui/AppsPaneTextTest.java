// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.sandbox.app.SetupDoc;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

/**
 * What the Apps tab reads from its dialog and shows in its table, without a
 * window.
 *
 * Author Claude/bentzn
 */
class AppsPaneTextTest {

    @Test
    void settingsAreReadOneALineAndWrittenBack() {
        Map<String, String> map = AppsPane.mapOfLines("a.b = 1\n\n  c=d=e  \r\nf=");

        assertEquals(List.of("a.b", "c", "f"), List.copyOf(map.keySet()));
        assertEquals("1", map.get("a.b"));
        assertEquals("d=e", map.get("c"));
        assertEquals("", map.get("f"));
        assertEquals("a.b=1\nc=d=e\nf=", AppsPane.strLinesOf(map));
        assertTrue(AppsPane.mapOfLines(null).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> AppsPane.mapOfLines("no equals"));
        assertThrows(IllegalArgumentException.class, () -> AppsPane.mapOfLines("=value"));
    }


    /** Another .json beside it was listed too: his screenshot of 2026-12-18. */
    @Test
    void onlyADescriptionFileIsOffered() {
        assertTrue(AppsPane.isDescription("demo.labnet.json"));
        assertFalse(AppsPane.isDescription("labnet-init-export.init.json"));
    }


    @Test
    void linksAreSeparatedByCommasOrBlanks() {
        assertEquals(List.of("a", "b", "c"), AppsPane.lstOfNames(" a, b  c,"));
        assertTrue(AppsPane.lstOfNames("  ").isEmpty());
        assertTrue(AppsPane.lstOfNames(null).isEmpty());
    }


    @Test
    void theRowsAreStandaloneFirstThenEachUnits() {
        SetupDoc doc = SetupDoc.ofNew("demo", "0.11.0");
        doc.addUnits(List.of(new SetupDoc.UnitSeed("app-provider", 1, false, List.of(),
                List.of("alice"))));
        doc.putApp("app-provider", new SetupDoc.AppEntry("api", "apps/api.jar", "/health",
                "alice", List.of(), Map.of(), Map.of()));
        doc.putApp(null, new SetupDoc.AppEntry("mock", "g:a:1", "/health", null, List.of(),
                Map.of(), Map.of()));

        List<Object[]> lstStopped = AppsPane.lstRow(doc, Map.of(), Map.of(), false);
        assertEquals(2, lstStopped.size());
        assertArrayEquals(new Object[] { "mock", "-", "g:a:1", "-", "-" }, lstStopped.get(0));
        assertArrayEquals(new Object[] { "api", "app-provider", "apps/api.jar", "-", "-" },
                lstStopped.get(1));

        List<Object[]> lstRunning = AppsPane.lstRow(doc, Map.of("mock", Integer.valueOf(30261),
                "api", Integer.valueOf(30262)), Map.of("api", AppsPane.STR_STATE_UP), true);
        assertArrayEquals(new Object[] { "mock", "-", "g:a:1", "30261",
                AppsPane.STR_STATE_STOPPED }, lstRunning.get(0));
        assertArrayEquals(new Object[] { "api", "app-provider", "apps/api.jar", "30262",
                AppsPane.STR_STATE_UP }, lstRunning.get(1));
    }
}
