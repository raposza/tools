// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.labnet.WebLogin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Against the file LabNet itself writes and reads, so a key it renames is
 * found here.
 *
 * Author Claude/bentzn
 * Generated 2026-12-20T05:45:50Z, a user per web front 2026-12-23T14:33:55Z
 */
class LabNetLoginTest {

    private static final String STR_URL_SELLER = "http://seller.demo.localhost:31230";

    private static final String STR_URL_WALLET = "http://wallet.localhost:31010";


    @Test
    void theRowsAreWhatLabNetWrote(@TempDir Path dirTmp) throws IOException {
        Path file = dirTmp.resolve("login.properties");
        WebLogin login = WebLogin.ofFile(file, strLine -> { });

        Map<String, String> mapRow = LabNetLogin.read(file).mapRow();

        assertEquals(List.of(LabNetLogin.STR_KEY_USER, LabNetLogin.STR_KEY_PASSWORD),
                List.copyOf(mapRow.keySet()));
        assertEquals(login.strUser(), mapRow.get(LabNetLogin.STR_KEY_USER));
        String strPassword = mapRow.get(LabNetLogin.STR_KEY_PASSWORD);
        assertFalse(strPassword.isBlank());
        assertTrue(Files.readString(file).contains(
                WebLogin.STR_KEY_PASSWORD + "=" + strPassword + "\n"));
    }


    @Test
    void withoutAPasswordThereIsNone(@TempDir Path dirTmp) throws IOException {
        Path file = dirTmp.resolve("login.properties");
        assertTrue(LabNetLogin.read(file).mapRow().isEmpty());

        Files.writeString(file, WebLogin.STR_KEY_USER + "=demo\n");
        assertTrue(LabNetLogin.read(file).mapRow().isEmpty());
        assertNull(LabNetLogin.read(file).strUserOf(STR_URL_SELLER, null));
    }


    /** LabNet's own summary says whose each page is, so it reads what was written. */
    @Test
    void eachHostGetsAUserOnceAndLabNetTakesIt(@TempDir Path dirTmp) throws IOException {
        Path file = dirTmp.resolve("login.properties");

        assertEquals(List.of("seller", "mock"),
                LabNetLogin.addUsers(file, List.of("seller", "mock"), strLine -> { }));
        String strText = Files.readString(file);
        assertEquals(List.of(),
                LabNetLogin.addUsers(file, List.of("seller", "mock"), strLine -> { }));
        assertEquals(strText, Files.readString(file));

        String strSummary = WebLogin.ofFile(file, strLine -> { }).strSummary();
        assertTrue(strSummary.contains("for seller user seller"), strSummary);
        assertTrue(strSummary.contains("for mock user mock"), strSummary);

        LabNetLogin login = LabNetLogin.read(file);
        assertEquals("seller", login.strUserOf(STR_URL_SELLER, null));
        assertNull(login.strPasswordOwn(STR_URL_SELLER, null));
        // THE PARTICIPANT'S PAGES follow a user of its name; another's do not.
        assertEquals("seller", login.strUserOf(STR_URL_WALLET, "seller"));
        assertEquals(WebLogin.STR_USER_DEFAULT, login.strUserOf(STR_URL_WALLET, "buyer"));
    }


    @Test
    void whatTheFileStatesIsKeptAndNoUserGetsTwoPasswords(@TempDir Path dirTmp)
            throws IOException {
        Path file = dirTmp.resolve("login.properties");
        Files.writeString(file, "login.password=pw\nlogin.seller.user=anna\n"
                + "login.shop.user=buyer\nlogin.shop.password=other");

        assertEquals(List.of("mock"), LabNetLogin.addUsers(file,
                List.of("seller", "buyer", "mock"), strLine -> { }));

        // REFUSED BY LABNET if one user had two passwords.
        WebLogin.ofFile(file, strLine -> { });
        LabNetLogin login = LabNetLogin.read(file);
        assertEquals("anna", login.strUserOf(STR_URL_SELLER, null));
        assertEquals("other", login.strPasswordOwn("http://shop.demo.localhost:31230", null));
        assertEquals(WebLogin.STR_USER_DEFAULT,
                login.strUserOf("http://buyer.demo.localhost:31230", null));
    }
}
