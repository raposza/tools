// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.canton.install;

import com.raposza.labnet.pqs.PqsInstallations;
import com.raposza.labnet.pqs.PqsSpec;
import com.raposza.settings.RaposzaSettings;

import java.nio.file.Path;

/**
 * Where Raposza Tech looks for scribe: raposza-labnet's
 * {@link PqsInstallations} on Tech's own roots.
 *
 * The PQS classes are raposza-labnet's, `com.raposza.labnet.pqs`. Its
 * `PqsInstallations.ofDefaults()` takes the DPM root from the settings file,
 * `DPM_HOME` and the platform default. Tech also reads it off the launcher on
 * PATH - {@link ToolchainRoots} - so it builds the installations itself, which
 * is what that class asks of a caller with roots of its own.
 *
 * Author Claude/bentzn
 */
public final class PqsLookup {

    private PqsLookup() {
    }


    /**
     * @return the installations this machine and its settings describe: the
     *         staged `~/.pqs`, the DPM root {@link ToolchainRoots} finds, and
     *         the jar `file.pqs` names in the settings
     */
    public static PqsInstallations installations() {
        Path dirHome = Path.of(System.getProperty("user.home"));
        return new PqsInstallations(dirHome.resolve(".pqs"),
                ToolchainRoots.ofDefaults().dirDpm(), RaposzaSettings.current().filePqs(),
                PqsInstallations::strBannerOf);
    }


    /**
     * @param strCantonLine a Canton minor line such as "3.5"
     * @return a real spec when the line has a scribe, else the mock
     */
    public static PqsSpec specFor(String strCantonLine) {
        return PqsSpec.resolveForLine(strCantonLine, installations());
    }


    /**
     * @param installation the Canton whose line to resolve against
     * @return a real spec when the line has a scribe, else the mock
     */
    public static PqsSpec specFor(CantonInstallation installation) {
        if (installation == null)
            throw new IllegalArgumentException("an installation is required");
        return specFor(installation.line());
    }
}
