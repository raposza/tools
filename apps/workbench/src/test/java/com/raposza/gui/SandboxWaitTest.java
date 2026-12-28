// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.sun.net.httpserver.HttpServer;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The Workbench started before the Sandbox: the port is closed, then the
 * window is open and the stack starts, runs, and has its test data.
 *
 * Author Claude/bentzn
 */
class SandboxWaitTest {

    private static final int N_MS_LOOK = 50;

    private static final int CNT_SEC_WAIT = 20;

    private final BlockingQueue<String> queueWhy = new LinkedBlockingQueue<>();

    private final BlockingQueue<Discovery> queueReady = new LinkedBlockingQueue<>();

    private final AtomicReference<String> refBody = new AtomicReference<>();

    private final AtomicBoolean flagHeld = new AtomicBoolean();

    private HttpServer server;

    private SandboxWait waitSandbox;


    @AfterEach
    void close() throws Exception {
        if (waitSandbox != null)
            SwingUtilities.invokeAndWait(waitSandbox::end);
        if (server != null)
            server.stop(0);
    }


    @Test
    void itWaitsThroughEveryStateAndConnectsOnceWhenReady() throws Exception {
        int nPort = nPortFree();
        begin(nPort);
        assertEquals("Nothing answers there yet.", strWhyNext());

        refBody.set(strDoc("STARTING", "", ""));
        serve(nPort);
        assertEquals("It reports state STARTING.", strWhyNext());

        refBody.set(strDoc("RUNNING", "false", strNode()));
        assertEquals("It is running and still creating its test data.", strWhyNext());
        assertNull(queueReady.poll(), "half of the test data is nothing to show");

        refBody.set(strDoc("RUNNING", "true", strNode()));
        Discovery doc = queueReady.poll(CNT_SEC_WAIT, TimeUnit.SECONDS);
        assertNotNull(doc, "it never connected");
        assertEquals(30011, doc.profile().portLedger());
        assertNull(queueReady.poll(N_MS_LOOK * 10, TimeUnit.MILLISECONDS), "it connected twice");
    }


    /** A Connect dialog that is open is not closed under the user's hands. */
    @Test
    void nothingChangesWhileItIsHeld() throws Exception {
        int nPort = nPortFree();
        refBody.set(strDoc("RUNNING", "true", strNode()));
        serve(nPort);
        flagHeld.set(true);
        begin(nPort);
        assertNull(queueReady.poll(N_MS_LOOK * 10, TimeUnit.MILLISECONDS));

        flagHeld.set(false);
        assertNotNull(queueReady.poll(CNT_SEC_WAIT, TimeUnit.SECONDS));
    }


    @Test
    void itIsSilentOnceItHasEnded() throws Exception {
        int nPort = nPortFree();
        refBody.set(strDoc("RUNNING", "true", strNode()));
        serve(nPort);
        SwingUtilities.invokeAndWait(() -> {
            waitSandbox = waitOn(nPort);
            waitSandbox.start();
            waitSandbox.end();
        });
        assertNull(queueReady.poll(N_MS_LOOK * 10, TimeUnit.MILLISECONDS));
    }


    private void begin(int nPort) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            waitSandbox = waitOn(nPort);
            waitSandbox.start();
        });
    }


    private SandboxWait waitOn(int nPort) {
        return new SandboxWait("http://127.0.0.1:" + nPort + "/", "", N_MS_LOOK, flagHeld::get,
                queueWhy::add, queueReady::add);
    }


    private String strWhyNext() throws InterruptedException {
        return queueWhy.poll(CNT_SEC_WAIT, TimeUnit.SECONDS);
    }


    private void serve(int nPort) throws Exception {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByName("127.0.0.1"), nPort), 0);
        server.createContext("/", exchange -> {
            byte[] arrBody = refBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, arrBody.length);
            exchange.getResponseBody().write(arrBody);
            exchange.close();
        });
        server.start();
    }


    private static int nPortFree() throws Exception {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        }
    }


    private static String strNode() {
        return "{ \"name\" : \"sandbox\", \"port.ledger-api\" : \"30011\" }";
    }


    private static String strDoc(String strState, String strReady, String strNode) {
        return "{ \"product\" : \"raposza-sandbox\", \"state\" : \"" + strState + "\""
                + (strReady.isEmpty() ? "" : ", \"ready\" : " + strReady)
                + (strNode.isEmpty() ? "" : ", \"nodes\" : [ " + strNode + " ]") + " }";
    }

}
