// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Author Claude/bentzn
 * Generated 2026-12-18T10:00:00Z
 */
class StatusPaneFrontsTest {

    private static final Map<String, String> MAP_FRONT = Map.of("web. seller", "http://seller");


    private static Map<String, String> mapOf(String... arrKey) {
        Map<String, String> mapOut = new LinkedHashMap<>();
        for (String strKey : arrKey) {
            mapOut.put(strKey, "v");
        }
        return mapOut;
    }


    @Test
    void theFrontsStandAfterTheStacksOwnPages() {
        assertEquals(List.of("discovery", "ui. wallet", "ui. scan", "web. seller", "run directory"),
                List.copyOf(StatusPane.mapShown(
                        mapOf("discovery", "ui. wallet", "ui. scan", "run directory"), MAP_FRONT)
                        .keySet()));
    }


    @Test
    void withNoPagesOfItsOwnTheyStandLast() {
        assertEquals(List.of("discovery", "port", "web. seller"), List.copyOf(
                StatusPane.mapShown(mapOf("discovery", "port"), MAP_FRONT).keySet()));
    }


    /** Splice's pages and no description: the login stands after them alone. */
    @Test
    void theLoginStandsBesideThePagesThatAskForIt() {
        assertEquals(List.of("ui. wallet", "web.login.user", "web.login.password", "db.url"),
                List.copyOf(StatusPane.mapShown(mapOf("ui. wallet", "db.url"),
                        mapOf("web.login.user", "web.login.password")).keySet()));
    }


    @Test
    void aStackThatIsDownListsNothing() {
        assertTrue(StatusPane.mapShown(Map.of(), MAP_FRONT).isEmpty());
    }
}
