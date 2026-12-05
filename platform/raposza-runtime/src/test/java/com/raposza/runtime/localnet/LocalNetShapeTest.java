// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.localnet;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The splice overrides against both bundle shapes: Splice 0.10.2 moved the
 * participant client's admin API under `client-config`, and a key that names
 * nothing overrides nothing.
 *
 * Author Claude/bentzn
 */
class LocalNetShapeTest {

    /** As `conf/splice/app.conf` reads in 0.9.4. */
    private static final String STR_CONF_OLD = "  participant-client = {\n"
            + "    admin-api = {\n      address = canton\n      port = 5002\n";

    /** As it reads in 0.10.2. */
    private static final String STR_CONF_NEW = "  participant-client = {\n"
            + "    admin-api.client-config = {\n      address = canton\n";


    @Test
    void theBundleItselfSaysWhichShapeItHas() {
        assertFalse(LocalNetSpec.flagAdminClientConfig(STR_CONF_OLD));
        assertTrue(LocalNetSpec.flagAdminClientConfig(STR_CONF_NEW));
        assertFalse(LocalNetSpec.flagAdminClientConfig(null));
    }


    @Test
    void theHostOverridesFollowTheShape() {
        Map<String, String> mapOld = LocalNetSpec.mapHostOverrides("127.0.0.1", false);
        assertEquals("127.0.0.1",
                mapOld.get("_sv_participant_client.admin-api.address"));
        assertEquals("127.0.0.1", mapOld.get(
                "_validator_backend.participant-client.admin-api.address"));

        Map<String, String> mapNew = LocalNetSpec.mapHostOverrides("127.0.0.1", true);
        assertEquals("127.0.0.1", mapNew.get(
                "_sv_participant_client.admin-api.client-config.address"));
        assertEquals("127.0.0.1", mapNew.get("_validator_backend"
                + ".participant-client.admin-api.client-config.address"));
        assertFalse(mapNew.containsKey("_sv_participant_client.admin-api.address"));

        // THE LEDGER API NEVER MOVED, so both shapes carry it unchanged.
        assertEquals(mapOld.get("_sv_participant_client.ledger-api.client-config.address"),
                mapNew.get("_sv_participant_client.ledger-api.client-config.address"));
    }


    @Test
    void thePortOverridesFollowTheShape() {
        LocalNetPorts ports = LocalNetPorts.ofDefaults();
        String strApp = "canton.validator-apps.app-user-validator_backend."
                + "participant-client.";

        Map<String, String> mapOld = ports.mapOverride("splice", "127.0.0.1", false);
        assertEquals(String.valueOf(ports.nPortAdmin("app-user")),
                mapOld.get(strApp + "admin-api.port"));
        assertEquals(String.valueOf(ports.nPortAdmin("sv")),
                mapOld.get("_sv_participant_client.admin-api.port"));

        Map<String, String> mapNew = ports.mapOverride("splice", "127.0.0.1", true);
        assertEquals(String.valueOf(ports.nPortAdmin("app-user")),
                mapNew.get(strApp + "admin-api.client-config.port"));
        assertEquals(String.valueOf(ports.nPortAdmin("sv")),
                mapNew.get("_sv_participant_client.admin-api.client-config.port"));
        assertFalse(mapNew.containsKey("_sv_participant_client.admin-api.port"));

        // THE VALIDATOR APP'S OWN ADMIN API IS NOT THE PARTICIPANT'S.
        assertEquals(String.valueOf(ports.nPortValidator("app-user")),
                mapNew.get("canton.validator-apps.app-user-validator_backend."
                        + "admin-api.port"));
    }


    @Test
    void theCantonNamespaceIsUntouchedByTheShape() {
        LocalNetPorts ports = LocalNetPorts.ofDefaults();
        assertEquals(ports.mapOverride("canton", "127.0.0.1", false),
                ports.mapOverride("canton", "127.0.0.1", true));
    }

}
