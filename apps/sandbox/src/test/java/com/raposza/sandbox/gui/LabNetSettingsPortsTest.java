// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.raposza.labnet.LocalNetPorts;
import com.raposza.settings.RaposzaSettings;

import org.junit.jupiter.api.Test;

/**
 * RaposzaSettings states LabNet's port defaults and spans as its own
 * constants since 2026-12-13, because raposza-settings does not depend on
 * LabNet - his decision of 2026-12-10. This holds them equal to LabNet's, so
 * a LabNet release that moves one fails the build here rather than moving the
 * Settings tab's caps away from what LabNet binds.
 *
 * Author Claude/bentzn
 * Generated 2026-12-13T18:29:35Z
 */
class LabNetSettingsPortsTest {

    @Test
    void the_settings_state_labnets_numbers() {
        assertEquals(LocalNetPorts.N_PORT_FIRST_DEFAULT, RaposzaSettings.N_PORT_FIRST_DEFAULT);
        assertEquals(LocalNetPorts.N_PORT_UI_FIRST_DEFAULT,
                RaposzaSettings.N_PORT_UI_FIRST_DEFAULT);
        assertEquals(LocalNetPorts.N_PORT_POSTGRES_DEFAULT,
                RaposzaSettings.N_PORT_POSTGRES_DEFAULT);
        assertEquals(LocalNetPorts.N_SPAN_NODE, RaposzaSettings.N_SPAN_NODE);
        assertEquals(LocalNetPorts.N_SPAN_UI, RaposzaSettings.N_SPAN_UI);
    }


    /** `todo.md` A-42: the default settings number LabNet as its own defaults. */
    @Test
    void the_default_settings_number_labnet_as_its_defaults() {
        RaposzaSettings settings = RaposzaSettings.ofDefaults();
        assertEquals(LocalNetPorts.ofDefaults(), LocalNetPorts.ofFirst(settings.nPortFirst(),
                settings.nPortUiFirst(), settings.nPortPostgres()));
    }
}
