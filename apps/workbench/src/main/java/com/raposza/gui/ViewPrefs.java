// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import com.raposza.settings.UiSettings;

import java.io.IOException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What every tab of the window shares and the next start finds again: whether
 * the ledger is read again by itself, and which templates the tree leaves
 * out. Event thread only.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T09:55:00Z
 */
final class ViewPrefs {

    private static final Logger LOG = LoggerFactory.getLogger(ViewPrefs.class);

    private final UiSettings settings;

    private boolean flagAutoReload;

    /** The patterns, in force or not. */
    private TemplateFilter filter;

    private boolean flagFilter;

    private Runnable runChanged;


    ViewPrefs(UiSettings settingsNew) {
        this.settings = settingsNew;
        this.flagAutoReload = settingsNew.flagAutoReload();
        this.filter = new TemplateFilter(settingsNew.lstHide());
        this.flagFilter = settingsNew.flagHide();
    }


    /**
     * @param runNew run when either changed
     */
    void onChange(Runnable runNew) {
        this.runChanged = runNew;
    }


    boolean flagAutoReload() {
        return flagAutoReload;
    }


    /**
     * @return what the tree leaves out now: nothing while the filter is off
     */
    TemplateFilter filter() {
        return flagFilter ? filter : TemplateFilter.NONE;
    }


    /**
     * @return the patterns that are kept, in force or not
     */
    TemplateFilter filterKept() {
        return filter;
    }


    boolean flagFilter() {
        return flagFilter;
    }


    void setFilterOn(boolean flagNew) {
        flagFilter = flagNew;
        try {
            settings.storeHideOn(flagNew);
        }
        catch (IOException ex) {
            notKept(ex);
        }
        changed();
    }


    void setAutoReload(boolean flagNew) {
        flagAutoReload = flagNew;
        try {
            settings.storeAutoReload(flagNew);
        }
        catch (IOException ex) {
            notKept(ex);
        }
        changed();
    }


    void setHidden(List<String> lstPattern) {
        filter = new TemplateFilter(lstPattern);
        try {
            settings.storeHide(lstPattern);
        }
        catch (IOException ex) {
            notKept(ex);
        }
        changed();
    }


    /** The window goes on with it; only the next start will not know. */
    private static void notKept(IOException ex) {
        LOG.warn("the UI settings could not be saved: {}", ex.toString());
    }


    private void changed() {
        if (runChanged != null)
            runChanged.run();
    }
}
