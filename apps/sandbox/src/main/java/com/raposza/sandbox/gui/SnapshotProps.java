// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.canton.install.CantonInstallation;
import com.raposza.labnet.Snapshots;
import com.raposza.sandbox.SandboxStack;

import java.util.Properties;

/**
 * What a snapshot of the plain Sandbox records.
 *
 * The snapshot store and its rules are raposza-labnet's,
 * `com.raposza.labnet.Snapshots` and `SnapshotRules`. These two stayed in Tech
 * because they take a {@link CantonInstallation}, which raposza-labnet does
 * not know. THE KEYS AND THE FORMAT ARE THE SAME.
 *
 * Author Claude/bentzn
 */
final class SnapshotProps {

    private SnapshotProps() {
    }


    /**
     * What the form asks for, as a snapshot would record it.
     *
     * THE PORT BLOCK IS RECORDED ON THIS TOPOLOGY TOO - D-852. The mediator's
     * sequencer connection is persisted in the cluster, so a Sandbox snapshot
     * taken on 22010 and restored onto 30010 starts a mediator that dials 22013
     * for ever: measured at his console on 3.5.14, 2026-09-25.
     *
     * @param inst the selected Canton, or null when there is none
     * @param nPortFirst the first port of the block
     * @param nPortPostgres the embedded cluster's port
     * @return the properties
     */
    static Properties propsOfForm(CantonInstallation inst, int nPortFirst,
            int nPortPostgres) {
        Properties props = new Properties();
        props.setProperty(Snapshots.STR_KEY_PORTS, nPortFirst + "-" + nPortPostgres);
        props.setProperty(Snapshots.STR_KEY_CANTON,
                inst == null ? "" : String.valueOf(inst.version()));
        props.setProperty(Snapshots.STR_KEY_EDITION,
                inst == null ? "" : String.valueOf(inst.edition()));
        props.setProperty(Snapshots.STR_KEY_PREFIX, SandboxStack.STR_DEFAULT_PREFIX);
        return props;
    }


    /**
     * The same, plus what the RUNNING stack adds to it.
     *
     * @param inst the selected Canton, or null when there is none
     * @param strPqs what the running options say about PQS, or "" when nothing
     *        is running
     * @param nPortFirst the first port of the block the stack runs on
     * @param nPortPostgres the embedded cluster's port
     * @return the properties
     */
    static Properties propsOfRun(CantonInstallation inst, String strPqs, int nPortFirst,
            int nPortPostgres) {
        Properties props = propsOfForm(inst, nPortFirst, nPortPostgres);
        props.setProperty(Snapshots.STR_KEY_PQS, strPqs == null ? "" : strPqs);
        return props;
    }

}
