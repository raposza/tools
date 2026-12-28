// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import com.raposza.canton.dar.DarCatalog;
import com.raposza.canton.dar.DarException;
import com.raposza.labnet.SetupBundle;
import com.raposza.labnet.SetupDescription;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A LabNet setup as one file for a server, packed from the window.
 *
 * THE PACKING IS LABNET'S, {@link SetupBundle#pack}. This class hands it what
 * the window runs, so that neither Maven nor Maven Central is asked: "Maven
 * is not available", the owner, 2026-12-23.
 *
 * IT PACKS WHAT THE DESCRIPTION NAMES. A DAR that was uploaded by hand is on
 * the ledger and not in the file, and would be missing on the server without
 * a word: {@link #lstDarOutside} names it.
 *
 * No Swing in here on purpose: this is asserted without a display.
 *
 * Author Claude/bentzn
 * Generated 2026-12-23T15:05:19Z
 */
public final class ServerPack {

    /** On the server LabNet finds a Canton jar by this beginning of its name only. */
    static final String STR_PREFIX_CANTON = "canton-open-source-";

    /** The DARs Splice's own applications and Canton upload. */
    private static final List<String> LST_PREFIX_OWN = List.of("splice-", "canton-builtin-");

    private static final int CNT_STEP_MAX = 80;


    private ServerPack() {
    }


    /**
     * A DAR as a participant lists it.
     *
     * @param strPackageId its main package's id
     * @param strName its name, or null when the participant states none
     * @param strVersion its version, or null
     */
    public record DarLive(String strPackageId, String strName, String strVersion) {

        private String strLabel() {
            if (strName == null)
                return strPackageId;
            return strVersion == null ? strName : strName + " " + strVersion;
        }
    }


    /**
     * THE SERVER RUNS THIS MACHINE'S JAVA AND POSTGRESQL and is started by a
     * shell script, so a pack made on Windows starts nowhere.
     *
     * @param strOs `os.name`
     * @return whether a setup packed on this machine can be started
     */
    public static boolean isPackable(String strOs) {
        return strOs != null && !strOs.toLowerCase(Locale.ROOT).startsWith("windows");
    }


    /**
     * @param strSetup a setup's name
     * @return the directory the file is unpacked to
     */
    public static String strDirUnpacked(String strSetup) {
        return SetupBundle.STR_PREFIX + strSetup;
    }


    /**
     * @param setup the description
     * @param mapLive a participant's name to the DARs it lists
     * @return each DAR that is on a participant and not in the description,
     *         as `participant: name version`; Splice's and Canton's own are
     *         left out
     */
    public static List<String> lstDarOutside(SetupDescription setup,
            Map<String, List<DarLive>> mapLive) {
        Map<String, Set<String>> mapNamed = new HashMap<>();
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            Set<String> setPackageId = new HashSet<>();
            for (Path fileDar : unit.lstDar()) {
                try {
                    setPackageId.add(DarCatalog.inspect(fileDar).strPkgId());
                }
                catch (DarException ex) {
                    // THE PACK REFUSES A FILE THAT IS NOT THERE, by its path;
                    // here it only cannot vouch for a DAR.
                }
            }
            mapNamed.put(unit.strName(), setPackageId);
        }
        List<String> lstOut = new ArrayList<>();
        for (Map.Entry<String, List<DarLive>> entry : mapLive.entrySet()) {
            Set<String> setPackageId = mapNamed.getOrDefault(entry.getKey(), Set.of());
            for (DarLive dar : entry.getValue()) {
                if (!isOwn(dar) && !setPackageId.contains(dar.strPackageId()))
                    lstOut.add(entry.getKey() + ": " + dar.strLabel());
            }
        }
        return lstOut;
    }


    private static boolean isOwn(DarLive dar) {
        for (String strPrefix : LST_PREFIX_OWN) {
            if (dar.strName() != null && dar.strName().startsWith(strPrefix))
                return true;
        }
        return false;
    }


    /**
     * Packs a setup. Blocks until the file is written, a minute or more: it
     * is about 1.6 GB. When it fails, or the program ends meanwhile, no part
     * of it is left.
     *
     * @param fileSetup the description file
     * @param fileOut the file to write
     * @param fileJarCanton the Canton jar the window runs
     * @param strVersionCanton its version
     * @param fileJarOidc the Raposza OIDC jar, or null for LabNet's own search
     * @param log told each thing packed, on the calling thread
     * @return the file written
     * @throws IOException when something cannot be read or written
     * @throws IllegalArgumentException when the setup cannot go to a server
     *         as it is; the message is for the user
     */
    public static Path pack(Path fileSetup, Path fileOut, Path fileJarCanton,
            String strVersionCanton, Path fileJarOidc, Consumer<String> log)
            throws IOException {
        Path fileOutAbs = fileOut.toAbsolutePath().normalize();
        Path filePart = fileOutAbs.resolveSibling(fileOutAbs.getFileName() + ".part");
        Path dirLink = Files.createTempDirectory("raposza-pack-");
        Path fileLink = dirLink.resolve(STR_PREFIX_CANTON + strVersionCanton + ".jar");
        // A WINDOW THAT IS CLOSED MEANWHILE ends this thread anywhere.
        Thread threadHook = new Thread(() -> {
            deleteQuietly(filePart);
            deleteQuietly(fileLink);
            deleteQuietly(dirLink);
        }, "raposza-pack-shutdown");
        Runtime.getRuntime().addShutdownHook(threadHook);
        try {
            return SetupBundle.pack(fileSetup, fileOutAbs,
                    fileCantonNamed(fileJarCanton, fileLink), fileJarOidc, log);
        }
        finally {
            deleteQuietly(fileLink);
            deleteQuietly(dirLink);
            try {
                Runtime.getRuntime().removeShutdownHook(threadHook);
            }
            catch (IllegalStateException ex) {
                // The JVM is going down, and the hook is what is running.
            }
        }
    }


    /** THE WINDOW RUNS ANY `canton*.jar`, the server only one of LabNet's name. */
    private static Path fileCantonNamed(Path fileJar, Path fileLink) throws IOException {
        if (String.valueOf(fileJar.getFileName()).startsWith(STR_PREFIX_CANTON))
            return fileJar;
        return Files.createSymbolicLink(fileLink, fileJar.toAbsolutePath().normalize());
    }


    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        }
        catch (IOException ex) {
            // Left behind: nothing reads it.
        }
    }


    /**
     * @param strLine a line {@link #pack} told
     * @return what it packs, short enough for a label: without the digest and
     *         without where it was
     */
    public static String strStep(String strLine) {
        String strOut = strLine.strip();
        for (String strEnd : List.of("  sha256", "  from ")) {
            int idxEnd = strOut.indexOf(strEnd);
            if (idxEnd > 0)
                strOut = strOut.substring(0, idxEnd);
        }
        strOut = strOut.replaceAll("\\s+", " ");
        return strOut.length() <= CNT_STEP_MAX ? strOut
                : strOut.substring(0, CNT_STEP_MAX) + "...";
    }
}
