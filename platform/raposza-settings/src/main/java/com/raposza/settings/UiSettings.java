// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.settings;

import com.raposza.runtime.settings.RaposzaHome;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/**
 * How the windows look, as against what they run: the settings behind the
 * gear in the Sandbox and in the Workbench.
 *
 * <h2>A file of its own</h2>
 *
 * `ui.properties`, beside the settings file. {@link RaposzaSettings} is the
 * Sandbox's and writes its whole file from what it holds, so a key the
 * Workbench put there would be gone at the Sandbox's next save. Here every
 * write reads the file first and changes one key, because two programs share
 * it.
 *
 * <h2>At the start, and while a window is open</h2>
 *
 * {@link #applyAtStart} hands the factor over before the first Swing class is
 * touched. {@link #applyNow} is for a window that is open: the JRE reads its
 * factor once, so there FlatLaf's carries the change on top of it. WHICH PROPERTY CARRIES IT IS THE PLATFORM'S: on Linux FlatLaf's own
 * factor, which is an absolute one; elsewhere the JRE's, because FlatLaf does
 * not scale where the JRE does. A factor given on the command line wins.
 *
 * <h2>Grey text on Linux</h2>
 *
 * Colour-fringed text looked fuzzy on a 4k monitor and grey did not - the
 * owner's comparison of 2026-12-18. The desktop's own choice is taken on
 * every other platform, and `-Dawt.useSystemAAFontSettings` still decides.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T09:50:00Z
 */
public final class UiSettings {

    public static final String STR_FILE = "ui.properties";

    public static final String STR_KEY_SCALE = "ui.scale";

    public static final String STR_KEY_AUTO_RELOAD = "workbench.reload.auto";

    public static final String STR_KEY_HIDE = "workbench.hide";

    public static final String STR_KEY_HIDE_ON = "workbench.hide.on";

    /** The scale the desktop asks for. */
    public static final int N_SCALE_AUTO = 0;

    static final String STR_PROP_SCALE_FLATLAF = "flatlaf.uiScale";

    static final String STR_PROP_SCALE_JRE = "sun.java2d.uiScale";

    static final String STR_PROP_TEXT = "awt.useSystemAAFontSettings";

    private static final String STR_TEXT_GREY = "on";

    private static final int N_SCALE_MIN = 100;

    private static final int N_SCALE_MAX = 300;

    private static final int N_SCALE_STEP = 25;

    private static final String STR_SEPARATOR = ",";

    private final Path file;


    /**
     * @param fileNew where the settings are, whether or not it exists
     */
    public UiSettings(Path fileNew) {
        if (fileNew == null)
            throw new IllegalArgumentException("a file is required");
        this.file = fileNew;
    }


    /**
     * @return the settings of this machine's user
     */
    public static UiSettings ofDefaults() {
        return new UiSettings(RaposzaHome.fileSettings().resolveSibling(STR_FILE));
    }


    /**
     * @return what the dialog offers: {@link #N_SCALE_AUTO}, then the
     *         percentages
     */
    public static List<Integer> lstScale() {
        List<Integer> lstOut = new ArrayList<>();
        lstOut.add(Integer.valueOf(N_SCALE_AUTO));
        for (int nScale = N_SCALE_MIN; nScale <= N_SCALE_MAX; nScale += N_SCALE_STEP) {
            lstOut.add(Integer.valueOf(nScale));
        }
        return List.copyOf(lstOut);
    }


    /**
     * @return the scale in percent, or {@link #N_SCALE_AUTO} when none is set
     *         or what is set is not one that is offered
     */
    public int nScale() {
        String strValue = propsLenient().getProperty(STR_KEY_SCALE, "").trim();
        try {
            Integer nScale = Integer.valueOf(strValue);
            return lstScale().contains(nScale) ? nScale.intValue() : N_SCALE_AUTO;
        }
        catch (NumberFormatException ex) {
            return N_SCALE_AUTO;
        }
    }


    /**
     * @param nScale one of {@link #lstScale}
     * @throws IOException when the file cannot be written
     */
    public void storeScale(int nScale) throws IOException {
        if (!lstScale().contains(Integer.valueOf(nScale)))
            throw new IllegalArgumentException("not a scale that is offered: " + nScale);
        store(STR_KEY_SCALE, Integer.toString(nScale));
    }


    /**
     * @return whether the Workbench reads the ledger again by itself
     */
    public boolean flagAutoReload() {
        return Boolean.parseBoolean(propsLenient().getProperty(STR_KEY_AUTO_RELOAD, "").trim());
    }


    /**
     * @param flagAuto whether it does
     * @throws IOException when the file cannot be written
     */
    public void storeAutoReload(boolean flagAuto) throws IOException {
        store(STR_KEY_AUTO_RELOAD, Boolean.toString(flagAuto));
    }


