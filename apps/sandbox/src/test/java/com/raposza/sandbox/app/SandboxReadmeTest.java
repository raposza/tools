// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.labnet.LocalNetUi;
import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupIdentity;
import com.raposza.labnet.SetupPorts;
import com.raposza.labnet.WebLogin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * What this module's README says of the description file, held against the
 * code that reads the file and starts its apps.
 *
 * THE MODULE'S DIRECTORY is where surefire runs a test.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T14:05:00Z
 */
class SandboxReadmeTest {

    private static final Path FILE_README = Path.of("README.md");

    private static final String STR_OPEN = "```json";

    private static final String STR_CLOSE = "```";

    private static final String STR_URL_FRONT = "http://seller.bonds.localhost:31230";


    private static SetupDescription setupOfReadme(String strReadme, Path dirTmp)
            throws IOException {
        int idxFrom = strReadme.indexOf(STR_OPEN) + STR_OPEN.length();
        int idxTo = strReadme.indexOf(STR_CLOSE, idxFrom);
        Path file = dirTmp.resolve("bonds" + SetupDoc.STR_SUFFIX);
        Files.writeString(file, strReadme.substring(idxFrom, idxTo));
        return SetupDescription.read(file);
    }


    /** LabNet's own reader takes the example, and its front is where the text says. */
    @Test
    void theExampleIsADescriptionThatStarts(@TempDir Path dirTmp) throws IOException {
        String strReadme = Files.readString(FILE_README);
        SetupDescription setup = setupOfReadme(strReadme, dirTmp);

        assertEquals(List.of("sv", "seller"), setup.lstRole());
        AppFronts fronts = AppFronts.of(setup, SetupPorts.of(setup), dirTmp,
                new WebLogin("labnet", "pw", null));
        assertEquals(List.of(STR_URL_FRONT),
                fronts.lstPage().stream().map(LocalNetUi.Page::strUrl).toList());
        assertTrue(strReadme.contains("`" + STR_URL_FRONT + "`"), STR_URL_FRONT);
    }


    @Test
    void everyPropertyAnAppIsStartedWithIsNamed(@TempDir Path dirTmp) throws IOException {
        String strReadme = Files.readString(FILE_README);
        SetupDescription setup = setupOfReadme(strReadme, dirTmp);
        AppWiring.UnitFacts facts = new AppWiring.UnitFacts("127.0.0.1", 1, "http://j",
                "http://v", "http://s", "jdbc:p", "u", "p");

        Map<String, String> mapProperty = AppWiring.lstSpec(setup,
                SetupPorts.of(setup).mapPortApp(), Map.of("seller", facts),
                new AppWiring.IdentityFacts("http://i", "aud", Map.of("seller-app", "x"),
                        Map.of("seller-app", "http://c")),
                dirTmp, dirTmp.resolve("none")).get(0).mapProperty();

        for (String strKey : mapProperty.keySet()) {
            assertTrue(strReadme.contains("`" + strKey + "`"), strKey);
        }
        assertTrue(strReadme.contains("`" + SetupIdentity.STR_ENV_CLIENT_SECRET + "`"),
                SetupIdentity.STR_ENV_CLIENT_SECRET);
    }
}
