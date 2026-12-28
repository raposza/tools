// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.raposza.labnet.LocalNetUi;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * The rows of the Web tab and of OIDC's Users tab, with no window: name, node
 * and URL on one; username, node and password on the other - his instruction,
 * 2026-10-02.
 *
 * THE PASSWORD IS SHOWN ONLY FOR A NAME A LOGIN BOX WANTS. The control can
 * fail: a Users tab that listed Scan, which has no login, would have three
 * rows where this asserts two.
 *
 * Author Claude/bentzn
 */
class WebPaneTest {

    private static final List<LocalNetUi.Page> LST_PAGE = List.of(
            new LocalNetUi.Page("http://wallet.localhost:31010", "Amulet Wallet - app-provider",
                    "app-provider", "app-provider"),
            new LocalNetUi.Page("http://ans.localhost:31010", "Amulet Name Service - app-provider",
                    "app-provider", "app-provider"),
            new LocalNetUi.Page("http://scan.localhost:31000", "Amulet Scan", null, "sv"),
            new LocalNetUi.Page("http://sv.localhost:31000", "Super Validator Operations", "sv",
                    "sv"));


    @Test
    void theWebTabNamesEachPageItsNodeAndItsUrlThenTheJsonLedgerApis() {
        Map<String, String> mapJson = new LinkedHashMap<>();
        mapJson.put("app-provider", "http://127.0.0.1:30022");
        List<WebPane.Row> lstRow = WebPane.lstRowLocalNet(LST_PAGE,
                page -> "labnet", mapJson);

        assertEquals(5, lstRow.size());
        assertEquals(new WebPane.Row("Amulet Wallet - app-provider", "app-provider",
                "labnet", "http://wallet.localhost:31010"), lstRow.get(0));
        assertEquals(new WebPane.Row("Amulet Scan", "sv", "labnet", "http://scan.localhost:31000"),
                lstRow.get(2));
        assertEquals(new WebPane.Row(WebPane.STR_NAME_JSON, "app-provider",
                WebPane.STR_NODE_NONE, "http://127.0.0.1:30022"), lstRow.get(4));
    }


    /** A standalone app belongs to no node, and its row says so. */
    @Test
    void aWebFrontIsARowWithItsUnitAndItsUser() {
        assertEquals(List.of(
                new WebPane.Row("Web front - seller", "seller", "seller",
                        "http://seller.demo.localhost:31230"),
                new WebPane.Row("Web front - demo-mock", WebPane.STR_NODE_NONE,
                        WebPane.STR_NODE_NONE, "http://mock.demo.localhost:31230")),
                WebPane.lstRowPage(List.of(
                        new LocalNetUi.Page("http://seller.demo.localhost:31230",
                                "Web front - seller", null, "seller"),
                        new LocalNetUi.Page("http://mock.demo.localhost:31230",
                                "Web front - demo-mock", null, null)),
                        LocalNetUi.Page::strRole));
    }


    @Test
    void theUsersTabHasOneRowPerLoginNameWithItsNodeAndPassword() {
        List<UsersPane.Row> lstRow = UsersPane.lstRowLocalNet(LST_PAGE, "123456");
        assertEquals(List.of(new UsersPane.Row("app-provider", "app-provider", "123456"),
                new UsersPane.Row("sv", "sv", "123456")), lstRow);

        assertEquals(List.of(new UsersPane.Row("participant_admin", "sandbox", "123456"),
                new UsersPane.Row("technician", "sandbox", "123456")),
                UsersPane.lstRowSandbox(List.of("participant_admin", "technician"), "sandbox",
                        "123456"));
    }
}
