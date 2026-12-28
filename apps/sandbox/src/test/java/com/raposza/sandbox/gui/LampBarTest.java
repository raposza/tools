// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.runtime.lifecycle.StackService_i.Health;

import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * The lights are green only when what they name serves - his instruction,
 * 2026-12-20.
 *
 * THE CONTROL CAN FAIL: two app servers of which one answers is the case a
 * light that watched processes would show green.
 *
 * Author Claude/bentzn
 * Generated 2026-12-20T06:40:00Z
 */
class LampBarTest {

    @Test
    void theAppServersAreGreenWhenEveryOneAnswers() {
        assertEquals(Health.OFF, LampBar.healthServers(true, 0, 0, 0));
        assertEquals(Health.STARTING, LampBar.healthServers(true, 2, 0, 0));
        assertEquals(Health.STARTING, LampBar.healthServers(true, 2, 2, 1));
        assertEquals(Health.UP, LampBar.healthServers(true, 2, 2, 2));
        assertEquals(Health.UP, LampBar.healthServers(false, 2, 2, 2));
    }


    @Test
    void anAppServerThatStopsIsRedAndOneStartedAgainIsOnItsWay() {
        assertEquals(Health.DOWN, LampBar.healthServers(false, 2, 1, 1));
        assertEquals(Health.STARTING, LampBar.healthServers(false, 2, 2, 1));
        assertEquals(Health.DOWN, LampBar.healthServers(false, 1, 0, 0));
    }


    @Test
    void theWebFrontsAreGreenWhenTheyServeAndRedWhenOneDoesNot() {
        assertEquals(Health.STARTING, LampBar.healthFronts(false, true));
        assertEquals(Health.UP, LampBar.healthFronts(true, false));
        assertEquals(Health.DOWN, LampBar.healthFronts(false, false));
    }


    /** Splice and its own pages, his decision of 2026-12-20. */
    @Test
    void oneLightForTwoIsGreenOnlyWhenBothAre() {
        assertEquals(Health.STARTING, LampBar.healthAll(List.of(Health.UP, Health.PENDING)));
        assertEquals(Health.STARTING, LampBar.healthAll(List.of(Health.STARTING, Health.PENDING)));
        assertEquals(Health.PENDING, LampBar.healthAll(List.of(Health.PENDING, Health.PENDING)));
        assertEquals(Health.UP, LampBar.healthAll(List.of(Health.UP, Health.UP)));
        assertEquals(Health.DOWN, LampBar.healthAll(List.of(Health.UP, Health.DOWN)));
        assertEquals(Health.UP, LampBar.healthAll(List.of(Health.UP, Health.OFF)));
        assertEquals(Health.OFF, LampBar.healthAll(List.of(Health.OFF, Health.OFF)));
    }


    /** What the line "LabNet up in" waits for. */
    @Test
    void everythingServesWhenWhatWasAskedForIsGreen() {
        assertTrue(LampBar.isServing(null, Health.OFF, Health.OFF));
        assertTrue(LampBar.isServing(Health.UP, Health.UP, Health.UP));
        assertFalse(LampBar.isServing(Health.STARTING, Health.UP, Health.UP));
        assertFalse(LampBar.isServing(Health.UP, Health.UP, Health.PENDING));
        assertFalse(LampBar.isServing(Health.UP, Health.DOWN, Health.UP));
    }
}
