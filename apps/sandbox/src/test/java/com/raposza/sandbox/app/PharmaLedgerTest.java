// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

/**
 * Reading a transaction back, and the port arithmetic - both without a ledger.
 *
 * THE DEFECT THIS EXISTS FOR IS REAL AND WAS MINE. `probes/pharma`'s RouteProbe
 * takes the FIRST `contractId` in a response and calls it the created contract.
 * On a consuming exercise that is the ARCHIVED node's id, so the probe printed
 * the Order's id and labelled it the Acceptance - 2026-09-22. A fixture that
 * chained from it would exercise the next choice on a contract that no longer
 * exists.
 *
 * Author Claude/bentzn
 */
class PharmaLedgerTest {

    /**
     * An archived node FIRST and the created one after it, which is the order
     * that made the probe wrong.
     */
    private static final String STR_BODY = "{\"transaction\":{\"events\":["
            + "{\"ArchivedEvent\":{\"contractId\":\"00old\","
            + "\"templateId\":\"abc:Main:Shipment\"}},"
            + "{\"CreatedEvent\":{\"contractId\":\"00new\","
            + "\"templateId\":\"abc:Main:MaterialReceipt\"}}]}}";


    @Test
    void theCreatedContractIsReadAndNotTheArchivedOne() throws IOException {
        assertEquals("00new", PharmaLedger.strCreated(STR_BODY, PharmaStory.STR_T_RECEIPT));
    }


    @Test
    void aTemplateThatWasNotCreatedIsAnError() {
        // NOT null, and not the first id it can find: a chain that carried on
        // would exercise on a contract that is not the one it thinks.
        assertThrows(IOException.class,
                () -> PharmaLedger.strCreated(STR_BODY, PharmaStory.STR_T_COA));
    }


    @Test
    void theRightOneIsPickedWhenTwoWereCreated() throws IOException {
        String strBody = "{\"events\":["
                + "{\"CreatedEvent\":{\"contractId\":\"00a\","
                + "\"templateId\":\"abc:Main:ProductionLot\"}},"
                + "{\"CreatedEvent\":{\"contractId\":\"00b\","
                + "\"templateId\":\"abc:Main:CertificateOfAnalysis\"}}]}";

        assertEquals("00a", PharmaLedger.strCreated(strBody, PharmaStory.STR_T_LOT));
        assertEquals("00b", PharmaLedger.strCreated(strBody, PharmaStory.STR_T_COA));
    }


    /**
     * The block is `LocalNetPorts`': six slots per role, ten apart, and the
     * JSON API is the third slot. app-provider's is 30022 on the default block
     * and app-user's is 30032 - the two the probe reached.
     */
    @Test
    void theJsonPortsAreTheOnesTheProbeMeasured() {
        assertEquals(30022, PharmaLedger.nPortJson(30010, PharmaLedger.N_OFFSET_PRODUCER));
        assertEquals(30032, PharmaLedger.nPortJson(30010, PharmaLedger.N_OFFSET_SUPPLIER));
    }


    @Test
    void aMovedBlockMovesBothPorts() {
        assertEquals(23022, PharmaLedger.nPortJson(23010, PharmaLedger.N_OFFSET_PRODUCER));
        assertEquals(23032, PharmaLedger.nPortJson(23010, PharmaLedger.N_OFFSET_SUPPLIER));
    }


    /**
     * A wildcard participant has no user to default to, so the body names one -
     * the account the fixture was granted its parties to, and the one its
     * token is minted for when auth is on.
     */
    @Test
    void aSubmissionNamesItsUser() {
        String strBody = PharmaLedger.strBodySubmit("pharma-1", "Alice::1220",
                "{\"CreateCommand\":{}}");

        assertEquals("{\"commands\":{\"commandId\":\"pharma-1\",\"userId\":\""
                + PharmaLedger.STR_USER + "\",\"actAs\":[\"Alice::1220\"],\"commands\":["
                + "{\"CreateCommand\":{}}]}}", strBody);
        assertEquals("participant_admin", PharmaLedger.STR_USER);
    }


