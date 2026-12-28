// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Author Claude/bentzn
 * Generated 2026-12-18T09:50:00Z
 */
class UiSettingsTest {

    @TempDir
    Path dirTmp;


    private UiSettings settings() {
        return new UiSettings(dirTmp.resolve("state").resolve(UiSettings.STR_FILE));
    }


    @Test
    void nothingSetIsTheDesktopsScaleAndAPlainTree() {
        UiSettings settings = settings();
        assertEquals(UiSettings.N_SCALE_AUTO, settings.nScale());
        assertFalse(settings.flagAutoReload());
        assertEquals(List.of(), settings.lstHide());
        assertFalse(Files.exists(dirTmp.resolve("state")), "a read leaves no trace");
    }


    @Test
    void anOpenWindowIsScaledOnTopOfWhatTheJreDoes() throws IOException {
        UiSettings settings = settings();
        java.util.Properties props = new java.util.Properties();
        settings.storeScale(300);
        settings.applyNow("Linux", 1.0, props);
        assertEquals("3.0", props.getProperty(UiSettings.STR_PROP_SCALE_FLATLAF));
        settings.applyNow("Windows 11", 1.5, props);
        assertEquals("2.0", props.getProperty(UiSettings.STR_PROP_SCALE_FLATLAF));

        settings.storeScale(UiSettings.N_SCALE_AUTO);
        settings.applyNow("Linux", 1.0, props);
        assertTrue(props.isEmpty(), "Automatic is the desktop's own");
    }


    /** Two programs write the file: each changes its key and keeps the rest. */
    @Test
    void aWriteKeepsWhatAnotherProgramWrote() throws IOException {
        UiSettings settingsSandbox = settings();
        UiSettings settingsWorkbench = settings();
        settingsWorkbench.storeHide(List.of("Splice*", "Main:Iou"));
        settingsSandbox.storeScale(150);
        settingsWorkbench.storeAutoReload(true);

        assertEquals(150, settingsWorkbench.nScale());
        assertTrue(settingsSandbox.flagAutoReload());
        assertEquals(List.of("Splice*", "Main:Iou"), settingsSandbox.lstHide());
        try (java.util.stream.Stream<Path> str = Files.list(dirTmp.resolve("state"))) {
            assertEquals(1, str.count(), "no temporary file is left");
        }
    }


    @Test
    void aScaleThatIsNotOfferedIsNotTaken() throws IOException {
        Path file = dirTmp.resolve(UiSettings.STR_FILE);
        Files.writeString(file, "ui.scale=9000\n");
        UiSettings settings = new UiSettings(file);
        assertEquals(UiSettings.N_SCALE_AUTO, settings.nScale());
        assertThrows(IllegalArgumentException.class, () -> settings.storeScale(110));
        assertEquals(List.of(0, 100, 125, 150, 175, 200, 225, 250, 275, 300),
                UiSettings.lstScale());
    }


    @Test
    void theScaleGoesToTheToolkitThatScalesOnThePlatform() throws IOException {
        UiSettings settings = settings();
        settings.storeScale(175);

        Properties propsLinux = new Properties();
        settings.apply("Linux", propsLinux);
        assertEquals("1.75", propsLinux.getProperty("flatlaf.uiScale"));
        assertNull(propsLinux.getProperty("sun.java2d.uiScale"));
        assertEquals("on", propsLinux.getProperty("awt.useSystemAAFontSettings"));

        Properties propsWindows = new Properties();
        settings.apply("Windows 11", propsWindows);
        assertEquals("1.75", propsWindows.getProperty("sun.java2d.uiScale"));
        assertNull(propsWindows.getProperty("flatlaf.uiScale"));
        assertNull(propsWindows.getProperty("awt.useSystemAAFontSettings"));
    }


    @Test
    void theCommandLineWins() throws IOException {
        UiSettings settings = settings();
        settings.storeScale(300);
        Properties props = new Properties();
        props.setProperty("sun.java2d.uiScale", "2");
        props.setProperty("awt.useSystemAAFontSettings", "lcd");
        settings.apply("Linux", props);
        assertNull(props.getProperty("flatlaf.uiScale"));
        assertEquals("lcd", props.getProperty("awt.useSystemAAFontSettings"));
    }


    @Test
    void automaticSetsNoScale() {
        Properties props = new Properties();
        settings().apply("Linux", props);
        assertNull(props.getProperty("flatlaf.uiScale"));
        assertNull(props.getProperty("sun.java2d.uiScale"));
    }
}
