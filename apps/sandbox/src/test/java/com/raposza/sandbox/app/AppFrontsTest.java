// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.labnet.LocalNetUi;
import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupPorts;
import com.raposza.labnet.WebLogin;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * What answers under which name behind the entry point, through a socket: the
 * host travels in the request, so nothing is resolved here.
 *
 * Author Claude/bentzn
 */
class AppFrontsTest {

    private static final String STR_USER = "labnet";

    private static final String STR_PASSWORD = "pw";


    private static WebLogin login() {
        return new WebLogin(STR_USER, STR_PASSWORD, null);
    }


    private static SetupDescription setup(Path dirTmp, String strFallback) throws IOException {
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);
        Files.writeString(file, "{\"format\":2,\"name\":\"demo\",\"splice\":\"0.11.0\","
                + "\"web\":{\"domain\":\"demo.localhost\"},"
                + "\"identity\":{\"provider\":\"raposza-oidc\"},"
                + "\"units\":[{\"name\":\"seller\",\"position\":1,\"scope\":\"test\","
                + "\"users\":[\"operator\"],\"apps\":[{\"name\":\"seller-app\","
                + "\"jar\":\"apps/seller.jar\",\"health\":\"/up\"}],"
                + "\"web\":{\"host\":\"seller\",\"root\":\"web/seller\","
                + "\"fallback\":\"" + strFallback + "\","
                + "\"forward\":{\"/api\":\"seller-app\"}}},"
                + "{\"name\":\"buyer\",\"position\":2,\"scope\":\"test\"}],"
                + "\"standalone\":[{\"name\":\"demo-mock\",\"scope\":\"test\","
                + "\"jar\":\"apps/mock.jar\",\"health\":\"/mock/\","
                + "\"web\":{\"host\":\"mock\"}}]}");
        return SetupDescription.read(file);
    }


    /** An app that answers its own name and the path it was asked for. */
    private static HttpServer server(String strName) throws IOException {
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exch -> {
            byte[] arrOut = (strName + " " + exch.getRequestURI())
                    .getBytes(StandardCharsets.UTF_8);
            exch.sendResponseHeaders(200, arrOut.length);
            try (OutputStream out = exch.getResponseBody()) {
                out.write(arrOut);
            }
        });
        server.start();
        return server;
    }


    private static String strSend(int nPort, String strHost, String strRequest,
            String strHeaders, String strBody) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), nPort)) {
            socket.setSoTimeout(10000);
            socket.getOutputStream().write((strRequest + " HTTP/1.1\r\nHost: " + strHost
                    + ":" + nPort + "\r\n" + strHeaders + "Connection: close\r\n\r\n" + strBody)
                    .getBytes(StandardCharsets.UTF_8));
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }


    private static String strGet(int nPort, String strHost, String strPath, String strCookie)
            throws IOException {
        return strSend(nPort, strHost, "GET " + strPath, "Cookie: " + strCookie + "\r\n", "");
    }


    /** Sends the form; answers the whole response. */
    private static String strSignIn(int nPort, String strHost, String strPassword)
            throws IOException {
        return strSignIn(nPort, strHost, STR_USER, strPassword);
    }


    private static String strSignIn(int nPort, String strHost, String strUser,
            String strPassword) throws IOException {
        String strForm = "user=" + strUser + "&password=" + strPassword + "&next=%2F";
        return strSend(nPort, strHost, "POST " + WebLogin.STR_PATH_LOGIN,
                "Content-Type: application/x-www-form-urlencoded\r\nContent-Length: "
                        + strForm.length() + "\r\n", strForm);
    }


    /** The session a response sets, as a browser sends it back; null for none. */
    private static String strCookieOf(String strResponse) {
        for (String strLine : strResponse.split("\r\n")) {
            int idxValue = strLine.indexOf(WebLogin.STR_COOKIE + "=");
            if (strLine.regionMatches(true, 0, "Set-Cookie:", 0, 11) && idxValue > 0)
                return strLine.substring(idxValue).split(";")[0];
        }
        return null;
    }


    @Test
    void eachFrontIsAPageUnderTheSetupsDomain(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp, "index.html");

        AppFronts fronts = AppFronts.of(setup, SetupPorts.of(setup), dirTmp.resolve("run"),
                login());

        assertEquals(List.of(
                new LocalNetUi.Page("http://seller.demo.localhost:31230",
                        "Web front - seller", null, "seller"),
                new LocalNetUi.Page("http://mock.demo.localhost:31230",
                        "Web front - demo-mock", null, null)), fronts.lstPage());
        assertEquals(1, fronts.lstRootMissing().size());
        assertEquals(0, fronts.nPortBound());
    }


    @Test
    void aUnitsPagesAreServedAndItsCallsForwarded(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp, "index.html");
        Files.createDirectories(dirTmp.resolve("web/seller"));
        Files.writeString(dirTmp.resolve("web/seller/index.html"), "the seller's page");
        HttpServer serverSeller = server("seller-app");
        HttpServer serverMock = server("mock");
        AppFronts fronts = AppFronts.of(setup, new SetupPorts(Map.of(
                "seller-app", Integer.valueOf(serverSeller.getAddress().getPort()),
                "demo-mock", Integer.valueOf(serverMock.getAddress().getPort())), 0),
                dirTmp.resolve("run"), login());
        try {
            fronts.start();
            int nPort = fronts.nPortBound();

            assertTrue(fronts.lstRootMissing().isEmpty());
            String strCookie = strCookieOf(
                    strSignIn(nPort, "seller.demo.localhost", STR_PASSWORD));
            assertTrue(strGet(nPort, "seller.demo.localhost", "/", strCookie)
                    .endsWith("the seller's page"));
            assertTrue(strGet(nPort, "seller.demo.localhost", "/deals/7", strCookie)
                    .endsWith("the seller's page"), "the fallback");
            assertTrue(strGet(nPort, "seller.demo.localhost", "/api/deals?x=1", strCookie)
                    .endsWith("seller-app /api/deals?x=1"));
            // ONE SIGN-IN FOR EVERY FRONT without a user of its own.
            assertTrue(strGet(nPort, "mock.demo.localhost", "/mock/", strCookie)
                    .endsWith("mock /mock/"));
            // NOT COUNTED: a line is written after its answer is sent.
            assertEquals(dirTmp.resolve("run/entry.log"), fronts.fileLog());
            assertTrue(Files.isRegularFile(fronts.fileLog()));
        }
        finally {
            fronts.stop();
            serverSeller.stop(0);
            serverMock.stop(0);
        }
        assertEquals(0, fronts.nPortBound());
    }


    /** Bound, its page on disk, and every app behind it up - each can fail. */
    @Test
    void theFrontsServeWhenTheirPagesAndTheirAppsDo(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp, "index.html");
        Path fileIndex = dirTmp.resolve("web/seller/index.html");
        Files.createDirectories(fileIndex.getParent());
        Files.writeString(fileIndex, "the seller's page");
        AppFronts fronts = AppFronts.of(setup, new SetupPorts(Map.of(
                "seller-app", Integer.valueOf(1), "demo-mock", Integer.valueOf(1)), 0),
                dirTmp.resolve("run"), login());
        assertFalse(fronts.isServing(strApp -> true), "not started");
        try {
            fronts.start();
            assertTrue(fronts.isServing(strApp -> true));
            assertFalse(fronts.isServing(strApp -> !"seller-app".equals(strApp)));
            assertFalse(fronts.isServing(strApp -> !"demo-mock".equals(strApp)));
            Files.delete(fileIndex);
            assertFalse(fronts.isServing(strApp -> true), "no page");
        }
        finally {
            fronts.stop();
        }
        assertFalse(fronts.isServing(strApp -> true), "stopped");
    }


    @Test
    void withoutASessionThereIsOnlyTheLogin(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp, "index.html");
        Files.createDirectories(dirTmp.resolve("web/seller"));
        Files.writeString(dirTmp.resolve("web/seller/index.html"), "the seller's page");
        HttpServer serverSeller = server("seller-app");
        AppFronts fronts = AppFronts.of(setup, new SetupPorts(Map.of(
                "seller-app", Integer.valueOf(serverSeller.getAddress().getPort()),
                "demo-mock", Integer.valueOf(1)), 0), dirTmp.resolve("run"), login());
        String strHost = "seller.demo.localhost";
        try {
            fronts.start();
            int nPort = fronts.nPortBound();

            String strPage = strSend(nPort, strHost, "GET /", "Accept: text/html\r\n", "");
            assertTrue(strPage.startsWith("HTTP/1.1 303"), strPage);
            assertTrue(strPage.contains(WebLogin.STR_PATH_LOGIN), strPage);
            String strCall = strSend(nPort, strHost, "GET /api/deals", "", "");
            assertTrue(strCall.startsWith("HTTP/1.1 401"), strCall);
            assertFalse(strCall.contains("seller-app"), strCall);

            String strWrong = strSignIn(nPort, strHost, "not-it");
            assertTrue(strWrong.startsWith("HTTP/1.1 401"), strWrong);
            assertNull(strCookieOf(strWrong));
            String strRight = strSignIn(nPort, strHost, STR_PASSWORD);
            assertTrue(strRight.startsWith("HTTP/1.1 303"), strRight);
            assertTrue(strRight.contains("Domain=demo.localhost"), strRight);
        }
        finally {
            fronts.stop();
            serverSeller.stop(0);
        }
    }


    /** As a start does it: the users written for the file's hosts, then the login read. */
    @Test
    void eachFrontHasItsOwnUserAndItsOwnSession(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp, "index.html");
        Files.createDirectories(dirTmp.resolve("web/seller"));
        Files.writeString(dirTmp.resolve("web/seller/index.html"), "the seller's page");
        Path fileLogin = dirTmp.resolve("login.properties");
        Files.writeString(fileLogin, WebLogin.STR_KEY_PASSWORD + "=" + STR_PASSWORD + "\n");
        List<String> lstHost = SetupDoc.read(dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX))
                .lstHostWeb();
        assertEquals(List.of("seller", "mock"), lstHost);
        LabNetLogin.addUsers(fileLogin, lstHost, strLine -> { });
        HttpServer serverMock = server("mock");
        AppFronts fronts = AppFronts.of(setup, new SetupPorts(Map.of(
                "seller-app", Integer.valueOf(1),
                "demo-mock", Integer.valueOf(serverMock.getAddress().getPort())), 0),
                dirTmp.resolve("run"), WebLogin.ofFile(fileLogin, strLine -> { }));
        String strHostSeller = "seller.demo.localhost";
        String strHostMock = "mock.demo.localhost";
        try {
            fronts.start();
            int nPort = fronts.nPortBound();

            String strSeller = strSignIn(nPort, strHostSeller, "seller", STR_PASSWORD);
            String strCookie = strCookieOf(strSeller);
            assertTrue(strGet(nPort, strHostSeller, "/", strCookie)
                    .endsWith("the seller's page"));
            // THE HOST'S OWN COOKIE, so a sign-in on one page ends none on another.
            assertFalse(strSeller.contains("Domain="), strSeller);
            String strOther = strGet(nPort, strHostMock, "/mock/", strCookie);
            assertTrue(strOther.startsWith("HTTP/1.1 401"), strOther);

            String strWrong = strSignIn(nPort, strHostSeller, STR_USER, STR_PASSWORD);
            assertTrue(strWrong.startsWith("HTTP/1.1 401"), strWrong);
            assertTrue(strGet(nPort, strHostMock, "/mock/", strCookieOf(
                    strSignIn(nPort, strHostMock, "mock", STR_PASSWORD)))
                    .endsWith("mock /mock/"));
        }
        finally {
            fronts.stop();
            serverMock.stop(0);
        }
    }


    @Test
    void aPortThatIsTakenIsNamed(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp, "index.html");
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            AppFronts fronts = AppFronts.of(setup, new SetupPorts(
                    SetupPorts.of(setup).mapPortApp(), socket.getLocalPort()),
                    dirTmp.resolve("run"), login());

            IllegalStateException ex = assertThrows(IllegalStateException.class, fronts::start);
            assertTrue(ex.getMessage().contains("port " + socket.getLocalPort()),
                    ex.getMessage());
        }
    }


    @Test
    void anotherFallbackIsRefusedAndNoFrontIsNone(@TempDir Path dirTmp) throws IOException {
        SetupDescription setup = setup(dirTmp, "home.html");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> AppFronts.of(setup, SetupPorts.of(setup), dirTmp, login()));
        assertTrue(ex.getMessage().contains("home.html"), ex.getMessage());

        SetupDescription setupNone = SetupDoc.ofNew("demo", "0.11.0")
                .write(dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX));
        assertTrue(AppFronts.isAny(setup));
        assertFalse(AppFronts.isAny(setupNone));
        assertNull(AppFronts.of(setupNone, SetupPorts.of(setupNone), dirTmp, null));
    }
}
