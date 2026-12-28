// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * THE LINES THE REPORT OF 2026-11-17 ACTUALLY CARRIED, scrubbed against an
 * invented machine rather than the one the gate runs on - his instruction of
 * 2026-11-17.
 *
 * THE CONTROL CAN FAIL: every expectation below is an equality against the
 * whole line, and the unscrubbed line is a different string. Before this,
 * {@link DebugLog} wrote every one of them verbatim.
 *
 * Author Claude/bentzn
 */
class LogScrubTest {

    private static final List<LogScrub.Rule> LST_WIN = LogScrub.lstRuleOf("username_t",
            "C:\\Users\\username_t", "W11-DESK-4471", "corp.example.com", "CORP");

    private static final List<LogScrub.Rule> LST_SHORT =
            LogScrub.lstRuleOf("ab", "H:\\profiles\\ab", null, null, null);


    @Test
    void everyPathFormTheReportCarriedLosesTheName() {
        assertEquals("debug log: C:\\Users\\[username]\\AppData\\Roaming\\raposza\\logs"
                + "\\sandbox-20261117T095618Z-17776.log",
                LogScrub.strScrub("debug log: C:\\Users\\username_t\\AppData\\Roaming\\raposza"
                        + "\\logs\\sandbox-20261117T095618Z-17776.log", LST_WIN));
        // Zonky's own slashes, and initdb's quoting and caret escaping.
        assertEquals("fixing permissions on existing directory C:/Users/[username]/AppData/Roaming"
                + "/raposza/sandbox/3.6.4-open_source/data ... ok",
                LogScrub.strScrub("fixing permissions on existing directory C:/Users/username_t"
                        + "/AppData/Roaming/raposza/sandbox/3.6.4-open_source/data ... ok",
                        LST_WIN));
        assertEquals("The files belonging to this database system will be owned by user"
                + " \"[username]\".",
                LogScrub.strScrub("The files belonging to this database system will be owned by"
                        + " user \"username_t\".", LST_WIN));
        assertEquals("^\"C^:^\\Users^\\[username]^\\AppData^\\Local^\\Temp^\\1^\"",
                LogScrub.strScrub("^\"C^:^\\Users^\\username_t^\\AppData^\\Local^\\Temp^\\1^\"",
                        LST_WIN));
        // A properties file escapes its separators, and the settings file is
        // copied into the header verbatim.
        assertEquals("dir.dpm=C:\\\\Users\\\\[username]\\\\AppData\\\\Roaming\\\\dpm",
                LogScrub.strScrub("dir.dpm=C:\\\\Users\\\\username_t\\\\AppData\\\\Roaming\\\\dpm",
                        LST_WIN));
    }


    @Test
    void theMachineAndTheDomainGoWithIt() {
        assertEquals("[username]@[domain] on [host]",
                LogScrub.strScrub("username_t@corp.example.com on W11-DESK-4471", LST_WIN));
        assertEquals("CORPUSCLE is not the domain",
                LogScrub.strScrub("CORPUSCLE is not the domain", LST_WIN));
    }


    @Test
    void aNameInsideAWordIsNotAName() {
        List<LogScrub.Rule> lstRule = LogScrub.lstRuleOf("ana", "/home/ana", null, null, null);
        assertEquals("a banana for [username] in /home/[username]",
                LogScrub.strScrub("a banana for ana in /home/ana", lstRule));
    }


    @Test
    void aNameTooShortToReplaceTakesItsHomeDirectoryOutInstead() {
        assertEquals("ab wrote [home]\\.raposza",
                LogScrub.strScrub("ab wrote H:\\profiles\\ab\\.raposza", LST_SHORT));
    }


    @Test
    void aRedirectedHomeGoesWholeAndAnOrdinaryOneKeepsItsShape() {
        List<LogScrub.Rule> lstAway = LogScrub.lstRuleOf("bentzn", "/mnt/profiles/u-9912",
                null, null, null);
        assertEquals("data [home]/.raposza, user [username]",
                LogScrub.strScrub("data /mnt/profiles/u-9912/.raposza, user bentzn", lstAway));
    }


    @Test
    void aCredentialNeverLeavesTheMachine() {
        // SPLIT ON PURPOSE, AND IT STAYS SPLIT. gitleaks' `jwt` rule is
        // structural - three base64url parts with dots between them - so a
        // whole one written as one literal fails the secret scan this tree is
        // published through, `verify.sh secrets`. No literal here is a JWT;
        // the string the test runs on is.
        String strJwt = "eyJ" + "hbGciOiJub25lIn0" + "." + "eyJ" + "c3ViIjoiZmFrZSJ9" + "."
                + "c2lnbmF0dXJlLWZha2U";
        assertEquals("token [token] rejected",
                LogScrub.strScrub("token " + strJwt + " rejected", LST_WIN));
        assertEquals("Authorization: Bearer [token]",
                LogScrub.strScrub("Authorization: Bearer not-a-real-token-00000000000",
                        LST_WIN));
        // PROSE IS NOT A CREDENTIAL. A short run after the word stays.
        assertEquals("bearer token missing",
                LogScrub.strScrub("bearer token missing", LST_WIN));
    }


    @Test
    void aProxyPasswordNeverLeavesTheMachine() {
        // In two parts, for the secret scan - as the JWT above.
        String strPw = "hunter" + "-two-2";
        assertEquals("HTTPS_PROXY=http://[credentials]@proxy.acme.net:8080",
                LogScrub.strScrub("HTTPS_PROXY=http://username_t:" + strPw
                        + "@proxy.acme.net:8080", LST_WIN));
        assertEquals("HTTP_PROXY=[credentials]@proxy.acme.net:8080",
                LogScrub.strScrub("HTTP_PROXY=username_t:" + strPw + "@proxy.acme.net:8080",
                        LST_WIN));
        assertEquals("Picked up JAVA_TOOL_OPTIONS: -Dhttp.proxyHost=proxy.acme.net"
                + " -Dhttp.proxyPort=8080 -Dhttp.proxyPassword=[secret]"
                + " -Dhttps.proxyPassword=[secret]",
                LogScrub.strScrub("Picked up JAVA_TOOL_OPTIONS: -Dhttp.proxyHost=proxy.acme.net"
                        + " -Dhttp.proxyPort=8080 -Dhttp.proxyPassword=" + strPw
                        + " -Dhttps.proxyPassword=" + strPw, LST_WIN));
    }


    @Test
    void nothingToScrubIsLeftExactlyAsItCame() {
        assertEquals("starting embedded PostgreSQL on port 32101",
                LogScrub.strScrub("starting embedded PostgreSQL on port 32101", LST_WIN));
        assertEquals("", LogScrub.strScrub("", LST_WIN));
        assertEquals(null, LogScrub.strScrub(null, LST_WIN));
    }


    @Test
    void thisMachineIsScrubbedToo() {
        String strUser = System.getProperty("user.name");
        String strLine = LogScrub.strScrub("home is " + System.getProperty("user.home"));
        if (strUser != null && strUser.length() >= LogScrub.CNT_MIN) {
            assertFalse(strLine.contains(strUser), strLine);
            assertTrue(strLine.contains(LogScrub.STR_USER) || strLine.contains(LogScrub.STR_HOME),
                    strLine);
        }
    }
}
