// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.labnet.SetupDescription;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Which participant gets which DAR, and in which order, against a server that
 * writes down what it is asked.
 *
 * Author Claude/bentzn
 */
class UnitDarsTest {

    private static final String STR_REFUSED = "refused";

    private final List<String> lstSeen = Collections.synchronizedList(new ArrayList<>());

    private HttpServer server;


    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exch -> {
            String strBody = new String(exch.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            if ("POST".equals(exch.getRequestMethod()))
                lstSeen.add(exch.getRequestURI().getPath() + " " + strBody + " "
                        + exch.getRequestHeaders().getFirst("Authorization"));
            byte[] arrOut = "{}".getBytes(StandardCharsets.UTF_8);
            exch.sendResponseHeaders(STR_REFUSED.equals(strBody) ? 400 : 200, arrOut.length);
            try (OutputStream out = exch.getResponseBody()) {
                out.write(arrOut);
            }
        });
        server.start();
    }


    @AfterEach
    void stopServer() {
        server.stop(0);
    }


    /** Each participant is a path of the one server. */
    private AppWiring.UnitFacts facts(String strUnit) {
        return new AppWiring.UnitFacts("127.0.0.1", 1, "http://127.0.0.1:"
                + server.getAddress().getPort() + "/" + strUnit, null, null, null, null, null);
    }


    private static SetupDescription setup(Path dirTmp, List<String> lstDarSeller,
            List<String> lstDarBuyer) throws IOException {
        SetupDoc doc = SetupDoc.ofNew("demo", "0.11.0");
        doc.seedUnits(List.of(
                new SetupDoc.UnitSeed("seller", 1, false, lstDarSeller, List.of()),
                new SetupDoc.UnitSeed("buyer", 2, false, lstDarBuyer, List.of())));
        return doc.write(dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX));
    }


    @Test
    void eachUnitGetsItsOwnInFileOrder(@TempDir Path dirTmp) throws Exception {
        Files.writeString(dirTmp.resolve("a.dar"), "A");
        Files.writeString(dirTmp.resolve("b.dar"), "B");
        SetupDescription setup = setup(dirTmp, List.of("b.dar", "a.dar"), List.of("a.dar"));

        assertTrue(UnitDars.isAny(setup));
        UnitDars.upload(setup, Map.of("seller", facts("seller"), "buyer", facts("buyer")),
                "t0k");

        assertEquals(List.of("/seller/v2/dars B Bearer t0k", "/seller/v2/dars A Bearer t0k",
                "/buyer/v2/dars A Bearer t0k"), lstSeen);
    }


    /** NOTHING IS UPLOADED when a later unit cannot be met. */
    @Test
    void aMissingDarOrUnitIsRefusedBeforeTheFirstUpload(@TempDir Path dirTmp) throws Exception {
        Files.writeString(dirTmp.resolve("a.dar"), "A");
        SetupDescription setupMissing = setup(dirTmp, List.of("a.dar"), List.of("none.dar"));
        IllegalArgumentException exFile = assertThrows(IllegalArgumentException.class,
                () -> UnitDars.upload(setupMissing,
                        Map.of("seller", facts("seller"), "buyer", facts("buyer")), null));
        assertTrue(exFile.getMessage().contains("none.dar"), exFile.getMessage());

        SetupDescription setup = setup(dirTmp, List.of("a.dar"), List.of("a.dar"));
        IllegalArgumentException exUnit = assertThrows(IllegalArgumentException.class,
                () -> UnitDars.upload(setup, Map.of("seller", facts("seller")), null));
        assertTrue(exUnit.getMessage().contains("buyer"), exUnit.getMessage());
        assertTrue(lstSeen.isEmpty(), lstSeen.toString());
    }


    @Test
    void aRefusalNamesTheUnitAndTheDar(@TempDir Path dirTmp) throws Exception {
        Files.writeString(dirTmp.resolve("bad.dar"), STR_REFUSED);
        SetupDescription setup = setup(dirTmp, List.of(), List.of("bad.dar"));

        IOException ex = assertThrows(IOException.class, () -> UnitDars.upload(setup,
                Map.of("buyer", facts("buyer")), null));

        assertTrue(ex.getMessage().startsWith("buyer did not take bad.dar"), ex.getMessage());
    }


    @Test
    void aDescriptionWithoutDarsHasNone(@TempDir Path dirTmp) throws Exception {
        assertFalse(UnitDars.isAny(setup(dirTmp, List.of(), List.of())));
    }
}
