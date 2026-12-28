// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Author Claude/bentzn
 * Generated 2026-12-18T12:30:00Z
 */
class MouseBackTest {

    @Test
    void theBackButtonIsNumberedByThePlatform() {
        assertEquals(6, MainWindow.nButtonBack("Linux"));
        assertEquals(4, MainWindow.nButtonBack("Windows 11"));
        assertEquals(4, MainWindow.nButtonBack("Mac OS X"));
    }
}
