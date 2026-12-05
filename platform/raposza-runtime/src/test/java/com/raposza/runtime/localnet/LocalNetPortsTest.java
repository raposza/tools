// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.localnet;

import com.raposza.runtime.port.PortClass;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The port classes on the LocalNetND numbering: nodes in 30xxx, the web UIs in
 * 31xxx, PostgreSQL in 32xxx, and no block leaving its thousand.
 *
 * Author Claude/bentzn
 */
class LocalNetPortsTest {

    @Test
    void theDefaultMapIsTheOneTheOperatorDecided() {
        LocalNetPorts ports = LocalNetPorts.ofDefaults();

        assertEquals(30010, ports.nPortFirst());
        assertEquals(30010, ports.nPortLedger("sv"));
        assertEquals(30015, ports.nPortGrpcHealth("sv"));
        assertEquals(30020, ports.nPortLedger("app-provider"));
        assertEquals(30032, ports.nPortJson("app-user"));
        // THE INFRASTRUCTURE BLOCK MOVED ABOVE THE TWENTY-THREE PARTICIPANTS -
        // his instruction of 2026-11-17. It was `first + 30`.
        assertEquals(30240, ports.nPortOf("sequencer.public"));
        assertEquals(30251, ports.nPortSvApp());
        assertEquals(31000, ports.nPortUi("sv"));
        assertEquals(31010, ports.nPortUi("app-provider"));
        assertEquals(31020, ports.nPortUi("app-user"));
        assertEquals(32101, ports.nPortPostgres());
    }


    /** THE CONTROL CAN FAIL: at 24 participants the block leaves its thousand. */
    @Test
    void twentyThreeParticipantsFitTheirThousandsAndTwentyFourDoNot() {
        List<String> lstRole = new ArrayList<>();
        for (int idx = 0; idx < LocalNetPorts.N_ROLE_MAX; idx++) {
            lstRole.add("org-" + idx);
        }

        LocalNetPorts ports = LocalNetPorts.ofRoles(lstRole, 30010, 31000, 32101);

        assertEquals(30010, ports.nPortLedger("org-0"));
        assertEquals(30230, ports.nPortLedger("org-22"));
        assertEquals(30235, ports.nPortGrpcHealth("org-22"));
        assertEquals(30240, ports.nPortOf("sequencer.public"));
        assertEquals(31220, ports.nPortUi("org-22"));
        for (int nPort : ports.mapPort().values()) {
            assertTrue(nPort >= 30000 && nPort <= 31999, "out of its thousand: " + nPort);
        }
        assertEquals(LocalNetPorts.N_CNT_INFRA, LocalNetPorts.LST_SLOT_INFRA.size());

        lstRole.add("org-23");
        assertThrows(IllegalArgumentException.class,
                () -> LocalNetPorts.ofRoles(lstRole, 30010, 31000, 32101));
    }


    /**
     * A REMOVED PARTICIPANT LEAVES ITS INDEX BEHIND. Closing the gap would
     * renumber everything above it and break the origins their wallet UIs are
     * registered under.
     */
    @Test
    void aBlankReservesItsIndexAndEverythingAboveItKeepsItsPorts() {
        List<String> lstRole = Arrays.asList("sv", "", "app-user", "bank-a");

        LocalNetPorts ports = LocalNetPorts.ofRoles(lstRole, 30010, 31000, 32101);

        assertEquals(30010, ports.nPortLedger("sv"));
        assertEquals(30030, ports.nPortLedger("app-user"));
        assertEquals(30040, ports.nPortLedger("bank-a"));
        assertEquals(31030, ports.nPortUi("bank-a"));
        assertNull(ports.mapPort().get("app-provider." + LocalNetPorts.STR_KEY_LEDGER));
    }