    /** The contract of the other participant arrives a moment later: his run of 2026-12-18. */
    @Test
    void aContractThatIsNotThereYetIsWaitedFor() throws Exception {
        AtomicInteger cntCall = new AtomicInteger();
        HttpServer server = serverSubmit(cntCall, 2, 404, "{\"code\":\"CONTRACT_NOT_FOUND\"}");
        try {
            assertEquals("{}", ledgerOf(server).strSubmit("Alice::1220", "{}"));
        }
        finally {
            server.stop(0);
        }
        assertEquals(3, cntCall.get());
    }


    @Test
    void aContractThatNeverArrivesIsTheErrorItWas() throws Exception {
        AtomicInteger cntCall = new AtomicInteger();
        HttpServer server = serverSubmit(cntCall, Integer.MAX_VALUE, 404,
                "{\"code\":\"CONTRACT_NOT_FOUND\"}");
        try {
            IOException ex = assertThrows(IOException.class,
                    () -> ledgerOf(server).strSubmit("Alice::1220", "{}", 0));
            assertTrue(ex.getMessage().contains("CONTRACT_NOT_FOUND"), ex.getMessage());
        }
        finally {
            server.stop(0);
        }
        assertEquals(1, cntCall.get());
    }


    @Test
    void anyOtherRefusalIsNotSubmittedAgain() throws Exception {
        AtomicInteger cntCall = new AtomicInteger();
        HttpServer server = serverSubmit(cntCall, Integer.MAX_VALUE, 400,
                "{\"code\":\"DAML_AUTHORIZATION_ERROR\"}");
        try {
            assertThrows(IOException.class,
                    () -> ledgerOf(server).strSubmit("Alice::1220", "{}"));
        }
        finally {
            server.stop(0);
        }
        assertEquals(1, cntCall.get());
    }


    private static PharmaLedger ledgerOf(HttpServer server) {
        return new PharmaLedger("http://127.0.0.1:" + server.getAddress().getPort(), null);
    }


    /**
     * @param cntCall counts the submissions
     * @param nRefused how many of them are refused, from the first on
     * @param nStatus the refusal's status
     * @param strRefusal the refusal's body
     * @return a started server that takes the others
     */
    private static HttpServer serverSubmit(AtomicInteger cntCall, int nRefused, int nStatus,
            String strRefusal) throws IOException {
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v2/commands/", exch -> {
            exch.getRequestBody().readAllBytes();
            boolean flagRefused = cntCall.incrementAndGet() <= nRefused;
            byte[] arrOut = (flagRefused ? strRefusal : "{}").getBytes(StandardCharsets.UTF_8);
            exch.sendResponseHeaders(flagRefused ? nStatus : 200, arrOut.length);
            try (OutputStream out = exch.getResponseBody()) {
                out.write(arrOut);
            }
        });
        server.start();
        return server;
    }


    /**
     * The grant and the revoke send the SAME body, and the revoke is a PATCH
     * on the grant's path - the JSON Ledger API reference for
     * `/v2/users/{user-id}/rights`. A revoke sent as POST would GRANT the
     * party again, and this is what would see it.
     */
    @Test
    void aRevokeIsAPatchWithTheGrantsBody() throws Exception {
        List<String> lstSeen = new ArrayList<>();
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v2/users/", exch -> {
            String strBody = new String(exch.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            lstSeen.add(exch.getRequestMethod() + " " + exch.getRequestURI().getPath()
                    + " " + strBody);
            byte[] arrOut = "{}".getBytes(StandardCharsets.UTF_8);
            exch.sendResponseHeaders(200, arrOut.length);
            try (OutputStream out = exch.getResponseBody()) {
                out.write(arrOut);
            }
        });
        server.start();
        try {
            PharmaLedger ledger = new PharmaLedger("http://127.0.0.1:"
                    + server.getAddress().getPort(), null);
            ledger.grantActAs("participant_admin", "Alice::1220");
            ledger.revokeActAs("participant_admin", "Alice::1220");
        }
        finally {
            server.stop(0);
        }

        String strBody = "{\"userId\":\"participant_admin\",\"rights\":[{\"kind\":"
                + "{\"CanActAs\":{\"value\":{\"party\":\"Alice::1220\"}}}}]}";
        assertEquals(List.of(
                "POST /v2/users/participant_admin/rights " + strBody,
                "PATCH /v2/users/participant_admin/rights " + strBody), lstSeen);
        assertEquals(strBody, PharmaLedger.strBodyRights("participant_admin", "Alice::1220"));
    }

}
