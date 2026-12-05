// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.runtime.localnet.LocalNetPorts;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WHAT THE WINDOW DOES WITH A TOPOLOGY THAT IS NOT THE STOCK THREE - his
 * instruction of 2026-11-17, `todo.md` A-95. Both rules are static so they
 * can be measured without a display.
 *
 * Author Claude/bentzn
 */
class SandboxWindowRolesTest {

    /** THE SV LAST, and every other participant in the list's own order. */
    @Test
    void theTabOrderKeepsTheRuleRatherThanTheNames() {
        assertEquals(List.of("app-provider", "app-user", "sv"),
                SandboxWindow.lstRoleTabOf(LocalNetPorts.LST_ROLE));
        assertEquals(List.of("app-provider", "alice", "bob", "sv"),
                SandboxWindow.lstRoleTabOf(List.of("sv", "app-provider", "alice", "bob")));
        // A BLANK RESERVES AN INDEX AND IS NOT A PARTICIPANT.
        assertEquals(List.of("alice", "sv"),
                SandboxWindow.lstRoleTabOf(Arrays.asList("sv", "", "alice")));
    }


    /** PHARMA IS THE STOCK THREE'S - D-939, his answer 4 of 2026-11-17. */
    @Test
    void pharmaIsOfferedOnTheStockThreeAndNowhereElse() {
        assertTrue(SandboxWindow.flagPharmaOffered(LocalNetPorts.LST_ROLE));
        assertFalse(SandboxWindow.flagPharmaOffered(
                List.of("sv", "app-provider", "app-user", "alice")));
        assertFalse(SandboxWindow.flagPharmaOffered(List.of("sv", "app-provider")));
        assertFalse(SandboxWindow.flagPharmaOffered(List.of()));
    }

}
