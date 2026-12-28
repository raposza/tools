// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import com.raposza.api.model.Contract;
import com.raposza.api.model.TxNode;
import com.raposza.api.model.TxTree;
import com.raposza.api.model.UpdateScan;

import java.util.List;
import java.util.Optional;

/**
 * Whether the contract on screen is still active, after the ledger was read
 * again.
 *
 * THE PARTICIPANT'S CONTRACT LOOKUP CANNOT SAY IT. ContractService answers an
 * archived contract with its create alone, which reads as active, and Ledger
 * API v1 does not find it at all. What says it is the update stream since the
 * create: the choice that consumed the contract, and its offset.
 *
 * A READ THAT STOPPED AT ITS CAP PROVES NOTHING by leaving a contract out, so
 * there only the stream counts. One that ran to its end does: what it leaves
 * out is not active, also when the stream could not be read that far.
 *
 * No Swing in here on purpose: this is asserted without a display.
 *
 * Author Claude/bentzn
 * Generated 2026-12-23T14:33:55Z
 */
final class ContractFate {

    private ContractFate() {
    }


    /**
     * @param contract the contract on screen, or null for none
     * @param snapshot the last read, or null for none
     * @return whether it is shown as active and the read does not list it
     */
    static boolean isMissing(Contract contract, LedgerSnapshot snapshot) {
        if (contract == null || !contract.isActive() || snapshot == null
                || snapshot.strProblemContract() != null)
            return false;
        for (Contract contractRead : snapshot.lstContract()) {
            if (contractRead.idContract().equals(contract.idContract()))
                return false;
        }
        return true;
    }


    /**
     * @param contract a contract {@link #isMissing} from the read
     * @param snapshot that read
     * @param scan the updates since its create, or null when they could not be
     *        read
     * @param offsetEnd the ledger end of the read, or null when it is not known
     * @return the contract archived, or the same one when nothing says that it
     *         was
     */
    static Contract now(Contract contract, LedgerSnapshot snapshot, UpdateScan scan,
            String offsetEnd) {
        String offsetArchived = scan == null ? null
                : offsetArchived(scan.lstTree(), contract.idContract());
        // ARCHIVED BY THEN, where the stream was not read to its end.
        if (offsetArchived == null && !snapshot.flagCapped()
                && (scan == null || scan.flagCapped()))
            offsetArchived = offsetEnd;
        if (offsetArchived == null)
            return contract;
        return new Contract(contract.idContract(), contract.idEvent(), contract.idTemplate(),
                contract.payload(), contract.lstSignatory(), contract.lstObserver(),
                contract.key(), contract.offsetCreated(), Optional.of(offsetArchived));
    }


    private static String offsetArchived(List<TxTree> lstTree, String idContract) {
        for (TxTree tree : lstTree) {
            if (isConsumed(tree.lstRoot(), idContract))
                return tree.offset();
        }
        return null;
    }


    private static boolean isConsumed(List<TxNode> lstNode, String idContract) {
        for (TxNode node : lstNode) {
            if (node instanceof TxNode.Exercised val && val.flagConsuming()
                    && val.idContract().equals(idContract))
                return true;
            if (isConsumed(node.lstChild(), idContract))
                return true;
        }
        return false;
    }
}