    /**
     * @return the patterns of the templates the Workbench's tree leaves out;
     *         empty for none
     */
    public List<String> lstHide() {
        Set<String> setOut = new LinkedHashSet<>();
        for (String strPattern : propsLenient().getProperty(STR_KEY_HIDE, "")
                .split(STR_SEPARATOR)) {
            if (!strPattern.isBlank())
                setOut.add(strPattern.trim());
        }
        return List.copyOf(setOut);
    }


    /**
     * @param lstPattern the patterns; a template name holds no comma, so none
     *        does
     * @throws IOException when the file cannot be written
     */
    public void storeHide(List<String> lstPattern) throws IOException {
        store(STR_KEY_HIDE, String.join(STR_SEPARATOR, lstPattern));
    }


    /**
     * @return whether {@link #lstHide} is in force; it is until somebody
     *         switches it off
     */
    public boolean flagHide() {
        return Boolean.parseBoolean(propsLenient().getProperty(STR_KEY_HIDE_ON, "true").trim());
    }


    /**
     * @param flagOn whether the patterns are in force; they are kept either way
     * @throws IOException when the file cannot be written
     */
    public void storeHideOn(boolean flagOn) throws IOException {
        store(STR_KEY_HIDE_ON, Boolean.toString(flagOn));
    }


    /**
     * Hands the settings to the toolkits. The first statement of a window's
     * start, before any Swing class is touched.
     */
    public void applyAtStart() {
        apply(System.getProperty("os.name", ""), System.getProperties());
    }


    /**
     * @param strOs the platform, as `os.name` says it
     * @param props where the toolkits read; a property that is there stays
     */
    void apply(String strOs, Properties props) {
        boolean flagLinux = isLinux(strOs);
        if (flagLinux && props.getProperty(STR_PROP_TEXT) == null)
            props.setProperty(STR_PROP_TEXT, STR_TEXT_GREY);

        int nScale = nScale();
        if (nScale == N_SCALE_AUTO || props.getProperty(STR_PROP_SCALE_FLATLAF) != null
                || props.getProperty(STR_PROP_SCALE_JRE) != null)
            return;
        props.setProperty(flagLinux ? STR_PROP_SCALE_FLATLAF : STR_PROP_SCALE_JRE,
                Double.toString(nScale / 100.0));
    }


    /**
     * Hands the scale to FlatLaf while windows are open. It reads the factor
     * when it is set up again, which is the caller's to do.
     *
     * @param dSystem what the JRE scales by now; its factor stays as it is
     */
    public void applyNow(double dSystem) {
        applyNow(System.getProperty("os.name", ""), dSystem, System.getProperties());
    }


    void applyNow(String strOs, double dSystem, Properties props) {
        int nScale = nScale();
        if (nScale == N_SCALE_AUTO) {
            props.remove(STR_PROP_SCALE_FLATLAF);
            return;
        }
        // AS AT THE START on Linux, where this is the factor that is set.
        double dOver = isLinux(strOs) || dSystem <= 0 ? 1.0 : dSystem;
        props.setProperty(STR_PROP_SCALE_FLATLAF, Double.toString(nScale / 100.0 / dOver));
    }


    private static boolean isLinux(String strOs) {
        return strOs.toLowerCase(Locale.ROOT).startsWith("linux");
    }


    /** A file that cannot be read is a file with nothing set. */
    private Properties propsLenient() {
        try {
            return props();
        }
        catch (IOException | IllegalArgumentException ex) {
            return new Properties();
        }
    }


    private Properties props() throws IOException {
        Properties props = new Properties();
        if (!Files.isRegularFile(file))
            return props;
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
        }
        return props;
    }


    private synchronized void store(String strKey, String strValue) throws IOException {
        Properties props;
        try {
            props = props();
        }
        catch (IllegalArgumentException ex) {
            throw new IOException(file + " cannot be read: " + ex.getMessage(), ex);
        }
        props.setProperty(strKey, strValue);

        Path dirParent = file.toAbsolutePath().getParent();
        Files.createDirectories(dirParent);
        Path fileTmp = dirParent.resolve(STR_FILE + "." + UUID.randomUUID() + ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(fileTmp)) {
                props.store(out, "Raposza UI settings - the Sandbox's and the Workbench's");
            }
            move(fileTmp, file);
        }
        finally {
            Files.deleteIfExists(fileTmp);
        }
    }


    private static void move(Path fileFrom, Path fileTo) throws IOException {
        try {
            Files.move(fileFrom, fileTo, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        }
        catch (AtomicMoveNotSupportedException ex) {
            Files.move(fileFrom, fileTo, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
