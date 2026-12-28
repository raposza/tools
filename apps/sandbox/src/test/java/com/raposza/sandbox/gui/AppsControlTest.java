// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.sandbox.app.SetupDoc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Which description file a window calls its own, how the log names it, and
 * which of LabNet's lines are no news, without a window.
 *
 * Author Claude/bentzn
 */
class AppsControlTest {

    private static final String STR_SETUP = "sandbox-labnet";


    /**
     * A FILE FOR OTHER PARTICIPANTS IS LEFT ALONE: the window takes the next
     * name, and finds it again the next time.
     */
    @Test
    void theOwnFileIsTheFirstTheWindowCanUse(@TempDir Path dirTmp) throws IOException {
        Path dirOwn = dirTmp.resolve(STR_SETUP);
        Path fileFirst = dirOwn.resolve(STR_SETUP + SetupDoc.STR_SUFFIX);
        Path fileSecond = dirOwn.resolve(STR_SETUP + "-2" + SetupDoc.STR_SUFFIX);
        Path fileThird = dirOwn.resolve(STR_SETUP + "-3" + SetupDoc.STR_SUFFIX);

        assertEquals(fileFirst, AppsControl.fileOwnOf(dirTmp, STR_SETUP, file -> false));

        Files.createDirectories(dirOwn);
        Files.writeString(fileFirst, "{}");
        assertEquals(fileFirst, AppsControl.fileOwnOf(dirTmp, STR_SETUP, file -> true));
        assertEquals(fileSecond, AppsControl.fileOwnOf(dirTmp, STR_SETUP, file -> false));

        Files.writeString(fileSecond, "{}");
        assertEquals(fileSecond,
                AppsControl.fileOwnOf(dirTmp, STR_SETUP, fileSecond::equals));
        assertEquals(fileThird, AppsControl.fileOwnOf(dirTmp, STR_SETUP, file -> false));
    }


    /** Every LabNet start said it of the file opened last: his screenshot of 2026-12-18. */
    @Test
    void aFileForOtherParticipantsIsSaidOnlyWhenItWasAskedFor(@TempDir Path dirTmp)
            throws IOException {
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);
        SetupDoc doc = SetupDoc.ofNew("demo", "0.11.0");
        doc.addUnits(List.of(seed("seller")));
        doc.write(file);
        List<String> lstSaid = new ArrayList<>();

        assertNull(AppsControl.docFitting(file, List.of(seed("app-provider")), false,
                lstSaid::add));
        assertEquals(List.of(), lstSaid);

        assertNull(AppsControl.docFitting(file, List.of(seed("app-provider")), true,
                lstSaid::add));
        assertEquals(1, lstSaid.size());
        assertTrue(lstSaid.get(0).contains("seller at position 1"), lstSaid.get(0));

        assertNotNull(AppsControl.docFitting(file, List.of(seed("seller")), true, lstSaid::add));
        assertEquals(1, lstSaid.size());

        Files.writeString(file, "{");
        assertNull(AppsControl.docFitting(file, List.of(seed("seller")), false, lstSaid::add));
        assertEquals(2, lstSaid.size());
    }


    /** The digest is `sha256sum`'s of the same bytes. */
    @Test
    void theLineOfAFileHasItsFullPathAndItsSha256(@TempDir Path dirTmp) throws IOException {
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);
        assertEquals("Description file " + file.toAbsolutePath() + ", not written yet",
                AppsControl.strLineOf(file));

        Files.writeString(file, "{}");
        String strWant = "Description file " + file.toAbsolutePath() + ", sha256 "
                + "44136fa355b3678a1146ad16f7e8649e94fb4fc21fe77e8310c060f61caaff8a";
        assertEquals(strWant, AppsControl.strLineOf(file));
        assertEquals(strWant, AppsControl.strLineOf(
                dirTmp.resolve("other").resolve("..").resolve(file.getFileName())));
    }


    /** A window's own file of participants alone is no news; every other one is. */
    @Test
    void aFileIsNamedWhenItWasChosenOrStatesSomething(@TempDir Path dirTmp) {
        Path dirSetups = dirTmp.resolve("setups");
        Path fileOwn = dirSetups.resolve(STR_SETUP).resolve(STR_SETUP + SetupDoc.STR_SUFFIX);
        Path fileOther = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);
        SetupDoc doc = SetupDoc.ofNew("demo", "0.11.0");
        doc.addUnits(List.of(seed("seller")));

        assertFalse(AppsControl.isNamed(doc, fileOwn, dirSetups));
        assertTrue(AppsControl.isNamed(doc, fileOther, dirSetups));

        doc.putApp("seller", new SetupDoc.AppEntry("seller-app", "seller-app.jar", "/health",
                null, List.of(), null, null));
        assertTrue(AppsControl.isNamed(doc, fileOwn, dirSetups));

        SetupDoc docDar = SetupDoc.ofNew("demo", "0.11.0");
        docDar.addUnits(List.of(new SetupDoc.UnitSeed("seller", 1, false,
                List.of("demo.dar"), List.of())));
        assertTrue(AppsControl.isNamed(docDar, fileOwn, dirSetups));
    }


    private static SetupDoc.UnitSeed seed(String strName) {
        return new SetupDoc.UnitSeed(strName, 1, false, List.of(), List.of());
    }


    /** The lines as raposza-labnet 0.5.0 writes them. */
    @Test
    void onlyWhatWasThereAlreadyIsNoNews() {
        assertTrue(AppsControl.isKept("  kept     com/raposza/a/1/a-1.dar  sha256 2e82"));
        assertTrue(AppsControl.isKept("  kept     com/raposza/a/1/a-1-web/"));
        assertFalse(AppsControl.isKept("  fetched  com/raposza/a/1/a-1.dar  sha256 2e82"));
        assertFalse(AppsControl.isKept("  unpacked com/raposza/a/1/a-1-web/  12 files"));
    }
}
