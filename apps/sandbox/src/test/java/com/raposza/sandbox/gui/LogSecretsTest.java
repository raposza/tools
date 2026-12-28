// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * THE AUDIT'S HOLE, 2026-12-18: a proxy's password in a log a user is asked to
 * send. Each expectation is the whole line, and the line that went in is a
 * different string.
 *
 * The password is put together from two parts, so that the secret scan this
 * tree is published through finds none in the file.
 *
 * Author Claude/bentzn
 */
class LogSecretsTest {

    private static final String STR_PW = "hunter" + "-two-2";


    @Test
    void theLoginOfAUrlGoesAndItsHostStays() {
        assertEquals("http://[credentials]@proxy.corp:8080",
                LogSecrets.strWithout("http://jdoe:" + STR_PW + "@proxy.corp:8080"));
        assertEquals("via http://[credentials]@proxy.corp:8080/ now",
                LogSecrets.strWithout("via http://jdoe:a%40b%2F" + STR_PW + "@proxy.corp:8080/ now"));
        // An `@` that should have been escaped: the last one is the host's.
        assertEquals("http://[credentials]@proxy.corp:8080",
                LogSecrets.strWithout("http://jdoe:p@" + STR_PW + "@proxy.corp:8080"));
    }


    @Test
    void theFormWithoutASchemeGoesToo() {
        assertEquals("HTTPS_PROXY=[credentials]@proxy.corp:8080",
                LogSecrets.strWithout("HTTPS_PROXY=jdoe:" + STR_PW + "@proxy.corp:8080"));
        assertEquals("[credentials]@10.0.0.7:3128",
                LogSecrets.strWithout("CORP\\jdoe:p@" + STR_PW + "@10.0.0.7:3128"));
    }


    @Test
    void whatEachJvmPrintsOfItsOptionsCarriesNoPassword() {
        assertEquals("Picked up JAVA_TOOL_OPTIONS: -Dhttp.proxyHost=proxy.corp"
                + " -Dhttp.proxyPort=8080 -Dhttp.proxyUser=jdoe -Dhttp.proxyPassword=[secret]"
                + " -Dhttps.proxyPassword=[secret] -Xmx1g",
                LogSecrets.strWithout("Picked up JAVA_TOOL_OPTIONS: -Dhttp.proxyHost=proxy.corp"
                        + " -Dhttp.proxyPort=8080 -Dhttp.proxyUser=jdoe -Dhttp.proxyPassword="
                        + STR_PW + " -Dhttps.proxyPassword=a,b&" + STR_PW + " -Xmx1g"));
        assertEquals("-Djavax.net.ssl.trustStorePassword=[secret] -Da=b",
                LogSecrets.strWithout("-Djavax.net.ssl.trustStorePassword=\"a " + STR_PW
                        + "\" -Da=b"));
        assertEquals("\"-Dhttp.proxyPassword=[secret]\" -Da=b",
                LogSecrets.strWithout("\"-Dhttp.proxyPassword=a " + STR_PW + "\" -Da=b"));
        assertEquals("'-Dhttp.proxyPassword=[secret]' -Da=b",
                LogSecrets.strWithout("'-Dhttp.proxyPassword=a " + STR_PW + "' -Da=b"));
    }


    @Test
    void whatIsNamedAsASecretLosesItsValue() {
        assertEquals("client_secret=[secret]&scope=x",
                LogSecrets.strWithout("client_secret=" + STR_PW + "&scope=x"));
        assertEquals("{\"password\" : [secret], \"user\" : \"jdoe\"}",
                LogSecrets.strWithout("{\"password\" : \"" + STR_PW + "\", \"user\" : \"jdoe\"}"));
        assertEquals("api-key = [secret]", LogSecrets.strWithout("api-key = " + STR_PW));
        assertEquals("Proxy-Authorization: Basic [credentials]",
                LogSecrets.strWithout("Proxy-Authorization: Basic " + "amRvZTp" + "odW50ZXI="));
    }


