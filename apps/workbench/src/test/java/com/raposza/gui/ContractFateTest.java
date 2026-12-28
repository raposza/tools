// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.api.model.Contract;
import com.raposza.api.model.DamlValue;
import com.raposza.api.model.DataId;
import com.raposza.api.model.TxNode;
import com.raposza.api.model.TxTree;
import com.raposza.api.model.UpdateScan;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Author Claude/bentzn
 * Generated 2026-12-23T14:33:55Z
 */
class ContractFateTest {

    private static final DataId ID_ACCOUNT = new DataId("pkg", "Main", "Account");

    private static final DamlValue.Rec PAYLOAD = new DamlValue.Rec(null, List.of());

    private static final Contract C_SHOWN = contract("00aa", Optional.empty());

    private static final Contract C_OTHER = contract("00bb", Optional.empty());


    private static Contract contract(String idContract, Optional<String> offsetArchived) {
        return new Contract(idContract, "#ev", ID_ACCOUNT, PAYLOAD, List.of("bank::1"),
                List.of(), Optional.empty(), "5", offsetArchived);
    }


    private static LedgerSnapshot snapshot(List<Contract> lstContract, String strProblem,
            boolean flagCapped) {
        return new LedgerSnapshot(List.of(), null, List.of(), null, List.of(), lstContract,
                strProblem, flagCapped, 500);
    }


    private static TxNode exercised(String idContract, boolean flagConsuming,
            List<TxNode> lstChild) {
        return new TxNode.Exercised("ev", idContract, ID_ACCOUNT, "Choice", flagConsuming,
                null, null, List.of("bank::1"), lstChild);
    }


    private static UpdateScan scan(boolean flagCapped, TxNode... arrRoot) {
        return new UpdateScan(List.of(new TxTree("tx", Optional.empty(), Optional.empty(), "9",
                Instant.EPOCH, List.of(arrRoot))), flagCapped, "5", "12");
    }


    @Test
    void onlyAnActiveContractTheReadLeavesOutIsMissing() {
        LedgerSnapshot snapshotWithout = snapshot(List.of(C_OTHER), null, false);

        assertTrue(ContractFate.isMissing(C_SHOWN, snapshotWithout));
        assertFalse(ContractFate.isMissing(C_OTHER, snapshotWithout));
        assertFalse(ContractFate.isMissing(contract("00aa", Optional.of("7")), snapshotWithout));
        assertFalse(ContractFate.isMissing(C_SHOWN, snapshot(List.of(), "refused", false)));
        assertFalse(ContractFate.isMissing(null, snapshotWithout));
        assertFalse(ContractFate.isMissing(C_SHOWN, null));
    }


    /** Consumed below another contract's choice, as most are. */
    @Test
    void itIsArchivedAtTheOffsetOfTheChoiceThatConsumedIt() {
        UpdateScan scan = scan(false, exercised("00bb", false,
                List.of(exercised("00aa", true, List.of()))));

        for (boolean flagCapped : new boolean[] { false, true }) {
            Contract contractNow = ContractFate.now(C_SHOWN,
                    snapshot(List.of(), null, flagCapped), scan, "12");
            assertFalse(contractNow.isActive());
            assertEquals("9", contractNow.offsetArchived().get());
            assertEquals(C_SHOWN.idContract(), contractNow.idContract());
        }
    }


    @Test
    void oneThatOnlyFellOutOfACappedReadStaysActive() {
        LedgerSnapshot snapshotCapped = snapshot(List.of(C_OTHER), null, true);
        UpdateScan scan = scan(false, exercised("00aa", false, List.of()),
                exercised("00bb", true, List.of()));

        assertSame(C_SHOWN, ContractFate.now(C_SHOWN, snapshotCapped, scan, "12"));
        assertSame(C_SHOWN, ContractFate.now(C_SHOWN, snapshotCapped, null, "12"));
    }


    @Test
    void aWholeReadDecidesWhereTheUpdatesWereNotReadToTheirEnd() {
        LedgerSnapshot snapshotWhole = snapshot(List.of(C_OTHER), null, false);
        UpdateScan scanNothing = scan(false, exercised("00bb", true, List.of()));
        UpdateScan scanCapped = scan(true, exercised("00bb", true, List.of()));

        assertEquals(Optional.of("12"), ContractFate.now(C_SHOWN, snapshotWhole, null, "12")
                .offsetArchived());
        assertEquals(Optional.of("12"), ContractFate.now(C_SHOWN, snapshotWhole, scanCapped,
                "12").offsetArchived());
        // READ TO THE END AND NOTHING CONSUMED IT: it is not archived, the
        // user's rights changed.
        assertSame(C_SHOWN, ContractFate.now(C_SHOWN, snapshotWhole, scanNothing, "12"));
        assertSame(C_SHOWN, ContractFate.now(C_SHOWN, snapshotWhole, null, null));
    }
}
