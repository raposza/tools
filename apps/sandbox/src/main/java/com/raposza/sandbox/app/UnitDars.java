// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupLedger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/**
 * The DARs a description states, put on the participants they are for.
 *
 * IN FILE ORDER, EACH UNIT'S OWN, BEFORE ITS USERS AND APPS - the format's
 * section 2: an app server that starts finds its packages there. The call is
 * raposza-labnet's {@link SetupLedger}, the one LabNet's own start makes, so
 * a description means the same in both.
 *
 * AT EVERY START. The ledger of a start is a new one, or a snapshot's; a DAR
 * a participant has already is the participant's to recognise.
 *
 * Author Claude/bentzn
 */
public final class UnitDars {

    /** How long a participant gets to be connected to the synchronizer. */
    private static final Duration TIMEOUT_JOIN = Duration.ofMinutes(1);


    private UnitDars() {
    }


    /**
     * @param setup the description
     * @return whether a unit of it states a DAR
     */
    public static boolean isAny(SetupDescription setup) {
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            if (!unit.lstDar().isEmpty())
                return true;
        }
        return false;
    }


    /**
     * Uploads them. Blocks until the last one is taken.
     *
     * @param setup the description, its coordinates fetched
     * @param mapUnit a unit's name to what the window knows of it
     * @param strToken a participant admin's token, or null where the
     *        participants check none
     * @throws IOException when a participant refuses, naming the unit and
     *         the DAR
     * @throws InterruptedException when interrupted
     * @throws IllegalArgumentException before anything is uploaded, when a
     *         DAR is not there or a unit has no JSON Ledger API
     */
    public static void upload(SetupDescription setup, Map<String, AppWiring.UnitFacts> mapUnit,
            String strToken) throws IOException, InterruptedException {
        // EVERY UNIT AND FILE BEFORE THE FIRST UPLOAD, so a description that
        // cannot be met leaves every ledger as it was.
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            if (unit.lstDar().isEmpty())
                continue;
            AppWiring.UnitFacts facts = mapUnit.get(unit.strName());
            if (facts == null || facts.strUrlJson() == null)
                throw new IllegalArgumentException(unit.strName()
                        + " has DARs, and this window has no JSON Ledger API for it");
            for (Path fileDar : unit.lstDar()) {
                if (!Files.isRegularFile(fileDar))
                    throw new IllegalArgumentException(unit.strName() + ": no DAR at "
                            + fileDar);
            }
        }
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            if (unit.lstDar().isEmpty())
                continue;
            SetupLedger ledger = new SetupLedger(mapUnit.get(unit.strName()).strUrlJson(),
                    strToken);
            try {
                ledger.awaitJoined(TIMEOUT_JOIN);
            }
            catch (IOException ex) {
                throw new IOException(unit.strName() + " takes no DAR: " + ex.getMessage(), ex);
            }
            for (Path fileDar : unit.lstDar()) {
                try {
                    ledger.uploadDar(fileDar);
                }
                catch (IOException ex) {
                    throw new IOException(unit.strName() + " did not take "
                            + fileDar.getFileName() + ": " + ex.getMessage(), ex);
                }
            }
        }
    }
}