    @Test
    void aListThatCannotBeNumberedIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> LocalNetPorts.ofRoles(List.of(), 30010, 31000, 32101));
        assertThrows(IllegalArgumentException.class,
                () -> LocalNetPorts.ofRoles(List.of("sv", "sv"), 30010, 31000, 32101));
        assertThrows(IllegalArgumentException.class,
                () -> LocalNetPorts.ofRoles(Arrays.asList("", ""), 30010, 31000, 32101));
    }


    /** THE THOUSAND SAYS WHAT A PORT IS, for every port the map carries. */
    @Test
    void everyPortIsInItsClass() {
        for (Map.Entry<String, Integer> entry : LocalNetPorts.ofDefaults().mapPort().entrySet()) {
            PortClass portClass = entry.getKey().endsWith("." + LocalNetPorts.STR_KEY_UI)
                    ? PortClass.UI : PortClass.NODE;
            assertTrue(portClass.contains(entry.getValue()), entry.toString());
        }
        assertTrue(PortClass.ADMIN.contains(LocalNetPorts.ofDefaults().nPortPostgres()));
    }


    /** THE CAPS ARE WHERE THE LAST SLOT OF EACH BLOCK MEETS THE END OF ITS THOUSAND. */
    @Test
    void noBlockLeavesItsThousand() {
        assertEquals(30757, LocalNetPorts.N_PORT_FIRST_MAX);
        assertEquals(31779, LocalNetPorts.N_PORT_UI_FIRST_MAX);

        LocalNetPorts portsTop = LocalNetPorts.ofFirst(LocalNetPorts.N_PORT_FIRST_MAX,
                LocalNetPorts.N_PORT_UI_FIRST_MAX, LocalNetPorts.N_PORT_POSTGRES_DEFAULT);
        for (Map.Entry<String, Integer> entry : portsTop.mapPort().entrySet()) {
            PortClass portClass = entry.getKey().endsWith("." + LocalNetPorts.STR_KEY_UI)
                    ? PortClass.UI : PortClass.NODE;
            assertTrue(portClass.contains(entry.getValue()), entry.toString());
        }
        // The top of the block is the twenty-third participant's web UI,
        // 31999; `ofFirst` numbers three, so app-user sits at 31799.
        assertEquals(30999, LocalNetPorts.N_PORT_FIRST_MAX + LocalNetPorts.N_SPAN_NODE);
        assertEquals(31799, portsTop.nPortUi("app-user"));

        assertThrows(IllegalArgumentException.class, () -> LocalNetPorts.ofFirst(30758,
                LocalNetPorts.N_PORT_POSTGRES_DEFAULT));
        assertThrows(IllegalArgumentException.class, () -> LocalNetPorts.ofFirst(22010,
                LocalNetPorts.N_PORT_POSTGRES_DEFAULT));
        assertThrows(IllegalArgumentException.class, () -> LocalNetPorts.ofFirst(30010, 31780,
                LocalNetPorts.N_PORT_POSTGRES_DEFAULT));
    }


    /** RULE 5 - PostgreSQL is never in a block, and a node port is refused for it. */
    @Test
    void postgresIsAnAdministrativePort() {
        assertThrows(IllegalArgumentException.class, () -> LocalNetPorts.ofFirst(30010, 30100));
    }


    /**
     * THE NUMBERING CARRIES ITS OWN LIST, and every consumer reads it off
     * there - his instruction of 2026-11-17, `todo.md` A-95. Before it, each
     * of these iterated the stock three and a fourth participant was numbered
     * and then ignored.
     */
    @Test
    void everyConsumerReadsTheParticipantListAndNotTheStockThree() {
        LocalNetPorts ports = LocalNetPorts.ofRoles(
                Arrays.asList("sv", "app-provider", "", "bank-a"), 30010, 31000, 32101);

        assertEquals(List.of("sv", "app-provider", "bank-a"), ports.lstRoleLive());
        assertTrue(ports.mapPortRequired().containsKey("bank-a ledger-api"));
        assertTrue(ports.mapPortObserved().containsKey("bank-a UI"));
        assertTrue(ports.mapReadyz("127.0.0.1").containsKey("bank-a validator"));
        assertEquals(30040, ports.nPortLedger("bank-a"));
        assertTrue(ports.mapPortUi().containsKey("bank-a"));
        assertFalse(ports.mapPortRequired().containsKey("app-user ledger-api"));

        Map<String, String> mapCanton = ports.mapOverride("canton", "127.0.0.1", true);
        assertEquals("30040", mapCanton.get("canton.participants.bank-a.ledger-api.port"));
        assertFalse(mapCanton.containsKey("canton.participants.app-user.ledger-api.port"));

        Map<String, String> mapSplice = ports.mapOverride("splice", "127.0.0.1", true);
        assertEquals("30043", mapSplice.get(
                "canton.validator-apps.bank-a-validator_backend.admin-api.port"));
        // EVERY PARTICIPANT BUT THE SV NAMES ITS OWN PARTICIPANT CLIENT.
        assertEquals("30041", mapSplice.get("canton.validator-apps.bank-a-validator_backend"
                + ".participant-client.admin-api.client-config.port"));
        assertEquals("30011", mapSplice.get(
                "_sv_participant_client.admin-api.client-config.port"));
    }


    /**
     * THE ENVIRONMENT NAMES EVERY PARTICIPANT - his report of 2026-11-17.
     * Three literals here asked for `app-user.ui` on a topology that carried
     * no app-user, and the start died at `Starting Splice`.
     */
    @Test
    void theEnvironmentCarriesAUiPortForEveryParticipant() {
        LocalNetPorts ports = LocalNetPorts.ofRoles(
                List.of("sv", "app-provider", "alice", "bank-a"), 30010, 31000, 32101);

        Map<String, String> mapEnv = ports.mapEnvOverride("127.0.0.1");

        // THE BUNDLE'S OWN NAMES ARE UNCHANGED for the roles it ships.
        assertEquals("31000", mapEnv.get("SV_UI_PORT"));
        assertEquals("31010", mapEnv.get("APP_PROVIDER_UI_PORT"));
        assertEquals("31020", mapEnv.get("ALICE_UI_PORT"));
        assertEquals("31030", mapEnv.get("BANK_A_UI_PORT"));
        assertFalse(mapEnv.containsKey("APP_USER_UI_PORT"));
    }


    /**
     * THE SECOND SYNCHRONIZER PAIR IS APP-PROVIDER'S - his report of
     * 2026-11-17, starting on `sv, app-user`: Canton refused the whole
     * configuration with `canton.mediators.app-mediator.storage - Key not
     * found: 'type'`, because the overrides named two nodes the bundle
     * defines in the app-provider file that was no longer included.
     */
    @Test
    void theAppSynchronizerIsOverriddenOnlyWhereAppProviderIs() {
        LocalNetPorts portsWith = LocalNetPorts.ofDefaults();
        LocalNetPorts portsWithout = LocalNetPorts.ofRoles(
                List.of("sv", "app-user"), 30010, 31000, 32101);

        assertTrue(portsWith.flagAppSynchronizer());
        assertFalse(portsWithout.flagAppSynchronizer());

        Map<String, String> mapWith = portsWith.mapOverride("canton", "127.0.0.1", true);
        assertTrue(mapWith.containsKey("canton.sequencers.app-sequencer.public-api.port"));
        assertTrue(mapWith.containsKey("canton.mediators.app-mediator.admin-api.port"));

        Map<String, String> mapWithout = portsWithout.mapOverride("canton", "127.0.0.1", true);
        assertFalse(mapWithout.containsKey("canton.sequencers.app-sequencer.public-api.port"));
        assertFalse(mapWithout.containsKey("canton.mediators.app-mediator.admin-api.port"));
        // THE FIRST PAIR IS ALWAYS THERE - it is the SV's own file.
        assertTrue(mapWithout.containsKey("canton.sequencers.sequencer.public-api.port"));
        assertTrue(mapWithout.containsKey("canton.mediators.mediator.admin-api.port"));
        // AND NEITHER IS A DATABASE THAT NOTHING WILL OPEN.
        assertFalse(LocalNetSpec.lstAllDatabases(List.of("sv", "app-user"))
                .contains("app_sequencer"));
        assertTrue(LocalNetSpec.lstAllDatabases(LocalNetPorts.LST_ROLE)
                .contains("app_sequencer"));
    }


    /** THE STOCK THREE ARE WHAT A BARE MAP MEANS - the Windows runner's path. */
    @Test
    void aNumberingBuiltFromABareMapIsTheStockThree() {
        LocalNetPorts ports = new LocalNetPorts(LocalNetPorts.ofBundle().mapPort(), 32101);

        assertEquals(LocalNetPorts.LST_ROLE, ports.lstRole());
    }


    /** THE BUNDLE'S OWN NUMBERING IS UNTOUCHED - the Windows runner still takes it. */
    @Test
    void theBundleNumberingStillBuilds() {
        assertTrue(LocalNetPorts.ofBundle().nPortLedger("sv") > 0);
    }
}
