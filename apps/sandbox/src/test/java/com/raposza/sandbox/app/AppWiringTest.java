// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupIdentity;
import com.raposza.labnet.SetupPorts;
import com.raposza.runtime.process.AppSpec;
import com.raposza.runtime.process.AppSupervisor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * The properties an app is started with, by the names of the format's
 * section 3.
 *
 * Author Claude/bentzn
 */
class AppWiringTest {

    private static final String STR_UNIT = "app-provider";


    private static SetupDescription setup(Path dirTmp) throws IOException {
        SetupDoc doc = SetupDoc.ofNew("demo", "0.11.0");
        doc.seedUnits(List.of(new SetupDoc.UnitSeed(STR_UNIT, 1, true, List.of(),
                List.of("alice"))));
        doc.putApp(null, new SetupDoc.AppEntry("mock", "apps/mock.jar", "/health", null,
                List.of(), Map.of(), Map.of()));
        doc.putApp(STR_UNIT, new SetupDoc.AppEntry("provider-api", "apps/api.jar",
                "/actuator/health", "alice", List.of("mock"),
                Map.of("server.port", "1", "some.key", "value"), Map.of()));
        return doc.write(dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX));
    }


    private static AppWiring.UnitFacts facts(boolean flagAll) {
        return new AppWiring.UnitFacts("127.0.0.1", 30020, "http://127.0.0.1:30022",
                flagAll ? "http://127.0.0.1:30023" : null,
                flagAll ? "http://127.0.0.1:30212" : null,
                flagAll ? "jdbc:postgresql://127.0.0.1:32101/pqs" : null,
                flagAll ? "postgres" : null, flagAll ? "postgres" : null);
    }


    @Test
    void anAppServerIsWiredWithTheFormatsNames(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp);
        SetupPorts ports = SetupPorts.of(setup);

        List<AppSpec> lstSpec = AppWiring.lstSpec(setup, ports.mapPortApp(),
                Map.of(STR_UNIT, facts(true)),
                new AppWiring.IdentityFacts("http://127.0.0.1:30260", "aud",
                        Map.of("provider-api", "s3cret"), Map.of()),
                dirTmp.resolve("run"), dirTmp.resolve("none.properties"));

        assertEquals(2, lstSpec.size());
        AppSpec specMock = lstSpec.get(0);
        assertEquals("mock", specMock.strName());
        assertEquals(String.valueOf(ports.nPortApp("mock")),
                specMock.mapProperty().get("server.port"));
        assertFalse(specMock.mapProperty().containsKey("raposza.unit.name"));

        AppSpec spec = lstSpec.get(1);
        Map<String, String> map = spec.mapProperty();
        int nPort = ports.nPortApp("provider-api");
        assertEquals(String.valueOf(nPort), map.get("server.port"), "the wired one wins");
        assertEquals("127.0.0.1", map.get("server.address"));
        assertEquals("provider-api", map.get("raposza.app.name"));
        assertEquals(STR_UNIT, map.get("raposza.unit.name"));
        assertEquals("127.0.0.1", map.get("raposza.unit.ledger.host"));
        assertEquals("30020", map.get("raposza.unit.ledger.port"));
        assertEquals("http://127.0.0.1:30022", map.get("raposza.unit.ledger.json-url"));
        assertEquals("provider-api", map.get("raposza.unit.ledger.user"));
        assertEquals("http://127.0.0.1:30023", map.get("raposza.unit.validator.url"));
        assertEquals("http://127.0.0.1:30212", map.get("raposza.unit.scan.url"));
        assertEquals("jdbc:postgresql://127.0.0.1:32101/pqs",
                map.get("raposza.unit.pqs.jdbc-url"));
        assertEquals("postgres", map.get("raposza.unit.pqs.user"));
        assertEquals("postgres", map.get("raposza.unit.pqs.password"));
        assertEquals("http://127.0.0.1:30260", map.get("raposza.unit.oidc.issuer"));
        assertEquals("aud", map.get("raposza.unit.oidc.audience"));
        assertEquals("provider-api", map.get("raposza.unit.oidc.client-id"));
        assertFalse(map.containsKey("raposza.unit.oidc.redirect-url"),
                "nothing is forwarded to it");
        assertEquals("http://127.0.0.1:" + ports.nPortApp("mock"),
                map.get("raposza.link.mock.url"));
        assertEquals("value", map.get("some.key"));
        assertEquals("s3cret", spec.mapSecret().get(SetupIdentity.STR_ENV_CLIENT_SECRET));
        assertFalse(map.containsValue("s3cret"), "a secret is on no command line");
        assertEquals("http://127.0.0.1:" + nPort + "/actuator/health",
                spec.uriHealth().toString());
        assertEquals(dirTmp.resolve("apps/api.jar"), spec.fileJar());
        assertEquals(dirTmp.resolve("run/apps/provider-api"), spec.dirWork());
        assertEquals(List.of("mock", "provider-api"),
                new AppSupervisor(lstSpec).lstStartOrder());
    }


    @Test
    void aFactTheWindowDoesNotHaveIsAPropertyTheAppDoesNotGet(@TempDir Path dirTmp)
            throws IOException {
        SetupDescription setup = setup(dirTmp);

        List<AppSpec> lstSpec = AppWiring.lstSpec(setup, SetupPorts.of(setup).mapPortApp(),
                Map.of(STR_UNIT, facts(false)), null, dirTmp, dirTmp.resolve("none"));

        Map<String, String> map = lstSpec.get(1).mapProperty();
        assertTrue(map.containsKey("raposza.unit.ledger.json-url"));
        assertFalse(map.containsKey("raposza.unit.validator.url"));
        assertFalse(map.containsKey("raposza.unit.scan.url"));
        assertFalse(map.containsKey("raposza.unit.pqs.jdbc-url"));
        assertFalse(map.containsKey("raposza.unit.pqs.user"));
        assertFalse(map.containsKey("raposza.unit.oidc.issuer"));
        assertTrue(lstSpec.get(1).mapSecret().isEmpty());
    }


    @Test
    void aUnitWithAppsAndNoFactsAndAnAppWithNoPortAreRefused(@TempDir Path dirTmp)
            throws IOException {
        SetupDescription setup = setup(dirTmp);
        Map<String, Integer> mapPort = SetupPorts.of(setup).mapPortApp();

        IllegalArgumentException exUnit = assertThrows(IllegalArgumentException.class,
                () -> AppWiring.lstSpec(setup, mapPort, Map.of(), null, dirTmp,
                        dirTmp.resolve("none")));
        assertTrue(exUnit.getMessage().contains(STR_UNIT), exUnit.getMessage());

        IllegalArgumentException exPort = assertThrows(IllegalArgumentException.class,
                () -> AppWiring.lstSpec(setup, Map.of("mock", Integer.valueOf(1)),
                        Map.of(STR_UNIT, facts(true)), null, dirTmp, dirTmp.resolve("none")));
        assertTrue(exPort.getMessage().contains("provider-api"), exPort.getMessage());
    }
}