    @Test
    void whatAReportNeedsIsLeftAlone() {
        for (String strLine : List.of("max-token-life = 5.minutes", "password.file=/etc/pw",
                "PWD=/work OLDPWD=/home", "bearer token missing", "no password was given",
                "at com.foo.Bar@1a2b3c: 12", "git@github.com:raposza/tools.git",
                "PAR::sandbox::1220c2842b70 on 127.0.0.1:30011", "basic configuration: done",
                "https://repo.corp:8443/npm/@scope/pkg")) {
            assertEquals(strLine, LogSecrets.strWithout(strLine));
        }
    }


    @Test
    void aValueEndsWithItsLine() {
        assertEquals("a.secret=\nb=c\nd.password=[secret]\ne=\"f\"",
                LogSecrets.strWithout("a.secret=\nb=c\nd.password=\"" + STR_PW + "\ne=\"f\""));
    }


    @Test
    void aSecondPassChangesNothing() {
        String strOnce = LogSecrets.strWithout("[-Dhttp.proxyPassword=" + STR_PW
                + " http://jdoe:" + STR_PW + "@proxy.corp:8080 token=" + STR_PW);
        assertFalse(strOnce.contains(STR_PW), strOnce);
        assertEquals(strOnce, LogSecrets.strWithout(strOnce));
    }


    @Test
    void anArgumentLosesItsWholeValueWhateverItHolds() {
        assertEquals(List.of("-Dhttp.proxyPassword=[secret]", "-Xmx1g", "--password", "[secret]",
                "--token=[secret]", "--canton", "3.5.19"),
                LogSecrets.lstArgument(List.of("-Dhttp.proxyPassword=a b, c", "-Xmx1g",
                        "--password", STR_PW, "--token=" + STR_PW, "--canton", "3.5.19")));
    }


    @Test
    void aProxyVariableLosesALoginThatWasNeverEscaped() {
        assertEquals("http://[credentials]@proxy.corp:8080",
                LogSecrets.strProxy("http://jdoe:p/q@" + STR_PW + "@proxy.corp:8080"));
        assertEquals("http://proxy.corp:8080", LogSecrets.strProxy("http://proxy.corp:8080"));
        assertEquals(null, LogSecrets.strProxy(null));
        assertTrue(LogSecrets.isProxy("https_proxy"));
        assertFalse(LogSecrets.isProxy("NO_PROXY"));
    }


    @Test
    void thisMachinesPasswordsAreFoundWhereverTheyStand() {
        List<String> lstValue = LogSecrets.lstOfMachine(Map.of(
                "HTTPS_PROXY", "http://jdoe:p%40" + STR_PW + "@proxy.corp:8080",
                "NO_PROXY", "localhost",
                "JAVA_TOOL_OPTIONS", "-Dhttp.proxyPassword=" + STR_PW + "X -Da=b"),
                List.of("-Dfoo.secret=q " + STR_PW, "-Dbar.password=abc"));
        List<LogScrub.Rule> lstRule = LogScrub.lstSecretOf(lstValue);

        // The proxy's counts twice, as written and unescaped; `abc` is too short.
        assertEquals(4, lstValue.size(), lstValue.size() + " passwords");
        for (String strValue : List.of("p%40" + STR_PW, "p@" + STR_PW, STR_PW + "X",
                "q " + STR_PW)) {
            assertEquals("login of jdoe with [secret] failed",
                    LogScrub.strScrub("login of jdoe with " + strValue + " failed", lstRule));
        }
    }


    @Test
    void copyFromAPaneKeepsTheTestCredentialsAndDropsTheProxys() {
        List<LogScrub.Rule> lstRule = LogScrub.lstSecretOf(List.of(STR_PW));
        assertEquals("secret unsafe, password=postgres\n-Dhttp.proxyPassword=[secret]\n[secret]!",
                LogScrub.strScrubLogins("secret unsafe, password=postgres\n-Dhttp.proxyPassword=x"
                        + "\n" + STR_PW + "!", lstRule));
    }
}
