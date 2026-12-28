// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupPorts;
import com.raposza.runtime.process.AppSpec;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * A person's sign-in through an app server's own client: the address it
 * returns to is registered at the provider and handed to the app, the same
 * one.
 *
 * Author Claude/bentzn
 * Generated 2026-12-23T20:59:30Z
 */
class AppSignInTest {

    private static final int N_PORT_ENTRY = 31230;

    private static final String STR_KEY = "raposza.unit.oidc.redirect-url";

    private static final String STR_ORIGIN = "http://seller.demo.localhost:31230";

    private static final String STR_CALLBACK = STR_ORIGIN + "/api/oidc/callback";

    @TempDir
    private Path dirTmp;


    private SetupDescription setup() throws IOException {
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);
        Files.writeString(file, "{\"format\":2,\"name\":\"demo\",\"splice\":\"0.11.0\","
                + "\"web\":{\"domain\":\"demo.localhost\"},"
                + "\"identity\":{\"provider\":\"raposza-oidc\"},"
                + "\"units\":[{\"name\":\"seller\",\"position\":1,\"scope\":\"test\","
                + "\"dars\":[],\"users\":[\"operator\"],\"apps\":["
                + "{\"name\":\"seller-app\",\"jar\":\"a.jar\",\"health\":\"/h\"},"
                + "{\"name\":\"seller-job\",\"jar\":\"b.jar\",\"health\":\"/h\"}],"
                + "\"web\":{\"host\":\"seller\",\"root\":\"web\","
                + "\"forward\":{\"/api/\":\"seller-app\",\"/more\":\"seller-app\"},"
                + "\"fallback\":\"index.html\"}}],\"standalone\":[]}");
        return SetupDescription.read(file);
    }


    @Test
    void theAddressIsTheFrontsFirstPrefixOfTheAppAndTheCallback() throws IOException {
        SetupDescription setup = setup();
        SetupDescription.Unit unit = setup.lstUnit().get(0);

        assertEquals(STR_CALLBACK, AppFronts.strUrlCallback(unit, "seller-app",
                setup.strDomainWeb(), N_PORT_ENTRY));
        assertNull(AppFronts.strUrlCallback(unit, "seller-job", setup.strDomainWeb(),
                N_PORT_ENTRY));
    }


    @Test
    void itIsRegisteredWithTheFrontForTheAppItIsForwardedTo() throws IOException {
        SetupDescription setup = setup();
        SetupDescription.Unit unit = setup.lstUnit().get(0);

        assertEquals("{\"client_id\":\"seller-app\",\"secret\":\"s\",\"redirect_uris\":\""
                + STR_ORIGIN + " " + STR_ORIGIN + "/ " + STR_CALLBACK + "\"}",
                MintRegistration.strBodyClientConfidential("seller-app", "s",
                        AppFronts.lstRedirect(unit, "seller-app", setup.strDomainWeb(),
                                N_PORT_ENTRY)));
        assertEquals(List.of(STR_ORIGIN, STR_ORIGIN + "/"), AppFronts.lstRedirect(unit,
                "seller-job", setup.strDomainWeb(), N_PORT_ENTRY));
    }


    @Test
    void theAppIsHandedItAndAnAppWithoutAPrefixIsNot() throws IOException {
        SetupDescription setup = setup();
        AppWiring.UnitFacts facts = new AppWiring.UnitFacts("127.0.0.1", 1, "http://j", null,
                null, null, null, null);

        List<AppSpec> lstSpec = AppWiring.lstSpec(setup, SetupPorts.of(setup).mapPortApp(),
                Map.of("seller", facts),
                new AppWiring.IdentityFacts("http://i", "aud", Map.of(),
                        Map.of("seller-app", STR_CALLBACK)),
                dirTmp, dirTmp.resolve("none"));

        assertEquals(STR_CALLBACK, lstSpec.get(0).mapProperty().get(STR_KEY));
        assertFalse(lstSpec.get(1).mapProperty().containsKey(STR_KEY));
    }
}
